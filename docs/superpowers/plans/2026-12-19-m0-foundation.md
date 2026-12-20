# M0 Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A buildable, F-Droid-ready Android skeleton with the URL Toolbox theme, four-destination navigation shell, quality tooling and CI, on which every later milestone builds.

**Architecture:** Single-activity Compose app (`:app`) plus `:core:designsystem`, with shared Gradle configuration in `build-logic/` convention plugins. No feature logic yet; screens are placeholders. Only the modules M0 needs are created (review finding R1).

**Tech Stack:** Kotlin 2.4.21, AGP 9.5.3 (built-in Kotlin), Gradle wrapper 9.9.4, KSP 2.3.16, Hilt 2.61, Compose BOM 2026.12.00, Material 3 1.5.0, Material 3 Adaptive 1.3.0, Navigation 3 1.2.2, Robolectric 4.18.1, Roborazzi 1.82.0, ktlint, detekt (version decided in Task 1), Kover.

**Measured before writing this revision (2026-12-19, throwaway project in the sandbox):** this toolchain builds a debug APK with Compose, Hilt and Room 3 (`@Fts4` included) and runs JUnit and Roborazzi tests on Robolectric API 37. Kotlin 2.5.0 fails in Hilt's processor (metadata 2.5 unsupported); compileSdk 37.0 fails Compose BOM 2026.12.00's check (needs ≥ 37.1); Gradle's default heap thrashes.

**Spec:** [docs/testing.md](../../testing.md), [docs/design/architecture.md](../../design/architecture.md), [docs/design/ui-ux.md](../../design/ui-ux.md), [docs/research/03-requirements.md](../../research/03-requirements.md), [ADR-0001](../../adr/0001-kotlin-compose-single-activity.md), [ADR-0005](../../adr/0005-dependency-injection-hilt.md), [ADR-0008](../../adr/0008-modularization.md), [CLAUDE.md](../../../CLAUDE.md).

## Global Constraints

