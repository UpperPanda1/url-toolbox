# Next steps

**Date:** 2026-12-19, updated 2027-01-02 · **Status:** M0 to M2b, M5a, M4a, M4b, M3a, M5b, M6, M3b, M8a, M7a, M7b, M7c, M7d and M7f done (see [CHANGELOG](../CHANGELOG.md)).
Next is **your first phone run** (step 6b, ten steps to begin with), then **M8b, the release**. The app has everything your brief asks for, and since 2027-01-02 the age of a site, cards for many more codes, old copies of dead pages and lists. Until the phone run nothing more is built unless you ask for it by name. A new session starts with the [handoff](handoff.md).

The plan has been reviewed fifteen times. [2026-12-23](reviews/2026-12-23-app-and-plan-review.md) reviewed the app itself and
changed the order; [M5a to M8](reviews/2026-12-23-plan-review-m5a-m8.md), later that day, kept the order and tightened M5a. [M4 to M8](reviews/2026-12-24-plan-review-m4-m8.md), on 2026-12-24, split M4; [M3 to M8](reviews/2026-12-24-plan-review-m3-m8.md), later that day, split M3; [M3a to M8](reviews/2026-12-24-plan-review-m3a-m8.md), last, moved M3b behind M6. On 2026-12-26 the [whole app was reviewed](reviews/2026-12-26-app-review.md): 21 findings fixed, the order unchanged. Later that day [those fixes were checked](reviews/2026-12-26-fixes-and-m5b-review.md): two weren't enough, one older fault was found, all fixed; M5b no longer waits for a phone test. A [third review](reviews/2026-12-26-plan-review-m6-m8.md), the same day, made M6 VirusTotal alone and moved what your brief doesn't name behind 1.0, apart from export and import. The [next](reviews/2026-12-27-plan-review-m3b-m8.md), on 2026-12-27, let export and import go ahead of the phone run, split the release into Claude's part and yours, and found what stands in its way. The [latest](reviews/2026-12-28-plan-review-m8.md), on 2026-12-28, kept the order and found that the app people will install had never been started anywhere; since then every change of the app does that on two emulators. The [thirteenth](reviews/2026-12-28-app-and-roadmap-review.md), the same day, checked the app itself again, compared it with others on F-Droid, and took the useful half of M7 ahead of the release. The [fourteenth](reviews/2026-12-29-feature-complete-review.md), on 2026-12-29, asked whether the app is feature complete: it is, but for a fault in reading small barcodes and two things that others have, all built the same day. The [fifteenth](reviews/2027-01-02-what-comes-next-review.md), on 2027-01-02, measured where the app is weaker than it could be: scam sites that are only days old look fine, and many everyday codes show as raw text, one of them a secret; both are built, with two small things more. This page has the order and the reasons for it; the
[roadmap](roadmap.md) has what each milestone contains.

## Critical path

```
done ─▶ your first phone run ─▶ M8b release 1.0 ─▶ if you want them: M7e, M5c, M9
```

