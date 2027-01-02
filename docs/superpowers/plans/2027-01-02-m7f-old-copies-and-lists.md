# M7f: an old copy of a dead page, and a list from the Library

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** a link that leads nowhere any more offers its old copy on web.archive.org, and selected items of the Library can be copied or shared as one list.

**Architecture:** two pure rules (`oldCopiesOf` in `:core:url`, `asList` in `:feature:library`) and three quiet words on screens that exist. No new module, library, permission or request of the app's own.

**UI plan:** [ui-build-plan.md §18](../../design/ui-build-plan.md). Asked for by the owner on 2027-01-02, out of the [later list](../../reviews/2027-01-02-what-comes-next-review.md) §3.

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | `https://web.archive.org/web/*/<link>` lists the days on which a page was kept. The Internet Archive's help describes this form; the shorter ones that lead to the newest copy are only known from others | [verified in part: help.archive.org by way of a search]; the site can't be reached from the sandbox |
| F2 | A trace ends at a dead page with 404 or 410, or because the name doesn't exist | [code: `TraceStop.ServerAnswered`, `FailReason.NAME_NOT_FOUND`] |
| F3 | The Library's bar for selected items has three keys, which is the most a row may have | [code]; ui-build-plan.md §6.6 |
| F4 | Android hands texts between apps in transactions of 1 MB at most, and a bigger one stops the app | [verified: developer.android.com, `TransactionTooLargeException`] |
| F5 | On Android 8 to 12 every copy is confirmed with "Link copied", also that of a password | [code: `Copier`, `strings.xml`] |

## Decisions

| # | Decision | Why |
|---|---|---|
| D1 | Only for 404, 410 and a name that doesn't exist. Not for a slow site, no connection or a server's own trouble | Those pages are still there |
| D2 | The browser opens the page; the app contacts nobody | As "See the report" (M6) |
| D3 | The link goes there without name, password and what follows `#` | Nobody else's business, and no page depends on them |
| D4 | One item, one line: a link as it is, a text without its line breaks, anything else what its card says | Pastes into a note or a spreadsheet |
| D5 | Passwords and keys are never in a list; such an item is there by its name | Somebody who shares ten items may not think of the one Wi-Fi among them |
| D6 | More than 100,000 characters: said so, nothing copied | F4, with room to spare |
| D7 | "Link copied" becomes "Copied" | F5: it was wrong for texts already |

## Tasks

- [x] **Task 1:** `oldCopiesOf` and the word in "Where it goes", test first.
- [x] **Task 2:** `asList`, "Copy list" and "Share list", test first.
- [x] **Task 3:** pictures, whole-app look, documents.

## As built, 2027-01-02

As planned. "Copy list" and "Share list" stand below the three keys, like the quiet words under a result; the bar is one line higher for it. 3 tests of the link, 2 of the word in Check, 6 of the list, 3 of the bar; five new or changed states recorded and looked at.

Two limits, known and left: Android gives the same answer for a name that doesn't exist and for a phone without a connection, so the offer can also stand there then; the line above it says "Check your connection, or the name may not exist". And a link that itself holds a name and password (`https://name:password@…`) is in a list as it is, like with "Copy"; Check warns about such links.

22 deliberate breakages in M7f and in what the review changed: 21 caught at once, one showed a missing test.
