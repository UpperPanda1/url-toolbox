# Is the app feature complete? The roadmap after M7a, 2026-12-29

**Asked:** analyse the proposed roadmap critically and check the plan for the next steps; is the app feature complete; what can be added, going by the research into similar apps; plan step by step, build, keep pixel art sleek and buttons small; align docs and handoff; the gate after the building (owner, 2026-12-29).

**Result:** **Yes for the brief:** all five features are built. **No for one half-sentence of it:** "save them for later" is only half true for barcodes and not true at all for links that were checked. Both are closed now, as **M7b**, before the release. After it the app is frozen: nothing new until it has been on a phone. The [plan](../superpowers/plans/2026-12-29-m7b-keep-and-show.md) has seven tasks.

## 1. The brief, held against the code

| Feature | Built | What is missing |
|---|---|---|
| 1 Shorten | spoo.me, is.gd, v.gd, TinyURL, T.LY, SmartLnks by its website | Nothing. The live services are untried |
| 2 Make QR codes | From links, texts and five forms | Nothing |
| 3 Scan and save for later, with folders, labels, tags | Yes | **H1, H2** below |
| 4 Cleaning, VirusTotal | Yes | Nothing |
| 5 Where a link goes | Yes | **H3:** the answer can't be kept |

## 2. Findings

| # | Weight | Finding | Evidence | What changes |
|---|---|---|---|---|
| H1 | High | **The barcode on small packages (UPC-E) is read as plain text.** The reader hands over its 13-digit form, `0012345000065`; our rule for products wants the 8 digits printed under the bars. So: no "Product code", no "Search the web", the wrong icon in the Library. No test used a real answer of the reader for this kind | [measured 2026-12-29 with zxing-cpp 3.2.2, the version in the app: 4 of 4 numbers]; [code: `ProductCodes.upcE`] | The 8 digits, as printed (Task 1) |
| H2 | High | **A saved barcode can't be used again.** Scan a loyalty card or a parcel slip, save it, file it: at the till the app shows a number. "Make QR code" is left out for products, and for the rest it makes a QR code, which a till that expects bars can't read | [code: `Payload.canBeRemade`, `ResultSheet`] | "Show barcode": the same kind of code again, full screen (Tasks 2, 3) |
| H3 | Med | **A link you checked is gone when you leave Check.** Scans, made codes and short links are kept; the one thing the app is named after isn't | [code]; named as the best next step in the [review of 2026-12-28](2026-12-28-app-and-roadmap-review.md) §4 | "Save" at the end of Check (Tasks 4, 5) |
| H4 | Med | **H3 is cheaper before 1.0 than after it.** A file with a kind of item that an app doesn't know loses those items at the import ("make no sense"). Added after 1.0, files of the next version would come into 1.0 with holes. Before it, nobody has such an app | [code: `FileItem.toEntry`] | The new kind goes in now |
| H5 | Low | `data-model.md` lists a content type `OTHER` that never existed in the code | [code] | Corrected |

## 3. What similar apps have, and what we take

Held against the list of the [research](../research/01-competitive-analysis.md) §4; its entries read again 2026-12-29.

| From the research | State |
|---|---|
| 1 to 4, 6 to 10: verdict, cleaning, tracing, pictures, share and "Open with", selected text, tile, full screen, VirusTotal | Built |
| 5: forms, "Must" | Wi-Fi, contact, email, phone, message built. **Place and event aren't**, by the owner's word (Q19). They can be read, not made |
| 11: lists of bad sites | Decided against (Q21) |
| 12: counting scans; a raw view | Counting built. Raw view: no, a tool for experts |
| 13: product look-up | "Search the web" instead |

| New since the research | Who has it | Taken? |
|---|---|---|
| A saved barcode shown full screen | Atharok 1.27.0, since 2026-12-13; it is what Catima, a wallet for loyalty cards, is for | **Yes (H2)** |
| A record of checked links | URLCheck's module "Log" | **Yes, by a tap (H3).** Not by itself: a link somebody sent you may be private, and a list that fills up on its own needs a way to empty it |
| More databases for products | Binary Eye 1.77.4, Atharok | No: more servers to ask |
| Patterns and lists of one's own | URLCheck | No: a screen for experts |

**Left on the table, each only if the owner wants it:** forms for place and event (small, but a date and time need a new kind of control); several codes in a row (touches the camera, which can't be tried here); "open at once" (weakens "look before you open"); "Shorten" in the menu of selected text (that menu has two entries of ours already); a widget (the icon's shortcuts and the tile do its job). They are **M7c** in the roadmap.

## 4. The roadmap, critically

1. **The old plan had one next step, and it isn't Claude's.** "Nothing is left that Claude can do alone" was wrong: H1 shows that faults can be found without a phone, by asking the reader itself. Its Python package is the same C++ code as in the app, so **every kind of code can be tried here**. That goes into the handoff as a method.
2. **The phone run is still the critical path.** Thirteen milestones will never have been on a phone. More features make its list longer and its findings dearer. So M7b takes only what can be proven without one: no camera code, no network, no permission, no library, no change to the database. And then: **feature freeze**.
3. **Building now delays nothing.** F-Droid takes the request from 2027-06-19 at the earliest; 1.0 on GitHub waits for the phone run and the key, not for code.
4. **Order:** phone run → M8b (1.0) → M7c, M5c, M9 if wanted.
5. **The phone list was at thirty steps.** Nobody does thirty steps on the go. It starts with **the first ten** now, which decide whether 1.0 can come out; the others can follow in any order.

## 5. What "Show barcode" must not do

A code that looks right and is refused at the gate is worse than none. So it is only offered when the app can draw exactly what was scanned:

| Left out | Why |
|---|---|
| Codes with GS1 fields, `(01)0952…(10)ABC` | The reader shows them in a form for people; drawn from that, the code would say something else [verified: `Content.cpp`, HRI] |
| Codes that hold bytes, such as many train tickets | The reader writes them as `<NUL><SOH>…` [measured] |
| Anything but plain letters, digits and signs (ASCII) | Which alphabet the original used isn't known any more |
| Code 32 (Italian medicines) | Its text isn't what the bars say |
| MaxiCode, DataBar, Micro QR, rMQR | Our library can't draw them |
| QR codes | "Make QR code" is there already |

## 6. Buttons and pills

No new kind of control, no pill, no fourth key. "Show barcode" is a quiet word in the line that exists; saving a link is the closing line that a scan's result and a made code have, and the same Organise card. The keys stay 40 dp.

## 7. How this was checked, and what wasn't

- Read: the documents that `handoff.md` names, the code of the modules concerned, zxing-cpp's and ZXing's sources, four store pages. Run: zxing-cpp 3.2.2 on 26 made codes.
- CI was green on the last commit before this one [measured: `gh api`, 2026-12-29].
- Not checked: anything on a phone. This review and the plan have the same author.
