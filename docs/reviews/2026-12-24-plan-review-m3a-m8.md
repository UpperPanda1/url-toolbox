# Plan review: M3a planned, and M3a to M8, 2026-12-24

**Asked:** critically analyse the roadmap and the next steps, plan step by step how to proceed and what to build, align docs and handoff, keep the UI consistent (owner, 2026-12-24).

**Method:** the notes for M3a against the code; every planned query and the new Undo tried out with this project's own Room in a throwaway worktree; SQLite's, Android's and the W3C's pages read; a mock drawn and compared with the app's
screenshots. Author and reviewer of the plan are the same. Result: [M3a plan](../superpowers/plans/2026-12-24-m3a-library.md), [screens](../design/ui-build-plan.md) §9, [mock](../design/mockups/library.png).

## M3a: what was found before building

| # | Sev | Finding | Evidence | Change |
|---|---|---|---|---|
| W1 | High | **Deleting a folder can delete scans, later and silently.** "Keep scans" spares what is in a folder. Without the folder, old scans are ordinary history again, and the next clean-up, when the app opens, takes them | [measured] 3 of 3 | The question before deleting says so, and so does the Organise card of a scan with nothing set; a test keeps both true |
| W2 | High | **A third way Undo loses something,** besides tags (U2) and a deleted folder (U3): a label given to the same code after it was scanned again | [measured] | All three in M3a's first task; the fix was tried out |
| W3 | High | Organising was planned for the Library only. The brief says it about scanning: "scan … and save them for later, with folders, labels and tags" | [CLAUDE.md] | One folded card, Organise, on the scan's result, too |
| W4 | Med | Search takes words apart at Bengali vowel signs and looks for the pieces anywhere: বাংলা also finds বল লাল. The same with numbers: 192.168 finds 10.1.192.5 168 | [measured] | Pieces of a word are searched as a phrase |
| W5 | Med | Search finds a Wi-Fi network by its password (S12) | [measured] | Never; and a result says why it was found |
| W6 | Med | A label can hide where a link goes: "My bank" in place of the site | [ui-ux.md §6, rule 1] | The site moves to the second line, never away |
| W7 | Med | data-model.md promises eight label colours "see ui-ux.md"; no document names them. Eight can't be told apart by everyone, and red, yellow and green already mean something here | [docs], [measured] | Five, chosen by measuring |
| W8 | Med | Four filters (kind, folder, tag, colour) would need a panel or chips | [ui-ux.md §3.6] | Folders and tags are places behind the words All, Folders, Tags, as in Make; one Kind card; no filter by colour |
| W9 | Low | A "migration test harness" is an exit criterion, but nothing changes in the schema | [code: 1.json] | Moves to the first milestone that changes it; M3a proves the schema is the same |
| W10 | Low | Typed names in the bar would be in the pixel font, which has no Bengali or Arabic and an unreadable B | [ui-ux.md §3.6], [measured: the font file] | The bar says "Folder"; the name stands below in the ordinary font |

## M3b to M8

| # | Sev | Finding | Change |
|---|---|---|---|
| X1 | Med | **Export and import (M3b) stood before two milestones the brief names:** keys for T.LY and TinyURL with SmartLnks (M5b), and VirusTotal (M6). Both can add fields to saved items (expiry, a result), so a file format fixed before them would soon need a second version. Nothing in M5b or M6 needs M3b | **M3b moves behind M6.** The rule is the owner's own from Q11: what the brief names comes first. Cost: until then a library can't be moved off a phone with Android 8 to 11. Part of Q16, the owner can turn it back |
| X2 | High | Seven milestones of screens have never been on a phone (U8) | Unchanged advice: the short list, before M3a's screens. Tasks 1 to 3 of M3a don't depend on it |
| X3 | Med | M5b starts with a phone test of SmartLnks' page (Q17). Without one it can only build the keys and T.LY | Said in next-steps; the test can go with the first phone run once there is a build for it |
| X4 | Low | M8 waits for things that need no code: the release key and the request to F-Droid, whose review takes its own time | Can start any time after the first phone run; noted in next-steps |

M7 is unchanged.

## Code review of M3a, 2026-12-25

A fresh, read-only reviewer read the code after the last task. Nine findings, none high, no crash in ordinary use and no password on show. Each was checked against the code before acting; every fix in the code has a test.

| # | Sev | Finding | What was done |
|---|---|---|---|
| Y1 | Med | Search finds "Работа" or "Über" only when typed with the same capitals: SQL compares ASCII only | Names are compared in Kotlin, without capitals and accents |
| Y2 | Med | Several old scans taken out of their folder, or untagged, go at the next start without a word | The message says so |
| Y3 | Low | A failed Undo throws its offer away | Offered again |
| Y4 | Low | The last item deleted while searching: "Nothing found" stays, without a field to clear it | "Nothing saved yet" |
| Y5 | Low | A huge paste into Search could stop the app | 200 letters at most, in names, too |
| Y6 | Low | TalkBack reads the label's colour before the title, the screen plan said after | The plan was changed: the tile comes first on screen, too |
| Y7 | Low | "Couldn't save it" is still on the card when it is opened again | Starts afresh |
| Y8 | Low | A Wi-Fi password written `P :…` can be found | The code's own parser decides |
| Y9 | Low | After Android ended the app, a dialog may open by itself on the next selection | True, and worse on the Organise card: with what was ticked for another item. Both fixed |

## Not verified

When the plan was reviewed no app code existed. The measurements ran on Robolectric's SQLite; an Android 8 phone has an older one, so the emulators repeat them (done with M3a). Colours were measured, not shown to anyone. Nothing ran on a phone.

Sources: [SQLite FTS3 and FTS4](https://www.sqlite.org/fts3.html) · [SQLite limits](https://www.sqlite.org/limits.html) · [SQLite AUTOINCREMENT](https://www.sqlite.org/autoinc.html) ·
[Tap and press](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/tap-and-press) · [Predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture) ·
[Dialogs in Compose](https://developer.android.com/develop/ui/compose/components/dialog) · [WCAG: use of color](https://www.w3.org/WAI/WCAG21/Understanding/use-of-color.html) ·
[WCAG: non-text contrast](https://www.w3.org/WAI/WCAG21/Understanding/non-text-contrast.html)
