# The app checked again, and what makes it better, 2026-12-28

**Asked:** analyse the roadmap and the next steps critically; explore the app as it is and check that its features work as intended; is it well built, quick, light and easy on the battery; what other apps on F-Droid do; plan and build what makes it better, in the same look, buttons and pills not too big; the gate after the building (owner, 2026-12-28).

**Result:** the app does what its documents say and is well built. No fault that stops it was found. But the answer a person gets is wrong or weak in five places, all about links as people meet them today, and the first check after a start is slow. The rest is comfort: ways into the app that were planned (M7) and are missing. Both make up **M7a**, built now, before the release. The [plan](../superpowers/plans/2026-12-28-m7a-everyday-ways-in.md) has nine tasks.

## 1. Findings

| # | Weight | Finding | Evidence | What changes |
|---|---|---|---|---|
| F1 | High | **The short links in QR codes read "Looks okay".** Of 125 real-looking links put through the engine, every one of a QR-code service (`qrco.de`, `me-qr.com`, `qrs.ly` and others) came out as an ordinary site. These hide where they go as `bit.ly` does, and are the ones most used in malicious codes. So did `share.google` | [measured: a throwaway test, 2026-12-28]; [verified: [Unit 42](https://unit42.paloaltonetworks.com/qr-codes-as-attack-vector/), 2026-02-13, names the three] | They read "Can't tell yet", with Trace (Task 1) |
| F2 | High | **Codes that sign somebody else in to your account get no warning.** Telegram, Signal and WhatsApp add a device with a QR code. Whoever gets you to scan theirs reads your messages from then on. We said "Not a web link" | [measured]; [verified: [Telegram](https://core.telegram.org/api/links), [Google on Signal](https://cloud.google.com/blog/topics/threat-intelligence/russia-targeting-signal-messenger), Unit 42] | "Careful", with the reason in a sentence (Task 2) |
| F3 | Med | **Trackers stay in links of today's biggest sites:** TikTok, Threads, LinkedIn, eBay, AliExpress, Temu, the BBC, some of Instagram's and YouTube's. ClearURLs' rules don't know them | [measured], names confirmed in two lists that don't depend on each other | Rules of our own (Task 3) |
| F4 | Med | **A brand written with a hyphen inside is missed:** `wellsfargo-login.top` is caught, `wells-fargo-login.top` isn't | [measured] | Only if it causes no false alarm among 50,000 well-known sites (Task 4) |
| F5 | Med | **The first check after a start waits for the engine to load:** 0.45 to 0.8 s on this machine; every one after that 1 to 6 ms | [measured on a computer; a phone is slower] | It loads while the person is still aiming or typing (Task 8) |
| F6 | Med | **Three ways in are missing** that the design promised: a picture shared to the app, the icon's own shortcuts, a tile. Binary Eye has all three | [code], §3 | Tasks 5 and 6 |
| F7 | Low | **A product's number leads nowhere.** You can copy it | [code] | "Search the web" (Task 7) |
| F10 | Med | **Honest sites are warned about.** Put through the engine, 234 of the web's 49,999 most visited sites got "Careful" or "Danger", among them everything that begins with `delivery.`, `transfer.` or `openapi.`, Türkiye's largest private bank and T-Mobile in Poland | [measured 2026-12-28, Chrome's list of most visited sites] | 49 fewer (Task 4). The rest are fan sites, resellers and real look-alikes |
| F11 | Low | **A code that is only an app link was shown twice,** as a text and as "Link in this text" | [measured: looked at the first picture of a login code] | Shown once, as the link (Task 7) |
| F8 | Low | Two documents said brand names under four letters, such as DHL and UPS, aren't looked for. They are | [measured] | Corrected |
| F9 | Low | Q9's "tracing by itself, as a setting that is off" was agreed on 2026-12-19 and never planned | [docs] | Said in the decisions log. Left out for now, §4 |

## 2. Built well, quick, light?

| Question | Answer |
|---|---|
| Structure | 20 modules, rules kept apart from Android, screens without state of their own, tests that say what they check [code: read module by module, a few files only in part] |
| Size | 4.0 MB for one processor type, 6.8 MB for all [measured: built here; numbers in the CHANGELOG] |
| Battery, by reading the code | Nothing runs in the background: no service, no scheduled work, no wake lock. The camera is on only while Scan shows and nothing covers it. At most 10 pictures a second are looked at, of 1280 × 960, and only the part inside the frame. The database is watched only while a screen shows it [code] |
| Battery, measured | On emulators with Android 8 and 16: open and untouched, the app works 0.00 to 0.01 s in 20 s; after it is left 0.00 s, without the camera and without keeping the phone awake ([numbers](../superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#measured-on-githubs-emulators)). A phone's battery can only be judged on a phone |
| Checks on GitHub | Green on the last commit, the emulators and the release build's own run included [measured: `gh api`, 2026-12-28] |

## 3. What similar apps do

Read on 2026-12-28 from their sources or store pages.

| App | What we could learn | Taken? |
|---|---|---|
| Binary Eye 1.77.4 | Pictures from the share sheet, shortcuts, a tile, looking a product up | Yes, all four |
| | Scanning many codes in a row | Later: a mode of its own for few people |
| Link Clear 1.1.0 | Its own rules for Temu, Threads, TikTok | Yes, ours |
| | A tile that cleans what was copied | No: it changes the clipboard unseen. The shortcut "Check" shows the link first, one tap from Copy |
| Atharok 1.27.0 | Details of food, books, music from several databases | No: more hosts, more calls. The web search asks nobody but the browser you chose |
| URLCheck 3.5 | Taking single parts out of a link by hand | Have it (Cleaned, each part can go back in) |
| | Patterns and host lists people write themselves | No: for experts, and a screen of its own |

## 4. The roadmap

- **M7 goes ahead of the release, but only its useful half (M7a).** Until now it stood behind 1.0, because the brief doesn't name it (Q16). The owner has now asked for more comfort and features. It adds nothing that runs in the background, no permission and no library, and F1 and F2 shouldn't wait for a second version. Cost: five more steps on the phone list.
- **The order after it stays:** phone run, M8b. Nothing here makes the phone run less necessary: twelve milestones have never been on a phone.
- M5c (own server) and M9 (rules between releases) stay behind 1.0, as M7's rest does: a widget, opening a safe link at once, "Shorten" in the menu of a selected text.

Considered and not taken:

| Idea | Why not |
|---|---|
| Tracing by itself after a scan (Q9) | It would visit every scanned site, and tell it that you scanned its code. One tap does it today |
| A list of dangerous sites in the app | Decided on 2026-12-26 (Q21): 11 MB, stale within hours |
| Keeping a checked link in the Library | Worth it, but a new kind of item touches the database, the export file and every filter. The best next step after the phone run |
| "Open" for payment and one-time-code links | Those apps scan their codes themselves, safer than by way of us |
| A Baseline Profile of our own | It would put the reproducible build at risk (M8a). Loading the engine early gets the bigger part |

## 5. Buttons and pills

No new kind of control, no pill. One key in a place that had room for it: "Search the web", on a product, 40 dp like the others, the third of at most three. On a text it is a quiet word below the keys.

## 6. How this was checked, and what wasn't

- Read: every module's code, the documents that `handoff.md` names. Run: the release build, a throwaway test of the engine with 125 links, its times.
- Not checked here: anything on a phone.
- This review and the plan have the same author.
