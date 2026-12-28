import unittest

import start_release as sr

WINDOW = """UI hierarchy dumped to: /sdcard/window.xml
<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node index="0" text="" content-desc="" package="io.github.upperpanda1.urltoolbox" bounds="[0,0][1080,1920]">
<node index="1" text="Save &amp; go" content-desc="" bounds="[100,200][300,280]" />
<node index="2" text="" content-desc="QR code: https://www.example.org/lemon" bounds="[0,300][1080,900]" />
<node index="3" text="gone" content-desc="" bounds="[0,0][0,0]" />
</node></hierarchy>"""


class ReadingTheScreen(unittest.TestCase):
    def test_words_and_descriptions_are_found_whole(self):
        window = sr.read_window(WINDOW)
        self.assertEqual((200, 240), sr.find(window, "Save & go").centre)
        self.assertEqual((540, 600), sr.find(window, "QR code: https://www.example.org/lemon").centre)
        self.assertIsNone(sr.find(window, "Save"))

    def test_a_part_is_found_only_when_asked_for(self):
        self.assertEqual("Save & go", sr.find(sr.read_window(WINDOW), "Save", part=True).words)

    def test_what_begins_with_the_part_comes_first(self):
        """Android's file window has a button "Preview the file x.json" above the file x.json itself."""
        window = [sr.Node("Preview the file x.json", (1, 1)), sr.Node("x.json", (2, 2))]
        self.assertEqual((2, 2), sr.find(window, "x", part=True).centre)
        self.assertEqual((1, 1), sr.find(window, "file x", part=True).centre)

    def test_what_has_no_size_is_not_on_the_screen(self):
        self.assertIsNone(sr.find(sr.read_window(WINDOW), "gone"))

    def test_an_answer_without_a_window_is_an_empty_screen(self):
        self.assertEqual([], sr.read_window("ERROR: could not get idle state."))
        self.assertEqual([], sr.read_window("<hierarchy><node"))


class ReadingTheLog(unittest.TestCase):
    OURS = (
        "12-27 10:00:00.000  4000  4000 E AndroidRuntime: FATAL EXCEPTION: main\n"
        "12-27 10:00:00.000  4000  4000 E AndroidRuntime: Process: io.github.upperpanda1.urltoolbox, PID: 4000\n"
        "12-27 10:00:00.000  4000  4000 E AndroidRuntime: java.lang.NoSuchMethodError: x\n"
    )

    def test_our_crash_is_seen(self):
        self.assertIn("NoSuchMethodError", sr.our_crash(self.OURS))

    def test_a_crash_in_native_code_is_seen(self):
        log = "F DEBUG   : pid: 4000, tid: 4000, name: main  >>> io.github.upperpanda1.urltoolbox <<<\n"
        self.assertIn(">>> io.github", sr.our_crash(log))

    def test_the_crash_of_another_app_is_not_ours(self):
        self.assertEqual("", sr.our_crash(self.OURS.replace(sr.APP, "com.android.other")))
        self.assertEqual("", sr.our_crash(""))


class ReadingTheCamera(unittest.TestCase):
    def test_who_has_the_camera(self):
        """As Android's camera service writes it, the newest event first."""
        self.assertTrue(sr.has_camera(f"  12-28 : CONNECT device 0 client for package {sr.APP} (PID 4000)\n"))
        self.assertTrue(sr.has_camera(f"  Client package: {sr.APP}\n"))
        self.assertFalse(sr.has_camera(f"  12-28 : REJECT device 0 client for package {sr.APP} (PID 4000), reason: x\n"))
        self.assertFalse(sr.has_camera("  12-28 : CONNECT device 0 client for package com.android.camera2 (PID 1)\n"))
        self.assertFalse(sr.has_camera(f"  12-28 : DISCONNECT device 0 client for package {sr.APP} (PID 4000)\n"
                                       f"  12-28 : CONNECT device 0 client for package {sr.APP} (PID 4000)\n"))

    def test_a_note_about_an_earlier_use_is_not_the_camera_now(self):
        """What Android 16 wrote half a minute after the app had let go of the camera (2026-12-28)."""
        self.assertFalse(sr.has_camera(f"12-28 01:31:56 : DISCONNECT device 1 client for package {sr.APP} (PID 4683)\n"
                                       f"12-28 01:31:30 : CONNECT device 1 client for package {sr.APP} (PID 4683)\n"
                                       "Device 1 is closed, no client instance\n"
                                       "12-28 01:31:56 : Device 1 is open. Client instance dump:\n"
                                       f"Client package: {sr.APP}\n"))


