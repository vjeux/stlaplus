package stla.spec;

import java.io.IOException;
import java.util.*;
import tlc2.tool.*;
import tlc2.tool.fp.*;
import tlc2.tool.queue.*;

/**
 * The search on rows of plain numbers, for one worker: first in, first out, as TLC does it. TLC's own set, queue and trace stand still
 * meanwhile. Each state is done in two phases. The first runs all code and tests and changes nothing. Only if all of it was certain, the
 * second one adds what is new. For everything else the store is left before the state is touched: TLC gets all that was found, takes the
 * same state from its queue, and does it in its own way. So errors, traces and checkpoints are always TLC's.
 */
final class Store {
  private static final int BITS = 16, PART = 1 << BITS;
  /** For tests: leaves the store after so many states. */
  static final int LEAVE = Integer.getInteger("stla.compile.leave", 0);

  private final Run run; private final Engine engine; private final Worker host; private final Set set; private final Queue queue; private final int width;
  /** Rows that are still to be done; a part is dropped when all of it is. Word 0 of a row is its level. */
  private final List<long[]> rows = new ArrayList<>();
  /** For each row its fingerprint and the row it came from. The first `roots` rows came from TLC's queue. */
  private final List<long[]> prints = new ArrayList<>(); private final List<int[]> parents = new ArrayList<>();
  private long[] rootAt = new long[64]; private int[] rootBy = new int[64]; private int roots;
  /** Rows that are done or in work, and all rows. */
  private int head; private volatile int size; private final Table table;
  /** Words that may still be used. */
  private long left;
  private Fit[][] fits;
  // What the first phase has found: fingerprints, and rows behind each other.
  private long[] fps = new long[64], found; private int many;

  private Store(Run r, Engine e, Worker h, Set s, Queue q, long bytes) { run = r; engine = e; host = h; set = s; queue = q; width = e.words + 1; left = bytes / 8; table = new Table(bytes / 16); found = new long[16 * width]; }

  /** Takes over what TLC has. Null if it can't: then TLC still has everything, in the same order. */
  static Store enter(Run r, Engine e, Worker h, Set s, Queue q, TLCTrace.Enumerator known) throws IOException {
    if (!e.ready()) throw new IllegalStateException("no code for these forms");
    for (Shape x : e.shapes) if (x.holds()) return null;
    if (q.wanted || q.tlc.size() == 0) return null;
    Store t = new Store(r, e, h, s, q, Runtime.getRuntime().maxMemory() / 4);
    long n = 0; while (known.nextPos() != -1) { long fp = known.nextFP(); n++; if (!t.table.room(1) || !t.table.add(fp)) return null; }
    if (n != s.tlc.size()) return null;
    long all = q.tlc.size(); long[] row = new long[t.width];
    for (long i = 0; i < all; i++) {
      TLCState x = q.tlc.sDequeue();
      if (x == null) throw new IllegalStateException("the queue has fewer states than it says");
      if (e.read(x, row) == null || !t.room(1)) {
        // Back again. What is left in the queue goes behind these, so the order is the old one.
        for (int k = 0; k < t.size; k++) q.tlc.sEnqueue(t.state(k, t.rootAt[k], t.rootBy[k]));
        q.tlc.sEnqueue(x);
        for (i++; i < all; i++) q.tlc.sEnqueue(q.tlc.sDequeue());
        return null;
      }
      row[0] = x.getLevel(); t.root(x); t.put(row, 0, 0, -1);
    }
    t.fits = new Fit[e.machs.length][];
    for (int i = 0; i < t.fits.length; i++) { List<V[]> l = e.machs[i].shown; t.fits[i] = new Fit[l.size()]; for (int j = 0; j < l.size(); j++) t.fits[i][j] = Fit.of(l.get(j), e.shapes, e.kept); }
    s.store = t; q.store = t; return t;
  }
  private void root(TLCState x) {
    if (roots == rootAt.length) { rootAt = Arrays.copyOf(rootAt, roots * 2); rootBy = Arrays.copyOf(rootBy, roots * 2); }
    rootAt[roots] = x.uid; rootBy[roots++] = x.workerId;
  }
  private TLCState state(int k, long at, int by) { TLCState s = engine.state(rows.get(k >> BITS), (k & PART - 1) * width); s.uid = at; s.workerId = (short) by; return s; }

  long distinct() { return table.size(); }
  long open() { return size - head; }

