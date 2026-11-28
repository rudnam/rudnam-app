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
