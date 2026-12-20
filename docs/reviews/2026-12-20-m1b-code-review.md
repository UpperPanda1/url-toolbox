# Code review — M1b (redirect tracer and Check screen), 2026-12-20

**Scope:** every commit on `claude/url-toolbox-research-plan-3c1m1z` from `eb30f0f` (settings store)
to `1754ede` (M1b docs): `:core:url` tracer, `:core:network`, `:core:datastore`, `:core:designsystem`
art, `:core:ui`, `:feature:check` and the app's entry points.

**Method:** a fresh, read-only reviewer (feature-dev code-reviewer) read the whole diff against
CLAUDE.md, the M1b plan and url-safety-engine.md. Each finding was then checked by the author
(Claude) before acting: reproduced with a test where it was a bug, or argued from the code where it
was a judgment. Every fix has a test written first and was mutation-checked.

## Verdict

12 findings, the last in three parts: 11 fixed, 3 accepted and documented. The most serious (a page
that could freeze the app for tens of seconds) was confirmed by measurement before it was fixed.

| # | Finding | Checked | What was done |
|---|---|---|---|
| 1 | The refresh parser's attribute pattern backtracks on a long name with no value, and runs on the main thread | **Confirmed** [measured]: a meta tag with a 60,000-letter attribute took 37.7 s | Pattern made possessive and anchored to a word start (linear: 240,000 letters in 6–13 ms); test with a 1 s bound. The trace flow now runs on the default dispatcher (`flowOn`) so parsing never blocks the screen |
| 2 | `PendingCheckInput` is a process singleton, so text shared into one window can land in another window's Check screen | Confirmed [code] | Scoped to the activity's retained component |
| 3 | A reason found on a hop of a trace is worded with the pasted link's host and domain | Confirmed [code] (only the brand-in-subdomain and user-info sentences use them) | `CheckView.reasons` pairs each finding with the inspection it came from; tests for an offline and a hop reason |
| 4 | An HTTP proxy given by name (Orbot on `localhost`) is looked up through the tracer's guarded DNS and refused as private | **Confirmed** [measured]: the new MockWebServer-as-proxy test fails without the fix | `ResolvingProxySelector` resolves the proxy's own name with the system resolver; SOCKS and resolved proxies pass through unchanged |
| 5 | During the 150 ms typing pause, Trace uses the check of the previous text | Confirmed [code] | The view model keeps the text and kept parameters with each check; a tap waits for the check of the current text |
| 6 | Offline is reported by Android as an unknown host, so "That site's name doesn't exist" can be wrong | Confirmed [inference: `UnknownHostException` is thrown for both] | Copy now covers both: "We couldn't find that site. Check your connection, or the name may not exist." No new permission (checking connectivity would need `ACCESS_NETWORK_STATE`) |
| 7 | A hop with no answer is labelled "Not contacted" | Confirmed [code] | "No answer", except the last hop of a private-address stop, which keeps "Not contacted"; new screenshots checked |
| 8 | A trace that reaches a clean page replaces an offline caution or danger verdict | Confirmed [code] | A destination's verdict is used only when the offline verdict is below caution; otherwise the worse of the two |
| 9 | A trace that times out before any hop finishes adds a plain-HTTP caution | Confirmed [code] | No finished hop says nothing about transport; test added |
| 10 | A trace keeps running while Settings is open | Accepted | The trace lives in the Check screen's view model, which survives a move to Settings by design (back returns to the result). It is bounded by the 20 s budget and cancelled when the screen leaves the back stack |
| 11 | A double tap on Trace starts two traces | Confirmed [code] | A tap is ignored while a trace or an earlier tap is in progress; new text drops a waiting tap |
| 12a | The chooser's list of browsers is worked out but never passed to the chooser | Confirmed [code] | Accepted, with the doc corrected: the chooser shows every app that can open that exact link except URL Toolbox, so it can include a site's own app (such as a video app for its links) besides browsers. The person picks in the chooser, and a site's own app is a fair choice there. The computed list still decides between launching directly and showing the chooser. On the phone-test list |
| 12b | `CleanTextActivity` restarts its work on rotation | Accepted | `lifecycleScope` cancels the first run; the work is one offline check (under 10 ms), so a repeat costs nothing visible |
| 12c | An empty `Location` header is treated as a loop | Confirmed [code] | A blank `Location` is a broken redirect; test added |

## Mutation checks on the fixes

All mutants killed: presentation 3 of 3 (verdict floor, hop wording, de-duplication), proxy 3 of 3
(selector installed, name resolved, SOCKS left alone), view model 5 of 5 (fresh check, kept
parameters, both busy guards, waiting tap dropped).
