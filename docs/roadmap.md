# Routine roadmap

The product interview established this order: sign-in and offline daily planning with a night review; build and leave habits; books, streaks, and a weekly review; then polish, export, deletion, and a signed release. Implementation split the first group into two phases.

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Single-account sign-in, offline Room storage, Supabase sync, device lock | Complete |
| 2 | Dated tasks, time and repeat schedules, night review, next-day plan | Complete |
| 3 | Build and leave habits, cues, schedules, daily check-ins, editable history | Complete |
| 4 | Book reading records, streaks, weekly review | Complete |
| 5 | Polish, export and deletion, signed release | Complete |

The Android phone smoke check is tracked separately from these implementation phases, as requested.

The Library and book reading feature from Phase 4 was removed in version 0.5.3. The upgrade removes its local and Supabase tables. Weekly reviews remain.
