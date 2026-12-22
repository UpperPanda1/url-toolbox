# Next steps

**Date:** 2026-12-19, updated 2026-12-22 · **Status:** M0, M1a and M1b done (see [CHANGELOG](../CHANGELOG.md));
next is M2a. A new session starts with the [handoff](handoff.md).

The plan was reviewed three times: before M0 ([2026-12-19](reviews/2026-12-19-plan-review.md)), before
M1b ([2026-12-20](reviews/2026-12-20-plan-review-m1b-m8.md)) and before M2
([2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md)). The last review split M2 in two and moved the
library database into it. This page is the short version of what happens next and why in this order.

## Critical path

```
M0 ─▶ M1a URL engine ─▶ M1b Check screen ─▶ M2a Scan engine + storage ─▶ M2b Scanner screen ─▶ M3 Library ─▶ M5 Shortener
                                                  └─▶ M4 QR maker (needs M2a's payload builders and schema)
M6 VirusTotal + rules (needs M1 only) ─▶ M7 Integrations (needs M1–M6) ─▶ M8 Release (needs all)
```

Planned order: M2a, M2b, M3, M4, M5, M6, M7, M8. Arrows are dependencies; M4 and M6 could move
earlier without breaking anything.

The order front-loads risk. Done: the toolchain (M0 spike), F-Droid reproducibility (M0 CI job), the
lookalike logic (M1a corpus), live networking (M1b). Next: the native decoder, which could break
reproducible builds or 16 KB-page devices, so M2a's first task is a spike that answers both before any
camera code exists. M2a also builds the database the scanner saves into, so M2b is screen work only.

## Implementation readiness (checked 2026-12-22)

Evidence tags as in [testing.md §5](testing.md#5-evidence-tags). M0–M1b rows are history now; see the
CHANGELOG.

| Milestone | Needed | Status |
|---|---|---|
| M2a | zxing-cpp Android wrapper | ✓ [measured] 3.2.2 is the latest, Apache-2.0 on Maven Central, `.so` already stripped and 16 KB-aligned; decode-only, so ZXing core stays the encoder |
| M2a | Decoding tested somewhere real | ◐ the JVM can't load zxing-cpp's native library and the sandbox has no emulator; a CI emulator job decodes sample images (AOSP images for API 26 and 37.2 and a 16 KB-page image exist [measured]). The repository is private, so CI minutes are paid after the allowance: the job runs only when scanner code changes (Q12) |
| M2a | Room 3 with FTS4 on the platform driver | ◐ compiles [measured 2026-12-19]; a query in a Robolectric test is part of the spike |
| M2a | Backup policy for saved Wi-Fi passwords | ◐ proposed default: cloud backup only when end-to-end encrypted (Q13) |
| M2b | Camera screen without a device | ◐ Robolectric and screenshots cover states and layout; live scanning, torch, focus and the 150 ms decode budget are on the owner's phone-test list |
| M4 | Round-trip tests | ✓ ZXing core's reader decodes on the JVM (same artifact as the encoder); zxing-cpp on the CI emulator |
| M5 | Shortener API contracts | ✓ spoo.me, is.gd/v.gd, T.LY from official docs; TinyURL [verified] from its OpenAPI 2.4.2 spec. Live smoke tests: owner's machine, tokens in environment variables |
| M6 | VirusTotal submit/poll endpoint details | ◐ lookup endpoint verified; read the submit and analysis pages when M6 starts |
| M8 | Public repository, release key, F-Droid submission | ○ repository public (Q12); owner creates the release keystore and adds it as GitHub secrets; owner (or Claude, preparing the files) opens the `fdroiddata` merge request |

Nothing here blocks M2a: each open choice has a default that work follows until the owner answers.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review the branch, then ask for a pull request when you want it on `main` (none is opened until you ask) | You | Branch merged |
| 2 | ✓ M0, M1a, M1b and M1b's completion check (done 2026-12-20/21, see CHANGELOG) | Claude | Done |
| 3 | ✓ Plan review of M2–M8 ([review](reviews/2026-12-22-plan-review-m2-m8.md), 2026-12-22) | Claude | Docs match the new plan |
| 4 | **Next:** plan M2a in `docs/superpowers/plans/` (facts table, evidence tags), then build it task by task: spike, `FindingCopy` to `:core:ui`, `:core:payload`, `:core:barcode` + CI emulator workflow, `:core:database` and `:core:data` + backup rules ([roadmap](roadmap.md) M2a). M2a has no new screen, so it needs no ui-build-plan section | Claude | M2a exit criteria met, fresh review fixed |
| 5 | Then M2b: the scanner's section in [ui-build-plan.md](design/ui-build-plan.md) §5 first, then its plan, then the build | Claude | M2b exit criteria met |
| 6 | **Owner to decide (defaults apply meanwhile):** Q12 make the repository public now or at M8; Q13 cloud backup of the library; Q14 universal or per-ABI APKs for F-Droid ([decisions log](open-questions.md)) | You | Answers in the decisions log |
| 7 | **Owner to decide:** check each of the 386 "official" domains in `lists/brands.json` against the brand's own site and add a source note (the list was written from knowledge in M1a, not from a published source; a wrong entry silences a warning, a missing one causes a false one, as `telegra.ph` did). Wikidata's "official website" property would be a citable source, but wikidata.org is blocked from the sandbox, so a script for it would run on your machine | You, then Claude | Each domain confirmed or listed as unconfirmed |
| 8 | **Open question for M6:** which known-bad lists the optional blocklist download offers. Check each list's terms first: OpenPhish's forbid passing its data on. The feed test (url-safety-engine.md §7) shows why this matters: most phishing on new https sites passes the offline checks | You, then Claude | Lists and their terms recorded in the M6 plan |
| 9 | Before M5 ships: run the opt-in live smoke test for TinyURL (and T.LY if you have a token) on your machine, with the token in an environment variable | You | Script output pasted into the PR (no token in it) |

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
independent pieces of work, each with a brief that stands alone. Push a few commits at a time rather
than each one: every push runs about 20 minutes of CI on a private repository.

## What could change the plan

| Trigger | Response |
|---|---|
| AGP 9 built-in Kotlin breaks KSP/Hilt | Opt out of built-in Kotlin (documented flag) and record in libraries.md |
| Reproducibility can't be achieved with zxing-cpp's native libraries (M2a spike) | Ship a ZXing-Java build flavour for F-Droid |
| The native library fails on the 16 KB-page emulator | Check the APK's zip alignment first (AGP aligns uncompressed `.so`); the library itself is 16 KB-aligned [measured] |
| Corpus shows > 5 % false CAUTION on benign URLs | Tune thresholds/data, not code paths; update url-safety-engine.md |
| APK exceeds 8 MB per ABI at M2a (native library) | Audit dependencies (APK Analyzer); drop or replace the largest |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
