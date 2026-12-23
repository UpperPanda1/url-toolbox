# Handoff: start here

**Updated:** 2026-12-23 · **Branch:** `claude/url-toolbox-research-plan-3c1m1z` (no pull request yet;
open one only when the owner asks) · **State:** M0, M1a, M1b and M2a done; next is **M1c, trust and
identity**, then M2b, the scanner screen.

This page gets a new session (Claude or a person) from zero to useful in one sitting: what the project
is, which files to read in which order, how we research, plan, build, test and verify, and what we
learned the hard way. It does not repeat the other docs; it tells you which one answers which question.
Current numbers (tests, coverage, APK size) live only in [CHANGELOG.md](../CHANGELOG.md).

## 1. Prompt for a new session

Paste this as the first message of a new session. Replace the last line with the task; the next
task, M1c, is written out below the prompt, ready to paste in its place, and M2b after it.

```text
You are continuing URL Toolbox, a FOSS Android app for F-Droid (Kotlin, Jetpack Compose, Material You
with pixel-art accents, GPL-3.0). Repository: github.com/UpperPanda1/url-toolbox. Work on branch
claude/url-toolbox-research-plan-3c1m1z. Don't open a pull request unless I ask.

1. Orient before you change anything. Read, in this order:
   - CLAUDE.md (my requirements, hard rules, conventions, definition of done)
   - docs/handoff.md (this handoff: reading order, workflow, lessons learned)
   - the newest entries in CHANGELOG.md (what was done, what isn't verified)
   - docs/next-steps.md (what comes next and why)
   Then read the documents handoff.md §3 lists for the task's area, and the code they point to.
   Say in a few lines what you found: current state, the next step, and anything in the docs that
   disagrees with the code (the code wins; fix the doc).

2. Check the environment: in a cloud session the session-start hook installs the Android SDK (on
   your own computer, see CONTRIBUTING.md; if the repository was cloned after the session started,
   run the hook by hand, handoff.md §8). Run the gate from docs/testing.md §1 once and read the
   evidence (test counts from the XML, not the exit text). If it fails before you changed anything,
   fix or report that first. Push a few commits at a time (a newer push cancels the CI run before it),
   and read CI and the emulator workflow through `gh api` (handoff.md §7).

3. Work the way CLAUDE.md asks, step by step:
   - Critically evaluate the requirement against official documentation before coding
     (handoff.md §5). Settle gaps from the docs; ask me only about real choices.
   - Plan before code: for a screen, its section in docs/design/ui-build-plan.md first; then a plan in
     docs/superpowers/plans/ with a facts table and evidence tags.
   - Build test-first, in small commits, one plan step each. Clean code per handoff.md §6.
   - Verify after every step (handoff.md §7): gate, mutation checks, screenshots opened and looked at,
     and the emulator workflow for anything native, camera-related or database-related.
   - Finish undone work before starting new work. At the end of a milestone, get a fresh read-only
     review, check each finding, fix the valid ones.
   - Update the docs in the same change, including a CHANGELOG entry with what isn't verified and a
     numbered list of what I should test on my phone.
   - Use skills where they help; handoff.md §7 names the ones that worked here.

4. Hard limits: FOSS only; scraping is allowed, but never get around a human check (CAPTCHA) or pose as
   another program (ADR-0006); no surprise network calls; never put a
   password, token or key anywhere; no AI attribution lines in commits or PRs. There is no phone
   here: the sandbox has no emulator, and the CI emulator has no camera feed, so never claim that
   camera scanning, speed, battery or anything else on a real device was tested.

5. Report to me briefly in plain words: what you did, how you checked it, what isn't verified, and
   the next step. Ask only about real choices, with the options and what each costs.

Task: <the task>
```

**The next task (M1c), ready to paste as the last line:**

```text
Task: Build M1c, trust and identity (docs/roadmap.md M1c). Read docs/reviews/2026-12-23-app-and-plan-review.md
first: §1 has every wrong behaviour with the exact input that shows it, §2 the look.
1. Check the decisions log for my answers to Q15 (look: pixel art, modern and minimal), Q16 (order) and Q17 (SmartLnks); the defaults apply
   if I haven't answered.
2. Write the M1c plan in docs/superpowers/plans/ (facts table, evidence tags). Settle the points marked
   "confirm" in docs/design/ui-build-plan.md §4.12.
3. Engine, tracer and navigation first (roadmap M1c 1-4). For each of A1-A11, turn the review's input into a
   failing test, see it fail, then fix it. Add UNKNOWN to Verdict and follow the compiler and every
   comparison of verdicts (CheckPresentation.kt, ScanRepository.kt, SeverityTest.kt). Run the corpus after
   A3, A7 and A8.
4. Then the look and the Check screen (roadmap M1c 5-6): the pixel key at Material's size, Linky as a chain link,
   the neutral card, then the screen. Compare with docs/design/mockups/identity.png; the mock is a direction, the
   rules in ui-ux.md §3.6 decide. Re-record every screenshot and open each one, also with a blue
   wallpaper scheme in light and dark.
5. Fresh review at the end, a CHANGELOG entry with my phone-test list, and the docs that describe today's
   behaviour (url-safety-engine.md, ui-build-plan.md §4, architecture.md §4.2) brought up to date.
```

