# Architecture

**Date:** 2026-12-19, updated 2026-12-23 · **Status:** Accepted (owner, 2026-12-19)

## 1. Goals and constraints

| Driver | Consequence |
|---|---|
| F-Droid, FOSS-only | AndroidX + Kotlin + FOSS libs only; no GMS/ML Kit; reproducible build. |
| Lightweight | Target release APK ≤ 8 MB per ABI split; cold start < 500 ms on a mid-range device; no background services. |
| Battery efficient | Camera bound to screen lifecycle; analysis throttled; no polling; no background work except, if the M9 plan picks it, opt-in rule updates on unmetered and battery not low (roadmap M6). |
| Offline-first | Scan, generate, clean, inspect-offline and library work with no network. |
| Testable core | URL logic in a pure-Kotlin JVM module with exhaustive unit tests. |
| Clean code | Layered architecture, unidirectional data flow, small focused modules, dependency inversion at boundaries. |

## 2. High-level shape

Single-activity app, Jetpack Compose UI, **unidirectional data flow** (UDF):

```
 UI (Compose screen) ──events──▶ ViewModel ──calls──▶ UseCase / Repository ──▶ Data sources
        ▲                            │                                          (Room, DataStore,
        └────── StateFlow<UiState> ◀─┘                                           OkHttp, zxing-cpp)
```

