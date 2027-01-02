# UI/UX build plan

**Date:** 2026-12-20 · **Status:** Accepted for M0 (design system and shell); later screens are planned
here before their milestone starts.

The owner asked for "in depth step by step planning for UI/UX look and logic" that follows their design
language, done before implementing (CLAUDE.md, *Owner's standing instruction for building*). This
document is that plan. [ui-ux.md](ui-ux.md) stays the design language (concept, tokens, screens);
this file turns it into exact values, components, states and checks, one milestone at a time.

How each screen section is written, so every later screen gets the same depth:

1. **Job:** what the person came to do, in one sentence.
2. **Layout:** regions top to bottom, phone and ≥ 600 dp widths.
3. **States:** empty, loading, error, success (and permission states where they exist).
4. **Copy:** every string, in sentence case (ui-ux.md §8).
5. **Design language:** where the pixel accents appear and where plain Material 3 is used.
6. **Accessibility:** reading order, labels, touch targets, font scale 2.0, contrast.
7. **Motion:** what moves, and what happens with animations off.
8. **Checks:** the tests and the screenshots that prove it, and what goes on the phone-test list.

## 1. Facts this plan rests on

| # | Fact | Tag |
|---|---|---|
| F1 | Dynamic colour (`dynamicLightColorScheme`/`dynamicDarkColorScheme`) exists from API 31; below that a fixed scheme is needed. | [verified: developer.android.com, Compose Material 3 theming] |
| F2 | Compose `Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(n)))` drives a variable font's weight axis; variation settings work from API 26. | [verified: developer.android.com, Compose text fonts] |
| F3 | Pixelify Sans (Stefie Justprince) and JetBrains Mono are OFL-1.1 with no Reserved Font Name, so a subset may keep the family name. Weight axes: Pixelify Sans 400–700, JetBrains Mono 100–800. Both cover Latin, Greek and Cyrillic. | [measured: google/fonts `ofl/` files, fontTools, 2026-12-20] |
| F4 | JetBrains Mono ships programming ligatures (`calt`), which can merge characters such as `//` or `->`. A URL shown to judge lookalikes must show every character as itself. | [measured: GSUB table] [inference: risk for URLs] |
| F5 | Brand fallback colours are generated with `tools/design/generate_fallback_scheme.py` (materialyoucolor 3.1.0, a port of material-color-utilities), Material spec 2021, Fidelity variant, primary from Bubblegum, tertiary from Plum Ink. Fidelity keeps the seed itself as `primaryContainer` (#FF8FB8). | [measured] |
| F6 | Tonal Spot from the same seed gives a muted rose with no visible Bubblegum, and Fidelity's automatic tertiary is green (#1B6D29), which could be mistaken for the "looks safe" verdict. A Plum Ink tertiary avoids both. | [measured] |
| F7 | Contrast (WCAG formula): Plum Ink #3B2A4F reaches 6.27:1 on Mint Chip and 8.41:1 on Lemon Drop but only 3.29:1 on Cherry; white reaches 3.91:1 on Cherry. Deep Plum #1A0E20 reaches 9.07, 12.16 and 4.76:1 on Mint, Lemon and Cherry. | [measured] |
| F8 | On a light surface (#FFF6FA) Mint and Lemon fills are 1.94:1 and 1.44:1, under the 3:1 that WCAG 1.4.11 asks of a component's edge. On the dark surface they are 9.03:1 and 12.12:1. | [measured] |
| F9 | Material 3's default type scale puts display at 57/45/36 sp and headline at 32/28/24 sp, all ≥ 22 sp, so the rule "pixel font only ≥ 22 sp" holds by mapping Pixelify Sans to exactly those six roles. | [verified: m3.material.io type scale] |
| F10 | Android 14+ scales large text non-linearly, so a 57 sp headline grows less than 2× at font scale 2.0. Robolectric applies the same converter on API 34+. | [verified: developer.android.com, nonlinear font scaling] [inference: Robolectric behaviour, checked by the font-scale screenshot] |

## 2. Design system v0 (M0 Task 3)

### 2.1 Colour

- **Dynamic colour** on API 31+ when the user hasn't turned it off (an appearance setting, added with the first settings page). The default is on.
- **Fallback** (API 26–30, or dynamic colour off): the generated constants in `FallbackColors.kt`.
  Light `background`, `surface` and `surfaceBright` are set to Marshmallow #FFF6FA (ui-ux.md §3.1);
  every other role is the generated value. The generator is committed so the scheme can be rebuilt
  if the seed changes; constants are never edited by hand.
- **Verdict colours** are fixed in hue and the same in light and dark:

  | Token | Value | Text and icons on it |
  |---|---|---|
  | `safe` | Mint Chip #4FC9A4 | `onVerdict` Deep Plum #1A0E20 (9.07:1) |
  | `caution` | Lemon Drop #FFC94D | `onVerdict` (12.16:1) |
  | `danger` | Cherry #E5484D | `onVerdict` (4.76:1) |
  | `outline` | Deep Plum #1A0E20 in light theme, transparent in dark | — |

  One ink for all three keeps the verdict card identical in structure whatever the verdict.
  Because Mint and Lemon are too pale to edge themselves on a light surface (F8), a verdict fill in the
  light theme always has the 2 dp `outline`: that is also the pixel-art outline from ui-ux.md §3.4, so the
  rule and the look agree.
- **Deferred, then decided against in M1b (§4.1):** harmonising verdict hues toward the dynamic primary (ui-ux.md §3.1). Compose Material 3
  has no `harmonize`; doing it needs HCT colour maths (material-color-utilities). Fixed hues pass the
  contrast checks today, so harmonising is planned with the verdict card (M1b), where its effect can be
  judged on real screens. It must keep `onVerdict` at ≥ 4.5:1, asserted by the same test.

### 2.2 Type

| Role | Face | Weight | Notes |
|---|---|---|---|
| `displayLarge/Medium/Small`, `headlineLarge/Medium/Small` | Pixelify Sans | 500 | Sizes and line heights from Material 3. Letter spacing 0 (Material's −0.25 sp on displayLarge crowds a pixel face). |
| `title*`, `body*`, `label*` | Platform sans (`FontFamily.Default`) | Material 3 defaults | Honours the user's system font. |
| `UrlTextStyle` | JetBrains Mono | 400, registrable domain 700 | 15 sp / 22 sp line height, `fontFeatureSettings = "calt 0, liga 0"` (F4). The bold domain is applied by the URL view in M1b with an `AnnotatedString`. |

Font files: Pixelify Sans kept whole (79 KB, Latin, Greek and Cyrillic for later translations).
JetBrains Mono subset with fontTools to Basic Latin, Latin-1, Latin Extended-A/B, IPA, Greek,
Cyrillic, general punctuation and the replacement character, with the `calt` feature dropped. Greek and
Cyrillic stay on purpose: homoglyphs must render in the same face as the Latin letters they imitate, so
the lookalike view can then mark them. Licences go in `assets/licenses/` and in libraries.md.

### 2.3 Spacing and sizing

Base 4 dp, the same as the pixel step, so pixel shapes and layout share one grid.

| Token | dp | Use |
|---|---|---|
| `xs` | 4 | Icon to its label inside a chip |
| `s` | 8 | Between chips; inside compact rows |
| `m` | 12 | Field to field |
| `l` | 16 | Screen edge on phones; card padding |
| `xl` | 24 | Screen edge at ≥ 600 dp; section to section |
| `xxl` | 32 | Above an empty-state illustration |

Touch targets stay ≥ 48 dp (Material components already do this). Controls use Material heights.

### 2.4 Shape

- Material 3 default shapes everywhere except the four signature places.
- `SteppedCornerShape(step = 4.dp, steps = 2)`: each corner is a 2-step staircase, 8 dp deep. Below
  `2 × step × steps` in either dimension it falls back to a rectangle, so tiny chips never look broken.
- Used only on: verdict card (M1b), scan viewfinder (M2b), primary floating action button (M2b),
  generated-QR frame (M4). v0 ships the shape and a preview card; no screen uses it yet.

### 2.5 Pixel icons

- Drawn on a 16 × 16 grid in code from row strings (`"..##..##.."`), one `#` per pixel, merged into a
  single path, shown at 24 dp (1.5 dp per pixel, crisp at every density because it's a vector).
- Building icons from row strings keeps them reviewable in a diff and testable (grid size, no stray
  characters) without an export step.
- v0 set, needed by the shell: Scan (viewfinder corners with a dot), Check (magnifier), Make (sparkle
  star), Library (stacked boxes), Settings (pixel gear). Material Symbols are not bundled; generic
  actions later use `material-icons-core`'s few built-ins or more pixel icons.
- The navigation item shows selection with Material's indicator pill; the icon itself doesn't change.

### 2.6 Checks for Task 3

- Unit: stepped-corner outline points and the small-size fallback; dynamic scheme on API 37; fallback
  on API 26 (primary equals `BrandLightPrimary`, not Material's default #6750A4); light background is
  Marshmallow; `onVerdict` ≥ 4.5:1 on all three verdict colours; Mint/Lemon/Cherry are what ui-ux.md
  says; pixel icon grids are 16 × 16 and only `#`/`.`; the six Pixelify roles are ≥ 22 sp and no other
  role uses Pixelify; `UrlTextStyle` turns off `calt`.
- Screenshots (Roborazzi, opened and looked at): swatch sheet light, dark, fallback API 26, font
  scale 2.0; stepped card; the icon set at 24 dp and 48 dp.
- Phone-test list: dynamic colour from a real wallpaper; Pixelify Sans rendering on a real screen;
  themed (monochrome) launcher icon.

## 3. Navigation shell (M0 Task 4)

- **Job:** move between the four tools in one tap and reach settings.
- **Layout:** `NavigationSuiteScaffold` with the layout Material picks from the window size class
  (`NavigationSuiteScaffoldDefaults.navigationSuiteType`): in material3 1.5 that is the short navigation
  bar (icon over label) below 600 dp and the navigation rail from 600 dp [measured: screenshots,
  2026-12-20]. Back stack: Scan is the root; another tab sits on top of it, so Back from any tab returns
  to Scan and Back from Scan leaves the app; choosing a tab replaces whatever was above Scan.
  Each destination has a `CenterAlignedTopAppBar`-free placeholder for now; the top bar with the
  Settings action is part of each screen, as ui-ux.md §4 puts it in the top bar. Settings is a pushed
  destination, not a tab: back returns to the tab it came from.
- **States:** placeholders only ("Coming soon"); there is no loading or error state in M0.
- **Copy:** "Scan", "Check", "Make", "Library", "Settings", "Coming soon", settings action
  content description "Settings".
- **Design language:** pixel icons on the bar (Back is a pixel arrow that mirrors in right-to-left
  layouts); title in `headlineSmall` (Pixelify, 24 sp); placeholder body in `bodyLarge`. No stepped corners in the shell (they're reserved, §2.4).
- **Accessibility:** labels always shown (no icon-only bar); each item a 48 dp target; selected state
  announced by the Material component; reading order top bar → content → navigation.
- **Motion:** Material defaults; predictive back from Navigation 3. Nothing custom.
- **Checks:** the tests in the M0 plan Task 4, plus screenshots phone light, phone dark, font scale
  2.0, tablet rail, all opened and looked at. Phone-test list: edge-to-edge insets with gesture and
  3-button navigation, predictive back on Android 16+, rotation on a real device.

## 4. Check screen and redirect trace (M1b)

Written 2026-12-20 before any M1b code, from ui-ux.md §4–§8, url-safety-engine.md §4 and §6, and the
[M1b–M8 plan review](../reviews/2026-12-20-plan-review-m1b-m8.md). The project has one screen so far
(the placeholder), so no screen conventions exist yet beyond M0's: a `Scaffold` with a `TopAppBar`
whose title is `headlineSmall` (pixel) and whose action is Settings, spacing from `Spacing`, colours
from the theme and `verdictColors`, URLs in `UrlTextStyle`, strings in resources, test tags
`screen_<Name>`. Everything below follows those.

### 4.1 Facts this section rests on

| # | Fact | Tag |
|---|---|---|
| C1 | Android 12+ sends a generic web link to the default browser unless an app is approved for that domain, so "Open with URL Toolbox" reaches us only when the user makes us their default browser. Share and text selection reach everyone. | [verified: developer.android.com, Android 12 behaviour changes, web intent resolution] |
| C2 | `ACTION_PROCESS_TEXT` gives the selected text in `EXTRA_PROCESS_TEXT` (a `CharSequence`) and can return replacement text in the same extra; `EXTRA_PROCESS_TEXT_READONLY` says whether it can be replaced. | [verified: AOSP `Intent.java`] |
| C3 | Opening a link needs no `<queries>`; listing browsers needs `<queries>` for `VIEW` + `BROWSABLE` + `https`, which also covers finding Custom Tabs browsers. | [verified: developer.android.com, package visibility use cases] |
| C4 | A refresh can come from `<meta http-equiv="refresh">` or a `Refresh` header, parsed by the same algorithm (time, `;` or `,`, optional `URL=`, optional quotes); a `javascript:` target is ignored. | [verified: WHATWG HTML source, shared declarative refresh steps] |
| C5 | A clean trace proves where a link goes, not that the site is honest, so the best verdict reads "No warnings found". | [plan review P3] |
| C6 | Fixed verdict hues pass contrast in light and dark (M0, F7/F8). Material 3 Compose has no `harmonize`. | [measured] [verified: M0] |

**Decision: verdict hues stay fixed (not harmonised).** ui-ux.md §3.1 planned to blend verdict hues
toward the wallpaper's primary. Done on a blue wallpaper, Mint drifts toward teal and Lemon toward green,
which weakens the one signal the screen exists to give, and it would add a dependency (MaterialKolor)
or a port of the HCT maths for no gain in meaning. Fixed hues keep the meaning identical on every phone; the surface around them still
follows Material You. ui-ux.md §3.1 is updated to match.

### 4.2 Job

Paste, share or select some text and see at once whether its link is okay to open, where it really
goes, and what was cleaned out of it; then open it in your real browser, copy it or share it.

### 4.3 Layout

One column, scrolling, at most 640 dp wide and centred at 600 dp and wider (screen edge `Spacing.xl`;
`Spacing.l` on phones). Regions top to bottom:

```
TopAppBar  "Check"                                   [Settings]
┌ Input ───────────────────────────────────────────────────────┐
│ [ Paste a link or some text            (×) ]  [Paste]          │  OutlinedTextField, 1–4 lines, mono
└──────────────────────────────────────────────────────────────┘
┌ Verdict card (stepped corners, verdict fill, 2 dp outline in light) ┐
│ [Linky pose]  Be careful                    ← headlineSmall, pixel   │
│ shop.EXAMPLE.CO.UK/deal?…                   ← UrlText on the fill    │
│ Goes to: example.org/p   (only when unwrapped or traced)             │
└──────────────────────────────────────────────────────────────────────┘
[ Open ]  [ Copy ]  [ Share ]                    ← Open is filled; others outlined/text
Why                                                  ← titleMedium
  ! Uses plain HTTP                                 ← one row per finding, most serious first
    Anyone on the network can read or change it.
  i This is a short link
    Trace it to see where it goes.
Cleaned (3 removed)                     [Show]      ← expandable; each row has "Put back"
Where it goes
  Tracing contacts bit.ly.
  [ Trace redirects ]                               ← tonal button, host named above it
  stepping-stone list of hops after tracing
```

- **Verdict before actions, actions before reasons**: the answer and the way to act fit on a 360 × 640 dp
  screen at font scale 1.0 without scrolling (ui-ux.md §6.1).
- **No "Check" button.** The offline check takes under 10 ms, so the result updates as the text changes
  (debounced 150 ms); the IME action is Done and only hides the keyboard.
- **Paste** reads the clipboard only when tapped (AN-9). Clear (×) appears when the field has text.
- At 600 dp and wider the same column is used, centred. Two panes would split the verdict from its
  reasons, and the column already fits.

### 4.4 States

| State | What shows |
|---|---|
| Empty (first open, field empty) | Linky *sleepy*, "Paste a link to see where it really goes.", then "You can also share a link to URL Toolbox from any app, or select text and choose Check link." Paste button. No card, no actions. |
| No link in the text | Card-less message: "No link found in that text." Field keeps the text. |
| Web link | Verdict card, actions, reasons, cleaned section, trace section. |
| Non-web link, safe kind (`mailto:`, `tel:`, `WIFI:`, …) | Card in the *okay* colour, word "Not a web link", line "This is a mailto: link, not a website." Actions: Copy only. (Type-specific cards come in M2b.) |
| Non-web link, dangerous (`javascript:`, `data:`, `file:`, `intent:`, `content:`, `blob:`) | Danger card, "Danger", "Links like this can run code or open files. URL Toolbox won't open it." Actions: Copy as text only. |
| Check incomplete (engine safety net) | Caution card, "Be careful", "We couldn't finish checking this link." Actions as for a web link. |
| Tracing | Trace button becomes "Cancel"; banner "Contacting bit.ly…" naming the host of the hop in flight; hops appear one by one. |
| Traced | Hop list ends with the destination; the verdict card updates to the destination's verdict and its "Goes to" line shows the final link. |
| Trace stopped early | The last stone says why, in the words of url-safety-engine.md §4's table, and the offline verdict stays. |
| No network | Trace button shows the error under it: "You're offline. The check above still works without a connection." |
| No browser installed | Open shows "No browser found. Copy the link instead?" with Copy. |

The first tap on **Trace redirects** shows a one-time dialog before anything is contacted:
title "Tracing visits the link", body "URL Toolbox will visit bit.ly and every site it redirects to,
without cookies. The sender of the link may be able to see that it was opened.", buttons "Trace" and
"Cancel". Choosing Trace remembers it (DataStore); Cancel contacts nothing.

### 4.5 Copy

Verdict words: **No warnings found** (SAFE, after a clean trace), **Looks okay** (LOOKS_OKAY),
**Be careful** (CAUTION), **Danger** (DANGER). Never "Safe".

Actions: **Open** (verdict okay or better), **Open anyway** (caution or danger; outlined, not filled),
**Copy** (copies the cleaned link; snackbar "Link copied"), **Share** (cleaned link), **Put back**
(restores one removed part), **Trace redirects** below "Tracing contacts {host}.", **Cancel**.

Reasons, one title and one sentence each (evidence shown under it in `UrlTextStyle` where it helps):

| Finding | Title | Sentence |
|---|---|---|
| PLAIN_HTTP | Uses plain HTTP | Anyone on the same network can read or change what you send. |
| USERINFO_DECEPTION | Hides its real address | Everything before the @ is ignored; the site is really {host}. |
| IP_LITERAL_HOST | Uses a number instead of a name | Real sites rarely send you to a bare IP address. |
| PRIVATE_ADDRESS | Points inside a private network | This goes to a device on a local network, not a public website. |
| NON_STANDARD_PORT | Uses an unusual port | {port} isn't the usual door for websites. |
| PUNYCODE_HOST | Uses an international name | Shown as {unicode}; written as {ascii}. Check the letters carefully. |
| MIXED_SCRIPT_LABEL | Mixes alphabets in the name | Letters from different alphabets can imitate a real name. |
| CONFUSABLE_LOOKALIKE | Looks like {brand} | Some letters are look-alikes; this is not {brand}. |
| TYPOSQUAT | Close to {brand} | The name is one or two letters off {brand}. |
| BRAND_IN_SUBDOMAIN | Uses the name of {brand} | The site is really {registrable domain}. |
| INVISIBLE_OR_BIDI_CHARS | Has hidden characters | Invisible or direction-changing characters can disguise a link. |
| ENCODED_HOST_OR_PATH_TRICKS | Uses encoding tricks | Parts of the address are encoded in a way that can mislead. |
| EXCESSIVE_SUBDOMAINS | Has a very long name | Long chains of names can push the real site out of view. |
| VERY_LONG_URL | Is very long | {n} characters; long links can hide where they go. |
| KNOWN_SHORTENER | This is a short link | Trace it to see where it goes. |
| UNREADABLE_REDIRECT | Redirects somewhere we can't read | It passes you on to a link that isn't a website. |
| CHECK_INCOMPLETE | We couldn't finish checking | Something in this link stopped the check early. |
| NON_HTTP_SCHEME | Not a web link | Apps, not browsers, open links like this. |
| HTTPS_DOWNGRADE (tracer) | Drops the secure connection | It starts on HTTPS but sends you on over plain HTTP. |
| TLS_PROBLEM (tracer) | Its security certificate isn't valid | The connection couldn't be checked, so we stopped there. |
| TOO_MANY_REDIRECTS (tracer) | Too many redirects | We stopped after 10 steps. |
| REDIRECT_LOOP (tracer) | Redirects in a loop | It keeps sending you back to a place it has already been. |

Cleaned section: header "Cleaned ({n} removed)"; each row "{name} = {value}" in `UrlTextStyle` with
**Put back**; footnote "Tracking parts are removed using ClearURLs rules." Nothing removed: section
hidden. Unwrapped: line "Taken out of a {wrapper host} redirect".

Hop rows: "{status} {host}" with the registrable domain bold, then a badge per finding; the last row is
"Destination". Stop reasons use the hop-outcome table in url-safety-engine.md §4.

**As built (M1b, 2026-12-20).** Changes from the plan above, each found while building and checking
screenshots:

- **{brand} is the brand's own address** (`paypal.com`), not the engine's matching key (`paypal`), which
  read poorly on screen; the engine now gives findings a `relatedDomain`. The three brand sentences were
  reworded to read naturally with an address.
- **"This is a short link"** is dropped once a trace reaches a page, since its advice is done.
- **A trace that stops early** (offline, a slow site, a broken redirect) shows the Trace button again.
- **After a trace reaches a page,** Open, Copy and Share use the cleaned destination, so Open skips the
  short link's own redirect; the card shows the destination's verdict. A trace that stops early can add
  a warning but never improves the offline verdict.
- **"Link copied"** shows only below Android 13; from 13 the system confirms a copy itself
  [verified 2026-12-20: developer.android.com/develop/ui/compose/touch-input/copy-and-paste, "Android
  shows a default UI to users when they copy in Android 13 (API level 33) and higher"; manual feedback for
  12L and lower].
- **Through a system proxy** the trace notes that only literal addresses are checked before contacting
  (url-safety-engine.md §4).
- **Hidden-character tokens** are danger-coloured text on a Deep Plum box, so they stay visible on the
  danger fill too; **Show all** uses the link's own ink.
- **After the code review** ([M1b review](../reviews/2026-12-20-m1b-code-review.md)): a hop with no
  reply reads "No answer" (only a refused private address reads "Not contacted"); the not-found stop
  says "We couldn't find that site. Check your connection, or the name may not exist.", because Android
  reports offline the same way; a clean destination never replaces an offline caution or danger
  verdict; a tap on Trace during the typing pause traces the text as typed, and a second tap is ignored.
  New screenshots: the trace with no answer, light and dark.
- **Linky's fill** falls back from `primaryContainer` to `primary` when a wallpaper scheme's dark
  container would hide the Plum Ink face (WCAG 1.4.11, 3:1).
- **"Cleaned ({n} removed)"** is a plural resource (Android Lint).

### 4.6 Design language

- **Pixel accents (the signature, used sparingly):** the verdict card's `SteppedCornerShape`; Linky on the
  card (happy, squint, alarmed) and in the empty state (sleepy); pixel verdict glyphs on reason rows
  (i, !, ×) drawn on the same 16 × 16 grid as the M0 icons; the trace list's stepping stones
  (small stepped squares joined by a 2 dp line).
- **Linky** is drawn in M1b as pixel art from row strings (24 × 24 grid, two colours: Plum Ink outline
  `#3B2A4F` and a fill from `colorScheme.primaryContainer`), shown at 48 dp on the card and 96 dp in the
  empty state. Four poses share one body; only the eyes and mouth change. As built: a round body with a
  second chain link hooked behind it (`core/designsystem/.../art/Linky.kt`); each pose is stored as an
  11 × 9 face patch, so a pose cannot alter the body. **Fill rule:** the brand container is #FF8FB8 in
  both themes (Fidelity keeps the seed), 6.06:1 against Plum Ink [measured]; a wallpaper scheme's dark
  container (tone 30) would hide the face, so the fill is the first of `primaryContainer`, `primary`
  that gives the ink 3:1 (WCAG 1.4.11 non-text contrast), else the more readable of the two [code].
  Linky is decorative (no content description): the verdict word beside it carries the meaning.
- **Verdict glyphs** differ by shape as well as mark: i in a circle, ! in a triangle, × cut into an
  octagon, so the danger glyph never reads as the plain Close cross [code].
- **Plain Material 3** for everything else: text field, buttons, chips, list rows, dialog, snackbar.
- **Type:** verdict word `headlineSmall` (Pixelify, 24 sp); every other text platform sans; URLs and
  parameters `UrlTextStyle` (JetBrains Mono, registrable domain bold).
- **Colour:** verdict fill and `onVerdict` ink on the card; reason glyphs use `onSurface` (colour never the
  only signal); "Open anyway" uses an outlined button, not red, so danger isn't decoration.

### 4.7 URL text rules (`UrlText`, shared in `:core:ui`)

- Registrable domain bold, the rest normal weight in `onSurfaceVariant` (on the card: `onVerdict`).
- **Never break inside the registrable domain:** word joiners (U+2060) go between its characters in the
  displayed string, and break opportunities (U+200B) after `/ ? & = #` elsewhere. The displayed string
  is for reading only; Copy and Share always use the real link.
- **Hidden characters made visible:** each invisible or direction-changing code point is shown as a
  boxed `U+200B` token in the danger colour, so nothing in the link is invisible (SE-5).
- Long links show at most 4 lines on the card with "Show all" expanding; the registrable domain is
  never cut off.
- TalkBack reads "Link to {registrable domain}" first, then the full link on request (custom action
  "Read full link"), so a long URL isn't read character by character by default.

### 4.8 Accessibility

- Reading order: title, field, verdict card (marked as a heading), actions, reasons, cleaned, trace.
- The verdict card is a polite live region, so a changed verdict is announced once (not per keystroke:
  announced after the debounce).
- Every verdict has a word, a glyph, a Linky pose and a colour; contrast as measured in M0.
- Touch targets ≥ 48 dp; Put back and Trace are full rows or buttons, not bare icons.
- Font scale 2.0: card text wraps, the domain stays whole, actions wrap to a second row instead of
  shrinking; nothing clips (screenshot check).

### 4.9 Motion

- Verdict card: colour and content cross-fade over 150 ms when the verdict changes; no movement.
- Hops appear with Material's standard fade-in as they arrive.
- With animations off, changes are instant (Compose reads the system animator scale).
- No signature animation on this screen (that belongs to the scan, ui-ux.md §3.5).

### 4.10 Entry points and hand-off

| Entry | Lands on | Notes |
|---|---|---|
| Check tab | Check, empty or last input | |
| Share (`ACTION_SEND` `text/plain`) | Check with the shared text | Back returns to the sharing app |
| Text selection: **Check link** (`PROCESS_TEXT`) | Check with the selection | |
| Text selection: **Clean link** (`PROCESS_TEXT`) | Nothing shown: the selection is replaced with the cleaned link, snackbar-free toast "Link cleaned" | If the selection is read-only or has no link, opens Check instead |
| `ACTION_VIEW` http/https (default-browser users, C1) | Check with the link | |

**Open** hands the cleaned link to a real browser, never to ourselves (architecture.md §4.2): list
browsers with `MATCH_ALL`, drop our own package, prefer the user's default if it's in the list, use a
Custom Tab when that browser supports one, else `ACTION_VIEW` with that package; with several and no
default, the system chooser of real browsers.

### 4.11 Checks

- **Unit (pure Kotlin):** the hop loop for every row of the hop-outcome table; refresh parsing against
  the WHATWG steps (time forms, separators, `URL=` in any case, quotes, `javascript:` refused); the
  entry router (each intent shape to the right request); the browser picker (default, several, none,
  ourselves only); `UrlText`'s display-string builder (no break inside the domain, hidden-character
  tokens, real link untouched); the ViewModel's state for each row of §4.4.
- **Compose (Robolectric):** typing shows a verdict; Paste fills the field; Copy puts the cleaned link on
  the clipboard; Put back restores one part; the trace dialog appears once and Cancel contacts nothing;
  dangerous schemes have no Open.
- **Screenshots, opened and looked at:** empty, looks okay, be careful with reasons and cleaned rows,
  danger, not a web link, tracing, traced, trace stopped; each in light and dark, plus dynamic colour
  off (API 26), font scale 2.0 and the 840 dp tablet width for the busiest state.
- **Phone-test list:** share from a browser and a chat app; select text and use Check link and Clean link
  in an editable and a read-only field; set URL Toolbox as default browser and tap a link; Open picks the
  real browser (with and without Custom Tabs); trace a few harmless short links; TalkBack on the card.

### 4.12 M1c: identity and the reworked Check screen (built 2026-12-23)

The rules are in [ui-ux.md §3.6](ui-ux.md), the reasons in the
[review](../reviews/2026-12-23-app-and-plan-review.md). Where this differs from §4.3–4.9, this wins once built.
Built to the mock the owner approved on 2026-12-23. What came out differently is listed at the end.

**Shared parts** (`:core:designsystem`, `:core:ui`)

| Part | Plan |
|---|---|
| `PixelKey` (filled, tonal, outlined) | Material's `Button`/`FilledTonalButton`/`OutlinedButton` with `SteppedCornerShape(steps = 1)` and a 3 dp lip drawn inside the button's own 40 dp, so size, padding, role, focus, disabled state and the 48 dp touch target come from Material. Lip: the fill darkened, or the outline colour. *Confirm:* the press ripple stays inside the stepped shape |
| `FoldSection` | A faint card (`surfaceContainer`, one-step corners, no outline) holding a **bold** `titleMedium` and Show/Hide at its end, used by Cleaned and Where it goes, one card each. It grows with its content and folds to the title row, with Material's standard size change, instant when animations are off (owner, 2026-12-23). The choice is remembered while the screen is open; TalkBack hears expanded or collapsed |
| Linky | 40 × 18 grid (today 24 × 24), five faces, right link whole or dotted. `PixelArt` takes a size instead of the fixed `ART_GRID` |
| `VerdictCard` | Neutral tone; one link; removed parts struck out in place through `UrlDisplay`, which stays the only builder of link text |
| Selected tab | *Confirm:* whether material3 1.5's navigation items accept an indicator shape. If not, draw it in the icon slot |
| Start-up window | A day/night theme with the surface colour, so dark mode doesn't start white |

**Check screen, top to bottom**

1. **Input.** Empty: a full field and one filled key, Paste. With a result: one line and "Edit", so the link isn't shown twice.
2. **"3 links in this text"** (only with several): one row each, verdict glyph and domain, worst first and selected.
3. **Card:** Linky, word, the link that Open uses, removed parts struck out, one line of context.
4. **Keys**, one row, the same three in every state: Open (filled) or Open anyway (outlined), Copy, Share.
5. **Why**, when there are reasons.
6. **Cleaned (n removed)**, as built: Show/Hide, a row per part with Put back, the ClearURLs footnote. It stays
   as well as the crossed-out link on the card (owner, 2026-12-23).
7. **Where it goes**, always below Cleaned, with its own Show/Hide, open at first: "Tracing contacts bit.ly." and the tonal key
   "Trace redirects", then the redirect list as built. The trace key is not repeated under the
   card (owner, 2026-12-23).

**New copy**

| Where | Text |
|---|---|
| Short link, not traced | "Can't tell yet" / "This short link hides where it goes." |
| Trace ended on a shortener or a script page | "Can't tell yet" / "This page may send you on by itself. We can't see where." |
| Home network | "Careful" / "This is a device on your own network, such as a router or printer." |
| Redirects to itself | "This site needs cookies to continue, so we stopped here." |

Hop labels stay as built ("301 · redirect", "Destination").

**Accessibility:** each reason says its weight to TalkBack ("Warning: …", "Note: …"); struck-out parts are read
as "removed: …".

**Checks:** unit tests for the card's link text and link order; Compose tests for the
pressed key, both sections folding, tab switching with a result and Back after a share; every §4.11 screenshot re-recorded and
opened, plus: can't tell yet, several links, home network, script page, a blue wallpaper scheme in light and dark.

**As built, where it differs from the plan above**

- Names in code: `PixelButton` with `PixelButtonStyle` (Filled, Tonal, Outlined), `FoldCard`, `Modifier.pixelTabMarker`.
- *Confirmed:* material3 1.5's navigation items take no indicator shape, so Material's is transparent and ours is drawn
  behind the icon.
- With several links the rows show the whole host, the domain that counts in bold; a name that imitates Latin letters
  shows as `xn--…` there, or it would look like the real one.
- Reasons don't repeat each other: a home-network address isn't also blamed for being a number, and a brand in a
  subdomain isn't also reported as a fake ending. The home network leads.
- A private address gets no "Where it goes" card: the trace would be refused.
- The last step of a trace that stopped there reads "Answered 200", not "200 · redirect".
- A text over the limit says "This text is very long, so only its first part was checked."
- Buttons that wrap at large font sizes keep 4 dp between the rows.

## 5. M2b: scanner, result sheet, history, first Settings (built 2026-12-23)

Look: [mock](mockups/scanner.png) ([source](mockups/scanner.html)). Rules: [ui-ux.md §3.6](ui-ux.md). Facts are in the
[M2b plan](../superpowers/plans/2026-12-23-m2b-scanner-screen.md). Where this differs from ui-ux.md §5.1, §5.2 and §5.6,
this wins.

### 5.1 Job

Point the phone at a code and know in one glance what it is and whether it is safe to act on; act with one tap; find
it again later.

### 5.2 The flow, step by step

1. **Open the app:** Scan. First time: one sentence on why, then "Allow camera". Every other time: the camera at once.
2. **Point.** A code inside the frame is read within a moment. The phone ticks, the frame's corners snap in, the result rises.
3. **Read the answer:** a link gets the Check screen's card; any other code gets a card with its type and content.
4. **Act:** the main button is always first, in the same place. Copy is always there.
5. **Go deeper (links):** "Trace redirects", below "Tracing contacts bit.ly.", opens Check with the trace running. "See in Check" opens it
   without contacting anyone. Back returns to the scanner.
6. **Close the sheet** (swipe, Back, tap outside): the camera starts again. The same code in view doesn't pop up again.
7. **Later:** Library lists everything by day. Tap opens the same sheet. Swipe deletes, with Undo.

A picture instead of the camera is one tap away in every state, so a refused or missing camera never blocks anyone.

### 5.3 Scan screen

The usual top bar and tabs stay solid; the camera fills the room between them. ui-ux.md §5.1 had the bar float over the
camera: a solid one keeps the title, gear and status-bar icons readable over any picture, and matches the other tabs.

| Part | Rule |
|---|---|
| Frame | A centred square, 65 % of the shorter side, at most 320 dp. Outside it the picture is dimmed (black 45 %). Corners: pixel brackets, 5 dp thick, in `primaryFixed`, a light tint of the user's colour that shows on any picture |
| What is read | The frame plus a 15 % margin, not the whole picture: with several codes on a page, the one you aim at counts, and less picture means less work |
| Hint, under the frame | "Point at a QR code or barcode"; "Already scanned. Point away to scan it again." while the last code is still in view |
| Buttons, bottom centre | Light (only if there is a lamp; tonal while on), "Scan a picture", zoom "1×" that switches to 2× and back. Pinch zooms too, and the label follows. Tap focuses |
| Wide or low windows | Same parts; the frame shrinks with the shorter side, the hint goes when there is no room |

**States**

| State | Shows |
|---|---|
| First time | Linky (sleepy), "Scan codes with your camera", "What the camera sees stays on your phone.", **Allow camera**, Scan a picture |
| Refused once | Same, and Allow camera asks again |
| Refused for good | "The camera is off for URL Toolbox", "You can still scan a picture, or turn the camera on in Android's settings.", **Scan a picture**, Open settings. The picture comes first because Android's guidance is not to push people to settings |
| No camera | "This device has no camera", "You can scan codes in pictures.", **Scan a picture** |
| Camera busy or failing | "The camera isn't available", "Another app may be using it.", **Try again**, Scan a picture |
| Reading a picture | "Looking for codes…" over the screen, only if it takes longer than 300 ms |
| No code in the picture | Snackbar: "No code found in that picture." |
| Picture can't be opened | Snackbar: "That picture couldn't be opened." |

### 5.4 Result sheet

Material's bottom sheet, unchanged (ui-ux.md §3.6 keeps sheets plain). Inside, in this order: card, buttons, reasons,
Trace, one closing line.

| Kind | Card heading and rows | Buttons (first is filled) |
|---|---|---|
| Link | The verdict card, as in Check | Open or Open anyway, Copy, Share. Then Why, Trace, See in Check |
| Text | "Text" and the text. A link in it: its verdict card and buttons below | Copy, Share |
| Wi-Fi | "Wi-Fi": network, security, password hidden behind Show | Connect (Android 11+; open, WPA, WPA3) or Wi-Fi settings; Copy password |
| Contact | "Contact": name, company, title, phone, email, website, address, note | Add contact, Copy |
| Email | "Email": to, subject, message | Write email, Copy |
| Phone | "Phone number" | Dial (only fills in the number), Copy |
| Text message | "Text message": to, message | Write message, Copy |
| Place | "Place": name, coordinates. An address without coordinates (`geo:0,0?q=…`) shows only the address, and maps look it up | Open in maps, Copy |
| Event | "Event": what, starts, ends, where, notes | Add to calendar, Copy |
| Product | "Product code": number, kind; a wrong check digit says "The last digit doesn't fit, so it may be misread." | Copy, Share |

- **Closing line:** "Saved to Library" / "Scanned before · 3×" / a Save button when automatic saving is off. From the
  Library: when it was scanned, and Delete.
- **Several codes in a picture:** first a list, "3 codes in this picture", each with its type's icon. Only the one you
  pick is saved.
- **No app for a button:** snackbar inside the sheet, "No app can do that." A copied password is marked sensitive, so
  Android doesn't show it.

### 5.5 Library (until M3a, §9)

One list, newest first, under day headings (Today, Yesterday, then the date). A row: the type's icon on a small stepped
tile (a link that needs care shows its warning sign instead), the title, then "Wi-Fi · 14:05 · 3×". Never a password.
Swipe either way deletes, with "Deleted" and Undo; TalkBack gets a Delete action on the row; the sheet has Delete too.
Empty: Linky (sleepy), "Nothing saved yet", "Scan something and it will show up here.", **Scan a code**.

### 5.6 Settings

Faint cards as in Check, bold titles. **Scans:** Save scans automatically; Keep scans: forever, 90 days, 30 days;
Clear history, which asks first and says how many go. **Look:** Use my wallpaper's colours (Android 12+ only).
**About:** version, Licences (its own screen, the texts readable offline).

### 5.7 Accessibility and motion

- The hint and the result heading are live regions; every icon button has a name and state ("Light, on").
- The frame and camera are decoration to TalkBack; "Camera view" says what it is.
- Signature moment (ui-ux.md §3.5): corners snap 12 dp inwards, 6 sparkle frames, about 250 ms in all while the code is being
  read; skipped when animations are off. Everything else is Material's own motion.
- Haptic: Android's "confirm" tick, which follows the phone's own vibration setting and needs no permission.

### 5.8 Battery

The camera is the app's only large consumer, so: it runs only while the Scan tab is on screen with no result showing; the
screen is never kept awake; at most 10 frames a second are read; only the frame is read, at about 1280 × 960; the lamp goes out
with the camera.

### 5.9 Checks

Screenshots, light and dark, of every state in 5.3 (a drawn picture stands in for the camera), every card in 5.4, the code
list, Library full and empty, Settings, Licences; plus blue wallpaper colours, Android 8, font scale 2.0, tablet and
landscape. Compose tests for the flow in 5.2, the permission states, delete with Undo, and each setting.

### 5.10 As built, where it differs from the plan above

- **Frame corners** sit just outside the frame, on the dimmed part: inside, a light tint vanished on a white wall. The
  shade is black at 60 %, which keeps the white hint readable over one (45 % didn't).
- **Buttons** go to the side in a window wider than tall, and wrap at large font sizes.
- **Addresses and numbers** (phone, email, website) are set in JetBrains Mono like links, and show hidden characters as
  `U+XXXX`, so a turned-around address can't pass for another.
- **A code that only starts like a link** (`http://`) shows as text.
- **"Other codes"** in the closing line goes back to a picture's list. Opening one of them twice counts once.
- **After Connect,** "Network saved." once Android says so.
- **Keep scans** says when older ones go: "the next time you open the app".
- **Licences** are cards per licence, with what each covers; the texts ship with the app.
- **Debug builds** show the reading time per frame in the camera's corner.

## 6. M5a: shorten a link (built 2026-12-23)

Look: [mock](mockups/shortener.png) ([source](mockups/shortener.html)). Rules: [ui-ux.md §3.6](ui-ux.md). Facts and tasks:
[M5a plan](../superpowers/plans/2026-12-23-m5a-shortener.md). Where this differs from ui-ux.md §5.5, this wins.

### 6.1 Job

Turn a long link into a short one with one tap, knowing who gets the link before it is sent.

### 6.2 The flow, step by step

1. **Get the link in:** open Make and tap Paste, or tap **Shorten** under any link's result (Check, a scan, the Library).
   A handed-over link is used exactly as shown there, so a part that was put back stays.
2. **See what will be sent:** the line at the top is the link the service gets. Tracking parts are already off, each with Put back,
   because campaign links need theirs.
3. **Choose, or don't:** the last service used is already chosen (spoo.me at first). A custom ending is optional.
4. **Tap "Shorten · sends to spoo.me".** The first time ever, one note says what short links mean. After that it is one tap.
5. **Take it:** the short link on a card, then Copy (filled), Share, Open. It is already in the Library.
6. **Back** returns to where the link came from.

### 6.3 Layout, top to bottom

The Check screen's column: 16 dp edges (24 dp from 600 dp), 16 dp between parts, at most 640 dp wide.

| Part | Rule |
|---|---|
| Input | Check's field and filled Paste, label "Link to shorten". With a link it folds to one line with Edit, showing the link that will be sent, not the pasted text |
| Verdict card and Why | Only for "Careful" and "Danger". Otherwise the card would repeat the line above it |
| Cleaned (n removed) | Check's card, moved to `:core:ui`; only when something was removed |
| **Service** | `FoldCard`, folded at first: the name in JetBrains Mono, one line about it. Open: four radio rows as in Settings, with that line under each name |
| **Custom ending** | `FoldCard`, folded, "Random". Open: Material's outlined field with the service's address as its prefix and the rule as its supporting text. Not shown for tinyurl.com, which documents no such option |
| Button | One filled `PixelButton`, as wide as its words: "Shorten · sends to is.gd". For "Careful" and "Danger": outlined, "Shorten anyway · sends to is.gd" |

**Nothing new in kind or size** (owner, 2026-12-23: buttons and pills not too big, consistent with what is there):
keys 40 dp, never stretched; no chips, no segmented control, no dropdown.

### 6.4 States

| State | Shows |
|---|---|
| Empty | Linky (sleepy), "Paste a long link to make it short.", "Nothing is sent until you tap Shorten." |
| No link in the text | "No link found in that text." |
| Several links in the text | The first one; the line at the top shows which |
| Ready | The parts above |
| Already short | "This link is already short", "Services refuse these. Trace it to see the link behind it, then shorten that.", "Tracing contacts bit.ly." and the tonal key "Trace redirects", which opens Check already tracing |
| Home network | "This only works on your own network", "Nobody else could open the short link." No button |
| Not a web link | "Only web links can be shortened." No button |
| Too long | "This link is too long for is.gd. Pick another service." Over 5,000 characters, is.gd and v.gd only |
| First time ever | Dialog, as before the first trace: "Short links are public" / "URL Toolbox will send your link to spoo.me, which also sees your internet address. Anyone who has the short link can open it, and you can't delete it later." / Shorten, Cancel |
| Sending | "Sending to is.gd…" and an outlined Cancel in the button's place, like a running trace |
| Done | The card, Copy, Share, Open; "Short links are public and can't be deleted later."; "Saved to Library" and "Shorten another" |
| Done before | The same card, heading "Short link", with "You made this one before." Nothing was sent |
| Made but not saved (phone full) | The card with "Not saved" and Save. The link is never lost |

**Problems** appear as one line with the info glyph above the button, and go when anything changes:

| What | Text |
|---|---|
| Ending not available | "That ending isn't available. Try another one." |
| Ending breaks the rule | In the field: "5 to 30 letters, digits or _" (spoo.me: "3 to 16 letters, digits, - or _"), as an error; the button doesn't send |
| Service refuses the link | "is.gd won't shorten this link." and, if it says why, its words on a second line, at most 200 characters, hidden characters shown |
| Too many requests | "is.gd is limiting requests. Try again at 14:32, or pick another service." The button is gone until then |
| Service down or a strange answer | "is.gd isn't working right now. Try again later, or pick another service." |
| No connection | "We couldn't reach is.gd. Check your connection." |
| No answer in time | "is.gd took too long to answer. Try again." |

### 6.5 The four services

| Name | Line |
|---|---|
| spoo.me | "Open source. Anyone can see how often the link is opened." |
| is.gd | "Plain and simple. No click counts." |
| v.gd | "Shows where the link goes before opening it." |
| tinyurl.com | "Shows a countdown page first." |

### 6.6 "Shorten" on a link's result, and what comes later

A quiet word (`TextButton`) under Open, Copy and Share, on Check and beside "See in Check" on the sheet. Not a fourth key: at 360 dp
"Open anyway", Copy and Share leave no room, and a second row of keys is the bulk the owner doesn't want. It is left out where it
can't work: short links, the home network, non-web links. After a trace it uses the destination.

**The pattern for later milestones**, so results don't grow a new idea each time: M4 adds "Make QR code" to the same line of words;
M3a's label, folder and tags are one folded card above the sheet's closing line (§9.3); M6's VirusTotal is a `FoldCard` below Where it goes, because it has a
result of its own to show. Never more than three keys.

### 6.7 Library

- **Row:** the link icon, "spoo.me/x7Kq2a" in JetBrains Mono, "Short link · to example.org · 15:20". Today's row would show only
  "spoo.me" for every one of them.
- **Sheet:** the same card with the heading "Short link"; Copy, Share, Open; "Made Dec 23, 2026, 15:20" and Delete;
  "Deleting it here doesn't turn the link off." Never "Can't tell yet": the app knows where its own link goes.
- Clear history and Keep scans leave short links alone.

### 6.8 Room for M4

M5a puts the shortener straight into the Make tab, without a switch that has one side. In M4a the tab gets two words under the title,
"QR code" and "Short link", the chosen one with the stepped marker the tabs have (32 dp high); details in §7.3. `:app` owns
that frame, because features can't depend on each other.

### 6.9 Consistency fixes that come first

Measured on the app's own screenshots, 2026-12-23 (3 px = 1 dp):

| What | Measured | Verdict |
|---|---|---|
| Keys on Check, Scan, Library, Settings, sheet | 40 dp, lip included; none stretched | Consistent. Keep |
| Folded input 48, open field 56, folding card's title row 48, picked link's row 48, tab marker 56 × 32 | Material's sizes | Keep |
| **Linky on empty screens** | **151 dp wide; the approved mock has 75** | Twice too big. Draw at 2 dp a pixel, as on the verdict card |
| Column width 640 dp written three times, touch target 48 dp twice, wide-screen edge only on Check | [code] | One set of names in `:core:designsystem`; Settings then gets the 24 dp edge on tablets, too |
| Title bar written out in five places | [code] | One `ScreenBar` in `:core:ui`; Make would be the sixth |

~~A two-line key can still appear when a host name is very long. It stays: cutting a host name short is worse in this app.~~
**Changed 2026-12-26:** the host is written above the key, whole, and the key says only "Trace redirects" (`TraceKey` in `:core:ui`; TalkBack says both).
The long key was the one button of the app that wasn't 40 dp: 56 dp and as wide as the card. It wasn't rare either: at 411 dp a name of about 20 letters
was enough, which 10 of the 90 honest links in our test list have and 14 of the 24 real phishing links, so it was biggest just where it mattered.

### 6.10 Accessibility and motion

- The result heading, "Sending to…" and problem lines are live regions. After a problem, focus stays on the button.
- Rows are one radio group; name and line are read together. The field's prefix is part of its label ("Ending, after is.gd/").
- The short link is read as a link with its host first (`UrlText`), and its letters can be read one by one.
- Only Material's standard size change on the cards; instant when animations are off.

### 6.11 Checks

Screenshots, light and dark, of every state in 6.4, both cards open, the Library row and sheet, Check and a scan's sheet with
"Shorten"; plus blue wallpaper colours, Android 8, font scale 2.0, tablet, and 360 dp wide. Compose tests for the flow in 6.2,
the note shown once, a double tap sending once, Cancel, and Back to where the link came from.

### 6.12 As built, where it differs from the plan above

- **Nothing to press while it can't work:** a wrong ending, a link that is too long and a resting service all put a sentence in the button's
  place: "That ending doesn't fit is.gd. It takes 5 to 30 letters, digits or _."
- **Warnings stay with the link:** a careful or dangerous destination has "Open anyway" and its reasons on the result and in the
  Library, too.
- **In big fonts** (1.5 and up) a link on the card stands below its label. Beside it there was room for ten letters, and even the domain was
  broken up.
- **"Shorten" on Check** is right under the buttons and lines up with them; Material would have centred it in 58 dp.
- **Service rows** keep the whole service line; the folded card shows the same line.
- **The Library row** shows the whole site ("to www.example.org"), as the other rows do. Its empty text now says "Scan or make something".
- **Hand-overs replace** a link or result that was in the Make tab. After Android stopped the app, the link, its put-back parts and
  the ending are still there; a text over 10,000 characters isn't, because half a link would lead elsewhere.

## 7. M4a: make a QR code (built 2026-12-24)

Look: [mock](mockups/qr-maker.png) ([source](mockups/qr-maker.html); its codes are real and scan). Rules: [ui-ux.md §3.6](ui-ux.md). Facts and
tasks: [M4a plan](../superpowers/plans/2026-12-24-m4a-qr-maker.md). Where this differs from ui-ux.md §3.3 and §5.4, this wins.

### 7.1 Job

Turn a link or any text into a code that every phone can scan, and hand it over: on this screen, as a picture, or on paper.

### 7.2 The flow, step by step

1. **Get the text in:** open Make, type or paste. Or tap **Make QR code** under any result (Check, a scan, the Library).
2. **The code is there at once.** No button makes it: it follows the typing.
3. **A link is cleaned first,** shown with Put back, as in Short link. `example.org` becomes `https://example.org/`, or phones would show it as text.
4. **Hand it over:** Share, Save picture, or Full screen for someone standing next to you.
5. **Change the look, or don't:** Classic is chosen at first, then the last one used.
6. **Keep it, or don't:** "Save to Library" in the closing line. Back returns to where the text came from.

### 7.3 Layout, top to bottom

The column of §6.3. In a phone's usual height everything down to the closing line fits without scrolling.

| Part | Rule |
|---|---|
| **Two words** under the title | "QR code" and "Short link", `titleMedium`. The chosen one has the tab marker's one-step shape in `secondaryContainer`, 32 dp high, 12 dp at each side, flush with the column. Each is 48 dp to the touch, and a tab to TalkBack. QR code first; the choice lasts while the app is open. Both halves keep what was typed |
| Input | The field and filled Paste of §6.3, label "Link or text". Here Enter makes a new line. Folded it shows what the code says: the cleaned link, the first line of a text, or "Wi-Fi · Cafe Pixel" for a code handed over from a result. **Never a password** |
| Verdict card, Why, Cleaned | As in §6.3: a warning only for "Careful" and "Danger", Cleaned only when something was removed |
| **The code** | One white square, 232 dp, with the two-step corners and 2 dp outline of the verdict card, in the middle. White in dark mode, too: scanners need dark on light and the empty rim. Tapping it opens Full screen |
| Keys | **Share** (filled), **Save picture** (outlined). Below them one quiet word, **Full screen** |
| **Look** | `FoldCard`, folded, with the look's name. Open: three radio rows, as in Service (§7.4). The code stays in sight above |
| Closing line | "Not saved" and **Save to Library**; then "Saved to Library" and **Make another** |

**Nothing new in kind or size:** keys 40 dp, never stretched; two of them, not three; no chips, colour picker, slider or drawer.

### 7.4 Looks, chosen by measuring

Every small square is drawn on a 5 × 5 grid, so a light or a notch is one pixel of the pixel art. Two readers, zxing-cpp (the one in the app)
and OpenCV, were given 80 pictures of each through a made-up camera [measured 2026-12-24: `tools/design/measure_qr_looks.py`]:

| Look | Drawn as | Far (app / other) | Poor light (app / other) |
|---|---|---|---|
| **Classic** | Black squares | 100 / 25 % | 57 / 0 % |
| **Candy** | Plum Ink squares, a Bubblegum light in each, stepped corner squares | 100 / 32 % | 47 / 0 % |
| **Tiles** | Plum Ink squares with gaps, stepped corner squares | 100 / 75 % | 36 / 10 % |
| ~~Stepped small squares~~ | Notches in every group of squares | 100 / **7** % | 55 / 1 % |
| ~~Berry, green, pink~~ | Lighter colours | 100 / 26–31 % | **18, 33, 0** % |
| ~~Linky in the middle~~ | Needs a bigger code (level H) as well | 96 / 28 % | 40 / 2 % |

Differences under about 10 points are chance. What holds in every run: stepping the **corner** squares costs nothing, stepping the **small**
ones does; each lighter colour costs reading in poor light; a picture in the middle costs reading everywhere.

- **The light keeps off the middle of its square.** That is the point readers look at: with the light touching it, even perfect pictures of some
  codes weren't read [measured].
- **Dense codes are drawn plain:** below 5 screen pixels a square, there is no room for a 5 × 5 grid.
- **No choice of colour, error correction or centre picture.** Each lets people make a code that fails later, on paper, at someone else's.
- Rows: Classic "Black squares. Reads best in poor light." · Candy "Plum squares with a pink light." · Tiles "Small plum tiles."

### 7.5 States

| State | Shows |
|---|---|
| Empty | Linky (sleepy), "Type or paste something to make a QR code.", "It is made on your phone. Nothing is sent." |
| Ready | The parts above |
| Dense (over 100 squares a side, from about 670 letters) | The code, and with the info glyph: "This is a lot of text, so the squares are tiny. Some phones won't read it." |
| Too long (over about 2,330 bytes) | No code or keys: "This is too long for a QR code.", "About 2,300 letters fit, fewer with accents, emoji or other alphabets." |
| Careful or dangerous link | Verdict card and Why above the code. Nothing is blocked |
| Handed over from a result | Exactly what the result handed over (§7.7), not cleaned again |
| Changed after saving | "Not saved" again. The same text with another look updates the saved one |
| Phone full | Snackbar: "Couldn't save it. The phone may be full." |
| Save picture | Android's own file window, name "qr-code.png"; then snackbar "Picture saved." or "The picture couldn't be saved." Closing the window says nothing |
| No app to share or save with | Snackbar: "No app can do that." (as in §5.4) |

### 7.6 Full screen

White from edge to edge, the code as large as whole pixels allow, what it says under it, and an outlined key **Close**; Back closes it, too. The
screen goes to full brightness and stays on for two minutes, then Android's own time-out counts again. Leaving puts both back. It is the only
place where the app keeps the screen awake, and only while someone is holding it out.

### 7.7 "Make QR code" on results, and the Library

- **A quiet word** after "Shorten" (§6.6), on Check and in the sheets. On a code that isn't a link it stands under the keys. Left out for product codes
  (a barcode number means nothing in a QR code) and dangerous non-web links. A text with a link in it gets the word once, for the whole text.
  A link is handed over as its card shows it, like "Shorten"; any other code exactly as scanned.
- **Library row:** the kind's icon, the title, "QR code · Wi-Fi · 15:31". **Sheet:** the code in its look, what it says below it, the same keys and quiet
  word; "Made Dec 24, 2026, 15:31" and Delete. A careful or dangerous link shows its verdict card first.
- Clear history and Keep scans leave made codes alone, like short links.

### 7.8 Accessibility and motion

- The code is one picture to TalkBack: "QR code: Wi-Fi, Cafe Pixel. Full screen", and never reads a password. Typing doesn't announce every new code.
- The two words are a tab row: name, chosen or not, and "1 of 2". In big fonts they wrap; the square keeps its size.
- No animation when the code changes; the cards fold as elsewhere.

### 7.9 Checks

Screenshots, light and dark, of every state in 7.5, the three looks, Full screen, the Library row and sheet, Check and a Wi-Fi result with the new word; plus blue
wallpaper colours, Android 8, font scale 2.0, tablet, 360 dp wide, landscape. **Every screenshot that shows a code is read back by the test**, so a
picture that looks right but doesn't scan fails. Compose tests for the flow in 7.2, both halves keeping their text, and Back.

### 7.10 As built, where it differs from the plan above

- The two words scroll with the page. Back from a code made of a new short link returns to Short link first.
- A link taken out of a redirect says so below the field ("Taken out of a redirect through www.google.com"), here and in Short link: the code leads
  somewhere else than what was typed.
- While a handed-over text is worked out the field is empty, and it is always folded afterwards: such a text can hold a password.
- Full screen puts Close beside the code only when there are 200 dp for it; in an almost square window the code gets smaller instead.

### 7.11 Room for M4b

Used by §8: a folded card for the kind stands above the field, and the chosen form takes the field's place.

## 8. M4b: forms for QR codes (built 2026-12-24)

Look: [mock](mockups/qr-forms.png) ([source](mockups/qr-forms.html); its codes are real). Facts and tasks: [M4b plan](../superpowers/plans/2026-12-24-m4b-qr-forms.md).
Everything not named here is as in §7.

### 8.1 Job

Make a code for a Wi-Fi network, a contact, an email, a phone number or a text message without knowing how such codes are written.

### 8.2 The flow, step by step

1. **Say what kind,** or don't: "Link or text" is chosen when the app starts, so nothing changes for whoever wants a link.
2. **Fill in the form.** The code is there as soon as the least it needs is filled in, and follows the typing.
3. **Done** on the keyboard folds the form to one line, "Wi-Fi · Cafe Pixel", as a link folds. Edit opens it again. A form that ends in a message stays open while it is typed in, as the
   text field does: there Enter makes a new line.
4. The code, keys, Look and closing line below are the same as for a link.

### 8.3 Layout

| Part | Rule |
|---|---|
| **Kind** | `FoldCard` under the two words. Folded it is one line, 48 dp: "Kind: Wi-Fi". Open: title "Kind" and six radio rows without hints, 48 dp each: Link or text, Wi-Fi, Contact, Email, Phone number, Text message (the names results use). Choosing folds it, because what changes is right below |
| **Form** | Material's outlined fields, full width, one under the other, 12 dp apart. Addresses, numbers and passwords in the font of links, as on results. Labels are the words results use |
| Folded form | The line of §7.3. An open network reads "Wi-Fi, no password · Cafe Pixel", so a forgotten one is noticed before the code is printed, also when a long name is cut off |
| All below | As in §7.3. With the form folded, everything down to the closing line fits a phone's usual height |

**Nothing new in kind or size:** no chips, no menu, no icon buttons, no Paste key beside each field. The switch row is the one of Settings.

### 8.4 The forms

| Kind | Fields | Least it needs | Empty text |
|---|---|---|---|
| Wi-Fi | Network · Password · switch **Hidden network**, "Its name isn't in the list of networks" | Network | "Fill in the network to make a QR code." |
| Contact | First name · Last name · Phone · Email · Company · Website | A name or a company | "Fill in a name or a company to make a QR code." |
| Email | To · Subject · Message | An address with an @ | "Fill in an email address to make a QR code." |
| Phone number | Phone | A number | "Fill in a phone number to make a QR code." |
| Text message | To · Message | A number | the same |

- **No question about security.** Codes for WPA, WPA2 and WPA3 are written the same way, and a network without a password is one whose password is empty (plan, F1 to F3).
- **Password:** dots, with the word **Show** in the field; hidden again when the field is left. Below it "Leave it empty if anyone can join.", and from one to seven characters
  "Most networks need 8 characters or more." It is a hint, not a barrier.
- **No red fields.** While something is missing Linky says what, where the code will be. An error under a half-typed address would only scold.
- Spaces at the ends are dropped, except in a password. A website typed without `https://` gets it. An address copied with `mailto:` or `<…>` loses that. Several addresses or numbers in To are parted by commas or semicolons.
- **Numbers** go in as they are dialled, without spaces. In a contact, words beside a number ("ext 5") stay as typed.
- **The keyboard:** the column of every screen ends where the keyboard begins, so the last field can be scrolled into sight. After the phone is turned the form is open, and no field has the keyboard.

### 8.5 States

| State | Shows |
|---|---|
| Not enough yet | The form, Linky (sleepy) with the empty text above, "It is made on your phone. Nothing is sent." |
| Ready, too long, dense, saving, sharing | As in §7.5 |
| Another kind chosen | Its own form, with what was typed there before. Never the other kind's code |
| Make another | Empties this form only |
| A code handed over from a result | Kind goes to "Link or text"; the code stays exactly as scanned. The forms keep what they had |
| Android ended the app | Kind and fields are back |

### 8.6 Accessibility and motion

The kind is a radio group. Next moves from field to field, Done ends the last one (in a message, Enter makes a line). Show and Hide say what they show. The password is never in the folded line, the caption, the
Library or what TalkBack reads by itself. No new motion.

### 8.7 Checks

Screenshots, light and dark: Kind open, each form empty and filled in, each folded with its code, password shown, short password; plus blue wallpaper colours, font scale 2.0, 360 dp, tablet, landscape. Every picture with a whole code
is read back. Compose tests: choosing a kind, the folding rule, Next and Done, the password's word, turning the phone, the keyboard.

## 9. M3a: folders, tags, labels, search (built 2026-12-25)

Look: [mock](mockups/library.png) ([source](mockups/library.html)). Rules: [ui-ux.md §3.6](ui-ux.md). Facts and tasks: [M3a plan](../superpowers/plans/2026-12-24-m3a-library.md).
Everything not named here is as in §5.4, §5.5, §6.7 and §7.7. Where this differs from ui-ux.md §5.6, this wins.

### 9.1 Job

Find a saved thing again, by where it was put, what it was called, or any word it shows.

### 9.2 The flow, step by step

1. **Scan.** The result has one new folded line, **Organise**. Whoever doesn't care never opens it.
2. **Organise:** give it a label (a name, a colour, or both), put it in a folder, tag it. Each is one dialog.
3. **Library** opens on everything by day, as before. Above the list are three words, **All, Folders, Tags**, and a search field.
4. **Folders** and **Tags** list what there is, with how much is in each. A tap goes in, Back comes out.
5. **Search** follows the typing and says why something was found.
6. **Several at once:** hold a row, tap more, then Folder, Tags or Delete. Each can be undone.

### 9.3 Layout

| Part | Rule |
|---|---|
| **Three words** | `WordTabs` as in Make (§7.3), first thing under the title, scrolling with the list. The choice lasts while the app is open. Not shown while nothing is saved and there are no folders or tags |
| **Search** (All only) | Material's outlined field, full width, 56 dp, label "Search", a cross to clear it. The keyboard's search key closes the keyboard |
| **Kind** (All only) | `FoldCard`, one line of 48 dp, "Kind: Everything", as in Make. Open: Everything and the kinds there are (Scans, QR codes, Short links). **Only when the library holds more than one of these**, so whoever only scans never sees it |
| **Row** | As in §5.5. With a label's name, that is the title, and what was the title moves to the front of the second line: "www.example.org · Link · 14:20". A labelled short link begins with where it goes. **The site never disappears behind a name.** With a label's colour, the tile has it |
| **Folders** | The quiet word **New folder**, then one row per folder by name: folder icon on the usual tile, name, "12 items · 1 folder". Last "Not in a folder", if there are both folders and items without one |
| **Tags** | One row per tag by name: tag icon, name, "12 items" |
| **In a folder or tag** | The bar says "Folder" or "Tag" with the Back arrow, as on Settings. Below it the name, bold, `titleMedium`, "Work › Events" for a folder in a folder; then quiet words: **Rename**, **New folder** (not inside a folder's folder), **Delete**. Then its folders, then its items by day. "Not in a folder" has no quiet words |
| **Organise** | `FoldCard` above a saved result's closing line, in the Library and after a scan. Folded: the title and, when something is set, one line, "Office Wi-Fi · Work · wifi, guests". On a scan with nothing set, while Keep scans isn't Forever, that line is "Deleted after 30 days, unless you organise it." Open: three rows of 48 dp, Label, Folder, Tags, each with its value or "None"; a tap opens its dialog |
| **Selecting** | The bar says "3 selected", with a cross where Back is otherwise. Selected rows stand on `surfaceContainer`, their tile is `primary` with a tick. Three outlined keys on a band above the tabs: Folder, Tags, Delete. The list doesn't move when it starts |

**Nothing new in kind or size** (owner: buttons and pills not too big, consistent with what is there): keys 40 dp, never stretched, at most three; no chips, no menu, no floating button, no
drag and drop. New are Material's check box, three pixel icons (folder, tag, tick) and five tile colours. **Names people type are never set in the pixel font:** it has no Bengali or Arabic, among others, and draws some letters badly.

### 9.4 Dialogs

Material's `AlertDialog`, as in Settings, its content scrolling when it is long. Nothing changes before Done; Cancel, Back or a tap outside drops it.

| Dialog | Content |
|---|---|
| **Label** | Field "Name", then radio rows No colour, Pink, Purple, Blue, Teal, Brown, each with a 16 dp square. The keyboard waits for a tap, because a colour alone is fine. Empty name and No colour take the label off |
| **Folder** | Radio rows: No folder, then every folder, "Work › Events" after "Work". **A tap chooses and closes**, as there is nothing else to say. **New folder** beside Cancel asks for the name and puts the item in it. With several items in different places no row is chosen |
| **Tags** | Field "Add a tag", then a check box per tag. Enter or a comma turns what was typed into a ticked row; what is still in the field at Done counts, too. With several items a tag that only some have shows a dash and stays as it is unless tapped |
| **New folder, Rename** | Field "Name". Save is gone while the name is empty or taken; then the field says "There is already a folder with that name." (a tag: "There is already a tag with that name.") |
| **Delete a folder** | "Delete this folder?" · "What is in “Work” stays in the Library, without a folder." With folders in it: "The folders in “Work” go, too. What is in them all stays in the Library, without a folder." The name is in the text, because titles are in the pixel font |
| **Delete a tag** | "Delete this tag?" · "What is tagged “wifi” stays in the Library, without the tag." |
| Both, while Keep scans isn't Forever | One more sentence: "You keep scans for 30 days, so older ones that only a folder kept are deleted the next time you open the app." (tag: "that only this tag kept") |

Names: spaces at the ends and line breaks go, at most 40 letters; a `#` typed before a tag goes. `Wifi` and `wifi` are the same name, in every alphabet that has capitals.

### 9.5 Label colours

One set for light and dark, like the verdict colours, with the same ink on them. **Red, yellow and green are left out:** here they mean danger, careful and okay. Five, not the eight once planned: more can't be told
apart by everyone. These five differ in lightness as well as hue [measured, plan F9].

| Pink | Purple | Blue | Teal | Brown |
|---|---|---|---|---|
| `#EE4E9B` | `#A879E3` | `#B1D0FE` | `#3FA3B5` | `#CDA674` |

A colour is never the only sign of anything the app knows. Its name is in Organise and read out by TalkBack ("Blue label"). A link that needs care keeps its warning sign on a coloured tile.

### 9.6 Search

- **It finds** words of the label, the text of the code or link, where a short link goes, and the beginning of a tag's or folder's name. Capitals and accents don't matter. Every word must be there, by its beginning: "exam" finds example.org, "ample" doesn't.
- **It never finds a password.** A Wi-Fi code that matches only by its password isn't shown, as the row couldn't say why.
- **Why:** when the row doesn't show the words by itself, its second line begins with what matched: the rest of a link ("/spring-recipes/lemon"), a line of the card ("Lemon Bakery"), "Tag: lemonade", "Folder: Work".
- Results stay in the order of days. Search and Kind work together. Search is on All only; a folder's items are found there by the folder's name.

### 9.7 States

| State | Shows |
|---|---|
| Nothing saved | As before: Linky (sleepy), "Nothing saved yet", Scan a code. No search, and no words unless there are folders or tags |
| Nothing found | Linky (sleepy), "Nothing found", "Search looks for the beginning of words." |
| No folders | Linky (sleepy), "No folders yet", "Keep things that belong together in one place.", **New folder** (filled) in place of the quiet word |
| No tags | Linky (sleepy), "No tags yet", "Open something you saved and tag it under Organise." |
| Empty folder or tag | "Nothing in here yet." in place of the list |
| Deleted, one or several | "Deleted" / "3 deleted" · Undo |
| Moved, several | "3 moved to Work" / "3 taken out of their folder" · Undo |
| Tagged, several | "Tags changed" · Undo |
| The same, while old scans are deleted and some lost the last thing that kept them | One more sentence: "Scans that nothing else keeps are deleted after 30 days." |
| Folder or tag deleted while open | Back to the list of folders or tags |
| What is selected goes or the list changes | Selection ends with a new search, kind, word or folder; items that are gone leave it |
| Scan not saved | No Organise until Save was tapped |
| Undo couldn't be stored | "Couldn't save it. The phone may be full." with Undo again |
| Couldn't be stored (phone full) | "Couldn't save it. The phone may be full.": a snackbar in the Library, a line in the Organise card. Nothing half done; a row that was swiped away comes back |
| Android ended the app | Word, folder, search text and kind are back; a selection and a half-filled dialog aren't |

A single item's own changes show in the open card at once, so they need no message. Organising never moves an item in the list: days are when it was scanned or made.

### 9.8 Accessibility and motion

- Hold is also TalkBack's "Select" action, with the phone's long-press tick. While selecting, a row is a check box to TalkBack; swiping is off.
- Back undoes one step: selection, then the folder, then as before.
- A coloured tile is read as "Blue label", before the title. Rows in Organise read "Folder, Work, change". The number selected is a live region.
- In big fonts the words and the three keys wrap; a row's lines stay one line each, as now.
- No new motion: cards fold and rows move as elsewhere.

### 9.9 Checks

Screenshots, light and dark, of every state in 9.7 and dialog in 9.4, the five colours, Organise folded and open in the Library and after a scan, selecting; plus blue wallpaper colours, Android 8, font scale 2.0, 360 dp, tablet, landscape.
Compose tests for the flow in 9.2, Back, both ends of Undo, TalkBack's actions, and a folder dialog with 50 folders.

### 9.10 As built, where it differs from the plan above

The sections above say what is built; this is what changed on the way and why.

- **Dialog titles** are in the pixel font, so the questions before deleting carry the name in their text.
- **The search text stays** in its field while a folder is looked at, and counts on All only.
- **A long line found by search** starts near what was found ("…/lemon?x=1"), since the row cuts off its end.
- **A labelled short link** begins its second line with where it goes: with the short link first, the destination was cut off.
- **A phone that is full** could stop the app when something was deleted or put back, since M2b. Now it is said.

## 10. M5b: keys, T.LY and SmartLnks (built 2026-12-26)

Look: [mock](mockups/services.png) ([source](mockups/services.html)). Rules: [ui-ux.md §3.6](ui-ux.md), and §6, whose screen this extends. Facts and tasks:
[M5b plan](../superpowers/plans/2026-12-26-m5b-keys-smartlnks.md).

### 10.1 Job

Use the two services of the brief that don't work without an account or a website, without the Make tab getting harder for everyone who doesn't.

### 10.2 The flow, step by step

1. **Nothing changes** for who never adds a key: spoo.me is chosen, one tap shortens.
2. **T.LY:** choose it in Make. Where the button would be stands "t.ly needs your own key" and **Add key**, which opens Settings, Keys. Back returns to Make, the link still there.
3. **Add key** opens a dialog: paste, Save. Nothing is sent to try it out. The first short link shows whether it works.
4. **TinyURL with a key** is the same row in Make. Its line changes to "With your key: no countdown page." and Custom ending appears.
5. **SmartLnks:** the button says "Copy and open smartlnks.com". They shorten it there, come back, tap Paste, and it is in the Library like any other.

### 10.3 Built from what is there

Read from the code, 2026-12-26. Nothing here is a new kind of control.

| Part | Taken from | Rule |
|---|---|---|
| Page "Keys" | `SettingsPage`, as Settings and Licences | Title with Back; one card per service, 16 dp between |
| Way there | `SettingsCard` with a `TextRow`, as Licences | Card "Services" between Look and About: "Keys", "Your own keys for t.ly, tinyurl.com and spoo.me" |
| Service card | `SettingsCard` | Title: the host. One or two lines. Then the actions |
| Add key | Outlined `PixelButton`, 40 dp, as "Clear history" | The only button on a card. Never filled: adding a key isn't the point of the app |
| Get a key, Replace key, Remove | `QuietAction` | Words, beside or instead of the button |
| Dialog | `OrganiseDialog` (label, tags), moved to `:core:ui` as `AppDialog` | Cancel and Save. `SecureFlagPolicy.SecureOn`, so no screenshot and no picture in Recents |
| The key's field | Wi-Fi password field of the QR forms, moved to `:core:ui` as `SecretField` | Dots, Show and Hide, no suggestions from the keyboard |
| Problem lines | `NoteRow` | As in §6.4 |
| Rows in Make | `RadioRow` in the Service card | Two more: t.ly, smartlnks.com |
| Pasting the short link | `LinkInput`, as at the top of Make | Its filled Paste is the only filled key on the screen then |

### 10.4 Keys

Above the cards: "Keys stay on this phone, encrypted and out of every backup. Each one is only sent to its own service."

| Card | Without a key |
|---|---|
| t.ly | "Needed for t.ly, which charges for its keys." |
| tinyurl.com | "Free. Without one, tinyurl.com shows a countdown page first and picks the ending." |
| spoo.me | "Not needed. With one, your short links are in your spoo.me account, where you can delete them." |

| State | Shows |
|---|---|
| No key | The line above, **Add key**, Get a key (opens the service's page in the browser) |
| Saved | "Key saved." Replace key, Remove. The key itself is never shown again |
| Can't be read any more | Note "This key can't be read any more", "Add it again."; Add key, Remove |
| Dialog | "Key for t.ly"; field "Key"; below it where to find it: t.ly "On t.ly it is under Settings, API.", tinyurl.com "On tinyurl.com it is under Settings, API.", spoo.me "On spoo.me it is under Settings, API Keys. It starts with spoo_." |
| Dialog, not a key (spaces inside, other alphabets, under 8 or over 512 letters) | "That doesn't look like a key." There is no Save until it changes, as in the Library's dialogs. Spaces and line breaks around it, and a "Bearer" in front, are taken off |
| Phone can't store it | "Couldn't save the key. Try again." The dialog stays, with the key in it |
| Remove | Asks, like Clear history: "Remove the key for t.ly?" / "It still works on t.ly until you delete it there." / Remove, Cancel |

### 10.5 Make

| State | Shows |
|---|---|
| Row lines | t.ly "Needs your own key." or "With your key."; tinyurl.com with a key "With your key: no countdown page."; spoo.me with a key "With your key: your links are in your account."; smartlnks.com "You shorten it on their website." |
| t.ly, no key | Note "t.ly needs your own key", "You can get one on their website."; tonal **Add key** in the button's place |
| Key refused | Note "t.ly didn't accept your key", "It may be mistyped, deleted or without permission to make links."; the button; Change key. **Never sent again without the key,** which would make another kind of link than the row says |
| Key can't be read | Note "The key for t.ly can't be read any more"; tonal **Add key**. Nothing was sent |
| Done, with a key | "Short links are public. You can manage this one on t.ly." instead of "can't be deleted later" |
| First-time note, with a key | Its last sentence is "You can manage it later on t.ly." |
| SmartLnks, before | Outlined for "Careful" and "Danger" as always; else filled: "Copy and open smartlnks.com" |
| SmartLnks, waiting | Note "Your link is copied", "Paste it on smartlnks.com and shorten it there. Then come back with the short link."; field "Short link" with Paste; Open smartlnks.com again. Still there after Android ended the app |
| SmartLnks, what was pasted isn't it | The long link itself: "That is the long link." No link: "No link found in that text." |
| SmartLnks, done | As every other: the card, Copy, Share, Open, "Saved to Library" |

### 10.6 Accessibility and motion

The field says "Key for t.ly, hidden". Problems and "Key saved." are live regions. Buttons that look alike on three cards name their service to TalkBack: "Add key for t.ly". No new motion.

### 10.7 Checks

Screenshots, light and dark: Settings with the card; Keys without, with and with an unreadable key; the dialog empty, filled, shown, refused; Make for every row of 10.5. Plus blue wallpaper colours, Android 8, font scale 2.0,
360 dp wide, landscape for the dialog, tablet. Each opened. The shown key in screenshots is made up.

### 10.8 As built, where it differs from the plan above

- **A key that can't be read** is said above the button, like a refused one, with **Change key** below. In the button's place it would have stayed after the key was replaced.
- **What was pasted back from SmartLnks has a Save key,** "Save to Library". Saving as soon as a link shows would have kept half a link when someone types it.
- **Back from Keys** returns to Make when it was opened there, and to Settings when it was opened there.
- **TalkBack** hears whose key a button is about ("Add key for t.ly"). The field isn't announced as hidden beyond what Android does for passwords.
- **Get a key** for t.ly opens their documentation, which says where the key is; the address of the page itself isn't known, because t.ly can't be read from here.

## 11. M6: VirusTotal (built 2026-12-26)

Look: [mock](mockups/virustotal.png), made from the app's own parts ([how](mockups/virustotal.kt.txt)). Facts and tasks:
[M6 plan](../superpowers/plans/2026-12-26-m6-virustotal.md). Why it looks like this: [review](../reviews/2026-12-26-plan-review-m6-m8.md).

### 11.1 Job

Ask what other security scanners know about a link, because the app's own check can't know a new site is bad. Without anyone sending a private link by accident, and without the Check screen getting heavier for
those who don't want it.

### 11.2 The flow, step by step

1. **Without a key** one folded line, "VirusTotal", stands below "Where it goes". Opened, it says what it does and has **Add key**, which opens Settings, Keys. Back returns to Check with the link still there.
2. **With a key** the card is open: what VirusTotal does with the link, then **Look up on virustotal.com**. One tap, one question.
3. **There is a report:** how many scanners flag the link, and when it was scanned. If any does, the verdict card and "Why" say so, too.
4. **There is none:** the card says so and offers **Have it scanned**, a second tap of its own.
5. **After a trace** the question is about the page the trace found, as with Open, Copy and Share. What scanners flagged about the link as found still counts: a page can look harmless to a tracer and not to a person.

### 11.3 Built from what is there

Read from the code and measured on its screenshots, 2026-12-26. Nothing here is a new kind of control.

| Part | Taken from | Size and rule |
|---|---|---|
| The card | `FoldCard`, as Cleaned and Where it goes | Title row 48 dp, 16 dp below the card above, content 8 dp apart |
| Look up, Have it scanned, Add key | Tonal `PixelButton`, as "Trace redirects" and "Add key" in Make | **40 dp high, its lip included; never stretched; 48 dp to the touch, which Material adds around it.** At most one in the card |
| Cancel | Outlined `PixelButton`, as while tracing | 40 dp |
| See the report, Scan again, Change key | `QuietAction` | Words, 24 dp apart, as "Shorten" and "Make QR code" |
| What VirusTotal does with the link | `bodySmall` in the quiet colour, as the footnote in Cleaned | Always there before a tap, not a dialog once: whether it is wise depends on the link, not on the person |
| A problem | `NoteRow` | As in §6.4 |
| The reason under "Why" | `NoteRow` by way of `Finding` | As every other reason |
| Card on the page Keys | `KeyCard` | A `KeyLook` more |

Rejected: a third word beside "Shorten" and "Make QR code" (it has a result of its own to show), a bar or a ring for "7 of 80" (a new kind of control, and it would make 1 of 80 look harmless), the scanners' names (a long list; the report has them), a sixth verdict.

### 11.4 States and words

| State | Shows |
|---|---|
| No key | Folded. Opened: "Asks dozens of scanners whether they know this link.", "Needs your own free key.", tonal **Add key** |
| Ready | The first line; small: "VirusTotal keeps the link and others can see it. Don't ask about links meant only for you, like a password reset."; tonal **Look up on virustotal.com** |
| Ready, short link not traced | Instead of the first line: "This is a short link. Trace it first to ask about the page behind it." The key stays |
| Asking | "Asking virustotal.com…", **Cancel** |
| Called harmful by two or more | "7 of 80 scanners flag it."; small: "Scanned December 24, 2026"; See the report, Scan again. Verdict **Danger**; reason "Scanners flag this link", "7 of 80 scanners on VirusTotal flag it." |
| Flagged by one, or only "suspicious" | The same line with its number. Verdict at least **Careful**; reason "One scanner flags this link", "1 of 80 scanners on VirusTotal flags it. A single one is sometimes wrong.", or "Some scanners doubt this link", "3 of 80 scanners on VirusTotal flag it, but no more than one calls it harmful." |
| The short link was flagged, then traced to another page | The card is about that page and empty. Verdict as the scanners said; reason "Scanners flag the link you checked", "7 of 80 scanners on VirusTotal flag the one on bit.ly."; for one: "One scanner flags the link you checked" |
| Flagged by none | "None of 80 scanners flags it. New phishing pages are often not known yet."; the date; See the report, Scan again. **The verdict stays as it was** and no reason is added |
| No report | "VirusTotal has no report on this link.", "A scan visits the page and can take a few minutes.", tonal **Have it scanned** |
| Being scanned | "virustotal.com is scanning…", **Cancel**, which stops asking, not the scan. A report from before keeps its verdict and its reason meanwhile |
| Not ready after two minutes | "The scan isn't ready yet. Look again later.", tonal **Look up on virustotal.com** |
| More than 4 in a minute | In the button's place until a minute is over: note "Too many questions at once", "A free key allows 4 a minute." A report or "no report" stays above it |
| 500 a day used up | In the button's place until then: note "Today's questions are used up", "A free key allows 500 a day. It starts again at 6:00 AM." (midnight UTC in the phone's own time and clock) |
| Key refused | Above the button: note "VirusTotal didn't accept your key", "It may be mistyped or deleted."; below it Change key |
| Key can't be read | Note "The key for virustotal.com can't be read any more", "Nothing was sent. Add the key again."; tonal **Add key** |
| Link refused | Note "VirusTotal can't check this link" |
| Offline, no answer in time, not working | The sentences of the shortener: "We couldn't reach virustotal.com. Check your connection.", "virustotal.com took too long to answer. Try again.", "virustotal.com isn't working right now. Try again later." |
| Home network, also when only a trace found that out; `mailto:` and the like | No card |

The numbers count scanners that gave an answer; those that timed out are left out. "Flag" is "malicious" and "suspicious" together.

**Page Keys, fourth card:** "virustotal.com"; "Free, for private use only. With one, Check can ask VirusTotal about a link."; **Add key**, Get a key. In the dialog: "On virustotal.com it is in the menu under your name, API key." The row in Settings: "Your own keys for shortening links and for VirusTotal".

### 11.5 Behaviour

- Editing the link, Put back, choosing another link, or a trace that finds another page stops the question and empties the card. A result never stands beside a link it isn't about. Cancel brings back the last answer about the link. Traced again, each link still has its own.
- A result isn't saved: it gets old, and the date on it is VirusTotal's, not today's.
- What is folded stays folded while the screen is open. Adding a key opens the card; a new or replaced key ends a rest and an open question.
- Used up for the day: VirusTotal doesn't say which limit was hit, so it is assumed when a question is refused again on the same day after a full minute's rest.
- A scan's result sheet and the Library don't get the card; "See in Check" leads to it.

### 11.6 Accessibility and motion

The state line is a live region, so TalkBack says the result; focus stays on the key. "Hide VirusTotal" and "Show VirusTotal" as on the other cards. The verdict changes with its word and Linky's face, not by colour alone. Only Material's size change; instant when animations are off.

### 11.7 Checks

Screenshots, light and dark, `check_scan_*.png`: every row of 11.4 that has a picture of its own, page Keys with four cards. Plus blue wallpaper colours, Android 8, font scale 2.0, 360 dp wide, tablet. Each opened.
On each, the keys measured: 40 dp.

## 12. M3b: export and import (built 2026-12-27)

Look: [mock](mockups/export.png), made from the app's own parts ([how](mockups/export.kt.txt)). Facts and tasks:
[M3b plan](../superpowers/plans/2026-12-27-m3b-export-import.md). Why it looks like this: [review](../reviews/2026-12-27-plan-review-m3b-m8.md).

### 12.1 Job

Not lose the Library with the phone, and take it along to a new one, or from a test build to the released app. Rarely used, so it stays out of the way: one card in Settings, nothing in the Library.

### 12.2 The flow, step by step

1. **Export:** Settings, card Library, Export. A question says how much goes into the file and that it can be read by anyone who has it. "Choose a place" opens Android's own window with a name filled in. Then "Exported 42 items."
2. **Import:** Import opens Android's window. The app reads the file and changes nothing yet. A question says what would come in. Import, then "38 items imported."
3. **The same file again** changes nothing, and the app says so. That is also how to check a copy.

### 12.3 Built from what is there

Read from the code and measured on the mock, 2026-12-27. Nothing here is a new kind of control.

| Part | Taken from | Size and rule |
|---|---|---|
| The card | `SettingsCard`, between Scans and Look | As the others: 16 dp apart, content 8 dp apart |
| Export, Import, Cancel | Outlined `PixelButton`, as "Clear history" | **40 dp high, its lip included; as wide as the word; 8 dp apart; 48 dp to the touch.** At most two. None is filled |
| The line above them | `Hint` | One sentence or two |
| Questions | `AppDialog`, as "Remove the key" | Title without a number, action, Cancel |
| Problems | `NoteRow` above the keys | As in §6.4. Goes with the next tap |
| Done | Snackbar, as "Picture saved." | |

Rejected: a page of its own (two keys don't fill one), a third key "Clear library", a choice of formats (Q24), a bar for the progress (a new kind of control for a few seconds), Export in the Library's bar (rare things don't belong there).

### 12.4 States and words

| State | Shows |
|---|---|
| Ready | "It is only on this phone. Keep a copy in a file, or take it to another phone."; **Export**, **Import** |
| Library empty | "Nothing to export yet. A file from another phone can be imported."; **Import** |
| Question, export | "Export your library?" · "42 items go into the file in plain text, 2 Wi-Fi passwords among them. Anyone who has the file can read it." Without passwords the middle part is left out · "Your keys for services aren't in it." · **Choose a place**, Cancel |
| The file's name | `url-toolbox-2026-12-27.json`, today's date; it can be changed in Android's window |
| Writing, reading, importing | "Exporting…", "Reading the file…", "Importing…" in place of the line; **Cancel** in place of the keys. Shown at once, whatever the size |
| Exported | Snackbar "Exported 42 items." Only after the file was read back and is the same |
| Written, but it reads back differently or not at all | Note "The file may not be complete", "Import it once to check it: nothing comes in twice. Or try another place." The file stays: a cloud may only be late |
| The library can't be read, or is over 8 MB | Note "Your library couldn't be exported", "It is too big for one file, or it can't be read." |
| Couldn't write | Note "The file couldn't be written", "Try another place. If you replaced a file, that one may be damaged now."; a file made for this is deleted there if its app allows it, one that had something in it never is |
| Question, import | "Import these items?" · "52 items, exported on December 27, 2026.", all that are in the file; "52 items are in the file." when it has no sensible date · "35 are new." and, if there are any, "3 items you already have get a name, colour, folder or tags from it." and "4 folders and tags come along." · if any, "12 old scans are left out, because you keep scans for 30 days." · if any, "2 can't be read and are left out." · "Only import files you made yourself." · **Import**, Cancel |
| Imported | Snackbar "38 items imported.", or, when nothing else was new, "4 folders and tags imported." |
| Nothing to do | Snackbar "Everything in this file is in your library already." No question |
| Only old scans or unreadable items in it | The same question sentences as a note, without Import: "Nothing to import", then the sentence that applies |
| Not our file | Note "This isn't an export from URL Toolbox", "Nothing was imported." |
| Ours, but cut off or damaged | Note "This file is damaged", "Nothing was imported. Try another copy." |
| From a later version of the app | Note "This file is from a newer URL Toolbox", "Update the app, then import it." |
| Over 8 MB, or made to fill the memory | Note "This file is too big", "Nothing was imported." |
| Can't be opened | Note "This file couldn't be opened", "Try another copy." |
| Phone full | Note "The items couldn't be saved", "The phone may be full. Nothing was imported." |
| No app for files | Snackbar "No app can do that.", as elsewhere |
| The library can't be read, at an import | Note "Your library couldn't be read", "Nothing was imported." |
| Cancelled, or left Settings | Back to ready. An import leaves nothing half done, an export no new file. An older file that was being replaced may be cut off |
| Another tap while a cancelled one still waits for a slow place | "Exporting…" or "Reading the file…" with Cancel, until its turn |

Every number is a plural. One item with a password: "1 item goes into the file in plain text, with 1 Wi-Fi password."

**Clear history, on the way:** its question becomes "Clear history?" with "12 scans are deleted. You can't undo this.", because the pixel font's 2 reads badly (§12.7).

### 12.5 Behaviour

- What you have stays: a name, colour or folder is only filled in where there is none, tags are added, nothing is replaced or deleted.
- An item is the same when its kind and its text are the same, as everywhere in the app.
- Items keep the day they were scanned or made, so an import doesn't push today's scans down.
- What a link is, its cleaned form and its verdict are worked out on this phone with today's rules. A file can't call a link safe.
- Leaving the screen stops what is going on; turning the phone doesn't.
- Nobody is contacted by the app. A place in a cloud is that cloud app's doing, chosen by the reader.

### 12.6 Accessibility and motion

The line is a live region, so TalkBack says "Importing…" and the result. After a question focus is back on its key. No new motion.

### 12.7 The pixel font: what a title may hold

Measured 2026-12-27 on the mock. Two rules for every title in Pixelify Sans, beside the one about "B" (ui-ux.md §3.6):

- **Joined letters are off** (`liga 0`, as for links). On, "fi" becomes one shape: "this file" read as "this Ale". Off, it is clear [measured].
- **No numbers people act on.** The 2 looks like an 8 turned over. Numbers go into the text below. The Library's "3 selected" stays: it counts what is on the screen.

### 12.8 Checks

Screenshots, light and dark, `settings_library_*.png`: every row of 12.4 that has a picture of its own, both questions with every sentence. Plus blue wallpaper colours, Android 8, font scale 2.0, 360 dp wide, landscape for the questions, tablet. Each opened;
on each, the keys measured: 40 dp. Existing pictures of Settings change by one card, headings with "ff", "fi" or "fl" by those letters.

## 13. M8a: one row in About, and what every screen has to pass (2026-12-28)

Facts and tasks: [M8a plan](../superpowers/plans/2026-12-28-m8a-ready-for-the-store.md). Why: [review](../reviews/2026-12-28-plan-review-m8.md) S2, S4.

### 13.1 The row

**Job:** ask something, report a fault or a false alarm, or read the source.

| Part | Taken from | Rule |
|---|---|---|
| Place | Card About, between Version and Licences | |
| Title and line | `TextRow`, as "Licences" | "Source code and questions" · "Opens github.com. Report a fault or a false alarm there." |
| Tap | As "Get a key" on the page Keys | Opens the browser. Without one: the snackbar "No browser found. Copy the link instead?" with Copy |

No button, no icon, no new kind of control. The app sends nothing: what is written there, the person writes. Rejected: a form in the app (it would need a server and an account), "Tell us" beside every verdict (it would stand on every screen for something rare, and invite people to post a private link in public).

### 13.2 For the ear

- The title of a screen is a heading, as the titles of cards are.
- Two controls on one screen never sound the same. Where their place tells them apart for the eye, a longer name does for the ear: "Copy text" beside "Copy" for the link in it.

### 13.3 What every recorded picture is checked for, from now on

By a program, in the gate, for pictures of Android 14 and newer: every control has a name; at least 48 dp to the touch; no two controls that sound the same or cover each other; text at 4.5 : 1 or more, 3 : 1 from 24 sp on, or 18.66 sp in bold; of a text in two colours the stronger one counts; an order of reading that ends. Left out on purpose, each with its reason in the code.

## 14. M7a: more ways in, and two new answers (2026-12-28)

Facts and tasks: [M7a plan](../superpowers/plans/2026-12-28-m7a-everyday-ways-in.md). Why: [review](../reviews/2026-12-28-app-and-roadmap-review.md).

### 14.1 Job

Get to the answer without looking for the app first: from a picture in a chat, from the icon, from the bar above the screen. Every way ends on a screen that exists.

### 14.2 Ways in

| From | Name people read | Lands on | Then |
|---|---|---|---|
| Share sheet, a picture | URL Toolbox | Scan, with the code's result, as if picked there | Back: the app the picture came from. No camera permission needed |
| The app's icon, held | **Scan** | Scan | |
| | **Check** (long: Check what you copied) | Check, with the copied text in it | Nothing copied: Check, empty |
| | **New QR** (long: Make a QR code) | Make, QR code | What was typed there is still there |
| Tile | **Scan a code** | Scan. On a locked phone Android asks to unlock first | |

- **The clipboard is read once, after the tap on Check**, when the screen is there. If Android answers with nothing, the app looks again for one second, because Android 16 can refuse it while windows change. Never by itself (03-requirements.md AN-9).
- Coming back by the recent apps repeats nothing: Android hands the same intent over again, and what was copied since may be a password.
- The app's icon finds what a shortcut opened; there is one copy of the app, not two.
- Back from a shortcut or the tile leaves the app, as Back from a shared link does.
- Icons: the app's pixel icons. Tile: white, 24 dp, one colour, as Android asks. Shortcuts: `primary` of the plain theme on `primaryContainer`, because Android draws them, not we.
- Sharing several pictures at once: not offered.

### 14.3 Words

| Where | Words |
|---|---|
| A code that signs a device in | Verdict **Careful**. Reason: "Signs another device in to your account" · "Go on only if you are signing in yourself and the code is on your own screen. Otherwise somebody else gets in." For Telegram, Signal, WhatsApp, Discord and Steam |
| Product, main key | **Search the web**. Left out when the check digit is wrong: the number was misread |
| A text that only looks like an address (`1.2.3.4`, `backup.zip`) | The text stays there as written, with "Link in this text" below. Only a whole link stands alone |
| App link (`tg://…`, `upi://…`) | Copy and Share, no Open |
| Text, quiet word | **Search the web**, beside "Make QR code". Only for a text in one line of at most 200 characters, without a link in it |
| No app that searches | The sentence that is there for such cases: "No app can do that." |

A tap hands the words to the search app or browser the person has chosen. URL Toolbox contacts nobody.

### 14.4 Accessibility and motion

Nothing moves. Shortcuts and tile are read out by Android with their names. The new reason is part of the verdict that is read out already.

### 14.5 Checks

Screenshots, light and dark: a login code's result; a product; a short text. Keys measured: 40 dp. On the emulators: every way in, with the release build.

## 15. M7b: keep a link, show a barcode (built 2026-12-29)

Facts and tasks: [M7b plan](../superpowers/plans/2026-12-29-m7b-keep-and-show.md). Why: [review](../reviews/2026-12-29-feature-complete-review.md).

### 15.1 Job

Come back to a link you looked at. Hold a saved card's barcode up to a till.

### 15.2 Built from what is there

| Part | Taken from | Rule |
|---|---|---|
| Closing line of Check | `ResultFooter`, as on a scan's result (§5.4) and under a made code (§7.3) | "Not saved" · **Save**, then "Saved to Library". The last thing on the screen, below VirusTotal |
| Card Organise on Check | `OrganiseCard`, lent by the Library as to the scanner (§9.3) | Only once it is saved, above the closing line |
| "Show barcode" | `QuietAction` in the line of words under the keys (§6.6) | First in the line, because it is about this very code |
| The barcode, full screen | §7.6: white, bright, awake for two minutes, what it says below, **Close** | One frame for both: `FullScreen` |
| Library row and sheet of a kept link | Those of a scanned link | "Link · 15:20"; the sheet ends "Saved Dec 29, 2026, 15:20" · Delete |
| Card Kind in the Library | §9.3 | One more row, "Checked links", when there are any |

### 15.3 Behaviour

- **What is saved is what Open, Copy and Share use:** the cleaned link; after a trace, the page it led to. A part that was put back stays in.
- **Never by itself.** A link you check may be private. Kept links don't expire with "Keep scans", and "Clear history" leaves them alone, like made codes.
- "Saved to Library" also shows for a link that is there already as a scan, with or without its tracking parts, a short link or a made code; Organise is then about that item. Deleted in the Library, it says "Not saved" again.
- Not offered for a link that can run code (`javascript:`), like Copy link and Make QR code.
- **A warning isn't forgotten:** when the trace or VirusTotal had found "Careful" or "Danger", the offline check can't see that later. The row and the sheet keep that word, Open stays "Open anyway", and one line says so; so does Check, until VirusTotal is asked again. A warning found after saving reaches the saved link, a scan of it, and the link that led there *(after the review, 2026-12-29)*.
- **"See in Check" keeps the parts that were put back,** or Check would show another link, "Not saved".
- **The barcode is drawn in whole pixels,** as large as fits, with the empty rim scanners need. Bars that would come out thinner than 1 dp are drawn along the long side of the screen when they are thicker there. A code of so many bars that they would be thinner than 1 dp even there, on a usual phone, has no "Show barcode".

### 15.4 Words

| Where | Words |
|---|---|
| Check, closing line | "Not saved" · **Save** · "Saved to Library" |
| The phone is full | Snackbar: "Couldn't save it. The phone may be full." |
| Sheet and Check, a link with an old warning | "An earlier check found this. An offline check can't see why." |
| Quiet word | **Show barcode** |
| For the ear, on the picture | "Barcode: Product code · 4006381333931", what the line below it says |
| A window too small for it | "There isn't enough room here to show this barcode." |

### 15.5 Accessibility and motion

The closing line is read as on the scanner's result. The barcode is one picture to TalkBack. Nothing moves but the cards that fold.

### 15.6 Checks

Screenshots, light and dark: Check not saved (every picture of Check) and saved, with Organise folded (open, it is the Library's own picture); the sheet of a link with an old warning; a product and a Code 128 card with the new word; full screen for EAN-13, a long Code 39 along the screen, Data Matrix, PDF417, landscape, font scale 2.0. **Every picture with a barcode is read back by the test.** Keys measured: 40 dp.

## 16. M7c: age of the site (built 2027-01-02)

Facts and tasks: [M7c plan](../superpowers/plans/2027-01-02-m7c-site-age.md). Why: [review](../reviews/2027-01-02-what-comes-next-review.md). [As built](../superpowers/plans/2027-01-02-m7c-site-age.md#as-built-2027-01-02). Mock: [site-age.png](mockups/site-age.png), drawn with the app's own parts.

### 16.1 Job

Somebody sent me a link to a site I don't know. Is it one of those that were put up last week?

### 16.2 Built from what is there

| Part | Taken from | Rule |
|---|---|---|
| Card "Age of the site" | `FoldCard`, as "Where it goes" (§4.12) | Between "Where it goes" and VirusTotal. Open at first; folding is kept |
| Who is asked | As above the Trace key (§6.9) | Host and site named before the tap, in small text |
| The key | `PixelButton`, `Tonal`, 40 dp | One. Gone once there is an answer, back after a failure |
| While asking | VirusTotal's card (§11) | One line and **Cancel** |
| The answer | `StateLine` | TalkBack says it when it comes |
| The reason | `Reasons`, "Why" | Only when the site is new |

No card where there is nobody to ask: an ending whose register isn't on the public list (.de, .io, .co …), an address made of numbers, the home network, a link that isn't a web link, a short link before it is traced.

### 16.3 States and words

| State | On the card | Verdict |
|---|---|---|
| Ready | "Many scam sites are only days or weeks old." · small: "Asks rdap.verisign.com, the register for .net. It learns the name example.net, not the whole link." · **Look up age** | As it was |
| Asking | "Asking rdap.verisign.com…" · **Cancel** | |
| New, under 30 days | "Registered 6 days ago, on December 27, 2026." ("today", "yesterday"; days up to two months, months up to two years) | **Careful**, or **Danger** beside a lookalike warning. Why: "This site is new" · "example.net was registered less than a month ago. Honest sites are new once, too. Go on only if you know who runs it." |
| Young, under 6 months | "Registered 3 months ago, on October 1, 2026." · small: "That is still young for a shop or a bank." | As it was |
| Old | "Registered 31 years ago, on August 14, 1995." · small: "Old sites can be broken into, so this alone doesn't make a link safe." | As it was |
| Not in the register | "The register doesn't know example.net. It may be gone, or a page on somebody else's site." | As it was |
| No date | "The register doesn't say when example.net began." | As it was |
| Refused | Note: "rdap.verisign.com doesn't want to answer right now. Try again later." · key | As it was |
| No connection, too slow, not working | VirusTotal's sentences with the register's host (§11.4) · key | As it was |

### 16.4 Behaviour

- Never asked by itself, not on a scan's result either: that leads here by "See in Check".
- After a trace the card is about the site the trace reached; what was asked before is kept for the way back. A new site stays a reason when it sends the browser on to another.
- Saving a link doesn't keep this warning: a site doesn't stay new.

### 16.5 Accessibility, motion, checks

The key is spoken with the host: "Look up age, asks rdap.verisign.com". Nothing moves but the card that folds. Screenshots: M7c plan, Task 5. Keys measured: 40 dp.

## 17. M7d: codes that explain themselves (built 2027-01-02)

Facts and tasks: [M7d plan](../superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md). Why: [review](../reviews/2027-01-02-what-comes-next-review.md). Mock: [code-kinds.png](mockups/code-kinds.png).

### 17.1 Job

I scanned something and got a wall of letters. What is it, and is it safe to use?

### 17.2 Built from what is there

Card, rows, hidden secret with "Show", note, keys, quiet words and closing line are those of §5.4. New are four icons on the 16 × 16 grid (card, key, SIM, ticket) and their names. Labels stand in the column that Wi-Fi and contacts use.

### 17.3 The kinds

| Kind | Rows | Keys | Quiet words | Closing line |
|---|---|---|---|---|
| **Login key** | For · Account · Key (hidden). An export of several: "This code holds several login keys, as an authenticator app exports them." | **Open in authenticator** · Copy key | | "Not saved: whoever has it can make your login codes" · **Save** |
| **eSIM** | Provider · Code (hidden) | **eSIM settings** · Copy code | | "Not saved: whoever has it can take your eSIM" · **Save** |
| **Payment** | To · Account · Amount · For | Copy account · Share. For `upi:` and `bitcoin:` **Open payment app** · Copy account. For Pix and its like Copy code · Share | Make QR code | As always |
| Payment that can't be right | The same, and the warning | Copy | | As always |
| **Product code** with pack data | Number · Use by / Best before · Batch · Serial | **Search the web** · Copy · Share | | As always |
| **Boarding pass** | Name · Flight · Route · Date · Seat | Copy | Show barcode | As always |
| **Service code** that forwards calls | The code, and the warning | Dial anyway · Copy, both outlined | | As always |
| **Service code**, any other | The code | **Dial** · Copy | Make QR code | As always |

- The first key is filled, apart from a payment without an app and a forwarding code: nothing there should look like the thing to do.
- Secrets have no "Make QR code", no "Share" and no "Search the web". Copying one tells Android to keep it out of the clipboard's preview, as for a Wi-Fi password.
- "Account" is shown for bank transfers, payment links and Pix. Other payment codes of shops keep it in places that differ by country, so their cards leave it out.
- A boarding pass shows day and month only: the pass doesn't say the year, and the nearest is taken to work the day out.
- In the Library: icon, name of the kind, and who it is for; never the secret.

### 17.4 Words

| Where | Words |
|---|---|
| Payment, note | "Compare this with your bill before you pay. Scammers put their own codes over real ones." |
| A payment that can't be right | Warning, as for forwarding: "Don't pay with this code" · "The account number in it can't be right.", or "It was changed or misread." No "Copy account" |
| Forwarding | "This would forward your calls" · "Dialled, it sends your calls to 15551234567. Scammers use this to get at your login codes." |
| Another service code | Name of the card: "Service code" · note: "Your phone or network runs this when you dial it." |
| Use-by date gone | "The use-by date has passed." |
| A web link with pack data | Below the link's answer, a card "On the package" with the same rows |
| No eSIM page on this phone | "No app can do that.", as elsewhere |
| Export's question | "… 2 Wi-Fi passwords and 1 login key or eSIM among them." |

### 17.5 Accessibility, motion, checks

The hidden key is read as "Key, hidden". The forwarding warning comes before the keys, for the eye and the ear. Nothing moves. Screenshots: each kind light and dark; login key shown; payment at double font size and on a small phone; the Library with one of each. Titles are in the pixel font and hold no numbers people act on (§12.7). Keys measured: 40 dp.

## 18. M7f: an old copy of a dead page, and a list from the Library (2027-01-02)

Facts and tasks: [M7f plan](../superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md).

| Where | What | Built from |
|---|---|---|
| Check, "Where it goes", after a trace that ended at a page that is gone (404, 410, or the name doesn't exist) | Small: "web.archive.org may have kept this page. It learns the link." · **Look for an old copy** | A quiet word, as "See the report" (§11). Last in the card, below "Trace redirects" where that shows |
| Library, while items are selected | **Copy list** · **Share list** | Quiet words in a line below Folder, Tags and Delete, as under a result's keys (§6.6). No fourth key |

- The old copies open in the browser. The app contacts nobody, and the link goes there without name, password and `#…`.
- A list has one line for each item, in the order on the screen: a link whole, a text in one line, anything else what its card says. Passwords and login keys are never in it.
- Too long for other apps to take: "That is too much for one list. Choose fewer items." Nothing is copied then.
- After copying, the items stay selected: the next thing may be a folder for them.
- On Android 8 to 12 the app itself says "Copied", for everything it copies. It said "Link copied" before, also of texts.

Screenshots: the two ends of a trace, light and dark, double font size; the selection as before. Keys measured: 40 dp.

## 19. Later screens

Planned here, using the headings above, before each milestone starts: several codes in a row (M7e), rule updates (M9), and each settings page with the feature it
belongs to. Each plan is reviewed against ui-ux.md before code is written.
