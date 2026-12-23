# DERON Bodybuilding Coach

DERON is a native Android workout and bodybuilding companion built with Kotlin and Jetpack Compose.

## Features
- 1,324 exercise instruction records with muscle and equipment information.
- 708 licensed exercise illustrations. Start and peak poses crossfade where both are available.
- Searchable exercise library with muscle and equipment filters.
- Exercise detail pages with step-by-step instructions.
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
The GitHub Actions workflow downloads the pinned exercise datasets, validates their record counts, runs unit tests and Android lint, then assembles a debug APK using JDK 17 and Gradle 8.10.2.

The APK is published as the workflow artifact named `deron-bodybuilding-coach-debug-apk`.

## Exercise images
Exercise instructions and metadata are bundled into the APK during the GitHub Actions build. RepDB illustrations load over HTTPS from a pinned CDN revision. Internet is needed to display the illustrations. The app's workout tracking, plan and nutrition records remain local.

The free RepDB set contains still images, not production GIFs. DERON animates the start and peak still poses where both are available. No unlicensed GIF media is included.

## Credits and licensing
See `LICENSE` and `THIRD_PARTY_NOTICES.md` for the MIT source-code and exercise-data notices, RepDB attribution and media exclusions.
