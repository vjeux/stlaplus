// What the program asks about files, answered like Linux does. The files are in memory.
const ENOENT = 2, EBADF = 9, EEXIST = 17, ENOTDIR = 20, EISDIR = 21, EINVAL = 22, ENOTEMPTY = 39;
const WRITES = 3, CREATE = 0o100, NEW = 0o200, EMPTY = 0o1000, APPEND = 0o2000, DIRECTORY = 0o200000; // flags of `open`

export class Host {
  /** `out` gets what the program writes to its output (1) and its error output (2). */
  constructor({ files = {}, cwd = '/', memory, out }) {
    this.memory = memory;
    this.errnoAt = 0; // where the program looks for the number of an error
    this.out = out;
    this.cwd = cwd;
    this.nodes = new Map([['/', { dir: true, ino: 1, time: Date.now() }]]);
    this.inos = 1;
    this.fds = new Map();
    this.next = 3;
    this.dir('/tmp');
    this.dir(cwd);
    for (const [name, data] of Object.entries(files)) {
      const b = typeof data === 'string' ? new TextEncoder().encode(data) : data;
      this.dir(name.slice(0, name.lastIndexOf('/')));
      this.nodes.set(name, { data: b, size: b.length, ino: ++this.inos, time: Date.now() });
    }
  }
  /** Makes a directory with those above it. */
  dir(name) { let at = ''; for (const p of name.split('/').filter(Boolean)) { at += '/' + p; if (!this.nodes.has(at)) this.nodes.set(at, { dir: true, ino: ++this.inos, time: Date.now() }); } }
  /** The files in the working directory that the program wrote. */
  made() {
    const r = {};
    for (const [name, n] of this.nodes) if (n.changed && name.startsWith(this.cwd + '/')) r[name.slice(this.cwd.length + 1)] = n.data.slice(0, n.size);
    return r;
  }

  get u8() { return new Uint8Array(this.memory.buffer); }
  get view() { return new DataView(this.memory.buffer); }
  str(p) { p >>>= 0; const m = this.u8; let e = p; while (m[e]) e++; return new TextDecoder().decode(m.slice(p, e)); }
  path(p) {
    const t = this.str(p), r = [];
    for (const x of (t.startsWith('/') ? t : this.cwd + '/' + t).split('/')) if (x === '..') r.pop(); else if (x && x !== '.') r.push(x);
    return '/' + r.join('/');
  }
  fail(e) { this.view.setInt32(this.errnoAt, e, true); return -1; }
  parent(path) { const i = path.lastIndexOf('/'); return this.nodes.get(i <= 0 ? '/' : path.slice(0, i)); }
  room(n, size) { if (size > n.data.length) { const d = new Uint8Array(Math.max(size, 2 * n.data.length)); d.set(n.data.subarray(0, n.size)); n.data = d; } n.changed = true; n.time = Date.now(); }

  open(p, flags) {
    const path = this.path(p);
    let n = this.nodes.get(path);
    if (!n) {
      if (!(flags & CREATE) || !this.parent(path)?.dir) return this.fail(ENOENT);
      this.nodes.set(path, n = { data: new Uint8Array(256), size: 0, ino: ++this.inos, time: Date.now(), changed: true });
    } else if ((flags & CREATE) && (flags & NEW)) return this.fail(EEXIST);
    if (n.dir && (flags & WRITES)) return this.fail(EISDIR);
    if ((flags & DIRECTORY) && !n.dir) return this.fail(ENOTDIR);
    if (flags & EMPTY) { this.room(n, 0); n.size = 0; }
    this.fds.set(this.next, { n, path, at: 0, append: !!(flags & APPEND) });
    return this.next++;
  }
  close(fd) { return this.fds.delete(fd) || fd < 3 ? 0 : this.fail(EBADF); }
  read(fd, p, len) {
    if (fd === 0) return 0;
    const f = this.fds.get(fd);
    if (!f) return this.fail(EBADF);
    if (f.n.dir) return this.fail(EISDIR);
    const k = Math.max(0, Math.min(len, f.n.size - f.at));
    this.u8.set(f.n.data.subarray(f.at, f.at + k), p >>> 0);
    f.at += k;
    return k;
  }
  write(fd, p, len) {
    const b = this.u8.slice(p >>> 0, (p >>> 0) + len);
    if (fd === 1 || fd === 2) { this.out(fd, b); return len; }
    const f = this.fds.get(fd);
    if (!f) return this.fail(EBADF);
    if (f.append) f.at = f.n.size;
    const end = f.at + len;
    this.room(f.n, end);
    if (f.at > f.n.size) f.n.data.fill(0, f.n.size, f.at);
    f.n.data.set(b, f.at);
    f.at = end;
    f.n.size = Math.max(f.n.size, end);
    return len;
  }
  lseek(fd, at, whence) {
    const f = this.fds.get(fd);
    if (!f) return this.fail(EBADF);
    const to = at + (whence === 0 ? 0 : whence === 1 ? f.at : f.n.size);
    return to < 0 ? this.fail(EINVAL) : f.at = to;
  }
  ftruncate(fd, size) {
    const f = this.fds.get(fd);
    if (!f) return this.fail(EBADF);
    this.room(f.n, size);
    if (size > f.n.size) f.n.data.fill(0, f.n.size, size);
    f.n.size = size;
    return 0;
  }
  fsync() { return 0; }
  chmod() { return 0; }

