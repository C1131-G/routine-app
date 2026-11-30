# CI speed audit

Audited 30 November 2026. The baseline uses every available Actions run: 83 workflow runs and 121 jobs from 29–30 November. Queue time is job `started_at - created_at`; setup ends when the first project check or UI capture starts; run time is the remainder. Values below are seconds at p50 / p95. Early failures are included, so successful `main` runs are also shown.

## Baseline

| Job | Queue | Setup | Run | Total |
| --- | ---: | ---: | ---: | ---: |
| Android checks, all 63 jobs | 2 / 2 | 32 / 42 | 294 / 406 | 323 / 445 |
| Android checks, successful `main` jobs (31) | — | — | — | 390 / 484 |
| UI measurements, all 58 jobs | 2 / 3 | 21 / 29 | 222 / 273 | 247 / 297 |
| UI measurements, successful jobs (37) | — | — | — | 272 / 305 |

The largest bucket is run time. In successful `main` Android jobs, the combined format/lint/test/build step took 113 / 159 seconds, emulator tests 155 / 174 seconds, and release packaging 66 / 81 seconds. UI capture took 222 / 254 seconds in successful jobs. The last successful Android run recorded 23.9 seconds for `ktlintCheck`, 69.4 for `lintDebug` (including compilation), 5.1 for unit tests, and 18.3 for `assembleDebug`.

## Coverage and findings ledger

All 13 areas in the audit-ci-speed skill were checked. Android is the only app, so TypeScript, ESLint, Prettier, Vitest, and affected-package selectors do not apply. One old PR run is insufficient to measure current PR cache hit rate or PR p95; those are **UNVERIFIABLE** until fresh PR runs exist. Evidence paths below are repository relative.

| # | Area | Status | Evidence and impact | Fix and verification | Before → after |
| --- | --- | --- | --- | --- | --- |
| 1 | Queue time | Green | Jobs wait 2 / 2 seconds (Android) and 2 / 3 seconds (UI). No `needs` chain exists. Fourteen overlapping same-branch run pairs used about 25 older-run minutes, mostly on `main`. | Keep all `main` runs for the full-suite rule. Consider PR-only stale-run cancellation when PR activity grows. | 2 / 2 and 2 / 3 seconds → pending |
| 2 | Setup time | Yellow | `android.yml:14-31` takes 32 / 42 seconds. `ui-audit.yml:41-53` takes 21 / 29 seconds. Latest pnpm and Gradle caches hit; pnpm install rounded to 0 seconds. | Make UI audit Gradle cache read-only; compare cache writes, post-step time, and setup on fresh runs. | Android 32 / 42; UI 21 / 29 → pending |
| 3 | Lint check | Red | `apps/android/package.json:7` runs Android `lintDebug`; last successful run took 69.4 seconds including compilation, above 5-second skill budget. Oxlint cannot check Kotlin or Android resources. | Reuse one Gradle invocation for all checks, then measure lint task and whole step. Keep Android lint. | 69.4 seconds → pending |
| 4 | Type check | Green | Kotlin compilation is exercised by lint/build in `apps/android/app/build.gradle.kts`; no TypeScript files or standalone TS type checker exist. | Retain compilation in the full check. | Not applicable |
| 5 | Format check | Yellow | `apps/android/package.json:9` runs `ktlintCheck`, 23.9 seconds in the last success. Oxfmt does not support Kotlin. | Include ktlint in the combined Gradle invocation; measure again. | 23.9 seconds → pending |
| 6 | Install tool and scripts | Yellow | `package.json:11` starts four Gradle wrappers serially; `apps/android/package.json:6-10` names the tasks. Dependency install is already below one second with a warm cache. | Benchmark one Gradle call with the same four tasks. No Bun switch is supported by measured install time. | Combined check 113 / 159 seconds → pending |
| 7 | Test speed | Red | `android.yml:48-54` emulator step takes 155 / 174 seconds in successful `main` jobs. Eight offline tests run; the manual UI test intentionally skips outside its manual workflow. | Profile emulator startup and test time. Keep the complete test set; verify any speed change with real CI. | 155 / 174 seconds → pending |
| 8 | Parallel jobs | Red | `android.yml:32-94` serializes the combined check, emulator, then signed release. Successful `main` jobs take 390 / 484 seconds total. | Test independent standard-runner jobs for emulator and release while preserving all checks; compare wall time and runner minutes. | 390 / 484 seconds → pending |
| 9 | Affected-only runs | UNVERIFIABLE | One Android package and only one old PR run. `android.yml:3-6` already runs the full suite on every PR and `main` push. An unproven path filter could hide a real failure. | Keep unconditional full checks. Reconsider only with PR history and a deliberate hidden-change red test. | No safe selector established |
| 10 | Pre-push check | Yellow | No configured hook. Gradle format alone took 23.9 seconds, above the 9-second local budget. | Do not add a slow hook; benchmark a changed-file check before proposing one. | No hook → pending |
| 11 | Job time limit | Yellow | Neither workflow sets `timeout-minutes`; Android p95 is 445 seconds and max 546, UI p95 is 297 and max 437. | Set a measured cap after the speed changes, then verify normal runs stay below it. | Default 6-hour job cap → pending |
| 12 | No hidden failures | Yellow | No retries or `continue-on-error`. `android.yml:63` and `ui-audit.yml:84` ignore absent test reports. `main` has no ruleset or branch protection, so a direct push arrives before checks pass. No nightly full run exists. | Warn on absent optional reports and add nightly full checks. Required pre-merge checks need repository settings; keep the gap explicit. | Optional report ignored; no nightly → pending |
| 13 | Free minutes | Red | Repo is public and uses standard `ubuntu-latest` runners, so billed runner time is $0. The 26-hour history consumed about 616 rounded job minutes. Gradle cache has 241 entries and about 10.99 GB, above the 10 GB Free cache allowance; UI audit has four cache-writing matrix jobs (`ui-audit.yml:53`). | Make manual UI cache read-only; measure cache size after expiry and new runs. | 10.99 GB / 241 entries → pending |

## Decisions needed

- GitHub reports no branch protection or rulesets for `main`. Configuring required checks is a repository-setting change and may depend on the account's available settings. Until then, a successful PR check is advisory; each `main` push runs the full suite afterward.
- The available history spans only 26 hours. It supports 616 observed rounded job minutes in November, but no credible monthly run-rate projection or PR p95.

## Fix groups

1. Reuse one Gradle invocation for the existing format, lint, unit test, and debug-build tasks (`package.json` and `apps/android/package.json`).
2. Stop four manual UI jobs from writing duplicate Gradle caches (`ui-audit.yml`).
3. Improve full-suite scheduling and diagnostics without skipping tests (`android.yml`, `ui-audit.yml`).
4. Investigate emulator and independent-job structure only with real-run evidence; keep any experiment that reduces wall time without hiding failures.

## Totals

Before: Android successful `main` wall time 390 / 484 seconds at p50 / p95; UI successful-job time 272 / 305 seconds. Observed November runner use is about 616 rounded Linux job minutes across the available 26-hour history. Standard runner billing is $0 for this public repo; a monthly projection is not supported by the short history. After: pending fresh CI measurements.