- applicationId `io.github.upperpanda1.urltoolbox`; namespace prefix `io.github.upperpanda1.urltoolbox`.
- `minSdk = 26`, `compileSdk { version = release(37) { minorApiLevel = 2 } }`, `targetSdk = 37`; JVM toolchain 21 (OpenJDK).
- Android SDK: `platforms;android-37.2`, `build-tools;36.0.0` (installed by `.claude/hooks/session-start.sh` in cloud sessions).
- `gradle.properties`: `org.gradle.jvmargs=-Xmx4g -XX:+UseParallelGC -Dfile.encoding=UTF-8`, `android.useAndroidX=true`.
- Every step ends with the gate from [testing.md §1](../../testing.md#1-the-gate) (the parts that exist so far) and one commit.
- Versions exactly as in [libraries.md](../../design/libraries.md); all in `gradle/libs.versions.toml`, none inline.
- Repositories: `google()` and `mavenCentral()` only.
- Release build: R8 full mode, `isShrinkResources = true`, `dependenciesInfo { includeInApk = false; includeInBundle = false }`.
- `versionCode = 1`, `versionName = "0.0.1"`, static literals in `app/build.gradle.kts`.
- Manifest permissions in M0: `android.permission.INTERNET` only.
- No hard-coded UI strings; sentence case; pixel font only for text ≥ 22 sp.
- Commit messages: imperative subject, no AI attribution lines (CLAUDE.md, Git workflow).

## Review Focus

1. **Process death / config change on any tab:** the selected destination and back stack survive rotation and process death (Nav3 `rememberNavBackStack` is saveable). Test in Task 4.
2. **Large screen / landscape:** navigation switches to a rail at ≥ 600 dp width and nothing is clipped. Test in Task 4.
3. **Dynamic colour off or API < 31:** the fallback scheme is used, never a blank/default purple Material scheme. Test in Task 3.
4. **Font scale 2.0:** the bottom bar labels and placeholder screens don't clip or overlap. Test in Task 4.
5. **F-Droid scanner signals:** the release APK contains no dependency-info signing block and no permission beyond `INTERNET`. Test in Task 2.

---

### Task 1: Toolchain spike and Gradle skeleton

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*` (via `gradle wrapper --gradle-version 9.9.4`), `.gitignore`, `.editorconfig`
- Create: `build-logic/settings.gradle.kts`, `build-logic/convention/build.gradle.kts`
- Create: `build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt`, `AndroidLibraryConventionPlugin.kt`, `AndroidComposeConventionPlugin.kt`, `JvmLibraryConventionPlugin.kt`, `HiltConventionPlugin.kt`, `io/github/upperpanda1/urltoolbox/buildlogic/KotlinAndroid.kt`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/kotlin/io/github/upperpanda1/urltoolbox/UrlToolboxApp.kt`, `MainActivity.kt`
- Modify: `docs/design/libraries.md` (record spike results)

**Interfaces:**
- Produces plugin ids: `urltoolbox.android.application`, `urltoolbox.android.library`, `urltoolbox.android.compose`, `urltoolbox.jvm.library`, `urltoolbox.hilt`.
- Produces: `@HiltAndroidApp class UrlToolboxApp : Application`, `@AndroidEntryPoint class MainActivity : ComponentActivity` that calls `enableEdgeToEdge()` and `setContent { }`.

- [x] **Step 1:** Generate the wrapper (`gradle wrapper --gradle-version 9.9.4 --distribution-type bin`) and commit `gradle-wrapper.properties` with `distributionSha256Sum` set.
- [x] **Step 2:** Write the version catalog and convention plugins. AGP 9 has built-in Kotlin: do **not** apply `org.jetbrains.kotlin.android`; apply `org.jetbrains.kotlin.plugin.compose` in the Compose plugin and `com.google.devtools.ksp` + `com.google.dagger.hilt.android` in the Hilt plugin. Follow the official "Migrate to built-in Kotlin" guide.
- [x] **Step 3:** Build: `./gradlew :app:assembleDebug`. Expected: `BUILD SUCCESSFUL` (the same combination already passed in the throwaway spike; differences now come from the convention plugins).
- [x] **Step 4:** Detekt spike: add detekt 1.23.8, run `./gradlew detekt`. If it fails on Kotlin 2.4 metadata, try the latest detekt 2.0 alpha; if both fail, drop detekt and rely on ktlint + Android Lint. Record the outcome.
- [x] **Step 5:** Update `docs/design/libraries.md` "Toolchain" table with the confirmed setup (built-in Kotlin yes/no, detekt version or "dropped").
- [x] **Step 6:** Commit: `git commit -m "Set up Gradle build with convention plugins"`

### Task 2: F-Droid-ready release configuration

**Files:**
- Modify: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/xml/network_security_config.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/proguard-rules.pro`
- Create: `scripts/check_apk.py`, `scripts/test_check_apk.py`

**Interfaces:**
- Produces: `scripts/check_apk.py <apk> [--allow-permission NAME ...]` exits 0 when the APK has (a) no APK Signing Block entry with ID `0x504b4453` (dependency info) and (b) no permission outside the allow-list; otherwise exits 1 and prints the offending items. Later milestones call it with `--allow-permission android.permission.CAMERA`.

- [x] **Step 1: Write the failing test** `scripts/test_check_apk.py` (Python `unittest`, no third-party deps):
  - `test_signing_block_ids_detects_dependency_info`: a synthetic signing block containing pair ID `0x504b4453` → `signing_block_ids(blob)` includes `0x504b4453`.
  - `test_signing_block_ids_without_dependency_info`: block with only `0x7109871a` (v2 signature) → result is `[0x7109871a]`.
  - `test_disallowed_permissions`: `disallowed({"android.permission.INTERNET","android.permission.CAMERA"}, allow={"android.permission.INTERNET"})` → `{"android.permission.CAMERA"}`.
- [x] **Step 2:** Run `python3 -m unittest discover -s scripts -p 'test_*.py'`. Expected: FAIL (module missing).
- [x] **Step 3:** Implement `signing_block_ids(blob: bytes) -> list[int]` (parse the APK Signing Block: locate via the End of Central Directory → central directory offset → magic `APK Sig Block 42`; iterate length-prefixed ID/value pairs), `disallowed(perms: set[str], allow: set[str]) -> set[str]`, and a CLI that reads permissions via `aapt2 dump permissions <apk>`.
- [x] **Step 4:** Run the unit test. Expected: PASS.
- [x] **Step 5:** Configure release: R8 full mode (default in AGP 9), `isMinifyEnabled = true`, `isShrinkResources = true`, `dependenciesInfo { includeInApk = false; includeInBundle = false }`, ABI `splits { abi { isEnable = true; reset(); include("armeabi-v7a","arm64-v8a","x86","x86_64"); isUniversalApk = true } }`; no signing config or keystore in the repo, so release APKs stay unsigned (F-Droid signs its own builds).
- [x] **Step 6:** Manifest: `INTERNET` permission; `android:networkSecurityConfig="@xml/network_security_config"` with `<base-config cleartextTrafficPermitted="true">` (ADR-0007); `android:dataExtractionRules`/`android:fullBackupContent` excluding `sharedpref/`/`datastore/` key files (placeholder paths documented for M5/M7); no `usesCleartextTraffic` attribute.
- [x] **Step 7:** Verify: `./gradlew :app:assembleRelease && python3 scripts/check_apk.py app/build/outputs/apk/release/app-universal-release-unsigned.apk`. Expected: exit 0, output `OK: no dependency-info block; permissions: android.permission.INTERNET, io.github.upperpanda1.urltoolbox.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` [measured 2026-12-20]. The second one is a signature-level permission that androidx core adds for its own receivers; the checker allows permissions under the app's own package.
- [x] **Step 8:** Commit: `git commit -m "Configure F-Droid-ready release build"`

### Task 3: Design system v0

Exact values, components and checks: [ui-build-plan.md §2](../../design/ui-build-plan.md#2-design-system-v0-m0-task-3) (written before this task, per the owner's instruction of 2026-12-20).

**Files:**
- Create: `core/designsystem/build.gradle.kts` (plugins `urltoolbox.android.library`, `urltoolbox.android.compose`)
- Create in `core/designsystem/src/main/kotlin/io/github/upperpanda1/urltoolbox/core/designsystem/`: `theme/FallbackColors.kt` (generated), `theme/Theme.kt`, `theme/Type.kt`, `theme/VerdictColors.kt`, `theme/Spacing.kt`, `shape/SteppedCornerShape.kt`, `icon/PixelIcon.kt`, `icon/PixelIcons.kt`
- Create: `tools/design/generate_fallback_scheme.py` (design-time generator, not built)
- Create: `core/designsystem/src/main/res/font/pixelify_sans.ttf` (whole), `jetbrains_mono.ttf` (subset, `calt` dropped), `core/designsystem/src/main/assets/licenses/OFL-pixelify-sans.txt`, `OFL-jetbrains-mono.txt`
- Test: `core/designsystem/src/test/kotlin/.../shape/SteppedCornerShapeTest.kt`, `theme/ThemeTest.kt`, `theme/VerdictColorsTest.kt`, `theme/TypeTest.kt`, `icon/PixelIconTest.kt`, `DesignSystemScreenshotTest.kt`

**Interfaces:**
- Produces: `@Composable fun UrlToolboxTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit)`
- Produces: `class SteppedCornerShape(step: Dp = 4.dp, steps: Int = 2) : Shape`
- Produces: `data class VerdictColors(safe: Color, caution: Color, danger: Color, onVerdict: Color, outline: Color)` via `val LocalVerdictColors` and `MaterialTheme.verdictColors`
- Produces: `object Spacing { xs, s, m, l, xl, xxl }` (4, 8, 12, 16, 24, 32 dp)
- Produces: `val UrlTextStyle: TextStyle` (JetBrains Mono 15/22 sp, `calt 0, liga 0`) and `MaterialTheme.typography` with Pixelify Sans 500 on `displayLarge…headlineSmall` only.
- Produces: `fun pixelIcon(name: String, rows: List<String>): ImageVector` and `object PixelIcons { Scan, Check, Make, Library, Settings }`

- [x] **Step 1: Write failing tests** (Robolectric, `@Config(sdk = [26, 37])` where noted):
  - `steppedCorner_outlinePoints_formStaircaseAtEachCorner`: for a 100×60 px size and `step = 4 px`, `steps = 2`, the generic outline path's bounds equal the full rect and the path contains the points `(0,8) (4,8) (4,4) (8,4) (8,0)` at the top-left corner (mirror for the other three).
  - `steppedCorner_tooSmallSize_fallsBackToRectangle`: size 6×6 px → outline is `Outline.Rectangle`.
  - `theme_dynamicColorOnApi31Plus_usesDynamicScheme` (`sdk = 37`): `colorScheme.primary` equals `dynamicLightColorScheme(context).primary`.
  - `theme_dynamicColorOffOrApi26_usesBrandFallback` (`sdk = 26`): `colorScheme.primary == BrandLightPrimary` (not Material's default `#6750A4`) and `background == #FFF6FA`.
  - `verdictColors_onVerdict_meetsContrastOnEveryVerdict` (≥ 4.5:1) and `verdictColors_matchDesignTokens`.
  - `typography_pixelFont_onlyOnRolesAtLeast22sp` and `urlTextStyle_disablesLigatures`.
  - `pixelIcon_rows_mustBe16By16` (bad grids throw) and `pixelIcons_allBuild`.
  - Screenshot tests (Roborazzi, `@GraphicsMode(NATIVE)`), goldens in `core/designsystem/src/test/screenshots/`: `themeSwatches_light`, `themeSwatches_dark`, `themeSwatches_fallbackApi26`, `themeSwatches_fontScale2` (colour roles + verdict colours + `displayLarge` in Pixelify Sans + a URL in `UrlTextStyle`), `steppedCornerCard_light`, `pixelIcons_light`.
