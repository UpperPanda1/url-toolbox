#!/usr/bin/env python3
"""F-Droid readiness checks for a built APK (docs/research/03-requirements.md FD-7, permissions).

Usage: check_apk.py APK [--allow-permission NAME ...]

Fails (exit 1) when
  * the APK Signing Block holds AGP's "dependency info" entry (ID 0x504b4453), which F-Droid
    cannot verify and rejects ("found extra signing block"); or
  * the APK asks for a permission outside the allow-list. Permissions the app defines for itself
    (named after its own package, e.g. androidx's DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) are allowed; or
  * a native library (lib/**/*.so) would not load on a device with 16 KB memory pages: it is
    compressed, its data doesn't start at a 16 KB offset in the zip, or one of its ELF LOAD segments
    is aligned to less than 16 KB (Android's 16 KB page-size requirement).

Permissions are read with `aapt2 dump permissions` (build-tools on PATH or under $ANDROID_HOME).
"""
from __future__ import annotations

import argparse
import glob
import os
import re
import shutil
import io
import struct
import subprocess
import sys
import zipfile

DEPENDENCY_INFO_BLOCK_ID = 0x504B4453
DEFAULT_ALLOWED = {"android.permission.INTERNET", "android.permission.CAMERA"}
_MAGIC = b"APK Sig Block 42"


def signing_block_ids(apk: bytes) -> list[int]:
    """IDs of the entries in the APK Signing Block, or [] when the APK has none (unsigned)."""
    eocd = apk.rfind(b"PK\x05\x06")
    if eocd < 0 or eocd + 22 > len(apk):
        raise ValueError("not a ZIP/APK: no end-of-central-directory record")
    cd_offset = struct.unpack_from("<I", apk, eocd + 16)[0]
    if cd_offset < 24 or apk[cd_offset - 16:cd_offset] != _MAGIC:
        return []
    block_size = struct.unpack_from("<Q", apk, cd_offset - 24)[0]
    start = cd_offset - block_size - 8
    if start < 0 or struct.unpack_from("<Q", apk, start)[0] != block_size:
        raise ValueError("corrupt APK Signing Block (size fields disagree)")
    ids = []
    pos, end = start + 8, cd_offset - 24
    while pos < end:
        length = struct.unpack_from("<Q", apk, pos)[0]
        if length < 4 or pos + 8 + length > end:
            raise ValueError("corrupt APK Signing Block (bad pair length)")
        ids.append(struct.unpack_from("<I", apk, pos + 8)[0])
        pos += 8 + length
    return ids


PAGE_16K = 16384
_PT_LOAD = 1


def _load_alignments(elf: bytes) -> list[int] | None:
    """p_align of every PT_LOAD program header, or None when `elf` isn't a little-endian ELF."""
    if len(elf) < 52 or elf[:4] != b"\x7fELF" or elf[5] != 1:
        return None
    if elf[4] == 2:  # ELF64
        phoff, = struct.unpack_from("<Q", elf, 32)
        phentsize, phnum = struct.unpack_from("<HH", elf, 54)
        fmt, type_at, align_at = "<Q", 0, 48
    elif elf[4] == 1:  # ELF32
        phoff, = struct.unpack_from("<I", elf, 28)
        phentsize, phnum = struct.unpack_from("<HH", elf, 42)
        fmt, type_at, align_at = "<I", 0, 28
    else:
        return None
    aligns = []
    for i in range(phnum):
        base = phoff + i * phentsize
        if base + phentsize > len(elf):
            return None
        if struct.unpack_from("<I", elf, base + type_at)[0] == _PT_LOAD:
            aligns.append(struct.unpack_from(fmt, elf, base + align_at)[0])
    return aligns


def native_lib_problems(apk: bytes) -> list[str]:
    """Reasons each lib/**/*.so in the APK would fail to load with 16 KB pages; [] when all are fine."""
    problems = []
    with zipfile.ZipFile(io.BytesIO(apk)) as z:
        for info in z.infolist():
            name = info.filename
            if not (name.startswith("lib/") and name.endswith(".so")):
                continue
            if info.compress_type != zipfile.ZIP_STORED:
                problems.append(f"{name}: compressed (native libraries must be stored)")
                continue
            local = info.header_offset
            name_len, extra_len = struct.unpack_from("<HH", apk, local + 26)
            data_offset = local + 30 + name_len + extra_len
            if data_offset % PAGE_16K:
                problems.append(f"{name}: data not at a 16 KB offset in the zip ({data_offset})")
            aligns = _load_alignments(z.read(info))
            if aligns is None:
                problems.append(f"{name}: not an ELF shared object")
                continue
            for align in aligns:
                if align < PAGE_16K:
                    problems.append(f"{name}: LOAD segment aligned to {align:#x}, below 16 KB")
    return problems


def parse_uses_permissions(aapt2_output: str) -> set[str]:
    """Names from `uses-permission: name='…'` lines of `aapt2 dump permissions`."""
    return set(re.findall(r"^uses-permission: name='([^']+)'", aapt2_output, re.MULTILINE))


def parse_package(aapt2_output: str) -> str | None:
    m = re.search(r"^package: (\S+)", aapt2_output, re.MULTILINE)
    return m.group(1) if m else None


def disallowed(perms: set[str], allow: set[str], own_package: str | None = None) -> set[str]:
    """Permissions not in `allow` and not defined under the app's own package name."""
    own_prefix = f"{own_package}." if own_package else None
    return {p for p in perms if p not in allow and not (own_prefix and p.startswith(own_prefix))}


def _aapt2() -> str:
    found = shutil.which("aapt2")
    if found:
        return found
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    candidates = sorted(glob.glob(os.path.join(home, "build-tools", "*", "aapt2")))
    if not candidates:
        sys.exit("aapt2 not found: put build-tools on PATH or set ANDROID_HOME")
    return candidates[-1]


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("apk")
    parser.add_argument("--allow-permission", action="append", default=[])
    args = parser.parse_args(argv)

    with open(args.apk, "rb") as f:
        data = f.read()
    problems = []
    ids = signing_block_ids(data)
    if DEPENDENCY_INFO_BLOCK_ID in ids:
        problems.append("APK Signing Block contains AGP dependency info (set dependenciesInfo.includeInApk = false)")

    problems.extend(native_lib_problems(data))

    out = subprocess.run([_aapt2(), "dump", "permissions", args.apk],
                         check=True, capture_output=True, text=True).stdout
    perms = parse_uses_permissions(out)
    extra = disallowed(perms, DEFAULT_ALLOWED | set(args.allow_permission), parse_package(out))
    if extra:
        problems.append("permissions outside the allow-list: " + ", ".join(sorted(extra)))

    if problems:
        for p in problems:
            print(f"FAIL: {p}")
        return 1
    libs = sum(1 for n in zipfile.ZipFile(io.BytesIO(data)).namelist() if n.startswith("lib/") and n.endswith(".so"))
    print(f"OK: no dependency-info block; {libs} native libraries 16 KB-ready; "
          f"permissions: {', '.join(sorted(perms)) or 'none'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
