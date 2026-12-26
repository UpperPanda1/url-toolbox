# 02 · Shortener services: APIs, auth and terms

**Date:** 2026-12-19, updated 2026-12-23 · **Status:** Research complete; TinyURL verified against its OpenAPI spec 2026-12-19; re-verify others at implementation

> **2026-12-23: scraping is now allowed** ([ADR-0006, amendment](../adr/0006-shortener-provider-policy.md)). Pages
> re-read that day: spoo.me, is.gd, SmartLnks and TinyURL's blog. t.ly answered 403 on every page and
> TinyURL's terms page came back empty, so those two rest on the 2026-12-19 reading. Where a "Decision" or
> "Plan" below says no scraping, the amendment wins.
>
> **Read again later that day for M5a:** spoo.me's create, rate-limit, terms and privacy pages, nine is.gd and v.gd pages, and TinyURL's
> notice. What was new is marked *(M5a)* below; the facts table is in the [M5a plan](../superpowers/plans/2026-12-23-m5a-shortener.md).

> **Read again for M5b, 2026-12-26:** spoo.me's pages on keys, limits and creating, TinyURL's spec (still 2.4.2), SmartLnks' home page, terms and privacy page. New: a spoo.me key needs the permission
> `shorten:create`, a bad key is 401, a missing permission 403; SmartLnks' terms forbid frames that alter how their pages look; TinyURL keys can be tried with `GET /urls/available/count`, which the app doesn't do.
> t.ly refused all three pages again (403), so it still rests on 2026-12-19. Facts table: [M5b plan](../superpowers/plans/2026-12-26-m5b-keys-smartlnks.md).

