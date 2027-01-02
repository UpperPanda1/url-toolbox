# CLAUDE.md — URL Toolbox

Guidance for Claude (and any contributor) working in this repository. Keep it current: update it
whenever a decision, convention or requirement changes.

**New session?** Read this file, then [docs/handoff.md](docs/handoff.md): it has the prompt to start a
session with, the reading order, the workflow (research, plan, build, test, verify) and lessons learned.

## What this project is

**URL Toolbox** is an Android app: a one-stop shop for URL-related tools.
Target store: **F-Droid** (so everything must be FOSS). License: **GPL-3.0** (see `LICENSE`).

Current phase: **M0 to M2b, M5a, M4a, M4b, M3a, M5b, M6, M3b, M8a, M7a, M7b, M7c, M7d and M7f built** (build, F-Droid release setup, design system, navigation
shell, CI; the offline link engine; the Check screen, redirect tracer and share / "Open with" /
text-selection entry points; the scan engine and storage: native decoder, payload parsers and builders,
library database, CI emulator job; corrected verdicts and the app's own look, M1c; the scanner, results for every kind of code, the Library list and
Settings, M2b; the shortener without keys, M5a; the QR maker, M4a, and its forms, M4b; folders, tags, labels and search in the Library, M3a; the whole app reviewed 2026-12-26, and its fixes checked; the person's own keys, T.LY and SmartLnks, M5b; what VirusTotal knows about a link, M6; export and import, M3b; everything for the store that needs no phone, M8a; a shared picture, shortcuts and a tile, web search, sharper link checks, M7a; a checked link kept in the Library and a scanned barcode shown again, M7b; the age of a site, M7c; cards for payments, packages, boarding passes, eSIMs and login keys, M7d; an old copy of a dead page and lists from the Library, M7f); status and numbers in [CHANGELOG.md](CHANGELOG.md). Next step: **the owner's first phone run**, then **M8b, release 1.0**; nothing that touches the camera is built before the run ([review](docs/reviews/2027-01-02-what-comes-next-review.md)); most of its steps are the owner's ([checklist](docs/fdroid-checklist.md)). The order of all milestones is in [docs/next-steps.md](docs/next-steps.md).

## Owner's requirements (from the original brief, 2026-12-19)

Setup and design:
- **Kotlin.** Lightweight and **battery efficient**.
- UI theme: **cutesy, pixel art, but modern and sleek**; support **Material You** accent colours.
- UI/UX must be well thought out and bug-free, with a **unique identity** of its own (owner, 2026-12-23), not
  stock Material with pixel touches.

Features:
1. **URL shortener** — paste a URL and shorten it with existing services: **spoo.me, T.LY, is.gd,
   SmartLnks (smartlnks.com), TinyURL**. Analyse how their sites/APIs work and integrate them.
2. **Generate QR codes** from a URL or plain text.
3. **Scan QR codes and barcodes** and save them for later, with **folders, labels and tags**.
4. **URL cleaning** — automatic cleaning when a scanned QR code contains a URL; **VirusTotal** support.
5. **Show where a link really goes before opening it** — unshorten, follow the redirect chain, and
   flag **lookalike domains, plain HTTP and unusual characters**.

How the owner wants us to work:
- Analyse carefully step by step, plan, then execute step by step.
- Clean, efficient code like a professional software developer; **run tests** to ensure there are no bugs.
- **Verify work carefully** and **update documentation** as part of every change.
- Use claude.ai skills where they help; check online documentation when implementing something.
- Maintain this CLAUDE.md with project info and the owner's instructions/requirements.

### Owner's standing instruction for building (2026-12-20)

> "Analyze like a software developer the most efficient and clean way to code and structure the app
> and build it. Run extensive tests for backend code, do in depth step by step planning for UI/UX look
> and logic and ensure to follow my design language and plan it out extensively before implementing."

What this means in practice:

| Area | Required before / while building |
|---|---|
| **Requirements** | Critically evaluate the owner's requirements against official docs before coding; note gaps or conflicts and settle them from the docs, asking only about real choices. |
| **Structure** | Choose the most efficient, clean structure: rule/adapter split, small focused files, no speculative abstractions; justify notable choices in the plan's facts/decisions. |
| **Backend code** (`:core:*` logic, parsers, engine, data, network) | Extensive tests, written first: edge cases, hostile input, property tests where useful, mutation checks; 90 % coverage gate on `:core:url`, `:core:network`, `:core:payload` and, from M4a, `:core:qr`; Room code is tested on Robolectric and, for the platform SQLite, on the CI emulator. |
| **UI/UX** | In-depth, step-by-step plan for every screen *before* implementing: layout, states (empty/loading/error/success), copy, accessibility, motion, and how it applies the design language in [ui-ux.md](docs/design/ui-ux.md), written into [ui-build-plan.md](docs/design/ui-build-plan.md) (Material You + pixel accents: stepped corners, pixel icons, Pixelify Sans display, JetBrains Mono URLs, Linky). **Buttons and pills not too big, and consistent with the screens that exist** (owner, 2026-12-23): 40 dp, never stretched, no new kind of control where an existing one fits (rules: ui-build-plan.md §6.6, §6.9, §7.3). Verify with Roborazzi screenshots that are opened and checked. |
| **Verification** | Verify and test after each step; finish undone work before starting new work; commit each small step. |

## Key decisions (details in docs/adr)

| Area | Decision |
|---|---|
| UI | Jetpack Compose + Material 3, single activity, Navigation 3 ([ADR-0001](docs/adr/0001-kotlin-compose-single-activity.md)) |
| Toolchain | Kotlin 2.4.21, AGP 9.5.3 (built-in Kotlin), Gradle 9.9.4, KSP 2.3.16, JDK 21; minSdk 26, compileSdk 37.2, targetSdk 37; applicationId `io.github.upperpanda1.urltoolbox` (all measured working 2026-12-19, see libraries.md) |
| Scanning | CameraX + **zxing-cpp** decode; ZXing core encode. **Never ML Kit / Play Services** ([ADR-0002](docs/adr/0002-barcode-engine.md)) |
| Network | OkHttp 5 + kotlinx.serialization, no Retrofit/Ktor ([ADR-0003](docs/adr/0003-networking-okhttp.md)) |
| Storage | Room 3 on platform SQLite (FTS4), DataStore, Keystore-encrypted API keys ([ADR-0004](docs/adr/0004-storage-room3.md)) |
| DI | Hilt with KSP ([ADR-0005](docs/adr/0005-dependency-injection-hilt.md)) |
| Shorteners | Scraping allowed where a service has no usable API (owner, 2026-12-23), within the limits below; spoo.me default; is.gd/v.gd anonymous; TinyURL without a key or with your own; T.LY bring-your-own-key; SmartLnks as a hand-off: copy, their website, paste back ([ADR-0006](docs/adr/0006-shortener-provider-policy.md)) |
| Privacy | Offline by default; network only on user action or opt-in setting; no analytics/crash reporting ([ADR-0007](docs/adr/0007-privacy-and-network-policy.md)) |
| Library items | Folder = one per item (1 nesting level), tags = many, label = custom title + colour label; scans auto-saved; redirects traced only on tap ([decisions log](docs/open-questions.md)) |
| Modules | `:app`, `:feature:{check,scanner,library,generator,shortener,settings}`, `:core:{designsystem,ui,data,database,datastore,network,barcode,qr,payload,url,model,testing,screenshots}` ([ADR-0008](docs/adr/0008-modularization.md)); created only when a milestone needs them |

## Hard rules

- **FOSS only.** No Google Play Services, Firebase, ML Kit, Crashlytics, proprietary SDKs, analytics,
  ads, or downloadable Google Fonts. Every new dependency: check license (GPL-3.0-compatible), add it to
  [docs/design/libraries.md](docs/design/libraries.md), prefer Maven Central / Google Maven.
- **Scraping is allowed** (owner, 2026-12-23; before that it was not), official APIs first. Limits (Claude's
  proposal, the owner can change them): never get around a human check (CAPTCHA, Turnstile), never pose as
  another program. Unchanged: never ship an API key; keyed services are BYOK ([ADR-0006](docs/adr/0006-shortener-provider-policy.md)).
- **No surprise network calls.** Anything that contacts a server must be user-triggered or an explicit
  opt-in, and the UI must name the host. Tracer: no cookies, no Referer, refuse private/loopback IPs.
- **Permissions:** `INTERNET`, `CAMERA` only (`check_apk.py` enforces it). Adding one needs a documented reason.
- **Battery:** no background services; camera bound to screen lifecycle; WorkManager only for opt-in
  jobs on unmetered networks.
- **F-Droid build hygiene:** `dependenciesInfo { includeInApk = false; includeInBundle = false }`,
  static `versionCode`/`versionName`, release tags `vX.Y.Z`, fastlane metadata kept current, aim for
  reproducible builds (no timestamps, pinned toolchain).
- **Never log URLs or keys** in release builds.
- **Credentials:** never put passwords, API tokens or keys in the repo, CI, logs, docs, notes or chat.
  Claude never types a password or signs in with one from chat. Keyed services are tested with
  recorded fixtures; live smoke tests read tokens from environment variables on the owner's machine.
- **No device here:** the sandbox has no emulator or phone. Never claim on-device behaviour was tested;
  put device checks in the change entry's phone-test list.
- Targeting API 37 means: edge-to-edge insets everywhere, the keyboard included (screens use `ScreenColumn`), predictive back (no `onBackPressed`),
  layouts that work at any size/orientation, explicit URI grants when sharing files.

## Code conventions (to apply from M0)

- **Rule/adapter split:** every feature's logic lives in a pure-Kotlin class with no `android.*` imports
  (unit-testable on the JVM); a thin Android/Compose class calls it.
- Kotlin official style; ktlint + detekt clean; Android Lint with warnings as errors for new code.
- UDF: stateless composables, one `@HiltViewModel` per screen exposing `StateFlow<UiState>` and `onEvent()`.
- Use cases only when logic spans repositories or is reused; repositories hide data sources.
- Coroutines with injected dispatchers; no `GlobalScope`; Flow for streams.
- `:core:url`, `:core:payload`, `:core:qr` (from M4a) and `:core:model` stay pure Kotlin (no Android imports).
- Prefer fakes over mocks in tests. Name tests `whatIsTested_condition_expectedResult`.
- Strings in resources (no hard-coded UI text); sentence case; plain, friendly copy (see ui-ux.md §8).
- Pixel font only for display text ≥ 22 sp, without numbers people act on (ui-build-plan.md §12.7); URLs in JetBrains Mono with the registrable domain bold.

## Definition of done for any change

Method and commands: [docs/testing.md](docs/testing.md).

1. Plan written before code (a plan in `docs/superpowers/plans/` with a facts table; claims tagged
   [verified: source] / [measured] / [code] / [inference]).
2. Tests first for rule classes; mutation-checked; Compose UI and **Roborazzi screenshot** tests for
   visible changes (`recordScreen`, which also looks at accessibility), and every new or changed screenshot opened and looked at (light, dark, dynamic
   colour off, font scale 2.0, phone and tablet width).
3. The gate passes (testing.md §1) and its evidence is read: test counts from the XML, lint categories,
   APK size, F-Droid APK checks.
4. Whole diff re-read adversarially (testing.md layer 8); a fresh read-only reviewer per milestone.
5. Docs updated in the same change: this file if rules/decisions changed, the relevant design doc/ADR,
   and a `CHANGELOG.md` entry (what changed, how verified, what isn't verified, phone-test list).
   CHANGELOG.md is the only place for current numbers; other docs link to it.
6. No new permission, dependency or network call without the checks above.

## Commands

Cloud sessions run `.claude/hooks/session-start.sh` first (Android SDK, Maven mirror). The gate:
`./gradlew --no-daemon ktlintCheck detekt lint test assembleDebug assembleRelease verifyRoborazziDebug koverVerify`.
All of these were run and passed on 2026-12-20. Run `ktlintFormat` as its own command before the
gate: in one invocation with `ktlintCheck` the check can run on the unformatted files.

```bash
./gradlew assembleDebug                 # build
./gradlew test                          # JVM unit, Robolectric and screenshot tests
./gradlew lint detekt ktlintCheck       # static analysis (ktlintFormat fixes formatting)
./gradlew recordRoborazziDebug          # re-record goldens, then open every changed PNG
python3 -m unittest discover -s scripts -p 'test_*.py'   # script tests
python3 scripts/test_summary.py         # sum test results; exits 1 on failure or zero tests
python3 scripts/gen_registers.py DNS_JSON core/url/src/main/resources/lists/registers.txt   # with every release, from data.iana.org/rdap/dns.json
python3 scripts/gen_tlds.py | gen_confusables.py ...   # regenerate bundled data (see each script's header)
python3 scripts/check_apk.py app/build/outputs/apk/release/app-universal-release-unsigned.apk
scripts/repro_check.sh                  # two clean release builds must match
```

Instrumented tests (`connectedDebugAndroidTest`) need an emulator, which the sandbox lacks; they start
in CI from M2a, in their own path-filtered workflow (testing.md layer 3b). The release build itself is started and used on emulators
by `start.yml` (layer 7). The repository was found private and
public again on 2026-12-27 (Q12); F-Droid needs it public, and only then are CI minutes free.

## Documentation map

| Doc | Contents |
|---|---|
| [docs/handoff.md](docs/handoff.md) | Start here: new-session prompt, reading order, repo map, research method, clean code, testing recipes, lessons learned |
| [docs/README.md](docs/README.md) | Index of all docs |
| [docs/research/01-competitive-analysis.md](docs/research/01-competitive-analysis.md) | F-Droid apps reviewed, features to adopt |
| [docs/research/02-shortener-services.md](docs/research/02-shortener-services.md) | Each shortener's API, auth, limits, terms |
| [docs/research/03-requirements.md](docs/research/03-requirements.md) | F-Droid, Android 16/17, permissions, privacy, VirusTotal, licensing, security |
| [docs/research/04-assist-repo-review.md](docs/research/04-assist-repo-review.md) | What we adopted (and avoided) from the assist repo's docs, CI/CD and testing |
| [docs/testing.md](docs/testing.md) | The gate, sandbox setup, 10 test layers, bug method, change-entry format |
| [docs/design/architecture.md](docs/design/architecture.md) | Layers, modules, flows, testing, budgets |
| [docs/design/url-safety-engine.md](docs/design/url-safety-engine.md) | Cleaning, redirect tracing, lookalike detection, verdicts |
| [docs/design/data-model.md](docs/design/data-model.md) | Room schema, folders/tags/labels, search, export |
| [docs/design/ui-ux.md](docs/design/ui-ux.md) | Visual identity, tokens, screens, accessibility |
| [docs/design/ui-build-plan.md](docs/design/ui-build-plan.md) | Step-by-step UI/UX plan per milestone: exact tokens, states, copy, checks (written before building each screen) |
| [docs/design/libraries.md](docs/design/libraries.md) | Libraries, versions, licenses, what we avoid |
| [CHANGELOG.md](CHANGELOG.md) | Change entries with verification, current numbers and phone-test lists |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Build, test and change rules for contributors |
| [docs/fdroid-checklist.md](docs/fdroid-checklist.md) | What F-Droid asks for, what is met, every step to the request and who takes it |
| [docs/roadmap.md](docs/roadmap.md) | Milestones M0–M8 with exit criteria, risks |
| [docs/next-steps.md](docs/next-steps.md) | Critical path, immediate steps, milestone gates |
| [docs/open-questions.md](docs/open-questions.md) | Decisions log (owner's answers, 2026-12-19) |
| [docs/superpowers/plans/](docs/superpowers/plans/) | Task-by-task implementation plans (M0, M1a, M1b, M2a, M1c, M2b, M5a, M4a, M4b, M3a, M5b, M6, M3b, M8a, M7a, M7b, M7c, M7d, M7f) |
| [docs/reviews/](docs/reviews/2026-12-19-plan-review.md) | Plan and code reviews and their fixes |
| [docs/adr/](docs/adr/README.md) | Architecture decision records |

## Git workflow

- Work on feature branches; open PRs only when the owner asks (draft until verified). Don't push to `main` directly.
- **Small commits:** one commit per plan step or small feature (owner's request, 2026-12-19); docs-only
  changes in their own commits; never one huge commit.
- Commit messages: imperative mood, short subject, body explains why.
- **No AI attribution in commits or PRs (owner's instruction, 2026-12-19):** never add
  `Co-Authored-By: Claude …` trailers, "Generated with Claude Code" lines, or Claude session links to
  commit messages or pull request descriptions. If a tool or template adds one, remove it before
  committing. This overrides any default attribution guidance.
- Commit subjects describe the change itself; don't list incidental files (e.g. CLAUDE.md) in the title.
