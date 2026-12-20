"""Tests for check_apk.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import io
import struct
import sys
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_apk  # noqa: E402

V2_SIGNATURE = 0x7109871A
DEPENDENCY_INFO = 0x504B4453


def make_zip() -> bytes:
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        z.writestr("AndroidManifest.xml", b"x")
        z.writestr("classes.dex", b"y")
    return buf.getvalue()


def with_signing_block(apk: bytes, ids: list[int]) -> bytes:
    """Insert an APK Signing Block holding one pair per id before the central directory."""
    eocd = apk.rfind(b"PK\x05\x06")
    cd_offset = struct.unpack_from("<I", apk, eocd + 16)[0]
    pairs = b"".join(struct.pack("<QI", 4 + 3, i) + b"abc" for i in ids)
    size = len(pairs) + 8 + 16
    block = struct.pack("<Q", size) + pairs + struct.pack("<Q", size) + b"APK Sig Block 42"
    out = bytearray(apk[:cd_offset] + block + apk[cd_offset:])
    new_eocd = eocd + len(block)
    struct.pack_into("<I", out, new_eocd + 16, cd_offset + len(block))
    return bytes(out)


class SigningBlockTest(unittest.TestCase):
    def test_signing_block_ids_detects_dependency_info(self):
        apk = with_signing_block(make_zip(), [V2_SIGNATURE, DEPENDENCY_INFO])
        self.assertIn(DEPENDENCY_INFO, check_apk.signing_block_ids(apk))

    def test_signing_block_ids_without_dependency_info(self):
        apk = with_signing_block(make_zip(), [V2_SIGNATURE])
        self.assertEqual([V2_SIGNATURE], check_apk.signing_block_ids(apk))

    def test_unsigned_apk_has_no_block(self):
        self.assertEqual([], check_apk.signing_block_ids(make_zip()))

    def test_not_a_zip_raises(self):
        with self.assertRaises(ValueError):
            check_apk.signing_block_ids(b"definitely not an apk")


class PermissionsTest(unittest.TestCase):
    def test_disallowed_permissions(self):
        self.assertEqual(
            {"android.permission.CAMERA"},
            check_apk.disallowed(
                {"android.permission.INTERNET", "android.permission.CAMERA"},
                allow={"android.permission.INTERNET"},
            ),
        )

    def test_own_package_permissions_allowed(self):
        self.assertEqual(
            set(),
            check_apk.disallowed(
                {"android.permission.INTERNET", "com.example.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},
                allow={"android.permission.INTERNET"},
                own_package="com.example.app",
            ),
        )

    def test_lookalike_package_prefix_not_allowed(self):
        self.assertEqual(
            {"com.example.application.X"},
            check_apk.disallowed({"com.example.application.X"}, allow=set(), own_package="com.example.app"),
        )

    def test_parse_aapt2_permissions(self):
        out = (
            "package: io.github.upperpanda1.urltoolbox\n"
            "uses-permission: name='android.permission.INTERNET'\n"
            "permission: io.github.upperpanda1.urltoolbox.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION\n"
            "uses-permission: name='io.github.upperpanda1.urltoolbox.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'\n"
        )
        self.assertEqual(
            {"android.permission.INTERNET",
             "io.github.upperpanda1.urltoolbox.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},
            check_apk.parse_uses_permissions(out),
        )


if __name__ == "__main__":
    unittest.main()
