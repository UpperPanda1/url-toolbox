# M2a Scan Engine and Storage Implementation Plan

> Steps use checkbox (`- [ ]`) syntax for tracking. Build each task test-first, gate it, commit it.

**Status:** built 2026-12-22; results and deviations in *As built* at the end, numbers in the CHANGELOG.

**Goal:** Everything the scanner screen (M2b) stands on, built and tested before any camera code: the
native decoder proven reproducible and 16 KB-safe, the code contents read into typed payloads (and
written back, for the QR maker in M4), every scan saved with duplicate counting, and the library kept
out of Android's cloud backup. No new screen.

**Architecture:**
- `:core:payload` (pure JVM) parses decoded text into a `Payload` (link, text, Wi-Fi, contact, email,
  phone, SMS, location, event, product) and builds text from a `Payload`. No Android import, so every
  rule is a fast JVM test.
- `:core:barcode` (Android library) wraps zxing-cpp behind `BarcodeDecoder` and maps its results to
  our `DecodedBarcode`. Decoding itself runs only on a device or emulator.
- `:core:database` (Android library) holds the Room 3 schema v1 from data-model.md §2 and its DAOs.
- `:core:data` (Android library) holds `ScanRepository` (save, duplicate count, retention, newest
  first) and `ProcessScannedCode` (parse, check links offline, save when the setting is on).
- `:core:ui` takes `FindingCopy` and its strings from `:feature:check`, so the scan sheet in M2b words
  reasons exactly as the Check screen does.
- `:core:model` gains the enums the database and the scanner share: `BarcodeFormat`, `ContentType`,
  `ItemKind`, `ItemSource`.
- `:app` wires the new pieces in Hilt, so the release APK carries the native library from now on.

**Tech stack:** as M1b, plus zxing-cpp Android 3.2.2 (`io.github.zxing-cpp:android`, brings
`androidx.camera:camera-core`), CameraX 1.7.0 (`camera-core` only in M2a), Room 3.0.3
(`androidx.room3`), androidx.sqlite `sqlite-framework` 2.7.1 (`AndroidSQLiteDriver`). All Apache-2.0.
Test-only: Robolectric (already in use). Sample images are made by a script with segno (BSD-3) and
python-barcode (MIT), which are not shipped.

