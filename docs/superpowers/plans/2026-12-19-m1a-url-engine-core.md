# M1a URL Engine Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** A pure-Kotlin, fully offline engine that takes any text, finds the URL, cleans tracking parameters, detects deceptive URLs (plain HTTP, punycode, mixed scripts, lookalikes, hidden characters…) and returns a verdict with plain-language reasons.

**Architecture:** New JVM-only modules `:core:model` (data types) and `:core:url` (engine), plus `:core:testing` (fixtures). The engine is a set of small analysers composed by `UrlInspector.inspectOffline()`. No Android imports; OkHttp is used internally only for `HttpUrl` parsing and the bundled Public Suffix List and never appears in public signatures.

**Tech Stack:** Kotlin 2.4.21 (JVM 21 toolchain, `urltoolbox.jvm.library` plugin from M0), kotlinx-serialization-json 1.13.0, OkHttp 5.5.1 (`HttpUrl`, `topPrivateDomain()`), JUnit 4, kotlin.test, Kotest assertions + property 6.3.0, Kover.

**Spec:** [docs/design/url-safety-engine.md](../../design/url-safety-engine.md) §1–3 and §6–7, [docs/research/03-requirements.md](../../research/03-requirements.md) §5–6, [ADR-0007](../../adr/0007-privacy-and-network-policy.md). The redirect tracer (§4), VirusTotal (§5) and UI are **not** in this plan (they are M1b and M6; VirusTotal was M7 until the owner moved it on 2026-12-20).

## Global Constraints

- Packages: `io.github.upperpanda1.urltoolbox.core.model`, `io.github.upperpanda1.urltoolbox.core.url`.
- `:core:model` and `:core:url` must not depend on Android (`urltoolbox.jvm.library` only).
- Input longer than **8,192 chars** is truncated before analysis (protects regex evaluation); a finding `VERY_LONG_URL` is added when the URL itself exceeds **200 chars**.
- Only `http`/`https` URLs are cleaned or analysed for host signals; other schemes produce `NON_HTTP_SCHEME` only.
- Severity per finding kind exactly as the table in url-safety-engine.md §3; verdict rules exactly as §6.
- Bundled data with licence files: ClearURLs `data.min.json` (LGPL-3.0, keep `assets/rules/LICENSE-clearurls.txt`), Unicode confusables subset (Unicode License v3, keep licence and source version), `brands.json` and `shorteners.txt` (ours).
- `:core:url` line coverage ≥ 90 % (Kover `koverVerify`).
- Offline inspection of a typical URL completes in < 10 ms after warm-up (Task 8 benchmark test).
- Testing method: [docs/testing.md](../../testing.md). After Tasks 3, 5, 6 and 7, do a **mutation check** (flip one rule or threshold, confirm a named test fails, restore) and note it in the CHANGELOG entry.
- Commit messages: imperative subject, no AI attribution lines.

## Review Focus

1. **Scheme-less input** like `example.com/login` or `www.paypa1.com`: treat as `https://` for analysis, record `assumedScheme = true`, never add `PLAIN_HTTP`. Test in Task 2.
2. **Hosts with uppercase or a trailing dot** (`PAYPAL.COM.`, `Раураl.com`): normalised before brand matching so they match or don't exactly like their lowercase form. Test in Task 6.
3. **Catastrophic regex input** (very long query strings, thousands of `&`): cleaning finishes in < 50 ms for an 8 KB URL. Test in Task 3.
4. **IPv6 and numeric IPv4 forms** (`http://[::1]/`, `http://0x7f.1/`, `http://2130706433/`): detected as IP literal and private address; never crash the parser. Test in Task 5.
5. **Text with several URLs or URLs wrapped in punctuation** (`(see https://a.com/x).` , `<https://b.com>`): extractor returns clean URLs in order without trailing punctuation. Test in Task 2.

---

### Task 1: Modules and core model types

**Files:**
- Create: `core/model/build.gradle.kts`, `core/url/build.gradle.kts`, `core/testing/build.gradle.kts`; register in `settings.gradle.kts`
- Create: `core/model/src/main/kotlin/.../core/model/UrlInspection.kt`
- Test: `core/model/src/test/kotlin/.../core/model/SeverityTest.kt`

