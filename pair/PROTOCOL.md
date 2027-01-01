# How pairing works

`npm start` runs on a Linux machine and shows a server, such as `pat@laptop.local`, and a code. The person types the server into Shoji first, and the code once the machine has said it is ready. Or they scan a QR code that holds both. Everything goes through the machine's ordinary SSH server: there is no other server and no other port.

## The two temporary keys

While it waits, the machine lets in two extra P-256 keys, for 10 minutes at most. SSH only lets them run the answering side of `npm start`. They can't open a shell or forward anything.

**The ready key** is the same in every copy of Shoji, so it is no secret. Its private key is the SHA-256 of `shoji-pair 1 ready`. All it can do is ask whether the machine is ready to pair. Anyone who can reach the machine's SSH server can ask that too, and learns only that this user is pairing right now.

**The pairing key** is made from the code, on both sides, so the code itself is never sent:

1. The salt is the first 8 bytes of SHA-256 of `shoji-pair 1 <username>`.
2. The private key is 32 bytes of PBKDF2 with HMAC-SHA-256, 600,000 rounds, over the code and that salt.

The slow step and the salt make it impractical to work back from the public key to the code while the code is valid.

## The code

Ten characters from `0123456789ABCDEFGHJKMNPQRSTVWXYZ`, shown as `K7QF2-M9XBT`. That is 50 random bits. Before using it, the app makes it uppercase, drops everything else such as spaces and the dash, and reads `O` as `0`, and `I` and `L` as `1`.

## The QR code

It holds what the person would otherwise type, and nothing more:

```
shoji-pair:1/<code>/<username>/<port>/<address>/<address>
```

Every part is percent-encoded. There is one address, the one picked when `npm start` asked. It asks if it knows more than one, or if someone signed in to the machine over SSH, because then there may be a public address it can't know. Without a keyboard to ask with, all addresses are in there, best first. There are none if the person picked one the machine doesn't know, or if it knows none. It looks like a link that no app opens, so that other scanners don't offer to search the web for the code.

The app does step 1 at all addresses at once and goes on with the best one that is ready. If none leads anywhere, it asks for the server and keeps the code.

`npm start` only draws the QR code if the window can show all of it.

## The pairing sound

When `npm start` runs locally in a terminal and the machine has a built-in audio player (`pw-play`, `paplay`, `aplay` or `afplay`), pressing Space plays the same invitation as a 2–3 second sequence of audible two-tone chimes.

**Payload.** Packed compactly into at most 178 bytes:

1. One flags byte: version `1` in the high nibble (`0x10`), and bit `0` set when the port isn't 22.
2. Seven bytes holding the ten 5-bit code characters MSB-first, followed by six zero bits.
3. Two big-endian port bytes, only when bit `0` of the flags byte is set.
4. The UTF-8 username, prefixed with its 1-byte length.
5. Each address in order: `0x00` followed by four raw bytes for an IPv4 address, or a 1-byte length followed by UTF-8 bytes otherwise.

**Error correction.** Uses the same GF(256) Reed-Solomon field (`0x11d`, roots `2^0 ... 2^(P-1)`) as QR codes:

- **Header (6 bytes):** `[length, crc8(length)]` plus 4 parity bytes, where `crc8` uses polynomial `0x07` and seed `0x53`.
- **Body:** `payload`, a big-endian CRC-16-CCITT (`0x1021`, init `0xFFFF`) over `[length, ...payload]`, and `P = max(12, floor(((length + 2) * 2 + 9) / 10) * 2)` parity bytes.

**Audio.** 48 kHz mono, 1024-sample FFT bin grid (46.875 Hz/bin), 2048 samples per symbol (1792 active with 256-sample raised-cosine fades, 256 silence), padded with 150 ms of silence before and 100 ms after:

- **Preamble:** six symbols `[A, B, A, B, A, A]`, where `A` plays bins 30 and 102 (1406.25 Hz and 4781.25 Hz) and `B` plays bins 32 and 104 (1500 Hz and 4875 Hz).
- **Data:** each frame byte `i` is XORed with `((i * 113 + 73) ^ (i * 29)) & 0xff`, then sent as two simultaneous tones: bin `34 + 2 * highNibble` (1593.75–3000 Hz) and bin `68 + 2 * lowNibble` (3187.5–4593.75 Hz).

Once the app hears the invitation, it connects and pairs over SSH in the same way as a scanned QR code.

## Step 1: is the machine ready?

1. The app connects and notes the host key the server shows. It doesn't trust it yet, but from here on it accepts no other.
2. It signs in as `<username>` with the ready key and runs `ready 1`, without a terminal.
3. The machine answers `ready 1`.

A shell may print a greeting before any answer, so the app only reads the last line that isn't empty.

## Step 2: the code

1. The app signs in with the pairing key and runs:

   ```
   pair 1 <host key type> <host key> ecdsa-sha2-nistp256 <device key> <device>
   ```

   Both keys are written as in `authorized_keys`. The last word says what the device is, such as `iphone`, in letters, digits and dashes.
2. The machine checks that the host key is one of its own, adds the device key, takes both temporary keys out and answers:

   ```
   paired 1 <signature>
   ```

   The signature is base64 of a DER ECDSA signature with SHA-256, made with the pairing key over `shoji-pair 1 <host key type> <host key> ecdsa-sha2-nistp256 <device key>`, without a line end.
3. The app checks the signature with the pairing key. Only a machine that knows the code can make it, so now the app trusts the host key and saves the server. **Without a valid signature it must save nothing.**

After that the app signs in with its own key, and the machine needs nothing but SSH.

## When it doesn't work

| What the app sees | What it means |
|---|---|
| The ready key is rejected | SSH works, but nothing is waiting to pair for that username |
| The pairing key is rejected | The code is wrong, used or expired |
| `refused wrong-server` | The host key isn't this machine's, so someone may be in between |
| `refused used` | Another device just used the code |
| `refused failed` | The machine couldn't change `authorized_keys` |
| `refused unsupported`, or anything else | The two sides speak different versions |
| The connection closes before signing in | Recent versions of OpenSSH turn an address away for a while, often under a minute, after two or three rejected keys |

## On the machine

`npm start` keeps the code and the pairing key in memory only. SSH starts `src/answer.js` for each temporary key, which passes the question to the waiting `npm start` through a socket only that user can reach. So nothing can pair once `npm start` has stopped, even if it couldn't tidy up.

Its two lines in `authorized_keys` end in `shoji-pair-until-<time>-<random>`. It takes them out when it stops, along with any that an earlier run left behind.
