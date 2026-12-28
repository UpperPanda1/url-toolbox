# UI/UX design direction

**Date:** 2026-12-19, updated 2026-12-24 · **Status:** Accepted (owner, 2026-12-19; decisions log Q6); §3.6 is the
stronger identity of 2026-12-23, revised the same day to the owner's notes (Q15)

Exact values, components and per-screen plans that implement this direction: [ui-build-plan.md](ui-build-plan.md).

## 1. Brief, restated

- **Subject:** a pocket toolbox for links and codes: scan, check, clean, shorten, make, keep.
- **Audience:** privacy-minded Android users who install from F-Droid; mixed technical skill.
  Many will open the app for five seconds (scan, check, go), a few will curate a library.
- **Primary job:** tell people, fast and honestly, *what a link or code is and where it really goes*,
  then get out of the way.
- **Look:** "cutesy, pixel art, but modern and sleek", with Material You accent colours.

The tension to resolve: pixel art is playful and low-res; the core job is trust and precision.
The answer is to **spend the pixel personality in a few signature places** and keep everything
else crisp, modern Material 3.

## 2. Concept: "a tiny handheld gadget"

Think of a beloved pocket gadget from a handheld game: chunky, friendly, a little pixel creature
living inside it. The *chrome* (shapes of key containers, icons, the mascot, the scan moment) is
pixel art. The *content* (URLs, text, lists, forms) is set in clean modern type with generous space.

## 3. Tokens

### 3.1 Colour

Material You drives the palette on Android 12+ (`dynamicLightColorScheme`/`dynamicDarkColorScheme`).
Below Android 12, or when the user turns dynamic colour off, a branded scheme is generated from
the seed below. Verdict colours are **semantic and fixed in hue**, the same on every phone; they are
not harmonised toward the wallpaper, because that would shift the warning colours (decided 2026-12-20,
[ui-build-plan.md §4.1](ui-build-plan.md)).

| Token | Hex | Role |
|---|---|---|
| Seed / *Bubblegum* | `#FF8FB8` | Brand seed for the fallback scheme; primary accents |
| *Plum Ink* | `#3B2A4F` | Pixel outlines, mascot line art, dark-theme surfaces tint |
| *Marshmallow* | `#FFF6FA` | Fallback light background (a pink-white, not cream) |
| *Mint Chip* | `#4FC9A4` | Verdict: looks okay / no warnings found (never worded "safe", url-safety-engine.md §6) |
| *Lemon Drop* | `#FFC94D` | Verdict: be careful |
| *Cherry* | `#E5484D` | Verdict: danger |

Verdict colour is never the only signal: every verdict also has an icon, a word and a mascot pose.

**Label colours** (M3a): pink, purple, blue, teal, brown, for the tile of an item in the Library. No red, yellow or green, which mean something here. Values: [ui-build-plan.md §9.5](ui-build-plan.md).

### 3.2 Type

