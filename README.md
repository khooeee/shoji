# Shoji

SSH client for Android and iOS. The Android app is tuned for the Daylight DC-1's greyscale Live Paper display. The iOS app is just getting started.

A shoji is a Japanese paper screen that lets daylight through.

The Android app lives in [`android/`](android), the iPhone and iPad app in [`ios/`](ios), and the command that pairs a device with a machine in [`pair/`](pair).

## Android features

- Multiple concurrent sessions
- Sign in with a password, or with a key that is made on the device and never leaves it
- Checks each server's identity: asks the first time you connect, and warns you if it changes
- Customize start command per host (e.g. `cd ~/code && tmux`)
- Hosts & sessions can be reordered by dragging
- Double press the session tab to rename it
- Keyboard driven
  - Ctrl+Tab / Ctrl+Shift+Tab to cycle sessions
  - Ctrl+Shift+N to open a new session
  - Ctrl+Shift+R to rename the current session
  - Ctrl+Shift+F to find text in the current session's scrollback
  - Ctrl+Shift+V to paste from clipboard
- Extra-keys bar for Esc / Tab / Ctrl / Alt / arrows (shown with the soft keyboard)
- Pinch-to-zoom font size

## iOS features

- Multiple concurrent sessions: go back to the server list or tap the title to switch, rename or close them
- Sign in with a password, or with a key that never leaves the device and is unlocked with Face ID, Touch ID or the passcode
- Checks each server's identity: asks the first time you connect, and warns you if it changes
- Optional start command per server (e.g. `tmux new -A -s main`)
- Connects again by itself when you return to the app or change networks, and runs the start command again. Earlier output stays on screen
- Pinch to change the text size, for all sessions at once
- Follows light and dark mode
- Keyboard shortcuts, also in the iPad's menu bar
  - Ctrl+Tab / Ctrl+Shift+Tab to cycle sessions
  - Ctrl+Shift+N to go to the server list for a new session
  - Ctrl+Shift+R to rename the current session

Servers need an Ed25519 or ECDSA host key and AES-GCM encryption, which any OpenSSH from the last ten years has.

## Pair a device

`shoji-pair` lets a phone or tablet sign in to a Mac or Linux machine with its own key, without copying keys or typing a password. **The apps can't use it yet.** Their side comes next.

Install it once on the machine:

```bash
curl -fsSLO https://raw.githubusercontent.com/khooeee/shoji/main/pair/shoji-pair
sudo install -d /usr/local/bin
sudo install -m 755 shoji-pair /usr/local/bin/shoji-pair
rm shoji-pair
```

Then run `shoji-pair` for each device you add. It shows a server and a code to type into Shoji, and stops by itself once the device is paired or after 10 minutes. From then on the machine only needs its SSH server. If that isn't on port 22, run `shoji-pair -p 2222`.

It uses tools that Macs and most Linux systems already have. [How pairing works](pair/PROTOCOL.md) has the details.

To remove a device, delete its line from `~/.ssh/authorized_keys`. It ends with the kind of device and the date, such as `shoji-iphone-2026-12-28`.

## Build for Android

Requires JDK 17+ and Android SDK (platform 34).

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
cd android
./gradlew :app:assembleDebug
```

APK:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

### Sideload on DC-1

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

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

## License

Shoji app code is [MIT](LICENSE).

The terminal code in `android/terminal-emulator` and `android/terminal-view` is **Apache-2.0**, from [termux/termux-app](https://github.com/termux/termux-app). See the third-party notices for [Android](android/THIRD_PARTY_NOTICES.md) and [iOS](ios/THIRD_PARTY_NOTICES.md).