**Specs:** [roadmap.md](../../roadmap.md) M2a, [plan review 2026-12-22](../../reviews/2026-12-22-plan-review-m2-m8.md),
[data-model.md](../../design/data-model.md) §1–§8, [architecture.md](../../design/architecture.md) §3
and §4.1, [ADR-0002](../../adr/0002-barcode-engine.md), [ADR-0004](../../adr/0004-storage-room3.md),
[ADR-0008](../../adr/0008-modularization.md), [03-requirements.md](../../research/03-requirements.md)
PR-5 and FD-10, [ui-ux.md §5.2](../../design/ui-ux.md) (what the result sheets show), decisions log
Q8, Q9, Q13 (never in cloud backup), Q14 (universal APK until decided).

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | zxing-cpp Android 3.2.2 is the latest release; Apache-2.0; minSdk 21; depends on `camera-core` 1.6.2 as `api`; reads `ImageProxy` and `Bitmap` (with an optional crop `Rect` and rotation); decode-only (`ZXING_WRITERS=OFF`). | [measured: README, POM, AAR `classes.jar` via `javap`; code: wrapper `build.gradle.kts`, 2026-12-22] |
| F2 | `BarcodeReader`'s constructor loads the native library, so it can't be created in a JVM test; `BarcodeReader.Result` has a public constructor, so mapping results can be tested on the JVM (with Robolectric for the `android.graphics.Point` inside `Position`). | [measured: `javap -c` shows `System.loadLibrary` in the class] [inference: Robolectric for `Point`] |
| F3 | `Result` carries `format`, `text`, `bytes`, `contentType` (TEXT, BINARY, MIXED, GS1, ISO15434, UNKNOWN_ECI), `position`, `orientation`, `ecLevel`, `symbologyIdentifier`, sequence fields and `error`. `Options` has `formats`, `tryHarder`, `tryRotate`, `tryInvert`, `tryDownscale`, `maxNumberOfSymbols`, `returnErrors` and more. | [measured: `javap`] |
| F4 | The AAR's `.so` files are already stripped and their ELF `LOAD` segments are 16 KB-aligned (0x4000); arm64 is 839,352 bytes. | [measured: `file`, `readelf -lW`] |
| F5 | F-Droid reports stripping native libraries as a cause of non-reproducible builds and says turning it off can help. | [verified: F-Droid Reproducible Builds] |
| F6 | Room 3 lives in `androidx.room3`, needs KSP, takes a `SQLiteDriver` (`setDriver`, call it last), and every DAO function is `suspend` unless it returns an observable type such as `Flow`. Callbacks and migrations get a `SQLiteConnection` and are `suspend`. | [verified: developer.android.com, Migrate from Room 2 to Room 3] |
| F7 | `room3-runtime` 3.0.3 depends on `androidx.sqlite:sqlite-async` 2.7.1; `sqlite-framework` 2.7.1 is the newest stable (it holds `AndroidSQLiteDriver`, the platform SQLite). | [measured: Google Maven POM and group index] |
| F8 | Room 3.0.3 compiles an `@Fts4` entity with KSP, and FTS4 with the `unicode61` tokenizer runs on Robolectric's SQLite (3.50.6) through `AndroidSQLiteDriver` and on the API 37.2 emulator's platform SQLite. | [measured 2026-12-19: testing.md §2] [measured 2026-12-22: DAO tests, emulator workflow] |
| F9 | Databases are backed up by Auto Backup unless excluded; `<exclude domain="database" …>` works in both `full-backup-content` (Android 8–11) and `data-extraction-rules` `<cloud-backup>` (12+); 12+ has a separate `<device-transfer>` section. | [verified: developer.android.com Auto Backup] |
| F10 | Wi-Fi codes: `WIFI:` then `T:` (WEP, WPA, WPA2-EAP, SAE, nopass or absent), `S:` (required), `P:`, `H:` (hidden, `true`), any order, `;` after each field and `;;` at the end; `\`, `;`, `,`, `"`, `:` are escaped with a backslash, and a value may be wrapped in double quotes. Android's own Wi-Fi sharing writes `WIFI:S:…;T:…;P:…;H:…;;` with `T` one of `nopass`, `WEP`, `WPA`, `SAE`, escaping `\ , ; :`. | [verified: ZXing wiki *Barcode Contents*; code: AOSP Settings `WifiQrCode.java`, `WifiNetworkConfig.java` via aosp-mirror] |
| F11 | MECARD: `MECARD:N:Owen,Sean;ADR:…;TEL:…;EMAIL:…;;`, escaping as for Wi-Fi; MATMSG and BIZCARD are similar de facto formats; `SMSTO:number:message`, `MMSTO:`, `URLTO:` are seen in the wild. | [verified: ZXing wiki *Barcode Contents*] |
| F12 | `mailto:`: comma-separated addresses, then `?` and `&`-joined `name=value` fields; names case-insensitive; UTF-8 percent-encoding; body line breaks are `%0D%0A`; `+` is not a space. | [verified: RFC 6068 §2, §5, §6] |
| F13 | `geo:lat,lon[,alt]` with optional `;crs=`, `;u=` and other `;name=value` parameters; latitude −90..90, longitude −180..180, outside is invalid; parameter names case-insensitive. | [verified: RFC 5870 §3.3] |
| F14 | iCalendar: lines are unfolded by removing CRLF plus one space or tab; DATE-TIME is `date "T" time`, floating, UTC (`Z`) or with a `TZID` parameter; DATE is `YYYYMMDD`; TEXT escapes `\\`, `\;`, `\,`, `\n`/`\N` and never escapes `:`; names are case-insensitive. | [verified: RFC 5545 §2, §3.1, §3.3.4, §3.3.5, §3.3.11] |
| F15 | vCard: same folding and escaping; `N` is family;given;additional;prefixes;suffixes; `ADR` is PO box;extended;street;locality;region;postal code;country; names case-insensitive. | [verified: RFC 6350 §3.2–3.4, §6.2.2, §6.3.1] |
| F16 | UPC-E expands to UPC-A by the rule in ZXing's `UPCEReader.convertUPCEtoUPCA` (last digit 0–2, 3, 4, 5–9 cases); EAN/UPC check digits are GS1 mod-10 with weights 3 and 1 from the right. | [code: ZXing `UPCEReader.java`] [inference: GS1 check digit, tested against known codes] |
| F17 | `tel:` numbers may hold `+` and visual separators (`-`, `.`, `(`, `)`); `sms:` takes one or more numbers and `?body=` (RFC 5724). | [inference: RFC 3966 and RFC 5724 not reachable from the sandbox; behaviour pinned by tests] |
| F18 | AOSP `default` x86_64 system images exist for API 26 and 37.2; `google_apis_ps16k` x86_64 for 16 KB pages; GitHub-hosted Linux runners have hardware acceleration for the emulator. | [measured: Google sys-img XML] [verified: GitHub runner reference] |
| F19 | GitHub Actions filters by changed paths per workflow, not per job. | [verified: plan review 2026-12-22, fresh-review point 4] [inference: from the workflow syntax docs, rechecked when the workflow is written] |
| F20 | In FTS4 a quoted term is a prefix only with the star inside the quotes (`"gru*"`); `"gru"*` matches the whole word only. | [measured 2026-12-22: Robolectric probe] |
| F21 | `requireFlags` exists only on `<include>` in the Android 8–11 rules (from Android 9); any `<include>` switches the file to include-only. | [verified: developer.android.com Auto Backup] |
| F22 | zxing-cpp 3.2.2 reports a UPC-A symbol as EAN-13 with a leading 0 (default options). | [measured 2026-12-22: emulator, API 37.2] |
| F24 | The `google_apis_ps16k` x86_64 Android 17 image on emulator 37.3.10 crashes `surfaceflinger` ("hasReadColorBufferDma" assertion) under `-gpu swiftshader_indirect` on GitHub's runners; `-gpu guest` crashed at boot. | [measured 2026-12-22: crash log in the job] |
| F23 | The action accepts `api-level: 37.2` (passed to `sdkmanager` as text); on a 2-vCPU private-repo runner the API 37.2 image needed `ram-size: 4096M` and a 900 s boot timeout; `workflow_dispatch` runs only for workflows on the default branch. | [code: android-emulator-runner v2.38.0] [measured 2026-12-22] [verified: GitHub docs] |

