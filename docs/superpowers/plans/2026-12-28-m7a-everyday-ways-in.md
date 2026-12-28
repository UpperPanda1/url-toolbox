# M7a: more ways in, and sharper answers

> **For agentic workers:** use superpowers:executing-plans task by task. Steps are checkboxes. The CLAUDE.md rules win over any skill's
> defaults, above all: no AI attribution in commits.

**Goal:** the links people meet today get the right answer, the first answer comes quickly, and the app can be reached from a picture, its icon and the Quick Settings.

**Architecture:** nothing new inside the engine but data and one analyzer. New ways in go through `EntryRouter`, the one place that decides what an intent may do. No new screen, module or library.

**UI plan:** [ui-build-plan.md §14](../../design/ui-build-plan.md) · [review that led here](../../reviews/2026-12-28-app-and-roadmap-review.md).

**Status:** built 2026-12-28, not yet tried on a phone. What came of it: [As built](#as-built-2026-12-28).

## Global constraints

- No new permission, library or network call. Nothing runs in the background, and the clipboard is read only after a tap on "Check".
- Keys 40 dp, at most three on a result, more as quiet words. Strings in resources.
- Test first, seen failing; one commit per task. The gate runs at the end (owner, 2026-12-28); each task runs its own modules' tests.
- A change to what the engine says is measured on 50,000 well-known sites (false alarms) and, where it should warn, on known phishing links. Those lists stay out of the repository, and no phishing link is opened.

## Facts

| # | Fact | Tag |
|---|---|---|
| F1 | The services behind malicious QR codes: `qrco.de`, `me-qr.com` and `qrs.ly` most of all, then `qrcc.io`, `qrc.cc`, `qr.io`, `qrfy.com`, `qrfy.io`, `qrfy.me`, `get-qr.com`, `qr.ne`, `qrly.com`, `gbt-qr.com`, `qn.ee` | [verified: [Unit 42](https://unit42.paloaltonetworks.com/qr-codes-as-attack-vector/), 2026-02-13] |
| F2 | More of them: `opn.to`, `eqrco.de`, `eqrcode.co`, `qrcode.link` (Unitag), `qr1.be` (QR TIGER) | [verified: [Unitag](https://www.unitag.io/short-domains), [QR TIGER](https://www.qrcode-tiger.com/how-do-i-set-up-your-own-domain-to-a-dynamic-qr-code-generator-white-label)] |
| F3 | MISP's warning list of shorteners has 255 hosts and is CC0 | [verified: its repository] |
| F4 | Login codes: `tg://login?token=…` ([Telegram](https://core.telegram.org/api/links)), `sgnl://linkdevice?…` ([Google](https://cloud.google.com/blog/topics/threat-intelligence/russia-targeting-signal-messenger)), `https://wa.me/settings/linked_devices#…` (Unit 42), `https://discord.com/ra/…` ([Userdoccers](https://docs.discord.food/remote-authentication/desktop), unofficial), `https://s.team/q/1/…` ([Voidzone](https://voidzone.me/posts/a-phishing-attempt-on-steam-that-became-qrljacking/), a write-up) | [verified: each page, 2026-12-28] |
| F5 | Of the Telegram links in QR codes 97 % were logins | [verified: Unit 42] |
| F6 | Static shortcuts always start with `CLEAR_TASK`: what is open in the app is closed. Android's own way round it is a small activity without a picture that starts the real one | [code: AOSP `ShortcutParser.java`, `ShortcutInfo.java`] |
| F7 | A tile starts an activity with a `PendingIntent` from Android 14 on; `TileServiceCompat` does both. The service asks for `BIND_QUICK_SETTINGS_TILE`, which only the system holds: it isn't a permission of ours | [verified: [Android, tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)] |
| F8 | A shortcut's short name fits 10 letters, its long one 25, a tile's 18 | [verified: [Android, shortcuts](https://developer.android.com/develop/ui/views/launch/shortcuts/creating-shortcuts), tiles] |
| F9 | Only the app in front can read the clipboard, from Android 10 on, so after the window has the focus | [verified: 03-requirements.md AN-9] |
| F10 | Firefox, Chrome and DuckDuckGo answer `ACTION_WEB_SEARCH` | [code: their manifests, 2026-12-28] |
| F11 | The first check of a link takes 0.45 to 0.8 s on this machine, the next ones 1 to 6 ms. The cleaning rules are 259 ms of it, the list of domain endings 110, brands 46, endings of names 25 | [measured 2026-12-28, a fresh JVM] |

## Tasks

### Task 1: short links in QR codes

- [x] Failing test: the hosts of F1 and F2 are short links; services that only lead to one place (`a.co`, `maps.app.goo.gl`, `vm.tiktok.com`) are not.
- [x] The list goes from 109 to 308 hosts, MISP's gone through by hand.
- **Mutation:** one host out of the list.

### Task 2: codes that let somebody in

- [x] `DEVICE_LOGIN`, Careful, for the five of F4, in an analyzer of its own. `tg://login?code=` is a code typed into your own app, so not one.
- [x] An app link that lets somebody in says "Careful" on the card, no longer "Not a web link".
- **Mutations:** each of the five; the card's word.

### Task 3: trackers of today's biggest sites

- [x] Failing tests with a link of each site: the tracker goes, what the page needs stays.
- [x] Our own rules (`urltoolbox.json`), only for names that two independent lists agree on. The names are facts; no list is copied.
- [x] A link that Steam wraps is unwrapped.

### Task 4: brands with a hyphen inside

- [x] Measured first: how many of 50,000 well-known sites would be warned about, and how many more phishing links found. Built only if the first number is 0 or every case is explained.

### Task 5: a picture from the share sheet

- [x] `EntryRouter`: `SEND` with a picture gives `Picture`; only `content:` addresses.
- [x] Scan shows the code as if the picture had been picked there. Back: the app it came from.

### Task 6: the icon's shortcuts and a tile

- [x] Three shortcuts, by way of an activity without a picture (F6), and what is typed in Make stays.
- [x] "Check" reads the clipboard once the window has the focus (F9).
- [x] Tile "Scan a code" (F7).

### Task 7: search the web for a product or a text

- [x] Key on a product with a right check digit; quiet word on a text of one line, up to 200 characters, without a link.
- [x] Pictures looked at.

### Task 8: quick from the first link on

- [x] The engine loads while the camera starts or the shared link is read, not when the first code is there. Never on the main thread; nothing is loaded twice.
- [x] `start_release.py` measures, on both emulators: time to the first screen, work done while nobody touches the app and after it is left, memory. Only what doesn't depend on the machine fails the run.

### Task 9: the release build uses all of it

- [x] Steps for a shared picture, each shortcut, the tile and a login code on both emulators.
- [x] The gate, a fresh read-only review, the docs.

**What only the owner can check:** the tile and the shortcuts on a real phone, sharing from real apps, and whether the first scan feels quick.

## As built, 2026-12-28

| Task | What came out differently |
|---|---|
| 1 | As planned |
| 2 | The warning stands on the card of an app link, too, and such a link now has Share beside Copy. Telegram also takes `tg:login?…` without the slashes; the review found that ours didn't |
| 3 | Fourteen rules for single sites. Steam's `linkfilter` is unwrapped, so its target is judged |
| 4 | Measured on the 49,999 most visited sites: 185 are warned about, 234 before. Most of the 49 fewer come from brands' own side domains that were missing (203 brands, 951 domains now). On 20,221 phishing links the red answers went from 5,263 to 5,271 and the green ones from 2,211 to 2,212: one old hit had been luck. After the review, names made of two ordinary words count with a hyphen only beside a phishing word; counted again on the same sites and on 60,661 phishing links, no answer count changed |
| 5 | A shared picture never needs the camera permission. If its address isn't `content:`, nothing happens |
| 6 | The tile is an "active" one, so pulling down the panel doesn't start the app. `MainActivity` is `singleTop` (review) |
| 7 | A text that is nothing but a link is shown as the link once, no longer as a text with the same link under it |
| 8 | The engine loads right after the first screen is there. On a first check the wait on the emulators was 0.13 and 0.15 s for building and the first answer, 0.01 s for the next; a phone was not measured |
| 9 | Android waits for a window of the small activity behind the shortcuts, which never has one: the script no longer waits for it |
| 9 | It found what no other test could: with the app in front, Android 16 refused the clipboard for a moment after the shortcut ("application is not in focus", in its log), and Check stayed empty. The app looks again for a second at most; in the next run Android refused once, and the link was there |

### Independent review

A fresh, read-only reviewer read all changes: ten findings, each checked against the code, nine of them in the code and all fixed, each with a test where one can show it.

| Weight | Finding | Fix |
|---|---|---|
| High | After a start by shortcut or tile, the app's icon would have opened a second copy on top, and what was typed seemed gone | `singleTop`; a step on both emulators |
| High | Coming back by the recent apps repeated "Check what you copied" and read the clipboard again without a tap | An intent from the recent apps reads neither the clipboard nor a shared picture |
| High | `tg:login?token=…` had no warning | Known, like `tg://` |
| Med | A label like `1.2.3.4` was shown only as `https://1.2.3.4/`, so what was scanned couldn't be copied | Only a whole link stands alone |
| Med | App links had lost Share | Copy and Share |
| Med | A new tile looked turned on until its first tap | Set when it is added |
| Med | `ballot-drop-box.org`, `robin-hood-festival.com`: "Careful" for ordinary words | Only beside a phishing word (`compound`) |
| Low | With nothing copied, the answer for an older link stayed there | Check is emptied |
| Low | A file's address in the clipboard would have been opened and read | Only text and web addresses |
| Low | A start cut short before the first picture lost where it was going | Saved, too |

Left as it is: the name itself as a label, `drop-box.library.example.org`, still says "Careful", as before M7a. It is one letter from the brand, and phishing does exactly that.

### Mutation checks

38 deliberate breakages of the new rules. 35 were caught at once; for three a test was missing and is there now.

### Measured on GitHub's emulators

The release build, driven by `start_release.py`, on the finished version (`176cc5e`). They say nothing about a phone, but work that shouldn't be there would show.

| | Android 8 | Android 16 |
|---|---|---|
| Processor time in 20 s while the camera scans | 7.3 s (4.6 to 5.1 in the runs before) | 1.1 s |
| The same with Check open and nobody touching it | 0.00 s | 0.00 s |
| The same after the app was left | 0.00 s | 0.01 s |
| Memory after leaving | 35 MB | 34 MB |
| Start from nothing to the first picture, three times | 0.26 to 0.35 s | 0.33 to 0.37 s |
| Camera after leaving | let go | let go |

The script first said that Android 16 still held the camera. It was wrong: that version keeps a note of the last use, and the log above it says "DISCONNECT". The script reads the log now, with a test. The step fails if the app works while nobody uses it, keeps the camera, or keeps the phone awake.

