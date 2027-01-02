#!/usr/bin/env python3
"""Start the release build on an emulator and use it, the way a person would on the first day.

Why: the released app is not the one the tests run. R8 has renamed it and taken out what it believes is not needed, and
what it takes out by mistake only shows when that code runs (docs/reviews/2026-12-28-plan-review-m8.md, S1). Everything
here goes by the words on the screen, because nothing inside a release build can be asked.

Usage: start_release.py SIGNED_APK PICTURE_WITH_A_CODE FOLDER_FOR_PICTURES
Beside the picture have to be code128.png, a barcode that says URL-TOOLBOX-128, and qr_login_key.png and
gs1_data_matrix.png from the same samples (scripts/gen_barcode_samples.py).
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
    """
    Whether the app holds the camera now, by the camera service's own words: its newest event about us. Only without one
    by its list, because Android 16 also keeps what that said when the camera was closed last.
    """
    newest = re.search(rf"(\w+) device \S+ client for package {re.escape(APP)}\b", service)
    if newest:
        return newest.group(1) == "CONNECT"
    return bool(re.search(rf"Client package: {re.escape(APP)}\b", service, re.I))


def about_the_camera(service: str) -> list[str]:
    """What the camera service says about who uses it, for whoever reads a failure."""
    telling = re.compile(rf"{re.escape(APP)}|CONNECT|Active Camera Clients|Client package|is closed|is open", re.I)
    return [line.strip()[:200] for line in service.splitlines() if telling.search(line)][:30]


def processor_seconds(stat: str) -> float:
    """What a process has worked so far, from /proc/PID/stat: the 14th and 15th field, in hundredths of a second."""
    after_name = stat.rpartition(")")[2].split()
    if len(after_name) < 13:
        raise Failed(f"no process to measure: {stat!r}")
    return (int(after_name[11]) + int(after_name[12])) / 100


def cold_start(answer: str) -> int:
    """Milliseconds until the first picture, as `am start -W` says it."""
    total = re.search(r"TotalTime: (\d+)", answer)
    if not total:
        raise Failed(f"Android gave no starting time: {answer!r}")
    return int(total.group(1))


def picture_id(answer: str) -> str:
    """The number of the picture we copied, from `content query`; the newest one, where there are two."""
    numbers = re.findall(r"_id=(\d+)", answer)
    if not numbers:
        raise Failed(f"Android doesn't list the picture: {answer!r}")
    return max(numbers, key=int)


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
        clipboard = self.adb("shell", "logcat", "-d", "-s", "ClipboardService").splitlines()[-3:]
        return "\n".join([self.adb("shell", "wm", "size").strip(), *keyboard, *clipboard,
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


def start(phone: Phone) -> str:
    return phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")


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
    phone.tap("Copy")  # for the shortcut "Check", later
    phone.pause(8)  # Android 13 and newer show what was copied, over a corner of the screen


def keep_a_link(phone: Phone) -> None:
    """Saved from Check, and found in the Library: the newest is on top."""
    phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", "-a", "android.intent.action.SEND",
              "-t", "text/plain", "--es", "android.intent.extra.TEXT", f"{LINK}/kept")
    phone.wait("Looks okay")
    phone.tap("Save")
    phone.reach("Saved to Library")
    phone.tap("Library")
    phone.tap("www.example.org", part=True)
    phone.reach("See in Check")
    phone.reach("Saved ", part=True)  # when: a scan's sheet says "Scanned", a made code's "Made"
    phone.back()


def check_a_login_code(phone: Phone) -> None:
    phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", "-a", "android.intent.action.SEND",
              "-t", "text/plain", "--es", "android.intent.extra.TEXT", "tg://login?token=AQIDBA")
    phone.wait("Careful")
    phone.reach("Signs another device in to your account")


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


def put_picture(phone: Phone, picture: str, place: str) -> None:
    phone.adb("push", picture, place)
    phone.adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", f"file://{place}")


def share_with_us(phone: Phone, name: str) -> None:
    """The way another app shares a picture: with a right to read lent for this one."""
    for wait in (0, 3, 10):  # Android lists a new picture when it gets to it
        phone.pause(wait)
        found = phone.adb("shell", "content", "query", "--uri", "content://media/external/images/media",
                          "--projection", "_id:_display_name", "--where", f"_display_name='{name}'")
        if "_id=" in found:
            break
    address = f"content://media/external/images/media/{picture_id(found)}"
    phone.adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", "-a", "android.intent.action.SEND",
              "-d", address, "-t", "image/png", "--eu", "android.intent.extra.STREAM", address,
              "--grant-read-uri-permission")


def scan_a_picture(phone: Phone, picture: str) -> None:
    """The native reader finds a code and hands it back to Java, whose classes it knows by name."""
    # Newer versions show all pictures, Android 8 a window for files that begins with Downloads.
    for folder in ("Pictures", "Download"):
        put_picture(phone, picture, f"/sdcard/{folder}/code.png")
    phone.tap("Scan a picture")
    phone.tap("code.png", "Photo taken", part=True)
    phone.reach("See in Check")


def share_a_picture(phone: Phone) -> None:
    """From the share sheet. The one the last step put there."""
    phone.back()
    share_with_us(phone, "code.png")
    phone.reach("See in Check")
    phone.back()


def show_a_barcode(phone: Phone, picture: str) -> None:
    """The code of a library card, read and drawn again: writers that nothing else in the app uses."""
    put_picture(phone, str(Path(picture).with_name("code128.png")), "/sdcard/Pictures/card.png")
    share_with_us(phone, "card.png")
    phone.tap("Show barcode")
    phone.wait("Barcode: URL-TOOLBOX-128")
    phone.tap("Close")
    phone.reach("Show barcode")
    phone.back()


def use_the_shortcuts(phone: Phone) -> None:
    """The icon's shortcuts: Android has read them, and each goes by way of its own small activity to the right place."""
    known = phone.adb("shell", "dumpsys", "shortcut")
    missing = [name for name in ("SCAN", "CHECK_COPIED", "NEW_CODE") if f"{APP}.action.{name}" not in known]
    if missing:
        raise Failed(f"Android doesn't know the shortcuts {missing}")

    def shortcut(action: str) -> None:
        # Only the launcher and the system may start it, so this asks as the system. Without -W: the small activity never
        # shows a window, and Android 8 would wait for one for ever.
        phone.adb("shell", "su", "0", "am", "start", "-n", f"{APP}/.entry.ShortcutActivity",
                  "-a", f"{APP}.action.{action}")

    shortcut("NEW_CODE")
    phone.wait("Kind: Link or text")
    phone.adb("shell", "input", "keyevent", "3")  # the way it goes on a phone: from the home screen
    phone.pause(3)
    shortcut("CHECK_COPIED")
    phone.wait("Looks okay")
    phone.wait(LINK, part=True)
    shortcut("SCAN")
    phone.wait("Camera view")

    # From nothing, and then back by the icon: what a shortcut opened is still there, not under a second copy.
    phone.adb("shell", "am", "force-stop", APP)
    phone.pause(3)
    shortcut("NEW_CODE")
    phone.wait("Kind: Link or text")
    phone.remember()
    phone.adb("shell", "input", "keyevent", "3")
    phone.pause(3)
    phone.adb("shell", "am", "start", "-n", f"{APP}/.MainActivity", "-a", "android.intent.action.MAIN",
              "-c", "android.intent.category.LAUNCHER", "-f", "0x10200000")
    phone.pause(3)
    phone.wait("Kind: Link or text")
    # With the app in front, where Android 16 refused the clipboard for a moment; Check is empty in this new process.
    phone.adb("shell", "logcat", "-b", "main", "-b", "system", "-c")
    shortcut("CHECK_COPIED")
    phone.wait("Looks okay")
    refused = phone.adb("shell", "logcat", "-d", "-s", "ClipboardService").count("Denying")
    print(f"measured: Android refused the clipboard {refused} times before it was read")
    shortcut("SCAN")
    phone.wait("Camera view")