**Interfaces:**
- Produces (in `:core:model`):
  ```kotlin
  enum class Severity { INFO, CAUTION, DANGER }
  enum class Verdict { SAFE, LOOKS_OKAY, CAUTION, DANGER }
  enum class FindingKind { NON_HTTP_SCHEME, PLAIN_HTTP, USERINFO_DECEPTION, IP_LITERAL_HOST, PRIVATE_ADDRESS,
      NON_STANDARD_PORT, PUNYCODE_HOST, MIXED_SCRIPT_LABEL, CONFUSABLE_LOOKALIKE, TYPOSQUAT, BRAND_IN_SUBDOMAIN,
      INVISIBLE_OR_BIDI_CHARS, ENCODED_HOST_OR_PATH_TRICKS, EXCESSIVE_SUBDOMAINS, VERY_LONG_URL, KNOWN_SHORTENER }
  data class Finding(val kind: FindingKind, val severity: Severity, val evidence: String, val relatedBrand: String? = null)
  data class RemovedParam(val name: String, val value: String, val ruleSource: String)
  data class UrlInspection(val input: String, val url: String?, val assumedScheme: Boolean, val cleanedUrl: String?,
      val removedParams: List<RemovedParam>, val unwrappedFrom: String?, val registrableDomain: String?,
      val unicodeHost: String?, val findings: List<Finding>, val verdict: Verdict?)  // null when no URL was found
  ```
  `LOOKS_OKAY` is the best verdict an untraced https URL can get; `SAFE` is only reachable after tracing (M1b), per url-safety-engine.md §6.

- [x] **Step 1:** Write `SeverityTest.severity_order_isInfoCautionDanger` asserting `Severity.entries == listOf(INFO, CAUTION, DANGER)` (scoring relies on ordinal order).
- [x] **Step 2:** Run `./gradlew :core:model:test`. Expected: FAIL (types missing).
- [x] **Step 3:** Create the module files and types above; configure Kover in `:core:url` with `minBound(90)`.
- [x] **Step 4:** Run `./gradlew :core:model:test`. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add core model and URL engine modules"`

### Task 2: URL extraction and parsing

**Files:**
- Create: `core/url/src/main/kotlin/.../core/url/UrlExtractor.kt`, `UrlParser.kt`
- Test: `core/url/src/test/kotlin/.../core/url/UrlExtractorTest.kt`, `UrlParserTest.kt`

**Interfaces:**
- Produces: `object UrlExtractor { fun extract(text: String): List<String> }` — returns candidates in order of appearance, max 20.
- Produces: `sealed interface ParseResult { data class Http(val url: ParsedHttpUrl) : ParseResult; data class Other(val scheme: String, val raw: String) : ParseResult; data object Invalid : ParseResult }`
- Produces: `data class ParsedHttpUrl(val raw: String, val scheme: String, val userInfo: String?, val asciiHost: String, val unicodeHost: String, val port: Int, val isDefaultPort: Boolean, val path: String, val query: List<Pair<String, String?>>, val fragment: String?, val assumedScheme: Boolean, val registrableDomain: String?)`
- Produces: `object UrlParser { fun parse(candidate: String): ParseResult }` — trims, strips one pair of surrounding `<>`/quotes, prepends `https://` when no scheme and the text looks like a host, IDN via `java.net.IDN` (`toASCII` with `ALLOW_UNASSIGNED` off, `toUnicode`), host lowercased and trailing dot removed, registrable domain via OkHttp `HttpUrl.topPrivateDomain()`.

