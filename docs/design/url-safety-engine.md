# URL safety engine: cleaning, unshortening and lookalike detection

**Date:** 2026-12-19 · **Status:** Accepted (owner, 2026-12-19) · **Module:** `:core:url` (pure Kotlin) + `:core:network` (tracer transport)

This is the heart of features 4 and 5. It is designed as a pipeline of small, independently
testable checks (the idea comes from URLCheck's modules) whose outputs are merged into one
verdict the user can understand at a glance.

## 1. Pipeline

```
input text
  │
  ├─ 1. Extract      find URL(s) in text; normalise whitespace; strip surrounding punctuation
  ├─ 2. Parse        RFC 3986 parse (OkHttp HttpUrl for http/https; manual for other schemes)
  ├─ 3. Unwrap       offline redirect unwrapping (google.com/url?q=, l.facebook.com/l.php?u=,
  │                  t.umblr, base64 / double-encoded targets) — ClearURLs "redirections" + own rules
  ├─ 4. Clean        remove tracking params (ClearURLs rules + own overrides) → diff
  ├─ 5. Analyse      offline signals on the (cleaned) URL → findings
  ├─ 6. Trace        (network, on demand) follow redirect chain; run steps 3–5 on every hop
  ├─ 7. Reputation   (network, on demand, BYOK) VirusTotal lookup of the final URL
  └─ 8. Verdict      merge findings → Safe / Caution / Danger + ordered reasons
```

Steps 1–5 and 8 run offline in well under 10 ms and power the instant result sheet after a scan.
Steps 6–7 are user-triggered (or enabled by an explicit setting).

All public types live in `:core:url`:

```kotlin
data class UrlInspection(
    val original: String,
    val cleaned: String,
    val removedParams: List<RemovedParam>,
    val hops: List<Hop>,              // empty until traced
    val findings: List<Finding>,
    val verdict: Verdict,
)

data class Finding(val kind: FindingKind, val severity: Severity, val evidence: String)
enum class Severity { INFO, CAUTION, DANGER }
enum class Verdict { SAFE, LOOKS_OKAY, CAUTION, DANGER }
```

## 2. Cleaning (feature 4)

- **Rules format:** ClearURLs JSON (`providers{ urlPattern, completeProvider, rules[], rawRules[],
  referralMarketing[], exceptions[], redirections[], forceRedirection }`). Snapshot read on
  2026-12-19: 206 providers, 734 rules, 65 redirections; LGPL-3.0.
- **Bundled snapshot** in `assets/rules/clearurls.min.json` with its SHA-256; compiled once into
  an in-memory index (regex patterns precompiled lazily per provider on first match) to keep
  start-up cheap.
- **Own overrides** (`assets/rules/urltoolbox.json`, same format) for gaps and fixes, merged
  after upstream; user rules merged last (later milestone).
- **Referral marketing** params (e.g. Amazon `tag`) are a separate toggle, default *remove*.
- **Optional updates** (off by default; M9, after 1.0, if the owner wants them, decisions log Q21): user taps "Update rules" or enables monthly updates →
  WorkManager job, constraints `UNMETERED` + `BATTERY_NOT_LOW`, downloads from the configured
  mirror (default `https://rules2.clearurls.xyz/data.minify.json`), verifies against the published
  hash file, validates JSON, swaps atomically, keeps the bundled copy as fallback.
- **Auto-clean on scan** setting (default on, since it is offline). Diff is always shown so the
  user can restore a removed parameter in one tap.
- **Never** clean inside the path or fragment unless a rule says so; preserve parameter order and
  encoding of untouched params.

## 3. Offline analysis signals (feature 5)

| Kind | Severity | Detection |
|---|---|---|
| `NON_HTTP_SCHEME` | DANGER for `javascript:`/`data:`/`file:`/`intent:`; INFO for `tel:`, `mailto:` etc. | scheme check |
| `PLAIN_HTTP` | CAUTION | scheme == `http` |
| `USERINFO_DECEPTION` | DANGER | `user[:pass]@` present (e.g. `https://paypal.com@evil.tld`) |
| `IP_LITERAL_HOST` | CAUTION | IPv4/IPv6 literal, incl. decimal/hex/octal forms (`http://3232235777`) |
| `PRIVATE_ADDRESS` | CAUTION | RFC1918, loopback, link-local, CGNAT, `.local` |
| `NON_STANDARD_PORT` | INFO | port not 80/443 |
| `PUNYCODE_HOST` | CAUTION | any label starts `xn--`; show Unicode and ASCII forms side by side |
| `MIXED_SCRIPT_LABEL` | DANGER | a single label mixes scripts (Latin + Cyrillic/Greek…) — `Character.UnicodeScript`, with UTS #39 "highly restrictive" allowances for CJK combos |
| `CONFUSABLE_LOOKALIKE` | DANGER | UTS #39 *skeleton* of the registrable domain equals the skeleton of a known popular domain but the domain differs (`раураl.com` → `paypal.com`) |
| `TYPOSQUAT` | CAUTION→DANGER | Damerau–Levenshtein distance ≤ 1 (len ≤ 8) or ≤ 2 (longer) to a known popular domain's label; also `rn`↔`m`, `vv`↔`w`, `0`↔`o`, `1`↔`l` substitutions, hyphen/added-word variants (`paypal-login.com`) |
| `BRAND_IN_SUBDOMAIN` | DANGER | a popular brand label appears left of a different registrable domain (`paypal.com.account-verify.xyz`) |
| `INVISIBLE_OR_BIDI_CHARS` | DANGER | U+200B–U+200F, U+202A–U+202E, U+2066–U+2069, U+FEFF anywhere in the URL |
| `ENCODED_HOST_OR_PATH_TRICKS` | CAUTION | percent-encoded host bytes, `%2F`/`%5C` in authority, double encoding in the path (after `?` and `#` it is how a link inside a link is written), backslashes |
| `EXCESSIVE_SUBDOMAINS` / `VERY_LONG_URL` | INFO | > 4 labels; > 200 chars |
| `KNOWN_SHORTENER` | INFO | host in bundled shortener list → suggests "Trace" |
| `HOSTS_LIST_MATCH` | DANGER | (later, opt-in) host in a downloaded hosts/blocklist |

Supporting data (all bundled, all offline):
- **Public Suffix List** via OkHttp's `HttpUrl.topPrivateDomain()` → registrable domain.
- **IDN** via `java.net.IDN` (`toASCII`/`toUnicode`) — no ICU4J (≈13 MB) needed.
- **Confusables:** a generated, trimmed table from Unicode's `confusables.txt` (Unicode License v3)
  covering Latin-lookalike characters, compiled at build time into a compact `Map<Int, String>`.
  Android's `android.icu` does not document `SpoofChecker`, so we implement the UTS #39 skeleton
  algorithm ourselves (NFD → map → NFD), which is small and fully testable.
- **Brand list (brand-centric, review finding R6):** curated `assets/brands.json`, one entry per
  often-phished brand (~500: banks, payments, email, social, shopping, government portals, crypto
  exchanges) with its **official registrable domains**, e.g.
  `{"brand":"amazon","domains":["amazon.com","amazon.co.uk","amazon.de",…]}`. A domain that is on a
  brand's official list is never flagged as a lookalike of that brand; `amazon.de` is not a typo of
  `amazon.com`, but `amaz0n.com` is. Skeletons are precomputed at build time. Coverage: global brands
  plus common banks/payment services; regional additions later (decisions log Q5).
- **Known shorteners list:** curated (~150 hosts) for the INFO hint and tracer prioritisation.

### 3.1 As built in M1a (2026-12-20)

What the code does where it differs from or sharpens the table above. Numbers are in
[CHANGELOG.md](../../CHANGELOG.md); code is in `core/url`.

| Area | As built | Why |
|---|---|---|
| Scheme-less text | Counts as a link only if its last label is a real TLD from the PSL's ICANN section (`lists/tlds.txt`, `scripts/gen_tlds.py`), or it is an IP | The PSL's default rule treats unknown endings as suffixes, so `notes.txt` would otherwise be a link **[measured]** |
| Hidden characters | The four ranges above plus U+00AD (soft hyphen) and U+2060–U+2064; checked on the link **as written**, because cleaning canonicalises the host and drops them | They are invisible too; a test showed the cleaned link loses them **[measured]** |
| Private addresses | Also `*.localhost` (RFC 6761), `*.lan`, `*.home.arpa` (RFC 8375), `*.internal`; 0.0.0.0/8, 198.18.0.0/15 (benchmarking), multicast and broadcast; IPv6 site-local and multicast; IPv4-mapped, IPv4-compatible and NAT64 (`64:ff9b::/96`) IPv6 judged by the IPv4 address they carry | Reach the same machine or network, or no ordinary public host (review fixes, 2026-12-20) |
| IP hosts | Read as the WHATWG URL parser does (hex, octal, fewer than four parts), never by DNS | Browsers open `0x7f.1` as 127.0.0.1 |
| Confusables | Unicode 17.0.0 maps `1`→`l`, `0`→`O`, `m`→`rn`, so `paypa1`, `g00gle`, `rnicrosoft` are CONFUSABLE_LOOKALIKE, not TYPOSQUAT; a skeleton is a comparison key (`example` → `exarnple`) | Measured from the generated table |
| Typosquat | Only for brand names of 6+ letters: 1 edit (6–8 letters) or 2 (9+), after mapping rn, vv, 0, 1. Exact name on another domain (`paypal.xyz`) is TYPOSQUAT CAUTION | 4–5 letter names gave false alarms on honest words (`easy` vs etsy, `temp` vs temu) **[measured]** |
| Word brands | Brands that are ordinary words (apple, booking, target…) are marked `"word": true` in `brands.json`: matched by look-alike characters, or with a login-style word (`apple-support`) or their own domain spelled out (`apple.com.evil.top`) | `apply.com`, `cooking.com`, `apple-pie-recipes.com` stay quiet |
| One brand finding | Only the closest brand is reported (strongest kind, then fewest edits) | `paypa1` imitates paypal, not paypay |
| Brand list | 203 brands, 928 official domains since M1c (386 in M1a); sources in [libraries.md](libraries.md) | Grown with the corpus and real sites |
| Short names | Brand names under 4 letters (dhl, ups, irs) count only beside a phishing word (`dhl-parcel.com`, `ups-delivery.top`) | On their own they are parts of too many honest names. *Until 2026-12-28 this row said they were skipped; the code has done better since M1c* |
| Non-web links | `javascript:`, `vbscript:`, `data:`, `file:`, `intent:`, `content:`, `blob:` are DANGER; other schemes (`mailto:`, `WIFI:`, `tel:`) are INFO with verdict LOOKS_OKAY | A Wi-Fi or contact code shouldn't read as "be careful"; the UI shows type-specific cards |
| Cleaning | Untouched parameters keep their order and encoding (ClearURLs re-encodes them); redirect targets are unwrapped only when they are web links, at most 5 times | Shows the reader their own link minus the trackers; a `javascript:` target stays inside its wrapper |
| Redirect decoding | A target is decoded once, and again only while it isn't yet a web link (at most 5 times); the first decode that reads as a web link is the destination | A redirector decodes a query value once; decoding further turned `paypal.com%25%32%46@evil.com` (a link to evil.com) into `paypal.com/@evil.com` **[measured]** |
| Unreadable redirect | A redirect rule that matches but whose target never becomes a web link (`//host`, `javascript:`, broken) adds UNREADABLE_REDIRECT (CAUTION) with the decoded target | Otherwise only the trusted wrapper (google.com) was judged, and the answer was "looks okay" |
| Failures | `inspectOffline` never throws: any RuntimeException or StackOverflowError (third-party rules run on `java.util.regex`) gives CHECK_INCOMPLETE (CAUTION) | Input comes from QR codes and other apps; a crash is worse than "be careful". 2,000 hostile inputs in a property test never reached the guard |
| Character checks | Run on the link as written and, when unwrapped, on the destination; one finding per kind | Hidden characters only survive in the original; an unwrapped destination can carry its own encoding tricks |
| Punycode decoding | `java.net.IDN.toUnicode` (IDNA2003, with unassigned code points allowed). A label that fails its round-trip check stays `xn--…`, so only PUNYCODE_HOST (CAUTION) fires and the script and confusable checks see ASCII | Known gap from the review; the common homograph scripts (Cyrillic, Greek) decode. A UTS 46 decoder is a later option |
| Device logins (M7a) | `DEVICE_LOGIN`, CAUTION: `tg://login?token=` (and `tg:login?…`), `sgnl://linkdevice?`, `wa.me/settings/linked_devices`, `discord.com/ra/…`, `s.team/q/…` | Whoever gets you to open theirs is in your account. No web link needed: the card says "Careful" for an app link, too |
| Short links (M7a) | 308 hosts; the services behind printed QR codes among them. Not on the list: hosts that lead to one known service (`a.co`, `maps.app.goo.gl`) and websites of their own | The answer "Can't tell yet" has to stay rare enough to be read |
| Hyphens inside a brand (M7a) | `wells-fargo-login`, `pay-pal` in front of someone else's domain: BRAND_NAME or BRAND_IN_SUBDOMAIN, CAUTION; six letters or more, no word brands, no self-hosted software | 0 of the 49,999 most visited sites are warned about because of it but one, which is T-Mobile's own and is on the list now **[measured 2026-12-28]** |
| Honest words near a brand | `unlike` in `brands.json`: `delivery` (deliveroo), `transfer` (wetransfer), `openapi` (openai) and others | Found by putting the 49,999 most visited sites through the engine: 234 were warned about before, 185 after; of 20,221 known phishing links one fewer **[measured 2026-12-28]** |
| Shared links of single sites (M7a) | Our own rules in `urltoolbox.json` for TikTok, Threads, LinkedIn, eBay, AliExpress, Temu, the BBC, Instagram, YouTube, Spotify, Facebook, the New York Times and Google Maps | ClearURLs doesn't know these names. Numbers that pay somebody (eBay, AliExpress) follow the setting for referral marketing |

## 4. Redirect tracer (unshortening)

Goal: show where a link *really* goes before the user opens it, without sending it to a
third-party "unshorten" service.

```
for hop in 1..MAX_HOPS(10):
    validate URL (http/https only)        → else stop: NON_HTTP_SCHEME
    resolve DNS via guarded Dns           → private/loopback? stop: PRIVATE_ADDRESS (not contacted)
    request = HEAD url                    (no cookies, no Referer, generic UA, Accept-Language: en)
    if 405/403/501 or server ignores HEAD → retry once as GET with Range: bytes=0-65535
    record Hop(url, status, location, timingMs, tls=https?)
    if 3xx with Location → resolve relative, next hop
    else if 200 and text/html → sniff ≤64 KB for <meta http-equiv="refresh" content="N;url=…">
                                 and trivially static JS (`location.href = "…"`, `location.replace("…")`)
                                 → next hop (marked "page redirect")
    else stop (final)
detect loops (seen set), HTTPS→HTTP downgrade (CAUTION), cross-domain hop count
```

**Hop outcomes** (plan review 2026-12-20, finding P2). Every way a hop can end has a defined result,
so the trace view never shows a spinner that stops without saying why:

| Outcome | Result | Finding |
|---|---|---|
| 3xx with `Location` (http/https) | Next hop | — |
| 3xx without `Location`, or `Location` unparsable | Stop: "The redirect is broken" | — |
| `Location` with another scheme (`intent:`, `market:`, `javascript:`) | Stop, not followed | NON_HTTP_SCHEME (as offline) |
| 2xx, no page redirect found | Final destination | — |
| 4xx / 5xx | Final, "The server answered <code>" | — |
| 429, or a bot check (403/503 with a challenge page) | Stop: "The site stopped us; it may redirect further" | — |
| TLS failure (bad certificate, wrong host, expired) | Stop, not contacted further | CAUTION "Its security certificate isn't valid" |
| DNS failure, timeout, no network | Stop with the reason; offline result stays | — |
| Resolved to a private or local address | Stop, not contacted | PRIVATE_ADDRESS |
| Hop cap (10) or loop | Stop | CAUTION "Too many redirects" / "Redirects in a loop" |

- **Downgrade is CAUTION, not DANGER** (finding P1): shorteners send https short links to plain-http
  sites as a matter of course (Twitter moved every wrapped link to https in 2015 while destinations
  stayed http; Bitly's help uses a plain-http destination as an ordinary example), and the final http
  page already gets PLAIN_HTTP. The downgrade joins the transport family, so on its own it reads "be careful"; with a
  lookalike or another family it still becomes danger.
- **One time budget:** 20 s for the whole trace (SE-2), 5 s connect and 5 s read per hop. Cancelling
  the screen cancels the trace (coroutine scope of the ViewModel).

- Implemented in `:core:network` on OkHttp with `followRedirects(false)`,
  `followSslRedirects(false)`, `CookieJar.NO_COOKIES` and no cache. The hop loop is a pure Kotlin
  rule class over a small transport interface, so the logic is tested without OkHttp.
- A guarded `Dns` implementation filters resolved addresses (prevents DNS-rebinding to LAN).
- **System proxy is honoured** (e.g. Orbot users). Through an HTTP or SOCKS proxy the proxy resolves
  the name, so the private-address guard only checks the literal host; the trace screen notes "via
  proxy" (review finding R8). [inference: OkHttp hands unresolved names to proxies; confirm in the
  M1b plan from OkHttp's source.]
- **Android 17 local-network rule** [verified: developer.android.com, Local network permission]:
  apps targeting API 37 can't reach local-network addresses without the runtime
  `ACCESS_LOCAL_NETWORK` permission (connections time out). We never ask for it: the guard refuses
  those addresses before connecting, so no new permission is needed.
- Per-hop analysis reuses step 3–5 so lookalikes *inside* the chain are caught, and the final
  URL is cleaned again.
- **Provider shortcuts:** for `is.gd`/`v.gd` links we can call `forward.php` instead of visiting
  (documented in is.gd's API reference). A spoo.me equivalent is unconfirmed: check its API docs in the
  M1b plan before relying on it. Shortcuts avoid registering a "click" where possible.
- **Disclosure:** the trace screen states "Contacting: bit.ly, example.com…" live, and the first use
  shows a one-time note that visiting a link can reveal to its sender that it was opened. Remembering
  that the note was shown needs DataStore, so `:core:datastore` arrives in M1b (finding P4).
- **Per-hop analysis** needs an engine entry that takes one parsed web link, not free text; add it to
  `UrlInspector` in M1b rather than re-extracting each hop's URL.
- **Limits:** JS-heavy redirects (e.g. delayed `setTimeout` chains, interstitial ad pages) can't be
  followed without a browser engine; the UI says "This page may redirect further using scripts".

**As built (M1b, 2026-12-20).**
- Hop loop: `core/url/.../trace/RedirectTracer.kt` (pure, over `HopFetcher`), refresh parsing in
  `RefreshParser.kt`, judging the whole chain in `TraceAssessment.kt`; transport in
  `core/network` (`OkHttpHopFetcher`, `TracerHttpClient`, `GuardedDns`). The app wires them in
  `app/.../di/OkHttpTraceRunner.kt`.
- The 20 s budget is enforced by the tracer itself (`withTimeoutOrNull`); running out ends the trace as
  timed out and keeps the hops that finished. Per hop, OkHttp's 5 s connect, 5 s read and 10 s call
  limits still apply.
- Per-hop analysis reuses `UrlInspector.inspectOffline` on each hop's link; no separate entry was
  needed, because a hop's link is already a single web link.
- The trace screen notes when a system proxy carries the requests (`ProxySelector`, any non-direct
  proxy), as R8 asked.
- Lookalike findings now carry the brand's own address (`Finding.relatedDomain`, the brand's `.com`
  when it has one, else its first listed domain), which the screen shows instead of the matching key.
- **After the code review:** the refresh parser's attribute pattern is possessive, so a hostile page
  can't make it backtrack (a 60,000-letter attribute took 37.7 s before, milliseconds after); the trace
  flow runs on the default dispatcher; an empty `Location` is a broken redirect; an HTTP proxy given by
  name is resolved with the system resolver (`ResolvingProxySelector`), because the guarded DNS would
  refuse `localhost`. Through an HTTP proxy, the proxy resolves the links' hosts, so the private-address
  guard covers only literal addresses there, as the proxy note says.
- **Not built in M1b:** the is.gd/v.gd `forward.php` shortcut and the static-JavaScript redirect sniffing
  (`location.href = "…"`). Meta refresh and the `Refresh` header are followed; script redirects end the
  trace at that page. Both stay candidates for a later milestone.

### 4.1 As built in M1c (2026-12-23)

Why each changed: [review](../reviews/2026-12-23-app-and-plan-review.md) A1–A17 and the
[plan's audit](../superpowers/plans/2026-12-23-m1c-trust-identity.md) B1–B14. Where this differs from anything above, this
wins.

| Area | As built |
|---|---|
| Verdict | `UNKNOWN` ("Can't tell yet") sits between LOOKS_OKAY and CAUTION: a short link before tracing, and a trace that ends on a shortener's own page or on a page that redirects by script. Any caution or danger still wins |
| "No warnings found" | Only for a trace that reached a page, all https, no findings, **and** the page was read whole. A page longer than the 64 KB read limit that sets `location` gives "Looks okay" at most |
| Script redirects | `location = …`, `location.href = …`, `.replace(…)`, `.assign(…)` in a `<script>` or in `onload`/`onerror`, on a page showing next to no text, is SCRIPT_REDIRECT. It is reported, never followed or run (SE-3) |
| Meta refresh | Comments, scripts and same-site `<noscript>` are skipped; a page that only reloads itself is the destination |
| Loops | One site redirecting to itself needs cookies (INFO, `TraceStop.NeedsCookies`); a loop across sites stays a caution |
| HEAD and GET | One GET after any HEAD answer of 400 or more, except 429; also when a `Refresh` header names no link. A 416 keeps the HEAD answer |
| Finding links | `http(s)://` is found inside a word and after full-width punctuation; app links (`tg://…`) are recognised; `File:https://…` is a label before a web link. Every link is checked, worst first (at most 100 in 8,192 characters; the screen says when a text was longer) |
| Home network | Plain HTTP on a private address counts once: CAUTION. Names without a dot (`https://intranet/`) are private. No trace is offered, because it would be refused |
| International names | Own RFC 3492 decoder (`text/Punycode.kt`), as `java.net.IDN` can't decode all of them. A name is a caution only if its letters pass for Latin ones; `münchen.de` is a note |
| Hidden characters | Also U+3164, U+061C and other invisible letters; joiners inside Persian or Bengali words are spelling, not tricks |
| Brands | Name joined to a login-style word (`paypallogin.com`), name with other words (BRAND_NAME), copies in a subdomain (`paypa1.evil.com`, `paypal-com.evil.com`), accents on short names. Self-hosted software (`gitlab.gnome.org`) isn't flagged. An official address on a shared suffix (`amazon.com.be`) is trusted alone, never its neighbours |
| Fake endings | FAKE_ENDING (caution): a domain that starts with an ending and a hyphen behind another name, such as `usps.com-track.top`. Only `com-`, `org-`, `de-`, `pl-`, `uk-`: the others are mostly honest names (`co-op`, `net-…`) |
| Wrappers | Own rules beside ClearURLs' (`rules/urltoolbox.json`): Outlook safelinks, Slack, Threads, Bing, Google AMP, Proofpoint, and more click ids. A wrapper is only unwrapped when the wrapper itself is genuine: `google.evil.example/url?q=https://paypal.com` is judged as `evil.example` |
| Short hosts | 109. `youtu.be`, `t.me`, `linktr.ee` and others that show what they are were removed; a shortener's own front page isn't a short link |

### 4.2 As built on 2026-12-26

Why: [review](../reviews/2026-12-26-app-review.md) R1, R3, R5, R6, R8, and the [check of its fixes](../reviews/2026-12-26-fixes-and-m5b-review.md) V1 to V4. Where this differs from anything above, this wins.

| Area | As built |
|---|---|
| A brand's address in a subdomain | Only as a whole name: `ups.com.evil.top` and `track-ups-com.evil.top`, not `start-ups-community.example.com`. With hyphens, addresses of up to six characters (`g.co`, `x.com`, `pin.it`) count only beside `www` or a phishing word, because `plan-g-co` is an ordinary name |
| A brand with hyphens inside (M7a) | `wells-fargo-login.top` has `wellsfargo` in it: BRAND_NAME, caution. Never for word brands or names under six letters. A name made of two ordinary words (`compound` in brands.json: `drop-box`, `best-buy`, `us-bank`) only beside a phishing word, because `ballot-drop-box.org` is an ordinary name |
| Double encoding | Only before `?` and `#`. Sign-in links carry links inside links, which have to be encoded twice |
| Meta refresh | The page is read once from start to end, as a browser does (`HtmlPage`). What looks like a tag in a title, a style, a comment, a script, a `<template>` or another tag's attribute isn't one. Of several refreshes, the `Refresh` header among them, the one due first counts, in whole seconds, and of equal ones the last: measured in Chromium, where the HTML standard says the first. On 400 random pages both agree on 396; the rest is the `<noscript>` rule of §4.1 |
| Script redirect | "Next to nothing to read" leaves out what isn't shown: title, style, template, `<noscript>`. A page with a `<header>` is no longer taken for empty |
| What stays open | A page can name one target in a tag and go to another with a script, which is never run; inside `<svg>`, titles and styles are read differently by browsers |
| Certificate | Only a certificate error is one; a connection cut in the handshake is "We couldn't reach the site" |

**Considered, not added** (outside the brief): notes on links to app files (`.apk`), on endings that don't exist, and
on links carried in other sites' parameters (tracing shows those).

## 5. Reputation (optional, BYOK)

VirusTotal lookup on the final URL as described in
[03-requirements.md §4](../research/03-requirements.md#4-virustotal). Results become findings:
`malicious ≥ 2` → DANGER; `malicious = 1` or `suspicious ≥ 1` → CAUTION; otherwise no finding. Nothing it says ever
improves a verdict. It raises the verdict by itself and doesn't join §6's rule of two families, so one scanner's false alarm
can't turn an honest `http://` page into a danger. Changed 2026-12-26 from `malicious ≥ 1`: scanners often disagree
([M6 plan](../superpowers/plans/2026-12-26-m6-virustotal.md) F7, decisions log Q22). A flagged short link keeps its finding
after a trace to a harmless page. Built 2026-12-26: `ReportFinding.kt`.

**Age of the site (M7c, 2027-01-02):** asked at the register of its ending (RDAP) after a tap, without a key. Under 30 days:
`NEW_SITE`, CAUTION; beside a lookalike caution (or letters that pass for Latin) DANGER, beside plain HTTP not. An old site
improves nothing. Not remembered with a saved link, because a site doesn't stay new. `AgeFinding.kt`. Why and what was measured: [review, 2027-01-02](../reviews/2027-01-02-what-comes-next-review.md) §2, [plan](../superpowers/plans/2027-01-02-m7c-site-age.md).

## 6. Verdict scoring

- Verdict = max severity of findings, with two refinements:
  - Two or more CAUTION findings of *different* families (e.g. PLAIN_HTTP + TYPOSQUAT) → DANGER.
  - SAFE is only given when the URL is https, has no CAUTION/DANGER findings, **and** its redirect
    chain has been traced with every hop https and clean. An https URL with only INFO findings that
    hasn't been traced gets LOOKS_OKAY ("Looks okay"); a plain-http URL is at least CAUTION.
  - **SAFE is shown as "No warnings found", never "Safe"** (finding P3). A clean chain proves the
    link goes where it says, not that the site is honest: a new phishing site on its own https domain
    passes every check. The words promise only what was checked.
- Reasons are ordered by severity and phrased in plain language, each with the evidence
  highlighted in the URL ("The `а` here is Cyrillic, not Latin").
- The engine **advises; the user decides**. "Open anyway" stays available except for
  `javascript:`/`data:`/`file:`/`intent:`, which are never launched.

## 7. Testing

- Table-driven tests per finding kind with positive and negative cases (M1a: 216 URL cases across
  the analyser and brand tests, each checked for the kind and its severity),
  including the well-known IDN homograph examples, userinfo tricks, numeric IP forms, and
  ClearURLs fixtures for the top 30 providers.
- Corpora in `core/testing/src/main/resources/fixtures/corpus/`: synthetic deceptive links (each
  must be caution or danger with its expected findings), 20 real links from a public phishing feed
  (`phishing_public.tsv`, same rule; text only, never opened) and real honest links (none danger, at
  most 5 % caution, each documented).
- **How much an offline check can catch** [measured 2026-12-20]: on a random 2,000 of the 60,664
  active links in the MIT-licensed Phishing.Database, 1,765 (88 %) got caution or danger, but 1,734 of
  the 2,000 were plain-HTTP links, so that caution alone did most of the work. 567 (28 %) were flagged
  for a host or lookalike reason (IP address, brand in a subdomain, typosquat, punycode, many labels).
  Of the 266 https links, 235 (88 %) looked okay: phishing on fresh, unrelated domains has nothing an
  offline check can see. That gap is why VirusTotal (M6) and tracing exist, and why the screen never
  says "safe". The same run found one false lookalike (Telegram's own `telegra.ph`), now fixed.
- **Measured again for M1c** [measured 2026-12-23, old and new engine on the same links, never opened]:

  | Links | Before M1c | After M1c |
  |---|---|---|
  | 19,935 most visited sites (Chrome UX Report list): flagged | 161, 36 of them danger | 22, 11 of them danger |
  | 3,000 active https phishing links (Phishing.Database): flagged | 323 (11 %) | 425 (14 %) |
  | 6,000 active phishing links, http and https: "Looks okay" | 697 (12 %) | 670 (11 %) |

  Several of the 22 are copies themselves (`google.188w.plus`, `amazon-br.net`). The rules were tuned on these same
  lists, so expect somewhat less on new links. The conclusion of 2026-12-20 stands: most https phishing has nothing an
  offline check can see.
- Golden tests for verdict wording.
- Tracer tests with MockWebServer: 301/302/303/307/308 chains, relative Locations, loops,
  HEAD-unsupported servers, meta refresh, HTTPS→HTTP downgrade, hop cap, timeouts,
  private-address refusal.
- Property-based tests (kotest-property) for parse → clean → toString idempotence.