**After that (M2b):**

```text
Task: Start M2b, the scanner screen (docs/roadmap.md M2b). Plan the UI/UX in depth before any screen
code, and follow my design language in docs/design/ui-ux.md (Material You with pixel-art accents,
stepped corners, Linky, motion and copy voice) and the patterns the Check screen already uses.
1. Research first: CameraX (ImageAnalysis, lifecycle binding, camera-compose vs PreviewView, torch,
   zoom, focus), the camera permission flow (denied, permanently denied, no camera), Photo Picker,
   <uses-feature required="false">, and the intents the result sheets use (add Wi-Fi network,
   insert contact, insert calendar event, dial, maps). Check each against my requirements in
   CLAUDE.md and ui-ux.md §5.1-5.2; say where a requirement is unclear or costs more than it gives.
2. Write the scanner's section in docs/design/ui-build-plan.md §5 with the headings §4 uses (facts,
   job, layout, states, copy, design language, accessibility, motion, entry points, checks): the
   camera screen and every permission state, image import with several codes, a result sheet per
   payload type, the re-scan rule, "Scanned before · 3×", and the plain history list in the Library
   tab with delete and undo, and the first Settings screen (roadmap M2b). Use M1c's parts: pixel keys, Linky,
   the neutral card. Check the flow from opening the app to acting on a result, step by step.
3. Send me a short summary of the UI plan and any real choices; carry on with your defaults unless a
   choice changes what I'd see.
4. Then the M2b plan in docs/superpowers/plans/ (facts table, evidence tags) and the build, test-first,
   task by task. Carry over from M2a: call ScanRepository.applyRetention when the app opens, move
   @DefaultDispatcher out of :feature:check into a core module, and leave the decoder settings and
   the 150 ms decode budget for my phone. Screenshots of every state, opened and looked at; the
   emulator workflow green; a fresh review at the end; a CHANGELOG entry with my phone-test list.
```

## 2. The project in one page

**What:** a one-stop Android app for links and codes. The owner's five features (CLAUDE.md has the
original words): (1) shorten links with spoo.me, T.LY, is.gd, SmartLnks and TinyURL; (2) make QR
codes; (3) scan QR codes and barcodes and keep them in folders, with labels and tags; (4) clean
tracking parameters automatically, with VirusTotal checks; (5) show where a link really goes before
opening it: unshorten, follow redirects, flag lookalike domains, plain HTTP and unusual characters.

**Constraints that shape everything:** F-Droid (FOSS only, reproducible build, no Google services),
light on battery (no background work), offline by default (network only when the user acts, and the
UI names the host), Material You plus a cutesy pixel-art look that stays sleek.

