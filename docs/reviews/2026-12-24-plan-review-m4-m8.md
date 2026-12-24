# Plan review: M4 to M8, 2026-12-24

**Asked:** critically analyse the roadmap and the next steps, plan step by step how to proceed and what to build, align the docs and handoff, and keep the UI
consistent: pixel art but sleek, buttons and pills not too big (owner, 2026-12-24).

**Method:** the docs against the code on `de2aa87`; the app's screenshots opened; Android's and ZXing's own pages read; and, new this time, the QR maker's riskiest assumptions measured
with real encoders and readers before planning on them. The author of the plan and of this review is the same, so it isn't independent. No app code changed.

## Verdict

**M4 is the right next step, but not as the roadmap had it.** Half of it (nine forms, a colour picker, error-correction levels, a centre picture, SVG) isn't in the brief, and part of it would have made codes that
scan worse. M4 is now **M4a**, the QR maker of the brief, planned to the last word and test; and **M4b**, the forms, after the features the brief names.

**The biggest risk is the same as yesterday, and bigger:** four milestones of screens (M1b, M1c, M2b, M5a) have never run on a phone, and the four services were never asked. The phone lists have grown to 36 steps, which
nobody does in one go. [next-steps.md](../next-steps.md) now has a short list of the ones that could change what comes next.

## Findings

| # | Sev | Finding | Evidence | Change |
|---|---|---|---|---|
| S1 | High | **Text outside Western European letters would be lost.** ZXing's default turns Bengali, Japanese, Arabic and emoji into `????`, without an error | [code: ZXing `Encoder`], [measured] | UTF-8 whenever a text isn't plain ASCII; first test of the milestone |
| S2 | High | **The roadmap's looks scan worse.** Stepped small squares: a second reader's rate at a distance falls from 25 to 7 %. Lighter colours: from 57 % in poor light to 33 (green), 18 (berry) and 0 (pink). A picture in the middle costs reading even with a bigger code | [measured: `tools/design/measure_qr_looks.py`] | Three measured looks; no colour picker, no centre picture. Stepped **corner** squares cost nothing and stay |
| S3 | High | **M4's size.** The brief says "from a URL or plain text". Nine forms need pickers for dates and places, and would hold up folders and tags (brief) by a milestone | [CLAUDE.md, roadmap] | M4a and M4b. What the forms are most wanted for, one's own Wi-Fi, works from M4a on by scanning a code and tapping "Make QR code" (Q19) |
| S4 | Med | Candy, as sketched, wasn't readable in *perfect* pictures of some codes: its light touched the middle of the square, where readers look | [measured] | A 5 × 5 grid with the light off the middle: 0 of 2,265 pictures unread |
| S5 | Med | ui-ux.md §5.4 has "type chips" and a "style drawer"; §3.6, written later, allows no chips | [docs] | One field, a folding card with radio rows; no new control |
| S6 | Med | A handed-over Wi-Fi code would show its password in the folded field, which repeats the text | [code: `LinkInput`] | The field shows "Wi-Fi · Cafe Pixel" |
| S7 | Med | "Make QR code" from a parsed code would drop what the parser doesn't keep | [code: `Payload`] | The text as scanned is handed over (a link as its card shows it) |
| S8 | Med | The encoder was meant for `:core:barcode`, which brings CameraX to everything that uses it | [code] | New pure module `:core:qr` (ADR-0002, ADR-0008 amended) |
| S9 | Med | `FileProvider` used as it is crashes on some devices, and Android 18 stops granting access to shared pictures by itself | [verified: developer.android.com] | A subclass, and an explicit permission flag |
| S10 | Med | This session began on a copy 81 commits old, and would have planned a milestone that was already built. It happened before (handoff.md §8), and the start prompt in use lacked the line that prevents it | [measured] | The session hook will say so (M4a Task 0) |
| S11 | Low | "The last half used first" (§6.8) needs a stored setting, read before the tab can draw: a flicker | [inference] | Lasts while the app is open |
| S12 | Low | M3: the search index covers a code's whole text, so typing part of a Wi-Fi password finds that network without saying why | [code: `LibraryItemFts`] | A decision for M3's plan |
| S13 | Low | M3: an export holds Wi-Fi passwords in plain text; no document says so | [data-model.md §6] | M3 says it before writing the file |

## The order, tested again

M4a, M3, M5b, M6, M4b, M7, M8. The rule is the owner's own from Q11: what the brief names comes before extras.

| Alternative | Why not |
|---|---|
| Forms (M4b) right after M4a | The Make tab would be finished in one go, and our own comparison with other apps calls forms a "must". But folders and tags wait for it. A real choice: Q19 |
| M3 before M4a | The library would be designed around two of its three kinds of item, then changed |
| M6 before M3 | Needs M5b's key store, and an account at VirusTotal. Still worth asking after M3 |
| Stop until the phone run | M4a's first four tasks don't depend on any phone note. From Task 5 on it asks again |

## The look

- **Consistent:** keys 40 dp, folding cards, radio rows and quiet words are the same parts on every screen, checked on the app's own pictures. The [mock](../design/mockups/qr-maker.png) uses only these; its keys measure 40 dp, the two words 32 dp like the tab
  marker, Linky 80 dp.
- **One frame, not two:** the first drawing had the white square inside a framed card. Now the square is the card.
- **Two keys, not three:** Share and Save picture; Full screen is a quiet word and a tap on the code.
- The codes in the mock are real and were read back from the picture, also in dark mode.

## Not verified

Nothing ran on a phone, and no app code changed. The camera in the measurements is made up: it ranks looks against each other and says nothing about a real phone. One figure is from 80 pictures, so differences under about 10 points mean nothing. That a full-screen
window may set the brightness is an inference for the phone list.

## For the owner

*Answered the same day: the forms come right after M4a, before M3 (Q19). The order above was my proposal.*

Nothing blocks the work. New: **Q19**, when the forms come. Still open, with defaults: Q14, Q16, Q17, Q18 ([decisions log](../open-questions.md)).

Sources: [ZXing 3.6.0](https://github.com/zxing/zxing/releases/tag/zxing-3.6.0) ·
[ZXing barcode contents](https://github.com/zxing/zxing/wiki/Barcode-Contents) ·
[FileProvider](https://developer.android.com/reference/androidx/core/content/FileProvider) ·
[Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-all) ·
[Sharing simple data](https://developer.android.com/training/sharing/send) ·
[Documents and files](https://developer.android.com/training/data-storage/shared/documents-files) ·
[Keep the screen on](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on) ·
[QR code margin](https://www.qrcode.com/en/howto/code.html) and [error correction](https://www.qrcode.com/en/about/error_correction.html)
