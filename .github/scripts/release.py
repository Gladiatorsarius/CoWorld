"""Verify a protected release merge and resume publishing its exact draft."""
import difflib
import hashlib
import json
import os
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

PROPERTIES = 'CoWorld/gradle.properties'
LEGACY = ('v0.4.0-alpha', '13ade707a6274d43f832a664e27484c090a5a99a')
REQUIRED_JOBS = {'build', 'client-start', 'mutation', 'server-smoke'}
SHA = re.compile(r'[0-9a-f]{40}')
DIGEST = re.compile(r'sha256:[0-9a-f]{64}')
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


def git(repository, *args):
    return command('git', *args, cwd=repository)


def history(repository, commit):
    return git(repository, 'rev-list', '--first-parent', commit).splitlines()


def version_at(repository, commit):
    return version_field(properties(repository, commit)).group(1).decode('ascii')


def with_version(data, version):
    old = version_field(data)
    return data[:old.start(1)] + version.encode('ascii') + data[old.end(1):]


def release_identity(release, plan):
    return release is not None and release.get('tag_name') == plan.tag


def uploaded_asset(plan, asset):
    return (asset.get('name') == plan.asset and asset.get('state') == 'uploaded'
            and type(asset.get('size')) is int and asset['size'] > 0
            and DIGEST.fullmatch(asset.get('digest') or '') is not None)


def release_anchor(repository, base, repo):
    version = version_at(repository, base)
    plan = Plan(base, version)
    tag_commit = remote_tag(plan, repository)
    if tag_commit not in history(repository, base):
        raise ReleaseError(f'{plan.tag} is missing or is not on the planning base first-parent history; resume its release before planning another')
    if version_at(repository, tag_commit) != version:
        raise ReleaseError(f'{plan.tag} has the wrong tree version')
    release = existing_release(repo, plan.tag)
    if (plan.tag, tag_commit) == LEGACY and release is None:
        return tag_commit
    parents = git(repository, 'show', '-s', '--format=%P', tag_commit).split()
    if (len(parents) != 2 or version_at(repository, parents[0]) == version
        or not version_change(repository, parents[0], tag_commit, version)):
        raise ReleaseError(f'{plan.tag} does not identify the actual first-parent version-only bump merge')
    bump_base = git(repository, 'show', '-s', '--format=%P', parents[1]).split()
    if (len(bump_base) != 1 or bump_base[0] not in history(repository, parents[0])
        or version_at(repository, bump_base[0]) == version
        or not version_change(repository, bump_base[0], parents[1], version)):
        raise ReleaseError(f'{plan.tag} does not identify a one-commit version PR merge')
    assets = release.get('assets', []) if release_identity(release, plan) else []
    if len(assets) != 1 or not uploaded_asset(plan, assets[0]):
        raise ReleaseError(f'{plan.tag} has no complete matching release asset; resume its release before planning another')
    return tag_commit


def next_version(repository, anchor, base):
    version = version_at(repository, base)
    major, minor, patch = map(int, version.removesuffix('-alpha').split('.'))
    bump = 0
    for commit in git(repository, 'rev-list', '--first-parent', f'{anchor}..{base}').splitlines():
        subject, _, body = git(repository, 'show', '-s', '--format=%s%n%b', commit).partition('\n')
        if subject.startswith('Merge pull request #'):
            # GitHub's default merge message records the PR title on its first body line.
            subject = next((line for line in body.splitlines() if line.strip()), '')
        elif re.search(r'^BREAKING[ -]CHANGE:', body, re.MULTILINE):
            bump = 3
        header, sep, _ = subject.partition(':')
        if sep:
            kind = header.split('(', 1)[0].lower()
            bump = max(bump, 3 if '!' in header else {'feat': 2, 'fix': 1}.get(kind, 0))
    return (None, f'{major}.{minor}.{patch + 1}-alpha', f'{major}.{minor + 1}.0-alpha', f'{major + 1}.0.0-alpha')[bump]


def version_change(repository, before_commit, after_commit, version):
    entries = [git(repository, 'ls-tree', commit, '--', PROPERTIES).split() for commit in (before_commit, after_commit)]
    return (all(entry and entry[0] in ('100644', '100755') for entry in entries) and entries[0][0] == entries[1][0]
            and git(repository, 'diff', '--name-only', '--no-renames', before_commit, after_commit) == PROPERTIES
            and properties(repository, after_commit) == with_version(properties(repository, before_commit), version))