  /** Writes a `struct stat`. */
  fill(n, p) {
    const v = this.view, at = p >>> 0, long = (o, x) => v.setBigInt64(at + o, BigInt(x), true);
    for (let o = 0; o < 144; o += 8) long(o, 0);
    long(0, 1); long(8, n.ino); long(16, 1);
    v.setUint32(at + 24, n.dir ? 0o040755 : 0o100644, true); v.setUint32(at + 28, 1000, true); v.setUint32(at + 32, 1000, true);
    long(48, n.dir ? 4096 : n.size); long(56, 4096);
    for (const o of [72, 88, 104]) { long(o, Math.floor(n.time / 1000)); long(o + 8, n.time % 1000 * 1000000); }
    return 0;
  }
  stat(p, s) { const n = this.nodes.get(this.path(p)); return n ? this.fill(n, s) : this.fail(ENOENT); }
  lstat(p, s) { return this.stat(p, s); }
  fstat(fd, s) { const f = this.fds.get(fd); return f ? this.fill(f.n, s) : fd < 3 ? this.fill({ ino: 0, size: 0, time: 0 }, s) : this.fail(EBADF); }
  access(p) { return this.nodes.has(this.path(p)) ? 0 : this.fail(ENOENT); }
  unlink(p) { const path = this.path(p), n = this.nodes.get(path); if (!n) return this.fail(ENOENT); if (n.dir) return this.fail(EISDIR); this.nodes.delete(path); return 0; }
  children(path) { const b = path === '/' ? '/' : path + '/'; return [...this.nodes.keys()].filter(k => k !== '/' && k.startsWith(b) && !k.slice(b.length).includes('/')).map(k => k.slice(b.length)); }
  rmdir(p) { const path = this.path(p), n = this.nodes.get(path); if (!n) return this.fail(ENOENT); if (!n.dir) return this.fail(ENOTDIR); if (this.children(path).length) return this.fail(ENOTEMPTY); this.nodes.delete(path); return 0; }
  mkdir(p) { const path = this.path(p); if (this.nodes.has(path)) return this.fail(EEXIST); if (!this.parent(path)?.dir) return this.fail(ENOENT); this.nodes.set(path, { dir: true, ino: ++this.inos, time: Date.now() }); return 0; }
  rename(p, q) {
    const a = this.path(p), b = this.path(q);
    if (!this.nodes.has(a) || !this.parent(b)?.dir) return this.fail(ENOENT);
    if (a !== b) for (const k of [...this.nodes.keys()]) if (k === a || k.startsWith(a + '/')) { const n = this.nodes.get(k); this.nodes.delete(k); if (!n.dir) n.changed = true; this.nodes.set(b + k.slice(a.length), n); }
    return 0;
  }
  getdents64(fd, p, len) {
    const f = this.fds.get(fd);
    if (!f) return this.fail(EBADF);
    f.names ??= ['.', '..', ...this.children(f.path)];
    return this.list(f.names, p, len);
  }
  /** Writes as many names as fit, and takes them from the list. */
  list(names, p, len) {
    const v = this.view, m = this.u8;
    let at = p >>> 0, used = 0;
    while (names.length) {
      const name = new TextEncoder().encode(names[0]), size = (19 + name.length + 1 + 7) & ~7;
      if (used + size > len) break;
      names.shift();
      m.fill(0, at, at + size);
      v.setBigUint64(at, 1n, true);
      v.setUint16(at + 16, size, true);
      m.set(name, at + 19);
      at += size; used += size;
    }
    return used;
  }
  readlink(p, b, len) {
    const t = { '/proc/self/cwd': this.cwd, '/proc/self/exe': '/bin/stla' }[this.str(p)];
    if (!t) return this.fail(EINVAL);
    const x = new TextEncoder().encode(t).subarray(0, len);
    this.u8.set(x, b >>> 0);
    return x.length;
  }
}
