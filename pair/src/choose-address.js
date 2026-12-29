/** Lets the person pick one of the addresses. Without a keyboard, or a choice to make, it gives them all. */
export async function chooseAddress(addresses) {
  if (addresses.length < 2 || !process.stdin.isTTY || !process.stdout.isTTY) return addresses;

  const names = addresses.map(({ address }) => address ?? 'another one');
  const width = Math.max(...names.map((name) => name.length));
  console.log(`
Which address should your device use?

${addresses.map(({ note }, index) => `  ${index + 1}  ${names[index].padEnd(width)}   ${note}`).join('\n')}

Press a number, or Enter for 1.`);

  while (true) {
    const key = await readKey();
    const chosen = key === '\r' || key === '\n' ? addresses[0] : addresses[key - 1];
    if (chosen) return [chosen];
  }
}

/** Waits for one key. Raw mode gives it without Enter, but then Ctrl+C is a key like any other. */
function readKey() {
  const { stdin } = process;
  return new Promise((resolve) => {
    stdin.setRawMode(true);
    stdin.once('data', (data) => {
      stdin.setRawMode(false);
      stdin.pause();
      const key = data.toString();
      if (key === '\x03' || key === '\x04') process.exit();
      resolve(key);
    });
    stdin.resume();
  });
}
