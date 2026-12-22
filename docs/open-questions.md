# Decisions log (formerly open questions)

All ten questions raised during research were answered by the project owner on **2026-12-19**; Q11 on 2026-12-20.
Q12–Q14 were raised by the [plan review of 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md); each has a
recommended default that work follows until the owner answers.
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
| Q12 | **Open.** The repository is private. Make it public now, or at M8? | **Default until answered:** stays private; the CI emulator job runs only when scanner code changes. **Recommended:** public now if you are comfortable: GitHub-hosted runners are free for public repositories and twice the size (4 vCPU, 16 GB), and F-Droid builds from public source anyway. Nothing secret is in the repository (no keys or tokens, by rule). | M2a CI, M8, [testing.md](testing.md) layer 3b |
| Q13 | **Open.** Saved scans can hold Wi-Fi passwords. Should the library go into Android's cloud backup? | **Default until answered (recommended):** only when that backup is end-to-end encrypted (needs a screen lock); device-to-device transfer keeps it on Android 12+ (older versions are checked in the M2a plan); API keys never. Alternatives: never in cloud backup (safest, but a lost phone loses the library unless exported), or always (most convenient, but a backup without a screen lock isn't end-to-end encrypted). | M2a, [data-model.md](design/data-model.md) §5 |
| Q14 | **Open.** F-Droid: one universal APK, or one APK per processor type (ABI)? | **Default until answered (recommended):** universal, which is what the release workflow signs today, about 5.4 MB with the scanner's native library by estimate. Per-ABI APKs are about 2.6 MB smaller each (arm64 about 2.8 MB, since each leaves out the other three processors' native code) but need version codes computed in the build so F-Droid's builds match ours. Revisit if size grows. | M2a spike, M8, [03-requirements.md](research/03-requirements.md) FD-11 |
