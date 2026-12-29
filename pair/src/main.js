// What `npm start` runs. It only checks Node's version, in words an old one still understands.
if (Number(process.versions.node.split('.')[0]) < 18) {
  console.error(`This needs Node 18 or later, and you have ${process.version}.`);
  process.exitCode = 1;
} else {
  import('./pair.js');
}
