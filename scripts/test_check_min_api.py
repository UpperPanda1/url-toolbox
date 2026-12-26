"""Tests for check_min_api.py (run: python3 -m unittest discover -s scripts -p 'test_*.py')."""
import struct
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_min_api  # noqa: E402

VERSIONS = check_min_api.ApiVersions(ET.fromstring("""
<api version="4">
  <class name="java/lang/Object" since="1"><method name="toString()Ljava/lang/String;"/></class>
  <class name="java/io/OutputStream" since="1">
    <extends name="java/lang/Object"/>
    <method name="write(I)V"/>
  </class>
  <class name="java/io/ByteArrayOutputStream" since="1">
    <extends name="java/io/OutputStream"/>
    <method name="toString(Ljava/nio/charset/Charset;)Ljava/lang/String;" since="33"/>
  </class>
  <class name="java/time/InstantSource" since="34"/>
  <class name="java/lang/runtime/SwitchBootstraps" since="36"/>
  <class name="android/os/Build$VERSION_CODES" since="4"><field name="VANILLA" since="37.1"/></class>
</api>"""))


def class_file(*members: tuple[str, str, str], classes: tuple[str, ...] = ()) -> bytes:
    """A class file with only a constant pool: a long first (it takes two places), then the references."""
    pool = [struct.pack(">Bq", 5, 1)]
    index = 3

    def add(entry: bytes) -> int:
        nonlocal index
        pool.append(entry)
        index += 1
        return index - 1

    def utf8(text: str) -> int:
        return add(struct.pack(">BH", 1, len(text)) + text.encode())

    for name in classes:
        add(struct.pack(">BH", 7, utf8(name)))
    for owner, name, descriptor in members:
        c = add(struct.pack(">BH", 7, utf8(owner)))
        nt = add(struct.pack(">BHH", 12, utf8(name), utf8(descriptor)))
        add(struct.pack(">BHH", 10 if descriptor.startswith("(") else 9, c, nt))
    return b"\xca\xfe\xba\xbe" + struct.pack(">HHH", 0, 61, index) + b"".join(pool)


def found(*members, classes=()):
    return check_min_api.too_new(class_file(*members, classes=classes), VERSIONS, 26)


class CheckMinApiTest(unittest.TestCase):
    def test_a_method_android_got_later_is_found(self):
        # The one that stopped the app on Android 8 to 12 until 2026-12-26.
        member = ("java/io/ByteArrayOutputStream", "toString", "(Ljava/nio/charset/Charset;)Ljava/lang/String;")
        self.assertEqual(
            ["33 java/io/ByteArrayOutputStream.toString(Ljava/nio/charset/Charset;)Ljava/lang/String;"], found(member)
        )

    def test_old_methods_are_fine_also_from_a_parent_class(self):
        self.assertEqual([], found(("java/io/ByteArrayOutputStream", "write", "(I)V")))
        self.assertEqual([], found(("java/io/ByteArrayOutputStream", "toString", "()Ljava/lang/String;")))

    def test_new_classes_and_fields_are_found(self):
        self.assertEqual(["34 java/time/InstantSource"], found(classes=("java/time/InstantSource",)))
        self.assertEqual(
            ["37 android/os/Build$VERSION_CODES.VANILLA"], found(("android/os/Build$VERSION_CODES", "VANILLA", "I"))
        )

    def test_what_android_never_had_is_found(self):
        self.assertEqual(["no java/net/http/HttpClient"], found(classes=("java/net/http/HttpClient",)))
        self.assertEqual(["no java/lang/Object.wait9()V"], found(("java/lang/Object", "wait9", "()V")))
        self.assertEqual(["no java/lang/invoke/VarHandle"], found(classes=("java/lang/invoke/VarHandle",)))

    def test_classes_that_ship_with_the_app_are_left_alone(self):
        self.assertEqual([], found(("okio/Buffer", "readUtf8", "()Ljava/lang/String;")))

    def test_what_the_build_replaces_for_older_versions_is_left_alone(self):
        self.assertEqual([], found(classes=("java/lang/runtime/SwitchBootstraps",)))

    def test_the_list_is_the_one_the_app_is_built_with_whatever_else_is_installed(self):
        with tempfile.TemporaryDirectory() as sdk:
            for name in ("android-9", "android-36", "android-37.2", "android-37.2-ext99", "android-38"):
                (Path(sdk) / "platforms" / name / "data").mkdir(parents=True)
                (Path(sdk) / "platforms" / name / "data" / "api-versions.xml").touch()
            config = "const val COMPILE_MAJOR = 37\nconst val COMPILE_MINOR = 2\n"
            self.assertEqual("android-37.2", check_min_api.api_list(Path(sdk), config).parts[-3])
            self.assertIsNone(check_min_api.api_list(Path(sdk), config.replace("2", "5")))

    def test_something_else_than_a_class_file_is_refused(self):
        with self.assertRaises(ValueError):
            check_min_api.references(b"PK\x03\x04")


if __name__ == "__main__":
    unittest.main()
