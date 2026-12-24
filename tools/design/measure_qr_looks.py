#!/usr/bin/env python3
"""How well scanners read each look of a QR code (docs/design/ui-build-plan.md §7.4).

Draws real codes in every look, puts each picture through a made-up phone camera (tilt, turn, blur, uneven light,
noise, JPEG) and counts how many two independent readers still read: zxing-cpp, which the app ships, and OpenCV.
It ranks looks against each other. It says nothing about a real phone. Takes about a minute; the same pictures every run.

    pip install segno==1.6.6 zxing-cpp==3.2.2 opencv-python-headless numpy
    OPENCV_LOG_LEVEL=ERROR python3 tools/design/measure_qr_looks.py
"""
from concurrent.futures import ProcessPoolExecutor

import cv2
import numpy as np
import segno
import zxingcpp

QUIET = 4  # squares of white around the code
TEXTS = [
    "https://www.example.org/spring-recipes/lemon",
    "https://spoo.me/x7Kq2a",
    "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;",
    "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Lovelace;Ada;;;\r\nFN:Ada Lovelace\r\nORG:Analytical Engines\r\n"
    "TEL:+441234567890\r\nEMAIL:ada@example.org\r\nEND:VCARD\r\n",
]
BLACK, PLUM, PINK = "000000", "3B2A4F", "FF8FB8"
# name: small squares, corner squares, colour, light in each small square, (width, height) of a centre picture
LOOKS = {
    "Classic": ("full", "full", BLACK, None, None),
    "Candy": ("full", "step", PLUM, PINK, None),
    "Tiles": ("tile", "step", PLUM, None, None),
    "turned down: stepped squares": ("step", "full", BLACK, None, None),
    "turned down: berry": ("full", "step", "9B3E64", None, None),
    "turned down: green": ("full", "step", "1E6B54", None, None),
    "turned down: pink": ("full", "step", PINK, None, None),
    "turned down: centre picture": ("full", "full", BLACK, None, (13, 7)),
}
# camera pixels per square, blur (squares), noise, tilt, light at the darker side
CAMERA = {
    "close": (6, 0.25, 6, 0.10, 0.8),
    "far": (3.2, 0.35, 8, 0.10, 0.75),
    "very far": (2.4, 0.4, 8, 0.08, 0.75),
    "blurred": (5, 0.5, 8, 0.10, 0.7),
    "poor light": (4, 0.4, 14, 0.18, 0.45),
}
SHOTS = 20


def rgb(value: str) -> np.ndarray:
    return np.array([int(value[i : i + 2], 16) for i in (0, 2, 4)], float)


