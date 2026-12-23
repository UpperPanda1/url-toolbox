# App and plan review, 2026-12-23

**Status:** A1–A17 fixed in M1c the same day ([plan](../superpowers/plans/2026-12-23-m1c-trust-identity.md)); the text below
is the review as it was written.

**Asked:** critically analyse the app as it is (code structure, correctness, UI/UX, pixel-art identity)
and the plan ahead, against the original brief; scraping is now allowed; update the docs and handoff to
the better plan (owner, 2026-12-23).

**Scope:** the code on `770ae87`, all design docs, ADRs, roadmap and handoff, and the screenshot goldens.

**Method:** the gate first, then every production Kotlin file read except a few payload helpers and the build logic.
Each suspected bug was run as a throwaway test in a separate worktree (deleted afterwards; the inputs
are below, so each one can become a real test). Screens were judged from the goldens, opened. Provider
pages were read live. The author of the plan and of this review is the same, so it is not independent.
No production code changed.

## Verdict

- **Structure: good.** Rule/adapter split, small modules, no leaking library types, hostile input
  handled. Nothing needs restructuring.
- **Correctness: strong inside each piece, weak at the joins.** 565 tests pass, yet 11 behaviours a
  person would hit are wrong. The tests check that the code does what the design says; most of these are
  the design itself being wrong for a real situation, or two pieces that were never tested together.
- **UI/UX: clear, but not yet yours.** The verdict card has character. Everything else is stock Material:
  pill buttons, outlined field, plain rows. The cause is our own rule that allows stepped corners in only
  four places, so the plan as written would never have fixed it.
- **Plan: right pieces, wrong order.** The scanner was about to be built on components and verdicts that
  need to change, and the shortener, first in the brief, was fourth of the seven milestones left.

## 1. What is wrong in the app

All **[measured 2026-12-23]** unless tagged otherwise.

