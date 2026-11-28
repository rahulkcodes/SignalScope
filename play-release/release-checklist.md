# SignalScope Google Play release checklist

## Before creating a release

- [ ] Confirm the exact Play Console developer/publisher identity and account ownership. Do not infer a legal entity from the app name or support email.
- [x] Publish the privacy-policy page at `https://rahulkcodes.github.io/SignalScope/privacy-policy.html`. Confirm the exact publisher identity and replace the identity notice if needed before submission.
- [ ] Add the live policy URL to Play Console and any in-app policy entry once the URL exists.
- [ ] Finalize the store listing: app name, short/full description, support email, category, language, and worldwide country/region selection.
- [ ] Complete Data safety using the current Console definitions, explicitly resolving the optional Cloudflare speed-test request/IP transfer.
- [ ] Complete Target audience, Content rating, and App access declarations from the exact release build. State that there are no ads and no reviewer login.
- [ ] Review the permission declarations and the in-app rationale for phone-state and optional location access. Keep location/background-service declarations absent unless the shipped behavior changes.
- [x] Prepared ten genuine 9:16 (1080x1920) app screenshots in `play-release\screenshots`. Play accepts 2–8 phone screenshots per listing, so select up to eight. They show real app UI and help states plus the speed-test consent dialog; no speed test was run and no synthetic signal results were added. The dashboard is omitted because emulator-generated radio values could mislead.
- [x] Prepared a 512x512 app icon and 1024x500 feature graphic in `play-release\store-assets`. Review the assets in Play Console before upload.
- [ ] Set the release version code/name and test on supported physical devices, including a cellular-capable device. Check denied permissions, no-SIM behavior, Wi-Fi-only use, history deletion/expiry, and the optional speed-test disclosure/cancellation.
- [ ] Test back navigation, status/navigation-bar insets, rotation, and resizable/tablet layouts on Android 15/16-class devices. Android 16 targeting enforces edge-to-edge and ignores orientation/aspect-ratio restrictions on large screens (sw600dp and up).
- [ ] Check the release build and dependencies, Play pre-launch report, crashes, compatibility, and accessibility. Confirm no secrets, debug endpoints, or test data are packaged.

## Signing and rollout

- [ ] Configure a secure release signing workflow and Play App Signing in Play Console. Keep upload credentials private; do not put signing secrets in this folder or source control.
- [ ] Build and verify a signed release Android App Bundle (`.aab`) only after signing is configured. A debug APK or unsigned bundle is not ready to upload.
- [ ] Upload to an internal testing track first, install from Play, verify the listing/policy links and app behavior, then resolve pre-launch issues.
- [ ] Choose rollout countries and staged rollout settings deliberately, then submit for review. Do not treat this preparation folder as a published listing or policy.

## Current preparation status

- [x] Compile/target SDK set to 36.
- [x] Matches the current new-app requirement for mobile apps (API 36 from August 31, 2026).
- [x] Reviewed API 35/36 target behavior: the UI uses Compose/Navigation rather than custom back-key handling, and no fixed orientation or edge-to-edge opt-out is declared. Large-screen visual QA remains a release check.
- [x] Unused foreground-service and notification/vibration manifest declarations removed; no service start path exists in the app.
- [x] Store text, policy draft, and console worksheet prepared.
- [x] Play icon and feature graphic prepared in `play-release\store-assets`.
- [ ] Public policy hosting, publisher identity confirmation, screenshot selection/upload, Data safety/App content submission, signed release bundle, and Play Console review remain outstanding. The icon and feature graphic are prepared but not uploaded.