- [x] **Step 1: Write failing tests:**
  - `extract_textWithTwoUrlsAndPunctuation_returnsBothClean`: `"(see https://a.com/x). and <https://b.com>"` → `listOf("https://a.com/x", "https://b.com")`.
  - `extract_schemeLessDomain_returnsCandidate`: `"go to www.paypa1.com now"` → `listOf("www.paypa1.com")`.
  - `extract_plainText_returnsEmpty`: `"hello world"` → `emptyList()`.
  - `parse_schemeLess_assumesHttps`: `parse("example.com/login")` is `Http` with `scheme == "https"`, `assumedScheme == true`.
  - `parse_idnHost_exposesBothForms`: `parse("https://раураl.com")` → `asciiHost == "xn--l-7sba6dbr.com"` (value checked with `java.net.IDN.toASCII` on JDK 21), `unicodeHost == "раураl.com"`.
  - `parse_uppercaseAndTrailingDot_normalised`: `parse("HTTPS://PAYPAL.COM./x")` → `asciiHost == "paypal.com"`, `registrableDomain == "paypal.com"`.
  - `parse_mailto_returnsOther`: `parse("mailto:a@b.c")` → `Other("mailto", ...)`.
  - `parse_garbage_returnsInvalid`: `parse("http://")` → `Invalid`.
  - `parse_coUk_registrableDomain`: `parse("https://login.bank.co.uk")` → `registrableDomain == "bank.co.uk"`.
- [x] **Step 2:** Run `./gradlew :core:url:test --tests "*Url*Test"`. Expected: FAIL.
- [x] **Step 3:** Implement as specified above.
- [x] **Step 4:** Run the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add URL extraction and parsing"`

### Task 3: ClearURLs cleaning engine

**Files:**
- Create: `core/url/src/main/kotlin/.../core/url/clean/RuleSet.kt`, `UrlCleaner.kt`
- Create: `core/url/src/main/resources/rules/clearurls.min.json` (copy of `ClearURLs/Rules` `data.min.json` at a pinned commit), `rules/clearurls.sha256`, `rules/LICENSE-clearurls.txt`, `rules/urltoolbox.json` (own overrides, start empty `{"providers":{}}`)
- Test: `core/url/src/test/kotlin/.../core/url/clean/UrlCleanerTest.kt`, fixtures in `core/testing/src/main/resources/fixtures/clean/*.json`

**Interfaces:**
- Produces: `class RuleSet internal constructor(val name: String, internal val providers: List<Provider>) { companion object { fun parse(name: String, json: String): RuleSet } }` — `Provider` mirrors ClearURLs fields: `urlPattern`, `completeProvider`, `rules`, `rawRules`, `referralMarketing`, `exceptions`, `redirections`, `forceRedirection`. Regexes compiled lazily on first use, case-insensitive.
- Produces: `data class CleanResult(val url: String, val removed: List<RemovedParam>, val unwrappedFrom: String?, val blockedByProvider: String?)`
- Produces: `class UrlCleaner(ruleSets: List<RuleSet>, removeReferralMarketing: Boolean = true) { fun clean(url: ParsedHttpUrl): CleanResult }`
- Semantics (ClearURLs spec): skip a provider when any `exceptions` regex matches the full URL; if `redirections` matches, replace the URL with the URL-decoded capture group 1 and restart cleaning (max 5 unwraps); remove query **and fragment** parameters whose name fully matches a `rules` regex (`^(?:rule)$`); apply `rawRules` as regex deletions on the whole URL; keep untouched params in original order and encoding; later rule sets override earlier providers with the same name.

- [x] **Step 1: Write failing tests:**
  - `clean_utmParams_removedByGlobalRules`: `https://ex.com/a?utm_source=x&id=7&utm_medium=y` → `url == "https://ex.com/a?id=7"`, `removed.map { it.name } == listOf("utm_source", "utm_medium")`.
  - `clean_amazonProduct_keepsDpPath`: `https://www.amazon.com/dp/B000?ref_=abc&tag=me-20&th=1` → `"https://www.amazon.com/dp/B000"` with `removeReferralMarketing = true`; with `false`, `tag=me-20` is kept.
  - `clean_googleRedirect_unwraps`: `https://www.google.com/url?q=https%3A%2F%2Fexample.com%2Fp%3Futm_source%3Dx&sa=D` → `url == "https://example.com/p"`, `unwrappedFrom` is the google URL.
  - `clean_exceptionMatched_leavesUrl`: a URL matching a provider exception (take one from the pinned snapshot, e.g. a Google account URL) is returned unchanged.
  - `clean_fragmentParams_removed`: `https://ex.com/#utm_source=x&a=1` → `"https://ex.com/#a=1"`.
  - `clean_noTrackers_returnsSameInstanceString`: `https://ex.com/a?b=1` → identical string, `removed` empty.
  - `clean_8kbQuery_finishesUnder50ms`: 8 KB URL of 1,000 `&p=…` params → completes in < 50 ms after one warm-up run (Review Focus 3).
  - `ruleSet_snapshotHashMatches`: SHA-256 of the bundled JSON equals `clearurls.sha256`.
