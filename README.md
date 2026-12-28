# Shoji

SSH client for Android, tuned for the Daylight DC-1's greyscale Live Paper display. An iOS app is planned in this repo.

A shoji is a Japanese paper screen that lets daylight through.

The Android app lives in [`android/`](android).

## Features

- Multiple concurrent sessions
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

## Build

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

## Sideload on DC-1

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

## License

Shoji app code is [MIT](LICENSE).

The terminal code in `android/terminal-emulator` and `android/terminal-view` is **Apache-2.0**, from [termux/termux-app](https://github.com/termux/termux-app). See [third-party notices](android/THIRD_PARTY_NOTICES.md) for it, the font and the libraries.
