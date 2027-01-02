# Roadmap

**Date:** 2026-12-19, updated 2027-01-02 · **Status:** Accepted (owner, 2026-12-19); M2a built 2026-12-22; M1c added, M5 split and the order changed on 2026-12-23 (default until the owner answers Q16); M5a built the same day; M4 split, M4a and M4b built, M3 split and M3b moved behind M6 on 2026-12-24; M3a built 2026-12-25; M5b and M6 built 2026-12-26; M3b built and M8 split 2026-12-27; M8a built 2026-12-28 (reviews: [the release](reviews/2026-12-28-plan-review-m8.md), [M3b to 1.0](reviews/2026-12-27-plan-review-m3b-m8.md), [M4](reviews/2026-12-24-plan-review-m4-m8.md), [M3](reviews/2026-12-24-plan-review-m3-m8.md), [M3a](reviews/2026-12-24-plan-review-m3a-m8.md))

**Build order: M1c (done) → M2b (done) → M5a (done) → M4a (done) → M4b (done) → M3a (done) → M5b (done) → M6 (done) → M3b (done) → M8a (done) → M7a (done) → M7b (done) → M7c (done) → M7d (done) → M7f (done) → the first phone run → M8b, release 1.0.** Nothing that touches the camera is built before the phone run ([review](reviews/2027-01-02-what-comes-next-review.md) §4). After 1.0, each only if the owner wants it: M7e, M5c, M9. The numbers are names, kept so links in older
documents still work; they no longer give the order ([review, 2026-12-23](reviews/2026-12-23-app-and-plan-review.md) P1–P5).

Milestones are ordered by dependency and risk, not by the numbering in the owner's brief. The URL
engine comes first because scanning (auto-clean, warnings), the inspector and the shortener all use it.
Each milestone ends with: tests green in CI, docs updated (CLAUDE.md, the relevant design doc,
changelog), and the owner's phone-test list (the development sandbox has no device or emulator).

## Milestone overview

| # | Milestone | Delivers | Depends on |
|---|---|---|---|
| M0 | Foundation | Buildable skeleton, CI, design system v0, F-Droid-ready build config | — |
| M1a | URL engine core | Pure-Kotlin offline cleaning, lookalike analysis and verdicts, fully tested | M0 |
| M1b | Check screen + tracer | Redirect tracer, verdict UI, share/VIEW/PROCESS_TEXT entry, browser hand-off | M1a |
| M1c | Trust and identity | Wrong verdicts fixed, several links per text, tabs that keep their state, the app's own look | M1b, M2a |
| M2a | Scan engine + storage | Native-library spike, payload parsers, zxing-cpp adapter and CI emulator job, Room schema v1 and saved scans, backup rules | M1b |
| M2b | Scanner screen | CameraX scanner, image import, typed result sheets, auto-clean/analyse, auto-save, plain history list with delete, first Settings screen | M1c, M2a |
| M3a | Library: organise | Label, folder and tags on every saved result, folders and tags as places in the Library, search, several items at once, on the M2a schema | M2b; best after M4a and M5a |
| M3b | Library: take it along | Export into one file and import, without losing or doubling anything ([plan](superpowers/plans/2026-12-27-m3b-export-import.md)) | M3a; after M6. Not the phone run (2026-12-27) |
| M4a | QR maker | A code from a link or any text as you type, three measured looks, share, save as PNG, full screen, "Make QR code" on results, save to library | M2a (schema), M5a (Make tab, hand-over) |
| M4b | Forms for QR codes | Wi-Fi, contact, email, phone, text message (decisions log Q19) | M4a, M2a (payload builders) |
| M5a | Shortener without keys | spoo.me, is.gd, v.gd, keyless TinyURL, custom ending, "Shorten" on every link's result, results saved | M1c, M2a (schema), M2b (Library list, sheet) |
| M5b | Keys, T.LY and SmartLnks | Page Keys in Settings, keys encrypted on the phone, T.LY and TinyURL and spoo.me with a key, SmartLnks as a hand-off ([plan](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)) | M5a |
| M5c | Own spoo.me server | A server of one's own for spoo.me; small, on the page Keys. After 1.0, if wanted (decisions log Q18) | M5b |
| M6 | VirusTotal | Look a link up with the person's own free key, and have it scanned ([plan](superpowers/plans/2026-12-26-m6-virustotal.md)) | M1, M5b (the encrypted key store) |
| M7a | More ways in, sharper answers | Pictures from the share sheet, shortcuts, a tile, web search for products; QR-service short links, login codes, more trackers, fewer false alarms; a quick first check ([plan](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md)) | M8a; before the release (owner, 2026-12-28) |
| M7b | Keep a link, show a barcode | A checked link kept in the Library, a scanned barcode shown again full screen, small barcodes read right ([plan](superpowers/plans/2026-12-29-m7b-keep-and-show.md)) | M7a; before the release (2026-12-29) |
| M7c | Age of the site | One tap asks the register when a site began; under 30 days it is "Careful" ([plan](superpowers/plans/2027-01-02-m7c-site-age.md)) | M1b, M6 (its card) |
| M7d | Codes that explain themselves | Login keys and eSIMs hidden and not saved unasked; a warning on codes that forward calls; packages, payments and boarding passes in words ([plan](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md)) | M2a, M3b |
| M7f | Old copies and lists | A page that is gone offers its copies on web.archive.org; selected items of the Library copied or shared as one list ([plan](superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md)) | M1b, M3a |
| M7e | Several codes in a row | Scan one after the other. After the phone run, if wanted (Q16) | The first phone run |
| M8a | Ready for the store | Newest cleaning rules, accessibility check, store pictures and text, version 1.0.0, F-Droid's recipe | M3b |
| M8b | Release 1.0 | Repository public, release key, merge to `main`, dry run, tag, request to F-Droid | M8a, the first phone run and what it finds, Q12, Q14, Q23 |
| M9 | Rule updates | Opt-in updates of the cleaning rules between releases, split off M6 on 2026-12-26. After 1.0, if wanted (Q21) | M8b |

