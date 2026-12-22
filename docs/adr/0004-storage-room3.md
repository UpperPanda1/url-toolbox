# ADR-0004: Room 3 on platform SQLite for the library; DataStore for settings

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
Saved scans, generated codes and short links need folders, many-to-many tags, colour labels,
search and filters, plus safe schema migrations.

## Decision
Room 3 (`androidx.room3`, stable since July 2026) with `AndroidSQLiteDriver` (platform SQLite) and
an FTS4 table for search. Preferences DataStore for settings; Keystore-encrypted DataStore entries
for API keys.

## Options Considered

### Option A: Room 3 (chosen)
**Pros:** KSP-only, coroutine-first, Flow invalidation, exported schemas and auto-migrations; new
project so no Room 2 migration cost. **Cons:** newer; fewer community answers than Room 2.

### Option B: Room 2.8
**Pros:** very mature. **Cons:** older API surface we'd migrate away from later.

### Option C: SQLDelight
**Pros:** SQL-first, KMP. **Cons:** different style from AndroidX docs; no gain for this app.

## Trade-off Analysis
Starting on Room 3 avoids a future migration. Platform SQLite + FTS4 keeps the APK small; FTS5 would
need `sqlite-bundled` (~1 MB per ABI) for no visible benefit at our data sizes.

## Consequences
- Easier: reactive library screens, migrations with tests.
- Revisit: FTS5 / bundled SQLite if search quality becomes a complaint.

## Action Items
1. [ ] Schema v1 per [data-model.md](../design/data-model.md) in **M2a** (moved from M3 on 2026-12-22:
   scans are saved automatically from the first scanner build), schemas exported to git.
2. [ ] Confirm an `@Fts4` query runs on `AndroidSQLiteDriver` in a Robolectric test (M2a spike);
   compiling with `@Fts4` was measured on 2026-12-19 (testing.md §2).
