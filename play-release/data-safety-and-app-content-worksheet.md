# Data safety and App content worksheet

This is a behavior-based preparation worksheet, not a legal determination or a submitted Play Console declaration. Confirm each answer against the current Console form and the exact release build before submission.

## Verified app behavior

- No account creation, sign-in, ads, analytics SDK, or cloud-sync feature.
- Cellular readings and speed-test results are stored locally for up to 30 days and can be removed with **History > Clear all**.
- Signal history excludes cell identifiers and location fields. The app does not request GPS/device coordinates. Optional Android location permission is used to read some cell identifiers.
- Wi-Fi signal/network details are shown locally; SSID and BSSID are not read or stored.
- Only after the user confirms an internet speed test, the app contacts `speed.cloudflare.com`. Cloudflare may receive the device's public IP address and request metadata, and may infer general network location from the IP address. The request sends generated speed-test traffic, not the app's saved history or radio readings.
- The app uses HTTPS for the speed-test endpoint. The app's local Room database has no additional database encryption; Android app backup is disabled.

## Data safety decisions to complete in Play Console

| Console prompt / area | Preparation answer | Required confirmation |
|---|---|---|
| Does the app collect or share user data? | There is no app-operated upload or telemetry. A confirmed speed test sends requests to Cloudflare; the service receives the public IP address and request metadata and may infer general network location. | Play defines collection as transmission off-device. Verify whether Cloudflare's handling is ephemeral; ephemeral data still needs to be included in the form response, although it is not shown in the public Data safety section if it meets the criteria. Do not declare “no data collected” without resolving this. |
| Data types and purposes | No user account, contacts, messages, photos, or saved radio history are sent. The IP address can be used to infer approximate location under Play's data-type definitions. The speed test is optional and for app functionality. | Check the current form's location/data-type labels and Cloudflare's handling/retention. If location inferred from IP is reportable, classify the applicable approximate-location type; do not treat it as GPS collected by the app. |
| Data sharing | Cloudflare is the only external service endpoint intentionally contacted by app code, and only for a confirmed test. | Play's guidance has an exception for transfers based on a specific user action where the user reasonably expects the transfer, or prominent disclosure/consent. Confirm this exact flow qualifies. If it does, sharing may be excluded; the transfer and data types still require accurate assessment. No sale or advertising use is implemented by SignalScope. |
| Encryption in transit | Speed-test traffic uses HTTPS. No other app-operated network service is implemented. | Verify the release manifest/network configuration and re-check dependencies before answering. |
| Deletion | The app provides **History > Clear all** for on-device cellular and speed-test records. Clearing app storage or uninstalling removes local app data. | Explain that SignalScope's clear-history action cannot delete information independently retained by Cloudflare. |
| Independent security review | No independent review is known. | Answer according to the actual release and any review completed; do not claim certification. |

## App content and store declarations

- **Ads:** No.
- **App access:** All app features can be reviewed without an account or special credentials.
- **Target audience:** General audience; not specifically directed to children. Complete the age-group choices based on the actual product and Play Console definitions.
- **Content rating:** Complete the official questionnaire based on the shipped app; do not infer a rating from this worksheet.
- **Privacy policy:** A draft exists at `privacy-policy.html`, but no public URL exists yet. Confirm publisher identity, publish the policy on a public HTTPS page, and enter that exact URL.
- **Permissions:** `READ_PHONE_STATE` enables cellular readings. Optional `ACCESS_FINE_LOCATION` access is used for Android-restricted cell identifiers, not GPS tracking. The current manifest has no background-location or foreground-service declaration.
- **Support contact:** rahul.rahul.kumar704@gmail.com.
- **Publisher identity:** Confirm the exact developer/publisher name and legal identity shown in Play Console; this project does not establish one.

## Current Play guidance

- Play's target API requirement says new mobile apps and updates must target Android 16 / API 36 from August 31, 2026.
- The Data safety help defines collection as transmission off-device; it also calls out inferred location from an IP address and describes the ephemeral-processing and user-initiated-transfer rules.
- Sources: [Target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878) and [Data safety section](https://support.google.com/googleplay/android-developer/answer/10787469). Re-check both when completing Console forms.

