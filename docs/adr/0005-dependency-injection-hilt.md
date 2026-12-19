# ADR-0005: Hilt for dependency injection

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
Multi-module app with ViewModels, repositories, two OkHttp clients, Room, DataStore and WorkManager.
We want compile-time safety and test overrides without runtime reflection cost.

## Decision
Hilt (Dagger 2.61, androidx.hilt 1.4.0), KSP processing. Pure-JVM modules use only `javax.inject`.

## Options Considered
| Option | Pros | Cons |
|---|---|---|
| **Hilt** (chosen) | Compile-time graph, official guidance, ViewModel/WorkManager integration, test replacement | Build-time cost, annotation processing |
| Koin | Simple DSL, fast builds | Errors at runtime, small runtime overhead |
| Manual DI | No dependency | Boilerplate grows with modules; test wiring by hand |

## Trade-off Analysis
Compile-time errors and zero-reflection runtime suit a battery-conscious app; build cost is acceptable.

## Consequences
- Easier: swapping fakes in tests, scoping clients.
- Harder: KSP config per module (handled in convention plugins).

## Action Items
1. [ ] `HiltConventionPlugin` in `build-logic` (M0).
