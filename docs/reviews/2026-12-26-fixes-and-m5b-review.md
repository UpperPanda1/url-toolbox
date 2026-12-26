# Review of the app review's fixes, and of the plan for M5b to M8, 2026-12-26

**Asked:** critically check what the last session fixed since `543edbc`: is each fix right, did it break anything; then the next steps (owner, 2026-12-26).

**Method:** every changed line read against the finding it was for. Where a fix claims to match a browser, it was compared with one: Chromium, the engine of most Android browsers, opened the same pages and its first
navigation was noted. Suspicions were turned into throwaway tests in a separate checkout before anything changed. The services' and Android's pages were read again.

## Verdict

- **19 of 21 findings are fixed as described.** Nothing that worked before was broken.
- **R6 (trace) wasn't:** "Trace follows what a browser follows" was not true yet. Rewritten.
- **R3 (brand names) was fixed for ups.com, but not for shorter addresses.** Fixed.
- **One older fault, missed by the review** (V1): an ordinary page could end a trace without a destination.

## 1. New findings, all fixed

| # | Sev | What happened | Evidence | Fix |
|---|---|---|---|---|
| V1 | Medium | **Trace could call an ordinary page a script redirect** and show no destination: any page with a `<header>` and a script of its own that mentions `location.href =`. Of 18 well-known sites tried, 10 have such a header and none has both in the part that is read, so it is not an everyday fault [measured] | `ScriptRedirect` dropped everything from `<head` to `</head>`. `<header>` begins the same way, so the whole page was dropped and seemed empty [measured]. Older than the review | One reader for pages (`HtmlPage`, `HtmlTag`, `HtmlCursor`) |
| V2 | Medium | A page could still show the trace another destination than a browser opens: 14 of 15 tricks worked, such as a tag in a title or in another tag's attribute, `</script >`, a line break in `https://` | R6 fixed five such cases one by one. The code still searched for `<meta`, `<script` and `<!--` wherever they stood [measured] | The same reader goes through the page once, as a browser does |
| V3 | Medium | Of several refreshes the trace took the first; Chromium takes the one due first, and of equal ones the last. A `Refresh` header was judged apart from the page | R6 followed the HTML standard, and its test expected that. Browsers differ from the standard here [measured]. Firefox wasn't tried | Header and page judged together, as Chromium does |
| V4 | Medium | `plan-g-co.example.com`, `x-com-files.example.com`, `pin-it-now.example.com` were "Danger: uses the name of google.com" and so on | R3 made it whole names only, but with hyphens the shortest addresses are ordinary words [measured] | They count only beside `www` or a phishing word. With dots (`x.com.evil.top`) as before |

**How sure the new reader is:** on 400 random pages made of awkward pieces, the old code disagreed with Chromium 240 times, the new code 4 times. Those 4 are on purpose: a target named only in `<noscript>`, which t.co needs.

**What it can't do, whatever the markup:** a page may name one target in a tag and go to another with a script. Scripts are never run. The app says so only when a page shows next to nothing. Inside `<svg>`, titles and styles are read
differently by browsers.

## 2. Each fix, checked

| # | Verdict | How |
|---|---|---|
| R1 Android 8 to 12 stop | Right | The call is gone; `check_min_api.py` finds none; CI's emulator log shows 16 tests on Android 8, 15 on 17 |
| R2 Allow camera | Right | Read; state follows each answer and each return. Someone who only taps beside Android's question is sent to the settings, too: Android gives the same answer for both. As before the fix |
| R3 brand names | **Half** | V4 |
| R4 damaged settings | Right | Corruption is replaced, another read error is retried every two seconds, both without keeping scans |
| R5 encoding | Right | Path and address still checked; `?` and `#` parts are how links in links are written |
| R6 meta refresh | **Not enough** | V2, V3 |
| R7 places | Right | Android's three forms, names that look like numbers, written and read back |
| R8 certificate | Right | Expired, self-made and wrong-name certificates still count; Android's own error carries one of the two causes looked for |
| R9 full phone | Right | The other write at start-up already had its guard |
| R10 picture | Right | It catches every `RuntimeException`, which includes a cancelled coroutine. Harmless here: nothing inside waits |
| R11 open field | Right | Two flows can arrive one after the other; the last one settles it |
| R12 Show less, R13 emoji, R14 alarm, R15 ad host | Right | Read. An alarm without its end hides what follows it; such a code is broken anyway |
| R16 to R21 | Right | Except where R16 and R18 are part of R6 and R3 |
| Scripts for CI | Right | `screenshot_changes.py` was never needed since: both later runs were green |

**The unsteady screenshot** (`shorten_homeNetwork_light`): not reproduced in three runs on one slowed-down processor here, and green in CI's last two. Still open; CI will say where it differs.

## 3. The plan for M5b to M8

| # | Sev | Finding | Settled |
|---|---|---|---|
| P1 | High | **M5b waited for a phone test** of SmartLnks' page inside the app. Their terms: "Without prior approval and written permission, you may not create frames around our Webpages that alter in any way the visual presentation" [read 2026-12-26]. Their page also brings Google's and Facebook's trackers into the app | **The hand-off becomes the plan, not the fallback.** It needs no phone test, no permission, no tracker. The in-app page only with their written permission or if you ask for it (Q17) |
| P2 | Med | Expiry date, password and click limit were part of M5b. The brief names none; each needs a picker or rules of its own, on a screen that should stay quiet | Out of M5b, after 1.0 if you want them (Q18) |
| P3 | Med | Own spoo.me server was part of M5b, too. Its docs don't say where its interface is on one's own server or whether plain HTTP works | A small step of its own, M5c, after M6 (Q18) |
| P4 | High | **A TinyURL link made without a key would be given back** to someone who then adds one, countdown page and all: the app reuses links it made before | With a key for a service that also works without, nothing is reused |
| P5 | High | If a key can't be read, a request without it would still work at TinyURL and spoo.me, and make another kind of link than the screen says | No request at all, and the screen says why |
| P6 | Med | `:core:datastore` was to become an Android module for the key store. It would lose the check against Android 8 and its fast tests | It stays pure; the 40 lines that need Android go to `:core:data`, whose tests run on the emulators already |
| P7 | Med | T.LY's pages refuse automated reading (403). Its interface rests on the reading of 2026-12-19 | Built from that, tested with made-up answers, and a script for you to try with your key. No custom ending for it until its rule is known |
| P8 | Low | Which protections the key gets: Android's docs advise against "only while unlocked" before Android 15, call the separate security chip slower, and say keys tied to the screen lock are lost when the lock is turned off | None of the three. The key is safe from other apps and backups without them |

M6, M3b, M7, M8 and their order: unchanged. M6 adds a fourth card, VirusTotal, to the page Keys.
