// A worker of the page. The page tells it what to be: the one that has the files, a thread of the program, or the whole program
// with threads that take turns, for pages that may not share memory between workers.

import { makeMemory } from './stla.mjs';

const port = typeof WorkerGlobalScope !== 'undefined' ? globalThis : process.getBuiltinModule('node:worker_threads').parentPort;

// The calls about files. Threads ask the worker that has them, one call at a time.
const FILES = ['open', 'close', 'read', 'write', 'lseek', 'ftruncate', 'fsync', 'stat', 'lstat', 'fstat', 'access', 'unlink', 'rmdir', 'mkdir', 'rename', 'chmod', 'getdents64', 'readlink', 'end'];
const LONG = new Set(['read', 'write', 'lseek', 'getdents64', 'readlink']); // these answer with 64 bits
const ENOSYS = 38;

// Shared numbers: first how often each gate may be passed, then two locks and the state of the call. The last ones are the call itself, in words of 64 bits.
// There is a gate for each of the 2,000 threads, and some more: see runtime/thread.blood.
const GATES = 2100, CALLER = 2100, STARTER = 2101, STATE = 2102, NEVER = 2103, CALL = 1060;
const IDLE = 0, ASKED = 1, ANSWERED = 2;

const STACK = 16 << 20;   // memory for the locals of a thread that need an address
const SPARE = 1 << 20;    // of that, what is left when a StackOverflowError has to be made

/** A function whose frame on the engine's stack has 16 bytes for each slot: calling it tells whether so much is left. */
function frame(slots) {
  const u = v => { const r = []; do { const c = v & 127; v >>>= 7; r.push(v ? c | 128 : c); } while (v); return r; };
  const s = v => { const r = []; for (;;) { const c = v & 127; v >>= 7; if (v === (c & 64 ? -1 : 0)) return [...r, c]; r.push(c | 128); } };
  const section = (id, b) => [id, ...u(b.length), ...b];
  // big(x) is 1 if x is 0. Otherwise it keeps x, x + 1, ... as vectors across a call, so the engine needs room for all of them.
  const big = [0, 0x20, 0, 0x45, 0x04, 0x40, 0x41, 1, 0x0f, 0x0b];
  for (let i = 0; i < slots; i++) big.push(0x20, 0, 0x41, ...s(i), 0x6a, 0xfd, 0x11);
  big.push(0x20, 0, 0x41, 1, 0x6b, 0x10, 0, 0xfd, 0x11);
  for (let i = 0; i < slots; i++) big.push(0xfd, 0xae, 0x01);
  big.push(0xfd, 0x1b, 0, 0x0b);
  const bytes = [0, 0x61, 0x73, 0x6d, 1, 0, 0, 0, ...section(1, [1, 0x60, 1, 0x7f, 1, 0x7f]), ...section(3, [1, 0]), ...section(7, [1, 1, 0x66, 0, 0]), ...section(10, [1, ...u(big.length), ...big])];
  return new WebAssembly.Instance(new WebAssembly.Module(Uint8Array.from(bytes))).exports.f;
}

