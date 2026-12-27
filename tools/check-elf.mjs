// Inspect PT_LOAD alignment of unpacked native libraries, independent of ZIP alignment.
import fs from 'node:fs';
import path from 'node:path';
function inspect(file) {
  const b = fs.readFileSync(file);
  if (b.readUInt32LE() !== 0x464c457f || b[5] !== 1) throw Error('Expected little-endian ELF: ' + file);
  const wide = b[4] === 2;
  const start = wide ? Number(b.readBigUInt64LE(32)) : b.readUInt32LE(28);
  const stride = b.readUInt16LE(wide ? 54 : 42), count = b.readUInt16LE(wide ? 56 : 44);
  const loads = [];
  for(let i=0;i<count;i++) {
    const p = start + i*stride;
    if (b.readUInt32LE(p) === 1) loads.push(wide ? Number(b.readBigUInt64LE(p+48)) : b.readUInt32LE(p+28));
  }
  const minAlign = Math.min(...loads);
  console.log(path.basename(path.dirname(file)), path.basename(file), b.length, 'bytes, PT_LOAD min align', minAlign);
  if (!loads.length || wide && minAlign<16384) process.exitCode=1;
}
function walk(file) {
  if (fs.statSync(file).isDirectory()) for (const name of fs.readdirSync(file)) walk(path.join(file, name));
  else if(file.endsWith('.so')) inspect(file);
}
if (process.argv.length < 3) throw Error('Pass directories or ELF paths');
process.argv.slice(2).forEach(walk);
