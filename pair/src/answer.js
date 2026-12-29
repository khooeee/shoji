// SSH starts this in place of a shell when a device signs in with one of the temporary keys. It
// passes the device's request to the waiting `npm start`, and the reply back.
import { connect } from 'node:net';

const [role, socket] = process.argv.slice(2);
// Anyone can sign in with the well-known key, so what they ask for is never passed on.
const request = role === 'pair' ? process.env.SSH_ORIGINAL_COMMAND ?? '' : 'ready';

connect({ path: socket, allowHalfOpen: true })
  .on('error', () => process.exit(1))
  .end(request)
  .pipe(process.stdout);
