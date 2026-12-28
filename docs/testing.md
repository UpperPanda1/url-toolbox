# Testing and verification

**Date:** 2026-12-19 · **Status:** Accepted · Applies from M0 onward

How we prove URL Toolbox works. Adapted from the method used in the owner's `assist` repository
(see [04-assist-repo-review.md](research/04-assist-repo-review.md)), translated from Java/WebView
pages to Kotlin/Compose.

**Ground rule:** the development sandbox has **no emulator and no phone** (no `/dev/kvm`). So we
prove everything a JVM can prove (unit, Robolectric, screenshot, contract and build checks), run
instrumented tests on an emulator in CI from M2a, and **never claim real-device behaviour was tested**. What only a device can show goes into a numbered
phone-test list for the owner in every change entry.

## 1. The gate

Exactly what CI runs; it must pass before every push:

```bash
./gradlew --no-daemon ktlintCheck detekt lint test assembleDebug assembleRelease \
  verifyRoborazziDebug koverVerify
python3 -m unittest discover -s scripts -p 'test_*.py'
python3 scripts/test_summary.py
python3 scripts/check_min_api.py
python3 scripts/check_apk.py app/build/outputs/apk/release/app-universal-release-unsigned.apk
```

`check_apk.py` needs `aapt2` from build-tools on `PATH` (the session hook adds it; otherwise
`PATH="<sdk>/build-tools/36.0.0:$PATH"`, with the SDK path from `local.properties`). A new session
starts with the [handoff](handoff.md), which has worked recipes for these layers.

Then read the evidence, not the exit text:

