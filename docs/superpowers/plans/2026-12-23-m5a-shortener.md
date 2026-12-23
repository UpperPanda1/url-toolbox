# M5a: the shortener without keys

> **For agentic workers:** use superpowers:executing-plans (or superpowers:subagent-driven-development) task by task. Steps are
> checkboxes. The CLAUDE.md rules win over any skill's defaults, above all: no AI attribution in commits.

**Goal:** shorten a link with spoo.me, is.gd, v.gd or tinyurl.com in one tap, knowing who gets it, and find it again later.

**Architecture:** the contract is plain Kotlin in `:core:model`; the four services are small request-and-read classes behind one
OkHttp client in `:core:network`; `ShortenLink` in `:core:data` reuses, sends and saves; `:feature:shortener` is the screen. No new
library, permission or database version.

**UI plan (the spec for every word and state):** [ui-build-plan.md §6](../../design/ui-build-plan.md) · [mock](../../design/mockups/shortener.png).
**Why this shape:** [plan review, 2026-12-23](../../reviews/2026-12-23-plan-review-m5a-m8.md).

**Status:** built 2026-12-23; what came out differently is under *As built*. The live services wait for the owner's phone.

## Global constraints

- One request per tap, only after the tap, only to the host the button names. HTTPS only, no redirects followed, no cookies, no cache, no
  automatic retry (a retry could make a second link).
- Never log a link, an ending or an answer. No API key in this milestone. The app names itself honestly to the services.
- Tests never touch the network: recorded answers through MockWebServer only.
- Keys 40 dp, never stretched; no new kind of control. Strings in resources, sentence case.
- Test first, seen failing; one commit per task; `ktlintFormat` as its own command before the gate.

## Requirements, checked

| Requirement | What the sources say | Settled as |
|---|---|---|
| spoo.me, is.gd, SmartLnks, TinyURL, T.LY | Four addresses work without an account | Those four now; T.LY, SmartLnks and own keys in M5b |
| "Paste a URL and shorten it" | — | Paste, tap Shorten. Everything else is optional and folded |
| Links are cleaned automatically | Campaign links need their `utm_…` parts | Cleaned first, with Put back, and the line at the top shows exactly what is sent |
| No surprise network calls | — | The button names the host each time. One note, once, about what short links mean; four notes would be ignored |
| is.gd: don't shorten short links; cache answers; at most 5 connections | F3, F4 | Refused with an offer to trace; an earlier link is reused; one request at a time |

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | spoo.me: `POST https://spoo.me/api/v1/shorten`, JSON `long_url`, optional `alias` (3–16 letters, digits, `-`, `_`). 201 with `short_url`. Errors 400, 401, 403, 409, 429 carry `error` and `code`; 422 carries `detail[].msg`. 429 has `Retry-After`, whose format isn't stated | [verified: spoo.me create page and rate limits, 2026-12-23] |
| F2 | spoo.me without an account: 20 a minute; 200 a day on one page, 1,000 on another. Links can't be managed later; private statistics need an account, and statistics have a public address | [verified: same pages]; that anonymous links' clicks are therefore public is [inference], checked on the phone run |
| F3 | is.gd and v.gd: `GET` or `POST https://<host>/create.php`, `format=json`, `url`, optional `shorturl` (5–30 letters, digits, `_`). `{"shorturl"}` or `{"errorcode": 1–4, "errormessage"}`: 1 the link, 2 the ending, 3 too many requests (wait about a minute), 4 anything else. **The HTTP status of a JSON error isn't documented** | [verified: apishorteningreference.php on both, 2026-12-23] |
| F4 | is.gd: 200 links an hour per address; links at most 5,000 characters; permanent, can't be edited or deleted; no links to other shorteners; statistics only with `logstats=1`; "cache responses" | [verified: usagelimits, faq, terms, 2026-12-23] |
| F5 | v.gd shows a preview page before the destination | [verified: v.gd faq] |
| F6 | TinyURL's old address `https://tinyurl.com/api-create.php?url=…` still answers; its links show a countdown page; no end date; it may block proxies and VPNs. **No ending option is documented for it** | [verified: TinyURL blog of 2025-09-11, read 2026-12-23]; the answer being the short link as plain text is [inference: long-standing use], checked on the phone run |
| F7 | TinyURL's terms couldn't be read (the page is empty without scripts) | [measured 2026-12-23] |
| F8 | Schema v1 already has `provider`, `longUrl`, `alias`; the search index covers `finalUrl` but not `longUrl` | [code: `LibraryEntities.kt`] → save the destination in both; no migration |
| F9 | `clearHistory`, `applyRetention` and `historySize` touch scans only | [code: `LibraryRepository.kt`] → short links are never cleared by them |
| F10 | A saved short link would today show as "spoo.me" in the list and "Can't tell yet" in the sheet | [code: `CodeRow.rowTitle`, `ShortenerAnalyzer`] |
| F11 | Back from a handed-over screen goes to the start tab, not to the tab it came from: Library, "See in Check", Back opens the camera | [code: `ShellNavigation.back`, `ShellNavigationTest`] |
| F12 | `PixelButton` has no disabled look | [code] → a sentence replaces the button instead |
| F13 | `UrlInspector.inspectUrl(link, keep)` leaves the named parts in | [code: `CheckViewModel.links`] |
| F14 | Linky on empty screens is 151 dp wide, 75 dp in the approved mock | [measured: `check_empty_light.png`, `scanner.png`] |

