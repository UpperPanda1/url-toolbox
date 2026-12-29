# M7b: keep a link, show a barcode

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** what was scanned can be shown again as the barcode it was, and a link that was checked can be kept.

**Architecture:** the bars come from ZXing core, which the app has already for QR codes, in the pure module `:core:qr`. A kept link is one more kind of library item; the database's schema and the file's version stay as they are. No new screen, module, library, permission or network call.

**UI plan:** [ui-build-plan.md §15](../../design/ui-build-plan.md) · [review that led here](../../reviews/2026-12-29-feature-complete-review.md).

**Status:** built 2026-12-29, [As built](#as-built-2026-12-29).

## Global constraints

- Keys 40 dp, at most three on a result; more as quiet words. Strings in resources, sentence case.
- Test first, seen failing; one commit per task. The gate runs at the end (owner, 2026-12-29); each task runs its own modules' tests.
- A barcode is offered only when it can say exactly what was scanned. When in doubt, it isn't offered.
- Nothing is saved without a tap.

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | zxing-cpp 3.2.2 gives a UPC-E code as format UPC_E with 13 digits: "0", then the 12 of UPC-A | [measured with its Python package: `01234565` comes back as `0012345000065`]; [code: `ODMultiUPCEANReader.cpp`] |
| F2 | Its texts are made for people (`TextMode.HRI`): GS1 codes read `(01)…(10)…`, codes with bytes read `<NUL><SOH>…`, `<U+80>` | [code: `Content.cpp`, `Utf.cpp`]; [measured, the second] |
| F3 | It keeps Codabar's first and last letter, and Code 39's check character | [measured]; [code] |
| F4 | Code 32 is given as "A" and nine digits, which isn't what its bars say; our mapping calls it Code 39 | [code: `ODCode39Reader.cpp`, `ResultMapping.kt`] |
| F5 | ZXing core 3.6.0 writes EAN-13, EAN-8, UPC-A, UPC-E, Code 128, 39 and 93, Codabar, ITF, Data Matrix, Aztec, PDF417. It throws `IllegalArgumentException` for what it can't write. No writer for DataBar, MaxiCode, Micro QR, rMQR | [code: its sources] |
| F6 | An entry of a file whose `kind` an app doesn't know is counted as "makes no sense" and left out | [code: `FileItem.toEntry`] |
| F7 | The database stores kinds as plain text, so one more needs no migration | [code: `LibraryItemEntity`] |

## Review focus

1. A code with GS1 fields or bytes: no "Show barcode", anywhere.
2. A link kept while VirusTotal says "Danger", opened later without a network: not green.
3. The link changes (typing, a trace, a part put back) between the look at the closing line and the tap: what is saved is what the card showed.
4. The same link is in the Library already, as a scan: one item, not two, and "Saved to Library".
5. A very long code in a small window: said so, never drawn cut off.

## Tasks

### Task 1: UPC-E as printed (H1)

**Files:** `core/barcode/…/ResultMapping.kt`, `core/payload/…/ProductCodes.kt`; tests beside them.

**Produces:** `ProductCodes.compressUpcA(upcA: String): String?` stays internal to `:core:barcode` if nothing else needs it.

- [x] Failing test: `result(Format.UPC_E, "0012345000065")` gives `UPC_E` and `01234565`; likewise `0042100005264` → `04252614`, `0123456000070` → `11234570`-style pairs taken from the reader itself, one for each of the four rules of zeros.
- [x] Property test: every 8-digit UPC-E, expanded and compressed, expands to the same number again.
- [x] A 13-digit text that is no UPC-E number stays as it is.
- **Mutations:** each of the four rules.

### Task 2: a barcode from its text

**Files:** create `core/qr/…/BarcodeEncoder.kt`, `core/qr/…/BarcodePainter.kt`; tests `BarcodeEncoderTest`, `BarcodePainterTest`; extend `core/barcode/src/androidTest/…/OwnCodesTest.kt`.

**Produces:**
```kotlin
/** @property isLinear bars only: one row, drawn as high as there is room. */
class Barcode(val width: Int, val height: Int, val isLinear: Boolean) { fun isDark(x: Int, y: Int): Boolean }
object BarcodeEncoder { fun encode(text: String, format: BarcodeFormat): Barcode? }
class BarcodePicture(val width: Int, val height: Int, val argb: IntArray)
object BarcodePainter { fun paint(code: Barcode, width: Int, height: Int, thinnest: Int): BarcodePicture? }
```

- [x] Failing tests: each of the twelve formats of F5 reads back to the same text and format with ZXing's reader; property tests with random texts of each format's alphabet.
- [x] Null for: `(01)09521234543213(10)ABC`, `[)>…`, `<NUL><SOH>`, `a<GS>b`, `<U+80>`, `Grüße`, a control character, `A012345676` as Code 39, a wrong check digit, an odd ITF, QR code, DataBar, MaxiCode, Micro QR, rMQR, OTHER, over 80 characters in bars, over 500 in squares.
- [x] Painter: whole pixels; rim of 11 on both sides of bars, 4 around squares; along the long side when a bar would be thinner than `thinnest` and gets thicker that way; null when it doesn't fit.
- [x] Throwaway check with zxing-cpp 3.2.2, the scanner's own reader, on the same pictures. On the emulators the same as a test.
- **Mutations:** each reason of the second step; the rim; the turn.

### Task 3: "Show barcode" on results

**Files:** `core/ui/…/code/FullScreenCode.kt` (the frame `FullScreen` taken out of it), create `core/ui/…/code/ShownBarcode.kt`; `core/ui/…/result/ResultSheet.kt` (`format: BarcodeFormat?`); callers `ScanSheets.kt`, `OpenedItem.kt`.

- [x] Failing Compose tests: a product and a Code 128 card have the word, a tap shows the barcode and what it says, Close and Back return; a QR code, a GS1 code and a kept link don't have it.
- [x] Screenshots of ui-build-plan.md §15.6, each read back.

### Task 4: a kept link in the library

**Files:** `core/model/…/Library.kt` (`ItemKind.LINK`), `core/database/…/LibraryDaos.kt` (`recordLink`, `watchSaved`), create `core/data/…/KeptLinkRepository.kt`; `transfer/Merge.kt`, `transfer/EntryCheck.kt`; `feature/library/…` (row, sheet, Kind); `app/…/di/LibraryModule.kt`.

**Produces:**
```kotlin
interface KeptLinkRepository {
    /** What the library has with exactly this text, whatever its kind: a kept link first. Follows every change. */
    fun saved(link: String): Flow<Long?>
    /** Null when the phone can't store it. */
    suspend fun keep(link: String, verdict: Verdict): SavedItem?
}
```

- [x] Failing tests: kept, found, kept again (one item, moved up, label stays); a scan of the same text counts as saved; deleted, then not saved; not in "Clear history", not expired after 30 days; found by search; out into a file and in again, twice the same; a file with an unknown kind still leaves the rest.
- [x] `LinkView.rememberedAs(then: Verdict?)`: an old "Careful" or "Danger" stays, with its line; a better old verdict changes nothing.

### Task 5: Save on Check

**Files:** `feature/check/…/CheckUiState.kt`, `CheckViewModel.kt`, `CheckScreen.kt`; `app/…/ui/ShellScreens.kt`.

- [x] Failing view model tests: review focus 2 to 4; a double tap keeps one; a full phone says so.
- [x] Failing test of the whole app: check a link, Save, Library, open it, "See in Check": "Saved to Library".
- [x] Screenshots of §15.6.

### Task 6: the release build uses both

- [x] `start_release.py`: save the shared link and find it in the Library; share a picture with a Code 128, "Show barcode", Close.

### Task 7: verify

- [x] The gate, every new picture opened, mutation checks, a fresh read-only review, the docs.

**What only the owner can check:** whether a till reads the barcode off the phone.

## As built (2026-12-29)

Every task is done. What differs from the plan, and why:

- **Task 1:** the 8 digits come from `asPrinted()` in `ResultMapping.kt`; `:core:payload` stayed as it is.
- **Task 2:** on the scanner's own reader (zxing-cpp 3.2.2) 670 of 672 drawn pictures came back exactly [measured, throwaway]. The other two are one Code 39 text, `e*x>` and a backtick, which that reader can't tell apart from its long form.
- **Task 3:** `CodeReading` carries the finished barcode (`ReadCode.toShow`, off the main thread: the slowest took 39 ms here), so the sheet needs no format.
- **Task 4:** `KeptLinkRepository` got `warn`, and `saved` gives the verdict, too. A kept link's warning goes into an export as `warning`.
- **Task 5:** the logic is in `KeepLink`, beside `LinkScan`.
- `ReadingModule` holds what `LibraryModule` had too much of.

### What the second reviewer found

Read-only, without knowing the author's reasons. Each finding was checked in the code first; all were real.

| # | Finding | What came of it |
|---|---|---|
| 1 | Save a short link, trace it to a bad page: the saved one still "Looks okay" | `warn` also reaches the link that led there |
| 2 | A scan of the link counted as saved, and VirusTotal's warning reached nothing | `warn` covers scans, and their sheet keeps it |
| 3 | The sheet says "Danger, look again in Check", and Check said "Looks okay" | Check keeps the old warning until VirusTotal answers again |
| 4 | GS1 codes with a field number the reader doesn't know come as plain digits; drawn again they lack the mark a till goes by [measured with zxing-cpp 3.2.2: `0512345678`, `8812`, `0100`] | Such a code goes without its kind, so nothing draws it |
| 5 | After Android ended the app, the next barcode opened in the Library filled the screen by itself | The sheet's memory lasts for one run (`InThisRun`); a test with a real activity showed it first. The same for a made code, older than M7b |
| 6 | Undo and an import could turn "Danger" back into "Looks okay" | The worse one stays |
| 7 | A part put back was taken out again by "See in Check" | `ToCheck.putBack` |
| 8 | ZXing can throw more than the two exceptions that were caught; a Library that can't be read ended Check | Both caught |
| 9 | 80 letters gave bars of 0.4 dp on a common phone | No barcode of more than 638 bars |

**What the release build's check found** (Android 16): Check stayed scrolled down at Save when another link was shared, so its verdict was out of sight. `ScreenColumn(about = …)` begins at the top again, in Check and in Make. And a test with random texts failed by chance on GitHub: ZXing sees an EAN-8 inside a few ITFs. It looks for one kind now, with the same texts every time.

**Mutation checks:** 20, all caught in the end. Four were not at first: 5 (Compose's own tester doesn't restore a sheet), the scrolling, and twice that what is known of one link isn't said of another.

**Limits, known:** scanning the same code again makes its row's verdict today's. A warning can only be lifted by deleting the link and saving it again. A code read as one of several parts (structured append) isn't told apart.
