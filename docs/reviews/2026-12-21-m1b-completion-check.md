# M1b completion check, 2026-12-21

**Asked:** verify everything the M1b plan needed and that it is complete (owner, 2026-12-20).
**Method:** each checkbox of the [M1b plan](../superpowers/plans/2026-12-20-m1b-check-screen-tracer.md),
each row of the screen plan's states ([ui-build-plan.md §4.4](../design/ui-build-plan.md)) and checks
(§4.11), and each M1b exit criterion in the [roadmap](../roadmap.md) was held against the code and its
tests by name. Mutations the plan named for Tasks 1 and 4 were run again on today's code. Same author
as the code (Claude); the independent review is
[2026-12-20-m1b-code-review.md](2026-12-20-m1b-code-review.md).

**Result:** complete. Two gaps were found and closed in this check: the roadmap's public phishing
samples (added) and a missing test for the no-browser state (added). One plan decision changed during
the build and is recorded below.

## Plan tasks

| Task | Evidence | State |
|---|---|---|
| 1 Tracer findings, traced verdict | `VerdictScorerTest`: `score_tracedClean*` (3 negatives), `score_downgrade*`, `score_tlsProblemWithPlainHttp*`. Mutations re-run 2026-12-21: https condition dropped, downgrade family dropped: both killed | Done |
| 2 Public address policy | `AddressPolicyTest`: loopback, RFC 1918, CGNAT, link-local, IPv4-mapped (`::ffff:192.168.1.1`), NAT64 (`64:ff9b::a00:1`) refused; `8.8.8.8`, `2606:4700::1111` allowed; every IPv4 literal form | Done |
| 3 Refresh parser | `RefreshParserTest`: one test per algorithm step, quotes, `javascript:`, attribute order and case, 64 KB of junk, a hostile attribute (review fix), `parse_neverThrows` property test | Done |
| 4 Hop loop and trace verdict | `RedirectTracerTest`: one test per row of url-safety-engine.md §4's outcome table, relative and protocol-relative `Location`, fragment carry-over, cap at 10 and exactly 10, loop, other scheme, cancellation, private literal later in the chain, 20 s budget. `TraceAssessmentTest` for the chain verdict. Mutations re-run: cap off by one, loop check off, downgrade reversed: all killed | Done |
| 5 OkHttp fetcher | `OkHttpHopFetcherTest` (MockWebServer): HEAD then ranged GET, cookies and Referer never sent, 64 KB limit, `Refresh` header, bot check, 6 s server times out, name resolving to 10.0.0.1 blocked, bad certificate, cancellation, a real redirect + meta-refresh chain. `ResolvingProxySelectorTest` (review fix). Kover gate 90 % on `:core:network` | Done |
| 6 Put back | `UrlCleanerTest` `clean_kept*`, `UrlInspectorTest.inspect_putBack_keepsTheNamedParameter` | Done |
| 7 Settings store | `SettingsRepositoryTest`: default false, true after marking, survives a new store on the same file | Done |
| 8 Design system | `PixelArtTest`, `PixelIconTest`, `LinkyTest` (grid sizes, characters, shared body, contrast); icon and Linky screenshot sheets light and dark; swatch chip reads "Looks okay" | Done |
| 9 `:core:ui` | `UrlDisplayTest` (joiners inside the domain only, break points, tokens, real link untouched); verdict card screenshots light, dark, tablet, long link at font scale 2.0 | Done |
| 10 `:feature:check` | `CheckViewModelTest` 17, `CheckPresentationTest` 12, `FindingCopyTest` 7, `CheckScreenTest` 9, screenshots of 9 states light and dark plus API 26, font scale 2.0, tablet, tracer note, cleaned rows open | Done |
| 11 `:app` wiring | `EntryRulesTest` 15 (router, picker incl. "only URL Toolbox" → none, read-only Clean → Check); shell tests: Check tab is the real screen, shared text lands on Check; manifest has no new permission (`check_apk.py`) | Done |
| 12 Gate, review, docs | Gate green 2026-12-20 and again today (CHANGELOG); fresh reviewer; docs updated | Done |

## Screen states (ui-build-plan.md §4.4)

| State | Evidence |
|---|---|
| Empty | screenshot `check_empty_*`; `uiState_initially_isEmpty` |
| No link | `inputChanged_noLink_saysSo`, `typing_noLink_saysSo` |
| Web link | `typing_aLink_showsAVerdict`; screenshots looks okay, careful, danger |
| Non-web, safe / dangerous | `present_safeNonWebLink_canOnlyBeCopied`, `present_dangerousNonWebLink_*`, `dangerousScheme_hasNoOpen`; screenshot `check_notWeb_*` |
| Check incomplete | Engine side: `inspect_analyzerThrows_returnsCautionInsteadOfCrashing`; the screen shows it as a caution card with the incomplete message. No screenshot of its own [code] |
| Tracing, traced, stopped early, no answer | view-model trace tests; screenshots `check_tracing_*`, `check_traced_*`, `check_traceStopped_*`, `check_traceNoAnswer_*` |
| No network | offline stop message, screenshot `check_traceStopped_*` |
| No browser installed | `open_noBrowser_offersToCopyInstead` (**added in this check**) |
| First-trace note | `traceRequested_firstTime_*`, `tracerNoteConfirmed_*`, `trace_firstTime_asksAndCancelContactsNothing`; screenshot `check_tracerNote_light` |

## Roadmap exit criteria (M1b)

| Criterion | State |
|---|---|
| ≥ 300 analyser test cases | 216 URL cases in the analyser and brand tests (M1a count) plus 146 corpus rows, each checked on its own: 362 |
| Tracer: one test per hop outcome | Each row of the outcome table has a test in `RedirectTracerTest` (fake fetcher); the OkHttp transport has its MockWebServer contract tests |
| 20 samples from public phishing lists in the offline corpus, never visited | **Added in this check:** `phishing_public.tsv`, 20 rows from the MIT-licensed Phishing.Database, all caution or danger with their expected warnings (`CorpusTest`). OpenPhish was not used: its terms forbid giving its data to anyone else |
| Phone-test list covers share, text selection, Open with, hand-off, tracing | In the M1b CHANGELOG entry |

## What changed from the plan

- `PendingCheckInput` is scoped to the activity's retained component, not `@Singleton` (review
  finding 2), so one window's shared text can't reach another window.
- A clean destination's verdict replaces the offline verdict only when that verdict is below caution
  (review finding 8); the plan said a trace that reached a page takes the destination's verdict.
- Not built, as recorded in url-safety-engine.md §4: the is.gd `forward.php` shortcut and
  static-JavaScript redirect sniffing.

## Not verifiable here

On-device behaviour (intents, browser hand-off, Custom Tabs, TalkBack, the dialog) and live
shorteners. Both are on the phone-test list in CHANGELOG.md.
