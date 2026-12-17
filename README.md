# WingRDPass

[日本語](README.ja.md) | [Portal](https://kakuritu-p.github.io/W2IN-Family/)

Relay raw bytes between a local TCP endpoint and Bluetooth RFCOMM on Android. WingRDPass is a provisional tool for transport checks when you need to bridge TCP input/output to a paired Bluetooth device (or the reverse direction).

- **Good for**: Testing/bridging byte streams between local TCP (`127.0.0.1:3390`) and Bluetooth RFCOMM.
- **What you get**: Two relay modes (TCP->BT RFCOMM / BT RFCOMM->TCP), foreground service, fixed SPP UUID, and raw full-duplex relay behavior.
- **Status note**: Provisional build; pre-release only and not a general-purpose authenticated transport.

## Get started

- **Download**: [Releases](https://github.com/KAKURITU-P/WingRDPass/releases) (pre-release only at the time of this update; no stable release)
- **Requirements**: Android 9 (API 28) or later; Bluetooth support for RFCOMM relay
- **License**: Apache License 2.0

This build is provisional and is intended for transport checks. Select the appropriate APK asset from the Releases page and verify it before installing.

## Overview

WingRDPass provides two relay modes for checking byte relay behavior:

- **TCP -> BT RFCOMM**: listens on `127.0.0.1:3390`, connects to a saved paired Bluetooth device, and relays bytes in both directions.
- **BT RFCOMM -> TCP**: listens for a Bluetooth RFCOMM peer, connects to `127.0.0.1:3390`, and relays bytes in both directions.

The Bluetooth payload protocol is intentionally transparent in this provisional build.

## Key features

- **Two relay modes**: TCP-to-RFCOMM and RFCOMM-to-TCP.
- **Foreground service**: runs as a foreground bridge service with automatic reconnect.
- **Fixed SPP UUID**: uses `6f4f95b4-3d6d-4c1e-9f38-7b0d93d0a501`.
- **Local TCP port**: uses `127.0.0.1:3390` for the local TCP side.

## Compatibility

| Item | Details |
| --- | --- |
| OS | Android 9+ (API 28), target/compile SDK 34 |
| Bluetooth | Paired Bluetooth device / RFCOMM peer as needed by selected mode |
| Local TCP | `127.0.0.1:3390` |
| Not implemented in this provisional build | Bluetooth HID and other WingRDPass modes |

## Usage

1. Download the APK from Releases, install it, and grant required Bluetooth permissions.
2. Select a relay mode.
3. For **TCP -> BT RFCOMM**, pair/select the target Bluetooth device first, then start the bridge.
4. For **BT RFCOMM -> TCP**, start the bridge and connect from the Bluetooth RFCOMM peer.
5. Use the local TCP endpoint (`127.0.0.1:3390`) for the TCP side of the selected mode.

## Security and limitations

- **Provisional / pre-release status**: this repository currently provides a provisional RFCOMM build for relay checks; behavior and scope may change.
- **No Bluetooth HID**: Bluetooth HID and other planned modes are not implemented in this build.
- **Transparent payload**: payload bytes are relayed as-is; no application-level authentication or payload protocol is added by this provisional relay.
- **Local TCP exposure**: the TCP side binds to `127.0.0.1:3390`. Do not treat the local endpoint as an authenticated public interface.

## Related projects

- [W2IN Family portal](https://kakuritu-p.github.io/W2IN-Family/)
- [W2In](https://github.com/KAKURITU-P/W2In)
- [SWingRDP](https://github.com/KAKURITU-P/SWingRDP)

## Documentation and development

- [LICENSE](LICENSE)
- Build: `.\gradlew.bat testDebugUnitTest assembleDebug` (debug APK: `app\build\outputs\apk\debug\app-debug.apk`)

Release signing uses the project's configured release key properties in `local.properties` (`WINGRDP_RELEASE_STORE_FILE`, `WINGRDP_RELEASE_STORE_PASSWORD`, `WINGRDP_RELEASE_KEY_ALIAS`, `WINGRDP_RELEASE_KEY_PASSWORD`). Do not commit signing secrets.

## License and notices

Apache License 2.0. See [LICENSE](LICENSE).
