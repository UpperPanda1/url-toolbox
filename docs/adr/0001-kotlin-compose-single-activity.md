# ADR-0001: Kotlin, Jetpack Compose, single activity; minSdk 26, targetSdk 37

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
The owner requires Kotlin, a lightweight and battery-efficient app, Material You accent colours, and a
distinctive pixel-art-meets-modern look. Android 16/17 make edge-to-edge, predictive back and
adaptive (any-size) layouts mandatory for apps targeting API 36/37.

## Decision
Kotlin-only codebase with Jetpack Compose UI (Material 3), a single `MainActivity`, Navigation 3.
`compileSdk` 37.2 (`release(37) { minorApiLevel = 2 }`, needed by Compose BOM 2026.12.00), `targetSdk = 37`,
`minSdk = 26`. Kotlin 2.4.21 until Hilt reads Kotlin 2.5 metadata (measured 2026-12-19, see libraries.md).

## Options Considered

### Option A: Compose + Material 3 (chosen)
| Dimension | Assessment |
|---|---|
| Complexity | Low–Med |
| Cost | Free, Apache-2.0 |
| Scalability | Good; adaptive layouts and custom shapes are first-class |
| Team familiarity | Current Android standard |

**Pros:** dynamic colour built in; custom stepped-corner `Shape` and pixel drawing are easy; less code; predictive back and insets handled by the toolkit.
**Cons:** adds ~2–3 MB before shrinking; first-frame cost (mitigated by R8, later a baseline profile).

### Option B: Android Views + Material Components
**Pros:** slightly smaller APK; mature. **Cons:** more boilerplate, custom pixel UI harder, Google's new APIs (Nav3, M3 Expressive) are Compose-first.

### Option C: Kotlin Multiplatform / Compose Multiplatform
**Pros:** future iOS/desktop. **Cons:** not requested; CameraX and Android intents are platform-specific; extra build complexity.

## Trade-off Analysis
Compose's size cost is small after R8 and buys much faster UI work and the custom look the owner wants.
minSdk 26 (Android 8.0, 2017) still covers the large majority of active devices while giving us `java.time`, adaptive icons and simpler
compatibility code; going lower (21/24) adds testing burden for little reach among F-Droid users who
skew toward newer custom ROMs, though some run older devices. The owner confirmed minSdk 26 on 2026-12-19.

## Consequences
- Easier: theming, adaptive layouts, animations, previews, UI tests.
- Harder: keeping APK ≤ 8 MB needs discipline (R8 full mode, no heavy libs).
- Revisit: minSdk if the owner wants Android 7 support; Compose Multiplatform if iOS ever matters.

## Action Items
1. [ ] Scaffold project with these SDK levels in M0.
2. [ ] Add APK size check to CI.
