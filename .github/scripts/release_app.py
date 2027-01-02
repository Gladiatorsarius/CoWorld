"""Plan, verify and resume a CI-owned checked direct release bump."""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from dataclasses import asdict, dataclass
from pathlib import Path

PROPERTIES = 'CoWorld/gradle.properties'
LEGACY = ('v0.4.0-alpha', '13ade707a6274d43f832a664e27484c090a5a99a')
REQUIRED_JOBS = {'build', 'client-start', 'gametest', 'mutation', 'server-smoke'}
# The commit type decides the bump: a feature is a minor, a fix or a performance change a patch. A `!`
# in the type, or a breaking footer, makes it a major whatever the type says.
BUMPS = {'feat': 2, 'fix': 1, 'perf': 1}
BOT_ID = 373504462
BOT_LOGIN = 'coworld-release[bot]'
REPO_ID = 1466975169
STAGE_WAIT_INTERVAL = 10
# One attempt of the staged build gets this long, and a rescue re-run gets a fresh allowance:
# the red attempt it replaced was entitled to the whole of its own, so the wait cannot spend
# the first attempt's window on the second. Measured 2026-01-02: a green staged build took
# 709s, the red one that was rescued 931-1031s, and the queue in front of the first job up to
# 944s. The slowest job in the run is client-gametest, whose ceiling is 50 minutes because one
# job there runs two attempts, so an attempt can legitimately outlast an allowance sized on
# those measurements; 4200s is above that ceiling with room for the queue in front of it and
# the polling's own API calls. Two attempts is the most this waits for - a second red ends the
# chain - so the check's step and job are sized above 8400s.
STAGE_WAIT_SECONDS = 4200
# Run ids this process has already re-run once, so a poll that still reads the completed
# first attempt cannot post a second re-run.
RESCUED_RUNS = set()
MAIN_SAFETY_RULESET = 28349203
MAIN_SAFETY = {
    'deletion': None,
    'non_fast_forward': None,
    'required_status_checks': {
        'strict_required_status_checks_policy': False,
        'do_not_enforce_on_create': False,
        'required_status_checks': [{'context': job} for job in sorted(REQUIRED_JOBS)],
    },
}
MAIN_PR = {'pull_request': {
    'dismiss_stale_reviews_on_push': False,
    'require_code_owner_review': False,
    'require_last_push_approval': False,
    'required_approving_review_count': 0,
    'required_review_thread_resolution': False,
    'allowed_merge_methods': ['merge', 'rebase', 'squash'],
}}

SHA = re.compile(r'[0-9a-f]{40}')
DIGEST = re.compile(r'sha256:[0-9a-f]{64}')
NOTES_LIMIT = 60000
VERSION_SECTION = re.compile(r'^#{1,6}[ \t]*Version description[ \t]*$', re.IGNORECASE | re.MULTILINE)
VERSION_HEADING = re.compile(r'^#{1,6}[ \t]+\S')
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


@dataclass(frozen=True)
class CheckedArtifact:
    run_id: int
    attempt: int
    artifact_id: int
    digest: str
    size: int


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


BREAKING_FOOTER = re.compile(r'^BREAKING[ -]CHANGE:[ \t]+\S')
TRAILER_LINE = re.compile(r'^[A-Za-z][A-Za-z0-9-]*(?:[ -][A-Za-z0-9-]+)*:[ \t]+\S')


def breaking_trailer(body):
    """Whether a trailer paragraph of a body carries a breaking footer, which is where git puts trailers.

    Reading the whole body would take prose that mentions the footer, or a message that quotes one, as a
    breaking change and plan a major for it. git writes trailers as a paragraph of trailer-shaped lines, so
    the paragraphs are walked from the end while they hold nothing but those lines: the footer is found
    where it sits, above the `Signed-off-by:` that `git commit -s` adds in a paragraph of its own.
    """
    for paragraph in reversed(re.split(r'\n[ \t]*\n', body.rstrip())):
        lines = [line for line in paragraph.splitlines() if line.strip()]
        if not lines or not all(TRAILER_LINE.match(line) for line in lines):
            return False
        if any(BREAKING_FOOTER.match(line) for line in lines):
            return True
    return False


