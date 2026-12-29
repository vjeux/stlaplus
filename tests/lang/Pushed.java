import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Bytes and letters that go back into a stream, fields that change in one step, and texts from parts of arrays. */
public class Pushed {
  static volatile int turns;
  static class Cell { volatile Object o; volatile int i; volatile String s; int plain; long l; volatile long v; }
  interface Step { Object run() throws Exception; }
  static String say(Step s) { try { return String.valueOf(s.run()); } catch (Throwable e) { return e.toString(); } }

  public static void main(String[] a) throws Exception {
    long seed = a.length > 0 ? Long.parseLong(a[0]) : 1; Random r = new Random(seed);
    for (int k = 0; k < 400; k++) {
      byte[] b = new byte[r.nextInt(40)]; r.nextBytes(b); int size = r.nextInt(8) - 1; StringBuilder out = new StringBuilder(k + " " + size);
      PushbackInputStream in; try { in = r.nextInt(6) == 0 ? new PushbackInputStream(new ByteArrayInputStream(b)) : new PushbackInputStream(new ByteArrayInputStream(b), size); } catch (Exception e) { System.out.println(out.append(' ').append(e)); continue; }
      char[] c = new char[b.length]; for (int i = 0; i < c.length; i++) c[i] = (char) (r.nextInt(5) == 0 ? r.nextInt(65536) : 97 + r.nextInt(26)); PushbackReader rd = new PushbackReader(r.nextBoolean() ? new CharArray(c) : new StringReader(new String(c)), Math.max(1, size));
      for (int n = r.nextInt(30); n > 0; n--) {
        int x = r.nextInt(300) - 20, len = r.nextInt(9) - 1, off = r.nextInt(4) - 1; byte[] t = new byte[8]; r.nextBytes(t); char[] u = new char[8]; for (int i = 0; i < 8; i++) u[i] = (char) (65 + r.nextInt(26));
        switch (r.nextInt(14)) {
          case 0: out.append(" r").append(say(in::read)); break; case 1: out.append(" a").append(say(in::available)); break; case 2: out.append(" k").append(say(() -> in.skip(len))); break; case 3: out.append(" u").append(say(() -> { in.unread(x); return "-"; })); break;
          case 4: out.append(" b").append(say(() -> in.read(t, off, len))).append(Arrays.toString(t)); break; case 5: out.append(" p").append(say(() -> { in.unread(t, off, len); return "-"; })); break; case 6: out.append(" m").append(say(() -> { in.mark(3); in.reset(); return in.markSupported(); })); break;
          case 7: out.append(" R").append(say(rd::read)); break; case 8: out.append(" y").append(say(rd::ready)); break; case 9: out.append(" K").append(say(() -> rd.skip(len))); break; case 10: out.append(" U").append(say(() -> { rd.unread(x); return "-"; })); break;
          case 11: out.append(" B").append(say(() -> rd.read(u, off, len))).append(new String(u)); break; case 12: out.append(" P").append(say(() -> { rd.unread(u, off, len); return "-"; })); break; default: if (r.nextInt(6) == 0) { out.append(" c").append(say(() -> { in.close(); rd.close(); return "-"; })); } else out.append(" n").append(say(() -> in.read(t, 0, 0) + " " + rd.read(u, 0, 0) + rd.markSupported()));
        }
      }
      System.out.println(out);
    }
    AtomicReferenceFieldUpdater<Cell, Object> o = AtomicReferenceFieldUpdater.newUpdater(Cell.class, Object.class, "o"); AtomicIntegerFieldUpdater<Cell> i = AtomicIntegerFieldUpdater.newUpdater(Cell.class, "i"); Cell cell = new Cell();
    for (int k = 0; k < 300; k++) {
      String x = "v" + r.nextInt(3), y = "v" + r.nextInt(3); int p = r.nextInt(4), q = r.nextInt();
      switch (r.nextInt(12)) {
        case 0: o.set(cell, x.intern()); break; case 1: System.out.print(o.compareAndSet(cell, x.intern(), y.intern())); break; case 2: System.out.print(o.getAndSet(cell, null)); break; case 3: System.out.print(o.updateAndGet(cell, z -> z == null ? y.intern() : null)); break; case 4: System.out.print(o.accumulateAndGet(cell, x, (z, w) -> w == null ? z : String.valueOf(w).intern())); break; case 5: o.lazySet(cell, null); break;
        case 6: i.set(cell, p); break; case 7: System.out.print(i.compareAndSet(cell, p, q)); break; case 8: System.out.print(i.getAndAdd(cell, q)); break; case 9: System.out.print(i.incrementAndGet(cell)); break; case 10: System.out.print(i.accumulateAndGet(cell, q, (z, w) -> z ^ w)); break; default: System.out.print(i.getAndUpdate(cell, z -> z * 3));
      }
      System.out.println(" " + cell.o + " " + cell.i);
    }
    System.out.println(say(() -> AtomicReferenceFieldUpdater.newUpdater(Cell.class, Object.class, "none"))); System.out.println(say(() -> AtomicReferenceFieldUpdater.newUpdater(Cell.class, String.class, "o"))); System.out.println(say(() -> AtomicIntegerFieldUpdater.newUpdater(Cell.class, "plain")));
    AtomicReferenceFieldUpdater<Cell, String> s = AtomicReferenceFieldUpdater.newUpdater(Cell.class, String.class, "s"); s.set(cell, "text"); System.out.println(s.get(cell) + s.compareAndSet(cell, "text", "other") + cell.s);
    Thread[] t = new Thread[4]; for (int k = 0; k < 4; k++) { t[k] = new Thread(() -> { for (int n = 0; n < 20000; n++) i.incrementAndGet(cell); }); } i.set(cell, 0); for (Thread h : t) h.start(); for (Thread h : t) h.join(); System.out.println(cell.i);
    for (int k = 0; k < 60; k++) { byte[] b = new byte[r.nextInt(12)]; r.nextBytes(b); int off = r.nextInt(6) - 1, n = r.nextInt(8) - 1; String cs = new String[] {"UTF-8", "ISO-8859-1", "UTF-16BE", "US-ASCII", "nope", "utf8"}[r.nextInt(6)]; System.out.println(say(() -> letters(new String(b, off, n, cs))) + " " + say(() -> letters(new String(b, off * 7, Math.max(0, off), n)))); }
  }
  static String letters(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) b.append(Integer.toHexString(c)).append('.'); return b.toString(); }
  /** Gives fewer letters than it was asked for. */
  static class CharArray extends Reader { final char[] c; int at; CharArray(char[] c) { this.c = c; } public int read(char[] b, int off, int n) { if (at == c.length) return -1; n = Math.min(n, Math.min(3, c.length - at)); System.arraycopy(c, at, b, off, n); at += n; return n; } public void close() { } }
}
