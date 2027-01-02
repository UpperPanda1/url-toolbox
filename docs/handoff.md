# Handoff: start here

**Updated:** 2027-01-02 · **Branch:** `claude/url-toolbox-research-plan-3c1m1z` (no pull request yet;
open one only when the owner asks) · **State:** M0 to M2b, M5a, M4a, M4b, M3a, M5b, M6, M3b, M8a, M7a, M7b, M7c, M7d and M7f done, and the whole app reviewed on
2026-12-26 ([review](reviews/2026-12-26-app-review.md), [its fixes checked](reviews/2026-12-26-fixes-and-m5b-review.md)) and again on 2026-12-28 ([review](reviews/2026-12-28-app-and-roadmap-review.md)); all five features of the brief are built, and so is all a release needs
that Claude can do alone ([is it feature complete?](reviews/2026-12-29-feature-complete-review.md)). On 2027-01-02 the age of a site, cards for many more codes and two small extras were added ([why](reviews/2027-01-02-what-comes-next-review.md)). Next is the owner's **first phone run** (next-steps.md step 6b, ten steps to begin with), then **M8b, the release**. Until the run nothing that touches the camera is built, and nothing else unless the owner asks for it by name.

This page gets a new session (Claude or a person) from zero to useful in one sitting: what the project
is, which files to read in which order, how we research, plan, build, test and verify, and what we
learned the hard way. It does not repeat the other docs; it tells you which one answers which question.
Current numbers (tests, coverage, APK size) live only in [CHANGELOG.md](../CHANGELOG.md).

## 1. Prompt for a new session

Paste this as the first message of a new session, with its last line replaced by the task. The next task,
the phone run's findings and M8b, is written out below it, ready to paste there. Always copy the prompt from here: an older copy lacks the line about fetching and asks for the gate at the start.

```text
You are continuing URL Toolbox, a FOSS Android app for F-Droid (Kotlin, Jetpack Compose, Material You,
GPL-3.0). Its look is pixel art, presented modern and minimal.
Repository: github.com/UpperPanda1/url-toolbox. Work on branch
claude/url-toolbox-research-plan-3c1m1z. Don't open a pull request unless I ask.

1. Orient before you change anything. First `git fetch --unshallow origin` (or `git fetch origin`) and fast-forward: a
   container can start from an old copy of the branch. Then read, in this order:
   - CLAUDE.md (my requirements, hard rules, conventions, definition of done)
   - docs/handoff.md (this handoff: reading order, workflow, lessons learned)
   - the newest entries in CHANGELOG.md (what was done, what isn't verified)
   - docs/next-steps.md (what comes next and why)
   Then read the documents handoff.md §3 lists for the task's area, and the code they point to.
   Say in a few lines what you found: current state, the next step, and anything in the docs that
   disagrees with the code (the code wins; fix the doc).

2. Check the environment: in a cloud session the session-start hook installs the Android SDK (on
   your own computer, see CONTRIBUTING.md; if the repository was cloned after the session started,
   run the hook by hand, handoff.md §8). Don't run the gate at the start: read through `gh api` whether CI
   was green on the branch's last commit, and fix or report it first if it wasn't. The gate (docs/testing.md §1)
   runs after the implementation; read its evidence (test counts from the XML, not the exit text). Push a few commits at a time (a newer push cancels the CI run before it),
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

4. Hard limits: FOSS only; no surprise network calls; never put a password, token or key anywhere; no
   AI attribution lines in commits or PRs. Scraping is allowed, but never get around a human check
   (CAPTCHA) or pose as another program (ADR-0006). There is no phone here: the sandbox has no
   emulator, and the CI emulator's camera shows only a pattern, so never claim that camera scanning, speed,
   battery or anything else on a real device was tested.

5. Report to me briefly in plain words: what you did, how you checked it, what isn't verified, and
   the next step. Ask only about real choices, with the options and what each costs.

Task: <the task>
```

**The next task (phone notes, then M8b), ready to paste as the last line:**

