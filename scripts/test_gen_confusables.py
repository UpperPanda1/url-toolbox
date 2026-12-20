"""Tests for gen_confusables.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_confusables  # noqa: E402

SAMPLE = """\ufeff# confusables.txt
# Version: 17.0.0
05AD ;\t0596 ;\tMA\t# ( ֭ → ֖ ) HEBREW ACCENT DEHI → HEBREW ACCENT TIPEHA
0430 ;\t0061 ;\tMA\t# ( а → a ) CYRILLIC SMALL LETTER A → LATIN SMALL LETTER A
0031 ;\t006C ;\tMA\t# ( 1 → l ) DIGIT ONE → LATIN SMALL LETTER L
006D ;\t0072 006E ;\tMA\t# ( m → rn )
2024 ;\t002E ;\tMA\t# ( ․ → . ) ONE DOT LEADER → FULL STOP
"""


class GenConfusablesTest(unittest.TestCase):
    def test_asciiMappings_keepsLetterAndDigitTargetsOnly(self):
        self.assertEqual(
            gen_confusables.ascii_mappings(SAMPLE),
            {0x0430: "a", 0x0031: "l", 0x006D: "rn"},
        )

    def test_versionOf_readsHeader(self):
        self.assertEqual(gen_confusables.version_of(SAMPLE), "17.0.0")


if __name__ == "__main__":
    unittest.main()
