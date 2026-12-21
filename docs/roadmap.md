# Roadmap

**Date:** 2026-12-19 · **Status:** Accepted (owner, 2026-12-19)

Milestones are ordered by dependency and risk, not by the numbering in the owner's brief. The URL
engine comes first because scanning (auto-clean, warnings), the inspector and the shortener all use it.
Each milestone ends with: tests green in CI, docs updated (CLAUDE.md, the relevant design doc,
changelog), and a short manual test on a device/emulator matrix.

## Milestone overview

| # | Milestone | Delivers | Depends on |
|---|---|---|---|
| M0 | Foundation | Buildable skeleton, CI, design system v0, F-Droid-ready build config | — |
| M1a | URL engine core | Pure-Kotlin offline cleaning, lookalike analysis and verdicts, fully tested | M0 |
| M1b | Check screen + tracer | Redirect tracer, verdict UI, share/VIEW/PROCESS_TEXT entry, browser hand-off | M1a |
| M2 | Scanner | CameraX + zxing-cpp, image import, typed result sheets, auto-clean/analyse | M1 |
| M3 | Library | Room schema, history, folders, tags, labels, search, export/import | M2 |
| M4 | QR generator | Typed forms, pixel styles, PNG/SVG export, display mode, save to library | M0 (M3 for saving) |
| M5 | Shortener | Provider abstraction, spoo.me, is.gd, v.gd, TinyURL & T.LY (BYOK), SmartLnks hand-off, history | M1b, M3 |
| M6 | Reputation & rules | VirusTotal BYOK, opt-in rule updates, optional hosts lists | M1 |
| M7 | Integrations | QS tiles, launcher shortcuts, "Open with" polish, multi-URL text | M1–M6 |

Order changed by the owner on 2026-12-20 (decisions log Q11): VirusTotal is part of the owner's
feature 4, so it now comes before the integrations, which are extras from the competitive analysis.
| M8 | Release 1.0 | Accessibility & performance pass, localisation scaffold, reproducible build, F-Droid submission | all |

**MVP (v0.1, internal):** M0–M2 plus basic history. Detailed plans: [M0](superpowers/plans/2026-12-19-m0-foundation.md), [M1a](superpowers/plans/2026-12-19-m1a-url-engine-core.md); see [next-steps.md](next-steps.md). **Public beta (v0.5):** + M3–M5.
**1.0 on F-Droid:** + M6–M8.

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
  screen needs them and the scanner reuses them in M2.
- Check screen: paste field, verdict card, reasons, cleaning diff with restore, trace view, open / copy /
  share; Custom Tabs or chooser to open in the real browser.
- Entry points: share target, `PROCESS_TEXT`, `ACTION_VIEW` http/https ("Open with URL Toolbox").
- **Exit:** ≥ 300 analyser test cases; tracer passes the MockWebServer suite, one test per hop
  outcome; 20 phishing-style samples from public lists added to the offline corpus (a JVM test, never
  visited) with correct warnings; the owner's phone-test list covers the share sheet, text selection,
  "Open with", browser hand-off and tracing a few harmless short links.
- **Status:** M1a and M1b met their exit criteria on the JVM (2026-12-20/21; evidence in the
  [M1b completion check](reviews/2026-12-21-m1b-completion-check.md)); the phone tests are the owner's.

## M2 · Scanner

- CameraX preview + `ImageAnalysis` (KEEP_ONLY_LATEST, ~720p, crop to viewfinder), torch, pinch zoom,
  tap-to-focus, lifecycle-bound; zxing-cpp decoding; duplicate debounce; haptic + signature animation.
- Image import via Photo Picker; multiple codes per image with selection.
- CI gains an emulator job (`connectedDebugAndroidTest`, API 26 and 37) that decodes a bundled set of sample barcode images with zxing-cpp; the JVM can't load its Android native library (testing.md layer 3b).
- Content parsers: URL, Wi-Fi, vCard/MeCard, mailto, tel, sms, geo, calendar event, EAN/UPC, plain text.
- Result sheet per type; URLs run the offline pipeline automatically (auto-clean on by default).
- Basic history (saved items list) to be expanded in M3.
- **Exit:** benchmark on a low-end device (decode < 150 ms/frame; no frame backlog); permission-denied
  and no-camera paths tested.

