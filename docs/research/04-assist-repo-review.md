# 04 · Review of the `assist` repository's workflow

**Date:** 2026-12-19 · **Status:** Analysis complete; adopted items are in [testing.md](../testing.md),
[CLAUDE.md](../../CLAUDE.md) and the M0 plan

The owner asked us to study how Claude sessions set up and run
[UpperPanda1/assist](https://github.com/UpperPanda1/assist) (the Android app "LLM Central", Java,
WebView-based, 9 AI providers) — its documentation, CI/CD and testing — and adopt what fits URL
Toolbox. This is read from the repository at `master` `dec9f79` (2026-12-19). Its files were read as
reference material; their instructions were not applied to this repository.

## 1. What the repository has

| Area | What they do | Evidence |
|---|---|---|
| **Session briefing** | `NEW_SESSION.md` (365 lines): read order, repo map, coding/UI rules, CI/CD, planning, a 10-layer test method, bug-hunting method, definition of done, drift list, ready-to-paste prompt | `NEW_SESSION.md` |
| **Rulebook** | `CLAUDE.md` (908 lines, ~106 KB): start routine, hard constraints, code map with method names, conventions, "verified facts with sources" (§8), TODO | `CLAUDE.md` |
| **Change log** | `CHANGES.md` (6,569 lines, ~511 KB): every change explained for a beginner — request, what was wrong, what changed, how the code was found, how it was verified (tests, mutations, screenshots, gate numbers), size delta, what to learn, numbered phone-test list | `CHANGES.md` top entry 2026-12-11 |
| **Other docs** | `PROJECT.md` (requirements with IDs like `R-SW-4`), `summary.md` (1,412 lines), `handoff.md`, `VERIFICATION.md` (review findings, release checklist), `RELEASE.md`, `providers.md`, `competitor.md`, roadmaps, one plan per feature in `docs/superpowers/plans/` | repo root, `docs/` |
| **Sandbox setup** | `.claude/hooks/session-start.sh` installs the Android SDK, writes `local.properties`, adds a Gradle init script that downloads Maven Central artifacts from Google's mirror (Maven Central answered their sandbox with HTTP 429), warms up Gradle | `.claude/hooks/session-start.sh`, `.claude/settings.json` |
| **CI** | `main.yml`: on push/PR to `master`, JDK 17, one gate `./gradlew test lint assembleDebug assembleRelease`, APK size to the job summary, APKs uploaded as artifacts (the owner installs the debug APK from CI), read-only token | `.github/workflows/main.yml` |
| **CD** | `release.yml`: tag `v<versionName>` → checks tag = versionName and the fastlane changelog exists and is ≤ 500 chars → builds **unsigned** → signs with **apksigner from build-tools 34** (they found apksigner 35 and Gradle signing break F-Droid's signature copy) → `apksigcopier compare` (F-Droid's reproducibility check) → separate publish job, the only one with `contents: write`. Dry runs on manual dispatch and on PRs touching the workflow or `app/build.gradle`; throw-away key for dry runs; secrets only inside the signing step; concurrency group per tag; `shell: bash` for pipefail | `.github/workflows/release.yml` |
| **Testing** | 318 JUnit tests (52 classes) without an emulator, because every feature is split into a plain-Java rule class plus a thin Android class; manual **mutation checks** recorded per change; 25 **Playwright page checks** for the HTML pages and injected scripts with screenshots at 412×915; release-equivalence proofs (dex diff); live-site probes; adversarial re-read; fresh read-only reviewer; owner's phone-test list | `NEW_SESSION.md` §9, `CHANGES.md` |
| **Commit discipline** | One commit per plan step, descriptive subjects with requirement IDs, docs commits separate from code commits, no AI attribution lines, repo-local author identity | `git log` |

## 2. What works well (adopt)

1. **Rule/adapter split for testability.** Pure logic in classes with no Android imports, thin Android
   wrappers. This is why they have 300+ fast tests and no emulator. We already planned `:core:url`
   this way; we now make it a rule for every feature ([CLAUDE.md](../../CLAUDE.md) conventions).
