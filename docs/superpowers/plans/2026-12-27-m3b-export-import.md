# M3b: export and import

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** write the Library into one file the person keeps, and read it back in, on this phone or another, without losing or doubling anything.

**Architecture:** the rules are pure functions in `:core:data` (what a file says, how two items become one), a small class there runs them over the database, a few lines in `:core:ui` read and write the place the person chose, and one card in `:feature:settings` shows it. **No new module, library, permission, network call or
change of the database's schema.** One plugin the project already uses, Kotlin serialization, is switched on for `:core:data`.

**UI plan (the spec for every word and state):** [ui-build-plan.md §12](../../design/ui-build-plan.md) · [mock](../../design/mockups/export.png) · [review that led here](../../reviews/2026-12-27-plan-review-m3b-m8.md).

**Status: built 2026-12-27**, after the owner's "yes, proceed". Where the building changed something, it is in [As built](#as-built-2026-12-27), and that counts.

## Global constraints

- An import only adds. Nothing a person has is replaced or deleted, and it is all or nothing.
- The same file twice changes nothing the second time.
- A file is hostile until read: limits before parsing, and no exception leaves `read`.
- What the app can work out itself isn't in the file: type, cleaned link, verdict. A file can't call a link safe.
- API keys and settings are never in the file. Its content is never logged.
- "Exported" is only said after the file was read back and is the same.
- Schema v1 stays: `git diff --exit-code core/database/schemas` after every task.
- Keys 40 dp, at most two, no new kind of control. Strings in resources, every number a plural.
- Test first, seen failing; one commit per task; push a few at a time. **The gate runs at the end** (owner, 2026-12-27); each task runs its own modules' tests.

## Requirements, checked

