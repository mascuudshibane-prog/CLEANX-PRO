# CLEANX PRO 2.0

A redesigned Android file manager with a dark cyan interface.

## Features
- Browse a folder after granting access through Android's folder picker.
- Recursively scan folders and show file names, types, and sizes.
- Search files and select all matching files.
- Open files with compatible apps.
- Share one or multiple selected files.
- Create a ZIP archive from selected files.
- Extract ZIP archives into a new folder.
- Delete selected files only after a confirmation dialog.
- Activity notifications for scans, ZIP tasks, and deletion.
- ZIP extraction blocks path traversal and limits expanded data to 500 MB.

## Storage and privacy
Android protects app and system folders. CLEANX PRO uses Android's Storage Access Framework and can only manage folders the user explicitly grants. It does not silently scan the whole phone, bypass Android restrictions, or delete files from other apps' private storage. Notification permission is requested on supported Android versions.

## Build
Open Actions, choose **Build CLEANX PRO APK**, and download the artifact **CLEANX-PRO-v2-debug-apk** after the workflow succeeds. Extract the downloaded artifact ZIP to get `app-debug.apk`.

The debug APK is for testing. Sign a release APK with your own private signing key before public distribution.
