# M1b Check Screen and Redirect Tracer Implementation Plan

> Steps use checkbox (`- [ ]`) syntax for tracking. Build each task test-first, gate it, commit it.

**Status:** all tasks done (2026-12-20); each checkbox was checked against the code in the
[completion check](../../reviews/2026-12-21-m1b-completion-check.md), which also lists what changed from
this plan.

**Goal:** The first real screen. Paste, share or select text and see at once whether its link is okay
to open, where it really goes and what was cleaned out; trace redirects on request; open the link in
the user's real browser.

**Architecture:** The tracer's logic (hop loop, refresh parsing, outcome rules, trace verdict) is pure
Kotlin in `:core:url/trace`, behind a small `HopFetcher` interface. `:core:network` (JVM library)
implements `HopFetcher` with OkHttp and a guarded DNS. `:core:datastore` (JVM library, DataStore
Preferences core) stores the one setting M1b needs. `:core:ui` (Android library) holds `UrlText` and the
verdict card, shared with the scanner in M2. `:feature:check` holds the screen and its ViewModel.
`:app` routes intents, wires Hilt and hands links to a real browser.

**Tech stack:** as M0/M1a, plus androidx.browser 1.10.0, DataStore Preferences core 1.3.0,
hilt-lifecycle-viewmodel-compose 1.4.0, kotlinx-coroutines-test 1.11.0, Turbine 1.2.1,
`mockwebserver3` 5.5.1 (tests). All Apache-2.0.

**Specs:** [ui-build-plan.md §4](../../design/ui-build-plan.md) (the screen, written first),
[url-safety-engine.md §4 and §6](../../design/url-safety-engine.md) (tracer, verdicts),
[architecture.md §4.2](../../design/architecture.md) (entry points, browser hand-off),
[03-requirements.md](../../research/03-requirements.md) SE-1 to SE-6, PR-2, PR-3,
[plan review M1b–M8](../../reviews/2026-12-20-plan-review-m1b-m8.md).

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | OkHttp 5.5.1 calls `Dns.lookup` only for names: a host that is already an IP literal is connected with `InetAddress.getByName` directly, so a DNS-only guard misses `http://192.168.1.1`. | [code: okhttp `RouteSelector.kt`, tag parent-5.5.1] |
| F2 | Through a SOCKS proxy OkHttp passes the unresolved name; through an HTTP proxy it resolves only the proxy's address. Either way the target's addresses are never seen by our `Dns`. | [code: same file] |
| F3 | On Android, OkHttp 5 reads the Public Suffix List from its AAR's assets, using a context set by an androidx.startup initializer it merges into the manifest; without it `topPrivateDomain()` throws. `OkHttp.initialize(context)` is public for tests. | [code: okhttp-android 5.5.1 AAR: manifest, `AssetPublicSuffixList`, `OkHttp.class`] |
| F4 | Android 17 blocks connections to local-network addresses for apps targeting 37 without the runtime `ACCESS_LOCAL_NETWORK` permission. | [verified: developer.android.com, Local network permission] |
| F5 | Redirect codes 301, 302, 303, 307, 308 carry `Location`; 300, 304, 305 and 306 are not redirects to follow. | [verified: RFC 9110 §15.4] |
| F6 | `<meta http-equiv="refresh">` and the `Refresh` header use one algorithm: digits and dots for the time, then `;` or `,`, optional `URL` (any case), optional `=`, optional quote; failure or `javascript:` means no refresh. | [verified: WHATWG HTML source, "shared declarative refresh steps"] |
| F7 | Android 12+ sends a generic web link to the default browser unless the app is approved for the domain, so the `VIEW` entry serves users who make URL Toolbox their default browser. | [verified: developer.android.com, Android 12 behaviour changes] |
| F8 | Listing browsers needs `<queries>` with `VIEW` + `BROWSABLE` + `https`; that also covers finding Custom Tabs support. Opening a link needs none. | [verified: developer.android.com, package visibility use cases] |
| F9 | `PROCESS_TEXT` gives the selection in `EXTRA_PROCESS_TEXT` (`CharSequence`) and takes replacement text back in the same extra; `EXTRA_PROCESS_TEXT_READONLY` says whether replacing is allowed. | [verified: AOSP `Intent.java`] |
| F10 | androidx.browser 1.10.0, datastore-preferences 1.3.0 and mockwebserver3 5.5.1 exist on Google Maven / Maven Central. | [measured: maven-metadata.xml, 2026-12-20] |
| F11 | A trace hop's URL is a full absolute link, so `UrlInspector.inspectOffline(hopUrl)` analyses it; no second engine entry is needed (corrects plan review P11). | [code: `UrlExtractor` returns a lone URL unchanged] [inference] |
| F12 | `MockWebServer` serves on loopback, which the production guard refuses, so the address policy is injected and tests map fake host names to the server. | [inference] |

