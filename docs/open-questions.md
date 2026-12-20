# Decisions log (formerly open questions)

All ten questions raised during research were answered by the project owner on **2026-12-19**; Q11 on 2026-12-20.
New questions go at the bottom with status *Open* until answered.

| # | Question | Decision (2026-12-19) | Affects |
|---|---|---|---|
| Q1 | SmartLnks has no public API. Scrape it, ask for access, hand off, or drop? | **Hand off.** "Open on SmartLnks" copies the link and opens smartlnks.com in a Custom Tab so the user shortens it there. No scraping or private endpoints. Revisit if SmartLnks publishes an API. | M5, [ADR-0006](adr/0006-shortener-provider-policy.md) |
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
