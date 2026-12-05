# Releasing

Releases are a signed APK and a signed app bundle (AAB) published to GitHub Releases. The AAB is uploaded to Google Play by hand (no automated Play step yet).

## One-time setup: signing keystore

Generate it locally (never commit it; `*.jks` is gitignored) and print its base64:

```sh
mise run keys:release
```

Add four secrets in the repo under Settings -> Secrets and variables -> Actions:

| Secret | Value |
| --- | --- |
| `IRIS_KEYSTORE_BASE64` | the base64 output of the task |
| `IRIS_KEYSTORE_PASSWORD` | keystore password |
| `IRIS_KEY_ALIAS` | `iris` (or the alias you chose) |
| `IRIS_KEY_PASSWORD` | key password |

This keystore is also the Google Play **upload key**. Play App Signing holds the app signing key, so register the upload key's certificate in the Play Console when creating the app.

Back the keystore and passwords up somewhere safe. Losing them means users can no longer update the app.

## Debug signing key

PR debug APKs are signed with a shared key so a newer PR build installs over an older one. Without it each CI runner generates a fresh debug key and the install fails with a signature mismatch.

```sh
mise run keys:debug
```

Add the base64 output as the secret `IRIS_DEBUG_KEYSTORE_BASE64`. Without the secret (forks, or not yet configured) the build logs a warning and falls back to the default debug key.

Phones with an older PR build must uninstall it once after this lands, since the old build used a different key.

## Flow

- Pull requests and trunk pushes build a debug APK (`com.vdhsn.iris.debug`, "Iris debug"), uploaded as the `iris-debug-apk` artifact. It installs next to the release app.
- A push to `trunk` with a releasable Conventional Commit (`feat`, `fix`, `perf`, or a breaking change) computes the next semver, builds a signed, minified release APK and app bundle and publishes them as `iris-<version>.apk` and `iris-<version>.aab` on a GitHub Release `v<version>`, with a changelog. The release job fails with an error naming the missing secret if any of the four above is empty. Pushes with no releasable commits publish nothing.

## Application ID

The application ID is `com.vdhsn.iris` (the Kotlin namespace stays `app.iris`). It replaced `app.iris`, so a phone with an older build must uninstall it once before installing a new one.
