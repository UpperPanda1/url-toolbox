#!/usr/bin/env python3
"""F-Droid readiness checks for a built APK (docs/research/03-requirements.md FD-7, permissions).

Usage: check_apk.py APK [--allow-permission NAME ...]

Fails (exit 1) when
  * the APK Signing Block holds AGP's "dependency info" entry (ID 0x504b4453), which F-Droid
    cannot verify and rejects ("found extra signing block"); or
  * the APK asks for a permission outside the allow-list. Permissions the app defines for itself
    (named after its own package, e.g. androidx's DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) are allowed.

Permissions are read with `aapt2 dump permissions` (build-tools on PATH or under $ANDROID_HOME).
"""
from __future__ import annotations

import argparse
import glob
import os
import re
import shutil
import struct
import subprocess
import sys

DEPENDENCY_INFO_BLOCK_ID = 0x504B4453
DEFAULT_ALLOWED = {"android.permission.INTERNET"}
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
    print(f"OK: no dependency-info block; permissions: {', '.join(sorted(perms)) or 'none'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
