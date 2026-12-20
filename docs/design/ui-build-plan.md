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
- **Deferred:** harmonising verdict hues toward the dynamic primary (ui-ux.md §3.1). Compose Material 3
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
- Used only on: verdict card (M1b), scan viewfinder (M2), primary floating action button (M2),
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

## 4. Later screens

Carried into the M1b plan from the design-system screenshots: at font scale 2.0 a long URL wraps inside
the registrable domain (`example.co` / `.uk`). The URL view must keep the registrable domain on one
line (wrap before or after it, never inside), because that is the part the reader judges.


Planned here, using the eight headings above, before each milestone starts: Check result and verdict
card (M1b), scanner and permission states (M2), library (M3), QR maker (M4), shortener (M5),
VirusTotal and rule updates (M6), tiles and shortcuts (M7), and each settings page with the feature it
belongs to. Each plan is reviewed against ui-ux.md before code is written.