```text
Task: Fix what my phone run found, then prepare the release (M8b in docs/roadmap.md, phases A, C and D of docs/fdroid-checklist.md).
1. My phone notes, by the numbers of the short list in docs/next-steps.md: <paste them here>. Find the cause of each, then fix it with a test that fails first. Say which numbers I left out.
2. If a fix changes a screen, record its pictures again and look at them; the store pictures are among them.
3. Compare the ClearURLs rules with the newest once more, and take them if they differ; renew the list of registers (scripts/gen_registers.py).
4. Verify the work, get a second, independent review, check each finding. The gate and the emulators run at the end.
5. Release: I <allow / don't allow yet> a pull request to main. Opening it is the dry run of release.yml: read its log and fix what fails. Don't merge and don't set a tag before I say so.
6. Tell me step by step what only I can do: the key, the three secrets, the tag.
7. Q12, Q14, Q16, Q18 and Q20 to Q27 in docs/open-questions.md: <your answers, or "as recommended">.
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
| M1c Trust and identity | Done | Every finding A1–A17 of the [2026-12-23 review](reviews/2026-12-23-app-and-plan-review.md) and B1–B14 of the link-logic audit fixed; every link in a text checked; tabs keep their state; pixel buttons, chain-link Linky, folding cards, reworked Check screen ([plan, As built](superpowers/plans/2026-12-23-m1c-trust-identity.md)) |
| M2b Scanner screen | Done | `:feature:scanner` (camera, pictures, permission states), `:core:ui/result` (cards, buttons and sheet for every kind of code), `:feature:library` (list by day, delete with Undo), `:feature:settings` (scans, wallpaper colours, licences); built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m2b-scanner-screen.md)) |
| M5a Shortener without keys | Done | `:feature:shortener` (Make tab), `:core:network/shorten` (four services), `ShortenLink` in `:core:data`, "Shorten" on every link's result, short links in the Library, Back to the tab a link came from; built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m5a-shortener.md), [review of M5a–M8](reviews/2026-12-23-plan-review-m5a-m8.md)). The live services are untried |
| M4a QR maker | Done | `:core:qr` (encoder, three measured looks), `:feature:generator` (QR half of Make), sharing and saving the picture, "Make QR code" on every result, made codes in the Library; built 2026-12-24 ([plan, As built](superpowers/plans/2026-12-24-m4a-qr-maker.md)) |
| M4b Forms for QR codes | Done | Kind card and five forms in `:feature:generator` (`CodeForms`, `CodeFormInput`), read back by ZXing in `:core:payload`'s `OtherReadersTest`; built 2026-12-24 ([plan, As built](superpowers/plans/2026-12-24-m4b-qr-forms.md)) |
| M3a Folders, tags, labels, search | Done | Card Organise on every saved result, folders and tags as places, search that says why, several items at once; `LibraryBrowser` and `OrganiseRepository` in `:core:data`; built 2026-12-25 ([plan, As built](superpowers/plans/2026-12-24-m3a-library.md), [review of M3a–M8](reviews/2026-12-24-plan-review-m3a-m8.md)) |
| M5b Keys, T.LY, SmartLnks | Done | `ApiKeyStore` (`:core:datastore`) and `KeystoreBox` (`:core:data`), page Keys in `:feature:settings`, T.LY and TinyURL's own interface in `:core:network/shorten`, `ServiceChoice` and the hand-off in `:feature:shortener`; built 2026-12-26 ([plan, As built](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)). The live services are untried |
| M6 VirusTotal | Done | `VirusTotal` in `:core:network/scan`, `AskScanners` in `:core:data`, `ReportFinding` in `:core:url`, `LinkScan` and the card in `:feature:check`, a fourth card on the page Keys; built 2026-12-26 ([plan, As built](superpowers/plans/2026-12-26-m6-virustotal.md#as-built-2026-12-26)). No real answer was ever seen |
| M3b Export, import | Done | `transfer/` in `:core:data` (`LibraryTransfer`, the file, the rules), `ChosenPlace` in `:core:ui`, the card Library in `:feature:settings`; built 2026-12-27 ([plan, As built](superpowers/plans/2026-12-27-m3b-export-import.md#as-built-2026-12-27)). Android's own window was only played in tests |
| M8a Ready for the store | Done | The release build started and used on emulators (`start.yml`, `scripts/start_release.py`), `:core:screenshots` (accessibility of every recorded picture), a way to ask questions in Settings, version 1.0.0, store text and six store pictures made by a test, the [recipe](fdroid/io.github.upperpanda1.urltoolbox.yml); built 2026-12-28 ([plan, As built](superpowers/plans/2026-12-28-m8a-ready-for-the-store.md#as-built-2026-12-28)) |
| M7a More ways in, sharper answers | Done | Share a picture (`PendingPicture`), shortcuts (`ShortcutActivity`), tile (`ScanTileService`), "Search the web" (`PayloadAction.SearchWeb`), `DeviceLogin` and 200 more short-link hosts in `:core:url`, own rules for a dozen sites, `LoadEngine`; `start_release.py` measures work, memory and starting time; built 2026-12-28 ([plan, As built](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#as-built-2026-12-28), [review](reviews/2026-12-28-app-and-roadmap-review.md)) |
| M7b Keep a link, show a barcode | Done | `BarcodeEncoder` and `BarcodePainter` in `:core:qr`, "Show barcode" (`ShownBarcode`, one frame `FullScreen` with made codes) in `:core:ui`, `ItemKind.LINK` with `KeptLinkRepository` in `:core:data`, `KeepLink` and the closing line in `:feature:check`, UPC-E as printed in `ResultMapping`; built 2026-12-29 ([plan, As built](superpowers/plans/2026-12-29-m7b-keep-and-show.md#as-built-2026-12-29), [review](reviews/2026-12-29-feature-complete-review.md)) |
| M7c Age of the site | Done | `Rdap` in `:core:network/register`, `Registers` and `AgeFinding` in `:core:url`, `LinkAge` and the card in `:feature:check`; built 2027-01-02 ([plan, As built](superpowers/plans/2027-01-02-m7c-site-age.md#as-built-2027-01-02)). The real registers answered from the sandbox |
| M7d Codes that explain themselves | Done | Readers in `:core:payload` (one file for each format), cards in `:core:ui/result`, `Payload.isSecret`: login keys and eSIMs are hidden and only saved by a tap; built 2027-01-02 ([plan, As built](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md#as-built-2027-01-02)) |
| M7f Old copies and lists | Done | `oldCopiesOf` in `:core:url`, `asList` in `:feature:library`; built 2027-01-02 ([plan](superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md)). web.archive.org can't be reached from the sandbox |
| M8b Release 1.0 | **Next**, after the phone run | [F-Droid checklist](fdroid-checklist.md), phases A, C and D, most of them the owner's; [roadmap.md](roadmap.md) |
| M7e, M5c, M9 | After 1.0, each only if the owner wants it | [roadmap.md](roadmap.md) |

**Settled by the owner:** the library never goes into Android's cloud backup (Q13), the look (Q15).
**Open**, each with a default that work follows meanwhile: Q12 whether the repository stays public (it is, since 2026-12-27), Q14 F-Droid APK shape, Q16
the order, Q18 own server and expiry, Q20 favourites, Q21 rule updates and blocklists, Q22 VirusTotal's verdict, Q23 registering with Google, Q24 CSV and emptying the Library, Q25 how to reach people before F-Droid's six months are over, Q26 from how many days a site counts as new, Q27 login keys not saved by themselves ([decisions log](open-questions.md)). Scans are saved automatically (Q8), which is why the
database came before the scanner screen.

Known gaps carried forward: brand names under four letters (dhl, ups) are only looked for beside a phishing word; the tracer reports script
redirects but doesn't follow them, and doesn't use is.gd's `forward.php` shortcut; about 386 brand domains from M1a
aren't confirmed one by one (next-steps.md step 7); an offline check
misses most phishing on fresh https domains (measured in url-safety-engine.md §7), which VirusTotal
(M6) and the age of the site (M7c) are for. Settled in M1b: `UrlText` keeps the registrable domain on one line; verdict hues stay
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
| Any screen | [ui-ux.md](design/ui-ux.md) (design language; §3.6 is the approved look), its [mock](design/mockups/identity.png), [ui-build-plan.md](design/ui-build-plan.md) (how a screen is planned; §4, the Check screen, is the worked example, and §4.12, M1c, wins where they differ) | `core/designsystem/` (theme, `SteppedCornerShape`, `PixelButton`, `PixelIcons`, `art/Linky.kt`), `core/ui/` (`UrlText`, `LinkAnswer`, `FoldCard`, `LinkyMessage`, `result/`), `feature/check/` (a whole screen: state, view model, presentation, Compose, screenshots), `app/…/ui/UrlToolboxShell.kt` |
| Link checking, cleaning, tracer | [url-safety-engine.md](design/url-safety-engine.md), especially §3.1 and §4.1, *As built* (§4.1, M1c, wins where they differ); [03-requirements.md §6](research/03-requirements.md) | `core/url/…/UrlInspector.kt` (entry point: `inspectAll` for a text, `inspectUrl` for one known link), `clean/`, `analyze/`, `lookalike/`, `VerdictScorer.kt`, `trace/` (tracer, refresh parser, trace verdict), `net/AddressPolicy.kt`; `core/network/` (OkHttp transport) |
| Entry points, browser hand-off | [architecture.md §4.2](design/architecture.md) | `app/…/entry/` (pure `EntryRules.kt`, `BrowserLauncher.kt`, `CleanTextActivity.kt`), `AndroidManifest.xml` |
| Module layout, flows, DI | [architecture.md](design/architecture.md), [ADR-0008](adr/0008-modularization.md) | `settings.gradle.kts`, `build-logic/convention/` |
| Libraries, versions, licences | [libraries.md](design/libraries.md) | `gradle/libs.versions.toml` |
| Scanner, payloads, library, folders/tags | [ui-build-plan.md §5](design/ui-build-plan.md) (scanner, results, list, settings), for M3a its [plan](superpowers/plans/2026-12-24-m3a-library.md) and [ui-build-plan.md §9](design/ui-build-plan.md), [M2b plan, As built](superpowers/plans/2026-12-23-m2b-scanner-screen.md), [M2a plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md) (what the scanner gets, the table "What M2a hands to the M2b screens", deviations), [architecture.md](design/architecture.md) §4 (scan flow), [data-model.md](design/data-model.md), [plan review 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md) (why M2 is split), [ADR-0002](adr/0002-barcode-engine.md), [ADR-0004](adr/0004-storage-room3.md) | `core/payload/…/PayloadParser.kt` and `PayloadWriter.kt`, `core/barcode/…/BarcodeDecoder.kt`, `core/database/…/LibraryDaos.kt`, `core/data/…/ProcessScannedCode.kt`, `core/ui/…/FindingCopy.kt`, `app/…/di/LibraryModule.kt`, `app/…/navigation/NavKeys.kt` (where "Trace redirects" hands a scanned link to Check) |
| Shorteners | [M5a plan](superpowers/plans/2026-12-23-m5a-shortener.md), [ui-build-plan.md §6](design/ui-build-plan.md), for keys the [M5b plan](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md) and §10, [02-shortener-services.md](research/02-shortener-services.md), [ADR-0006](adr/0006-shortener-provider-policy.md) | `core/model/…/Shortening.kt` (the contract), `core/network/…/shorten/` (a new service is one `ServiceApi`), `core/data/…/ShortenLink.kt`, `feature/shortener/`, `core/ui/…/ShortenBlock.kt` (what can't be shortened), `core/ui/…/result/ShortLinkAnswer.kt` |
| QR maker and its forms | [M4a](superpowers/plans/2026-12-24-m4a-qr-maker.md) and [M4b](superpowers/plans/2026-12-24-m4b-qr-forms.md) plans, [ui-build-plan.md §7, §8](design/ui-build-plan.md) with §6 for the parts it shares, [ADR-0002](adr/0002-barcode-engine.md) | `feature/generator/` (`CodeForms.kt`: from fields to a payload), `feature/shortener/` (the other half of Make), `core/ui/…/result/ResultSheet.kt`, `core/payload/…/PayloadWriter.kt`, `core/data/…/ShortLinkRepository.kt`, `app/…/ui/ShellScreens.kt` |
| Keys for services (VirusTotal has one, too) | [M5b plan](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md), [ui-build-plan.md §10](design/ui-build-plan.md) | `core/model/…/ApiKey.kt`, `core/datastore/…/ApiKeyStore.kt`, `core/data/…/KeystoreBox.kt`, `feature/settings/…/KeysScreen.kt` (a new service is a `KeyOwner` and its `KeyLook`), `core/testing/…/MadeUpAndroidKeyStore.kt` |
| VirusTotal, privacy, permissions | [M6 plan](superpowers/plans/2026-12-26-m6-virustotal.md), [ui-build-plan.md §11](design/ui-build-plan.md), [03-requirements.md](research/03-requirements.md) §2–4, [ADR-0007](adr/0007-privacy-and-network-policy.md) | `core/network/…/scan/VirusTotal.kt`, `core/data/…/AskScanners.kt`, `core/url/…/ReportFinding.kt`, `feature/check/…/LinkScan.kt` (state, rests, what happens after a trace) and `ScanSection.kt`; tests with `MadeUpScanners.kt` |
| Age of the site (M7c) | [plan](superpowers/plans/2027-01-02-m7c-site-age.md), [ui-build-plan.md §16](design/ui-build-plan.md) | `feature/check/…/LinkAge.kt` and `AgeSection.kt`, `core/network/…/register/Rdap.kt`, `core/url/…/Registers.kt` and `AgeFinding.kt`, `scripts/gen_registers.py` |
| New kinds of codes (M7d) | [plan](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md), [ui-build-plan.md §17](design/ui-build-plan.md) | `core/payload/` (`PayloadParser.kt` leads to the reader of each format; `SecretParsers.kt` has `isSecret`), `core/ui/…/result/` (`PayloadView.kt`, a file for each card, `PayloadAction.kt`, `KindLook.kt`), `feature/library/…/WhyFound.kt`, `core/data/…/ProcessScannedCode.kt` |
| Export and import (M3b) | [plan](superpowers/plans/2026-12-27-m3b-export-import.md) (the file, the rules, facts), [ui-build-plan.md §12](design/ui-build-plan.md), [data-model.md §6](design/data-model.md) | `core/data/…/OrganiseRepository.kt` and `Names.kt` (rules for names, `stored { }`), `core/database/…/LibraryDaos.kt` (`putBack`: how two items become one), `core/ui/…/picture/` (Android's file window), `feature/settings/…/KeysScreen.kt` (a card with keys and dialogs) |
| CI, release, F-Droid | [F-Droid checklist](fdroid-checklist.md), [03-requirements.md §1](research/03-requirements.md) with §1.2 on Google's check, [roadmap.md](roadmap.md) M8a and M8b, testing.md layer 7 | `.github/workflows/`, `scripts/start_release.py`, `scripts/test_store_entry.py`, `app/src/test/…/store/StorePicturesTest.kt`, `scripts/check_apk.py`, `scripts/repro_check.sh`, `fastlane/` |
| What other apps do | [01-competitive-analysis.md](research/01-competitive-analysis.md) | — |

**Worked examples of the expected depth:** the [M0 plan](superpowers/plans/2026-12-19-m0-foundation.md)
and [M1a plan](superpowers/plans/2026-12-19-m1a-url-engine-core.md) (task-by-task, facts table,
measured corrections), the [M1b plan](superpowers/plans/2026-12-20-m1b-check-screen-tracer.md) (a
screen plus networking), the [M0+M1a](reviews/2026-12-20-m0-m1a-code-review.md) and
[M1b](reviews/2026-12-20-m1b-code-review.md) code reviews (how findings are checked before acting), and
the [M1b completion check](reviews/2026-12-21-m1b-completion-check.md) (how a finished milestone is held
against its plan), and the [M2a plan](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md) (backend
modules, mutation checks per task, an *As built* section with the measured surprises), and the
[M1c plan](superpowers/plans/2026-12-23-m1c-trust-identity.md) (an audit first, then fixes measured on real links).

## 4. Repository map

```
app/                      Activity, navigation shell (Nav3 back stack, NavigationSuiteScaffold), manifest,
                          entry/ (share, Open with, text selection, browser hand-off), di/ (Hilt wiring)
