# Survey Showdown by Onin

Offline, host-controlled two-team survey game built with Kotlin and Jetpack Compose. Survey answers and point values are simulated and are not official survey results.

## Build with GitHub Actions
1. Open the repository's **Actions** tab.
2. Select **Debug APK**.
3. Run the workflow with **Run workflow**, or push a new commit.
4. Download the `debug-apk` artifact after a successful run.

The workflow uses JDK 17 and Gradle 8.9. The Gradle wrapper scripts and wrapper JAR are not included; the GitHub Actions workflow installs Gradle 8.9 directly.

## Add questions
Edit `bank` (one list per difficulty) and `fastBank` in `app/src/main/java/com/onin/survey/Game.kt`.
Format: `Question|answer/accepted variation=points|...` with 5–8 answers, highest points first.