Layers follow the [Android app architecture guide](https://developer.android.com/topic/architecture):
- **UI layer** — stateless composables + one `ViewModel` per screen exposing `StateFlow<UiState>`
  and accepting `onEvent(...)`. One-off effects (open browser, share sheet) via a `Channel`.
- **Domain layer** — use cases only where logic spans repositories or is reused
  (e.g. `ProcessScannedCode` in `:core:data` = parse → clean → analyse → save). No use-case wrappers
  around a single repository call.
- **Data layer** — repositories own sources of truth; Room for user data, DataStore for
  settings, OkHttp for network, zxing-cpp for decoding.

## 3. Module graph

Gradle multi-module with convention plugins in `build-logic/` (pattern from
[Now in Android](https://github.com/android/nowinandroid)). Kept deliberately small.

```
:app                         ← Activity, Navigation 3 graph, DI root, intent entry points
 ├─ :feature:check           ← "Check" destination: verdict card, redirect chain, clean diff
 ├─ :feature:scanner         ← CameraX preview + analysis, image import, result sheet
 ├─ :feature:library         ← Saved items: folders, tags, labels, search
 ├─ :feature:generator       ← The Make tab's QR codes: text or a form, look, share, save (M4a, M4b)
 ├─ :feature:shortener       ← The Make tab's short links (M5a); `:app` joins it with the QR codes (`MakeTab`)
 ├─ :feature:settings        ← Scans, look, keys, licences; the library as a file, out and in (M3b)
 │
 ├─ :core:designsystem       ← Theme (Material You + pixel accents), components, icons, fonts
 ├─ :core:ui                 ← Shared composables tied to models (UrlText, VerdictCard, finding wording)
 ├─ :core:data               ← Repositories (interfaces + impls), use cases
 ├─ :core:database           ← Room 3 schema, DAOs, migrations, FTS
 ├─ :core:datastore          ← Proto/Preferences DataStore, encrypted key store
 ├─ :core:network            ← OkHttp client factory, provider clients, VirusTotal, domain registers (RDAP), tracer transport
 ├─ :core:barcode            ← Decoder over zxing-cpp (Android)
 ├─ :core:qr      (pure JVM) ← Text into a QR code (ZXing core) and into its pixels, in three looks (M4a)
 ├─ :core:payload (pure JVM) ← Parse and build code contents: Wi-Fi, contact, event, geo, mailto, tel, sms, product
 ├─ :core:url   (pure JVM)   ← URL parsing, cleaning engine, lookalike analysis, verdict scoring
 ├─ :core:model (pure JVM)   ← Plain data classes shared everywhere
 ├─ :core:testing            ← Fakes, fixtures, MockWebServer helpers, test rules
 └─ :core:screenshots        ← Tests only: records a screen and looks at it for accessibility
```

Dependency rules (enforced by convention plugins and reviewed in PRs):
- `feature:*` depend on `core:*`, never on each other. Cross-feature navigation goes through
  `NavKey`s defined in `:app` (or a tiny `:core:navigation` if needed later).
- `core:url`, `core:payload`, `core:qr` and `core:model` have **no Android dependency** → fast JVM tests, reusable.
- Anything two features show the same way lives in `:core:ui`: the link card with its buttons and reasons, and the
  `result` package (a card for every kind of code, what its button starts, the sheet).
- `core:network` implements interfaces that live in the pure modules (`HopFetcher` in `core:url`, `LinkShortener` and
  `LinkScanner` in `core:model`); features never see an OkHttp type, and `:app` joins the two.

Why this granularity: features are independent enough to build and test in isolation; the
pure-Kotlin URL core is the riskiest logic and deserves its own test-first module. We avoid
splitting further (e.g. per-feature api/impl modules) until build times justify it.

**Modules are created when a milestone first needs them, not all at M0** (plan review finding R1).
M0 creates `build-logic`, `:app` and `:core:designsystem`; M1a adds `:core:model`, `:core:url` and
`:core:testing`; each later milestone adds its own modules: M1b adds `:core:network`, `:core:ui`,
`:core:datastore` and `:feature:check`; M2a adds `:core:payload`, `:core:barcode`, `:core:database` and
`:core:data` (the scan repository and `ProcessScannedCode`, built 2026-12-22); M2b adds `:feature:scanner` and
`:feature:library`, which starts as the plain newest-first list of saved scans and grew into the full
library in M3a (2026-12-25), and `:feature:settings` with its first rows (built 2026-12-23); M5a adds `:feature:shortener`
(built 2026-12-23).

`:core:payload` exists because the scanner reads payloads and the QR maker (M4) writes the same ones:
one pure module that parses and builds each type gets round-trip tests and the coverage gate, which it
would miss inside the Android `:core:barcode`.

The offline engine is created once (`UrlEngineFactory.create()` loads the bundled rules and lists)
as a Hilt singleton on a background dispatcher, never on the main thread at start-up.

## 4. Key flows

### 4.1 Scan → inspect → save

```
CameraPane (in the composition only while the camera is needed)
   → CameraX: preview and analysis, both 4:3, analysis about 1280 × 960, KEEP_ONLY_LATEST
   → CodeAnalyzer, on the camera's own thread:
        FrameGate   at most one frame in 100 ms is read, the others are closed at once
        scanRegion  only what the frame on screen covers, plus 15 %
        BarcodeDecoder (zxing-cpp)
   → ScanViewModel.onFrame, on the main thread
        RescanRule  the same content counts again only after 1.5 s out of view
        tick, frame snaps shut (250 ms, none with animations off) while the code is processed
   → ProcessScannedCode
        ReadCode    parse (:core:payload), then check a link offline (:core:url); nothing else loads the engine
        save        if "Save scans automatically" is on; a repeat raises scanCount; a full phone still shows the result
   → ResultSheet (:core:ui, the same one the Library opens)
        "Trace" and "See in Check" hand the text to Check as ToCheck; a link from a code is marked as one link, so
        Check can't split it and contact a server the button didn't name
```

A picture takes the same path from `ProcessScannedCode` on: `ContentPictureReader` reads a version of at most 4 megapixels,
then one of 12.5 if that held nothing. Opening an item in the Library uses `ReadCode` alone, so it isn't a new scan.

**Nothing can leave the camera on:** it has no switch. A result, another tab or Settings takes `CameraPane` out of the
composition, which unbinds it; CameraX stops it with the activity; the screen is never kept awake.

### 4.2 Shared / intercepted link

`ACTION_SEND text/plain`, `PROCESS_TEXT`, or `ACTION_VIEW http(s)` → `EntryRouter` extracts the
URL(s) → Check screen.

- **A shared picture, the icon's shortcuts, the tile (M7a)** take the same way in: `EntryRouter` says what is wanted, `MainActivity`
  hands it on (`PendingPicture`, like `PendingCheckInput`) and counts an `Arrival` for the shell, which shows the right tab
  as the root. Only `content:` pictures are read. The shortcuts start `ShortcutActivity`, not exported, which starts the app that is there.

- **Handing over (M5a):** "See in Check", Trace and "Shorten" lead to another tab. `ShellNavigation.cameFrom` remembers the
  one they came from, so Back returns there; choosing a tab forgets it. `ResultNavigation.leavingAfter` closes a sheet first.
- **Back stacks (M1c):** `ShellNavigation` (immutable: tab, root tab, settings open) decides what Back does; the shell
  keeps the decorated entries of every tab (`rememberDecoratedNavEntries`) and shows the current ones, so a result
  in Check, with its ViewModel, is still there after a look at the Library. An outside link makes Check the root, so
  Back returns to the app it came from and never opens the camera. Typed text is in `SavedStateHandle`.
- To receive tapped links, the app declares a browsable `VIEW` filter for `http`/`https`, which
  makes it eligible for Android's *default browser* role (URLCheck works the same way). Users who
  want every link checked set URL Toolbox as the default browser; others use the share sheet.
- **"Open" must never resolve back to URL Toolbox** (review finding R7). If we are the default
  browser, a plain `ACTION_VIEW` or a Custom Tab without a package would loop. The app queries
  installed browsers (`<queries>` for `VIEW` + `https`, no `QUERY_ALL_PACKAGES`), excludes its own
  package, and opens the link in the phone's default browser, or in the only other one there is, as a Custom Tab
  where the browser has them; otherwise it shows a chooser without URL Toolbox. There is no setting for it.

### 4.3 Shorten

Built in M5a ([plan](../superpowers/plans/2026-12-23-m5a-shortener.md)):

```
Make tab, or "Shorten" on a link's result (used exactly as shown there)
   → offline check: cleaned with Put back; short, home-network and non-web links stop here
   → tap "Shorten · sends to is.gd" (the only place a request starts)
   → ShortenLink (:core:data): the same link made before with this service is reused, nothing is sent
   → with a key, if the service's line on the screen says so: read from ApiKeyStore only now; can't it be read, nothing is sent
   → LinkShortener (:core:model) → OkHttpLinkShortener (:core:network): one HTTPS request, no redirects, no retry;
        an answer counts only if it is a link on the service's own host
   → saved as a SHORT_LINK item, also when the person has left; shown even if saving fails
```

With the person's own keys since M5b ([plan](../superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)):

```
Settings, Keys → ApiKeyStore (:core:datastore, pure Kotlin): one sealed entry per service in files/datastore/api_keys.preferences_pb
   → SecretBox ← KeystoreBox (:core:data): AES-256 in GCM, the key never leaves Android's key store
```

SmartLnks has no interface for apps: Make copies the link and opens the website in the browser; what the person brings back is checked offline
(`Returned.kt`) and saved like any other short link. The app itself contacts nobody.

### 4.4 Make a QR code (M4a)

```
Make tab, or "Make QR code" on a result (a link as its card shows it, any other code as scanned)
   → all of it one link? offline check: cleaned with Put back; anything else is used as typed
   → QrEncoder (:core:qr): squares, level M, UTF-8 when it isn't plain ASCII
   → QrPainter (:core:qr): pixels, a whole number for each square; the screen, the shared PNG and the tests use the same ones
   → Share (cache file through PictureProvider), Save picture (Android's file window), Full screen, Save to Library (GENERATED item)
```

No step contacts a server.

### 4.5 Organise and find (M3a)

```
Organise card (:feature:library; :app lends it to the scanner's result) → OrganiseViewModel ┐
Library tab: All, Folders, Tags, search, several at once → LibraryViewModel, LibraryChanges ┤
   → OrganiseRepository (:core:data): names, moving, tagging, each in one transaction, with an Undo
   → LibraryBrowser (:core:data): items of a folder, tag or kind; search; delete with an Undo
        → FTS4 and names of tags and folders in SQL → WhyFound (:feature:library): the reason, and no hit by a password only
```

**A library file, out and in (M3b):**

```
Settings, card Library → TransferViewModel → Android's window (launchers in SettingsRoute, so the answer survives the app being ended)
   → LibraryTransfer (:core:data, transfer/): LibraryFile (the JSON), Merge and ImportPlan (the rules, no database), one transaction
   → ChosenPlace (:core:ui, file/): writes, reads back, compares; every fault of the other app stays in there
```

No step contacts a server.

## 5. Concurrency and lifecycle

- Coroutines + Flow everywhere; `viewModelScope` for screen work; no `GlobalScope`.
- Dispatchers injected (`@IoDispatcher`, `@DefaultDispatcher`) for testability.
- Camera bound with `LifecycleCameraController`/`ProcessCameraProvider.bindToLifecycle`;
  analysis stops when the result sheet is up and when the screen leaves composition.
- Network calls are cancellable; leaving the inspector cancels a trace.

## 6. Dependency injection

Hilt ([ADR-0005](../adr/0005-dependency-injection-hilt.md)). One `@HiltAndroidApp`, `@AndroidEntryPoint`
activity, `@HiltViewModel` screens. Pure-JVM modules use constructor injection with `javax.inject`
annotations only.

## 7. Error handling

- What can go wrong is a sealed type of its own where it matters (`ShortenOutcome`, `TraceStop`, `HopResponse`), or null
  where there is only "it didn't work" (a full phone, a picture that won't open).
- UI maps errors to friendly copy and, where there is one, a way to try again.
- Whatever comes from outside (codes, links, pages, other apps' files, the settings file) may be broken and never stops the app.
- No crash reporter (privacy). StrictMode and LeakCanary were planned for debug builds and aren't in (2026-12-26).

## 8. Testing strategy (summary)

| Level | Tooling | Scope |
|---|---|---|
| Unit (JVM) | JUnit 4, kotlin.test, Kotest assertions/property, Turbine, MockK sparingly | `core:url` (table-driven: cleaning, IDN, confusables, scoring), parsers, ViewModels with fakes |
| Network contract | OkHttp MockWebServer + recorded JSON fixtures | Each shortener provider, VirusTotal, tracer hop logic |
| Database | Room in-memory + migration tests | DAOs, FTS search, folder/tag relations |
| UI | Compose UI tests (Robolectric where possible), screenshot tests later | Critical screens and accessibility semantics |
| Manual | Device matrix (API 26, 31, 37; phone + tablet/foldable emulator) | Camera, insets, predictive back |

CI (GitHub Actions): the gate in [testing.md §1](../testing.md#1-the-gate) on every push and PR;
Kover coverage reports for `core:url` and `core:network` with a ≥ 90 % line-coverage gate (`core:payload` joins in M2a); a **reproducibility job**
that builds the unsigned release APK twice from clean checkouts and fails if they differ (review
finding R4: cheaper to keep reproducible from day one than to fix at release).

## 9. Performance and size budget

| Metric | Budget | How |
|---|---|---|
| APK (arm64 split, release) | ≤ 8 MB | R8 full mode, resource shrinking, ABI splits, no ICU4J/Guava, vector icons |
| Cold start | < 500 ms (Pixel 6a-class) | Lazy init, no work in `Application.onCreate` beyond Hilt |
| Scan latency | < 150 ms per analysed frame | zxing-cpp native, crop to the frame on screen; debug builds show the time on the camera |
| Idle CPU | 0 | No background services; camera off when not visible |

A Baseline Profile would help start-up, but profile generation can hurt reproducible builds;
revisit at M8 after reproducibility is proven.
