"""Verify a protected release merge and resume publishing its exact draft."""
import hashlib
import json
import os
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

PROPERTIES = 'CoWorld/gradle.properties'
VERSION = re.compile(rb'^version=((?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)-alpha)$', re.MULTILINE)


class ReleaseError(Exception):
    pass


@dataclass(frozen=True)
class Plan:
    commit: str
    version: str

    @property
    def tag(self):
        return f'v{self.version}'

    @property
    def asset(self):
        return f'coworld-{self.version}.jar'


def command(*args, cwd=None):
    return subprocess.check_output(args, cwd=cwd, text=True).strip()


def properties(repository, commit):
    return subprocess.check_output(['git', 'show', f'{commit}:{PROPERTIES}'], cwd=repository)


def version_field(data):
    matches = list(VERSION.finditer(data))
    if len(matches) != 1 or len(re.findall(rb'^version=', data, re.MULTILINE)) != 1:
        raise ReleaseError('expected exactly one canonical alpha version')
    return matches[0]


def verify_plan(pr, repo, number, repository):
    head, base = pr.get('head', {}), pr.get('base', {})
    commit = pr.get('merge_commit_sha') or ''
    if (pr.get('number') != number or pr.get('merged') is not True or base.get('ref') != 'main'
        or (base.get('repo') or {}).get('full_name') != repo
        or (head.get('repo') or {}).get('full_name') != repo
        or not re.fullmatch(r'[0-9a-f]{40}', commit)):
        raise ReleaseError('expected a merged main PR from this repository')
    parents = command('git', 'show', '-s', '--format=%P', commit, cwd=repository).split()
    if len(parents) != 2 or parents[1] != head.get('sha'):
        raise ReleaseError('use a merge commit for the exact version PR head')
    # A release must have landed on main, not just be reachable through a side parent.
    first_parent = command('git', 'rev-list', '--first-parent', 'refs/remotes/origin/main', cwd=repository)
    if commit not in first_parent.splitlines():
        raise ReleaseError('the release merge is not on main')
    before = properties(repository, parents[0])
    after = properties(repository, commit)
    old, new = version_field(before), version_field(after)
    expected = before[:old.start(1)] + new.group(1) + before[old.end(1):]
    files = command('git', 'diff', '--name-only', parents[0], commit, cwd=repository)
    old_parts = tuple(map(int, old.group(1).removesuffix(b'-alpha').split(b'.')))
    new_parts = tuple(map(int, new.group(1).removesuffix(b'-alpha').split(b'.')))
    if files != PROPERTIES or expected != after or new_parts <= old_parts:
        raise ReleaseError('the merge must change only the version to a higher alpha version')
    plan = Plan(commit, new.group(1).decode('ascii'))
    if head.get('ref') != f'release/{plan.tag}':
        raise ReleaseError('the release branch must match the merged version')
    return plan


def publish_action(plan, tagged_commit, release, digest):
    if tagged_commit not in (None, plan.commit) or (tagged_commit is None and release is not None):
        raise ReleaseError('existing release or tag cannot be verified against the approved commit')
    if release is None:
        return ('tag', 'draft', 'upload') if tagged_commit is None else ('draft', 'upload')
    assets = release.get('assets', [])
    if not assets and release.get('draft') is True:
        return ('upload',)
    if (len(assets) == 1 and assets[0].get('name') == plan.asset
        and assets[0].get('state') == 'uploaded' and assets[0].get('digest') == digest):
        return ()
    raise ReleaseError('existing release assets conflict with the verified build; no overwrite')


def remote_tag(plan, source):
    ref = f'refs/tags/{plan.tag}'
    output = command('git', 'ls-remote', 'origin', ref, ref + '^{}', cwd=source)
    refs = dict((name, commit) for commit, name in (line.split() for line in output.splitlines()))
    return refs.get(ref + '^{}', refs.get(ref))


def existing_release(repo, tag):
    pages = json.loads(command('gh', 'api', '--paginate', '--slurp', f'repos/{repo}/releases?per_page=100'))
    matches = [release for page in pages for release in page if release['tag_name'] == tag]
    if len(matches) > 1:
        raise ReleaseError('multiple releases use the same tag')
    return matches[0] if matches else None


def publish(plan, repo, source):
    if command('git', 'rev-parse', 'HEAD', cwd=source) != plan.commit:
        raise ReleaseError('build checkout is not the verified merge')
    if version_field(properties(source, plan.commit)).group(1).decode('ascii') != plan.version:
        raise ReleaseError('build checkout version changed')
    jar = source / 'CoWorld/build/libs' / plan.asset
    with jar.open('rb') as built:
        digest = hashlib.sha256()
        for chunk in iter(lambda: built.read(65536), b''):
            digest.update(chunk)
    fingerprint = 'sha256:' + digest.hexdigest()
    actions = publish_action(plan, remote_tag(plan, source), existing_release(repo, plan.tag), fingerprint)
    if 'tag' in actions:
        ref = f'refs/tags/{plan.tag}'
        command('git', 'tag', plan.tag, plan.commit, cwd=source)
        command('git', '-c', 'credential.helper=', '-c', 'credential.helper=!gh auth git-credential',
                'push', 'origin', f'{ref}:{ref}', cwd=source)
    if 'draft' in actions:
        command('gh', 'release', 'create', plan.tag, '--repo', repo, '--draft', '--verify-tag',
                '--title', plan.tag, '--notes', '')
    if 'upload' in actions:
        command('gh', 'release', 'upload', plan.tag, str(jar), '--repo', repo)
    if publish_action(plan, remote_tag(plan, source), existing_release(repo, plan.tag), fingerprint):
        raise ReleaseError('release is not complete yet; rerun the same release PR')
    print(f'{plan.tag}: exact commit and release asset verified')


def main(args):
    mode, repo, *values = args
    if not re.fullmatch(r'[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+', repo):
        raise ReleaseError('invalid repository')
    if mode == 'verify':
        raw_number, = values
        if not re.fullmatch(r'[1-9][0-9]{0,9}', raw_number):
            raise ReleaseError('expected a release pull request number')
        pr = json.loads(command('gh', 'api', f'repos/{repo}/pulls/{raw_number}'))
        plan = verify_plan(pr, repo, int(raw_number), Path.cwd())
        with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
            output.write(f'commit={plan.commit}\nversion={plan.version}\n')
        print(f'Verified version {plan.version} at merged commit {plan.commit}')
    elif mode == 'publish':
        commit, version, source = values
        if not re.fullmatch(r'[0-9a-f]{40}', commit) or VERSION.fullmatch(f'version={version}'.encode()) is None:
            raise ReleaseError('invalid validated release inputs')
        publish(Plan(commit, version), repo, Path(source).resolve())
    else:
        raise ReleaseError('unknown release operation')


if __name__ == '__main__':
    try:
        main(sys.argv[1:])
    except (ReleaseError, OSError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))
