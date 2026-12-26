# App review, 2026-12-26

**Status:** R1 to R21 fixed the same day, each with a test that failed first unless its row says otherwise ([CHANGELOG](../../CHANGELOG.md)). §3 lists what is left, §4 what the app doesn't do yet.

**Checked again the same day:** R3 and R6 weren't enough, and an older fault was found; see the [check of these fixes](2026-12-26-fixes-and-m5b-review.md).

**Asked:** as a critical senior engineer, review the app top to bottom: implementation, code quality, bugs, whether every feature works as intended, and whether the UI/UX so far is sound and complete (owner, 2026-12-26).

**Scope:** the code on `62eccb0` (M0 to M2b, M5a, M4a, M4b, M3a).

**Method:** the gate first (1,318 Gradle and 45 script tests, all green, nothing changed). Then every production Kotlin file, the manifest, resources, workflows and design docs read against each other; about 45 of the 311 screenshots opened;
the compiled app searched for calls Android 8 doesn't have; suspicions turned into tests before anything was fixed. At the end a fresh, read-only reviewer read the fixes. No phone and no local emulator.

## Verdict

- **Structure: good.** Small modules, rules apart from Android, one way of doing each thing. Nothing needs restructuring.
- **Correctness: good on the machine that tests it, not on every phone it is for.** One fault stopped the app on Android 8 to 12 for very ordinary links, and 1,318 green tests couldn't see it, because they run on a desktop Java. That is this review's main lesson.
- **UI/UX: sound and consistent.** Keys, cards, spacing and words are the same on every screen; text contrast is 4.5:1 or better in the brand colours [measured]; big fonts, small phones, landscape and tablets hold up. What was wrong was behaviour in rare states (R2, R9 to R12), not the look.
- **Complete for what is built.** T.LY, SmartLnks and VirusTotal from the brief are planned (M5b, M6), not missing by accident (§4).

## 1. What was wrong

