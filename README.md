# CachePilot

Android app (Java) for listing installed apps and their cache sizes where Android permits access, sorted largest-first. Selecting an app opens its Android App info screen so the user can clear its cache there.

## Build

The project targets Android 15 (API 35), with minimum Android 8 (API 26), and uses Android Gradle Plugin 8.7.3 / Gradle 8.9 / JDK 17.

A GitHub Actions workflow is included at `.github/workflows/android.yml`. After this project is pushed to a GitHub repository, run **Actions → Build Android APK → Run workflow**. The resulting `CachePilot-debug-apk` artifact contains `app-debug.apk`.

## Android limitations

- The user must manually grant Usage access in Android Settings.
- Android does not allow an ordinary third-party app to silently clear other apps' private cache. CachePilot opens each app's system App info page; the user completes clearing there.
- Cache statistics may be unavailable for some packages or storage volumes.
