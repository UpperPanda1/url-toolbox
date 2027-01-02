# 03 · Requirements: F-Droid, Android, privacy, third-party terms

**Date:** 2026-12-19 · **Status:** Research complete

This collects every external rule that constrains the design. Functional requirements
come from the owner's brief (see [CLAUDE.md](../../CLAUDE.md)); this file covers the
non-functional and compliance side.

## 1. F-Droid inclusion

Source: [Inclusion Policy](https://f-droid.org/en/docs/Inclusion_Policy/),
[Anti-Features](https://f-droid.org/en/docs/Anti-Features/),
[Submitting Quick Start](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/).

| ID | Requirement | How we meet it |
|---|---|---|
| FD-1 | App and every dependency must be FLOSS | Only Apache/MIT/BSD/LGPL/MPL/GPL deps; license list in [libraries.md](../design/libraries.md). Repo is GPL-3.0. |
| FD-2 | No Google Play Services, Firebase, Crashlytics, ML Kit, proprietary ads/analytics | Scanner uses zxing-cpp, not ML Kit. No analytics, no crash reporter. |
| FD-3 | Binaries only from trusted repos (Maven Central, Google Maven, JitPack…) and still freely licensed | All deps from Google Maven / Maven Central. |
| FD-4 | Fully FLOSS toolchain (no Oracle JDK) | Build with OpenJDK (Temurin/Debian), Gradle wrapper checked in. |
| FD-5 | No undisclosed anti-features | Declare *NonFreeNet* if F-Droid judges it applies (see §1.1). |
| FD-6 | No downloading executable code | Rules/lists are data (JSON/hosts), never code. |
| FD-7 | Disable AGP "dependency metadata" signing block | `dependenciesInfo { includeInApk = false; includeInBundle = false }` ([F-Droid forum](https://forum.f-droid.org/t/build-fails-with-found-extra-signing-block/29220)). |
| FD-8 | Version name/code in standard Gradle location, one git tag per release (`v1.2.3`) | Static `versionCode`/`versionName` in `app/build.gradle.kts`. |
| FD-9 | Fastlane metadata (`fastlane/metadata/android/en-US/…`): `short_description.txt` (<80 chars, no trailing dot), `full_description.txt`, `images/icon.png`, `images/phoneScreenshots/`, `changelogs/<versionCode>.txt` (≤500 chars) | Added at M0, kept current per release. |
| FD-10 | Reproducible builds recommended (hard to adopt later because the signing key can't change) | Target reproducibility from v1.0: pinned toolchain, no build timestamps, no baseline-profile non-determinism, verify with `apksigcopier`/F-Droid verification. |
| FD-11 | If ABI splits are used, version codes must order armeabi-v7a < arm64-v8a < x86 < x86_64 | Decided in the M2a spike (decisions log Q14). `release.yml` publishes one universal APK; for reproducible-build verification F-Droid's build must match it, so either F-Droid builds the universal APK too, or per-ABI version codes are computed in Gradle (the same values `VercodeOperation` would set) and every split is published. |
| FD-12 | Developed "for at least 6 months in public", unless it has proven users, its author maintains other apps on F-Droid, or it is for an event (read 2026-12-27) | 1.0 on GitHub first; the request from 2027-06-19 (Q25) |

Every rule against the state of the app, and the steps: [F-Droid checklist](../fdroid-checklist.md).

### 1.1 The NonFreeNet anti-feature

*NonFreeNet* applies when an app "promotes or depends entirely on" a proprietary network
service; *TetheredNet* when it depends on a hard-to-replace service with no setting to
point elsewhere. is.gd, TinyURL, T.LY, SmartLnks and VirusTotal are proprietary. URLCheck
ships a VirusTotal module and an unshorten.me call and carries no anti-feature, but we
should **expect a reviewer may add NonFreeNet** for the shortener feature.

Mitigations, which are also good design:
- Make **spoo.me (AGPL, self-hostable) the default** and allow a custom instance URL.
- Core features (scan, generate, clean, inspect, library) work **fully offline**.
- Proprietary services are opt-in, clearly labelled, and never contacted automatically.
- Plan a generic self-hosted provider type (Shlink/Kutt/YOURLS) after v1.

### 1.2 Google's check of who makes an app (read 2026-12-27)

Not F-Droid's rule, but it decides how easily people install from F-Droid.

| What | Source |
|---|---|
| "Android requires all apps to be registered by verified developers for users to install them on certified Android devices", whatever the download source. In force in Brazil, Indonesia, Singapore and Thailand since 2026-09-30 | [Guide](https://developer.android.com/developer-verification/guides) |
| "Our global rollout will begin in January 2027" with seven stores, then "gradually expand to all countries to cover all installation sources" "over several months". No date for sources other than those stores; the overview page says only "in 2027" (checked again the same day) | [Android's blog](https://developer.android.com/blog/posts/android-developer-verification-2027) |
| Not registered: installs and updates only after a setting on the phone ("advanced flow"), or by ADB, which stays as it is | [FAQ](https://developer.android.com/developer-verification/guides/faq). That the setting takes a day the first time is from [the press](https://www.androidauthority.com/how-to-bypass-android-developer-verification-sideloading-rules-3718002/) |
| Registered as an individual: photo ID and proof of address, given to Google. The fee isn't on the pages read | [Full distribution](https://developer.android.com/developer-verification/guides/full-distribution) |
| Free account without ID: at most 50 devices | [Limited distribution](https://developer.android.com/developer-verification/guides/limited-distribution) |
| An app from an open-source store: the maker registers it, with the key it is signed with. When the store signs with its own key, that key has to be added, too | [Open-source apps](https://developer.android.com/developer-verification/guides/open-source-app-registration) |

**For us:** a reason more to sign with the owner's own key and let F-Droid rebuild and compare (FD-10): one key to register, now or later. The choice is the owner's ([Q23](../open-questions.md)).

## 2. Android platform

Targets: **compileSdk/targetSdk 37 (Android 17)**, **minSdk 26 (Android 8.0)** — see
[ADR-0001](../adr/0001-kotlin-compose-single-activity.md) (confirmed by the owner 2026-12-19).

| ID | Requirement | Source | Design response |
|---|---|---|---|
| AN-1 | Edge-to-edge is mandatory (opt-out removed at targetSdk 36) | [Android 16 changes](https://developer.android.com/about/versions/16/behavior-changes-16?hl=en) | Compose `enableEdgeToEdge()`, every screen handles `WindowInsets`; camera preview full-bleed, controls inset. |
| AN-2 | Predictive back on by default; `onBackPressed` not called | same | Navigation 3 back stack + `BackHandler`/`PredictiveBackHandler` only. |
| AN-3 | Orientation/resizability restrictions ignored on ≥600dp; opt-out removed at 37 | [Android 17 target changes](https://developer.android.com/about/versions/17/behavior-changes-17) | Adaptive layouts (window size classes) from day one, scanner works in any orientation, state survives recreation. |
| AN-4 | `usesCleartextTraffic` being deprecated; use Network Security Config | [Android 17 all-apps changes](https://developer.android.com/about/versions/17/behavior-changes-all) | Redirect tracing must reach `http://` links, so base-config permits cleartext; provider/VT clients enforce HTTPS in code. Documented in [ADR-0007](../adr/0007-privacy-and-network-policy.md). |
| AN-5 | Certificate Transparency on by default at target 37; ECH where supported | Android 17 target changes | No action; don't pin certificates. |
| AN-6 | Grant URI permissions explicitly on `ACTION_SEND` (auto-grant ends in Android 18) | Android 17 all-apps changes | Share PNGs via `FileProvider` with `FLAG_GRANT_READ_URI_PERMISSION`; StrictMode `detectImplicitUriPermissionGrant()` in debug. |
| AN-7 | Local-network access needs the runtime `ACCESS_LOCAL_NETWORK` permission at target 37; without it connections to local addresses time out | [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission) (re-checked 2026-12-20) | Redirect tracer may hit LAN/RFC1918 hosts (e.g. a QR pointing at a router). We **refuse private/loopback targets by default** (also an SSRF-style safety measure) and show "local address, not contacted". |
| AN-8 | Per-app memory limits | Android 17 all-apps changes | Analyse downscaled frames; no full-res bitmaps in memory; image import decodes with `inSampleSize`. |
| AN-9 | Background clipboard reads blocked (Android 10+), clipboard access toast (12+) | Platform | Never read the clipboard in the background. QS "clean clipboard" tile opens a tiny transparent activity that reads on focus. Paste chips only on user tap. Mark copied sensitive content (Wi-Fi passwords) `EXTRA_IS_SENSITIVE`. |
| AN-10 | Camera only with runtime permission; no storage permission for image import | Platform | `CAMERA` runtime request with rationale; system Photo Picker (`PickVisualMedia`) falls back to `ACTION_OPEN_DOCUMENT`. |
| AN-11 | Dynamic color (Material You) on Android 12+ | Material 3 | `dynamicLightColorScheme`/`dynamicDarkColorScheme` on API 31+, branded pastel fallback below. |

### Permissions (v1)

| Permission | Why | When requested |
|---|---|---|
| `INTERNET` (normal) | Shorten, trace redirects, VirusTotal, optional rule updates | Install time; used only on user action or explicit opt-in |
| `CAMERA` (runtime) | Live scanning | First time the scanner opens |

The `CAMERA` permission implies a required back camera and autofocus, so stores filter out devices
without them unless the manifest says otherwise [verified: developer.android.com `<uses-feature>`].
Image import works without a camera, so M2b declares `android.hardware.camera.any`,
`android.hardware.camera` and `android.hardware.camera.autofocus` with `android:required="false"`.
Scan haptics use `View.performHapticFeedback` / Compose `LocalHapticFeedback`, which need
no `VIBRATE` permission.

Explicitly **not** requested: location, contacts, storage, Bluetooth, Wi-Fi control,
notifications (no background work notifies), `QUERY_ALL_PACKAGES`.

## 3. Privacy requirements

| ID | Requirement |
|---|---|
| PR-1 | No analytics, telemetry, crash upload, or update checks. (F-Droid *Tracking* anti-feature.) |
| PR-2 | Every network call is caused by a user action or by an automatic option the user turned on. The UI says which host is contacted. |
| PR-3 | Redirect tracing sends no cookies, no `Referer`, a generic User-Agent, and stops at private/loopback addresses. Warn that visiting a link can tell the sender it was opened. |
| PR-4 | API keys (TinyURL, T.LY, spoo.me, VirusTotal) encrypted at rest with an Android Keystore AES-GCM key; excluded from backups; never logged. |
| PR-5 | Library data stays on device and never goes into Android's cloud backup (owner, 2026-12-22, decisions log Q13; [data-model.md §5](../design/data-model.md)). On Android 12+ a direct phone-to-phone transfer keeps it. Keys are excluded from every backup. User-driven export/import via Storage Access Framework. |
| PR-6 | Logs: no URLs in release logs (`Timber`-style tree only in debug, or none). |

## 4. VirusTotal

Source: [Public vs Premium API](https://docs.virustotal.com/reference/public-vs-premium-api),
[Get a URL report](https://docs.virustotal.com/reference/url-info),
[URL object](https://docs.virustotal.com/docs/url-object).

- Public API: **4 requests/min, 500/day**; must not be used in commercial products or
  business workflows; no multiple accounts to dodge limits.
- Therefore **BYOK only**: each user signs up for a free VirusTotal account and pastes their
  own key. We never ship a key. URL Toolbox is non-commercial FOSS, and each user's use is
  personal, which fits the public-API terms. The page Keys says "for private use only".
- Lookup: `GET https://www.virustotal.com/api/v3/urls/{id}` with header `x-apikey`, where `{id}` is the URL as unpadded
  base64url. It gives `last_analysis_stats` (harmless/malicious/suspicious/undetected/timeout) and `last_analysis_date`.
- **A lookup isn't private** (corrected 2026-12-26; this page said "no new submission" before): "Any IoC submitted **or queried** via the API will be
  scanned and added to the VirusTotal dataset", and personal or confidential links must not be used
  ([Scan URL](https://docs.virustotal.com/reference/scan-url)). So the app says it before every lookup.
- If no report exists, "Have it scanned" (`POST /api/v3/urls`, then ask for the analysis) is an explicit second tap.
- No client-side limiter: one request per tap, at most one every 20 seconds while a scan runs. HTTP 429 is explained; the day starts again at 00:00 UTC. Built 2026-12-26 (M6).
- Facts, errors and sources: [M6 plan](../superpowers/plans/2026-12-26-m6-virustotal.md).

## 4a. Domain registers (M7c)

- RDAP (RFC 9082, 9083) replaced WHOIS; registers of generic endings must offer it and give the date of registration
  (ICANN's RDAP Response Profile). IANA's list of them is CC0 and is bundled (`scripts/gen_registers.py`).
- No key, no account. Their terms forbid high-volume and automated questions [read: Nominet, 2027-01-02]. The app asks one
  question per tap and never by itself.
- They learn the site's name and the phone's address, as any server does. Never the path, the subdomain or the rest.
- .de, .io, .co, .ru, .it, .es, .jp, .eu, .us, .ch and .at aren't on the list; no card shows for them.

## 5. Licensing

- Repository license: **GPL-3.0** (already in `LICENSE`).
- Compatible inbound licenses: Apache-2.0, MIT, BSD, LGPL-3.0, MPL-2.0, Unicode-3.0, OFL-1.1 (fonts).
- Data we may bundle:
  - **ClearURLs rules** — LGPL-3.0 ([ClearURLs/Rules](https://github.com/ClearURLs/Rules)), 206 providers, 734 rules, 65 redirections in the snapshot read on 2026-12-19. Keep attribution and license text.
  - **Unicode confusables** (UTS #39 data) — Unicode License v3.
  - **Public Suffix List** — MPL-2.0 (bundled inside OkHttp).
  - Pixel fonts — must be OFL or similar (avoid *NonFreeAssets*).
- Every bundled dataset gets an entry in an in-app "Open-source licenses" screen.

## 6. Security requirements for the URL engine

| ID | Requirement |
|---|---|
| SE-1 | Only `http`/`https` URLs are traced or opened in a browser. `javascript:`, `data:`, `file:`, `content:`, `intent:` from scans are shown as text and flagged. |
| SE-2 | Tracing caps: 10 hops, 5 s connect / 5 s read per hop, 64 KB body read max (meta-refresh sniffing only), 20 s for the whole trace. Every hop outcome is defined in url-safety-engine.md §4. |
| SE-3 | Never execute JavaScript from traced pages; no WebView for inspection. |
| SE-4 | Resolve and block private, loopback, link-local and multicast addresses before connecting (DNS rebinding safe: check resolved IPs via a custom OkHttp `Dns`). |
| SE-5 | Display URLs with bidi-control and zero-width characters made visible; never render untrusted text as HTML. |
| SE-6 | Opening a link always goes through the verdict screen unless the user has chosen "open immediately when there are no warnings". |
