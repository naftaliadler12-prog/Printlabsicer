# PrintLab Slicer — Android starter project

This is a **starter Android project**, not the finished slicer.

## Included
- A clean Compose-based Android app shell
- Buttons to choose an STL/3MF model or an image from Android's file picker
- A GitHub Actions workflow that can build a debug APK in the cloud

## Not included yet
- Actual STL/3MF geometry rendering or editing
- A slicing engine / G-code generation
- Multicolor painting or AMS Lite toolpath generation
- AI image-to-3D service
- Bambu printer connection / job upload

Selecting a file currently displays its filename only. No G-code is generated.

## Build the APK using only an Android phone
1. Create or sign in to a GitHub account in your phone browser.
2. Create a **new public or private repository** named `PrintLabSlicer`.
3. Upload the contents of this ZIP into the repository's `main` branch. Make sure the `.github/workflows/android.yml` file is included. GitHub's mobile web interface may be easier in your browser's desktop-site mode.
4. Open the repository's **Actions** tab.
5. Select **Build PrintLab Slicer APK** and tap **Run workflow** (or wait for the first push-triggered build).
6. When the run finishes successfully, open that run and download the artifact named `PrintLab-Slicer-debug-apk`.
7. Extract the downloaded artifact ZIP. It contains `app-debug.apk`. Tap it to install; Android may ask you to allow installs from that browser or Files app.

If GitHub's mobile interface does not expose file upload or Actions controls, use its browser desktop-site mode. Do not share your GitHub password or access token in chat.

## Local build requirements
Android Studio, Android SDK 35, JDK 17, and Gradle 8.9. The project uses Android Gradle Plugin 8.7.3.

## Architecture direction
- UI: Kotlin + Jetpack Compose
- Model import: Android Storage Access Framework
- Slicing: integrate a compatible OrcaSlicer/PrusaSlicer-derived engine after verifying Android/NDK support and license obligations
- Printer connectivity: implement only against documented Bambu interfaces and test with the A1
- Image-to-3D: connect to a suitable service with user-controlled credentials and clear privacy disclosure

## Licensing
OrcaSlicer is AGPL-3.0. If its code or a derivative engine is incorporated and distributed, comply with its license, including source-code obligations. Review all dependency licenses before distribution.
