# M5b: your own keys, T.LY and SmartLnks

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** the two services of the brief that are missing, T.LY and SmartLnks, and TinyURL without its countdown page, with keys that stay on the phone.

**Architecture:** the shortener keeps its shape: one small class per service behind `LinkShortener`, `ShortenLink` above it. New is a store for keys, split as everything here: rules in pure Kotlin (`:core:datastore`), the few lines that need
Android in `:core:data`. **No new module, library, permission or database change.** New hosts, only after a tap: `api.t.ly`, `api.tinyurl.com`.

**UI plan (the spec for every word and state):** [ui-build-plan.md §10](../../design/ui-build-plan.md) · [mock](../../design/mockups/services.png) · [review that led here](../../reviews/2026-12-26-fixes-and-m5b-review.md).

**Status:** built 2026-12-26, after the owner agreed to the mock. *Before building* corrects the tasks where they differ, and *As built* says what came out differently. The live services wait for the owner.

## Global constraints

- A key is never in a log, a crash text, the saved state, a backup, an export, a test file or the repository. Tests use made-up ones.
- A key goes only to its own service's host, in the `Authorization` header, over HTTPS, and no redirect is followed.
- Nothing is sent to try a key out. One tap, one request, as before.
- What the row in Make says is what happens: a request that should carry a key never goes without it.
- Keys 40 dp, no new kind of control. Strings in resources. Test first, seen failing; one commit per task; push a few at a time.

## Requirements, checked

