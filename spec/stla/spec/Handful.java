package stla.spec;

import java.io.IOException;
import tlc2.tool.TLCTrace;
import tlc2.tool.fp.FPSet;
import tlc2.tool.fp.MultiFPSet;

/**
 * TLC's set of fingerprints, with a small table for the first ones. TLC's set has a quarter of the heap, and each fingerprint has its place anywhere in there. Where the system gives memory in pages of 2 MB, a few hundred states touch all pages of its
 * table, and to clear these takes longer than everything else that is done for the states. Most runs have fewer states than this table has room for, or {@link Store} takes them over before. If there are more, or if somebody wants something else than to put
 * and to look, TLC's set gets all of them, once, and is asked directly from then on.
 *
 * It is only made for one worker, see {@link Store.Set}. This table has one lock, and TLC's set has many: with four workers that changed how often a run ended with each of two errors that it can have.
 */
final class Handful extends FPSet {
  final MultiFPSet set;
  /** So many at most. `-Dstla.handful=N`, for tests; 0: none. */
  private static final int MOST = Integer.getInteger("stla.handful", 1 << 14);
  /** 0 stands for an empty place. At least half of them are empty. */
  private long[] table = new long[1 << 10]; private int n; private volatile boolean few = MOST > 0;
  Handful(MultiFPSet s) throws java.rmi.RemoteException { super(s.getConfiguration()); set = s; }

  /** The place of a fingerprint, or the one where it belongs. */
  private static int place(long[] t, long fp) { int m = t.length - 1, i = (int) (fp ^ fp >>> 32) & m; while (t[i] != 0 && t[i] != fp) i = i + 1 & m; return i; }
  /** Whether it is there already. TLC's set never finds these two again: 0, and 1 bit in front of 63 zeros. */
  @Override public boolean put(long fp) throws IOException {
    if (few) synchronized (this) {
      if (few && (n == MOST || fp << 1 == 0)) all();
      if (few) {
        int i = place(table, fp); if (table[i] != 0) return true; table[i] = fp;
        if (++n * 2 > table.length) { long[] t = new long[table.length * 2]; for (long x : table) if (x != 0) t[place(t, x)] = x; table = t; }
        return false;
      }
    }
    return set.put(fp);
  }
  @Override public boolean contains(long fp) throws IOException { if (few) synchronized (this) { if (few) return fp != 0 && table[place(table, fp)] == fp; } return set.contains(fp); }
  @Override public long size() { if (few) synchronized (this) { if (few) return n; } return set.size(); }
  /** TLC's set gets all of them. */
  private synchronized void all() throws IOException { if (!few) return; for (long x : table) if (x != 0) set.put(x); table = null; few = false; }

  // It is TLC's set that has the files.
  @Override public FPSet init(int threads, String dir, String file) throws IOException { set.init(threads, dir, file); return this; }
  @Override public void incWorkers(int k) { set.incWorkers(k); }
  @Override public void addThread() throws IOException { set.addThread(); }
  @Override public void close() { set.close(); }
  @Override public void exit(boolean cleanup) throws IOException { set.exit(cleanup); }
  @Override public void unexportObject(boolean force) { set.unexportObject(force); }

  @Override public long checkFPs() throws IOException { all(); return set.checkFPs(); }
  @Override public boolean checkInvariant() throws IOException { all(); return set.checkInvariant(); }
  @Override public boolean checkInvariant(long expected) throws IOException { all(); return set.checkInvariant(expected); }
  @Override public void beginChkpt() throws IOException { all(); set.beginChkpt(); }
  @Override public void commitChkpt() throws IOException { all(); set.commitChkpt(); }
  @Override public void beginChkpt(String file) throws IOException { all(); set.beginChkpt(file); }
  @Override public void commitChkpt(String file) throws IOException { all(); set.commitChkpt(file); }
  @Override public void recover(TLCTrace t) throws IOException { all(); set.recover(t); }
  @Override public void recover(String file) throws IOException { all(); set.recover(file); }
  @Override public void recoverFP(long fp) throws IOException { all(); set.recoverFP(fp); }
}