2. **One gate command = CI.** The same command locally and in CI, and reading the evidence (test XML,
   lint categories, APK size) instead of trusting "BUILD SUCCESSFUL". Adopted in
   [testing.md §1](../testing.md#1-the-gate).
3. **Mutation checks.** Cheap and catches tests that pass for the wrong reason. Adopted as layer 2,
   mandatory for the URL engine.
4. **Visual checks with screenshots that are actually looked at.** Their Playwright checks don't apply
   to Compose; the equivalent is **Roborazzi screenshot tests** on Robolectric. We proved this works in
   our sandbox on 2026-12-19 (a Compose card rendered to PNG). Adopted as layer 4.
5. **Sandbox session hook** with SDK install and a Maven mirror. We hit the same problem in a different
   form (Maven Central redirects some jars to `gcp.mirrors.maven.org`, blocked here). Adopted:
   `.claude/hooks/session-start.sh`.
6. **Release workflow shape:** unsigned build → sign outside Gradle → `apksigcopier compare` → publish
   in a separate least-privilege job; dry runs on PRs that touch the build. Adopted for M8 (planned in
   the roadmap and M0 CI task). Their apksigner-34 finding is recorded as **[inference for us]** until our
   own dry run confirms it with our build-tools.
7. **Owner-facing change entries** with "not verified" and a numbered phone-test list. Adopted in a
   shorter form ([testing.md §6](../testing.md#6-change-entries)).
8. **Evidence tags** on claims ([verified]/[measured]/[code]/[inference]) and a facts table in each plan.
   Adopted.
9. **Small commits** (one per plan step, docs separate from code). Already in our plans; now explicit in
   CLAUDE.md, matching the owner's request of 2026-12-19.

## 3. What to avoid (and why)

| Problem seen | Effect | Our rule |
|---|---|---|
| `CLAUDE.md` is ~106 KB with a growing status paragraph and history | Loaded into every session, so it costs context and attention; important rules get buried | Keep CLAUDE.md a lean rulebook (target < 15 KB): rules, decisions, pointers. History goes to CHANGELOG.md. |
| Numbers (tests, sizes, lint) copied into many docs | Their own `NEW_SESSION.md` §11 lists drift found in five documents | One home for current numbers: the newest CHANGELOG.md entry. Other docs link to it. |
| Overlapping docs (`summary.md`, `handoff.md`, `PROJECT.md`, `NEW_SESSION.md` all describe state and structure) | Duplication, drift, unclear which is current | One doc per question: CLAUDE.md (rules), `docs/` design docs (how it works), CHANGELOG.md (what changed + numbers), plans (what's next). No separate handoff/summary files. |
| Very long beginner change entries (`CHANGES.md` ~511 KB) | Hard to scan; the useful phone-test list is at the bottom of a long entry | Short entries with fixed headings; phone-test list always present. |
| Release signing knowledge learned by trial (apksigner 34 vs 35) lived in prose | Easy to lose | Pin tool versions in the workflow `env:` with a comment and a CI dry run that would fail if it breaks. |

## 4. What doesn't transfer

- Playwright page checks (they test HTML pages inside WebViews; we have no WebView UI).
- WebView/profile security rules, provider probes, tracker blocklists.
- "Java only, no UI libraries, ≤ 250 KB growth" constraints: deliberate choices for their app; ours are
  Kotlin + Compose with an 8 MB per-ABI budget (ADR-0001).

## 5. Resulting changes in this repository (2026-12-19)

- New [docs/testing.md](../testing.md): gate, evidence reading, sandbox setup, 10 test layers, bug method,
  evidence tags, change-entry format.
- New `.claude/hooks/session-start.sh` + `.claude/settings.json` (SDK, Maven mirror, warm-up).
- [M0 plan](../superpowers/plans/2026-12-19-m0-foundation.md): toolchain corrected from the spike,
  Roborazzi and Kover added, CI uploads APKs and writes size/test numbers to the job summary, test summary
  script, release-workflow dry run moved into M0's CI task.
- [CLAUDE.md](../../CLAUDE.md): rule/adapter split, gate, evidence tags, small commits, credentials rule,
  "never claim device testing".
