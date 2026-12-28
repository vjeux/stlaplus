// node web/build.mjs [--no-build] [--serve [PORT]]: makes the website in out/web, with the checker in check/, and shows it on this machine with --serve.
import { cpSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync, createReadStream, existsSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { createServer } from 'node:http';
import { gzipSync } from 'node:zlib';
import { extname, join, normalize, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { make } from '../site/make.mjs';

const root = resolve(fileURLToPath(import.meta.url), '../..'), work = join(root, 'out/web-build'), site = join(root, 'out/web'), page = join(site, 'check');

function build() {
  // The state of the last build stays, so that only what changed is compiled.
  mkdirSync(work, { recursive: true });
  for (const d of ['src', 'lib', 'gen', 'runtime']) { rmSync(join(work, d), { recursive: true, force: true }); cpSync(join(root, d), join(work, d), { recursive: true }); }
  rmSync(join(work, 'runtime/native'), { recursive: true });
  // The big tables of locales and character sets stay out: web/runtime/tables.blood stands for them.
  rmSync(join(work, 'gen/tables.blood'));
  cpSync(join(root, 'web/runtime'), join(work, 'runtime'), { recursive: true });
  cpSync(join(root, 'web/package.blood'), join(work, 'package.blood'));
  const r = spawnSync('blood', ['build', '--target', 'wasm32-unknown-unknown', '--emit', 'cdylib', '-o', 'stla.wasm'], { cwd: work, stdio: 'inherit', env: { ...process.env, BLOOD_CC: join(root, 'web/tools/clang'), BLOOD_WASM_LD: join(root, 'web/tools/wasm-ld') } });
  if (r.status !== 0) { console.error(r.error ? 'cannot run blood: ' + r.error.message : r.signal ? 'blood was ended by ' + r.signal : 'blood ended with exit code ' + r.status); process.exit(r.status ?? 1); }
  rmSync(site, { recursive: true, force: true });
  make(site);
  mkdirSync(page, { recursive: true });
  const wasm = readFileSync(join(work, 'stla.wasm'));
  writeFileSync(join(page, 'stla.wasm'), wasm);
  // Four times smaller. The page unpacks it, so it does not matter what the server can do.
  writeFileSync(join(page, 'stla.wasm.gz'), gzipSync(wasm, { level: 9 }));
  for (const f of ['index.html', 'page.mjs', 'stla.mjs', 'worker.mjs', 'host.mjs', 'isolate.js']) cpSync(join(root, 'web', f), join(page, f));
  console.log('made ' + page + ': ' + readdirSync(page).join(' '));
}

function serve(port) {
  const types = { '.html': 'text/html; charset=utf-8', '.mjs': 'text/javascript', '.js': 'text/javascript', '.wasm': 'application/wasm', '.css': 'text/css', '.svg': 'image/svg+xml' };
  createServer((q, r) => {
    const path = normalize(new URL(q.url, 'http://localhost').pathname), f = join(site, path.endsWith('/') ? path + 'index.html' : path);
    if (!f.startsWith(site) || !existsSync(f)) { r.writeHead(404).end(); return; }
    // The last two let the workers share memory.
    r.writeHead(200, { 'content-type': types[extname(f)] ?? 'application/octet-stream', 'cross-origin-opener-policy': 'same-origin', 'cross-origin-embedder-policy': 'require-corp' });
    createReadStream(f).pipe(r);
  }).listen(port, '127.0.0.1', () => console.log(`http://localhost:${port}/check/`));
}

const options = process.argv.slice(2), i = options.indexOf('--serve');
if (!options.includes('--no-build')) build();
if (i >= 0) serve(Number(options[i + 1]) || 8000);