class ReadingNumbers(unittest.TestCase):
    def test_work_of_a_process(self):
        """The name may hold spaces and brackets; user and system time are the 14th and 15th field."""
        stat = "4000 (a.b (c) d) S 300 300 0 0 -1 1077936448 9999 0 5 0 120 30 0 0 10 -10 40 0 5000"
        self.assertEqual(1.5, sr.processor_seconds(stat))
        with self.assertRaises(sr.Failed):
            sr.processor_seconds("cat: /proc//stat: No such file or directory")

    def test_starting_time(self):
        self.assertEqual(812, sr.cold_start("Status: ok\nLaunchState: COLD\nTotalTime: 812\nWaitTime: 830\nComplete\n"))
        with self.assertRaises(sr.Failed):
            sr.cold_start("Error: Activity class does not exist.")

    def test_number_of_the_picture(self):
        self.assertEqual("21", sr.picture_id("Row: 0 _id=9, _display_name=code.png\nRow: 1 _id=21, _display_name=code.png\n"))
        with self.assertRaises(sr.Failed):
            sr.picture_id("No result found.\n")


class FakePhone(sr.Phone):
    """A phone whose screens follow each other with every look."""

    def __init__(self, windows, crash="", pids=("7",)):
        super().__init__(pause=lambda seconds: None)
        self.windows, self.crash, self.pids, self.asked = list(windows), crash, list(pids), []

    def adb(self, *args):
        self.asked.append(args)
        command = " ".join(args)
        if "uiautomator" in command:
            return self.windows.pop(0) if len(self.windows) > 1 else self.windows[0]
        if "wm size" in command:
            return "Physical size: 320x640\nOverride size: 300x600\n"
        if "input_method" in command:
            return "  mShowRequested=true mInputShown=true\n  other=1\n"
        if "logcat" in command:
            return self.crash
        if "pidof" in command:
            return self.pids.pop(0) if len(self.pids) > 1 else self.pids[0]
        return ""


class Waiting(unittest.TestCase):
    def test_waits_until_the_words_are_there(self):
        FakePhone(["", "", WINDOW]).wait("Save & go")

    def test_gives_up_and_says_what_was_on_the_screen(self):
        with self.assertRaisesRegex(sr.Failed, "Trace redirects.*Save & go"):
            FakePhone([WINDOW]).wait("Trace redirects")

    def test_stops_at_once_when_the_app_crashed(self):
        phone = FakePhone([""], crash=ReadingTheLog.OURS)
        with self.assertRaisesRegex(sr.Failed, "NoSuchMethodError"):
            phone.wait("Save & go")
        self.assertEqual(1, sum("uiautomator" in " ".join(a) for a in phone.asked))

    def test_scrolls_to_what_is_further_down(self):
        phone = FakePhone(["", WINDOW, WINDOW])
        phone.tap("Save & go")
        swipe = next(a for a in phone.asked if a[:3] == ("shell", "input", "swipe"))
        x, start, _, end = map(int, swipe[3:7])
        self.assertEqual(150, x)  # inside this small screen, above the tabs at its bottom, upwards
        self.assertTrue(200 < end < start < 480, swipe)
        self.assertIn(("shell", "input", "tap", "200", "240"), phone.asked)

    def test_when_a_swipe_moves_nothing_the_next_one_starts_higher(self):
        """The keyboard may lie over the lower half."""
        phone = FakePhone(["", "", "", WINDOW])
        phone.reach("Save & go")
        starts = [int(a[4]) for a in phone.asked if a[:3] == ("shell", "input", "swipe")]
        self.assertEqual(starts[0], starts[2])
        self.assertLess(starts[1], 360)

    def test_a_failure_says_whether_the_keyboard_is_open(self):
        phone = FakePhone([WINDOW])
        self.assertIn("mInputShown=true", phone.about())
        self.assertIn("(200, 240) Save & go", phone.about())

    def test_an_app_that_was_started_anew_has_ended_in_between(self):
        phone = FakePhone([WINDOW], pids=("7", "8"))
        phone.remember()
        with self.assertRaisesRegex(sr.Failed, "ended"):
            phone.still_the_same()


if __name__ == "__main__":
    unittest.main()
