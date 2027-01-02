import copy
import hashlib
import io
import json
import os
import re
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

import release_app as release

REPO = 'Gladiatorsarius/CoWorld'


class ReleaseAppTests(unittest.TestCase):
    def git(self, *args):
        return subprocess.check_output(['git', '-C', str(self.root), *args], text=True).strip()

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.git('init', '-q', '-b', 'main')
        self.git('config', 'user.name', 'Fixture')
        self.git('config', 'user.email', 'fixture@example.invalid')
        self.properties = self.root / release.PROPERTIES
        self.properties.parent.mkdir()
        self.properties.write_text('version=0.4.0-alpha\nother=true\n')
        self.git('add', '.')
        self.git('commit', '-qm', 'chore: fixture baseline')
        self.anchor = self.git('rev-parse', 'HEAD')
        self.git('commit', '-qm', 'fix: trigger a bump', '--allow-empty')
        self.base = self.git('rev-parse', 'HEAD')
        self.git('switch', '-qc', 'candidate')
        self.version = '0.4.1-alpha'
        self.properties.write_text(f'version={self.version}\nother=true\n')
        self.git('commit', '-qam', release.bump_subject(self.version))
        self.sha = self.git('rev-parse', 'HEAD')
        for selector, value in [('LEGACY', ('v0.4.0-alpha', self.anchor)),
                                ('remote_tag', unittest.mock.Mock(return_value=self.anchor)),
                                ('existing_release', unittest.mock.Mock(return_value=None))]:
            context = patch.object(release, selector, value)
            context.start()
            self.addCleanup(context.stop)

    def test_ci_version_matches_only_version_bytes_single_parent_and_planned_bump(self):
        self.assertEqual(release.Plan(self.sha, self.version), release.validate_candidate(self.root, REPO, self.base, self.sha, self.version))
        with self.assertRaises(release.ReleaseError):
            release.validate_candidate(self.root, REPO, self.anchor, self.sha, self.version)
        self.properties.write_text('version=0.5.0-alpha\nother=true\n')
        self.git('commit', '--amend', '-qam', release.bump_subject('0.5.0-alpha'))
        with self.assertRaisesRegex(release.ReleaseError, 'planning'):
            release.validate_candidate(self.root, REPO, self.base, self.git('rev-parse', 'HEAD'), '0.5.0-alpha')
        self.properties.write_text(f'version={self.version}\nother=false\n')
        self.git('commit', '--amend', '-qam', release.bump_subject(self.version))
        with self.assertRaisesRegex(release.ReleaseError, 'exact version-only change'):
            release.validate_candidate(self.root, REPO, self.base, self.git('rev-parse', 'HEAD'), self.version)

    def test_the_commit_type_decides_the_bump(self):
        for index, (subject, expected) in enumerate([
                ('feat: a feature', '0.5.0-alpha'),
                ('feat(adapter): a feature', '0.5.0-alpha'),
                ('fix: a fix', '0.4.1-alpha'),
                ('perf: a speedup', '0.4.1-alpha'),
                ('perf(adapter): a speedup', '0.4.1-alpha'),
                ('perf!: an incompatible speedup', '1.0.0-alpha'),
                ('docs: a document', None),
                ('chore: housekeeping', None),
                ('ci: a workflow', None),
                ('test(protocol): a test', None),
                ('refactor: a refactor', None)]):
            with self.subTest(subject=subject):
                self.git('switch', '-qc', f'kind-{index}', self.anchor)
                self.git('commit', '-qm', subject, '--allow-empty')
                self.assertEqual(expected, release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_perf_change_plans_a_patch_release(self):
        self.git('switch', '-qc', 'perf-only', self.anchor)
        self.git('commit', '-qm', 'perf(adapter): a speedup', '--allow-empty')
        perf = self.git('rev-parse', 'HEAD')
        self.assertEqual(release.Plan(perf, '0.4.1-alpha'), release.candidate_plan(self.root, REPO, perf))

    def test_a_merge_commit_is_read_by_its_pull_request_title(self):
        self.git('switch', '-qc', 'merge-perf', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-m', 'Merge pull request #7 from Gladiatorsarius/perf-adapter',
                 '-m', 'perf(adapter): a speedup')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_breaking_line_in_a_commit_body_bumps_the_major(self):
        for index, footer in enumerate(['BREAKING CHANGE: the wire format changed',
                                        'BREAKING-CHANGE: the wire format changed',
                                        'BREAKING CHANGE:  the wire format changed',
                                        'BREAKING CHANGE:\tthe wire format changed']):
            with self.subTest(footer=footer):
                self.git('switch', '-qc', f'breaking-body-{index}', self.anchor)
                self.git('commit', '-q', '--allow-empty', '-m', 'fix: a fix', '-m', footer)
                self.assertEqual('1.0.0-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_footer_above_a_sign_off_still_bumps_the_major(self):
        self.git('switch', '-qc', 'signed-off-footer', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-s', '-m', 'fix: a fix', '-m', 'BREAKING CHANGE: the wire format changed')
        self.assertEqual('1.0.0-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))
        self.git('switch', '-qc', 'signed-off-fix', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-s', '-m', 'fix: a fix')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_lowercase_footer_is_ignored(self):
        self.git('switch', '-qc', 'lowercase-footer', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-m', 'fix: a fix', '-m', 'breaking change: the wire format changed')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_footer_whose_value_is_on_the_next_line_is_ignored(self):
        self.git('switch', '-qc', 'next-line-footer', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-m', 'fix: a fix',
                 '-m', 'BREAKING CHANGE:\nthe wire format changed')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_breaking_line_in_a_merge_commit_body_bumps_the_major(self):
        for index, footer in enumerate(['BREAKING CHANGE: the wire format changed',
                                        'BREAKING-CHANGE: the wire format changed']):
            with self.subTest(footer=footer):
                self.git('switch', '-qc', f'merge-breaking-{index}', self.anchor)
                self.git('commit', '-q', '--allow-empty',
                         '-m', f'Merge pull request #{8 + index} from Gladiatorsarius/fix-wire-format',
                         '-m', 'fix(wire): keep the frame size', '-m', footer)
                self.assertEqual('1.0.0-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_merge_commit_title_decides_the_bump_for_other_types(self):
        for index, (title, expected) in enumerate([
                ('feat(wire): a feature', '0.5.0-alpha'),
                ('docs: a document', None),
                ('chore: housekeeping', None)]):
            with self.subTest(title=title):
                self.git('switch', '-qc', f'merge-title-{index}', self.anchor)
                self.git('commit', '-q', '--allow-empty',
                         '-m', f'Merge pull request #{index + 10} from Gladiatorsarius/branch-{index}', '-m', title)
                self.assertEqual(expected, release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_bang_in_a_merge_title_is_major(self):
        self.git('switch', '-qc', 'merge-breaking-type', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-m', 'Merge pull request #12 from Gladiatorsarius/perf-incompatible',
                 '-m', 'perf!: an incompatible speedup')
        self.assertEqual('1.0.0-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_the_type_is_read_in_any_case(self):
        for index, (subject, expected) in enumerate([
                ('PERF: a speedup', '0.4.1-alpha'),
                ('Perf(adapter): a speedup', '0.4.1-alpha'),
                ('FIX: a fix', '0.4.1-alpha'),
                ('Feat: a feature', '0.5.0-alpha'),
                ('PERF!: an incompatible speedup', '1.0.0-alpha')]):
            with self.subTest(subject=subject):
                self.git('switch', '-qc', f'case-{index}', self.anchor)
                self.git('commit', '-qm', subject, '--allow-empty')
                self.assertEqual(expected, release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_the_strongest_bump_in_the_range_wins(self):
        self.git('switch', '-qc', 'mixed-range', self.anchor)
        self.git('commit', '-qm', 'perf(adapter): a speedup', '--allow-empty')
        self.git('commit', '-qm', 'fix(wire): a fix', '--allow-empty')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))
        self.git('commit', '-qm', 'feat(wire): a feature', '--allow-empty')
        self.assertEqual('0.5.0-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_a_footer_outside_the_last_paragraph_does_not_bump_the_major(self):
        self.git('switch', '-qc', 'prose', self.anchor)
        self.git('commit', '-q', '--allow-empty', '-m', 'fix: a fix',
                 '-m', 'The old message said:\n\nBREAKING CHANGE: the wire format changed\n\nand that note no longer applies.')
        self.assertEqual('0.4.1-alpha', release.next_version(self.root, self.anchor, self.git('rev-parse', 'HEAD')))

    def test_requires_same_stage_run_attempt_exact_sha_and_app_actor(self):
        run = {'id': 19, 'run_attempt': 2, 'conclusion': 'success', 'status': 'completed', 'head_sha': self.sha,
               'head_branch': release.stage_ref(self.base), 'head_repository': {'full_name': REPO, 'id': release.REPO_ID}, 'event': 'push',
               'path': '.github/workflows/build.yml', 'actor': {'login': release.BOT_LOGIN, 'id': release.BOT_ID}}
        jobs = [{'id': i, 'name': job, 'head_sha': self.sha, 'run_id': 19, 'status': 'completed',
                 'conclusion': 'success'} for i, job in enumerate(sorted(release.REQUIRED_JOBS), 1)]

        artifact = {'id': 17, 'name': 'Release-candidate-2', 'digest': 'sha256:' + 'b'*64, 'size_in_bytes': 42,
                    'expired': False, 'workflow_run': {'id': 19, 'repository_id': release.REPO_ID,
                    'head_repository_id': release.REPO_ID, 'head_branch': release.stage_ref(self.base), 'head_sha': self.sha}}

        def invoke(runs, run_jobs, artifacts=None, attempt_run=run):
            fixtures = [[{'workflow_runs': runs}], attempt_run, [{'jobs': run_jobs}],
                        [{'artifacts': [artifact] if artifacts is None else artifacts}]]
            with patch.object(release, 'api', side_effect=fixtures):
                return release.stage_build(REPO, self.base, self.sha)

        expected = release.CheckedArtifact(19, 2, 17, artifact['digest'], 42)
        self.assertEqual(expected, invoke([run], jobs))
        self.assertEqual(expected, invoke([run], [dict(job, run_attempt=2) for job in jobs]))
        for wrong in (dict(run, run_attempt=1), dict(run, event='workflow_dispatch'), dict(run, id=18),
                      dict(run, status='in_progress'), dict(run, head_sha=self.base)):
            with self.assertRaises(release.ReleaseError):
                invoke([run], jobs, attempt_run=wrong)

        for wrong in (dict(run, actor={'login': 'other', 'id': 5}), dict(run, event='workflow_dispatch'),
                      dict(run, head_sha=self.base), dict(run, head_repository={'full_name': 'other/repo'})):
            self.assertIsNone(invoke([wrong], jobs))
        for wrong in (jobs[:-1], jobs + jobs[:1], [dict(jobs[0], run_attempt=1)] + jobs[1:],
                      [dict(jobs[0], head_sha=self.base)] + jobs[1:], [dict(jobs[0], conclusion='skipped')] + jobs[1:],
                      [dict(jobs[0], id=jobs[1]['id'])] + jobs[1:]):
            with self.assertRaises(release.ReleaseError):
                invoke([run], wrong)

        for wrong in ([], [artifact, artifact], [dict(artifact, name='Release-candidate-1')],
                      [dict(artifact, expired=True)], [dict(artifact, digest=None)], [dict(artifact, size_in_bytes=0)],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], id=8))],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], head_sha=self.base))],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], head_repository_id=1))]):
            with self.assertRaises(release.ReleaseError):
                invoke([run], jobs, wrong)

    def test_a_red_staged_run_is_re_run_once_whole_and_a_second_red_ends_the_chain(self):
        def staged(attempt, conclusion, status='completed'):
            return {'id': 19, 'run_attempt': attempt, 'conclusion': conclusion, 'status': status,
                    'head_sha': self.sha, 'head_branch': release.stage_ref(self.base),
                    'head_repository': {'full_name': REPO, 'id': release.REPO_ID}, 'event': 'push',
                    'path': '.github/workflows/build.yml', 'actor': {'login': release.BOT_LOGIN, 'id': release.BOT_ID}}

        release.RESCUED_RUNS.clear()
        self.addCleanup(release.RESCUED_RUNS.clear)
        # A red first attempt re-runs the WHOLE run: build alone uploads the attempt's artifact and
        # the five required jobs are independent, so re-running one job could not produce an
        # attempt-2 receipt at all.
        with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(1, 'failure')]}], None]) as api:
            self.assertIsNone(release.stage_build(REPO, self.base, self.sha, rescue=True))
        self.assertEqual(2, api.call_count)
        self.assertEqual(('-X', 'POST', 'repos/Gladiatorsarius/CoWorld/actions/runs/19/rerun'), api.call_args[0])

        # A poll that reads the same completed first attempt again waits; it never posts a second re-run.
        with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(1, 'failure')]}]]) as api:
            self.assertIsNone(release.stage_build(REPO, self.base, self.sha, rescue=True))
        self.assertEqual(1, api.call_count)

        # A red second attempt ends the chain, with no third attempt.
        with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(2, 'failure')]}]]) as api:
            with self.assertRaisesRegex(release.ReleaseError, 'second red'):
                release.stage_build(REPO, self.base, self.sha, rescue=True)
        self.assertEqual(1, api.call_count)

        # A cancelled or timed-out run is not a red build and is never re-run.
        for conclusion in ('cancelled', 'timed_out'):
            release.RESCUED_RUNS.clear()
            with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(1, conclusion)]}]]) as api:
                with self.assertRaises(release.ReleaseError):
                    release.stage_build(REPO, self.base, self.sha, rescue=True)
            self.assertEqual(1, api.call_count)

        # The landing and drafting paths watch a run they must not re-run, so they raise instead of posting.
        release.RESCUED_RUNS.clear()
        with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(1, 'failure')]}]]) as api:
            with self.assertRaises(release.ReleaseError):
                release.stage_build(REPO, self.base, self.sha)
        self.assertEqual(1, api.call_count)

        # A run still going after the re-run is waited for, not read as red.
        with patch.object(release, 'api', side_effect=[[{'workflow_runs': [staged(2, None, 'in_progress')]}]]) as api:
            self.assertIsNone(release.stage_build(REPO, self.base, self.sha, rescue=True))
        self.assertEqual(1, api.call_count)

    def test_only_the_check_job_may_re_run_and_its_wait_fits_inside_its_timeout(self):
        workflow = (Path(__file__).resolve().parent.parent / 'workflows' / 'release.yml').read_text(encoding='utf-8')

        def job(name, following):
            return workflow.split(f'  {name}:', 1)[1].split(f'  {following}:', 1)[0]

        check = job('check', 'land')
        self.assertIn('actions: write', check)
        job_minutes, step_minutes = (int(value) for value in re.findall(r'timeout-minutes: (\d+)', check))
        # The re-run is posted by the check job only; land and draft stay read-only and raise instead.
        self.assertIn('actions: read', job('land', 'draft'))
        self.assertNotIn('actions: write', job('draft', 'publish'))
        # One allowance must outlast the longest job a staged attempt can run: the ceiling that job carries is
        # what GitHub enforces on it, so an allowance under it would cut a build that is still legitimately going.
        build = (Path(__file__).resolve().parent.parent / 'workflows' / 'build.yml').read_text(encoding='utf-8')
        ceiling = int(re.search(r'\n  client-gametest:.*?timeout-minutes: (\d+)', build, re.S).group(1))
        self.assertGreater(release.STAGE_WAIT_SECONDS, ceiling * 60)
        # Two attempts is the most the wait may see - a red staged build and its one rescue - so the step and the job
        # are above both allowances, and the job above the step.
        self.assertGreater(step_minutes * 60, 2 * release.STAGE_WAIT_SECONDS)
        self.assertGreater(job_minutes, step_minutes)

    def test_landing_refuses_advanced_main_and_never_rebases_or_pushes_wrong_sha(self):
        args = ['land', REPO, self.base, self.sha, self.version]
        with patch.object(release.Path, 'cwd', return_value=self.root), patch.object(release, 'push') as push, \
             patch.object(release, 'stage_build', return_value=release.CheckedArtifact(1, 1, 1, 'sha256:' + 'a'*64, 42)), \
             patch.object(release, 'checked_jar'), patch.object(release, 'require_main_rules'), \
             patch.object(release, 'send_output'):
            with patch.object(release, 'main_tip', return_value='a'*40), self.assertRaisesRegex(release.ReleaseError, 'main changed'):
                release.main(args)
            push.assert_not_called()
            with patch.object(release, 'main_tip', side_effect=[self.base, self.sha]):
                release.main(args)
            push.assert_called_once_with(self.root, self.sha, 'refs/heads/main')
            push.reset_mock()
            with patch.object(release, 'main_tip', return_value=self.sha):
                release.main(args)
            push.assert_not_called()

    def local_origin(self, sha):
        origin = self.root / 'bare-origin.git'
        self.git('init', '-q', '--bare', str(origin))
        self.git('remote', 'add', 'origin', str(origin))
        self.git('push', '-q', 'origin', f'{sha}:refs/heads/main')
        return origin

    def test_draft_reads_live_main_without_running_the_fetched_source(self):
        origin = self.local_origin(self.sha)
        self.git('checkout', '-q', '--detach', self.base)
        self.git('update-ref', 'refs/remotes/origin/main', self.base)
        receipt = release.CheckedArtifact(1, 1, 2, 'sha256:' + 'a'*64, 42)
        with patch.object(release.Path, 'cwd', return_value=self.root), \
             patch.object(release, 'stage_build', return_value=receipt), patch.object(release, 'publish') as draft:
            release.main(['resume-draft', REPO, self.sha])
            draft.assert_called_once_with(release.Plan(self.sha, self.version), REPO, self.root, receipt)
            self.assertEqual(self.base, self.git('rev-parse', 'HEAD'))
            self.assertEqual(self.base, self.git('rev-parse', 'refs/remotes/origin/main'))
            self.assertEqual(self.sha, self.git('rev-parse', 'FETCH_HEAD'))
            self.assertEqual('0.4.0-alpha', release.version_at(self.root, 'HEAD'))
            draft.reset_mock()
            subprocess.check_call(['git', '--git-dir', str(origin), 'update-ref', 'refs/heads/main', self.base])
            self.git('update-ref', 'refs/remotes/origin/main', self.sha)  # stale in the opposite direction
            with self.assertRaisesRegex(release.ReleaseError, 'landed first-parent'):
                release.main(['resume-draft', REPO, self.sha])
            draft.assert_not_called()

    def fixture_download(self, payload):
        real = subprocess.run

        def download(argv, *args, **kw):
            if list(argv[:1]) != ['gh']:
                return real(argv, *args, **kw)
            self.assertEqual(['gh', 'api', f'repos/{REPO}/actions/artifacts/2/zip'], argv)
            self.assertTrue(kw['check'])
            kw['stdout'].write(payload)

        return download

    @staticmethod
    def archive(*entries):
        raw = io.BytesIO()
        with zipfile.ZipFile(raw, 'w') as z:
            for name, contents in entries:
                z.writestr(name, contents)
        return raw.getvalue()

    def mod_jar(self, metadata):
        return self.archive(('fabric.mod.json', json.dumps(metadata).encode('utf-8')),
                            ('assets/coworld/lang/en_us.json', b'{}'))

    def test_landing_checks_actual_archive_before_any_main_push(self):
        plan = release.Plan(self.sha, self.version)
        metadata = {'schemaVersion': 1, 'id': 'coworld', 'version': plan.version, 'name': 'CoWorld'}
        valid = self.archive((plan.asset, self.mod_jar(metadata)))
        cases = [(valid, hashlib.sha256(valid).hexdigest(), len(valid) + 1, 'size differs'),
                 (valid, 'a'*64, len(valid), 'digest differs')]
        for payload, failure in ((self.archive(('wrong.jar', b'a')), 'exactly the expected mod jar'),
                                 (self.archive((plan.asset, b'a'), ('extra', b'b')), 'exactly the expected mod jar'),
                                 (self.archive((plan.asset, b'')), 'empty mod jar'),
                                 (self.archive((plan.asset, b'nonempty but not a JAR')), 'no readable Fabric manifest'),
                                 (self.archive((plan.asset, self.archive(('some-other-file', b'{}')))), 'one small fabric.mod.json'),
                                 (self.archive((plan.asset, self.mod_jar(dict(metadata, version='0.4.0-alpha')))), 'embedded version'),
                                 (self.archive((plan.asset, self.mod_jar({'schemaVersion': 1, 'id': 'coworld'}))), 'embedded version'),
                                 (b'not a zip', 'File is not a zip file')):
            cases.append((payload, hashlib.sha256(payload).hexdigest(), len(payload), failure))
        cases.append((valid, hashlib.sha256(valid).hexdigest(), len(valid), None))
        for payload, digest, size, failure in cases:
            with self.subTest(failure=failure):
                receipt = release.CheckedArtifact(1, 1, 2, 'sha256:' + digest, size)
                with patch.object(release.Path, 'cwd', return_value=self.root), \
                     patch.object(release, 'stage_build', return_value=receipt), \
                     patch.object(release.subprocess, 'run', side_effect=self.fixture_download(payload)), \
                     patch.object(release, 'require_main_rules') as rules, patch.object(release, 'send_output') as output, \
                     patch.object(release, 'main_tip', side_effect=[self.base, self.sha]), patch.object(release, 'push') as push:
                    args = ['land', REPO, self.base, self.sha, self.version]
                    if failure:
                        with self.assertRaisesRegex((release.ReleaseError, zipfile.BadZipFile), failure):
                            release.main(args)
                        push.assert_not_called()
                        output.assert_not_called()
                        rules.assert_not_called()
                    else:
                        release.main(args)
                        push.assert_called_once_with(self.root, self.sha, 'refs/heads/main')
                        self.assertEqual({'commit': self.sha, **release.asdict(receipt)},
                                         release.json.loads(output.call_args.kwargs['receipt']))

    def test_publication_rereads_main_immediately_before_first_write(self):
        origin = self.local_origin(self.sha)
        self.git('checkout', '-q', '--detach', self.base)
        self.git('update-ref', 'refs/remotes/origin/main', self.base)
        plan = release.Plan(self.sha, self.version)
        payload = self.archive((plan.asset, self.mod_jar({'schemaVersion': 1, 'id': 'coworld', 'version': plan.version})))
        receipt = release.CheckedArtifact(1, 1, 2, 'sha256:' + hashlib.sha256(payload).hexdigest(), len(payload))

        def lose_landed(*args):
            subprocess.check_call(['git', '--git-dir', str(origin), 'update-ref', 'refs/heads/main', self.base])
            return None

        with patch.dict(os.environ, {'RUNNER_TEMP': str(self.root)}), \
             patch.object(release.subprocess, 'run', side_effect=self.fixture_download(payload)) as calls, \
             patch.object(release, 'remote_tag', return_value=None), \
             patch.object(release, 'existing_release', side_effect=lose_landed):
            with self.assertRaisesRegex(release.ReleaseError, 'landed first-parent'):
                release.publish(plan, REPO, self.root, receipt)
            self.assertEqual(1, sum(c.args[0][0] == 'gh' for c in calls.call_args_list))
        self.assertEqual('', self.git('tag', '--list'))
        self.assertEqual(self.base, self.git('rev-parse', 'HEAD'))

    def test_ordinary_draft_must_keep_landing_receipt_but_explicit_recovery_can_use_new_attempt(self):
        self.local_origin(self.sha)
        self.git('update-ref', 'refs/remotes/origin/main', self.base)
        old = release.CheckedArtifact(1, 1, 2, 'sha256:' + 'a'*64, 42)
        new = release.CheckedArtifact(1, 2, 3, 'sha256:' + 'b'*64, 43)
        receipt = release.json.dumps({'commit': self.sha, **release.asdict(old)})
        with patch.object(release.Path, 'cwd', return_value=self.root), \
             patch.dict(os.environ, {'LANDING_RECEIPT': receipt}), patch.object(release, 'publish') as draft:
            with patch.object(release, 'stage_build', return_value=new):
                with self.assertRaisesRegex(release.ReleaseError, 'receipt differs'):
                    release.main(['draft', REPO, self.sha])
                draft.assert_not_called()
                release.main(['resume-draft', REPO, self.sha])
                self.assertEqual(new, draft.call_args.args[-1])
            with patch.object(release, 'stage_build', return_value=old):
                release.main(['draft', REPO, self.sha])
                self.assertEqual(old, draft.call_args.args[-1])

    def test_no_shared_token_fallback_and_no_force_or_unsafe_ref(self):
        with patch.dict(os.environ, {'RELEASE_PUSH_TOKEN': ''}), self.assertRaises(release.ReleaseError):
            release.push(self.root, self.sha, 'refs/heads/main')
        with patch.dict(os.environ, {'RELEASE_PUSH_TOKEN': 'SYNTHETIC'}), patch.object(release, 'command') as call:
            release.push(self.root, self.sha, 'refs/heads/main')
            self.assertEqual(('push', 'origin', f'{self.sha}:refs/heads/main'), call.call_args.args[-3:])
            self.assertEqual('SYNTHETIC', call.call_args.kwargs['env']['GH_TOKEN'])
            with self.assertRaises(release.ReleaseError):
                release.push(self.root, self.sha, 'refs/tags/no')

    def test_main_protection_requires_exact_ids_full_settings_and_isolation(self):
        def definition(rule_id, rules, ref):
            return {'id': rule_id, 'source_type': 'Repository', 'source': REPO, 'enforcement': 'active', 'target': 'branch',
                    'conditions': {'ref_name': {'include': [ref], 'exclude': []}},
                    'rules': [{'type': rule, 'parameters': params} for rule, params in rules.items()]}
        safety = definition(release.MAIN_SAFETY_RULESET, release.MAIN_SAFETY, '~DEFAULT_BRANCH')
        pr = definition(321, release.MAIN_PR, 'refs/heads/main')
        effective = [dict(rule, ruleset_id=ruleset['id'], ruleset_source=REPO, ruleset_source_type='Repository')
                     for ruleset in (safety, pr) for rule in ruleset['rules']]
        def check(branch=effective, old=safety, new=pr, rule_id='321'):
            with patch.object(release, 'api', side_effect=[branch, old, new]):
                release.require_main_rules(REPO, rule_id)
        check()
        # The live rule has these two fields even though both review gates are off.
        neutral = {'required_reviewers': [], 'require_extra_approval_for_unattributed_changes': False}
        github_pr = copy.deepcopy(pr)
        github_pr['rules'][0]['parameters'].update(neutral)
        github_effective = copy.deepcopy(effective)
        github_effective[-1]['parameters'].update(neutral)
        check(branch=github_effective, new=github_pr)
        for property_name, unexpected in (
            ('required_reviewers', [{'reviewer': {'id': 42, 'type': 'Team'}}]),
            ('required_reviewers', None),
            ('require_extra_approval_for_unattributed_changes', True),
            ('require_extra_approval_for_unattributed_changes', 0),
            ('unexpected_review_gate', False),
        ):
            with self.subTest(property_name=property_name, unexpected=unexpected):
                altered_pr = copy.deepcopy(github_pr)
                altered_pr['rules'][0]['parameters'][property_name] = unexpected
                with self.assertRaises(release.ReleaseError):
                    check(branch=github_effective, new=altered_pr)
                altered_effective = copy.deepcopy(github_effective)
                altered_effective[-1]['parameters'][property_name] = unexpected
                with self.assertRaises(release.ReleaseError):
                    check(branch=altered_effective, new=github_pr)
        for omit in range(len(effective)):
            with self.assertRaises(release.ReleaseError):
                check(branch=effective[:omit] + effective[omit+1:])
        altered = copy.deepcopy(effective)
        altered[-1]['ruleset_id'] = release.MAIN_SAFETY_RULESET
        with self.assertRaises(release.ReleaseError):
            check(branch=altered)
        altered = copy.deepcopy(effective)
        altered[2]['parameters']['strict_required_status_checks_policy'] = True
        with self.assertRaises(release.ReleaseError):
            check(branch=altered)
        with self.assertRaises(release.ReleaseError):
            check(new=dict(pr, conditions=safety['conditions']))
        with self.assertRaises(release.ReleaseError):
            check(new=dict(pr, enforcement='disabled'))
        with self.assertRaises(release.ReleaseError):
            check(rule_id=str(release.MAIN_SAFETY_RULESET))

    def test_new_tag_requires_complete_asset_and_real_direct_bump(self):
        plan = release.Plan(self.sha, self.version)
        asset = {'name': plan.asset, 'state': 'uploaded', 'size': 1, 'digest': 'sha256:' + 'a'*64}
        with patch.object(release, 'remote_tag', return_value=self.sha):
            with self.assertRaises(release.ReleaseError):
                release.release_anchor(self.root, self.sha, REPO)
            with patch.object(release, 'existing_release', return_value={'tag_name': plan.tag, 'assets': [asset]}):
                self.assertEqual(self.sha, release.release_anchor(self.root, self.sha, REPO))
                self.git('commit', '--allow-empty', '-qm', 'docs: later commit with the same version')
                later = self.git('rev-parse', 'HEAD')
                with patch.object(release, 'remote_tag', return_value=later), self.assertRaises(release.ReleaseError):
                    release.release_anchor(self.root, later, REPO)

    def test_starter_never_automatically_deleted_and_matching_asset_is_idempotent(self):
        plan = release.Plan(self.sha, self.version)
        starter = {'id': 8, 'name': plan.asset, 'state': 'starter', 'size': 0, 'digest': None}
        with self.assertRaisesRegex(release.ReleaseError, 'empty starter'):
            release.publish_action(plan, self.sha, {'tag_name': plan.tag, 'draft': True, 'assets': [starter]}, 'unused')
        digest = 'sha256:' + 'b'*64
        stored = dict(starter, state='uploaded', size=42, digest=digest)
        self.assertEqual((), release.publish_action(plan, self.sha, {'tag_name': plan.tag, 'assets': [stored]}, digest))
        with self.assertRaises(release.ReleaseError):
            release.publish_action(plan, self.sha, {'tag_name': plan.tag, 'assets': [stored]}, 'different')

    def test_release_notes_take_the_section_and_a_commit_without_one_keeps_its_own_line(self):
        self.git('commit', '-qm', 'feat: one\n\n## Version description\n\nA first line.\n\n## Testing\n\nran it', '--allow-empty')
        self.git('commit', '-qm', 'Merge pull request #2 from x/y\n\nfix: two\n\n## Version description\n<!-- required -->\n\nSecond thing.\n\n## Changes\n- a', '--allow-empty')
        two = self.git('rev-parse', 'HEAD')
        self.assertEqual('A first line.\n\nSecond thing.', release.release_notes(self.root, self.sha, two))
        self.assertEqual('', release.release_notes(self.root, two, two))
        # No section: the commit's own subject is its line, so a landed version still publishes.
        self.git('commit', '-qm', 'docs: no section at all', '--allow-empty')
        bare = self.git('rev-parse', 'HEAD')
        self.assertEqual('docs: no section at all', release.release_notes(self.root, two, bare))
        # A section that is only a template comment is no section either.
        self.git('commit', '-qm', 'docs: only a comment\n\n## Version description\n<!-- nothing here -->\n\n## Type\n- [ ] fix', '--allow-empty')
        empty = self.git('rev-parse', 'HEAD')
        self.assertEqual('docs: only a comment', release.release_notes(self.root, bare, empty))
        # GitHub's default merge message keeps only the pull request title, which is the line then.
        self.git('commit', '-qm', 'Merge pull request #3 from x/z\n\nfix: three (#3)\n\n* fix: a\n* fix: b', '--allow-empty')
        merged = self.git('rev-parse', 'HEAD')
        self.assertEqual('fix: three (#3)', release.release_notes(self.root, empty, merged))
        # A merge whose body is empty falls back to its own subject instead of to a blank line.
        self.git('commit', '-qm', 'Merge pull request #4 from x/w', '--allow-empty')
        self.assertEqual('Merge pull request #4 from x/w',
                         release.release_notes(self.root, merged, self.git('rev-parse', 'HEAD')))

    def test_publish_un_drafts_as_a_pre_release_with_the_released_description(self):
        plan = release.Plan(self.sha, self.version)
        asset = {'name': plan.asset, 'state': 'uploaded', 'size': 42, 'digest': 'sha256:' + 'a'*64}
        draft = {'tag_name': plan.tag, 'draft': True, 'prerelease': False, 'assets': [asset]}
        published = {'tag_name': plan.tag, 'draft': False, 'prerelease': True, 'assets': [asset]}
        notes = 'Merge pull request #2 from x/y\n\nfix: two'
        # Already published with the same verified asset: nothing to do.
        with patch.object(release, 'existing_release', return_value=published), \
             patch.object(release, 'command') as call, patch.object(release, 'release_notes') as body:
            release.publish_release(plan, REPO, self.root, self.base)
            call.assert_not_called()
            body.assert_not_called()
        # No release, a missing asset, a starter or a second asset: refuse before any write.
        for wrong in (None, {'tag_name': plan.tag, 'draft': True, 'assets': []},
                      {'tag_name': plan.tag, 'draft': True, 'assets': [dict(asset, state='starter', size=0, digest=None)]},
                      {'tag_name': plan.tag, 'draft': True, 'assets': [asset, dict(asset, name='extra.jar')]},
                      {'tag_name': 'v9.9.9-alpha', 'draft': True, 'assets': [asset]}):
            with self.subTest(wrong=wrong):
                with patch.object(release, 'existing_release', return_value=wrong), patch.object(release, 'command') as call:
                    with self.assertRaises(release.ReleaseError):
                        release.publish_release(plan, REPO, self.root, self.base)
                    call.assert_not_called()
        # A draft is published as a pre-release carrying the released commits' own messages, then re-read.
        written = {}

        def edit(*args, **kwargs):
            written['args'] = args
            written['notes'] = Path(args[-1]).read_text()

        with patch.object(release, 'existing_release', side_effect=[draft, published]), \
             patch.object(release, 'release_anchor', return_value=self.base), \
             patch.object(release, 'release_notes', return_value=notes) as body, \
             patch.object(release, 'command', side_effect=edit):
            release.publish_release(plan, REPO, self.root, self.base)
            body.assert_called_once_with(self.root, self.base, self.base)
            self.assertEqual(('gh', 'release', 'edit', plan.tag, '--repo', REPO, '--draft=false', '--prerelease',
                              '--notes-file'), written['args'][:-1])
            self.assertEqual(notes, written['notes'])
        # An empty description writes nothing.
        with patch.object(release, 'existing_release', return_value=draft), \
             patch.object(release, 'release_anchor', return_value=self.base), \
             patch.object(release, 'release_notes', return_value=''), patch.object(release, 'command') as call:
            with self.assertRaises(release.ReleaseError):
                release.publish_release(plan, REPO, self.root, self.base)
            call.assert_not_called()
        # The post-write read must show a published pre-release with the same asset.
        for wrong in (draft, dict(published, prerelease=False), dict(published, assets=[]),
                      dict(published, assets=[dict(asset, digest='sha256:' + 'c'*64)]),
                      dict(published, assets=[dict(asset, size=7)]), None):
            with self.subTest(after=wrong):
                with patch.object(release, 'existing_release', side_effect=[draft, wrong]), \
                     patch.object(release, 'release_anchor', return_value=self.base), \
                     patch.object(release, 'release_notes', return_value=notes), \
                     patch.object(release, 'command'):
                    with self.assertRaises(release.ReleaseError):
                        release.publish_release(plan, REPO, self.root, self.base)

    def test_publish_mode_uses_the_landed_sha_and_never_moves_main(self):
        self.local_origin(self.sha)
        self.git('checkout', '-q', '--detach', self.base)
        self.git('update-ref', 'refs/remotes/origin/main', self.base)
        with patch.object(release.Path, 'cwd', return_value=self.root), \
             patch.object(release, 'publish_release') as publish:
            release.main(['publish', REPO, self.sha])
            publish.assert_called_once_with(release.Plan(self.sha, self.version), REPO, self.root, self.base)
            self.assertEqual(self.base, self.git('rev-parse', 'HEAD'))
            self.assertEqual(self.base, self.git('rev-parse', 'refs/remotes/origin/main'))


    def wait_clock(self):
        clock = [0.0]

        def monotonic():
            return clock[0]

        def sleep(seconds):
            clock[0] += seconds
            if clock[0] > 10 * release.STAGE_WAIT_SECONDS:
                raise AssertionError('the wait never ended')

        return clock, monotonic, sleep

    def test_a_rescue_re_run_gets_an_allowance_of_its_own(self):
        # A red staged attempt can spend the whole of its allowance, so the rescue it earns cannot be paid for out
        # of what is left of it: the re-run gets a fresh window and the wait ends a whole allowance later.
        clock, monotonic, sleep = self.wait_clock()

        def staged_run(*args, **kwargs):
            return {'run_attempt': 1 if clock[0] < release.STAGE_WAIT_SECONDS else 2}

        with patch.object(release, 'checked_build', lambda *a, **k: None), \
             patch.object(release, 'staged_build_run', staged_run), \
             patch.object(release.time, 'monotonic', monotonic), \
             patch.object(release.time, 'sleep', sleep):
            with self.assertRaises(release.ReleaseError) as raised:
                release.main(['wait', REPO, self.base, self.sha])

        self.assertIn('timed out', str(raised.exception))
        self.assertGreaterEqual(clock[0], 2 * release.STAGE_WAIT_SECONDS,
                                'the re-run got its own allowance after the red attempt spent its own')
        self.assertLess(clock[0], 2 * release.STAGE_WAIT_SECONDS + 2 * release.STAGE_WAIT_INTERVAL)

    def test_the_first_attempt_does_not_re_arm_the_wait(self):
        # Only a new attempt re-arms. A first attempt that is still going when its window ends is the timeout this
        # wait exists to report, not a reason to wait another window.
        clock, monotonic, sleep = self.wait_clock()
        reads = []

        def staged_run(*args, **kwargs):
            reads.append(clock[0])
            return {'run_attempt': 1}

        with patch.object(release, 'checked_build', lambda *a, **k: None), \
             patch.object(release, 'staged_build_run', staged_run), \
             patch.object(release.time, 'monotonic', monotonic), \
             patch.object(release.time, 'sleep', sleep):
            with self.assertRaises(release.ReleaseError) as raised:
                release.main(['wait', REPO, self.base, self.sha])

        self.assertIn('timed out', str(raised.exception))
        self.assertGreaterEqual(clock[0], release.STAGE_WAIT_SECONDS)
        self.assertLess(clock[0], release.STAGE_WAIT_SECONDS + 2 * release.STAGE_WAIT_INTERVAL)
        # One read of the staged run per poll, not two: the poll answers both questions from the run it fetched.
        self.assertEqual(int(clock[0] // release.STAGE_WAIT_INTERVAL) + 1, len(reads))

if __name__ == '__main__':
    unittest.main()