| Step | Why here |
|---|---|
| M5a | ✓ Built 2026-12-23 |
| M4a | ✓ Built 2026-12-24. Finishes the Make tab: a QR code from a link or any text, as your brief asks |
| M4b | ✓ Built 2026-12-24. Forms for Wi-Fi, contacts and the like: your choice (Q19) |
| M3a | ✓ Built 2026-12-25. Folders, tags, labels and search, on a scan's result, too |
| M5b | ✓ Built 2026-12-26. Keys kept encrypted, T.LY, TinyURL without its countdown page, SmartLnks by way of its website |
| M6 | ✓ Built 2026-12-26. The last part of your brief: what VirusTotal knows about a link, with your own key |
| M3b | ✓ Built 2026-12-27. Export and import: two buttons in Settings. Not in your brief, but the test build on your phone can't be updated to the released app, because the two are signed differently: without a file, everything saved in it is lost then. The same when a phone breaks. It touches nothing a phone run could change, so it doesn't wait for it (since 2026-12-27) |
| M8a | ✓ Built 2026-12-28. What a release needs and Claude can do: newest cleaning rules, accessibility check, store pictures and text, version 1.0.0, F-Droid's recipe |
| M7a | ✓ Built 2026-12-28. You asked for more comfort and features: a shared picture, shortcuts, a tile, web search for products; and better answers for the links people meet today |
| M7b | ✓ Built 2026-12-29. The barcode on small packages reads right; a saved barcode can be shown at a till; a checked link can be kept. The last one is cheaper before 1.0: an older app can't import what it doesn't know ([review](reviews/2026-12-29-feature-complete-review.md) H4) |
| M7c | ✓ Built 2027-01-02. 86 of 100 https phishing links get no warning offline. Many of their sites are only days or weeks old, and Check can ask for that now. Free, no account ([plan](superpowers/plans/2027-01-02-m7c-site-age.md)) |
| M7d | ✓ Built 2027-01-02. The key behind somebody's login codes was saved and shown like any text: a fault. Packages, payments, eSIMs and boarding passes have words, too ([plan](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md)) |
| M7f | ✓ Built 2027-01-02. You chose both: an old copy of a page that is gone, and selected items as one list ([plan](superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md)) |
| Phone run | **Next, and the only thing the release waits for.** Nineteen milestones have never been on a phone. **The release doesn't happen before it**, and the earlier it is, the cheaper what it finds |
| M8b | What only you can do: release key, merge, tag, 1.0 on GitHub, then the request to F-Droid when its six months are over ([checklist](fdroid-checklist.md)). Claude prepares each step |
| M7e, M5c, M9 | Several codes in a row; your own spoo.me server; rule updates between releases. Not in your brief, so after 1.0 and only if you want them (Q16, Q18, Q21) |

## Implementation readiness (checked 2026-12-23)

