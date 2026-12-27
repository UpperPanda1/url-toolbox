# M8a: ready for the store

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** everything a release needs that nobody but Claude has to do, so that only the owner's steps are left.

**Architecture:** nothing new in the app but one row of text. One script that uses the release build on an emulator, one small module for tests that checks every recorded picture, one test that makes the store pictures.

**UI plan:** [ui-build-plan.md §13](../../design/ui-build-plan.md) · [review that led here](../../reviews/2026-12-28-plan-review-m8.md).

**Status:** built 2026-12-28, see [As built](#as-built-2026-12-28).

## Global constraints

- No new permission, library in the app, or network call. The new row opens the browser, after a tap, and names the host.
- A new library may only be used by tests; the APK must not grow by it.
- Keys 40 dp, no new kind of control. Strings in resources.
- Test first, seen failing; one commit per task. The gate runs at the end (owner, 2026-12-28); each task runs its own modules' tests.

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | No workflow installs an APK of `:app`; the emulators run tests of five library modules | [code: `ci.yml`, `emulator.yml`] |
| F2 | Compose hands its words to `uiautomator dump`, also in a release build, because that is what TalkBack reads | [inference] → Task 1 shows it |
| F3 | On the Android 17 image a window ends the emulator; on Android 8 it works; for the ones between nobody has tried | [measured 2026-12-23, `CameraPaneDeviceTest`]; Android 16 shows windows [measured 2026-12-28] |
| F4 | ClearURLs changed one thing since our copy: Google's `sa` isn't removed any more (their issue 554) | [measured: both files compared by a script, 206 providers each] |
| F5 | Google's documentation recommends the Accessibility Test Framework for Compose | [verified: [Android, accessibility testing](https://developer.android.com/develop/ui/compose/accessibility/testing)]. 4.1.1 is Apache-2.0 [verified: its POM] |
| F6 | It runs under Robolectric from Android 14 on, on the window's view, when the made-up phone isn't called "robolectric" | [code: Roborazzi's own checker], [measured: 406 pictures] |
| F7 | Its contrast check guesses: warnings for 26 texts, all wrong | [measured, [review](../../reviews/2026-12-28-plan-review-m8.md) §2] |
| F8 | The strongest pixel in a text's box against the most frequent one is the text's own contrast: the edges of letters only lie between the two | [inference] → proven with known colours in Task 3 |
| F9 | F-Droid: pictures `png` or `jpg` in `phoneScreenshots/`, no size given; text up to 4,000 characters with `b`, `ul`, `li`; a line break becomes a `br` | [verified: [F-Droid](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/)] |
| F10 | F-Droid finds the version with a pattern that a `versionNameSuffix` doesn't match | [code: fdroidserver] → measured in Task 7 |

## Tasks

### Task 1: the release build, started and used

`scripts/start_release.py`, run by a new workflow, `start.yml`, on Android 8 and one newer version. It goes by the words on the screen.

- [x] Tests for reading the screen, the crash log, waiting, scrolling. Seen failing first.
- [x] Steps: first start; a link from the share sheet; a code made and saved; export and import; a licence; the app ended and started again; the camera; a picture with a code.
- [x] After each step: no crash, and the process is the same one.
- [x] It contacts no server, so it proves nothing about the network part.

### Task 2: the newest cleaning rules

- [x] A failing test: `sa` stays in a Google link, `utm_source` goes, and a wrapped link is still unwrapped.
- [x] New file, SHA-256, commit, `libraries.md`; the whole of `:core:url` again: 0 honest links at Danger.

### Task 3: accessibility, checked on every recorded picture

New module `:core:screenshots`, used by tests only: `recordScreen(path, options) { … }` in place of `captureRoboImage`.

- [x] It first has to catch what it is for: a button without a name, one of 20 dp, two that sound the same, a text at 3 : 1. Failing first.
- [x] Contrast measured by our own rule (F8), the framework's switched off.
- [x] Fix: "Copy" and "Share" of a text say so by ear; screen titles are headings.
- **Mutations:** each kind of finding let through; the threshold.

### Task 4: where to ask and report

- [x] The row of §13, its test, the way through the shell to the browser. No browser: the same words as elsewhere.

### Task 5: version 1.0.0

- [x] `versionName` 1.0.0, code 1; the test build adds "-test".
- [x] Store text as a list, "what's new" for 1.0.0, README with the licence in one sentence. Tests for F-Droid's limits.

### Task 6: store pictures

- [x] A test in `:app` that draws the real shell and screens into `fastlane/…/phoneScreenshots/`: Check, Scan, Make, Short link, Library, one more in dark. Looked at one by one.

### Task 7: the recipe, the gate, the review

- [x] The recipe as a file, F-Droid's `lint` and scanner again, the version read by their own code.
- [x] The gate, the emulators, a fresh read-only review, the docs.

**What only the owner can check:** TalkBack by ear, the app on a real phone, and everything in phases A and C to F of the [checklist](../../fdroid-checklist.md).

## As built, 2026-12-28

| Task | What came out differently |
|---|---|
| 1 | The emulator's screen is 320 × 640, smaller than any phone we draw for, so the script scrolls by the size the phone names. It keeps a picture after every step. Android 16 shows windows, so that is the newer of the two. All steps passed on both; every failure on the way was the script's: a kind filter that a single kind doesn't have, a "Preview" button above the file, a hint that a small screen leaves out. Whether the camera is open it now asks Android's camera service |
| 2 | As planned |
| 3 | Our own rules are three, not one: contrast, equal names (the framework takes a tab and a button of one name for the same) and touch areas on each other (Compose stretches each to 48 dp, so the framework finds nothing). Two kinds of false alarm showed only when all pictures were gone through: what is scrolled half out of sight, and what fills the window behind a sheet. Both are left out, each with a test |
| 3 | It found one thing nobody had seen: the picture of a text with a link in it was cut off at the bottom since M2b, because the test's window was too low. The app itself scrolls. The window is higher now |
| 4 | The test pictures of Settings ended before the card About. Three of them are high enough for all of it now |
| 5 | The store text uses lines with "•" instead of `ul`: F-Droid turns every line break into a `br` |
| 6 | Six pictures: Check twice, a scan's result, Make, Library, a short link in the dark. No viewfinder: the emulator's camera shows nothing worth a picture |
| 7 | The recipe lies in `docs/fdroid/`. `test_store_entry.py` holds it against the version, the title and the file names of `release.yml` |

### Independent review

A fresh, read-only reviewer read all changes: no fault in the app, eight findings, each checked against the code. All are fixed.

| Weight | Finding | Fix |
|---|---|---|
| Med | The store text said that a server is contacted only by "a button that names it". Tracing also visits the sites a link leads to, and the names stand beside some buttons, not on them | The text says so |
| Med | The start check would have passed with a camera that fails to open, because the app says so instead of crashing | It looks for the camera's hint a second time, five seconds later |
| Med | The accessibility look could one day see nothing and pass | It fails when no window shows a screen, and each of the three ways to take a picture has a test that must complain |
| Low | A text in two colours is judged by the stronger one; "every picture" left out that Android 8's aren't looked at; the recipe's test would have stopped the next release; `start.yml` missed the root build file; four small wrong words in the docs | Said where it belongs, and fixed |

### Mutation checks

16 deliberate breakages of the accessibility rules: 15 were caught at once. One, bold and thin text of 19 sp treated alike, was missing a test and has one now. The scripts' tests and the new app tests were each seen failing first.
