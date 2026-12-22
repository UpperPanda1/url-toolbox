# Plan review — M2 to M8, 2026-12-22

**Asked:** critically analyse the current plan and next steps as a software developer, check it
against the code and official documentation, and update the docs and handoff to the better plan
(owner, 2026-12-22).

**Scope:** [roadmap.md](../roadmap.md) M2–M8, [next-steps.md](../next-steps.md),
[architecture.md](../design/architecture.md), [data-model.md](../design/data-model.md),
[libraries.md](../design/libraries.md), [testing.md](../testing.md), ADR-0002, ADR-0004, ADR-0008,
[03-requirements.md](../research/03-requirements.md), the handoff, and the code on the branch at
`b359f75`.

**Method:** read each document against the owner's requirements (CLAUDE.md) and the code that exists,
then checked the claims most likely to be wrong against primary sources: the zxing-cpp wrapper's own
build files and the published AAR, Google's Maven and system-image repositories, F-Droid's policy
pages, developer.android.com, GitHub's runner and billing docs, and Binary Eye's build. Each source was
read, not just its search snippet. Same author as the plan (Claude), in a separate pass; not an
independent reviewer.

## Starting state (checked before changing anything)

- The gate passed on 2026-12-22 on `b359f75`: **411 tests, 0 failures**, the same per-module counts
  as the 2026-12-21 entry; no lint issues; release APK sizes identical to the byte to the last entry
  (arm64 1,937,499, universal 2,033,371), which is itself a small reproducibility check across days and
  machines; `check_apk.py` OK; script tests OK.
- CI: the last run on the branch (`b359f75`, a docs-only commit) shows *cancelled* after 3 minutes;
  the run before it (`58ae31b`) passed. Nothing in the code changed between them.
- Doc and code disagreed in a few places (code wins; each doc is fixed in this change): Kover gates
  **both** `:core:url` and `:core:network` at 90 % (`core/network/build.gradle.kts`), while CLAUDE.md
  and testing.md named only `:core:url`; the privacy requirement PR-5 says library data "stays on
  device", but the manifest has `allowBackup="true"` and backup rules that only exclude API keys, so
  the future database would go into Android's cloud backup (finding N2).

## Verdict

The direction holds: every owner feature still maps to a milestone, the decisions in the ADRs stand
up against current sources, and M0–M1b were built and verified the way the plan said. The weak part
is **M2 as written**: it promises auto-saved scans and a history list with no database until M3,
needs code that lives in another feature module, and has exit criteria no one here can measure.
The review found **16 issues** (4 high, 7 medium, 5 low). The fixes are in the documents now; three
of them need the owner's choice and are in the [decisions log](../open-questions.md) as Q12–Q14 with a
recommended default, so work can start without waiting.

## Checked against primary sources

