# DERON FITNESS

Native Android home-workout application built with Kotlin and Jetpack Compose.

## Included
- Dark fitness dashboard and home exercise library.
- Workout timer and session tracking.
- Local SQLite database for workout history, weight and settings.
- Daily 06:00 local-time workout reminder.
- Reminder rescheduling after device reboot.
- Offline-first app.
- GitHub Actions debug APK workflow.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle assembleDebug
```

APK output: app/build/outputs/apk/debug/app-debug.apk

Android 13+ requires notification permission. Delivery may be affected by notification settings and battery restrictions. A normal app cannot force-close or lock other apps. Fitness guidance is general information. Stop exercising if you feel pain or dizziness.
