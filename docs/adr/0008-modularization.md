# ADR-0008: Moderate modularisation with convention plugins

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
Clean architecture and testability matter, but the team is small and build speed matters too.

## Decision
About 18 Gradle modules as listed in [architecture.md §3](../design/architecture.md#3-module-graph):
`:app`, six `:feature:*`, and `:core:*` (designsystem, ui, data, database, datastore, network,
barcode, payload, url, model, testing). Shared build config in `build-logic/` convention plugins. Modules are
created when a milestone first needs them (M0 starts with `:app` and `:core:designsystem`), not scaffolded up front. `:core:url`,
`:core:payload` and `:core:model` are pure Kotlin/JVM.

## Options Considered
| Option | Pros | Cons |
|---|---|---|
| Single module | Fastest to start | Weak boundaries, slower incremental builds later, URL core needs Android to test |
| **Moderate (chosen)** | Clear boundaries, JVM-only core tests, parallel builds | Some setup in M0 |
| Fine-grained api/impl per feature | Strictest boundaries | Overkill for this size |

## Amendment, 2026-12-22
`:core:payload` added (plan review 2026-12-22 N9): parsing and building scan and QR contents is pure
logic with two users, the scanner (M2b) and the QR maker (M4), so it gets its own JVM module with
round-trip tests and a coverage gate instead of living inside the Android `:core:barcode`.

## Amendment, 2026-12-24
`:core:qr` planned for M4a: encoding and drawing QR codes is pure logic with three users (the Make tab, the Library and the emulator's
reading test). As a JVM module every look can be read back by fast tests, with the coverage gate, and its users don't get CameraX with it.

## Amendment, 2026-12-28
`:core:screenshots` added for M8a, used by tests only: ten modules record pictures, and each picture is held against the same rules for
accessibility. Not in `:core:testing`, which pure JVM modules use, too, and which must stay free of Android.

## Consequences
- Feature modules can't depend on each other; shared navigation keys live in `:app`.
- Revisit granularity if build times exceed ~1 min incremental.

## Action Items
1. [ ] Create `build-logic` with `AndroidApplication`, `AndroidLibrary`, `AndroidFeature`, `JvmLibrary`, `Hilt`, `Room` plugins (M0).
