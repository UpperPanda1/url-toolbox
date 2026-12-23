# Next steps

**Date:** 2026-12-19, updated 2026-12-23 · **Status:** M0 to M2b done (see [CHANGELOG](../CHANGELOG.md));
next is your first phone run (step 6b), then **M5a, the shortener without keys**. A new session starts with the
[handoff](handoff.md).

The plan has been reviewed four times; the last one, [2026-12-23](reviews/2026-12-23-app-and-plan-review.md),
also reviewed the app itself and changed the order. This page has the order and the reasons for it; the
[roadmap](roadmap.md) has what each milestone contains.

## Critical path

```
done ─▶ M5a shortener ─▶ M4 QR maker ─▶ M3 library
                                             │
  M8 release ◀─ M7 integrations ◀─ M6 VirusTotal ◀─ M5b keys, SmartLnks
```

| Step | Why here |
|---|---|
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
| M1c | Reproductions, design rules | ✓ built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m1c-trust-identity.md)) |
| M2b | Camera screen without a device | ✓ built 2026-12-23 ([plan, As built](superpowers/plans/2026-12-23-m2b-scanner-screen.md)); live scanning, light, focus and the 150 ms budget are on your phone-test list |
| M4 | Round-trip tests | ✓ ZXing core's reader decodes on the JVM (same artifact as the encoder); zxing-cpp on the CI emulator |
| M5a, M5b | Shortener contracts | ✓ spoo.me and is.gd re-read 2026-12-23; T.LY from its docs on 2026-12-19 (the site refused reading on 2026-12-23); ○ SmartLnks in-app page needs a phone test; TinyURL [verified] from its OpenAPI 2.4.2 spec. Live smoke tests: owner's machine, tokens in environment variables |
| M6 | VirusTotal submit/poll endpoint details | ◐ lookup endpoint verified; read the submit and analysis pages when M6 starts |
| M8 | Release key, F-Droid submission | ✓ repository public; ○ owner creates the release keystore and adds it as GitHub secrets; owner (or Claude, preparing the files) opens the `fdroiddata` merge request |

Nothing here blocks M5a: each open choice has a default that work follows until the owner answers.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review the branch, then ask for a pull request when you want it on `main` (none is opened until you ask) | You | Branch merged |
| 2 | ✓ M0, M1a, M1b and M1b's completion check (done 2026-12-20/21, see CHANGELOG) | Claude | Done |
| 3 | ✓ Plan review of M2–M8 ([review](reviews/2026-12-22-plan-review-m2-m8.md), 2026-12-22) | Claude | Docs match the new plan |
| 4 | ✓ M2a built 2026-12-22: spike, `FindingCopy` in `:core:ui`, `:core:payload`, `:core:barcode` + CI emulator workflow, `:core:database` and `:core:data` + backup rules (CHANGELOG) | Claude | Done |
| 5 | ✓ Review of the app and the plan ([review](reviews/2026-12-23-app-and-plan-review.md), 2026-12-23) | Claude | Docs match the new plan |
| 6 | Answer Q16 (order) and Q17 (SmartLnks) in the [decisions log](open-questions.md). Q14 (APK shape) can wait for M8 | You | Answers in the decisions log; defaults apply meanwhile (Q15, the look, was approved 2026-12-23) |
| 6a | ✓ M1c built 2026-12-23: verdict and link-finding fixes, tab state, the app's own look (CHANGELOG) | Claude | Done |
| 6b | **Next, first phone run.** In GitHub, open the newest green CI run, download `apks-…` (one zip with every APK, about 97 MB, kept 14 days; you need to be signed in) and install `debug/app-arm64-v8a-debug.apk`, or `app-universal-debug.apk` if that one is refused. The `release` files are unsigned and can't be installed. Each CI run signs debug builds with its own key [inference: no fixed debug key is configured], so uninstall the old one before installing a newer one. Then follow the M2b and M1c phone-test lists in the [CHANGELOG](../CHANGELOG.md) | You | What you saw, in a message |
| 6c | ✓ M2b built 2026-12-23: scanner, results for every kind of code, Library list, Settings (CHANGELOG) | Claude | Done |
| 6d | Then M5a: its UI section in [ui-build-plan.md](design/ui-build-plan.md), its plan, the build. The decoder settings and the reading rate follow from what you see on your phone | Claude | M5a exit criteria met |
| 7 | **Owner to decide:** check each of the about 386 "official" domains from M1a in `lists/brands.json` against the brand's own site and add a source note (the list was written from knowledge in M1a, not from a published source; a wrong entry silences a warning, a missing one causes a false one, as `telegra.ph` did). The ones added in M1c have a source (libraries.md). Wikidata's "official website" property would be a citable source, but wikidata.org is blocked from the sandbox, so a script for it would run on your machine | You, then Claude | Each domain confirmed or listed as unconfirmed |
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

M0 to M1c and M2a were each built in one session, step by step, with a fresh read-only reviewer at the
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
| SmartLnks' human check doesn't run in an in-app page | Ship the hand-off (Q17) |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