def commit_summary(subject, body):
    """The one line a commit stands for when it carries no version description.

    GitHub's default merge message keeps only the pull request title and records it on the first body
    line, so a merge commit stands for that title rather than for the message's first line.
    """
    if subject.startswith('Merge pull request #'):
        return next((line for line in body.splitlines() if line.strip()), subject)
    return subject


def next_version(repository, anchor, base):
    version = version_at(repository, base)
    major, minor, patch = map(int, version.removesuffix('-alpha').split('.'))
    bump = 0
    for commit in git(repository, 'rev-list', '--first-parent', f'{anchor}..{base}').splitlines():
        subject, _, body = git(repository, 'show', '-s', '--format=%s%n%b', commit).partition('\n')
        # A footer counts on any commit, a merge included, because a merge message that carries the PR
        # description carries its trailers too; GitHub's default message carries only the title.
        if breaking_trailer(body):
            bump = 3
        subject = commit_summary(subject, body)
        header, sep, _ = subject.partition(':')
        if sep:
            kind = header.split('(', 1)[0].lower()
            bump = max(bump, 3 if '!' in header else BUMPS.get(kind, 0))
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


def require_landed_first_parent(repository, sha):
    if not SHA.fullmatch(sha):
        raise ReleaseError('only an exact landed first-parent SHA can become a draft')
    # The workflow script stays checked out at the triggering SHA. Fetch only data
    # into FETCH_HEAD; do not switch HEAD, follow tags, update tracking refs or run
    # anything sourced from the fetched live main.
    git(repository, 'fetch', '--no-tags', '--no-recurse-submodules', '--refmap=', 'origin', 'refs/heads/main')
    tip = git(repository, 'rev-parse', '--verify', 'FETCH_HEAD^{commit}')
    if not SHA.fullmatch(tip) or tip != main_tip(repository):
        raise ReleaseError('main moved during draft verification; retry only with the same SHA')
    if sha not in history(repository, tip):
        raise ReleaseError('only an exact landed first-parent SHA can become a draft')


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


def stage_run_matcher(repo, branch, commit):
    """The predicate that says a run is the exact staged build of this commit on this branch."""
    def matches(run):
        return (run.get('head_sha') == commit and run.get('head_branch') == branch and run.get('event') == 'push'
                and run.get('path') == '.github/workflows/build.yml'
                and (run.get('head_repository') or {}).get('full_name') == repo
                and (run.get('head_repository') or {}).get('id') == REPO_ID
                and (run.get('actor') or {}).get('id') == BOT_ID
                and (run.get('actor') or {}).get('login') == BOT_LOGIN)
    return matches


def staged_build_run(repo, base, commit, *, pilot_branch=None):
    """The exact staged build's run, or None before it exists.

    Split out of stage_build so the waiting check can read which attempt the run is on: a
    rescue re-run is a new attempt and gets an allowance of its own.
    """
    branch = pilot_branch or stage_ref(base)
    endpoint = f'repos/{repo}/actions'
    pages = api('--paginate', '--slurp', f'{endpoint}/workflows/build.yml/runs?head_sha={commit}&branch={branch}&event=push&per_page=100')
    matches = stage_run_matcher(repo, branch, commit)
    runs = [run for page in pages for run in page['workflow_runs'] if matches(run)]
    if not runs:
        return None
    if len(runs) != 1:
        raise ReleaseError('multiple build runs for the exact staged commit')
    return runs[0]


def stage_build(repo, base, commit, *, pilot_branch=None, rescue=False):
    return checked_build(repo, base, commit, staged_build_run(repo, base, commit, pilot_branch=pilot_branch),
                         pilot_branch=pilot_branch, rescue=rescue)


