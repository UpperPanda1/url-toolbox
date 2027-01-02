# Changelog

Newest first. Format: [docs/testing.md §6](docs/testing.md#6-change-entries). This file is the only
place for current numbers (tests, lint, APK size); other docs link here.

## 2027-01-02 — M7c, M7d and M7f: how old a site is, codes that say what they are, old copies and lists

**Request:** "Yes proceed. Build M7c and M7d carefully and in depth. And yes add the small two items"; plan, build step by step, test, check UI and UX, update the docs, a second independent review, then commit and push (owner, 2027-01-02).
Plans and what came of them: [M7c](docs/superpowers/plans/2027-01-02-m7c-site-age.md#as-built-2027-01-02), [M7d](docs/superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md#as-built-2027-01-02), [M7f](docs/superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md#as-built-2027-01-02) · [screens](docs/design/ui-build-plan.md) §16 to §18.

**What changed**

1. **Age of the site,** a card on Check. "Look up age" asks the official register of the site's ending: "Registered 6 days ago". Under 30 days the link becomes "Careful", and "Danger" when its name also imitates a known one. An old site never makes a link look better. The card names the register before you tap; it learns the site's name and nothing else.
2. **Login keys and eSIMs are secrets.** This was a fault: the code for setting up login codes was saved by itself and shown in full. Now the key is hidden, nothing is saved without a tap, and the card offers no web search and no sharing. "Open in authenticator" hands it to the right app. Keys saved earlier are hidden, too, and the export question counts them.
3. **Codes that would forward your calls** (`*21*…#` and its relatives) have a warning with the number they go to. "Dial anyway" is no longer the filled key.
4. **Payments** say who gets how much, and for what: European transfers, Swiss bills, Pix and its like, UPI, Bitcoin. If the account number or the code can't be right, the card says "Don't pay with this code".
5. **Packages** show their number, use-by date, batch and serial number, and **boarding passes** the flight, day and seat.
6. **An old copy:** when a trace ends at a page that is gone, "Look for an old copy" opens web.archive.org in your browser.
7. **Copy list, Share list** for the items you selected in the Library, a line for each, without Wi-Fi passwords and login keys.

One new kind of contact: the registers of domain names, 592 of them, from a list in the app. No new permission, no new library, no new kind of button; the database's form is the same. Keys stay 40 dp, at most three in a row.

**How it was verified:**
- Gate: **1,966 Gradle tests, 0 failures** (was 1,821; `core/url` 331, `core/ui` 235, `core/data` 176, `feature/library` 169, `feature/check` 154, `core/payload` 153, `app` 110, `core/network` 105, `feature/generator` 103, `feature/settings` 84, `feature/scanner` 79, `feature/shortener` 67, `core/designsystem` 61, `core/database` 35, `core/qr` 30, `core/datastore` 26, `core/screenshots` 22, `core/barcode` 16, `core/model` 10), 98 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 4,132,069 bytes (was 4,080,200), universal 6,961,373 (was 6,909,504). `check_apk.py` and `check_min_api.py` OK; permissions as before.
- **Real registers** were asked with the app's own code from our computer: nine of eleven names got a date or "not known", and one was refused. That is how we found that some answer "400" where others answer "404".
- **The formats** were read in their own documents (GS1, EPC, the Swiss bill, Pix, 3GPP, IATA's guide), and the examples printed there are among the tests. Details that IATA doesn't publish come from Binary Eye's source and fit IATA's example.
- **Pictures:** 63 new ones and 12 changed, every one of them opened and looked at. One comparison showed a real fault: products in the Library had turned into texts. Fixed.
- **An independent review** by two reviewers who hadn't seen the work: fourteen findings. Eleven are fixed, with tests written first; three stay as they are, with the reason in the plans. The ones that mattered were all about money and calls: a wrong "Account" for payment codes other than Pix, payment links that carry more than the card said, and the North American way to forward calls.
- **Mutation checks:** 89 deliberate breakages. 79 were caught at once; for eight a test was missing or too weak and is right now, one showed a needless condition, and one a rule that is better now.
- **On GitHub, commit `9ba7700`:** the gate, the same APK built twice, and the module tests on Android 8 and 17 passed. The release build was used by a script on Android 8, all 18 steps, two of them new: a login key from a picture is hidden and not saved, and a package code is read. On Android 16 the first try ended before the app was built, because a download failed; the second was still running when this was written.

**Not verified:** nothing ran on a phone. No real bill, ticket, medicine or eSIM was scanned, and nothing was paid. Whether authenticators, banks' apps and Android's eSIM page take what we hand them is open. web.archive.org can't be reached from our computer. Registers in .xyz refused our computer; whether they answer a phone is open. That `*72` and its relatives forward calls is general knowledge, not read in a standard.

**What to test on your phone** (numbers 33 to 38 of the [phone list](docs/next-steps.md)):
1. Check `https://www.wikipedia.org/` and tap "Look up age". Then a very young site, if you know one.
2. Scan the code a website shows for two-step login (a test account is enough): the key is hidden, and "Open in authenticator" opens your app.
3. Scan a bill with a payment code, without paying: name, account and amount are those on the paper.
4. Scan a package with a small square code, medicine above all, and a boarding pass if you have one.
5. Trace a link to a page that is gone and tap "Look for an old copy".
6. In the Library hold a row, tap two more, "Copy list", and paste it into a note.
7. Then the [first ten steps](docs/next-steps.md#the-short-phone-list) of the short list; the release waits for them.

## 2027-01-02 — What comes next: the age of a site, and codes that explain themselves (planned)

**Request:** analyse the next steps critically and plan step by step what to build; do we have the features we need, can they be improved, which further link and scanning features are worth having; one consistent look, pixel art but sleek, buttons and pills not too big; align docs and handoff; verify carefully; no gate now, it comes after the building (owner, 2027-01-02).
[Review](docs/reviews/2027-01-02-what-comes-next-review.md) · plans: [M7c](docs/superpowers/plans/2027-01-02-m7c-site-age.md), [M7d](docs/superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md) · mocks: [age of the site](docs/design/mockups/site-age.png), [codes](docs/design/mockups/code-kinds.png) · [screens](docs/design/ui-build-plan.md) §16, §17.

**What changed** (documents and two drawings; no app code)

1. **The brief is built; two parts of it can be much better.** Most scam links on https get no warning offline, and many everyday codes show as raw text.
2. **Next to build, M7c:** a card "Age of the site" on Check. After a tap it asks the official register when the site began. Under 30 days: "Careful". No key, no account; the register learns only the site's name.
3. **Then M7d:** login keys, eSIMs, packages, payments and boarding passes say what they are, and a code that would forward your calls gets a warning.
4. **A fault was found, not fixed yet:** the QR code for setting up login codes is saved by itself and shown in full. It is M7d's first task. Until then: don't scan such codes with "Save scans automatically" on, or delete them in the Library afterwards.
5. **The order:** your phone run can happen any day and doesn't wait for these two; 1.0 waits for it. What touches the camera waits, too. The feature freeze of 2026-12-29 is lifted for the rest, because you asked for more (Q16).
6. **Corrected:** the comparison with Binary Eye, which is at 2.0.0; the number of milestones that were never on a phone, sixteen, not thirteen.

**How it was verified:**
- Registers were asked about 370 times, by name only: 94 of 100 phishing sites have one that can be asked, answers take 0.1 to 0.7 s. No phishing link was opened.
- 26 kinds of codes went through the app's own reader and link engine in a throwaway copy, GS1 codes through the scanner's own reader.
- The mocks are drawn with the app's own parts and were opened and looked at; their keys measure 40 dp.
- CI was green on the last commit before this one. Links in the documents were checked by a script.
- **The gate didn't run,** as you asked; no app code changed.

**Not verified:** nothing ran on a phone, and nobody but the author has read the review and the plans. Some registers (.br, .xyz, .icu) refused our computer; whether they answer a phone is open. How many honest sites are younger than 30 days isn't known: the list we measured with can't hold such sites. The formats for payments and boarding passes are still to be read at their source.

**What to do on your side:**
1. Look at the two mocks and say "as in the mocks", or what to change.
2. Q26 and Q27 in the [decisions log](docs/open-questions.md): from how many days a site counts as new, and whether login keys are saved by themselves. Both have a default.
3. Any day: the [first ten steps](docs/next-steps.md#the-short-phone-list) on your phone. They are unchanged.

## 2026-12-29 — M7b: keep a link, show a barcode

**Request:** critically analyse the roadmap; is the app feature complete, and what can be added by the research on similar apps; plan step by step, build it, align docs and handoff; one consistent look, pixel art but sleek, buttons and pills not too big; verify carefully; the gate after the building (owner, 2026-12-29).
[Is it feature complete?](docs/reviews/2026-12-29-feature-complete-review.md) · [plan and what came of it](docs/superpowers/plans/2026-12-29-m7b-keep-and-show.md#as-built-2026-12-29).

**The answer:** all five features of your brief are there. Held against similar apps, one thing was wrong and two were missing. They are done now, and the plan is: no more features before 1.0.

**What changed**

1. **The barcode on small packages (UPC-E) is a product again.** It was read right and then taken for plain text, so "Search the web" was missing.
2. **"Show barcode"** on a scanned product, card or ticket: the same barcode again, full screen, white and bright, for a till or a gate. Only when the app can draw exactly what was scanned; otherwise the word isn't there.
3. **Save a link you checked.** The last line of Check says "Not saved" with Save, then "Saved to Library" with the Organise card. Nothing is saved without a tap. In the Library, Kind has "Checked links".
4. **A warning isn't forgotten.** Offline the app can't know what VirusTotal or a trace had found. A saved or scanned link keeps its "Careful" or "Danger", in the Library, in Check and in an export.
5. **A saved code no longer fills the screen by itself** after Android had ended the app. An older fault, found on the way.
6. **A shared link opens at its answer.** With Check scrolled down, the next link that came from another app could show with its "Danger" out of sight above. The check on Android 16 found it.

No new permission, library, network call or kind of button; the database's form is the same. Keys stay 40 dp, at most three in a row; the new things are quiet words and the closing line that results had already.

**How it was verified:**
- Gate: **1,821 Gradle tests, 0 failures** (was 1,740; `core/url` 318, `core/ui` 215, `core/data` 173, `feature/library` 156, `feature/check` 120, `core/payload` 110, `app` 109, `feature/generator` 103, `core/network` 91, `feature/settings` 82, `feature/scanner` 77, `feature/shortener` 67, `core/designsystem` 61, `core/database` 35, `core/qr` 30, `core/datastore` 26, `core/screenshots` 22, `core/barcode` 16, `core/model` 10), 91 script tests, no lint issues, coverage above 90 % where required.
- **Barcodes:** 672 made ones were read by the scanner's own reader outside the app (zxing-cpp 3.2.2): 670 came back exactly, two are one text that this reader can't tell apart. Every picture of a barcode in the tests is read back, too.
- 13 pictures are new and 83 re-recorded, nearly all because every picture of Check now ends with the closing line. Looked at: every new one and a sample of each kind of change.
- Release APK arm64 4,080,200 bytes (was 4,010,588), universal 6,909,504 (was 6,839,892): the writers for the other barcodes. `check_apk.py` and `check_min_api.py` OK.
- **An independent review:** nine findings in the code, all real, all fixed. The ones that mattered: a warning found after saving could get lost in five ways.
- **On GitHub, commit `e040502`:** everything passed: the gate, the same APK built twice, the module tests on Android 8 and 17, and the release build used by a script on Android 8 and 16, now also showing a barcode again and keeping a link.
- **Mutation checks:** 20 deliberate breakages. 16 were caught at once; for four a test was missing or too weak and is right now.

**Not verified:** nothing ran on a phone. Whether a till reads a barcode off your screen depends on the till and the screen; tills with a laser often can't read a phone at all [inference]. No real loyalty card and no real UPC-E package was scanned.

**What to test on your phone:**
1. Scan the barcode on a loyalty or library card and tap "Show barcode". Does another phone read it, and next time you shop, the till? If the bars run along the screen, turn the phone.
2. Do the same with a product. Close, and Back, both lead to the result.
3. Check a link, tap Save at the end, open Organise and give it a folder. Find it in the Library, under Kind, "Checked links".
4. Open it there and tap "See in Check": it says "Saved to Library".
5. With your VirusTotal key: save a link, then look it up. If VirusTotal warns, the row in the Library shows it, too.
6. Then the [first ten steps](docs/next-steps.md#the-short-phone-list) of the short list.

## 2026-12-28 — M7a: more ways in, sharper answers

**Request:** critically analyse the roadmap and the next steps; explore the app and check that its features work; is it well built, quick, light and easy on the battery; what similar F-Droid apps do; plan step by step, build improvements in the same look, buttons and pills not too big; the gate after the building (owner, 2026-12-28).
[Review of the app](docs/reviews/2026-12-28-app-and-roadmap-review.md) · [plan and what came of it](docs/superpowers/plans/2026-12-28-m7a-everyday-ways-in.md#as-built-2026-12-28).

**What changed**

1. **A new warning for codes that sign somebody else in** to your Telegram, Signal, WhatsApp, Discord or Steam account. Such links said "Not a web link" or "Looks okay" before.
2. **200 more short-link services,** above all those behind QR codes on posters and menus. Check offers to trace them now.
3. **Cleaner links** from TikTok, Instagram, YouTube, Spotify, eBay, AliExpress, Temu, LinkedIn and others, and Steam's detour is taken out.
4. **Fewer false alarms:** of the 50,000 most visited sites 185 are warned about, 234 before. Brands written with hyphens inside (`wells-fargo-login`) are found now.
5. **Share a picture** from a chat or the gallery to URL Toolbox, and it reads the code in it.
6. **Hold the app's icon** for Scan, Check (what you copied) and New QR. **A Quick Settings tile** "Scan a code".
7. **"Search the web"** for a product's number or a short text. It opens the search app you chose; URL Toolbox contacts nobody.
8. **A scanned text that is only a link** is shown once, not twice.
9. **The first check after a start doesn't wait any more** for the lists to load: they load right after the first screen is there.

No new permission, no new library, nothing that runs in the background. Keys stay 40 dp, at most three in a row.

**How it was verified:**
- Gate on the last code commit: **1,740 Gradle tests, 0 failures** (was 1,693; `core/url` 318, `core/ui` 197, `core/data` 153, `feature/library` 150, `core/payload` 110, `app` 108, `feature/check` 104, `feature/generator` 103, `core/network` 91, `feature/settings` 82, `feature/scanner` 77, `feature/shortener` 67, `core/designsystem` 61, `core/database` 35, `core/datastore` 26, `core/screenshots` 22, `core/qr` 14, `core/barcode` 12, `core/model` 10), 91 script tests, no lint issues, coverage above 90 % where required. Four pictures are new and four re-recorded, all looked at.
- Release APK arm64 4,010,588 bytes (was 3,999,396), universal 6,839,892 (was 6,828,700). `check_apk.py` and `check_min_api.py` OK.
- **The release build, used by a script,** on Android 8 and 16: now also a shared picture, the three shortcuts, once from the home screen and once from nothing, the icon after a shortcut, the tile, and a login code. It found a fault that no other test could: Android 16 refused the clipboard for a moment, and "Check" stayed empty. The app looks again now, and it worked in the runs after that. While nobody touches the app it does nothing: 0.00 to 0.01 seconds of work in 20, on both. It lets go of the camera when left, and starts from nothing in 0.2 to 0.4 seconds there. All steps passed on both with commit `176cc5e`.
- **Mutation checks:** 38 deliberate breakages of the new rules. 35 were caught at once; for three a test was missing and is there now.
- **An independent review:** ten findings, all fixed. The two that mattered most: the icon could have opened a second copy of the app after a shortcut, and coming back by the recent apps would have read the clipboard again without a tap.
- **Emulators** with Android 8 and 17: the tests of the single modules passed on commit `a8a8357`; loading the lists and the first answer took 0.15 s there.
- **Battery, by reading the code:** no service, no scheduled work, no wake lock; the camera is on only while Scan shows.

**Not verified:** nothing ran on a phone. The emulator is no measure of a phone's speed or battery, and its camera shows no code. The tile on a locked phone, sharing from real apps and the search app were not tried by hand. The login links were built from published descriptions, not scanned from the real services.

**What to test on your phone:**
1. Hold a picture with a QR code in your gallery or a chat, share it to URL Toolbox: the result opens. Back: you are in the other app again.
2. Hold the app's icon: Scan, Check, New QR. Copy a link first, then tap Check: it is there. Type something in Make, leave, tap the icon, then New QR: it is still there.
3. Edit your Quick Settings and drag in "Scan a code". It must not look turned on. Tap it, once with the phone locked, too.
4. Scan a product and tap "Search the web": which app opens, and does it find the product?
5. Telegram Desktop shows a login code: scan it with URL Toolbox. It says "Careful" and that it signs another device in.
6. Close the app fully, open it and scan a code straight away: does the answer come at once?
7. Then the [short phone list](docs/next-steps.md#the-short-phone-list).

## 2026-12-28 — M8a: ready for the store, version 1.0.0

**Request:** critically analyse the roadmap, check the plan for the next steps, plan step by step and build it; align the docs and the handoff; keep the look consistent: pixel art but sleek, buttons and pills not too big; the gate only after the building (owner, 2026-12-28).
[Review of the plan](docs/reviews/2026-12-28-plan-review-m8.md) · [plan and what came of it](docs/superpowers/plans/2026-12-28-m8a-ready-for-the-store.md#as-built-2026-12-28).

**What changed**

1. **The app that people will install is now started and used with every change,** on emulators with Android 8 and 16. Until today only its parts and the test build had ever run.
2. **Settings, About has a new row:** "Source code and questions" opens the project's page in your browser, to report a fault or a false alarm. The app sends nothing.
3. **Version 1.0.0.** The test build on your phone calls itself "1.0.0-test", so the two can't be mixed up.
4. **For screen readers:** screen titles are headings now, and a scanned text with a link in it has "Copy text" and "Share text" beside the link's own Copy and Share. They look the same as before.
5. **Newest cleaning rules:** one change, a part of Google's links that is no longer taken out.
6. **For the store:** the text as a list, "what's new", six pictures, and F-Droid's recipe as a file.

No new button or pill, no new permission, no new library in the APK.

**How it was verified:**
- Gate on commit `3d30dcf`: **1,693 Gradle tests, 0 failures** (was 1,657; `core/url` 305, `core/ui` 190, `core/data` 153, `feature/library` 150, `core/payload` 110, `feature/check` 104, `feature/generator` 103, `core/network` 91, `app` 83, `feature/settings` 82, `feature/scanner` 75, `feature/shortener` 67, `core/designsystem` 61, `core/database` 35, `core/datastore` 26, new `core/screenshots` 22, `core/qr` 14, `core/barcode` 12, `core/model` 10), 87 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,999,396 bytes (was 3,997,704), universal 6,828,700 (was 6,827,008). `check_apk.py` and `check_min_api.py` OK.
- **The release build, used by a script** that goes by the words on the screen: first start; a link from the share sheet, cleaned; a QR code made and saved; exported and imported through Android's own window; a licence read; the app ended and opened again with everything still there; the camera opened and held, by Android's own word; a code read from a picture. All eight steps passed on Android 8 and on Android 16. The first tries failed on mistakes in the script, never on the app.
- **Accessibility of every recorded picture** from Android 14 on, now part of the gate: names, 48 dp to the touch, nothing on top of another, no two buttons that sound alike, contrast. Of 425 pictures 9 are new and 7 re-recorded, all looked at. One of the old ones had been cut off at the bottom since M2b; the app itself was right.
- **Mutation checks:** 16 deliberate breakages of the new rules, 15 caught at once, one test added. A black square painted into a store picture stops the gate.
- **F-Droid's own tools** (fdroidserver 2.4.6): 0 problems in the source, version 1.0.0 found, the recipe passes; one with two planted mistakes doesn't.
- **An independent review:** eight findings, no fault in the app, all fixed. The one that mattered: the store text promised a little more than is true when a link is followed.
- **Emulators** with Android 8 and 17: the tests of the single modules passed on commit `b820c3f`.

**Not verified:** nothing ran on a phone. The emulator shows no code to its camera, and it is no measure of speed or battery. How the app sounds with TalkBack is for your ears. The live services and F-Droid's own machine were not tried, and `release.yml` has still never run on GitHub.

**What to test on your phone:**
1. Install the new test build over the old one; what you saved is still there. Settings, About says "1.0.0-test".
2. Tap "Source code and questions": your browser opens the project's page on github.com.
3. Scan or share a text with a link in it. The two rows of Copy and Share look as before; the upper one copies the text, the lower one the link.
4. Turn on TalkBack (Android's Settings, Accessibility) and swipe through Check, a result and the Library. Every button says what it does, and the title is read as a heading.
5. Then the [short phone list](docs/next-steps.md#the-short-phone-list): it is the last thing before the release.

## 2026-12-27 — F-Droid's rules checked, step by step to the request

**Request:** analyse what F-Droid asks for and write a step-by-step checklist of what needs to be done, as a file (owner, 2026-12-27).
[Checklist](docs/fdroid-checklist.md).

**What changed** (documents only, no app code)

1. **New: the F-Droid checklist.** Each rule against the app, seven phases with who does what, and the recipe as a draft.
2. **New to the plan: F-Droid wants six months of public development first.** The request moves to 2027-06-19 unless an exception fits; 1.0 comes out on GitHub before (Q25).
3. **The repository is public again;** the docs said private (Q12). `main` still holds only the licence, so visitors see an empty project.
4. **IzzyOnDroid is no way around it:** it rejects apps with AI-written code.

**How it was verified:**
- F-Droid's pages were read the same day; the six months and the exceptions are quoted word for word.
- F-Droid's own tools (fdroidserver 2.4.6): 0 problems in a clean copy of the source, in the universal APK and in the arm64 APK; version found; the recipe passes `fdroid lint`, and a recipe with two planted mistakes doesn't.
- The release built again here from commit `b242d95`, in another folder and with half the parallel tasks: the same SHA-256 as on GitHub.

**Not verified:** a build on F-Droid's own machine; its guide for contributors, which no automatic reader may open; how strictly reviewers take the six months.

**What to do on your phone:** nothing new. Two answers help: may the branch go to `main`, and do you already look after an app on F-Droid?

## 2026-12-27 — M3b: your library as a file, out and in

**Request:** build export and import as in the mock: check that the plan is sound, build and verify it step by step, check the UI/UX logic, get a second, independent review, update the docs, then commit and push (owner, 2026-12-27).
[Plan and what came of it](docs/superpowers/plans/2026-12-27-m3b-export-import.md#as-built-2026-12-27) · [screens](docs/design/ui-build-plan.md) §12 · [mock](docs/design/mockups/export.png).

**What changed**

1. **Settings has a card "Library"** with Export and Import, 40 dp like the other buttons. Export asks first: how much goes into the file, how many Wi-Fi passwords, and that anyone who has it can read it. Your keys for services are never in it.
2. **"Exported 42 items." is only said after the file was read back** and is the same. If a place gives back something else, the app says that, too.
3. **Import looks first and asks:** what is new, what gets a name, colour, folder or tags, what is left out and why. It only adds. What you have stays, and the same file twice changes nothing.
4. **A file from a stranger can do little:** links are checked anew on your phone, limits stop files made to block it, and a file can't pass a link off as made by your shortener. A made-up file can still claim that a short link leads elsewhere; the question says to import only your own.
5. **Cancel works at every point.** An import is all or nothing.
6. **Headings read better:** "fi" no longer looks like an A. "Clear history?" says how many scans in the text below.
7. **CI:** a build no longer counts as failed when only GitHub's storage for builds is full, and only the phone build is kept, for 7 days.

**How it was verified:**
- Gate on the last code commit: **1,657 Gradle tests, 0 failures** (was 1,541; `core/url` 304, `core/ui` 186, `core/data` 153, `feature/library` 150, `core/payload` 110, `feature/check` 104, `feature/generator` 103, `core/network` 91, `feature/settings` 80, `app` 76, `feature/scanner` 75, `feature/shortener` 67, `core/designsystem` 61, `core/database` 35, `core/datastore` 26, `core/qr` 14, `core/barcode` 12, `core/model` 10), 64 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,997,704 bytes (was 3,948,564), universal 6,827,008 (was 6,777,868). `check_apk.py` and `check_min_api.py` OK: no new permission, no new library, no change to the database.
- **The whole app:** a Wi-Fi code made, named, put in a folder and tagged; exported; deleted; imported; found again by its tag. A service's key was nowhere in the file, and nobody was contacted. Only Android's own window for files was played by the test.
- **Random libraries**, 12 pairs: importing twice is the same as once, and the order of two files makes no difference to what is there. A full database and a cancel in the middle leave everything as before.
- **Screenshots:** 18 new, 7 re-recorded because Settings has one more card, all looked at: light and dark, wallpaper colours, double font size, small phone, tablet, landscape, Android 8. The buttons measure 40 dp.
- **Mutation checks:** 88 deliberate breakages. 82 were caught at once; for five a test was missing and is there now; one showed a needless setting, which is gone.
- **Two independent reviews:** the first found 21 things, the second read only the fixes and found nine more. 29 are fixed, one small one is left on purpose and written down. Neither found a way to lose what you have.
- **Emulators** with Android 8 and 17: out of one library and into another with Android's own database, and a shorter file over a longer one. All passed on commit `ec5b69c`: 21 tests on Android 8, 20 on Android 17. The first run failed on a mistake in the new test itself (it compared when a folder was made, which a file doesn't hold). The image with 16 KB pages crashed by itself again, so nothing was shown there.

**Not verified:** nothing ran on a phone. Android's own window, cloud apps and memory cards were never tried, nor how long an import takes on a phone. An export into a cloud that answers late may say "may not be complete" though it is.

**What to test on your phone:**
1. Settings, card Library: tap Export, read the question, choose a place, Downloads for example. "Exported … items." appears.
2. Open the file with any text app: you can read what is in it.
3. Tap Import and choose that file: "Everything in this file is in your library already."
4. Delete two things in the Library, one with a folder and a tag. Import again: the question says "2 are new", and both are back where they were.
5. Export once more into a cloud app, if you use one. Note exactly what the app says.
6. Choose a photo at Import: "This isn't an export from URL Toolbox."
7. Before you ever switch from this test build to the released app: export, install the other one, import.

## 2026-12-27 — Export and import planned (M3b), the way to 1.0 checked

**Request:** critically analyse the roadmap, check the plan for the next steps and plan step by step how to proceed and what to build; align the docs and the handoff; keep the look consistent: pixel art but sleek, buttons and pills not too big; no gate now, it comes after the building (owner, 2026-12-27).
[Review](docs/reviews/2026-12-27-plan-review-m3b-m8.md) · [plan](docs/superpowers/plans/2026-12-27-m3b-export-import.md) · [mock](docs/design/mockups/export.png) · [screens](docs/design/ui-build-plan.md) §12.

**What changed** (documents, a drawing and the store text; no app code)

1. **Export and import no longer waits for your phone run.** Nothing in it depends on the run, and it is needed before 1.0: the test build on your phone can't be updated to the released app, so without a file everything saved in it is lost.
2. **It is planned to the last word and test,** in seven steps: a card "Library" in Settings with two buttons, Export and Import, 40 dp like the others. One file, readable, importable any number of times without doubles. No CSV and no "Clear library" (Q24).
3. **Found before building:** the old plan would have made two of one code; an entry that is too big would have locked the Library; old scans would have been imported and deleted the next day; a file saved over an older one could have been unreadable; a file could have called a dangerous link fine.
4. **The release is two steps now:** M8a, which Claude can do alone, and M8b, which needs you.
5. **Three things in the way of a release,** new to the docs: the repository is private (Q12, F-Droid needs it public); the release workflow has never run on GitHub; and during 2027 Google begins to check who makes an app, for F-Droid without a date so far (Q23).
6. **Two headings that read badly** in the pixel font were found on the mock: "fi" looks like an A, and the 2 like an 8. The fix is step 1 of M3b.
7. The store text and the README name VirusTotal, T.LY and folders as built. The handoff's prompt no longer asks for the gate at the start.

**How it was verified:**
- The design was tried out in a throwaway copy with the app's own database, link engine and JSON library: 10,000 items out and in, a second time without doubles, cancelled half way without a trace, 15 broken and hostile files. The numbers are in the plan.
- Each finding was traced in the code, measured or read at its source; the plan says which.
- The mock is drawn with the app's own parts and was opened and enlarged; its keys measure 40 dp.
- Android's, Google's, F-Droid's, GitHub's and OWASP's pages were read today. Links in the documents were checked by a script.
- **The gate didn't run,** as you asked. The app is unchanged since `f2f58fa`, on which CI and the emulators were green.

**Not verified:** nothing ran on a phone. How file apps other than Android's own behave, how long an import takes on a phone, when Google's check reaches F-Droid and what registering costs. Nobody but the author has read the review and the plan.

**What to do on your side:**
1. Look at the [mock](docs/design/mockups/export.png) and say "as in the mock", or what to change.
2. Any day: the first five steps of the [short phone list](docs/next-steps.md#the-short-phone-list). The numbers and the list are unchanged.
3. Say whether the repository is meant to be private (Q12). Until the release nothing else waits for it.

## 2026-12-26 — M6: what VirusTotal knows about a link

**Request:** build VirusTotal as in the mock: check that the plan is sound, build and verify it step by step, check the UI/UX logic, get a second, independent review, update the docs, then commit and push (owner, 2026-12-26).
[Plan and what came of it](docs/superpowers/plans/2026-12-26-m6-virustotal.md) · [screens](docs/design/ui-build-plan.md) §11 · [mock](docs/design/mockups/virustotal.png).

**What changed**

1. **Check has a card "VirusTotal"** below "Where it goes". Without a key it is one folded line that leads to the keys. With your own free key it asks dozens of scanners about the link, after a tap and only then.
2. **Two or more scanners that call a link harmful make it "Danger",** one "Careful", and "Why" says so. None changes nothing: new phishing pages are often not known yet, and the card says that, too.
3. **No report yet?** "Have it scanned" sends the link in and waits up to two minutes. Cancel stops the waiting.
4. **The warning comes before the tap:** VirusTotal keeps the link and others can see it. What follows `#`, and a name and password in a link, never leave the phone.
5. **After a trace** the question is about the page it found. If scanners flagged the short link itself, that still counts, even when the page behind it looks harmless.
6. **Settings, Keys** has a fourth card, for virustotal.com. Too many questions, or a key that isn't accepted, are explained where the button is.
7. **All five features of your brief are built.**

**How it was verified:**
- The plan was checked against the code and VirusTotal's list of errors first; eight points were made more exact before building.
- Gate on the last code commit: **1,541 Gradle tests, 0 failures** (was 1,439; `core/url` 304, `core/ui` 156, `feature/library` 150, `core/payload` 110, `core/data` 108, `feature/check` 104, `feature/generator` 103, `core/network` 91, `feature/scanner` 75, `app` 75, `feature/shortener` 67, `core/designsystem` 60,
  `feature/settings` 41, `core/database` 35, `core/datastore` 26, `core/qr` 14, `core/barcode` 12, `core/model` 10), 64 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,948,564 bytes (was 3,912,580), universal 6,777,868 (was 6,741,884). `check_apk.py` and `check_min_api.py` OK: no new permission, no new library, no change to the database.
- **The whole app:** a key added from Check, found in no file of the app; nobody contacted before the tap; one question to `www.virustotal.com` with that key and to no one else; Danger and its reason; then a tracking part put back, and the card empty again.
- **Screenshots:** 45 new, 19 re-recorded because Keys has a fourth card, looked at: every state light and dark, wallpaper colours, double font size, small phone, tablet, Android 8. The buttons measured on them are 40 dp, the same as "Trace redirects"; no control is of a new kind.
- **Mutation checks:** 58 deliberate breakages. 56 were caught at once; for one a test was missing and is there now, and one showed a needless check, which is gone.
- **Second review** by a fresh, read-only reviewer: no hole in privacy or security, four medium and six smaller findings. Another one read only the fixes and found four more, one medium. All are fixed, each with a test. The most useful: a short link that scanners flag would have become "No warnings found" after a trace to a harmless page, and a scan could go on out of sight while the button did nothing.
- A test that failed now and then on a busy machine was found on the way, made to fail on purpose and fixed. The fault was in the test, not in the app.

**Not verified:** nothing ran on a phone, and **no real answer of VirusTotal was ever seen**, because its site can't be reached from here: everything is built from its documentation. Open are whether "See the report" opens the right page, how long a scan takes, which limit VirusTotal names when four questions a minute are used up, and whether TalkBack reads the result out by itself.

**What to test on your phone:**
1. Settings, Keys: "Get a key" at virustotal.com opens their site. Make a free account there, copy the key, add it.
2. Check `https://www.wikipedia.org/`: the card VirusTotal is open now. Tap "Look up on virustotal.com". A line like "None of 90 scanners flags it" and a date appear, and the verdict stays.
3. Tap "See the report": their page about the same link opens, with the same numbers.
4. Check a page hardly anyone knows, your own for example: "VirusTotal has no report on this link." Tap "Have it scanned" and note how long it takes, or whether it says "isn't ready yet".
5. Look links up quickly, five in a row: at the fifth the card says "Too many questions at once", and a minute later the button is back.
6. Paste a short link: the card says to trace it first. Trace it, then look it up.

## 2026-12-26 — Blank screenshots in CI explained, the Trace button 40 dp, M6 planned

**Request:** find out why the last CI run failed and prove it; analyse the next steps critically, plan them step by step and align the docs and the handoff; keep the look consistent: pixel art but sleek, buttons and pills not too big; the gate only
after the changes (owner, 2026-12-26). [What was found](docs/reviews/2026-12-26-plan-review-m6-m8.md) · [plan of M6](docs/superpowers/plans/2026-12-26-m6-virustotal.md) · [mock](docs/design/mockups/virustotal.png) · [screens](docs/design/ui-build-plan.md) §11.

**What changed**

1. **CI no longer fails by chance on a blank screenshot.** The fault was in Robolectric, the tool that draws the screens for the tests, not in the app: its made-up clock ran ahead, and on a quick machine Android left the second frame of a simple screen out. One setting prevents it.
2. **"Trace redirects" is as small as every other button.** With a long site name it was two lines high and as wide as the card, and deceptive links have long names. The name now stands above the button, whole: "Tracing contacts shop.example.co.uk." On Check, on a scan's result and in Make.

**What changed in the plan** (you can turn each back, [Q16, Q18, Q21, Q22](docs/open-questions.md))

3. **M6 is VirusTotal alone,** and planned to the last word and test. Rule updates and lists of bad sites, which your brief doesn't name, are out of it.
4. **A look-up isn't private.** Our plan said it was. VirusTotal may keep every link it is asked about and show it to others, so the card says so before every look-up.
5. **A shorter way to F-Droid:** M6, then export and import, then release 1.0. Your own spoo.me server, tiles, shortcuts and rule updates come after it, if you want them.
6. **The first phone run** has to come before export and import. M6 can be built without it.

**How it was verified:**
- **The cause, not only the cure:** the blank picture was made to happen here with the same numbers as in CI; 66 cases with chosen times came out as the theory says; and the frame that was left out was seen in the failing test itself. That test in a loop: 30 of 48 rounds failed before, 0 of 33 after.
- **CI on the fix alone** (run 51897884633): every job passed, and the emulator run, too. No recorded picture changed by it.
- Gate on the last change to the app: **1,439 Gradle tests, 0 failures** (`core/designsystem` 60, `core/ui` 149, the other modules as before), 64 script tests, no lint issues, coverage above 90 % where required. The three new tests were seen failing first.
- Release APK arm64 3,912,580 bytes (was 3,911,760), universal 6,741,884 (was 6,741,064). `check_apk.py` and `check_min_api.py` OK: no new permission, no new library.
- **Screenshots:** 30 re-recorded because of the Trace button, looked at; the others are the same. Buttons measured on them: 40 dp, the chosen word in Make and Library 32 dp.
- The mock is drawn with the app's own parts, so its sizes are the app's.

**Not verified:** nothing ran on a phone. `www.virustotal.com` can't be reached from here, so the plan of M6 rests on its documentation. One green CI run doesn't prove that a failure by chance is gone; the loop and the new test do. No second reviewer read the review and the plan.

**What to test on your phone:**
1. Check a link with a long name, for example `https://accounts.google.com.example.net`: the name stands above "Trace redirects", and the button is as high as Open and Copy.
2. Look at the [mock](docs/design/mockups/virustotal.png) and say what to change before M6 is built.

## 2026-12-26 — M5b: your own keys, T.LY and SmartLnks

**Request:** build M5b as in the mock, with SmartLnks opening in the browser: check that the plan is sound, build and verify it step by step, check the UI/UX logic, get a second, independent review, update the docs, then commit and push (owner, 2026-12-26).
[Plan and what came of it](docs/superpowers/plans/2026-12-26-m5b-keys-smartlnks.md) · [screens](docs/design/ui-build-plan.md) §10 · [mock](docs/design/mockups/services.png).

**What changed**

1. **Settings, Keys:** add, replace or remove your own key for T.LY, TinyURL and spoo.me. It is sealed with a key that never leaves your phone, left out of every backup, never shown again, and only ever sent to its own service. The dialog can't be photographed.
2. **T.LY** is in Make. Without a key, the way to add one is where the button would be.
3. **TinyURL with a key** makes links without the countdown page, with an ending of your own if you like. **spoo.me with a key** puts your links in your account.
4. **SmartLnks:** Make copies your link and opens their website; paste the short link back, and it is in the Library like any other. The app itself contacts nobody.
5. **What the screen says is what happens:** if your key can't be read or isn't accepted, the app says so and never sends the link without it, which would make another kind of link. A link made before you added a key isn't given back in its place.
6. **All five services of your brief are in.**

**How it was verified:**
- The plan was checked against the code first; five points were corrected before building.
- Gate on the last code commit: **1,435 Gradle tests, 0 failures**, and one test added after it that ran with its module (`core/url` 301, `feature/library` 150, `core/ui` 147, `core/payload` 110, `feature/generator` 103, `core/data` 98, `feature/scanner` 75, `app` 74, `feature/shortener` 67, `core/network` 65,
  `core/designsystem` 59, `feature/check` 51, `feature/settings` 40, `core/database` 35, `core/datastore` 25, `core/qr` 14, `core/barcode` 12, `core/model` 10), 64 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,911,760 bytes (was 3,856,472), universal 6,741,064 (was 6,685,776). `check_apk.py` and `check_min_api.py` OK: no new permission, no new library.
- **The whole app:** a key added from Make, sealed by the app's own code, sent to T.LY's address only and found in no file; the link in the Library; the key removed. SmartLnks there and back with no host contacted. Android's key store has a stand-in in that test; the real one runs on the emulators.
- **Screenshots:** 39 new, 8 re-recorded, all opened: light, dark, wallpaper colours, double font size, small phone, landscape, tablet, Android 8. Keys are 40 dp and no control is of a new kind. The Library's dialogs and the Wi-Fi form, whose parts are shared now, are the same to the pixel.
- **Mutation checks:** 22 deliberate breakages, all caught in the end. One got through at first: no test noticed a mix-up that would have made TinyURL's and spoo.me's keys unreadable. Another made a test wait forever instead of failing. Both tests are better now.
- **Second review** by a fresh, read-only reviewer: nothing high or medium, seven low findings, all settled, each fault with a test that failed first. The most useful: a broken key of the phone's own could never have been replaced.

**Not verified:** nothing ran on a phone, and no real key was used. The three services are built from their documentation; T.LY's was last readable on 2026-12-19. Whether SmartLnks' page takes the link as described, what Recents shows, and whether a password manager offers to keep a key, are for your phone.

**What to test on your phone:**
1. Install over the old build: are your items and settings still there?
2. Settings, Keys, tinyurl.com, Get a key: make a free one, add it. Shorten a link with tinyurl.com and open it: no countdown page.
3. The same with an ending of your own.
4. If you have a T.LY key: Make, t.ly, Add key. Back is Make with your link; shorten it. If the app says T.LY isn't working, run `scripts/live_shorten.py` on your computer and send me what it prints; it never prints a key.
5. Add a wrong key (any 10 letters) and shorten: "didn't accept your key", then Change key.
6. While the key dialog is open, look at the recent apps: the key isn't in the picture. Does your password manager offer to keep it?
7. Make, smartlnks.com: Copy and open, shorten it there, come back, Paste, Save to Library.
8. Restart the phone: is the key still there and does it still work?

## 2026-12-26 — The review's fixes checked, trace reads pages like a browser, M5b planned

**Request:** critically check the fixes made since `543edbc`, one by one; then analyse the next steps, plan them step by step, align the docs and handoff, keep the look consistent: pixel art but sleek, buttons and pills not too big; the gate
only after the changes (owner, 2026-12-26). [What the check found](docs/reviews/2026-12-26-fixes-and-m5b-review.md) · [plan of M5b](docs/superpowers/plans/2026-12-26-m5b-keys-smartlnks.md) ·
[mock](docs/design/mockups/services.png) · [screens](docs/design/ui-build-plan.md) §10.

**The check:** 19 of the 21 fixes are right, and nothing that worked was broken. Two weren't enough, and one older fault had been missed.

**What changed in the app**

1. **Trace reads a page the way a browser does.** The first fix handled five tricks; 14 of 15 others still made the trace show another destination than a browser opens. Of several redirects in a page it now takes the one Chromium takes.
2. **An ordinary page isn't called a script redirect any more** because it has a header and a script that mentions the location. Of 18 well-known sites tried, none was hit, so it was rare.
3. **Fewer false alarms:** `plan-g-co.example.com` and `x-com-files.example.com` aren't "using the name of" Google or X.

**What changed in the plan** (you can turn each back, [Q17 and Q18](docs/open-questions.md))

4. **SmartLnks is a hand-off:** the app copies the link, you shorten it on their website and paste it back. Their terms forbid frames that alter how their pages look, and their page would bring trackers into the app. So **nothing in M5b waits for a phone test any more.**
5. **M5b is what your brief names:** T.LY and SmartLnks, and TinyURL without its countdown page, with keys kept encrypted. Your own spoo.me server becomes a small step after VirusTotal; expiry date, password and click limit wait until after 1.0.
6. **Found before building:** a TinyURL link made before you add a key would have been given back, countdown page and all; and with an unreadable key, the link would have gone out without it.

**How it was verified:**
- **Against a real browser:** 50 made-up pages and 400 random ones opened in Chromium here. On the 400, the old code disagreed 240 times, the new one 4 times, all on purpose (t.co names its target in a place browsers skip).
- Gate on the last change to the app, and the link engine's tests again after one more test case: **1,352 Gradle tests, 0 failures** (`core/url` 301, the other modules as before), 58 script tests, no lint issues, coverage above 90 % where required. The new tests failed on the old code first.
- Release APK arm64 3,856,472 bytes, universal 6,685,776: the same as before to the byte, because of the space around the native libraries; the new code is in it (checked). `check_apk.py` and `check_min_api.py` OK: no new permission, no new library.
- **Mutation checks:** 38 deliberate breakages, all caught in the end. Four got through at first and led to better tests.
- **Mock:** opened; its keys measure 40 dp, and it has no new kind of control. No screen of the app changed, and all screenshots are as they were.
- The pages of spoo.me, TinyURL, SmartLnks and Android were read again. What the plan assumes about the key store was tried out in a throwaway copy.

**Not verified:** nothing ran on a phone. Firefox wasn't compared, only Chromium. t.ly refuses automated reading, so its part of the plan rests on 2026-12-19. No second reviewer read these changes; the plan and its review have the same author. The screenshot that
now and then differs in CI didn't do so here, and why is still open.

**What to test on your phone:**
1. Trace links to a few ordinary sites, a newspaper and a shop. Each ends at the site.
2. Trace a few short links of your own, one of them from X (`t.co`). Each ends where your browser ends.
3. Look at the [mock](docs/design/mockups/services.png) and say what to change before it is built.

## 2026-12-26 — The whole app reviewed, 21 findings fixed

**Request:** a critical, step by step, in-depth review of the implementation and code quality, with a bug check: do all features work as intended, and is the UI/UX so far sound and complete (owner, 2026-12-26).
[Review with every finding, its place in the code and its evidence](docs/reviews/2026-12-26-app-review.md).

**What changed**

1. **The app no longer stops on Android 8 to 12** for links with an encoded tracking part or wrapped by Google, Facebook or Instagram. Every test was green, because they run on a computer whose Java has the missing call. A new check in CI looks for such calls, and the link engine now also runs on the Android 8 emulator.
2. **Fewer false alarms:** `start-ups-community.example.com` isn't "using the name of ups.com" any more, sign-in links with a link inside a link aren't "encoding tricks", and a cut connection isn't a bad certificate.
3. **Trace follows what a browser follows:** a page could be written so that the trace showed one destination and a browser opened another.
4. **Never stops for something from outside:** a damaged settings file (scans aren't kept until you say so again, because that choice is lost with it), a full phone in Clear history, a phone without an app for pictures. Each says so where there is something to say.
5. **Allow camera** leads to Android's settings after a second no; the button did nothing before.
6. **Codes:** a place given as an address opens at the address, not in the sea; emoji beside encoded letters stay whole; an alarm's text doesn't become the event's.
7. **Small things:** a shared link closes a field left open in Check and Short link; "Show less" isn't offered where it did nothing.
8. **Documents:** five places that didn't match the code, and the store text.

**How it was verified:**
- Each fix began with a test that failed (the emulator's count and the CI check have their own). The gate ran on the last change to the app itself; the one test added after it ran with all others: **1,344 Gradle tests, 0 failures** (`core/url` 293, `feature/library` 150, `core/ui` 144, `core/payload` 110, `feature/generator` 103, `core/data` 86, `feature/scanner` 75, `app` 70, `core/designsystem` 59, `core/network` 55, `feature/shortener` 51, `feature/check` 51, `core/database` 35, `feature/settings` 17, `core/qr` 14, `core/datastore` 13, `core/barcode` 12, `core/model` 6), 58 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,856,472 bytes (was 3,856,028), universal 6,685,776 (was 6,685,332). `check_apk.py` OK: no new permission, no new library. `check_min_api.py` OK.
- **Screenshots:** three new ones opened (the address card, light and dark; the note about a full phone); all others unchanged. About 45 of the older ones opened for the review.
- **Mutation checks:** 28 deliberate breakages, all caught in the end. Three got through at first and led to better tests.
- **Independent review** of the fixes by a fresh, read-only reviewer: ten findings, none high, all settled. Two of the first fixes were themselves not good enough: one would have switched saving scans back on for someone who had turned it off.
- One new test failed now and then because its server depended on chance; it was the test, not the app, and is rewritten.
- **CI** is green on the last code commit: all 1,344 tests, the APK checks, the reproducible build. On the way there it failed three times. Once because the new check for Android 8 read the list of another Android version installed there; it now names the one the app is built with.
  Twice because one picture, `shorten_homeNetwork_light`, differed, with nothing changed in the app; it passed in the other two runs and in every run here. **Why is open.** CI now names the failed tests and says where a picture differs (`scripts/screenshot_changes.py`), so the next time will tell.
- **Emulators, Android 8 and 17:** all 16 and 15 tests ran and passed, among them the three new ones that check, clean and unwrap links on the phone's own Java.

**Not verified:** nothing ran on a phone. The stop on Android 8 to 12 follows from Android's own list of calls and from the call being in the release build; nobody saw it happen. What maps apps do with an address, and a really full phone, are for a phone, too.

**What to test on your phone:**
1. Install over the old build: are your saved items and settings still there?
2. If you can borrow a phone with Android 8 to 12: check a link copied from Google's search results (it starts with `google.com/url?`). The app stays open and shows the real link.
3. In Android's settings take the camera away from URL Toolbox. Open the app, tap Allow camera and refuse, twice. The button then leads to the settings.
4. Make a code on another device with the text `geo:0,0?q=` and your address (`+` for spaces), scan it, Open in maps: the address opens.
5. Leave the field in Check open with something typed, then share a link from a browser: the answer shows, without the keyboard.
6. Check a sign-in link from a site you use: it isn't called "Careful" because of encoding.
7. Trace a few of your own short links: does each end where your browser ends?

## 2026-12-25 — M3a: folders, tags, labels and search in the Library

**Request:** proceed with the planned step: check that the plan is sound, build it step by step, verify the work and the UI/UX logic, get a second, independent review, update the docs, then commit and push (owner, 2026-12-25).
[Plan and what came of it](docs/superpowers/plans/2026-12-24-m3a-library.md) · [screens](docs/design/ui-build-plan.md) §9 · [mock](docs/design/mockups/library.png) ·
[review of the code](docs/reviews/2026-12-24-plan-review-m3a-m8.md#code-review-of-m3a-2026-12-25).

**What changed**

1. **Organise**, one folded line on every saved result, also right after a scan: a **label** (a name, one of five colours, or both), a **folder**, **tags**. A link with a name of yours still shows its real site below it.
2. **Library** has three words, **All, Folders, Tags**. A folder can hold folders, one level deep. New folder, Rename and Delete are where the folder is; Back leads out step by step.
3. **Search** follows the typing, in every alphabet, and says why something was found: the rest of a link, a line of the card, a tag, a folder. It never finds or shows a Wi-Fi password.
4. **Kind** narrows the list to scans, QR codes or short links, once there is more than one of them.
5. **Several at once:** hold a row, tap more, then Folder, Tags or Delete. Each can be undone.
6. **Nothing goes without a word:** while "Keep scans" is 30 or 90 days, the app says so before a folder or tag is deleted, when scans lose the last thing that kept them, and on the card of a scan that nothing keeps.
7. **Undo** brings back tags, folder and label, also when a folder is gone or the code was scanned again in between.
8. **An older fault fixed:** on a full phone, deleting or undoing stopped the app. Now it says so, and Undo can be tried again.

**How it was verified:**
- Gate on the last code commit: **1,318 Gradle tests, 0 failures** (`core/url` 287, `feature/library` 150, `core/ui` 142, `core/payload` 105, `feature/generator` 103, `core/data` 85, `feature/scanner` 71, `app` 70, `core/designsystem` 59,
  `core/network` 53, `feature/shortener` 50, `feature/check` 50, `core/database` 35, `feature/settings` 15, `core/qr` 14, `core/barcode` 12, `core/datastore` 11, `core/model` 6), 45 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,856,028 bytes (was 3,750,856), universal 6,685,332. `check_apk.py` OK: no new permission, no new library.
- **Emulators, Android 8 and 17:** search, folders, tags and Undo for 1,200 items on the phones' own database engine. The database's layout is unchanged, so saved scans need no conversion.
- **The whole app:** a code made, named, coloured, put in a new folder and tagged; found by each of them and not by its password; deleted, Undo, everything back; no host contacted. It starts with a made code, because the reader of scanned ones can't run in that test.
- **Screenshots:** 48 new, 9 re-recorded, all opened: light, dark, wallpaper colours, double font size, small phone, landscape, tablet. Keys are 40 dp. Found and fixed that way: the destination of a named short link was cut off; names out of line in big fonts.
- **Mutation checks:** 66 deliberate breakages, all caught in the end. Four got through at first and led to better tests; one of them showed that a search for "wifi" could have given a password as the reason.
- **Independent review** by a fresh, read-only reviewer: nine findings, none high; eight fixed, one settled in the screen plan. The most important: "работа" didn't find the tag "Работа"; old scans taken out of their folder went without a word; after Android ended the app a dialog could have opened by
  itself with what was ticked for another item.

**Not verified:** nothing ran on a phone. Smooth scrolling, the keyboard in the dialogs, how the five colours look on a real screen, and TalkBack are on the list below. The card on a scan's result was tested with a stand-in; the real one is there on your phone (step 2). The colours were measured, not seen, by people
who see red and green alike.

**What to test on your phone:**
1. Install over the old build: are all your saved items still there?
2. Scan something, open Organise, give it a label with a colour, a new folder and two tags. Quick enough to do while standing there?
3. Library, Folders, your folder: it is there. Back leads out step by step.
4. Search for a word of the label, of a link, of a tag, and in Bengali. Then for your Wi-Fi password: nothing.
5. Hold a row, tap two more, Folder, choose one, Undo. The same with Tags and Delete.
6. Do you see the five colours apart, by day and in dark mode?
7. Scroll through a long list: smooth?
8. With the keyboard open: can you reach everything in the label and tag dialogs?
9. With TalkBack: select two rows and move them.

## 2026-12-24 — Folders, tags, labels and search planned (M3a), and M3a to M8 reviewed

**Request:** critically analyse the roadmap and the next steps, plan step by step how to proceed and what to build, align the docs and handoff, and keep the look consistent: pixel art but sleek, buttons and pills not too big; no gate now, it comes
after the building (owner, 2026-12-24). [Review](docs/reviews/2026-12-24-plan-review-m3a-m8.md) · [mock](docs/design/mockups/library.png) · [screen plan](docs/design/ui-build-plan.md) §9 ·
[build plan](docs/superpowers/plans/2026-12-24-m3a-library.md).

**What changed** (documents and a drawing; no app code):
1. **M3a is planned to the last word and test,** in nine steps. A card "Organise" on every saved result, also right after a scan: label (name and colour), folder, tags. The Library gets three words, All, Folders, Tags, a search field, and
   several items at once.
2. **Found before building:** deleting a folder could have deleted old scans days later, without a word; Undo would have lost a label in a third way; search finds a Wi-Fi network by its password, and too much for Bengali words and for numbers
   like 192.168; a label could have hidden where a link goes. All are in the plan.
3. **Simpler than the roadmap said:** no change to the database's schema, no filter panel, no chips. Five label colours instead of eight, none of them red, yellow or green, which mean something in this app.
4. **The order changed:** export and import (M3b) now come after the keys (M5b) and VirusTotal (M6), because your brief names those two and both can change what an export holds. Until then a library can't be moved off a phone with Android 8 to 11.
   You can turn this back (Q16).

**How it was verified:**
- The planned queries and the new Undo ran on this project's own Room in a throwaway copy, since removed: today's faults reproduced, the fix brings everything back, 10,000 items are listed in 13 to 20 ms (here, not on a phone).
- Colours measured for normal and for red- and green-weak sight. A first, softer set failed: blue and purple looked the same.
- The mock was opened and compared with the app's screenshots; its keys measure 40 dp. A small colour mark looked like a plus sign and was redrawn.
- SQLite's, Android's and the W3C's pages were read; quotes and links are in the review. Every relative link in the documents resolves (script check).
- M4b's CI and emulator runs, still running when its entry was written, ended green.

**Not verified:** the gate wasn't run, as you asked; no app code changed. The queries haven't run on an Android 8 phone's older SQLite; the plan has that as a test on the emulator. Nothing ran on a phone. The review has the same author as the plan.

**What to test on your phone:** nothing new; the [short list](docs/next-steps.md#the-short-phone-list) is still open. If you like, look at the mock and say what to change before it is built.

## 2026-12-24 — M4b: forms for QR codes, and M3 to M8 reviewed

**Request:** critically analyse the roadmap and the next steps, plan step by step, build, keep the look consistent (pixel art but sleek, buttons and pills not too
big), verify carefully and align docs and handoff (owner, 2026-12-24). [Plan and what came of it](docs/superpowers/plans/2026-12-24-m4b-qr-forms.md) · [screens](docs/design/ui-build-plan.md) §8 ·
[mock](docs/design/mockups/qr-forms.png) · [review of M3 to M8](docs/reviews/2026-12-24-plan-review-m3-m8.md).

**What changed**

1. **Make, QR code** has a folded line, **Kind**: link or text, as before, or a form for **Wi-Fi, a contact, an email, a phone number or a text message**. The code follows the typing; Done folds the form to one line.
2. **Wi-Fi asks for name and password only.** WPA, WPA2 and WPA3 are written the same way, so there is no question about security. The password shows only when you tap Show. A network without one says "no password" before you print the code.
3. **Every form keeps what you typed** when you look at another kind, and when Android ends the app.
4. **Numbers and addresses are tidied:** spaces, invisible marks and Bengali or Arabic digits in numbers, `mailto:` and `<…>` around addresses, a missing `https://`.
5. **An older fault fixed on every screen:** the keyboard could cover the lower part of a screen. Now everything can be scrolled above it.
6. **Contacts** are always written with the name line their format requires, also when there is only a company.
7. **Roadmap:** the Library comes in two parts, **M3a** folders, tags, labels and search, then **M3b** export and import. Found on the way: Undo would lose an item's tags, and fail when its folder is gone.
   Neither can happen yet; it is M3a's first task. New question: Q20, favourites.

**How it was verified:**
- Gate on the last code commit: **1,150 Gradle tests, 0 failures** (`core/url` 287, `core/ui` 142, `core/payload` 104, `feature/generator` 103, `feature/scanner` 70, `app` 69, `core/designsystem` 57,
  `core/network` 53, `feature/shortener` 50, `feature/check` 50, `core/data` 47, `feature/library` 31, `core/database` 29, `feature/settings` 15, `core/qr` 14, `core/barcode` 12, `core/datastore` 11,
  `core/model` 6), 45 script tests, no lint issues, coverage above 90 % where required. CI and the emulators were still running on this code when this was written.
- Release APK arm64 3,750,856 bytes (was 3,728,904), universal 6,580,160. `check_apk.py` OK: no new permission, no new library.
- **A second reader:** what the forms write is read back by ZXing, which many scanner apps use, not only by our own parser. 2,000 rounds of random text in every field read back as the same fields.
- **Screenshots:** 38 new, 30 re-recorded, all opened beside the mock; every one that shows a whole code is scanned by the test. Keys 40 dp, Kind one line of 48 dp; with the form folded everything still fits a phone's height.
- **The whole app:** a Wi-Fi form from the first letter to the Library, with a trap for network traffic: no host contacted, no password in the Library.
- **Mutation checks:** 26 deliberate breakages caught. One got through at first and led to a new test; one other changes nothing a person could see.
- **Fresh read-only review:** nine findings, none high; eight fixed, one written into the screen plan. The worst: after turning the phone, the rest of a password would have been typed, readable, into the network's name.

**Not verified:** nothing ran on a phone, so neither has the keyboard's behaviour. Whether iPhones fill in the text of a text message code is disputed; it is on the list. The WPA3 rule comes from Android's code and two secondary sources, because
the Wi-Fi Alliance's document needs a login. Known and left: Android misreads a Wi-Fi name or password that ends with a backslash.

**What to test on your phone:**
1. Make, Kind, Wi-Fi: fill in your own network. Let another phone join with the code (an iPhone, too, if there is one).
2. While you type the password: does a password manager get in the way?
3. Contact: fill in all six fields. Can you reach the last one above the keyboard? Scan it with another phone: is every field in the right place?
4. Text message with a message: does the other phone open it with number and text?
5. Go through a form with Next and Done: does it stay open, and fold at the end? Turn the phone in between.
6. With TalkBack: the kinds, and the password's Show.

## 2026-12-24 — M4a: the QR maker

**Request:** finish the feature that was stopped midway: check the plan and the next steps, keep the look consistent (pixel art but sleek, buttons and
pills not too big) and verify the work carefully (owner, 2026-12-24). [Plan and what came of it](docs/superpowers/plans/2026-12-24-m4a-qr-maker.md) ·
[screens](docs/design/ui-build-plan.md) §7 · [mock](docs/design/mockups/qr-maker.png).

**What changed**

1. **Make** has two words, **QR code** and **Short link**; each keeps what you typed. Type or paste a link or any text and the code is there at once, also for
   Bengali, Arabic and emoji. It is made on the phone; nothing is sent.
2. **Links are cleaned first,** with Put back. Careful and dangerous links say so above the code, and a link taken out of a redirect says which one.
3. **Three looks:** Classic, Candy and Tiles. The last one is remembered.
4. **Share, Save picture, Full screen:** a sharp PNG of at least 1,024 pixels, or the code in white from edge to edge, bright, for someone next to you.
5. **"Make QR code"** is a quiet word on every result except product codes and links that can run code. A Wi-Fi or contact code is made again exactly as
   it was scanned. Back returns to where you came from.
6. **Save to Library** when you want to. Made codes are rows of their own ("QR code · Wi-Fi") and are never cleared with the scans.

**How it was verified:**
- Gate on the last code commit: **1,088 Gradle tests, 0 failures** (`core/url` 287, `core/ui` 140, `core/payload` 99, `feature/scanner` 70, `app` 67, `core/designsystem` 57,
  `core/network` 53, `feature/shortener` 50, `feature/check` 50, `feature/generator` 50, `core/data` 47, `feature/library` 31, `core/database` 29,
  `feature/settings` 15, `core/qr` 14, `core/barcode` 12, `core/datastore` 11, `core/model` 6), 45 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,728,904 bytes (was 3,667,160), universal 6,558,208. `check_apk.py` OK: no new permission. One new library: ZXing core 3.6.0, Apache-2.0.
- **Emulators, Android 8 and 17:** the app's own scanner reads every look (run on `897b03c`; the scanner and the drawing haven't changed since).
- **Every screenshot with a whole code is scanned by the test.** 44 new screenshots, 121 re-recorded, all opened: light, dark, wallpaper colours, Android 8, double
  font size, small phone, tablet, landscape. The buttons are the ones the app had (40 dp); the marker of the two words is 32 dp high, like that of the tabs.
- **The whole app:** make, keep, open, delete, Undo, with a trap for network traffic: no host contacted.
- **Mutation checks** for the last three steps: 16 deliberate breakages, all caught.
- **Fresh read-only review:** nine findings, none critical; seven fixed. The worst: a scanned Wi-Fi code handed to Make showed its password for a moment.
- Found by the tests on the way: a quick tap on Save after choosing a look saved the old look.

**Not verified:** nothing ran on a phone. How well other phones read the looks, the brightness in Full screen, and sharing to real apps are on the list below.
The emulator image with 16 KB pages wasn't run. Known and left: "Saved to Library" stays on the Make screen after you delete the code in the Library.

**What to test on your phone:**
1. Make: type a link, then scan the code on the screen with another phone's camera app. Each look once.
2. The same in poor light, and with the phone in dark mode. Which look fails first?
3. A text in Bengali or with an emoji: does the other phone show it right? Does typing a long text stutter?
4. Full screen: does it get bright, stay on, and go back to normal after Close?
5. Share to a chat app: is the preview there, and does the received picture scan?
6. Save picture, then find it in Files. Print it if you can, and scan the paper.
7. Scan your own Wi-Fi code, Make QR code, and let another phone join with the new one.
8. Save to Library, open it there, swipe it away, Undo.
9. Type something in QR code, look at Short link, come back: is the text still there?
10. With TalkBack: the two words, the code, the three looks.

## 2026-12-24 — The QR maker planned (M4a), and M4 to M8 reviewed

**Request:** critically analyse the roadmap and the next steps, plan step by step how to proceed and what to build, align the docs and handoff, and keep
the look consistent: pixel art but sleek, buttons and pills not too big (owner, 2026-12-24).
[Review](docs/reviews/2026-12-24-plan-review-m4-m8.md) · [mock](docs/design/mockups/qr-maker.png) ·
[screen plan](docs/design/ui-build-plan.md) §7 · [build plan](docs/superpowers/plans/2026-12-24-m4a-qr-maker.md).

**What changed** (documents, a drawing and a measuring script; no app code):
1. **M4 is split.** M4a is the QR maker of your brief: a link or any text, the code at once, three looks, Share, Save picture, Full screen, and "Make QR
   code" on every result. It is planned to the last word and test. M4b, the forms, comes after VirusTotal unless you say otherwise (Q19).
2. **Looks chosen by measuring, not by taste.** Two of the roadmap's ideas made codes scan worse: stepped small squares, and lighter colours. Classic,
   Candy and Tiles stay; the colour picker, the centre picture and the error-correction choice go.
3. **Found before building:** Bengali, Arabic, Japanese and emoji would have turned into `????`; a handed-over Wi-Fi code would have shown its password; Candy
   as first drawn failed in perfect pictures.
4. **A short phone list** in [next-steps.md](docs/next-steps.md): the 12 of the 36 open steps that could change what is built next.
5. **M3's notes gain two points:** an export will hold Wi-Fi passwords in plain text, and search can match one.

**How it was verified:**
- Gate on `de2aa87` before any change: **965 Gradle tests, 0 failures**, 38 script tests, no lint issues, `check_apk.py` OK, release APK sizes identical
  to the entry below. CI on the branch was green.
- **Looks:** 80 pictures per look and situation through a made-up camera, read by zxing-cpp 3.2.2 (the app's version) and OpenCV; 2,265 clean pictures of the three looks, all read by zxing-cpp;
  336 read by ZXing's own reader. The script is `tools/design/measure_qr_looks.py`; it takes about half a minute.
- **Encoder:** ZXing 3.5.4 and 3.6.0 made the same codes for 32 texts; the limits in the plan (667, 2,331 bytes) were tried out.
- The mock was opened and compared with the app's screenshots; its keys measure 40 dp, and its five QR codes were read back from the picture.
- Android's and ZXing's pages were read, not only found; quotes are in the plan's facts table. Every relative link in the documents resolves (script check).

**Not verified:** nothing ran on a phone. The made-up camera ranks the looks against each other; it doesn't show how a real phone reads them. The review has the same author as the plan.

**What to test on your phone:** the [short list](docs/next-steps.md#the-short-phone-list). Nothing new was built.

## 2026-12-23 — M5a: short links with spoo.me, is.gd, v.gd and TinyURL

**Request:** build M5a step by step, check the plan first, verify the implementation and the UI/UX logic critically, test it and update the
docs (owner, 2026-12-23). [Plan and what came of it](docs/superpowers/plans/2026-12-23-m5a-shortener.md) ·
[screens](docs/design/ui-build-plan.md) §6 · [mock](docs/design/mockups/shortener.png).

**What changed**

1. **Make** shortens links, no account needed: paste, tap "Shorten · sends to spoo.me", and the short link is there with Copy first. Four
   services; a custom ending where the service has one. The button always names who gets the link; the first time, a note says that short
   links are public and can't be deleted.
2. **What you see is what is sent.** Tracking parts are taken off first, each with Put back. Careful and dangerous links say so before you
   shorten them. Links that are already short, on your home network or not web links aren't sent at all.
3. **"Shorten"** is a quiet word under a link's buttons, in Check, after a scan and in the Library.
4. **Library:** short links say where they go ("to www.example.org"), open on their own card, and are never cleared with the scans. The same link
   again with the same service comes from the Library, without asking.
5. **Back** returns to the tab a link came from. Before, Library, See in Check, Back opened the camera.
6. **Linky** on empty screens is now as small as in the mock you approved. Settings has the same margins as Check on tablets.
7. **Phone builds:** one download of about 19 MB, and new builds install over old ones.
8. **Two old faults fixed:** a trace could visit a page twice when it answered "try again at once"; a setting that couldn't be stored (full phone)
   stopped the app.

**How it was verified:**
- Gate on `1be8dee`, and again for the one module changed after it (`fd40a44`): **965 Gradle tests, 0 failures** (`core/url` 287, `core/ui` 101, `core/payload` 99,
  `feature/scanner` 70, `app` 60, `core/designsystem` 57, `core/network` 53, `feature/shortener` 50, `feature/check` 50, `core/data` 39,
  `core/database` 29, `feature/library` 27, `feature/settings` 15, `core/barcode` 12, `core/datastore` 10, `core/model` 6), 38 script tests,
  no lint issues, coverage above 90 % where required.
- Release APK arm64 3,667,160 bytes (was 3,599,368), universal 6,496,464. `check_apk.py` OK: no new permission, no new library.
- **The whole app against a made-up internet:** nothing is contacted before you agree, then only `spoo.me`, once, with exactly the link shown;
  then Library, delete, Undo, and the same link again without a request.
- **Every service** with answers built from its documentation: errors, limits, login pages, other hosts, huge and broken answers, lost
  connections. No test talks to a real service.
- **Mutation checks:** 54 deliberate breakages, all caught. Four went unnoticed at first and got better tests.
- **Fresh read-only review:** eight findings, no serious ones, all fixed test-first. One of them I had first dismissed, and a CI run proved the reviewer right. My
  own re-reading found one more. An
  intermittent test failure was traced to a real fault (about 1 request in 1,000 failed) and fixed.
- **Screenshots:** 62 new, 39 re-recorded; all opened: light, dark, wallpaper colours, Android 8, double font size, small phone, tablet. The buttons
  measure 40 dp, as in the mock. Found and fixed that way: in big fonts a link's domain was broken up.

**Not verified:** nothing ran on a phone, and no real service was asked. Two assumptions wait for your test: that TinyURL's old address still
answers in plain text, and that anyone can see the clicks of a spoo.me link made without an account.

**What to test on your phone:**
1. Install the new build ([how](docs/next-steps.md), step 6b).
2. Make: paste a harmless link and shorten it once with each of the four services. Open each short link. TinyURL shows a countdown
   page, v.gd a preview.
3. On spoo.me's website, without signing in, look up the statistics of your link. Can you see its clicks?
4. A custom ending; then the same ending for another link: "That ending isn't available."
5. The same link with the same service again: "You made this one before." It also works in flight mode.
6. Flight mode and a new link: "We couldn't reach…". Through Orbot, if you use it: does TinyURL refuse?
7. A link with `?utm_source=test`: it is taken off. Put it back, shorten, open: the part is there.
8. Check a link, tap Shorten, then Back: you are in Check again. The same from the Library and after a scan.
9. Library: the short link says where it goes. Swipe it away, Undo, tap it.
10. Leave the app while it says "Sending to…", come back: the link is there and in the Library.
11. With TalkBack: the service rows, the ending field ("Ending, after is.gd/") and a problem line.

## 2026-12-23 — The shortener planned (M5a), and M5a to M8 reviewed

**Request:** critically analyse the roadmap and the next steps, plan step by step how to proceed, align the docs and handoff, and keep
the look consistent: pixel art but sleek, buttons and pills not too big (owner, 2026-12-23).
[Review](docs/reviews/2026-12-23-plan-review-m5a-m8.md) · [mock](docs/design/mockups/shortener.png) ·
[screen plan](docs/design/ui-build-plan.md) §6 · [build plan](docs/superpowers/plans/2026-12-23-m5a-shortener.md).

**What changed** (documents and a drawing only, no app code):
1. **The order stays:** M5a is next. It is now planned to the last word and test.
2. **M5a is smaller:** four services and a custom ending. Own spoo.me server, expiry, password and click limit move to M5b (Q18).
3. **Found before building:** a saved short link would have shown as "spoo.me" and "Can't tell yet" in the Library; campaign links
   would have lost their parts silently; Back from Check after the Library opens the camera. All three are in the plan.
4. **Size check on the app's own screenshots:** every button is 40 dp and none is stretched. One thing is too big: Linky on empty
   screens, twice the size of the approved mock. Fixed in M5a's first step.
5. **Roadmap corrected:** M6 needs M5b's key store; M3's scrolling check goes to the phone; "Shorten" in the text menu joins M7.
6. **Phone builds:** M5a starts by making new builds install over old ones, so saved scans survive, with a small download.

**How it was verified:**
- Gate on `b5ea57f` before any change: **836 Gradle tests, 0 failures**, 38 script tests, no lint issues, `check_apk.py` OK, APK sizes
  identical to the entry below. CI and the emulator workflow were green on the branch.
- spoo.me, is.gd, v.gd and TinyURL's notice read again on their own pages; nothing was sent to their create addresses.
- The mock was opened and compared with the app's screenshots; its buttons measure 40 dp.
- Every relative link in the documents resolves (script check).

**Not verified:** nothing ran on a phone. The live services are untried. TinyURL's terms page is empty without scripts. The review has the
same author as the plan.

**What to test on your phone:** nothing new; the M2b and M1c lists below are still open.

## 2026-12-23 — M2b: the scanner, results for every kind of code, the Library list and Settings

**Request:** build M2b: a step-by-step plan, critical analysis against the documentation, in-depth testing, an intuitive flow
in the pixel art and minimal look, clean code, fast and light on the battery (owner, 2026-12-23).
[Plan and what came of it](docs/superpowers/plans/2026-12-23-m2b-scanner-screen.md) · [mock](docs/design/mockups/scanner.png).

**What changed**

1. **Scan** reads QR codes and barcodes with the camera: light, 1×/2× and pinch zoom, tap to focus. A code that was just
   closed doesn't pop up again while it is still in view.
2. **Scan a picture** works everywhere, also when the camera is refused, busy or missing. A picture with several codes
   lets you pick.
3. **Results for ten kinds of code:** links get the Check screen's card, buttons and reasons; Wi-Fi, contact, email, phone,
   text message, place, event, product and text get their own card and main button. Other apps open with a filled-in form;
   nothing is called, sent or connected by itself. Passwords are hidden until you tap Show.
4. **Trace** on a result opens Check with the trace running; Back returns to the scanner.
5. **Library** lists everything saved, by day. Tap to open, swipe to delete, with Undo.
6. **Settings:** save scans automatically, how long to keep them, clear history, wallpaper colours, licences.
7. **Battery:** the camera only runs while you look at it, at most 10 pictures a second are read, and only the part inside the
   frame.
8. **An old crash fixed:** a link check that failed at once stopped the app on the Check screen; now it says "Careful".

**How it was verified:**
- Gate on `f176ee9` (app code unchanged since), also green in CI: **836 Gradle tests, 0 failures** (`core/url` 286,
  `core/payload` 99, `core/ui` 90, `feature/scanner` 70, `core/designsystem` 57, `app` 53, `feature/check` 47, `core/database` 29, `core/data` 25,
  `core/network` 24, `feature/library` 20, `feature/settings` 15, `core/barcode` 12, `core/datastore` 7, `core/model` 2),
  38 script tests, no lint issues, coverage above 90 % where required.
- Release APK arm64 3,599,368 bytes (was 2,816,497: CameraX and the licence texts), universal 6,428,672. `check_apk.py` OK:
  the only new permission is the camera.
- **On the CI emulator** (Android 8): the camera starts, frames reach the reader, it is let go when the screen is left, and it
  starts again; pictures are read through Android with the real reader (Android 8 and 17). The emulator's camera shows a
  made-up pattern, so no real code was read by a camera. On the Android 17 image a test that shows a window crashes the
  emulator itself, so the camera test doesn't run there.
- **Mutation checks:** 57 deliberate breakages of the new rules. Two went unnoticed at first and got a test, checked again.
- **Fresh read-only review** of the whole diff: eight findings, all fixed. My own re-reading found six more, one of them that
  "Connect" would have done nothing on a phone.
- Screenshots: every state, card and screen opened and looked at, in light, dark, blue wallpaper colours, Android 8, double
  font size, landscape and tablet.

**Not verified:** nothing ran on a phone. Untested there: reading real codes, speed, battery, light, focus, zoom, vibration,
the camera picture itself, Android's permission question, the buttons that open other apps, and Undo by hand.

**What to test on your phone:**
1. First start: Scan explains itself; tap Allow camera. The camera shows, upright and not stretched.
2. Scan a QR code, a small or dense one, one on a screen, and a barcode on a product. Is it quick? Does the phone tick?
3. In the camera's top left corner is a number, the milliseconds per read. Tell me the usual one and the highest.
4. Close a result with the code still in view: it stays closed. Point away and back: it opens again.
5. Light and 2×; pinch; tap to focus. Then go to the home screen and back: light off, 1×.
6. Look at another tab: Android's green camera dot goes out within a few seconds.
7. A Wi-Fi code of your own: Connect asks to save the network and joins it.
8. A contact, a place and an event: does the right app open, filled in?
9. Scan a picture from your gallery, and one with two codes.
10. A short link: Trace starts in Check; Back returns to the camera.
11. Library: swipe a row away, Undo, tap a row, delete in the sheet.
12. Settings: turn wallpaper colours off and on; turn saving off and scan: the result offers Save.
13. Refuse the camera (Android's settings): the Scan tab still lets you scan a picture.
14. Leave it scanning for five minutes and tell me whether the phone gets warm.

## 2026-12-23 — M1c: right answers, and a look of the app's own

**Request:** build M1c with the approved mock; analyse and plan it step by step; verify critically; check in depth that
the link-checking logic is correct and thorough (owner, 2026-12-23).
[Plan and what came of it](docs/superpowers/plans/2026-12-23-m1c-trust-identity.md).

**What changed**

*Link checking*
1. **"Can't tell yet"** for a short link, and for a trace that ends on a page hiding what comes next. Such a trace used
   to show the green "No warnings found".
2. **Every link in a text is checked,** the worst first, with a list to choose from. Links glued to other text are found.
3. **Lookalikes:** login-style words joined to a brand (`paypallogin.com`), copies in front of another site
   (`paypal-com.evil.com`), scam endings (`usps.com-track.top`), accents, names in other alphabets.
4. **Fewer false alarms:** `münchen.de`, Persian and Bengali links, brands' own country sites, `gitlab.gnome.org`, and
   routers at home ("Careful", no longer "Danger").
5. **More link wrappers and trackers removed** (Outlook, Slack, Threads, Bing, Proofpoint). A fake wrapper is judged
   as the site it really is.
6. **Tracing** asks again when a server refuses the first, lighter request, and notices script redirects, cookie walls
   and pages too long to read whole. It still never runs scripts.

*The app*

7. **The look:** pixel buttons at Material's size, Linky as a link in a chain with five faces, a pixel marker on the
   selected tab, one link on the card with the removed parts crossed out, and Cleaned and Where it goes on cards that fold.
8. **Tabs keep their state;** Back after sharing a link returns to the app it came from; typed text is saved.
9. **Clean link** (in the text-selection menu) changes only the links and leaves the text around them.
10. The start-up window follows dark mode.

**How it was verified:**
- Gate on `0ce4782` (code unchanged since): **670 Gradle tests, 0 failures** (`core/url` 285, `core/payload` 96,
  `feature/check` 62, `core/designsystem` 56, `app` 44, `core/ui` 40, `core/database` 28, `core/network` 24,
  `core/data` 16, `core/barcode` 11, `core/datastore` 6, `core/model` 2), 38 script tests, no lint issues, coverage
  above 90 % where required. Release APK arm64 2,816,497 bytes (was 2,854,009), universal 5,645,801; `check_apk.py` OK:
  no new permission.
- **Mutation checks:** 58 deliberate breakages of the new rules. Two went unnoticed at first and got a test. One stays:
  a guard in the link field against the order in which Android reports focus, which the test runner can't reproduce.
- **On real links** (old and new engine on the same lists, never opened): of 19,935 much-visited sites 22 are flagged,
  161 before; of 3,000 active https phishing links 425, 323 before. The rules were tuned on these lists, so expect
  somewhat less elsewhere ([details](docs/design/url-safety-engine.md#7-testing)).
- **Fresh read-only review** of the whole diff: ten findings, all confirmed in the code and fixed, each with a test
  except the rotation one (8 in the plan's table).
- Screenshots: 18 new, 36 re-recorded; light, dark, blue wallpaper colours, Android 8, double font size, tablet.

**Not verified:** nothing ran on a phone, so the look on a real screen, the start-up window, Back after a share, the share
after a rotation, TalkBack and tracing against live sites are untested. About 386 brand domains from M1a are still
unconfirmed one by one. An offline check still misses most phishing on new https sites (86 % in the list above): a green
"Looks okay" means nothing was found, not that a link is safe.

**What to test on your phone:**
1. Open the app in dark mode: no white flash at the start.
2. Compare the Check screen with the [mock](docs/design/mockups/identity.png): button size, Linky, the folding cards.
3. Change your wallpaper: buttons, tab marker and Linky take its colours.
4. Paste a short link: "Can't tell yet". Trace it: the list shows each step and where it ends.
5. Paste a message with two or three links: a list appears; tap each.
6. Paste `http://192.168.1.1`: "Careful", and no trace is offered.
7. With a result on screen, go to Library and back: the result is still there. Rotate: still there.
8. Share a link from another app, then press Back: you return to that app. Share a second one: it replaces the first.
9. In a notes app select a sentence with a tracking link, choose Clean link: only the link changes.
10. Tap Put back on a removed part: it is no longer crossed out, and Open uses it.
11. With TalkBack on, listen to a reason and to a crossed-out part ("Warning: …", "removed: …").

## 2026-12-23 — Review of the app and the plan: M1c added, new order, scraping allowed

**Request:** critically analyse the app (structure, correctness, UI/UX, pixel-art identity) and the plan against
the original brief; scraping is now allowed; update docs and handoff to the better plan (owner, 2026-12-23).
Full review: [docs/reviews/2026-12-23-app-and-plan-review.md](docs/reviews/2026-12-23-app-and-plan-review.md).

**What changed** (documents only, no app code):
1. **Eleven wrong behaviours found**, listed with the input that shows each. The worst: a trace that ends on a
   shortener's own page shows the green "No warnings found". They are **not fixed yet**.
2. **New next milestone, M1c, trust and identity:** those fixes, and a look of the app's own: Linky as a link in
   a chain, and pixel keys at Material's size for what you press ([mock](docs/design/mockups/identity.png),
   revised the same day to the owner's notes).
3. **New order:** M1c, M2b scanner, M5a shortener without keys, M4 QR maker, M3 library, M5b keys and SmartLnks,
   M6, M7, M8. M2b gains delete and a first Settings screen.
4. **Scraping allowed** (ADR-0006 amended). It changes TinyURL (usable without a key) and SmartLnks (an in-app
   page, if a phone test passes). Kept: never get around a human check, never pose as another program.
5. Fixed drift: the repository is public, not private (Q12 closed). Three new questions: Q15 look, Q16
   order, Q17 SmartLnks.

**How it was verified:**
- Gate on `770ae87` before any change: **565 tests, 0 failures**, 38 script tests, no lint issues, APK sizes
  identical to the entry below, `check_apk.py` OK.
- A1–A9 and A11 reproduced by throwaway tests in a separate worktree, since removed; A10 and A12–A17 read in
  the code, some also visible in the goldens.
- Provider pages read live: spoo.me, is.gd, SmartLnks (also its page source), TinyURL's blog.
- The mock was rendered and looked at; its text contrast was calculated.
- Every relative link in the documents resolves (script check).

**Not verified:** nothing ran on a phone. The dark start-up flash (A14) and cookie redirects (A16) are
inferences. T.LY's pages refused reading. SmartLnks without an account, and its human check inside the app, are
untested.

**What to test on your phone:** the short list in [next-steps.md](docs/next-steps.md), step 6b, before M2b.

## 2026-12-22 — M2a: scan engine and storage

**Request:** proceed with M2a planning and implementation: a step-by-step plan, research in official
documentation, clean structure, extensive backend tests, and the saved scans never in Android's cloud
backup (owner, 2026-12-22). M2a has no screen; the scanner's UI/UX section comes first in M2b.

**What changed:**
1. **Saved scans stay off cloud backup.** The library database is excluded from cloud backup on every
   Android version; a phone-to-phone transfer on Android 12+ still carries it. On Android 8–11 one rule
   set covers both, so it stays out of both (`requireFlags` would need include-only rules; data-model.md §5).
2. **The native barcode reader is in the app.** zxing-cpp 3.2.2 behind `BarcodeDecoder`
   (`:core:barcode`), with camera and picture settings. The release APK carries its library from now on.
3. **Scanned text becomes typed content** (`:core:payload`, pure JVM): links, Wi-Fi, contacts (MECARD,
   BIZCARD, vCard 2.1–4.0), events, email, phone, SMS, location, product codes (check digit, UPC-E to
   UPC-A) and text, plus writers for the QR maker in M4. Anything unreadable stays plain text.
4. **The library database, schema v1 in full** (`:core:database`, Room 3 on the platform SQLite):
   items, folders, tags, search. A repeated scan is counted, not duplicated; "keep history" deletes
   only scans you haven't kept (favourite, folder, tag, title, note or colour label).
5. **One call for the scanner** (`:core:data`): `ProcessScannedCode` reads the code, checks a link
   offline (also a link inside plain text), and saves it when "Save scans automatically" is on
   (default on; "Keep history" default forever).
6. **Reason wording moved to `:core:ui`**, so a scan's warnings will read exactly like the Check screen's.
7. **CI emulator workflow** (`emulator.yml`): decodes 12 sample pictures with the real reader and
   creates the schema on the phone's own SQLite; API 37.2 on pushes that touch these modules (about 12
   runner minutes), all three images (API 26, 37.2, 37.2 with 16 KB pages) when a commit message holds
   `[all images]`.

**How it was verified:**
- Gate on `700fdb4` (code unchanged since): **565 Gradle tests, 0 failures** (`core/url` 221,
  `core/payload` 96, `core/designsystem` 55, `feature/check` 45, `app` 36, `core/ui` 30,
  `core/database` 28, `core/network` 20, `core/data` 15, `core/barcode` 11, `core/datastore` 6,
  `core/model` 2) and **38 script tests**; ktlint, detekt and lint clean (no lint issues). Line coverage:
  `:core:payload` 97.9 %, `:core:url` 97.7 %, `:core:network` 95.1 % (gate 90 %).
- Mutation checks (each change made by hand, the named test failed, change reverted): payload 31 of 31,
  `check_apk.py` 5 of 5, decoder mapping 5 of 5, database and scan pipeline 17 of 17, backup rules
  7 of 7. Property tests: 5,000 hostile inputs never throw; writers round-trip.
- Release APKs: arm64 **2,854,009** bytes (M1b: 1,937,499), universal **5,683,313** (2,033,371);
  armeabi-v7a 2,658,819, x86 2,980,735, x86_64 2,962,290. `check_apk.py`: every native library stored,
  at a 16 KB offset, ELF segments 16 KB-aligned (20 in the universal APK); `zipalign -c -P 16` agrees.
- Release build **reproducible** with the native library: `scripts/repro_check.sh` on `2948e78`
  (669752629b54…, two clean builds identical; later commits changed tests, workflow and one mapping
  function).
- Emulator (GitHub-hosted, results read through the API): on **API 26 and API 37.2** all 5
  instrumented tests pass (12 samples decoded with camera and picture settings, the second code in a
  two-code picture found, no text read as binary; the schema created and searched on the platform
  SQLite). The **16 KB-page image** boots with 16 KB pages, but its own graphics service crashes and
  takes Android down before our tests install, with either renderer tried; that job no longer fails the
  workflow. Getting the workflow working took about 100 billed runner minutes.
- Measured surprises, now pinned by tests: in FTS4 `"gru"*` is not a prefix search, `"gru*"` is;
  zxing-cpp reports UPC-A as EAN-13 with a leading 0, now shown as UPC-A.
- Fresh read-only review of the M2a code: no high or medium findings; 4 low. Fixed: a 400-digit geo
  number tripped the safety net; codes of thousands of empty fields scanned quadratically; the
  emulator path filter. Left for M4: phone numbers and links in written vCards are TEXT-escaped.

**Not verified:**
- Nothing ran on a phone. Camera decoding, decode time and battery are M2b phone tests.
- No test ran on a 16 KB-page system (the emulator image crashes on its own); 16 KB readiness rests on
  `check_apk.py` and `zipalign -c -P 16`.
- The two decoder settings (rotation, inversion, how hard to look) are first guesses until M2b.
- Expiry runs only when something calls it; M2b calls it when the app opens.
- Cloud backup and phone-to-phone transfer themselves were not exercised; a script test reads the rules.

**What to test on your phone:**
1. Install the new APK over the old one. Expected: it opens as before, and Check works as before
   (the database is created only when a scan is saved, from M2b).
2. If you have a phone with 16 KB pages (Android 15+ developer option "Boot with 16 KB page size" on
   Pixel 8 and later): turn it on and open the app. Expected: it opens; no "not 16 KB compatible" notice.

## 2026-12-22 — Saved scans never go into cloud backup

**Request:** the owner answered decisions-log Q13: "Never in Android cloud backup" (2026-12-22).

**What changed** (documentation only): the decision is recorded in the decisions log, data-model.md
§5 (exact backup-rule change for M2a), PR-5 in 03-requirements.md, the roadmap's M2a item, next-steps,
the handoff and the plan review. On Android 12+ a direct phone-to-phone transfer still carries the
library; on Android 8–11 the same rule file covers both, so there it is left out of transfers too
(the M2a plan checks whether that can be avoided). Export stays the way to move a library.

**How it was verified:** every relative Markdown link resolves (script check). No code changed.

**Not verified:** the rules themselves are written and tested in M2a.

**What to test on your phone:** nothing new.

## 2026-12-22 — Plan review of M2 to M8: M2 split, database brought forward

**Request:** critically analyse the current plan and next steps like a software developer, against
the code and online documentation, and update the docs and handoff to the better plan (owner,
2026-12-22). Full review: [docs/reviews/2026-12-22-plan-review-m2-m8.md](docs/reviews/2026-12-22-plan-review-m2-m8.md).

**What changed** (documentation only, no code):
1. **M2 is split into M2a and M2b.** M2a (no new screen, adds `:core:data` for the scan repository): a native-library spike, the reason wording
   moved to `:core:ui`, a new pure `:core:payload` module (read and build Wi-Fi, contact, event and
   other payloads, shared with the QR maker), the zxing-cpp decoder with a CI emulator job, and the
   **library database**, moved from M3 because scans are saved automatically from the first scanner
   build. M2b: the scanner screen on top. M3 becomes the library screen on the same schema.
2. **Exit checks anyone here can prove:** the low-end-device benchmark and the ZXing-Java comparison
   are replaced by emulator decoding of sample images plus a debug-only decode time you read on your
   phone.
3. **Concrete native-library checks:** keep zxing-cpp's already-stripped `.so` as shipped (F-Droid
   reports stripping as a cause of non-reproducible builds), check 16 KB alignment in `check_apk.py`,
   run one emulator pass with 16 KB pages.
4. **Scanner details found missing:** a re-scan rule so closing the result sheet doesn't reopen it;
   `uses-feature … required="false"` so phones and tablets without a camera can still install the app;
   "Trace redirects" from a scan opens the Check screen.
5. **Three choices for you, each with a default that work follows meanwhile** (decisions log):
   Q12 make the repository public now or at M8; Q13 cloud backup of saved scans (they can hold Wi-Fi
   passwords; proposed: only when end-to-end encrypted); Q14 one universal APK or one per ABI for
   F-Droid (proposed: universal).
6. Fixed drift: the roadmap's table was cut in two; folder names were unique across the whole library
   (now per parent); rule-update conditions disagreed between docs; CLAUDE.md and testing.md named one
   coverage gate where the build has two (`:core:url`, `:core:network`); the privacy rule PR-5 said the
   library stays on the device while backups would include it; "Binary Eye uses our zxing-cpp artifact"
   (it uses its own JitPack build; F-Droid accepts ours from Maven Central); the readiness table was
   from before M0; handoff state, reading list, sources, sandbox limits and three new lessons.

**How it was verified:**
- Before any change, the gate ran on `b359f75`: **411 tests, 0 failures** (`core/url` 221,
  `core/designsystem` 55, `feature/check` 52, `app` 35, `core/ui` 23, `core/network` 20,
  `core/datastore` 3, `core/model` 2); no lint issues; release APKs arm64 1,937,499 bytes, universal
  2,033,371, identical to the previous entry; `check_apk.py` OK; script tests OK. Line coverage from
  `koverXmlReport`: `:core:url` 97.7 %, `:core:network` 95.1 % (the 2026-12-21 entry gave 97.9 % for
  `:core:url`; the difference may be the method, it is above the 90 % gate either way).
- Claims checked at the source, each page or file read, not just a search snippet: the zxing-cpp
  wrapper's build files and the published AAR (`readelf`, `file`, POM), Binary Eye's build files and
  its F-Droid recipe, F-Droid's Inclusion Policy and Reproducible Builds pages, `<uses-feature>` and
  Auto Backup on developer.android.com, GitHub's runner and billing docs, Google Maven and Maven Central
  metadata, Google's system-image list. Sources are listed in the review.
- Every relative Markdown link in the repository resolves (script check, 0 broken).
- A fresh read-only reviewer read the changed documents against the code: 10 points, each checked,
  all fixed or moved to the M2a plan to confirm (list in the review). Two code comments changed with
  them (manifest, `app/build.gradle.kts`); after that, lint and the release build passed again and the
  release APKs kept the sizes given above to the byte.

**Not verified:**
- No code changed, so nothing new ran on a phone or emulator.
- Three plan points are inferences marked to confirm in their milestone's plan: whether F-Droid's
  per-ABI builds could match our universal APK (Q14), the unique index for root folders, and the
  Android 14 change to `startActivityAndCollapse` (the reference pages didn't load here).
- The CI run for `b359f75` shows *cancelled* after 3 minutes; the run before it passed and nothing in
  the code changed. This change's push runs CI again.
- Same author as the plan, so the review is not independent.

**What to test on your phone:** nothing new; this change is documentation only. The M1b list (entry
of 2026-12-20) is still open:
1. Share a link to URL Toolbox from a browser and from a chat app.
2. Select text with a link and use Check link and Clean link, in an editable and a read-only field.
3. Set URL Toolbox as the default browser and tap a link in another app.
4. Tap Open: it should go to your real browser, with and without Custom Tabs support.
5. Trace a few harmless short links you made yourself, on mobile data and with Orbot on.
6. Turn on TalkBack and move over the verdict card; try "Read full link".
7. Check that the first-trace note looks right and only shows once.

## 2026-12-21 — M1b completion check and public phishing samples

**Request:** add 20 links from a public phishing feed and check the app flags each one; verify that
everything the M1b plan needed is done; bring the handoff and other docs up to date for a new session
(owner, 2026-12-20).

**What changed:**
1. `phishing_public.tsv`: 20 real phishing links, text only, never opened, each with the warnings it
   must get; a new `CorpusTest` case checks them. Source: Phishing.Database (MIT licence, notice in
   the file). OpenPhish was not used: its terms forbid giving its data to anyone else.
2. `telegra.ph` (Telegram's own publishing site) is now one of Telegram's official domains; it was
   flagged as a typosquat. Found by the feed run.
3. A test for the screen plan's "No browser found" state and its Copy action, the one state with none.
4. [Completion check](docs/reviews/2026-12-21-m1b-completion-check.md): every plan task, screen state
   and roadmap exit item held against the code and tests by name. Plan checkboxes ticked, with the two
   decisions that changed during the build noted.
5. Handoff: new-session prompt points at M2, state table, known gaps, reading list and repository map
   cover M1b's modules, two testing recipes, the data-terms lesson. Roadmap, next-steps, docs index and
   url-safety-engine.md updated.

**What the feed run showed** [measured]: on a random 2,000 of 60,664 active phishing links, 88 % got
caution or danger, but mostly for plain HTTP; 28 % for a host or lookalike reason. Of the 266 https
links, 88 % looked okay: an offline check can't see phishing on fresh, unrelated domains. That is the
gap VirusTotal (M6) and tracing fill; the screen never says "safe" from the offline check alone.

**How it was verified:**
- The new corpus test fails if any row's expected warning is changed (checked); the Telegraph test
  failed before the fix.
- The no-browser test fails if the message or its Copy action is removed (2 of 2 mutants killed).
- The plan's named mutations for Tasks 1 and 4 re-run on today's code: 5 of 5 killed.
- The gate passed on 2026-12-21: **411 tests, 0 failures** (`core/url` 221, `core/designsystem` 55,
  `feature/check` 52, `app` 35, `core/ui` 23, `core/network` 20, `core/datastore` 3, `core/model` 2);
  lint clean in `app`, `feature/check`, `core/ui`, `core/designsystem`; `:core:url` coverage 97.9 %;
  release APKs arm64 1,937,499 bytes, universal 2,033,371; `check_apk.py` OK (INTERNET only, plus
  androidx's own receiver permission); script tests OK.

**Not verified:** the same as the M1b entry (no phone, no live shorteners). The 20 samples were
chosen to cover each warning kind, so they show the checks work on real links, not how many real
phishing links are caught; the measurement above answers that.

**What to test on your phone:** the M1b list below; nothing new.

## 2026-12-20 — M1b: the Check screen and the redirect tracer

**Request:** start M1b with the order swapped as recommended (Check screen planned first), evaluate
the requirements against online docs, test the backend extensively, and plan the UI step by step in
the design language before building (owner, 2026-12-20). Plan:
[M1b plan](docs/superpowers/plans/2026-12-20-m1b-check-screen-tracer.md); screen plan and as-built
notes: [ui-build-plan.md §4](docs/design/ui-build-plan.md).

**What changed:**
1. **Check screen** (`:feature:check`): paste or type, and the verdict updates as you type (150 ms
   pause, offline). Verdict card with Linky, the link with its registrable domain in bold and hidden
   characters shown as tokens, reasons worded for the link each was found on, the cleaned parts with
   Put back, and Open / Copy / Share. Open goes to the real browser, never back to URL Toolbox.
2. **Redirect tracer** (`:core:url/trace`, `:core:network`): runs only after a tap on Trace and, the
   first time, a note naming the host. HEAD first, GET only when needed (64 KB at most), no cookies,
   no Referer, refuses private addresses, follows header and page refreshes as browsers do, 10 steps
   and 20 s at most. Every hop is checked offline, so a lookalike in the middle of a chain is caught.
3. **Entry points:** share text to URL Toolbox, "Open with" for web links, and two text-selection
   actions: Check link and Clean link (which replaces the selection with the cleaned link in an
   editable field). No new permission.
4. **Shared pieces:** `:core:ui` (link text that keeps the domain on one line, verdict card),
   `:core:datastore` (the one-time tracer note), Linky in four moods and three verdict glyphs.
5. **Independent review fixes** ([review](docs/reviews/2026-12-20-m1b-code-review.md)): a page that
   could freeze the app for 37 s now parses in milliseconds; traces run off the main thread; a proxy
   set up by name (Orbot on localhost) works; a clean destination no longer hides a warning about the
   link as found; Trace uses the link as typed and runs once per tap; clearer "No answer" and
   not-found wording.

New copy for you to read: "Apps, not browsers, open links like this." (non-web links); lookalike
reasons name the brand by its address ("Looks like paypal.com"); "We couldn't find that site. Check
your connection, or the name may not exist."; "No answer" for a hop that never replied; the first-use
tracer note and the proxy note (ui-build-plan.md §4.6).

**How it was verified:**
- The gate passed on 2026-12-20 (ktlint, detekt, lint, tests, debug and release builds, Roborazzi,
  Kover): **409 tests, 0 failures** (`core/url` 220, `core/designsystem` 55, `feature/check` 51,
  `app` 35, `core/ui` 23, `core/network` 20, `core/datastore` 3, `core/model` 2), plus the 126 corpus
  rows checked one by one and the script tests.
- Lint: no issues in `app`, `feature/check`, `core/ui`, `core/designsystem`.
- `:core:url` line coverage 97.9 % (gate 90 %).
- Mutation checks: every mutant killed in each rule class built or fixed (art 3, Linky 3, link
  display 8, link text and card 6, view model 8 + 5, entry rules 7, presentation 3, proxy 3).
- Release APKs: arm64 1,937,491 bytes, universal 2,033,363 (M1a: arm64 1,165,042; budget 8 MB).
  `check_apk.py`: no dependency-info block; permissions INTERNET plus androidx's own
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- Screenshots opened and looked at: Check screen in 9 states, light and dark, plus API 26 without
  dynamic colour, font scale 2.0, tablet width and the tracer note; verdict cards; Linky.
- A fresh read-only reviewer read the whole M1b diff: 12 findings, 11 fixed with tests first, 3 parts
  accepted with reasons.

**Not verified:**
- Nothing ran on a phone or emulator (none here): intents, the browser hand-off, Custom Tabs,
  TalkBack and the first-trace dialog are on the list below.
- No live shortener was traced: the sandbox blocks most shortener hosts; MockWebServer covers each
  hop outcome.
- Roadmap exit item still open: the offline corpus has 61 made-up deceptive links, not yet 20
  samples from public phishing lists.

**What to test on your phone:**
1. Share a link from a browser and from a chat app to URL Toolbox.
2. Select text with a link and use Check link and Clean link, in a field you can edit and in one you
   can't.
3. Set URL Toolbox as the default browser and tap a link in another app.
4. Tap Open: it should go to your real browser, with and without a browser that supports Custom Tabs.
   With several browsers and none chosen, the chooser may also offer a site's own app.
5. Trace a few harmless short links you made yourself, once on mobile data and once with Orbot on.
6. Turn on TalkBack and move over the verdict card; try "Read full link".
7. Check that the first-trace note looks right and only shows once.

## 2026-12-20 — Plan review of M1b to M8

**Request:** check that the plan is correct, complete and the best one, against the requirements and
online docs (owner, 2026-12-20). Full review:
[docs/reviews/2026-12-20-plan-review-m1b-m8.md](docs/reviews/2026-12-20-plan-review-m1b-m8.md).

**What changed** (plan documents only):
1. Tracer: an https→http downgrade is now "be careful", not "danger"; every way a hop can end
   (certificate errors, 4xx/5xx, rate limits, bot checks, timeouts, broken redirects) has a defined
   result; one 20 s budget for the whole trace.
2. The best verdict is shown as "No warnings found", never "Safe".
3. M1b now creates `:core:ui` and `:core:datastore`, which the Check screen needs and the scanner reuses.
4. M1b's exit test uses public phishing samples offline instead of visiting live phishing links.
5. Proposed, waiting on the owner: build VirusTotal (M7) before the integrations (M6).

**How it was verified:** five claims checked against primary sources online (Android 17
local-network permission, VirusTotal limits, zxing-cpp version, browser role, https→http redirects in
practice); each source page was read, not just its search snippet. All Markdown links resolve.

**Not verified:** the proxy and spoo.me points are marked to confirm in the M1b plan. Same author as
the plan, so this is not an independent review.

**What to test on your phone:** nothing; documentation only.

## 2026-12-20 — Handoff for new sessions and a docs consistency pass

**Request:** check the requirements and every doc, make sure a new session can learn the project,
its structure, how to research online docs, build cleanly and test in depth, and give it a
well-structured start prompt (owner, 2026-12-20).

**What changed:**
1. New [docs/handoff.md](docs/handoff.md): a prompt to paste into a new session, the project on one
   page, a tiered reading list by area, a repository map, how to research features in primary
   sources (with starting points for M1b–M8 and the sandbox's blocked hosts), clean-code rules with
   examples from the code, testing recipes (test-first, mutation loop, property and corpus tests,
   screenshots), lessons learned, and how the owner likes to work.
2. CLAUDE.md, docs/README.md and CONTRIBUTING.md point new sessions to the handoff first.
3. Stale facts fixed: next-steps.md status, first step and execution approach; README status (M1a
   built); architecture.md's CI line (now the full gate); ui-build-plan.md's milestone numbers for
   VirusTotal and settings; testing.md notes that `check_apk.py` needs build-tools on `PATH`.

**How it was verified:** every relative link and heading anchor in the Markdown files resolves
(script check, 0 broken). Each concrete claim in the handoff was checked against the code or build
files: versions, file paths, the `Analyzer` interface, the corpus location, test helpers, signing
tools in release.yml, Gradle memory settings.

**Not verified:** no fresh session has started from the handoff yet; the first one will show what it
misses.

**What to test on your phone:** nothing; documentation only.

## 2026-12-20 — M1a review fixes: link engine and release workflow

**Request:** finish undone work and verify carefully (owner, 2026-12-20); a fresh reviewer per
milestone (CLAUDE.md definition of done). Findings and what was done with each:
[docs/reviews/2026-12-20-m0-m1a-code-review.md](docs/reviews/2026-12-20-m0-m1a-code-review.md).

**What changed:**
1. Percent-decoding kept characters outside the Basic Multilingual Plane intact (they became `??`, which
   could end a host early and make a link to evil.com look like paypal.com).
2. Redirect targets are decoded only as far as the redirector does, so a second layer of encoding can't
   hide a user-info trick. A redirect whose target isn't a web link now says so (be careful).
3. The engine never throws: a failure inside a check gives "be careful, the check stopped early".
4. The length finding no longer appears twice; more reserved addresses and local names count as private.
5. Release workflow: no shared Gradle cache in the job that signs, and no token left in `.git/config`.

**How it was verified:**
- 12 new tests written first and seen failing for the expected reason; then all pass. `:core:url`
  **138 tests**, whole gate **194 JVM tests**, 0 failures; script tests 17; **line coverage 97.9 %**.
- Property test: 2,000 hostile inputs (any code points, link-like text, hosts with up to 3,000 labels)
  never throw. A host with 4,000 labels is checked in under a second.
- Mutations by hand: each of the 11 new address rules removed in turn (all caught, after adding an IPv6
  multicast case), and the destination character check removed (caught).
- Corpus unchanged: 61 of 61 deceptive links flagged, 0 of 65 honest links danger.
- Gate passes locally; `check_apk.py` OK (permissions: INTERNET only). `cache-disabled` checked against
  the pinned setup-gradle `action.yml`.

**Not verified:** the release workflow change hasn't run on GitHub yet (it runs on pull requests and
tags). No input was found that makes the bundled rules overflow the stack, so the StackOverflowError
branch has no test of its own. Punycode labels that fail IDNA2003 still only get a punycode caution.

**What to test on your phone:** nothing new to see yet; M1b adds the Check screen.

## 2026-12-20 — M1a: offline link engine

**Request:** continue the build step by step with extensive backend tests (owner, 2026-12-20).

**What changed** (engine only; the Check screen that shows it comes in M1b):
1. Finds links in any text, including scheme-less domains and other schemes, and parses them safely.
2. Removes tracking parameters with the ClearURLs rules (206 providers) and unwraps redirect links,
   keeping the rest of the link exactly as written.
3. Flags plain http, user-info tricks, IP and private addresses (including hex/octal forms), odd
   ports, punycode, mixed scripts, hidden characters, encoding tricks, long links and shorteners.
4. Flags lookalikes of 203 brands: look-alike characters, typos, the name on other domains or in a
   subdomain. Rule choices from the corpus are in url-safety-engine.md §3.1.
5. Gives one verdict (danger, be careful, looks okay) with findings ordered most serious first.

**How it was verified:**
- `:core:url` 127 tests, `:core:model` 2; 216 URL cases across the analyser and brand tests;
  a 1,000-case property test that cleaning a cleaned link changes nothing. **Line coverage 97.9 %**
  (Kover gate 90 %). Script tests: 17.
- Corpus: **61 of 61** synthetic deceptive links are caution or danger with their expected findings;
  **0 of 65** real honest links are danger, **3 of 65** are caution, each documented (one plain-http
  test site, two international names).
- Speed on the build machine: start-up under 300 ms; a typical tracked link in under 10 ms (median).
- Mutations tried by hand after each part (cleaning 5, structural 9, brands 9, verdicts 6): all caught,
  after adding boundary cases where one first survived.
- Gate passes locally; CI runs `koverVerify` from this change.

**Not verified:** behaviour and speed on a phone; the engine isn't on screen yet, so there's nothing
to tap. Known gap: brand names under four letters (dhl, ups) aren't checked for lookalikes.

**What to test on your phone:** nothing new to see yet; M1b adds the Check screen.

## 2026-12-20 — M0 foundation: build, design system, navigation shell, CI

**Request:** build the app step by step after planning the UI first, with extensive tests, following
the owner's design language (CLAUDE.md, *Owner's standing instruction for building*).

**What changed:**
1. The app opens to a four-tab frame (Scan, Check, Make, Library) with Settings in each screen's top bar.
   Phones get a bottom bar, windows 600 dp and wider get a rail. Every tool screen says "Coming soon".
2. Pixel theme: Material You colours on Android 12+, otherwise a Bubblegum-based fallback; Pixelify Sans
   headlines, JetBrains Mono for links, stepped-corner shape, six pixel icons, placeholder launcher icon.
3. Release builds are shrunk, unsigned, split per ABI and free of the dependency block F-Droid rejects.
4. CI: lint, tests, screenshot checks, APK checks, a reproducibility check, and a release workflow that
   signs outside Gradle and runs F-Droid's signature-copy check (dry run on pull requests).
5. Docs: [UI/UX build plan](docs/design/ui-build-plan.md) written before the UI, store metadata,
   CONTRIBUTING.md, build instructions.

**How it was verified:**
- Gate (`ktlintCheck detekt lint test assembleDebug assembleRelease verifyRoborazziDebug`): passes.
  **54 JVM tests** (`:core:designsystem` 36, `:app` 18), 0 failures; **13 script tests**; **0 lint issues**.
- Screenshot goldens, each opened and looked at: 6 design-system (light, dark, API 26 fallback, font
  scale 2.0, stepped card, icons) and 4 shell (phone light, phone dark, font scale 2.0, tablet rail).
- Mutations tried by hand: step rounding, small-size fallback, corner order, pixel-run length and the
  icon character check; all caught (the last after strengthening its test).
- Contrast measured: verdict ink 9.07 / 12.16 / 4.76 : 1 on Mint / Lemon / Cherry.
- `check_apk.py`: every release APK OK (INTERNET plus androidx's own signature permission only).
- Reproducible: two clean builds of the same commit gave the same SHA-256.
- Signing dry run: `apksigcopier compare` passes with apksigner from build-tools 34.0.0 and v1 off;
  fails with 36.0.0, so release.yml pins 34.0.0.
- APK sizes (release, unsigned): arm64-v8a 1,165,042 bytes; universal 1,214,603 bytes.

- GitHub CI (commit c61b76c): all three jobs pass, `tests=54 failures=0`, reproducible build confirmed
  on the runner too.

**Not verified:** anything on a real device (no emulator in the sandbox). The release workflow's dry
run hasn't run on GitHub yet: it starts on a pull request that touches it, or by hand once it is on
`main`; its steps were run locally instead.

**What to test on your phone** (install the debug APK from the CI run's `apks-<commit>` artifact):
1. Open the app: Scan is selected, the screen says "Coming soon", the bar sits above the gesture area.
2. Tap Check, Make, Library: each shows its own title. Press Back: you return to Scan; Back again leaves.
3. Tap the gear: Settings opens; Back returns to the tab you were on.
4. Rotate, or open on a tablet or unfolded phone: a side rail replaces the bottom bar; nothing is cut off.
5. Change wallpaper (Android 12+): the bar and highlights pick up its colours.
6. Dark mode on: colours switch and text stays readable.
7. Settings > Display > font size at the largest: tab labels and titles still fit.
8. Android 13+ themed icons on: the launcher icon shows the chain links in your theme colour.
9. Android 16+: swipe back slowly from Settings; you see the predictive-back preview of the tab.
