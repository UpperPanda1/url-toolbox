# Next steps

**Date:** 2026-12-19, updated 2026-12-20 · **Status:** M0, M1a and M1b done (see [CHANGELOG](../CHANGELOG.md)); next is M2.
A new session starts with the [handoff](handoff.md).

All research questions are answered ([decisions log](open-questions.md)), the ADRs are accepted,
and the plan was reviewed ([plan review](reviews/2026-12-19-plan-review.md)). This page is the
short version of what happens next and why in this order.

## Critical path

```
M0 Foundation ──▶ M1a URL engine core ──▶ M1b Check screen + tracer ──▶ M2 Scanner ──▶ M3 Library
     │                                                                       │
     └──▶ M4 QR generator (needs only M0; saving waits for M3) ──────────────┘
                                         M5 Shortener (needs M1b + M3) ──▶ M6 VirusTotal ──▶ M7 ──▶ M8 Release
```

The order front-loads risk: the toolchain (M0 spike), F-Droid reproducibility (M0 CI job) and the
lookalike logic (M1a corpus) are the things most likely to force a redesign, so they come first.

## Implementation readiness (checked 2026-12-19)

Do we have everything needed to build? **Yes for M0 and M1a; later milestones have known gaps that are
not blockers and have a planned answer.** Evidence tags as in [testing.md §5](testing.md#5-evidence-tags).

| Milestone | Needed | Status |
|---|---|---|
| M0 | Toolchain that builds together | ✓ [measured] AGP 9.5.3 + Kotlin 2.4.21 + KSP 2.3.16 + Hilt 2.61 + Room 3.0.3 + Compose BOM 2026.12.00 + compileSdk 37.2 built and ran tests in the sandbox |
| M0 | Android SDK and dependency downloads in cloud sessions | ✓ [measured] `.claude/hooks/session-start.sh`; Maven Central needs Google's mirror here |
| M0 | Seeing the UI without an emulator | ✓ [measured] Roborazzi renders Compose to PNG on Robolectric API 37 |
| M0 | Fonts (Pixelify Sans, JetBrains Mono, OFL) | ✓ [measured] reachable from the sandbox on GitHub |
| M0 | Fallback colour scheme from seed `#FF8FB8` | ✓ generate once with Material's colour utilities (the `materialyoucolor` Python port is reachable on PyPI) and commit the constants |
| M1a | ClearURLs rules, Unicode confusables, Public Suffix List | ✓ [measured] ClearURLs and `unicode-org/unicodetools` reachable on GitHub (unicode.org itself is blocked here); PSL ships inside OkHttp |
| M1a | Brand list for lookalike checks | ✓ curated by us in M1a (decisions log Q5: global brands + banks/payments first) |
| M1b | Live redirect behaviour of real shorteners | ◐ the sandbox can't reach most shortener hosts (is.gd, t.ly, tinyurl.com, spoo.me blocked here); MockWebServer covers behaviour, live checks happen in CI or on the owner's machine |
| M2 | zxing-cpp decoding and CameraX | ◐ the JVM can't load zxing-cpp's Android native library and there's no emulator here; covered by the CI emulator job (testing.md layer 3b) plus the owner's phone for live camera scanning |
| M5 | Shortener API contracts | ✓ spoo.me, is.gd/v.gd, T.LY from official docs; TinyURL [verified] from its OpenAPI 2.4.2 spec. Live smoke tests: owner's machine, tokens in environment variables |
| M6 | VirusTotal submit/poll endpoint details | ◐ lookup endpoint verified; read the submit and analysis pages when M6 starts |
| M8 | Release signing key and F-Droid submission | ○ owner creates the release keystore and adds it as GitHub secrets; owner (or Claude, preparing the files) opens the `fdroiddata` merge request |

Nothing here needs a decision from the owner before M0 starts.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review the branch, then ask for a pull request when you want it on `main` (none is opened until you ask) | You | Branch merged |
| 2 | ✓ Execute [M0 Foundation plan](superpowers/plans/2026-12-19-m0-foundation.md) (done 2026-12-20, see CHANGELOG) | Claude | M0 exit criteria met, CI green incl. reproducibility |
| 3 | ✓ Execute [M1a URL engine core plan](superpowers/plans/2026-12-19-m1a-url-engine-core.md) (done 2026-12-20, see CHANGELOG) | Claude | `koverVerify` ≥ 90 %, corpus results recorded |
| 4 | ✓ Execute the [M1b plan](superpowers/plans/2026-12-20-m1b-check-screen-tracer.md) (done 2026-12-20, see CHANGELOG; [review](reviews/2026-12-20-m1b-code-review.md)) | Claude | Gate green, review fixed |
| 4a | ✓ Close M1b's last exit item: 20 real phishing links from the MIT-licensed Phishing.Database in the offline corpus (owner said yes 2026-12-20; done 2026-12-21, [completion check](reviews/2026-12-21-m1b-completion-check.md)) | Claude | Corpus test passes with them |
| 4b | **Next:** plan M2 (scanner): its section in [ui-build-plan.md](design/ui-build-plan.md) first, then the plan, reusing `:core:ui`'s link text and verdict card | Claude | Plan reviewed |
| 4c | **Owner to decide:** check each of the 386 "official" domains in `lists/brands.json` against the brand's own site and add a source note (the list was written from knowledge in M1a, not from a published source; a wrong entry silences a warning, a missing one causes a false one, as `telegra.ph` did) | You, then Claude | Each domain confirmed or listed as unconfirmed |
| 4d | **Open question for M6:** which known-bad lists the optional blocklist download offers. Check each list's terms first: OpenPhish's forbid passing its data on. The feed test (url-safety-engine.md §7) shows why this matters: most phishing on new https sites passes the offline checks | You, then Claude | Lists and their terms recorded in the M6 plan |
| 5 | Before M5 ships: run the opt-in live smoke test for TinyURL (and T.LY if you have a token) on your machine, with the token in an environment variable | You | Script output pasted into the PR (no token in it) |

Plans for M2 onward are written when their milestone starts, so they use the code that exists
rather than guesses.

## Gates between milestones

Each milestone ends only when:
1. Its exit criteria in the [roadmap](roadmap.md) are met.
2. CI is green: the gate in [testing.md §1](testing.md#1-the-gate), APK checks, reproducibility.
3. A whole-branch review (fresh reviewer) passes; findings fixed or written down.
4. Docs are updated: CLAUDE.md, the relevant design doc/ADR, CHANGELOG (with the owner's phone-test list).
5. Commits are small: one per plan step (owner's request, 2026-12-19).

## Execution approach

M0 and M1a were both built in one session, step by step, with a fresh read-only reviewer at the end
(findings and fixes: [code review](reviews/2026-12-20-m0-m1a-code-review.md)). Keep that for later
milestones; use subagents for independent pieces of work, each with a brief that stands alone.

## What could change the plan

| Trigger | Response |
|---|---|
| AGP 9 built-in Kotlin breaks KSP/Hilt | Opt out of built-in Kotlin (documented flag) and record in libraries.md |
| Reproducibility can't be achieved with zxing-cpp's native libraries | Ship a ZXing-Java build flavour for F-Droid |
| Corpus shows > 5 % false CAUTION on benign URLs | Tune thresholds/data, not code paths; update url-safety-engine.md |
| APK exceeds 8 MB per ABI at M2 | Audit dependencies (APK Analyzer); drop or replace the largest |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
