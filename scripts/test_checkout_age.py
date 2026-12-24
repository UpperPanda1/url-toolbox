"""A session that starts on an old copy of the branch is told so, and nothing else is touched (handoff.md §8)."""

import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "checkout_age.sh"


class CheckoutAgeTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.origin = self.root / "origin"
        self.git(self.root, "init", "-q", "-b", "work", str(self.origin))
        self.commit(self.origin, 60)

    def git(self, where, *args):
        config = ("-c", "user.name=T", "-c", "user.email=t@example.org", "-c", "commit.gpgsign=false")
        done = subprocess.run(["git", *config, *args], cwd=where, capture_output=True, text=True, check=True)
        return done.stdout.strip()

    def commit(self, where, times):
        for i in range(times):
            self.git(where, "commit", "-q", "--allow-empty", "-m", f"{where.name} {i}")  # the name keeps two copies from making the same commit

    def clone(self, *args):
        self.git(self.root, "clone", "-q", *args, f"file://{self.origin}", "copy")
        return self.root / "copy"

    def run_in(self, where):
        return subprocess.run(["bash", str(SCRIPT), str(where)], capture_output=True, text=True, timeout=60)

    def test_upToDate_saysNothing(self):
        done = self.run_in(self.clone())
        self.assertEqual((done.returncode, done.stdout), (0, ""))

    def test_behind_saysHowFar_andMovesNothing(self):
        copy = self.clone()
        before = self.git(copy, "rev-parse", "HEAD")
        self.commit(self.origin, 3)
        done = self.run_in(copy)
        self.assertEqual(done.returncode, 0)
        self.assertIn("3 commits behind origin/work", done.stdout)
        self.assertIn("git merge --ff-only origin/work", done.stdout)
        self.assertEqual(self.git(copy, "rev-parse", "HEAD"), before)

    def test_shallowCopy_isCountedRight(self):
        """What happened: two copies of 50 commits each, which git called "ahead 50, behind 50"."""
        copy = self.clone("--depth", "5")
        self.commit(self.origin, 20)
        self.git(copy, "fetch", "-q", "--depth", "5", "origin", "+refs/heads/work:refs/remotes/origin/work")
        self.assertEqual(self.git(copy, "rev-list", "--count", "HEAD..origin/work"), "5")
        self.assertIn("20 commits behind origin/work", self.run_in(copy).stdout)

    def test_ownCommits_areMentioned(self):
        copy = self.clone()
        self.commit(copy, 2)
        self.commit(self.origin, 1)
        out = self.run_in(copy).stdout
        self.assertIn("1 commits behind origin/work", out)
        self.assertIn("2 commits of its own", out)
        self.assertNotIn("--ff-only", out)

    def test_onlyOwnCommits_saysNothing(self):
        copy = self.clone()
        self.commit(copy, 1)
        self.assertEqual(self.run_in(copy).stdout, "")

    def test_noNetwork_isReported_andIsNoFailure(self):
        copy = self.clone()
        self.git(copy, "remote", "set-url", "origin", str(self.root / "gone"))
        done = self.run_in(copy)
        self.assertEqual(done.returncode, 0)
        self.assertIn("couldn't ask origin", done.stdout)

    def test_detachedHead_isNoFailure(self):
        copy = self.clone()
        self.git(copy, "checkout", "-q", "--detach")
        done = self.run_in(copy)
        self.assertEqual((done.returncode, done.stdout), (0, ""))


if __name__ == "__main__":
    unittest.main()