## Decisions

- **Payloads are one sealed type, parsed in one pass, never throwing.** `PayloadParser.parse(text, format)`
  returns `Payload.Text` for anything it can't read, after a cap of 8,192 characters (the URL engine's
  `MAX_INPUT_CHARS`). Hostile input never crashes and never runs slowly (no regex backtracking on input
  length; lists capped at 20 entries).
- **Recognition order, first match wins:** product code (by barcode format, not by text), `WIFI:`,
  `MECARD:`/`BIZCARD:`, `BEGIN:VCARD`, `BEGIN:VEVENT`/`BEGIN:VCALENDAR`, `MATMSG:`/`mailto:`, `tel:`,
  `sms:`/`smsto:`/`mms:`/`mmsto:`, `geo:`, `URLTO:` and `http(s)://` links, otherwise text. Prefixes are
  case-insensitive. A malformed typed code (a `WIFI:` with no network name) falls back to text, so the
  person still sees and can copy what the code says.
- **Builders write the most widely read form:** Wi-Fi as Android writes it (F10), contacts as vCard 3.0,
  email as `mailto:`, SMS as `sms:number?body=` (RFC 5724), location as `geo:`, events as a bare
  `VEVENT`. Every builder is checked by a round-trip property test (`parse(build(p)) == p`).
- **Product codes keep the digits and say whether the check digit is right**; UPC-E is also expanded to
  UPC-A so a later lookup works on one form. No product lookup service (no network in M2a).
- **`:core:barcode` returns plain data** (`DecodedBarcode(text, format, isBinary)`): zxing-cpp types never
  leave the module, so a ZXing-Java fallback (ADR-0002) would change one class.
- **Two decoder settings:** camera (one code per frame, rotate and invert tried, downscale on) and image
  import (up to 8 codes, `tryHarder`). The scanner picks per use; values are measured on the owner's
  phone in M2b.
