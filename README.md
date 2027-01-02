# URL Toolbox

A friendly, privacy-respecting Android toolbox for links and codes, built for F-Droid.

- **Scan** QR codes and barcodes, and keep them organised in folders, with tags and labels.
- **Check** any link before you open it: see where it really goes, follow redirects, and get warned
  about lookalike domains, plain HTTP and odd characters.
- **Find out how old a site is**, from the official registers of domain names: many scam sites are only days old.
- **Know what a code is** before you use it: payments, packages, boarding passes, eSIMs, login keys, codes that forward your calls.
- **Clean** tracking junk out of links automatically.
- **Make** QR codes from links, text, Wi-Fi details, contacts and more.
- **Shorten** links with spoo.me, is.gd, v.gd or TinyURL, with T.LY and your own key, or by way of SmartLnks' website.
- **Ask VirusTotal** about a link, with your own free key and only when you tap.

Kotlin, Jetpack Compose, Material You, a little pixel art. Offline by default; no analytics.

> **Status:** early development. All of this is built and covered by tests, some of them on emulators, and has not been on a real phone yet. Version 1.0.0 is
> being prepared; F-Droid follows later. See [CHANGELOG.md](CHANGELOG.md), the [roadmap](docs/roadmap.md) and [docs/](docs/README.md).

## Build

You need JDK 21 and the Android SDK (`platforms;android-37.2`, `build-tools;36.0.0`).

```bash
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew test            # unit, UI and screenshot tests on the JVM
```

Release APKs are built unsigned (`./gradlew assembleRelease`) and signed outside Gradle; see
[CONTRIBUTING.md](CONTRIBUTING.md) and [docs/testing.md](docs/testing.md).

## License

URL Toolbox is licensed under the GNU General Public License, version 3 only (GPL-3.0-only). See [LICENSE](LICENSE). Bundled data keeps its own license (ClearURLs rules: LGPL-3.0;
Unicode data: Unicode License v3; fonts: OFL-1.1).
