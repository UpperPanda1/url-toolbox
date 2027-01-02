# Libraries and toolchain

**Date:** 2026-12-19 · **Status:** Accepted (owner, 2026-12-19)

Versions are the latest stable releases found on Google Maven / Maven Central on 2026-12-19.
Pin them in `gradle/libs.versions.toml` at M0 and update deliberately (Renovate or manual monthly
check). Every library below is FOSS and available from a repository F-Droid accepts.

## Toolchain

| Tool | Version | Notes |
|---|---|---|
| Kotlin | **2.4.21** | Not 2.5.0: Hilt 2.61's processor reads Kotlin metadata only up to 2.4 ("Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0") **[measured 2026-12-19]**. Move to 2.5 when Hilt supports it. |
| KSP | 2.3.16 | Room 3 and Hilt code generation (no KAPT) |
| Android Gradle Plugin | 9.5.3 | Built-in Kotlin (no `kotlin-android` plugin needed) works with KSP 2.3.16 + Hilt 2.61 **[measured]**. Set `dependenciesInfo { includeInApk = false; includeInBundle = false }` for F-Droid |
| Gradle | 9.9.4 (wrapper) | AGP 9.5 needs ≥ 9.6.0. `org.gradle.jvmargs=-Xmx4g`: the default heap thrashed **[measured]** |
| Build-tools | 36.0.0 | AGP 9.5 minimum |
| JDK | 21 (OpenJDK/Temurin) | F-Droid needs a FLOSS JDK |
| compileSdk | **37.2** | Compose BOM 2026.12.00 requires compileSdk ≥ 37.1 **[measured]**. AGP DSL: `compileSdk { version = release(37) { minorApiLevel = 2 } }`; SDK package `platforms;android-37.2` |
| targetSdk | 37 | Android 17 |
| minSdk | 26 | Android 8.0 (confirmed by the owner 2026-12-19) |

## Runtime libraries

