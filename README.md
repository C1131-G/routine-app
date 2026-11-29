# routine-app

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

The debug APK is written to `apps/android/app/build/outputs/apk/debug/`.

Open `apps/android` in Android Studio to run on an emulator or connected Android device. From the repository root, `pnpm --filter @task/android install:device` installs the debug build to a connected device.

## Quality checks

- `pnpm format`: apply ktlint formatting to app Kotlin source and its Gradle Kotlin script
- `pnpm format:check`: check Kotlin formatting
- `pnpm lint`: run Android Lint
- `pnpm test`: run local JUnit unit tests (the starter has no product logic to test yet)
- `pnpm build`: build the debug APK
- `pnpm check`: run all four checks in order

GitHub Actions runs `pnpm check` on pushes and pull requests, and uploads the debug APK when checks pass. The CI job installs Android SDK Platform 36 and Build Tools 35.0.0.

## Layout

- `apps/android`: native Android project and Gradle wrapper
- `scripts/gradle.mjs`: cross-platform bridge from pnpm to Gradle
- `packages`: workspace for future shared packages

Edit the app in `apps/android/app/src/main/java/com/cibi/task/MainActivity.kt`.