Evidence tags as in [testing.md §5](testing.md#5-evidence-tags). M0–M1b rows are history now; see the
CHANGELOG.

| Milestone | Needed | Status |
|---|---|---|
| M2a | Native decoder, emulator decoding, database, backup rules | ✓ built 2026-12-22 ([plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md)); the release build stays reproducible with zxing-cpp; the CI emulator workflow decodes the sample pictures and creates the schema on the platform SQLite |
| M1c | Reproductions, design rules | ✓ built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m1c-trust-identity.md)) |
| M2b | Camera screen without a device | ✓ built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m2b-scanner-screen.md)); live scanning, light, focus and the 150 ms budget are on your phone-test list |
| M4a | Encoder, looks, UI plan | ✓ built 2026-12-24 ([plan, As built](superpowers/plans/2026-12-24-m4a-qr-maker.md)); ◐ how real phones read the looks, and the brightness in Full screen, are for your phone |
| M4b | Formats, UI plan | ✓ built 2026-12-24 ([plan, As built](superpowers/plans/2026-12-24-m4b-qr-forms.md)); ◐ how iPhones read a text message code is for a phone |
| M3a | Database, UI plan | ✓ the schema of M2a is enough; ✓ queries and the new Undo tried out with this project's Room; ✓ built 2026-12-25 ([plan, As built](superpowers/plans/2026-12-24-m3a-library.md)), also tested on Android 8's own SQLite; ◐ smooth scrolling and the five colours are for your phone |
| M5a | Services' contracts, UI plan | ✓ spoo.me, is.gd, v.gd and TinyURL's notice read 2026-12-23; ✓ built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m5a-shortener.md)); ◐ the live services can only be tried on your phone |
| M5b | Shortener contracts | ✓ spoo.me and is.gd re-read 2026-12-23; T.LY from its docs on 2026-12-19 (the site refused reading on 2026-12-23 and 2026-12-26); SmartLnks as a hand-off needs none; TinyURL [verified] from its OpenAPI 2.4.2 spec. Live smoke tests: owner's machine, tokens in environment variables |
| M6 | VirusTotal's interface, UI plan | ✓ looking up, sending in, waiting, errors and limits read 2026-12-26 ([plan](superpowers/plans/2026-12-26-m6-virustotal.md)); ✓ built 2026-12-26 ([As built](superpowers/plans/2026-12-26-m6-virustotal.md#as-built-2026-12-26)); ◐ no real answer seen, its host is blocked in the sandbox: for your phone |
| M3b | File format, Android's file window, UI plan | ✓ tried out with this project's database and engine 2026-12-27: 10,000 items out and in, broken and hostile files ([plan](superpowers/plans/2026-12-27-m3b-export-import.md)); ✓ built 2026-12-27 ([As built](superpowers/plans/2026-12-27-m3b-export-import.md#as-built-2026-12-27)); ◐ real file apps and clouds are for your phone |
| M8a | Rules, store files | ✓ built 2026-12-28 ([As built](superpowers/plans/2026-12-28-m8a-ready-for-the-store.md#as-built-2026-12-28)); ◐ TalkBack by ear is for your phone |
| M7a | Android's rules for shortcuts and tiles, the engine's data | ✓ built 2026-12-28 ([As built](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#as-built-2026-12-28)); ◐ the tile, the shortcuts and sharing from real apps are for your phone |
| M7b | The reader's real answers for every kind of barcode, a writer for each | ✓ built 2026-12-29 ([As built](superpowers/plans/2026-12-29-m7b-keep-and-show.md#as-built-2026-12-29)); ◐ whether a till reads a barcode off your phone is for your phone |
| M7c | Registers, list of them, UI plan | ✓ built 2027-01-02; ✓ asked about 370 times 2027-01-02: 94 of 100 phishing sites have a register on the list, answers take 0.1 to 0.7 s; ✓ list is CC0, 7 KB; ✓ the app's own code got real answers from nine registers; ◐ whether .xyz and .icu answer a phone is for your phone |
| M7d | Formats, UI plan | ✓ built 2027-01-02, each format by its own document and its printed examples; ◐ real codes, authenticators, banks' apps and Android's eSIM page are for your phone |
| M8b | Repository, key, release workflow | ✓ the repository is public again (2026-12-27, Q12); ✗ **F-Droid wants six months of public development first**, so from 2027-06-19 unless an exception fits (Q25); ✗ `main` holds only the licence; ✗ `release.yml` has never run on GitHub, so a dry run comes first: it starts by itself with the pull request to `main`; ○ release key; ○ Q14, Q23, Q25 |

What stands in the way of M8b is in its row. Each open choice has a default that work follows until you answer.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review the branch, then ask for a pull request when you want it on `main` (none is opened until you ask) | You | Branch merged |
| 2 | ✓ M0, M1a, M1b and M1b's completion check (done 2026-12-20/21, see CHANGELOG) | Claude | Done |
| 3 | ✓ Plan review of M2–M8 ([review](reviews/2026-12-22-plan-review-m2-m8.md), 2026-12-22) | Claude | Docs match the new plan |
| 4 | ✓ M2a built 2026-12-22: spike, `FindingCopy` in `:core:ui`, `:core:payload`, `:core:barcode` + CI emulator workflow, `:core:database` and `:core:data` + backup rules (CHANGELOG) | Claude | Done |
| 5 | ✓ Review of the app and the plan ([review](reviews/2026-12-23-app-and-plan-review.md), 2026-12-23) | Claude | Docs match the new plan |
| 6 | Answer Q16 (order), Q18 (own server, expiry, password), Q20 (favourites), Q21 (rule updates, blocklists), Q22 (VirusTotal's verdict), Q24 (a table, emptying the Library), Q26 (from how many days a site counts as new) and Q27 (login keys not saved by themselves) in the [decisions log](open-questions.md). Q12 (public or private), Q14 (APK shape) and Q23 (registering with Google) can wait for M8b | You | Answers in the decisions log; defaults apply meanwhile (Q15, the look, was approved 2026-12-23) |
| 6a | ✓ M1c built 2026-12-23: verdict and link-finding fixes, tab state, the app's own look (CHANGELOG) | Claude | Done |
| 6b | **First phone run, any day.** Nineteen milestones have never been on a phone. Two reasons not to put it off: what it finds gets dearer with every layer on top, and during 2027 Android will ask more of apps that don't come from a known store; from when, Google doesn't say (Q23). The released app can't take over what this build has saved, but a file can bring it along: export before you change (step 24 below). In GitHub, open the newest green CI run that has `phone-…` under Artifacts, download it (one zip of about 20 MB, kept 7 days; you need to be signed in) and install the `app-arm64-v8a-debug.apk` in it. If the phone refuses it as not made for it, tell Claude: the build for all phones isn't kept any more. *GitHub's storage was full on 2026-12-27; since 2026-12-28 new builds are kept again.* Newer builds from this branch install over it and keep your saved items; if Android says the app conflicts with the installed one, uninstall that first. Then do the [short list](#the-short-phone-list) below, the ten marked ones first; the full lists stay in the [CHANGELOG](../CHANGELOG.md) | You | What you saw, in a message |
| 6c | ✓ M2b built 2026-12-23: scanner, results for every kind of code, Library list, Settings (CHANGELOG) | Claude | Done |
| 6d | ✓ M5a planned 2026-12-23: services read again, UI section with a mock, implementation plan, review of M5a–M8 ([review](reviews/2026-12-23-plan-review-m5a-m8.md)) | Claude | Done |
| 6e | ✓ M5a built 2026-12-23: Make tab with four services, "Shorten" on every link's result, short links in the Library (CHANGELOG) | Claude | Done |
| 6f | ✓ M4a planned 2026-12-24: looks measured, UI section with a mock, implementation plan, review of M4–M8 ([review](reviews/2026-12-24-plan-review-m4-m8.md)) | Claude | Done |
| 6g | ✓ M4a built 2026-12-24: QR codes in the Make tab, "Make QR code" on every result, made codes in the Library (CHANGELOG) | Claude | Done |
| 6h | ✓ M4b planned and built 2026-12-24: forms for Wi-Fi, contact, email, phone and text message; plan of M3 to M8 reviewed (CHANGELOG) | Claude | Done |
| 6i | ✓ M3a planned 2026-12-24: queries and Undo tried out, UI section with a mock, implementation plan, review of M3a–M8 ([review](reviews/2026-12-24-plan-review-m3a-m8.md)) | Claude | Done |
| 6j | ✓ M3a built 2026-12-25: labels, folders, tags, search, several items at once (CHANGELOG) | Claude | Done |
| 6j2 | ✓ Whole app reviewed 2026-12-26, 21 findings fixed; one of them stopped the app on Android 8 to 12 ([review](reviews/2026-12-26-app-review.md)) | Claude | Done |
| 6k | ✓ The app review's fixes checked, four more findings fixed; M5b planned with a mock 2026-12-26 ([review](reviews/2026-12-26-fixes-and-m5b-review.md)) | Claude | Done |
| 6l | ✓ The mock agreed to, M5b built 2026-12-26 ([plan, As built](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)) | You, Claude | Done |
| 6m | ✓ M6 planned 2026-12-26: VirusTotal's pages read, screens with a [mock](design/mockups/virustotal.png), implementation plan, review of M6 to 1.0 ([review](reviews/2026-12-26-plan-review-m6-m8.md)). The failing screenshot in CI explained and fixed; the Trace key is 40 dp for every link | Claude | Done |
| 6n | ✓ The mock agreed to, M6 built 2026-12-26, reviewed by a second reviewer and fixed ([As built](superpowers/plans/2026-12-26-m6-virustotal.md#as-built-2026-12-26)) | You, Claude | Done |
| 6o | ✓ M3b planned 2026-12-27: tried out first, screens with a [mock](design/mockups/export.png), seven tasks, review of M3b to 1.0 ([review](reviews/2026-12-27-plan-review-m3b-m8.md)) | Claude | Done |
| 6p | ✓ The mock agreed to, M3b built 2026-12-27, reviewed by a second reviewer and fixed ([As built](superpowers/plans/2026-12-27-m3b-export-import.md#as-built-2026-12-27)) | You, Claude | Done |
| 6q | Whenever your phone notes come: fix what they show first, each with a test that fails first | You, then Claude | Your notes, in a message |
| 6r | ✓ M8a planned and built 2026-12-28 ([review](reviews/2026-12-28-plan-review-m8.md), [As built](superpowers/plans/2026-12-28-m8a-ready-for-the-store.md#as-built-2026-12-28)) | Claude | Done |
| 6s | ✓ The app checked again, M7a planned and built 2026-12-28 ([review](reviews/2026-12-28-app-and-roadmap-review.md), [As built](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#as-built-2026-12-28)) | Claude | Done |
| 6t | ✓ "Is our feature complete?" answered, M7b planned and built 2026-12-29 ([review](reviews/2026-12-29-feature-complete-review.md), [As built](superpowers/plans/2026-12-29-m7b-keep-and-show.md#as-built-2026-12-29)) | Claude | Done |
| 6u | ✓ "What comes next?" answered, M7c and M7d planned with mocks 2027-01-02 ([review](reviews/2027-01-02-what-comes-next-review.md)) | Claude | Done |
| 6v | ✓ The mocks agreed to, two small extras chosen (M7f) | You | Done |
| 6w | ✓ M7c, M7d and M7f built 2027-01-02, reviewed by two other reviewers and fixed | Claude | Done |
| 7 | **Owner to decide:** check each of the about 386 "official" domains from M1a in `lists/brands.json` against the brand's own site and add a source note (the list was written from knowledge in M1a, not from a published source; a wrong entry silences a warning, a missing one causes a false one, as `telegra.ph` did). The ones added in M1c have a source (libraries.md). Wikidata's "official website" property would be a citable source, but wikidata.org is blocked from the sandbox, so a script for it would run on your machine | You, then Claude | Each domain confirmed or listed as unconfirmed |
| 8 | ✓ Settled as a default 2026-12-26: no blocklists. The free one is about 11 MB and changes every 2 hours, OpenPhish forbids passing its data on, and VirusTotal answers for the link you ask about ([review](reviews/2026-12-26-plan-review-m6-m8.md) N4, Q21) | You can turn it back | Decisions log |
| 8a | M8b, step by step in the [F-Droid checklist](fdroid-checklist.md), phases A, D, E and F. Two answers help now: may the branch go to `main`, and do you already look after an app on F-Droid (Q25)? | You, Claude prepares | 1.0 on GitHub, later on F-Droid |
| 9 | Run `scripts/live_shorten.py` on your computer, with your TinyURL key (free) and your T.LY key, if you have one, in environment variables. Or try both in the app | You | What the script prints; it never prints a key |

Plans for each milestone are written when it starts, so they use the code that exists rather than
guesses.

## The short phone list

Thirty-eight steps out of the long lists in the CHANGELOG: the ones whose answer could change what is built next. Install as step 6b says; have a second screen with a QR code ready.

**Ten to begin with: 1, 4, 5, 7, 8, 9, 13, 23, 24 and 31.** They decide whether 1.0 can come out. The others can follow on any day, in any order.

1. Open the app, tap Allow camera, scan a QR code, a tiny one, and the barcode on a product. Is it quick?
2. In the camera's top left corner is a number. Tell me the usual one and the highest.
3. Close a result with the code still in view: it stays closed. Point away and back: it opens again.
4. Scan your own Wi-Fi code and tap Connect. Does the phone join?
5. Go to another tab: Android's green camera dot goes out within a few seconds.
6. Share a link from a browser to URL Toolbox, then press Back: you are in the browser again.
7. Paste a short link in Check and tap Trace: each step shows, and where it ends.
8. Make: shorten one harmless link with each of the four services, and open each short link. On spoo.me's website, without signing in: can you see your link's clicks?
9. Library: swipe a row away, Undo, tap a row.
10. Compare the buttons and Linky with the [mock](design/mockups/identity.png): right size on a real screen?
11. Change your wallpaper: the app takes its colours, and the text stays easy to read.
12. Leave it scanning for five minutes: does the phone get warm?
13. Make, QR code: type a link and scan the code with another phone's camera app. Each of the three looks once.
14. Share a code to a chat app: is the preview there, and does the received picture scan?
15. Make, Kind, Wi-Fi: fill in your own network, and let another phone join with the code. An iPhone, too, if there is one.
16. Scan something, open Organise on the result: give it a name with a colour, a new folder and a tag. Quick enough while standing there? Then find it in the Library by each of them.
17. Library: hold a row, tap two more, Folder, Undo. Do you see the five label colours apart?
18. If you can borrow a phone with Android 8 to 12: check a link copied from Google's search results (it starts with `google.com/url?`). The app stays open and shows the real link.
19. Trace links to a few ordinary sites you know, a newspaper and a shop. Each ends at the site, not with "redirects with a script".
20. Settings, Keys: add a free TinyURL key, then shorten a link with tinyurl.com. The short link opens without the countdown page. With a T.LY key, the same there.
21. Make, smartlnks.com: does their page take your link, and is the short link in the Library after you paste it back?
22. Settings, Keys: add a free VirusTotal key (Get a key leads to the page; you need an account there). In Check, look up `https://www.wikipedia.org/`, then have a page of your own scanned. Does the count match VirusTotal's own page behind "See the report", and how long does the scan take?
23. Settings, Library, Export: save the file in Downloads, then once more in a cloud app, if you use one. Is "Exported … items." said both times?
24. Delete something in the Library, then Settings, Import: choose the file. The question names what is new, and afterwards it is back, with its folder and tags. Import it again: "Everything in this file is in your library already."
25. Turn TalkBack on (Android's Settings, Accessibility), open Check, paste a link and go through the screen by swiping. Does every button say what it does, and is the verdict read out by itself?
26. Settings, About: "Source code and questions" opens the project's page in your browser. The version says "1.0.0-test".
27. Hold a picture with a QR code in your gallery or a chat, share it to URL Toolbox: the result opens. Back: you are in the other app again.
28. Hold the app's icon: Scan, Check, New QR. Copy a link first, then tap Check: it is there. Type something in Make, leave, tap New QR: it is still there.
29. Edit your Quick Settings and drag in "Scan a code". Tap it, once with the phone locked, too.
30. Scan a product and tap "Search the web": which app opens, and does it find the product?
31. Scan the barcode on a loyalty or library card, tap "Show barcode" and turn the phone if the bars run along it. Does another phone read it, and next time you shop, the till?
32. Check a link and tap Save at the end of the page. Give it a folder under Organise, find it in the Library, then "See in Check": it says "Saved to Library".
33. Check `https://www.wikipedia.org/` and tap "Look up age": "Registered 25 years ago" or so. Then a site somebody you know has just put up, and one that ends in `.xyz`.
34. Scan the code a website shows when you turn on login codes (two-step login), a test account is enough: the key is hidden, "Not saved" stands below, and "Open in authenticator" opens your authenticator app.
35. Scan a bill with a payment code, without paying: name, account and amount are those on the paper.
36. Scan a package with a small square code beside the bars, medicine above all: number, use-by date and batch are those printed on it. Then a boarding pass, if you have one.
37. Check a link to a page that is gone, `https://www.example.com/gone-page`, and trace it: "Look for an old copy" opens web.archive.org in your browser. (Example.com answers 404 there.)
38. Library: hold a row, tap two more, "Copy list", paste it into a note: one line for each.

## Gates between milestones

Each milestone ends only when:
1. Its exit criteria in the [roadmap](roadmap.md) are met.
2. CI is green: the gate in [testing.md §1](testing.md#1-the-gate), APK checks, reproducibility.
3. A whole-branch review (fresh reviewer) passes; findings fixed or written down.
4. Docs are updated: CLAUDE.md, the relevant design doc/ADR, CHANGELOG (with the owner's phone-test list).
5. Commits are small: one per plan step (owner's request, 2026-12-19).

## Execution approach

Every milestone so far was built in one session, step by step, with a fresh read-only reviewer at the
end ([M0+M1a review](reviews/2026-12-20-m0-m1a-code-review.md), [M1b review](reviews/2026-12-20-m1b-code-review.md))
and, for M1b, a completion check against the plan. Keep that for later milestones; use subagents for
independent pieces of work, each with a brief that stands alone. Push a few commits at a time: a newer push
cancels the CI run of the one before it. CI minutes are free only while the repository is public (Q12): a push takes 26, with the emulators 39.

## What could change the plan

| Trigger | Response |
|---|---|
| AGP 9 built-in Kotlin breaks KSP/Hilt | Opt out of built-in Kotlin (documented flag) and record in libraries.md |
| Reproducibility can't be achieved with zxing-cpp's native libraries (M2a spike) | Ship a ZXing-Java build flavour for F-Droid |
| The native library fails on the 16 KB-page emulator | Check the APK's zip alignment first (AGP aligns uncompressed `.so`); the library itself is 16 KB-aligned [measured] |
| Corpus shows > 5 % false CAUTION on benign URLs | Tune thresholds/data, not code paths; update url-safety-engine.md |
| APK exceeds 8 MB per ABI at M2a (native library) | Audit dependencies (APK Analyzer); drop or replace the largest |
| t.ly answers differently than its docs said in 2026-12-19 | `live_shorten.py` prints the names of the fields; correct `TlyApi` and its recorded answers |
| A register changes its address | The list is renewed with every release (`gen_registers.py`, M7c); until then the card says that the register can't be reached |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
