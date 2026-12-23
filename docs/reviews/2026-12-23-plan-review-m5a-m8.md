# Plan review: M5a to M8, 2026-12-23

**Asked:** critically analyse the roadmap and the next steps, plan step by step how to proceed, align the docs and handoff, and keep
the UI consistent: pixel art but sleek, buttons and pills not too big (owner, 2026-12-23).

**Method:** the docs against the code on `b5ea57f`; the app's screenshots opened and measured; the services' own pages read again. The
author of the plan and of this review is the same, so it isn't independent. No app code changed.

## Verdict

**The order stands: M5a next.** The milestone was bigger than it needs to be, four joins with the finished app would have broken, and three
later milestones had a wrong dependency, a check nobody here can do, or a missing item. The look is consistent, with one exception (Linky).

**The biggest risk isn't in the plan:** M1b, M1c and M2b have never run on a phone. Each milestone built on top makes a wrong assumption dearer.

## Findings

| # | Sev | Finding | Evidence | Change |
|---|---|---|---|---|
| R1 | High | Three screen milestones, no phone run. Each CI build is signed with a new key, so every update means uninstalling and losing the saved scans, and the download is over 100 MB. That discourages testing, and M3's first database migration could not be tried on real data | [code: `ci.yml`; next-steps 6b] | M5a Task 0: one debug key between CI runs, one small phone file. The phone run doesn't block M5a: its first four tasks are work no phone note can change |
| R2 | High | A saved short link would be useless in the Library: every row reads "spoo.me", and opening one says "Can't tell yet" about a link whose destination we know | [code: `rowTitle`, `ShortenerAnalyzer`] | Own row and card for short links (M5a) |
| R3 | High | Links are cleaned before shortening. People shorten campaign links whose `utm_…` parts are the point; removing them silently breaks their counting | [inference from use; architecture.md §4.3 "optional pre-clean"] | Cleaned first, but shown, with Put back; the top line is exactly what is sent |
| R4 | Med | Back is wrong after a hand-over: Library, "See in Check", Back opens the camera. "Shorten" would add two more such paths | [code: `ShellNavigationTest`] | Back returns to the tab it came from (M5a Task 7) |
| R5 | Med | M5a's scope: own spoo.me server, expiry, password and click limit need settings or pickers of their own, aren't in the brief, and three of the four services don't have them | [services' docs] | Moved to M5b, whose Services page they need anyway |
| R6 | Med | "First use of each service" meant four dialogs. People tap those away | [ui-ux.md §6.2] | The button always names the server; one note, once, says what matters: public, and not deletable |
| R7 | Med | Four milestones each add an action to a link's result, with no rule for where. The row of keys would grow each time | [roadmap M3, M4, M5a, M6] | The rule in ui-build-plan.md §6.6: at most three keys, then quiet words |
| R8 | Med | M6 was listed as needing M1 only. VirusTotal needs the person's own key, so it needs M5b's encrypted key store | [roadmap table] | Dependency corrected. If VirusTotal should come earlier, the key store moves with it |
| R9 | Low | Client-side rate limiting: one person tapping, one request at a time, can't reach any limit | [is.gd 200 an hour, spoo.me 20 a minute] | Dropped. A service that says "too many" rests until the time it names |
| R10 | Low | TinyURL without a key was assumed to take a custom ending. Its docs mention none for the old address | [TinyURL blog] | No ending field for TinyURL |
| R11 | Low | Search would not find a short link by its destination: the index covers `finalUrl`, not `longUrl` | [code: `LibraryItemFts`] | The destination goes in both; no database change |
| R12 | Low | M3's exit "1,000-item list scrolls smoothly" can't be shown here | [no device] | A paging test, and the phone list |
| R13 | Low | ui-ux.md §4 promises "Shorten" in the text-selection menu; no milestone had it | [roadmap] | M7 |
| R14 | Low | is.gd's page doesn't say which HTTP status a JSON error has | [is.gd, read 2026-12-23] | The body decides, the status only when the body says nothing |

## The order, tested again

| Alternative | Why not |
|---|---|
| Wait for the phone run before M5a | Costs time and protects nothing in Tasks 1–4. Task 6, the screen, asks again |
| M6 before M4 and M3 (an offline check misses most phishing on new sites) | Needs the key store and an account at VirusTotal, so it helps fewer people than the QR maker, feature 2 of the brief. Worth asking again after M3 |
| M3 before M5a and M4 | The library would be designed around one kind of item and changed twice |

## The look

Measured on the screenshots (3 px = 1 dp); the full table is in [ui-build-plan.md §6.9](../design/ui-build-plan.md).

- **Keys:** 40 dp everywhere, none stretched. Tab marker 56 × 32. No chips or pills anywhere, and M5a adds none.
- **Linky on empty screens: 151 dp, twice the 75 dp of the mock you approved.** Fixed in M5a Task 1.
- Widths, touch sizes and the title bar are written out several times in the code. One set of names before a sixth screen copies them.
- [Mock of the shortener](../design/mockups/shortener.png), drawn with the app's measured sizes.

## Services, read again on 2026-12-23

spoo.me, is.gd, v.gd and TinyURL's blog loaded; new facts are in
[02-shortener-services.md](../research/02-shortener-services.md) and the [M5a plan](../superpowers/plans/2026-12-23-m5a-shortener.md). TinyURL's terms page is empty
without scripts and stays unread. No request was sent to any service's create address.

## Not verified

Nothing ran on a phone, and no app code changed. That anyone can see the clicks of a spoo.me link made without an account, and that TinyURL's old address
answers in plain text, are inferences for the phone run. The mock is a drawing, not the app.

## For the owner

Nothing blocks the work. Defaults followed unless you say otherwise: Q16 (order, unchanged) and Q18 (M5a's smaller scope) in the
[decisions log](../open-questions.md).