## Design decisions

- **Contract in `:core:model`, transport in `:core:network`,** like the tracer. `:core:data` and the screen never see OkHttp; `:app` joins them.
- **The body decides, not the status** (F3): each service reads its own answer; only when the body says nothing does the status count.
- **An answer is believed only if it is a link on that service's own host.** A hotel's login page answering 200 must not become "your short
  link".
- **POST where there is a choice** (spoo.me, is.gd, v.gd): the link stays out of the address line, and long links fit.
- **No client-side limiter.** One person tapping can't reach 20 a minute with one request at a time. After "too many requests" that service
  rests until its `Retry-After`, or one minute.
- **Saving can't be cancelled.** Once a service has answered, the link exists; it is saved even if the person leaves, and shown even if saving fails.
- **Left out on purpose, moved to M5b's Services page:** own spoo.me server, expiry, password, click limit. Each needs a setting or a picker
  of its own, none is in the brief, and the four services share only the ending.
- **Not now:** "Shorten" in the text-selection menu (M7), QR code of a short link (M4).

## Review focus

What the UI plan implies and a person is likely to hit; each has its test in the task named.

1. A Wi-Fi login page answers instead of the service → "isn't working right now", nothing saved (Task 3).
2. Two quick taps on Shorten → one request, one link (Task 6).
3. The tab is left or the app rotated while sending → the link is there on return and in the Library (Tasks 4, 6).
4. A link with `&`, `#`, `%`, umlauts or an emoji → the service gets it character for character (Task 3).
5. The phone is full → the link still shows, with Save (Task 4).

## Tasks

### Task 0: phone notes, and builds you can update

- [x] Fix what the owner reports from the M1c and M2b phone lists first. If nothing has come yet, start with Tasks 1–4, which no phone note can
  change, and ask again before Task 6.