- **Folders' name rule is enforced in the repository in M3**, not by an SQL expression index, because
  Room checks a migrated schema against the indices it declares (fresh-review point 9). Schema v1 has a
  unique index on (`parentId`, `name` with `NOCASE`), which covers named parents; the repository refuses
  a duplicate root name. data-model.md is updated to say so.
- **Retention deletes only scans that the person hasn't kept:** not favourite, no folder, no tag, no
  title. "Forever" is the default (Q8). Applied when the app opens, as data-model.md §5 says; M2a
  provides the call, M2b makes it on start.
- **A clock and dispatchers are injected** everywhere a time or thread matters, so tests are exact.
- **The library stays out of cloud backup (Q13):** the database domain is excluded from `<cloud-backup>`
  and from the Android 8–11 rules; `<device-transfer>` keeps it on 12+. A JVM test reads both XML files
  so the rule can't silently go.
- **F-Droid APK shape stays undecided (Q14), default universal:** nothing in M2a depends on it; the
  spike records sizes for both shapes.

## What M2a hands to the M2b screens

M2a has no screen, but its data decides what the result sheets in ui-ux.md §5.2 can show. Each payload
carries exactly what its card needs, so M2b adds no parsing:

| Card (ui-ux.md §5.2) | Fields M2a provides | Notes for the M2b UI plan |
|---|---|---|
| Link | text, the offline `UrlInspection` (verdict, reasons, cleaned link) | Same verdict card and reason wording as Check (`:core:ui`) |
| Wi-Fi | network name, security (open, WEP, WPA/WPA2, WPA3, enterprise), password, hidden | "Copy password" marks the clip sensitive (AN-9); "Connect" uses `ACTION_WIFI_ADD_NETWORKS` on 11+ |
| Contact | name parts and display name, organisation, title, phones, emails, websites, address, note | "Add to contacts" by intent, no permission |
| Email | to, cc, bcc, subject, body | "Write email" by intent |
| Phone / SMS | number; SMS body | Dialer is pre-filled, never calls by itself |
| Location | latitude, longitude, altitude, label | "Open in maps" by intent |
| Event | title, start, end, all-day, location, description | "Add to calendar" by intent, no permission |
| Product | digits, format, check digit valid, UPC-A form | No lookup in v1 |
| Text | the text | Links inside text are checked like Check does |

Every saved scan also has `scanCount` and `updatedAt`, so the sheet can show "Scanned before · 3×".

## Global constraints

- No URL, code content or key in logs. Strings in resources (no new UI strings in M2a except moved ones).
- `:core:payload` and `:core:model` stay pure Kotlin. zxing-cpp and Room types stay inside their modules.
- Every public parse or save call returns a value or a typed result; nothing throws on bad input.
- Commits: one per plan step; docs in their own commits where they aren't part of the step.

## Tasks

### Task 1 — Spike: native decoder in the APK, reproducible, 16 KB-safe

- [x] Add versions and libraries to the catalog (zxing-cpp, CameraX core); create `:core:barcode` with
  the dependency; `:app` depends on it.
- [x] `app/build.gradle.kts`: `packaging.jniLibs.keepDebugSymbols += "**/libzxingcpp_android.so"`
  (F4, F5).
- [x] `check_apk.py`, test-first in `test_check_apk.py`: fail when a stored `.so` isn't at a 16 KB offset
  in the zip, when one is compressed, or when an ELF `LOAD` segment's alignment is below 0x4000.
  Synthetic zip and ELF fixtures built in the test.
- [x] Measure and record: APK sizes (universal and arm64) against the M1b entry; `scripts/repro_check.sh`
  twice-build result; `check_apk.py` on every release APK; `zipalign -c -P 16` as a cross-check.
- **Mutation checks:** drop the offset check, drop the ELF check, off-by-one in the alignment: each kills a
  named test.

### Task 2 — Shared reason wording

- [x] Move `FindingCopy.kt`, its `finding_*` strings and its tests from `:feature:check` to `:core:ui`
  (package `core.ui`), update imports. No behaviour change: all `:feature:check` tests and screenshots
  pass unchanged.

