"""The backup rules keep the library out of cloud backup (decisions log Q13) and API keys out of
everything (PR-4). Reads the app's two rule files; fails if a rule goes missing or a section gains one
it shouldn't have."""

import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

XML = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "xml"
KEYS = ("file", "datastore/api_keys.preferences_pb")
LIBRARY = ("database", ".")


ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "core/datastore/src/main/kotlin/io/github/upperpanda1/urltoolbox/core/datastore/ApiKeyStore.kt"


def excludes(element):
    return {(e.get("domain"), e.get("path")) for e in element.findall("exclude")}


class KeyFileTest(unittest.TestCase):
    def test_the_app_writes_its_keys_where_the_rules_say(self):
        self.assertIn(f'const val FILE = "{KEYS[1]}"', STORE.read_text())


class DataExtractionRulesTest(unittest.TestCase):
    """Android 12 and later."""

    def setUp(self):
        self.root = ET.parse(XML / "data_extraction_rules.xml").getroot()

    def section(self, name):
        found = self.root.findall(name)
        self.assertEqual(len(found), 1, name)
        return found[0]

    def test_cloud_backup_excludes_the_library_and_the_keys(self):
        self.assertEqual(excludes(self.section("cloud-backup")), {KEYS, LIBRARY})

    def test_device_transfer_keeps_the_library_and_excludes_the_keys(self):
        self.assertEqual(excludes(self.section("device-transfer")), {KEYS})

    def test_no_section_switches_to_include_only(self):
        for section in self.root:
            self.assertEqual(section.findall("include"), [], section.tag)

    def test_no_cloud_backup_rule_turns_off_the_exclusions(self):
        self.assertIsNone(self.section("cloud-backup").get("disableIfNoEncryptionCapabilities"))


class FullBackupContentTest(unittest.TestCase):
    """Android 8 to 11: one rule set for cloud backup and phone-to-phone transfer."""

    def setUp(self):
        self.root = ET.parse(XML / "backup_rules.xml").getroot()

    def test_excludes_the_library_and_the_keys(self):
        self.assertEqual(self.root.tag, "full-backup-content")
        self.assertEqual(excludes(self.root), {KEYS, LIBRARY})

    def test_has_no_include(self):
        self.assertEqual(self.root.findall("include"), [])


class ManifestTest(unittest.TestCase):
    def test_manifest_points_at_both_rule_files(self):
        manifest = (XML.parent.parent / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn('android:dataExtractionRules="@xml/data_extraction_rules"', manifest)
        self.assertIn('android:fullBackupContent="@xml/backup_rules"', manifest)


if __name__ == "__main__":
    unittest.main()
