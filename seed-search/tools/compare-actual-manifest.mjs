// Compare independently generated Rust rows to actual Java game rows.
// Accepts only complete contiguous coverage of ordinary main floors in the baseline profile.
// Neither input is synthesized or inferred here; duplicates and properties must match.
import fs from 'node:fs';
import readline from 'node:readline';
const HEADER = 'generation\tseed\thero\tchallenges\tfloor\tsource\tgroup\titem\tlevel\tqty\tcursed\tfx';
const FLOORS = Array.from({length:24}, (_,i)=>i+1).filter(d=>d%5!==0);

async function* groups(path) {
  const lines = readline.createInterface({input:fs.createReadStream(path),crlfDelay:Infinity});
  let first = true, key = null, rows = [];
  for await (const line of lines) {
    if (first) {
      first = false;
      if (line !== HEADER) throw new Error(path + ': incompatible manifest header');
      continue;
    }
    const f = line.split('\t');
    if (f.length !== 12 || f[0] !== '3' || f[2] !== 'WARRIOR' || f[3] !== '0' ||
        !/^\d+$/.test(f[1]) || !FLOORS.includes(Number(f[4])) || !f[5] || !f[6] || !f[7] ||
        !/^-?\d+$/.test(f[8]) || !/^\d+$/.test(f[9]) || !['0','1'].includes(f[10]) || !f[11])
      throw new Error(path + ': malformed item row: ' + line);
    const k = f.slice(0,5).join('\t');
    if (key !== null && k !== key) { yield {key, rows:rows.sort()}; rows=[]; }
    key=k;
    rows.push(f.slice(5).join('\t'));
  }
  if (first) throw new Error(path + ': missing header');
  if (key !== null) yield {key, rows:rows.sort()};
}
const [java, rust, startText='0', countText='10000'] = process.argv.slice(2);
const start=Number(startText), count=Number(countText);
if (!java||!rust||!Number.isSafeInteger(start)||start<0||!Number.isInteger(count)||count<1||count>10000)
  throw new Error('Usage: node compare-actual-manifest.mjs java.tsv rust.tsv [start=0] [count=10000]');
if (fs.realpathSync(java) === fs.realpathSync(rust)) throw new Error('Expected independent Java and Rust files');
const actual=groups(java), prediction=groups(rust);
let total=0;
for(let seed=start;seed<start+count;seed++) for(const floor of FLOORS) {
  const key=['3',seed,'WARRIOR','0',floor].join('\t');
  const [a,b]=await Promise.all([actual.next(),prediction.next()]);
  if (a.done || b.done || a.value.key!==key || b.value.key!==key)
    throw new Error('Missing/out-of-order coverage at '+key+'; actual='+a.value?.key+' predicted='+b.value?.key);
  const aa=a.value.rows, bb=b.value.rows;
  for(let i=0;i<Math.max(aa.length,bb.length);i++) {
    if (aa[i]!==bb[i]) throw new Error('Mismatch seed '+seed+' floor '+floor+' row '+i+'\nJava: '+(aa[i]??'<missing>')+'\nRust: '+(bb[i]??'<missing>'));
  }
  total+=aa.length;
}
const [endA,endB]=await Promise.all([actual.next(),prediction.next()]);
if (!endA.done || !endB.done) throw new Error('Unexpected additional rows');
console.log('PASS: '+count+' seeds, '+(count*FLOORS.length)+' ordinary floors, '+total+' exact item rows (baseline profile only)');