- [x] **Step 2:** Run `./gradlew :core:url:test --tests "*UrlCleanerTest"`. Expected: FAIL.
- [x] **Step 3:** Implement `RuleSet.parse` with kotlinx.serialization (`ignoreUnknownKeys = true`) and `UrlCleaner.clean` per the semantics above.
- [x] **Step 4:** Run the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add ClearURLs-compatible cleaning engine"`

### Task 4: Unicode confusables skeleton

**Files:**
- Create: `scripts/gen_confusables.py` (reads Unicode `confusables.txt`, keeps mappings whose target is ASCII letters/digits, writes `core/url/src/main/resources/unicode/confusables-ascii.txt` as `<codepoint hex>\t<target>` lines with a header naming the Unicode version), `core/url/src/main/resources/unicode/LICENSE-unicode.txt`
- Create: `core/url/src/main/kotlin/.../core/url/lookalike/Confusables.kt`
- Test: `core/url/src/test/kotlin/.../core/url/lookalike/ConfusablesTest.kt`

**Interfaces:**
- Produces: `object Confusables { fun skeleton(s: String): String }` — UTS #39 skeleton restricted to the ASCII-target table: NFD → map each code point (unmapped kept) → NFD → lowercase.

- [x] **Step 1:** Run `python3 scripts/gen_confusables.py --version 17.0.0` (source `https://www.unicode.org/Public/security/17.0.0/confusables.txt`; if that host is unreachable, use the same file from the `unicode-org/unicodetools` GitHub repo at the matching tag). Commit the generated file.
- [x] **Step 2: Write failing tests:**
  - `skeleton_cyrillicPaypal_equalsLatin`: `skeleton("раураl") == skeleton("paypal")`.
  - `skeleton_greekOmicron_mapsToO`: `skeleton("gοοgle") == "google"`.
  - `skeleton_digitOneVsL`: `skeleton("paypa1")` equals `skeleton("paypal")` only if the table maps `1`→`l`; assert whichever the generated table says and document it (typosquat handles the rest). [measured: Unicode 17.0.0 maps `1`→`l`, `0`→`O` and `m`→`rn`, so `paypa1`, `g00gle` and `rnicrosoft` are caught as confusables (rule 2 in Task 6), not as typos.]
  - `skeleton_asciiUnchanged`: `skeleton("example") == "example"`. [measured 2026-12-20: wrong; Unicode maps `m` to its prototype `rn`, so the skeleton is `exarnple`. A skeleton is a comparison key, never shown. The test now uses `ebay`, and a second test pins `exarnple`.]
- [x] **Step 3:** Run `./gradlew :core:url:test --tests "*ConfusablesTest"`. Expected: FAIL.
- [x] **Step 4:** Implement `Confusables` (lazy-load the table from resources into `Map<Int, String>`).
- [x] **Step 5:** Run the tests. Expected: PASS.
- [x] **Step 6:** Commit: `git commit -m "Add Unicode confusables skeleton"`

### Task 5: Structural URL analysers

**Files:**
- Create: `core/url/src/main/kotlin/.../core/url/analyze/Analyzer.kt`, `SchemeAnalyzer.kt`, `HostAnalyzer.kt`, `CharacterAnalyzer.kt`, `ShortenerAnalyzer.kt`
- Create: `core/url/src/main/resources/lists/shorteners.txt` (≈150 hosts: bit.ly, t.co, tinyurl.com, is.gd, v.gd, spoo.me, t.ly, goo.su, ow.ly, buff.ly, rebrand.ly, cutt.ly, s.id, …)
- Test: `core/url/src/test/kotlin/.../core/url/analyze/*Test.kt`

