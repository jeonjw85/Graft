<p align="center">
  <img src="release/store/icon-512.png" width="112" alt="Graft icon">
</p>

<h1 align="center">Graft</h1>

<p align="center">
  Move files, clipboard text, and phone notifications between a Mac and an Android phone on the same Wi-Fi.
</p>

<p align="center">
  <a href="https://github.com/jeonjw85/Graft/releases/latest">
    <img src="https://img.shields.io/badge/release-v0.3.0-0E1116?style=flat-square" alt="Latest release">
  </a>
  <img src="https://img.shields.io/badge/platform-macOS%20%7C%20Android-0E1116?style=flat-square" alt="Platforms">
  <img src="https://img.shields.io/badge/network-LAN%20only-35C46B?style=flat-square" alt="LAN only">
  <img src="https://img.shields.io/badge/license-MIT-5B8CFF?style=flat-square" alt="MIT license">
</p>

<p align="center">
  <a href="https://github.com/jeonjw85/Graft/releases/latest">
    <img src="https://img.shields.io/badge/Download-macOS%20DMG-151A21?style=flat-square&logo=apple&logoColor=white" alt="Download for macOS">
  </a>
  <a href="https://github.com/jeonjw85/Graft/releases/latest">
    <img src="https://img.shields.io/badge/Download-Android%20APK-151A21?style=flat-square&logo=android&logoColor=white" alt="Download for Android">
  </a>
</p>

---

Graft connects a Mac and an Android phone directly over the local network. There are no accounts, cloud services, or analytics. Files, clipboard contents, and notification data stay between your devices.

## Features

| Feature | Direction | Status |
|---|---|---|
| File and folder transfer with resume, hash check, cancel, speed/ETA, multi-file selection, and drag and drop | Mac <-> Android | Done |
| Android Share Sheet (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`) | Android -> Mac | Done |
| Clipboard text sync, including automatic Mac-to-Android copy | Mac -> Android | Done |
| Clipboard image sharing (PNG over chunked file transfer) | Mac -> Android | Done |
| Clipboard text from the app, Quick Settings tile, or notification action | Android -> Mac | Done |
| Notification mirroring, inline replies, and two-way dismiss sync | Android <-> Mac | Done |
| Mac screenshot auto-transfer (opt-in) | Mac -> Android | Done |
| Phone battery indicator and ring-my-phone | Android <-> Mac | Done |
| Pairing by QR code, or code plus fingerprint | Mac <-> Android | Done |
| English and Korean localization | Mac and Android | Done |

Graft does not forward Mac notifications to Android. macOS has no public API for reading other apps' notifications. See the [threat model](docs/threat-model.md) for details.

## The apps

### macOS

Graft lives in the menu bar. The popover shows the link state, phone battery, and quick actions such as pairing, sending files or folders, sending clipboard text or images, ringing the phone, and cancelling active transfers.

Pairing and settings open in their own windows. Settings covers notifications, clipboard behavior, transfer history, the receive folder, and the certificate fingerprint. Closing the pairing window cancels the pending offer.

### Android

A paired app opens to three tabs:

- **Connection**: link status, pairing, sending files, and sending clipboard text
- **Files**: active transfers, recent history with direction filters, image thumbnails, and file opening
- **Alerts**: notification access, per-app forwarding choices, and recent forwarded alerts

Other entry points include the Android Share Sheet, the Quick Settings tile, and notification actions. Received files go to `Download/Graft`. If Android does not allow the MediaStore insert, Graft keeps the file in app storage and labels the row accordingly.

Both apps use a dark interface and follow the system language (English or Korean). The Android app includes a wide-screen layout for tablets and foldables.

## How it works

1. Install Graft on both the Mac and the Android phone.
2. Put both devices on the same Wi-Fi network.
3. Open Graft on the Mac and choose **Pair a phone**.
4. On Android, scan the QR code. If the camera is unavailable, enter the six-digit code, fingerprint prefix, and Mac IP address instead.
5. Once paired, use the tabs, Share Sheet, or Quick Settings tile. The app reconnects on its own while the service is running.

Graft uses TLS 1.3 with pinned certificates over the local network. Both apps check the minimum supported versions during the handshake; the current compatibility contract is protocol 1 with Graft 0.3.0 or later on macOS and Android. Clipboard and notification contents are not written to disk.

## Requirements

- macOS 13 Ventura or later
- Android 10 (API 29) or later
- Both devices on the same local network. Remote access is not supported.

## Installation

### macOS with Homebrew

```bash
brew install --cask jeonjw85/tap/graft
```

To upgrade later:

```bash
brew upgrade --cask graft
```

### Direct download

Get the latest `Graft-<version>.dmg` or `Graft-<version>.apk` from the [releases page](https://github.com/jeonjw85/Graft/releases). `SHA256SUMS` is published alongside the builds.

The macOS build is ad-hoc signed and not notarized, so the first launch needs an explicit approval. See the [install guide](docs/install.md) or the [macOS setup walkthrough](docs/mac-setup.md) ([한국어](docs/mac-setup.ko.md)).

### Build from source

macOS:

```bash
xcodegen generate --spec macos/project.yml
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
  xcodebuild build -project macos/Graft.xcodeproj -scheme Graft \
  -destination 'platform=macOS' CODE_SIGNING_ALLOWED=NO
```

Android:

```bash
cd android
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions and privacy

- **macOS:** local network access only. Full Disk Access and Accessibility are not required.
- **Android:** notification access, camera for QR scanning, and notification permission. The battery optimization exemption is optional.
- No cloud servers, accounts, or analytics.
- Clipboard and notification contents are never written to disk.

See [Permissions](docs/permissions.md) and the [threat model](docs/threat-model.md) for details.

## Repository layout

```text
macos/      macOS app (Swift, SwiftUI)
android/    Android app (Kotlin, Jetpack Compose)
protocol/   Wire protocol schema and shared fixtures
docs/       Protocol, permissions, threat model, roadmap, testing notes
```

## Documentation

- [Install guide](docs/install.md)
- [macOS setup](docs/mac-setup.md) / [한국어](docs/mac-setup.ko.md)
- [Protocol specification](docs/protocol.md)
- [Permissions](docs/permissions.md)
- [Threat model](docs/threat-model.md)
- [Testing guide](docs/testing.md)
- [Roadmap](docs/roadmap.md)
- [Release notes](docs/release-notes)

## Contributing

Bug reports and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for build and test commands, and [SECURITY.md](SECURITY.md) for reporting security issues.

## License

MIT. See [LICENSE](LICENSE).
