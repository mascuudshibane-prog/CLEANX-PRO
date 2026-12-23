# DERON Bodybuilding Coach

DERON is a native Android workout and bodybuilding companion. It is built with Kotlin and Jetpack Compose.

## Features
- Searchable library of 1,324 exercises with muscle and equipment information.
- Exercise instructions and animated GIF demonstrations when a network connection is available.
- Personal workout builder with saved exercise selections.
- Guided workout sessions with a session clock, set tracking, rest countdown and completion history.
- Local workout history, weekly counts and training-time totals.
- Body-weight and waist measurement logs.
- Meal logging with calories, protein, carbohydrates and fat.
- Daily water intake tracking.
- Athlete profile and training goal settings.
- Daily 06:00 workout reminder.
- Dark, mobile-first interface.
- Local SQLite storage. No account or server database is required.

## Build
The GitHub Actions workflow runs unit tests, Android lint and assembles a debug APK using JDK 17 and Gradle 8.10.2.

The APK is published as the workflow artifact named \`deron-bodybuilding-coach-debug-apk\`.

## Exercise media
Exercise descriptions and metadata are bundled in the app. Animated GIF demonstrations are streamed from a public community mirror when an exercise detail is opened. GIFs may be unavailable if the external host changes or is offline. The rest of the app works without a network connection.

## Credits and licensing
The exercise dataset and portions of the reference implementation are adapted from the MIT-licensed GetFitPro project by warpirate. See \`THIRD_PARTY_NOTICES.md\` and \`LICENSE\`.
