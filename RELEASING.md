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

## Version commit

The release job writes `version.properties` (`versionName`, `versionCode`), builds with it, commits it as `chore(release): vX.Y.Z [skip ci]`, pushes that commit to `trunk` and tags it, so the tag's source holds the released version. `versionCode` is the committed value + 1 (the first release uses the initial file as is). That is monotonic by construction and, unlike the run number, readable from source.

The job must be allowed to push to `trunk`. If branch protection blocks `github-actions[bot]`, either let it bypass the rule, or create a PAT (or deploy key based token) with `contents: write` for an account that can bypass, and store it as the secret `RELEASE_PUSH_TOKEN`. The workflow uses that secret when present and falls back to the default `GITHUB_TOKEN`. Pushes made with `GITHUB_TOKEN` do not trigger workflows; `[skip ci]` covers the PAT case. If trunk moves while a release builds, the push is rejected and the job fails; re-run it.

## Application ID

The application ID is `com.vdhsn.iris` (the Kotlin namespace stays `app.iris`). It replaced `app.iris`, so a phone with an older build must uninstall it once before installing a new one.

## F-Droid

Iris is GPL-3.0-or-later and targets the main F-Droid repo with reproducible builds: F-Droid builds the tag from source, checks the result against the signed `iris-<version>.apk` on the GitHub Release, and ships our signature. The recipe draft is [docs/fdroid/com.vdhsn.iris.yml](docs/fdroid/com.vdhsn.iris.yml); store text and icon live in `fastlane/metadata/android/en-US`.

Release-time requirements:

- The release APK has no Google dependency-info block and no VCS info (set in `app/build.gradle.kts`).
- The version lives in the committed `version.properties`, written by `release.yml` (see "Version commit" below), so `checkupdates` reads it at each tag via `UpdateCheckData` and `AutoUpdateMode: Version` adds the `Builds` entries itself.
- Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` for each release.
- `assets/luts/params` is excluded from the APK (`ignoreAssetsPattern`). The LUTs and `grain.rgb` are data files, not executables.

One-time submission:

1. Verify the signing cert: `apksigner verify --print-certs iris-<version>.apk` and put the SHA-256 digest into `AllowedAPKSigningKeys`.
2. Fill the `<PLACEHOLDER>` values in the recipe, copy it to `metadata/com.vdhsn.iris.yml` in a fork of fdroiddata and open a merge request.
3. Test locally with `fdroid build -v -l com.vdhsn.iris` and `fdroid lint com.vdhsn.iris`.
