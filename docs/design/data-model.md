# Data model and storage

**Date:** 2026-12-19, updated 2027-01-02 · **Status:** Accepted (owner, 2026-12-19); schema v1 built in M2a, all of it in use since M3a · **Modules:** `:core:database`, `:core:data`, `:core:datastore`

## 1. What we store

| Data | Store | Why |
|---|---|---|
| Saved scans, generated codes, shortened links, folders, tags | **Room 3** (SQLite) | Relational (folders, many-to-many tags), full-text search, migrations |
| Settings (theme, toggles, default provider, auto-actions) | **Preferences DataStore** | Small key/value, Flow-based |
| API keys (T.LY, TinyURL, spoo.me since M5b; VirusTotal since M6) | **DataStore + Android Keystore AES-GCM**, `api_keys.preferences_pb` | One sealed entry per service, by the name in `KeyOwner`; excluded from backup and from moving to a new phone. `provider` of a short link now also holds `T_LY` and `SMARTLNKS`; no change to the database |
| Cleaning rules snapshot (downloaded) | App files dir (`files/rules/…json`) | Large JSON blob, atomically swapped |

## 2. Unified "library item"

Scans, generated codes and short links all end up in one library so folders/tags/search work
across them. A single table with a `kind` discriminator keeps queries simple; kind-specific
fields are nullable and grouped.

```
LibraryItem
  id               INTEGER PK
  kind             TEXT     -- SCAN | LINK (kept from Check, M7b) | GENERATED | SHORT_LINK
  title            TEXT?    -- the user's label/name for the item ("Office Wi-Fi")
  content          TEXT     -- canonical payload (raw scanned text / encoded text / short URL)
  contentType      TEXT     -- URL | TEXT | WIFI | CONTACT | EMAIL | SMS | PHONE | GEO | EVENT | PRODUCT
                            -- | LOGIN_KEY | ESIM | PAYMENT | BOARDING_PASS (M7d). What a row shows goes by its text, not by this:
                            --   items saved before M7d are TEXT
  format           TEXT?    -- QR_CODE | EAN_13 | CODE_128 | … (barcode symbology)
  cleanedUrl       TEXT?    -- for URLs: after cleaning
  finalUrl         TEXT?    -- for URLs: after tracing (if traced); for short links also the destination, so search finds it (M5a)
  verdict          TEXT?    -- SAFE | LOOKS_OKAY | UNKNOWN | CAUTION | DANGER (snapshot at save time; for links and scans it can get worse later, §4)
  folderId         INTEGER? FK → Folder(id) ON DELETE SET NULL
  colorLabel       TEXT?    -- PINK | PURPLE | BLUE | TEAL | BROWN (ui-build-plan.md §9.5), null or unknown = none
  isFavorite       INTEGER  -- 0/1
  note             TEXT?
  source           TEXT     -- CAMERA | IMAGE | SHARE | CLIPBOARD | MANUAL | GENERATOR | SHORTENER
  scanCount        INTEGER  -- duplicate scans increment instead of creating new rows
  createdAt        INTEGER  -- epoch millis
  updatedAt        INTEGER
  -- short-link fields
  provider         TEXT?    -- SPOO_ME | IS_GD | V_GD | TINYURL | T_LY | SMARTLNKS (pasted back by user) | …
  longUrl          TEXT?
  alias            TEXT?
  expiresAt        INTEGER?
  -- generator fields
  styleJson        TEXT?    -- the look of a code made here: {"look":"CANDY"} (M4a); unknown or broken reads as Classic

Folder
  id INTEGER PK, name TEXT, icon TEXT, color TEXT,
  parentId INTEGER? FK → Folder(id) ON DELETE CASCADE,   -- one nesting level (Q3): a parent is a root folder
  sortOrder INTEGER, createdAt INTEGER
  -- name unique per parent, ignoring case, so "Work › Events" and "Home › Events" can both exist:
  -- a unique index on (parentId, name) with name COLLATE NOCASE (M2a). SQLite treats two NULL parents
  -- as different, so the index doesn't cover root folders; the repository refuses a duplicate root
  -- name (M3a). An expression index on ifnull(parentId, 0) was rejected: Room checks a migrated schema
  -- against the indices it declares. NOCASE folds ASCII letters only. The repository also refuses a
  -- parent that has a parent itself.

Tag
  id INTEGER PK, name TEXT UNIQUE (NOCASE, ASCII letters), color TEXT

LibraryItemTag (itemId FK CASCADE, tagId FK CASCADE, PK(itemId, tagId))

LibraryItemFts  (FTS4, tokenizer unicode61, external content = LibraryItem: title, content, cleanedUrl, finalUrl, note)
```