Order changed by the owner on 2026-12-20 (decisions log Q11): VirusTotal is part of the owner's
feature 4, so it now comes before the integrations, which are extras from the competitive analysis.
M2 was split into M2a and M2b on 2026-12-22 ([plan review](reviews/2026-12-22-plan-review-m2-m8.md)
N1, N3): scans are saved automatically (Q8), so the database comes with the scanner, not after it.

**MVP (v0.1, internal):** M0–M2b with M1c (scans saved, plain history list). Detailed plans:
[M0](superpowers/plans/2026-12-19-m0-foundation.md), [M1a](superpowers/plans/2026-12-19-m1a-url-engine-core.md),
[M1b](superpowers/plans/2026-12-20-m1b-check-screen-tracer.md), [M2a](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md),
[M1c](superpowers/plans/2026-12-23-m1c-trust-identity.md), [M2b](superpowers/plans/2026-12-23-m2b-scanner-screen.md); see [next-steps.md](next-steps.md).
**Public beta (v0.5):** + M5a, M4a, M4b, M3a.
**1.0 on F-Droid:** + M6, M3b, M8a, M7a, M7b, M7c, M7d, M7f, M8b. Then M7e, M5c and M9, if wanted ([review](reviews/2026-12-26-plan-review-m6-m8.md) N2, N7).

## M0 · Foundation

- Gradle: version catalog, `build-logic` convention plugins, only the modules M0 needs ([ADR-0008](adr/0008-modularization.md)).
- First task is a **toolchain spike**: AGP 9.5 built-in Kotlin + KSP + Hilt + Compose compiler build together; detekt compatibility.
- App id `io.github.upperpanda1.urltoolbox` (decided), `minSdk 26`, `targetSdk 37`, R8 full mode,
  resource shrinking, ABI splits, `dependenciesInfo` disabled, no build timestamps.
- Theme: dynamic colour + fallback scheme, Pixelify Sans / JetBrains Mono subsets, stepped-corner `Shape`,
  first pixel icons, Linky placeholder.