def use_the_tile(phone: Phone) -> None:
    phone.tap("Library")
    phone.reach("www.example.org", part=True)
    tile = f"{APP}/.entry.ScanTileService"
    phone.adb("shell", "cmd", "statusbar", "add-tile", tile)
    phone.pause(3)
    phone.adb("shell", "cmd", "statusbar", "click-tile", tile)
    phone.wait("Camera view")
    phone.adb("shell", "cmd", "statusbar", "remove-tile", tile)


def do_nothing(phone: Phone) -> None:
    """
    What the app costs while nobody touches it, and after it was left. An emulator says nothing about a phone's battery,
    but work that shouldn't be there shows on it, too: the limits are far above what was measured (2026-12-28).
    """
    def work(seconds: int) -> float:
        before = processor_seconds(phone.adb("shell", "cat", f"/proc/{phone.process}/stat"))
        phone.pause(seconds)
        return processor_seconds(phone.adb("shell", "cat", f"/proc/{phone.process}/stat")) - before

    scanning = work(20)
    phone.tap("Check")
    phone.pause(10)
    open_idle = work(20)
    phone.adb("shell", "input", "keyevent", "3")
    phone.pause(10)
    left = work(20)
    print(f"measured: work in 20 s: scanning {scanning:.2f} s, Check open {open_idle:.2f} s, after leaving {left:.2f} s")
    if open_idle > 2 or left > 1:
        raise Failed("the app works while nobody uses it")
    camera = phone.adb("shell", "dumpsys", "media.camera")
    if has_camera(camera):
        raise Failed("the app still holds the camera after it was left:\n" + "\n".join(about_the_camera(camera)))
    awake = [line.strip() for line in phone.adb("shell", "dumpsys", "power").splitlines() if APP in line and "WAKE_LOCK" in line]
    if awake:
        raise Failed(f"the app keeps the phone awake: {awake}")
    memory = re.search(r"TOTAL(?: PSS)?:?\s+(\d+)", phone.adb("shell", "dumpsys", "meminfo", APP))
    print(f"measured: memory after leaving {int(memory.group(1)) // 1024 if memory else '?'} MB")