| Evidence | How to read it |
|---|---|
| Test counts | Sum `tests=`/`failures=`/`errors=` over `*/build/test-results/**/TEST-*.xml` (`scripts/test_summary.py`, added in M0). A `grep FAILED` can hide a non-zero exit. |
| Lint | Compare **categories**, not just the total: `grep -o 'id="[A-Za-z]*"' app/build/reports/lint-results-debug.xml \| sort \| uniq -c`. No new category without a written reason. |
| Coverage | `koverVerify` (≥ 90 % lines in `:core:url` and `:core:network`, and in `:core:payload` from M2a; reports in each module's `build/reports/kover`, e.g. `./gradlew :core:url:koverXmlReport`). |
| Screenshots | Changed golden images reviewed by looking at them (see §3, layer 4). When CI finds a difference, its log says where and how much (`scripts/screenshot_changes.py`). |
| APK size | Size of the arm64 split and universal APK in the CI summary; compare with the previous entry in CHANGELOG.md. |
| Oldest Android | `check_min_api.py`: no Java or Android API newer than minSdk in the pure-Kotlin modules, by the list of the platform the app is compiled with. Lint's own check doesn't look at them, and on a JDK the tests can't tell. |
| F-Droid checks | `check_apk.py` (no dependency-info block, permission allow-list) and the reproducibility job. |

## 2. Sandbox setup

Cloud sessions start without the Android SDK. `.claude/hooks/session-start.sh` (runs only when
`CLAUDE_CODE_REMOTE=true`) installs it and prepares Gradle:

- Android SDK command-line tools → `platforms;android-37.2`, `build-tools;36.0.0`, `platform-tools`.
- `local.properties` with `sdk.dir`, `ANDROID_HOME` for the session.
- A Gradle init script (outside the repo) that downloads Maven Central artifacts from Google's
  official mirror `maven-central.storage-download.googleapis.com`: Maven Central redirects some files
  to `gcp.mirrors.maven.org`, which this sandbox cannot reach (seen 2026-12-19 with Robolectric's
  native runtime jar).
- A warm-up build once `gradlew` exists.

Measured on 2026-12-19 with a throwaway project: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.16,
Hilt 2.61, Room 3.0.3 (with `@Fts4`), Compose BOM 2026.12.00, compileSdk 37.2 built a debug APK and
ran a JUnit test and a Roborazzi screenshot test. Gradle needs `org.gradle.jvmargs=-Xmx4g` (the
default heap thrashed).

## 3. Test layers, in order

| # | Layer | What it proves | How |
|---|---|---|---|
| 1 | **Unit tests, test first** | Pure-Kotlin rules are right, including edge cases | `superpowers:test-driven-development`: write the test, watch it fail, implement, watch it pass. Every feature splits into a pure rule class (no `android.*`) and a thin Android/Compose class that calls it. JUnit 4 + kotlin.test + Kotest assertions; Turbine for Flows; fakes over mocks. Run one class: `./gradlew :core:url:test --tests '*UrlCleanerTest'`. |
| 2 | **Mutation check** | The tests actually guard the rule | Break the rule on purpose (flip a condition, drop a branch, change a threshold), see a **named** test fail, restore. Record which mutation was tried in the CHANGELOG entry. Mandatory for `:core:url` analysers and verdict scoring. |
| 3 | **Robolectric + Compose UI tests** | Screens behave: navigation, state, back, permissions-denied paths, process death (`StateRestorationTester`) | `createAndroidComposeRule`, semantics matchers, `@Config(qualifiers = …)` for wide windows, `fontScale = 2.0f`, night mode, RTL. |
| 3b | **Instrumented tests on a CI emulator** (from M2a) | Things a JVM can't run: zxing-cpp's native decoder on bundled sample images, CameraX on the emulator's made-up camera (it starts, delivers frames, is let go, starts again; no real code is read), intents to other apps, Room on the real platform SQLite, the link engine and the parsers on Android's own Java library (`LinkEngineDeviceTest`), export and import (`LibraryTransferDeviceTest`), a shorter file over a longer one (`ChosenPlaceDeviceTest`), loading the native library with 16 KB pages | A `connected` job in CI on GitHub-hosted Linux runners, which support hardware-accelerated emulators ([GitHub runner reference](https://docs.github.com/en/actions/reference/runners/github-hosted-runners); [changelog, 2024-04-02](https://github.blog/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/)), using `reactivecircus/android-emulator-runner`. Images: AOSP `default` x86_64 for API 37.2 and 26 (no Google services, which also proves none are needed) and `google_apis_ps16k` x86_64 for 16 KB pages [measured: Google's system-image repository, 2026-12-22]. The runs are filtered, because minutes are limited whenever the repository is private (it is public since 2026-12-27, Q12): API 37.2 and 26 run on pushes that touch `core/barcode`, `core/payload`, `core/database`, `feature/scanner` or the manifest; the 16 KB image runs on demand (`workflow_dispatch` with an image choice) and before each milestone ends (decisions log Q12). GitHub filters paths per workflow, not per job, so this lives in its own `emulator.yml`, not in `ci.yml`. The action (v2.38.0) passes the API level to `sdkmanager` as text, so `37.2` works [code, measured 2026-12-22]. Built in M2a as `.github/workflows/emulator.yml`: it also runs `:core:database`'s instrumented test (the schema and search on the platform SQLite); on 2-vCPU runners it needs `ram-size: 4096M` and a 900 s boot timeout; `workflow_dispatch` works only from the default branch, so until the branch is merged a commit message holding `[all images]` runs all three images. Claude reads the results through the GitHub API; failed tests are printed into the job log, because artifacts can't be downloaded from the sandbox, and the job counts the result files, because AGP once reported success when nothing installed. Status 2026-12-22: API 26 and 37.2 pass; the 16 KB image's own graphics service crashes before tests run, so that job is `continue-on-error` and 16 KB safety rests on `check_apk.py` and a 16 KB phone. Live camera scanning still needs the owner's phone. |
| 4 | **Screenshot tests (Roborazzi)** | What the user sees: layout, colours, pixel shapes, clipping | `recordScreen` and `recordWindows` from `:core:screenshots` with `@GraphicsMode(NATIVE)`, never `captureRoboImage` directly: they also hold every picture of Android 14 and newer against the accessibility rules of [ui-build-plan.md §13.3](design/ui-build-plan.md) and fail the test with what they find. `oneScreen = false` is for a sheet of samples, where names repeat. Golden PNGs live in `src/test/screenshots/`, recorded with `-Proborazzi.test.record=true`, checked with `verifyRoborazziDebug`. For every changed screen capture: light, dark, dynamic colour off, font scale 2.0, a 360 dp phone and an 840 dp tablet width. **Open and look at each new or changed PNG** before committing; a passing diff on a wrong golden proves nothing. |
| 5 | **Network contract tests** | Each provider/VirusTotal/tracer handles real response shapes | OkHttp `mockwebserver3` with JSON fixtures built from the official docs (success, validation error, auth error, 429, 5xx, timeout, malformed body). Tracer: redirect codes, loops, HEAD unsupported, meta refresh, HTTPS→HTTP, private addresses. |
| 6 | **Live smoke tests (opt-in)** | The real service still matches our fixtures | `scripts/live/smoke_shorteners.py` (Python standard library only) run by hand on the owner's machine. Tokens come from environment variables (`TINYURL_TOKEN`, `TLY_TOKEN`, `VT_API_KEY`); the script skips a provider without its variable. Never in CI, never committed, never pasted into chat. Anonymous providers (spoo.me, is.gd) can be smoke-tested by Claude only when the sandbox can reach them. |
| 7 | **Build and release checks** | The APK is what F-Droid expects | `check_apk.py`; reproducibility job (build twice from clean checkouts, compare); release workflow dry run (sign unsigned APK, `apksigcopier compare`). **The release build is started and used** on Android 8 and 16 (`start.yml`, `scripts/start_release.py`, from M8a): R8 renames and removes code only there, so no other test sees what it breaks. It goes by the words on the screen; a new screen or way in gets a step in it. It also measures starting time, memory, and the work done while nobody touches the app and after it was left (M7a); only work that shouldn't be there at all fails it, because an emulator is no measure of a phone. `test_store_entry.py` holds store text, pictures and recipe against F-Droid's limits and the version in the build. |
| 8 | **Adversarial re-read** | Races, lifecycle, hostile input | Re-read the whole diff asking: two taps at once? rotation or process death mid-action? camera permission denied or revoked? no network, slow network, captive portal? empty, huge, or hostile input (8 KB URL, bidi characters)? light↔dark flip? 360 dp phone vs tablet? API 26 vs 37? |
| 9 | **Fresh reviewer** | What the author can't see | `feature-dev:code-reviewer` agent or the `code-review` skill, read-only, given the file list. Verify every finding before acting; reviewers can be wrong. One whole-branch review per milestone at minimum. |
| 10 | **Phone-test list for the owner** | What only a device shows | Numbered steps with expected results in each CHANGELOG entry: camera scanning, torch, haptics, share sheet, default-browser hand-off, predictive back, TalkBack, dynamic colour from a real wallpaper. |

**Test the joins, not only the parts** (review 2026-12-23): 565 passing tests missed 11 wrong behaviours, because
each part did what its design said. For every feature, also write one test per real situation, from what the
person does to what the screen says: the router's QR code, the chat message with two links, a look at another
tab and back, Back after a share.

**Test the app as it ships:** `AppFlowTest` (and `WaysInTest` for the share sheet and the shortcuts) starts the real activity with the real dependency graph, database and settings.
On its first run it found a crash that 800 other tests had missed. Every new screen gets a step in it.

**The whole app without the internet** (M5a): `MadeUpInternet` in `app/src/test` is a proxy on this machine plus a certificate the
system trusts, so `AppFlowTest` runs the app's own network code, unchanged, and sees every server it asks for. Create it *after*
the activity has started, because Android resets the proxy at start-up; it checks itself that nothing can slip past it.

**A picture that must scan is tested by scanning it** (from M4a): every screenshot and every shared file that shows a QR code is read back and compared
with its text. Use ZXing's reader with `TRY_HARDER`, not `PURE_BARCODE`, which refuses the drawn looks.

Coverage questions for any feature: every entry point (launcher, share sheet, text selection,
"Open with", Quick Settings tile, shortcut), settings on/off/missing (fresh install vs upgrade), and
what happens to data already stored on users' phones (Room migrations, DataStore keys).

## 4. Bugs

Use `superpowers:systematic-debugging`:
1. Reproduce or pin down (exact input, Android version, steps). If it needs a device, say the
   diagnosis is an inference until the owner confirms.
2. Trace the path in code from trigger to symptom.
3. Check platform behaviour in primary sources (AOSP, AndroidX source, official docs), not memory.
4. State the root cause in one sentence with evidence.
5. Write the failing test first, fix the smallest thing, mutation-check.
6. Look for the same pattern elsewhere.
7. Record it: CHANGELOG entry with a phone step that proves the fix.

## 5. Evidence tags

Claims in plans and docs carry a tag: **[verified: source]**, **[measured]**, **[code]** or
**[inference]**. Code and measurements beat docs; when they disagree, trust the code and fix the doc in
the same commit. When a number changes (tests, size, lint), search the docs for the old value.

## 6. Change entries

Every change adds an entry at the top of `CHANGELOG.md`:

```
## YYYY-MM-DD — <title>
**Request:** what the owner asked for, in a sentence.
**What changed:** numbered, user-visible first.
**How it was verified:** tests added (names), mutations tried, screenshots looked at, gate numbers
(tests / lint categories / APK sizes).
**Not verified:** what needs a device.
**What to test on your phone:** numbered steps with expected results.
```

Keep entries short. CHANGELOG.md is the single place for current numbers (test count, lint, APK size);
other docs link to it instead of copying numbers, so they can't drift.
