# Plan review — M1b to M8, 2026-12-20

**Scope:** the plan for everything not yet built: [roadmap.md](../roadmap.md) M1b–M8,
[architecture.md](../design/architecture.md), [url-safety-engine.md](../design/url-safety-engine.md)
§4–6 (tracer, reputation, verdicts), [data-model.md](../design/data-model.md),
[03-requirements.md](../research/03-requirements.md), the shortener research and ADRs, held against
the owner's five features in CLAUDE.md.

**Method:** read each document against the owner's requirements and the code that now exists, then
checked the claims most likely to be wrong against primary sources online (sources below). Same
author as the plan (Claude), in a separate pass; not an independent reviewer.

## Verdict

The plan is sound in direction: every one of the owner's five features maps to a milestone, the
order still front-loads risk, and the browser hand-off, package visibility, VirusTotal terms and
F-Droid anti-feature handling already hold up. The review found **12 issues** (4 high, 5 medium,
3 low). The high ones would have produced false alarms, an overclaiming verdict, an undefined tracer
state, or a module missing when M1b needs it. All are now fixed in the documents; the one
ordering change (P8) was approved by the owner the same day.

## Checked against online sources

| Claim | Result |
|---|---|
| Android 17 blocks local-network connections without `ACCESS_LOCAL_NETWORK` (AN-7) | Confirmed: runtime permission, connections time out without it. Our guard refuses those addresses first, so no new permission is needed |
| VirusTotal public API: 4/min, 500/day, no commercial use | Confirmed |
| zxing-cpp Android wrapper 3.2.2 on Maven Central (libraries.md) | Confirmed, released 2026-12-11 |
| Browser hand-off: query browsers, exclude ourselves (architecture.md §4.2) | Sound; the AOSP browser-role page describes real browsers (link navigation, geolocation), while the platform offers the role to apps with the `VIEW`/`BROWSABLE` filter, as URLCheck does. Kept as [inference], on the phone-test list |
| https → http redirects are rare enough to call danger | **Not supported**: Twitter moved every wrapped link to https in 2015 while many destinations stayed http, and Bitly's help uses a plain-http destination as an ordinary example |

## Findings and fixes

| # | Sev | Finding | Fix |
|---|---|---|---|
| P1 | High | The tracer called an https→http downgrade DANGER, which would alarm on many honest short links | Now CAUTION in the transport family; with a second family it still becomes danger (url-safety-engine.md §4) |
| P2 | High | Tracer outcomes were undefined for TLS failures, 4xx/5xx, 429 and bot checks, broken `Location`, DNS failure and timeouts | Hop-outcome table added (§4): each ends with a defined result and message |
| P3 | High | The best verdict was called "Safe". A clean https chain proves where a link goes, not that the site is honest | Shown as "No warnings found"; the "open immediately" option reads "when there are no warnings" (§6, SE-6, ui-ux.md) |
| P4 | High | M1b needs stored settings (the one-time tracer note, auto-trace opt-in) and a shared URL view the scanner reuses, but `:core:datastore` and `:core:ui` were not scheduled for M1b | Both added to M1b in the roadmap, architecture and handoff |
| P5 | Med | M1b's exit test meant visiting 20 live phishing links by hand, which has no device here and is risky | Exit now adds 20 public-list samples to the offline corpus (never visited) plus phone tests with harmless short links |
| P6 | Med | "Call timeout 20 s" (engine doc) and "total 20 s" (SE-2) could be read as 20 s per hop | One 20 s budget for the whole trace, 5 s connect and read per hop; leaving the screen cancels |
| P7 | Med | SOCKS proxies also bypass the private-address guard, not only HTTP proxies | Noted, marked [inference] to confirm in OkHttp's source during the M1b plan |
| P8 | Med | VirusTotal (part of the owner's feature 4) is scheduled after integrations nobody asked for (M6) | Swapped by the owner on 2026-12-20: VirusTotal is now M6, integrations M7 (decisions log Q11) |
| P9 | Med | Building the offline engine loads all bundled data; done on the main thread it would slow start-up | Architecture: one Hilt singleton created on a background dispatcher |
| P10 | Low | spoo.me's "stats without visiting" shortcut had no source | Marked unconfirmed; check spoo.me's API docs in the M1b plan |
| P11 | Low | The tracer works per hop but the engine only takes free text | M1b adds an entry that takes one parsed link |
| P12 | Low | Saved scans can hold Wi-Fi passwords, and the library is in Android's cloud backup | Decide in the M3 plan (backup is end-to-end encrypted on Android 9+ with a screen lock); keys stay excluded |

## Owner's features, mapped

| Feature | Milestones | Gap |
|---|---|---|
| 1 Shortener (spoo.me, T.LY, is.gd, SmartLnks, TinyURL) | M5 | None; SmartLnks is a hand-off and TinyURL/T.LY need the user's key (owner's decision) |
| 2 QR codes from a link or text | M4 | None |
| 3 Scan and save with folders, labels, tags | M2, M3 | None |
| 4 Automatic cleaning of scanned links, VirusTotal | M1a (done), M2, M6 | None after the swap (P8) |
| 5 Where a link really goes, lookalikes, plain HTTP, odd characters | M1a (done), M1b | None after P1–P3 |

## Sources

- [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission), developer.android.com
- [Android roles](https://source.android.com/docs/core/permissions/android-roles), source.android.com
- [Public vs Premium API](https://docs.virustotal.com/reference/public-vs-premium-api), VirusTotal
- [io.github.zxing-cpp:android](https://mvnrepository.com/artifact/io.github.zxing-cpp/android), Maven repository listing
- [Will my links still work if the destination website switches to using HTTPS](https://support.bitly.com/hc/en-us/articles/16759480207245-Will-my-links-still-work-if-the-destination-website-switches-to-using-HTTPS), Bitly support
- [Twitter makes all its short links HTTPS by default](https://www.techdirt.com/2015/09/21/twitter-makes-all-shortlinks-https-default/), Techdirt
