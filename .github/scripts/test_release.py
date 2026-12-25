import hashlib
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from release import Plan, ReleaseError, publish, publish_action, verify_plan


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

    def test_resume_after_tag_or_empty_draft(self):
        self.assertEqual(('tag', 'draft', 'upload'), publish_action(self.plan, None, None, 'digest'))
        self.assertEqual(('draft', 'upload'), publish_action(self.plan, self.merge, None, 'digest'))
        draft = {'draft': True, 'assets': []}
        self.assertEqual(('upload',), publish_action(self.plan, self.merge, draft, 'digest'))
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, None, draft, 'digest')

    def test_retry_matches_existing_asset_without_overwriting(self):
        asset = {'state': 'uploaded', 'name': self.plan.asset, 'digest': 'digest'}
        draft = {'draft': True, 'assets': [asset]}
        self.assertEqual((), publish_action(self.plan, self.merge, draft, 'digest'))
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.merge, draft, 'other')
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.head, draft, 'digest')
        with self.assertRaises(ReleaseError):
            publish_action(self.plan, self.merge, {'draft': False, 'assets': []}, 'digest')


    def test_publisher_resumes_partial_draft_and_then_does_nothing(self):
        self.git('checkout', '-q', '--detach', self.merge)
        jar = self.root / 'CoWorld/build/libs' / self.plan.asset
        jar.parent.mkdir(parents=True)
        jar.write_bytes(b'synthetic jar bytes')
        digest = 'sha256:' + hashlib.sha256(jar.read_bytes()).hexdigest()
        tag = 'refs/tags/' + self.plan.tag
        release = {'tag_name': self.plan.tag, 'draft': True, 'assets': []}
        uploads = []

        def fixture(*args, cwd=None):
            if args == ('git', 'rev-parse', 'HEAD'):
                return self.git('rev-parse', 'HEAD')
            if args == ('git', 'ls-remote', 'origin', tag, tag + '^{}'):
                return f'{self.merge}\t{tag}'
            if args == ('gh', 'api', '--paginate', '--slurp', 'repos/fixture/project/releases?per_page=100'):
                return json.dumps([[release]])
            if args == ('gh', 'release', 'upload', self.plan.tag, str(jar), '--repo', 'fixture/project'):
                uploads.append(args)
                release['assets'].append({'name': self.plan.asset, 'state': 'uploaded', 'digest': digest})
                return ''
            self.fail(f'unexpected subprocess in fixture: {args}')

        with patch('release.command', side_effect=fixture):
            publish(self.plan, 'fixture/project', self.root)
            publish(self.plan, 'fixture/project', self.root)
        self.assertEqual(1, len(uploads))


if __name__ == '__main__':
    unittest.main()