/** What the program imports, apart from threads and files. `my` has its exports. */
function common(my, memory, processors) {
  // Another worker may have made the memory larger, and this one does not know it yet.
  const upTo = end => { if (end > memory.buffer.byteLength) memory.grow(0); return memory.buffer; };
  const view = p => new DataView(upTo((p >>> 0) + 64));
  const none = () => { view(0).setInt32(my.x.stla_errno(), ENOSYS, true); return -1; };
  const real = new Float32Array(1), half = new Uint32Array(real.buffer);
  const env = {
    stla_getpid: () => 1,
    stla_isatty: () => 0, stla_read_in: () => -1n, stla_write_from: () => -1n, stla_put_bytes: () => {},
    stla_nanosleep: () => 0,
    // Workers start at different times, so what `performance.now()` says is not enough.
    stla_clock_gettime: (id, p) => {
      const t = id === 0 ? Date.now() : performance.timeOrigin + performance.now(), v = view(p);
      v.setBigInt64(p >>> 0, BigInt(Math.floor(t / 1000)), true);
      v.setBigInt64((p >>> 0) + 8, BigInt(Math.floor(t % 1000 * 1e6)), true);
      return 0;
    },
    stla_affinity: () => -1,
    // As a processor does it: 1 / x with 12 bits. Which ones differs from one kind of processor to the other.
    stla_reciprocal: (x) => { half[0] = x; real[0] = Math.round(4096 / real[0]) / 4096; return half[0]; },
    stla_processor: () => 0, stla_times: () => 0n, stla_code: () => 0n, stla_code_free: () => {}, stla_block: () => 0n, stla_large: () => {}, stla_leave: () => {}, stla_drop: () => {}, stla_get64: () => 0n, stla_put64: () => {}, stla_get32: () => 0, stla_put32: () => {}, stla_move: () => {}, stla_fill: () => {}, stla_heap: () => 0n, stla_extend: () => -1, stla_give_back: () => {}, stla_enter: () => 0n,
    stla_sysconf: id => BigInt(id === 84 ? processors : 65536),
    stla_getrandom: (p, n) => {
      const b = new Uint8Array(n);
      for (let i = 0; i < n; i += 65536) crypto.getRandomValues(b.subarray(i, i + 65536));
      new Uint8Array(upTo((p >>> 0) + n)).set(b, p >>> 0);
      return BigInt(n);
    },
    stla_memchr: (p, c, n) => { const i = new Uint8Array(upTo((p >>> 0) + Number(n)), p >>> 0, Number(n)).indexOf(c & 255); return BigInt(i < 0 ? 0 : (p >>> 0) + i); },
    stla_poll: p => { view(p).setInt16((p >>> 0) + 6, 1, true); return 1; },
    stla_here: () => BigInt(my.x.__stack_pointer.value >>> 0),
    stla_low: () => BigInt(my.low + SPARE),
    // No locales. These answer with addresses.
    stla_newlocale: () => 0n, stla_uselocale: () => 0n, stla_nl_langinfo_l: () => 0n, stla_strerror_l: () => 0n, stla_gai_strerror: () => 0n, stla_strlen: () => 0n,
    memory,
  };
  return new Proxy(env, { get: (t, name) => t[name] ?? none });
}

/** Makes the program. Its arguments lie in memory for that. */
function boot(x, memory, args, heap) {
  const text = new TextEncoder().encode(args.map(a => a + '\n').join('')), p = x.blood_alloc(text.length + 1, 16) >>> 0;
  new Uint8Array(memory.buffer).set(text, p);
  x.__wasm_call_ctors?.();
  const world = x.stla_boot(p, text.length, heap);
  x.blood_free(p, text.length + 1);
  return world;
}

// ---------------------------------------------------------------- one worker for each thread

const lock = (c, i) => { while (Atomics.compareExchange(c, i, 0, 1) !== 0) Atomics.wait(c, i, 1, 50); };
const unlock = (c, i) => { Atomics.store(c, i, 0); Atomics.notify(c, i, 1); };

let mine = null; // of this worker: a thread that ends leaves it for the next one