| Claim in the plan | Result |
|---|---|
| zxing-cpp's Android wrapper 3.2.2 is current, Apache-2.0, on Maven Central | **Holds** [measured: wrapper README and POM, 2026-12-22]. Its POM pulls `androidx.camera:camera-core` 1.6.2 as an `api` dependency; our CameraX 1.7.0 wins resolution |
| The wrapper is decode-only, so ZXing core stays the encoder | **Holds** [code: the wrapper's `build.gradle.kts` passes `-DZXING_WRITERS=OFF`] |
| Native code is ~1 MB per ABI | **Holds**: arm64 `.so` 839,352 bytes, 644 KB to 950 KB across the four ABIs [measured: unzipped AAR] |
| The native library works on 16 KB-page devices | **Holds**: every `LOAD` segment is aligned to 0x4000 [measured: `readelf -lW`], built with `ANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON` [code]. Not yet checked: the APK's zip alignment (finding N6) |
| "Binary Eye ships zxing-cpp on F-Droid" (libraries.md, ADR-0002) as precedent for our artifact | **Half true**: Binary Eye uses zxing-cpp, but through its maintainer's own build on JitPack (`com.github.markusfisch:zxing-cpp`), not `io.github.zxing-cpp:android` [code: Binary Eye `settings.gradle`, `app/build.gradle`]. Our artifact is still allowed: F-Droid accepts prebuilt FLOSS binaries from Maven Central [verified: Inclusion Policy] |
| Reproducible builds with a native library "need care" | **Concretely**: F-Droid notes that stripping `.so` files can make builds non-reproducible and that turning stripping off can help [verified: F-Droid Reproducible Builds]. The AAR's `.so` files are already stripped [measured: `file`], so skipping AGP's strip step costs nothing |
| CI can run an emulator on GitHub-hosted Linux runners | **Holds** [verified: GitHub runner reference, "support hardware acceleration for Android SDK tools"; changelog 2024-04-02 for 2-vCPU runners]. AOSP `default` x86_64 images exist for API 26 and 37.2, and `google_apis_ps16k` images give a 16 KB-page emulator [measured: Google's system-image repository XML] |
| CI is free | **Not for this repository**: it is private [measured: GitHub API]. Private repositories get 2-vCPU / 8 GB runners (public: 4-vCPU / 16 GB) and pay per minute after the plan's allowance, $12 a month on GitHub Free, about 2,000 Linux minutes [verified: GitHub billing and runner docs; the minute count is our arithmetic]. The last five successful runs took 17–25 job-minutes each [measured: Actions API] |
| CAMERA is the only change the scanner needs in the manifest | **Not quite**: the `CAMERA` permission implies a required back camera and autofocus, so stores filter out devices without them unless `<uses-feature … android:required="false">` is declared [verified: developer.android.com `<uses-feature>`]. Image import works without a camera, so the app should stay installable there |
| Library backups are safe enough | Cloud backup can be limited to end-to-end-encrypted backups: `disableIfNoEncryptionCapabilities="true"` on Android 12+, `requireFlags="clientSideEncryption"` on Android 9–11; databases are backed up by default [verified: developer.android.com Auto Backup] |
| CameraX and Compose | CameraX 1.7.0 is stable, and so is `androidx.camera:camera-compose` 1.7.0 (a Compose viewfinder) [measured: Google Maven metadata] |
| Room 3.0.3 is the current stable | **Holds** (3.1.0 is at rc01) [measured: Google Maven metadata] |
| ZXing core 3.5.4 is the latest | **Outdated**: 3.6.0 is on Maven Central [measured: metadata]. Read its release notes when M4 starts |

## Findings and fixes

| # | Sev | Finding | Fix (where) |
|---|---|---|---|
| N1 | High | Scans are auto-saved by default (decisions log Q8) and M2 promises "basic history", but the database (`:core:database`, Room schema) is scheduled for M3. M2 would have to build throwaway storage, or ship without saving | The database moves into M2: schema v1 from data-model.md in full (items, folders, tags, search), exported from the first commit; scans saved with duplicate counting; a plain newest-first list in the Library tab. M3 builds folders, tags, labels, search and export on the same schema ([roadmap](../roadmap.md), [data-model](../design/data-model.md) §8, ADR-0004) |
| N2 | High | Saved scans can hold Wi-Fi passwords, and today's backup rules send the whole database to Android's cloud backup. The plan left this (P12) to M3, but the first saved password arrives in M2. It also contradicts PR-5 | Default proposed: library in cloud backup only when that backup is end-to-end encrypted (flags above; on Android 8.x, which has no such flag, the database is left out of cloud backup); device-to-device transfer keeps everything except keys on Android 12+ (8–11 share one rule file for both, checked in the M2a plan). Owner can choose otherwise (Q13). Built in M2a ([data-model](../design/data-model.md) §5, [03-requirements](../research/03-requirements.md) PR-5) |
| N3 | High | The reason wording (`FindingCopy` and its strings) lives in `:feature:check`; the scanner's result sheet needs the same wording, and feature modules can't depend on each other (ADR-0008) | First M2 task moves `FindingCopy` and its strings to `:core:ui` with its tests. The scan sheet shows the verdict card, reasons and Open / Copy / Share; "Trace redirects" opens the Check screen with that link, so there is one tracer screen and one tracer state machine ([architecture](../design/architecture.md) §4.1) |
| N4 | High | M2's exit asks for "a benchmark on a low-end device (decode < 150 ms/frame)" and ADR-0002 for a spike against ZXing Java on a low-end device. There is no device here, and an emulator's timing says nothing about a phone | Exit is now what can be proven: decoding a bundled sample set on the CI emulator, the permission and no-camera states in Robolectric, and the re-scan rule (N10) in unit tests. The 150 ms budget is checked on the owner's phone with a debug-only timing line (no content logged). The ZXing-Java comparison is dropped: the choice is made and nobody here can measure it (ADR-0002) |
| N5 | Med | Two emulator jobs (API 26 and 37) on every push would about double CI time on a private repository that pays per minute; F-Droid also needs public source by M8 | The emulator job runs on pushes that touch the scanner, barcode, payload or database modules or the manifest, and on demand; API 37.2 on those pushes, API 26 and the 16 KB-page image on demand and before each milestone ends. GitHub filters paths per workflow, not per job, so this is its own workflow file, `emulator.yml` ([testing](../testing.md) layer 3b). Making the repository public (free minutes, faster runners) is the owner's call (Q12) |
| N6 | Med | Native-library reproducibility and 16 KB pages were "verify early" with no concrete check | M2a's first task is a spike: add the libraries, build the release twice and compare, keep the `.so` as shipped (`packaging.jniLibs.keepDebugSymbols`, since they are already stripped), and teach `check_apk.py` to check 16 KB zip alignment and ELF segment alignment ([roadmap](../roadmap.md) M2a) |
| N7 | Med | ABI version codes: the release workflow signs and publishes only the universal APK with one static `versionCode`, but the docs say F-Droid would build ABI splits with `VercodeOperation`. If F-Droid builds per-ABI APKs with recipe version codes, our published APK can't match its build, and reproducible-build verification fails [inference: F-Droid's reproducible-builds page doesn't cover splits] | Decided in the M2a spike, when the first native library lands. Recommended: F-Droid builds the universal APK (what release.yml already signs, about 5.4 MB with zxing-cpp by our estimate) until size forces splits; then per-ABI version codes are computed in Gradle so both builds agree (Q14) |
| N8 | Med | `CAMERA` implies required camera features (see sources) | M2 adds `uses-feature` for `camera.any`, `camera` and `camera.autofocus` with `required="false"`; `check_apk.py`'s allow-list gains `CAMERA` ([03-requirements](../research/03-requirements.md) permissions) |
| N9 | Med | The content parsers (Wi-Fi, vCard, MeCard, calendar event, geo, mailto, tel, sms, EAN/UPC) are pure Kotlin, used by the scanner to read and by the QR maker (M4) to write. Inside the Android `:core:barcode` they would miss the coverage gate and the JVM-only rule | New pure-JVM module `:core:payload`: parse and build each payload type, with round-trip property tests (`parse(build(x)) == x`) and a 90 % Kover gate. `:core:barcode` keeps only the zxing-cpp / CameraX adapter and the ZXing encoder ([ADR-0008](../adr/0008-modularization.md), architecture §3) |
| N10 | Med | Re-scan loop: analysis pauses while the result sheet is up, but when it closes, the code still in view is decoded again at once, the sheet comes back, and auto-save bumps the scan count each time | A pure rule (test-first): after a result, the same content is ignored until it has been out of view for a short time (value set in the M2 plan); a scan only counts again after that ([architecture](../design/architecture.md) §4.1) |
| N11 | Med | M4's exit says every style is "decoded back by our own scanner in tests", but zxing-cpp can't run on the JVM | JVM round-trip tests decode with ZXing core's reader, which ships in the encoder artifact already (no new library); the CI emulator decodes the styled codes with zxing-cpp ([roadmap](../roadmap.md) M4) |
| N12 | Low | data-model.md makes folder names unique across the whole library, which breaks "Work › Events" next to "Home › Events" | Unique per parent, case-insensitive; one nesting level enforced in the repository ([data-model](../design/data-model.md) §2) |
| N13 | Low | Doc drift: the roadmap's table is cut in two by a paragraph (M8 falls outside it); the roadmap lists only the M0 and M1a plans; architecture says rule updates run on "unmetered + charging", the roadmap and libraries.md "battery not low"; the readiness table in next-steps is from 2026-12-19; the handoff points to "M2 points" in a review that has none; CLAUDE.md and testing.md name one coverage gate where the code has two | All fixed in this change |
| N14 | Low | The scanner plan predates stable `camera-compose`; a `PreviewView` inside `AndroidView` is the older way | The M2 UI plan compares `CameraXViewfinder` (camera-compose 1.7.0) with `PreviewView` and picks one with reasons ([libraries](../design/libraries.md)) |
| N15 | Low | M6 rule updates use WorkManager, a background component, though the owner asked for light battery use and the app has no other background work | The M6 plan decides between WorkManager and a check when the app opens (weekly at most, unmetered, opt-in) plus an "Update now" button, which needs no new library. Recommendation: the second ([roadmap](../roadmap.md) M6) |
| N16 | Low | M7 tiles: `TileService.startActivityAndCollapse(Intent)` was replaced by a `PendingIntent` overload in Android 14 [inference: the reference pages didn't load here; confirm in the M7 plan] | M7 uses AndroidX `TileServiceCompat` with a `PendingIntent` ([roadmap](../roadmap.md) M7) |

## M2 as now planned

M2 splits into two halves, the way M1 did (M1a engine, M1b screen), so there is a reviewed,
working base before any camera code:

- **M2a, scan engine and storage (no new screen):** spike (N6, N7); `FindingCopy` to `:core:ui` (N3);
  `:core:payload` (N9); `:core:barcode` with zxing-cpp and the CI emulator workflow (N5); `:core:database`
  schema v1 and `:core:data` with the scan repository, plus backup rules (N1, N2).
- **M2b, scanner screen:** UI plan in ui-build-plan.md §5 first; camera screen with permission and
  no-camera states, torch, zoom, focus, image import; result sheets per type; re-scan rule (N10);
  auto-save and the plain history list in `:feature:library`; `uses-feature` (N8).

## Fresh review of this change

A read-only reviewer (`feature-dev:code-reviewer`) read the changed documents against the code and
reported 10 points. Each was checked before acting; all were valid or worth recording, and all are
fixed: device-to-device transfer keeps the library only on Android 12+ as written (8–11 share one rule
file, to confirm in M2a); per-ABI APKs are about 2.6 MB smaller, not 1 MB; M2a also needs `:core:data`
and M2b `:feature:library` for the history list, which joins the M2b UI plan; GitHub filters paths per
workflow, so the emulator job is its own `emulator.yml`; auto-trace after a scan opens the Check screen
rather than tracing inside the use case; libraries.md still named one coverage gate; two "M2" comments
(manifest, ui-build-plan.md) and the ABI comment in `app/build.gradle.kts` were stale; root-folder
index wording (`onCreate`, and Room's schema check) and whether the emulator action accepts API 37.2
go to the M2a plan to confirm.

## What the owner decides

| # | Question | Recommended default |
|---|---|---|
| Q12 | Make the repository public now, or at M8? | Now, if you are comfortable: CI becomes free with faster runners, and F-Droid needs public source anyway. Until then the emulator job runs only when it matters (N5) |
| Q13 | Cloud backup of the library (it can hold Wi-Fi passwords)? | Only when the backup is end-to-end encrypted; device-to-device transfer keeps it on Android 12+ |
| Q14 | F-Droid: one universal APK, or one per ABI? | Universal until size forces splits |

The two items already open in next-steps (checking the brand list's domains, and which blocklists M6
may offer) stay open. A note for 4c: Wikidata's "official website" property would be a citable source
for those domains, but wikidata.org is blocked from this sandbox, so that check would run on the
owner's machine.

## Sources

- [zxing-cpp Android wrapper README](https://github.com/zxing-cpp/zxing-cpp/tree/master/wrappers/android) and its `build.gradle.kts` and `gradle/libs.versions.toml` (read through raw.githubusercontent.com)
- [io.github.zxing-cpp:android 3.2.2 POM and AAR](https://repo1.maven.org/maven2/io/github/zxing-cpp/android/3.2.2/) (read through Google's Maven Central mirror)
- [F-Droid Inclusion Policy](https://f-droid.org/en/docs/Inclusion_Policy/)
- [F-Droid Reproducible Builds](https://f-droid.org/docs/Reproducible_Builds/)
- [Binary Eye build files](https://github.com/markusfisch/BinaryEye) and its [fdroiddata recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/de.markusfisch.android.binaryeye.yml)
- [GitHub-hosted runners reference](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)
- [GitHub Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions)
- [Hardware-accelerated Android virtualization on 2-vCPU runners](https://github.blog/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/), GitHub changelog
- [`<uses-feature>`](https://developer.android.com/guide/topics/manifest/uses-feature-element), developer.android.com
- [Back up user data with Auto Backup](https://developer.android.com/identity/data/autobackup), developer.android.com
- Google Maven metadata for `androidx.camera`, `androidx.room3`; Maven Central metadata for `com.google.zxing:core`; Google's system-image repository XML (`sys-img/android`, `sys-img/google_apis`)