def checked_build(repo, base, commit, run, *, pilot_branch=None, rescue=False):
    """The receipt for a staged run the caller already fetched, or None while it has not passed.

    Split out of stage_build so a poll can read the run once and answer both questions - has it passed, and
    which attempt is it on - from that one read instead of fetching the same run twice.
    """
    endpoint = f'repos/{repo}/actions'
    branch = pilot_branch or stage_ref(base)
    matches = stage_run_matcher(repo, branch, commit)
    if run is None:
        return None
    if run.get('status') != 'completed':
        return None
    run_id, attempt = run.get('id'), run.get('run_attempt')
    if not (type(run_id) is int and run_id > 0 and type(attempt) is int and attempt > 0):
        raise ReleaseError('the exact staged build has no usable run identity')
    if run.get('conclusion') != 'success':
        # One rescue, and only where the caller is watching a run it can afford to wait for
        # again: the whole run is re-run, not its failed jobs, because build.yml's five
        # required jobs are independent and `build` alone uploads
        # Release-candidate-{run_attempt}. Re-running one job would leave the other four on
        # the old attempt and no artifact on the new one, so the attempt-2 receipt would
        # contradict itself. Only a plain failure is rescued: a cancelled or timed-out run
        # is not a red build.
        if not rescue:
            raise ReleaseError('the staged build has not succeeded; only the waiting check may re-run it')
        if run.get('conclusion') != 'failure':
            raise ReleaseError('the staged build ended ' + str(run.get('conclusion')) + ', which is not a red build to re-run')
        if attempt > 1:
            raise ReleaseError('the staged build failed again after its one re-run; a second red ends the chain')
        if run_id in RESCUED_RUNS:
            # The poll can read the completed first attempt again before the re-run starts.
            # The flag is set before the call, so this cannot fire a second one.
            return None
        RESCUED_RUNS.add(run_id)
        api('-X', 'POST', f'{endpoint}/runs/{run_id}/rerun')
        return None
    attempt_endpoint = f'{endpoint}/runs/{run_id}/attempts/{attempt}'
    attempt_run = api(attempt_endpoint)
    if (not matches(attempt_run) or attempt_run.get('id') != run_id or attempt_run.get('run_attempt') != attempt
        or attempt_run.get('status') != 'completed' or attempt_run.get('conclusion') != 'success'):
        raise ReleaseError('the requested workflow attempt no longer matches the exact successful staged run')
    # The attempt-specific jobs endpoint supplies the attempt. Some GitHub responses
    # also include it in each job, but the documented job shape can omit it.
    pages = api('--paginate', '--slurp', f'{attempt_endpoint}/jobs?per_page=100')
    jobs = [job for page in pages for job in page['jobs'] if job['name'] in REQUIRED_JOBS]
    if (len(jobs) != len(REQUIRED_JOBS) or {job['name'] for job in jobs} != REQUIRED_JOBS
        or any(job.get('head_sha') != commit or job.get('run_id') != run_id
               or ('run_attempt' in job and job['run_attempt'] != attempt)
               or type(job.get('id')) is not int or job['id'] <= 0
               or job.get('status') != 'completed' or job.get('conclusion') != 'success' for job in jobs)
        or len({job['id'] for job in jobs}) != len(REQUIRED_JOBS)):
        raise ReleaseError('all five required jobs must succeed on the staged commit in the same attempt')
    pages = api('--paginate', '--slurp', f'{endpoint}/runs/{run_id}/artifacts?per_page=100')
    expected_name = f'Release-candidate-{attempt}'
    artifacts = [artifact for page in pages for artifact in page['artifacts'] if artifact.get('name') == expected_name]
    if len(artifacts) != 1:
        raise ReleaseError('exact build-attempt artifact is missing or ambiguous; re-run all jobs on the same SHA')
    artifact = artifacts[0]
    upstream = artifact.get('workflow_run') or {}
    artifact_id, digest, size = artifact.get('id'), artifact.get('digest'), artifact.get('size_in_bytes')
    if (type(artifact_id) is not int or artifact_id <= 0 or type(size) is not int or size <= 0
        or artifact.get('expired') is not False or not isinstance(digest, str) or DIGEST.fullmatch(digest) is None
        or (upstream.get('id'), upstream.get('repository_id'), upstream.get('head_repository_id'),
            upstream.get('head_branch'), upstream.get('head_sha')) != (run_id, REPO_ID, REPO_ID, branch, commit)):
        raise ReleaseError('artifact is expired or not bound to the exact checked SHA and run')
    return CheckedArtifact(run_id, attempt, artifact_id, digest, size)


