# M6: VirusTotal, with your own key

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** from Check, ask VirusTotal what dozens of scanners say about a link, with the person's own free key, without a private link going out by accident.

**Architecture:** the shape the shortener has. A small class in `:core:network` asks and reads, a use case in `:core:data` adds the key and waits for a scan, `:feature:check` shows it. The verdict stays the engine's: a report can only add a reason. **No new module, library, permission or
database change.** One new host, only after a tap: `www.virustotal.com`.

**UI plan (the spec for every word and state):** [ui-build-plan.md §11](../../design/ui-build-plan.md) · [mock](../../design/mockups/virustotal.png) · [review that led here](../../reviews/2026-12-26-plan-review-m6-m8.md).

**Status: built 2026-12-26.** The owner agreed to the mock the same day. *Before building* corrected the tasks where they differ, and [*As built*](#as-built-2026-12-26) says what came out differently; the code wins over the tasks below.

## Global constraints

- A key is never in a log, a crash text, the saved state, a backup, a test file or the repository. Tests use made-up ones.
- The key goes only to `www.virustotal.com`, in the header `x-apikey`, over HTTPS, and no redirect is followed.
- One tap, one question. Only "Have it scanned" and "Scan again" make more: at most one every 20 seconds, for at most two minutes, and only while the screen is there.
- A link is never sent before the card has said what VirusTotal does with it.
- Nothing VirusTotal says makes a verdict better, and "nobody flags it" is never called safe.
- Keys 40 dp, no new kind of control. Strings in resources. Test first, seen failing; one commit per task; push a few at a time.

## Requirements, checked

| Requirement | What the sources say | Settled as |
|---|---|---|
| "VirusTotal support" (brief, feature 4) | Public API v3 with a free key; private use only, not for businesses, one account per person (F1) | Bring your own key; the page Keys says "for private use only" |
| "Looking up and sending in are two taps" (handoff) | True for getting a scan, **not for privacy:** what is only looked up may be added and shown to others, too (F3) | Two taps stay; the warning stands before the first |
| Limiter and quota display (old roadmap) | The answer itself says which limit was hit (F5); VirusTotal shows the usage on its own page | Neither: one question per tap, and the 429 is explained. As for the shorteners |
| `malicious ≥ 1` is Danger (old engine §5) | Scanners often disagree, and some raise false alarms (F7) | Two or more: Danger. One: Careful (Q22) |
| Rule updates, blocklists (old roadmap) | Not in the brief; see the review | Not in M6 (Q21) |

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | Free key: 4 questions a minute, 500 a day; not in commercial products or business workflows; not several accounts to get around it | [verified: docs.virustotal.com, public-vs-premium-api, 2026-12-26] |
| F2 | Look up: `GET https://www.virustotal.com/api/v3/urls/{id}`, header `x-apikey`. `{id}` is the link in base64 for URLs without `=` (RFC 4648), or the SHA-256 of the link in VirusTotal's own spelling, which is easy to get wrong. Answers always carry the SHA-256 as `data.id` | [verified: reference/url, url-info, 2026-12-26] |
| F3 | "Any IoC submitted or queried via the API will be scanned and added to the VirusTotal dataset"; not to be used for confidential or personal links | [verified: reference/scan-url, 2026-12-26]. The page on looking up says nothing of it, so the careful reading holds |
| F4 | Send in: `POST /api/v3/urls`, form field `url`; answer `data.id` is the scan. `GET /api/v3/analyses/{id}`: `attributes.status` is `queued`, `in-progress` or `completed`, `attributes.stats` the counts, incomplete before `completed`; `attributes.date` | [verified: reference/scan-url, analysis, analyses-object, 2026-12-26] |
| F5 | Errors are `{"error":{"code","message"}}`: 401 `WrongCredentialsError`, `AuthenticationRequiredError`, `UserNotActiveError`; 403 `ForbiddenError`; 404 `NotFoundError`; 429 `QuotaExceededError` (used up) or `TooManyRequestsError`; 400 `InvalidArgumentError`; 503, 504 for a while. The day's count starts again at 00:00 UTC. No word on `Retry-After` | [verified: reference/errors, docs/consumption-quotas-handled, 2026-12-26]. Whether the limit of 4 a minute says `QuotaExceededError`, too, isn't said → [open], see Task 2 |
| F6 | A report has `data.attributes.last_analysis_stats` with `harmless`, `malicious`, `suspicious`, `undetected`, `timeout`, and `last_analysis_date` in seconds | [verified: reference/url-object, 2026-12-26] |
| F7 | Of 68 vendors on VirusTotal the best still missed 30 % of new phishing pages ([Peng et al. 2019](https://consensus.app/papers/details/w:22a496ae-25b7-4cb9-aad5-c12c6d6478ff/?utm_source=claude_desktop)); its link scanners "commonly disagree with each other" ([Choo et al. 2023](https://consensus.app/papers/details/w:1f925b23-c49f-41a3-ac3a-da6d3a89c50b/?utm_source=claude_desktop)); a threshold steadies the result, and certain engines easily give false alarms, measured on files ([Zhu et al. 2020](https://consensus.app/papers/details/w:15a3d58a-346c-44d6-8423-b9d578099b02/?utm_source=claude_desktop)) | [abstracts read 2026-12-26]. That the threshold is **two** is our choice, not theirs |
| F8 | VirusTotal gives no verdict of its own and doesn't correct its scanners' false alarms | [verified: docs/false-positive, 2026-12-26] |
| F9 | `jsonObject()` in `ServiceApi.kt` refuses an answer with more than 100 brackets. VirusTotal's own example has about 102 with its 80 scanners written out | [code; counted 2026-12-26] → Task 1, or every real report would read as "isn't working" |
| F10 | The shortener reads at most 64 KB of an answer. A report also lists the page's links, headers and trackers, so it can be longer | [code; size is an inference] → 1 MB here |
| F11 | `www.virustotal.com` can't be reached from the sandbox | [measured 2026-12-26] → everything here is built from the documentation; the first real answer is the owner's |
| F12 | The page of a report is `https://www.virustotal.com/gui/url/{SHA-256}`, the key is on `https://www.virustotal.com/gui/my-apikey` | The second [verified: docs/consumption-quotas-handled]; the first [inference] → phone list |
| F13 | A browser never sends the part after `#` to a site, and phishing mails often put the reader's address there | First half: RFC 9110 §4.2.5; second half [from knowledge] → cut before asking |

## Design decisions

- **What is asked about** is `LinkView.actionLink`, the link Open would open: cleaned, and after a trace the page it found. Without `#…` and without a name and password in front of the host: neither changes which page it is, and both can be personal.
- **One number, not two.** "Flag" counts malicious and suspicious together; the verdict looks at them apart.
- **A report raises the verdict by itself,** and doesn't join the rule "two cautions of different families are a danger". Otherwise one scanner's false alarm would turn an honest `http://` page red.
- **No limiter, no counter.** They would be a second truth beside VirusTotal's, wrong as soon as the key is used elsewhere.
- **Nothing is stored.** A result is VirusTotal's opinion of a day; the Library keeps the engine's verdict as before.
- **Own class for the state** (`LinkScan`), not more in `CheckViewModel`, which is near the limit for its size.

## Review focus

1. Tap Look up, then edit the link before the answer comes: the answer isn't shown beside the new link (Task 5).
2. A link with `#my.address@example.com` or `name:password@`: neither leaves the phone (Task 3).
3. Trace after a look-up: the card is empty again when the destination is another page (Task 5).
4. A report without any finished scanner, with a date in the future, with numbers below zero or as text (Task 2).
5. Leave Check during "is scanning…", or turn the phone: turning goes on, leaving stops (Task 5).

## Before building: the plan checked against the code and the documentation, 2026-12-26

1. **The limits can't be told apart by the answer** (Task 2): `QuotaExceededError` is "one of your quotas (minute, daily or monthly)" [verified: reference/errors]. So one `Busy`, without `today`. Task 3's rule stays, in the state that knows the clock: refused again after a full minute's
   rest means the day's questions are used up. A new or replaced key clears it.
2. **`#…` and `name:password@` are cut in `VirusTotal` itself** (Task 2, not 3), by the parser that also reads the host. Whoever calls it, now or later, can't send them.
3. **A key that is refused or can't be read** is said above the button, with **Change key** below, as built in Make (ui-build-plan.md §10.8). In the button's place it would stay after the key was replaced.
4. **What a report means for the verdict** is a rule like the others, so it stands in `:core:url` beside `VerdictScorer`, where the 90 % and the mutation checks apply. `present()` only takes the higher of the two (Task 4).
5. **Tabs stay in memory,** so another tab doesn't stop a waiting scan, as it doesn't stop a trace. Editing, another link, Cancel and leaving the app's screen for good do. Two minutes are the end in any case.
6. **The scan's own answer has no link to the report** in the documentation. Its id seems to hold the report's (`u-…-…`) [inference]; when it doesn't, "See the report" isn't offered.
7. **No card before it is known whether there is a key,** a few milliseconds after the start, so it doesn't open or fold by itself.
8. The words for a warning say the same number as the card: "7 of 80 scanners on VirusTotal flag it."

## Files

| Module | New | Changed |
|---|---|---|
| `:core:model` | `LinkReport.kt` | `ApiKey.kt` (`KeyOwner.VIRUSTOTAL`), `UrlInspection.kt` (`FindingKind.SCANNERS_FLAG_IT`) |
| `:core:network` | `Json.kt` (moved out of `ServiceApi.kt`), `scan/VirusTotal.kt` | `shorten/ServiceApi.kt` |
| `:core:data` | `AskScanners.kt` | |
| `:core:ui` | | `LinkPresentation.kt`, `FindingCopy.kt`, `strings.xml` |
| `:feature:check` | `LinkScan.kt`, `ScanSection.kt` | `CheckViewModel`, `CheckUiState`, `CheckScreen`, `strings.xml` |
| `:feature:settings` | | `KeysScreen.kt` (one `KeyLook`), `strings.xml` |
| `:app` | `di/ScannerModule.kt` | `ShellScreens` (Check opens Keys, as Make does), `AppFlowTest` |

## Tasks

### Task 1: long answers can be read (`:core:network`)

`jsonObject(body)` moves to `Json.kt` and looks at how **deep** the brackets go, not how many there are. Brackets inside a text (`"a{["`, `"\"{"`) don't count.

```kotlin
internal fun jsonObject(body: String, maxDepth: Int = 32): JsonObject?   // null: not an object, or nested deeper
```

- [x] Failing first: an object with 200 small objects side by side is read. Then: 33 levels give null, 32 are read; 100,000 opening brackets give null and don't stop the app; 1,000 brackets inside one text are read; the shorteners' tests stay green.
- **Mutations:** count instead of depth; escaped quotation marks ignored.

### Task 2: ask and read (`:core:model`, `:core:network`)

```kotlin
/** @property flagged malicious and suspicious together. @property scanners those that answered. */
data class LinkReport(val harmful: Int, val suspicious: Int, val scanners: Int, val scannedAt: Instant?, val page: String?) {
    val flagged: Int get() = harmful + suspicious
}
sealed interface ScanAnswer {
    data class Report(val report: LinkReport) : ScanAnswer
    data object NoReport : ScanAnswer
    /** VirusTotal is working on it; ask for [id] again. */
    data class Scanning(val id: String) : ScanAnswer
    data object KeyRefused : ScanAnswer
    data class Busy(val today: Boolean) : ScanAnswer          // today: the day's questions are used up
    data object LinkRefused : ScanAnswer
    data object ServiceDown : ScanAnswer
    data class Unreachable(val timedOut: Boolean) : ScanAnswer
}
interface LinkScanner {
    suspend fun lookUp(link: String, key: ApiKey): ScanAnswer
    suspend fun sendIn(link: String, key: ApiKey): ScanAnswer
    suspend fun progress(id: String, key: ApiKey): ScanAnswer
}
class VirusTotal(client: OkHttpClient, base: HttpUrl = "https://www.virustotal.com/".toHttpUrl()) : LinkScanner
```

| Answer | Reads as |
|---|---|
| 200 with stats and at least one scanner that answered | `Report` |
| 200 from `lookUp` with every count zero; 404 with an `error` object | `NoReport` |
| 200 from `sendIn`; 200 from `progress` with `queued` or `in-progress` | `Scanning` |
| 401 with an `error` object; 403 with one | `KeyRefused` |
| 429 with `QuotaExceededError`, `TooManyRequestsError`, or none | `Busy(today = false)`. Because the documentation doesn't say which code the minute's limit has (F5), the day counts as used up only when `lookUp` gets `QuotaExceededError` again more than a minute after the first (Task 3) |
| 400 with an `error` object | `LinkRefused` |
| 401, 403, 404 as a web page; 5xx; a redirect; anything else | `ServiceDown` |

An id is only used when it is made of `A–Z a–z 0–9 _ - =` and at most 200 long; `page` only from a `data.id` of 64 hex digits. Counts below zero or not a number make it `ServiceDown`; a date in the future becomes none.

- [x] Recorded answers from the documentation for each row, among them a report with 95 scanners written out (F9). Requests compared whole: address, header, body, and `x-apikey` nowhere else.
- [x] Base64: links with letters outside ASCII, with `?` and `>` (which give `_` and `-`), lengths that would need no, one and two `=`.
- [x] A redirect isn't followed. 1 MB of answer is read, not more.
- [x] Property test: whatever text comes back, `lookUp` never throws.
- **Mutations:** `timeout` counted as a scanner; the ordinary base64 alphabet; 404 page as `NoReport`; key in the address.

### Task 3: the key, the link, the wait (`:core:data`)

```kotlin
sealed interface ScanStep {
    data object Asking : ScanStep
    data object Scanning : ScanStep
    data object NotReady : ScanStep                            // two minutes are over
    data object KeyUnreadable : ScanStep
    data class Answered(val answer: ScanAnswer) : ScanStep
}
class AskScanners(scanner: LinkScanner, readKey: suspend (KeyOwner) -> StoredKey, clock: Clock) {
    fun lookUp(link: String): Flow<ScanStep>                   // Asking, then the answer
    fun haveScanned(link: String): Flow<ScanStep>              // Scanning, then an answer every 20 s, at most 6
}
internal fun String.asAsked(): String                          // without #… and name:password@
```

With 20 seconds between them it is never more than 4 questions in any minute, the look-up before it included (0, sent in at 5, then 25, 45, 65 s). A `Busy` or `Unreachable` while waiting isn't the end: the next question comes as planned.

- [x] Tests with a counting scanner and test time: focus 2; no key or an unreadable one asks nobody; cancelling the flow stops the questions; never more than 4 in any 60 seconds, checked over the whole two minutes; `NotReady` after 6.
- [x] `Busy(today)`: the second `QuotaExceededError` after more than a minute is the day's; at midnight UTC it starts anew.
- **Mutations:** interval 10 s; the unread key as none; `asAsked` without the password part.

### Task 4: what a report means (`:core:ui`, `:core:model`)

`present(inspection, assessment, report: LinkReport? = null)`: with `harmful ≥ 2` a `DANGER` finding, else with `flagged ≥ 1` a `CAUTION` one, else nothing; the verdict is the higher of the two. Evidence "7/80", split for the words of §11.4.

- [x] Table test: every verdict against none, one suspicious, one harmful, two harmful. None of them ever lowers it; "Can't tell yet" with a clean report stays; a private address stays Careful.
- [x] A link with plain HTTP and one harmful vote is Careful, not Danger.
- [x] `open` is Open anyway as soon as the verdict is Careful or worse.
- **Mutations:** `≥ 2` to `≥ 1`; `max` to the report's own; zero of 80 as a reason.

### Task 5: the card (`:feature:check`)

`LinkScan(ask, apiKeys)` holds `ScanUi(link, step, hasKey)`; the view model gives it the link after every check and trace, and shows a step only when its link is the one on the card. Events: `LookUp`, `HaveScanned`, `ScanCancelled`.

- [x] **Checklist for this position**, from the reference `TraceSection`: `FoldCard`, title "VirusTotal"; content `Column` with `Spacing.s` and `end = Spacing.s`; tonal `PixelButton`; Cancel outlined; text `bodyMedium`, quiet text `bodySmall` in `onSurfaceVariant`; words `QuietAction` in a `FlowRow` with `Spacing.xl`. **Not to copy:** the first-time dialog, the 12 dp squares, the proxy note.
- [x] Compose tests for every row of §11.4 and for focus 1, 3 and 5; a double tap asks once; Add key opens Keys and Back returns with the link; the card opens when a key was added.
- [x] Screenshots of §11.7, opened, keys measured. `CheckScreenshotTest`'s existing pictures change by one folded line only.

### Task 6: page Keys (`:feature:settings`, `:app`)

- [x] `KeyOwner.VIRUSTOTAL` with its `KeyLook`; "Get a key" opens `https://www.virustotal.com/gui/my-apikey`. Screenshots with four cards; the row in Settings.
- [x] `ShortenerId` never uses that owner: a test over all entries.

### Task 7: the end of the milestone

- [x] `AppFlowTest`: add a key from Check, look a link up against a made-up server, see Danger and the reason, trace, see the card empty; the key in no file and in no request but that one.
- [x] Gate, emulators, a fresh read-only review, findings checked and fixed.
- [x] CHANGELOG with phone list; roadmap, handoff, next-steps, architecture §3, url-safety-engine §5, licences unchanged, store text checked.

**What only the owner can check:** a real key and real answers (F11), whether the page of a report opens (F12), how long a scan takes, which of the two limits VirusTotal names (F5).

**Size:** about the network half of M5b. Seven commits, one session.

## As built, 2026-12-26

All seven tasks, and three commits with what two reviews and the mutation checks found.

**Different from the tasks above:**

| Plan | Built | Why |
|---|---|---|
| `Busy(today)` | `Busy(usedUp)`; `LinkScan` works out whether it is the day | The answer doesn't say which limit it was (*Before building* 1) |
| `asAsked()` in `:core:data` | `VirusTotal` cuts `#…`, name and password itself | *Before building* 2 |
| 400 is always `LinkRefused` | 400 `NotAvailableYet` is `ServiceDown` | It says nothing against the link [verified: reference/errors] |
| A look at the clock in `AskScanners` | In `LinkScan`, as in the shortener's `ServiceChoice` | The rest belongs to the key, not to one question |
| "You're offline." | "We couldn't reach virustotal.com. Check your connection.", the shortener's sentence | The app can't tell "offline" from "their server is unreachable" |
| `CheckViewModel` as it was | The engine's part moved to `OfflineCheck` | The view model was at the limit for its size |
| The test of the whole app empties the card by a trace | By "Put back"; the traces are tested in the view model | The made-up internet answers every server alike, so it can't play a short link and VirusTotal at once |
| Nothing said | **Scan again keeps the report of before,** and its verdict, until there is a new one | Otherwise a danger would turn green for up to two minutes |
| Nothing said | Cancel, and a rest, bring back the last answer about the link | Otherwise "Have it scanned" would cost another look-up first |
| "The card is empty after a trace" | Each link of a check keeps its answer: traced again, the card shows the one about the link it stands for | Otherwise a second trace would forget a danger |
| The Check pictures of before change by a folded line | They stay as they are; the card has pictures of its own | There the keys haven't been read yet, so no card |

**What the independent review found** (a fresh, read-only reviewer; no hole in privacy or security; every finding was traced in the code before it was fixed, and has a test):

1. **Traced again during a scan** (a page that answers 403 can be): the scan went on out of sight, and the key did nothing for up to two minutes. Now a trace that leads the card to another link stops the question.
2. **The end of the day was guessed wrongly on the next day:** the first refusal after midnight UTC closed the card for that day, too. Now only a refusal on the same day counts, and any answer in between proves that there were questions left.
3. **A scan that found nothing** took away the report of before, and "Danger" with it. "Nothing found" is about the scan, not the link: now "isn't ready yet".
4. **A flagged short link became "No warnings found" after a trace** to a harmless page. That is what a phishing link that hides from machines looks like. The card is empty after such a trace, as planned, but the scanners' word on the link as found still counts: "Scanners flag the link you checked".
5. Smaller: the card could blink out for a moment after some time in another tab; a new key during a scan left the old one in use; another service's key ended the rest; "Have it scanned" was gone after Cancel; a link that the trace found in the home network still had the card; no test for what TalkBack is told.

**A second look, at the fixes only,** by another fresh reviewer: six of ten sound as they were, and four smaller faults, two of them made by the fixes. Tracing again dropped what was known about the page behind the link; "Check your connection" came back after "Too many questions"; a link into the home network had the
card again while it was traced once more; one scanner was called "scanners". All fixed, each with a test.

**Checked how:** each task's tests before the next; 58 deliberate faults, 18 of them in the network class. Numbers, screenshots and what isn't verified: [CHANGELOG](../../../CHANGELOG.md).

**Still open, for the owner's phone and key:** F5 (which code the minute's limit has), F11, F12, the form of a scan's id, whether TalkBack says a line that just appeared.