build-logic/convention/   Convention plugins: Android app/library, Compose, Hilt, JVM library
core/designsystem/        Theme (dynamic + generated fallback colours), type, spacing, verdict colours,
                          SteppedCornerShape, PixelButton, tab marker, pixel icons, Linky, fonts and licences
core/qr/                  Pure Kotlin: text into a QR code (ZXing core) and into its pixels, in three looks; a scanned
                          barcode drawn again (BarcodeEncoder, BarcodePainter)
core/ui/                  Shared Compose pieces: UrlText (domain kept on one line, hidden characters shown),
                          VerdictCard, LinkAnswer, FoldCard, LinkyMessage, the wording of every finding
  code/, picture/         A made code on screen and full screen, a scanned barcode full screen; sharing and saving its picture
  file/                   Reading and writing the place Android's window gave, with every fault of its app
  result/                 A card for every kind of code, what its button starts (intents), the result sheet
core/datastore/           Settings (DataStore Preferences) and ApiKeyStore, the person's own keys, one sealed entry per service
core/payload/             Pure Kotlin: scanned text into typed payloads (Wi-Fi, contact, event…) and back
core/barcode/             zxing-cpp decoder behind BarcodeDecoder; androidTest decodes sample pictures
core/database/            Room 3 schema v1 (items, folders, tags, FTS4 search), DAOs, exported schemas/
core/data/                Library repository, ReadCode (parse, check offline), ProcessScannedCode (and save),
                          ShortenLink (reuse, ask, save), LibraryBrowser (lists, search, delete), OrganiseRepository
                          (folders, tags, labels), KeptLinkRepository (links saved from Check)
  transfer/               The library as one file, out and in: the JSON, the rules of an import, one transaction
