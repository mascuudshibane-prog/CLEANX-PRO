# DERON FITNESS

Native Android home-workout application built with Kotlin and Jetpack Compose.

## Included
- 1,324 exercise records with multilingual instructions and 708 licensed illustrated exercise demos.
- Search and filters by muscle group, with exercise guidance and animated two-pose previews where both poses exist.
- Recent workout history, weekly training goal, weight and waist tracking.
- Dark fitness dashboard and home exercise library.
- Workout timer and session tracking.
- Local SQLite database for workout history, weight and settings.
- Daily 06:00 local-time workout reminder.
- Reminder rescheduling after device reboot.
- Offline-first tracking and nutrition logs. Exercise illustrations load over HTTPS when online.
- Required dataset attribution and third-party license notices in `THIRD_PARTY_NOTICES.md`.
- GitHub Actions debug APK workflow.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9. GitHub Actions downloads and validates the pinned exercise datasets before building.

```bash
gradle assembleDebug
```

APK output: app/build/outputs/apk/debug/app-debug.apk

Android 13+ requires notification permission. Delivery may be affected by notification settings and battery restrictions. A normal app cannot force-close or lock other apps. Fitness guidance is general information. Stop exercising if you feel pain or dizziness.
