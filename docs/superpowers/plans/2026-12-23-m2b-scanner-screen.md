# M2b: scanner screen, result sheet, history, first Settings

**Goal:** scan a code with the camera or from a picture, understand it, act on it, and find it again; light on the
battery; in the look approved in M1c (owner, 2026-12-23).

**UI plan:** [ui-build-plan.md §5](../../design/ui-build-plan.md). **Rules for every task:** test first, seen failing; one
commit per task; pure rules apart from Android classes; nothing the camera sees or a code says is logged.

## Requirements, checked

| Requirement | What the sources say | Settled as |
|---|---|---|
| Scan QR codes and barcodes | Decoder and parsers exist since M2a | Camera and picture both go through `ProcessScannedCode` |
| Folders, labels, tags | Schema exists; the screens are M3 | One list now; nothing built that M3 throws away |
| Cleaning when a QR code holds a link | Built in M2a | The card crosses out what was removed |
| Battery | CameraX delivers about 30 frames a second and the decoder would read every one | A frame gate, a crop, and a camera that is off whenever it isn't looked at |
| Intuitive | Two screens could trace (sheet and Check) | One: the sheet hands over to Check, already tracing |

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | `camera-compose` 1.7.0's `CameraXViewfinder` has tap to focus and pinch to zoom built in, and picks a `SurfaceView` where it can. `PreviewView` (`camera-view`) would bring `camera-video`, `appcompat` and `fragment` | [code: 1.7.0 sources; measured: POMs] → camera-compose |
| F2 | `KEEP_ONLY_LATEST` is the default; analysis defaults to 640 × 480; frames arrive in sensor orientation with `rotationDegrees`; each must be closed | [verified: developer.android.com CameraX analyze] |
| F3 | zxing-cpp's wrapper reads only `image.cropRect` | [code: 3.2.2 `BarcodeReader.read`] → set the crop, copy nothing |
| F4 | Zoom, torch and focus reset when the camera closes; torch and zoom calls fail when it is closed or has no lamp | [verified: CameraX configuration] |
| F5 | `bindToLifecycle` throws `IllegalArgumentException` without a matching camera, and `IllegalStateException` off the main thread | [code: `ProcessCameraProvider.kt`] |
| F6 | Ask for a permission when the user starts the feature; after a second Deny the dialog no longer appears; "Don't link to system settings in an effort to convince the user" | [verified: Requesting permissions] |
| F7 | A denied result with no rationale before or after means refused for good, or the dialog was dismissed; the API can't tell which | [inference] → both show the "off" state, whose words fit both |
| F8 | `PickVisualMedia` (in `activity` 1.13) falls back to the document picker; read access lasts until the app stops. The Play services backport entry isn't needed | [verified: Photo picker] → not declared (no Google services) |
| F9 | `ACTION_WIFI_ADD_NETWORKS` (Android 11+) takes up to five `WifiNetworkSuggestion`s; the settings screen checks no permission; the builder refuses a non-ASCII passphrase and has no WEP | [verified: Android docs; code: AOSP Settings] |
| F10 | Intents: calendar and contact `ACTION_INSERT`, `ACTION_DIAL`, `ACTION_SENDTO` for `mailto:` and `smsto:`, `geo:` for maps. With no app `startActivity` throws `ActivityNotFoundException` | [verified: Common intents] [inference for dial, smsto: long-standing API] → catch it; no `<queries>` needed |
| F11 | `performHapticFeedback` needs no permission and follows the phone's setting; Compose's Confirm falls back on older Android | [verified: haptics page] [code: `PlatformHapticFeedback`, `ViewCompat`] |
| F12 | Android 13+ confirms a copy itself; a sensitive clip carries `EXTRA_IS_SENSITIVE` | [verified: Copy and paste] |
| F13 | Retained tabs (M1c) keep a hidden tab's ViewModel but not its composition | [code: `UrlToolboxShell.kt`] → a camera bound inside the composition stops when the tab is left |

## Design decisions

- **The camera lives in the composition.** `CameraPane` binds in an effect and unbinds when it leaves. It isn't composed while a
  result, another tab or Settings shows. No flag can leave the camera on.
- **Three pure rules decide the scanning:** `FrameGate` (at most one read per 100 ms), `scanRegion` (which part of a frame the
  square on screen covers), `RescanRule` (the same content is ignored until it was out of view for 1.5 s). `CodeAnalyzer` only joins them.
- **Preview and analysis both ask for 4:3,** so they see the same field and `scanRegion` needs no `ViewPort` and no rebind on
  resize.
