"""Plan, verify and resume a CI-owned checked direct release bump."""
import hashlib
import json
import os
import re
import subprocess
import sys
import time
from dataclasses import dataclass
from pathlib import Path

PROPERTIES = 'CoWorld/gradle.properties'
LEGACY = ('v0.4.0-alpha', '13ade707a6274d43f832a664e27484c090a5a99a')
REQUIRED_JOBS = {'build', 'client-start', 'mutation', 'server-smoke'}
BOT_ID = 373504462
BOT_LOGIN = 'coworld-release[bot]'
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


def command(*args, cwd=None, env=None):
    return subprocess.check_output(args, cwd=cwd, text=True, env=env).strip()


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
    if (len(parents) != 1 or version_at(repository, parents[0]) == version
        or not version_change(repository, parents[0], tag_commit, version)
        or git(repository, 'show', '-s', '--format=%s', tag_commit) != bump_subject(version)):
        raise ReleaseError(f'{plan.tag} does not point to the actual CI version-only bump')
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


def bump_subject(version):
    return f'chore(release): bump version to {version}'


def stage_ref(base):
    return f'release-stage/{base}'


def candidate_plan(repository, repo, base):
    anchor = release_anchor(repository, base, repo)
    version = next_version(repository, anchor, base)
    return Plan(base, version) if version else None


def validate_candidate(repository, repo, base, sha, version):
    if not SHA.fullmatch(base) or not SHA.fullmatch(sha):
        raise ReleaseError('invalid release commit IDs')
    if (git(repository, 'show', '-s', '--format=%P', sha) != base
        or git(repository, 'show', '-s', '--format=%s', sha) != bump_subject(version)
        or not version_change(repository, base, sha, version)
        or version_at(repository, base) == version):
        raise ReleaseError('candidate does not contain the exact version-only change on its base')
    if candidate_plan(repository, repo, base) != Plan(base, version):
        raise ReleaseError('candidate does not match CI version planning')
    return Plan(sha, version)


def api(*args, token=None):
    env = dict(os.environ, GH_TOKEN=token) if token else None
    return json.loads(command('gh', 'api', *args, env=env))


def stage_build(repo, base, commit):
    branch = stage_ref(base)
    endpoint = f'repos/{repo}/actions'
    pages = api('--paginate', '--slurp', f'{endpoint}/workflows/build.yml/runs?head_sha={commit}&branch={branch}&event=push&per_page=100')
    runs = [run for page in pages for run in page['workflow_runs'] if run.get('head_sha') == commit
            and run.get('head_branch') == branch and run.get('event') == 'push'
            and run.get('path') == '.github/workflows/build.yml'
            and (run.get('head_repository') or {}).get('full_name') == repo
            and (run.get('actor') or {}).get('id') == BOT_ID
            and (run.get('actor') or {}).get('login') == BOT_LOGIN]
    if not runs:
        return None
    if len(runs) != 1:
        raise ReleaseError('multiple build runs for the exact staged commit')
    run = runs[0]
    if run.get('status') != 'completed':
        return None
    run_id, attempt = run.get('id'), run.get('run_attempt')
    if not (type(run_id) is int and run_id > 0 and type(attempt) is int and attempt > 0 and run.get('conclusion') == 'success'):
        raise ReleaseError('the exact staged build has not succeeded; re-run all four jobs before retrying')
    pages = api('--paginate', '--slurp', f'{endpoint}/runs/{run_id}/attempts/{attempt}/jobs?per_page=100')
    jobs = [job for page in pages for job in page['jobs'] if job['name'] in REQUIRED_JOBS]
    if (len(jobs) != len(REQUIRED_JOBS) or {job['name'] for job in jobs} != REQUIRED_JOBS
        or any(job.get('head_sha') != commit or job.get('run_id') != run_id or job.get('run_attempt') != attempt
               or job.get('status') != 'completed' or job.get('conclusion') != 'success' for job in jobs)):
        raise ReleaseError('all four required jobs must succeed on the staged commit in the same attempt')
    return run_id, attempt


def require_main_rules(repo):
    rules = api(f'repos/{repo}/rules/branches/main')
    types = {rule['type'] for rule in rules}
    checks = {check['context'] for rule in rules if rule['type'] == 'required_status_checks'
              for check in rule['parameters']['required_status_checks']}
    if not {'pull_request', 'deletion', 'non_fast_forward'} <= types or not REQUIRED_JOBS <= checks:
        raise ReleaseError('separate PR rule and all existing main protections must be active before landing')


def send_output(**fields):
    with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
        for key, value in fields.items():
            output.write(f'{key}={value}\n')


def push(repository, sha, ref):
    if not SHA.fullmatch(sha) or not re.fullmatch(r'refs/heads/(?:main|release-stage/[0-9a-f]{40})', ref):
        raise ReleaseError('invalid checked push destination')
    # No force, rewriting, or reliance on checkout-persisted credentials.
    token = os.environ.get('RELEASE_PUSH_TOKEN')
    if not token:
        raise ReleaseError('dedicated release App token is absent')
    command('git', '-c', 'credential.helper=', '-c', 'credential.helper=!gh auth git-credential',
            'push', 'origin', f'{sha}:{ref}', cwd=repository, env=dict(os.environ, GH_TOKEN=token))