- Navigation 3 shell with the four destinations and settings; edge-to-edge; predictive back.
- CI on GitHub Actions: lint, detekt, ktlint, unit tests, assembleRelease, APK size report, reproducibility check.
- Fastlane metadata skeleton; `CHANGELOG.md`; contribution guide.
- **Exit:** empty app runs on API 26 and 37 emulators; CI green; APK size baseline recorded.

## M1a · URL engine core (pure Kotlin)  ·  M1b · Check screen + tracer

- `:core:url`: extractor, parser, ClearURLs engine + own overrides, offline analysers (all findings in
  [url-safety-engine.md](design/url-safety-engine.md)), confusables generator task, popular-domains
  and shortener lists, verdict scoring. Test-first, ≥ 90 % line coverage.
- `:core:network`: client factory, guarded DNS, HTTPS-only interceptor, redirect tracer (hop
  outcomes in url-safety-engine.md §4).
- `:core:ui` (shared `UrlText` that keeps the registrable domain on one line, verdict card) and
  `:core:datastore` (first-use tracer note; auto-trace opt-in, decisions log Q9), because the Check
  screen needs them and the scanner reuses them in M2b.
- Check screen: paste field, verdict card, reasons, cleaning diff with restore, trace view, open / copy /
  share; Custom Tabs or chooser to open in the real browser.
- Entry points: share target, `PROCESS_TEXT`, `ACTION_VIEW` http/https ("Open with URL Toolbox").
- **Exit:** ≥ 300 analyser test cases; tracer passes the MockWebServer suite, one test per hop
  outcome; 20 phishing-style samples from public lists added to the offline corpus (a JVM test, never
  visited) with correct warnings; the owner's phone-test list covers the share sheet, text selection,
  "Open with", browser hand-off and tracing a few harmless short links.
- **Status:** M1a and M1b met their exit criteria on the JVM (2026-12-20/21; evidence in the
  [M1b completion check](reviews/2026-12-21-m1b-completion-check.md)); the phone tests are the owner's.

## M1c · Trust and identity (built 2026-12-23)

Came first because the scanner reuses the verdict card, the buttons and the verdicts, and starts storing
verdicts on the phone. Findings A1–A17 and the tests that showed them are in the
[review](reviews/2026-12-23-app-and-plan-review.md) §1.

1. **Verdicts that don't overclaim** (`:core:model`, `:core:url`): `Verdict.UNKNOWN` for a short link whose
   destination isn't known (A2); a trace that ends on a shortener or on a page with a script redirect is
   never "No warnings found" (A1); plain HTTP on a private address is "Careful", not "Danger" (A7);
   brand + login word without a hyphen (A8); self-redirects without cookies reworded (A16).
2. **Finding links** (`:core:url`): links glued to text and full-width punctuation (A3); every link in the
   text inspected, the worst first (A4); the matched text kept, so Clean link works in place (A11).
3. **Tracing** (`:core:network`): one GET after any HEAD error except 429 (A9).
4. **Navigation** (`:app`): each tab keeps its state; Back after a share returns to the other app; typed
   text survives process death (A5, A6).
5. **Identity** (`:core:designsystem`, `:core:ui`): the pixel key, Linky as a chain link, the
   neutral card, the "Careful" word, a dark start-up window (A14), as planned in
   [ui-build-plan.md §4.12](design/ui-build-plan.md).
6. **Check screen rework** on those parts (A10, A13, A15, A17).
- **Exit:** each of A1–A11 has a test that failed first; the corpus still has no honest link at danger and at
  most 5 % at caution; every Check golden re-recorded and opened; fresh review fixed; the owner's phone
  list includes the new look.

## M2a · Scan engine and storage (no new screen)

Built first so the scanner screen stands on reviewed, tested parts, the way M1a carried M1b.

- **Spike first** ([plan review](reviews/2026-12-22-plan-review-m2-m8.md) N6, N7): add zxing-cpp and
  CameraX to a new `:core:barcode`; build the release twice and compare; keep the already-stripped
  `.so` files as shipped (`packaging.jniLibs.keepDebugSymbols`), since F-Droid reports stripping as a
  cause of non-reproducible builds; `check_apk.py` checks 16 KB zip alignment and ELF segment alignment;
  record the APK size change; decide how F-Droid builds the APK (decisions log Q14); confirm a Room 3
  `@Fts4` query runs on the platform driver in a Robolectric test (review finding R13).
