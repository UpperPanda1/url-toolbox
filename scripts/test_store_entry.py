"""What F-Droid takes from this repository for the app's page, held to its limits.

https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/ (read 2026-12-28). It takes the files as they are
at the tag of the newest release, so they have to be right before the tag.
"""
import re
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ENTRY = ROOT / "fastlane/metadata/android/en-US"
TAGS = {"b", "big", "blockquote", "br", "cite", "em", "i", "li", "ol", "small", "strike", "strong", "sub", "sup", "tt", "u",
        "ul"}


def text(name: str) -> str:
    return (ENTRY / name).read_text(encoding="utf-8").strip()


def gradle(pattern: str) -> str:
    return re.search(pattern, (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")).group(1)


class StoreEntry(unittest.TestCase):
    def test_title_and_short_text_fit_on_one_line(self):
        for name, longest in (("title.txt", 50), ("short_description.txt", 80)):
            with self.subTest(name):
                self.assertTrue(0 < len(text(name)) <= longest, len(text(name)))
                self.assertNotIn("\n", text(name))

    def test_long_text_fits_and_uses_only_tags_that_show(self):
        full = text("full_description.txt")
        self.assertLessEqual(len(full), 4000)
        self.assertLessEqual(set(re.findall(r"</?([a-z]+)", full)), TAGS)
        for tag in TAGS - {"br"}:
            self.assertEqual(full.count(f"<{tag}>"), full.count(f"</{tag}>"), tag)

    def test_whats_new_of_this_version_is_there_and_fits(self):
        code = gradle(r"versionCode = (\d+)")
        self.assertTrue(0 < len(text(f"changelogs/{code}.txt")) <= 500)

    def test_pictures_are_numbered_and_of_one_size(self):
        pictures = sorted((ENTRY / "images/phoneScreenshots").iterdir())
        self.assertEqual([f"{n}.png" for n in range(1, len(pictures) + 1)], [p.name for p in pictures])
        self.assertIn(len(pictures), range(4, 9))
        self.assertEqual(1, len({struct.unpack(">II", p.read_bytes()[16:24]) for p in pictures}))

    def test_every_service_that_is_not_free_is_named(self):
        """Said openly, so that nobody finds out later (docs/fdroid-checklist.md, NonFreeNet)."""
        full = text("full_description.txt")
        line = next(paragraph for paragraph in full.split("\n") if "not free software" in paragraph)
        for service in ("TinyURL", "is.gd", "v.gd", "T.LY", "SmartLnks", "VirusTotal"):
            self.assertIn(service, line)


class Recipe(unittest.TestCase):
    """docs/fdroid/: the recipe we hand to F-Droid, so that it can't describe another app than this one."""

    def setUp(self):
        self.recipe = (ROOT / "docs/fdroid/io.github.upperpanda1.urltoolbox.yml").read_text(encoding="utf-8")

    def value(self, key: str) -> list[str]:
        return re.findall(rf"^[ -]*{key}: (.+)$", self.recipe, re.M)

    def test_it_names_this_version_and_app(self):
        name, code = gradle(r'versionName = "(.+)"'), gradle(r"versionCode = (\d+)")
        self.assertEqual(name, self.value("versionName")[-1])  # one build for each release, the newest last
        self.assertEqual(code, self.value("versionCode")[-1])
        self.assertEqual([name], self.value("CurrentVersion"))
        self.assertEqual([code], self.value("CurrentVersionCode"))
        self.assertEqual("io.github.upperpanda1.urltoolbox", gradle(r'applicationId = "(.+)"'))
        self.assertEqual([text("title.txt")], self.value("AutoName"))

    def test_it_takes_the_file_that_the_release_workflow_builds_and_publishes(self):
        workflow = (ROOT / ".github/workflows/release.yml").read_text(encoding="utf-8")
        self.assertIn(f"UNSIGNED_APK: app/{self.value('output')[-1]}", workflow)
        self.assertIn("url-toolbox-", workflow)
        self.assertTrue(self.value("Binaries")[0].endswith("/v%v/url-toolbox-%v.apk"))


if __name__ == "__main__":
    unittest.main()
