# Next steps

**Date:** 2026-12-19 · **Status:** Ready to start M0

All research questions are answered ([decisions log](open-questions.md)), the ADRs are accepted,
and the plan was reviewed ([plan review](reviews/2026-12-19-plan-review.md)). This page is the
short version of what happens next and why in this order.

## Critical path

```
M0 Foundation ──▶ M1a URL engine core ──▶ M1b Check screen + tracer ──▶ M2 Scanner ──▶ M3 Library
     │                                                                       │
     └──▶ M4 QR generator (needs only M0; saving waits for M3) ──────────────┘
                                         M5 Shortener (needs M1b + M3) ──▶ M6 ──▶ M7 ──▶ M8 Release
```

The order front-loads risk: the toolchain (M0 spike), F-Droid reproducibility (M0 CI job) and the
lookalike logic (M1a corpus) are the things most likely to force a redesign, so they come first.

## Immediate steps

| # | Step | Owner | Done when |
|---|---|---|---|
| 1 | Review this plan, then merge the docs branch (or open a draft PR for comments) | You | Docs on `main` |
| 2 | Execute [M0 Foundation plan](superpowers/plans/2026-12-19-m0-foundation.md) — 6 tasks, starting with the toolchain spike | Claude | M0 exit criteria met, CI green incl. reproducibility |
| 3 | Execute [M1a URL engine core plan](superpowers/plans/2026-12-19-m1a-url-engine-core.md) — 8 tasks, test-first | Claude | `koverVerify` ≥ 90 %, corpus results recorded |
| 4 | Write the M1b plan (tracer, Check screen, share/`PROCESS_TEXT`/`VIEW` entry, browser hand-off) using M1a's real APIs | Claude | Plan reviewed |
| 5 | Before M5 ships: run the opt-in live smoke test for TinyURL (and T.LY if you have a token) on your machine, with the token in an environment variable | You | Script output pasted into the PR (no token in it) |

Plans for M2 onward are written when their milestone starts, so they use the code that exists
rather than guesses.

## Gates between milestones

Each milestone ends only when:
1. Its exit criteria in the [roadmap](roadmap.md) are met.
2. CI is green: lint, ktlint, detekt (if kept), unit tests, APK checks, reproducibility.
3. A whole-branch review (fresh reviewer) passes; findings fixed or written down.
4. Docs are updated: CLAUDE.md, the relevant design doc/ADR, CHANGELOG.

## Execution approach

Recommended: **subagent-driven** for M1a (many small interdependent analysers where a fresh
reviewer per task catches type and rule drift), **native** for M0 (mostly build configuration that
is quicker to iterate on in one session). Either way, a final whole-branch review per milestone.

## What could change the plan

| Trigger | Response |
|---|---|
| AGP 9 built-in Kotlin breaks KSP/Hilt | Opt out of built-in Kotlin (documented flag) and record in libraries.md |
| Reproducibility can't be achieved with zxing-cpp's native libraries | Ship a ZXing-Java build flavour for F-Droid |
| Corpus shows > 5 % false CAUTION on benign URLs | Tune thresholds/data, not code paths; update url-safety-engine.md |
| APK exceeds 8 MB per ABI at M2 | Audit dependencies (APK Analyzer); drop or replace the largest |
| A shortener changes or closes its API | Disable that provider via a setting in the next release; fixtures flag it in CI |