def normalize_rules(rules):
    result = {}
    for rule in rules:
        kind, params = rule['type'], rule.get('parameters')
        if kind in result:
            raise ReleaseError('duplicate rule in the main ruleset')
        if kind == 'required_status_checks':
            params = dict(params, required_status_checks=sorted(params['required_status_checks'], key=lambda item: item['context']))
        if kind == 'pull_request':
            params = dict(params, allowed_merge_methods=sorted(params['allowed_merge_methods']))
            # GitHub also emits these when no additional review rule is set.
            if params.get('required_reviewers') == []:
                del params['required_reviewers']
            if params.get('require_extra_approval_for_unattributed_changes') is False:
                del params['require_extra_approval_for_unattributed_changes']
        result[kind] = params
    return result


def require_main_rules(repo, reviewed_id):
    if not re.fullmatch(r'[1-9][0-9]{0,11}', reviewed_id):
        raise ReleaseError('reviewed main PR ruleset ID is not configured')
    pr_id = int(reviewed_id)
    if pr_id == MAIN_SAFETY_RULESET:
        raise ReleaseError('the App exception must be isolated from the existing main safety ruleset')
    expected = {
        MAIN_SAFETY_RULESET: (MAIN_SAFETY, {'ref_name': {'include': ['~DEFAULT_BRANCH'], 'exclude': []}}),
        pr_id: (MAIN_PR, {'ref_name': {'include': ['refs/heads/main'], 'exclude': []}}),
    }
    effective = api(f'repos/{repo}/rules/branches/main')
    grouped = {}
    for rule in effective:
        if rule.get('ruleset_source_type') != 'Repository' or rule.get('ruleset_source') != repo:
            raise ReleaseError('unexpected effective main ruleset source')
        grouped.setdefault(rule.get('ruleset_id'), []).append(rule)
    if set(grouped) != set(expected):
        raise ReleaseError('unexpected effective ruleset IDs on main; inspect the protected branch before retrying')
    for rule_id, (rules, conditions) in expected.items():
        public = api(f'repos/{repo}/rulesets/{rule_id}')
        if ((public.get('id'), public.get('source_type'), public.get('source'), public.get('enforcement'), public.get('target'))
            != (rule_id, 'Repository', repo, 'active', 'branch') or public.get('conditions') != conditions
            or normalize_rules(public.get('rules', [])) != rules or normalize_rules(grouped[rule_id]) != rules):
            raise ReleaseError('main rule definitions or isolation no longer match the reviewed deployment')
    # Read-only credentials may not see bypass_actors. An authorized owner must verify both
    # complete authenticated definitions separately at cutover; no App admin permission.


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


def sha256_digest(path):
    digest = hashlib.sha256()
    with path.open('rb') as payload:
        for chunk in iter(lambda: payload.read(1024 * 1024), b''):
            digest.update(chunk)
    return 'sha256:' + digest.hexdigest()


