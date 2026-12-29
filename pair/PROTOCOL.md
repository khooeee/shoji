# How pairing works

`shoji-pair` runs on a Linux machine and shows a server line, such as `pat@laptop.local`, and a code. The person types both into Shoji. Everything after that is ordinary SSH: there is no other server and no other port.

## The code

Ten characters from `0123456789ABCDEFGHJKMNPQRSTVWXYZ`, shown as `K7QF2-M9XBT`. That is 50 random bits. Before using it, the app makes it uppercase, drops everything else such as spaces and the dash, and reads `O` as `0`, and `I` and `L` as `1`.

## The pairing key

Both sides turn the code into the same P-256 key, so the code itself is never sent.

1. The salt is the first 8 bytes of SHA-256 of `shoji-pair 1 <username>`.
2. The private key is 32 bytes of PBKDF2 with HMAC-SHA-256, 600,000 rounds, over the code and that salt.

The slow step and the salt make it impractical to work back from the public key to the code while the code is valid. The machine allows this key for 10 minutes, and only to run the answering side of `shoji-pair`. It can't open a shell or forward anything.

## Pairing

1. The app connects and notes the host key the server shows. It doesn't trust it yet.
2. It signs in as `<username>` with the pairing key and runs one command, without a terminal:

   ```
   pair 1 <host key type> <host key> <device key type> <device key> <label>
   ```

   Both keys are written as in `authorized_keys`. The device key is `ecdsa-sha2-nistp256` or `ssh-ed25519`. The label says what the device is, such as `iphone`, in letters, digits and dashes.
3. The machine checks that the host key is one of its own, adds the device key, takes the pairing key out and answers on one line:

   ```
   paired 1 <signature>
   ```

   The signature is base64 of a DER ECDSA signature with SHA-256, made with the pairing key over `shoji-pair 1 <host key type> <host key> <device key type> <device key>`, without a line end.
4. The app checks the signature with the pairing key. Only a machine that knows the code can make it, so now the app trusts the host key and saves the server. **Without a valid signature it must save nothing.**

After that the app signs in with its own key, and the machine needs nothing but SSH.

## When it doesn't work

| What the app sees | What it means |
|---|---|
| The pairing key is rejected | The code is wrong, used or expired, or the username is wrong |
| `refused wrong-server` | The host key isn't this machine's, so someone may be in between |
| `refused used` | Another device is using the code right now |
| `refused unsupported` | The request or a key type isn't one this version knows |
| `refused failed` | The machine couldn't change `authorized_keys` |
| The connection closes before signing in | Recent versions of OpenSSH turn an address away for a while, often under a minute, after two or three wrong codes |