function join({ module, memory, control, processors }) {
  const c = new Int32Array(control), d = new Float64Array(control);
  const my = { c, low: 0, x: null };
  const ask = (op, a, b, e) => {
    lock(c, CALLER);
    d[CALL] = op; d[CALL + 1] = a; d[CALL + 2] = b; d[CALL + 3] = e; d[CALL + 4] = my.x.stla_errno();
    Atomics.store(c, STATE, ASKED);
    Atomics.notify(c, STATE);
    for (let i = 0; i < 500 && Atomics.load(c, STATE) !== ANSWERED; i++);
    while (Atomics.load(c, STATE) !== ANSWERED) Atomics.wait(c, STATE, ASKED);
    const r = d[CALL + 5];
    Atomics.store(c, STATE, IDLE);
    unlock(c, CALLER);
    return r;
  };
  const env = common(my, memory, processors), all = {};
  FILES.forEach((name, op) => { all['stla_' + name] = LONG.has(name) ? (a, b, e) => BigInt(ask(op, a, Number(b ?? 0), Number(e ?? 0))) : (a, b, e) => ask(op, a, Number(b ?? 0), Number(e ?? 0)); });
  my.end = code => { ask(FILES.length - 1, code, 0, 0); for (;;) Atomics.wait(c, NEVER, 0); };
  const much = frame(5000), little = frame(2500);
  Object.assign(all, {
    stla_acquire: (g, nanos) => {
      const until = nanos > 0n ? performance.now() + Number(nanos) / 1e6 : Infinity;
      for (;;) {
        const n = Atomics.load(c, g);
        if (n > 0) { if (Atomics.compareExchange(c, g, n, n - 1) === n) return 1; continue; }
        const left = until - performance.now();
        if (left <= 0) return 0;
        Atomics.wait(c, g, 0, left);
      }
    },
    stla_release: g => { Atomics.add(c, g, 1); Atomics.notify(c, g, 1); },
    stla_back: () => {},
    stla_fork: id => port.postMessage({ fork: id, world: my.world }),
    stla_room: spare => { try { return (spare ? little : much)(0); } catch { return 0; } },
    stla_exit: code => my.end(code),
  });
  const imports = {};
  for (const i of WebAssembly.Module.imports(module)) imports[i.name] = all[i.name] ?? env[i.name];
  my.x = new WebAssembly.Instance(module, { env: imports }).exports;
  // All instances begin with the same stack, so one at a time may use it, to make its own.
  lock(c, STARTER);
  const low = my.x.blood_alloc(STACK, 16) >>> 0, tls = my.x.blood_alloc(my.x.__tls_size.value, my.x.__tls_align.value) >>> 0;
  if (low) { my.low = low; my.x.__stack_pointer.value = low + STACK; my.x.__wasm_init_tls(tls); }
  unlock(c, STARTER);
  if (!low) throw new Error('There is no memory left for another thread.');
  return my;
}

function thread(d) {
  try {
    mine ??= join(d);
    if (d.args) {
      mine.world = boot(mine.x, d.memory, d.args, d.heap);
      if (!mine.world) throw new Error('There is not enough memory.');
      mine.end(mine.x.stla_main(mine.world));
    }
    mine.world = d.world;
    mine.x.stla_thread(d.world, d.id);
    port.postMessage({ idle: true });
  } catch (e) { port.postMessage({ error: explain(e) }); }
}

const explain = e => (e instanceof RangeError || e?.name === 'InternalError' ? 'The stack of the browser is used up. ' : '') + String(e) + (e?.stack ? '\n' + e.stack.split('\n').slice(0, 12).join('\n') : '');

/** Answers the calls about files until the program ends. */
async function serve({ memory, control, files, cwd, host }) {
  const { Host } = await import(host);
  const c = new Int32Array(control), d = new Float64Array(control);
  const h = new Host({ files, cwd, memory, out: (fd, bytes) => port.postMessage({ fd, bytes }) });
  for (;;) {
    for (let i = 0; i < 2000 && Atomics.load(c, STATE) !== ASKED; i++);
    for (let s; (s = Atomics.load(c, STATE)) !== ASKED;) Atomics.wait(c, STATE, s);
    const name = FILES[d[CALL]];
    if (name === 'end') { port.postMessage({ end: d[CALL + 1], files: h.made() }); return; }
    const [a, b, e, errnoAt] = d.subarray(CALL + 1);
    // Another worker may have made the memory larger, and this one does not know it yet. Asking always would interrupt all of them.
    if (Math.max(a, b + e, errnoAt) + 65536 > memory.buffer.byteLength) memory.grow(0);
    h.errnoAt = errnoAt;
    let r;
    try { r = h[name](a, b, e); } catch (e) { port.postMessage({ error: explain(e) }); return; }
    d[CALL + 5] = r;
    Atomics.store(c, STATE, ANSWERED);
    Atomics.notify(c, STATE);
  }
}

