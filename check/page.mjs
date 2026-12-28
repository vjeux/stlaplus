import { start, parallel } from './stla.mjs';

const $ = id => document.getElementById(id);

// A server that cannot send the headers for shared memory: isolate.js adds them, from the second time that the page loads.
if (globalThis.crossOriginIsolated === false && navigator.serviceWorker) {
  try {
    if (!sessionStorage.isolated) {
      sessionStorage.isolated = 'tried';
      await navigator.serviceWorker.register('isolate.js');
      await navigator.serviceWorker.ready;
      location.reload();
    }
  } catch { /* Then the threads take turns. */ }
}

$('spec').value = `---- MODULE Counter ----
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == x < 10 /\\ x' = x + 1
Spec == Init /\\ [][Next]_x /\\ WF_x(Next)

Small == x < 8
Reaches == <>(x = 10)
====
`;
$('cfg').value = 'SPECIFICATION Spec\nINVARIANT Small\nPROPERTY Reaches\n';
if (parallel()) $('workers').value = Math.min(4, navigator.hardwareConcurrency || 1);
else { $('workers').disabled = true; $('workers').title = 'This page may not share memory between workers.'; }

// ---------------------------------------------------------------- files

let others = {}; // modules beside the one on the page
const nameOf = text => /-{4,}\s*MODULE\s+(\w+)/.exec(text)?.[1];

$('files').onchange = async () => {
  const texts = {};
  for (const f of $('files').files) texts[f.name] = await f.text();
  const names = Object.keys(texts), cfg = names.find(n => n.endsWith('.cfg'));
  const main = names.find(n => n === cfg?.replace(/cfg$/, 'tla')) ?? names.find(n => n.endsWith('.tla'));
  if (main) $('spec').value = texts[main];
  if (cfg) $('cfg').value = texts[cfg];
  others = Object.fromEntries(names.filter(n => n !== main && n !== cfg).map(n => [n, texts[n]]));
  $('others').hidden = !Object.keys(others).length;
  $('others').textContent = 'Also there: ' + Object.keys(others).join(', ');
};

function offer(files) {
  $('made').replaceChildren('Files made: ');
  $('made').hidden = !Object.keys(files).length;
  for (const [name, data] of Object.entries(files)) {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([data]));
    a.download = a.textContent = name;
    $('made').append(a, ' ');
  }
}

// ---------------------------------------------------------------- running

let module = null, running = null;

/** Gets the program once, and says how far that is. */
async function load() {
  const r = await fetch('stla.wasm.gz');
  if (!r.ok) throw new Error('The checker could not be loaded: ' + r.status);
  let n = 0;
  const count = new TransformStream({ transform(b, c) { n += b.length; $('state').textContent = `Loading, ${(n / 1e6).toFixed(1)} MB`; c.enqueue(b); } });
  const body = r.body.pipeThrough(count).pipeThrough(new DecompressionStream('gzip'));
  return WebAssembly.compileStreaming(new Response(body, { headers: { 'content-type': 'application/wasm' } }));
}

const MEANING = { 0: 'No error found', 10: 'An assumption is false', 11: 'Deadlock', 12: 'An invariant is violated', 13: 'A temporal property is violated', 14: 'An assertion failed', 150: 'The module has errors', 151: 'The configuration has errors' };

function busy(is) { $('stop').disabled = !is; for (const id of ['check', 'parse', 'pcal']) $(id).disabled = is; }

async function go(args, after) {
  const name = nameOf($('spec').value);
  if (!name) { $('state').textContent = 'The module needs a first line like ---- MODULE Name ----'; return; }
  const out = $('out'), decoders = { 1: new TextDecoder(), 2: new TextDecoder() };
  out.textContent = '';
  offer({});
  busy(true);
  let result = {}, seconds = 0;
  try {
    module ??= await load();
    $('state').textContent = 'Running';
    const t = performance.now();
    running = start({
      module, args: args(name), files: { ...others, [name + '.tla']: $('spec').value, [name + '.cfg']: $('cfg').value },
      out(fd, bytes) {
        const atEnd = out.scrollTop + out.clientHeight > out.scrollHeight - 30;
        out.append(decoders[fd].decode(bytes, { stream: true }));
        if (atEnd) out.scrollTop = out.scrollHeight;
      },
    });
    result = await running.done;
    seconds = (performance.now() - t) / 1000;
  } catch (e) { result = { code: -1, error: String(e), files: {} }; }
  running = null;
  if (result.error) out.append('\n' + result.error);
  $('state').textContent = result.code === null ? 'Stopped' : result.code < 0 ? 'The checker ended early' : `${MEANING[result.code] ?? 'Exit code ' + result.code}, ${seconds.toFixed(1)} s`;
  busy(false);
  after?.(result, name);
  // What lies in a directory is TLC's own: the states that it found.
  offer(Object.fromEntries(Object.entries(result.files).filter(([n]) => !n.includes('/'))));
}

$('check').onclick = () => go(name => ['tlc', '-workers', $('workers').value, name]);
$('parse').onclick = () => go(name => ['sany', name + '.tla']);
$('pcal').onclick = () => go(name => ['pcal', name + '.tla'], (r, name) => {
  // The translator writes into the files that it read.
  for (const [id, file] of [['spec', name + '.tla'], ['cfg', name + '.cfg']]) if (r.files[file]) { $(id).value = new TextDecoder().decode(r.files[file]); delete r.files[file]; }
});
$('stop').onclick = () => running?.stop();
