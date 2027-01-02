# Publishing in-app updates

The app checks the root `version.json` on `main` and downloads the latest stable release asset named `OkKhata_Latest.apk`. To publish an update, configure signing secrets once, then run **Actions → Publish OkKhata app update → Run workflow** with a higher version code, version name, and changelog.

## Required repository Actions secrets

In the repository, open **Settings → Secrets and variables → Actions → New repository secret** and add:

- `RELEASE_KEYSTORE_BASE64`: Base64-encoded existing release keystore file.
- `RELEASE_KEYSTORE_PASSWORD`: Keystore password.
- `RELEASE_KEY_PASSWORD`: Signing key password.
- `RELEASE_KEY_ALIAS`: Alias for the signing key.

Create the Base64 value locally from the keystore without uploading the keystore into the repository:

```sh
base64 -w0 /path/to/your-release-keystore.jks
```

Do not commit the keystore or put its passwords in source files. Keep a secure offline copy; losing the signing key prevents future Android in-place updates.

The workflow builds the production package `com.aistudio.okkhata.zxlptq`, publishes a signed APK release, and updates `version.json`. The APK already installed on a device must use the same package and signing certificate. Preview builds use a different package and temporary key, so they cannot be updated in place by this production release workflow.
