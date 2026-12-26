#!/usr/bin/env python3
"""Finds Java and Android APIs in the pure-Kotlin modules that the oldest supported Android doesn't have.

Usage: check_min_api.py [ROOT]   (after the modules are compiled; needs the Android SDK)

Android Lint's NewApi check only looks at Android modules. The pure JVM ones (the link engine, the network
client, the parsers) are compiled and tested against JDK 21, where a method that Android got years later
works, so such a call passes every test and then stops the app with a NoSuchMethodError on an older phone.
R8 fills in only a few of these gaps. This reads the references in the compiled classes and looks each up in the
SDK's own api-versions.xml. It doesn't see calls that libraries make, or that go through a class of our own that
extends a Java one; the engine's test on an Android 8 emulator covers part of that.
"""
from __future__ import annotations

import os
import re
import struct
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TESTS_ONLY = "testing"  # core/testing never ships
JVM_PLUGIN = "libs.plugins.urltoolbox.jvm.library"
SDK_CONFIG = "build-logic/convention/src/main/kotlin/io/github/upperpanda1/urltoolbox/buildlogic/AndroidConfig.kt"
_CHECKED = ("java/", "javax/", "android/")
# What the Kotlin compiler writes for `when`, lambdas and string templates; D8 replaces it for older versions.
_REPLACED = {
    "java/lang/runtime/SwitchBootstraps",
    *(f"java/lang/invoke/{name}" for name in (
        "CallSite", "LambdaMetafactory", "MethodHandle", "MethodHandles", "MethodHandles$Lookup", "MethodType",
        "StringConcatFactory",
    )),
}

# Sizes of the constant pool entries that aren't read here (JVM specification, 4.4).
_SKIP = {3: 4, 4: 4, 5: 8, 6: 8, 8: 2, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}


def references(class_file: bytes) -> set[tuple[str, str]]:
    """(class, member) for each class, field and method a class file names; member is "" for the class itself."""
    if class_file[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a class file")
    count = struct.unpack_from(">H", class_file, 8)[0]
    text: dict[int, str] = {}
    classes: dict[int, int] = {}
    names: dict[int, tuple[int, int]] = {}
    members: list[tuple[int, int]] = []
    pos, index = 10, 1
    while index < count:
        tag = class_file[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from(">H", class_file, pos)[0]
            text[index] = class_file[pos + 2:pos + 2 + length].decode("utf-8", "replace")
            pos += 2 + length
        elif tag == 7:
            classes[index] = struct.unpack_from(">H", class_file, pos)[0]
            pos += 2
        elif tag in (9, 10, 11):
            members.append(struct.unpack_from(">HH", class_file, pos))
            pos += 4
        elif tag == 12:
            names[index] = struct.unpack_from(">HH", class_file, pos)
            pos += 4
        else:
            pos += _SKIP[tag]
        index += 2 if tag in (5, 6) else 1  # long and double take two places
    found = {(text[name], "") for name in classes.values()}
    for owner, name_and_type in members:
        name, descriptor = (text[i] for i in names[name_and_type])
        found.add((text[classes[owner]], name + descriptor if descriptor.startswith("(") else name))
    return found


class ApiVersions:
    """The SDK's record of the Android version that brought each class and member."""

    def __init__(self, xml: ET.Element) -> None:
        self._classes = {}
        for c in xml.iter("class"):
            since = _level(c, 1)
            members = {m.get("name"): _level(m, since) for m in c if m.tag in ("method", "field")}
            parents = [(p.get("name"), _level(p, since)) for p in c if p.tag in ("extends", "implements")]
            self._classes[c.get("name")] = (since, members, parents)

    def since(self, owner: str, member: str) -> int | None:
        """The first version that has it, itself or from a parent; None when the SDK doesn't list it."""
        if owner not in self._classes:
            return None
        since, members, parents = self._classes[owner]
        if not member:
            return since
        found = [members[member]] if member in members else []
        for parent, joined in parents:
            inherited = self.since(parent, member)
            if inherited is not None:
                found.append(max(inherited, joined, since))
        return min(found, default=None)


def _level(element: ET.Element, otherwise: int) -> int:
    since = element.get("since")
    return int(since.split(".")[0]) if since else otherwise


def too_new(class_file: bytes, versions: ApiVersions, oldest: int) -> list[str]:
    """What [class_file] uses that Android [oldest] lacks: "33 java/io/X.y()Z", or "no ..." when it never came."""
    found = []
    for owner, member in sorted(references(class_file)):
        if not owner.startswith(_CHECKED) or owner in _REPLACED:
            continue
        since = versions.since(owner, member)
        if since is None or since > oldest:
            found.append(f"{since or 'no'} {owner}" + (f".{member}" if member else ""))
    return found


def main(argv: list[str]) -> int:
    root = Path(argv[1] if len(argv) > 1 else ".").resolve()
    config = (root / SDK_CONFIG).read_text()
    oldest = _setting(config, "MIN")
    modules = [
        f.parent for f in sorted(root.glob("core/*/build.gradle.kts"))
        if JVM_PLUGIN in f.read_text() and f.parent.name != TESTS_ONLY
    ]
    known = api_list(_sdk(root), config)
    if not modules or not known:
        print("FAIL: found no pure-Kotlin module, or no api-versions.xml of the Android version the app is built with")
        return 1
    versions = ApiVersions(ET.parse(known).getroot())
    checked, problems = 0, []
    for module in modules:
        files = sorted((module / "build/classes/kotlin/main").rglob("*.class"))
        if not files:
            problems.append(f"{module.relative_to(root)}: not compiled, so not checked")
        for file in files:
            checked += 1
            problems += [f"{file.relative_to(root)}: Android {api}" for api in too_new(file.read_bytes(), versions, oldest)]
    for problem in problems:
        print(f"FAIL: {problem}")
    if problems:
        return 1
    print(f"OK: {checked} classes of {len(modules)} pure-Kotlin modules use nothing newer than API {oldest} "
          f"(by the list of {known.parts[-3]})")
    return 0


def api_list(sdk: Path, config: str) -> Path | None:
    """The API list of the platform the app is compiled with. Others may be installed, and their lists
    differ: one on GitHub's machine lacks StringBuilder.setLength, which Android always had."""
    version = f"android-{_setting(config, 'COMPILE_MAJOR')}.{_setting(config, 'COMPILE_MINOR')}"
    known = sdk / "platforms" / version / "data" / "api-versions.xml"
    return known if known.exists() else None


def _setting(config: str, name: str) -> int:
    return int(re.search(rf"\b{name} = (\d+)", config).group(1))


def _sdk(root: Path) -> Path:
    if os.environ.get("ANDROID_HOME"):
        return Path(os.environ["ANDROID_HOME"])
    local = root / "local.properties"
    found = re.search(r"^sdk\.dir=(.+)$", local.read_text(), re.M) if local.exists() else None
    return Path(found.group(1).strip()) if found else Path("/nonexistent")


if __name__ == "__main__":
    sys.exit(main(sys.argv))