def start_cold(phone: Phone) -> None:
    """How long until the first picture, three times from nothing. No limit: it depends on the machine."""
    times = []
    for _ in range(3):
        phone.adb("shell", "am", "force-stop", APP)
        phone.pause(3)
        times.append(cold_start(start(phone)))
        phone.wait("Camera view")
    print(f"measured: cold start {times} ms")
    phone.remember()


def keep_a_secret(phone: Phone, picture: str) -> None:
    """A login key from a picture: named, hidden, and not saved by itself."""
    put_picture(phone, str(Path(picture).with_name("qr_login_key.png")), "/sdcard/Pictures/login.png")
    share_with_us(phone, "login.png")
    phone.wait("Login key")
    if find(phone.window(), "JBSWY3DPEHPK3PXP", part=True):
        raise Failed("the login key is on the screen")
    phone.reach("Not saved: whoever has it can make your login codes")
    phone.back()


def read_a_package(phone: Phone, picture: str) -> None:
    """Fields that only the native reader tells apart, and a date in words."""
    put_picture(phone, str(Path(picture).with_name("gs1_data_matrix.png")), "/sdcard/Pictures/package.png")
    share_with_us(phone, "package.png")
    phone.wait("Product code")
    phone.reach("9506000134352")
    phone.reach("ABC123")
    phone.back()


def main(apk: str, picture: str, folder: str) -> int:
    phone = Phone()
    phone.adb("uninstall", APP)
    print(phone.adb("install", apk).strip())
    phone.adb("logcat", "-b", "crash", "-c")
    steps = [first_start, check_a_shared_link, make_and_save_a_code, export_and_import, read_a_licence, come_back,
             use_the_camera, scan_a_picture, share_a_picture, show_a_barcode, keep_a_secret, read_a_package,
             use_the_shortcuts, use_the_tile, keep_a_link, check_a_login_code, start_cold, do_nothing]
    with_picture = (scan_a_picture, show_a_barcode, keep_a_secret, read_a_package)
    for number, step in enumerate(steps, start=1):
        name = step.__name__
        try:
            step(phone, picture) if step in with_picture else step(phone)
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
