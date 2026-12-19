# Open questions for the project owner

Each has a proposed default so work can proceed if there's no answer yet.

| # | Question | Proposed default | Blocks |
|---|---|---|---|
| Q1 | **SmartLnks** has no public API. Should we (a) ask SmartLnks for API access/permission, (b) add an "Open SmartLnks" button that opens their site, or (c) drop it? | (b) for now, (a) if you contact them | M5 (partly) |
| Q2 | TinyURL and T.LY need the user's own token (T.LY has no free API plan listed). Keep them as "bring your own key", or leave them out of v1? | Keep as BYOK | M5 |
| Q3 | "Folders, labels, tags": we read **label** as a custom title plus a colour label on each item, distinct from folders (one per item) and tags (many). Is that what you meant? | As described in [data-model.md](design/data-model.md) | M3 |
| Q4 | **minSdk 26** (Android 8.0) — OK, or do you want older devices (Android 7, minSdk 24)? | 26 | M0 |
| Q5 | Lookalike detection needs a list of popular domains to compare against. Any regions or sites (e.g. your local banks) you want covered first? | Global top brands + common banks/payments | M1 |
| Q6 | Visual direction: palette (Bubblegum/Plum Ink/Mint/Lemon/Cherry), Pixelify Sans for headings, a pixel chain-link mascot "Linky". Happy with this, or another mascot/palette? | As in [ui-ux.md](design/ui-ux.md) | M0 theme |
| Q7 | Application ID: `io.github.upperpanda1.urltoolbox`? (Can't change after the first F-Droid release.) | That ID | M0 |
| Q8 | Should scans be saved automatically, or only when the user taps Save? | Auto-save on, retention "forever", easy toggle | M2/M3 |
| Q9 | Auto-trace redirects after each scan (contacts the link's servers) or only on tap? | Only on tap; opt-in setting for auto | M1/M2 |
| Q10 | Do you also want self-hosted shorteners (Shlink, Kutt, YOURLS) after v1? They strengthen the F-Droid story. | Yes, after 1.0 | Post-1.0 |
