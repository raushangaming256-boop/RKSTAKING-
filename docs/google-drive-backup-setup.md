# Google Drive backup setup

The app uses Google Sign-In and the Drive `appDataFolder` scope. Backup files are private to OkKhata and are not listed in the user's normal Drive files.

Before using the feature:

1. In Google Cloud Console, enable the Google Drive API and configure the OAuth consent screen. Add the Gmail account as a test user while the consent screen is in testing.
2. Create an Android OAuth client for package `com.aistudio.okkhata.zxlptq`, using the SHA-1 certificate fingerprint that signs the APK installed by the user. For a local debug build, get it with `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`. For a release APK, use the release signing certificate fingerprint.
3. Install/reinstall the APK signed with that certificate, open Settings → Google Drive Backup & Restore, and sign in. Grant the Drive app-data access requested by Google.

Each Drive restore replaces the current ledger only after the app has saved a local safety copy. Keep the APK's signing certificate consistent with the OAuth client configuration.
