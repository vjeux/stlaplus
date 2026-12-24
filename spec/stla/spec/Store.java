package stla.spec;

import java.io.IOException;
import java.util.*;
import tlc2.tool.*;
import tlc2.tool.fp.*;
import tlc2.tool.queue.*;

/**
 * The search on rows of plain numbers, for one worker: first in, first out, as TLC does it. TLC's own set, queue and trace stand still
 * meanwhile. Each state is done in two phases. The first runs all code and tests and changes nothing. Only if all of it was certain, the
 * second one adds what is new.
 *
 * If something was not certain, TLC's `Worker` does this one state. It gets it from the queue as always, and what it finds goes to the store:
 * the set, the queue and the trace that it sees are the classes at the end of this file. Whoever needs TLC's own files, for a trace or a
 * checkpoint, makes the store hand over everything first. This can happen at any time, also in the middle of a state. Then TLC goes on
 * alone, as if there had never been a store. So errors, traces and checkpoints are always TLC's, and nothing is evaluated twice.
 */
final class Store {
  private static final int BITS = 16, PART = 1 << BITS;
  /** For tests: leaves the store after so many states. */
  static final int LEAVE = Integer.getInteger("stla.compile.leave", 0);
  /** For tests: TLC does every n-th state; and everything is handed over when TLC has found the n-th new state, before it goes on. */
  private static final int EVERY = Integer.getInteger("stla.compile.every", 0), HAND = Integer.getInteger("stla.compile.hand", 0);
  static final boolean TEST = LEAVE > 0 || HAND > 0;
  private int turn, hands;

  private final Run run; private final Engine engine; private final Worker host; private final Set set; private final Queue queue; private final Trace trace; private final int width;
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

  // What TLC does itself at the moment: a state and its row. `given`: it still has to take it from the queue. `fresh` is the last new state
  // that it has found, as long as it is not in the queue. `extra` has fingerprints that belong to no state in the store.
  private TLCState mine, fresh; private int mineRow; private boolean given; private long freshPrint; private long[] extra = new long[4]; private int extras;
  /** How many states in a row had to be done by TLC. */
  private int asked;

  private Store(Run r, Engine e, Worker h, Set s, Queue q, Trace t, long bytes) { run = r; engine = e; host = h; set = s; queue = q; trace = t; width = e.words + 1; left = bytes / 8; table = new Table(bytes / 16); found = new long[16 * width]; }

