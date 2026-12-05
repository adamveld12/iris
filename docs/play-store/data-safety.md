# Data safety form

Answers for the Play Console **App content > Data safety** form. They follow what the code does at the time of writing (manifest permissions `CAMERA` and `RECORD_AUDIO` only; no network code, no third-party SDKs beyond AndroidX, Compose and Showkase). The PRD (section 8) states the same: no analytics, no crash reporting, nothing leaves the device. Re-check against the manifest and dependencies before each release.

## Findings behind the answers

| Question | Finding |
| --- | --- |
| Internet permission | None declared in `AndroidManifest.xml`. No `INTERNET`, no `ACCESS_NETWORK_STATE`. |
| Network code | None found: no HTTP clients, sockets or URL fetches in `app/`. |
| Third-party SDKs | None that collect data: no Firebase, analytics, ads or crash reporting. Runtime deps are CameraX, Compose, Activity Compose. Showkase (component catalog library) makes no network calls. |
| Location | Not requested, not read. |
| Camera | Used for the viewfinder and recording. Frames are processed on-device by the GL pipeline and encoded to a local file. |
| Microphone | `AudioRecord` captures audio while recording; it is encoded to AAC and muxed into the clip. |
| Storage | `ClipStore` (`MediaStoreClipStore`) writes each MP4 to `MediaStore` under `Movies/Iris`. Settings and recipes are not persisted yet in the code. |
| Accounts, purchases, ads | None. |

## Form answers

| Form question | Answer | Reasoning |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **No** | Data that is processed only on the device and never sent off it is not "collected" under Play's definition. The camera and microphone data stay on the device. |
| Is all of the user data collected by your app encrypted in transit? | Not shown (no data collected) | The question only appears when you declare collection. |
| Do you provide a way for users to request that their data be deleted? | Not shown (no data collected) | Users delete their own clips from their gallery. |
| Data types (audio, photos and videos, etc.) | None selected | Same reason as the first row. |
| Independent security review | No | Optional. |
| Privacy policy URL | Required | Use the hosted [privacy policy](privacy-policy.md). |

## Related declarations to make at the same time

- **Permissions declaration:** `CAMERA` and `RECORD_AUDIO` are standard runtime permissions and need no special Console form.
- **App access:** all functionality is available without login or special access.
- **Ads:** the app contains no ads.
- **Foreground service, location, health, financial, VPN, etc.:** not applicable.

## If this changes

Adding any SDK, internet permission, crash reporting or analytics means the answers here and the privacy policy must be revised before the release that includes it. Declare each data type with purpose and whether it is shared.
