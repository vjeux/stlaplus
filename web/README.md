# sTLA+ in the browser

A page that runs the parser, the PlusCal translator and the model checker TLC. Everything happens in the browser: no server
sees the specification. It is online at <https://vjeux.github.io/stlaplus/check/>. The branch `gh-pages` has the files of `out/web`
without `stla.wasm`, since the page loads `stla.wasm.gz`. The page in front of it comes from [`../site`](../site/make.mjs).

```
node web/build.mjs --serve
```

This makes the page in `out/web/check` and shows it at <http://localhost:8000/check/>. You need Blood 0.0.22, Clang with `wasm-ld`, and Node
(tested with versions 22 and 24). The program is the same as the native one, all of the TLA+ tools: 69 MB, of which 15 MB are loaded (gzip).

From a clean copy this takes about five minutes and up to 20 GB of memory (25 December 2026, version 99ece511). Once it was still busy after 25 minutes, in a directory where an earlier build had failed, and then the system ended it for lack of memory. Whether the state that was left there is the reason is not known. Deleting `out/web-build` makes a clean start. The page online is a build of 24 December.

## Use it in a page of your own

```js
import { start } from './stla.mjs';

const module = await WebAssembly.compileStreaming(fetch('stla.wasm'));
const run = start({
  module,
  args: ['tlc', '-workers', '4', 'Spec'],
  files: { 'Spec.tla': '---- MODULE Spec ----\n...', 'Spec.cfg': 'INIT Init\nNEXT Next\n' },
  out: (fd, bytes) => console.log(new TextDecoder().decode(bytes)),
});
const { code, files } = await run.done; // files: what TLC wrote, by name
```

`code` is the exit code, 0 if nothing is wrong. `run.stop()` ends a run.

## Threads

Each thread of TLC is a worker of the page, and all of them use the same memory (`SharedArrayBuffer`). Browsers allow that only for
pages that come with two headers:

```
Cross-Origin-Opener-Policy: same-origin
Cross-Origin-Embedder-Policy: require-corp
```

Some servers cannot send them, for example GitHub Pages. There `isolate.js`, a service worker, adds them after the first visit.
Without shared memory all threads run in one worker and take turns, so more workers do not help. That needs a browser that can
suspend WebAssembly (JavaScript Promise Integration).

## Limits

- **Memory:** objects get 1 GB unless you ask for more with `heapMb`, at most 1,900 MB. Files are in memory too.
- **Recursion:** the engine decides how deep calls may go. A recursive operator that Java evaluates to depth 416 with its usual
  stack of 1 MB gets to 272 in Firefox 153 and to 128 in Chromium 158. What is deeper ends with TLC's message about a
  StackOverflowError, as in Java. When threads take turns it is 288 in both, but beyond that the program ends without that message.
- **Not there:** network, other programs, line editing, `-Xss`, other languages than English, and character sets beside those of
  Unicode, ASCII and Latin-1. Class files beside a module work.

## How it is checked

`tests/web/stla` runs the program in Node with the files of the machine, so `tests/compare` can take it for `--port`. On the test models of
tlaplus, all 431 that Java finishes give the same output, except for the number of processors that TLC prints: Node counts them in
another way than Java. With version 1.11.0, 753 small specifications gave all that TLC prints in Node, too. In browsers, only a few models were run, in Chromium 157 and 158 and Firefox 153. Safari was not tried.

One model with 5,854 states and temporal properties, on the same machine:

| Workers | Java | Native | Chromium | Firefox |
|---|---|---|---|---|
| 1 | 3.7 s | 5.6 s | 10.7 s | 15.1 s |
| 8 | 3.0 s | 0.8 s | 2.2 s | 5.2 s |

## How it works

- `runtime/` has the parts of the runtime that differ: how threads wait, the list of system calls, and the calls that the page
  makes. They take the place of `../runtime/native`. All other files are the same as in the native program.
- `worker.mjs` answers the system calls: waiting and waking with `Atomics`, time, random numbers, and how much of the stack is left.
  One worker has the files (`host.mjs`), and the others ask it.
- `tools/clang` and `tools/wasm-ld` stand between Blood and the real ones. Blood makes WebAssembly programs with one thread. These
  two switch on the instructions for threads, share the memory, and put a lock around Blood's allocator. Java objects do not need
  it: each thread takes them from blocks of its own.