The five services requested were spoo.me, T.LY, is.gd, SmartLnks and TinyURL. For each
we read the official API docs where they exist. Where docs were thin we cross-checked
against an open-source client that calls the service today
([OneURL](https://github.com/Lemkinator/OneUrl), Apache-2.0), whose source comments
record observed request/response shapes.

> **Re-verify before coding.** Shortener APIs change without notice. Each provider
> implementation must ship with a recorded-response test (MockWebServer fixture) and a
> manual smoke test against the live service. Fields marked *(verify)* could not be
> confirmed from rendered docs during this research pass.

## Summary

| Service | Anonymous use | Official API | Auth for API | Rate limit (anonymous) | Source openness | Recommendation |
|---|---|---|---|---|---|---|
| **spoo.me** | ✓ | ✓ v1 REST, documented | Optional Bearer `spoo_…` key | 20/min and 200/day (rate-limits page, 2026-12-23) | AGPL-3.0, self-hostable | **Default provider.** Support custom instance URL. |
| **is.gd / v.gd** | ✓ | ✓ simple GET/POST | None | 200 creates/hour per IP, ≤5 concurrent | Proprietary | **Include.** Zero setup, very reliable. |
| **TinyURL** | Legacy endpoint deprecated | ✓ OpenAPI 2.4.2 at api.tinyurl.com | Bearer API token (free plan; verified in spec) | not stated | Proprietary | **BYOK** for clean links, plus the legacy endpoint without a key, labelled as showing a countdown page (2026-12-23). |
| **T.LY** | Only via browser-extension endpoint (unofficial) | ✓ documented | Bearer API token; no free plan listed | 1,000/min with token | Proprietary | **BYOK** (decided 2026-12-19, paid/trial token). Do not use the extension endpoint; T.LY's terms forbid unauthorised bots. |
| **SmartLnks** | Unknown (web form) | ✗ none published | — | — | Proprietary | **In-app page** if a phone test passes (2026-12-23), else the hand-off: open smartlnks.com with the link copied. |

## spoo.me

- Docs: [spoo.me/docs](https://spoo.me/docs/llms.txt) (moved from docs.spoo.me),
  OpenAPI specs v0/v1 published. Source: [spoo-me/url-shortener](https://www.github.com/spoo-me/url-shortener), **AGPL-3.0**.
- **Create (v1, recommended):** `POST https://spoo.me/api/v1/shorten`, `Content-Type: application/json`
  ([reference](https://spoo.me/docs/api-reference/url-shortening/create-shortened-url.md)).

  | Field | Required | Constraint |
  |---|---|---|
  | `long_url` | ✓ | http/https URL (`url` accepted as alias) |
  | `alias` | | 3–16 chars, alphanumeric, `-`, `_` |
  | `password` | | ≥8 chars, letter + number + special char |
  | `block_bots` | | boolean |
  | `max_clicks` | | positive int |
  | `expire_after` | | ISO-8601 or epoch seconds |
  | `private_stats` | | needs auth |

  Success **201**: `{ "alias", "short_url", "long_url", "owner_id": null, "created_at", "status", "private_stats" }`.
  Errors carry `{ "error", "code", "field"? }`; **409** alias taken, **422** validation (`detail[]`), **429** rate limit.
- **Legacy:** `POST https://spoo.me/` form-encoded with `Accept: application/json`
  ([reference](https://spoo.me/docs/api-reference/shorten-url)); "strictly rate limited".
  Don't use it.
- **Limits** ([rate limits](https://spoo.me/docs/rate-limits)): anonymous 20/min; authenticated
  60/min and 5,000/day. The anonymous daily cap is 200/day on the rate-limits page but
  1,000/day on the create page. Design for the lower number.
- **Extras:** emoji aliases (`alias_type: "emoji"`), public stats endpoint
  `GET /api/v1/public/stats/{alias}`, a QR API (we generate QR locally instead).
- *(M5a)* 429 answers carry `Retry-After` (format not stated) and `X-RateLimit-*`. Links made without an account can't be managed or
  deleted later and can't have private statistics; per-link statistics have a public endpoint, so anyone can probably see the clicks
  [inference]. The terms don't forbid other apps using the API; they forbid reselling it.
- **F-Droid angle:** open source and self-hostable, so letting the user set a custom
  instance URL keeps spoo.me from being a *tethered* proprietary dependency.

## is.gd / v.gd

- Docs: [shortening reference](https://is.gd/apishorteningreference.php),
  [usage limits](https://is.gd/usagelimits.php).
- **Create:** `GET|POST https://is.gd/create.php?format=json&url=<encoded>[&shorturl=<alias>][&logstats=1]`.
  v.gd uses the same API at `https://v.gd/create.php`; v.gd links show a preview page before redirecting.
- `shorturl` alias: 5–30 chars, `[A-Za-z0-9_]`, case-sensitive.
- **Response (json):** success `{ "shorturl": "https://is.gd/abc" }`; error
  `{ "errorcode": 1..4, "errormessage": "…" }` — 1 bad long URL, 2 bad alias, 3 rate limited
  (wait ~1 min), 4 other/maintenance. With `format=simple`, errors use HTTP 400/406/502/503.
  *(M5a)* The status of a JSON error isn't documented, so read the body first.
- *(M5a)* Links: at most 5,000 characters, permanent, can't be edited or deleted; statistics only with `logstats=1`, then public.
  is.gd and v.gd are "two separate URL shorteners" with the same API.
- **Lookup (expand) without visiting the target:** `https://is.gd/forward.php?format=json&shorturl=…`
  (per the R `urlshorteneR` client, which links the official lookup reference). Useful for
  the inspector.
- **Never shorten a short link:** the [terms](https://is.gd/terms.php) forbid links "to other URL shortening or
  redirection sites" (read 2026-12-23). The app refuses known shorteners and offers to trace first.
- **Rules:** ≤5 simultaneous connections; 200 creates/hour per IP (100 with `logstats`),
  shared hourly pool; cache results (links are permanent) and **only call on user action**.
  Fits a client app perfectly.

## TinyURL

- TinyURL published [Retiring our old API endpoint](https://tinyurl.com/blog/retiring-our-old-api-endpoint/)
  (Sep 11, 2025): the unauthenticated `https://tinyurl.com/api-create.php?url=…` is deprecated,
  no end date yet, and **links created through it now show an interstitial preview with a
  countdown**. That makes it a poor experience; OneURL has already disabled it. *(M5a)* The notice mentions no
  custom ending for the old address, and says TinyURL may block "known proxies or VPNs" and some free web hosts.
- **Replacement:** authenticated API at `https://api.tinyurl.com`, documented as **TinyURL OpenAPI
  2.4.2 (OAS 3.0)** at [tinyurl.com/app/dev](https://tinyurl.com/app/dev) with the machine-readable spec at
  [tinyurl.com/openapi/v2.json](https://tinyurl.com/openapi/v2.json). Both read in full on 2026-12-19
  (the docs page rendered in a browser; no sign-in needed). Free plan: link shortening, custom aliases,
  keeping track of created links ([TinyURL blog](https://tinyurl.com/blog/retiring-our-old-api-endpoint/)).
- **Auth [verified: OpenAPI spec]:** two schemes are declared: `bearerAuth` (HTTP `Authorization: Bearer <token>`)
  and `tokenAuth` (`api_token` query parameter). **We use Bearer only**, because a token in the URL can end up in
  proxy and server logs. Tokens are created by the account owner under *API Settings* (`/app/settings/api`).
- **Create [verified]:** `POST https://api.tinyurl.com/create`, JSON body `CreateTinyURLRequest`:

  | Field | Type | Constraint (spec) | Notes |
  |---|---|---|---|
  | `url` | string | required | the long URL |
  | `domain` | string | default `tinyurl.com` | branded domains are paid |
  | `alias` | string | minLength 5, maxLength 30 | random if omitted; observed charset `[A-Za-z0-9_]` (OneURL) — validate locally, let the server have the last word |
  | `tags` | array of string | each ≤ 45 chars | paid feature per Pipedream; we don't send it |
  | `expires_at` | string, nullable | ISO 8601, e.g. `2024-10-25 10:11:12` | paid feature per Pipedream; we don't send it in v1 |
  | `description` | string, nullable | 3–1000 chars | optional |

  **200:** `{ "data": { "domain", "alias", "deleted", "archived", "tags", "analytics": {…}, "tiny_url", "created_at", "expires_at", "url" }, "code": 0, "errors": [] }`.
- **Errors [verified]:** HTTP 401 / 405 / 422 / 5xx with `GenericResponse`
  `{ "code": n, "data": [], "errors": ["…"] }`. `code`: 0 OK, 1 not authorized, 2 not implemented, 3 forbidden,
  4 permission denied, 5 validation failed (e.g. `["Invalid URL", "Alias field is too long"]`), 6 not found,
  7 internal error. Map 401/code 1 → "Your TinyURL token was rejected", 422/code 5 → show `errors[]` verbatim.
- **Rate limits:** not stated in the spec. Treat 429 generically (honour `Retry-After` if present).
- **Other endpoints useful later:** `GET /alias/{domain}/{alias}` (link info, hit count), `DELETE /alias/...`,
  `PATCH /change` (edit destination). Not needed for v1.
- **Plan:** BYOK — the user creates a free TinyURL account, makes a token under API Settings and pastes it
  into the app's *Services & keys* screen.
- **Testing:** recorded-response tests (MockWebServer) for 200/401/422/5xx built from the spec examples above.
  A live smoke test is an opt-in script that reads the token from an environment variable on the owner's
  machine (`TINYURL_TOKEN`), skipped when it's absent, never run in CI, never committed (see
  [testing.md](../testing.md)).

## T.LY

- Docs: [t.ly/docs](https://t.ly/docs).
- **Create:** `POST https://api.t.ly/api/v1/link/shorten`, `Authorization: Bearer <token>`, JSON
  `{ "long_url", "domain"?, "short_id"?, "description"?, "expire_at_datetime"?, "expire_at_views"?, "password"?, "public_stats"?, "include_qr_code"?, … }`.
  Response includes `short_url`, `long_url`, `short_id`, `domain`, `expire_at_*`, `created_at`.
  401 without a valid token.
- **Expand:** `POST https://api.t.ly/api/v1/link/expand` `{ "short_url" }` → `{ "long_url", "expired" }`.
  Note: an expand *records a visit*.
- **Limits:** 1,000 creates/min, 500/min other endpoints, 429 with `Retry-After`.
- **Plans:** [pricing](https://t.ly/pricing) lists a 5-day trial and paid tiers from $55/year;
  no free API plan is listed.
- **Terms:** [t.ly/terms](https://t.ly/terms) §3 forbids "automated systems (e.g., bots, scrapers)
  without prior authorization" and evading rate limiting.
- **Unofficial anonymous path:** T.LY's own browser extension calls
  `https://t.ly/api/v1/link/shorten` without a key; OneURL replays it with a spoofed
  `Origin: chrome-extension://…` header and notes it soon answers
  "T.LY account and API key required to create additional short links." **We will not do
  this**: it impersonates another client and breaks without warning (see
  [ADR-0006](../adr/0006-shortener-provider-policy.md)).
- **Plan:** BYOK only.

## SmartLnks

- [smartlnks.com](https://smartlnks.com/) is a "smart link" product (deep links that open native apps,
  targeting, UTM builder, analytics, QR). Currently "Absolutely Free" for six months.
- **No public API or developer docs** on the site; [G2 listing](https://www.g2.com/products/smartlnks/pricing)
  does not mention an API either. It has a Chrome/Firefox extension and a Telegram bot.
- [Terms](https://smartlnks.com/terms) do not address automated access or third-party clients;
  they reserve the right to restrict access. The [privacy policy](https://smartlnks.com/privacy)
  mentions third-party ad networks using cookies and web beacons.
- **The form, measured 2026-12-23 from the page source:** one field ("Enter or paste any url"), Cloudflare
  Turnstile, and a `csrf-token` header, so a plain HTTP request can't use it. The page also carries Google
  Tag Manager and a Facebook pixel. Whether it works without an account isn't known.
- Integrating would mean reverse-engineering a private endpoint behind their web form.
  That is fragile, could break their abuse controls, and an F-Droid reviewer would see it as
  depending on an undocumented proprietary service.
- **Decision (owner, 2026-12-19):** no scraping or private endpoints. SmartLnks appears in the
  provider list as a **hand-off provider**: "Open on SmartLnks" copies the (cleaned) link to the
  clipboard and opens `https://smartlnks.com/` in a Custom Tab, where the user shortens it. The app
  shows a one-line note that the result won't be saved automatically, plus a "Paste short link"
  field so the user can save the result to the library. Revisit if SmartLnks publishes an API.
  See [decisions log](../open-questions.md) Q1.

## Candidate additions (not requested; for later)

Self-hostable FOSS shorteners make a stronger F-Droid story because users can point at
their own server: **Shlink**, **Kutt**, **YOURLS**, **liteshort**, **Polr**, and spoo.me
itself. A generic "self-hosted" provider type can come after v1.

## Implications for the design

*Settled for M5a in the [M5a plan](../superpowers/plans/2026-12-23-m5a-shortener.md); where it differs, the plan wins: one note instead of one per service, no client-side
limiter.*

1. A `ShortenerProvider` interface with capability flags: `requiresKey`, `supportsAlias`,
   `aliasRule`, `supportsExpiry`, `supportsPassword`, `selfHostable`, `termsUrl`, `privacyUrl`.
2. Per-provider **disclosure before first use**: "This sends your link to <service>".
3. Keys stored encrypted on device (Android Keystore), never logged, never exported in plain text.
4. All calls are user-initiated; results cached in local history (is.gd asks for this).
5. Client-side rate limiting and clear 429 messages with retry time.
