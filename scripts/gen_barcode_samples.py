"""Generate the barcode images the instrumented decoder test reads (core/barcode/src/androidTest).

The JVM can't load zxing-cpp's native library, so decoding is tested on an emulator against these
pictures, each listed with its expected format and text in manifest.tsv. Run in a throw-away venv:

    python3 -m venv /tmp/samples && /tmp/samples/bin/pip install segno==1.6.6 python-barcode==0.16.1 pillow==13.0.0 zxing-cpp==3.2.2
    /tmp/samples/bin/python scripts/gen_barcode_samples.py core/barcode/src/androidTest/assets/samples

segno (BSD-3-Clause), python-barcode (MIT) and zxing-cpp's Python package (Apache-2.0) are design-time tools: nothing from
them ships in the app.
"""
from __future__ import annotations

import io
import os
import sys

# (file, format as core.model.BarcodeFormat, expected texts, kind, payload, options)
SAMPLES: list[tuple[str, str, list[str], str, str, dict]] = [
    ("qr_link.png", "QR_CODE", ["https://example.com/path?utm_source=x"], "qr", "https://example.com/path?utm_source=x", {}),
    ("qr_wifi.png", "QR_CODE", ["WIFI:S:Home;T:WPA;P:pa\\;ss;;"], "qr", "WIFI:S:Home;T:WPA;P:pa\\;ss;;", {}),
    ("qr_vcard.png", "QR_CODE",
     ["BEGIN:VCARD\r\nVERSION:3.0\r\nN:Owen;Sean;;;\r\nFN:Sean Owen\r\nTEL:+12125551212\r\nEND:VCARD\r\n"], "qr",
     "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Owen;Sean;;;\r\nFN:Sean Owen\r\nTEL:+12125551212\r\nEND:VCARD\r\n", {}),
    ("qr_utf8.png", "QR_CODE", ["Grüße, 漢字 ✓"], "qr", "Grüße, 漢字 ✓", {"eci": True}),
    ("qr_inverted.png", "QR_CODE", ["inverted"], "qr", "inverted", {"invert": True}),
    ("qr_tilted.png", "QR_CODE", ["tilted"], "qr", "tilted", {"rotate": 30}),
    ("two_codes.png", "QR_CODE", ["first", "second"], "two_qr", "first|second", {}),
    ("ean13.png", "EAN_13", ["4006381333931"], "ean13", "400638133393", {}),
    ("ean13_turned.png", "EAN_13", ["4006381333931"], "ean13", "400638133393", {"rotate": 90}),
    ("ean8.png", "EAN_8", ["73513537"], "ean8", "7351353", {}),
    ("upca.png", "UPC_A", ["036000291452"], "upca", "03600029145", {}),
    ("code128.png", "CODE_128", ["URL-TOOLBOX-128"], "code128", "URL-TOOLBOX-128", {}),
    # A made-up login key; its secret is the one every example of this format uses.
    ("qr_login_key.png", "QR_CODE", ["otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP"], "qr",
     "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP", {}),
    # What packages carry: fields with the mark that tills go by, which the reader writes with brackets.
    ("gs1_data_matrix.png", "DATA_MATRIX", ["(01)09506000134352(17)271231(10)ABC123"], "gs1",
     "(01)09506000134352(17)271231(10)ABC123", {}),
]


def manifest_lines() -> list[str]:
    """One line per expected code: file, format, text with escapes for tabs and line breaks."""
    rows = []
    for file, fmt, texts, *_ in SAMPLES:
        for text in texts:
            escaped = text.replace("\\", "\\\\").replace("\t", "\\t").replace("\r", "\\r").replace("\n", "\\n")
            rows.append(f"{file}\t{fmt}\t{escaped}")
    return rows


def _qr_image(text: str, eci: bool = False):
    import segno
    from PIL import Image

    buf = io.BytesIO()
    segno.make_qr(text, eci=eci, error="m").save(buf, kind="png", scale=8, border=4)
    return Image.open(io.BytesIO(buf.getvalue())).convert("L")


def _linear_image(kind: str, digits: str):
    import barcode
    from barcode.writer import ImageWriter

    code = barcode.get(kind, digits, writer=ImageWriter())
    return code.render({"module_width": 0.4, "module_height": 18.0, "quiet_zone": 6.0, "write_text": False}).convert("L")


def _gs1_image(text: str):
    import zxingcpp
    from PIL import Image

    code = zxingcpp.create_barcode(text, zxingcpp.BarcodeFormat.DataMatrix, gs1=True)
    return Image.fromarray(code.to_image(scale=8, add_quiet_zones=True)).convert("L")


def render(kind: str, payload: str, options: dict):
    from PIL import Image, ImageOps

    if kind == "qr":
        image = _qr_image(payload, options.get("eci", False))
    elif kind == "two_qr":
        a, b = (_qr_image(t) for t in payload.split("|"))
        image = Image.new("L", (a.width + b.width + 80, max(a.height, b.height)), 255)
        image.paste(a, (0, 0))
        image.paste(b, (a.width + 80, 0))
    elif kind == "gs1":
        image = _gs1_image(payload)
    else:
        image = _linear_image({"ean13": "ean13", "ean8": "ean8", "upca": "upca", "code128": "code128"}[kind], payload)
    if options.get("invert"):
        image = ImageOps.invert(image)
    if options.get("rotate"):
        image = image.rotate(options["rotate"], expand=True, fillcolor=255)
    return image


def main(out_dir: str) -> None:
    os.makedirs(out_dir, exist_ok=True)
    for file, _fmt, _texts, kind, payload, options in SAMPLES:
        render(kind, payload, options).save(os.path.join(out_dir, file), optimize=True)
    with open(os.path.join(out_dir, "manifest.tsv"), "w", encoding="utf-8", newline="\n") as out:
        out.write("# file\tformat\ttext (\\n, \\r, \\t, \\\\ escaped). Generated by scripts/gen_barcode_samples.py.\n")
        out.write("\n".join(manifest_lines()) + "\n")
    print(f"{len(SAMPLES)} images and manifest.tsv written to {out_dir}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
