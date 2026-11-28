# SignalScope

SignalScope is an Android app for viewing cellular signal and Wi-Fi connection
details, checking recent local history, and optionally testing internet
performance.

## Features

- Live cellular signal and radio metrics reported by Android, including
  separate SIM details where the device exposes them.
- A signal graph, refresh action, and a derived signal-quality index.
- Wi-Fi connection state, RSSI, frequency, link speeds, and Wi-Fi standard
  when Android exposes those values. SSID and BSSID are not read or stored.
- Optional internet speed tests to `speed.cloudflare.com`. A disclosure and
  user confirmation are shown before any test requests are sent.
- Cellular readings and confirmed speed-test results stored locally for up to
  30 days, with a History screen action to clear both histories.
- Device, light, and dark appearance settings, plus in-app help.

Some cellular identifiers require optional Android location permission to be
shown live. SignalScope does not request device location coordinates. The
history database removes cell identifiers and location fields before saving
readings. The app has no account, ads, analytics, or cloud-sync feature.

## Build and test

Open the project in Android Studio or use the Gradle wrapper:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The app uses Android Gradle Plugin 9.5.3, Kotlin 2.2.10, Java 17, minSdk 26,
and compile/target SDK 36. A cellular-capable physical device is needed for
representative live cellular readings; the available metrics vary by device,
carrier, and Android version.

## Google Play preparation

Draft listing text, a privacy-policy HTML draft, a Data safety/App content
worksheet, and a release checklist are in `play-release`. The privacy policy
is not hosted yet; confirm the Play Console publisher identity and publish the
policy at a public HTTPS URL before submission. No signing key or upload
artifact is included.
