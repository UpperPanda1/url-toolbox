"""Tests for gen_tlds.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_tlds  # noqa: E402

SAMPLE = """// header comment
// ===BEGIN ICANN DOMAINS===
com
// a comment
co.uk
uk
*.ck
!www.ck
рф
// ===END ICANN DOMAINS===
// ===BEGIN PRIVATE DOMAINS===
github.io
blogspot.com
// ===END PRIVATE DOMAINS===
"""


class GenTldsTest(unittest.TestCase):
    def test_icannTlds_takesLastLabelOfIcannRulesOnly(self):
        self.assertEqual(gen_tlds.icann_tlds(SAMPLE), ["ck", "com", "uk", "xn--p1ai"])

    def test_icannTlds_privateSectionIgnored(self):
        self.assertNotIn("io", gen_tlds.icann_tlds(SAMPLE))


if __name__ == "__main__":
    unittest.main()
