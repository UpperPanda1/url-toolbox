"""Tests for gen_barcode_samples.py: the committed manifest and images match the generator's list."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_barcode_samples  # noqa: E402

SAMPLES_DIR = Path(__file__).resolve().parent.parent / "core/barcode/src/androidTest/assets/samples"


class ManifestTest(unittest.TestCase):
    def test_committed_manifest_matches_the_generator(self):
        lines = [l for l in (SAMPLES_DIR / "manifest.tsv").read_text(encoding="utf-8").splitlines() if not l.startswith("#")]
        self.assertEqual(gen_barcode_samples.manifest_lines(), lines)

    def test_every_listed_image_is_committed(self):
        for file, *_ in gen_barcode_samples.SAMPLES:
            self.assertTrue((SAMPLES_DIR / file).is_file(), file)

    def test_escapes_line_breaks_tabs_and_backslashes(self):
        row = [r for r in gen_barcode_samples.manifest_lines() if r.startswith("qr_vcard.png")][0]
        self.assertNotIn("\n", row)
        self.assertIn("\\r\\n", row)
        wifi = [r for r in gen_barcode_samples.manifest_lines() if r.startswith("qr_wifi.png")][0]
        self.assertIn("P:pa\\\\;ss", wifi)

    def test_formats_are_core_model_names(self):
        known = {"QR_CODE", "EAN_13", "EAN_8", "UPC_A", "CODE_128", "DATA_MATRIX"}
        self.assertTrue({s[1] for s in gen_barcode_samples.SAMPLES} <= known)


if __name__ == "__main__":
    unittest.main()
