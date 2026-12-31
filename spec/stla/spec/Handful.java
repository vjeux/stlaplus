package stla.spec;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import tlc2.TLCGlobals;
import tlc2.tool.TLCTrace;
import tlc2.tool.fp.*;
import util.FileUtil;

/**
 * TLC's set of fingerprints, with a small table for the first ones. TLC's set has a quarter of the heap, and each fingerprint has its place anywhere in there. Where the system gives memory in pages of 2 MB, a few hundred states touch all pages of its
 * table, and to clear these takes longer than everything else that is done for the states. Most runs have fewer states than this table has room for, or {@link Store} takes them over before. If there are more, or if somebody wants something else than to put
 * and to look, TLC's set gets all of them, once, and is asked directly from then on.
 *
 * With one worker, and as long as nobody has chosen another one, TLC's set isn't even made before that, see `late`: it needs a thread, twelve open files and two large arrays, which took a sixteenth of the time of a small run.
 *
 * With several workers it's only for the time in which the first one works alone, see `Run.of`. Before the others begin, TLC's set gets all of them (`Store.Queue.open`): this table has one lock, and TLC's set has many, and with four workers that changed how often a run ended with each of two errors that it can have. For the same reason TLC makes its set at the
 * beginning then: if the others had to wait for that, another one of them would often be the first to come to an error (`howoften/FailsBeforeItIsViolated`).
 */
final class Handful extends FPSet {
  /** Null as long as nobody has made it. */ private MultiFPSet set; private String dir, file;
  /** So many at most. `-Dstla.handful=N`, for tests; 0: none. */
  private static final int MOST = Integer.getInteger("stla.handful", 1 << 14);
  /** 0 stands for an empty place. At least half of them are empty. */
  private long[] table = new long[1 << 10]; private int n; private volatile boolean few = MOST > 0;
  Handful(MultiFPSet s) throws java.rmi.RemoteException { super(s.getConfiguration()); set = s; }
  private Handful(FPSetConfiguration c, String dir, String file) throws java.rmi.RemoteException { super(c); this.dir = dir; this.file = file; }
  /**
   * The same with a set that TLC has yet to make: null if that would be another set than the usual one (`-fpbits`, `-fpmem`, another class), or if something is wrong with its files. Then TLC has to make it at once, and fails in its own way. Its files are there from the beginning, empty as they are with TLC, so the folder looks the same at any time.
   */
  static Handful late(FPSetConfiguration c, String dir, String file) {
    if (MOST <= 0 || TLCGlobals.getNumWorkers() != 1 || c.getFpBits() != 1 || c.getRatio() != .25 || !MSBDiskFPSet.class.getName().equals(c.getImplementation()) || System.getProperty(DiskFPSet.class.getName() + ".metadirPrefix") != null) return null;
    return later(c, dir, file);
  }
  static Handful later(FPSetConfiguration c, String dir, String file) {
    try { for (int i = 0; i < c.getMultiFPSetCnt(); i++) new FileOutputStream(dir + FileUtil.separator + file + "_" + i + ".fp").close(); return new Handful(c, dir, file); } catch (IOException e) { return null; }
  }
  /** TLC's set, made and with its files if it wasn't there before. If somebody has deleted the folder since, it is there for a moment, and then the files are open and have no names: that is how it is with TLC, which goes on. */
  private synchronized MultiFPSet made() throws IOException {
    if (set != null) return set; MultiFPSet s = (MultiFPSet) FPSetFactory.getFPSet(getConfiguration()); File d = new File(dir); boolean gone = !d.exists() && d.mkdirs(); s.init(TLCGlobals.getNumWorkers(), dir, file); if (gone) FileUtil.deleteDir(d, true); return set = s;
  }
  /** How many fingerprints its arrays have room for; -1 before it is made. */
  synchronized long room() { if (set == null) return -1; long n = 0; for (FPSet x : set.getFPSets()) n += ((MSBDiskFPSet) x).getBucketCapacity(); return n; }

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
  synchronized void all() throws IOException { if (!few) return; MultiFPSet set = made(); for (long x : table) if (x != 0) set.put(x); table = null; few = false; }

  // It is TLC's set that has the files.
  @Override public FPSet init(int threads, String dir, String file) throws IOException { set.init(threads, dir, file); return this; }
  @Override public synchronized void incWorkers(int k) { if (set != null) set.incWorkers(k); } // this kind of set does nothing then
  @Override public void addThread() throws IOException { made().addThread(); }
  @Override public synchronized void close() { if (set != null) set.close(); }
  @Override public void exit(boolean cleanup) throws IOException { made().exit(cleanup); }
  @Override public synchronized void unexportObject(boolean force) { if (set != null) set.unexportObject(force); }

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
