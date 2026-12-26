# The failed CI run, and the plan from M6 to 1.0, 2026-12-26

**Asked:** find out why the last CI run failed and prove it; look critically at the next steps, plan them step by step and align the docs; keep the look consistent: pixel art but sleek, buttons and pills not too big (owner, 2026-12-26).

**Result:** the CI failure is a fault in the test tool, not in the app, and is fixed. One button of the app did get too big, and is fixed. The order of the next milestones changes: M6 is VirusTotal alone, and what your brief doesn't name waits until after 1.0, apart from export and import.

## 1. Why CI failed

Run 51890790239 on `93bdaef`: 1 of 1,436 tests failed, `ShortenScreenshotTest.everyState_light`. In the picture `shorten_alreadyShort_light` all 1,315,200 pixels differed, by up to 225 of 255. The same kind of failure had hit `shorten_homeNetwork_light` twice that day and was still open.

| Step | Finding | How shown |
|---|---|---|
| What was in the picture | Nothing: one even light grey, the empty window behind the app | Only that colour gives exactly these numbers [computed] |
| Reproduced | The same numbers here, for the four simplest screens of that test, more often the longer the test program has been running and so the faster it is | Loop of the failing test in one warm process |
| Cause | On Android 17, Robolectric draws real frames. When a screen asks for its next frame while one is being drawn, as real screens do, Robolectric puts its made-up clock 15 ms forward at once, and the frame in hand is stamped 15 ms too early. If it comes sooner than that after the last one, it lies before it, and Android leaves it out as "already drawn". Robolectric makes up for less than 2 ms only | 66 cases with chosen times, each three times: left out exactly when the theory says so; and directly in the failing test: frame 2 stamped 3.46 ms before frame 1, and dropped [measured] |
| Why "now and then" | It needs a simple screen on a quick, warm machine. That is why it never showed on one slow processor | |
| Fix | A frame of the made-up clock is 1 ms, `robolectric.defaultFrameDelayMs`, for every module with screens | 30 of 48 rounds had a blank picture before, 0 of 33 after; no recorded picture changed |
| Guard | `FrameTimeTest` measures the early stamp itself, so it fails every time without the setting, not now and then | Seen red ("15 should be < 2"), then green |

The app isn't concerned: a phone's clock doesn't jump. The comparison of pictures wasn't loosened. Robolectric 4.19-beta-1 moves its clock only when a frame is finished, which should settle it at the source: when 4.19 is out, take the setting away and see whether `FrameTimeTest` stays green.

## 2. The next steps, checked against the brief, the code and the services' own pages

| # | Weight | Finding | What changes |
|---|---|---|---|
| N1 | High | **"Looking a link up shares nothing" was wrong.** Our plan relied on it. VirusTotal writes that anything "submitted **or queried**" may be added to its data, which others can see, and that private links don't belong there | The card says so before every look-up, not once in a dialog. `#…` and name and password are cut off. A link is never looked up by itself |
| N2 | High | **M6 held three things, and your brief names one.** VirusTotal is in it; rule updates and blocklists aren't. Together they would be the largest milestone since M2, with background downloads as a new kind of risk | M6 is VirusTotal. Rule updates and blocklists: after 1.0, if you want them (Q21) |
| N3 | Med | Rule updates gain little: ClearURLs changed its rules about 7 times in 14 months, and every release of the app can bring the newest | Refresh the rules file before each release (new line in M8) |
| N4 | Med | Blocklists don't fit a light app: the one with a free licence, Phishing.Database, is about 11 MB of domains and changes every 2 hours, so a weekly copy is old at once; OpenPhish forbids passing its data on. VirusTotal answers the same question for the one link you ask about | Recommended: leave them out for good (Q21) |
| N5 | Med | One scanner's vote would have made a link Danger. Studies find that the scanners often disagree and that some give false alarms ([M6 plan](../superpowers/plans/2026-12-26-m6-virustotal.md), F7) | Two or more: Danger. One: Careful (Q22) |
| N6 | Med | **M6 as sketched would have failed on every real answer:** our reader refuses answers with more than 100 brackets, and VirusTotal's own example has about 102 | First task of M6 |
| N7 | Med | The own spoo.me server (M5c), tiles, shortcuts and a widget (M7) aren't in the brief either, and stood before 1.0 | After 1.0. Shorter way to F-Droid: M6, M3b, M8 (Q16, Q18) |
| N8 | Med | Export and import (M3b) isn't in the brief, but without it a lost or broken phone takes the whole library with it. It waited for M6 because M6 might have added to what a file holds; it doesn't, since results aren't stored | Stays before 1.0, right after M6 |
| N9 | High | **Eight milestones have never been on a phone.** What only a phone shows (camera, key store, battery, browsers, keyboards) piles up, and each milestone makes the first look longer | M6 can still be built without it: it touches Check and Keys only. **M3b and M8 don't start before the first phone run.** The first five steps of the short list are enough to begin with |

**Order now:** first phone run and M6, side by side → M3b → M8, release 1.0 → then M5c, M7, rule updates, each only if you want it.

**Considered, not taken**

| Idea | Why not |
|---|---|
| Release 1.0 without VirusTotal | It is the last part of the brief that is missing, and the store text already names it |
| Ask VirusTotal without a key, or with one of ours | Their terms: one person, one key. A key in an open app is everyone's key |
| Another service beside VirusTotal | Not in the brief. Worth a look only if VirusTotal disappoints |
| Phone run before M6 | Costs nothing to wait for, but nothing in M6 depends on it either |

## 3. Buttons and pills

Measured on the app's own screenshots, 2026-12-26 (2 or 3 pixels = 1 dp):

| What | Measured | Verdict |
|---|---|---|
| Filled, tonal and outlined keys on Check, Make, Scan, Keys | 40 dp, of which 3 dp are the lip | Consistent. Keep |
| Chosen word in Make and Library ("Short link", "All") | 32 dp, as the tabs' marker | Consistent. Keep |
| **"Trace redirects · contacts parcel-desk.example.net"** | **56 dp, two lines, the whole card wide** | Too big, and just on deceptive links, whose names are long. The name now stands above the key, whole; the key is 40 dp high and 145 dp wide |

The touch area is another matter: Material adds what is missing to 48 dp around a key without drawing it. M6 uses only parts that exist, and its [mock](../design/mockups/virustotal.png) is made from the app's own code, so its sizes are the real ones.

## 4. How this was checked, and what wasn't

- CI's logs of the failing runs, Robolectric's source, and measurements in a throwaway copy of the project.
- VirusTotal's documentation read on 2026-12-26; the pages are named in the M6 plan. `www.virustotal.com` itself can't be reached from here, so no real answer has been seen.
- ClearURLs' and Phishing.Database's repositories, read the same day. The studies by their abstracts only.
- Nothing ran on a phone. This review and the plan have the same author; nobody else has read them.
