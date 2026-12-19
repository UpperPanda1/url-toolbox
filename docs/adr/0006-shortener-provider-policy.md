# ADR-0006: Shortener provider policy — official APIs only, bring-your-own-key, spoo.me default

**Status:** Proposed
**Date:** 2026-12-19
**Deciders:** Project owner

## Context
The owner asked to integrate spoo.me, T.LY, is.gd, SmartLnks and TinyURL by analysing their sites
and APIs. Research ([02-shortener-services.md](../research/02-shortener-services.md)) found: spoo.me
and is.gd offer documented anonymous APIs; TinyURL's anonymous endpoint is deprecated and now adds an
interstitial; T.LY's official API needs a (paid/trial) token and its anonymous path belongs to its
browser extension; SmartLnks publishes no API.

## Decision
1. Integrate **only documented, official endpoints**.
2. Anonymous providers: **spoo.me (default, custom instance URL allowed)**, **is.gd**, **v.gd**.
3. Keyed providers (user supplies their own token): **TinyURL**, **T.LY**; optional key for spoo.me.
4. **No reverse-engineered or impersonated endpoints** (e.g. T.LY's extension endpoint with a spoofed
   `Origin`, SmartLnks' web-form backend).
5. SmartLnks deferred until it offers an API or the owner obtains permission.

## Options Considered
| Option | Pros | Cons |
|---|---|---|
| **Official + BYOK** (chosen) | Stable, honest, respects terms, F-Droid-friendly | Two of five need user accounts; one excluded for now |
| Reverse-engineer private endpoints | All five "just work" without accounts | Breaks without notice, may violate terms or abuse controls, impersonates other clients, reviewer red flag |
| Ship our own keys | No user setup | Keys extractable from APK, shared quota exhausted, violates per-user terms |

## Trade-off Analysis
Reliability and trust are the product's core promise; a link-safety app that impersonates other
clients undermines it. BYOK costs the user a one-time setup only for the services that require it.

## Consequences
- Provider interface carries capability flags (`requiresKey`, alias rules, expiry, password, selfHostable).
- Settings screen gains a "Services & keys" section with links to each service's key page and terms.
- Revisit when SmartLnks publishes an API; consider self-hosted providers (Shlink, Kutt, YOURLS) after v1.

## Action Items
1. [ ] Implement spoo.me + is.gd/v.gd first (M5), then TinyURL and T.LY BYOK.
2. [ ] Owner decision on SmartLnks (open question Q1).
