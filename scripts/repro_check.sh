#!/usr/bin/env bash
# Build the current commit twice from clean checkouts and compare the unsigned universal release APKs,
# as F-Droid does when it checks a reproducible build. Prints REPRODUCIBLE: <sha256> or exits 1.
# Usage: scripts/repro_check.sh   (run from the repository root; uncommitted changes are ignored)
set -euo pipefail

repo="$(git rev-parse --show-toplevel)"
commit="$(git -C "$repo" rev-parse HEAD)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
apk_path="app/build/outputs/apk/release/app-universal-release-unsigned.apk"

for build in a b; do
    git clone --quiet --no-hardlinks "$repo" "$work/$build"
    git -C "$work/$build" checkout --quiet "$commit"
    (cd "$work/$build" && ./gradlew --no-daemon --quiet --no-build-cache --no-configuration-cache \
        :app:assembleRelease)
done

sum_a="$(sha256sum "$work/a/$apk_path" | cut -d' ' -f1)"
sum_b="$(sha256sum "$work/b/$apk_path" | cut -d' ' -f1)"
if [[ "$sum_a" == "$sum_b" ]]; then
    echo "REPRODUCIBLE: $sum_a"
    exit 0
fi
echo "NOT REPRODUCIBLE: $sum_a vs $sum_b"
if command -v diffoscope > /dev/null; then
    diffoscope "$work/a/$apk_path" "$work/b/$apk_path" || true
fi
exit 1
