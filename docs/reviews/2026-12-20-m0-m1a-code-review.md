# Code review — M0 foundation and M1a link engine, 2026-12-20

**Scope:** the branch since the docs-only commit `deeeb9c`: build logic, the app shell, the design
system, CI and release workflows, scripts, and the offline link engine (`:core:model`, `:core:url`).

**Method:** a fresh, read-only reviewer agent with no part in writing the code (CLAUDE.md definition
of done, step 4). It was asked to look first for hostile-input bugs in the engine, workflow security,
breaks of CLAUDE.md's hard rules, and tests that pass for the wrong reason. Each finding was then
checked against the code before anything was changed; fixes were written test-first.

**Limit:** the reviewer read files and did not run Gradle; it is an agent, not a person.

## Verdict

9 findings: 8 valid and fixed or recorded, 1 partly wrong. Areas reported as sound: no Android
imports in `:core:url` or `:core:model`, no logging in `core/`, INTERNET as the only permission, no
hard-coded UI text, thread-safe lazy tables, bounded unwrap loop, dangerous schemes flagged, browser-
style IPv4 parsing, pinned actions with minimal permissions and no `${{ }}` inside shell scripts.

## Findings and what was done

| # | Finding | Checked | Done |
|---|---|---|---|
| 1 | `percentDecode` encoded each UTF-16 unit alone, so a character outside the BMP next to `%XX` became `??`; in a redirect target that could end the host early | Valid: test saw `??A` for `𝐩%41` | Fixed (`567ab1f`): plain runs copied whole |
| 2 | Redirect targets decoded up to 5 times, more than the redirector does; `paypal.com%25%32%46@evil.com` was judged as paypal.com | Valid: test saw host paypal.com | Fixed (`7907e52`): first decode that reads as a web link wins |
| 3 | `inspectOffline` had no guard; third-party regexes on `java.util.regex` could overflow the stack; no hostile-input property test | Guard and test missing: valid. Overflow: not reproduced (2,000 hostile inputs, hosts up to 4,000 labels) | Fixed (`7907e52`): CHECK_INCOMPLETE caution on any RuntimeException or StackOverflowError; property test added |
| 4 | Character checks ran twice, duplicating the length finding | Valid: two VERY_LONG_URL findings | Fixed (`7907e52`): once on the original, once on an unwrapped destination, one per kind |
| 5 | A wrapper whose target can't be unwrapped was judged alone ("looks okay") | Partly wrong: Google's `/url?q=` rule only matches targets starting with `http`, so `q=//evil.com` is no redirect. Valid for `adurl=`, which accepts any target | Fixed (`7907e52`): UNREADABLE_REDIRECT caution |
| 6 | `IDN.toUnicode` (IDNA2003) leaves labels that fail its round-trip as `xn--`, so only the punycode caution fires | Valid; `ALLOW_UNASSIGNED` was already set, so the gap is labels failing nameprep's round-trip | Recorded as a known gap in url-safety-engine.md §3.1 |
| 7 | IPv6 literal guard allowed any letter; missing reserved ranges and local names | Valid | Fixed (`89511e5`): hex-only guard; benchmarking, multicast, broadcast, site-local, IPv4-compatible, NAT64, `.lan`, `.home.arpa`, `.internal` |
| 8 | `inspect_hugeInput_isTruncatedNotSlow` had no timing check | Valid | Fixed (`7907e52`): under 200 ms |
| 9 | Release job restored a Gradle cache any branch's CI could write, then signed in the same job | Valid | Fixed (`a7867e1`): `cache-disabled: true`, `persist-credentials: false` |

Mutation checks after the fixes and the test counts are in [CHANGELOG.md](../../CHANGELOG.md).