| Role | Face | Why |
|---|---|---|
| Display & headlines (≥ 22 sp), big counters | **Pixelify Sans** (OFL-1.1, bundled, subset) | The pixel voice, readable at large sizes, has real weights 400–700 |
| Body, labels, buttons | **Platform sans** (Roboto / the device's system font) | Zero APK cost, best legibility, honours the user's font settings |
| URLs, raw codes, hex | **JetBrains Mono** (OFL-1.1, bundled, Latin subset) | Functional, not decorative: `l`/`1`/`I` and `0`/`O` must be distinguishable when judging lookalikes |

Rules: pixel font never for running text or anything under 22 sp; URLs never truncated in the middle
of the registrable domain; the registrable domain is shown **bold**, the rest in a lighter tone
(the PFA "domain first" idea). Type scale follows Material 3 roles; pixel font replaces only the
display/headline roles.

### 3.3 Shape language: the signature

- **Stepped corners.** A custom Compose `Shape` that cuts each corner as a 2-step pixel staircase
  (step = 4 dp). Widened by §3.6 to what you press. Until 2026-12-23 used *only* on: the verdict card, the scan viewfinder, the primary floating action
  button and the generated-QR frame. Everything else uses standard Material 3 rounded shapes. The
  contrast is what makes the pixel bits feel deliberate.
- **Pixel icons.** A small custom icon set drawn on a 16 × 16 grid, exported as vector drawables and
  shown at 24 dp (crisp at every density). Material Symbols fill the gaps for generic actions.
- **Pixel QR looks.** Classic (black squares), Candy (plum squares with a pink light) and Tiles (plum squares with gaps), the last two with
  stepped corner squares. Chosen by measuring what scans ([ui-build-plan.md §7.4](ui-build-plan.md)): stepped or lighter small squares don't.

### 3.4 Mascot: "Linky"

A small pixel chain-link creature, drawn as in §3.6 since M1c: *happy*, *curious*, *wary*, *alarmed* and *sleepy*. It appears on the verdict card, empty states and errors only,
never as ambient decoration. Drawn in Plum Ink outlines with a fill that follows the primary colour.

### 3.5 Motion

One signature moment: on a successful scan the viewfinder corners snap inward and a short 6-frame
pixel sparkle plays with a haptic tick, then the result sheet rises. All other motion is Material's
standard response motion (sheet expand, predictive-back peek). With animations off (system animator
scale 0 or "Remove animations"), the sparkle is skipped and the sheet appears without movement.

### 3.6 Identity v1: Linky's chain and the pixel keys (built in M1c)

**The owner's line (2026-12-23): "a pixel art theme but with modern and minimal presentation."** Pixel shapes at
Material's own sizes; when in doubt, smaller and quieter.

Why: with stepped corners allowed in four places only, every control stayed stock Material, and the
"handheld gadget" of §2 never showed ([review, 2026-12-23](../reviews/2026-12-23-app-and-plan-review.md) §2). The
owner wants an identity of its own. [Mock](mockups/identity.png) (an HTML drawing, not the app;
[source](mockups/identity.html)).

| Element | Rule |
|---|---|
| **Linky** (replaces the shape in §3.4) | A chubby link in the middle of a chain, a smaller link on each side. The left one is where the link came from, the right one where it goes. Destination unknown: the right link is only dotted. The old shape read as an open padlock |
| **Poses** | *Happy* (nothing found), *curious* (can't tell yet, right link dotted), *wary* (careful), *alarmed* (danger), *sleepy* (empty states). Same body, only the face and the right link change |
| **Redirect list** | Stays as built in M1b: 12 dp squares joined by a thin line. A chain of large links was drawn and turned down as too big (owner) |
| **Pixel keys** | Material's buttons with one-step corners and a 3 dp darker lip, **at Material's size**: 40 dp tall including the lip, as wide as the label, never stretched. Filled for Open, tonal for Trace and Paste, a 1 dp outline for the rest. Pressed, the face sinks onto the lip |
| **Folding sections** | Cleaned and Where it goes each sit on a faint card, a shade darker than the screen, with a bold title. The card grows and shrinks with what's inside (owner) |
| **Selected tab** | A one-step stepped shape instead of Material's pill |
| **Actions on a result** | At most three keys (Open, Copy, Share). Anything more is a quiet word below them ([ui-build-plan.md §6.6](ui-build-plan.md)). No chips, no segmented controls |
| **Linky's size** | 2 dp a pixel everywhere: 80 dp wide with its chain |
| **Stays plain Material** | Text, lists, switches, dialogs, sheets, spacing, small text buttons. If a new element wants pixels, something else gives them up |

**Verdict words** avoid letters Pixelify Sans draws badly: its "B" reads as 8 or G at every weight [measured:
rendered at 400 to 700]. "Be careful" becomes **"Careful"**; the new state is **"Can't tell yet"**. The same check
applies to every new pixel heading and, later, to every translation. Two more rules, for joined letters and numbers, are in
[ui-build-plan.md §12.7](ui-build-plan.md).

**Colour:** the filled key uses `primary`, the tonal key and the selected tab `secondaryContainer`, Linky
`primaryContainer`, so all of it follows Material You. The neutral card uses `surfaceContainerHigh` with
`onSurface`: 14.0:1 in the brand's light scheme [measured]. Struck-out text keeps the full ink colour: dimmed to 80 % it is 3.8:1 on the danger red, under the
4.5:1 it needs [measured].

**Motion:** a pressed key moves 3 dp with no easing, two positions like a real button; instant when
animations are off.

## 4. Information architecture

Bottom navigation (navigation rail on wide windows) with four destinations; settings from the top bar.

| Destination | What it holds |
|---|---|
| **Scan** (start) | Camera viewfinder, torch, zoom, "Scan an image", recent-scan chip |
| **Check** | Paste/type a link → verdict, cleaning diff, "Trace redirects", VirusTotal |
| **Make** | Two halves, *QR code* (text and look) and *Short link* (service and ending), as two words under the title |
| **Library** | All saved items, folders and tags, as three words under the title; labels, search. Export and import are in Settings |

Entry points outside the app: share target for links, texts and pictures, text-selection actions ("Check link", "Clean
link"), "Open with URL Toolbox" for any http(s) link, a Quick Settings tile (Scan a code), shortcuts on the app's icon
(Scan, Check, New QR). All of them land on a screen that exists ([ui-build-plan.md §14](ui-build-plan.md)). Later, if wanted:
"Shorten" for a selected text. A tile that cleans the clipboard was turned down in M7a: it would change it unseen.

## 5. Key screens (wireframes)

### 5.1 Scan

Built in M2b as [ui-build-plan.md §5](ui-build-plan.md) describes ([mock](mockups/scanner.png)); that section wins over
this sketch.

```
┌─────────────────────────────┐
│ URL Toolbox          ⚙      │  top bar over camera (scrim)
│                             │
│     ▛▀▀▀▜                   │
│     ▌    ▐   viewfinder with  │
│     ▙▄▄▄▟   stepped corners  │
│                             │
│   🔦   [ Scan an image ]  1x │
│ ─────────────────────────── │
│  Scan   Check   Make   Library│
└─────────────────────────────┘
```

Camera permission denied → friendly explainer with Linky (sleepy) and two buttons:
"Allow camera" and "Scan an image instead".

### 5.2 Scan / check result (bottom sheet)

```
┌─────────────────────────────┐
│ ▛ Linky(squint)  Be careful ▜│  verdict card (stepped corners, Lemon Drop tint)
│ ▙ shop.example.co/deal…     ▟│  registrable domain bold, mono face
├─────────────────────────────┤
│ ⚠ Uses plain HTTP            │  reasons, most severe first, each expandable
│ ℹ 3 tracking parts removed ▸ │  → diff view (restore any part)
│ ℹ This is a short link       │
│   [ Trace redirects ]        │  explicit network action, host named
├─────────────────────────────┤
│ [ Open ]  Copy  Share  ⋯     │  ⋯ = Shorten, Make QR, Save to folder, Scan with VirusTotal
└─────────────────────────────┘
```

Non-URL payloads get type-specific cards: Wi-Fi (network name, security, "Copy password",
"Connect" via the permission-free `Settings.ACTION_WIFI_ADD_NETWORKS` intent on Android 11+,
copy-password fallback below that), contact (add to contacts via intent, no
permission), event, geo (open in maps app), phone, SMS, email, product code.

### 5.3 Redirect chain

A vertical "path" of pixel stepping stones: each hop shows status code, host (bold registrable
domain) and any finding badge; the last stone is the destination with its own verdict. A banner
lists hosts contacted. "Open destination" opens the final URL, cleaned.

### 5.4 Make → QR code

Planned for M4a as [ui-build-plan.md §7](ui-build-plan.md) describes ([mock](mockups/qr-maker.png)); that section wins over this sketch, which breaks §3.6's
"no chips". Its forms (M4b) are §8 there ([mock](mockups/qr-forms.png)).

Type chips (Link, Text, Wi-Fi, Contact, Email, SMS, Phone, Location, Event) → form → live preview in
the stepped frame → style drawer (module style, colours with contrast check, error-correction level,
optional centre icon) → Save to library / Share PNG / Export SVG / Show full screen (display mode:
max brightness, keep screen on, auto-off when leaving).

### 5.5 Make → Short link

Built in M5a as [ui-build-plan.md §6](ui-build-plan.md) describes ([mock](mockups/shortener.png)); that section wins over this sketch.

URL field (pre-filled from clipboard only after the user taps the paste chip) → provider list with
small badges ("No account needed", "Needs your key", "Open source") → options the provider supports
(alias, expiry, password) → result card with Copy / Share / Make QR. First use of each provider shows
a one-line disclosure: "Your link will be sent to is.gd."

### 5.6 Library

Built in M3a as [ui-build-plan.md §9](ui-build-plan.md) describes ([mock](mockups/library.png)); that section wins over this sketch, whose chips break §3.6.

Search field on top; filter chips (All, Scans, Made, Short links, Favourites, verdict, colour);
folder row; item list with colour label stripe, title or content, small type icon, tag chips.
Multi-select for move/tag/delete/export. Empty state: Linky (sleepy) + "Scan or make something and it
will show up here."

## 6. UX principles

1. **Answer first.** The verdict and the real domain are visible without scrolling or tapping.
2. **Nothing leaves the phone by surprise.** Any network action names the host before it runs.
3. **Explain, don't scold.** Each warning says what was found and why it matters in one sentence.
   The user can always proceed (except for `javascript:`/`data:`/`file:`/`intent:` links).
4. **Undo over confirm.** Deleting items, removing tracking parts and moving items offer Undo
   (snackbar) instead of confirmation dialogs; what can't be undone (clear history, import, deleting a folder or tag) asks first.
5. **Fast paths.** Scan opens instantly; result actions are one tap; frequent actions are reachable
   from the share sheet, tiles and launcher shortcuts.

## 7. Accessibility baseline

- WCAG 2.1 AA contrast on all text. QR codes are always dark on white, also in dark mode.
- Verdicts conveyed by text + icon + colour. TalkBack reads suspicious characters explicitly
  ("Cyrillic small letter a, looks like Latin a").
- Touch targets ≥ 48 dp; supports font scale up to 200 %; layouts reflow, nothing clips.
- Full keyboard/D-pad navigation for tablets and Chromebooks; visible focus indicators.
- Reduced motion respected (see 3.5).

## 8. Copy voice

Plain, friendly, short. Sentence case. Actions named by what they do and kept consistent through a
flow ("Shorten" → "Shortened"). Errors say what happened and what to do ("is.gd is limiting requests
right now. Try again in about a minute, or pick another service."). Linky can add warmth in empty
states, never in warnings.
