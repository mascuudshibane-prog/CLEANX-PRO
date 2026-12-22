# CLEANX PRO

A lightweight native Android file manager and storage helper.

## Features
- Select a folder using Android's Storage Access Framework.
- Scan files and view their sizes.
- Select individual files and delete them after confirmation.
- Find common temporary file extensions (.tmp, .temp, .cache) and review before deletion.
- Extract standard ZIP archives into a new folder.
- Dark interface with neon-blue accents.

## Important Android storage limits
CLEANX PRO only works inside folders that you explicitly grant access to. Android does not allow ordinary apps to freely inspect or delete every private app folder or protected system file. The temporary-file cleaner only checks the selected folder and asks for confirmation. It does not promise to find every junk file.

RAR extraction is not included in this initial version. ZIP files are supported.

## Build the APK
1. Open the **Actions** tab in this GitHub repository.
2. Select **Build CLEANX PRO APK**.
3. Press **Run workflow** if it has not started automatically.
4. When the run completes, open it and download the artifact named **CLEANX-PRO-debug-apk**.
5. Extract the artifact ZIP to get `app-debug.apk`.

The debug APK is for testing. A release build should be signed with your own private signing key before public distribution.
