# F-Droid: what it asks for, and what is left to do

**Date:** 2026-12-27, phase B done 2026-12-28 · **Status:** the app and its store entry are ready; what is missing is time in public, a signed release and the request.
Rules read on f-droid.org the same day. Evidence tags as in [testing.md §5](testing.md#5-evidence-tags).

## 1. The short version

1. **The app passes what a machine can check.** F-Droid's own scanner finds nothing wrong in the source or in the APKs, and a second computer built exactly the same APK as GitHub.
2. **F-Droid wants to see six months of development in public first.** Work began on 2026-12-19, so the request makes sense **from 2027-06-19**, or 2027-06-27 if a reviewer counts from the last day the repository was found private. Three exceptions are in §2.
3. **Visitors see an empty project today.** The repository is public, but `main` holds only the licence. Everything is on the working branch.
4. **1.0 doesn't have to wait.** It can come out on GitHub first. That also gathers the users that one of the exceptions asks for.

## 2. The six months

The [Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/) says: "The application should have been actively developed for at least 6 months in public, unless:"

| Exception, in its words | Does it fit? |
|---|---|
| "The application has been proven to have some users." | Not today: no release, no stars, no issues. Possible after 1.0 on GitHub. F-Droid gives no number |
| "The author has been maintaining other apps on F-Droid." | **Only you know** ([Q25](open-questions.md)). If yes, the request can go out as soon as 1.0 does |
| "The application is developed only for an event." | No |

It says "should", so a reviewer may decide otherwise. Asking early costs a refusal and their time; it isn't forbidden.

**Ways to reach people sooner:**

| Way | What it takes | Cost |
|---|---|---|
| **GitHub releases** (recommended) | Phases A to D below | People find it only through a link, and update by hand or with an app like Obtainium |
| Your own F-Droid repository | A small website with signed files; people add its address once | One more thing to look after, and a second key to keep safe |
| IzzyOnDroid | – | **Closed to this app.** Its [policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/) says "Vibe-coded apps will be rejected" and is "strongly opposed" to apps made "fully or in part" by AI tools |

**AI-written code and F-Droid:** the Inclusion Policy says nothing about it [verified 2026-12-27]. Reviewers will see it: every commit but the first carries the name Claude, and CLAUDE.md is in the repository. Say so plainly in the request. The policy also asks that the app "should be actively maintained", so they will want to know who answers questions and fixes faults: you.

## 3. Rule by rule

✓ met · ◐ partly · ✗ open

| F-Droid asks for | Now | How we know |
|---|---|---|
| Free licence, file in the repository | ✓ GPL-3.0 | `LICENSE`; the README says version 3 only (B6) |
| Public source, up to date | ◐ public, but `main` is empty | [measured: GitHub's API] |
| Six months in public | ✗ from 2027-06-19 | §2 |
| Only free libraries, from known sources | ✓ Google Maven and Maven Central only | [measured: F-Droid's scanner 2.4.6 on a clean copy: 0 problems] |
| No unfree code or extra signing block in the APK | ✓ | [measured: the same scanner on the universal and the arm64 APK: 0 problems] |
| Free build tools, a JDK they have | ✓ JDK 21, Gradle 9.9.4 | [verified: they list JDK 8, 11, 17, 21 and 25]; Gradle's version is on their list |
| Fonts, pictures and data under free licences | ✓ OFL, LGPL, Unicode, own drawings | [libraries.md](design/libraries.md), each with its licence file |
| No trackers, ads, or programs loaded later | ✓ | [ADR-0007](adr/0007-privacy-and-network-policy.md) |
| No borrowed service keys | ✓ people enter their own | [ADR-0006](adr/0006-shortener-provider-policy.md) |
| An app ID from an address you own | ✓ `io.github.upperpanda1.urltoolbox` | It can never change later |
| Version readable without running the build | ✓ found 1.0.0 and 1 | [measured: F-Droid's own reader] |
| Title up to 50 characters, short text up to 80, long one up to 4,000 | ✓ 11, 64, about 1,450 | [measured: `test_store_entry.py`, in the gate] |
| "What's new" per version, up to 500 characters | ✓ for version code 1, written for 1.0.0 | [measured: the same test] |
| Icon | ✓ 512 × 512 | [measured] |
| Pictures of the app | ✓ six | Made by a test from the app's own screens, so they can't get old. Their "Latest" page also wants at least one translation: optional, step B7 |
| A tag for each release, same as the version | ✗ no tag yet | `release.yml` checks that they match |
| A recipe in their format | ◐ [written](fdroid/io.github.upperpanda1.urltoolbox.yml), two values come with the release (§5) | [measured: `fdroid lint` and `fdroid rewritemeta` find nothing; a planted mistake is found] |
| Same APK when rebuilt (recommended, not required) | ✓ so far | [measured: commit `b242d95` built here and on GitHub, different computers, folders and numbers of parallel tasks, same SHA-256 `3c512113…`]. F-Droid's own machine hasn't tried it |
| "Useful to end users", "some unique value" | ✓ | [Comparison with other apps](research/01-competitive-analysis.md) |

**A label we may get:** *NonFreeNet* is for apps that promote or fully depend on a service that isn't free software. The app depends on none, but offers TinyURL, is.gd, v.gd, T.LY, SmartLnks and VirusTotal. The registers of domain names (M7c) are no service of a company's own but an open standard that registers have to offer. "Look for an old copy" only opens a page in the browser. A label doesn't keep an app out. Name the services in the request and leave the decision to the reviewer.

## 4. Step by step

**A. Now: start the clock properly**

- [ ] **A1 · You:** leave the repository public. It was private on some days in December; every such day can be held against the six months ([Q12](open-questions.md)).
- [ ] **A2 · You say yes, Claude does it:** bring the branch to `main`, so that visitors see the app and not only a licence. The pull request for it is the dry run of D4 at the same time.
- [ ] **A3 · You:** say whether you already look after an app on F-Droid ([Q25](open-questions.md)). It decides whether phase E is needed.
- [ ] **A4 · You, two minutes:** read [F-Droid's guide for contributors](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md), mainly for a rule on AI-written code. GitLab doesn't let Claude's reader open it, so this page can't rule one out.

**B. Get the store entry ready (M8a, Claude alone; done 2026-12-28)**

- [x] **B1** Newest ClearURLs rules, all link tests run again.
- [x] **B2** Accessibility: every recorded picture from Android 14 on checked by a program, on every push. How it sounds is on the [phone list](next-steps.md#the-short-phone-list), step 25.
- [x] **B3** Six pictures in `fastlane/metadata/android/en-US/images/phoneScreenshots/`, named `1.png`, `2.png` and so on: Check twice, a scan's result, Make, Library, a short link in the dark. Made by `StorePicturesTest`, looked at one by one.
- [x] **B4** Store text and "what's new" written for 1.0.0. The version code stays 1, so `1.txt` is the one that counts. F-Droid takes texts and pictures as they are **at the tag**, so later corrections show only with the next version.
- [x] **B5** `versionName` 1.0.0 in `app/build.gradle.kts`. The test build calls itself 1.0.0-test.
- [x] **B6** One sentence on the licence in the README: "GPL-3.0-only" as long as you don't choose "or later".
- [ ] **B7** Optional: the store text in a second language, Bangla for example, if you read it over.
- [x] **B8** The recipe of §5 with the values known so far; lint again.
- **Done when:** gate green, F-Droid's scanner at 0 problems, everything pushed.

**C. The first phone run (you)**

- [ ] **C1** The [short phone list](next-steps.md#the-short-phone-list). Then Claude fixes what it shows, each with a test.

**D. Release 1.0 on GitHub**

- [ ] **D1 · You:** make the release key on your own computer. Claude writes out the command; the key and its password never go into a chat, a commit or a document.
- [ ] **D2 · You:** two copies in two safe places. **Without the key nobody can ever update the app;** they would have to delete it and start over.
- [ ] **D3 · You:** store the key as three secrets on GitHub: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`.
- [ ] **D4 · Claude:** read the dry run of `release.yml`. It has never run on GitHub. The pull request of A2 starts it, because the version changed; it signs with a throw-away key and publishes nothing.
- [ ] **D5 · You decide:** one APK for all phones or one per processor ([Q14](open-questions.md); recommended: one, 6.8 MB), and whether to register with Google ([Q23](open-questions.md)).
- [ ] **D6 · You say yes:** tag `v1.0.0`. The workflow tests, builds, signs and publishes `url-toolbox-1.0.0.apk`.
- [ ] **D7 · You:** install that file on your phone. Export from the test build first, then import: the test build can't be updated to it.
- [ ] **D8 · Claude:** note the key's public fingerprint (`apksigner verify --print-certs`) for the recipe. It isn't secret.

**E. Until June (only if no exception fits)**

- [ ] **E1** Keep working in public: fixes, small releases, each with a tag and a "what's new".
- [ ] **E2 · You:** tell people about the app. Issues and questions from others are the proof of users that F-Droid can see. Answer them.
- [ ] **E3 · Claude:** read F-Droid's rules once more just before the request; the six months are proof that they change.

**F. The request to F-Droid** (from 2027-06-19, or earlier with an exception)

- [ ] **F1 · You:** an account on gitlab.com. No credit card needed: F-Droid's own machines do the checks.
- [ ] **F2 · You:** a public fork of [fdroiddata](https://gitlab.com/fdroid/fdroiddata), and in it a branch named `io.github.upperpanda1.urltoolbox`.
- [ ] **F3 · Claude prepares, you add:** the recipe as `metadata/io.github.upperpanda1.urltoolbox.yml`. No texts or pictures go there; F-Droid takes them from our repository.
- [ ] **F4** Wait for the checks on your fork. They build the app F-Droid's way and compare it with our signed file. If something is red, send Claude the text of the error.
- [ ] **F5 · You:** open the merge request, titled `New app: URL Toolbox`, with their template *App inclusion*. Claude drafts the text: what the app does, which services aren't free software, that the code was written with AI, that it can be rebuilt the same.
- [ ] **F6 · You:** answer the reviewer. There is no promised time; questions are normal.
- [ ] **F7** After it is accepted, the app usually appears one to two days later.

**G. After that, for each version**

- [ ] **G1** Raise `versionCode` and `versionName`, write `changelogs/<versionCode>.txt`, add the version to the [recipe](fdroid/io.github.upperpanda1.urltoolbox.yml) (a test compares them), set the tag. F-Droid finds it by itself, usually within a few days.
- [ ] **G2** If a version doesn't show up, look at F-Droid's build log first. A version whose rebuild differs is skipped, not published.

## 5. The recipe

[io.github.upperpanda1.urltoolbox.yml](fdroid/io.github.upperpanda1.urltoolbox.yml), checked with F-Droid's tools (fdroidserver 2.4.6). Two values are rows of zeros until the release: `commit`, the full 40-character commit of the tag, and `AllowedAPKSigningKeys`, the SHA-256 of your release certificate in lower case (D8). `test_store_entry.py` holds its version, title and file names against the app and `release.yml`. Which categories exist was read off their site; their list in the data repository has the last word.

- `output` is needed because our build makes five APKs and F-Droid has to know which one to compare.
- `Binaries` and `AllowedAPKSigningKeys` make F-Droid publish **our** signed file once its own build matches. So the app from GitHub and the one from F-Droid can update each other, and there is one key, yours. Changing to this later would force everybody to reinstall.

## 6. Not checked

- **A build on F-Droid's own machine.** It happens in F4. Open there: whether it has Android's platform 37.2, and the JDK it takes by default.
- **`baseline.prof`,** a file in our APK that F-Droid names as one that can differ between computers. It was the same on the two tried.
- **F-Droid's guide for contributors and the template's current text:** GitLab lets no automatic reader in. The points of F come from the quick start guide and from a recent request that shows the template.
- **How strictly reviewers take the six months.** No answer of theirs could be read.

## 7. Sources

Read 2026-12-27, some from a copy a day or so old:
[Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/) ·
[Quick start guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/) ·
[Build metadata](https://f-droid.org/docs/Build_Metadata_Reference/) ·
[Reproducible builds](https://f-droid.org/docs/Reproducible_Builds/) ·
[Texts and pictures](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/) ·
[Anti-features](https://f-droid.org/docs/Anti-Features/) ·
[Questions of developers](https://f-droid.org/docs/FAQ_-_App_Developers/) ·
[a recent request with the template](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/54224) ·
[IzzyOnDroid's policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/)
