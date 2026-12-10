# routine-app

<img src="assets/routine-logo.svg" alt="Routine logo" width="96">

Native Android app built with Kotlin and Jetpack Compose. Turborepo runs the Gradle tasks from the repository root.

## Requirements

- Node.js and pnpm
- JDK 17
- Android Studio with Android SDK Platform 36 and SDK Build Tools

Android Studio usually configures the SDK automatically. For command-line builds, set `ANDROID_HOME` to the SDK directory or add `sdk.dir` to `apps/android/local.properties`.

## Get started

```sh
pnpm install
pnpm check
```

## Supabase setup

Routine uses a private Supabase project and a single account created in the Supabase dashboard. In **Authentication → Users**, add that account and confirm its email. The Android app only offers sign in; it has no signup or password reset flow.

Apply the SQL in `supabase/migrations` to the project with the Supabase CLI, or run the migration in the dashboard SQL editor. The `tasks` table enables row level security and restricts every operation to the signed-in user. Never place a service role key in the app.

Set these variables for the build:

```sh
ROUTINE_SUPABASE_URL=https://YOUR_PROJECT.supabase.co
ROUTINE_SUPABASE_PUBLISHABLE_KEY=YOUR_PUBLISHABLE_KEY
```

Use the project URL and publishable key from **Project Settings → API Keys**. These values are embedded in the APK; the publishable key is intended to be public. The app shows a setup message when either value is missing. Set both as GitHub Actions repository variables with the names above to produce a usable CI APK.

The app saves tasks in Room first and queues network-constrained WorkManager sync. It restores the signed-in session and asks for your fingerprint or phone screen lock once every 72 hours, opening without a lock in between. If the same item changed on this phone and in the cloud, the later edit wins without asking. A retry action appears if authentication is canceled or unavailable. Sign out is held while local edits are unsynced.

## Daily planning

Pick a date with Previous, Today, or Next. Add tasks with a local time and a repeat schedule (once, daily, weekdays, or weekly). Edit tasks to change their date, time, and schedule. In the evening, open Review this day and save a reason for every unfinished task. Finish review to save the daily note and prepare tomorrow's plan. The app opens yesterday's unfinished review when you return the next day. Completed repeats create a new task for the next scheduled day; unfinished one-time tasks carry forward. Reviews and task changes are saved on the phone before background sync.

Use the calendar to jump to a plan date and the clock to set or clear an optional task time. Habits and weekly reviews also offer calendar selection.

The Today screen keeps task entry short: type a title and add it to the selected day. Expand Date, time and repeat only when needed. The Habits list lets you record today's result directly; open Details to add a note or correct an older day. Progress shows a selectable four-week activity calendar for daily reviews and each active habit. Tap a day to inspect its result, or open the selected habit from there.

The Phase 2 SQL migration adds task planning fields and a private `daily_reviews` table. Android Room migrates the Phase 1 task database in place.

## Habits

The Habits tab tracks a behavior to build or leave. Each habit has a cue, start date, and selected weekdays. Check in explicitly as done or missed for a build habit, or stayed away or slipped for a leave habit. Optional notes record what helped or got in the way. Choose a previous day to add or correct a check-in; an unchecked day is left blank. Habits can be edited, archived, and restored without deleting their history. Changes are saved locally first and synced to Supabase in the background. The Phase 3 migration adds private `habits` and `habit_checkins` tables, while Android Room migrates existing Phase 2 data in place.

## Progress

The Progress tab shows current and best streaks for daily reviews and each active habit. Habit streaks count successful scheduled check-ins; a blank day never counts as success. An unchecked current day does not break yesterday's streak. The weekly review shows task completions, habit check-ins, daily reviews, and saved notes from that week. Save what worked and what to adjust next week; prior weeks remain editable.

The Library and book reading feature were removed in 0.5.3. Upgrading removes local book records, and the Supabase migration drops the book and reading tables. Weekly reviews remain available. JSON exports now use format version 2 and contain no book data.

The debug APK is written to `apps/android/app/build/outputs/apk/debug/`.

## Export, deletion, and release

Settings can export a JSON snapshot of all records on this phone, including changes waiting to sync. Choose the file location in Android's document picker and keep the file private. The export is for personal records; the app does not import it.

Settings can also delete all Routine records after you type `DELETE`. This removes current and older saved data from Supabase and this phone, then signs out. The sign-in account remains so it can be used again. Deletion needs an internet connection. Export first if you want to retain a copy.

Pushes to `main` run the Android checks and emulator tests, then build and verify a signed release APK. Download `routine-signed-release-apk` from the successful GitHub Actions run. Release signing uses the four `ROUTINE_RELEASE_*` repository secrets; never commit a keystore or password. The release key is stored locally at `D:\CIBI\Personal\Routine-release-key.jks`, and its password is stored in a Windows DPAPI-protected file at `D:\CIBI\Personal\Routine-release-password.dpapi`. Back up both files securely. The password file can only be decrypted by the Windows account that created it; losing the key prevents signing future updates with the same identity.

Open `apps/android` in Android Studio to run on an emulator or connected Android device. From the repository root, `pnpm --filter @task/android install:device` installs the debug build to a connected device.

## Quality checks

- `pnpm format`: apply ktlint formatting to app Kotlin source and its Gradle Kotlin script
- `pnpm format:check`: check Kotlin formatting
- `pnpm lint`: run Android Lint
- `pnpm test`: run local JUnit unit tests
- `pnpm build`: build the debug APK
- `pnpm check`: run all four checks in order

GitHub Actions runs `pnpm check` on pushes and pull requests, and uploads the debug APK when checks pass. The CI job installs Android SDK Platform 36 and Build Tools 35.0.0.
It also runs a device test on an Android emulator to confirm pending offline tasks survive closing and reopening the Room database.

## Layout

- `apps/android`: native Android project and Gradle wrapper
- `scripts/gradle.mjs`: cross-platform bridge from pnpm to Gradle
- `packages`: workspace for future shared packages

The app starts in `apps/android/app/src/main/java/com/cibi/task/MainActivity.kt`. Local and remote task storage is in the `data` package. The screens are in `ui`.
