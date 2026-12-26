#!/usr/bin/env python3
"""Tries the three services that take a key, for real. For the owner's own computer, never for CI.

Usage: TLY_KEY=... TINYURL_KEY=... SPOO_KEY=... python3 scripts/live_shorten.py

Makes one short link to https://example.org/ with each service whose key is set, the way the app does it, and prints
the status, the names of the answer's fields and the short link. It never prints a key, and the answer's other values
only when something went wrong.
"""
from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request

LINK = "https://example.org/"
# Variable, address, what is sent, where the short link is in the answer.
SERVICES = {
    "t.ly": ("TLY_KEY", "https://api.t.ly/api/v1/link/shorten", {"long_url": LINK, "domain": "https://t.ly/"}, ("short_url",)),
    "tinyurl.com": ("TINYURL_KEY", "https://api.tinyurl.com/create", {"url": LINK}, ("data", "tiny_url")),
    "spoo.me": ("SPOO_KEY", "https://spoo.me/api/v1/shorten", {"long_url": LINK}, ("short_url",)),
}


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    """A redirect would take the key to whoever it names."""

    def redirect_request(self, *args):
        return None


def ask(address: str, sent: dict, key: str) -> tuple[int, str]:
    request = urllib.request.Request(address, json.dumps(sent).encode(), {
        "Authorization": f"Bearer {key}", "Content-Type": "application/json", "Accept": "application/json",
        "User-Agent": "URL Toolbox (Android)",
    })
    try:
        with urllib.request.build_opener(_NoRedirect).open(request, timeout=20) as answer:
            return answer.status, answer.read(65_536).decode("utf-8", "replace")
    except urllib.error.HTTPError as problem:
        return problem.code, problem.read(65_536).decode("utf-8", "replace")


def report(name: str, status: int, body: str, path: tuple[str, ...], key: str) -> tuple[bool, str]:
    """Whether [name] made a link, and what to print."""
    try:
        answer = json.loads(body)
    except ValueError:
        answer = None
    found = answer
    for step in path:
        found = found.get(step) if isinstance(found, dict) else None
    if isinstance(found, str):
        fields = sorted(answer) + [f"data.{field}" for field in sorted(answer["data"])] if path[0] == "data" else sorted(answer)
        return True, f"{name}: {status}, {found}\n  fields: {', '.join(fields)}"
    return False, f"{name}: {status}, no short link\n  answer: {body[:500]}".replace(key, "(key)")


def main() -> int:
    tried, made = 0, 0
    for name, (variable, address, sent, path) in SERVICES.items():
        key = os.environ.get(variable, "").strip()
        if not key:
            print(f"{name}: skipped, {variable} isn't set")
            continue
        tried += 1
        try:
            status, body = ask(address, sent, key)
        except ValueError:
            # Its text would hold the key.
            print(f"{name}: {variable} can't be a key, it has a line break or an odd letter in it")
            continue
        except OSError as problem:
            print(f"{name}: not reached ({type(problem).__name__})")
            continue
        good, text = report(name, status, body, path, key)
        made += good
        print(text)
    return 0 if made == tried else 1


if __name__ == "__main__":
    sys.exit(main())
