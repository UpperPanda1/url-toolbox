# Plan review — 2026-12-19

**Scope:** everything under `docs/` and `CLAUDE.md` after the owner's decisions of 2026-12-19:
research, architecture, URL safety engine, data model, UI/UX, libraries, ADRs 0001–0008, roadmap,
and the M0 and M1a implementation plans.

**Method:** a separate review pass after the plan was written, reading each document against
(1) the owner's requirements in CLAUDE.md, (2) the external constraints in
[03-requirements.md](../research/03-requirements.md), and (3) a checklist: correctness of each
technical claim, feasibility of each milestone's exit criteria, ordering by risk and dependency,
YAGNI, consistency of names and types across documents, and failure modes a user would hit.
Each finding was fixed in the documents in the same change.

**Limit:** this review was done by the same author (Claude) as the plan, in a dedicated second
pass. It is not a review by a different person or agent. A separate reviewer could still catch
blind spots; the cheapest next opportunity is the first code review in M0.

## Verdict

The overall approach holds up: offline-first URL engine first, Compose + Material 3, zxing-cpp,
OkHttp, Room 3, Hilt, official shortener APIs with bring-your-own-key, privacy by default. The
review found **15 issues** (4 high, 8 medium, 3 low). All are now fixed in the plan or scheduled
as an explicit check. No finding changes the architecture's direction.

## Findings and fixes

| # | Severity | Finding | Fix | Where |
|---|---|---|---|---|
| R4 | High | Reproducible builds were deferred to M8. F-Droid can't change signing keys later, and non-determinism is cheapest to fix when it first appears. | CI job builds the release twice from clean checkouts and compares hashes from M0 onward. | architecture §8, roadmap M0, M0 plan Task 5 |
| R6 | High | Lookalike matching against a flat domain list would flag legitimate country domains (`amazon.de` "looks like" `amazon.com`) and produce many false alarms. | Brand-centric list: each brand with all its official registrable domains; official domains are never flagged; short brand labels excluded from fuzzy matching. | url-safety-engine §3, M1a Task 6 |
| R7 | High | If the user sets URL Toolbox as the default browser (needed to check every tapped link), "Open" via `ACTION_VIEW` or a package-less Custom Tab would resolve back to URL Toolbox and loop. | Query installed browsers with `<queries>` (no `QUERY_ALL_PACKAGES`), exclude our package, open in the user's chosen browser. | architecture §4.2 |
| R9 | High | Verdict model was inconsistent: `UNKNOWN` vs "Looks okay", and SAFE could be shown for an untraced short link that redirects somewhere bad. | Verdicts are `SAFE, LOOKS_OKAY, CAUTION, DANGER`; SAFE requires a traced, all-https, clean chain. | url-safety-engine §1/§6, data-model, M1a Task 1/7 |
| R1 | Medium | Scaffolding all ~17 modules in M0 is premature (YAGNI) and slows the first milestone. | Modules are created when a milestone first needs them; M0 has `:app` + `:core:designsystem`. | architecture §3, ADR-0008, M0 plan |
| R2 | Medium | M1 mixed the pure engine, the network tracer and UI in one milestone, hiding the riskiest logic inside a large change. | Split into M1a (pure-Kotlin engine, test-first) and M1b (tracer, Check screen, entry points). | roadmap, M1a plan |
| R3 | Medium | QRose is a Compose Multiplatform library and can pull JetBrains Compose artifacts alongside AndroidX Compose, adding size and version friction. | Own QR renderer on ZXing `BitMatrix` (Canvas + SVG); QRose kept as fallback. | libraries.md |
| R5 | Medium | Toolchain compatibility was assumed, not checked: AGP 9 built-in Kotlin with KSP/Hilt, and detekt with Kotlin 2.5. | M0 Task 1 is a toolchain spike with documented fallbacks (opt out of built-in Kotlin; drop detekt). | roadmap M0, M0 plan Task 1, libraries.md |
| R11 | Medium | A ≥ 90 % coverage gate was stated without a coverage tool. | Kover added with `koverVerify` on `:core:url`. | libraries.md, architecture §8, M1a plan |
| R12 | Medium | TinyURL's auth header couldn't be confirmed from its docs (JS-only page). | **Resolved 2026-12-19:** TinyURL's OpenAPI 2.4.2 spec confirms Bearer auth and error codes; provider ships with recorded-response tests plus an opt-in live smoke test run by the owner. | 02-shortener-services, roadmap M5 |
| R14 | Medium | ClearURLs regexes run on attacker-controlled input; a huge query string could make cleaning slow. | Input capped at 8,192 chars; performance test for an 8 KB URL (< 50 ms). | M1a Global Constraints, Task 3 |
| R15 | Medium | SmartLnks hand-off loses the result: the app never learns the short link. | "Paste short link" field after the hand-off saves it to the library. | 02-shortener-services, roadmap M5, data-model |
| R8 | Low | The private-address DNS guard doesn't apply when the user routes traffic through an HTTP proxy (e.g. Orbot). | Honour the system proxy, guard the literal host, show "via proxy" on the trace screen. | url-safety-engine §4 |
| R10 | Low | Module `:feature:inspect` vs UI destination "Check" — two names for one thing. | Renamed to `:feature:check` everywhere. | all docs |
| R13 | Low | Room 3 docs highlight `@Fts5`; `@Fts4` support with the platform driver wasn't confirmed. | First step of M3 verifies it; fallback is an FTS4 table created in a migration plus raw queries. | roadmap M3 |

## Checked and kept

| Decision | Why it stays |
|---|---|
| URL engine before scanner | Scanner auto-clean/warnings, inspector and shortener all consume it; as a pure-Kotlin module it is fast to build and test. |
| Compose + Material 3 | Dynamic colour and custom stepped shapes are first-class; APK cost is acceptable after R8 (budget checked at M0/M2). |
| zxing-cpp decode | Best FOSS accuracy and lowest CPU per frame; precedent on F-Droid (Binary Eye). ZXing-Java remains a fallback flavour. |
| OkHttp without Retrofit/Ktor | Tracer needs per-hop control; few endpoints; smallest option and brings the Public Suffix List. |
| Room 3 on platform SQLite | New project, no migration cost; avoids ~1 MB per ABI for bundled SQLite. |
| Hilt | Compile-time graph suits a battery-conscious app; build cost acceptable. |
| Official APIs only, BYOK, SmartLnks hand-off | Owner decision; T.LY's terms forbid unauthorised bots; TinyURL is retiring unauthenticated use. |
| Permissions `INTERNET` + `CAMERA` | Everything else (images, Wi-Fi add, contacts add, sharing) works through system intents and pickers. |
| Expect F-Droid *NonFreeNet* | Honest disclosure; FOSS default provider and offline core keep the label's impact small. |

## Residual risks to watch

- APK size budget (≤ 8 MB per ABI) is an estimate until M0/M2 measure it.
- Lookalike false-positive rate is unknown until the M1a corpus runs; thresholds may need tuning.
- Shortener APIs can change without notice; provider fixtures will detect breakage only when re-recorded.