def main_tip(repository):
    ref = 'refs/heads/main'
    lines = git(repository, 'ls-remote', '--exit-code', 'origin', ref).splitlines()
    fields = lines[0].split() if len(lines) == 1 else []
    if len(fields) != 2 or fields[1] != ref or not SHA.fullmatch(fields[0]):
        raise ReleaseError('cannot establish the current main tip')
    return fields[0]


def verify_open_plan(repository, repo, head_repo, head_ref, head, expected_base):
    if head_repo != repo or not (SHA.fullmatch(head) and SHA.fullmatch(expected_base)):
        raise ReleaseError('the release PR must be from the same repository with known base and head')
    checkout = git(repository, 'rev-parse', 'HEAD')
    parents = git(repository, 'show', '-s', '--format=%P', checkout).split()
    original = git(repository, 'show', '-s', '--format=%P', head).split()
    if parents != [expected_base, head] or original != [expected_base] or main_tip(repository) != expected_base:
        raise ReleaseError('main advanced or the checkout did not test the exact planned base; regenerate the CI patch')
    anchor = release_anchor(repository, expected_base, repo)
    version = next_version(repository, anchor, expected_base)
    if (version is None or head_ref != f'release/v{version}'
        or not version_change(repository, expected_base, head, version)
        or not version_change(repository, expected_base, checkout, version)):
        raise ReleaseError('the release PR must contain only the CI-planned version change')
    if main_tip(repository) != expected_base:
        raise ReleaseError('main advanced while the release plan was checked; regenerate the CI patch')
    return Plan(checkout, version)


def verify_plan(pr, repo, number, repository):
    head, base = pr.get('head', {}), pr.get('base', {})
    commit = pr.get('merge_commit_sha') or ''
    if (pr.get('number') != number or pr.get('merged') is not True or base.get('ref') != 'main'
        or (base.get('repo') or {}).get('full_name') != repo
        or (head.get('repo') or {}).get('full_name') != repo
        or not SHA.fullmatch(commit)):
        raise ReleaseError('expected a merged main PR from this repository')
    parents = git(repository, 'show', '-s', '--format=%P', commit).split()
    if len(parents) != 2 or parents[1] != head.get('sha'):
        raise ReleaseError('use a merge commit for the exact version PR head')
    actual_base, head_sha = parents
    if commit not in history(repository, 'refs/remotes/origin/main'):
        raise ReleaseError('the release merge is not on main')
    original = git(repository, 'show', '-s', '--format=%P', head_sha).split()
    if len(original) != 1 or original[0] not in history(repository, actual_base):
        raise ReleaseError('the version PR must be one commit on its original main planning base')
    planned_base = original[0]
    version = version_at(repository, commit)
    plan = Plan(commit, version)
    if head.get('ref') != f'release/{plan.tag}':
        raise ReleaseError('the release branch must match the merged version')
    if not (version_change(repository, planned_base, head_sha, version)
            and version_change(repository, actual_base, commit, version)):
        raise ReleaseError('the version PR and the landed change must change only the version')
    if version_at(repository, planned_base) != version_at(repository, actual_base):
        raise ReleaseError('the first-parent base version changed before the merge')
    anchor = release_anchor(repository, planned_base, repo)
    if next_version(repository, anchor, planned_base) != version or next_version(repository, anchor, actual_base) != version:
        raise ReleaseError('the merged version must match the CI plan on both the original and landed base')
    return plan


def api(*args):
    return json.loads(command('gh', 'api', *args))


def verify_build(repo, commit):
    endpoint = f'repos/{repo}/actions'
    query = f'{endpoint}/workflows/build.yml/runs?head_sha={commit}&branch=main&event=push&per_page=100'
    pages = api('--paginate', '--slurp', query)
    runs = [run for page in pages for run in page['workflow_runs'] if run.get('head_sha') == commit
            and run.get('head_branch') == 'main' and run.get('event') == 'push'
            and run.get('path') == '.github/workflows/build.yml']
    if len(runs) != 1:
        raise ReleaseError('expected exactly one main-push build run for the landed release commit')
    run = runs[0]
    run_id, attempt = run.get('id'), run.get('run_attempt')
    if not (type(run_id) is int and run_id > 0 and type(attempt) is int and attempt > 0
            and run.get('status') == 'completed' and run.get('conclusion') == 'success'):
        raise ReleaseError('the exact landed main build run has not succeeded')
    pages = api('--paginate', '--slurp', f'{endpoint}/runs/{run_id}/attempts/{attempt}/jobs?per_page=100')
    jobs = [job for page in pages for job in page['jobs'] if job['name'] in REQUIRED_JOBS]
    if (len(jobs) != len(REQUIRED_JOBS) or {job['name'] for job in jobs} != REQUIRED_JOBS
        or any(job.get('head_sha') != commit or job.get('run_id') != run_id or job.get('run_attempt') != attempt
               or job.get('status') != 'completed' or job.get('conclusion') != 'success' for job in jobs)):
        raise ReleaseError('all four required jobs must succeed on the exact landed commit in the same build attempt')
    print(f'Exact landed build verified: {run_id}, attempt {attempt}, commit {commit}')


