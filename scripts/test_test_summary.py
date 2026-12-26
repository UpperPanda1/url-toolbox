"""Tests for test_summary.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import io
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_summary  # noqa: E402


def write_result(root: Path, module: str, name: str, tests: int, failures=0, errors=0, skipped=0) -> None:
    folder = root / module / "build" / "test-results" / "testDebugUnitTest"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f"TEST-{name}.xml").write_text(
        f'<?xml version="1.0"?><testsuite name="{name}" tests="{tests}" failures="{failures}" '
        f'errors="{errors}" skipped="{skipped}"></testsuite>'
    )


class TestSummary(unittest.TestCase):
    def run_main(self, root: Path) -> tuple[int, str]:
        out = io.StringIO()
        with redirect_stdout(out):
            code = test_summary.main([str(root)])
        return code, out.getvalue().strip()

    def test_sums_two_files(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write_result(root, "app", "A", tests=3)
            write_result(root, "core/designsystem", "B", tests=2, skipped=1)
            code, out = self.run_main(root)
        self.assertEqual(code, 0)
        self.assertEqual(out, "tests=5 failures=0 errors=0 skipped=1")

    def test_failure_exits_nonzero(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write_result(root, "app", "A", tests=3, failures=1)
            code, out = self.run_main(root)
        self.assertEqual(code, 1)
        self.assertIn("failures=1", out)

    def test_a_failure_is_named_with_its_reason(self):
        with tempfile.TemporaryDirectory() as d:
            folder = Path(d) / "app/build/test-results/test"
            folder.mkdir(parents=True)
            (folder / "TEST-A.xml").write_text(
                '<testsuite name="A" tests="2" failures="1" errors="0" skipped="0"><testcase name="fine" classname="a.A"/>'
                '<testcase name="picture" classname="a.A"><failure message="a.png is changed.&#10;compare: b.png">'
                "java.lang.AssertionError\n at X</failure></testcase></testsuite>"
            )
            _, out = self.run_main(Path(d))
        self.assertIn("FAILED a.A.picture: a.png is changed. compare: b.png", out)
        self.assertNotIn("fine", out)

    def test_error_exits_nonzero(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write_result(root, "app", "A", tests=3, errors=2)
            code, _ = self.run_main(root)
        self.assertEqual(code, 1)

    def test_no_results_exits_nonzero(self):
        with tempfile.TemporaryDirectory() as d:
            code, out = self.run_main(Path(d))
        self.assertEqual(code, 1)
        self.assertEqual(out, "tests=0 failures=0 errors=0 skipped=0")

    def test_ignores_results_outside_build_folders(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write_result(root, "app", "A", tests=1)
            stray = root / "docs" / "TEST-stray.xml"
            stray.parent.mkdir()
            stray.write_text('<testsuite tests="99" failures="9" errors="0" skipped="0"/>')
            code, out = self.run_main(root)
        self.assertEqual(code, 0)
        self.assertEqual(out, "tests=1 failures=0 errors=0 skipped=0")


if __name__ == "__main__":
    unittest.main()