| Requirement | What the sources and measurements say | Settled as |
|---|---|---|
| Export and import (roadmap; not in the brief) | Needed before 1.0: the test build can't be updated to the released app (F1) | JSON file through Android's own window |
| CSV (data-model §6) | Can't be imported again; formulas in cells, with no safe way for every program (F11) | Out (Q24) |
| "Clear library" (roadmap) | "Clear history" and selecting several, with Undo, exist; Android's own "Clear storage" empties everything | Out (Q24) |
| "Import merges by (kind, content, createdAt)" (data-model §6) | Makes doubles (F4) | By kind and content, as `find` does everywhere |
| "An export holds Wi-Fi passwords: say so" (S13) | Links and contacts are private, too | The question before every export says so, and how many passwords |
| Export then import gives the same (roadmap's exit) | F2 | Kept, as a property test, with what the app works out compared, too |

## Facts

Measured on 2026-12-27 in a throwaway worktree with this project's Room, link engine and kotlinx.serialization 1.13.0, on Robolectric's SQLite. This machine, not a phone.

| # | Fact | Tag |
|---|---|---|
| F1 | An app signed with another key can't be installed over the old one; it has to be removed, "which deletes app data unless they export it first". The phone build has the debug key, the release its own, both the same application ID | [verified: [F-Droid, FAQ for developers](https://f-droid.org/en/docs/FAQ_-_App_Developers/)], [code: `ci.yml`, `release.yml`, `app/build.gradle.kts`] |
| F2 | 10,000 items: 2.7 MB with line breaks, 2.2 MB without. Written in 16 ms, parsed in 32 ms, the same afterwards | [measured] |
| F3 | Importing 10,000 took 4.1 s, 2.5 s of it checking the links again; 1,000 took 1.8 s, start-up of the engine included; a second time 2.6 s, nothing added. A phone is slower → "Importing…" and Cancel | [measured] |
| F4 | Matched by kind, text and date, one code becomes two rows; scanned again, only one of them counts (1 and 2) | [measured] |
| F5 | One row with 2,100 KB of text and every list with it fails: `SQLiteBlobTooBigException`. 1,900 KB still works | [measured] → a limit far below |
| F6 | Cancelled in the middle of 200,000 inserts inside `stored { }`: the database is as before | [measured] |
| F7 | `ignoreUnknownKeys` skips unknown parts nested 200,000 deep without a stack overflow. Refused with a `SerializationException`: an empty file, HTML, a list, `null` for the items, a word for a number, anything behind the end, **a byte order mark at the start** (some editors add one) | [measured] → take one off |
| F8 | One entry without a required field makes the whole file fail when the fields are declared required | [measured] → all fields optional, checked afterwards, bad entries left out and counted |
| F9 | `openOutputStream(uri)` is `"w"`, and "it may or may not truncate"; `"wt"` asks for it. In the source `w` alone doesn't. Null when the other app crashed | [verified: `ContentResolver`, `FileUtils.translateModeStringToPosix`, AOSP main]. `PictureFiles` has the plain one; for a PNG the leftover does no harm [inference] |
| F10 | Creating and opening through Android's window needs no permission; the place can be read and written after choosing | [verified: [Access documents and other files](https://developer.android.com/training/data-storage/shared/documents-files)]. The page says a taken name gets a number; that a person can also pick an existing file to replace is [inference] → F9 matters either way |
| F11 | Cells beginning with `=`, `+`, `-`, `@` and others can run as formulas; "no universal" cure, and the usual one changes the data | [verified: [OWASP](https://community.owasp.org/attacks/CSV_Injection)] |
| F12 | Nothing in the app writes `isFavorite`, `note` or `expiresAt`; `finalUrl` is only ever a short link's destination | [code] → not in the file |
| F13 | `applyRetention` runs at every start and deletes scans nobody kept by their `updatedAt` | [code: `MainActivity`, `LibraryRepository`] |
| F14 | The Library's row takes its warning sign from the stored verdict; an opened item is checked again | [code: `HistoryList`, `OpenSavedItem`] → the import works it out |
| F15 | Android older than 10 may not know `.json` and call the file something else | [inference] → the window to open shows every file; the content decides |
| F16 | Pixelify Sans joins ff, fi, fl, ffi, ffl; `fontFeatureSettings = "liga 0"` stops it | [measured: its `GSUB` table, and drawn both ways] |

## The file

```json
{
 "app": "url-toolbox",
 "version": 1,
 "exported": "2026-12-27T10:00:00Z",
 "folders": [["Work"], ["Work", "Events"]],
 "tags": ["to read"],
 "items": [
  { "kind": "SCAN", "content": "WIFI:T:WPA;S:Guest;P:made-up;;", "format": "QR_CODE", "source": "CAMERA",
    "name": "Office Wi-Fi", "color": "BLUE", "folder": ["Work", "Events"], "tags": ["to read"],
    "scans": 3, "created": "2026-12-01T08:00:00Z", "last": "2026-12-20T09:30:00Z" },
  { "kind": "SHORT_LINK", "content": "https://spoo.me/x1", "source": "SHORTENER", "service": "SPOO_ME",
    "longUrl": "https://www.example.org/a", "ending": "x1", "created": "…", "last": "…" },
  { "kind": "GENERATED", "content": "https://example.org", "source": "GENERATOR", "look": "CANDY", "created": "…", "last": "…" }
 ]
}
```

- Folders and tags by name, not by number: numbers mean nothing on another phone. Empty folders and unused tags are listed, so they come along.
- Enum names as the database stores them; they are never renamed (`Library.kt`). Times in ISO 8601, UTC.
- With line breaks: a person can open it and see what is in it. It costs a fifth in size (F2).
- **`version` rises only when an older app would read a file wrongly.** A new optional field doesn't raise it; unknown fields are skipped.

## Rules

**What is read** (an entry that breaks one of these is left out and counted; the file isn't refused for it):

| Part | Rule |
|---|---|
| Whole file | At most 16 MB, about 60,000 items by F2; UTF-8, one byte order mark taken off |
| `app`, `version` | Not ours, or no `app`: not our file. Text that doesn't parse but has `"app": "url-toolbox"` in its first 200 characters: damaged. `version` above 1: newer |
| `kind`, `content`, `created` | Needed. `content` has 1 to 20,000 characters, `longUrl` as many at most |
| `SHORT_LINK` | `content` and `longUrl` must be web links to `ReadCode`; anything else (`javascript:`) leaves the entry out |
| Names of folders and tags | Through `cleanName`, compared with `sameName`. Empty: as if not there. A folder path keeps its first two names |
| `name`, `color`, `service`, `look`, `format`, `source` | `name` through `cleanName`. An enum name this version doesn't know: none; for `source` MANUAL |
| `scans` | 1 to 1,000,000 |
| `created`, `last` | A `last` that is missing or before `created` is `created`; what lies in the future is now |

**What the app works out,** the way it does when it saves that kind [code]:

| Kind | Read by `ReadCode` | Stored |
|---|---|---|
| `SCAN` | `content` | Type, cleaned link, verdict |
| `GENERATED` | `content` | Type, verdict; format is `QR_CODE`, no cleaned link |
| `SHORT_LINK` | `longUrl` | Type `URL`, verdict of where it goes, `finalUrl` = `longUrl`, no cleaned link |

**Two become one.** Same kind and text, here or twice in the file:

| Field | Result |
|---|---|
| Name, colour, folder | What is here; the file's only where there is none |
| Tags | Both |
| Scans | The larger number. **Not the sum**, or the same file twice would count twice; `putBack` adds them for Undo, where both counts are real |
| Created, last | The earlier, the later |
| Everything else | What is here |

**Left out for their age:** a scan that isn't here yet, has no name, colour, folder or tag, and is older than "Keep scans" allows (F13).

**One known gap:** a made-up file can claim that a short link leads somewhere else than it does, and nothing here can tell without asking the service. The question says to import only one's own files; "Trace" shows the truth for any link.

## Design decisions

- **First look, then a question, then the import.** The other way round needs an Undo that deletes hundreds of things. `read` prepares everything, so the question's numbers are what will happen.
- **Counted again at the import,** in its transaction: a scan may come in between. The message says what was done, not what was asked.
- **The bytes are made in memory, not streamed.** F2 makes that cheap, and it is what makes reading back and comparing three lines long.
- **`LibraryTransfer` is an interface of its own.** Neither the scanner nor the Library tab needs it (handoff §8).
- **A view model of its own** (`TransferViewModel`), as Keys has. `SettingsViewModel` keeps to settings.
- **Reused, not copied:** `stored { }` for all or nothing, `cleanName` and `sameName`, `ReadCode`, `AppDialog`, `NoteRow`, `Hint`, `SettingsCard`, `PixelButton`.

## Review focus

1. Import, then import again; import into a library that has some of it, with other names and folders (Task 4).
2. A file cut off in the middle, 200,000 brackets, a 3 MB entry, `javascript:` as a short link, a date in the year 9999 (Tasks 2, 4).
3. Turn the phone, leave the screen and end the app: at the question, during the import, while Android's window is open (Task 6).
4. Save over a longer file; a place that takes the bytes and loses some; a full phone (Task 5).
5. A new column in the database that nobody adds to the file (Task 3).

## Files

| Module | New | Changed |
|---|---|---|
| `:core:designsystem` | | `Type.kt` (`liga 0`) |
| `:core:database` | | `LibraryDaos.kt`: `all()`, `watchCount()` |
| `:core:data` | `transfer/LibraryFile.kt` (the file's shape, encode, decode), `transfer/Merge.kt` (the rules above), `transfer/LibraryTransfer.kt` | `build.gradle.kts` (serialization plugin) |
| `:core:ui` | `file/ChosenPlace.kt` | `picture/PictureFiles.kt` writes through it |
| `:feature:settings` | `TransferViewModel.kt`, `LibraryCard.kt` | `SettingsScreen.kt` (the card; the question of Clear history), `strings.xml` |
| `:app` | | `LibraryModule.kt`, `AppFlowTest` |

## Tasks

### Task 1: headings that can't be misread (`:core:designsystem`, `:feature:settings`)

- [x] Failing first: a test that every style of `UrlToolboxTypography` in Pixelify Sans has `liga 0`. Then `TextStyle.pixel()` sets it.
- [x] "Clear history?" with "12 scans are deleted. You can't undo this." (§12.4).
- [x] Pictures: only headings with ff, fi or fl may change. Open those.

### Task 2: the file (`:core:data`, `transfer/LibraryFile.kt`)

```kotlin
@Serializable
internal data class LibraryFile(
    val app: String? = null, val version: Int = 0, val exported: String? = null,
    val folders: List<List<String>> = emptyList(), val tags: List<String> = emptyList(), val items: List<FileItem> = emptyList(),
)
@Serializable
internal data class FileItem(
    val kind: String? = null, val content: String? = null, val format: String? = null, val source: String? = null,
    val name: String? = null, val color: String? = null, val folder: List<String>? = null, val tags: List<String> = emptyList(),
    val scans: Int = 1, val created: String? = null, val last: String? = null,
    val service: String? = null, val longUrl: String? = null, val ending: String? = null, val look: String? = null,
)
internal sealed interface Decoded { data class Ours(val file: LibraryFile) : Decoded; data object NotOurs : Decoded; data object Damaged : Decoded; data object Newer : Decoded; data object TooBig : Decoded }
internal fun LibraryFile.encode(): ByteArray
internal fun decode(bytes: ByteArray): Decoded
```

- [x] Failing first: encode, decode, the same. Then each row of the first table that concerns the whole file, and F7's list: 200,000 brackets, HTML, empty, cut off after half, byte order mark, something behind the end.
- [x] Property test: whatever bytes come, `decode` answers and never throws. Property test: any texts in the fields, broken halves of emoji included, come back or are left out, never something else.
- [x] A file of version 1 is kept as a test resource and read in every later version.
- **Mutations:** `version > 1` to `>= 1`; the mark not taken off; the limit gone; Damaged and NotOurs swapped.

### Task 3: export (`:core:database`, `:core:data`)

```kotlin
data class LibraryContents(val items: Int, val passwords: Int)       // passwords: Wi-Fi codes that have one
interface LibraryTransfer {
    /** Follows the library, for the card. */
    val size: Flow<Int>
    suspend fun contents(): LibraryContents
    suspend fun export(): ByteArray?                                 // null: couldn't be read
    suspend fun read(bytes: ByteArray): FileReading
    suspend fun import(file: PreparedImport): Imported?              // null: the phone couldn't store it; nothing has changed
}
```

- [x] `all()`: every item with folder and tags, oldest first, in one transaction. 10,000 items in the test.
- [x] Failing first: one item of each kind with everything set, exported and compared with the text above, field by field. Never in the file: the verdict, the cleaned link, a favourite, a note.
- [x] **Guard:** a test lists the columns of `LibraryItemEntity` as "in the file", "worked out" or "nothing writes it". A new column fails it until someone decides.
- [x] An export holds no API key and none of the settings: a key in the store, looked for in the bytes.
- **Mutations:** empty folders left out; the parent folder's name lost; passwords counted for open networks.

### Task 4: import (`:core:data`, `transfer/Merge.kt`)

```kotlin
sealed interface FileReading {
    data class Ready(val import: PreparedImport) : FileReading
    data object NotOurs : FileReading; data object Damaged : FileReading; data object Newer : FileReading; data object TooBig : FileReading
}
/** @property completed those here already that get a name, colour, folder or tag. @property expired left out for their age. */
class PreparedImport internal constructor(val exported: Instant?, val added: Int, val completed: Int, val expired: Int, val unreadable: Int, internal val items: List<…>)
data class Imported(val items: Int)                                  // added and completed
```

- [x] Failing first: export, empty the library, import: every column the same, and type, cleaned link and verdict as the engine gives them.
- [x] **Property tests** on random libraries: import twice is import once; an import into the library it came from changes nothing; `a` then `b` has the same items and tags as `b` then `a` (names may differ, because what is here wins).
- [x] The longest thing the app can save of each kind goes out and comes in again: the limits must never refuse the app's own file.
- [x] Each row of the tables above. Folder "work" here and "Work" in the file; three levels; a folder and a tag of the same name; Bengali names; an entry twice in the file.
- [x] A phishing link in a file that says `"verdict": "SAFE"`: the row has its warning.
- [x] Keep scans 30 days: `expired` counted; what has a tag stays; after `applyRetention` nothing of the import is gone.
- [x] Full phone (`fillThePhone` of `RoomOrganiseRepositoryTest`) and cancelled half way: the library as before, folders and tags included.
- [x] 5,000 items, only as a guard against something quadratic: the time per item no worse than with 500, times 3.
- **Mutations:** a cleaned link given to a made code; sum instead of maximum; the file's name wins; the age rule for items that are here; the limit of 20,000; `sameName` to `==`.

### Task 5: the place the person chose (`:core:ui`, `file/ChosenPlace.kt`)

```kotlin
/** Reads and writes what Android's own window gave. Everything here can be slow: not for the main thread. */
class ChosenPlace(private val context: Context) {
    fun write(place: Uri, write: (OutputStream) -> Unit)              // "wt"; "w" where an app refuses that
    fun writeChecked(place: Uri, bytes: ByteArray): Boolean           // read back and the same; otherwise deleted if possible
    fun read(place: Uri, limit: Int): ByteArray?                      // null: more than limit
}
```

- [x] A made-up provider in the test: honours `wt`, ignores it, refuses it, loses the last bytes, answers null, throws a `SecurityException`. Failing first: a longer file under a shorter one.
- [x] `PictureFiles.write` goes through it; its tests stay green.
- [x] Emulators, Android 8 and 17: a shorter file over a longer one through `ContentResolver`.
- **Mutations:** `wt` to `w`; the comparison gone.

### Task 6: the card (`:feature:settings`)

`TransferViewModel` with one state: `Ready(items, problem?)`, `Working(what)`, `Asking(question)`, and messages with a number, as the Library has them. The two launchers are in `SettingsRoute`, not in a dialog, so their answer arrives after Android ended the app (handoff §8).

- [x] **Checklist for this position**, from the reference `KeyCard` and "Clear history": `SettingsCard`; content `Column` with `Spacing.m` and `Spacing.s`; `Hint` for the line, a live region; outlined `PixelButton`s in a `FlowRow` with `Spacing.s`; `NoteRow` above the keys; `AppDialog`. **Not to copy:** `QuietAction` words beside the keys, a content description per key (these say what they do).
- [x] Compose tests: every row of §12.4; a double tap asks once; Cancel while importing; Back during it; the phone turned at the question; Android's window closed without choosing; no app for files.
- [x] Screenshots of §12.8, opened, keys measured.

### Task 7: the end of the milestone

- [x] `AppFlowTest`: a code made, named, put in a folder and tagged; exported; deleted; imported; found by its tag; the key of a service in no byte of the file; no host contacted.
- [x] **The gate** (testing.md §1), evidence read. Emulators with `[all images]`.
- [x] A fresh read-only review; every finding checked in the code before it is fixed, each with a test.
- [x] CHANGELOG with phone list; roadmap, handoff, next-steps, data-model §6, architecture §3, store text ("take it along in a file").

**What only the owner can check:** Android's window on a real phone, a place in a cloud and on a memory card, the way from the test build to another build with the file in between, how long 1,000 real items take.

**Size:** about half of M5b. Seven commits, one session.

## As built, 2026-12-27

Seven commits as planned, one more for the review. What came out differently, and why:

| Planned | Built | Why |
|---|---|---|
| `import(PreparedImport)` | `FileReading.Ready` with `about` (numbers for the screen) and `import()` | The screen never sees the database's types, as with `Undo` |
| `export(): ByteArray?` | `Export(bytes, items)` | "Exported 42 items" counts what was written, not what was there a moment before |
| 16 MB | 8 MB, 500,000 `{`, 10,000 folders and tags | Taken apart, a file needs many times its size; 2.7 million empty entries fit into 8 MB |
| Read back and different: "couldn't be written", deleted | "The file may not be complete", and it stays | A cloud may only be late, and the file whole. Deleting it would be the loss |
| What was begun is deleted | Only a file that was empty before | An older copy that the reader chose to replace is theirs |
| Folders and tags come along without a word | The question counts them, and they are enough for a question | Otherwise "everything is here" was said while an empty folder was dropped |
| Any service named in the file | Only when the link is on that service's host | `ShortenLink` would have handed out a stranger's link as one's own |
| A verdict for every made code with a link in it | Only when the whole code is a link | That is how the app saves them |
| Passwords counted by the parser | By the text | A code with a password but no type counts as an open network, and the file has the password all the same |
| "38 items" in the question: those that come in | All in the file | With 100 in the file and 38 new, "38 items, exported on…" was wrong |

**Checked by planted faults:** 88. 82 were caught at once; for five a test was missing and is there now; one showed a needless setting, which is gone.

**The review** by a fresh, read-only reviewer: no way found in which an import replaces or deletes something; 21 findings, 9 of them important, each checked in the code. 20 were right and are fixed, each fault with a test. The important ones: a date from the end of time in the file stopped the app; 200,000 entries with one text would have kept the phone busy
long after Cancel; an empty file stayed after a failed export; an older copy was deleted when replacing it failed. Not changed: a cancel in the very moment an import finishes says nothing, though the items are in.

**A second reviewer read only the fixes** and found nine more, three of them important, all fixed with tests: cancelling at the first look at a new place still left the empty file; a job cancelled while it waited let the next one overtake; and Export looked dead while a cancelled one was still busy. Left as it is: whoever leaves Settings during a
stuck export and comes back starts anew beside it.

**Still open, for a phone:** see "What only the owner can check".

## Self-check of this plan, 2026-12-27

Read against the code once more after writing. Corrected on the way: the matching rule and the CSV of data-model §6; verdicts, which an earlier draft put in the file; a sum of the counts, which made a second import change something; `created` alone for the age, where the app goes by the last scan; a question titled "Import this file?", which couldn't be read; a cleaned link for made codes, which the app never stores. Not decided here, because only building shows it: whether `read`'s first look at 10,000 links needs its own Cancel (it has one in the design).