| # | Sev | What happens | Evidence | Fix (M1c) |
|---|---|---|---|---|
| A1 | High | **A false all-clear.** A trace that ends on a shortener's own page (countdown page, script redirect) shows the green "No warnings found", our strongest answer, and drops the "This is a short link" reason | `tinyurl.com/abc` answering 200 with `location.href='https://paypa1.com/'` gives stop = Destination, verdict SAFE, destination `tinyurl.com/abc` | A trace that ends on a known shortener has no destination. Detect simple script redirects and say "This page may send you on". Neither can be SAFE |
| A2 | High | An untraced short link is green, "Looks okay", with a happy Linky, though its destination is unknown. That is the case feature 5 exists for | `bit.ly/3xYz` gives LOOKS_OKAY; golden `check_traceStopped_light` | A fifth verdict, `UNKNOWN` ("Can't tell yet"): neutral card, tracing is the main button. It goes in before M2b, because saved scans store the verdict |
| A3 | High | Links glued to other text aren't found: "No link found" | `Link:https://…`, `看这里https://…`, `[site](https://…)`, `see(https://…)`, `url=https://…`, `→https://…`. A full-width comma after a link is swallowed into it | Look for `http(s)://` inside a token, end links at full-width punctuation. A link inside another link's path stays whole |
| A4 | High | Only the first link in a text is checked, and nothing says there are more | `https://www.google.com/ then https://paypa1.com/login` gives LOOKS_OKAY | Say "3 links in this text", let the person pick, and lead with the worst one. Brought forward from M7 |
| A5 | High | Switching tabs throws away the Check screen: link, reasons and trace. The screen plan says "empty or last input" | The Check ViewModel is cleared on `nav_Library`; saved state is back to 0 | Keep each tab's stack. Keep the typed text through process death with `SavedStateHandle` (today it is a plain flow **[code]**) |
| A6 | Med | After sharing a link to the app, Back opens the Scan tab, not the app you came from. From M2b that would start the camera | Share, then Back: `screen_Scan` shown, activity not finishing | An outside link starts with Check alone on the stack |
| A7 | Med | Router and printer pages are "Danger" with an alarmed Linky | `http://192.168.1.1`, `http://printer.local/`, `http://10.0.0.5:8080/setup` | Plain HTTP on a private address counts once: "Careful", with copy that says it is a device on your network |
| A8 | Med | Brand + login word without a hyphen passes | `paypallogin.com`, `loginpaypal.com`, `amazonsupport.com`, `netflixbilling.com`, `applesupport.com` all LOOKS_OKAY; `paypal-login.com` is caught. Such names are about 100 times more common than typos ([Kintis et al., 2017](https://arxiv.org/pdf/1708.08519)) | Brand joined to one of the existing phishing words: CAUTION. The corpus decides whether it stays (0 honest links at danger, at most 5 % at caution) |
| A9 | Med | A server that answers HEAD with 400, 404, 500 or 503 but redirects on GET is reported as broken | HEAD 404 and GET 301 gives `Answer(404)`; only 403, 405 and 501 are retried | Retry once with GET after any 4xx/5xx except 429 |
| A10 | Med | The card shows the link as found, right under the field with the same text, while Open, Copy and Share use the cleaned one. You never see the link you will open | `cardUrl = url`, `actionLink = cleanedUrl` in `CheckPresentation.kt` **[code]**; golden `check_careful_light` | One link on the card, removed parts struck out; the field folds to one line |
| A11 | Low | The "Clean link" text action often opens the app instead of cleaning in place | `https://example.com?utm_source=a`, `https://Example.com/p?…`, `example.com/p?…` all give null: the canonical link isn't in the selection | Keep the matched text in the inspection and replace that |

Smaller, all **[code]**:

| # | What | Where |
|---|---|---|
| A12 | The trace's "stepped" stones are plain squares: `SteppedCornerShape()` falls back to a rectangle under 16 dp and the stones are 12 dp. *The owner likes the squares, so they stay; only the code comment and the unused shape go* | `TraceSection.kt`; golden `check_traced_light` |
| A13 | While tracing, the domain isn't bold (it is once done) | `TraceSection.kt`, `HopRow(it.url, null, …)`; golden `check_tracing_light` |
| A14 | The window theme is always light, so a dark-mode cold start probably flashes white **[inference: needs a phone]**. `core-splashscreen` is in the catalog, unused | `AndroidManifest.xml` |
| A15 | TalkBack doesn't say how serious a reason is; only the glyph does | `CheckSections.kt` |
| A16 | A site that needs cookies often redirects to itself; we call that "Redirects in a loop", caution **[inference]** | `TraceAssessment.kt` |
| A17 | The mixed-alphabet reason shows the engine's English ("latin + cyrillic"), which translations can't reach | `HostAnalyzer.kt`, `FindingCopy.kt` |

**Checked and fine:** tracer privacy (no cookies, no Referer, private addresses refused before and after
DNS), cancellation, refresh parsing, redirect unwrapping, the scan transaction and FTS queries, payload
round trips, backup rules, browser hand-off, and hostile input (an 8,000-bracket link took 274 ms, off
the main thread).

## 2. UI/UX and identity

**First impression:** the coloured card, which is right. The rest of the screen could belong to any app.

| Question | Finding |
|---|---|
| Cute? | Partly. Linky has charm, but the shape reads as an open padlock or a kettle, not a chain link, and an open padlock beside "Looks okay" says the wrong thing |
| Pixel art? | Title, icons, card corners and Linky. No control you press, no list, no motion |
| Modern and sleek? | Yes. Spacing, type and contrast are sound and should stay |
| Material You? | Yes, with verdict colours fixed on purpose |
| Readable? | One real problem: Pixelify Sans draws "B" like an 8 or G, so "Be careful" is hard to read at every weight (400 to 700, rendered side by side). "Careful" avoids the letter |
| Unique? | Not yet |

**Proposal** ([mock](../design/mockups/identity.png), rules in [ui-ux.md §3.6](../design/ui-ux.md)): build on
what the app is about. A redirect chain is a chain, so:

1. **Linky becomes a link in a chain**, with a link on each side. The next link is missing while the
   destination is unknown. The mascot then tells you something.
2. **The trace is drawn as that chain**, one link per hop.
3. **What you press is a pixel key**: stepped corners and a darker lip that sinks when pressed. This turns the
   "tiny handheld gadget" idea in ui-ux.md §2 into something you feel. Text, lists and spacing stay clean
   Material, which keeps it sleek.

**Owner's answer, same day:** the direction is right, but smaller: point 2 dropped (the current redirect list stays),
keys at the original button size. ui-ux.md §3.6 and the mock are updated; the list above is the first proposal.

It costs one shared component, one shape setting and new Linky art; no library. It is a mock in HTML, not the app.

## 3. The plan

| # | Finding | Change |
|---|---|---|
| P1 | M2b would reuse the verdict card, buttons and verdicts that A1, A2, A10 and the identity change, and would store wrong verdicts on your phone | New **M1c, trust and identity**, before M2b |
| P2 | Shortening is feature 1 in the brief but came after the library. "M5 needs M3" stopped being true when M2a built the whole database | Order: M1c, M2b, **M5a**, **M4**, **M3**, M5b, M6, M7, M8. The Make tab fills up first, and the library is then designed around all three kinds of item it holds |
| P3 | M5 mixed easy and hard: keyless services next to key storage and SmartLnks | **M5a**: spoo.me, is.gd, v.gd, TinyURL without a key. **M5b**: keys, TinyURL and T.LY accounts, SmartLnks |
| P4 | Scans save by themselves from M2b, but nothing would let you turn that off, delete a scan or change colours: Settings had no milestone | M2b includes a small Settings screen (save scans, keep history, clear history, colours, licences) and delete with undo |
| P5 | Milestones keep their numbers though the order changed | Renumbering would break links in every older doc. next-steps.md gives the order and the reasons |
| P6 | No phone result is recorded for any milestone; every phone list is still open | Run the short list in [next-steps.md](../next-steps.md) before M2b. CI already uploads an installable debug APK |
| P7 | The docs say the repository is private and ration CI. It is public **[measured: GitHub API]** | Q12 closed; CI advice updated. A scan of the history for keys and tokens found none |
| P8 | is.gd forbids shortening links that are already short ([terms](https://is.gd/terms.php)) | M5a refuses a known short link and offers to trace it first |

## 4. Scraping, now allowed

What the permission changes, service by service (details: [02-shortener-services.md](../research/02-shortener-services.md)):

| Service | Needs scraping? | Plan |
|---|---|---|
| spoo.me, is.gd, v.gd | No, open APIs without an account | Unchanged |
| TinyURL | No. The old keyless address still works, but its links show a countdown page first ([TinyURL](https://tinyurl.com/blog/retiring-our-old-api-endpoint/)) | Now offered without a key, labelled "shows a countdown page"; your own key gives clean links |
| SmartLnks | It is the only way, and a plain request can't do it: their form is behind Cloudflare Turnstile (a "prove you're human" check) and a CSRF token **[measured: page source]** | Try an in-app page: the link is filled in, you press their button and pass their check, the app reads the short link and saves it. Until a phone test passes, the hand-off stays |
| T.LY | Their site refused our automated reading (403), and their terms, read 2026-12-19, forbid scrapers | Your own key. The scraping route would mean posing as their browser extension |

Two lines I kept, whatever the permission: the app doesn't get around a human check, and doesn't pose as
another program. Both get users blocked and give an F-Droid reviewer a reason to refuse. Scraped routes sit
behind the same provider interface with their own fixtures, so one breaking can't affect the others.

## 5. Owner decisions

Q15 to Q17 in the [decisions log](../open-questions.md): the identity, the order, and how SmartLnks works. Each
has a default that work follows.

## Not verified

- Nothing ran on a phone. A14 and A16 are inferences.
- Whether SmartLnks shortens without an account, and whether Turnstile runs inside an in-app page.
- T.LY's current pages (403) and TinyURL's terms (the page came back empty).
- The mock's pressed state and motion exist only as words.
