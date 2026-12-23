// In place of web/host.mjs, with the files of this machine: for tests in Node.
import fs from 'node:fs';
import { Host as Memory } from '../../web/host.mjs';

export class Host extends Memory {
  constructor(o) { super({ ...o, files: {} }); this.open_ = new Map(); }
  try(f) { try { return f(); } catch (e) { if (typeof e.errno !== 'number') throw e; return this.fail(-e.errno); } }
  path(p) { return this.str(p); }
  open(p, flags, mode) {
    const path = this.path(p);
    return this.try(() => { const fd = fs.openSync(path, flags, mode); this.open_.set(fd, { path, at: 0, append: !!(flags & 0o2000) }); return fd; });
  }
  close(fd) { return this.try(() => { fs.closeSync(fd); this.open_.delete(fd); return 0; }); }
  read(fd, p, len) {
    return this.try(() => {
      const b = new Uint8Array(len), f = this.open_.get(fd);
      const k = f ? fs.readSync(fd, b, 0, len, f.at) : this.wait(() => fs.readSync(fd, b));
      if (f) f.at += k;
      this.u8.set(b.subarray(0, k), p >>> 0);
      return k;
    });
  }
  write(fd, p, len) {
    return this.try(() => {
      const b = this.u8.slice(p >>> 0, (p >>> 0) + len), f = this.open_.get(fd);
      if (!f) { for (let n = 0; n < len;) n += this.wait(() => fs.writeSync(fd, b, n, len - n)); return len; }
      if (f.append) f.at = fs.fstatSync(fd).size;
      const k = fs.writeSync(fd, b, 0, len, f.at);
      f.at += k;
      return k;
    });
  }
  wait(f) { for (;;) try { return f(); } catch (e) { if (e.code === 'EOF') return 0; if (e.code !== 'EAGAIN') throw e; Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 5); } }
  lseek(fd, at, whence) {
    return this.try(() => {
      const f = this.open_.get(fd);
      if (!f) return this.fail(29);
      const to = at + (whence === 0 ? 0 : whence === 1 ? f.at : fs.fstatSync(fd).size);
      return to < 0 ? this.fail(22) : f.at = to;
    });
  }
  ftruncate(fd, n) { return this.try(() => { fs.ftruncateSync(fd, n); return 0; }); }
  fsync(fd) { return this.try(() => { fs.fsyncSync(fd); return 0; }); }
  put(s, p) {
    const v = this.view, at = p >>> 0, long = (o, x) => v.setBigInt64(at + o, x, true), int = (o, x) => v.setUint32(at + o, Number(x), true);
    for (let o = 0; o < 144; o += 8) long(o, 0n);
    long(0, s.dev); long(8, s.ino); long(16, s.nlink); int(24, s.mode); int(28, s.uid); int(32, s.gid); long(48, s.size); long(56, s.blksize); long(64, s.blocks);
    [s.atimeNs, s.mtimeNs, s.ctimeNs].forEach((t, i) => { long(72 + 16 * i, t / 1000000000n); long(80 + 16 * i, t % 1000000000n); });
    return 0;
  }
  stat(p, s) { return this.try(() => this.put(fs.statSync(this.path(p), { bigint: true }), s)); }
  lstat(p, s) { return this.try(() => this.put(fs.lstatSync(this.path(p), { bigint: true }), s)); }
  fstat(fd, s) { return this.try(() => this.put(fs.fstatSync(fd, { bigint: true }), s)); }
  access(p, mode) { return this.try(() => { fs.accessSync(this.path(p), mode); return 0; }); }
  unlink(p) { return this.try(() => { fs.unlinkSync(this.path(p)); return 0; }); }
  rmdir(p) { return this.try(() => { fs.rmdirSync(this.path(p)); return 0; }); }
  mkdir(p, mode) { return this.try(() => { fs.mkdirSync(this.path(p), mode); return 0; }); }
  rename(p, q) { return this.try(() => { fs.renameSync(this.path(p), this.path(q)); return 0; }); }
  chmod(p, mode) { return this.try(() => { fs.chmodSync(this.path(p), mode); return 0; }); }
  getdents64(fd, p, len) { return this.try(() => { const f = this.open_.get(fd); f.names ??= ['.', '..', ...fs.readdirSync(f.path)]; return this.list(f.names, p, len); }); }
  readlink(p, b, len) {
    return this.try(() => {
      const name = this.str(p), t = new TextEncoder().encode(name === '/proc/self/exe' ? '/bin/stla' : name === '/proc/self/cwd' ? process.cwd() : fs.readlinkSync(name)).subarray(0, len);
      this.u8.set(t, b >>> 0);
      return t.length;
    });
  }
}
