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

## Options Considered

### Option A: zxing-cpp decode + ZXing encode (chosen)
| Dimension | Assessment |
|---|---|
| Complexity | Low (Maven Central AAR, reads `ImageProxy` directly) |
| Cost | Free |
| Performance | Native C++, multi-format, inverted codes; markedly faster than ZXing Java |
| Precedent | Binary Eye ships zxing-cpp on F-Droid |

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
1. [ ] Spike in M2: decode benchmark (fps, CPU) on a low-end device vs ZXing Java.
2. [ ] ABI split + `VercodeOperation` plan documented in the release guide.