def stage(repository, repo, base, version):
    if not SHA.fullmatch(base) or VERSION.fullmatch(f'version={version}'.encode('ascii')) is None:
        raise ReleaseError('invalid planned bump details')
    if git(repository, 'rev-parse', 'HEAD') != base or main_tip(repository) != base:
        raise ReleaseError('main advanced; wait for the new release plan')
    ref = stage_ref(base)
    advertised = git(repository, 'ls-remote', 'origin', f'refs/heads/{ref}')
    if advertised:
        sha = advertised.split()[0]
        if not SHA.fullmatch(sha):
            raise ReleaseError('invalid staged commit')
        git(repository, 'fetch', '--no-tags', 'origin', f'refs/heads/{ref}')
        if git(repository, 'rev-parse', 'FETCH_HEAD') != sha:
            raise ReleaseError('stage ref moved while reading it')
    else:
        file = repository / PROPERTIES
        file.write_bytes(with_version(properties(repository, base), version))
        git(repository, 'add', '--', PROPERTIES)
        git(repository, '-c', 'user.name=CoWorld Release[bot]', '-c',
            f'user.email={BOT_ID}+{BOT_LOGIN}@users.noreply.github.com', 'commit', '-m', bump_subject(version))
        sha = git(repository, 'rev-parse', 'HEAD')
        validate_candidate(repository, repo, base, sha, version)
        if main_tip(repository) != base:
            raise ReleaseError('main advanced before staging')
        push(repository, sha, f'refs/heads/{ref}')
    validate_candidate(repository, repo, base, sha, version)
    return sha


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
    token = os.environ.get('RELEASE_READ_TOKEN')
    pages = api('--paginate', '--slurp', f'repos/{repo}/releases?per_page=100', token=token)
    matches = [release for page in pages for release in page if release['tag_name'] == tag]
    if len(matches) > 1:
        raise ReleaseError('multiple releases use the same tag')
    if not matches:
        return None
    release = matches[0]
    release_id = release.get('id')
    if type(release_id) is not int or release_id <= 0:
        raise ReleaseError('could not verify the release ID')
    asset_pages = api('--paginate', '--slurp', f'repos/{repo}/releases/{release_id}/assets?per_page=100', token=token)
    return dict(release, assets=[asset for page in asset_pages for asset in page])


def publish(plan, repo, source, receipt):
    if plan.commit not in history(source, 'refs/remotes/origin/main'):
        raise ReleaseError('only a checked commit already on main may become a draft release')
    path = Path(os.environ['RUNNER_TEMP']) / f'coworld-release-{plan.commit}'
    path.mkdir()
    run_id, attempt = receipt
    command('gh', 'run', 'download', str(run_id), '--repo', repo, '--name', f'Release-candidate-{attempt}', '--dir', str(path))
    jar = path / plan.asset
    with jar.open('rb') as built:
        fingerprint = 'sha256:' + hashlib.file_digest(built, 'sha256').hexdigest()
    actions = publish_action(plan, remote_tag(plan, source), existing_release(repo, plan.tag), fingerprint)
    if 'tag' in actions:
        ref = f'refs/tags/{plan.tag}'
        git(source, 'tag', plan.tag, plan.commit)
        git(source, '-c', 'credential.helper=', '-c', 'credential.helper=!gh auth git-credential',
            'push', 'origin', f'{ref}:{ref}')
    if 'draft' in actions:
        command('gh', 'release', 'create', plan.tag, '--repo', repo, '--draft', '--verify-tag',
                '--title', plan.tag, '--notes', '')
    if 'upload' in actions:
        command('gh', 'release', 'upload', plan.tag, str(jar), '--repo', repo)
    if publish_action(plan, remote_tag(plan, source), existing_release(repo, plan.tag), fingerprint):
        raise ReleaseError('release has no verified asset; retry the exact same checked commit')


def main(args):
    mode, repo, *values = args
    if repo != 'Gladiatorsarius/CoWorld':
        raise ReleaseError('release workflow is scoped to CoWorld')
    root = Path.cwd()
    if mode == 'plan':
        base, = values
        if not SHA.fullmatch(base) or git(root, 'rev-parse', 'HEAD') != base:
            raise ReleaseError('wrong workflow checkout')
        if git(root, 'show', '-s', '--format=%s', base) == bump_subject(version_at(root, base)):
            print('Release bump push; do not recurse.')
            return
        plan = candidate_plan(root, repo, base)
        if plan:
            print(f'Next version {plan.version} from {base}')
            send_output(base=base, version=plan.version)
    elif mode == 'stage':
        base, version = values
        sha = stage(root, repo, base, version)
        send_output(commit=sha)
    elif mode == 'wait':
        base, sha = values
        if not SHA.fullmatch(base) or not SHA.fullmatch(sha):
            raise ReleaseError('invalid staged build input')
        for _ in range(90):
            if stage_build(repo, base, sha) is not None:
                return
            time.sleep(10)
        raise ReleaseError('exact staged commit checks timed out')
    elif mode == 'land':
        base, sha, version = values
        plan = validate_candidate(root, repo, base, sha, version)
        if stage_build(repo, base, sha) is None:
            raise ReleaseError('exact staged commit has not passed all four jobs')
        require_main_rules(repo)
        live = main_tip(root)
        if live not in (base, sha):
            raise ReleaseError('main changed; do not push or rebase a checked commit')
        if live == base:
            push(root, plan.commit, 'refs/heads/main')
        if main_tip(root) != plan.commit:
            raise ReleaseError('could not verify the exact landed commit')
    elif mode == 'draft':
        sha, = values
        if not SHA.fullmatch(sha) or sha not in history(root, 'refs/remotes/origin/main'):
            raise ReleaseError('only an exact landed first-parent SHA can become a draft')
        base = git(root, 'show', '-s', '--format=%P', sha)
        version = version_at(root, sha)
        plan = validate_candidate(root, repo, base, sha, version)
        receipt = stage_build(repo, base, sha)
        if receipt is None:
            raise ReleaseError('exact staged run unavailable')
        publish(plan, repo, root, receipt)
    else:
        raise ReleaseError('unknown release operation')


if __name__ == '__main__':
    try:
        main(sys.argv[1:])
    except (ReleaseError, OSError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))
