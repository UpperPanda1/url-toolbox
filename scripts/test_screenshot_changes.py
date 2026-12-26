"""Tests for screenshot_changes.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import json
import struct
import sys
import tempfile
import unittest
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import screenshot_changes  # noqa: E402

WHITE = (255, 255, 255, 255)


def png(rows: list[list[tuple[int, ...]]], filters: tuple[int, ...] = (0,)) -> bytes:
    """A small RGBA picture; each row is written with the next of [filters], as PNG encoders do."""
    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    raw, above = b"", bytes(len(rows[0]) * 4)
    for y, row in enumerate(rows):
        line, kind = bytes(v for pixel in row for v in pixel), filters[y % len(filters)]
        raw += bytes([kind]) + bytes(
            (v - screenshot_changes.predicted(kind, line[i - 4] if i > 3 else 0, above[i], above[i - 4] if i > 3 else 0)) % 256
            for i, v in enumerate(line)
        )
        above = line
    header = struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")


class ScreenshotChanges(unittest.TestCase):
    def test_every_way_png_writes_a_row_reads_the_same(self):
        rows = [[(x * 40, y * 30, (x * y) % 256, 255) for x in range(6)] for y in range(6)]
        for kind in range(5):
            self.assertEqual(screenshot_changes.pixels(png(rows))[2], screenshot_changes.pixels(png(rows, (kind,)))[2])

    def test_says_where_and_how_much(self):
        old = [[WHITE] * 5 for _ in range(4)]
        new = [row[:] for row in old]
        new[1][2], new[3][4] = (250, 255, 255, 255), (255, 200, 255, 255)
        self.assertEqual("2 of 20 pixels differ, by up to 55 of 255, within x 2-4, y 1-3",
                         screenshot_changes.difference(png(old), png(new)))

    def test_another_size_is_said_as_such(self):
        self.assertEqual("5x4 became 5x3", screenshot_changes.difference(png([[WHITE] * 5] * 4), png([[WHITE] * 5] * 3)))

    def test_only_changed_pictures_are_listed(self):
        with tempfile.TemporaryDirectory() as d:
            results = Path(d) / "app/build/test-results/roborazzi/debug/results"
            results.mkdir(parents=True)
            (Path(d) / "a.png").write_bytes(png([[WHITE]]))
            (Path(d) / "b.png").write_bytes(png([[(0, 255, 255, 255)]]))
            for name, kind in (("1", "changed"), ("2", "unchanged")):
                (results / f"{name}.json").write_text(json.dumps(
                    {"type": kind, "golden_file_path": f"{d}/a.png", "actual_file_path": f"{d}/b.png"}))
            self.assertEqual(["a.png: 1 of 1 pixels differ, by up to 255 of 255, within x 0-0, y 0-0"],
                             screenshot_changes.changes(Path(d)))


if __name__ == "__main__":
    unittest.main()
