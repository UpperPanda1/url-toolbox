# ADR-0007: Privacy and network policy — offline by default, explicit network actions

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
The app handles links people may not want shared. F-Droid flags tracking and proprietary-service
dependence. Android 17 deprecates `usesCleartextTraffic` in favour of Network Security Config, but
inspecting `http://` links requires cleartext.

## Decision
- No analytics, crash reporting or update checks.
- Network happens only on user action or an opt-in automatic setting; the UI names the host first.
- Network Security Config: `<base-config cleartextTrafficPermitted="true">` so the tracer can follow
  `http://` hops; API/provider clients enforce HTTPS with an interceptor that rejects non-https URLs.
- Tracer refuses private/loopback/link-local destinations (guarded DNS), sends no cookies/Referer.
- API keys encrypted with Android Keystore AES-GCM, excluded from backups via `dataExtractionRules`.
- Rules/list updates are opt-in, unmetered-only, hash-verified data (never code).

## Options Considered
| Option | Pros | Cons |
|---|---|---|
| **Global cleartext allowed + HTTPS-enforcing API client** (chosen) | Tracer works for any link; APIs still HTTPS-only | Relies on code discipline (tested) |
| Cleartext disallowed | Strict | Cannot inspect `http://` links — a key warning case |
| Per-domain cleartext list | Narrow | Impossible: destinations are arbitrary |

## Consequences
- Privacy promise is simple to state in the F-Droid description.
- Every network feature needs a disclosure string and a test that it doesn't run unprompted.

## Action Items
1. [ ] Network Security Config + HTTPS interceptor + guarded DNS in M1 with tests.