def draw(text: str, look: tuple, square: int) -> np.ndarray:
    """One square is `square` pixels on a 5 x 5 grid; below 5 pixels every look is plain."""
    small, corner, colour, light, centre = look
    code = segno.make_qr(text, error="h" if centre else "m", boost_error=False)
    m = np.array([[bool(v) for v in row] for row in code.matrix])
    n, step = len(m), square // 5
    side = (n + 2 * QUIET) * square
    out = np.full((side, side, 3), 255.0)

    def dark(y: int, x: int) -> bool:
        return 0 <= y < n and 0 <= x < n and m[y, x]

    for y, x in zip(*np.nonzero(m)):
        top, left = (y + QUIET) * square, (x + QUIET) * square
        cell = out[top : top + square, left : left + square]
        in_corner = (y < 7 and (x < 7 or x >= n - 7)) or (y >= n - 7 and x < 7)
        kind = corner if in_corner else small
        if step and kind == "tile":
            gap = max(1, square // 8)
            cell[gap:-gap, gap:-gap] = rgb(colour)
            continue
        cell[:] = rgb(colour)
        if step and kind == "step":
            for cy, cx in ((0, 0), (0, 1), (1, 0), (1, 1)):
                if not dark(y + 2 * cy - 1, x) and not dark(y, x + 2 * cx - 1):
                    ys = slice(square - step, square) if cy else slice(0, step)
                    xs = slice(square - step, square) if cx else slice(0, step)
                    cell[ys, xs] = 255
        if step and light and not in_corner:
            # Off the middle of the square on purpose: that is the point readers look at.
            cell[step : 2 * step, step : 2 * step] = rgb(light)
    if centre:
        w, h = (v * square for v in centre)
        top, left, rim = (side - h) // 2, (side - w) // 2, square // 2
        out[top : top + h, left : left + w] = 255
        out[top + rim : top + h - rim, left + rim : left + w - rim] = rgb(PINK)
    return out.astype(np.uint8)[:, :, ::-1].copy()


def photograph(picture: np.ndarray, square: int, camera: tuple, seed: int) -> np.ndarray:
    per_square, blur, noise, tilt, light = camera
    rng = np.random.default_rng(seed)
    side = picture.shape[0]
    shown = side / square * per_square
    size, turn = int(shown * 1.6) + 40, np.radians(rng.uniform(-25, 25))
    corners = []
    for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
        px, py = (s * shown / 2 * (1 + rng.uniform(-tilt, tilt)) for s in (sx, sy))
        corners.append(
            [size / 2 + px * np.cos(turn) - py * np.sin(turn), size / 2 + px * np.sin(turn) + py * np.cos(turn)]
        )
    warp = cv2.getPerspectiveTransform(np.float32([[0, 0], [side, 0], [side, side], [0, side]]), np.float32(corners))
    big = cv2.warpPerspective(picture, np.diag([4, 4, 1.0]) @ warp, (size * 4, size * 4), borderValue=(200, 205, 210))
    shot = cv2.resize(big, (size, size), interpolation=cv2.INTER_AREA).astype(float)
    shot = cv2.GaussianBlur(shot, (0, 0), blur * per_square) * np.linspace(1, light, size)[None, :, None]
    shot = np.clip(shot + rng.normal(0, noise, shot.shape), 0, 255).astype(np.uint8)
    return cv2.imdecode(cv2.imencode(".jpg", shot, [cv2.IMWRITE_JPEG_QUALITY, 80])[1], 1)


def app_reads(picture: np.ndarray, text: str) -> bool:
    return any(found.text == text for found in zxingcpp.read_barcodes(picture))


def other_reads(picture: np.ndarray, text: str) -> bool:
    try:
        return cv2.QRCodeDetector().detectAndDecode(picture)[0] == text
    except (cv2.error, UnicodeDecodeError):
        return False


def shots(job: tuple) -> tuple:
    name, camera, text = job
    picture = draw(TEXTS[text], LOOKS[name], 10)
    taken = [photograph(picture, 10, CAMERA[camera], 1000 * text + i) for i in range(SHOTS)]
    reads = [(app_reads(t, TEXTS[text]), other_reads(t, TEXTS[text])) for t in taken]
    return name, camera, sum(a for a, _ in reads), sum(b for _, b in reads)


def unread_clean(name: str) -> list:
    """Straight from the app, with no camera in between, every size must be read."""
    return [(name, t, s) for t in range(len(TEXTS)) for s in range(2, 25) if not app_reads(draw(TEXTS[t], LOOKS[name], s), TEXTS[t])]


def main() -> None:
    jobs = [(look, camera, text) for look in LOOKS for camera in CAMERA for text in range(len(TEXTS))]
    totals: dict = {}
    with ProcessPoolExecutor() as pool:
        for look, camera, app, other in pool.map(shots, jobs, chunksize=4):
            a, b = totals.get((look, camera), (0, 0))
            totals[look, camera] = (a + app, b + other)
        clean = [miss for misses in pool.map(unread_clean, ["Classic", "Candy", "Tiles"]) for miss in misses]
    taken = SHOTS * len(TEXTS)
    print(f"% read by zxing-cpp / OpenCV, {taken} pictures each")
    print(" " * 30 + "".join(f"{camera:>14}" for camera in CAMERA))
    for look in LOOKS:
        cells = [totals[look, camera] for camera in CAMERA]
        print(f"{look:30}" + "".join(f"{100 * a // taken:>8} /{100 * b // taken:>4}" for a, b in cells))
    print("clean pictures not read by zxing-cpp:", clean or "none")


if __name__ == "__main__":
    main()