def checked_jar(plan, repo, receipt, path):
    archive = path / 'checked-artifact.zip'
    with archive.open('xb') as downloaded:
        subprocess.run(['gh', 'api', f'repos/{repo}/actions/artifacts/{receipt.artifact_id}/zip'], stdout=downloaded, check=True)
    if archive.stat().st_size != receipt.size:
        raise ReleaseError('downloaded artifact size differs from the checked receipt')
    if sha256_digest(archive) != receipt.digest:
        raise ReleaseError('downloaded artifact digest differs from the checked receipt')
    jar = path / plan.asset
    with zipfile.ZipFile(archive) as candidate:
        if candidate.namelist() != [plan.asset]:
            raise ReleaseError('checked artifact must have exactly the expected mod jar')
        with candidate.open(plan.asset) as contents, jar.open('xb') as target:
            shutil.copyfileobj(contents, target)
    if not jar.stat().st_size:
        raise ReleaseError('checked artifact contains an empty mod jar')
    try:
        with zipfile.ZipFile(jar) as mod:
            manifests = [entry for entry in mod.infolist() if entry.filename == 'fabric.mod.json']
            if len(manifests) != 1 or not 0 < manifests[0].file_size <= 64 * 1024:
                raise ReleaseError('checked mod jar must contain one small fabric.mod.json')
            info = json.loads(mod.read(manifests[0]))
    except (zipfile.BadZipFile, UnicodeError, json.JSONDecodeError) as error:
        raise ReleaseError('checked mod jar has no readable Fabric manifest') from error
    if not isinstance(info, dict) or info.get('version') != plan.version:
        raise ReleaseError('checked mod jar embedded version does not equal the planned version')
    return jar


def publish(plan, repo, source, receipt):
    require_landed_first_parent(source, plan.commit)
    path = Path(os.environ['RUNNER_TEMP']) / f'coworld-release-{plan.commit}'
    path.mkdir()
    jar = checked_jar(plan, repo, receipt, path)
    fingerprint = sha256_digest(jar)
    actions = publish_action(plan, remote_tag(plan, source), existing_release(repo, plan.tag), fingerprint)
    if actions:
        require_landed_first_parent(source, plan.commit)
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


def version_description(message):
    """Only the "Version description" section of a commit message, with template comments removed."""
    match = VERSION_SECTION.search(message)
    if not match:
        return None
    lines = []
    for line in message[match.end():].splitlines():
        if VERSION_HEADING.match(line):
            break
        lines.append(line)
    return re.sub(r'<!--.*?-->', '', '\n'.join(lines), flags=re.DOTALL).strip()


def release_notes(repository, previous, base):
    """The release body: the "Version description" section of every commit main received for this version.

    A commit that carries no section contributes its own summary line instead. Publishing must not depend
    on every pull request having filled that section in: GitHub's default merge message keeps only the
    title, and its default squash message lists the branch's commits instead of the pull request body, so
    the section is often absent from main even when the pull request carried it. The version has already
    landed by the time these notes are built, and a missing section would strand it as an unpublished
    draft. Every commit that falls back is named in the job log.
    """
    blocks = []
    for commit in git(repository, 'rev-list', '--first-parent', '--reverse', f'{previous}..{base}').splitlines():
        message = git(repository, 'show', '-s', '--format=%B', commit)
        description = version_description(message)
        if not description:
            subject, _, body = message.partition('\n')
            description = commit_summary(subject, body)
            print(f'{commit[:8]} carries no "Version description" section; the release body uses "{description}"')
        blocks.append(description)
    notes = '\n\n'.join(blocks)
    if len(notes) > NOTES_LIMIT:
        notes = notes[:NOTES_LIMIT].rstrip() + '\n\n[truncated]'
    return notes