### Task 3 — `:core:payload`, test-first

- [x] Module (JVM, Kover 90 %), enums in `:core:model`, the `Payload` types.
- [x] Shared field reader for `KEY:value;` formats (Wi-Fi, MECARD, BIZCARD, MATMSG) with backslash
  escapes and quoted values; shared content-line reader for vCard/iCalendar (unfolding, parameters,
  TEXT escapes, quoted-printable for vCard 2.1).
- [x] Parsers: Wi-Fi, contact (MECARD, BIZCARD, vCard 2.1/3.0/4.0), event (VEVENT, with or without
  VCALENDAR), email (`mailto:`, MATMSG), phone, SMS (`sms:`, `smsto:`, `mms:`, `mmsto:`), location,
  link (`http(s)`, `URLTO:`), product (EAN-13, EAN-8, UPC-A, UPC-E, check digits).
- [x] Builders for every type except product and link (text in, text out), with escaping.
- [x] Tests: spec examples (F10–F16) one by one; malformed input of each type falls back to text;
  property tests: `parse` never throws on arbitrary strings and prefixed junk, and `parse(build(p)) == p`
  for generated payloads of each type, including every character that needs escaping.
- **Mutation checks:** unescape off, quote stripping off, folding off, a field swap (S/P), the UPC-E
  cases, check-digit weights, latitude bounds, the recognition order (vCard before text): each kills a
  named test.

### Task 4 — `:core:barcode` and the emulator workflow

- [x] `DecodedBarcode`, `BarcodeDecoder`, `ZxingCppDecoder` with the two settings; result mapping
  (format table, binary content flagged, empty results dropped) tested on the JVM with Robolectric (F2).
- [x] `tools/samples/gen_barcode_samples.py` (segno, python-barcode; not shipped) writes PNGs and a
  manifest of expected text and format: QR (link, Wi-Fi, vCard, UTF-8 text, inverted, rotated 90°, two
  codes in one image), EAN-13, EAN-8, UPC-A, Code 128. Script test checks the manifest matches the files.
- [x] Instrumented test (`androidTest`) decodes every sample with `ZxingCppDecoder` and checks text and
  format against the manifest.
- [x] `.github/workflows/emulator.yml` (own workflow, F19): on pushes touching the scanner modules, the
  manifest or the workflow, API 37.2 AOSP image; `workflow_dispatch` choice of API 26, API 37.2 or the
  16 KB image. Confirm the action accepts `37.2` as an API level; if not, use 37.0 and say so.

### Task 5 — `:core:database` and `:core:data`

- [x] Room 3 schema v1 (data-model.md §2): `LibraryItem`, `Folder`, `Tag`, `LibraryItemTag`,
  `LibraryItemFts` (FTS4 over title, content, cleaned and final link, note), indices; schema exported
  to `core/database/schemas/`. Measure F8 first with one FTS query test; if Robolectric's SQLite can't
  run FTS4, run DAO tests in the instrumented job and say so.
- [x] DAO tests (Robolectric, in-memory): insert and read back every column, duplicate lookup by content
  and kind, scan count bump, newest-first `Flow` emits after a write, FTS finds a word in a title and in a
  link, retention deletes only unkept scans, folder delete sets items' folder to none, tag delete removes
  links, folder unique per parent.
- [x] Settings in `:core:datastore`: save scans (default on), keep history (default forever).
- [x] `ScanRepository`: save (new or duplicate with count), recent scans, retention; `ProcessScannedCode`:
  parse, inspect links offline (the existing engine), save when on, return a `ScanOutcome`. Tests with
  a fixed clock and fakes where Room isn't the point.
- **Mutation checks:** duplicate lookup ignoring kind, count not bumped, retention ignoring favourites or
  folders, setting off still saving, link not inspected: each kills a named test.

### Task 6 — Library out of cloud backup

- [x] `data_extraction_rules.xml`: `<exclude domain="database" path="." />` in `<cloud-backup>` only;
  `backup_rules.xml`: the same. JVM test parses both files: the database excluded from cloud backup on
  both, kept in device transfer, API keys still excluded everywhere.