| Requirement | What the sources say | Settled as |
|---|---|---|
| T.LY (brief) | Only with a paid or trial key; its site refuses automated reading (F4, F5) | Bring your own key |
| SmartLnks (brief) | No interface for apps, a human check, terms against framing (F6) | Hand-off: copy, their website, paste back (P1) |
| TinyURL without the countdown | Its official interface needs a free key (F3) | Same row, official interface once there is a key |
| spoo.me with a key | Optional; own account, higher limits (F1) | Same row |
| "Encrypted, never in a backup, a log, an export or a screenshot" (handoff) | F7 to F12 | Tasks 1, 2, 5 |
| Expiry, password, click limit | Not in the brief | Not in M5b (Q18) |

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | spoo.me: `Authorization: Bearer spoo_…`; creating needs the permission `shorten:create`. A bad key is 401, a missing permission 403 ("API key missing required scope"). With a key 60 a minute, 5,000 a day. Keys are shown once, made in Dashboard, Settings, API Keys | [verified: spoo.me/docs, api-keys and rate-limits, 2026-12-26] |
| F2 | spoo.me's request and answer are the ones M5a uses; `owner_id` is set with a key | [verified: spoo.me/docs, create page, 2026-12-26] |
| F3 | TinyURL: `POST https://api.tinyurl.com/create`, Bearer, JSON `url`, optional `alias` (5 to 30). 200 with `data.tiny_url`. 401, 405, 422 with `errors: [text]`. Spec still 2.4.2. Keys are free, under `/app/settings/api` | [verified: tinyurl.com/openapi/v2.json, 2026-12-26; free: TinyURL's blog, 2026-12-23] |
| F4 | T.LY: `POST https://api.t.ly/api/v1/link/shorten`, Bearer, JSON `long_url`, optional `domain`. Answer has `short_url`. 401 without a valid key, 429 with `Retry-After` | [docs read 2026-12-19]; on 2026-12-26 t.ly answered 403 to every page. The value of `domain` (`https://t.ly/`) is [inference] |
| F5 | T.LY: 5 days to try, then from $55 a year; no free key | [pricing page read 2026-12-19] → the app says "charges", never a price |
| F6 | SmartLnks: no interface for apps; terms (section "iFrames") forbid frames that alter how their pages look, without written permission; trackers on the page | [verified: smartlnks.com, terms, privacy, 2026-12-26] |
| F7 | Android Keystore: AES-256 in GCM; it makes the random start value itself and refuses one from the app; not on the main thread | [verified: developer.android.com, KeyGenParameterSpec.Builder, Keystore, Cryptography] |
| F8 | "Only while unlocked" has bugs in Android 12 to 14, advised from 15 on; the separate security chip is slower; keys tied to the screen lock are lost when it is turned off | [verified: same pages] → none of them |
| F9 | Jetpack's security library, the usual shortcut, is deprecated without a successor | [verified: Cryptography page] → own wrapper, as libraries.md says |
| F10 | The key file is already left out of cloud backup and of moving to a new phone, and a script checks it | [code: `data_extraction_rules.xml`, `test_backup_rules.py`] |
| F11 | The JVM tests have no Android Keystore ("AndroidKeyStore not found"); a dialog with `SecureFlagPolicy.SecureOn` does get Android's "no screenshots" flag there | [measured 2026-12-26] |
| F12 | OkHttp throws `IllegalArgumentException` for a key with a line break or a letter like é, and hides the header's value in its texts | [measured 2026-12-26] → checked before saving |
| F13 | With the service's name as extra data, a stored key can't be opened as another service's | [measured 2026-12-26] |
| F14 | `provider` is stored by name; an unknown one reads as none, so an older version survives new names | [code: `LibraryRepository.toSavedItem`] |

## Design decisions

- **A key belongs to a service, not to a request the person sees.** The row in Make stays one row per service; its line says what the key changes.
- **No "test this key" button.** T.LY names no address for it, it would be a request nobody asked for, and the first short link answers it anyway.
- **An unreadable key is said, not silently deleted.** It happens when Android loses its own key, after a repair for example.
- **With a key, no link is reused** at TinyURL and spoo.me, because the earlier one may be from before the key (P4). At T.LY, where every link has one, it is.
- **SmartLnks isn't a `LinkShortener`.** Nothing is asked of a server. It is a step in the view model and ends in the same `ShortenLink.save`.

## Review focus

1. Add a TinyURL key after shortening a link without one, then shorten it again: a new link without the countdown (Task 4).
2. Make the stored key unreadable: no request leaves the phone (Tasks 1, 4).
3. Rotate while the key dialog is open, leave the app, look at Recents (Tasks 5, 6).
4. Leave for smartlnks.com, let Android end the app, come back (Task 8).
5. Paste a key with a line break, `Bearer ` in front, another alphabet, 5,000 letters (Tasks 1, 6).

## Before building: the plan checked against the code, 2026-12-26

1. **The whole app's test keeps its promise that nothing is replaced** (Tasks 2, 9): a stand-in for Android's key store, a security provider named like the real one in `:core:testing`, instead of a stand-in for `KeystoreBox`. So `KeystoreBox` runs in JVM tests, too.
2. **Back** (Task 6): from Make only Keys opens, and Back returns there. From Settings, Keys is above Settings. The shell saves which screens are open by name instead of their number.
3. **An unreadable key is a problem above the button** (Tasks 4, 7), like a refused one, with "Change key" below. In the button's place it would stay after the key was replaced, because the set of saved keys is the same. Either note goes as soon as a key changes.
4. **No first-time note for SmartLnks** (Task 8): the app sends nothing there.
5. **T.LY without a key** asks nobody, also when something else in the app is wrong: the network layer refuses, too (Task 3).

## Files

| Module | New | Changed |
|---|---|---|
| `:core:model` | `ApiKey.kt` | `Shortening.kt` |
| `:core:datastore` | `ApiKeyStore.kt` (`SecretBox`, `ApiKeyStore`) | `build.gradle.kts` (its comment about becoming an Android module) |
| `:core:data` | `KeystoreBox.kt`; `androidTest/KeystoreBoxTest.kt` | `ShortenLink.kt` |
| `:core:network` | `shorten/TinyUrlAccountApi.kt`, `shorten/TlyApi.kt` | `ServiceApi.kt`, `SpooMeApi.kt`, `OkHttpLinkShortener.kt` |
| `:core:ui` | `AppDialog.kt`, `SecretField.kt` | |
| `:feature:library`, `:feature:generator` | | Use the two moved parts |
| `:feature:settings` | `KeysScreen.kt`, `KeysViewModel.kt`, `KeyDialog.kt` | `SettingsScreen.kt` |
| `:feature:shortener` | `HandOff.kt` | `ShortenViewModel`, `ShortenUiState`, `ShortenScreen`, `ChoiceCards`, `SendPart` |
| `:app` | `di/KeyModule.kt` | `NavKeys`, `ShellNavigation`, `ShellScreens`, `AppFlowTest` |
| `scripts/` | `live_shorten.py` and its test | |

## Tasks

### Task 1: keys, without Android (`:core:model`, `:core:datastore`)

```kotlin
/** A key for one service. Prints as "ApiKey", so it can't end up in a log. */
class ApiKey private constructor(val secret: String) {
    override fun toString() = "ApiKey"
    companion object { fun of(typed: String): ApiKey? }      // trimmed, a leading "Bearer " off; 8 to 512 visible ASCII letters, else null
}
enum class KeyOwner { T_LY, TINYURL, SPOO_ME }               // stored by name; M6 adds VIRUSTOTAL

interface SecretBox {                                        // owner's name goes in as extra data (F13)
    suspend fun seal(plain: ByteArray, owner: String): ByteArray
    suspend fun open(sealed: ByteArray, owner: String): ByteArray?   // null: can't be read any more
}
sealed interface StoredKey { data class Readable(val key: ApiKey) : StoredKey; data object Unreadable : StoredKey; data object None : StoredKey }
class ApiKeyStore(store: DataStore<Preferences>, box: SecretBox) {
    val saved: Flow<Set<KeyOwner>>                           // without opening any
    suspend fun read(owner: KeyOwner): StoredKey
    suspend fun save(owner: KeyOwner, key: ApiKey): Boolean  // false: the phone couldn't
    suspend fun remove(owner: KeyOwner): Boolean
}
```

The file is `datastore/api_keys.preferences_pb` (F10), Base64 in a string entry. A damaged file is replaced by an empty one.

- [x] Tests with a box over the JVM's AES/GCM: save and read; another owner's entry doesn't open; a changed byte, half an entry, another master key read as `Unreadable`; the file doesn't contain the key; a damaged file; a file that can't be written returns false.
- [x] `ApiKey.of`: the cases of review focus 5; property test: never throws, and what it accepts OkHttp accepts as a header.
- **Mutations:** owner not passed on; `Unreadable` as `None`; `toString` with the key.

### Task 2: Android's key store (`:core:data`, `:app`)

`KeystoreBox`: alias `api_keys`, AES-256, GCM, no padding, start value from `cipher.iv` in front of the sealed bytes, on the injected IO dispatcher. `open` returns null for `GeneralSecurityException` and `ProviderException`; `seal` throws `IOException` for them, which
`save` turns into false. A missing alias is made anew in `seal`, never in `open`.

- [x] `androidTest` on Android 8 and 17: seal and open; two seals of one text differ; opened after the alias was deleted is null; `save` works again after that. Raise the counts in `emulator.yml`, and run it once with a test missing to see it fail.
- [x] `KeyModule` binds the store in `:app`; `AppFlowTest` replaces the box, because its phone has no key store (F11). `test_backup_rules.py` also reads the file's name from the code.

### Task 3: three services with a key (`:core:model`, `:core:network`)

```kotlin
enum class ShortenerId(val host: String, …, val keyOwner: KeyOwner?, val needsKey: Boolean, private val endingWithKey: EndingRule?) {
    …, TINYURL("tinyurl.com", …, endingWithKey = EndingRule(5..30, hyphen = false)), T_LY("t.ly", ending = null, needsKey = true)
    fun ending(withKey: Boolean): EndingRule?
}
data object KeyRefused : ShortenOutcome                      // new
suspend fun LinkShortener.shorten(service: ShortenerId, link: String, ending: String?, key: ApiKey?): ShortenOutcome
```

| Answer | Reads as |
|---|---|
| 401 with a key, at all three; T.LY 402 or 403; TinyURL `code` 1, 3, 4; spoo.me 403 without a `field` | `KeyRefused` |
| TinyURL 422 with an ending sent | The service doesn't say which field: `EndingUnavailable` when a text of `errors` mentions the alias, else `LinkRefused` with its text |
| 200 or 201 with a link on another host | `ServiceDown`, as in M5a |

- [x] Recorded answers from the documentation for each row, and 429, 5xx, nonsense, a hotel's page. Requests compared whole: address, header, body. No key in any request without one, nor at is.gd and v.gd.
- [x] A redirect answered by `api.t.ly` isn't followed, so the key goes nowhere else.
- [x] `scripts/live_shorten.py`, for the owner's computer: reads `TLY_KEY`, `TINYURL_KEY`, `SPOO_KEY` from the environment, makes one link each to example.org, prints status and field names, never a key. Its test runs against a local server.

### Task 4: the right link, or none (`:core:data`)

`ShortenRequest` gains `withKey: Boolean`, what the screen showed. `ShortenLink` reads the key itself, right before sending, and gives `ShortenResult.KeyUnreadable` when `withKey` is true and there is none to read.

- [x] Tests: focus 1 and 2 with a counting shortener; `withKey = false` never opens the store; T.LY's earlier link is given back, TinyURL's and spoo.me's with a key aren't.
- **Mutations:** reuse with a key; a null key sent on.

### Task 5: two shared parts (`:core:ui`)

`AppDialog` is `OrganiseDialog` with a parameter `secret: Boolean = false`; `SecretField` is the password field of `CodeFormInput`. Moved, not copied.

- [x] Screenshots of the Library's dialogs and the Wi-Fi form stay the same to the pixel. A test reads the window's flag (F11). The name "Hide password" becomes the field's own ("Hide key").

### Task 6: Settings, Keys (`:feature:settings`, `:app`)

States and words: §10.4. The typed key lives in the view model, so it survives turning the phone and never enters the saved state. `KeysKey` above Settings, so Back leads there; from Make it opens as Settings, Keys and Back returns to Make.

- [x] Compose tests: add, replace, remove with its question; Save missing until it can be a key; a full phone keeps the dialog; Get a key opens the right page through the app's browser hand-off; TalkBack names per card.
- [x] A test that writes the saved state to a parcel and finds no key in it.
- [x] Screenshots of §10.7, opened.

### Task 7: Make with keys (`:feature:shortener`)

`Choice` gains the set of saved keys. New holds: `NeedsKey`, `KeyUnreadable`; both have the button "Add key" in the button's place.

- [x] Every row of §10.5 except SmartLnks, as tests and screenshots. The ending typed for one service stays when the key changes the rule.
- [x] Removing the key while T.LY is chosen: the hold is there on return, nothing crashes, nothing is sent.

### Task 8: SmartLnks (`:feature:shortener`)

`ShortenerId.SMARTLNKS` with `handOff = true`, last in the list. The button copies the link and opens `https://smartlnks.com/` in the person's browser; the waiting step is saved state. What is pasted goes through `firstLinkIn` and is
kept when it is a web link, not the long one, and not on the home network. Its host isn't checked: SmartLnks offers own domains.

- [x] Tests: focus 4; the four wrong pastes; saved like any other; the app itself contacts nobody, proven in `AppFlowTest`.
- [x] In the Library "Short link · to …" as for the others.

### Task 9: the end of a milestone

- [x] `AppFlowTest`: add a key, shorten with T.LY against a made-up server, find it in the Library, remove the key.
- [x] Gate, emulators, every new screenshot opened, a fresh read-only review, findings checked and fixed.
- [x] CHANGELOG with phone list; roadmap, handoff, next-steps, data-model §1, store texts ("T.LY too, and with your own keys" moves up); ADR-0006 action items.

**What only the owner can check:** the three live services with real keys (`live_shorten.py` or the app), whether t.ly's key page is where the dialog says, SmartLnks from start to end, and that Recents shows no key.

## As built, 2026-12-26

**Where it differs from the tasks**

- `ApiKeyStore` tells after every change who has a key, also when one was only replaced: that is how Make drops "didn't accept your key".
- `ServiceChoice` (`:feature:shortener`) holds which service, whose keys and which services rest; the view model had grown too large. What a service does with a key is one value, `KeyUse`.
- What was brought back from SmartLnks is kept on a tap, not by itself (ui-build-plan.md §10.8).
- `ShellLinks` derives its links from one `go`, and Settings, Licences and Keys are one slot, `ShellScreens.above`.
- A 403 with a web page from T.LY or TinyURL reads as "isn't working": t.ly's own site answers like that to everyone, and it says nothing about the key.

**Second review,** by a fresh, read-only reviewer over the whole diff: nothing high or medium, and no way found for a key to reach a log, the saved state, a backup, a redirect or another service. Seven low findings, each checked against the code:

| # | Finding | Settled |
|---|---|---|
| 1 | A broken key of the phone's own could never be replaced: every Save would have failed until the app's data was cleared | Replaced when Android calls it broken for good. Not after any failure, as suggested: one that passes would then cost every saved key |
| 2 | "Copy and open" within a moment of editing the link copied the link from before, and the short link was later saved for the new one | Only the link that is in the field is handed off |
| 3 | After one failed read of the key file, a saved key didn't show until the page was opened again (found by the author, too) | Looks again, as Settings does; one function for both |
| 4 | `live_shorten.py` would have printed a key with a line break in it | Says which variable, not what is in it |
| 5 | spoo.me's 401 without JSON read as "isn't working" | `KeyRefused`, as at the others |
| 6 | A web page with 403 read as "didn't accept your key" | See above |
| 7 | Two sentences in the docs that the code doesn't keep | Corrected |

**Not verified:** the three live services with real keys, SmartLnks from start to end, the picture in Recents, and whether a password manager offers to keep a key: all need a phone.
