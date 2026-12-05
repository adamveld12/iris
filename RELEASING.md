# Releasing

Releases are signed APKs published to GitHub Releases. There is no Play Store step.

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
- A push to `trunk` with a releasable Conventional Commit (`feat`, `fix`, `perf`, or a breaking change) computes the next semver, builds a signed, minified release APK and publishes it as `iris-<version>.apk` on a GitHub Release `v<version>`, with a changelog. The release job fails with an error naming the missing secret if any of the four above is empty. Pushes with no releasable commits publish nothing.

## Application ID

The application ID is `com.vdhsn.iris` (the Kotlin namespace stays `app.iris`). It replaced `app.iris`, so a phone with an older build must uninstall it once before installing a new one.
