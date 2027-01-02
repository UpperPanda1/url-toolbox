import json
import unittest

from gen_registers import registers


def listed(*services):
    return json.dumps({"version": "1.0", "publication": "2026-12-02T20:00:03Z", "services": [list(s) for s in services]})


class RegistersTest(unittest.TestCase):
    def test_one_line_per_address_endings_sorted(self):
        text = listed([["net", "com"], ["https://rdap.example/com/v1/"]], [["aaa"], ["https://a.example/"]])
        self.assertEqual(registers(text), ["https://a.example/ aaa", "https://rdap.example/com/v1/ com net"])

    def test_same_address_twice_is_one_line(self):
        text = listed([["b"], ["https://a.example/"]], [["a"], ["https://a.example/"]])
        self.assertEqual(registers(text), ["https://a.example/ a b"])

    def test_http_only_is_left_out_and_https_is_preferred(self):
        text = listed([["kg"], ["http://a.example/"]], [["uk"], ["http://b.example/", "https://b.example/uk/"]])
        self.assertEqual(registers(text), ["https://b.example/uk/ uk"])

    def test_an_address_always_ends_with_a_slash(self):
        self.assertEqual(registers(listed([["fi"], ["https://a.example/rdap"]])), ["https://a.example/rdap/ fi"])

    def test_international_endings_are_ascii_and_lower_case(self):
        self.assertEqual(registers(listed([["XN--P1AI", "рф"], ["https://a.example/"]])), ["https://a.example/ xn--p1ai"])

    def test_an_address_with_more_than_a_path_is_refused(self):
        for address in ("https://a.example/?q=", "https://u:p@a.example/", "https://a.example/ x", "https:///x"):
            with self.subTest(address), self.assertRaises(ValueError):
                registers(listed([["a"], [address]]))

    def test_an_ending_with_two_registers_is_refused(self):
        with self.assertRaises(ValueError):
            registers(listed([["a"], ["https://a.example/"]], [["a"], ["https://b.example/"]]))


if __name__ == "__main__":
    unittest.main()