- **Shared wording:** move `FindingCopy` and its strings from `:feature:check` to `:core:ui` (N3), so
  the scan result sheet words reasons exactly as the Check screen does.
- **`:core:payload` (pure JVM, N9):** parse and build URL, Wi-Fi, vCard/MeCard, mailto, tel, sms, geo,
  calendar event, EAN/UPC (check digit) and plain text. Test-first, hostile-input property tests
  ("never throws"), round-trip property tests (`parse(build(x)) == x`), Kover gate 90 %.
- **`:core:barcode`:** `BarcodeDecoder` over zxing-cpp (`ImageProxy` and `Bitmap`), tested with a fake
  on the JVM; `BarcodeEncoder` over ZXing core lands with M4 (since 2026-12-24: `QrEncoder` in `:core:qr`, M4a).
- **CI emulator job** (testing.md layer 3b): decodes a bundled set of sample barcode images with
  zxing-cpp, on API 37.2 for pushes that touch these modules, API 26 and a 16 KB-page image on demand
  and before the milestone ends. Its own workflow file (`emulator.yml`), because GitHub filters paths
  per workflow, not per job.
- **`:core:database`:** Room 3 schema v1 from [data-model.md](design/data-model.md) in full (items,
  folders, tags, search), schema exported from the first commit; scan repository with duplicate
  counting and retention applied on app open in `:core:data`; DAO tests on Robolectric.
- **Backup rules:** the library is left out of Android's cloud backup (owner, 2026-12-22, decisions log
  Q13; N2).
- **Exit:** gate green with the new Kover gate; emulator job decodes every sample; release builds
  reproducible with the native library; `check_apk.py` passes the alignment checks; fresh review fixed.
- **Status:** built 2026-12-22 (CHANGELOG; [plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md)). Exit criteria met on the JVM, in the release build and on the API 26 and API 37.2 emulators. The 16 KB-page emulator can't run tests on GitHub's runners yet (its own graphics service crashes); the release APK's 16 KB alignment is checked statically, and a 16 KB phone is on the owner's test list.

## M2b · Scanner screen (built 2026-12-23, see the [plan's As built](superpowers/plans/2026-12-23-m2b-scanner-screen.md))

- UI plan first: the scanner's section in [ui-build-plan.md](design/ui-build-plan.md) §5 (camera and
  permission states, no-camera device, result sheets per type, motion, accessibility) and the plain
  history list in the Library tab (empty state, item row, tap opens the saved result).
- CameraX preview + `ImageAnalysis` (KEEP_ONLY_LATEST, ~720p, crop to viewfinder), torch, pinch zoom,
  tap-to-focus, lifecycle-bound; viewfinder from `camera-compose` or `PreviewView`, chosen in the plan
  (N14). Analysis pauses while a result sheet is up.
- **Re-scan rule** (N10, pure and test-first): after a result, the same content is ignored until it has
  been out of view for a short time, so closing the sheet doesn't reopen it or count a second scan.
- Image import via Photo Picker; multiple codes per image with selection.
- Result sheet per type; URLs run the offline pipeline automatically (auto-clean on by default) and
  "Trace redirects" opens the Check screen with that link (one tracer screen).
- Auto-save with "Scanned before · 3×"; the Library tab (`:feature:library`) shows a plain
  newest-first list until M3, with delete and undo. The list query takes every kind of item, not only scans,
  so short links (M5a) and codes (M4) appear in it.
- **First Settings screen** (`:feature:settings`): save scans, keep history, clear history, Material You
  colours on or off, licences of the bundled data and fonts. Later milestones add their own rows. Without it,
  scans would save themselves with no way to stop that (review 2026-12-23 P4).
- Manifest: `CAMERA` plus `uses-feature` for `camera.any`, `camera`, `camera.autofocus` with
  `required="false"`, so devices without a camera can still install and import images (N8).