| # | Sev | What happened | Evidence | Fix |
|---|---|---|---|---|
| R1 | **Critical** | **The app stopped on Android 8 to 12** when a link had an encoded tracking part (`utm_campaign=spring%20sale`) or was wrapped by Google, Facebook or Instagram (`google.com/url?q=https%3A…`): in Check, after a scan, in Make and when shared to it | `ByteArrayOutputStream.toString(Charset)` in `PercentDecoding.kt` is since API 33 in the SDK's `api-versions.xml`, and the call is in the release APK [measured]. It is an `Error`, so the engine's safety net doesn't catch it. Not reproduced on a phone | Another call. New: `scripts/check_min_api.py` in CI, and `LinkEngineDeviceTest` on the Android 8 and 17 emulators |
| R2 | High | After a second "no" to the camera, **Allow camera** did nothing when tapped, for as long as the screen stayed open | `ScanRoute.kt`: what Android says about asking again was read only while drawing, and nothing made it draw again | It is kept as state; the screen now offers the settings |
| R3 | High | Honest links were called **Danger**: `start-ups-community.example.com` "uses the name of ups.com", also with x.com, t.co, me.com, visa.com, apple.com | `BrandAnalyzer.spelledOut` looked for `.ups.com` without checking that the name ends there | Whole names only |
| R4 | High | A damaged settings file stopped the app at every start | `MainActivity` reads the colours first; DataStore throws `CorruptionException` | The file is replaced. Scans aren't kept until you say so again, because that choice is lost, too |
| R5 | Medium | A sign-in link with a link inside a link (`continue=https%253A…`) was "Careful: uses encoding tricks", and "Danger" together with plain HTTP | `CharacterAnalyzer` looked at the whole link | Only the part before `?` and `#` |
| R6 | Medium | A page could show the trace one destination and send a browser to another | `RefreshParser`: of two `content` values the last one counted, a browser takes the first; a `>` or `'` in the wrong place, an empty first tag, or `<!--` in a script hid the redirect | The tag is read by the HTML standard's rules (`HtmlTags`), without a regular expression |
| R7 | Medium | A place code with an address (`geo:0,0?q=Main+Street+5`, Android's own form) opened the sea at 0, 0; one with the place in the question lost it | `GeoParser`, `PayloadIntents.mapUri`; [Android's list of forms](https://developer.android.com/guide/components/intents-common) [verified] | The address is searched for; the place in the question counts |
| R8 | Medium | A cut connection was reported as "Its security certificate isn't valid", which made the verdict "Careful" | `OkHttpHopFetcher.classify` took every `SSLException` for that | Only certificate errors |
| R9 | Medium | **Clear history** on a full phone stopped the app | `SettingsViewModel`: the only write without a guard | It says so |
| R10 | Medium | **Scan a picture** stopped the app on a phone without a picture or files app, or when the picture's app failed in its own way | `ScanRoute` picker, `PictureReader` caught only two kinds of errors | It says so |
| R11 | Low | A link shared to the app while Check or Short link was left with its field open: the field stayed open, with the keyboard, over the answer | `LinkInput` remembers "is being edited"; Make had solved it already | The same way in all three |
| R12 | Low | **Show less** did nothing on a link whose site would be cut off | `UrlText` opened it again at once | Not offered there |
| R13 | Low | An emoji beside `%20` in an email, message, place or contact code became `??` | `Percent.decode` and quoted-printable took half an emoji at a time | Read in one piece |
| R14 | Low | An event's alarm could give it its title or notes ("This is an event reminder") | `EventParser` read the lines inside `VALARM`, too | Left out |
| R15 | Low | A link to an ad host could lose a part without it being listed | `UrlCleaner`, blocked providers. Only possible with rules that overlap; none of today's do | The link is left whole, as documented |

**Found by the fresh reviewer, most of it in the fixes above:**

| # | What | Settled |
|---|---|---|
| R16 | The first fix of R6 still missed `content=it's` and an empty first tag; comment marks in a script are older | Read by the standard's rules |
| R17 | The first fix of R4 switched saving scans back on for someone who had turned it off, and settings that came back weren't noticed | Fixed, see R4 |
| R18 | The first fix of R3 called `start-ups.com.…` dangerous and lost `t-mobile.com.…` | Fixed, both tested |
| R19 | A name such as "12,5" for a place would have become a place | Fixed, written and read |
| R20 | The new API check skipped names Android never had (`java.net.http`) | Fixed |
| R21 | The emulator job's count was too low to notice that a whole module's tests didn't run | Raised to the real 15 and 16 |

## 2. Docs that disagreed with the code

`architecture.md` said debug builds have StrictMode and LeakCanary (they have neither), that the browser can be chosen in Settings, and named error types that don't exist; `data-model.md` said counting repeated scans is configurable. Corrected.
The store text for the first version still said the tools come later.

## 3. Known and left

| What | Why left |
|---|---|
| After a trace, tracking parts cut from the destination are crossed out on the card but not in the Cleaned list, so they can't be put back | Rare, and Copy gives the clean link. Worth doing with M6, which changes that part of the screen |
| No connection reads as "We couldn't find that site. Check your connection…" | Android reports both the same way; the text covers both |
| An event with a length instead of an end shows no end; one with an unknown time zone uses the phone's | The calendar's form shows it before anything is saved |
| Undo after moving items to a new folder leaves the empty folder | Harmless, one tap to delete |
| Opening the app again from Recents after leaving it with Back can show the last shared link again | Android sends it again; nothing is contacted |
| A few reserved address ranges (240.0.0.0/4 and the like) aren't called private | A bare number is "Careful" anyway, and nothing answers there |
| One screenshot test (`shorten_homeNetwork_light`) fails in CI now and then, never here; found while pushing the fixes | Cause unknown. CI now prints where the picture differs; decide on that, not on a looser comparison |
| The app has never run on a real phone | [Phone list](../next-steps.md#the-short-phone-list) |

## 4. The brief, feature by feature

| Feature | State |
|---|---|
| 1. Shorten | spoo.me, is.gd, v.gd, TinyURL work without a key. **T.LY and SmartLnks: M5b** |
| 2. QR codes from a link or text | Done, with forms and three looks |
| 3. Scan, save, folders, labels, tags | Done, with search |
| 4. Clean links | Done, also after a scan. **VirusTotal: M6** |
| 5. Where a link goes | Done: trace, lookalikes, plain HTTP, unusual characters |
| Look | Pixel art, modern and minimal, Material You: consistent on all screens |
| Agreed defaults not built yet | Tracing by itself after a scan as an opt-in (Q9) has no milestone; the default, only on a tap, is what the app does |
