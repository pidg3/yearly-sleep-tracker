# Yearly sleep tracker

An Android app and 2x1 home screen widget for one goal: average 8 hours' sleep a
night in 2027. It shows the 2027 average and the average of the last 7 days. The app also shows the 2026 average for comparison.

Oura ring → Oura app → Health Connect (on the phone) → this app

The app reads Health Connect on the phone. It has no internet permission, and sleep
data is never sent anywhere or stored in this repo.

## How sleep is counted

- **Time asleep**, not time in bed. Naps count.
- A night belongs to the day you wake up, so New Year's Eve night is 1 January.
  Sleep ending after 6pm belongs to the next day, as in Oura.
- Days with no data are left out of the averages, and the app says how many there are.
- Today counts once it has at least 3 hours, so an unsynced night or a lone nap
  doesn't drag the average down.
- Only records written by Oura are used.
- Averages round down: 8h means 8h.

Oura only syncs sleep when its app is opened. After that the widget catches up
within about an hour, or straight away if you open this app.

## Installing

Every push to `main` builds the APK and sends it through Firebase App Distribution
to the `family` tester group. Install it from Firebase App Tester. This needs the repo
secret `FIREBASE_SERVICE_ACCOUNT` (JSON key of a service account with the Firebase App
Distribution Admin role). Each APK is also attached to its run in the Actions tab.

## Building

Needs Java 21 and the Android SDK (`scripts/setup-android-sdk.sh` installs it on Linux).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## Code

In `app/src/main/java/com/pidg3/sleeptracker/`:

| File | What it does |
|---|---|
| `SleepMath.kt` | Daily totals and averages. Plain Kotlin, unit tested |
| `HealthSleep.kt` | Reads Oura's sleep from Health Connect |
| `SleepStore.kt` | Daily totals saved on the phone |
| `SleepApp.kt` | Hourly background sync |
| `SleepWidget.kt` | The widget |
| `MainActivity.kt`, `Ui.kt` | The app's screens |