**Interfaces:**
- Produces: `fun interface Analyzer { fun analyze(url: ParsedHttpUrl): List<Finding> }` plus `SchemeAnalyzer`, `HostAnalyzer`, `CharacterAnalyzer` (checks `url.raw`, the original candidate text, so hidden characters stripped by parsing are still caught) and `ShortenerAnalyzer(hosts: Set<String>)`.
- Non-http schemes are handled in `UrlInspector` (Task 7): `javascript`, `data`, `file`, `intent`, `content` → `NON_HTTP_SCHEME` DANGER; others (`mailto`, `tel`, `sms`, `geo`, `wifi`…) → INFO.

- [x] **Step 1: Write failing table-driven tests** (≥ 8 positive + 4 negative cases per kind):
  - `PLAIN_HTTP`: `http://ex.com` → CAUTION; `https://ex.com` and scheme-less `ex.com` → none.
  - `USERINFO_DECEPTION`: `https://paypal.com@evil.tld/` → DANGER, evidence `"paypal.com@"`.
  - `IP_LITERAL_HOST`: `http://192.168.1.1`, `http://[::1]/`, `http://0x7f.1/`, `http://2130706433/`, `http://017700000001/` → CAUTION; `http://1.example.com` → none.
  - `PRIVATE_ADDRESS`: 10/8, 172.16/12, 192.168/16, 127/8, 169.254/16, 100.64/10, `::1`, `fc00::/7`, `fe80::/10`, `*.local`, `localhost` → CAUTION.
  - `NON_STANDARD_PORT`: `https://ex.com:8443` → INFO; `:443` → none.
  - `PUNYCODE_HOST`: any `xn--` label → CAUTION with evidence showing both forms.
  - `MIXED_SCRIPT_LABEL`: `раypal.com` (Cyrillic + Latin in one label) → DANGER; `пример.рф` (single script) → none; `日本語.jp` → none.
  - `INVISIBLE_OR_BIDI_CHARS`: raw input containing U+200B, U+202E, U+2066, U+FEFF → DANGER.
  - `ENCODED_HOST_OR_PATH_TRICKS`: `%2F` or `%5C` in authority, backslash in authority, double-encoded `%252F` → CAUTION.
  - `EXCESSIVE_SUBDOMAINS`: `a.b.c.d.e.ex.com` → INFO; `VERY_LONG_URL` > 200 chars → INFO.
  - `KNOWN_SHORTENER`: `https://bit.ly/x` → INFO.
