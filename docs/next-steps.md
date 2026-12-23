# Next steps

**Date:** 2026-12-19, updated 2026-12-23 · **Status:** M0, M1a, M1b and M2a done (see [CHANGELOG](../CHANGELOG.md));
next is **M1c, trust and identity**, then M2b, the scanner screen. A new session starts with the
[handoff](handoff.md).

The plan has been reviewed four times; the last one, [2026-12-23](reviews/2026-12-23-app-and-plan-review.md),
also reviewed the app itself and changed the order. This page has the order and the reasons for it; the
[roadmap](roadmap.md) has what each milestone contains.

## Critical path

```
done ─▶ M1c trust + identity ─▶ M2b scanner ─▶ M5a shortener ─▶ M4 QR maker ─▶ M3 library
                                                                                  │
                    M8 release ◀─ M7 integrations ◀─ M6 VirusTotal ◀─ M5b keys, SmartLnks
```

| Step | Why here |
|---|---|
| M1c | The scanner reuses the verdict card, buttons and verdicts, and stores verdicts on the phone. Changing them after M2b means building twice and keeping wrong verdicts in saved scans |
| M2b | The start tab is still empty; the engine behind it is ready |
| M5a | Shortening is the first feature in the brief, and three services need no account. Its storage exists since M2a |
| M4 | Fills the other half of the Make tab; the payload writers exist since M2a |
| M3 | Folders, tags and search, designed once all three kinds of item exist. Until then the Library tab is one list |
| M5b | Encrypted keys, then SmartLnks, which needs a phone test first |
| M6, M7, M8 | As before |

## Implementation readiness (checked 2026-12-23)