## Decisions

- **Tracer logic lives in `:core:url`, transport in `:core:network`** (url-safety-engine.md header already
  says so): the hop loop, refresh parsing and verdict are pure and tested with a fake fetcher in
  milliseconds; only the OkHttp adapter needs MockWebServer.
- **Three layers stop private addresses:** a literal-host check before each hop (F1), a guarded `Dns` on
  resolved addresses, and Android 17's own block (F4). We never ask for `ACCESS_LOCAL_NETWORK`.
- **`:core:network` and `:core:datastore` are JVM libraries:** OkHttp and DataStore Preferences core run on
  the JVM, so their tests need no Robolectric. Hilt modules that need a `Context` live in `:app`.
  `:core:datastore` becomes an Android library in M5 when it needs the Keystore.
- **`CheckKey` stays a `data object`** so tab selection keeps working; shared text reaches the screen
  through a `PendingCheckInput` that the ViewModel takes once (built `@ActivityRetainedScoped`, not
  `@Singleton`, after the code review). Intents are routed only when
  the activity is first created or gets `onNewIntent`, so a rotation doesn't re-run them.
- **Buttons carry words, not icons** (Open, Copy, Share): clearer, accessible, and no generic icon set to
  bundle. New pixel icons only where an icon is the content: verdict glyphs, the field's clear button.
