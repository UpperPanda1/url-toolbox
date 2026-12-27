#!/usr/bin/env python3
"""Start the release build on an emulator and use it, the way a person would on the first day.

Why: the released app is not the one the tests run. R8 has renamed it and taken out what it believes is not needed, and
what it takes out by mistake only shows when that code runs (docs/reviews/2026-12-28-plan-review-m8.md, S1). Everything
here goes by the words on the screen, because nothing inside a release build can be asked.

Usage: start_release.py SIGNED_APK PICTURE_WITH_A_CODE FOLDER_FOR_PICTURES
Needs `adb` and one running emulator without anybody's data on it. Contacts no server. Exits 1 and says what was on the
screen when a step fails, when the app crashes, or when its process ended in between.
"""
from __future__ import annotations

import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

APP = "io.github.upperpanda1.urltoolbox"
LINK = "https://www.example.org/lemon"
SECONDS_TO_WAIT = 40


class Failed(Exception):
    """A step didn't end as it should."""


@dataclass(frozen=True)
class Node:
    words: str
    centre: tuple[int, int]


def read_window(dump: str) -> list[Node]:
    """What `uiautomator dump` says is on the screen. An answer without a window is an empty screen, not an error."""
    start = dump.find("<hierarchy")
    if start < 0:
        return []
    try:
        root = ET.fromstring(dump[start:dump.rfind(">") + 1])
    except ET.ParseError:
        return []
    nodes = []
    for node in root.iter("node"):
        left, top, right, bottom = (int(n) for n in re.findall(r"-?\d+", node.get("bounds", "[0,0][0,0]")))
        if right > left and bottom > top:
            centre = ((left + right) // 2, (top + bottom) // 2)
            nodes += [Node(words, centre) for words in (node.get("text"), node.get("content-desc")) if words]
    return nodes


def find(window: list[Node], words: str, part: bool = False) -> Node | None:
    if not part:
        return next((n for n in window if words == n.words), None)
    return min((n for n in window if words in n.words), key=lambda n: not n.words.startswith(words), default=None)


def our_crash(log: str) -> str:
    """The crash log from where it is about us: Java's names the process, native code's puts it between arrows."""
    ours = re.search(rf"Process: {re.escape(APP)}\b|>>> {re.escape(APP)} <<<", log)
    return log[ours.start():][:4000] if ours else ""


def has_camera(service: str) -> bool:
    """Whether the app holds the camera now, by the camera service's own words: its newest event about us, or its list."""
    if re.search(rf"Client package: {re.escape(APP)}\b", service, re.I):
        return True
    newest = re.search(rf"(\w+) device \S+ client for package {re.escape(APP)}\b", service)
    return bool(newest) and newest.group(1) == "CONNECT"


class Phone:
    def __init__(self, pause=time.sleep):
        self.pause = pause
        self.process = ""

    def adb(self, *args: str) -> str:
        if args[0] == "shell":  # joined and read once more by the phone's own shell
            args = ("shell", shlex.join(args[1:]))
        done = subprocess.run(["adb", *args], capture_output=True, timeout=180, check=False)
        return done.stdout.decode("utf-8", "replace")

    def window(self) -> list[Node]:
        # The old file goes first: a dump that fails must not show the screen of before.
        file = "/sdcard/window.xml"
        return read_window(self.adb("exec-out", f"rm -f {file}; uiautomator dump {file} > /dev/null 2>&1; cat {file}"))

    def check_alive(self) -> None:
        crash = our_crash(self.adb("logcat", "-b", "crash", "-d"))
        if crash:
            raise Failed(f"the app crashed:\n{crash}")

    def wait(self, *words: str, part: bool = False, seconds: int = SECONDS_TO_WAIT) -> Node:
        """Waits until any of [words] is on the screen."""
        window: list[Node] = []
        for _ in range(seconds // 2):
            window = self.window()
            found = next(filter(None, (find(window, w, part) for w in words)), None)
            if found:
                return found
            self.check_alive()
            self.pause(1)
        raise Failed(f"waited for {' or '.join(words)}, and the screen said: {[n.words for n in window]}")

    def reach(self, *words: str, part: bool = False) -> Node:
        """Finds [words], further down on the page if they aren't in sight."""
        before, higher = None, False
        for _ in range(12):
            window = self.window()
            found = next(filter(None, (find(window, w, part) for w in words)), None)
            if found:
                return found
            self.check_alive()
            higher = not higher if window == before else False
            before = window
            self.scroll(higher)
        return self.wait(*words, part=part, seconds=2)

    def tap(self, *words: str, part: bool = False) -> None:
        self.adb("shell", "input", "tap", *map(str, self.reach(*words, part=part).centre))
        self.pause(1)

    def scroll(self, higher: bool = False) -> None:
        """
        A third of the screen, slowly, so that nothing is passed over unseen; [higher] up where the first try moved nothing,
        as when the keyboard lies over the lower half.
        """
        width, height = map(int, re.findall(r"(\d+)x(\d+)", self.adb("shell", "wm", "size"))[-1])
        x, start, end = width // 2, height * (11 if higher else 15) // 20, height * (4 if higher else 8) // 20
        self.adb("shell", "input", "swipe", *map(str, (x, start, x, end, 800)))
        self.pause(1)

    def about(self) -> str:
        """For whoever reads a failure without having seen the screen."""
        keyboard = [line.strip() for line in self.adb("shell", "dumpsys", "input_method").splitlines() if "mInputShown" in line]
        return "\n".join([self.adb("shell", "wm", "size").strip(), *keyboard,
                          *(f"{node.centre} {node.words}" for node in self.window())])

    def picture(self, file: Path) -> None:
        """What a person would see now."""
        file.parent.mkdir(parents=True, exist_ok=True)
        with file.open("wb") as out:
            subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, timeout=60, check=False)

    def back(self) -> None:
        self.adb("shell", "input", "keyevent", "4")
        self.pause(1)

    def remember(self) -> None:
        self.process = self.adb("shell", "pidof", APP).strip()

    def still_the_same(self) -> None:
        self.check_alive()
        now = self.adb("shell", "pidof", APP).strip()
        if not now or now != self.process:
            raise Failed(f"the app ended in between (process {self.process or 'none'}, now {now or 'none'})")


def start(phone: Phone) -> None:
    phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")


def first_start(phone: Phone) -> None:
    start(phone)
    phone.wait("Allow camera")
    phone.remember()


def check_a_shared_link(phone: Phone) -> None:
    """The link engine with its rules and lists, by way of the share sheet's intent."""
    phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", "-a", "android.intent.action.SEND",
              "-t", "text/plain", "--es", "android.intent.extra.TEXT", f"{LINK}?utm_source=x")
    phone.wait("Looks okay")
    phone.wait("Cleaned (1 removed)")


