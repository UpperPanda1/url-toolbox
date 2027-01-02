# What comes next? The roadmap and the features, 2027-01-02

**Asked:** analyse the next steps critically; do we have the features we need, can they be improved; which further link and scanning features are worth having in one place; plan step by step; keep the look one, pixel art but sleek, buttons and pills not too big; align docs and handoff; no gate now (owner, 2027-01-02).

**Result:** all five features of the brief are built, and nothing in them is broken. But two of them are weaker than they could be, and both gaps were measured:

1. **Check can't see the most common kind of scam link.** Of 3,000 real https phishing links, 86 of 100 got no warning when we last measured ([engine, §7](../design/url-safety-engine.md)). Many of these sites have one thing in common that we don't look at: they are only days or weeks old. The registers of the internet tell anyone when a site began, free and without a key.
2. **Scan reads many everyday codes and doesn't say what they are.** Payments, packages, eSIMs, boarding passes and login keys show as raw text. One of these is a **fault**: the key behind somebody's login codes is saved by itself, in plain sight.

Both become milestones, **[M7c](../superpowers/plans/2027-01-02-m7c-site-age.md)** and **[M7d](../superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md)**, planned to the last word. No app code was changed today.

## 1. Findings

| # | Weight | Finding | Evidence | What changes |
|---|---|---|---|---|
| J1 | High | **A login key is treated like a shopping list.** The QR code a website shows to set up login codes (`otpauth://…`) holds the secret itself. We show it in full, save it by itself, show it in the Library's list, find it by search and export it without the sentence that warns about passwords. Our Wi-Fi passwords are hidden in all these places | [measured: `PayloadParser` gives `Text`, the engine "Looks okay"]; [code: `Payload.headline`, `WhyFound.saysOpenly`, `LibraryTransfer`] | Hidden, and saved only by a tap (M7d, Task 1) |
| J2 | High | **Nothing tells a new site from an old one.** | §2 | "Age of the site" on Check (M7c) |
| J3 | Med | **"Search the web" is offered for an eSIM code and a boarding pass.** One tap sends a secret, or a name with a booking number, to a search engine | [measured: both are one-line texts without a link]; [code: `Payload.search`] | Kinds of their own, without that word (M7d, Tasks 1 and 5) |
| J4 | Med | **A code can hold `tel:*21*…#`,** which forwards all calls to somebody else once it is dialled. We say "Phone number" and offer a filled "Dial". The trick itself is common, mostly by phone and text message; I found no report of it in a QR code. Android's own dialler only types such a code in, it doesn't run it | [measured]; [India's cybercrime centre, by way of the press](https://www.outlookmoney.com/news/kotak-amcs-nilesh-shah-flags-fake-courier-scam-heres-how-the-ussd-call-forwarding-fraud-works); [code: AOSP `DialpadFragment`, `digitsFilledByIntent`] | A warning, and "Dial anyway" (M7d, Task 2) |
| J5 | Med | **Packages are changing their codes.** By the end of 2027 tills are to read QR codes that hold the product's number, its use-by date and batch. We show `(01)09506000134352(17)271231…` as text, and the web form as any link | [GS1's plan, by way of NACS](https://www.convenience.org/stay-current/News/2026/October/5/Setting-Up-for-Sunrise-2027); [measured with zxing-cpp 3.2.2] | Number, dates, batch in words (M7d, Task 3) |
| J6 | Med | **A payment code shows as eleven lines of raw text.** Who gets how much is what matters before paying, because stickers with false codes are an old trick | [measured]; [EPC069-12](https://en.wikipedia.org/wiki/EPC_QR_code) | To, account, amount (M7d, Task 4) |
| J7 | Low | **The comparison with other apps was out of date.** Binary Eye 2.0.0 is out. New in it: boarding passes, bills, medicines, product data, more payments, eSIMs, smart-home codes, login keys | [verified: its CHANGELOG and source] | [Research](../research/01-competitive-analysis.md) corrected |

## 2. How old is the site? Measured

Registers answer by RDAP, the open standard that replaced WHOIS. Each top-level domain has its own server; the list of them is public (IANA, CC0), 592 servers, 7 KB compressed. Asked from this sandbox on 2027-01-02, names only, no link was opened:

| | Well-known sites | https phishing links |
|---|---|---|
| Sites with a register that can be asked | 76 of 100 (40,753 sites) | **94 of 100** (2,798 sites) |
| Of 200 picked at random: gave a date | 140 | 51 |
| No longer registered | 0 | **113** |
| Refused or unreachable | 8 | 17 |
| Without a register to ask | 52 | 19 |
| Younger than 30 days | **0 of 140** | 0 of 51 |
| Younger than 180 days | 28 of 140 | 15 of 51 |
| Time for an answer, middle and slow | 0.1 s and 0.7 s | the same |

**What this doesn't show.** The phishing list is made of links that were reported a while ago, so its sites are old *by now*; most are gone already. The list of well-known sites is a month behind, so it can't hold a site younger than that: "0 of 140" says little about honest new sites. Two numbers from outside fill the gap:

- Of 1.16 million sites made for attacks and seen from January to May 2026, 30 of 100 were noticed within a week of their registration and half within 60 days ([Mashood and Nabeel, 2026, §III-B](https://arxiv.org/abs/2606.11111), a preprint).
- Another study puts the middle at 16 days ([Lim and others, 2025](https://arxiv.org/abs/2502.09549)).

**So:** under 30 days is "Careful", never more by itself. Under six months is said, without a verdict. An old site never makes a link better, because old sites get broken into. This is the cheapest thing we can add that sees what the offline check can't; VirusTotal, the other one, needs an account and keeps the link.

Gaps: the registers of .de, .io, .co, .ru, .it, .es, .jp, .eu, .us, .ch and .at aren't on the public list; the card doesn't show for them. Those of .br, .xyz and .icu refused this sandbox; a phone may fare better, which only a phone can tell.

## 3. Everything considered

| Idea | Value | Verdict |
|---|---|---|
| Age of the site | Sees the scams that look fine today | **M7c** |
| Login keys, eSIM, service codes | One is a fault, two are risks | **M7d**, first |
| Packages, payments, boarding passes | Everyday codes, read without a network | **M7d** |
| Several codes in a row, and copying them as a list | Good for books, stock, tickets. Touches the camera, which can't be tried here | **M7e**, after your first phone run |
| An old copy of a dead page, on web.archive.org | Small and useful; the site can't be reached from here to try it | Later list |
| Smart-home and "Easy Connect" Wi-Fi codes | Their own apps scan them; nothing for us to do with them | Later list |
| Being the scanner for other apps | For few people; touches the camera | Later list |
| A note on free hosts where anybody can publish (`pages.dev`) | Only 3 of 100 phishing links are on one [measured: 224 of 7,758] | No |
| Asking shops' or food databases about a product | More servers; "Search the web" does it | No, as before |
| Lists of bad sites, tracing by itself | Decided before (Q9, Q21) | No, as before |
| Forms for places and events, "open at once", "Shorten" in the menu of selected text, a widget | Unchanged since [the last review](2026-12-29-feature-complete-review.md) §3 | Later list |

## 4. The plan, critically

1. **The feature freeze of 2026-12-29 was too strict.** It was my proposal, for a good reason: more features make the first phone run longer. But it left J1 in, and you have asked for more since. Both new milestones pass the test that M7a and M7b passed: everything in them can be proven here, without a camera. What touches the camera (M7e) stays frozen until the phone run.
2. **Building now delays nothing.** F-Droid takes the request from 2027-06-19. 1.0 on GitHub waits for the phone run and the key, not for code.
3. **The cost:** about five more steps on the phone list, one more server the app can contact (only after a tap, and named), and a card more on Check.
4. **The phone run stays the one thing 1.0 waits for, and it doesn't have to wait for M7c or M7d.** Sixteen milestones haven't been on a phone (our documents said thirteen; M8a, M7a and M7b weren't counted). The ten first steps are the same whether it happens today or later.
5. **M7c before M7d,** because it strengthens what the app is named after. The fault J1 comes first within M7d. If you want the fault gone sooner, M7d's Task 1 can go ahead alone.

```
done ─▶ M7c age of the site ─▶ M7d codes that explain themselves ─▶ M8b release 1.0 ─▶ if wanted: M7e, M5c, M9
your first phone run: any day, from today; 1.0 waits for it
```

## 5. One look

Nothing new in kind, going by the rules in [ui-build-plan.md](../design/ui-build-plan.md) §6.6 and §6.9:

- The age is a `FoldCard` like "Where it goes", with one `Tonal` key of 40 dp and the host named above it.
- Every new code uses the card that Wi-Fi and contacts have: icon, name, rows, hidden secrets with "Show". At most three keys, one filled. More are quiet words.
- Four new icons on the same 16 × 16 grid: a card, a key, a SIM, a ticket.
- No pill, no colour of its own, no animation.

Mocks, drawn with the app's own parts: [age of the site](../design/mockups/site-age.png), [new kinds of codes](../design/mockups/code-kinds.png).

## 6. How this was checked, and what wasn't

- Read: the documents `handoff.md` names; the code of payloads, results, Check, tracer, scanners, library and export; Binary Eye's source (MIT, nothing copied); the pages linked above. Run in a throwaway copy: 26 codes through our parser and engine, GS1 codes through the scanner's own reader, about 370 questions to registers, the two mocks.
- CI was green on the last commit, `497768a`; the emulators and the release build's own run on `e040502`, which has the same app in it [measured: `gh api`].
- The gate didn't run, as asked; no app code changed.
- This review and the plans have the same author; nobody else has read them yet. The plans' module names, functions and dependencies were held against the code once more at the end.
- Not checked: anything on a phone. Other apps than Binary Eye weren't read again. J4 rests on press reports; J5's date is an industry plan, not a law. EPC069-12, the Swiss, EMV and boarding pass formats are to be read at their source when M7d is built: today their pages didn't load here or only in part.
