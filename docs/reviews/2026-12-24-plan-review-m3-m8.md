# Plan review: M4b, and M3 to M8, 2026-12-24

**Asked:** critically analyse the roadmap and the next steps, plan and build the next one, align docs and handoff, and keep the UI consistent (owner, 2026-12-24).

**Method:** the plan against the code; the formats of QR codes read in their RFCs and in Android's own source, and measured with a second reader; the library's code read for what M3 needs. Author and reviewer
of the plan are the same; the code had a fresh reviewer (last section).

## M4b: what the sources changed

| # | The plan or an older note said | What is true | Result |
|---|---|---|---|
| T1 | A Wi-Fi form asks for the security (every app we compared does) | Codes for WPA, WPA2 and WPA3 are the same; an open network is one without a password. `T:SAE`, which some systems write for WPA3, is refused by some phones | Two fields and a switch, no question most people can't answer |
| T2 | "`CardWriter` escapes phone numbers and links as if they were text" (open since M2a) | That is what the format asks for, and other readers undo it | No change; a test with ZXing's reader keeps it |
| T3 | Contacts are written right | A contact without a first and last name had no `N` line, which vCard 3.0 requires, and one with only a company had no name | Fixed |
| T4 | Numbers go in as typed | Spaces aren't allowed in `tel:` links and show up as `%20` in some scanner apps | Taken out, with invisible marks and other alphabets' digits |

## M3 to M8: findings

| # | Sev | Finding | Evidence | Change |
|---|---|---|---|---|
| U1 | High | **M3 is two milestones.** Folders, tags, labels, search, filters, favourites, multi-select with Undo, clearing, JSON and CSV export and import. The brief names folders, labels and tags | [CLAUDE.md, roadmap] | **M3a** organise (folders, tags, labels, search, multi-select), **M3b** take it along (export, import, clear library). Order unchanged |
| U2 | High | **Undo would lose tags.** Deleting an item deletes its tag links with it, and `putBack` restores only the item. Harmless until tags have a screen | [code: `LibraryItemDao.take`, `putBack`], [measured with a throwaway test] | First task of M3a, before any tag can be given |
| U3 | High | **Undo could stop the app.** Delete an item, delete its folder, tap Undo: the item goes back with a folder that is gone, which the database refuses | [measured with a throwaway test: `FOREIGN KEY constraint failed`]. Not reachable today: nothing in the app gives an item a folder | Same task: put back without the folder |
| U4 | Med | The tag and folder DAOs can add and delete, not rename, unlink, move or list all tags | [code: `FolderDao`, `TagDao`] | Named in M3a |
| U5 | Med | ui-ux.md §5.6 plans filter chips and tag chips; §3.6, approved later, allows no chips | [docs] | §5.6 marked; M3a's screen plan finds the form: folding card and radio rows, as everywhere |
| U6 | Med | Favourites aren't in the brief and are a fourth way to say "keep this", beside folder, tags and label | [CLAUDE.md], [inference] | Left out unless the owner wants them (Q20). The column stays, unused |
| U7 | Low | Search matches a Wi-Fi password without saying why (S12), and an export holds passwords (S13) | [code] | Still open for M3a and M3b |
| U8 | High | **Six milestones of screens have never run on a phone.** Every finding there gets dearer with each layer on top | [CHANGELOG] | Unchanged advice: the short list before M3a's screens. M3a's first tasks (U2 to U4) don't depend on it |

M5b, M6, M7 and M8 were checked against the review of the same morning; nothing in M4b changes them.

## Code review of M4b

A fresh, read-only reviewer read the whole change. Nine findings, none high; each was checked against the code before acting.

| # | Finding | What was done |
|---|---|---|
| V1 | A contact's phone with words, "555 0100 ext 5", was pulled together into "5550100ext5" | Stays as typed |
| V2 | Two numbers in a message's To became one | A list, as for email; two glued together aren't accepted |
| V3 | `example.org/go?u=https://…` got no `https://` | Only a scheme at the start counts |
| V4 | `mailto:` and `<…>` stayed in an address | Taken off, with invisible marks |
| V5 | A shown password stayed on show when the form couldn't fold | Hides when its field is left |
| V6 | Forms that end in a message don't fold from the keyboard | As the text field does; the screen plan says so now |
| V7 | After turning the phone the first field had the keyboard: the rest of a password went into the network's name | No field has it |
| V8 | `FieldChanged.toString()` held the password | It doesn't |
| V9 | No pictures of a filled email and phone form | Added, and scanned |
| V10 | Suspicion: the keyboard may cover the lower fields | True, on every screen since M1b. Fixed ([plan, As built](../superpowers/plans/2026-12-24-m4b-qr-forms.md)) |

## Not verified

Nothing ran on a phone. How iPhones read a text message code (`sms:` with a text) is disputed among sources and on the phone list. The Wi-Fi Alliance's own document needs a login; its rule for WPA3 is quoted from a bug report with its fix and from
a blog, and agrees with what Android's code does.

Sources: [ZXing barcode contents](https://github.com/zxing/zxing/wiki/Barcode-Contents) · [RFC 2426](https://www.rfc-editor.org/rfc/rfc2426) · [RFC 6350](https://www.rfc-editor.org/rfc/rfc6350) ·
[RFC 3966](https://www.rfc-editor.org/rfc/rfc3966) · [RFC 5724](https://www.rfc-editor.org/rfc/rfc5724) · [RFC 6068](https://www.rfc-editor.org/rfc/rfc6068) ·
[AOSP WifiNetworkConfig](https://android.googlesource.com/platform/packages/apps/Settings/+/refs/heads/main/src/com/android/settings/wifi/dpp/WifiNetworkConfig.java) ·
[AOSP WifiConfigurationUtil](https://android.googlesource.com/platform/packages/modules/Wifi/+/refs/heads/main/service/java/com/android/server/wifi/WifiConfigurationUtil.java) ·
[AOSP vCard reader](https://android.googlesource.com/platform/frameworks/opt/vcard/+/refs/heads/main/java/com/android/vcard/VCardParserImpl_V30.java) ·
[KDE bug 514026](https://bugs.kde.org/show_bug.cgi?id=514026) · [Most WPA3 Wi-Fi QR codes are broken](https://stevetech-me.pages.dev/posts/wifi-qr-codes-are-broken)