**Decisions already made** (don't reopen without the owner): the ADRs in [docs/adr/](adr/README.md)
and the owner's answers in the [decisions log](open-questions.md). The big ones: Compose + Navigation 3,
CameraX + zxing-cpp (never ML Kit), OkHttp 5 without Retrofit, Room 3, Hilt, official shortener APIs first and
scraping within limits (allowed since 2026-12-23, ADR-0006; T.LY stays bring-your-own-key).

**Where things stand** (details and numbers in CHANGELOG.md):

| Milestone | State | What exists |
|---|---|---|
| M0 Foundation | Done | Gradle build with convention plugins, F-Droid release setup, design system (theme, fonts, stepped shape, pixel icons), four-tab navigation shell with placeholders, CI with reproducibility check, release workflow |
| M1a Link engine | Done | `:core:url`: link extraction, parsing, ClearURLs cleaning and unwrapping, host, character, shortener and brand-lookalike checks, verdicts; corpus and property tests; reviewed and fixed 2026-12-20 |
| M1b Check screen + tracer | Done | `:feature:check` (Check screen, view model, finding copy), `:core:url/trace` (tracer, refresh parser, trace verdict), `:core:network` (OkHttp fetcher, guarded DNS, proxy), `:core:ui`, `:core:datastore`; share, "Open with" and text-selection entry; browser hand-off; reviewed and fixed 2026-12-20; every plan item checked against the code 2026-12-21 ([completion check](reviews/2026-12-21-m1b-completion-check.md)) |
| M2a Scan engine + storage | Done | `:core:payload` (read and write typed code contents), `:core:barcode` (zxing-cpp decoder), `:core:database` (Room 3 schema v1, FTS4 search), `:core:data` (scan repository, `ProcessScannedCode`), scan settings, backup rules, CI emulator workflow; built 2026-12-22 ([plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md)) |
| M1c Trust and identity | **Next** | Fixes for the wrong verdicts, missed links and lost tab state the [2026-12-23 review](reviews/2026-12-23-app-and-plan-review.md) found, and the app's own look (ui-ux.md §3.6) |
| M2b Scanner screen | After M1c | The scanner's section in ui-build-plan.md §5 first, then the plan. Carry over: call `applyRetention` when the app opens; move `@DefaultDispatcher` to a core module; pick the decoder settings on the owner's phone |
| M5a, M4, M3, M5b, M6–M8 | Planned, in this order | [roadmap.md](roadmap.md); each milestone's plan is written when it starts |

**Why M2 is split** ([plan review, 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md)): scans are saved
automatically (decisions log Q8), so the database comes with the scanner, not in M3; the scan sheet
needs the Check screen's reason wording, which must move to `:core:ui` first; and the native decoder
is the riskiest new piece, so a spike settles reproducibility and 16 KB pages before camera code.
Owner decided 2026-12-22: the library never goes into Android's cloud backup (Q13). The repository is
public (Q12). Open, each with a default that work follows meanwhile: Q14 F-Droid APK shape, Q16
the order, Q17 SmartLnks ([decisions log](open-questions.md)).

**Why M1c comes before the scanner:** the scanner reuses the verdict card, buttons and verdicts, and starts
storing verdicts on the phone, so what is wrong there is cheapest to fix now.

Known gaps carried forward: brand names under four letters (dhl, ups) aren't checked; punycode labels
that fail IDNA2003's round-trip only get a punycode caution; the tracer doesn't use is.gd's
`forward.php` shortcut or read script redirects (url-safety-engine.md §4 *As built*); an offline check
misses most phishing on fresh https domains (measured in url-safety-engine.md §7), which VirusTotal
(M6) is for. Settled in M1b: `UrlText` keeps the registrable domain on one line; verdict hues stay
fixed, not harmonised (ui-build-plan.md §4.1).

## 3. What to read, in order

**Always (about 30 minutes):**
1. [CLAUDE.md](../CLAUDE.md): requirements, hard rules, conventions, definition of done, commands.
2. This page.
3. The newest two or three entries of [CHANGELOG.md](../CHANGELOG.md).
4. [next-steps.md](next-steps.md): critical path and the immediate step.
5. [testing.md](testing.md): the gate, the ten test layers, evidence tags, change-entry format.

**For the area you'll touch:**

| Working on | Read | Then the code |
|---|---|---|
| Any screen | [ui-ux.md](design/ui-ux.md) (design language), [ui-build-plan.md](design/ui-build-plan.md) (how a screen is planned; §4, the Check screen, is the fullest worked example, with its *As built* notes) | `core/designsystem/` (theme, `SteppedCornerShape`, `PixelIcons`, `art/Linky.kt`), `core/ui/` (`UrlText`, `VerdictCard`, reused by the scanner), `feature/check/` (a whole screen: state, view model, presentation, Compose, screenshots), `app/…/ui/UrlToolboxShell.kt` |
| Link checking, cleaning, tracer | [url-safety-engine.md](design/url-safety-engine.md), especially §3.1 and §4 *As built*; [03-requirements.md §6](research/03-requirements.md) | `core/url/…/UrlInspector.kt` (entry point), `clean/`, `analyze/`, `lookalike/`, `VerdictScorer.kt`, `trace/` (tracer, refresh parser, trace verdict), `net/AddressPolicy.kt`; `core/network/` (OkHttp transport) |
| Entry points, browser hand-off | [architecture.md §4.2](design/architecture.md) | `app/…/entry/` (pure `EntryRules.kt`, `BrowserLauncher.kt`, `CleanTextActivity.kt`), `AndroidManifest.xml` |
| Module layout, flows, DI | [architecture.md](design/architecture.md), [ADR-0008](adr/0008-modularization.md) | `settings.gradle.kts`, `build-logic/convention/` |
| Libraries, versions, licences | [libraries.md](design/libraries.md) | `gradle/libs.versions.toml` |
| Scanner, payloads, library, folders/tags | [roadmap.md](roadmap.md) M2b, [ui-ux.md](design/ui-ux.md) §5.1–5.2 (scan screen, result sheet) and §5.6 (library), [M2a plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md) (what the scanner gets, the table "What M2a hands to the M2b screens", deviations), [architecture.md](design/architecture.md) §4 (scan flow), [data-model.md](design/data-model.md), [plan review 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md) (why M2 is split), [ADR-0002](adr/0002-barcode-engine.md), [ADR-0004](adr/0004-storage-room3.md) | `core/payload/…/PayloadParser.kt` and `PayloadWriter.kt`, `core/barcode/…/BarcodeDecoder.kt`, `core/database/…/LibraryDaos.kt`, `core/data/…/ProcessScannedCode.kt`, `core/ui/…/FindingCopy.kt`, `app/…/di/LibraryModule.kt`, `app/…/navigation/NavKeys.kt` (where "Trace redirects" hands a scanned link to Check) |
| Shorteners | [02-shortener-services.md](research/02-shortener-services.md), [ADR-0006](adr/0006-shortener-provider-policy.md) | (not built yet) |
| VirusTotal, privacy, permissions | [03-requirements.md](research/03-requirements.md) §2–4, [ADR-0007](adr/0007-privacy-and-network-policy.md) | (not built yet) |
| CI, release, F-Droid | [03-requirements.md §1](research/03-requirements.md), testing.md layer 7 | `.github/workflows/`, `scripts/check_apk.py`, `scripts/repro_check.sh`, `fastlane/` |
| What other apps do | [01-competitive-analysis.md](research/01-competitive-analysis.md) | — |

**Worked examples of the expected depth:** the [M0 plan](superpowers/plans/2026-12-19-m0-foundation.md)
and [M1a plan](superpowers/plans/2026-12-19-m1a-url-engine-core.md) (task-by-task, facts table,
measured corrections), the [M1b plan](superpowers/plans/2026-12-20-m1b-check-screen-tracer.md) (a
screen plus networking), the [M0+M1a](reviews/2026-12-20-m0-m1a-code-review.md) and
[M1b](reviews/2026-12-20-m1b-code-review.md) code reviews (how findings are checked before acting), and
the [M1b completion check](reviews/2026-12-21-m1b-completion-check.md) (how a finished milestone is held
against its plan), and the [M2a plan](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md) (backend
modules, mutation checks per task, an *As built* section with the measured surprises).

## 4. Repository map

```
app/                      Activity, navigation shell (Nav3 back stack, NavigationSuiteScaffold), manifest,
                          entry/ (share, Open with, text selection, browser hand-off), di/ (Hilt wiring)
build-logic/convention/   Convention plugins: Android app/library, Compose, Hilt, JVM library
core/designsystem/        Theme (dynamic + generated fallback colours), type, spacing, verdict colours,
                          SteppedCornerShape, pixel icons, fonts and their licences
core/ui/                  Shared Compose pieces: UrlText (domain kept on one line, hidden characters shown),
                          VerdictCard
core/datastore/           Settings (DataStore Preferences): tracer note, save scans, keep history
core/payload/             Pure Kotlin: scanned text into typed payloads (Wi-Fi, contact, event…) and back
core/barcode/             zxing-cpp decoder behind BarcodeDecoder; androidTest decodes sample pictures
core/database/            Room 3 schema v1 (items, folders, tags, FTS4 search), DAOs, exported schemas/
core/data/                Scan repository and ProcessScannedCode (parse, check offline, save)
core/network/             OkHttp transport for the tracer: guarded DNS, proxy handling, hop fetcher
core/model/               Pure Kotlin data: findings, verdicts, UrlInspection, barcode formats, library models
core/url/                 Pure Kotlin link engine (entry: UrlEngineFactory.create().inspectOffline(text))
  clean/                  ClearURLs rule parsing and the cleaner (keeps untouched parts byte-for-byte)
  analyze/                Scheme, host/IP, character and shortener checks
  lookalike/              Unicode confusables, edit distance, brand index and analyser
  trace/, net/            Redirect tracer (pure, over a HopFetcher), refresh parser, trace verdict; address policy
  src/main/resources/     Bundled data with SOURCE/LICENSE files: rules/, unicode/, lists/
core/testing/             Shared fixtures: corpus/phishing_like.tsv (made up), phishing_public.tsv (20 real,
                          never opened) and benign.tsv
feature/check/            The Check screen: UI state, view model, presentation rules, finding copy
config/detekt/            detekt rules (tuned, see §8)
scripts/                  check_apk.py, test_summary.py, repro_check.sh, gen_tlds.py, gen_confusables.py,
                          gen_barcode_samples.py (each Python script has a test_*.py); test_backup_rules.py
tools/design/             One-off generators: fallback colour scheme, font subsetting
fastlane/                 F-Droid store metadata
.claude/hooks/            session-start.sh: Android SDK, Maven mirror, warm-up (cloud sessions only)
.github/workflows/        ci.yml (gate, APK checks, reproducibility), emulator.yml (instrumented tests on
                          emulators, path-filtered), release.yml (sign outside Gradle)
docs/                     Research, design, ADRs, plans, reviews, this handoff
```

Modules are created when a milestone first needs them ([ADR-0008](adr/0008-modularization.md)): M2a
added `:core:payload` (pure JVM), `:core:barcode`, `:core:database` and `:core:data`; M2b adds
`:feature:scanner` and `:feature:library` (a plain list of saved scans until M3).

## 5. Researching a feature in online documentation

The owner asked for requirements to be evaluated critically against official docs before coding. The
method that worked for M0 and M1a:

1. **Restate the requirement** in one sentence and list what has to be true for it to work (platform
   API, library behaviour, service contract, policy).
2. **Go to primary sources, in this order:** the official reference or spec (developer.android.com,
   the library's own docs or source, the service's API reference or OpenAPI file, RFCs and WHATWG
   specs, F-Droid's docs); then the source code (AndroidX, OkHttp, AOSP) when docs are thin; release
   notes and changelogs for version questions. Blog posts and answers on forums are leads, not facts.
3. **Check versions:** read the docs for the version in `libs.versions.toml`, not the latest.
4. **Measure when you can:** a throwaway test or build in the sandbox beats any page. Several plan
   facts were wrong until measured (see the *measured corrections* in both plans).
5. **Write each fact into the plan's facts table with a tag:** **[verified: source]**, **[measured]**,
   **[code]** or **[inference]** (testing.md §5). Code and measurements beat docs; when they disagree,
   fix the doc in the same commit.
6. **Note gaps and conflicts** with the owner's words (for example: SmartLnks has no API, so it became
   a hand-off; T.LY's terms forbid using its private site API). Decide from the docs where you can; ask
   the owner only about a real choice, with the options and what each costs.

**Starting points per upcoming feature** (re-check each at implementation time):

| Feature | Primary sources |
|---|---|
| M2b scanner screen | CameraX docs (`ImageAnalysis` with `KEEP_ONLY_LATEST`, lifecycle binding, `camera-compose` 1.7.0 vs `PreviewView`, torch, zoom, tap to focus), runtime permissions (rationale, permanently denied, opening app settings), Photo Picker, `<uses-feature>` (CAMERA implies camera features), the intents behind the sheets' buttons: `Settings.ACTION_WIFI_ADD_NETWORKS` (Android 11+), `ContactsContract.Intents.Insert`, `CalendarContract` insert, `ACTION_DIAL`, `geo:` for maps; haptics; zxing-cpp's `BarcodeReader` options (its sources jar on Maven Central) |
| M2a (done) | Kept for reference: zxing-cpp's wrapper and AAR, F-Droid's Reproducible Builds page, Android's 16 KB page-size guide, Room 3 docs and sources (`room3-runtime` sources jar on Google Maven), Auto Backup, `reactivecircus/android-emulator-runner` source |
| M3 library | Room 3 release notes and docs (FTS4 with the platform driver), DataStore, Storage Access Framework |
| M4 QR maker | ZXing core (`QRCodeWriter`, error-correction levels), FileProvider and URI grants |
| M5 shorteners | Each provider's API page listed in [02-shortener-services.md](research/02-shortener-services.md) (spoo.me docs, is.gd API reference, TinyURL OpenAPI, T.LY docs) and their terms |
| M6 VirusTotal | docs.virustotal.com: URL object, URL info, public vs premium API limits |
| M8 F-Droid | f-droid.org docs: Inclusion Policy, Anti-Features, Submitting quick start, reproducible builds |

**Sandbox limits on research** (measured): unicode.org, IANA and most shortener hosts (is.gd, t.ly,
tinyurl.com, spoo.me; WebFetch does reach is.gd, spoo.me, smartlnks.com and TinyURL's blog, 2026-12-23), openphish.com, phish.co.za and wikidata.org are blocked from the sandbox, and
WebFetch can't read github.com's file pages (robots); GitHub raw files usually work
(`raw.githubusercontent.com`), which is where the Unicode data, PSL and ClearURLs rules came from. For
version checks, Google Maven (`dl.google.com/android/maven2/…/maven-metadata.xml`) and Google's Maven
Central mirror (`maven-central.storage-download.googleapis.com`) answer, and so does Google's
system-image list (`dl.google.com/android/repository/sys-img/…`).
`gh api` only reaches this repository; read other repositories' files through raw.githubusercontent.com,
or `git clone --depth 50` a public repository into `/tmp` (worked for the emulator runner action).
Library sources come as `-sources.jar` from Google Maven or Maven Central. GitHub Actions artifacts
can't be downloaded (their storage host is blocked), so the emulator workflow prints failures into
the job log instead.
Check a data source's terms before committing any of its data: OpenPhish's terms forbid passing its
feed on, so the public phishing samples came from the MIT-licensed Phishing.Database instead.

## 6. Writing clean code here

The conventions are in CLAUDE.md; this is how they look in practice.

- **Rule/adapter split.** Logic lives in a pure Kotlin class with no `android.*` import, tested on the
  JVM; a thin Android or Compose class calls it. Example: `core/url` is all rules; `feature/check/CheckPresentation.kt` turns an
  inspection and a trace into what the screen shows (pure, unit-tested), and `CheckScreen.kt` only
  draws it.
- **One job per file, small functions.** The analysers share one interface
  (`analyze/Analyzer.kt`: `fun analyze(url: ParsedHttpUrl): List<Finding>`); each analyser is one
  file. New checks are new analysers, not branches in old ones.
- **No speculative abstractions.** Add an interface when there are two implementations or a test needs
  a fake at a boundary (network, storage, clock), not before. Use cases only when logic spans
  repositories.
- **Untrusted input never crashes the app.** Text from QR codes, other apps and the network is hostile:
  cap lengths (`Limits.kt`), parse leniently, never throw out of a public engine call
  (`UrlInspector.inspectOffline` returns CHECK_INCOMPLETE instead), never do DNS by accident
  (`InetAddress.getByName` only on literals).
- **Data and code apart.** Bundled lists live in `src/main/resources` with a SOURCE file, a licence and
  a generator script; code never hard-codes a list that has an upstream.
- **UI:** stateless composables, one ViewModel per screen exposing `StateFlow<UiState>` and `onEvent()`;
  strings in resources, sentence case; design tokens from `:core:designsystem` (no literal colours or
  dp values in screens); pixel font only for display text of 22 sp or more; URLs in JetBrains Mono.
- **Style gates:** ktlint (`ktlint_official`), detekt (config in `config/detekt/detekt.yml`), Android
  Lint with warnings as errors. Fix the code rather than suppressing; when a suppression is right,
  write why next to it (see `UrlInspector.kt`).
- **Names:** tests `whatIsTested_condition_expectedResult`; commits in the imperative, body says why.

## 7. Testing and verification in depth

[testing.md](testing.md) is the method; these are the recipes that made it work.

- **Test first, and see it fail for the right reason.** Add just enough of the new API (an enum value,
  a field) for the test to compile, run it, read the failure message, then implement.
- **Read evidence, not exit codes.** `python3 scripts/test_summary.py` sums the XML; check the module
  you changed actually ran (`> Task :core:url:test`, not `UP-TO-DATE`).
- **Mutation checks by hand:** for each new rule, remove or flip it with `sed`, run that test class,
  confirm a named test fails, restore. A loop that copies the file back after each run keeps this safe:

  ```bash
  F=core/url/src/main/kotlin/io/github/upperpanda1/urltoolbox/core/url/analyze/HostIp.kt
  cp "$F" /tmp/orig
  run() { ./gradlew -q :core:url:test --tests '*HostAnalyzerTest*' >/dev/null 2>&1 \
          && echo "SURVIVED: $1" || echo "killed: $1"; cp /tmp/orig "$F"; }
  sed -i '/"224.0.0.0\/4",/d' "$F"; run multicast
  ```
  A survivor means a missing test (add it) or an equivalent mutant (say so in the CHANGELOG).
- **Property tests** with Kotest (`checkAll`, `Arb`), wrapped in `runBlocking` inside a `Unit` test
  function: idempotence of cleaning and "never throws" on hostile text are the examples in
  `UrlInspectorTest`.
- **Corpus tests** for anything heuristic: `core/testing/src/main/resources/fixtures/corpus/*.tsv` holds deceptive and honest
  links with expected findings. A rule change must keep 0 honest links at DANGER; every new false
  CAUTION needs a written reason.
- **View models:** Turbine plus a `StandardTestDispatcher` and fakes (`CheckViewModelTest`); test the
  race conditions too (a tap during the debounce, a double tap).
- **Screenshots (Roborazzi):** record with `./gradlew recordRoborazziDebug`, then open every new or
  changed PNG and look at it (light, dark, dynamic colour off, font scale 2.0, phone and tablet width).
  A passing diff against a wrong golden proves nothing.
- **Room:** DAO tests on Robolectric with an in-memory database on `AndroidSQLiteDriver`
  (`core/database/src/test/…/TestDatabase.kt`); Robolectric brings its own SQLite (3.50.6), so the
  schema and search also run on the platform SQLite in the emulator workflow
  (`core/database/src/androidTest`). Write a migration and its test for every schema change from now on
  (data-model.md §7).
- **Emulator workflow** (`.github/workflows/emulator.yml`): instrumented tests on API 37.2 for pushes
  that touch the scanner, model, database or build files; a commit message holding `[all images]` runs
  API 26 and the 16 KB image too. Find the run with
  `gh api "repos/UpperPanda1/url-toolbox/actions/runs?head_sha=$(git rev-parse HEAD)"`, then
  `…/runs/<id>/jobs` and `…/jobs/<id>/logs`; the log shows `tests that ran: N` and any failure. No
  camera feed there: CameraX binding and states can be tested, live scanning can't.
- **Network code:** logic behind a small interface tested with a fake (`HopFetcher` in
  `RedirectTracerTest`), transport tested with MockWebServer (`OkHttpHopFetcherTest`, which maps fake
  host names to the server and also acts as a proxy in `ResolvingProxySelectorTest`); never a live
  call in tests. Live smoke tests are opt-in scripts the owner runs with tokens in environment variables.
- **Before calling something done:** re-read the whole diff adversarially (testing.md layer 8), and at
  a milestone's end ask a fresh read-only reviewer (`feature-dev:code-reviewer`). Check every finding
  against the code before acting: in the 2026-12-20 review one of nine findings was partly wrong.
- **Say what isn't verified.** Every CHANGELOG entry lists it, plus a numbered phone-test list.

**Skills that helped** (CLAUDE.md asks for skills where they help): `superpowers:test-driven-development`
for every rule class, `superpowers:systematic-debugging` for any failure, `superpowers:verification-before-completion`
before claiming done, `superpowers:receiving-code-review` to check review findings before acting, the
`feature-dev:code-reviewer` agent for the fresh review (tell it not to call the chat tools; its last
message is its report), the `ui-consistency` skills (`finding-patterns`, `planning`, `implementing`, `verifying`) when a screen is
planned and built, and `design:design-critique` with `frontend-design:frontend-design` to judge a look and
find a direction before building it.

## 8. Lessons learned (each cost time once)

| Symptom | Cause and fix |
|---|---|
| `ktlintCheck` fails on files that `ktlintFormat` just fixed | Run `./gradlew ktlintFormat` as its own command before the gate |
| `check_apk.py`: "aapt2 not found" | Build-tools must be on `PATH`. The session hook adds it for new sessions; otherwise use the SDK in `local.properties` (`sdk.dir`), e.g. `PATH="$SDK/build-tools/36.0.0:$PATH"` |
| `stringResource` error inside `navigationSuiteItems` | That lambda isn't composable; resolve labels before it |
| `mutableListOf(ScanKey)` has the wrong type for the back stack | Write `mutableListOf<NavKey>(ScanKey)` |
| Robolectric back press does nothing | Call `compose.waitForIdle()` before `onBackPressedDispatcher.onBackPressed()` |
| Font-scale test finds two "Scan" nodes | Scope with `hasAnyAncestor(hasTestTag(...))` |
| Kotest property test: "should be void" | Call `checkAll` inside `runBlocking` from a `Unit` function |
| `yes \| sdkmanager` fails under `pipefail` in CI | Use `(yes \|\| true) \| sdkmanager` |
| `apksigcopier compare` fails after signing | Sign with apksigner from build-tools 34.0.0 and v1 signing off (pinned in release.yml); 36.0.0, or v1 on, failed the comparison (measured 2026-12-20) |
| `notes.txt` was treated as a link | The PSL's default rule accepts unknown endings; scheme-less text needs a real TLD (`lists/tlds.txt`) |
| A redirect target judged as the wrong host | Decode a redirect target only as far as the redirector does; see url-safety-engine.md §3.1 |
| Gradle runs slowly or thrashes | `org.gradle.jvmargs=-Xmx4g` is set; use `--no-daemon` in the sandbox and run one module's tests while iterating |
| OkHttp: "Unable to load PublicSuffixDatabase" in a Robolectric test | OkHttp on Android reads the suffix list from assets; call `initOkHttpForTests()` first and build the engine `by lazy` |
| Compose text all on one line in a Robolectric test | Add `@GraphicsMode(GraphicsMode.Mode.NATIVE)`; the legacy mode doesn't lay text out |
| A screenshot after a tap differs between runs | The ripple animates on the platform's clock. Click with `performSemanticsAction(SemanticsActions.OnClick)` so no pressed state is drawn |
| A scripted replacement silently matched nothing | `ktlintFormat` had rewrapped the line; re-read the file and assert the old text is present |
| A long command is moved to the background | Gradle runs take 20–60 s warm; a loop of runs can pass two minutes. Wait for it before reporting |
| No Android SDK although the session hook exists | The hook runs at session start only for a repository that is already there. If the repository was cloned during the session, run it by hand: `CLAUDE_CODE_REMOTE=true CLAUDE_PROJECT_DIR=$PWD bash .claude/hooks/session-start.sh` (about 4 minutes), then `export ANDROID_HOME=$HOME/android-sdk` |
| `sdkmanager` prints that it is deprecated and downloads an "Android CLI" | Harmless so far: the packages still install (measured 2026-12-22). If it ever stops working, the replacement is `android sdk` in the same `cmdline-tools` folder; update the hook and CI together |
| A CI run shows *cancelled* | A newer push cancelled it (`cancel-in-progress`). Push a few commits at a time and read the last run. The repository is public, so minutes are free |
| All tests pass and the app still says the wrong thing | The tests checked the design, and the design was wrong for a real situation. Try real inputs from start to end before calling a feature done (testing.md §3, *Test the joins*) |
| A stepped shape shows as a plain square | `SteppedCornerShape()` needs 16 dp a side; below that it falls back to a rectangle. Use `steps = 1` (8 dp) for small things |
| A suspected bug needs proof without touching the branch | `git worktree add --detach <scratch>/probe HEAD`, copy `local.properties`, write a test that prints, run that class, remove the worktree (2026-12-23) |
| A web page answers 403 to a fetch (t.ly) | The site refuses automated reading. Don't retry or work around it; say it wasn't read and when it was last read |
| A mutation check reports a mutant killed or surviving wrongly | Python reused a stale `__pycache__` (same size and same second). Delete `scripts/__pycache__` and run with `python3 -B` |
| FTS search for a word start finds nothing | In FTS4 the star goes inside the quotes: `"gru*"` is a prefix, `"gru"*` is not. Build queries with `FtsQuery.of` (measured 2026-12-22) |
| JUnit: "Method … should be void" on a test using `runBlocking` | The block's last expression is its value (kotest's `shouldBe` returns one); write `runBlocking<Unit> { … }` |
| The emulator stays "device offline" and the job times out | The runners had 2 vCPUs while the repository was private. `ram-size: 4096M` and `emulator-boot-timeout: 900` made API 37.2 boot (2026-12-22) |
| An emulator job shows success but its tests never ran | AGP's `connected…AndroidTest` passed when the test APKs failed to install ("Can't find service: package"). The workflow now waits for the package and settings services and counts the result files itself |
| The 16 KB emulator job fails with "System has crashed" | Its `surfaceflinger` aborts on a graphics assertion (`adb logcat -b crash`); not the app. The job is `continue-on-error` until a newer emulator or image fixes it; retry with a commit message holding `[16 KB image]` |
| The emulator job fails with "No space left on device" or "Not enough space to create userdata partition" | The runner's disk is nearly full. The workflow deletes unused toolchains (.NET, GHC, CodeQL, Boost) first |
| An emulator test failed but its report won't download | Artifact storage is blocked from the sandbox. The emulator workflow prints failed tests into the job log; read it with `gh api …/actions/jobs/<id>/logs` |
| `workflow_dispatch` can't be used on this branch | GitHub runs it only for workflows on the default branch. Until the branch is merged, a pushed commit whose message holds `[all images]` runs every emulator image |

detekt settings changed on purpose (`config/detekt/detekt.yml`): `MagicNumber` ignores property
declarations and enum entries' arguments, `ReturnCount` excludes guard clauses. Don't loosen other rules without a reason in the
file.

## 9. Working with the owner

- They read on a phone, often between other things: lead with the result, keep reports short, plain
  words, no jargon without explanation.
- They want small commits (one per plan step), docs updated in the same change, a CHANGELOG entry with
  a phone-test list, and no AI attribution lines in commits or pull requests.
- Ask only about real choices, with the options and what each costs; otherwise pick the sensible
  default, say which, and keep going.
- Never ask for, store or repeat a password, token or key. Keyed services are tested with recorded
  fixtures; live checks run on the owner's machine with tokens in environment variables.
- Don't open a pull request or push to `main` unless they ask.

## 10. Keeping this page true

Update this page when the state, the reading order, a lesson or a convention changes, in the same
commit as the change. Numbers stay in CHANGELOG.md. If this page and the code disagree, the code wins:
fix the page.
