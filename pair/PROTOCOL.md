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