- **"Put back"** re-cleans the original link keeping the named parameters, instead of editing the cleaned
  string, so encoding and order stay exactly as written (M1a's cleaning rule).

## Global constraints

- No URL or key in logs. Strings in resources. Spacing, colours and type from `:core:designsystem`.
- Tracer limits: 10 hops; 5 s connect, 5 s read per hop; 20 s for the whole trace; 64 KB read for
  refresh sniffing; no cookies, no `Referer`, no cache, generic User-Agent, `Accept-Language: en`.
- Only `http`/`https` is ever fetched or opened (SE-1). Nothing is contacted before the user taps Trace
  and, the first time, confirms the note (PR-2, PR-3).
- `:core:url` keeps ≥ 90 % line coverage; `:core:network` gets the same Kover gate.
- Mutation-check each rule class after its task and record the mutations in the CHANGELOG entry.

## Review focus

1. A hop that resolves to a private address, written as a literal, a name or a decimal number, is never
   contacted (Tasks 2, 5).
2. Every row of the hop-outcome table ends with the right result and message (Task 4).
3. A refresh parser fed hostile HTML (64 KB of attributes, unclosed quotes, `javascript:`) neither
   throws nor follows (Task 3).
4. Leaving the screen cancels a running trace; nothing is fetched after cancellation (Tasks 5, 10).
5. Open never resolves back to URL Toolbox, even when it's the default browser (Task 11).

---

### Task 1: Tracer findings and the traced verdict

**Files:** `core/model/.../UrlInspection.kt`; `core/url/.../VerdictScorer.kt`; tests.

- Add `FindingKind.HTTPS_DOWNGRADE`, `TLS_PROBLEM`, `TOO_MANY_REDIRECTS`, `REDIRECT_LOOP`.
- `VerdictScorer`: `HTTPS_DOWNGRADE` and `TLS_PROBLEM` join the transport family. New parameter
  `tracedClean: Boolean = false`: SAFE only when tracedClean, https, and no caution or danger.
- [x] Tests first: SAFE needs all three conditions (three negative cases); downgrade alone is CAUTION;
  downgrade plus a lookalike is DANGER; downgrade plus plain http stays CAUTION (one family).
- [x] Mutation: drop the https condition; drop the family entry.

### Task 2: Public address policy in `:core:url`

**Files:** `core/url/.../net/AddressPolicy.kt` (public), uses `analyze/HostIp.kt`.

```kotlin
fun interface AddressPolicy { fun allows(address: InetAddress): Boolean }
object PublicAddressesOnly : AddressPolicy        // refuses everything HostIp.isPrivate() refuses
fun hostIsBlockedLiteral(host: String, policy: AddressPolicy): Boolean  // WHATWG IP forms, no DNS
```
- [x] Tests first: loopback, RFC 1918, CGNAT, link-local, multicast, IPv4-mapped and NAT64 refused;
  `8.8.8.8` and `2606:4700::1111` allowed; `0x7f.1`, `2130706433` blocked as literals; names return
  false (they're checked after DNS).

### Task 3: Refresh parser

**Files:** `core/url/.../trace/RefreshParser.kt`; test.

```kotlin
object RefreshParser {
    fun parse(content: String, base: String): String?          // F6; null = no refresh
    fun findMetaRefresh(html: String, base: String): String?   // first <meta http-equiv="refresh">
}
```
- [x] Tests first, one per algorithm step: `0;url=/a`, `5, URL='b'`, `0;URL = "c"`, `.5;url=d`, `url=x`
  (no time → null), `1x;url=y` (bad separator → null), `0` (no URL → null), unclosed quote, relative
  and absolute targets, `javascript:` → null, attribute order and case in the `<meta>` tag, 64 KB of
  junk.
- [x] Property test: never throws on arbitrary strings.

### Task 4: The hop loop and the trace verdict

**Files:** `core/url/.../trace/RedirectTracer.kt`, `Hop.kt`, `TraceResult.kt`; tests with a fake fetcher.

```kotlin
interface HopFetcher { suspend fun fetch(url: String): HopResponse }
sealed interface HopResponse {
    data class Answer(val status: Int, val location: String?, val refresh: String?, val htmlHead: String?) : HopResponse
    data object TlsFailure : HopResponse
    data object Blocked : HopResponse            // resolved to a refused address (F1, F2)
    data class Failed(val reason: FailReason) : HopResponse   // DNS, timeout, offline, other
}
class RedirectTracer(private val fetcher: HopFetcher, private val policy: AddressPolicy, private val maxHops: Int = 10) {
    fun trace(start: String): Flow<TraceEvent>   // HopStarted(host), HopDone(hop), Finished(result)
}
```
- Outcome rules exactly as the table in url-safety-engine.md §4; relative `Location` resolved against
  the hop URL; a fragment carries over when `Location` has none; loop = a URL seen before; downgrade =
  https hop followed by http.
- `TraceResult.assess(inspector)`: inspects every hop, adds tracer findings, scores the destination with
  `tracedClean` when every hop is https and clean.
- [x] Tests first: one per outcome row; relative and protocol-relative `Location`; fragment carry-over;
  the 10-hop cap; a two-URL loop; `intent:` `Location` stops; cancellation stops before the next fetch;
  a private literal in hop 3 is never fetched.
- [x] Mutation: off-by-one on the cap; loop detection off; downgrade check reversed.

### Task 5: `:core:network`, the OkHttp fetcher

**Files:** new module `core/network` (JVM); `OkHttpHopFetcher.kt`, `GuardedDns.kt`, `TracerHttpClient.kt`;
MockWebServer tests.

- Client: `followRedirects(false)`, `followSslRedirects(false)`, `CookieJar.NO_COOKIES`, no cache,
  connect and read 5 s, `callTimeout` per hop; an interceptor strips `Referer` and sets the User-Agent.
- HEAD first. One GET with `Range: bytes=0-65535` follows when HEAD answers 403, 405 or 501, or answers
  2xx with an HTML content type (a HEAD has no body, and a refresh can only be seen in the body or the
  `Refresh` header). At most 64 KB of an HTML body is read, for `RefreshParser`.
- `GuardedDns(system, policy)`: resolves, then throws `BlockedAddressException` if any address is
  refused (all, not just some: a mixed answer is refused). The fetcher maps it to `Blocked`; TLS errors
  (`SSLPeerUnverifiedException`, `SSLHandshakeException`) to `TlsFailure`.
- Proxy: honoured; when the system has one, `TraceResult` records `viaProxy = true` for the UI note (F2).
- [x] Contract tests (fake DNS maps names to the MockWebServer, test policy allows loopback):
  301/302/303/307/308 chains; relative `Location`; HEAD 405 then GET; meta refresh within 64 KB and not
  beyond; `Refresh` header; no `Cookie` or `Referer` sent; a 6 s response times out; the guard refuses a
  name that resolves to 10.0.0.1 with the production policy.

### Task 6: Put back

**Files:** `core/url/.../clean/UrlCleaner.kt`, `UrlInspector.kt`; tests.

- `inspectOffline(input, keep: Set<String> = emptySet())`: parameters named in `keep` are not removed.
- [x] Tests first: keeping `utm_source` leaves it in place with its original encoding and order; keep
  doesn't affect unwrapping; an unknown name changes nothing.

### Task 7: `:core:datastore`

**Files:** new module `core/datastore` (JVM); `SettingsRepository.kt`; test with a temp file.

```kotlin
class SettingsRepository(private val store: DataStore<Preferences>) {
    val tracerNoteSeen: Flow<Boolean>
    suspend fun markTracerNoteSeen()
}
```
- [x] Tests first: default false; true after marking; survives a new repository on the same file.

### Task 8: Design system additions

**Files:** `core/designsystem/.../icon/PixelIcons.kt` (Close, VerdictInfo, VerdictCaution, VerdictDanger),
`.../art/PixelArt.kt` and `Linky.kt` (two-colour 24 × 24 sprites: happy, squint, alarmed, sleepy).

- [x] Tests first: every grid is 24 × 24 (sprites) or 16 × 16 (icons), only known characters; the four
  poses share the body rows. Screenshot sheet of the icons and poses at 48 dp and 96 dp, light and
  dark, opened and looked at.
- [x] Rename the swatch sheet's "Looks safe" chip to "Looks okay"; re-record and look.

### Task 9: `:core:ui`

**Files:** new module `core/ui` (Android, Compose); `UrlText.kt` (+ pure `urlDisplayString()`),
`VerdictCard.kt`.

- [x] Tests first for `urlDisplayString`: word joiners inside the registrable domain only; break
  opportunities after `/ ? & = #`; each hidden code point becomes a visible token; the real link is
  returned untouched for Copy.
- [x] Screenshots: the card for each verdict, light and dark, a long link at font scale 2.0 (the domain
  must stay on one line), opened and looked at.

### Task 10: `:feature:check`

**Files:** new module `feature/check` (Android, Compose, Hilt); `CheckUiState.kt`, `CheckViewModel.kt`,
`CheckScreen.kt`, `FindingText.kt` (finding → string resources), `PendingCheckInput.kt`, strings.

- ViewModel: input → `debounce(150)` → inspect on the injected default dispatcher → state. The engine is
  injected as `dagger.Lazy<UrlInspector>` and first touched on that dispatcher, because building it loads
  the bundled rules and Hilt would otherwise build it on the main thread when the ViewModel is created; Trace →
  first-time note (DataStore) → tracer flow in `viewModelScope`, cancelled with the screen; Put back
  updates `keep`.
- [x] ViewModel tests (Turbine, fakes, test dispatcher): every state row in ui-build-plan.md §4.4; the
  note shows once; Cancel contacts nothing; cancelling a trace stops it.
- [x] Compose tests (Robolectric, `OkHttp.initialize` in setup, F3): typing shows a verdict; Paste fills
  the field; Copy copies the cleaned link; Put back restores one part; dangerous schemes have no Open.
- [x] Screenshots per ui-build-plan.md §4.11, every one opened and looked at.

### Task 11: `:app` wiring

**Files:** `app/.../entry/EntryRouter.kt` (pure), `BrowserPicker.kt` (pure), `BrowserLauncher.kt`,
`CleanTextActivity.kt`, Hilt modules, manifest, shell.

- Manifest: `SEND text/plain` and `VIEW http/https BROWSABLE` on `MainActivity`; two `PROCESS_TEXT`
  activity-aliases ("Check link" → `MainActivity`, "Clean link" → `CleanTextActivity`, no UI); `<queries>`
  per F8. No new permission; the androidx.startup provider stays (F3).
- `EntryRouter`: intent shape → `EntryRequest` (CheckText, CleanText, None); `BrowserPicker`: candidates,
  own package, default → choice (CustomTab(pkg), View(pkg), Chooser(list), None).
- [x] Tests first for both rule classes, including "only URL Toolbox is a browser" → None and a
  read-only `PROCESS_TEXT` Clean → opens Check.
- [x] Shell test: the Check tab shows the real screen; a shared text lands on Check.

### Task 12: Gate, review, docs

- [x] Gate; read the evidence (test counts, lint categories, APK sizes against the M1a entry, check_apk
  permissions still INTERNET only).
- [x] Re-read the whole diff adversarially (testing.md layer 8); a fresh read-only reviewer for M1b;
  check each finding before acting.
- [x] Docs: url-safety-engine.md §3.1/§4 as built, architecture.md modules, libraries.md, CLAUDE.md
  phase, handoff.md state, next-steps.md, CHANGELOG entry with the phone-test list from
  ui-build-plan.md §4.11.
