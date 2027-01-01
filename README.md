# Shoji

SSH client for Android and iOS. The Android app is tuned for the Daylight DC-1's greyscale Live Paper display. The iOS app is just getting started.

A shoji is a Japanese paper screen that lets daylight through.

The Android app lives in [`android/`](android), the iPhone and iPad app in [`ios/`](ios), and the command that pairs a device with a machine in [`pair/`](pair).

## Android features

- Pair with a Linux machine by sound or by typing a short code
- Multiple concurrent sessions: tap the title to switch, rename or close them, or to open a new one. With two or more, they also show as tabs
- Sign in with a password, or with a key that is made on the device and never leaves it
- Checks each server's identity: asks the first time you connect, and warns you if it changes
- Says why a connection failed or was lost, and tries again when you ask. Earlier output stays on screen
- Optional start command per server: type your own (e.g. `cd ~/code && tmux`) or pick `tmux new -As session` from the menu
- Open sessions and servers together on the first screen. The **⋮** on each one renames, closes, edits or deletes it
- Servers & sessions can be reordered by dragging
- Double press the session tab to rename it
- Keyboard driven
  - Ctrl+Tab / Ctrl+Shift+Tab to cycle sessions
  - Ctrl+Shift+N to open a new session
  - Ctrl+Shift+R to rename the current session
  - Ctrl+Shift+V to paste from clipboard
- Extra-keys bar for Esc / Tab / Ctrl / Alt / arrows (shown with the soft keyboard)
- Pinch-to-zoom font size

## iOS features

- Pair with a Linux machine by scanning a QR code, by sound, or by typing a short code
- Multiple concurrent sessions: go back to the server list or tap the title to switch, rename or close them
- Sign in with a password, or with a key that stays on the device and works while the device is unlocked
- Checks each server's identity: asks the first time you connect, and warns you if it changes
- Optional start command per server: type your own or pick `tmux new -As session` from the menu
- Connects again by itself when you return to the app or change networks, and runs the start command again. Earlier output stays on screen
- Pinch to change the text size, for all sessions at once
- Follows light and dark mode
- Keyboard shortcuts, also in the iPad's menu bar
  - Ctrl+Tab / Ctrl+Shift+Tab to cycle sessions
  - Ctrl+Shift+N to go to the server list for a new session
  - Ctrl+Shift+R to rename the current session

If your previous version of Shoji asked you to unlock your key, pair each server again or use **Edit Server** → **Copy Public Key** to install the new public key. Once you can sign in, remove the old key from `~/.ssh/authorized_keys` on the server.

Servers need an Ed25519 or ECDSA host key and AES-GCM encryption, which any OpenSSH from the last ten years has.

## Pair a device

Pairing lets a phone or tablet sign in to your Linux machine with its own key, without copying keys or typing a password. The machine needs an SSH server and Node 18 or later.

1. On the machine:

   ```bash
   git clone https://github.com/khooeee/shoji.git
   cd shoji/pair
   npm start
   ```

   If the machine has more than one address, press the number of the one your device should use. A Tailscale address comes first, because it works at home and away. Then it shows a server, such as `pat@laptop.local`, a code, and a QR code that holds both, and lets you press Space to play the pairing sound. It uses no packages, so there is no need for `npm install`.
2. In Shoji, tap **+**:
   - On an iPhone or iPad, tap **Scan QR Code** and point the camera at it.
   - Or tap **Pair by Sound** and press Space on the machine to play the pairing sound.
   - Or type the server and go on. Shoji checks that the machine is ready to pair. Then type the code.

A terminal opens, and `npm start` stops by itself. If there is no QR code, make the terminal window bigger and run `npm start` again.

Do this once for each device. From then on the machine only needs its SSH server, so you can delete the `shoji` folder. The code works once, for 10 minutes. If SSH isn't on port 22, run `npm start -- -p 2222`.

[How pairing works](pair/PROTOCOL.md) has the details. For other servers, choose **Enter by hand** in step 2.

To remove a device, delete its line from `~/.ssh/authorized_keys`. It ends with the kind of device and the date, such as `shoji-iphone-2026-12-28`.

## Build for Android

Requires JDK 17+ and Android SDK (platform 36).

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
cd android
./gradlew :app:assembleRelease
```

APK:

```text
android/app/build/outputs/apk/release/app-release.apk
```

### Sideload on DC-1

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

### Google Play internal testing

Use the same upload key for every release of `com.khooeee.shoji`. Keep it and its password out of Git and back them up securely. For each update, increase `versionCode` in `android/app/build.gradle.kts`.

From `android/`, set `UPLOAD_KEYSTORE` to the absolute path of your keystore and `UPLOAD_ALIAS` to the key's alias. Sign the bundle when prompted for the password.

```bash
./gradlew :app:bundlePlay
cd app/build/outputs/bundle/play
jarsigner -keystore "$UPLOAD_KEYSTORE" -signedjar shoji.aab app-play.aab "$UPLOAD_ALIAS"
jarsigner -verify shoji.aab
```

Upload `shoji.aab` in Play Console under **Test and release → Testing → Internal testing**. Add the testers' Google accounts and share the opt-in link.

Sideloaded and Play builds use different signing keys. Before uninstalling a sideloaded build to switch to Play, save the server details and make sure you can pair again. Uninstalling removes the device key.

## Build for iOS

Requires Xcode 27 and [XcodeGen](https://github.com/yonaskolb/XcodeGen). The app runs on iOS 26 or later.

```bash
cd ios
cp Config/Local.xcconfig.example Config/Local.xcconfig  # then add your signing team
make project
open Shoji.xcodeproj
```

The first time, Xcode asks to trust `SwiftTermBuildInfoPlugin`, which comes with the terminal library.

`make check` builds the app for the Simulator without launching it.

## Support and privacy

The [support page](https://khooeee.github.io/shoji/) and [privacy policy](https://khooeee.github.io/shoji/privacy/) are in [`docs/`](docs), which GitHub Pages publishes from `main`. The app and the app stores link to them, so keep their addresses. Update the policy in the same change when an app starts to store or send something new.

## License

Shoji app code is [MIT](LICENSE).

The terminal code in `android/terminal-emulator` and `android/terminal-view` is **Apache-2.0**, from [termux/termux-app](https://github.com/termux/termux-app). See the third-party notices for [Android](android/THIRD_PARTY_NOTICES.md) and [iOS](ios/THIRD_PARTY_NOTICES.md).
