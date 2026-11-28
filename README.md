# Rudnam

A personal, feature-modular Android app built with Kotlin, Jetpack Compose, and Material 3 (`compileSdk = 35`, `minSdk = 26`).

## Architecture

- `core/ui` — Material 3 theme and reusable dashboard components (`FeatureCard`).
- `core/data` — Preferences DataStore and Android Keystore-backed `EncryptedSharedPreferences` (`SecurePrefs`).
- `home` & `navigation` — Dashboard and modular navigation shell (`HomeScreen`, `RudnamNavHost`).
- `feature/wakeping` — Independent **Wake-Up Ping** feature module.

## Feature #1: Wake-Up Ping

- **Wake Detection**: Lightweight `specialUse` Foreground Service (`WakeDetectionService`) listening for `Intent.ACTION_USER_PRESENT` with `BootCompletedReceiver` to restart on reboot when enabled.
- **Once-Daily Morning Window**: Checks configurable morning window (default `05:00`–`11:30`) and `DataStore` `lastSentDate` (`YYYY-MM-DD`).
- **Optional Health Connect**: Queries `SleepSessionRecord` (ending in the last 12 hours) and `ExerciseSessionRecord` (past 7 days) gracefully—the email still sends if Health Connect is unavailable or ungranted.
- **Gmail SMTP**: Sends a self-addressed email via `smtp.gmail.com:587` (`STARTTLS`) using an App Password stored in `SecurePrefs`.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Play Store Release

Releases are built and signed like `samfran` and `rudwallet` using a git-ignored upload keystore (`keystore/rudnam.jks` + `keystore/keystore.properties`). **Back up `keystore/` somewhere safe**—without it, updates cannot be uploaded to Google Play.

```bash
./build.sh            # builds signed rudnam.aab (Play Store) and rudnam.apk
./build.sh install    # installs rudnam.apk via adb
```

CI runs `.github/workflows/ci.yml` on every push/PR. Trigger `.github/workflows/android-release.yml` via GitHub Actions (`workflow_dispatch`) to build, sign, and publish `rudnam-<version>.aab` and `rudnam-<version>.apk` to a GitHub Release (`android-<versionCode>`), then automatically upload the `.aab` to Google Play's `internal` track via `.github/workflows/android-play.yml` and `play-upload.sh` (using GitHub OIDC + GCP Workload Identity Federation via `GCP_WORKLOAD_IDENTITY_PROVIDER` and `PLAY_SERVICE_ACCOUNT` in the `android-release` environment).