- **One result sheet for scanner and Library** lives in `:core:ui`, because features can't depend on each other (ADR-0008).
  The link part of the Check screen's presentation moves there too, so a link looks and behaves the same everywhere.
- **Reading and saving are split** (`ReadCode`, `ProcessScannedCode`): opening an old scan checks it with today's rules and
  doesn't count as a new scan.
- **Undo is a function,** returned by `delete`, so no database type leaves `:core:data`.
- **`@DefaultDispatcher` moves to `:core:data`,** which every feature that computes already needs or can use.
- **Left out on purpose:** automatic tracing after a scan (Q9, opt-in, with the tracer's settings), sharing a picture to the app
  (M7), batch scanning. None is in the roadmap's M2b.

## Tasks

1. **Shared link parts:** move `present` and the link composables from `:feature:check` to `:core:ui`; Check's screenshots
   must not change by a pixel. Move `@DefaultDispatcher`.
2. **Data:** `ReadCode`, manual save, history of every kind, delete with undo, clear with count, retention at start,
   `dynamicColor` setting.
3. **Icons and payload cards:** 12 pixel icons; `Payload.headline`; `payloadView` (pure: rows and actions per kind);
   `PayloadLauncher` (intents); the result sheet.
4. **Scan rules:** `FrameGate`, `scanRegion`, `RescanRule`, camera access state.
5. **Scan view model and picture reader.**
6. **Scan screen:** states, frame, controls, `CameraPane`, the signature moment; manifest and `check_apk.py`.
7. **Library list,** **8. Settings and Licences.**
9. **Shell:** wiring, "Trace" hand-over to Check, Settings and Licences on the back stack, retention at start.
10. **Finish:** emulator tests (camera binding, picture reading), mutation checks, gate, sizes, reproducible build, fresh review, docs, CI.

## Verification

Named tests failing first, then the module's tests. Joins: a router's QR code; a poster with a tracked short link; a Wi-Fi code
with saving off; a picture with three codes; a scan, a look at the Library, a delete, Undo; Trace, then Back. At the end:
testing.md §1, mutation checks on each rule, every picture opened, the emulator workflow, a fresh reviewer. On the phone: the
CHANGELOG's list, with the reading time per frame that debug builds show on the camera.

## As built (2026-12-23)

All tasks are done. What came out differently on screen is in [ui-build-plan.md §5.10](../../design/ui-build-plan.md).

- **Names:** `LinkAnswer` (link card and buttons), `LinkyMessage` (empty states), `CodeRow`, `ToCheck` (a text for Check).
- **F9 was incomplete.** Android's Wi-Fi screen reads who called it and closes itself unless it was started *for a
  result* [code: AOSP `AddAppNetworksActivity`]. Found on re-reading; without it "Connect" would have done nothing.
- **`AppFlowTest`** runs the app as it ships. Its first run found an old crash: a check that failed before its link was
  parsed had no link to show, and the Check screen stopped the app.

**Fresh read-only review of the whole diff**, eight findings, each traced in the code before fixing, each with a test
except 3 and 8, which need a phone:

| # | Finding | Outcome |
|---|---|---|
| 1 | A link with another link inside, handed to Check, was split there; Trace could contact a server its button didn't name | Fixed: it is marked as one link |
| 2 | `http://` alone gave an empty result | Fixed: text |
| 3 | The light and zoom buttons were wrong after the app had been in the background | Fixed: set again when the camera reopens |
| 4 | The Library's sheet was open again after Trace and Back | Fixed: closed first |
| 5 | Handing over a text Check already held kept the link picked earlier | Fixed: a hand-over starts afresh |
| 6 | Opening one of a picture's codes twice counted as two scans | Fixed |
| 7 | "Add contact" dropped the fourth phone number | Fixed: goes in as an extra row |
| 8 | "The camera is off" could stay after choosing "Ask every time" in Android's settings | Fixed: asking is offered again |

Found on my own re-reading: Save stopped by closing the sheet; a failed camera not tried again on return; a big picture
on a small phone; deleting old scans on a full phone stopping the app; hidden characters in email addresses.

**Found by the emulator,** the first place the real camera code ran:

- CameraX refuses to be bound or released off the main thread, so `runCamera` now switches to it itself.
- The camera permission is declared in `:feature:scanner`, the module that uses it, and merges into the app.
- The decoder never throws any more: on the camera's thread an exception would have ended the app.
- On the Android 17 image a test that shows a window crashes the emulator's graphics, so `CameraPaneDeviceTest` runs on
  Android 8, and pushes that touch the scanner run both images.