- **Exit:** permission-denied, permanently denied and no-camera states tested in Robolectric and on
  screenshots; result sheet per payload type on screenshots; the owner's phone-test list covers live
  scanning, torch, focus, haptics and the debug-only decode time per frame against the 150 ms budget
  (architecture.md §9). The JVM and the emulator can't measure a phone's speed, so that number comes
  from the phone (N4).

## M3a · Library: organise  ·  M3b · Take it along

Split on 2026-12-24 ([review](reviews/2026-12-24-plan-review-m3-m8.md) U1): the brief names folders, labels and tags; export and import are ours, though they are the only way to move a library on Android 8 to 11 (Q13).

- Planned 2026-12-24 ([UI plan](design/ui-build-plan.md) §9, [mock](design/mockups/library.png), [plan](superpowers/plans/2026-12-24-m3a-library.md), [review](reviews/2026-12-24-plan-review-m3a-m8.md)). The M2a schema is enough: nothing in it changes.
- **M3b comes after M6** (2026-12-24, review X1): the brief names keys, SmartLnks and VirusTotal, not export. M6 adds nothing to what a file holds, as its results aren't stored. M3b stays before 1.0, because without it a lost phone takes the library with it ([review](reviews/2026-12-26-plan-review-m6-m8.md) N8).
- **M3a, first, without a screen:** Undo that brings an item's tags back, works when its folder is gone and keeps a label given in between (review U2, U3, W2); names, moving, tagging; the queries for the list and search.
- **M3a, screens:** the card **Organise** on every saved result, also right after a scan: label (name and colour), folder (one nesting level), tags. In the Library the words **All, Folders, Tags**; search that says why it found something
  and never finds a password (S12); a Kind card; several items at once with move, tag, delete and Undo. No chips, no filter by colour. Favourites are left out unless the owner wants them (Q20).
- **M3b** ([UI plan](design/ui-build-plan.md) §12, [mock](design/mockups/export.png), [plan](superpowers/plans/2026-12-27-m3b-export-import.md), built 2026-12-27): a card "Library" in Settings with Export and Import, one JSON file through Android's own window. An import only adds, and the same file twice changes nothing. The question before an export says that the file is plain text and how many Wi-Fi passwords are in it (S13).
- **M3b, left out** (Q24): CSV, which can't be imported again and is risky in spreadsheets, and "Clear library".
- **M3b doesn't wait for the phone run** ([review](reviews/2026-12-27-plan-review-m3b-m8.md) T1, T2): it touches Settings and the database only, and without it nothing saved in the test build can move to the released app, which has another signature.
- **M3a exit:** schema v1 unchanged (a migration test harness comes with the first change to it), and an update over the owner's saved scans on the phone list; a test with 1,000 items, and smooth scrolling on the phone list (nothing here can
  measure it); nothing a person added is lost by delete and Undo, nor without being told when a folder or tag is deleted, shown by tests.