Indexes: `(kind, updatedAt)` for history (most recently scanned first, so a rescan moves an item to
the top), `(folderId)`, `(isFavorite)`, `(content, kind)` for duplicate detection. Kinds, content types,
formats, verdicts and sources are stored as enum names in plain text; `:core:data` maps them back
with a fallback (an unknown content type reads as text), so a value from another version never stops
the library from loading.

### Folders vs tags vs labels — how they differ

- **Folder** — *where* an item lives. One folder per item (or none = "Unsorted"). Optional
  one-level nesting ("Work › Events").
- **Tags** — *what* it is about. Many per item, cross-cutting ("wifi", "conference", "to-check").
- **Label** — *what we call it and how it stands out*: a custom title plus an optional colour
  label, visible on the item card.

The owner confirmed this meaning of folders, tags and labels on 2026-12-19 ([decisions log](../open-questions.md) Q3).

## 3. Search

FTS4 virtual table kept in sync by Room (`@Fts4(contentEntity = LibraryItem::class)`) with the
`unicode61` tokenizer: it splits links at punctuation (`example.com/path` is three words) and folds
case and accents (`Grüße` is found by `grü` and `GRU`) [measured: Robolectric's SQLite 3.50.6, M2a
DAO tests; on the platform SQLite in the emulator workflow]. What a person types becomes quoted prefix
terms (`FtsQuery`): `"gru*"` matches word starts, while `"gru"*` does not act as a prefix in FTS4
[measured], and quoting makes operators in the input plain text.
FTS4 is chosen over FTS5 because Room 3's `@Fts5` needs an SQLite build with FTS5, and we use the
platform SQLite (via `AndroidSQLiteDriver`) to avoid shipping ~1 MB native `sqlite-bundled` per ABI.
**Since M3a** ([ui-build-plan.md §9.6](ui-build-plan.md), [plan](../superpowers/plans/2026-12-24-m3a-library.md) F5 to F8): the pieces of a word are searched as a phrase, because `unicode61` splits at Bengali vowel signs and
at dots, and loose pieces find too much; tags and folders are found by the beginning of their name; a Wi-Fi code that matches only by its password isn't shown. Search combines with the kind. Folders and tags are places to open, not
filters; there is no filter by colour, favourite, verdict or date.

## 4. Duplicates

On scan, look up an item with the same `content` (exact, case-sensitive text) and `kind = SCAN`. If
found: increment `scanCount`, bump `updatedAt`, refresh the engine's snapshot (content type, format,
cleaned link, verdict, source, since rules may have changed) and keep what the person added; show
"Scanned before · 3×" in the result sheet. One transaction (`LibraryItemDao.recordScan`).

**A link kept from Check** (`kind = LINK`, M7b) is found by the same rule. Its `content` is what Open uses, so `cleanedUrl` stays
empty; it is opened with exactly the parts it was kept with (`ReadCode.kept`). Check says "Saved to Library" for a link that is
there as any kind, or as a scan's cleaned link (`watchLink`). A trace or VirusTotal can find what an offline check never can, so
"Careful" and "Danger" stay: found later, they are written to the kept link, to a scan of it and to the link that led there
(`warn`, never the other way); the sheet and Check show them although today's offline check has nothing (`rememberedAs`); Undo and
an import keep the worse one. *Limit:* scanning the same code again refreshes the scan's verdict, as it always did.

## 5. Retention and privacy

- "Save scans automatically" (default on) and "Keep history for: forever / 90 / 30 days".
  Expiry is applied when the app opens (no background job needed), to scans last scanned before the
  cutoff that the person hasn't kept: kept means a favourite, in a folder, tagged, or given a title,
  note or colour label (M2a widened the plan's list with note and colour label, which are also signs
  of keeping).
- "Clear history" (Settings, built in M2b) asks first, says how many go, and deletes the scans that aren't kept, by the
  same rule. There is no "Clear library" (Q24).
- Short links never expire and "Clear history" leaves them alone; deleting one here doesn't turn the link off. A link made again with
  the same service is found by `provider` and `longUrl` and given back without asking (M5a), unless an ending was wanted.
