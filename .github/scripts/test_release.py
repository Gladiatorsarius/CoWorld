import hashlib
import json
import os
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from release import (LEGACY, REQUIRED_JOBS, Plan, ReleaseError, main, next_version, publish,
                     publish_action, release_anchor, verify_build, verify_open_plan, verify_plan)

DIGEST = 'sha256:' + 'a' * 64


class ReleaseTests(unittest.TestCase):
    def git(self, *args):
        return subprocess.check_output(['git', '-C', str(self.root), *args], text=True).strip()

    def setUp(self):
        scratch = tempfile.TemporaryDirectory()
        self.addCleanup(scratch.cleanup)
        self.root = Path(scratch.name)
        self.git('init', '-q', '-b', 'main')
        self.git('config', 'user.name', 'Fixture')
        self.git('config', 'user.email', 'fixture@example.invalid')
        props = self.root / 'CoWorld/gradle.properties'
        props.parent.mkdir()
        props.write_text('setting=yes\nversion=0.4.0-alpha\n')
        self.git('add', '.')
        self.git('commit', '-qm', 'fixture base')
        self.anchor = self.git('rev-parse', 'HEAD')
        baseline = patch('release.LEGACY', (LEGACY[0], self.anchor))
        baseline.start()
        self.addCleanup(baseline.stop)
        for name, value in (('remote_tag', self.anchor), ('existing_release', None)):
            fixture = patch(f'release.{name}', return_value=value)
            fixture.start()
            self.addCleanup(fixture.stop)
        self.git('commit', '--allow-empty', '-qm', 'fix: fix a fixture')
        self.base = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-qb', 'release/v0.4.1-alpha')
        props.write_text('setting=yes\nversion=0.4.1-alpha\n')
        self.git('commit', '-qam', 'chore(release): version bump')
        self.head = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-q', 'main')
        self.git('merge', '-q', '--no-ff', 'release/v0.4.1-alpha', '-m', 'merge release fixture')
        self.merge = self.git('rev-parse', 'HEAD')
        (self.root / 'later.txt').write_text('not part of this release')
        self.git('add', '.')
        self.git('commit', '-qm', 'later unrelated change')
        self.git('update-ref', 'refs/remotes/origin/main', 'HEAD')
        self.pr = {
            'number': 42, 'merged': True, 'merge_commit_sha': self.merge,
            'base': {'ref': 'main', 'repo': {'full_name': 'fixture/project'}},
            'head': {'ref': 'release/v0.4.1-alpha', 'sha': self.head,
                     'repo': {'full_name': 'fixture/project'}},
        }
        self.plan = Plan(self.merge, '0.4.1-alpha')

    def test_pins_merge_even_after_main_advances(self):
        self.assertEqual(self.plan, verify_plan(self.pr, 'fixture/project', 42, self.root))
        self.assertNotEqual(self.plan.commit, self.git('rev-parse', 'origin/main'))

    def test_rejects_nonmerged_and_wrong_head(self):
        with self.assertRaises(ReleaseError):
            verify_plan(dict(self.pr, merged=False), 'fixture/project', 42, self.root)
        with self.assertRaises(ReleaseError):
            verify_plan(dict(self.pr, head=dict(self.pr['head'], sha=self.merge)), 'fixture/project', 42, self.root)

    def test_rejects_branch_with_wrong_version(self):
        wrong = dict(self.pr, head=dict(self.pr['head'], ref='release/v0.4.9-alpha'))
        with self.assertRaises(ReleaseError):
            verify_plan(wrong, 'fixture/project', 42, self.root)

    def test_rejects_same_version_with_extra_change(self):
        self.git('checkout', '-q', '--detach', self.merge + '^1')
        self.git('checkout', '-qb', 'extra-fixture')
        (self.root / 'CoWorld/gradle.properties').write_text('setting=no\nversion=0.4.1-alpha\n')
        self.git('commit', '-qam', 'version and an unrelated setting')
        head = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-q', 'main')
        self.git('reset', '-q', '--hard', self.merge + '^1')
        self.git('merge', '-q', '--no-ff', head, '-m', 'not version-only')
        self.git('update-ref', 'refs/remotes/origin/main', 'HEAD')
        wrong = dict(self.pr, merge_commit_sha=self.git('rev-parse', 'HEAD'), head=dict(self.pr['head'], sha=head))
        with self.assertRaises(ReleaseError):
            verify_plan(wrong, 'fixture/project', 42, self.root)

    def test_rejects_wrong_repository_and_non_main_base(self):
        for base in ({'ref': 'dev', 'repo': {'full_name': 'fixture/project'}},
                     {'ref': 'main', 'repo': {'full_name': 'other/project'}}):
            with self.assertRaises(ReleaseError):
                verify_plan(dict(self.pr, base=base), 'fixture/project', 42, self.root)

    def test_version_patch_is_generated_by_ci_and_applies_unchanged(self):
        self.git('checkout', '-q', '--detach', self.base)
        with patch('release.Path.cwd', return_value=self.root), patch.dict(os.environ, {'GITHUB_OUTPUT': str(self.root / 'output')}):
            dest = self.root / 'plan'
            main(['plan', 'fixture/project', self.base, str(dest)])
        self.assertEqual({'base': self.base, 'version': '0.4.1-alpha', 'branch': 'release/v0.4.1-alpha',
                          'anchor': self.anchor}, json.loads((dest / 'plan.json').read_text()))
        self.git('apply', '--check', str(dest / 'version.patch'))
        self.git('apply', str(dest / 'version.patch'))
        self.assertEqual(self.git('show', f'{self.head}:CoWorld/gradle.properties') + '\n',
                         (self.root / 'CoWorld/gradle.properties').read_text())

    def test_non_bumping_and_strongest_first_parent_pr_title(self):
        self.git('checkout', '-q', '--detach', self.anchor)
        self.git('commit', '--allow-empty', '-qm', 'refactor: no bump')
        self.assertIsNone(next_version(self.root, self.anchor, 'HEAD'))
        self.git('commit', '--allow-empty', '-qm', 'Merge pull request #99', '-m', 'feat: PR title', '-m', 'BREAKING CHANGE: body ignored')
        self.assertEqual('0.5.0-alpha', next_version(self.root, self.anchor, 'HEAD'))
        self.git('commit', '--allow-empty', '-qm', 'feat!: breaking subject')
        self.assertEqual('1.0.0-alpha', next_version(self.root, self.anchor, 'HEAD'))

    def merge_with_advanced_base(self, title, ref=None):
        self.git('checkout', '-q', '--detach', self.base)
        self.git('commit', '--allow-empty', '-qm', title)
        self.git('merge', '-q', '--no-ff', ref or self.head, '-m', 'release merge')
        merge = self.git('rev-parse', 'HEAD')
        self.git('update-ref', 'refs/remotes/origin/main', merge)
        return merge

    def test_unrelated_advance_remains_valid_but_intervening_feature_fails(self):
        merge = self.merge_with_advanced_base('docs: unrelated')
        self.assertEqual(Plan(merge, self.plan.version), verify_plan(dict(self.pr, merge_commit_sha=merge), 'fixture/project', 42, self.root))
        merge = self.merge_with_advanced_base('feat: requires a minor bump')
        with self.assertRaisesRegex(ReleaseError, 'original and landed base'):
            verify_plan(dict(self.pr, merge_commit_sha=merge), 'fixture/project', 42, self.root)

    def test_arbitrary_higher_version_rejected_even_if_actual_base_now_calls_for_it(self):
        self.git('checkout', '-q', '--detach', self.base)
        (self.root / 'CoWorld/gradle.properties').write_text('setting=yes\nversion=0.5.0-alpha\n')
        self.git('commit', '-qam', 'unplanned higher version')
        head = self.git('rev-parse', 'HEAD')
        merge = self.merge_with_advanced_base('feat: requires the minor bump only after planning', head)
        wrong = dict(self.pr, merge_commit_sha=merge, head=dict(self.pr['head'], sha=head, ref='release/v0.5.0-alpha'))
        with self.assertRaisesRegex(ReleaseError, 'original and landed base'):
            verify_plan(wrong, 'fixture/project', 42, self.root)

    def test_tag_only_incomplete_or_wrong_asset_cannot_be_next_anchor(self):
        plan = self.plan
        uploaded = {'name': plan.asset, 'state': 'uploaded', 'digest': DIGEST, 'size': 42}
        self.assertEqual(self.anchor, release_anchor(self.root, self.base, 'fixture/project'))
        with patch('release.remote_tag', return_value=self.merge):
            for state in (None, [], [dict(uploaded, state='starter', size=0, digest=None)],
                          [dict(uploaded, name='wrong.jar')], [uploaded, uploaded]):
                release = None if state is None else {'tag_name': plan.tag, 'draft': True, 'assets': state}
                with patch('release.existing_release', return_value=release), self.assertRaises(ReleaseError):
                    release_anchor(self.root, self.merge, 'fixture/project')
            complete = {'tag_name': plan.tag, 'draft': True, 'assets': [uploaded]}
            with patch('release.existing_release', return_value=complete):
                self.assertEqual(self.merge, release_anchor(self.root, self.merge, 'fixture/project'))
        with patch('release.remote_tag', return_value=self.base), self.assertRaises(ReleaseError):
            release_anchor(self.root, self.base, 'fixture/project')

    def test_nonlegacy_anchor_rejects_tag_on_a_later_same_version_commit_or_direct_bump(self):
        plan = self.plan
        complete = {'tag_name': plan.tag, 'draft': False,
                    'assets': [{'name': plan.asset, 'state': 'uploaded', 'digest': DIGEST, 'size': 42}]}
        with patch('release.existing_release', return_value=complete):
            for wrong_tip in ('origin/main', self.head):
                commit = self.git('rev-parse', wrong_tip)
                with patch('release.remote_tag', return_value=commit), self.assertRaisesRegex(ReleaseError, 'bump merge'):
                    release_anchor(self.root, commit, 'fixture/project')
            with patch('release.remote_tag', return_value=self.merge):
                self.assertEqual(self.merge, release_anchor(self.root, 'origin/main', 'fixture/project'))

    def test_open_release_requires_exact_fresh_main_base_and_the_generated_version(self):
        repo = 'fixture/project'
        self.git('checkout', '-q', '--detach', self.merge)
        args = (self.root, repo, repo, self.pr['head']['ref'], self.head, self.base)
        with patch('release.main_tip', return_value=self.base):
            self.assertEqual(self.plan, verify_open_plan(*args))
            with self.assertRaises(ReleaseError):
                verify_open_plan(self.root, repo, 'other/project', self.pr['head']['ref'], self.head, self.base)
        with patch('release.main_tip', return_value=self.merge), self.assertRaisesRegex(ReleaseError, 'main advanced'):
            verify_open_plan(*args)
        with patch('release.main_tip', side_effect=[self.base, self.merge]), self.assertRaisesRegex(ReleaseError, 'while'):
            verify_open_plan(*args)
        merge = self.merge_with_advanced_base('docs: same bump but stale base')
        advanced = self.git('rev-parse', merge + '^1')
        with patch('release.main_tip', return_value=advanced), self.assertRaisesRegex(ReleaseError, 'exact planned base'):
            verify_open_plan(*args[:-1], advanced)
        self.git('checkout', '-q', '--detach', self.base)
        (self.root / 'CoWorld/gradle.properties').write_text('setting=yes\nversion=0.5.0-alpha\n')
        self.git('commit', '-qam', 'unplanned bump')
        wrong_head = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-q', '--detach', self.base)
        self.git('merge', '-q', '--no-ff', wrong_head, '-m', 'simulated PR merge')
        with patch('release.main_tip', return_value=self.base), self.assertRaisesRegex(ReleaseError, 'CI-planned'):
            verify_open_plan(self.root, repo, repo, 'release/v0.5.0-alpha', wrong_head, self.base)

    def test_checked_revert_restores_anchor_and_replans_from_new_main(self):
        self.git('checkout', '-q', '--detach', self.base)
        self.git('commit', '--allow-empty', '-qm', 'feat: requires minor bump')
        self.git('merge', '-q', '--no-ff', self.head, '-m', 'stale release merge')
        stale = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-qb', 'revert-stale-fixture')
        self.git('revert', '--no-edit', '-m', '1', stale)
        revert = self.git('rev-parse', 'HEAD')
        self.git('checkout', '-q', '--detach', stale)
        self.git('merge', '-q', '--no-ff', revert, '-m', 'Merge pull request #43', '-m', 'revert: restore prior version')
        new_main = self.git('rev-parse', 'HEAD')
        anchor = release_anchor(self.root, new_main, 'fixture/project')
        self.assertEqual(self.anchor, anchor)
        self.assertEqual('0.5.0-alpha', next_version(self.root, anchor, new_main))

    def test_exact_main_push_and_same_attempt_required_for_every_job(self):
        run = {'id': 123, 'path': '.github/workflows/build.yml', 'event': 'push', 'head_branch': 'main',
               'head_sha': self.merge, 'status': 'completed', 'conclusion': 'success', 'run_attempt': 2}
        jobs = [{'name': name, 'head_sha': self.merge, 'run_id': 123, 'run_attempt': 2, 'status': 'completed',
                 'conclusion': 'success'} for name in sorted(REQUIRED_JOBS)]
        def check(candidate, names):
            with patch('release.api', side_effect=[[{'workflow_runs': [candidate]}], [{'jobs': names}]]) as api:
                verify_build('fixture/project', self.merge)
                self.assertIn(f'head_sha={self.merge}', api.call_args_list[0].args[-1])
                self.assertIn('runs/123/attempts/2/jobs', api.call_args_list[1].args[-1])
        check(run, jobs)
        for wrong in (dict(run, head_sha=self.head), dict(run, event='pull_request'), dict(run, conclusion='failure'),
                      dict(run, path='.github/workflows/other.yml')):
            with self.assertRaises(ReleaseError):
                check(wrong, jobs)
        for wrong_jobs in (jobs[:-1], jobs + jobs[:1], [dict(jobs[0], head_sha=self.head)] + jobs[1:],
                           [dict(jobs[0], run_attempt=1)] + jobs[1:], [dict(jobs[0], conclusion='skipped')] + jobs[1:]):
            with self.assertRaises(ReleaseError):
                check(run, wrong_jobs)

    def test_resume_after_tag_or_empty_draft(self):
        self.assertEqual(('tag', 'draft', 'upload'), publish_action(self.plan, None, None, DIGEST))
        self.assertEqual(('draft', 'upload'), publish_action(self.plan, self.merge, None, DIGEST))
        draft = {'tag_name': self.plan.tag, 'draft': True, 'assets': []}
        self.assertEqual(('upload',), publish_action(self.plan, self.merge, draft, DIGEST))
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, None, draft, DIGEST)

    def test_retry_matches_existing_asset_without_overwriting(self):
        asset = {'state': 'uploaded', 'name': self.plan.asset, 'digest': DIGEST, 'size': 42}
        draft = {'tag_name': self.plan.tag, 'draft': True, 'assets': [asset]}
        self.assertEqual((), publish_action(self.plan, self.merge, draft, DIGEST))
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.merge, draft, 'other')
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.head, draft, DIGEST)
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.merge, {'draft': False, 'assets': []}, DIGEST)


    def test_recover_only_the_single_matching_empty_starter(self):
        asset = {'name': self.plan.asset, 'id': 23, 'state': 'starter', 'size': 0, 'digest': None}
        release = {'tag_name': self.plan.tag, 'id': 12, 'draft': True, 'assets': [asset]}
        with self.assertRaisesRegex(ReleaseError, 'empty starter asset'):
            publish_action(self.plan, self.merge, release, DIGEST)
        for invalid in (dict(release, draft=False), dict(release, tag_name='wrong'), dict(release, assets=[asset, asset]),
                        *(dict(release, assets=[dict(asset, **change)]) for change in
                          ({'name': 'wrong'}, {'size': 1}, {'state': 'uploaded'}, {'digest': DIGEST}, {'id': '23'}))):
            with self.assertRaises(ReleaseError):
                publish_action(self.plan, self.merge, invalid, DIGEST)

    def test_publisher_stops_on_starter_then_resumes_after_external_cleanup(self):
        self.git('checkout', '-q', '--detach', self.merge)
        jar = self.root / 'CoWorld/build/libs' / self.plan.asset
        jar.parent.mkdir(parents=True)
        jar.write_bytes(b'synthetic jar bytes')
        digest = 'sha256:' + hashlib.sha256(jar.read_bytes()).hexdigest()
        tag = 'refs/tags/' + self.plan.tag
        release = {'tag_name': self.plan.tag, 'id': 42, 'draft': True, 'assets':
                   [{'name': self.plan.asset, 'id': 23, 'state': 'starter', 'size': 0, 'digest': None}]}
        writes = []

        def fixture(*args, cwd=None):
            if args == ('git', 'rev-parse', 'HEAD'):
                return self.git('rev-parse', 'HEAD')
            if args == ('git', 'ls-remote', 'origin', tag, tag + '^{}'):
                return f'{self.merge}\t{tag}'
            if args == ('gh', 'release', 'upload', self.plan.tag, str(jar), '--repo', 'fixture/project'):
                writes.append('upload')
                release['assets'].append({'name': self.plan.asset, 'state': 'uploaded', 'digest': digest, 'size': jar.stat().st_size})
                return ''
            self.fail(f'unexpected subprocess in fixture: {args}')

        with patch('release.command', side_effect=fixture), patch('release.remote_tag', return_value=self.merge):
            with patch('release.existing_release', return_value=release):
                with self.assertRaisesRegex(ReleaseError, 'empty starter asset'):
                    publish(self.plan, 'fixture/project', self.root)
                self.assertEqual([], writes)
                release['assets'].clear()  # Fixture for a maintainer's out-of-band cleanup.
                publish(self.plan, 'fixture/project', self.root)
                publish(self.plan, 'fixture/project', self.root)
        self.assertEqual(['upload'], writes)



if __name__ == '__main__':
    unittest.main()
