# First Play release checklist

Step by step for the first release of Iris (`com.vdhsn.iris`) on Google Play. Items marked **Gap** are things the repo does not do yet; nothing here changes the CI workflow, it only describes what to change. Items marked **Verify** are Play policies that change over time; check the linked Play Console help before relying on them.

## 1. Play Console account

- [ ] Create a Google Play developer account (one-time registration fee, identity verification; the Console says what is currently required).
- [ ] Decide account type. Personal accounts created recently may have to run a closed test with a minimum number of testers for a minimum period before they can apply for production. **Verify** the current rule in the Console.
- [ ] Create the app: name from [listing.md](listing.md), default language, App, Free.

## 2. Application ID and signing

The application ID is `com.vdhsn.iris` and cannot change after the first upload. It is already set in `app/build.gradle.kts`.

Play requires **Play App Signing** for new apps. Two keys are involved:

| Key | Who holds it | Purpose |
| --- | --- | --- |
| App signing key | Google | Signs the APKs that users install from Play. |
| Upload key | You | Signs the bundle you upload so Play knows it came from you. |

Relation to the existing `IRIS_*` keystore (see [RELEASING.md](../../RELEASING.md)): the keystore created by `mise run keys:release` and stored as `IRIS_KEYSTORE_BASE64` signs the GitHub Release APKs today. Options:

1. **Use it as the upload key (recommended, least work).** Enrol in Play App Signing and let Google generate a new app signing key. The `IRIS_*` keystore then only proves uploads. If it is lost or leaked, you can ask Play to reset the upload key.
2. **Upload it as the app signing key.** Needed only if Play and GitHub installs must share one signature so users can update between them. Exporting and uploading the key is irreversible. Choose this only deliberately.

Consequence of option 1: the Play build and the GitHub Release APK are signed with different keys, so a phone cannot update from one to the other without uninstalling. Say so in the release notes, or ship via one channel only.

Keep backing up the keystore and passwords, as RELEASING.md says.

## 3. Android App Bundle (AAB)

Play requires new apps to be uploaded as an Android App Bundle, not an APK.

**Gap:** `.github/workflows/release.yml` runs `./gradlew assembleRelease` and publishes `iris-<version>.apk` to GitHub Releases. There is no bundle step and no `mise` task for it.

Change needed (not made here):

- Add a step or task running `./gradlew bundleRelease -PversionName="$VERSION" -PversionCode="$RUN_NUMBER"` with the same `IRIS_KEYSTORE_*` environment, producing `app/build/outputs/bundle/release/app-release.aab`.
- Keep or drop the APK step depending on whether GitHub Releases should keep shipping APKs.
- Upload the AAB as a workflow artifact or attach it to the GitHub Release, so it can be uploaded to Play by hand (or with a Play publishing action and a service account, later).
- Optionally add a `bundle:release` task to `mise.toml` next to `build:release`.

Until then you can build one locally with the release keystore environment variables set: `./gradlew bundleRelease`.

## 4. Version code

Play needs every upload to have a higher integer `versionCode` than any before it, up to 2,100,000,000.

Current scheme: the release workflow passes `-PversionCode="$RUN_NUMBER"` (the GitHub Actions run number of the workflow) and `-PversionName=<semver from Conventional Commits>`. Local builds fall back to `versionCode = 1`.

- The run number always increases, so the rule holds as long as uploads come from this workflow.
- A local build (`versionCode` 1) can never be uploaded to Play after any CI build.
- If the workflow is ever recreated or moved to another repo, its run number restarts, and Play would reject builds. Set a floor then.
- Run numbers increase on every run, including runs that publish nothing, so version codes will have gaps. That is allowed.
- Every Play upload needs a new version code even if the build is unchanged, so uploading the AAB of a given GitHub Release is the safe path.

## 5. Target API level

`app/build.gradle.kts` sets `compileSdk = 35`, `targetSdk = 35`, `minSdk = 29`.

Play requires new apps and updates to target a recent Android API level, raised each year (around August). As of my knowledge, API 35 was required from 31 August 2025 and the following year's deadline moves it to API 36. **Verify** the current requirement in the Play Console help before the first upload ("Target API level requirements for Google Play apps"); if `targetSdk = 35` is below it, raise `targetSdk` and `compileSdk`, then re-test the camera, mic and MediaStore paths on the new API. Also check that the `mise` SDK install (`platforms;android-35`) is updated to match.

## 6. Store graphics

| Asset | Requirement |
| --- | --- |
| App icon | 512 x 512 px, 32-bit PNG, max 1 MB |
| Feature graphic | 1024 x 500 px, JPEG or 24-bit PNG |
| Phone screenshots | 2 to 8; JPEG or 24-bit PNG; each side between 320 and 3840 px, longest side at most 2x the shortest |
| Tablet screenshots | Optional (the PRD excludes tablets) |
| Promo video | Optional (YouTube link) |

**Verify** these in the Console, they change. Also note:
- **Gap:** the repo has no app icon assets, no launcher icon (the manifest sets none) and no store graphics. A launcher icon and a 512 px icon must be created.
- Screenshots must be real captures from a device or emulator running the release build. The design-system goldens in `designsystem/src/test/screenshots` are component sheets, not store screenshots.

## 7. Policy and App content forms

Fill in under **Policy > App content**:

- [ ] Privacy policy: host [privacy-policy.md](privacy-policy.md) at a public URL (for example GitHub Pages) after filling in the placeholders, then paste the URL.
- [ ] Data safety: [data-safety.md](data-safety.md).
- [ ] Content rating: [content-rating.md](content-rating.md).
- [ ] Ads: No. Target audience: not children. App access: no restrictions.
- [ ] Trademarks: the stock names are Kodak trademarks (PRD section 10 lists the takedown risk). The listing includes a disclaimer; be ready to rename stocks if Play or Kodak objects.

## 8. Internal testing track

- [ ] Testing > Internal testing > Create new release.
- [ ] Choose Play App Signing, upload the AAB (section 3).
- [ ] Release name and notes from the [What's new template](listing.md#whats-new-template-max-500).
- [ ] Create a tester list (email addresses of up to 100 testers) and share the opt-in link.
- [ ] Install from Play on at least one device per GPU family; check recording, audio, save to `Movies/Iris`, and permission denial flows.
- [ ] Review the pre-launch report and Android vitals.
- [ ] Complete the main store listing (name, descriptions, graphics) and all App content forms; the Console blocks production until they are done.

## 9. Closed, then production

- [ ] Run a closed test if your account type requires one (section 1), then apply for production access.
- [ ] Create a production release from the same tested AAB (promote it), choose countries, and roll out (a staged rollout is a safe default).
- [ ] After approval, check the listing renders and the privacy policy link works.

## Open questions

See the summary in the pull request: developer name and contact email, effective date, public privacy policy URL, which signing option, target SDK check, AAB workflow change, launcher icon and store graphics.
