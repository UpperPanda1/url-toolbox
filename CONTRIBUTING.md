# Contributing

Thanks for helping. URL Toolbox is free software (GPL-3.0) aimed at F-Droid, so a few rules are firm.

## Before you start

- Read [CLAUDE.md](CLAUDE.md) for the project rules, then [docs/handoff.md](docs/handoff.md) for the
  reading order, workflow and lessons learned; [docs/README.md](docs/README.md) indexes the rest.
- **FOSS only:** no Google Play Services, Firebase, ML Kit, analytics, ads or proprietary SDKs. A new
  dependency needs a GPL-3.0-compatible licence and a line in
  [docs/design/libraries.md](docs/design/libraries.md).
- **No surprise network calls:** anything that contacts a server must be started by the user or be an
  explicit opt-in, and the UI names the host.
- **Screens are planned before they are built:** add the screen's section to
  [docs/design/ui-build-plan.md](docs/design/ui-build-plan.md) first (job, layout, states, copy, design
  language, accessibility, motion, checks).

## Build

Requirements: JDK 21 and the Android SDK with `platforms;android-37.2` and `build-tools;36.0.0`.
Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties` file (`sdk.dir=/path/to/sdk`).

```bash
./gradlew assembleDebug                 # debug APK in app/build/outputs/apk/debug/
./gradlew test                          # JVM unit, Robolectric and screenshot tests
./gradlew ktlintCheck detekt lint       # style and static analysis
./gradlew ktlintFormat                  # fix formatting
./gradlew recordRoborazziDebug          # re-record screenshot goldens (then look at every changed PNG)
```

The full gate that CI runs is in [docs/testing.md §1](docs/testing.md#1-the-gate).

## Changes

- Tests first for logic; name tests `whatIsTested_condition_expectedResult`; prefer fakes over mocks.
- Small commits, one step each, imperative subject; docs-only changes in their own commits.
- Add a [CHANGELOG.md](CHANGELOG.md) entry: what changed, how it was verified, what wasn't, and what to
  test on a phone.
- Strings go in resources, in sentence case and plain language.