core/network/             OkHttp transport for the tracer: guarded DNS, proxy handling, hop fetcher
  shorten/                One small class per shortening service, behind one client that sends once
core/model/               Pure Kotlin data: findings, verdicts, UrlInspection, barcode formats, library models
core/url/                 Pure Kotlin link engine (entry: UrlEngineFactory.create(), then inspectAll/inspectUrl)
  clean/                  ClearURLs rule parsing and the cleaner (keeps untouched parts byte-for-byte)
  analyze/                Scheme, host/IP, character and shortener checks
  lookalike/              Unicode confusables, edit distance, brand index and analyser
  trace/, net/            Redirect tracer (pure, over a HopFetcher), refresh parser, trace verdict; address policy
  src/main/resources/     Bundled data with SOURCE/LICENSE files: rules/, unicode/, lists/
core/testing/             Shared fixtures: corpus/phishing_like.tsv (made up), phishing_public.tsv (20 real,
                          never opened) and benign.tsv
core/screenshots/         For tests only: `recordScreen` records a picture and looks at it for accessibility
feature/check/            The Check screen: UI state, view model, sections
feature/scanner/          The Scan tab. camera/ holds everything that knows CameraX, and the rules for what is read
feature/library/          The Library tab: everything saved, by day, folder or tag; organise/ is the card and its dialogs
feature/settings/         Settings, Keys and Licences
feature/shortener/        The Make tab: short links, with keys and by way of a website
feature/generator/        The Make tab: QR codes (:app joins the two halves, ui/MakeTab.kt)
config/detekt/            detekt rules (tuned, see §8)
scripts/                  check_apk.py, test_summary.py, repro_check.sh, gen_tlds.py, gen_confusables.py,
                          gen_barcode_samples.py (each Python script has a test_*.py); test_backup_rules.py;
                          start_release.py (uses the release build on an emulator); test_store_entry.py
tools/design/             One-off generators: fallback colour scheme, font subsetting; how well QR looks scan
fastlane/                 F-Droid store metadata; its pictures are recorded by :app's StorePicturesTest
.claude/hooks/            session-start.sh: Android SDK, Maven mirror, warm-up (cloud sessions only)
.github/workflows/        ci.yml (gate, APK checks, reproducibility), emulator.yml (instrumented tests on
                          emulators, path-filtered), start.yml (the release build used on emulators), release.yml (sign outside Gradle)