- Codes made here (M4a) are saved on request, never expire, and "Clear history" leaves them alone; the same text saved again updates its look.
- Links kept from Check (M7b) are saved by a tap only, never expire, and "Clear history" leaves them alone.
- Deleting one item offers Undo. If the same code was scanned again in between, undoing makes one item of both, with both
  counts. Tags come back with it, a folder or tag that is gone meanwhile is left out, and of two labels the one that is put
  back wins (M3a).
- **Deleting a folder or tag can make old scans expire:** they are no longer kept, so with "Keep scans" at 30 or 90 days the next start of the app deletes the older ones [measured 2026-12-24]. The question before deleting says so, and so does the Organise card of a scan with nothing set (M3a).
- **Backup: the library never goes into Android's cloud backup** (owner, 2026-12-22, decisions log
  Q13; it can hold Wi-Fi passwords). Databases are in Android's Auto Backup unless excluded
  [verified: developer.android.com Auto Backup], so M2a adds `<exclude domain="database" path="." />`
  to the `<cloud-backup>` section of `data_extraction_rules.xml` (Android 12+) and to
  `backup_rules.xml` (Android 8–11). On Android 12+ a direct phone-to-phone transfer (`<device-transfer>`)
  still carries the library. Android 8–11 use one rule file for both kinds, so there the library is
  left out of phone-to-phone transfers too. `requireFlags="deviceToDeviceTransfer"` could keep it in a
  transfer on 9–11, but only on `<include>`, which switches the whole file to include-only, and it
  needs a separate rule file for 8.x [verified: developer.android.com Auto Backup], so M2a doesn't use
  it. Export (§6) is the way to move a library otherwise. API keys stay excluded everywhere.
  Android 16 QPR2 adds `<cross-platform-transfer platform="ios">`, which matches an iOS app by bundle
  and team ID; there is no iOS app, so nothing receives it [inference]. `scripts/test_backup_rules.py`
  checks the rule files.

## 6. Export / import

Built 2026-12-27 in `:core:data`, `transfer/` ([M3b plan](../superpowers/plans/2026-12-27-m3b-export-import.md), [screens](ui-build-plan.md) §12).

- One JSON file (`"app":"url-toolbox","version":1`), written and read through Android's own window, no storage permission. Folders and tags by name.
  It holds what a person saved and added. Type, cleaned link and verdict aren't in it: the app works them out at the import, so a file can't call a link safe. The other way round it can: a kept link's "Careful" or "Danger" is in it as `warning` (M7b). Favourite and note aren't either, because nothing writes them.
  **A new column in `LibraryItem` has to be put into the file, or on a list with the reason why not:** a test fails until it is.
- **An item is the same when `kind` and `content` are**, as in §4. (Until 2026-12-27 this page said `createdAt` as well; that made two rows of one code [measured].)
- An import only adds, all of it or nothing: a name, colour or folder where there is none, tags on top, the larger `scanCount`, the earlier and later date, empty folders and unused tags. The same file twice changes nothing.
  When nothing but counts and dates differ, nothing comes in, and the app says that everything is here.
- Scans older than "Keep scans" allows are left out, and the question before says how many.
- Limits: 8 MB, about 30,000 items; 20,000 characters an entry, because a row over about 2 MB can't be read back by Android and takes every list down with it [measured]; 10,000 folders and tags. A library over 8 MB gives no file rather than one that can't come in again.
- A short link keeps its service only when it is on that service's host, because `ShortenLink` gives it out again for the same page.
- API keys and settings are never exported. Wi-Fi passwords are, in plain text, as part of a code's content: the question before every export says so.
- No CSV (Q24).

## 7. Migrations

Room auto-migrations where possible, exported schemas in `core/database/schemas/` committed to git,
and a migration test for every version step (required before each release).

## 8. When it is built

Schema v1 (all of §2, folders and tags included) was created in **M2a** (exported to
`core/database/schemas/…/1.json`), with the scan repository
(save, duplicate counting, retention on open), because scans are saved automatically (Q8) and the
scanner ships in M2b. M3a added folders, tags, labels and search on top, without a change to the schema. Building the whole v1 schema at once means
the owner's saved scans need no migration when folders and tags arrive; from the first build installed
on a phone, every schema change is a migration with a test (plan review 2026-12-22 N1).