- **Mutation checks:** remove each exclusion; add one to device transfer: each kills a named test.

### Task 7 — Wiring, review, docs

- [x] Hilt in `:app`: database (platform driver, IO context), DAOs, repository, decoder binding; the
  existing `AppModule` pattern. A Robolectric test builds the graph's database pieces.
- [x] Gate, script tests, `check_apk.py`, reproducibility, emulator workflow green; numbers read.
- [x] Fresh read-only review of the whole M2a diff; each finding checked; valid ones fixed test-first.
- [x] Docs: CHANGELOG entry (numbers, not verified, phone-test list), roadmap status, next-steps,
  handoff, architecture, data-model, libraries.md, testing.md, CLAUDE.md where rules changed.

## Exit criteria (roadmap M2a)

Gate green with the `:core:payload` Kover gate; the emulator workflow decodes every sample; release builds
reproducible with the native library; `check_apk.py` passes the alignment checks; the fresh review's valid
findings fixed.

## Not in M2a

The scanner screen, camera binding, permission states, result sheets, the re-scan rule, the history list
and the `uses-feature` entries are M2b (its UI plan in ui-build-plan.md §5 comes first). The QR encoder
(`BarcodeEncoder` over ZXing core) is M4.

## As built (2026-12-22)

Every task is done; the CHANGELOG entry has the numbers. Where the build differs from the plan above:

- **Sample generator** lives in `scripts/gen_barcode_samples.py` (with the other scripts and their CI
  test run), not `tools/samples/`. QR rotated 30°, not 90°, which also exercises a tilted finder pattern.
- **The UPC-A sample came back as EAN-13 "0…"** on the emulator (F22). `:core:barcode` now reports a
  13-digit EAN starting with 0 as UPC-A with 12 digits, as ZXing's own UPC-A reader does; JVM tests pin it.
- **Emulator workflow:** needed more memory and boot time (F23); a small first job picks the images:
  API 37.2 on a push, all three when the commit message holds `[all images]`, the chosen one on
  `workflow_dispatch` once the workflow is on the default branch. It also runs `:core:database`'s
  instrumented test (schema and search on the platform SQLite) and prints failed tests into the log.
  Its path filter also covers `core/model`, `app/build.gradle.kts`, `settings.gradle.kts` and `build-logic`.
  It also frees runner disk space (the 16 KB image and API 26's data partition didn't fit), waits until
  Android's package and settings services stay up, and counts the result files, because AGP reported
  success once when the test APKs failed to install. API 26 and API 37.2 pass all 5 instrumented tests.
  The 16 KB image boots with 16 KB pages, but its surfaceflinger aborts on a graphics assertion and takes
  the system services down before the tests install (guest rendering crashed at boot); its job is
  `continue-on-error` until a newer emulator or image fixes it (F24).
- **Retention keeps more:** a note or colour label also marks a scan as kept (data-model.md §5).
  The cutoff is on `updatedAt` (last scanned), so a rescanned item starts again.
- **History orders by `updatedAt`**, so the index is `(kind, updatedAt)` rather than `(kind, createdAt)`.
- **A rescan refreshes the engine's snapshot** (type, format, cleaned link, verdict, source) and keeps
  what the person added.
- **Backup rules are checked by a script test** (`scripts/test_backup_rules.py`), not a JVM test: it
  runs with the other script tests in CI. The Android 8–11 rules stay exclude-only (F21).
- **No decoder binding in Hilt:** a zxing-cpp reader isn't for concurrent use, so the scanner owns one
  per setting (M2b). `LibraryModule` provides the database, the clock, the repository and the use case.
- **Fresh review (read-only, 2026-12-22):** no high or medium findings. Fixed: a 400-digit geo number
  made `Payload.Geo` throw behind the safety net; thousands of empty fields scanned the rest of the
  text for every field (now bounded); the emulator path filter. Left for M4: `CardWriter` TEXT-escapes
  `TEL` and `URL`, which vCard readers may show with a backslash; decide when M4 writes contact codes.
  Noted for M2b: call `ScanRepository.applyRetention` when the app opens; move `@DefaultDispatcher`
  from `:feature:check` to a core module when the scanner needs it.
