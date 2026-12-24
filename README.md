# URL Toolbox

A friendly, privacy-respecting Android toolbox for links and codes, built for F-Droid.

- **Scan** QR codes and barcodes, and keep them organised in folders, with tags and labels.
- **Check** any link before you open it: see where it really goes, follow redirects, and get warned
  about lookalike domains, plain HTTP and odd characters.
- **Clean** tracking junk out of links automatically.
- **Make** QR codes from links, text, Wi-Fi details, contacts and more.
- **Shorten** links with spoo.me, is.gd, v.gd or TinyURL; T.LY and your own keys come later.

Kotlin, Jetpack Compose, Material You, a little pixel art. Offline by default; no analytics.

> **Status:** early development. The app frame, theme and F-Droid release setup are built (milestone M0),
> the offline link-checking engine (M1a), the Check screen with its redirect tracer (M1b), the scan engine and storage (M2a),
> the app's own look (M1c), the scanner with a list of saved scans and the first settings (M2b), the link shortener (M5a) and the QR maker with its
> forms (M4a, M4b); folders, tags and labels come next. See [CHANGELOG.md](CHANGELOG.md), the [roadmap](docs/roadmap.md) and [docs/](docs/README.md).

## Build

You need JDK 21 and the Android SDK (`platforms;android-37.2`, `build-tools;36.0.0`).

```bash
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew test            # unit, UI and screenshot tests on the JVM
```

Release APKs are built unsigned (`./gradlew assembleRelease`) and signed outside Gradle; see
[CONTRIBUTING.md](CONTRIBUTING.md) and [docs/testing.md](docs/testing.md).

## License

GPL-3.0. See [LICENSE](LICENSE). Bundled data keeps its own license (ClearURLs rules: LGPL-3.0;
Unicode data: Unicode License v3; fonts: OFL-1.1).
