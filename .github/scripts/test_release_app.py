import copy
import os
import subprocess
import tempfile
import unittest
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

    def test_requires_same_stage_run_attempt_exact_sha_and_app_actor(self):
        run = {'id': 19, 'run_attempt': 2, 'conclusion': 'success', 'status': 'completed', 'head_sha': self.sha,
               'head_branch': release.stage_ref(self.base), 'head_repository': {'full_name': REPO}, 'event': 'push',
               'path': '.github/workflows/build.yml', 'actor': {'login': release.BOT_LOGIN, 'id': release.BOT_ID}}
        jobs = [{'name': job, 'head_sha': self.sha, 'run_id': 19, 'run_attempt': 2, 'status': 'completed',
                 'conclusion': 'success'} for job in sorted(release.REQUIRED_JOBS)]

        artifact = {'id': 17, 'name': 'Release-candidate-2', 'digest': 'sha256:' + 'b'*64, 'size_in_bytes': 42,
                    'expired': False, 'workflow_run': {'id': 19, 'repository_id': release.REPO_ID,
                    'head_repository_id': release.REPO_ID, 'head_branch': release.stage_ref(self.base), 'head_sha': self.sha}}

        def invoke(runs, run_jobs, artifacts=None):
            fixtures = [[{'workflow_runs': runs}], [{'jobs': run_jobs}], [{'artifacts': [artifact] if artifacts is None else artifacts}]]
            with patch.object(release, 'api', side_effect=fixtures):
                return release.stage_build(REPO, self.base, self.sha)

        self.assertEqual(release.CheckedArtifact(19, 2, 17, artifact['digest'], 42), invoke([run], jobs))
        for wrong in (dict(run, actor={'login': 'other', 'id': 5}), dict(run, event='workflow_dispatch'),
                      dict(run, head_sha=self.base), dict(run, head_repository={'full_name': 'other/repo'})):
            self.assertIsNone(invoke([wrong], jobs))
        for wrong in (jobs[:-1], jobs + jobs[:1], [dict(jobs[0], run_attempt=1)] + jobs[1:],
                      [dict(jobs[0], head_sha=self.base)] + jobs[1:], [dict(jobs[0], conclusion='skipped')] + jobs[1:]):
            with self.assertRaises(release.ReleaseError):
                invoke([run], wrong)

        for wrong in ([], [artifact, artifact], [dict(artifact, name='Release-candidate-1')],
                      [dict(artifact, expired=True)], [dict(artifact, digest=None)], [dict(artifact, size_in_bytes=0)],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], id=8))],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], head_sha=self.base))],
                      [dict(artifact, workflow_run=dict(artifact['workflow_run'], head_repository_id=1))]):
            with self.assertRaises(release.ReleaseError):
                invoke([run], jobs, wrong)

    def test_landing_refuses_advanced_main_and_never_rebases_or_pushes_wrong_sha(self):
        args = ['land', REPO, self.base, self.sha, self.version]
        with patch.object(release.Path, 'cwd', return_value=self.root), patch.object(release, 'push') as push, \
             patch.object(release, 'stage_build', return_value=release.CheckedArtifact(1, 1, 1, 'sha256:' + 'a'*64, 42)), \
             patch.object(release, 'require_main_rules'), patch.object(release, 'send_output'):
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

    def test_ordinary_draft_must_keep_landing_receipt_but_explicit_recovery_can_use_new_attempt(self):
        self.git('update-ref', 'refs/remotes/origin/main', self.sha)
        old = release.CheckedArtifact(1, 1, 2, 'sha256:' + 'a'*64, 42)
        new = release.CheckedArtifact(1, 2, 3, 'sha256:' + 'b'*64, 43)
        receipt = release.json.dumps({'commit': self.sha, **release.asdict(old)})
        with patch.object(release.Path, 'cwd', return_value=self.root), patch.dict(os.environ, {'LANDING_RECEIPT': receipt}),              patch.object(release, 'publish') as draft:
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


if __name__ == '__main__':
    unittest.main()
