# Third-party notices

The Shoji Android app includes the components below. Each keeps its own copyright and license. The license texts are in [`app/src/main/assets/licenses/`](app/src/main/assets/licenses) and ship inside the APK.

## Terminal code

`terminal-emulator/` and `terminal-view/` come from [termux/termux-app](https://github.com/termux/termux-app), which is based on [Android Terminal Emulator](https://github.com/jackpal/Android-Terminal-Emulator). They were copied through [briqt/moke-terminal](https://github.com/briqt/moke-terminal), which changed them first. Both folders are under the [Apache License 2.0](app/src/main/assets/licenses/Apache-2.0.txt), with this [notice](app/src/main/assets/licenses/AndroidTerminalEmulator-NOTICE.txt).

Changes from Termux, each marked at the top of the file:

| File | Change | By |
|---|---|---|
| `TerminalSession` | Local shell replaced by a pluggable connection; `JNI` and its C code removed | moke-terminal |
| `TerminalTransport` | New file: the connection interface | moke-terminal |
| `TerminalEmulator` | More mouse tracking, bracketed paste state | moke-terminal |
| `TerminalRenderer` | Line and letter spacing | moke-terminal |
| `TextSelectionCursorController` | "More…" item removed from the text selection menu | moke-terminal |
| `TerminalView` | Spacing and scrolling, then Shift/Ctrl+Enter and find | moke-terminal, Shoji |
| `KeyHandler` | Shift+Enter and Ctrl+Enter | Shoji |
| `TerminalBuffer` | Find in scrollback | Shoji |

## Font

[JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) is under the [SIL Open Font License 1.1](app/src/main/assets/licenses/JetBrainsMono-OFL.txt).

## Libraries

| Component | License |
|---|---|
| [sshj](https://github.com/hierynomus/sshj) | [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt), with this [notice](app/src/main/assets/licenses/sshj-NOTICE.txt) |
| [asn-one](https://github.com/hierynomus/asn-one) | [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt) |
| [Bouncy Castle](https://www.bouncycastle.org/) | [MIT](app/src/main/assets/licenses/BouncyCastle-LICENSE.txt) |
| [EdDSA-Java](https://github.com/str4d/ed25519-java) | CC0-1.0 |
| [SLF4J](https://www.slf4j.org/) | [MIT](app/src/main/assets/licenses/SLF4J-LICENSE.txt) |
| [Reorderable](https://github.com/Calvin-LL/Reorderable) | [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt) |
| AndroidX, Jetpack Compose, Compose Multiplatform and Material icons | [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt) |
| Protocol Buffers, inside AndroidX DataStore | [BSD-3-Clause](app/src/main/assets/licenses/protobuf-LICENSE.txt) |
| Kotlin, kotlinx, JetBrains annotations, Okio and Guava ListenableFuture | [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt) |