- [x] **Step 2:** Run `./gradlew :core:designsystem:testDebugUnitTest`. Expected: FAIL.
- [x] **Step 3:** Implement. Fallback schemes come from `tools/design/generate_fallback_scheme.py` (seed #FF8FB8 primary, #3B2A4F tertiary, spec 2021 Fidelity); never edit the constants by hand. Verdict colours per ui-build-plan.md §2.1.
- [x] **Step 4:** Record goldens (`./gradlew :core:designsystem:recordRoborazziDebug`), **open every PNG and check it** (stepped corners visible, pixel font only on display text, colours match ui-ux.md), then run `verifyRoborazziDebug` and the tests. Expected: PASS.
- [x] **Step 5:** Commit: `git commit -m "Add design system theme, stepped shape and fonts"`

### Task 4: Navigation shell with four destinations

**Files:**
- Modify: `app/build.gradle.kts`, `MainActivity.kt`
- Create in `app/src/main/kotlin/io/github/upperpanda1/urltoolbox/navigation/`: `TopLevelDestination.kt`, `NavKeys.kt`, `UrlToolboxNavHost.kt`
- Create: `app/src/main/kotlin/.../ui/PlaceholderScreen.kt`, `app/src/main/res/values/strings.xml`
- Test: `app/src/test/kotlin/.../navigation/UrlToolboxNavHostTest.kt`

**Interfaces:**
- Produces: `@Serializable data object ScanKey : NavKey`, `CheckKey`, `MakeKey`, `LibraryKey`, `SettingsKey`.
- Produces: `enum class TopLevelDestination(val key: NavKey, @StringRes val label: Int, val icon: ImageVector) { SCAN, CHECK, MAKE, LIBRARY }`
- Produces: `@Composable fun UrlToolboxNavHost(backStack: NavBackStack<NavKey>, modifier: Modifier = Modifier)` using `NavDisplay` with entry decorators for saveable state and `rememberViewModelStoreNavEntryDecorator()`; top-level switching via `NavigationSuiteScaffold` (bar < 600 dp, rail ≥ 600 dp).
- Labels (strings.xml): "Scan", "Check", "Make", "Library", "Settings".

- [x] **Step 1: Write failing Compose tests** (Robolectric):
  - `startDestination_isScan`: on launch, node with text "Scan" is selected and the Scan placeholder is displayed.
  - `tapCheck_showsCheckPlaceholder`: click "Check" → Check placeholder displayed, Scan placeholder not displayed.
  - `settings_backReturnsToPreviousTab`: open Settings from the top bar, tap Back, Library placeholder shown again.
  - `backFromOtherTab_returnsToScan`: system back from Make shows Scan. [measured 2026-12-20: under Robolectric, call `onBackPressedDispatcher.onBackPressed()` after `waitForIdle()`, because NavDisplay enables its back handler only once it has recomposed with two entries.]
  - `rotation_keepsSelectedTab` (`StateRestorationTester`): select "Make", emulate save/restore → "Make" still selected.
  - `wideWindow_showsNavigationRail` (`@Config(qualifiers = "w840dp-h600dp")`): the shell is tagged `shell_rail`, not `shell_bar`; `phoneWidth_showsNavigationBar` checks the reverse.
  - `fontScale2_labelsStayVisible` (`RuntimeEnvironment.setFontScale(2f)`): every label node inside its navigation item `assertIsDisplayed()` and has non-zero width.
  - Screenshot tests: `shell_phone_light`, `shell_phone_dark`, `shell_fontScale2`, `shell_tablet_rail` (`w840dp-h600dp`).
- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest`. Expected: FAIL.
- [x] **Step 3:** Implement. Placeholder screens show the destination name in `headlineMedium` and one line "Coming soon" from resources. Handle insets via `Scaffold`/`NavigationSuiteScaffold` content padding.
- [x] **Step 4:** Run tests. Expected: PASS.
- [x] **Step 5:** Record and **look at** the four shell screenshots (insets respected, labels not clipped, rail on the tablet). There is no emulator in the sandbox: add the device checks (edge-to-edge, predictive back animation on Android 16+, dark mode, dynamic colour from a real wallpaper) to the CHANGELOG phone-test list instead.
- [x] **Step 6:** Commit: `git commit -m "Add four-destination navigation shell"`

### Task 5: Quality gates and CI

**Files:**
- Create: `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `config/detekt/detekt.yml` (if detekt kept), `app/lint.xml`, `scripts/repro_check.sh`, `scripts/test_summary.py`, `scripts/test_test_summary.py`
- Modify: convention plugins (apply ktlint, detekt, Kover, lint `warningsAsErrors = true` with a baseline file)

**Interfaces:**
- Produces: `scripts/repro_check.sh` — clones the current commit into two temp dirs, runs `./gradlew --no-build-cache --no-configuration-cache :app:assembleRelease` in each, compares SHA-256 of the unsigned universal APKs; exits 1 and runs `diffoscope` (if installed) on mismatch.

- Produces: `scripts/test_summary.py [root]` — sums `tests`, `failures`, `errors`, `skipped` over every `build/test-results/**/TEST-*.xml` under `root`, prints `tests=N failures=F errors=E skipped=S`, exits 1 if `F+E > 0` or `N == 0`.

- [ ] **Step 0:** TDD `scripts/test_summary.py`: `test_sums_two_files` (two fixture XMLs with 3 and 2 tests → `tests=5`), `test_failure_exits_nonzero`, `test_no_results_exits_nonzero`. Run `python3 -m unittest discover -s scripts -p 'test_*.py'`: FAIL, implement, PASS.
- [ ] **Step 1:** Run `./gradlew ktlintCheck detekt lint` locally; fix or baseline existing findings (baseline only for generated code).
- [ ] **Step 2:** Write `ci.yml` (on push/PR to `main` + manual; `permissions: contents: read`; `defaults: run: shell: bash` for pipefail) with jobs: `checks` (the gate from testing.md §1, then `scripts/test_summary.py` and lint categories written to `$GITHUB_STEP_SUMMARY`), `build` (`assembleDebug assembleRelease`, `scripts/check_apk.py`, APK sizes to the summary, upload `apks-<sha>` artifact so the owner can install the debug APK from CI), `reproducible` (`scripts/repro_check.sh`). Use `actions/setup-java` (Temurin 21) and `gradle/actions/setup-gradle`; pin actions by commit SHA. Target: zero `##[warning]` lines in the logs.
- [ ] **Step 2b:** Write `release.yml` following the assist repo's shape (see [04-assist-repo-review.md](../../research/04-assist-repo-review.md)): tag `v<versionName>` → check tag = `versionName` and `fastlane/.../changelogs/<versionCode>.txt` exists and is ≤ 500 chars → gate → sign the **unsigned** universal APK outside Gradle with `apksigner` (build-tools version pinned in `env:`) → `apksigcopier compare` → separate `publish` job with `contents: write`, tags only. Dry run (throw-away key) on manual dispatch and on PRs touching `release.yml` or `app/build.gradle.kts`. Lint both workflows with `actionlint`. Confirm a dry run passes on the PR; record the apksigner version that works.
- [ ] **Step 3:** Run `scripts/repro_check.sh` locally. Expected: `REPRODUCIBLE: <sha256>`. If not, fix the source of non-determinism (common: VCS info, file ordering, timestamps) before continuing.
- [ ] **Step 4:** Push the branch and confirm all three CI jobs pass.
- [ ] **Step 5:** Commit: `git commit -m "Add CI with lint, tests, APK checks and reproducibility"`

### Task 6: Store metadata and docs

**Files:**
- Create: `fastlane/metadata/android/en-US/title.txt` ("URL Toolbox"), `short_description.txt` ("Scan, check, clean, shorten and make QR codes for links" — under 80 chars, no trailing dot), `full_description.txt`, `changelogs/1.txt`, `images/icon.png` (512×512 placeholder pixel icon), `CHANGELOG.md`, `CONTRIBUTING.md`
- Modify: `README.md` (build instructions), `CLAUDE.md` (current phase → "M0 done", verified commands)

- [ ] **Step 1:** Write metadata. Check: `wc -m fastlane/metadata/android/en-US/short_description.txt` < 80 and `changelogs/1.txt` ≤ 500 chars.
- [ ] **Step 2:** Verify every command listed in CLAUDE.md "Commands" runs successfully; update the list to match.
- [ ] **Step 3:** Run the docs link checker used in the research PR (all relative links resolve).
- [ ] **Step 4:** Commit: `git commit -m "Add store metadata, changelog and build docs"`

## Exit criteria (from the roadmap)

- `./gradlew ktlintCheck lint test assembleRelease` green locally and in CI; reproducibility job green.
- App launches on API 26 and API 37 emulators with the four destinations and settings.
- APK size baseline recorded in `CHANGELOG.md` (arm64 split and universal).
