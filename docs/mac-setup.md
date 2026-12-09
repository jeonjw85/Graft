# Get Graft on your Mac

Graft is two apps: one for the Mac, one for the phone. **Installing only the phone app is not
enough** — the phone needs a Mac to pair with on the same Wi-Fi. This page walks through the Mac
half from a fresh download to a working connection. No terminal is required.

> Already comfortable with Homebrew? `brew install --cask jeonjw85/tap/graft` replaces steps 1–2.
> [`install.md`](install.md) is the shorter technical reference.

## What you need

- A Mac with **Apple Silicon** (M1 or later) running macOS 13 Ventura or later.
- An Android phone (Android 10 or later) with the Graft app installed.
- Both devices on the **same Wi-Fi network**, with a router that does not isolate clients from each
  other. Remote access over the internet is not supported.

Intel Macs: the published DMG is Apple Silicon only. Build from source instead; see
[`install.md`](install.md).

## 1. Download the Mac app

Open the [latest release](https://github.com/jeonjw85/Graft/releases/latest) and download
`Graft-<version>.dmg`.

The download is a normal disk image. macOS may warn that it was downloaded from the internet; that
is expected because the app is not distributed through the App Store.

## 2. Install it

1. Open the downloaded `Graft-<version>.dmg`.
2. Drag **Graft** into the **Applications** folder shown in the same window.
3. Eject the disk image.

## 3. Open Graft the first time

Graft is signed ad hoc rather than notarized by Apple, so macOS blocks the very first launch. This
is a one-time approval.

**macOS 15 (Sequoia) and later**

1. Double-click **Graft** in Applications.
2. macOS refuses to open it. Click **Done**.
3. Open **System Settings → Privacy & Security** and scroll down.
4. Next to the message about Graft, click **Open Anyway**, authenticate, then confirm **Open**.

**macOS 13 (Ventura) and 14 (Sonoma)**

1. In Applications, right-click **Graft** and choose **Open**.
2. Click **Open** again in the dialog.

Graft has no Dock icon. Once it launches, a small icon appears in the **menu bar** at the top of the
screen.

## 4. Allow the two permissions

- **Local Network** — a system dialog appears on first launch. Choose **Allow**. Without it Graft
  cannot find the phone or reconnect.
- **Notifications** — optional. Allow them if you want phone alerts to appear on the Mac.

## 5. Pair the phone

1. On the Mac, click the Graft icon in the menu bar, then **Pair a phone**. A window with a QR code
   opens and stays valid for two minutes.
2. On the phone, open Graft and tap **Pair a Mac** (**Mac 연결하기** in Korean).
3. Scan the QR code with the phone camera.

No camera, or a camera that will not focus? Choose **Use a code instead** in the Mac window and type
the three values into the phone:

| Mac window | Phone field |
|---|---|
| Six-digit code, e.g. `042 817` | Six-digit code |
| First eight characters of the fingerprint, e.g. `Am_YijwV` | Fingerprint (8 characters) |
| IP address and port, e.g. `192.168.0.12:47800` | Mac IP address + Port |

When the phone accepts the code, both apps show **Connected**. The pairing is remembered: later
launches reconnect on their own while both apps are open and on the same network.

## If something does not work

| Symptom | What to check |
|---|---|
| The phone says "Looking for your Mac on this Wi-Fi" forever | Both devices on the same network name, not a guest network. Disable VPNs on either side. Turn off "client isolation" / "AP isolation" on the router. |
| The phone finds no Mac at all | Is Graft running? Look for its menu bar icon. Reopen it from Applications if not. |
| "Graft is damaged and cannot be opened" | The download was quarantined without the approval step. Run `xattr -dr com.apple.quarantine /Applications/Graft.app`, then open Graft again. |
| The Mac firewall asks about incoming connections | Allow Graft. It listens on the local network only. |
| The connection drops after a while | On Android, open Graft → **Settings → Background** and allow Graft to run without battery optimization. On the Mac, waking from sleep reconnects automatically. |
| Phone notifications do not reach the Mac | Grant notification access on Android (**Alerts** tab) and allow notifications for Graft in macOS System Settings. |
| The Mac app will not open on an older Mac | Check the chip: Apple menu → About This Mac. The published DMG is Apple Silicon only; Intel Macs need a source build. |

## Updating and removing

- **Update:** download the newer DMG and replace the app in Applications. Pairing survives an
  update. With Homebrew, `brew upgrade --cask graft`.
- **Remove:** quit Graft from its menu bar icon, move it from Applications to the Trash, then delete
  `~/Library/Application Support/Graft`, `~/Library/Preferences/kr.jjw.graft.mac.plist`, and the
  **Graft** item in Keychain Access if you also want to erase the device identity.
