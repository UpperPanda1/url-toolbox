# 01 · Competitive analysis of F-Droid apps

**Date:** 2026-12-19, four of the apps read again 2026-12-28 ([review](../reviews/2026-12-28-app-and-roadmap-review.md) §3), Binary Eye again 2027-01-02 · **Status:** Research complete · **Author:** Claude (research pass)

URL Toolbox combines five jobs that today are spread across separate F-Droid apps:
shortening, QR generation, QR/barcode scanning with a saved library, link cleaning,
and link inspection (unshorten, redirect chain, lookalike warnings). This document
reviews the closest existing apps, what each does well, and what we should adopt.

All facts come from the apps' F-Droid listings, READMEs and build files, read on
2026-12-19. Version numbers will drift; treat them as a snapshot.

## 1. Apps reviewed

| App | Category | License | Latest (F-Droid) | Notes |
|---|---|---|---|---|
| [URLCheck](https://f-droid.org/en/packages/com.trianguloy.urlchecker) | Link inspector | CC-BY-4.0 | 3.5 (Apr 2026) | Closest match to features 4 and 5. Modular checks. |
| [Binary Eye](https://f-droid.org/en/packages/de.markusfisch.android.binaryeye) | Scanner + generator | MIT | 2.0.0 (read 2027-01-02) | Best-in-class FOSS scanner, zxing-cpp. |
| [Barcode Scanner (Atharok)](https://f-droid.org/en/packages/com.atharok.barcodescanner) | Scanner + generator | GPL-3.0 | 1.26–1.27 (2026) | Material You, history, product lookups. |
| [QR Scanner (PFA, SECUSO)](https://f-droid.org/en/packages/com.secuso.privacyFriendlyCodeScanner) | Scanner | GPL-3.0 | 4.6.19 (Feb 2026) | Security-usability research group; domain highlighting. |
| [SecScanQR](https://f-droid.org/en/packages/de.t_dankworth.secscanqr/) | Scanner + generator | GPL-3.0 | 1.2.8 (2021) | Unmaintained since 2021. |
| [Link Clear](https://f-droid.org/en/packages/app.linkclear/) | Link cleaner | GPL-3.0 | 1.1.0 (Dec 2026) | Offline ClearURLs fork, QS tile, diff view. |
| [Untracker](https://f-droid.org/en/packages/me.zhanghai.android.untracker) | Link cleaner | Apache-2.0 | 1.0.8 (Jul 2025) | Share + text-selection "Untrack"; JS rules. |
| [URL Sanitizer](https://f-droid.org/en/packages/moe.dic1911.urlsanitizer) | Link cleaner | GPL-3.0 | 3.0.4 (Jul 2025) | User-editable parameter list with wildcards. |
| [Sidestep](https://f-droid.org/en/packages/com.blankdev.sidestep) | Cleaner + redirector | AGPL-3.0 | 1.2.7 (Sep 2026) | Unshortening + alternative frontends. |
| [liteshort](https://f-droid.org/en/packages/sh.ikl.liteshort/) | Shortener client | MIT | 1.1.2 (2021) | Self-hosted liteshort only; QS tile. |
| [LnkShortener](https://f-droid.org/en/packages/de.hirtenstrasse.michael.lnkshortener/) | Shortener client | GPL-3.0 | 1.1.2 (2017) | Polr only; flagged *NoSourceSince*. |
| [ShareAsQR](https://f-droid.org/en/packages/com.github.mikulash.shareasqr) | Generator | MIT | 1.0.3 (Apr 2025) | Share → QR, tiny. |
| [QR Code Displayer](https://f-droid.org/en/packages/app.cbdm.qrcodedisplayer) | Generator / re-render | MIT | 1.4.2 (Nov 2026) | Rebuilds blurry QRs; display mode. |
| [OneURL](https://github.com/Lemkinator/OneUrl) *(Play Store, not F-Droid)* | Multi-provider shortener | Apache-2.0 | active 2026 | ~30 shortener providers; useful API notes. |

## 2. Feature matrix

✓ = has it · ◐ = partial · — = absent

| Capability | URLCheck | Binary Eye | Atharok | PFA QR | Link Clear | Untracker | Sidestep | OneURL |
|---|---|---|---|---|---|---|---|---|
| Shorten via public services | — | — | — | — | — | — | — | ✓ |
| Generate QR from text/URL | — | ✓ | ✓ | — | — | — | — | ✓ |
| Structured QR forms (Wi-Fi, vCard, event) | — | ✓ | ✓ | — | — | — | — | — |
| Scan camera | — | ✓ | ✓ | ✓ | — | — | — | — |
| Scan from image file | — | ✓ (multi-code) | ✓ | ◐ | — | — | — | — |
| Scan history | ✓ (log) | ✓ | ✓ | ✓ | — | — | — | ✓ (links) |
| Folders / tags / labels | — | — | — | — | — | — | — | — |
| Tracking-parameter cleaning | ✓ ClearURLs | — | — | — | ✓ ClearURLs fork | ✓ JS rules | ✓ | — |
| Unshorten / follow redirects | ✓ (status + unshorten.me) | — | — | — | ◐ opt-in | — | ✓ | — |
| Lookalike / non-ASCII warning | ✓ pattern | ✓ "deceptive links" | — | ✓ domain highlight | — | — | — | — |
| HTTP (not HTTPS) warning | ✓ | — | — | — | — | — | — | — |
| VirusTotal | ✓ BYOK | — | — | — | — | — | — | — |
| Hosts / blocklist labels | ✓ StevenBlack | — | — | — | — | — | — | — |
| Intercept links (VIEW chooser) | ✓ | — | — | — | — | — | ✓ | — |
| Share target | ✓ | ✓ | ✓ | — | ✓ | ✓ | ✓ | ✓ |
| Text-selection action | — | — | — | — | — | ✓ | — | — |
| Quick Settings tile | — | — | — | — | ✓ clean clipboard | — | — | — |
| Material You | — | ◐ | ✓ | — | ? | ? | ? | OneUI |

**Gap we fill:** no single FOSS app does *scan → clean → inspect → save/organise*, and
no F-Droid app offers multi-provider shortening. Nobody offers folders/tags for scans.

## 3. What each app teaches us

### URLCheck — the inspector model to beat
- **Pipeline of independent "modules"** (input, history/undo, cleaner, unshortener,
  status code, VirusTotal, hosts checker, regex patterns, open/share), each can be
  toggled and reordered. → We adopt the idea as an internal *check pipeline*
  (see [url-safety-engine.md](../design/url-safety-engine.md)), but present results as
  one readable verdict card rather than a stack of developer widgets.
- **VirusTotal with the user's own free key** (BYOK) — the right model for VT's terms.
- **Status-code module that follows redirects** but "does not detect JavaScript-based
  redirects" — we should at least detect `<meta http-equiv="refresh">`.
- **Unshortening delegated to unshorten.me** sends every link to a third party. We will
  trace redirects locally instead.
- **Registers as a link handler** so users can route every tapped link through it
  before it opens. Big UX win; we copy it.
- Weakness: dense, utilitarian UI; no saved library.

### Binary Eye — the scanner benchmark
- Decoding via **ZXing-C++**, inverted codes, landscape/portrait, multi-code detection in
  picked images, high-resolution rescans, duplicate counting, hex dump, profiles.
- **Warnings about deceptive links** already in a scanner — validates feature 5.
- Generator **forms for Wi-Fi, contact, event, payment** codes.
- F-Droid build pulls zxing-cpp from JitPack (removes a local AAR in the recipe), so
  native zxing-cpp is accepted by F-Droid. Takeaway: native decoding is fine for F-Droid.
- **New in 2.0.0** [verified: its CHANGELOG and source, 2027-01-02]: says what boarding passes, bills, receipts, medicines, packages, payment codes, eSIMs, smart-home codes and login keys hold; asks before it searches the web for something private. We take the everyday half of it in M7d ([plan](../superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md)). It warns about links by six rules offline and 22 short-link hosts; it doesn't know lookalikes, tracing or the age of a site.
- Weakness: many permissions (location, Bluetooth, Wi-Fi, storage) because of feature
  breadth. We want a much smaller permission set.

### Atharok Barcode Scanner — the "friendly" UX
- Material 3 + Material You, history, open-data product lookups (Open Food Facts etc.).
- Uses **ZXing Java core 3.5.4, CameraX 1.7, Room 2.8, Koin** — a confirmation that the
  modern AndroidX stack builds fine on F-Droid.
- Since 1.27.0 (2026-12-13) it shows a saved barcode full screen, for the till; so does Catima, a wallet for loyalty cards. URL Toolbox since M7b.
- Product lookup is out of scope for v1 but a cheap later add-on (open-data, FOSS-friendly).

### PFA QR Scanner — security-usability research
- **Highlights the registrable domain** and asks the user to confirm before opening.
  This is evidence-based UX from a usable-security group; we adopt "domain first" display.

### Link Clear — offline-first cleaning done right
- Bundled ClearURLs-format rules, **offline by default**; resolving short links and rule
  updates are **opt-in** and refresh runs on WorkManager over unmetered networks.
- **Before/after diff** of removed parameters; **Quick Settings tile "Clean clipboard"**;
  redirect unwrapping that handles base64 and double encoding.
- Forked ClearURLs because upstream rule maintenance slowed. → We bundle a ClearURLs
  snapshot, keep our own override rules, and allow pointing the rules URL at a mirror.

### Untracker / URL Sanitizer
- **`PROCESS_TEXT` "Untrack" action** in the text-selection toolbar — tiny feature, high
  value. User-editable parameter lists with wildcards.

### Sidestep
- Unshortening + tracker removal + alternative front-ends. Alternative front-ends are a
  different product; we skip them (could be a later "privacy redirect" option).

### Shortener clients (liteshort, LnkShortener, OneURL)
- liteshort/LnkShortener tie to one self-hosted backend; LnkShortener is dead.
- **OneURL** (Apache-2.0) is the richest multi-provider reference. Its source comments
  document live behaviour of spoo.me, is.gd, TinyURL and T.LY that matched what we found
  in the official docs (see [02-shortener-services.md](02-shortener-services.md)). It also
  marks TinyURL's anonymous endpoint as disabled because TinyURL is retiring it.

### Generators (ShareAsQR, QR Code Displayer)
- **Display mode**: max brightness + keep screen on for showing a code to a scanner.
- Re-rendering a damaged QR at high resolution — falls out naturally from scan + generate.

## 4. Features to adopt (prioritised)

| # | Feature | Source | Priority |
|---|---|---|---|
| 1 | Verdict card: domain-first display, HTTP/punycode/lookalike warnings, confirm before open | PFA, URLCheck, Binary Eye | Must |
| 2 | Offline ClearURLs-format cleaning with before/after diff | Link Clear, URLCheck | Must |
| 3 | Local redirect-chain tracing (no third-party unshortener), meta-refresh detection | URLCheck (improved) | Must |
| 4 | Scan from camera and from image (multi-code), inverted codes | Binary Eye | Must |
| 5 | Generator with structured forms (URL, text, Wi-Fi, contact, email, SMS, geo, event) | Binary Eye, Atharok | Must |
| 6 | Share target + link-handler (VIEW) interception | URLCheck, Link Clear | Must |
| 7 | `PROCESS_TEXT` action (clean / inspect / shorten selected text) | Untracker | Should |
| 8 | Quick Settings tile: Scan (M7a). Clean clipboard turned down: it changes it unseen | Link Clear, liteshort | Should |
| 9 | Display mode for generated codes | QR Code Displayer | Should |
| 10 | VirusTotal BYOK | URLCheck | Should |
| 11 | Hosts/blocklist labelling (opt-in list download) | URLCheck | Could |
| 12 | Duplicate-scan counting, hex/raw view | Binary Eye | Could |
| 13 | Open-data product lookup for EAN/UPC. Instead "Search the web" since M7a: no host of ours to ask | Atharok | Later |
| 14 | Say what payments, packages, eSIMs, boarding passes and login keys hold (M7d, planned) | Binary Eye 2.0.0 | Should |

## 5. Things we deliberately do differently

- **Folders, tags and labels** for saved scans and generated/shortened links — unique.
- **Small permission set:** `CAMERA` and `INTERNET` only for v1. No location, contacts,
  Bluetooth, Wi-Fi control, or storage permissions (use the system photo picker and SAF).
- **Network is opt-in per action** — nothing leaves the device until the user shortens,
  inspects or scans with VirusTotal, or turns on an automatic option.
- **One cohesive, friendly visual identity** (pixel-art accents on Material 3) instead of
  utilitarian screens.
