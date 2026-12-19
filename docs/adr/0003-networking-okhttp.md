# ADR-0003: OkHttp + kotlinx.serialization, no Retrofit/Ktor

**Status:** Accepted (owner, 2026-12-19)
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
Network needs are small but unusual: ~6 provider endpoints, a VirusTotal client, and a redirect
tracer that must control every hop (no auto-follow, no cookies, guarded DNS, HEAD→GET fallback,
cleartext allowed for http links). Registrable-domain lookups need the Public Suffix List.

## Decision
Use OkHttp 5 directly with kotlinx.serialization. Two client configurations from one factory:
`apiClient` (HTTPS-only interceptor, JSON) and `tracerClient` (`followRedirects(false)`,
`CookieJar.NO_COOKIES`, guarded `Dns`, strict timeouts). Use `HttpUrl.topPrivateDomain()` for PSL.

## Options Considered

### Option A: OkHttp direct (chosen)
| Dimension | Assessment |
|---|---|
| Complexity | Low |
| Size | Smallest of the options; already brings PSL |
| Control | Full, per hop |

### Option B: Retrofit + OkHttp
**Pros:** declarative endpoints. **Cons:** extra dependency for a handful of calls; the tracer bypasses it anyway.

### Option C: Ktor client
**Pros:** multiplatform. **Cons:** larger, an engine on top of OkHttp anyway, no benefit here.

## Trade-off Analysis
Hand-written provider clients are ~50 lines each and easy to unit-test with MockWebServer; the size
and control benefits outweigh Retrofit's convenience.

## Consequences
- Easier: precise tracer behaviour, small APK.
- Harder: a bit more boilerplate per provider (mitigated by a small `JsonPost` helper).

## Action Items
1. [ ] `HttpClientFactory` and guarded `Dns` in `:core:network` (M1).