def make_and_save_a_code(phone: Phone) -> None:
    """The encoder and the database."""
    phone.tap("Make QR code")
    phone.wait(f"QR code: {LINK}")
    phone.tap("Save to Library")
    phone.wait("Saved to Library")
    phone.tap("Library")
    phone.wait("Folders")
    phone.tap("www.example.org", part=True)
    phone.reach("Save picture")
    phone.back()
    phone.wait("Folders")


def export_and_import(phone: Phone) -> None:
    """The file with everything saved, written and read by code that is generated and that R8 may rename."""
    phone.tap("Settings")
    phone.tap("Export")
    phone.tap("Choose a place")
    phone.tap("SAVE", "Save")
    phone.wait("Exported 1 item.")
    phone.tap("Import")
    phone.tap("url-toolbox", part=True)
    phone.wait("Everything in this file is in your library already.")


def read_a_licence(phone: Phone) -> None:
    """Texts that ship with the app, which shrinking can take out."""
    phone.tap("Licences")
    phone.tap("Show GPL-3.0")
    phone.wait("GNU GENERAL PUBLIC LICENSE", part=True)
    phone.back()
    phone.back()


def come_back(phone: Phone) -> None:
    """Android ended the app; what was saved is still there."""
    phone.adb("shell", "am", "force-stop", APP)
    start(phone)
    phone.wait("Allow camera")
    phone.remember()
    phone.tap("Library")
    phone.reach("www.example.org", part=True)


def use_the_camera(phone: Phone) -> None:
    """
    The emulator's made-up camera opens and stays open; a fault would put a sentence in place of the camera's view. Whether
    pictures reach the reader doesn't show. That the reader works does, in the next step.
    """
    phone.adb("shell", "pm", "grant", APP, "android.permission.CAMERA")
    phone.tap("Scan")
    phone.wait("Camera view")
    phone.pause(5)
    phone.wait("Camera view", seconds=6)
    service = phone.adb("shell", "dumpsys", "media.camera")
    if not has_camera(service):
        about_us = [line.strip() for line in service.splitlines() if APP in line]
        raise Failed(f"the app doesn't hold the camera. Android says of it: {about_us[:20]}")


def scan_a_picture(phone: Phone, picture: str) -> None:
    """The native reader finds a code and hands it back to Java, whose classes it knows by name."""
    # Newer versions show all pictures, Android 8 a window for files that begins with Downloads.
    for folder in ("Pictures", "Download"):
        phone.adb("push", picture, f"/sdcard/{folder}/code.png")
        phone.adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                  "-d", f"file:///sdcard/{folder}/code.png")
    phone.tap("Scan a picture")
    phone.tap("code.png", "Photo taken", part=True)
    phone.reach("See in Check")


def main(apk: str, picture: str, folder: str) -> int:
    phone = Phone()
    phone.adb("uninstall", APP)
    print(phone.adb("install", apk).strip())
    phone.adb("logcat", "-b", "crash", "-c")
    steps = [first_start, check_a_shared_link, make_and_save_a_code, export_and_import, read_a_licence, come_back,
             use_the_camera, lambda p: scan_a_picture(p, picture)]
    names = [s.__name__ for s in steps[:-1]] + ["scan_a_picture"]
    for number, (name, step) in enumerate(zip(names, steps), start=1):
        try:
            step(phone)
            phone.still_the_same()
        except Failed as failure:
            print(f"::error::{name}: {failure}")
            print(phone.about())
            return 1
        finally:
            phone.picture(Path(folder, f"{number}_{name}.png"))
        print(f"ok: {name}", flush=True)
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    sys.exit(main(*sys.argv[1:]))
