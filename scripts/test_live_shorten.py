"""Tests for live_shorten.py against a server on this machine; nothing leaves it."""
import contextlib
import io
import json
import os
import sys
import threading
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_shorten  # noqa: E402

KEY = "made-up-key"


class LiveShortenTest(unittest.TestCase):
    def setUp(self):
        self.asked = []
        self.answer = (200, {}, {})
        test = self

        class Handler(BaseHTTPRequestHandler):
            def do_POST(self):
                body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
                test.asked.append((self.path, self.headers["Authorization"], body))
                status, headers, answer = test.answer
                self.send_response(status)
                for name, value in headers.items():
                    self.send_header(name, value)
                self.end_headers()
                self.wfile.write(json.dumps(answer).encode())

            def log_message(self, *args):
                pass

        self.server = HTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.here = f"http://127.0.0.1:{self.server.server_port}/x"

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()

    def run_main(self, name, **keys):
        variable, _, sent, path = live_shorten.SERVICES[name]
        out = io.StringIO()
        with mock.patch.dict(live_shorten.SERVICES, {name: (variable, self.here, sent, path)}, clear=True), \
                mock.patch.dict(os.environ, {"no_proxy": "127.0.0.1", **keys}), contextlib.redirect_stdout(out):
            for other in {"TLY_KEY", "TINYURL_KEY", "SPOO_KEY"} - set(keys):
                os.environ.pop(other, None)
            code = live_shorten.main()
        return code, out.getvalue()

    def test_a_link_is_made_and_the_fields_are_named(self):
        self.answer = (200, {}, {"data": {"tiny_url": "https://tinyurl.com/a", "alias": "a"}, "code": 0})
        code, out = self.run_main("tinyurl.com", TINYURL_KEY=KEY)
        self.assertEqual(0, code)
        self.assertEqual([("/x", f"Bearer {KEY}", {"url": "https://example.org/"})], self.asked)
        self.assertIn("https://tinyurl.com/a", out)
        self.assertIn("data.alias", out)

    def test_an_error_is_shown_without_the_key(self):
        self.answer = (401, {}, {"message": f"{KEY} is not a key"})
        code, out = self.run_main("t.ly", TLY_KEY=KEY)
        self.assertEqual(1, code)
        self.assertIn("401", out)
        self.assertNotIn(KEY, out)

    def test_a_redirect_is_not_followed(self):
        self.answer = (302, {"Location": self.here}, {})
        code, _ = self.run_main("spoo.me", SPOO_KEY=KEY)
        self.assertEqual(1, code)
        self.assertEqual(1, len(self.asked))

    def test_a_key_that_can_not_be_sent_is_not_printed(self):
        for odd in (f"{KEY}\n{KEY}", f"{KEY}\u20ac"):
            code, out = self.run_main("t.ly", TLY_KEY=odd)
            self.assertEqual(1, code)
            self.assertIn("TLY_KEY", out)
            self.assertNotIn(KEY, out)
        self.assertEqual([], self.asked)

    def test_without_a_key_nobody_is_asked(self):
        code, out = self.run_main("t.ly")
        self.assertEqual(0, code)
        self.assertEqual([], self.asked)
        self.assertIn("TLY_KEY isn't set", out)


if __name__ == "__main__":
    unittest.main()
