# URL Toolbox documentation

New to the project? Start with the [handoff](handoff.md): what to read in which order, how we research,
plan, build and test, and a prompt for starting a new session. Then [next steps](next-steps.md), the
[roadmap](roadmap.md) and the [decisions log](open-questions.md).

## Research
- [01 · Competitive analysis of F-Droid apps](research/01-competitive-analysis.md)
- [02 · Shortener services: APIs, auth and terms](research/02-shortener-services.md)
- [03 · Requirements: F-Droid, Android, privacy, third-party terms](research/03-requirements.md)
- [04 · Review of the assist repo's workflow](research/04-assist-repo-review.md)

## Design
- [Testing and verification](testing.md)
- [Architecture](design/architecture.md)
- [URL safety engine](design/url-safety-engine.md)
- [Data model and storage](design/data-model.md)
- [UI/UX design direction](design/ui-ux.md), with the mocks of the [identity](design/mockups/identity.png), the [scanner](design/mockups/scanner.png), the [shortener](design/mockups/shortener.png), the [QR maker](design/mockups/qr-maker.png), its [forms](design/mockups/qr-forms.png), the [Library](design/mockups/library.png), the [keys](design/mockups/services.png), [VirusTotal](design/mockups/virustotal.png), [export and import](design/mockups/export.png), the [age of a site](design/mockups/site-age.png) and [new kinds of codes](design/mockups/code-kinds.png)
- [UI/UX build plan](design/ui-build-plan.md): exact tokens, components, states and checks per milestone, written before each screen is built
- [Libraries and toolchain](design/libraries.md)

## Decisions
- [Architecture Decision Records](adr/README.md)

## Planning
- [Roadmap](roadmap.md)
- [Next steps](next-steps.md)
- [F-Droid checklist](fdroid-checklist.md): its rules, what is met, every step and who takes it; the [recipe](fdroid/io.github.upperpanda1.urltoolbox.yml) for them
- [Decisions log](open-questions.md)
- Implementation plans: [M0 foundation](superpowers/plans/2026-12-19-m0-foundation.md), [M1a URL engine core](superpowers/plans/2026-12-19-m1a-url-engine-core.md), [M1b Check screen and tracer](superpowers/plans/2026-12-20-m1b-check-screen-tracer.md), [M2a scan engine and storage](superpowers/plans/2026-12-22-m2a-scan-engine-storage.md), [M1c trust and identity](superpowers/plans/2026-12-23-m1c-trust-identity.md), [M2b scanner screen](superpowers/plans/2026-12-23-m2b-scanner-screen.md), [M5a shortener](superpowers/plans/2026-12-23-m5a-shortener.md), [M4a QR maker](superpowers/plans/2026-12-24-m4a-qr-maker.md), [M4b forms](superpowers/plans/2026-12-24-m4b-qr-forms.md), [M3a folders, tags, labels, search](superpowers/plans/2026-12-24-m3a-library.md), [M5b keys, T.LY and SmartLnks](superpowers/plans/2026-12-26-m5b-keys-smartlnks.md), [M6 VirusTotal](superpowers/plans/2026-12-26-m6-virustotal.md), [M3b export and import](superpowers/plans/2026-12-27-m3b-export-import.md), [M8a ready for the store](superpowers/plans/2026-12-28-m8a-ready-for-the-store.md), [M7a more ways in](superpowers/plans/2026-12-28-m7a-everyday-ways-in.md), [M7b a link kept, a barcode shown](superpowers/plans/2026-12-29-m7b-keep-and-show.md), [M7c age of the site](superpowers/plans/2027-01-02-m7c-site-age.md), [M7d codes that explain themselves](superpowers/plans/2027-01-02-m7d-codes-that-explain-themselves.md), [M7f old copies and lists](superpowers/plans/2027-01-02-m7f-old-copies-and-lists.md)
- [Plan review, 2026-12-19](reviews/2026-12-19-plan-review.md)
- [Code review of M0 and M1a, 2026-12-20](reviews/2026-12-20-m0-m1a-code-review.md)
- [Plan review of M1b–M8, 2026-12-20](reviews/2026-12-20-plan-review-m1b-m8.md)
- [Code review of M1b, 2026-12-20](reviews/2026-12-20-m1b-code-review.md)
- [M1b completion check, 2026-12-21](reviews/2026-12-21-m1b-completion-check.md)
- [Plan review of M2–M8, 2026-12-22](reviews/2026-12-22-plan-review-m2-m8.md)
- [App and plan review, 2026-12-23](reviews/2026-12-23-app-and-plan-review.md)
- [Plan review of M5a–M8, 2026-12-23](reviews/2026-12-23-plan-review-m5a-m8.md)
- [Plan review of M4–M8, 2026-12-24](reviews/2026-12-24-plan-review-m4-m8.md)
- [Plan review of M4b and M3–M8, 2026-12-24](reviews/2026-12-24-plan-review-m3-m8.md)
- [Plan review of M3a–M8, 2026-12-24](reviews/2026-12-24-plan-review-m3a-m8.md)
- [App review, 2026-12-26](reviews/2026-12-26-app-review.md)
- [Its fixes checked, and M5b to M8, 2026-12-26](reviews/2026-12-26-fixes-and-m5b-review.md)
- [The failed CI run, and the plan from M6 to 1.0, 2026-12-26](reviews/2026-12-26-plan-review-m6-m8.md)
- [The plan from export and import to 1.0, 2026-12-27](reviews/2026-12-27-plan-review-m3b-m8.md)
- [The plan of the release, 2026-12-28](reviews/2026-12-28-plan-review-m8.md)
- [The app checked again, and what makes it better, 2026-12-28](reviews/2026-12-28-app-and-roadmap-review.md)
- [Is the app feature complete? 2026-12-29](reviews/2026-12-29-feature-complete-review.md)
- [What comes next? 2027-01-02](reviews/2027-01-02-what-comes-next-review.md)

Project rules and the owner's requirements live in [CLAUDE.md](../CLAUDE.md).
