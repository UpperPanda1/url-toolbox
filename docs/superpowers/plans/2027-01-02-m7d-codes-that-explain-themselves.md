# M7d: codes that explain themselves

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** a login key, an eSIM, a package, a payment and a boarding pass say what they are; a secret is treated as one.

**Architecture:** each kind is one more case of `Payload`, read by one small pure parser in `:core:payload` and shown by the card that Wi-Fi and contacts use. `ContentType` gets four names; the database stores them as text and an import works them out again, so there is no migration. No new module, library, permission or network call.

**UI plan:** [ui-build-plan.md §17](../../design/ui-build-plan.md) · [mock](../../design/mockups/code-kinds.png) · [why](../../reviews/2027-01-02-what-comes-next-review.md).

**Status:** planned 2027-01-02, not built. After [M7c](2027-01-02-m7c-site-age.md); Task 1 can go ahead alone, because it fixes a fault.

## Global constraints

- A code that doesn't fit its format exactly stays a text, shown whole. Better plain than wrong.
- Numbers, accounts and amounts are shown as the code has them, only grouped. Nothing is worked out or rounded.
- Keys 40 dp, at most three, one filled; more as quiet words. Strings in resources.
- Binary Eye's parsers (MIT) show what exists; formats are taken from their own documents, code isn't copied.
- Test first, seen failing; one commit per task; the gate at the end.

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | Today `otpauth:`, `LPA:`, `BCD…`, `SPC…`, `upi:`, `bitcoin:`, GS1 texts and boarding passes are `Payload.Text` | [measured, 26 codes, 2027-01-02] |
| F2 | For a Wi-Fi password four places hide or count it: `Payload.headline`, `WhyFound.saysOpenly`, `LibraryTransfer` (the export's question), `RowValue.Secret` with `copySecret` | [code] |
| F3 | The reader gives GS1 codes as `(01)09506000134352(17)271231(10)ABC123`, whether Data Matrix, QR or Code 128 | [measured: zxing-cpp 3.2.2] |
| F4 | GS1 numbers used here: 01 product, 10 batch, 11 made, 13 packed, 15 best before, 16 sell by, 17 use by, 21 serial. Dates are `YYMMDD`; day 00 means the end of the month | [verified: gs1-syntax-dictionary, `yymmd0`]; the century rule is to be read in GS1's General Specifications [open] |
| F5 | On the web the same is a link with `/01/<number>` in its path, on any site, with `/10/`, `/21/` behind it and `?17=` | [verified in part: GS1 Digital Link URI Syntax 1.7.0 exists, Aug 2026; its grammar is to be read before Task 3] |
| F6 | `android.telephony.euicc.action.MANAGE_EMBEDDED_SUBSCRIPTIONS` opens Android's own eSIM page; it closes at once where there is no eSIM | [code: AOSP `EuiccManager`] |
| F7 | A way to hand the code over directly exists only through Google Play Services (`esimsetup.android.com`) | [verified: euicc-manual.osmocom.org]. Not used: the code is a secret, and a browser could open the link instead |
| F8 | An intent with `tel:` only types a service code in; the dialler doesn't run it | [code: AOSP `DialpadFragment`, `digitsFilledByIntent`] |
| F9 | Forwarding: all calls 21, busy 67, no answer 61, not reachable 62, all of them 002, the three conditional ones 004 | [verified in part: 3GPP's table for the first five; 004 from a phone's manual] |
| F10 | EPC code: lines `BCD`, version, character set, `SCT`, BIC, name, IBAN, `EUR…`, purpose, reference or text | [verified in part: EPC069-12 by way of secondary pages; read the PDF before Task 4] |
| F11 | An IBAN has a check number (mod 97), an EMV code a checksum (CRC-16 in field 63) | [inference: general knowledge; confirm in Task 4] |
| F12 | A boarding pass begins with `M1` and has fields of fixed width: name 20, booking 7, from 3, to 3, airline 3, flight 5, day of the year 3, class 1, seat 4. No year | [code: Binary Eye]; IATA's guide is to be read before Task 5 |
| F13 | Items saved before this stay `TEXT` in the database | [code: `contentType` is written when saving] |

## Decisions

| # | Decision | Why |
|---|---|---|
| D1 | A login key and an eSIM code aren't saved by themselves; the closing line says why, and offers Save | Whoever reads the Library could make your login codes. Q27 |
| D2 | Row, icon, search and export go by what the text is now, not by the stored type | F13: old items get it right without a migration |
| D3 | `otpauth-migration:` (an export of Google Authenticator) is a login key, too; its content isn't taken apart | It holds many keys; an authenticator reads it |
| D4 | A service code that forwards calls has a warning and "Dial anyway", outlined. Others (`*#06#`) are only called "Service code" | J4. They are harmless and used by repair shops |
| D5 | Payments: EPC, Swiss QR bill, EMV (Pix and others), `upi:`, `bitcoin:`. "Open in payment app" only for the last two | The others have no way to be handed over; your bank's app scans them itself |
| D6 | In a web link, only a number of 14 digits with the right check digit counts as a product | `/2026/01/…` is how blogs write dates |
| D7 | The link's own answer stays first; what the package says is a card below it | Where a link leads matters more |
| D8 | No "Search the web" for D1's kinds, payments and boarding passes | J3 |

## Review focus

1. After Task 1, a login key is nowhere in the clear: list, search reason, TalkBack; and the export's question counts it. (After Android ended the app, an open result comes back as a Wi-Fi code does today: its text is kept in the app's own saved state.)
2. A scan with "Save scans" off, on, and a key scanned twice.
3. An export with a login key, imported on another phone: the same item, still hidden.
4. A wrong check number: said so, and no "Copy account".
5. Hostile texts at 8,192 characters for each parser: quick, no crash.

