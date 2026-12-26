# ADR-0006: Shortener provider policy — official APIs first, scraping within limits, spoo.me default

**Status:** Accepted (owner, 2026-12-19); amended 2026-12-23: scraping allowed; 2026-12-26: SmartLnks is a hand-off again (owner, Q17)
**Date:** 2026-12-19
**Deciders:** Project owner

## Amendment, 2026-12-23: scraping allowed
The owner lifted the ban on scraping. This replaces points 1, 4 and 5 of the Decision below.

1. **Official API first.** Scraping is for a service with no API a person can use without paying.
2. **Limits that stay** (Claude's proposal, the owner can change them): the app never gets around a human check (CAPTCHA, Cloudflare Turnstile) and never
   poses as another program (T.LY's browser extension, for example). Both get users blocked and are what an
   F-Droid reviewer would object to. No API key ships in the app.
3. **TinyURL without a key** uses its old public address (`api-create.php`), labelled "shows a countdown
   page", because TinyURL adds one to those links. It may close; TinyURL has given no date.
4. **SmartLnks through an in-app page**, if a phone test passes: the app opens smartlnks.com, fills in the
   link, the person presses their button and passes their check, and the app reads the short link from the
   page. A plain request can't work: the form needs Turnstile and a CSRF token [measured 2026-12-23]. That
   page also loads Google and Facebook trackers [measured], so it runs with its storage cleared afterwards
   and the first-use note says so. Until the test passes, the hand-off in point 5 below stays.
5. **T.LY stays bring-your-own-key.** Its site refused our automated reading (403, 2026-12-23) and its terms
   forbid scrapers (read 2026-12-19).
6. **Isolation:** a scraped route is one provider class behind the same interface, with recorded pages as
   fixtures, and one clear error ("SmartLnks changed its page") when it stops working.

### Notes from planning M5a, 2026-12-23
- **Own spoo.me server** (Decision, point 2) comes with M5b's Services page, not M5a (decisions log Q18).
- **Disclosure:** the button names the server on every use, and one note, once, says what short links mean. This replaces a
  first-use note for each service; SmartLnks' in-app page keeps its own, because it loads trackers.
- **TinyURL's old address** documents no custom ending, so none is offered, and says it may block proxies and VPNs.
- **An answer counts only if it is a link on the service's own host,** and no redirect is followed, so nobody but the named server
  gets the link.

## Amendment, 2026-12-26: SmartLnks as a hand-off, and what a key changes
The owner agreed to point 1 on 2026-12-26 (Q17); point 4 is Claude's default (Q18).

1. **SmartLnks is a hand-off,** as in point 5 of the Decision, and point 4 above waits for SmartLnks' written permission or the owner's wish. Their terms: "Without prior approval and
   written permission, you may not create frames around our Webpages that alter in any way the visual presentation or appearance of our Website" (read 2026-12-26).
2. **A request that should carry a key never goes without it.** TinyURL and spoo.me would answer all the same, with another kind of link than the screen promised.
3. **With a key,** requests go to `api.tinyurl.com` and `api.t.ly`. The button names the service, tinyurl.com or t.ly, whose servers they are.
4. **Own spoo.me server:** M5c, after 1.0, if wanted. Expiry, password, click limit: after 1.0, if wanted.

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
5. **SmartLnks is a hand-off provider:** the app copies the link and opens smartlnks.com in a Custom
   Tab; the user shortens it there and can paste the result back to save it. No private endpoints.

## Options Considered
| Option | Pros | Cons |
|---|---|---|
| **Official + BYOK + hand-off** (chosen) | Stable, honest, respects terms, F-Droid-friendly | Two of five need user accounts; SmartLnks is a manual hand-off |
| Reverse-engineer private endpoints | All five "just work" without accounts | Breaks without notice, may violate terms or abuse controls, impersonates other clients, reviewer red flag |
| Ship our own keys | No user setup | Keys extractable from APK, shared quota exhausted, violates per-user terms |

## Trade-off Analysis
Reliability and trust are the product's core promise; a link-safety app that impersonates other
clients undermines it. BYOK costs the user a one-time setup only for the services that require it.

## Consequences
- The owner reviewed scraping as an alternative on 2026-12-19 and chose this policy; T.LY's terms
  forbid unauthorised bots, and TinyURL is retiring unauthenticated access.
- Provider interface carries capability flags (`requiresKey`, alias rules, expiry, password, selfHostable).
- Settings screen gains a "Services & keys" section with links to each service's key page and terms.
- Revisit when SmartLnks publishes an API; consider self-hosted providers (Shlink, Kutt, YOURLS) after v1.

## Action Items
1. [x] M5a: spoo.me, is.gd, v.gd, keyless TinyURL (built 2026-12-23; the live services are the owner's phone test).
   [x] M5b: T.LY, TinyURL and spoo.me with a key, built 2026-12-26 ([plan](../superpowers/plans/2026-12-26-m5b-keys-smartlnks.md)).
2. [x] Owner decision on SmartLnks: hand-off (decisions log Q1, 2026-12-19).
3. [x] M5b: SmartLnks as a hand-off, built 2026-12-26.
