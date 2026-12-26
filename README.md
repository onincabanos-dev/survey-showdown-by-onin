# SURVEY SHOWDOWN BY ONIN — V2

Offline, host-controlled two-team survey game built with Kotlin and Jetpack Compose.

## V2 updates
- Filipino/Tagalog interface and survey questions.
- Dark navy and gold color theme.
- Existing gameplay flow and scoring state retained.
- Uses the repository's existing GitHub Actions workflow.

## Build
Open **Actions → Debug APK**. The existing workflow uses JDK 17 and Gradle 8.9 and uploads the `debug-apk` artifact.

## Question data
Edit `bank` (one list per difficulty) and `fastBank` in `app/src/main/java/com/onin/survey/Game.kt`.
Format: `Question|answer/accepted variation=points|...`. All survey results are simulated, not official survey data.

## Testing status
V2 source updates have been committed, but this version has not yet been compiled or tested. Run the existing Actions workflow and test the complete match flow before treating it as verified.
