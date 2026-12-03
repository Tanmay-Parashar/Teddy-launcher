# Signing

Android only installs an update over an existing app if both are signed with the same key,
so the key must stay the same across builds.

## How builds are signed
`app/build.gradle.kts` and `companion/build.gradle.kts` read these environment variables:
`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
If they are missing, the build falls back to `keystore/teddy.jks`.

The CI workflow sets them from repository secrets when these exist:
`KEYSTORE_B64` (the keystore, base64 encoded), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Moving the key out of the repository
1. On a computer, encode the keystore: `base64 -w0 keystore/teddy.jks`.
2. In GitHub, open Settings, Secrets and variables, Actions, and add the four secrets above.
3. Run the workflow once and confirm the log says it is signing with the key from repository secrets.
4. Remove the file from the repository: `git rm --cached keystore/teddy.jks` and commit.
   (`*.jks` is already in `.gitignore`.)

The old key remains in the git history. If the repository is public, treat that key as exposed:
create a new keystore, store it only in the secrets, and reinstall the apps once, because Android
refuses updates signed with a different key. Making the repository private also stops the exposure.