- [x] `ci.yml`, job `build`: keep one debug key between runs, so a new build installs over the old one and saved scans survive.
  `actions/cache` (pinned by commit, as the others are) on `~/.android/debug.keystore`, key `debug-keystore-v1`; the Android plugin makes the key
  when it is missing. The key never enters the repository. GitHub drops a cache nobody used for a week, and then the key changes once
  [inference: confirm in GitHub's cache docs]; the phone instructions say what to do if Android refuses the update.
- [x] Same job: upload `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk` as its own artifact `phone-<sha>`, so the phone download is one
  small file instead of a zip of every APK.
- [x] Prove it: two CI runs print the same `apksigner verify --print-certs` digest for the debug APK.
- Release jobs stay untouched: `release.yml` uses no cache on purpose.

### Task 1: one set of shared parts (no visible change except Linky and the tablet edge)

**Files:** `core/designsystem/…/theme/Spacing.kt` (add `ScreenSize`), `core/ui/…/ScreenBar.kt`, `core/ui/…/LinkInput.kt` (from `CheckInput.kt`),
`core/ui/…/CleanedCard.kt` (from `CheckSections.kt`), `core/ui/…/RadioRow.kt` (from `SettingsScreen.kt`), `core/ui/…/LinkyMessage.kt`; their callers.

**Produces:**

```kotlin
object ScreenSize { val wide = 600.dp; val maxColumn = 640.dp; val touchTarget = 48.dp }
@Composable fun ScreenBar(title: String, onSettings: (() -> Unit)? = null, onBack: (() -> Unit)? = null)
/** @param folded what the one-line form shows; null while there is nothing to fold to. */
@Composable fun LinkInput(input: String, folded: String?, label: String, placeholder: String, onChange: (String) -> Unit, onPaste: () -> Unit)
@Composable fun CleanedCard(removed: List<RemovedParam>, onPutBack: (String) -> Unit)
@Composable fun RadioRow(title: String, selected: Boolean, hint: String? = null, exact: Boolean = false, onSelect: () -> Unit)
```

`exact` sets the title in `UrlTextStyle`. Move the strings with the parts; keep the test tags.

- [x] Move; run `verifyRoborazziDebug`: **only** the empty-screen, Scan "ask/off/missing/unavailable" (Linky at 2 dp a pixel) and `settings_tablet`
  (24 dp edge) pictures may differ. Record those, open each.
- [x] Add `RadioRow` with a hint to `:core:ui`'s own screenshots, light, dark and font scale 2.0.
- [x] Commit in two: the move, then Linky and the edge.

### Task 2: the contract

**Files:** `core/model/…/Shortening.kt`, test `ShorteningTest.kt`.

**Produces:**

```kotlin
/** Stored by name (data-model.md §2 `provider`): never rename an entry. */
enum class ShortenerId(val host: String, val ending: EndingRule?, val maxLink: Int?) {
    SPOO_ME("spoo.me", EndingRule(3..16, hyphen = true), null),
    IS_GD("is.gd", EndingRule(5..30, hyphen = false), 5_000),
    V_GD("v.gd", EndingRule(5..30, hyphen = false), 5_000),
    TINYURL("tinyurl.com", null, null),
}
data class EndingRule(val length: IntRange, val hyphen: Boolean) { fun accepts(ending: String): Boolean }

sealed interface ShortenOutcome {
    data class Made(val shortUrl: String) : ShortenOutcome
    data class LinkRefused(val message: String?) : ShortenOutcome
    data object EndingUnavailable : ShortenOutcome
    data class Busy(val retryAfterSeconds: Long?) : ShortenOutcome
    data object ServiceDown : ShortenOutcome
    data class Unreachable(val timedOut: Boolean) : ShortenOutcome
}
fun interface LinkShortener { suspend fun shorten(service: ShortenerId, link: String, ending: String?): ShortenOutcome }
```

- [x] Tests: `accepts_lengthAtBothEnds`, `accepts_hyphenOnlyWhereAllowed`, `accepts_nonAsciiLettersAndDigits_refused` (`é`, `٣`, full-width `ａ`),
  `everyHost_isAKnownShortener` (in `:core:url`'s tests, against `shorteners.txt`, so our own links are never sent on).
- **Mutations:** each bound off by one; hyphen flag ignored; `isLetterOrDigit()` in place of ASCII.

### Task 3: the four services

**Files:** `core/network/…/shorten/ServiceApi.kt`, `SpooMeApi.kt`, `GdApi.kt`, `TinyUrlApi.kt`, `ServiceHttpClient.kt`, `OkHttpLinkShortener.kt`,
`RetryAfter.kt`; fixtures in `core/network/src/test/resources/shorten/`; `kotlinx-serialization-json` (already in the catalogue).

```kotlin
internal interface ServiceApi {
    fun request(link: String, ending: String?): Request
    /** What the service said, or null when the body isn't an answer of this service. */
    fun read(status: Int, body: String): ShortenOutcome?
}
class OkHttpLinkShortener(client: OkHttpClient) : LinkShortener
object ServiceHttpClient { const val USER_AGENT = "URL Toolbox (Android)"; fun create(/* timeouts, dns, proxy as TracerHttpClient */): OkHttpClient }
internal fun retryAfterSeconds(header: String?, now: Instant): Long?   // seconds or an HTTP date; at most 86,400; else null
```

Order in `OkHttpLinkShortener`: read at most 64 KB; `Made` counts only when the link is `http(s)` on the service's own host with a path, and is returned as
`https`; then the body's own error; then the status: 429 → `Busy`, anything else → `ServiceDown`.

| Service | Answer | Outcome |
|---|---|---|
| spoo.me | 201 `short_url` | Made |
| | 409, or 400 with `field: "alias"` | EndingUnavailable |
| | 400, 403, 422 otherwise | LinkRefused with `error`, or the first `detail[].msg` |
| | 429 | Busy |
| is.gd, v.gd | `shorturl` | Made |
| | `errorcode` 1 / 2 / 3 / 4 | LinkRefused with `errormessage` / EndingUnavailable / Busy / ServiceDown |
| tinyurl.com | the body, trimmed, is a link on tinyurl.com | Made |
| | 400 or 422 | LinkRefused without words (its text is a web page) |

- [x] Request tests: method, path, body, no `Referer`, no `Cookie`, honest `User-Agent`; `hostileLinks_arriveUnchanged` (Kotest property: `&`, `#`, `%`,
  spaces, umlauts, emoji, 8,000 characters); no ending sent when there is none.
- [x] Answer tests, one per row, from fixtures: spoo.me 201, 400, 409, 422, 429 with and without `Retry-After`, 503; is.gd success, codes 1–4, **each at HTTP 200
  and at 400/406/502/503**; TinyURL plain text, "Error"; for all four: an HTML page at 200, an empty body, half a JSON, 1 MB of text, a link on another host,
  a redirect (not followed), a timeout, no connection, a TLS failure.
- [x] Cancelling the coroutine cancels the call. The Kover gate (90 %) covers this module already.
- **Mutations:** host check off; status before body; redirects on; retry on; body cap off; codes 2 and 3 swapped; `https` rewrite off.

### Task 4: keep what was made

**Files:** `core/data/…/ShortenLink.kt`, `LibraryRepository.kt`, `core/database/…/LibraryDaos.kt`, `core/model/…/Library.kt`,
`core/datastore/…/SettingsRepository.kt`, `core/ui/…/HandOver.kt`.

```kotlin
data class NewShortLink(val service: ShortenerId, val shortUrl: String, val longUrl: String, val ending: String?, val verdict: Verdict?)
// LibraryRepository
suspend fun saveShortLink(link: NewShortLink): SavedItem
suspend fun findShortLink(service: ShortenerId, longUrl: String): SavedItem?   // newest without an ending of its own
// SavedItem gains: val service: ShortenerId?, val longUrl: String?   (null for scans and for services this version doesn't know)
// SettingsRepository gains: shortener: Flow<ShortenerId> (SPOO_ME), shortenNoteSeen: Flow<Boolean>, and their setters

sealed interface ShortenResult {
    data class Made(val shortUrl: String, val saved: SavedItem?, val before: Boolean) : ShortenResult
    data class Failed(val outcome: ShortenOutcome) : ShortenResult
}
class ShortenLink(shortener: LinkShortener, library: LibraryRepository) {
    suspend operator fun invoke(link: NewShortLinkRequest): ShortenResult
    suspend fun save(link: NewShortLink): SavedItem?
}
data class NewShortLinkRequest(val service: ShortenerId, val link: String, val ending: String?, val verdict: Verdict?)
```

Row written: `kind = SHORT_LINK`, `content` = the short link, `contentType = URL`, `source = SHORTENER`, `provider`, `longUrl` **and** `finalUrl` = the destination (F8),
`alias` = the ending asked for.

- [x] DAO and repository tests: every column back; found by a word of its destination; `findShortLink` ignores another service, another link and links with an ending;
  clear history, retention and its count leave it alone; delete and Undo bring all columns back; an unknown `provider` loads.
- [x] Use case tests with fakes: `sameLinkAgain_noRequest_before` ; `withEnding_alwaysAsks`; `savingFails_linkStillReturned`; `cancelledAfterTheAnswer_stillSaved`
  (saving runs in `NonCancellable`); a failure saves nothing.
- **Mutations:** `finalUrl` not written; reuse ignoring the service; reuse with an ending; saving cancellable.

### Task 5: what can be shortened

**Files:** `feature/shortener/build.gradle.kts`, `settings.gradle.kts`, `feature/shortener/…/LinkToShorten.kt` (pure), test.

```kotlin
sealed interface LinkToShorten {
    data object Nothing : LinkToShorten; data object NoLink : LinkToShorten
    data class Ready(val inspection: UrlInspection) : LinkToShorten { val link: String get() = requireNotNull(inspection.cleanedUrl) }
    data class AlreadyShort(val link: String, val host: String) : LinkToShorten
    data object HomeNetwork : LinkToShorten; data object NotWeb : LinkToShorten
}
/** @param links in the order the engine gives them (worst first); the first **in the text** is used. */
fun linkToShorten(text: String, links: List<UrlInspection>): LinkToShorten
fun UrlInspection.canBeShortened(): Boolean      // in :core:ui beside LinkPresentation: shared by "Shorten" on results
```

- [x] Tests, one per row of ui-build-plan.md §6.4, with real engine results: `bit.ly/3xYz` short, `bit.ly` alone ready, `192.168.1.1` and `printer.local` home, `mailto:` not web, two
  links in a text, a wrapped link (`google.com/url?q=…`) sends the unwrapped one, a tracked link sends the cleaned one, `user:pass@…` ready with verdict danger.
- **Mutations:** each condition removed; worst instead of first.

### Task 6: the screen

**Files:** `feature/shortener/…/{ShortenRoute,ShortenScreen,ServiceCard,EndingCard,ShortenUiState,ShortenViewModel,PendingShortenInput}.kt`, `strings.xml`;
`core/ui/…/result/ShortLinkCard.kt` (rows on the existing `PayloadCard`, used here and by the Library).

View model: input, put-back parts, ending and service in `SavedStateHandle`; the check runs on `@DefaultDispatcher` after 150 ms, as in Check; a tap waits for the check
of the current text (`CheckViewModel.currentTarget` is the pattern); one job at a time; a resting service is `Map<ShortenerId, Instant>` from the injected `Clock`.
A handed-over link is checked with all its removed parts kept (F13), so it is sent as it was shown.

- [x] View model tests: a double tap sends once; the note once, then never; Cancel on the note sends nothing; Cancel while sending; service remembered; ending kept when
  the new service accepts it, else shown as an error, never sent; ending ignored for TinyURL; Busy hides the button until the time, another service works at once; a problem goes when
  anything changes; process death keeps the input; a tap during the pause sends the new text's link, not the old.
- [x] Screenshots as ui-build-plan.md §6.11; open every one next to the mock; measure keys (40 dp) and Linky (75 dp).
- [x] Compose tests for the states with buttons, the radio group, live regions, font scale 2.0 without clipping.
- **Mutations:** job guard off; note skipped; rest ignored; ending sent to TinyURL.

### Task 7: join it to the app

**Files:** `app/…/ui/{UrlToolboxShell,ShellScreens}.kt`, `navigation/ShellNavigation.kt`, `di/ShortenerModule.kt`, `core/ui/…/{LinkAnswer,result/ResultSheet}.kt`,
`feature/check/…/CheckScreen.kt`, `feature/library/…/{HistoryList,LibraryScreen,LibraryViewModel}.kt`; `PlaceholderScreen.kt` goes.

```kotlin
// ShellNavigation gains: val cameFrom: TopLevelDestination? = null
fun handOver(to: TopLevelDestination): ShellNavigation   // Back returns to the tab it came from; select() forgets it
// ResultNavigation gains: val shorten: (String) -> Unit
```

- [x] Navigation tests: Library → Check → Back is Library (today: the camera, F11); Check → Make → Back is Check; a shared link → Check → Make → Back → Back leaves the app; choosing a tab
  forgets where one came from; the saver keeps it.
- [x] "Shorten" on Check and the sheet, only where `canBeShortened()`; after a trace it hands over the destination.
- [x] Library row and sheet for short links (§6.7); a scanned short link still says "Can't tell yet".
- [x] `AppFlowTest`: paste, Shorten, note, result, Library, open, delete, Undo, with a fake `LinkShortener`; and: nothing is sent before the tap.
- [x] Settings → Licences unchanged; `check_apk.py` unchanged (no new permission).

### Task 8: finish

- [x] Gate, script tests, APK check and size, reproducible build, CI. The emulator workflow, because the database module changed.
- [x] Read the whole diff again as an attacker (testing.md layer 8), then a fresh read-only reviewer; check each finding, fix the valid ones test-first.
- [x] Docs: CHANGELOG with the phone list below, *As built* here and in §6, data-model.md (`finalUrl` for short links), architecture.md §4.3, ADR-0006 actions, roadmap, next-steps, handoff.
  Fastlane text: what is sent where (NonFreeNet).

## Phone list for the CHANGELOG

The only test against the real services; none can be reached from the sandbox or CI.

1. Shorten one harmless link with each of the four services; open each short link. TinyURL: a countdown page; v.gd: a preview page.
2. spoo.me: open `https://spoo.me/stats/<ending>` or its site's statistics page for your link without signing in. Are the clicks visible to anyone?
3. A custom ending; then the same ending again: "That ending isn't available."
4. The same link twice with the same service: "You made this one before.", also in flight mode.
5. Flight mode, new link: "We couldn't reach…". Through Orbot: does TinyURL refuse?
6. Library: search isn't there yet, but the row must say where the link goes. Delete, Undo.
7. From Check and from a scanned code: Shorten, then Back.

## Exit criteria

Every state of §6.4 on a screenshot that was opened; recorded answers for every service; nothing sent before a tap, proven in `AppFlowTest`; gate, CI and fresh review clean; the
owner's phone list written. Shortening with the live services counts as verified only after the owner's run.

## As built (2026-12-23)

Every task is done; numbers are in the CHANGELOG. Differences from the plan, and what was learned:

- **Short links have their own small repository** (`ShortLinkRepository`), so screens that never touch them, and their fakes, didn't change.
- **The tap carries the service the button named** (`ShortenEvent.Shorten(service)`), and the note does the same, so no later choice can
  send a link elsewhere.
- **Reading the link** is its own class (`ReadLink`); `Hold` is the one list of what keeps a link from being sent.
- **Task 0:** two CI runs must print the same key; see the CHANGELOG. GitHub shows a cache only to its own branch, or from the default
  branch to all, so after a merge the key changes once.
- **HTTP/1.1 on purpose.** An intermittent failure in one run led to it: with HTTP/2 about 1 request in 1,000 failed while its connection
  was being closed [measured: 4 of 4,100, against 0 of 4,204 with HTTP/1.1].
- **OkHttp repeats a request after "503, Retry-After: 0"** even with retries off [measured]. `sendOnce()` stops that, also for the tracer.
- **The whole-app test runs against a made-up internet** (`MadeUpInternet`). The first version was bypassed, because Android resets the
  proxy at start-up, and tried the sandbox's real proxy, which refused it. The final one checks that it is in place before anything is sent.
- **Fresh review:** eight findings, all fixed. One (deeply nested JSON uses up the stack) was dismissed at first, because its test passed
  here; it failed on a CI machine a run later. How deep the parser gets depends on what Java has compiled by then. Such answers are
  now refused before parsing. Two points the reviewer had set aside were fixed too: half a link after Android stopped the app, and a crash when
  a setting can't be stored.
- **Left for later:** Back goes one hand-over back, not two (Library, Check, Make, Back, Back ends on Scan). F6's plain-text answer and
  F2's public clicks are still inferences until the phone run.