  /** Takes over what TLC has. Null if it can't: then TLC still has everything, in the same order. */
  static Store enter(Run r, Engine e, Worker h, Set s, Queue q, Trace f) throws IOException {
    if (!e.ready()) throw new IllegalStateException("no code for these forms");
    for (Shape x : e.shapes) if (x.holds()) return null;
    if (q.wanted || q.tlc.size() == 0) return null;
    Store t = new Store(r, e, h, s, q, f, Runtime.getRuntime().maxMemory() / 4);
    h.flush(); TLCTrace.Enumerator known = f.elements();
    try { long n = 0; while (known.nextPos() != -1) { long fp = known.nextFP(); n++; if (!t.table.room(1) || !t.table.add(fp)) return null; } if (n != s.tlc.size()) return null; } finally { known.close(); }
    long all = q.tlc.size(); long[] row = new long[t.width];
    for (long i = 0; i < all; i++) {
      TLCState x = q.tlc.sDequeue();
      if (x == null) throw new IllegalStateException("the queue has fewer states than it says");
      if (x.getLevel() >= DEEP || e.read(x, row) == null || !t.room(1)) {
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
    s.store = t; q.store = t; f.store = t; return t;
  }
  /** TLC can't write states with a higher level to its queue on disk, and says so when it does. So from here on it goes on alone. */
  private static final int DEEP = Short.MAX_VALUE - 1;
  private void root(TLCState x) {
    if (roots == rootAt.length) { rootAt = Arrays.copyOf(rootAt, roots * 2); rootBy = Arrays.copyOf(rootBy, roots * 2); }
    rootAt[roots] = x.uid; rootBy[roots++] = x.workerId;
  }
  private TLCState state(int k, long at, int by) { TLCState s = engine.state(rows.get(k >> BITS), (k & PART - 1) * width); s.uid = at; s.workerId = (short) by; return s; }

  long distinct() { return table.size(); }
  /** False as soon as everything was handed over. */
  boolean used() { return trace.store == this; }
  long open() { int h = head; return size - h; }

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

  /** Goes on until TLC has to do something: the next state from the queue, or nothing more, because all states are done. */
  void run() throws IOException {
    if (fresh != null || given) throw new IllegalStateException("TLC has not finished a state");
    int count = 0; mine = null;
    while (head < size) {
      long[] part = rows.get(head >> BITS); int at = (head & PART - 1) * width, level = (int) part[at], me = head;
      if (queue.wanted || level >= DEEP || LEAVE > 0 && ++count > LEAVE) { leave(); return; }
      head++;
      long generated = -1;
      // Where every state is one for TLC, the code is only tried now and then.
      if ((EVERY == 0 || ++turn % EVERY != 0) && (asked < 100 || (me & 31) == 0)) {
        System.arraycopy(part, at + 1, engine.regs, 1, width - 1);
        // What goes wrong here goes wrong in TLC's own way when it does the same state.
        try { generated = look(part, at, level); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2) throw e; }
      }
      if (generated < 0 || generated == 0 && host.checksDeadlock()) { asked++; mine = state(me, me < roots ? rootAt[me] : TLCState.INIT_UID, me < roots ? rootBy[me] : host.myGetId()); mineRow = me; given = true; drop(me); return; }
      if (!room(many) || !table.room(many)) { head = me; leave(); return; }
      asked = 0; int unseen = 0;
      for (int i = 0; i < many; i++) if (table.add(fps[i])) { put(found, i * width, fps[i], me); unseen++; }
      host.done(generated, unseen, unseen > 0 ? level + 1 : 0);
      drop(me);
    }
  }
  /** Rows that nobody needs any more. */
  private void drop(int me) { if ((me + 1 & PART - 1) == 0) { rows.set(me >> BITS, null); left += (long) PART * width; } }

  /** The state that TLC has to do, once. */
  private TLCState take() { if (!given) return null; given = false; return mine; }
  /** TLC asks whether it has seen a fingerprint, and adds it. */
  private boolean seen(long fp) throws IOException {
    if (table.contains(fp)) return true;
    if (!table.room(1)) { leave(); return set.tlc.put(fp); }
    table.add(fp); if (extras == extra.length) extra = Arrays.copyOf(extra, extras * 2); extra[extras++] = fp; return false;
  }
  /** TLC would write into its file now that `s` comes from the state that it does. */
  void wrote(long fp, TLCState s) throws IOException {
    if (fresh != null || mine == null || extras == 0 || extra[extras - 1] != fp) throw new IllegalStateException("a new state that nobody has looked for");
    extras--; fresh = s; freshPrint = fp;
    if (HAND > 0 && ++hands % HAND == 0) leave();
  }
  /** TLC puts it into the queue. */
  private void append(TLCState s) throws IOException {
    if (s != fresh) throw new IllegalStateException("a state in the queue that nobody has found");
    long[] row = engine.read(s);
    if (row == null || !room(1)) { leave(); queue.tlc.sEnqueue(s); return; }
    row[0] = s.getLevel(); put(row, 0, freshPrint, mineRow); fresh = null;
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

  /**
   * Gives everything to TLC: fingerprints, where each state came from, and the states that are still to be done, in order. The records in the
   * file are the same ones, at the same places, as if TLC had written them itself.
   */
  private void leave() throws IOException {
    long[] at = Arrays.copyOf(rootAt, size); int me = host.myGetId();
    for (int i = roots; i < size; i++) {
      int from = parents.get(i >> BITS)[i & PART - 1]; long fp = prints.get(i >> BITS)[i & PART - 1];
      if (set.tlc.put(fp)) throw new IllegalStateException("a state was found twice");
      at[i] = host.record(at[from], from < roots ? rootBy[from] : me, fp);
    }
    if (mine != null) { mine.uid = at[mineRow]; mine.workerId = (short) (mineRow < roots ? rootBy[mineRow] : me); }
    if (fresh != null) { if (set.tlc.put(freshPrint)) throw new IllegalStateException("a state was found twice"); fresh.uid = host.record(mine.uid, mine.workerId, freshPrint); fresh.workerId = (short) me; }
    for (int i = 0; i < extras; i++) set.tlc.put(extra[i]);
    if (set.tlc.size() != table.size()) throw new IllegalStateException("states are missing");
    for (int i = head; i < size; i++) queue.tlc.sEnqueue(state(i, at[i], i < roots ? rootBy[i] : me));
    set.store = null; queue.store = null; trace.store = null;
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
    public boolean put(long fp) throws IOException { Store s = store; return s != null ? s.seen(fp) : tlc.put(fp); }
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

  /** TLC's trace files, which are not complete while the store is in use. */
  static final class Trace extends ConcurrentTLCTrace {
    volatile Store store;
    Trace(String dir, String file, TraceApp tool) throws IOException { super(dir, file, tool); }
    private void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    @Override public TLCStateInfo[] getTrace(TLCState s) throws IOException { complete(); return super.getTrace(s); }
    @Override public TLCStateInfo[] getTrace(TLCState from, TLCState to) throws IOException { complete(); return super.getTrace(from, to); }
    @Override public void printTrace(TLCState a, TLCState b) throws IOException, WorkerException { complete(); super.printTrace(a, b); }
  }

  /** The queue. Whoever stops the workers makes the store hand over everything first. */
  static final class Queue implements IStateQueue {
    final IStateQueue tlc; volatile Store store; volatile boolean wanted;
    private Queue(IStateQueue q) { tlc = q; }
    static IStateQueue of(IStateQueue q) { return q.getClass() == DiskStateQueue.class ? new Queue(q) : q; }
    public void enqueue(TLCState s) { tlc.enqueue(s); }
    public TLCState dequeue() { return tlc.dequeue(); }
    public void sEnqueue(TLCState s) { Store t = store; if (t == null) { tlc.sEnqueue(s); return; } try { t.append(s); } catch (IOException e) { throw new java.io.UncheckedIOException(e); } }
    public void sEnqueue(TLCState[] s) { tlc.sEnqueue(s); }
    public void sEnqueue(StateVec s) { tlc.sEnqueue(s); }
    public TLCState sDequeue() { Store t = store; TLCState s = t == null ? null : t.take(); return s != null ? s : tlc.sDequeue(); }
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
