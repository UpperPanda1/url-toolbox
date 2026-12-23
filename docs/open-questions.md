# Decisions log (formerly open questions)

All ten questions raised during research were answered by the project owner on **2026-12-19**; Q11 on 2026-12-20.
Q12–Q14 were raised by the [plan review of 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md); Q15–Q17 by the
[review of 2026-12-23](reviews/2026-12-23-app-and-plan-review.md). Q14, Q16 and Q17 are open, each with a
default that work follows until the owner answers.
New questions go at the bottom with status *Open* until answered.

| # | Question | Decision (2026-12-19) | Affects |
|---|---|---|---|
| Q1 | SmartLnks has no public API. Scrape it, ask for access, hand off, or drop? | *Changed 2026-12-23: scraping allowed, see Q17.* **Hand off.** "Open on SmartLnks" copies the link and opens smartlnks.com in a Custom Tab so the user shortens it there. No scraping or private endpoints. Revisit if SmartLnks publishes an API. | M5, [ADR-0006](adr/0006-shortener-provider-policy.md) |
| Q2 | TinyURL and T.LY need the user's own token. Keep or drop? | **Keep both as bring-your-own-key** providers. | M5, ADR-0006 |
| Q3 | Meaning of "folders, labels, tags". | **As proposed:** folder = one location per item (one nesting level); tags = many per item; label = custom title plus optional colour label. | M3, [data-model.md](design/data-model.md) |
| Q4 | minSdk. | **minSdk 26** (Android 8.0). | M0, [ADR-0001](adr/0001-kotlin-compose-single-activity.md) |
| Q5 | Popular-domains list coverage. | **Default:** global top brands plus common banks/payment services; regional additions later. | M1 |
| Q6 | Visual direction. | **Default accepted:** Bubblegum / Plum Ink / Mint / Lemon / Cherry fallback palette, Material You when available, Pixelify Sans headings, JetBrains Mono for URLs, mascot "Linky". | M0, [ui-ux.md](design/ui-ux.md) |
| Q7 | Application ID. | **`io.github.upperpanda1.urltoolbox`** (permanent once on F-Droid). | M0 |
| Q8 | Save scans automatically? | **Default accepted:** auto-save on, retention "forever", easy toggle in settings. | M2/M3 |
| Q9 | Auto-trace redirects after a scan? | **Default accepted:** only when the user taps "Trace redirects"; automatic tracing is an opt-in setting. | M1/M2 |
| Q10 | Self-hosted shorteners after v1? | **Default accepted:** yes, after 1.0 (Shlink, Kutt, YOURLS). | Post-1.0 |
| Q11 | VirusTotal (feature 4) was planned after the integrations (tiles, shortcuts) nobody asked for. Swap? | **Swap** (owner, 2026-12-20): VirusTotal and rule updates are now M6, integrations M7. | [roadmap](roadmap.md), [plan review](reviews/2026-12-20-plan-review-m1b-m8.md) P8 |
| Q12 | The repository was private. Make it public now, or at M8? | **Public** (found public on 2026-12-23 through the GitHub API). CI minutes are free and runners larger; the history was searched for keys and tokens, none found. | M2a CI, M8, [testing.md](testing.md) layer 3b |
| Q13 | Saved scans can hold Wi-Fi passwords. Should the library go into Android's cloud backup? | **Never** (owner, 2026-12-22). The database is excluded from cloud backup on every Android version; phone-to-phone transfer keeps it on Android 12+; export is the way to move it otherwise; API keys are never backed up. | M2a, [data-model.md](design/data-model.md) §5 |
| Q14 | **Open.** F-Droid: one universal APK, or one APK per processor type (ABI)? | **Default until answered (recommended):** universal, which is what the release workflow signs today, about 5.4 MB with the scanner's native library by estimate. Per-ABI APKs are about 2.6 MB smaller each (arm64 about 2.8 MB, since each leaves out the other three processors' native code) but need version codes computed in the build so F-Droid's builds match ours. Revisit if size grows. | M2a spike, M8, [03-requirements.md](research/03-requirements.md) FD-11 |
| Q15 | The app's identity: how far should pixel art go? | **Pixel art, presented modern and minimal** (owner, 2026-12-23). From the first [mock](design/mockups/identity.png): most is fine; pixel keys yes, but at the original button size; keep the current redirect list, not large chain links; keep the Cleaned list as well as the crossed-out link; the trace key stays in "Where it goes", below Cleaned, and that section gets Show/Hide; Cleaned and Where it goes each on a faint card that grows with its content, titles bold. *Latest mock sent the same day; awaiting a last look.* | M1c, [ui-ux.md §3.6](design/ui-ux.md) |
| Q16 | **Open.** Milestone order | **Default (recommended):** M1c, M2b scanner, M5a shortener without keys, M4 QR maker, M3 library, M5b keys and SmartLnks, M6, M7, M8. Costs: folders and tags arrive later; until then the Library tab is one list. | [next-steps](next-steps.md), [roadmap](roadmap.md) |
| Q17 | **Open.** SmartLnks, now that scraping is allowed | **Default (recommended):** test an in-app page on your phone at the start of M5b; if their human check runs there, the short link is saved for you. Costs: their page loads Google and Facebook trackers inside the app while it is open. If you'd rather not have that, the hand-off stays. | M5b, [ADR-0006](adr/0006-shortener-provider-policy.md) |
