// Runs the TLA+ tools in workers of a page. If they can share memory, each thread of the program has a worker of its own, and
// one more has the files. Otherwise all threads take turns in one worker.

/** Whether threads can run at the same time. Pages need two headers for that: see `serve` in build.mjs, and isolate.js. */
export const parallel = () => typeof SharedArrayBuffer === 'function' && globalThis.crossOriginIsolated !== false;

/** Memory for the program. Only what it uses counts, but not every machine gives away 4 GB of addresses. */
export function makeMemory(bytes) {
  const initial = Math.ceil(bytes / 65536);
  let last;
  for (const maximum of [65536, 49152, 32768]) if (maximum >= initial) try { return new WebAssembly.Memory({ initial, maximum, shared: true }); } catch (e) { last = e; }
  throw last;
}

/** The most megabytes for `heapMb`. The allocator has no larger pieces. */
export const MOST = 1900;

/**
 * Starts a tool in a directory with some files.
 *
 * - `module`: stla.wasm, compiled
 * - `args`: as on the command line, for example ['tlc', '-workers', '4', 'Spec']
 * - `files`: texts or bytes by name, for example { 'Spec.tla': '...', 'Spec.cfg': '...' }
 * - `heapMb`: memory for Java objects; `processors`: what the program takes for their number
 * - `out`: is called with 1 (output) or 2 (errors) and bytes
 *
 * `done` is a promise of the exit `code`, the `files` that the program made or changed, and `error` if it could not go on.
 * `stop` ends the program at once; the code is null then.
 */
export function start({ module, args, files = {}, heapMb = 1024, processors = navigator.hardwareConcurrency || 1, out = () => {}, cwd = '/work', threads = parallel(),
  spawn = () => new Worker(new URL('worker.mjs', import.meta.url), { type: 'module' }), host = new URL('host.mjs', import.meta.url).href }) {
  const all = [], idle = [], heap = Math.min(heapMb, MOST) * 1048576, bytes = heap + 100 * 1048576;
  let settle, over = false;
  const done = new Promise(r => { settle = r; });
  const end = result => { over = true; for (const w of all) w.terminate(); settle(result); };
  const inside = Object.fromEntries(Object.entries(files).map(([name, data]) => [cwd + '/' + name, data]));
  // If several workers begin at once and nothing of worker.mjs is there yet, Safari on an iPhone only starts one of them, and does not say why.
  // Nothing has run in the others then, so they get another try.
  const make = (job, tries = 5) => {
    const w = spawn();
    let there = false;
    all.push(w);
    w.onmessage = ({ data: d }) => {
      if (d.here) there = true;
      else if (d.bytes) out(d.fd, d.bytes);
      else if (d.fork) give({ be: 'thread', ...shared, id: d.fork, world: d.world });
      else if (d.idle) idle.push(w);
      else if (d.error) end({ code: -1, error: d.error, files: {} });
      else end({ code: d.end, files: d.files });
    };
    w.onerror = e => {
      if (e.message || there || tries < 2) end({ code: -1, error: e.message || 'A worker did not start.', files: {} });
      else { w.terminate(); setTimeout(() => over || make(job, tries - 1), 20); }
    };
    w.postMessage(job);
  };
  const give = job => { const w = idle.pop(); if (w) w.postMessage(job); else make(job); };
  const about = { module, processors, cwd, host };
  let shared;
  if (threads) {
    shared = { ...about, memory: makeMemory(bytes), control: new SharedArrayBuffer(8640) };
    make({ be: 'files', ...shared, files: inside });
    make({ be: 'thread', ...shared, args, heap });
  } else make({ be: 'turns', ...about, bytes, args, heap, files: inside });
  return { done, stop: () => end({ code: null, files: {} }) };
}