Evidence tags as in [testing.md §5](testing.md#5-evidence-tags). M0–M1b rows are history now; see the
CHANGELOG.

| Milestone | Needed | Status |
|---|---|---|
| M2a | Native decoder, emulator decoding, database, backup rules | ✓ built 2026-12-22 ([plan, As built](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md)); the release build stays reproducible with zxing-cpp; the CI emulator workflow decodes the sample pictures and creates the schema on the platform SQLite |
| M1c | Reproductions, design rules | ✓ A1–A11 reproduced as tests or shown in the code (review §1); design rules in ui-ux.md §3.6. Owner's view on the look is Q15; the engine and navigation fixes don't depend on it |
| M2b | Camera screen without a device | ◐ Robolectric and screenshots cover states and layout; live scanning, torch, focus and the 150 ms decode budget are on the owner's phone-test list |
| M4 | Round-trip tests | ✓ ZXing core's reader decodes on the JVM (same artifact as the encoder); zxing-cpp on the CI emulator |
| M5a, M5b | Shortener contracts | ✓ spoo.me and is.gd re-read 2026-12-23; T.LY from its docs on 2026-12-19 (the site refused reading on 2026-12-23); ○ SmartLnks in-app page needs a phone test; TinyURL [verified] from its OpenAPI 2.4.2 spec. Live smoke tests: owner's machine, tokens in environment variables |
| M6 | VirusTotal submit/poll endpoint details | ◐ lookup endpoint verified; read the submit and analysis pages when M6 starts |
| M8 | Release key, F-Droid submission | ✓ repository public; ○ owner creates the release keystore and adds it as GitHub secrets; owner (or Claude, preparing the files) opens the `fdroiddata` merge request |

Nothing here blocks M1c: each open choice has a default that work follows until the owner answers.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review the branch, then ask for a pull request when you want it on `main` (none is opened until you ask) | You | Branch merged |
| 2 | ✓ M0, M1a, M1b and M1b's completion check (done 2026-12-20/21, see CHANGELOG) | Claude | Done |
| 3 | ✓ Plan review of M2–M8 ([review](reviews/2026-12-22-plan-review-m2-m8.md), 2026-12-22) | Claude | Docs match the new plan |
| 4 | ✓ M2a built 2026-12-22: spike, `FindingCopy` in `:core:ui`, `:core:payload`, `:core:barcode` + CI emulator workflow, `:core:database` and `:core:data` + backup rules (CHANGELOG) | Claude | Done |
| 5 | ✓ Review of the app and the plan ([review](reviews/2026-12-23-app-and-plan-review.md), 2026-12-23) | Claude | Docs match the new plan |
| 6 | **Look at the [mock](design/mockups/identity.png)** (revised to your notes, Q15) and answer Q16 (order) and Q17 (SmartLnks) in the [decisions log](open-questions.md). Q14 (APK shape) can wait for M8 | You | Answers in the decisions log; defaults apply meanwhile |
| 6a | **Next:** M1c. Its plan in `docs/superpowers/plans/`, then the engine and navigation fixes (roadmap M1c 1–4), then the look and the Check screen (5–6, [ui-build-plan.md §4.12](design/ui-build-plan.md)) | Claude | M1c exit criteria met |
| 6b | **First phone run,** before M2b. In GitHub, open the newest green CI run, download `apks-…` and install the universal debug APK (you need to be signed in). Check: it opens in dark mode without a white flash; Material You colours match your wallpaper; share a link in; Trace a short link of your own; Open goes to your real browser | You | What you saw, in a message |
| 6c | Then M2b: the scanner's section in [ui-build-plan.md](design/ui-build-plan.md) §5 (layout, states, flow, motion, accessibility), its plan, the build. Carry over from M2a: call `applyRetention` when the app opens, move `@DefaultDispatcher` to a core module, decide the decoder settings on your phone | Claude | M2b exit criteria met |
| 7 | **Owner to decide:** check each of the 386 "official" domains in `lists/brands.json` against the brand's own site and add a source note (the list was written from knowledge in M1a, not from a published source; a wrong entry silences a warning, a missing one causes a false one, as `telegra.ph` did). Wikidata's "official website" property would be a citable source, but wikidata.org is blocked from the sandbox, so a script for it would run on your machine | You, then Claude | Each domain confirmed or listed as unconfirmed |
| 8 | **Open question for M6:** which known-bad lists the optional blocklist download offers. Check each list's terms first: OpenPhish's forbid passing its data on. The feed test (url-safety-engine.md §7) shows why this matters: most phishing on new https sites passes the offline checks | You, then Claude | Lists and their terms recorded in the M6 plan |
| 9 | Before M5b ships: run the opt-in live smoke test for TinyURL (and T.LY if you have a token) on your machine, with the token in an environment variable | You | Script output pasted into the PR (no token in it) |

Plans for each milestone are written when it starts, so they use the code that exists rather than
guesses.

## Gates between milestones

Each milestone ends only when:
1. Its exit criteria in the [roadmap](roadmap.md) are met.
2. CI is green: the gate in [testing.md §1](testing.md#1-the-gate), APK checks, reproducibility.
3. A whole-branch review (fresh reviewer) passes; findings fixed or written down.
4. Docs are updated: CLAUDE.md, the relevant design doc/ADR, CHANGELOG (with the owner's phone-test list).
5. Commits are small: one per plan step (owner's request, 2026-12-19).

## Execution approach

M0, M1a and M1b were each built in one session, step by step, with a fresh read-only reviewer at the
end ([M0+M1a review](reviews/2026-12-20-m0-m1a-code-review.md), [M1b review](reviews/2026-12-20-m1b-code-review.md))
and, for M1b, a completion check against the plan. Keep that for later milestones; use subagents for
independent pieces of work, each with a brief that stands alone. Push a few commits at a time: a newer push
cancels the CI run of the one before it. The repository is public, so CI minutes are free.

## What could change the plan

| Trigger | Response |
|---|---|
| AGP 9 built-in Kotlin breaks KSP/Hilt | Opt out of built-in Kotlin (documented flag) and record in libraries.md |
| Reproducibility can't be achieved with zxing-cpp's native libraries (M2a spike) | Ship a ZXing-Java build flavour for F-Droid |
| The native library fails on the 16 KB-page emulator | Check the APK's zip alignment first (AGP aligns uncompressed `.so`); the library itself is 16 KB-aligned [measured] |
| Corpus shows > 5 % false CAUTION on benign URLs | Tune thresholds/data, not code paths; update url-safety-engine.md |
| APK exceeds 8 MB per ABI at M2a (native library) | Audit dependencies (APK Analyzer); drop or replace the largest |
| You prefer today's look (Q15) | M1c drops its step 5 except the neutral card and the word "Careful"; everything else stays |
| SmartLnks' human check doesn't run in an in-app page | Ship the hand-off (Q17) |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
