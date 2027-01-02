# Google Drive backup setup

The app uses Google Sign-In and the Drive `appDataFolder` scope. Backup files are private to OkKhata and are not listed in the user's normal Drive files.

Before using the feature:

1. In Google Cloud Console, enable the Google Drive API and configure the OAuth consent screen. Add the Gmail account as a test user while the consent screen is in testing.
2. Create an **Android** OAuth client for the exact APK installed:
   - The Google Drive preview APK currently published by this repository uses package `com.aistudio.okkhata.zxlptq.smoothpreview` and SHA-1 `12:EC:67:80:91:22:6C:B9:ED:DB:65:52:BE:DB:BD:6F:28:38:99:AC`.
   - A production APK uses package `com.aistudio.okkhata.zxlptq`; use the SHA-1 fingerprint of its release signing certificate instead.
   - Local debug builds use their local debug-key fingerprint. Each GitHub preview build creates a fresh debug signing key, so its SHA-1 differs; register the fingerprint for the specific preview APK being tested.
3. Install/reinstall the APK signed with that certificate, open Settings → Google Drive Backup & Restore, and sign in. Grant the Drive app-data access requested by Google.

Each Drive restore replaces the current ledger only after the app has saved a local safety copy. Keep the APK's signing certificate consistent with the OAuth client configuration.