// ---------------------------------------------------------------- all threads in one worker

/** Each thread has a WebAssembly stack that the engine can suspend, and goes on until it waits. */
async function turns({ module, bytes, args, heap, processors, files, cwd, host }) {
  const { Host } = await import(host), memory = makeMemory(bytes);
  const h = new Host({ files, cwd, memory, out: (fd, bytes) => port.postMessage({ fd, bytes }) });
  const permits = new Int32Array(GATES), waiting = new Map(), ready = [], stacks = [];
  let now = null, ended = false;
  const my = { x: null, get low() { return now.low; } };
  const next = () => { if (!now && !ended && ready.length) { now = ready.shift(); now.go(); } };
  const later = s => { ready.push(s); if (!now) queueMicrotask(next); };
  const end = (code, error) => { if (ended) return; ended = true; port.postMessage(error ? { error } : { end: code, files: h.made() }); };
  // Calls a function of the program on a stack of its own.
  const start = (f, a, ended) => later({
    go() {
      now.low = stacks.pop() ?? my.x.blood_alloc(STACK, 16) >>> 0;
      my.x.__stack_pointer.value = now.low + STACK;
      WebAssembly.promising(f)(...a).then(r => { stacks.push(now.low); now = null; ended?.(r); next(); }, e => end(-1, explain(e)));
    },
  });
  const env = common(my, memory, processors), all = {
    stla_acquire: new WebAssembly.Suspending((g, nanos) => {
      if (permits[g] > 0) { permits[g]--; return 1; }
      const me = now;
      me.sp = my.x.__stack_pointer.value;
      return new Promise(answer => {
        if (!waiting.has(g)) waiting.set(g, []);
        const list = waiting.get(g), entry = { wake(r) { clearTimeout(entry.timer); list.splice(list.indexOf(entry), 1); me.go = () => { my.x.__stack_pointer.value = me.sp; answer(r); }; later(me); } };
        list.push(entry);
        if (nanos > 0n) entry.timer = setTimeout(() => entry.wake(0), Math.min(Number(nanos) / 1e6, 2 ** 31 - 1));
        now = null;
        queueMicrotask(next);
      });
    }),
    stla_release: g => { const l = waiting.get(g); if (l?.length) l[0].wake(1); else permits[g]++; },
    stla_back: () => { if (now.sp !== undefined) my.x.__stack_pointer.value = now.sp; },
    stla_fork: id => start(my.x.stla_thread, [world, id]),
    stla_room: () => 1, // the engine does not say, and ends the program
    stla_exit: code => { end(code); throw new Error('exit'); },
  };
  for (const name of FILES.slice(0, -1)) all['stla_' + name] = LONG.has(name) ? (a, b, e) => BigInt(h[name](a, Number(b ?? 0), Number(e ?? 0))) : (a, b, e) => h[name](a, Number(b ?? 0), Number(e ?? 0));
  const imports = {};
  for (const i of WebAssembly.Module.imports(module)) imports[i.name] = all[i.name] ?? env[i.name];
  my.x = new WebAssembly.Instance(module, { env: imports }).exports;
  my.x.__wasm_init_tls(my.x.blood_alloc(my.x.__tls_size.value, my.x.__tls_align.value) >>> 0);
  h.errnoAt = my.x.stla_errno();
  const world = boot(my.x, memory, args, heap);
  if (!world) throw new Error('There is not enough memory.');
  start(my.x.stla_main, [world], end);
}

port.postMessage({ here: true });
port.onmessage = ({ data }) => { ({ files: serve, thread, turns })[data.be](data)?.catch?.(e => port.postMessage({ error: explain(e) })); };
