# Simple Study Android app

This is the separate Android app project. The existing GitHub Pages website remains at the repository root and is not changed by this app folder.

## First foundation milestone

- Native Android app written in Kotlin and Jetpack Compose.
- Import files using Android's system document picker.
- Copy imported originals into the app's private internal storage.
- List and remove copies from the in-app library.
- No account, cloud backend, paid API, or AI service is required for this first milestone.

## Build

The GitHub Actions workflow at `.github/workflows/android-build.yml` builds a debug APK when changes are pushed to the `android-app` branch or when manually started from the Actions tab.

After a successful run, download the `simple-study-debug-apk` artifact and extract `app-debug.apk`.

## Privacy and storage notes

Imported files are copied into this app's private storage. They are not uploaded to a server. Removing an item from this library removes only the app's private copy; it does not delete the source file selected in the document picker.

This first milestone does not yet provide cloud sync, accounts, OCR, generated questions, or backup/export. Those are planned follow-on features.
