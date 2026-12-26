#!/usr/bin/env python3
"""Says where the changed screenshots differ, for a log that can't show pictures.

Usage: screenshot_changes.py [ROOT]   (after a failed verifyRoborazziDebug)

Reads what Roborazzi noted for each picture and compares the ones it calls changed. A handful of pixels by a few
steps is a machine drawing an edge differently; a whole area is a change of the screen. Plain Python, because CI's
machines have no library for pictures.
"""
import json
import struct
import sys
import zlib
from pathlib import Path


def predicted(kind: int, left: int, up: int, corner: int) -> int:
    """What a PNG row filter expects a byte to be (PNG specification, 9.2)."""
    if kind == 1:
        return left
    if kind == 2:
        return up
    if kind == 3:
        return (left + up) // 2
    if kind == 4:
        guess = left + up - corner
        return min((left, up, corner), key=lambda v: abs(guess - v))
    return 0


def pixels(png: bytes) -> tuple[int, int, list[bytes], int]:
    """Width, height, rows and bytes per pixel of an 8-bit RGB or RGBA picture."""
    at, data = 8, b""
    while at < len(png):
        size, kind = struct.unpack(">I4s", png[at:at + 8])
        if kind == b"IHDR":
            width, height, depth, colour = struct.unpack(">IIBB", png[at + 8:at + 18])
        elif kind == b"IDAT":
            data += png[at + 8:at + 8 + size]
        at += size + 12
    if depth != 8 or colour not in (2, 6):
        raise ValueError(f"unexpected kind of PNG: {depth} bits, colour type {colour}")
    step = 3 if colour == 2 else 4
    raw, length, rows = zlib.decompress(data), width * step, []
    above = bytes(length)
    for y in range(height):
        start = y * (length + 1)
        kind, line = raw[start], bytearray(raw[start + 1:start + 1 + length])
        if kind:
            for i in range(length):
                before = i >= step
                line[i] = (line[i] + predicted(
                    kind, line[i - step] if before else 0, above[i], above[i - step] if before else 0)) & 255
        above = bytes(line)
        rows.append(above)
    return width, height, rows, step


def difference(old: bytes, new: bytes) -> str:
    width, height, was, step = pixels(old)
    new_width, new_height, now, new_step = pixels(new)
    if (width, height) != (new_width, new_height):
        return f"{width}x{height} became {new_width}x{new_height}"
    found = [
        (x, y, max(abs(a[x * step + c] - b[x * new_step + c]) for c in range(3)))
        for y, (a, b) in enumerate(zip(was, now)) if a != b
        for x in range(width) if a[x * step:x * step + 3] != b[x * new_step:x * new_step + 3]
    ]
    if not found:
        return "the same pixels"
    xs, ys, steps = zip(*found)
    return (f"{len(found)} of {width * height} pixels differ, by up to {max(steps)} of 255, "
            f"within x {min(xs)}-{max(xs)}, y {min(ys)}-{max(ys)}")


def changes(root: Path) -> list[str]:
    found = []
    for file in sorted(root.glob("**/build/test-results/roborazzi/*/results/*.json")):
        result = json.loads(file.read_text())
        if result.get("type") == "changed":
            golden, actual = Path(result["golden_file_path"]), Path(result["actual_file_path"])
            found.append(f"{golden.name}: {difference(golden.read_bytes(), actual.read_bytes())}")
    return found


if __name__ == "__main__":
    for change in changes(Path(sys.argv[1] if len(sys.argv) > 1 else ".")):
        print(change)
