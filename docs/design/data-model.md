# Data model and storage

**Date:** 2026-12-19, updated 2026-12-22 · **Status:** Accepted (owner, 2026-12-19) · **Modules:** `:core:database`, `:core:datastore`

## 1. What we store

| Data | Store | Why |
|---|---|---|
| Saved scans, generated codes, shortened links, folders, tags | **Room 3** (SQLite) | Relational (folders, many-to-many tags), full-text search, migrations |
| Settings (theme, toggles, default provider, auto-actions) | **Preferences DataStore** | Small key/value, Flow-based |
| API keys (TinyURL, T.LY, spoo.me, VirusTotal) | **DataStore + Android Keystore AES-GCM** | Encrypted at rest; excluded from backup |
| Cleaning rules snapshot (downloaded) | App files dir (`files/rules/…json`) | Large JSON blob, atomically swapped |

## 2. Unified "library item"

Scans, generated codes and short links all end up in one library so folders/tags/search work
across them. A single table with a `kind` discriminator keeps queries simple; kind-specific
fields are nullable and grouped.

```
LibraryItem
  id               INTEGER PK
  kind             TEXT     -- SCAN | GENERATED | SHORT_LINK
  title            TEXT?    -- the user's label/name for the item ("Office Wi-Fi")
  content          TEXT     -- canonical payload (raw scanned text / encoded text / short URL)
  contentType      TEXT     -- URL | TEXT | WIFI | CONTACT | EMAIL | SMS | PHONE | GEO | EVENT | PRODUCT | OTHER
  format           TEXT?    -- QR_CODE | EAN_13 | CODE_128 | … (barcode symbology)
  cleanedUrl       TEXT?    -- for URLs: after cleaning
  finalUrl         TEXT?    -- for URLs: after tracing (if traced)
  verdict          TEXT?    -- SAFE | LOOKS_OKAY | CAUTION | DANGER (snapshot at save time)
  folderId         INTEGER? FK → Folder(id) ON DELETE SET NULL
  colorLabel       TEXT?    -- one of 8 palette tokens (see ui-ux.md), null = none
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
  styleJson        TEXT?    -- serialized QrStyle (colors, module shape, logo flag, error correction)

Folder
  id INTEGER PK, name TEXT, icon TEXT, color TEXT,
  parentId INTEGER? FK → Folder(id) ON DELETE CASCADE,   -- one nesting level (Q3): a parent is a root folder
  sortOrder INTEGER, createdAt INTEGER
  -- name unique per parent, case-insensitive, so "Work › Events" and "Home › Events" can both exist.
  -- SQLite treats NULL parents as distinct, so root folders need the rule too: a unique index on
  -- (ifnull(parentId, 0), name COLLATE NOCASE), created in Room's `onCreate` callback (and in a
  -- migration for later versions) if Room's annotations can't express it [inference: SQLite expression
  -- indexes, and whether Room's schema check accepts an index it didn't declare; confirm in the M2a plan]. The repository
  -- refuses a parent that has a parent itself.

Tag
  id INTEGER PK, name TEXT UNIQUE (case-insensitive), color TEXT

LibraryItemTag (itemId FK CASCADE, tagId FK CASCADE, PK(itemId, tagId))

LibraryItemFts  (FTS4, external content = LibraryItem: title, content, cleanedUrl, finalUrl, note)
```

Indexes: `(kind, createdAt DESC)`, `(folderId)`, `(isFavorite)`, `(content, kind)` for
duplicate detection.

### Folders vs tags vs labels — how they differ

- **Folder** — *where* an item lives. One folder per item (or none = "Unsorted"). Optional
  one-level nesting ("Work › Events").
- **Tags** — *what* it is about. Many per item, cross-cutting ("wifi", "conference", "to-check").
- **Label** — *what we call it and how it stands out*: a custom title plus an optional colour
  label, visible on the item card.

The owner confirmed this meaning of folders, tags and labels on 2026-12-19 ([decisions log](../open-questions.md) Q3).

## 3. Search

FTS4 virtual table kept in sync by Room (`@Fts4(contentEntity = LibraryItem::class)`).
FTS4 is chosen over FTS5 because Room 3's `@Fts5` needs an SQLite build with FTS5, and we use the
platform SQLite (via `AndroidSQLiteDriver`) to avoid shipping ~1 MB native `sqlite-bundled` per ABI.
Filters combine with search: kind, folder, tag(s), colour label, favourite, verdict, date range.

## 4. Duplicates

On scan, look up an item with the same `content` and `kind = SCAN`. If found: increment
`scanCount`, bump `updatedAt`, show "Scanned before · 3×" in the result sheet. Configurable.

## 5. Retention and privacy

- "Save scans automatically" (default on) and "Keep history for: forever / 90 / 30 days".
  Expiry is applied when the app opens (no background job needed).
- "Clear library" with confirmation; "Clear unsaved history" keeps favourites and foldered items.
- **Backup** (decided in M2a, because the first saved Wi-Fi password arrives with the scanner; plan
  review 2026-12-22 N2, decisions log Q13). Databases are in Android's Auto Backup unless excluded
  [verified: developer.android.com Auto Backup]. Proposed default: the library goes to cloud backup
  only when that backup is end-to-end encrypted, which needs a screen lock:
  `<cloud-backup disableIfNoEncryptionCapabilities="true">` on Android 12+, and
  `requireFlags="clientSideEncryption"` on the database include for Android 9–11. Android 8.x has no
  such flag, so there the database stays out of cloud backup (an `xml-v28` copy of the rules carries
  the flag). On Android 12+ device-to-device transfer keeps the library (its own `<device-transfer>`
  section). Android 8–11 have one rule file for both kinds, so leaving the database out of cloud backup
  there may leave it out of a phone-to-phone transfer too; the M2a plan confirms how `requireFlags`
  (`clientSideEncryption`, `deviceToDeviceTransfer`) behaves there. API keys stay excluded everywhere.

## 6. Export / import

- **JSON** (lossless, versioned schema `{"version":1, "folders":[], "tags":[], "items":[]}`) and
  **CSV** (flat, for spreadsheets). Written/read via Storage Access Framework
  (`CreateDocument`/`OpenDocument`) — no storage permission.
- Import merges by `(kind, content, createdAt)`; folders/tags matched by name.
- API keys are never exported.

## 7. Migrations

Room auto-migrations where possible, exported schemas in `core/database/schemas/` committed to git,
and a migration test for every version step (required before each release).

## 8. When it is built

Schema v1 (all of §2, folders and tags included) is created in **M2a**, with the scan repository
(save, duplicate counting, retention on open), because scans are saved automatically (Q8) and the
scanner ships in M2b. M3 adds the library screen on top. Building the whole v1 schema at once means
the owner's saved scans need no migration when folders and tags arrive; from the first build installed
on a phone, every schema change is a migration with a test (plan review 2026-12-22 N1).
