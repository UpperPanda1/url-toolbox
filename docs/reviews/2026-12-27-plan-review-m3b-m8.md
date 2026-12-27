# The plan from export and import to 1.0, 2026-12-27

**Asked:** critically analyse the roadmap, check the plan for the next steps, plan step by step how to proceed, and align the docs and the handoff; keep the look consistent: pixel art but sleek, buttons and pills not too big; no gate now, it comes after the building (owner, 2026-12-27).

**Result:** the road to 1.0 is right in what it contains and wrong in how it waits. Export and import (M3b) no longer waits for the phone run, gets smaller, and is [planned to the last word](../superpowers/plans/2026-12-27-m3b-export-import.md). The release (M8) is split into what Claude can do now and what only you can do, and three things nobody had looked at stand in its way: the repository is private again, the release workflow has never run, and Google starts checking who makes an app.

## 1. Findings

| # | Weight | Finding | Evidence | What changes |
|---|---|---|---|---|
| T1 | High | **The build on your phone can't become the released app.** It is signed with a test key. Android refuses an update with another signature; the old app has to go first, and the library with it, "unless they export it first" | [code: `ci.yml`, `release.yml`, one application ID for both], [verified: F-Droid's FAQ for developers, 2026-12-27] | **M3b has to exist before 1.0, whatever the phone run shows.** Until now it was only for a lost phone |
| T2 | High | **M3b waited for the phone run without needing it.** It touches Settings and the database, not the camera, the key store or a browser. The run has been the next step since 2026-12-20, and no notes have come, so everything stood still | [code: files listed in the M3b plan], [CHANGELOG] | **M3b goes ahead.** Only the release itself waits for the phone run |
| T3 | High | **The repository is private.** The docs say public since 2026-12-23. F-Droid builds from public source only. And a private one has a monthly limit: 26 minutes a push here, 39 with the emulators, of about 2,000 free ones | [measured 2026-12-27: GitHub's API says private, a visitor gets 404; last runs took 26 and 13 minutes], [verified: GitHub's billing page; the 2,000 is worked out from its $12 at $0.006 a minute] | Q12 is open again. Yours to change, before the release at the latest |
| T4 | High | **In 2027 Google begins to check who makes an app,** worldwide: from January in seven named stores, then "over several months" for "all installation sources". For those, F-Droid included, it gives no date. An app nobody registered still installs after a one-time setting on the phone, or from a computer (ADB) | [verified: Android's pages on developer verification, read 2026-12-27]. Their overview page says only "in 2027" | New question Q23. Nothing in the app changes. The phone run gets no easier by waiting |
| T5 | High | **The release workflow has never run on GitHub.** Its parts were tried out here on 2026-12-20. As things stand its first run would be the real release | [measured: GitHub knows two workflows, CI and Emulator; the release one starts only from `main`, a pull request or a tag] | A dry run is the first step after the merge (M8b) |
| T6 | High | **The planned way to import would have made doubles.** It compared kind, text **and date**; the app itself knows a thing by kind and text. A code scanned once more on the new phone would have been there twice, and counted wrongly from then on | [measured: 2 rows for one code, counts 1 and 2] | Kind and text. What is there already is completed, never replaced |
| T7 | High | **A file is something from outside,** like a scanned code, and the plan treated it as ours. One entry of 2.1 MB and the Library can't be opened any more; a stored "Looks okay" for a phishing link would have been believed | [measured: `SQLiteBlobTooBigException`], [code: the row's sign comes from the stored verdict] | Limits; the app works out type, cleaned link and verdict itself, and they aren't in the file |
| T8 | Med | **Import and "Keep scans for 30 days" would have worked against each other:** old scans imported today, deleted at the next start, without a word | [code: `applyRetention` at every start] | They are left out, and the question before the import says how many |
| T9 | Med | **Saving over an older file could leave a file that can't be read.** Android: "`w` may or may not truncate". The rest of the longer old file stays at the end | [verified: `ContentResolver` source], [measured: such a file is refused] | Write with `wt`, read back, compare, and only then say "Exported" |
| T10 | Med | **CSV and "Clear library" are extras of ours.** CSV can't be imported again, needs a choice before every export, and texts from strangers' codes can run as formulas in a spreadsheet; no way to prevent that works in every program | [CLAUDE.md, the brief], [verified: OWASP, CSV injection] | Out (Q24). M3b is two buttons |
| T11 | Med | M8 was one list of ten things, some long done (texts in resources, layouts for tablets), some yours, some Claude's, and one that needs a phone | [roadmap], [code] | **M8a** Claude, needs nobody. **M8b** you |
| T12 | Low | **Two headings can be misread** in the pixel font: "fi" melts into one shape, so "this file" reads "this Ale", and its 2 looks like an 8 upside down, as in "Delete 12 scans?" | [measured: drawn and enlarged; the font's `liga` table has fi, fl, ff, ffi, ffl] | First step of M3b: joined letters off, no numbers in pixel titles |
| T13 | Low | The store text and the README still called VirusTotal, T.LY and folders plans | [code] | Corrected today |

**Checked and fine:** Gradle 9.9.4, which the app is built with, is on F-Droid's list of known versions [measured: its checksum list]. The database needs no change for M3b. No new library, permission or network call. Since the app's copy of 2026-12-19 ClearURLs changed the rules of one site, Google; that is for M8a.

## 2. The order now

```
M3b export, import ─▶ M8a ready for the store ─▶ M8b release 1.0 ─▶ if you want them: M5c, M7, M9
your first phone run: any day, the sooner the better ──▲ needed here
```

| Step | Who | Waits for |
|---|---|---|
| **M3b** Export and import, two buttons in Settings | Claude, about one session | Your word on the [mock](../design/mockups/export.png) |
| **M8a** Newest cleaning rules, accessibility check of every screen, store pictures, version 1.0.0 with its text, F-Droid's recipe | Claude | M3b, because it is on the pictures and in the text |
| **Phone run** | You; the first five steps are enough to begin with | Nothing. It also doesn't depend on M3b |
| **M8b** Repository public, release key, merge to `main`, dry run, tag, request to F-Droid | You, with Claude's preparation | The phone run and what it finds; Q12, Q14, Q23 |

**Why not the phone run first, as before?** It is still the most useful thing that can happen: nine milestones have never been on a phone. But waiting for it bought nothing, because no finding of it can change how a file is written. What it can change (camera, sizes, battery) is fixed whenever the notes come, before M8b.

**What this costs:** if the phone run finds something in Settings or the Library, M3b's screens may be touched twice.

## 3. Considered, not taken

| Idea | Why not |
|---|---|
| Release first, export later | T1: whoever tried the test build loses the library, and so does everybody whose phone breaks |
| Give the test build another application ID, so both can be installed | It would sit beside the real app, the library still wouldn't move, and what is tested would no longer be what is released |
| Sign the test build with the release key | The key would have to be in CI on every push |
| A password on the file | One more thing to forget, and then the copy is worth nothing. The question before says what is in it. Can be added in a later version of the format |
| Undo after an import | The question before says what will happen, and an import only adds. For a file that isn't yours neither would help |
| Everything of M8 after the phone run, as before | M8a needs no phone |
| Merge the branch to `main` now | Nothing needs it until M8b; it is yours to say |

## 4. Buttons and pills

Drawn with the app's own parts and measured on the picture: **Export** and **Import** are 40 dp high, their lip included, 90 and 91 dp wide, outlined like "Clear history" in the card above, and never stretched. No new kind of control, no third button, no pill, no extra page.
Nothing on that card is filled: filled is for what a screen is for, and Settings isn't for exporting.

## 5. How this was checked, and what wasn't

- The code that M3b touches read in full; the design tried out in a throwaway copy of the project with its own database, reader and JSON library: 10,000 items out and in again, twice, cancelled half way, and 15 broken or hostile files. Numbers in the plan's facts.
- Android's, F-Droid's, Google's, GitHub's and OWASP's pages read on 2026-12-27; the pages are linked in the plan and in [03-requirements.md §1.2](../research/03-requirements.md).
- **No gate ran,** as asked, and no code of the app changed.
- Not checked: anything on a phone; how file apps other than Android's behave; how long F-Droid's review takes; what registering with Google costs, which the pages read don't say. The one-day wait in Google's setting is from a news site, not from Google.
- This review and the plan have the same author; nobody else has read them.
