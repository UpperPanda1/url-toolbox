# ADR-0002: zxing-cpp for decoding, ZXing core for encoding, CameraX for capture

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
Scanning must be fast, accurate (damaged, inverted, small codes), battery-friendly and FOSS. Google
ML Kit is the common choice on Play but is proprietary and blocks F-Droid inclusion.

## Decision
Capture with CameraX `ImageAnalysis`; decode with the official zxing-cpp Android wrapper
(`io.github.zxing-cpp:android`, Apache-2.0); encode QR/1D with ZXing Java core (Apache-2.0).
Wrap both behind `BarcodeDecoder` / `BarcodeEncoder` interfaces in `:core:barcode`.

*Amended 2026-12-24 (M4a plan):* the encoder goes into its own pure JVM module, `:core:qr`, as `QrEncoder`, without an interface: there is one
implementation, and `:core:barcode` would bring CameraX to every module that shows a code.

## Options Considered

### Option A: zxing-cpp decode + ZXing encode (chosen)
| Dimension | Assessment |
|---|---|
| Complexity | Low (Maven Central AAR, reads `ImageProxy` directly) |
| Cost | Free |
| Performance | Native C++, multi-format, inverted codes; markedly faster than ZXing Java |
| Precedent | Binary Eye ships zxing-cpp on F-Droid (its maintainer's own JitPack build; we use the official Maven Central artifact, which F-Droid's Inclusion Policy also accepts) |

**Pros:** best FOSS accuracy/speed; less CPU per frame → better battery. **Cons:** native `.so` adds ~1 MB per ABI (use ABI splits); reproducible builds with native code need care.

### Option B: ZXing Java only
**Pros:** pure Java, smallest, trivially reproducible. **Cons:** slower, weaker on hard codes; would need more frames → more battery.

### Option C: ML Kit
**Pros:** excellent accuracy. **Cons:** proprietary, Play Services; F-Droid rejects it. Ruled out.

## Trade-off Analysis
Native decoding costs some APK size but reduces work per scan, which is what drives battery use.
The interface keeps Option B available as a fallback flavour if F-Droid reproducibility ever fails
for the native library.

## Consequences
- Easier: one-tap reliable scans, image import with multiple codes.
- Harder: ABI split version codes for F-Droid; verify reproducibility of the AAR's `.so` files.
- Revisit: if zxing-cpp gains an Android writer API, drop ZXing core.

## Action Items
1. [x] ~~Spike in M2: decode benchmark (fps, CPU) on a low-end device vs ZXing Java.~~ Dropped on
   2026-12-22 (plan review N4): there is no device in the sandbox and an emulator's timing says nothing
   about a phone. Replaced by: the CI emulator decodes a sample set (correctness), and a debug-only
   per-frame timing is checked on the owner's phone against the 150 ms budget.
2. [ ] M2a spike: release built twice with the native library and compared; `.so` kept as shipped
   (`packaging.jniLibs.keepDebugSymbols`; they are already stripped, and F-Droid reports stripping as a
   cause of non-reproducible builds); `check_apk.py` checks 16 KB alignment.
3. [ ] Decide how F-Droid builds the APK (decisions log Q14): one universal APK, which matches what
   `release.yml` signs today, or per-ABI APKs with version codes computed in Gradle so the developer's
   and F-Droid's builds agree.