## M3 · Library

- First, confirm Room 3 still supports `@Fts4` with the platform driver (review finding R13); fallback is an FTS4 table created in a migration callback plus a raw `@Query`.
- Room 3 schema per [data-model.md](design/data-model.md); FTS4 search; filters; favourites.
- Folders (1 nesting level), tags, title + colour label; multi-select move/tag/delete with undo.
- Duplicate scan counting; retention setting.
- JSON/CSV export and import via SAF.
- **Exit:** migration test harness in place; 1,000-item list scrolls smoothly; export→import round-trip test.

## M4 · QR generator

- Forms: link, text, Wi-Fi, contact, email, SMS, phone, location, event; validation and live preview.
- Styles: classic / pixel candy / rounded; colours with scannability contrast check; error-correction
  level; optional centre icon (forces level H).
- Export PNG (share via FileProvider with explicit URI grant) and SVG; display mode; save to library.
- "Make QR" action from scan results, check results and short links.
- **Exit:** every generated style is decoded back by our own scanner in tests (round-trip).

## M5 · Shortener

- `ShortenerProvider` interface with capability flags ([ADR-0006](adr/0006-shortener-provider-policy.md)).
- Providers: spoo.me (anonymous/key, custom instance), is.gd, v.gd, TinyURL (key), T.LY (key).
- SmartLnks hand-off: copy link → open smartlnks.com in the chosen browser → "Paste short link" to save it (decisions log Q1).
- TinyURL contract confirmed from its OpenAPI 2.4.2 spec (Bearer token, error codes). Live smoke tests are opt-in scripts the owner runs with tokens in environment variables; tokens never go into the repo, CI or chat.
- Options UI only for supported features (alias, expiry, password, max clicks).
- Key management screen (encrypted storage, "get a key" links, terms links); first-use disclosure per provider.
- Client-side rate limiting; friendly 429 handling; results saved as library items.
- **Exit:** recorded-response tests for every provider + one live smoke test each (manual, documented).

## M6 · Reputation & rules

- VirusTotal: key entry, lookup by URL id, optional submit, quota display, limiter.
- Opt-in rule updates via WorkManager (unmetered, battery not low), hash verification, rollback.
- Optional hosts/blocklist labels (user picks list URLs, opt-in download).

## M7 · Integrations

- Quick Settings tiles: *Scan*, *Clean clipboard* (foreground read via a translucent activity).
- Launcher shortcuts: Scan, Check clipboard, New QR.
- Handle texts with several URLs; "Open immediately when there are no warnings" option for the VIEW flow.
- Optional home-screen widget (Glance) — only if size/battery budget allows.

## M8 · Release 1.0

- Accessibility audit (TalkBack, font scale 200 %, contrast), adaptive layouts on tablet/foldable.
- Performance: start-up trace, APK size check against budget; decide on Baseline Profile only if it keeps
  the build reproducible.
- Strings externalised; translation platform choice (Weblate is common for F-Droid apps).
- Reproducible build verified (build twice from a clean checkout, compare with `apksigcopier`/diffoscope).
- F-Droid: final fastlane metadata, screenshots, `fdroiddata` merge request with build recipe,
  anti-feature disclosure as advised by reviewers.

## Risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Shortener APIs change or add CAPTCHA/keys | Med | Med | Provider abstraction, fixtures, quick provider disable via settings; spoo.me self-hosting |
| F-Droid labels app NonFreeNet | Med | Low | Disclose honestly; FOSS default provider; offline core |
| Native zxing-cpp breaks reproducible builds | Low–Med | Med | Verify early (M2); ZXing-Java fallback flavour |
| Lookalike false positives annoy users | Med | Med | Conservative thresholds, clear wording, "Not suspicious? Tell us" via issue link, curated lists |
| Pixel style hurts readability/accessibility | Low | Med | Pixel font only for large display text; accessibility audit each milestone |
| Scope creep (product lookup, frontends, widgets) | Med | Med | Roadmap gate: new features only after 1.0 unless the owner reprioritises |