def publish_release(plan, repo, source, base):
    release = existing_release(repo, plan.tag)
    if not release_identity(release, plan):
        raise ReleaseError(f'{plan.tag} has no release to publish')
    assets = release.get('assets', [])
    if len(assets) != 1 or not uploaded_asset(plan, assets[0]):
        raise ReleaseError(f'{plan.tag} has no complete matching release asset; publish nothing')
    if release.get('draft') is False:
        return
    if release.get('draft') is not True:
        raise ReleaseError('release draft state is unclear; publish nothing')
    verified = assets[0]
    notes = release_notes(source, release_anchor(source, base, repo), base)
    if not notes:
        raise ReleaseError('the released commits carry no message for the release body')
    with tempfile.TemporaryDirectory(prefix='coworld-notes-') as temp:
        file = Path(temp) / 'release-notes.md'
        file.write_text(notes, encoding='utf-8')
        command('gh', 'release', 'edit', plan.tag, '--repo', repo, '--draft=false', '--prerelease',
                '--notes-file', str(file))
    after = existing_release(repo, plan.tag)
    published = after.get('assets', []) if release_identity(after, plan) else []
    if (after is None or after.get('draft') is not False or after.get('prerelease') is not True
        or len(published) != 1 or not uploaded_asset(plan, published[0])
        or published[0].get('digest') != verified.get('digest')
        or published[0].get('size') != verified.get('size')):
        raise ReleaseError('publishing did not leave the verified asset in a published pre-release')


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
        deadline = time.monotonic() + STAGE_WAIT_SECONDS
        attempt = None
        while True:
            run = staged_build_run(repo, base, sha)
            if checked_build(repo, base, sha, run, rescue=True) is not None:
                return
            now = time.monotonic()
            current = (run or {}).get('run_attempt')
            if current is not None and current != attempt:
                # A rescue re-run is a new attempt, and it gets the whole allowance instead of
                # what is left of the one it replaced: a red attempt that ran to the end of its
                # window would otherwise leave the re-run nothing. The first attempt does not
                # re-arm, because the wait began when the check did.
                if attempt is not None:
                    deadline = now + STAGE_WAIT_SECONDS
                attempt = current
            if now >= deadline:
                raise ReleaseError('exact staged commit checks timed out')
            time.sleep(STAGE_WAIT_INTERVAL)
    elif mode == 'land':
        base, sha, version = values
        plan = validate_candidate(root, repo, base, sha, version)
        receipt = stage_build(repo, base, sha)
        if receipt is None:
            raise ReleaseError('exact staged commit has not passed all five jobs')
        with tempfile.TemporaryDirectory(prefix='coworld-checked-') as temp:
            checked_jar(plan, repo, receipt, Path(temp))
        require_main_rules(repo, os.environ.get('REVIEWED_PR_RULESET_ID', ''))
        live = main_tip(root)
        if live not in (base, sha):
            raise ReleaseError('main changed; do not push or rebase a checked commit')
        if live == base:
            push(root, plan.commit, 'refs/heads/main')
        if main_tip(root) != plan.commit:
            raise ReleaseError('could not verify the exact landed commit')
        send_output(receipt=json.dumps({'commit': sha, **asdict(receipt)}, separators=(',', ':')))
    elif mode == 'publish':
        sha, = values
        require_landed_first_parent(root, sha)
        base = git(root, 'show', '-s', '--format=%P', sha)
        version = version_at(root, sha)
        plan = validate_candidate(root, repo, base, sha, version)
        publish_release(plan, repo, root, base)
    elif mode in ('draft', 'resume-draft'):
        sha, = values
        require_landed_first_parent(root, sha)
        base = git(root, 'show', '-s', '--format=%P', sha)
        version = version_at(root, sha)
        plan = validate_candidate(root, repo, base, sha, version)
        receipt = stage_build(repo, base, sha)
        if receipt is None:
            raise ReleaseError('exact staged run unavailable')
        if mode == 'draft':
            expected = json.loads(os.environ.get('LANDING_RECEIPT') or '{}')
            if expected != {'commit': sha, **asdict(receipt)}:
                raise ReleaseError('artifact receipt differs from what was checked at landing; use the explicit same-SHA draft recovery path')
        publish(plan, repo, root, receipt)
    else:
        raise ReleaseError('unknown release operation')


if __name__ == '__main__':
    try:
        main(sys.argv[1:])
    except (ReleaseError, OSError, subprocess.CalledProcessError, zipfile.BadZipFile) as error:
        sys.exit(str(error))