| Purpose | Library | Version | License | Why this one |
|---|---|---|---|---|
| UI | Jetpack Compose BOM | 2026.12.00 | Apache-2.0 | Modern declarative UI; less code than Views |
| Design system | Compose Material 3 | 1.5.0 | Apache-2.0 | Material You dynamic colour; Expressive theming now stable |
| Adaptive layouts | Material 3 Adaptive | 1.3.0 | Apache-2.0 | Window size classes, list-detail on tablets/foldables (required behaviour at target 37) |
| Navigation | Navigation 3 | 1.2.2 | Apache-2.0 | Compose-first, back stack owned by the app, predictive back |
| Lifecycle / ViewModel | lifecycle-*-compose, lifecycle-viewmodel-navigation3 | 2.11.1 | Apache-2.0 | ViewModels scoped to Nav3 entries |
| Activity | activity-compose | 1.13.1 | Apache-2.0 | Edge-to-edge, Photo Picker contract |
| DI | Hilt (Dagger) + androidx.hilt | 2.61 / 1.4.0 | Apache-2.0 | Compile-time DI; see [ADR-0005](../adr/0005-dependency-injection-hilt.md) |
| Async | kotlinx-coroutines | latest 1.x | Apache-2.0 | Structured concurrency, Flow |
| Serialization | kotlinx-serialization-json | 1.13.0 | Apache-2.0 | Reflection-free JSON for APIs, rules, export |
| Database | Room 3 (`androidx.room3`) | 3.0.3 | Apache-2.0 | KSP-only, coroutine-first, `SQLiteDriver`; see [ADR-0004](../adr/0004-storage-room3.md) In use from M2a with the `androidx.room3` Gradle plugin (schema export) and `androidx.sqlite:sqlite-framework` 2.7.1 (`AndroidSQLiteDriver`, the platform SQLite). FTS4 with `unicode61` runs on Robolectric's SQLite 3.50.6 [measured 2026-12-22]; adds no native library |
| Settings | DataStore Preferences | 1.3.0 | Apache-2.0 | Async key/value |
| Background (opt-in only) | WorkManager | 2.12.0 | Apache-2.0 | Rule-list updates on unmetered + battery-not-low, **if** the M9 plan chooses it over a check when the app opens (roadmap M6) |
| HTTP | OkHttp | 5.5.1 | Apache-2.0 | Manual redirect control, guarded DNS, bundled Public Suffix List; see [ADR-0003](../adr/0003-networking-okhttp.md) |
| Camera | CameraX (core, camera2, lifecycle, `camera-compose`) | 1.7.0 | Apache-2.0 | Lifecycle-aware preview and `ImageAnalysis`. `camera-compose` rather than `camera-view`: tap to focus and pinch to zoom are built in, and `camera-view` would bring `camera-video`, `appcompat` and `fragment` [measured: POMs]. It brings Guava (Apache-2.0), which R8 removes almost whole |
| Annotations | `javax.inject` | 1 | Apache-2.0 | `@DefaultDispatcher` in `:core:data`; already in the APK through Hilt |
| Barcode decode | zxing-cpp Android wrapper `io.github.zxing-cpp:android` | 3.2.2 | Apache-2.0 | Fast native decoder, reads ImageProxy directly, inverted/damaged codes; see [ADR-0002](../adr/0002-barcode-engine.md). **[measured 2026-12-22]** still the latest release; minSdk 21; brings `camera-core` 1.6.2 as an `api` dependency (our 1.7.0 wins); four ABIs, 644–950 KB of `.so` each, already stripped, ELF segments 16 KB-aligned. Binary Eye uses zxing-cpp too, but its maintainer's own JitPack build, not this artifact; F-Droid accepts this one because Maven Central is a trusted repository [verified: Inclusion Policy] |
| Barcode encode | ZXing core `com.google.zxing:core` | 3.6.0 (from M4a) | Apache-2.0 | Pure-Java encoder (zxing-cpp's Android wrapper is built with `ZXING_WRITERS=OFF`, so it is decode-only [code, 2026-12-22]). Its reader also runs on the JVM, which M4a's tests use. 3.6.0 (2026-12-19) makes the same QR codes as 3.5.4 for 32 texts [measured 2026-12-24]; its other changes are fixes in readers and other formats. **Needs `CHARACTER_SET = UTF-8` for text that isn't ASCII, or letters outside Western Europe are lost** [measured] |
| QR rendering | **Own drawing** in `:core:qr`: pixels in whole numbers, no Compose (from M4a) | — | ours | Three looks in about a hundred lines, tested by reading the pixels back; the screen and the PNG are the same picture. Avoids QRose pulling Compose Multiplatform artifacts that can duplicate AndroidX Compose (review finding R3) |
| Custom Tabs | androidx.browser | 1.10.0 | Apache-2.0 | Open links in the user's browser. In use from M1b **[measured 2026-12-20: POM licence Apache-2.0, AAR minSdk 23, minCompileSdk 36]** |
| Splash | core-splashscreen | 1.2.0 | Apache-2.0 | Consistent splash on API 26–30 |
| Coverage | Kover Gradle plugin (JetBrains) | latest stable | Apache-2.0 | Line coverage gate (90 %) for `:core:url` and `:core:network`; `:core:payload` joins in M2a |
| Licenses screen | AboutLibraries (compose-m3 + Gradle plugin) | latest stable | Apache-2.0 | Generates the in-app open-source notices at build time |
| Colour harmonising | ~~MaterialKolor~~ (not used) | — | MIT | Decided 2026-12-20 not to harmonise verdict colours ([ui-build-plan.md §4.1](ui-build-plan.md)) |

**Deliberately not used**

| Library | Reason |
|---|---|
| Google ML Kit / Play Services barcode | Proprietary → F-Droid rejection |
| Retrofit / Ktor | Only ~6 endpoints; OkHttp + serialization is smaller and gives full redirect control |
| ICU4J (≈13 MB) | Too heavy; `java.net.IDN` + our UTS #39 skeleton table cover lookalike detection |
| Guava | Size; OkHttp already provides public-suffix lookups |
| androidx.security-crypto | Deprecated; use Android Keystore AES-GCM directly (`KeystoreBox` in `:core:data`, M5b) |
| `sqlite-bundled` | ~1 MB native per ABI; platform SQLite is enough (FTS4) |
| Firebase / Crashlytics / any analytics | Tracking anti-feature; privacy promise |
| Downloadable Google Fonts | Goes through Play Services; bundle OFL fonts instead |

## Test and quality tooling

| Purpose | Library | Version |
|---|---|---|
| Unit tests | JUnit 4.13.2 (+ kotlin.test) | — |
| Flow testing | Turbine | 1.2.1 |
| Assertions / property tests | Kotest assertions + property | 6.3.0 |
| Mocks (sparingly; prefer fakes) | MockK | 1.14.13 |
| HTTP fixtures | OkHttp `mockwebserver3` | 5.5.1 (in use from M1b: the tracer's fetcher tests) |
| Test TLS certificates | OkHttp `okhttp-tls` | 5.5.1 (Apache-2.0; a self-signed certificate for the TLS-failure test) |
| Android unit tests | Robolectric | 4.18.1 (runs API 37 **[measured]**). `robolectric.defaultFrameDelayMs=1`, or screenshots are blank now and then (handoff.md §8). 4.19-beta-1 moves its clock only when a frame is finished: with 4.19, take the setting away and see whether `FrameTimeTest` stays green |
| Accessibility of every recorded picture | Google's Accessibility Test Framework | 4.1.1 (Apache-2.0 **[verified: its POM]**), in `:core:screenshots`, **tests only**, so nothing of it is in the APK. Works on Robolectric from Android 14 on. Its check of contrast guesses the colours and its check of equal names knows no roles, so both are ours instead (`ContrastRule`, `SameNameRule`) |
| Screenshot tests | Roborazzi (+ `roborazzi-compose`, Gradle plugin) | 1.82.0 (Apache-2.0; rendered a Compose screen on Robolectric in the sandbox **[measured]**) |
| Compose UI tests | ui-test-junit4 | via BOM |
| Instrumented | androidx.test.ext:junit | 1.3.0 |
| Static analysis | Android Lint (warnings as errors), ktlint via the ktlint Gradle plugin 15.0.1, detekt 1.23.8 **[measured 2026-12-20: runs on Kotlin 2.4 sources without type resolution and failed correctly on a planted NestedBlockDepth/MagicNumber file]** | — |
| Leak detection (debug) | LeakCanary | not in use (2026-12-26) |

## Bundled data and assets

| Asset | License | Notes |
|---|---|---|
| ClearURLs rules snapshot | LGPL-3.0 | `core/url/src/main/resources/rules/clearurls.min.json` from ClearURLs/Rules commit 0024e16 (2026-12-21), with SHA-256, licence and source note **[measured 2026-12-28: 206 providers, all compile in Java regex]** |
| Unicode confusables (trimmed) | Unicode License v3 | `core/url/src/main/resources/unicode/confusables-ascii.txt`: 1,520 mappings to ASCII letters and digits from Unicode 17.0.0 (unicodetools commit 2e3bb50), by `scripts/gen_confusables.py` |
| Top-level domains | MPL-2.0 (Public Suffix List) | `core/url/src/main/resources/lists/tlds.txt`: 1,446 TLDs from the PSL's ICANN section (commit 12c041c), by `scripts/gen_tlds.py` |
| Brand and shortener lists | GPL-3.0 (ours) | `lists/brands.json` (203 brands, 951 official domains, 4 official addresses on shared suffixes) and `lists/shorteners.txt` (308 hosts), curated in the repo. Shorteners added in M7a: the services behind QR codes that Unit 42, Unitag and QR TIGER name, and MISP's warning list of shorteners (CC0), gone through by hand. Domains: M1a's 386 from knowledge (not yet confirmed one by one); Google's country domains from its published `google.com/supported_domains`; other country sites added in M1c only when the site's own certificate also names the brand's main domain (245 of 268 candidates passed) **[measured 2026-12-23]**. The 24 added in M7a are among the 50,000 most visited sites and known as the brand's own; they weren't checked against a certificate |
| Domain registers | CC0 1.0 (IANA) | `core/url/src/main/resources/lists/registers.txt`: 592 registers for 1,203 endings, from IANA's RDAP bootstrap file of 2026-12-02, by `scripts/gen_registers.py`. Renewed with every release (M7c) |
| Own link rules | GPL-3.0 (ours) | `core/url/src/main/resources/rules/urltoolbox.json`: link wrappers, click ids and what single sites add to shared links, as far as ClearURLs lacks them, in the same format. The names also stand in AdGuard's TrackParamFilter (GPL-3.0) or Brave's clean-urls (MPL-2.0); the rules are written anew |
| Pixelify Sans | OFL-1.1, no Reserved Font Name | Variable 400–700, bundled whole (79 KB, Latin, Greek, Cyrillic) from google/fonts `ofl/pixelifysans`; licence in `core/designsystem/src/main/assets/licenses/` **[measured 2026-12-20]** |
| JetBrains Mono | OFL-1.1, no Reserved Font Name | Variable 100–800 from google/fonts `ofl/jetbrainsmono`, subset by `tools/design/subset_fonts.py` to Latin, Greek, Cyrillic and punctuation with ligatures (`calt`) removed (88 KB); licence beside Pixelify's **[measured 2026-12-20]** |
| Pixel icons, mascot | GPL-3.0 or CC-BY-SA-4.0 (ours) | Hand-made; no NC/ND licences (avoids *NonFreeAssets*). Icons are drawn in code from 16 × 16 grids (`PixelIcons.kt`); the kinds of code in `CodeIcons.kt`; Linky from 40 × 18 two-colour grids (`art/Linky.kt`) |

### Design-time tools (not built or shipped)

| Tool | License | Use |
|---|---|---|
| materialyoucolor 3.1.0 (Python) | MIT; port of material-color-utilities (Apache-2.0) | `tools/design/generate_fallback_scheme.py` writes `FallbackColors.kt` |
| fontTools 4.69.1 (Python) | MIT | `tools/design/subset_fonts.py` subsets JetBrains Mono |
| segno 1.6.6, python-barcode 0.16.1, zxing-cpp 3.2.2 and Pillow 13.0.0 (Python) | BSD-3, MIT, Apache-2.0, MIT-CMU (HPND) | `scripts/gen_barcode_samples.py` renders the emulator test's sample barcodes (M2a) |
| segno 1.6.6, zxing-cpp 3.2.2, OpenCV and NumPy (Python) | BSD-3, Apache-2.0, Apache-2.0, BSD-3 | `tools/design/measure_qr_looks.py` measures how well each look of a QR code scans (M4a) |
