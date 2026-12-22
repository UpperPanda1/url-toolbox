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


PAGE = 16384


def elf64(aligns: list[int], machine: int = 183) -> bytes:
    """A minimal little-endian ELF64 shared object with one PT_LOAD program header per alignment."""
    phoff, phentsize = 64, 56
    header = (
        b"\x7fELF" + bytes([2, 1, 1]) + bytes(9)
        + struct.pack("<HHIQQQIHHHHHH", 3, machine, 1, 0, phoff, 0, 0, 64, phentsize, len(aligns), 64, 0, 0)
    )
    phdrs = b"".join(struct.pack("<IIQQQQQQ", 1, 5, 0, 0, 0, 16, 16, a) for a in aligns)
    return header + phdrs


def elf32(aligns: list[int]) -> bytes:
    """A minimal little-endian ELF32 shared object (armeabi-v7a, x86)."""
    phoff, phentsize = 52, 32
    header = (
        b"\x7fELF" + bytes([1, 1, 1]) + bytes(9)
        + struct.pack("<HHIIIIIHHHHHH", 3, 40, 1, 0, phoff, 0, 0, 52, phentsize, len(aligns), 40, 0, 0)
    )
    phdrs = b"".join(struct.pack("<IIIIIIII", 1, 0, 0, 0, 16, 16, 5, a) for a in aligns)
    return header + phdrs


def apk_with_libs(libs: dict[str, bytes], misalign: int = 0, compress: bool = False) -> bytes:
    """A zip whose lib/ entries start `misalign` bytes past a 16 KB boundary (0: aligned, as AGP writes them)."""
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        z.writestr("AndroidManifest.xml", b"x")
        for name, data in libs.items():
            info = zipfile.ZipInfo(name)
            info.compress_type = zipfile.ZIP_DEFLATED if compress else zipfile.ZIP_STORED
            header_end = buf.tell() + 30 + len(name.encode()) + 4
            pad = (misalign - header_end) % PAGE
            # An "extra" field of zeros (id 0xD935, AGP's own alignment id) pushes the data to the boundary.
            info.extra = struct.pack("<HH", 0xD935, pad) + bytes(pad)
            z.writestr(info, data)
    return buf.getvalue()


class NativeLibTest(unittest.TestCase):
    def test_aligned_stored_libs_pass(self):
        apk = apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE, PAGE]), "lib/x86/libb.so": elf32([PAGE])})
        self.assertEqual([], check_apk.native_lib_problems(apk))

    def test_lib_at_4k_offset_fails(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE])}, misalign=4096))
        self.assertTrue(any("not at a 16 KB offset" in p for p in problems), problems)

    def test_lib_one_byte_off_fails(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE])}, misalign=1))
        self.assertTrue(any("not at a 16 KB offset" in p for p in problems), problems)

    def test_compressed_lib_fails(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE])}, compress=True))
        self.assertTrue(any("compressed" in p for p in problems), problems)

    def test_4k_load_segment_fails_elf64(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE, 4096])}))
        self.assertTrue(any("LOAD segment aligned to 0x1000" in p for p in problems), problems)

    def test_4k_load_segment_fails_elf32(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/x86/libb.so": elf32([4096])}))
        self.assertTrue(any("LOAD segment aligned to 0x1000" in p for p in problems), problems)

    def test_exactly_16k_alignment_passes_and_larger_too(self):
        apk = apk_with_libs({"lib/arm64-v8a/liba.so": elf64([PAGE, 65536])})
        self.assertEqual([], check_apk.native_lib_problems(apk))

    def test_not_an_elf_fails(self):
        problems = check_apk.native_lib_problems(apk_with_libs({"lib/arm64-v8a/liba.so": b"nope"}))
        self.assertTrue(any("not an ELF" in p for p in problems), problems)

    def test_apk_without_native_libs_has_no_problems(self):
        self.assertEqual([], check_apk.native_lib_problems(make_zip()))

    def test_non_so_files_under_lib_are_ignored(self):
        apk = apk_with_libs({"lib/arm64-v8a/README": b"text"}, misalign=1)
        self.assertEqual([], check_apk.native_lib_problems(apk))


if __name__ == "__main__":
    unittest.main()