def starter_id(plan, release):
    if not release_identity(release, plan) or release.get('draft') is not True:
        return None
    assets = release.get('assets', [])
    if len(assets) != 1:
        return None
    asset = assets[0]
    if (asset.get('name') == plan.asset and asset.get('state') == 'starter' and type(asset.get('size')) is int
        and asset['size'] == 0 and asset.get('digest') is None and type(asset.get('id')) is int and asset['id'] > 0):
        return asset['id']
    return None


def publish_action(plan, tagged_commit, release, digest):
    if tagged_commit not in (None, plan.commit) or (tagged_commit is None and release is not None):
        raise ReleaseError('existing release or tag cannot be verified against the approved commit')
    if release is None:
        return ('tag', 'draft', 'upload') if tagged_commit is None else ('draft', 'upload')
    if not release_identity(release, plan):
        raise ReleaseError('the release does not match the expected tag')
    assets = release.get('assets', [])
    if not assets and release.get('draft') is True:
        return ('upload',)
    if len(assets) == 1 and uploaded_asset(plan, assets[0]) and assets[0]['digest'] == digest:
        return ()
    if starter_id(plan, release) is not None:
        raise ReleaseError('GitHub left the expected empty starter asset; stop and ask a maintainer to check and remove only that placeholder before retrying the same PR')
    raise ReleaseError('existing release assets conflict with the verified build; no overwrite')


def remote_tag(plan, source):
    ref = f'refs/tags/{plan.tag}'
    output = command('git', 'ls-remote', 'origin', ref, ref + '^{}', cwd=source)
    refs = dict((name, commit) for commit, name in (line.split() for line in output.splitlines()))
    return refs.get(ref + '^{}', refs.get(ref))


def existing_release(repo, tag):
    pages = api('--paginate', '--slurp', f'repos/{repo}/releases?per_page=100')
    matches = [release for page in pages for release in page if release['tag_name'] == tag]
    if len(matches) > 1:
        raise ReleaseError('multiple releases use the same tag')
    if not matches:
        return None
    release = matches[0]
    release_id = release.get('id')
    if type(release_id) is not int or release_id <= 0:
        raise ReleaseError('could not verify the release ID')
    asset_pages = api('--paginate', '--slurp', f'repos/{repo}/releases/{release_id}/assets?per_page=100')
    return dict(release, assets=[asset for page in asset_pages for asset in page])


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
    if mode == 'plan':
        base, directory = values
        repository = Path.cwd()
        if not SHA.fullmatch(base) or git(repository, 'rev-parse', 'HEAD') != base:
            raise ReleaseError('planning checkout must match the immutable workflow commit')
        anchor = release_anchor(repository, base, repo)
        version = next_version(repository, anchor, base)
        if version is not None:
            before = properties(repository, base)
            if not before.endswith(b'\n'):
                raise ReleaseError('the version file needs a final newline for a checked patch')
            after = with_version(before, version)
            dest = Path(directory)
            dest.mkdir()
            patch = difflib.diff_bytes(difflib.unified_diff, before.splitlines(keepends=True),
                                       after.splitlines(keepends=True), f'a/{PROPERTIES}'.encode(), f'b/{PROPERTIES}'.encode())
            (dest / 'version.patch').write_bytes(b''.join(patch))
            (dest / 'plan.json').write_text(json.dumps({'base': base, 'version': version,
                'branch': f'release/v{version}', 'anchor': anchor}, indent=2) + '\n')
            with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
                output.write(f'version={version}\n')
        print(f'Base {base}; next version: {version or "none"}')
    elif mode == 'verify-pr':
        head_repo, head_ref, head, expected_base = values
        plan = verify_open_plan(Path.cwd(), repo, head_repo, head_ref, head, expected_base)
        print(f'CI version v{plan.version} verified on the current main base {expected_base}')
    elif mode == 'verify':
        raw_number, = values
        if not re.fullmatch(r'[1-9][0-9]{0,9}', raw_number):
            raise ReleaseError('expected a release pull request number')
        pr = json.loads(command('gh', 'api', f'repos/{repo}/pulls/{raw_number}'))
        plan = verify_plan(pr, repo, int(raw_number), Path.cwd())
        verify_build(repo, plan.commit)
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