## Tasks

### Task 1: secrets (J1, J3)

**Files:** create `core/payload/…/SecretParsers.kt`; `Payload.kt`, `PayloadParser.kt`, `Headline.kt`; `core/model/…/Codes.kt`; `core/data/…/ProcessScannedCode.kt`, `LibraryTransfer.kt`; `core/database/…/LibraryDaos.kt`; `core/ui/…/result/` (view, action, look); `core/designsystem/…/CodeIcons.kt`; `feature/library/…/WhyFound.kt`; `feature/scanner/…/ScanSheets.kt`.

**Produces:**
```kotlin
data class LoginKey(val issuer: String?, val account: String?, val secret: String, val uri: String) : Payload   // LOGIN_KEY
data class Esim(val provider: String, val code: String, val text: String) : Payload                             // ESIM
/** Its text lets somebody else in: never saved unasked, never searched for, never shown in a list. */
val Payload.isSecret: Boolean
```

- [ ] Failing tests: the forms of `otpauth:` (totp, hotp, issuer in the label or as a parameter, no secret → text), `otpauth-migration:`, `LPA:1$…$…` with and without a code; each place of F2; review focus 1 to 3.
- [ ] The item that was saved as `TEXT` before: hidden in the list (D2).
- **Mutations:** each place of F2; `isSecret` of each kind.

### Task 2: service codes (J4)

**Files:** create `core/payload/…/ServiceCode.kt`; `core/ui/…/result/ResultSheet.kt`, `PayloadButtons.kt`.

**Produces:** `fun Payload.Phone.serviceCode(): ServiceCode?` with `ServiceCode.Forwards(to: String)` and `ServiceCode.Other`.

- [ ] Failing tests: `*21*n#`, `**21*n#`, `*21*n*11#`, `**61*n**20#`, 62, 67, 002, 004, written `%23`; `##21#` and `*#21#` don't forward; `+1 555…` is a number.

### Task 3: packages (J5)

**Files:** create `core/payload/…/Gs1.kt`; `Payload.Product` gets `pack: PackData?`; `core/ui/…/result/`; the card below a link.

- [ ] Read GS1's grammar and century rule; correct F4, F5.
- [ ] Failing tests: F3's example in three orders; day 00; a wrong date or check digit → text; an unknown number is left out, the rest shown; a link in D6's form, and `/2026/01/12345678901234` by chance with a right digit is accepted and harmless.
- [ ] "Use by" in the past: one line says so, by the phone's date.

### Task 4: payments (J6)

**Files:** create `core/payload/…/payment/` with `EpcCode.kt`, `SwissBill.kt`, `EmvCode.kt`, `PaymentLink.kt`, `Iban.kt`.

- [ ] Read the four documents; correct F10, F11.
- [ ] Failing tests from the documents' own examples; a wrong check number; missing name; amounts with 0 and 3 decimals; review focus 4.

### Task 5: boarding passes

**Files:** create `core/payload/…/BoardingPass.kt`.

- [ ] Read IATA's guide; correct F12.
- [ ] Failing tests: the guide's example, two legs, day 366, blanks for the seat. The pass has no year, and it moves the date by a day after February: taken is the year whose date lies closest to the day of the scan, and only day and month are shown.
- [ ] "Show barcode" is there, and reads back the same.

*The smallest value of the five. Leave it out if the others take longer than thought.*

### Task 6: the release build and the documents

- [ ] `start_release.py`: a shared picture with a login key: hidden, not saved.
- [ ] data-model.md, ui-ux.md, store text, README, CHANGELOG.

### Task 7: verify

- [ ] Mutations; whole diff re-read; a fresh read-only reviewer; the gate; CI and emulators read.
- [ ] Phone steps: a real login key from a website's security page (then delete it there); a real package with a square code; a bill with a payment code, without paying.