- [x] **Step 2:** Run `./gradlew :core:url:test --tests "*AnalyzerTest"`. Expected: FAIL.
- [x] **Step 3:** Implement. Numeric IPv4 forms: parse each dot-separated part as decimal/hex (`0x`)/octal (leading `0`) per the WHATWG URL host parser rules; IPv6 via `java.net.InetAddress` only for literal syntax (never DNS). Scripts via `Character.UnicodeScript`, ignoring `COMMON`/`INHERITED`; allow Han+Hiragana+Katakana, Han+Hangul, Han+Bopomofo combinations (UTS #39 "highly restrictive").
- [x] **Step 4:** Run the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add structural URL analysers"`

### Task 6: Brand lookalike analyser

**Files:**
- Create: `core/url/src/main/resources/lists/brands.json` (initial ≥ 150 brands, each with all official registrable domains; schema `[{"brand":"paypal","domains":["paypal.com","paypal.me"]}]`), `core/url/src/main/kotlin/.../core/url/lookalike/BrandIndex.kt`, `BrandAnalyzer.kt`, `EditDistance.kt`
- Test: `core/url/src/test/kotlin/.../core/url/lookalike/BrandAnalyzerTest.kt`, `EditDistanceTest.kt`

**Interfaces:**
- Produces: `fun damerauLevenshtein(a: String, b: String, max: Int): Int` (returns `max + 1` early when exceeded).
- Produces: `class BrandIndex(brands: List<Brand>)` with `data class Brand(val brand: String, val domains: Set<String>)`; precomputes for each official domain its label (registrable domain minus public suffix) and skeleton.
- Produces: `class BrandAnalyzer(index: BrandIndex) : Analyzer`. Rules:
  1. Registrable domain is an official domain of any brand → no lookalike findings.
  2. `skeleton(label) == skeleton(brandLabel)` and label ≠ brandLabel → `CONFUSABLE_LOOKALIKE` DANGER.
  3. `damerauLevenshtein(label, brandLabel) ≤ 1` (brand label length ≤ 8) or `≤ 2` (longer), after mapping `rn→m`, `vv→w`, `0→o`, `1→l` → `TYPOSQUAT` DANGER; label contains brand label plus a hyphenated word (`paypal-login`) → `TYPOSQUAT` CAUTION.
  4. A subdomain label equals a brand label and the registrable domain is not official → `BRAND_IN_SUBDOMAIN` DANGER.
  5. Brands whose label is shorter than 4 chars are excluded from rules 2–3 (too many false positives).

- [x] **Step 1: Write failing tests:**
  - `officialDomain_noFindings`: `amazon.de`, `www.amazon.co.uk`, `paypal.me` → empty.
  - `cyrillicPaypal_confusable`: `раураl.com` → `CONFUSABLE_LOOKALIKE`, `relatedBrand == "paypal"`.
  - `typo_paypa1_typosquat`: `paypa1.com` → `TYPOSQUAT` DANGER. [measured: it is CONFUSABLE_LOOKALIKE, because Unicode maps 1→l; the typo tests use `paypall`, `netflx`, `vvhatsapp` instead. Rule changes from the corpus are listed in url-safety-engine.md §3.1.]
  - `rnForM_typosquat`: `rnicrosoft.com` → `TYPOSQUAT` DANGER, `relatedBrand == "microsoft"`.
  - `hyphenated_paypalLogin_caution`: `paypal-login.com` → `TYPOSQUAT` CAUTION.
  - `brandInSubdomain`: `paypal.com.account-verify.xyz` → `BRAND_IN_SUBDOMAIN` DANGER.
  - `unrelated_noFindings`: `example.com`, `github.io`, `bankofexample.org` → empty.
  - `shortBrandExcluded`: for a brand `hp` (`hp.com`), `hq.com` → empty.
  - `uppercaseTrailingDot_sameAsLowercase` (Review Focus 2): `PAYPA1.COM.` gives the same findings as `paypa1.com`.
- [x] **Step 2:** Run `./gradlew :core:url:test --tests "*Brand*Test" --tests "*EditDistanceTest"`. Expected: FAIL.
- [x] **Step 3:** Implement per the rules above.
- [x] **Step 4:** Run the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add brand lookalike detection"`

### Task 7: Verdict scoring and the inspector facade

**Files:**
- Create: `core/url/src/main/kotlin/.../core/url/VerdictScorer.kt`, `UrlInspector.kt`, `UrlEngineFactory.kt`
- Test: `core/url/src/test/kotlin/.../core/url/VerdictScorerTest.kt`, `UrlInspectorTest.kt`

**Interfaces:**
- Produces: `object VerdictScorer { fun score(findings: List<Finding>, isHttps: Boolean): Verdict }` — DANGER if any DANGER, or ≥ 2 CAUTION findings from different families (families: transport = PLAIN_HTTP; host = IP_LITERAL_HOST/PRIVATE_ADDRESS/PUNYCODE_HOST/MIXED_SCRIPT_LABEL; lookalike = CONFUSABLE_LOOKALIKE/TYPOSQUAT/BRAND_IN_SUBDOMAIN; encoding = ENCODED_HOST_OR_PATH_TRICKS/INVISIBLE_OR_BIDI_CHARS); CAUTION if any CAUTION; LOOKS_OKAY if `isHttps` and only INFO findings; otherwise CAUTION.
- Produces: `class UrlInspector(cleaner: UrlCleaner, analyzers: List<Analyzer>) { fun inspectOffline(input: String): UrlInspection }` — extract first URL → parse → clean → analyse the **cleaned** URL (and the unwrapped URL if any) → score. Empty/no-URL input returns `UrlInspection(url = null, verdict = null, findings = empty)` — the UI shows "No link found".
- Produces: `object UrlEngineFactory { fun create(removeReferralMarketing: Boolean = true): UrlInspector }` — loads bundled resources once.

- [x] **Step 1: Write failing tests:**
  - `score_singleDanger_isDanger`; `score_twoCautionsDifferentFamilies_isDanger` (PLAIN_HTTP + PUNYCODE_HOST); `score_twoCautionsSameFamily_isCaution`; `score_httpsInfoOnly_isLooksOkay`; `score_httpNoFindingsOtherThanPlainHttp_isCaution`.
  - `inspect_trackedAmazonLink_cleanedAndLooksOkay`: input `"Look https://www.amazon.com/dp/B000?tag=me-20&utm_source=x"` → `cleanedUrl == "https://www.amazon.com/dp/B000"`, `verdict == LOOKS_OKAY`.
  - `inspect_javascriptScheme_isDanger`: `"javascript:alert(1)"` → `verdict == DANGER`, single `NON_HTTP_SCHEME` finding.
  - `inspect_googleRedirectToLookalike_flagsDestination`: google `/url?q=` wrapping `https://раураl.com/login` → `CONFUSABLE_LOOKALIKE` present, `unwrappedFrom` set.
  - `inspect_noUrl_returnsNullUrlAndVerdict`: `"hello"` → `url == null`, `verdict == null`.
  - `inspect_isIdempotent` (Kotest property, 1,000 generated URLs from a small generator of hosts/paths/params): `inspectOffline(inspectOffline(x).cleanedUrl!!).cleanedUrl == inspectOffline(x).cleanedUrl`.
- [x] **Step 2:** Run `./gradlew :core:url:test --tests "*VerdictScorerTest" --tests "*UrlInspectorTest"`. Expected: FAIL.
- [x] **Step 3:** Implement as specified.
- [x] **Step 4:** Run the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add verdict scoring and offline inspector"`

### Task 8: Corpus, performance and coverage gate

**Files:**
- Create: `core/testing/src/main/resources/fixtures/corpus/phishing_like.tsv` (≥ 60 synthetic deceptive URLs with expected verdict and kinds) and `benign.tsv` (≥ 60 real-world benign URLs incl. IDN sites, CDNs, banks' official domains)
- Test: `core/url/src/test/kotlin/.../core/url/CorpusTest.kt`, `PerformanceTest.kt`
- Modify: `docs/design/url-safety-engine.md` (thresholds actually used, any rule changes), `CLAUDE.md` (phase), `CHANGELOG.md`

- [x] **Step 1: Write tests:**
  - `corpus_phishingLike_allCautionOrDanger`: every row gets at least the expected kinds and a verdict ≥ CAUTION.
  - `corpus_benign_noDangerVerdicts`: no benign row is DANGER; at most 5 % are CAUTION (each documented in the TSV with its reason, e.g. plain-http site).
  - `performance_typicalUrl_under10ms`: after 50 warm-up calls, median of 200 `inspectOffline` calls on a 120-char tracked URL < 10 ms.
  - `performance_engineInit_under300ms`: `UrlEngineFactory.create()` first call < 300 ms.
- [x] **Step 2:** Run `./gradlew :core:url:test :core:url:koverVerify`. Expected: PASS and coverage ≥ 90 %. Tune rules only by changing data or thresholds documented in url-safety-engine.md, never by special-casing test URLs.
- [x] **Step 3:** Update the docs listed above.
- [x] **Step 4:** Commit: `git commit -m "Add URL engine corpus, performance and coverage checks"`

## Exit criteria

- `./gradlew :core:url:test :core:url:koverVerify` green; ≥ 300 assertions across analyser tests.
- Corpus results recorded in `CHANGELOG.md` (true-positive and false-positive counts).
- `:core:url` has no Android dependency (`./gradlew :core:url:dependencies` shows none).
- Hand-off to M1b: `UrlInspector`, `UrlInspection`, `CleanResult`, `ParsedHttpUrl` are the APIs the tracer and Check screen consume.