  /** Makes room for `n` more rows; false if there is none. */
  private boolean room(int n) {
    if ((long) size + n > 1 << 30) return false;
    // Also for the places in the file that `leave` needs.
    for (long need = (long) PART * width + PART * 5L / 2; (long) rows.size() << BITS < (long) size + n; left -= need) {
      if (left < need) return false;
      try { long[] a = new long[PART * width], b = new long[PART]; int[] c = new int[PART]; rows.add(a); prints.add(b); parents.add(c); } catch (OutOfMemoryError e) { return false; }
    }
    return true;
  }
  private void put(long[] from, int at, long fp, int parent) {
    int p = size >> BITS, k = size & PART - 1;
    System.arraycopy(from, at, rows.get(p), k * width, width); prints.get(p)[k] = fp; parents.get(p)[k] = parent; size++;
  }

  /** Runs until all states are done (true), or until TLC has to go on (false). */
  boolean run() throws IOException {
    int count = 0;
    while (head < size) {
      if (queue.wanted || LEAVE > 0 && ++count > LEAVE) { leave(); return false; }
      long[] part = rows.get(head >> BITS); int at = (head & PART - 1) * width, level = (int) part[at], me = head++;
      System.arraycopy(part, at + 1, engine.regs, 1, width - 1);
      long generated;
      // What goes wrong here goes wrong in TLC's own way when it does the same state.
      try { generated = look(part, at, level); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2) throw e; generated = -1; }
      if (generated < 0 || generated == 0 && host.checksDeadlock() || !room(many) || !table.room(many)) { head = me; leave(); return false; }
      int unseen = 0;
      for (int i = 0; i < many; i++) if (table.add(fps[i])) { put(found, i * width, fps[i], me); unseen++; }
      host.done(generated, unseen, unseen > 0 ? level + 1 : 0);
      if ((head & PART - 1) == 0) { rows.set(me >> BITS, null); left += (long) PART * width; }
    }
    return true;
  }

  /** The first phase: how many next states there are, or -1 if TLC has to do this state. */
  private long look(long[] part, int at, int level) {
    Engine e = engine; long n = 0; many = 0;
    // TLC can't write states to its queue on disk from this level on.
    if (level >= Short.MAX_VALUE) return -1;
    TLCState s = Run.MACHINE == 2 ? e.state(part, at) : null;
    for (int i = 0; i < fits.length; i++) {
      boolean ok = e.go(i);
      if (s != null) run.verify(i, s, Arrays.copyOf(e.regs, width));
      if (!ok) return -1;
      int end = (int) e.out[0];
      for (int p = 2; p < end; p = e.after(i, p), n++) {
        Engine.Tests t = e.tests(i, p, 1);
        if (t == null) return -1;
        int inside = e.constrained ? e.look(t.model, i, p) : 1;
        if (inside == 2 || e.implies && e.look(t.implied, i, p) != 1) return -1;
        long fp = 0;
        if (inside == 1) {
          Print f = e.print(i, p); if (f == null) return -1;
          fp = f.of(e.out, p + 1, e.kept);
          if (table.contains(fp)) continue;
        }
        if (e.invariants.length > 0 && e.look(t.valid, i, p) != 1) return -1;
        if (inside == 0) continue;
        Fit r = fits[i][(int) e.out[p]]; if (r == null) return -1;
        if (many == fps.length) fps = Arrays.copyOf(fps, many * 2);
        if ((many + 1) * width > found.length) found = Arrays.copyOf(found, found.length * 2);
        if (!r.of(e.out, p + 1, found, many * width + 1)) return -1;
        found[many * width] = level + 1; fps[many++] = fp;
        if (s != null) same(e.state(i, s, p), (many - 1) * width);
      }
    }
    return many < 1024 ? n : -1;
  }
  /** Compares the last row with the one that TLC's values give. */
  private void same(TLCState t, int at) {
    long[] a = engine.read(t); if (a == null) throw new IllegalStateException("a row for a state that has none:\n" + t);
    a[0] = t.getLevel(); for (int i = 0; i < width; i++) if (a[i] != found[at + i]) throw new IllegalStateException("another row for\n" + t);
    if (!engine.state(found, at).toString().equals(t.toString())) throw new IllegalStateException("another state from the row of\n" + t);
  }

  /** Gives everything to TLC: fingerprints, where each state came from, and the states that are still to be done, in order. */
  private void leave() throws IOException {
    long[] at = Arrays.copyOf(rootAt, size); int me = host.myGetId();
    for (int i = roots; i < size; i++) {
      int from = parents.get(i >> BITS)[i & PART - 1]; long fp = prints.get(i >> BITS)[i & PART - 1];
      if (set.tlc.put(fp)) throw new IllegalStateException("a state was found twice");
      at[i] = host.record(at[from], from < roots ? rootBy[from] : me, fp);
    }
    if (set.tlc.size() != table.size()) throw new IllegalStateException("states are missing");
    for (int i = head; i < size; i++) queue.tlc.sEnqueue(state(i, at[i], i < roots ? rootBy[i] : me));
    set.store = null; queue.store = null;
  }

  /** TLC's usual set, and what the rest of TLC sees of it: the table while the store is in use, and at the end. */
  static final class Set extends FPSet {
    final FPSet tlc; private final int bits; volatile Store store;
    private Set(FPSet s) throws java.rmi.RemoteException { super(s.getConfiguration()); tlc = s; bits = s.getConfiguration().getFpBits(); }
    static FPSet of(FPSet s) throws java.rmi.RemoteException {
      if (!(s instanceof MultiFPSet)) return s;
      for (FPSet x : ((MultiFPSet) s).getFPSets()) if (!(x instanceof MSBDiskFPSet)) return s;
      return new Set(s);
    }
    public FPSet init(int n, String dir, String file) throws IOException { tlc.init(n, dir, file); return this; }
    public void incWorkers(int n) { tlc.incWorkers(n); }
    public long size() { Store s = store; return s != null ? s.distinct() : tlc.size(); }
    public boolean put(long fp) throws IOException { if (store != null) throw new IllegalStateException("the set is in use"); return tlc.put(fp); }
    public boolean contains(long fp) throws IOException { Store s = store; return s != null ? s.table.contains(fp) : tlc.contains(fp); }
    public void close() { tlc.close(); }
    public void addThread() throws IOException { tlc.addThread(); }
    public void exit(boolean cleanup) throws IOException { tlc.exit(cleanup); }
    public long checkFPs() throws IOException { Store s = store; return s != null ? s.table.distance(bits) : tlc.checkFPs(); }
    public void beginChkpt() throws IOException { tlc.beginChkpt(); }
    public void commitChkpt() throws IOException { tlc.commitChkpt(); }
    public void recover(TLCTrace t) throws IOException { tlc.recover(t); }
    public void recoverFP(long fp) throws IOException { tlc.recoverFP(fp); }
    public void beginChkpt(String f) throws IOException { tlc.beginChkpt(f); }
    public void commitChkpt(String f) throws IOException { tlc.commitChkpt(f); }
    public void recover(String f) throws IOException { tlc.recover(f); }
    public boolean checkInvariant() throws IOException { return tlc.checkInvariant(); }
    public boolean checkInvariant(long n) throws IOException { return tlc.checkInvariant(n); }
    public void unexportObject(boolean force) { tlc.unexportObject(force); }
  }

  /** The same for the queue. Whoever wants something from it other than its size makes the worker leave the store first. */
  static final class Queue implements IStateQueue {
    final IStateQueue tlc; volatile Store store; volatile boolean wanted;
    private Queue(IStateQueue q) { tlc = q; }
    static IStateQueue of(IStateQueue q) { return q.getClass() == DiskStateQueue.class ? new Queue(q) : q; }
    public void enqueue(TLCState s) { tlc.enqueue(s); }
    public TLCState dequeue() { return tlc.dequeue(); }
    public void sEnqueue(TLCState s) { tlc.sEnqueue(s); }
    public void sEnqueue(TLCState[] s) { tlc.sEnqueue(s); }
    public void sEnqueue(StateVec s) { tlc.sEnqueue(s); }
    public TLCState sDequeue() { return tlc.sDequeue(); }
    public TLCState sPeek() { return tlc.sPeek(); }
    public TLCState[] sDequeue(int n) { return tlc.sDequeue(n); }
    public void finishAll() { wanted = true; tlc.finishAll(); }
    public boolean suspendAll() { wanted = true; return tlc.suspendAll(); }
    public void resumeAll() { wanted = false; tlc.resumeAll(); }
    public void resumeAllStuck() { tlc.resumeAllStuck(); }
    public long size() { Store s = store; return s != null ? s.open() : tlc.size(); }
    public boolean isEmpty() { return size() < 1; }
    public void beginChkpt() throws IOException { tlc.beginChkpt(); }
    public void commitChkpt() throws IOException { tlc.commitChkpt(); }
    public void recover() throws IOException { tlc.recover(); }
    public void delete() throws IOException { ((DiskStateQueue) tlc).delete(); }
  }
}
