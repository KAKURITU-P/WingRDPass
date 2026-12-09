# WingRDPass — RFCOMM provisional build

Provisional Android app for checking two raw, full-duplex relay modes:

1. **TCP → BT RFCOMM**  
   Listens on `127.0.0.1:3390`, connects to a saved paired Bluetooth device, and relays bytes in both directions.
2. **BT RFCOMM → TCP**  
   Listens for a Bluetooth RFCOMM peer, connects to `127.0.0.1:3390`, and relays bytes in both directions.

- Package: `com.kakuritu.wingrdpass`
- Android 9+ (API 28); compile / target SDK 34
- Kotlin + Jetpack Compose / Material 3
- Foreground `BridgeService`, automatic reconnect
- Fixed SPP UUID: `6f4f95b4-3d6d-4c1e-9f38-7b0d93d0a501`
- Bluetooth HID and the other WingRDPass modes are not implemented yet
- Bluetooth payload protocol is intentionally transparent / unconstrained in this provisional build

## License

Apache License 2.0. See [LICENSE](LICENSE).

## Build

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The resulting debug APK is `app\build\outputs\apk\debug\app-debug.apk`.

## Release signing

Release builds use the existing WingRDP official release key. `local.properties`
must contain `WINGRDP_RELEASE_STORE_FILE`, `WINGRDP_RELEASE_STORE_PASSWORD`,
`WINGRDP_RELEASE_KEY_ALIAS`, and `WINGRDP_RELEASE_KEY_PASSWORD`. The keystore
is kept outside version control; in a local copy it can be placed at
`keystore\wingrdp-release.jks`. Never commit `local.properties`, keystore files,
or passwords.

```powershell
.\gradlew.bat assembleRelease
```

On Android 12+, grant Bluetooth permissions. On Android 13+, notification permission is requested but is not required for relay operation. Select an already paired device for TCP → BT RFCOMM; manual MAC entry is not required.

Both peers must use the same fixed SPP UUID. Bluetooth pairing itself is performed in Android Bluetooth settings.