docs/                     Research, design, ADRs, plans, reviews, this handoff
```

Modules are created when a milestone first needs them ([ADR-0008](adr/0008-modularization.md)): M2a
added `:core:payload` (pure JVM), `:core:barcode`, `:core:database` and `:core:data`; M2b
added `:feature:scanner`, `:feature:library` (a plain list until M3a, 2026-12-25) and `:feature:settings`; M5a added `:feature:shortener`; M4a added `:core:qr` (pure JVM) and `:feature:generator`.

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
| M2b (done) | Kept for reference: CameraX docs and the `camera-compose` sources jar, Requesting permissions, Photo picker, Common intents; AOSP Settings for how `ACTION_WIFI_ADD_NETWORKS` behaves |
| M2a (done) | Kept for reference: zxing-cpp's wrapper and AAR, F-Droid's Reproducible Builds page, Android's 16 KB page-size guide, Room 3 docs and sources (`room3-runtime` sources jar on Google Maven), Auto Backup, `reactivecircus/android-emulator-runner` source |
| M3a library (read 2026-12-24, facts in its plan) | sqlite.org: FTS3 and FTS4, limits, AUTOINCREMENT; Tap and press, Predictive back, Dialogs in Compose; WCAG on colour |
| M3b export, import (read 2026-12-27, facts in its plan) | developer.android.com: Access documents and other files. The `ContentResolver` page comes without its methods: read its source at `raw.githubusercontent.com/aosp-mirror/platform_frameworks_base`. OWASP: CSV injection |
| M4a QR maker (read 2026-12-24, facts in its plan) | ZXing's `Encoder` source and release notes, FileProvider reference, Sharing simple data, Documents and files, Keep the screen on, Android 17 behaviour changes, qrcode.com |
| M4b forms (read 2026-12-24, facts in its plan) | ZXing's Barcode Contents page, RFC 2426, 6350, 3966, 5724 and 6068, AOSP's Wi-Fi and vCard readers (android.googlesource.com, `?format=TEXT` gives base64) |
| M5 shorteners | Each provider's API page listed in [02-shortener-services.md](research/02-shortener-services.md) (spoo.me docs, is.gd API reference, TinyURL OpenAPI, T.LY docs) and their terms |
| M5b keys (read 2026-12-26, facts in its plan) | spoo.me/docs (`llms.txt` lists the pages), TinyURL's OpenAPI file, SmartLnks' terms; Android: Keystore, KeyGenParameterSpec.Builder, Cryptography, Auto Backup, copy and paste |
| M6 VirusTotal (done; read 2026-12-26, facts in its plan) | docs.virustotal.com: URLs, Scan URL, Get a URL report, URL object, Get an analysis, Errors, Public vs Premium API, consumption quotas, false positives. `virustotal.readme.io/llms.txt` lists the pages. `www.virustotal.com` itself is blocked in the sandbox |
| M8 F-Droid | f-droid.org docs: Inclusion Policy (its page refused reading on 2026-12-27), Anti-Features, Submitting quick start, FAQ for developers, reproducible builds; `gitlab.com/fdroid/gradle-transparency-log` for known Gradle versions; developer.android.com/developer-verification |

**Sandbox limits on research** (measured): unicode.org, IANA, openphish.com, wikidata.org and most shortener
hosts are blocked from the shell. WebFetch did reach is.gd, spoo.me, smartlnks.com and TinyURL's blog (2026-12-23),
but not t.ly, and it can't read github.com's file pages (robots). GitHub raw files usually work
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
- **Emulator workflow** (`.github/workflows/emulator.yml`): instrumented tests on API 37.2 and API 26 for pushes
  that touch the scanner, model, database, link engine or build files; a commit message holding `[all images]` runs
  the 16 KB image too. A test that shows a window can only run on API 26: on 37.2 the emulator's graphics crash. Find the run with
  `gh api "repos/UpperPanda1/url-toolbox/actions/runs?head_sha=$(git rev-parse HEAD)"`, then
  `…/runs/<id>/jobs` and `…/jobs/<id>/logs`; the log shows `tests that ran: N` and any failure. Its
  made-up camera shows a pattern and no code: starting, frames and letting go are tested, live scanning isn't.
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
| The docs describe an older state than the owner's message, or `git fetch` reports "forced update" | The container started from an old, shallow copy of the branch. `git fetch --unshallow origin`, check with `git merge-base --is-ancestor HEAD origin/<branch>` that it is a fast-forward, `git merge --ff-only`, and read the docs again (2026-12-23: 51 commits behind, two whole milestones; 2026-12-24: 81 behind) |
| `git status` or `git rev-list` says "ahead 50, behind 50" right after a fetch | Both sides are shallow copies of 50 commits, so git can't see that one contains the other. Unshallow first; don't reset or merge on that number |
| A design idea sounds harmless, or a rule of thumb sounds right ("stepped corners hurt scanning") | Measure before planning on it. For the QR looks the first guess was wrong twice: the corner squares can be stepped, the small ones can't |
| ZXing's reader refuses a drawn QR code that every scanner reads | `PURE_BARCODE` expects plain squares. Use `TRY_HARDER` |
| A test of the whole app reaches for the real internet although `ProxySelector.setDefault` or `https.proxyHost` was set | Android's start-up code resets both. Set the proxy after `ActivityScenario.launch`, and check that it is in place (`MadeUpInternet`, M5a) |
| A test hangs instead of failing | `MockWebServer.takeRequest()` without a time waits for ever. Give it one, and turn null into a failure |
| A mutation "survives" although a test names that very case | The test can't fail: OkHttp only repeats a request when it has a second address to try. Give the test what the failure needs |
| A short `TextButton` isn't in line with what is above it | Material makes it at least 58 dp wide and centres the word: `Modifier.defaultMinSize(minWidth = 1.dp)` (`QuietAction`) |
| A crash "doesn't happen" in the test | A stack overflow depends on what Java has compiled by then: the same test passed here and failed on a cold CI machine. Remove the cause (don't recurse on input from outside) instead of trusting the pass |
| A test fails once in many runs, "unreachable" or similar | Don't just run it again: catch the exception and repeat the call a few thousand times. In M5a that found a real fault (HTTP/2 on a connection being closed), which users would have met |
| A cache step in CI is green but nothing is ever kept | Read its last lines: "Path(s) … do(es) not exist, hence no cache is being saved" is only a warning. The runner keeps `debug.keystore` in a folder of its own, so `ci.yml` sets `ANDROID_USER_HOME`. The first run saves, the second one proves it |
| CI fails on detekt or lint although the tests passed here | Run the whole gate before pushing, not only the modules you touched; moving a screen can leave unused strings in another module |
| A CI run shows *cancelled* | A newer push cancelled it (`cancel-in-progress`). Push a few commits at a time and read the last run |
| All tests pass and the app still says the wrong thing | The tests checked the design, and the design was wrong for a real situation. Try real inputs from start to end before calling a feature done (testing.md §3, *Test the joins*) |
| A stepped shape shows as a plain square | `SteppedCornerShape()` needs 16 dp a side; below that it falls back to a rectangle. Use `steps = 1` (8 dp) for small things |
| A suspected bug needs proof without touching the branch | `git worktree add --detach <scratch>/probe HEAD`, copy `local.properties`, write a test that prints, run that class, remove the worktree (2026-12-23) |
| A web page answers 403 to a fetch (t.ly) | The site refuses automated reading. Don't retry or work around it; say it wasn't read and when it was last read |
| A mutation check reports a mutant killed or surviving wrongly | Python reused a stale `__pycache__` (same size and same second). Delete `scripts/__pycache__` and run with `python3 -B` |
| FTS search for a word start finds nothing | In FTS4 the star goes inside the quotes: `"gru*"` is a prefix, `"gru"*` is not. Build queries with `FtsQuery.of` (measured 2026-12-22) |
| A plan for the database rests on guesses | Try its queries out before writing it down: a worktree (above), a throwaway DAO with the planned SQL and a test that prints, `:core:database:testDebugUnitTest --tests '*Probe*' -i`; two to four minutes. For M3a that found three faults nobody had looked for |
| "unable to use function MATCH in the requested context" | `MATCH` can't stand beside `OR`. Put it in `id IN (SELECT rowid FROM LibraryItemFts WHERE LibraryItemFts MATCH :match)` |
| JUnit: "Method … should be void" on a test using `runBlocking` | The block's last expression is its value (kotest's `shouldBe` returns one); write `runBlocking<Unit> { … }` |
| The emulator stays "device offline" and the job times out | The runners had 2 vCPUs while the repository was private. `ram-size: 4096M` and `emulator-boot-timeout: 900` made API 37.2 boot (2026-12-22) |
| An emulator job shows success but its tests never ran | AGP's `connected…AndroidTest` passed when the test APKs failed to install ("Can't find service: package"). The workflow now waits for the package and settings services and counts the result files itself |
| The 16 KB emulator job fails with "System has crashed" | Its `surfaceflinger` aborts on a graphics assertion (`adb logcat -b crash`); not the app. The job is `continue-on-error` until a newer emulator or image fixes it; retry with a commit message holding `[16 KB image]` |
| The emulator job fails with "No space left on device" or "Not enough space to create userdata partition" | The runner's disk is nearly full. The workflow deletes unused toolchains (.NET, GHC, CodeQL, Boost) first |
| An emulator test failed but its report won't download | Artifact storage is blocked from the sandbox. The emulator workflow prints failed tests into the job log; read it with `gh api …/actions/jobs/<id>/logs` |
| A list entry silences more than it should (`amazon.com.be` made all of `com.be` official) | `domains` in `brands.json` must be registrable domains; an address on a shared suffix goes in `hosts`. A test checks every entry |
| `java.net.URI` has no host for links with a lone `%`, `\|` or an underscore in the name | Use `webHostOf` (OkHttp), or one odd character switches a feature off |
| A screenshot of a pressed button differs from run to run | Material's ripple sparkle is random; turn it off in that sheet with `LocalRippleConfiguration provides null` |
| Rules tuned by hand flag honest sites | Measure on real lists: popular sites for false alarms, a phishing feed for hits, old and new engine on the same links (url-safety-engine.md §7). `co-`, `net-` and `gov-` looked like scam endings and are mostly honest |
| A commit didn't compile although "the tests ran" (M1c) | A script that filtered Gradle's output dropped the failed compile task, so three modules were never tested. Read the exit code **and** `BUILD`, and check every module you changed has fresh results |
| A timing test (`clean_8kbQuery_finishesUnder50ms`) fails now and then | The machine is busy. Don't run the gate beside mutation checks or another build |
| An intent does nothing on a phone although the test saw it start | Some system screens need to be started *for a result* (`ACTION_WIFI_ADD_NETWORKS` closes itself otherwise). Read the receiving app's source, not only the constant's page |
| A swiped-away list row stays away after Undo | `rememberSwipeToDismissBoxState` is saved per list key. Use `remember { SwipeToDismissBoxState(…) }` |
| A text handed to another screen is read differently there | Hand over how it was read, too (`ToCheck.oneLink`): the same string can be one link or a message with two |
| The engine fails in a test of the real app: "applicationContext not initialized" | OkHttp's start-up hook doesn't run under Robolectric; call `OkHttp.initialize` first. On a phone it runs |
| The build is killed for lack of memory | Record or verify a few modules at a time with `--max-workers=2`; the whole gate with 3 |
| CameraX: "Not in application's main thread" | Binding and releasing need the main thread; `runCamera` switches to it itself. Don't rely on the caller |
| An emulator test is refused a permission although it is granted | The module's own manifest must declare it: a library's test APK doesn't contain the app's |
| An emulator test on API 37.2 leaves no result ("hasReadColorBufferDma") | It showed a window, which crashes that emulator. Mark it `@SdkSuppress(maxSdkVersion = 36)`; it runs on API 26 |
| CI fails within a minute with "429 Too Many Requests" | Maven Central refused the runner. Wait a few minutes and re-run the failed jobs; nothing is wrong with the code |
| A setting is changed and something is done with it in the same moment, and the old value is used | It goes by way of DataStore. Wait for the write before reading it (`MakeCodeViewModel.save`) |
| A file window's answer never arrives after Android ended the app | The launcher was in a sheet that didn't come back. Register it in the screen (`LibraryScreen`) |
| Text handed to a screen shows raw for a moment | The state combined the new input with the old result. Emit neither until they belong together, above all when the text can hold a password |
| A change to an interface breaks stand-ins in tests that never use it | Split the interface by who needs it (`LibraryRepository` for scanner and Settings, `LibraryBrowser` for the Library) |
| A mutation "survives" and looks harmless | Look again before calling it equivalent: in M3a one showed that a Wi-Fi password could have been given as the reason for a search hit |
| A Compose test finds a word twice under a sheet | The screen below is still there. Look inside the sheet: `hasAnyAncestor(hasTestTag(…))`. The activity's Back doesn't reach a sheet or dialog either; use the `Dismiss` action |
| Typed names look wrong or lack letters in a heading | The pixel font has no Bengali or Arabic. Titles of bars and dialogs are in it, so what people type goes into the text below |
| A round-trip test passes and other apps still misread the code | Our writer and our reader can be wrong in the same way. Let another reader judge: ZXing's `ResultParser` (`OtherReadersTest`) |
| A test finds a hidden password on screen | `onNodeWithText` also matches `InputText`, the text before it is turned into dots, which only tests and autofill see. Look at `EditableText` |
| A field at the bottom of a screen lies under the keyboard | Put the content in `ScreenColumn`, which ends where the keyboard begins. In a test, dispatch the insets to the view `android.R.id.content` (`ScreenColumnTest`); `DeviceConfigurationOverride.WindowInsets` doesn't reach Compose's rulers |
| After turning the phone the wrong field has the keyboard | A saved "is being edited" is no reason to ask for the focus again. Ask only after a tap (`CodeFormInput`) |
| Every test is green and the app would still stop on Android 8 to 12 | The pure-Kotlin modules are compiled and tested against JDK 21, and Lint's NewApi check doesn't look at them. `scripts/check_min_api.py` does; `LinkEngineDeviceTest` runs the engine on the Android 8 emulator |
| An `Error` (`NoSuchMethodError`) gets past every safety net | Ours catch exceptions, on purpose. Only running the code on the old version shows it |
| A test for a broken TLS connection passes, and once in a while times out | A server without TLS answers or waits depending on random bytes in the greeting. Use `MockResponse.failHandshake()` |
| A check passes here and fails in CI, or the other way round | GitHub's machine has more Android platforms installed than ours. Name the one that is meant, never "the last one" |
| A screenshot comes out blank now and then, every pixel different, only for simple screens and mostly in CI | Settled 2026-12-26. Robolectric puts its made-up clock a frame forward while a frame is being drawn, so that frame is stamped too early, and on a quick machine Android leaves it out as already drawn ([review](reviews/2026-12-26-plan-review-m6-m8.md) §1). `robolectric.defaultFrameDelayMs=1` in `AndroidComposeConventionPlugin` prevents it and `FrameTimeTest` guards it. A new module with screenshots needs that plugin. Look again at Robolectric 4.19 |
| A screenshot test fails in CI only | Read the step "Where screenshots differ" first: a few pixels by a few steps is the machine, a whole area is the screen, all pixels a blank picture |
| A failure can't be repeated here, and it looks like chance | Run the failing test in a loop inside one warm process: a flaw that depends on speed shows after seconds. Then look for the one number that decides it, and test that number, not the chance |
| A test of a size passes although the text wraps | Without `@GraphicsMode(NATIVE)` Robolectric's text has made-up widths |
| A mock is close to the app but not the app | Draw it with the app's own parts in a throwaway Roborazzi test ([how](design/mockups/virustotal.kt.txt)). It found a real flaw that the HTML mocks had hidden: a key of two lines |
| A page's HTML is searched for `<meta`, `<script` or `<head`, and the app sees another page than a browser | Whether that is a tag depends on all that comes before it, and `<header>` begins like `<head>`. `HtmlPage` goes through the page once; add cases there, never a search beside it |
| A fix follows the standard, its test follows the standard, and browsers do something else | Ask a browser. Chromium is in the sandbox (`require('playwright')`): serve a made-up page with `context.route`, note the first navigation, compare. 50 pages take 6 seconds, 400 random ones 30. Test one trick per page: with a second refresh behind it, the wrong cases looked right |
| "AndroidKeyStore not found" in a JVM test | Robolectric has none. `MadeUpAndroidKeyStore.install()` puts a stand-in under the same name, so the app's own code and wiring run unchanged; the real one is tried on the emulators (`KeystoreBoxDeviceTest`) |
| A dialog in a font-size screenshot stays small | `DeviceConfigurationOverride` doesn't reach dialogs. Use `RuntimeEnvironment.setFontScale` before `setContent` |
| A flow doesn't tell that a stored value was replaced by the same one | DataStore only writes, and tells, when the bytes differ. Sealed keys always do; a stand-in that seals the same way every time doesn't |
| "Multiple DataStores active for the same file" in a test, now and then on a busy machine | Cancelling a scope doesn't wait. `cancelAndJoin()` its job before the next store opens that file (`ApiKeyStoreTest`) |
| A question goes on for a link the screen no longer shows, and the button does nothing | Whatever changes the link on the card has to stop it: editing, another link, and also a trace, at its start as well as at its end (`LinkScan.follow`) |
| A good answer is thrown away by a worse one that came later | Ask of every "nothing found" what it is about: a scan without a result says nothing about the report of before (`AskScanners.result`) |
| A finding is fixed for the example it was found with, and its neighbours stay | Look for the kind of mistake, not the case. R3 was tested with ups.com, and x.com and g.co stayed wrong |
| A settings file is replaced after damage and a choice for privacy is lost with it | Fall back to the careful value (scans not kept), not to the default |
| Two letters in a pixel heading look like another one ("this Ale" for "this file") | The font joins ff, fi and fl. `liga 0` stops it (M3b, Task 1). Read every new pixel title enlarged, numbers above all: its 2 looks like an 8 turned over |
| CI says a build failed, and only the upload of the phone build did | "Artifact storage quota has been hit": a private repository has little of it, and artifacts count until they expire. Since 2026-12-27 the step only warns, one build is kept and for 7 days. Read which step failed before you look for a fault in the code |
| A list becomes one item in a file and the phone is busy for minutes | Joining lists one after the other inside a loop is quadratic. Collect first, then make them distinct once; test with the same text 9,000 times, not only with 9,000 texts |
| `Instant.parse` took a date and showing it stopped the app | It takes years up to a billion, `LocalDate` doesn't. Limit every date that comes from outside, also the one that is only shown |
| An empty file stays although the export failed | Android makes the file when the place is chosen, before the app writes a byte. Tidy up on every way out, cancel included, but never delete what had something in it |
| A test for the emulator fails there, half an hour after the push | Run it here first: copy it to `src/test` for a moment with `RobolectricTestRunner` and `sdk = [26, 37]`. A mistake in the test itself shows in 15 seconds. Keep control characters out of its messages: the report can't hold them and is lost |
| A cancelled job still does things | `isActive` is false at once, a blocked read isn't. Let the next one wait for it (`join`) |
| A file saved over a longer one can't be read | `openOutputStream(uri)` "may or may not truncate". Ask for `wt`, read back and compare |
| One saved row stops the whole Library | Android can't read back a row over about 2 MB. Limit what comes from outside before it is stored |
| The docs say one thing about the project on GitHub and GitHub another | `gh api repos/UpperPanda1/url-toolbox --jq .visibility`. It was private on 2026-12-22, public on 12-23, private on 12-27 in the morning and public a few hours later. Look before you rely on it |
| The release build may be broken and every test is green | R8 changes only the release build, and tests run the debug build. `start.yml` starts it on Android 8 and 16 and uses it; read its log after every push that touches the app. A new feature gets a step in `scripts/start_release.py` |
| A script can't find a button on the emulator | Its screen is only 320 × 640. Scroll by the size `wm size` gives, and expect half of a page to be further down |
| A picture's accessibility check finds something | It names the text or the two controls. Fix the screen, not the rule. Parts that are scrolled half away are left out on purpose; a sheet of samples says `oneScreen = false` |
| Google's accessibility checks say a contrast is bad and it isn't | They guess the colours from pixels (26 of 26 wrong here). `ContrastRule` measures the strongest pixel against the most frequent one |
| A shortcut on the icon empties the app | Android starts static shortcuts with "clear the task". They go by way of `ShortcutActivity`, which has a task of its own; never name `MainActivity` in `shortcuts.xml` |
| A tile's service starts each time somebody pulls the panel down | Declare it as an active tile (`ACTIVE_TILE` in the manifest); then only a tap starts it |
| The clipboard is empty when the app opens | Android answers only a window that has the focus. Read it in `onWindowFocusChanged`, and only after the person asked |
| A rule seems right and warns about honest sites | Put the web's most visited sites through the engine, before and after (Chrome's list, 50,000 addresses, has free copies on GitHub), and known phishing links beside it. Neither list belongs in the repository; never open a phishing link |
| What does the scanner really answer for a kind of code nobody has at hand? | Ask it. Its Python package (`pip install zxing-cpp==3.2.2`, in a venv outside the repository) is the same C++ code as in the app: `read_barcodes(picture, text_mode=TextMode.HRI)` is what the app gets, and `create_barcode` or a few lines of numpy make the picture. It showed that UPC-E comes in 13 digits and that some GS1 codes come without a sign of it. Use the version in `gradle/libs.versions.toml` |
| A test says that something is restored after Android ended the app, or isn't, and it is about a sheet or a dialog | `StateRestorationTester` doesn't reach them: each is a window with a memory of its own. Use a real activity and `recreate()` (`OpenedAgainTest`) |
| A new kind of code | A case in `Payload` and a name in `ContentType`; then `when` leads to headline, card, icon and action. What the compiler doesn't show: `isSecret` and `textWithoutSecret`, `canBeRemade`, the prefixes and worst cases in `PayloadParserPropertyTest`, the pictures in `ResultScreenshotTest`, ui-build-plan.md §17, data-model.md §2 |
| A regular expression with a repeated group runs out of stack on a long text | Java goes one call deeper for every repeat, and a `StackOverflowError` gets past our nets. Walk through the text, or put a limit on the repeat. The worst cases in `PayloadParserPropertyTest` find it |
| A document of a standard "can't be read" | Try `curl -L` with the address of the PDF and `pdftotext -layout`: GS1, EPC, SIX, IATA, ETSI and two central banks gave theirs that way on 2027-01-02, after search results had only second-hand pages. IATA's own example broke what three second-hand sources agreed on |
| "Unexpected byte value" or "already registered" from KSP | A build was stopped halfway and its cache is broken, not the code: `./gradlew --stop`, then `./gradlew :that:module:clean`. Better: let a build end, and write logs of a new run into a new folder |
| A planted fault counts as caught, but the machine ran out of memory | Any failed build looks like "caught". See which test failed in the XML; if none, plant it in another way. Raising a limit that the test builds its texts from was such a case |
| The gate shows that a store picture changed, and nothing in it was meant to | Open the `_compare.png` before recording again. On 2027-01-02 it showed a real fault: products turned into texts |
| Is a service on the internet any good for us? | Ask it from here before planning on it: many answer the sandbox (the domain registers did on 2027-01-02). Ask gently, a few hundred questions at most, names only, and remember that a computer centre is sometimes refused where a phone isn't (403, 429) |
| A list of bad links says "no young sites among them" | It is a list of old reports. Ask what a sample can't contain before reading a zero as an answer; look for a study that saw the sites on their first day |
| What can other scanner apps read by now? | Binary Eye's CHANGELOG and `content/` folder, by `git clone --depth 1` into the scratchpad (MIT; read, don't copy). It went from 1.77 to 2.0 within a month |
| A new kind of saved thing | Its name goes into `ItemKind`; then `when (kind)` leads to most places. What the compiler doesn't show: the SQL in `LibraryDaos.kt`, `LibraryFile` and `EntryCheck`, `library-v1.json`, the card Kind, data-model.md §2, §4 to §6 |
| `workflow_dispatch` can't be used on this branch | GitHub runs it only for workflows on the default branch. Until the branch is merged, a pushed commit whose message holds `[all images]` runs every emulator image |

detekt settings changed on purpose (`config/detekt/detekt.yml`): `MagicNumber` ignores property
declarations and enum entries' arguments, `ReturnCount` excludes guard clauses. Don't loosen other rules without a reason in the
file.

## 9. Working with the owner

- They read on a phone, often between other things: lead with the result, keep reports short, plain
  words, no jargon without explanation.
- They want small commits (one per plan step), docs updated in the same change, a CHANGELOG entry with
  a phone-test list, and no AI attribution lines in commits or pull requests.
- Their taste, from the M1c mock rounds: pixel shapes at Material's own sizes, never bigger; quiet and minimal;
  keep what already works; show a mock before building a new look, and expect to revise it.
- The phone build comes from CI (next-steps.md step 6b); give the exact file name and its size.
- Ask only about real choices, with the options and what each costs; otherwise pick the sensible
  default, say which, and keep going.
- Never ask for, store or repeat a password, token or key. Keyed services are tested with recorded
  fixtures; live checks run on the owner's machine with tokens in environment variables.
- Don't open a pull request or push to `main` unless they ask.

## 10. Keeping this page true

Update this page when the state, the reading order, a lesson or a convention changes, in the same
commit as the change. Numbers stay in CHANGELOG.md. If this page and the code disagree, the code wins:
fix the page.
