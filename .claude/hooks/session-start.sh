#!/bin/bash
# SessionStart hook for Claude Code cloud sessions (does nothing on a developer's own computer).
#
# Cloud sessions start in a fresh container without the Android SDK. This script prepares the build
# environment before work starts and is safe to run again (it skips what is already there). It never
# changes app code. Details and reasons: docs/testing.md §2.
#
#   0. Says so when the checkout is older than its branch on origin (scripts/checkout_age.sh).
#   1. Android SDK command-line tools + the packages the build uses.
#   2. ANDROID_HOME for the session and sdk.dir in local.properties (git-ignored).
#   3. A Gradle init script (outside the repo) that downloads Maven Central artifacts from Google's
#      official mirror: Maven Central redirects some files to a host this sandbox cannot reach.
#   4. A warm-up build once the Gradle wrapper exists (failure is reported, never fatal).
set -euo pipefail

if [ "${CLAUDE_CODE_REMOTE:-}" != "true" ]; then
  exit 0
fi

PROJECT_DIR="${CLAUDE_PROJECT_DIR:-$(cd "$(dirname "$0")/../.." && pwd)}"
SDK_DIR="${ANDROID_HOME:-$HOME/android-sdk}"
SDKMANAGER="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"
# Pinned command-line tools build (checked 2026-12-19). Update together with docs/testing.md.
TOOLS_ZIP_URL="https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip"
# compileSdk 37.2: Compose BOM 2026.12.00 requires API 37.1+ (measured 2026-12-19).
SDK_PACKAGES=("platforms;android-37.2" "build-tools;36.0.0" "platform-tools")

log() { echo "[session-start] $*" >&2; }

# 0. First, because everything below takes minutes.
bash "$PROJECT_DIR/scripts/checkout_age.sh" "$PROJECT_DIR" || true

# 1a. Command-line tools.
if [ ! -x "$SDKMANAGER" ]; then
  log "Installing Android SDK command-line tools into $SDK_DIR"
  mkdir -p "$SDK_DIR/cmdline-tools"
  tmp="$(mktemp -d)"
  curl -fsSL -o "$tmp/tools.zip" "$TOOLS_ZIP_URL"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  rm -rf "$SDK_DIR/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  rm -rf "$tmp"
fi

# 1b. Licences and packages (sdkmanager skips installed ones).
if [ ! -d "$SDK_DIR/platforms/android-37.2" ] || [ ! -d "$SDK_DIR/build-tools/36.0.0" ] || [ ! -d "$SDK_DIR/platform-tools" ]; then
  log "Installing SDK packages: ${SDK_PACKAGES[*]}"
  { yes 2>/dev/null || true; } | "$SDKMANAGER" --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
  "$SDKMANAGER" --sdk_root="$SDK_DIR" "${SDK_PACKAGES[@]}" >/dev/null
fi

# 2. Where the SDK is.
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
  {
    echo "export ANDROID_HOME=\"$SDK_DIR\""
    echo "export ANDROID_SDK_ROOT=\"$SDK_DIR\""
    echo "export PATH=\"\$PATH:$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$SDK_DIR/build-tools/36.0.0\""
  } >> "$CLAUDE_ENV_FILE"
fi
if ! grep -qs '^sdk.dir=' "$PROJECT_DIR/local.properties"; then
  echo "sdk.dir=$SDK_DIR" >> "$PROJECT_DIR/local.properties"
fi

# 3. Maven Central mirror for Gradle (this container only, never committed).
mkdir -p "$HOME/.gradle/init.d"
cat > "$HOME/.gradle/init.d/maven-central-mirror.gradle" <<'GRADLE'
// Written by .claude/hooks/session-start.sh (cloud sessions only). Maven Central redirects some
// downloads to gcp.mirrors.maven.org, which this sandbox cannot reach, so Maven Central artifacts are
// downloaded from Google's official mirror instead.
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
def redirect = { repos ->
    repos.withType(MavenArtifactRepository).configureEach { r ->
        def u = r.url.toString()
        if (u.contains('repo.maven.apache.org') || u.contains('repo1.maven.org')) { r.url = mirror }
    }
}
beforeSettings { settings ->
    redirect(settings.pluginManagement.repositories)
    redirect(settings.dependencyResolutionManagement.repositories)
}
// Plugin Portal answers many plugin dependencies with a redirect to Maven Central, which the rewrite
// above can't see, so the mirror is asked first for plugins too.
settingsEvaluated { settings ->
    def repos = settings.pluginManagement.repositories
    def first = repos.maven { url = mirror; name = 'MavenCentralMirrorFirst' }
    repos.remove(first)
    repos.addFirst(first)
}
GRADLE

# 4. Warm-up (only once the project has a Gradle wrapper; M0 adds it).
if [ -x "$PROJECT_DIR/gradlew" ]; then
  cd "$PROJECT_DIR"
  export ANDROID_HOME="$SDK_DIR"
  if ./gradlew --no-daemon --max-workers=2 -q help >/dev/null 2>&1; then
    log "Ready: Android SDK at $SDK_DIR, Gradle resolved."
  else
    log "WARNING: Gradle warm-up failed (network or build problem). Run ./gradlew help to see why."
  fi
else
  log "Ready: Android SDK at $SDK_DIR (no Gradle wrapper yet)."
fi