- **M3a status:** built 2026-12-25; exit criteria met on the JVM and the emulators, the phone parts are on the owner's list.
- **M3b exit:** export, then import gives the same library; twice is the same as once; a broken or hostile file changes nothing. Shown by property tests, and once through the whole app.
- **M3b status:** built 2026-12-27, exit criteria met on the JVM ([As built](superpowers/plans/2026-12-27-m3b-export-import.md#as-built-2026-12-27)). Android's own window, clouds and memory cards are on the owner's list.

## M4a · QR maker  ·  M4b · Forms

Split on 2026-12-24 ([review](reviews/2026-12-24-plan-review-m4-m8.md) S2, S3): the brief asks for codes "from a URL or plain text"; the forms are ours. The owner wants them
right after M4a (Q19).

- **M4a** ([UI plan](design/ui-build-plan.md) §7, [mock](design/mockups/qr-maker.png), [plan](superpowers/plans/2026-12-24-m4a-qr-maker.md)): one field for a link or any text, the code follows
  the typing. Links are cleaned first, with Put back. The Make tab gets its two words, "QR code" and "Short link".
- **Looks:** Classic, Candy, Tiles, chosen by measuring how well they scan. No colour picker, error-correction choice or centre picture: each makes codes that fail later.
- Share and Save picture (PNG), Full screen with full brightness, Save to Library.
- "Make QR code" on scan results of every kind, check results and short links, in the line of words under the buttons (§6.6). It hands over a link as its card shows it, any other code as scanned.
- Encoder and drawing in a new pure module, `:core:qr`, with the 90 % coverage gate.
- **M4a exit:** every look reads back to its text: on the JVM with ZXing core's reader, on the CI emulator with zxing-cpp, the scanner's reader (N11), and in every screenshot that shows a code; no host
  contacted, proven by the test of the whole app; the owner's phone list.
- **M4b** ([UI plan](design/ui-build-plan.md) §8, [mock](design/mockups/qr-forms.png), [plan](superpowers/plans/2026-12-24-m4b-qr-forms.md)): forms for Wi-Fi, contact, email, phone and text message, above the same code and keys. They write with
  `:core:payload` (M2a), so a code made here reads back as the same fields, also with another reader. Place and event forms and SVG only if the owner asks.
- **M4b exit:** each form's code reads back as the same fields; a contact and a Wi-Fi code taken over by a phone's own camera app (phone list).
- **M4b status:** built 2026-12-24; exit criteria met on the JVM, the phone parts are on the owner's list.

## M5a · Shortener without keys  ·  M5b · Keys and SmartLnks

- **M5a** ([UI plan](design/ui-build-plan.md) §6, [mock](design/mockups/shortener.png), [plan](superpowers/plans/2026-12-23-m5a-shortener.md)): spoo.me,
  is.gd, v.gd, and TinyURL's old keyless address, labelled "shows a countdown page"; an optional custom ending where the
  service has one. The button always names the server; one note, once, says that short links are public and can't be
  deleted. A link that is already short is refused with an offer to trace it (is.gd's terms).
- **M5a, elsewhere in the app:** "Shorten" on Check and on the result sheet; a short link's own row and card in the Library; Back
  returns to the tab a link came from; Linky on empty screens at the size of the approved mock; CI's phone builds install over each other.
- **M5a exit:** every state on a screenshot; recorded answers, errors and limits for each service; nothing sent before a tap, proven
  by a test of the whole app; the owner's phone list, which is also the only live test.
- **M5a status:** built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m5a-shortener.md)); exit criteria met on the JVM. The
  live services are on the owner's phone list.
- **M5b** ([UI plan](design/ui-build-plan.md) §10, [mock](design/mockups/services.png), [plan](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md), planned 2026-12-26): T.LY, TinyURL and spoo.me
  with the person's own key, encrypted on the phone and never shown again; a page Keys in Settings; no new kind of control.
- **M5b, SmartLnks:** copy the link, open smartlnks.com in the person's browser, paste the short link back, saved like any other. It needs no phone test first.
  An in-app page only with SmartLnks' written permission or if the owner asks for it ([review](reviews/2026-12-26-fixes-and-m5b-review.md) P1, Q17).
- **M5c** (after 1.0, if wanted): one's own spoo.me server. Its docs don't say where its interface is or whether plain HTTP works, so it starts with a look at its source.
- **After 1.0, if the owner wants them:** expiry date, password and click limit (Q18). The brief names none.
- **M5b status:** built 2026-12-26 ([plan, As built](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)). The live services, with real keys, are on the owner's list.
- TinyURL contract confirmed from its OpenAPI 2.4.2 spec (Bearer token, error codes). Live smoke tests are opt-in scripts the owner runs with tokens in environment variables; tokens never go into the repo, CI or chat.
- No client-side limiter: one request per tap. A service that says "too many requests" rests until the time it names.
- **M5b exit:** recorded-response tests for every provider + one live smoke test each (manual, documented).

## M6 · VirusTotal

- **Built 2026-12-26** ([As built](superpowers/plans/2026-12-26-m6-virustotal.md#as-built-2026-12-26), [screens](design/ui-build-plan.md) §11, [mock](design/mockups/virustotal.png), [plan](superpowers/plans/2026-12-26-m6-virustotal.md), [review](reviews/2026-12-26-plan-review-m6-m8.md)).
- A folding card on Check below "Where it goes", and a fourth card on the page Keys. Looking up and having a link scanned are two taps.
- **Before every look-up** the card says that VirusTotal keeps the link and others can see it: also a link that is only looked up may be added to its data.
- Two or more scanners: Danger. One: Careful (Q22). None: the verdict stays as it was.
- No limiter and no quota display: one question per tap; when a limit is hit, the card says so and rests, a minute or until midnight UTC.
- **Exit, met but for the real key:** a recorded answer for every row of the plan's table; no request before a tap, shown by a test of the whole app; the key in no file and no other request. A real key and real answers are for the owner, because VirusTotal can't be reached from the sandbox.
- **Moved out on 2026-12-26:** rule updates (M9) and blocklists (Q21). The brief names neither.

## M7a · More ways in, sharper answers (built 2026-12-28)  ·  M7b · Keep a link, show a barcode (built 2026-12-29)  ·  M7c · Age of the site, M7d · Codes that explain themselves, M7f · Old copies and lists (built 2027-01-02)  ·  M7e · Several in a row

- **M7a, built** ([As built](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#as-built-2026-12-28), [screens](design/ui-build-plan.md) §14, [review](reviews/2026-12-28-app-and-roadmap-review.md)). Before the release, because the owner asked for more comfort and features on 2026-12-28, and because the answers for QR-code short links and login codes shouldn't wait.
- Links: QR-code services count as short links; codes that sign another device in are warned about; trackers of a dozen big sites; brands with a hyphen inside; 49 honest sites fewer warned about.
- Ways in: a shared picture, three shortcuts on the icon, a tile. "Search the web" for a product or a short text.
- The link engine loads early; the start check measures work, memory and starting time on two emulators.
- **M7b, built** ([As built](superpowers/plans/2026-12-29-m7b-keep-and-show.md#as-built-2026-12-29), [screens](design/ui-build-plan.md) §15, [review](reviews/2026-12-29-feature-complete-review.md)). Before the release: one was a fault, and a new kind of saved thing is cheaper before there is an older app that can't import it.
- **M7c, built 2027-01-02** ([plan](superpowers/plans/2027-01-02-m7c-site-age.md), [screens](design/ui-build-plan.md) §16, [mock](design/mockups/site-age.png), [why](reviews/2027-01-02-what-comes-next-review.md) §2). A card on Check; the register of the ending is asked after a tap and learns only the site's name. No key, no account.
  - **Exit:** nobody contacted before the tap, shown by a test of the whole app; every state of §16.3 as a picture; a broken or hostile answer is a sentence.
- **M7d, built 2027-01-02** ([plan](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md), [screens](design/ui-build-plan.md) §17, [mock](design/mockups/code-kinds.png)).
  - **Exit:** a login key is nowhere in the clear; each format checked against its own document; a code that doesn't fit exactly stays a text.
- **M7f, built 2027-01-02** ([plan](superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md), [screens](design/ui-build-plan.md) §18). Two small things from the later list that the owner chose.
- **M7e, after the phone run and only if wanted:** several codes in a row.
- **Later list, each only if wanted:** forms for places and events (Q19); "open at once when there are no warnings"; "Shorten" for a selected text; a widget; smart-home and "Easy Connect" codes; being the scanner for other apps.

## M8a · Ready for the store  ·  M8b · Release 1.0

Split on 2026-12-27 ([review](reviews/2026-12-27-plan-review-m3b-m8.md) T11): half of it needs nobody but Claude, the other half only the owner can do. Texts in resources, layouts for tablets and folding phones, and big fonts were on this list before; every milestone has done them since M1b.

**M8a, Claude, without a phone:**

- The newest ClearURLs rules, with their new SHA-256 and the corpus run again. On 2026-12-27 one site's rules, Google's, differed from ours.
- Accessibility: every screen gone through with the rules of ui-ux.md §7 (names and order for TalkBack, 48 dp to the touch, contrast, font scale 2.0), as tests where a test can say it.
- Store pictures from the app's own screenshots, light and dark; store text and changelog for 1.0.0; `versionCode` and `versionName`.
- F-Droid's recipe (`metadata/io.github.upperpanda1.urltoolbox.yml`), checked with their `fdroid lint`. Building it their way needs the public repository, so that is in M8b. Gradle 9.9.4 is on their list of known versions [measured 2026-12-27].
- APK size against the budget. No Baseline Profile in 1.0: it would put the reproducible build at risk for a start nobody has timed yet.
- **Exit:** gate green; phase B of the [F-Droid checklist](fdroid-checklist.md) ticked off, which also lists what only the owner can do, each with its steps.

- **M8a status:** built 2026-12-28 ([As built](superpowers/plans/2026-12-28-m8a-ready-for-the-store.md#as-built-2026-12-28)).

**M8b, the owner, with what M8a prepared:**

1. The findings of the phone run are fixed, and the long lists in the CHANGELOG gone through once.
2. The repository stays public (Q12: private on some days in December, public again on 2026-12-27). F-Droid builds from public source only.
3. A release key, with a copy in a safe place, as GitHub secrets. Losing it means no update can ever be installed over 1.0.
4. **A dry run of `release.yml`**, which has never run on GitHub (T5): opening the pull request to `main` starts it by itself, because the version changed ([review](reviews/2026-12-28-plan-review-m8.md) S5). Then the merge.
5. Whether the app is registered with Google (Q23), and universal or per-processor APKs (Q14).
6. Tag `v1.0.0`: 1.0 comes out on GitHub.
7. The request to F-Droid with the recipe, saying plainly which services aren't free software and that the code was written with AI. **Not before 2027-06-19** unless an exception fits: F-Droid wants six months of public development first (Q25, [checklist](fdroid-checklist.md) §2).
- **Exit:** the signed APK and F-Droid's build of the same source are identical but for the signature.

## M9 · Rule updates (after 1.0, if wanted)

- Opt-in, hash-verified, with a way back to the bundled rules. A check when the app opens (weekly at most, unmetered) plus "Update now" is
  recommended over WorkManager: no background component, no new library (N15).
- Until then every release brings the newest rules (M8a).

## Risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Shortener APIs change or add CAPTCHA/keys | Med | Med | Provider abstraction, fixtures, quick provider disable via settings; spoo.me self-hosting |
| Android loses the key that protects the saved keys | Low | Low | Said on the page Keys; the key is added again; nothing is sent without it |
| Someone looks a private link up on VirusTotal, where others can see it | Med | High | Said on the card before every look-up; never automatic; `#…`, name and password cut off (M6) |
| F-Droid labels app NonFreeNet | Med | Low | Disclose honestly; FOSS default provider; offline core |
| Native zxing-cpp breaks reproducible builds | Low–Med | Med | M2a spike builds twice with the library and keeps its already-stripped `.so` unstripped by AGP; ZXing-Java fallback flavour |
| Lookalike false positives annoy users | Med | Med | Conservative thresholds, clear wording, a place to report one (Settings, About, since M8a), curated lists |
| Pixel style hurts readability/accessibility | Med | Med | Pixel font only for large display text, verdict words chosen for its clear letters; pixel keys keep Material's button semantics and 48 dp; accessibility checks each milestone |
| F-Droid declines a request before six months of public development | High before 2027-06-19 | Med | 1.0 on GitHub first; ask when the six months are over or an exception fits (Q25) |
| Google's check of who makes an app makes installing from F-Droid harder | High, from 2027 | Med | Own signing key and reproducible builds keep every choice open; the owner decides on registering (Q23) |
| The first run of the release workflow is the real release | — | Med | A dry run starts with the pull request, before the merge (M8b) |
| An imported file is damaged or made to deceive | Low | High | Limits; all or nothing; verdicts are worked out on the phone, never read from a file (M3b) |
| Scope creep (product lookup, frontends, widgets) | Med | Med | Roadmap gate: new features only after 1.0 unless the owner reprioritises. The owner asked for more on 2026-12-28 and 2027-01-02; the rule since then: only what can be proven without a phone |
