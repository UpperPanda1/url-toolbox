# The plan from here to 1.0, 2026-12-28

**Asked:** critically analyse the proposed roadmap, check the plan for the next steps, plan step by step how to proceed and what to build, then build it; align the docs and the handoff; keep the look consistent: pixel art but sleek, buttons and pills not too big; the gate only after the building (owner, 2026-12-28).

**Result:** M8a, ready for the store, is the right next step, and the order after it is right, too. But its list had a hole: **the app that people will install has never been started anywhere.** M8a gets that check first. The [plan](../superpowers/plans/2026-12-28-m8a-ready-for-the-store.md) has seven tasks.

## 1. Findings

| # | Weight | Finding | Evidence | What changes |
|---|---|---|---|---|
| S1 | High | **The released app has never been started.** What the tests run is the debug build on a computer. The emulators run the tests of single modules. The release build is another program: R8 renames it and takes out what it thinks nobody needs, and a mistake there shows only when that code runs: opening the database, writing the export file, the native reader handing back a code. It is built, measured and compared on every push, and never opened | [code: `ci.yml` and `emulator.yml` contain no step that installs an APK of `:app`; there is no `app/src/androidTest`] | A script installs the release build on emulators and uses it (Task 1). It goes ahead of everything else, because its findings can change code |
| S2 | High | **"Go through every screen for accessibility" doesn't last.** Done by hand it is true for one day | [roadmap] | Every recorded picture is checked by a program, in the gate, from now on (Task 3). What only a person can hear stays on the phone list |
| S3 | Med | **Two builds would both say 1.0.0:** the test build on your phone and the released app. A fault you report couldn't be matched to one of them | [code: one `versionName`; the phone build is the debug build] | The test build says "1.0.0-test" (Task 5) |
| S4 | Med | **Nobody can tell you about a fault.** The app names no address. The roadmap's answer to false alarms was "'Not suspicious? Tell us' via issue link", which was never built, and F-Droid takes questions from others as the sign that an app has users ([checklist](../fdroid-checklist.md) E2) | [code: no link to the project in `:feature:settings`], [roadmap, risks] | One more row in the card About (Task 4). Nothing is sent by the app |
| S5 | Med | **The dry run of the release needn't wait for the merge.** `release.yml` also starts for a pull request that touches it or `app/build.gradle.kts`, and ours does. GitHub runs a pull request on its merge commit, so opening the request is the dry run, with a throw-away key and before anything reaches `main` | [code: `release.yml`], [verified: [GitHub, events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows)] | M8b: the dry run is the pull request itself. It is still yours to ask for |
| S6 | Med | **Store pictures get old without anybody noticing.** Copied by hand they show the app of that day | [inference] | They are made by a test from the app's own screens and compared in the gate, like every other picture (Task 6) |
| S7 | Low | The store text is one paragraph of 150 words | [code: `full_description.txt`] | A list of short lines, each with a "•". `ul` and `li` are allowed, but every line break becomes a `br`, which would pull such a list apart [verified: [F-Droid, texts and pictures](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/), 2026-12-27] |
| S8 | Low | Texts and pictures count from the tag: "F-Droid will only use metadata files from the latest release" | [verified: same page] | Said in the checklist: they have to be right before the tag, not before the request |
| S9 | Low | `testing.md` still called the repository private | [measured 2026-12-28: GitHub's API says public] | Corrected |

## 2. Accessibility, measured before planning

All 406 recorded pictures of Android 14 and newer (of 416), dialogs and sheets included, were given to Google's Accessibility Test Framework, the one behind Android's Accessibility Scanner, in a throwaway copy. Then the words a screen reader gets were read screen by screen.

| Looked at | Result |
|---|---|
| Buttons without a name, touch areas under 48 dp, controls on top of each other, fields with a wrong name, reading order | None found |
| Contrast of text | Warnings for 26 texts, **all wrong**: the framework guesses the colours from the pixels and took a field's frame, or the edge of a letter, for the text. Worked out from the theme, every pair is at 4.5 : 1 or more; the lowest is 4.56 |
| **Two buttons that sound the same** | A scanned text with a link in it has "Copy" and "Share" twice, once for the text and once for the link. On the screen their place says which; by ear nothing does. → Task 3 |
| **Titles** | Card titles are headings, the title of the screen isn't: who jumps from heading to heading never lands on "Check" or "Library". → Task 3 |
| Colours, verdicts, hidden passwords, links | Said in words: "Pink label", "Careful", "Hidden", "Link to example.com", with an action that reads the whole link |

So the framework is useful for everything but contrast, and contrast gets a measurement of our own.

## 3. The order now

```
M8a ready for the store ─▶ M8b release 1.0 ─▶ if you want them: M5c, M7, M9
your first phone run: any day ─▲ needed by here
```

Unchanged. Considered and not taken:

| Idea | Why not |
|---|---|
| The phone run before M8a | Nothing in M8a depends on it, and Task 1 finds beforehand what would have cost you an evening: an app that doesn't open |
| Tiles and shortcuts (M7), or updates of the rules (M9), into 1.0 | Not in your brief; they would have to be on a phone, too (Q16, Q21) |
| A test of the whole app on emulators, built with the test tools | It would run the debug build or change the release build. The script goes by the words on the screen, which is all a person has, too |
| A page "About" of its own | One more row does it |

## 4. Buttons and pills

No screen gets a new button or pill. The one new thing people see is a row of text in the card About, of the same kind as "Licences" below it.

## 5. How this was checked, and what wasn't

- `gh api`: the last run on the branch was green, the repository is public. ClearURLs' rules compared with ours by a script: one difference, Google's `sa` is no longer removed.
- F-Droid's and GitHub's pages read on 2026-12-27 and 28, some from a copy a day old.
- Not known then: whether the emulator with Android 16 can show windows; the one with Android 17 can't. Task 1 found out: it can.
- This review and the plan have the same author.
