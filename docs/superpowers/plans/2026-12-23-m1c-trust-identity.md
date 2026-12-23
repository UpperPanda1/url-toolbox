# M1c: trust and identity

**Goal:** the Check screen gives the right answer in the situations the
[2026-12-23 review](../../reviews/2026-12-23-app-and-plan-review.md) and the audit below found, and looks like the
[approved mock](../../design/mockups/identity.png) (owner, 2026-12-23: "build M1c with this look", and "check in depth
the logic for URL checking is correct and thorough").

**Rules for every task:** test first, seen failing for the right reason; one commit per task; engine code pure
Kotlin; corpus rule kept (no honest link at danger, at most 5 % at caution).

## Audit of the link-checking logic

About 330 links ran through the real engine on 2026-12-23: browser parsing quirks, text shapes, schemes, brands,
honest sites, link wrappers, trackers, hidden characters. **Right already:** WHATWG parsing (`https:/x`, `\`, extra
slashes, percent-encoded hosts, numeric IPs), `@` tricks, mixed alphabets, Cyrillic and Greek copies of brands,
typos, nested redirects, order-preserving cleaning, never throwing. **Wrong or missing**, all [measured]:

| # | What | Example (result) | Task |
|---|---|---|---|
| B1 | Honest international names are "Careful", and "Danger" on http | `münchen.de`, `কখ.com`, `http://пример.рф` (DANGER) | 3 |
| B2 | Names Java's old IDNA can't decode escape every letter check | `faceßook.com` stays `xn--faceook-3va`, only a caution | 3 |
| B3 | Self-hosted software is "Danger" | `gitlab.gnome.org`, `github.company.com` | 4 |
| B4 | Brand tricks in a subdomain pass unless exact | `paypa1.evil.com`, `paypal-login.evil.com` (LOOKS_OKAY) | 4 |
| B5 | Brands' own domains missing | `google.co.ke`, `github.blog`, `ebay.at` | 4 |
| B6 | Wrong explanation: "one or two letters off" when the name is the same | `facebook.github.io`, `paypal-login.com` | 4 |
| B7 | Accents on a short brand name pass | `ébay.com` | 4 |
| B8 | Invisible letters missed, and honest Persian and Bengali links "Danger" | U+3164, U+061C missed; `bn.wikipedia.org/wiki/র‍্য` DANGER | 3 |
| B9 | Office names without a dot look public | `https://intranet/` | 3 |
| B10 | App links aren't recognised | `tg://…`, `whatsapp://…`: "No link found" | 2 |
| B11 | Link wrappers missed; Google AMP misread | Outlook safelinks, Slack, Threads, Bing; `google.com/amp/s/…` "can't read" | 5 |
| B12 | Click trackers missed | `ttclid`, `gbraid`, `wbraid`, `gad_source`, `li_fat_id`, `_hsmi` | 5 |
| B13 | Not every "short" host hides its destination | `youtu.be`, `t.me`, `linktr.ee`; `bit.ly` itself | 3 |
| B14 | Pages that refresh themselves, or hide a refresh in a comment or `noscript` | news home pages: "Redirects in a loop" [code] | 6 |

**Considered, not added** (outside the brief; for the owner to ask for): a note on links to app files (`.apk`),
endings that don't exist, links carried inside other sites' parameters (tracing shows those).

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | Material3 1.5.0's `ShortNavigationBarItem` takes colours but no indicator shape (`NavigationBarTokens.ItemActiveIndicatorShape` is passed inside) | [verified: material3-android 1.5.0 sources] → transparent indicator, own shape behind the icon |
| F2 | Google lists its country domains at google.com/supported_domains | [measured: fetched 2026-12-23] |
| F3 | ebay.at, .ch, .ie, .nl, .pl, .com.hk, .com.sg serve a certificate for "eBay, Inc."; google.org, google.dev, github.dev, github.blog, binance.vision and amazon.science lead to the brand's own site | [measured] |
| F4 | Java's `IDN.toUnicode` is IDNA2003 and returns the `xn--` form when its round trip fails | [measured: B2] → own RFC 3492 decoder |
| F5 | Verdicts are stored as names and unknown names load as null | [code: `ScanRepository.kt`] → `UNKNOWN` needs no migration |
| F6 | Choosing a tab clears the back stack, and with it the ViewModel | [measured, review A5] |

## Design decisions

- **`Verdict.UNKNOWN`** sits between LOOKS_OKAY and CAUTION, so "worst wins" comparisons stay ordinal.
- **Two entries to the engine:** `inspectAll(text)` finds and checks every link, worst first; `inspectUrl(url)` takes one
  known link and never splits it (redirect hops, scanned links). `inspectOffline(text)` stays: the first link.
- **`FindingKind.BRAND_NAME`** (caution): the brand's real name used by someone else. TYPOSQUAT keeps "letters off".
- **A script redirect** is only reported when the page shows almost no text: ordinary pages mention `location` too.
- **A loop** inside one site is a cookie wall; across sites it stays a warning.

## Tasks

1. **Model:** `UNKNOWN`, `BRAND_NAME`, `SCRIPT_REDIRECT`, `matchedText`; scorer (A2, A7) and copy.
2. **Finding links:** extractor (A3, B10), `inspectAll`, `inspectUrl` (A4), Clean link in place (A11).
3. **Names and characters:** Punycode decoder, international names, hidden characters, dotless hosts, short hosts
   (B1, B2, B8, B9, B13).
4. **Brands:** joined words, subdomains, accents, self-hosted software, own domains, right copy (A8, B3–B7).
5. **Cleaning:** wrappers and trackers in our own rule file, AMP, Bing (B11, B12).
6. **Tracing:** A1, A9, A16, B14, and 416 answers.
7. **Shell:** a stack per tab, outside links, typed text kept (A5, A6).
8. **Design system:** pixel key, one-step shape, Linky, fold card, neutral verdict, tab shape, start-up theme (A14).
9. **Check screen** to the mock (A10, A13, A15, A17), several links, new copy; every screenshot opened.
10. **Finish:** corpus rows for the audit, mutation checks, gate, fresh review, docs, CI.

## Verification

Per task: named tests failing first, then the module's tests. At the end: testing.md §1, mutation checks on each new
rule, all goldens opened (light, dark, blue wallpaper, API 26, font scale 2.0, tablet), reproducible build, CI.
On the phone (owner): the list in the CHANGELOG entry.

## As built (2026-12-23)

All ten tasks are done, one commit each. What changed on the way:

- **More bugs than the audit listed.** Found while building: a fake wrapper (`google.evil.example/url?q=…paypal…`) was
  judged as the link inside it; scam endings (`usps.com-track.top`) passed; the brand list, checked on real sites, was
  both too short (honest country sites flagged) and too generous (redirects are no proof of ownership, certificates are).
- **Rules were tuned on real lists**, not by judgement: url-safety-engine.md §7 has the numbers.
- **Names:** `PixelButton`, `FoldCard` and `pixelTabMarker` (the plan said pixel key and `FoldSection`).

**Fresh read-only review of the whole diff**, ten findings, each checked in the code before fixing:

| # | Finding | Outcome |
|---|---|---|
| 1 | Proofpoint links were cut in two at `__https://` | Fixed, tested through the extractor |
| 2 | One odd character (`\|`, `%`, `_`) hid the trace button, because `java.net.URI` gives up | Fixed: `webHostOf` |
| 3 | `paypal-com.evil.top` looked okay | Fixed: danger |
| 4 | Only the first 20 links were checked, silently | Fixed: 100, and the screen says when a text was longer |
| 5 | A page padded past 64 KB, an `onload` redirect or a `Refresh` without a link could earn "No warnings found" | Fixed |
| 6 | A hostile page could make two patterns slow | Fixed; 60,000 open tags now take under a second |
| 7 | `co-op.co.uk` was flagged as a fake ending | Fixed after counting endings in a million honest and 60,678 phishing links |
| 8 | A share after a rotation might not open Check | Fixed: both counters are saved. Not tested on a device |
| 9 | In the list of links a copied name looked like the real one | Fixed: shown as `xn--…` |
| 10 | `File:https://…` hid the web link | Fixed |

Found while fixing: `amazon.com.be` in the brand list made every site under `com.be` official. Such addresses are now
trusted alone, and a test checks every entry.
