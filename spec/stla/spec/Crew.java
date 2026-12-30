package stla.spec;

import java.util.*;

/**
 * Several workers that search together on the rows of a {@link Store}: the thread that has the store, and helpers with threads of their own. TLC's other workers stand still all the time. They search in phases. A phase begins when enough
 * states wait, and it ends when none is left, or when something has to happen that only one can do while all others stand still: TLC looks at a state, the table grows, or somebody wants the workers to stop. Between two phases the store
 * goes on as with one worker. A phase begins with the thread that has the store, and whoever sees that more waits than the workers of now can take calls another one.
 *
 * - The states that wait are pieces of at most 64 rows, all of one level, in a list. A worker takes the first piece, or some of them if many wait. For each piece it makes the next states of all its states ({@link Loop}), and looks for them.
 *   The longer the code needs for a state, the smaller are the pieces.
 * - Each worker has a block of rows for the new states that it finds. They go to the end of the list as whole pieces, and at once if another worker has nothing to do.
 * - A state gets into the table by one instruction that no other processor can interrupt, and only if its place is still empty. Nothing ever leaves the table. So no state gets there twice, and a state is known by its whole row only, as
 *   with one worker.
 * - Before a worker looks for the next states of a piece, it knows how many there are, and there is room for all of them. So it never has to stop in the middle of a state for want of room.
 * - An answer that is missing in {@link Terms} is worked out by the worker that needs it, while the others go on: they see either the whole answer or none. Only what needs TLC's objects or its evaluator is done by one at a time.
 * - With a symmetry each worker makes the words that are compared, with tables of its own ({@link Images}, {@link Keys}). The numbers of values are the same for all, so all of them find the same smallest words.
 *
 * TLC with several workers also finds the states in an order that depends on the time. The states themselves, how many next states they have, and whether something is violated do not depend on it.
 */
final class Crew {
  private static final int BLOCK = 64;
  /** So many pieces a worker takes at most at once, and so many blocks of 64 rows it gets at most. The more there is to do, the less often the workers should have to wait for each other. */
  private static final int MANY = 16;
  /** For tests: the most rows in a piece; how many states have to wait before a phase begins; it ends after so many pieces; and tables with so many places grow by the work of all. */
  static final int LARGE = Integer.getInteger("stla.compile.crew.large", 1 << 16);
  static final int LEAST = Integer.getInteger("stla.compile.crew.least", 4 * BLOCK); private static final int MOST = Math.max(1, Math.min(BLOCK, Integer.getInteger("stla.compile.crew.piece", BLOCK))), END = Integer.getInteger("stla.compile.crew.end", 0);
  /**
   * With a SYMMETRY, or with a VIEW that is more than some variables, several workers do not search together yet: the store does all alone. There the first state that is found stands for all that count as the same one. If these differ in something that decides about the next states, the numbers of states depend on the
   * order. That is so with a counter that the view leaves out, and also where CHOOSE takes one of two model values that can change places. TLC with several workers nearly always prints the numbers of a single worker there, and the threads of a crew printed others in half of the runs.
   * `-Dstla.compile.crew.keyed=true`, for tests: they do so all the same.
   */
  static final boolean KEYED = Boolean.getBoolean("stla.compile.crew.keyed");
  /** What stands there for a row without a state instead of the number of the row that it came from. */
  static final int HOLE = Rows.NONE;
  /** Why a phase ends: nothing is left; the table or the rows have to grow; TLC has to look at a state; the answers need more room than there is; somebody wants the workers to stop; a test wants it; the store is faster alone. */
  private static final int LEFT = 0, GROW = 1, TLC = 2, TERMS = 3, STOP = 4, TESTED = 5, SLOW = 6; private static final String[] WHY = {"nothing left", "more room", "TLC", "answers", "stopped", "test", "slow"};

  private final Store s; private int size; private final Hand[] hands;
  Crew(Store s, int n) { this.s = s; size = n; hands = new Hand[n]; for (int i = 0; i < n; i++) hands[i] = new Hand(i); list = new long[2 * front() + 64]; next = end = front(); }

  // ---------------------------------------------------------------- the states that wait

  /** Pieces of rows. In front of the first one there is room for those that somebody gives back. During a phase, this and all that the workers share belongs to whoever has the monitor of this object. */
  private long[] list; private int next, end; private long waiting;
  private int front() { return (3 + MANY) * size + 2; }
  private static long piece(int first, int n, int level) { return (long) first << 32 | (long) level << 8 | n; }
  static int first(long p) { return (int) (p >>> 32); }
  static int level(long p) { return (int) p >>> 8; }
  static int count(long p) { return (int) p & 255; }
  /** So many states make a piece, which should take about 20 microseconds; and so many pieces have to wait for each worker before another one comes, enough for 100. */
  private int portion = MOST, each = 1;
  /**
   * Where many states wait, a piece in the list has as many as it can, and whoever takes some leaves the rest there. With pieces of one state each, the list would take more memory than a word for each state that waits.
   */
  private int part() { return waiting > MUCH ? MOST : portion; }
  /** For tests, `-Dstla.compile.crew.much=N`: from so many states on. */ private static final int MUCH = Integer.getInteger("stla.compile.crew.much", 1 << 12);
  /** How many shares for a worker wait. */
  private int shares() { return (int) Math.max(end - next, Math.min(Integer.MAX_VALUE, waiting / portion)); }
  /** How many states have to wait before a phase begins, if the store does so many in so many nanoseconds. */
  static int least(double n, double nanos) { return !FAST || nanos <= 0 ? LEAST : (int) Math.max(Math.min(8, LEAST), Math.min(LEAST, n / nanos * 100000)); }
  /** Rows that come after all others. */
  void add(int first, int n, int level) { waiting += n; while (n > 0) { int k = Math.min(n, part()); if (end == list.length) room(); list[end++] = piece(first, k, level); first += k; n -= k; } }
  /** At most 64 rows that come before all others. */
  void front(int first, int n, int level) { if (n == 0) return; if (next == 0) room(); waiting += n; list[--next] = piece(first, n, level); }
  private void room() { int n = end - next, f = front(); long[] l = 2 * (n + f) > list.length ? new long[2 * (n + f) + 64] : list; System.arraycopy(list, next, l, f, n); list = l; next = f; end = f + n; }
  /** The next piece for the store itself; 0 if there is none. */
  long next() { if (next == end) return 0; long p = list[next++]; waiting -= count(p); return p; }
  long waiting() { return waiting; }
  /** The words that the list takes; how many pieces it has, and one of them. */
  long words() { return list.length; } int pieces() { return end - next; } long piece(int i) { return list[next + i]; }

  /**
   * Between two phases: every row in front of the answer is done, or has no state, and that stays so; `most` at most. A worker goes on with what is left of its last block in the next phase. If that lies in front, it leaves it, and gets another one.
   */
  int done(int most) {
    // Until the next phase the list only gets shorter, so what was the first row stays right.
    int n = end - next; if (scanned != phases || n < lots - (lots >> 3)) { low = Integer.MAX_VALUE; for (int i = next; i < end; i++) low = Math.min(low, first(list[i])); scanned = phases; lots = n; } most = Math.min(most, low);
    for (Hand h : hands) if (h.w != null && h.w[Loop.SIZE] < Math.min(most, h.w[Loop.ROOM])) h.w[Loop.ROOM] = h.w[Loop.SIZE]; return most;
  }
  /** The first row in the list, in which phase that was, and how many pieces there were then. */ private int low, scanned = -1, lots;
  /** How many rows a phase needs to begin, at least. */
  long rows() { return (long) size * MANY * BLOCK + 2 * asked; }

  /** States that a worker could not do, and how many new states it had already found from each of them. The store does them before the next phase: they come first. */
  private final Map<Integer, Integer> begun = new HashMap<>();
  /** The number for a row, once; -1 if it is none of these. */
  int begun(int row) { if (begun.isEmpty()) return -1; Integer n = begun.remove(row); return n == null ? -1 : n; }

  // ---------------------------------------------------------------- phases

  private volatile boolean ending, busy; private boolean over; private int why, tested, phases, highest; private long pieces, takes; private final int[] ends = new int[WHY.length]; private Throwable bad;
  /** How many workers take part in this phase, how many of these are not through with it, and how many have nothing to do at the moment. */
  private int joined, active; private volatile int idle;
  /** The first row that belongs to no block; how many states the table may have; how many places in it are given away; the states in it, and how many of them are done. */
  private int top; private long most, given, states, done, before;
  /** Next states that TLC has not heard of yet. */
  private long made;
  /** How many rows a worker gets at once in this phase, and how many places in the table. */
  private int run, credit;

  /** Whether the workers may search together now, if so many states wait. */
  boolean ready(long open) { return begun.isEmpty() && pause <= 0 && !stale && open >= least(alone, 1); }
  /** How many more states the table should have room for when a phase begins. */
  long wants(long states) { return Math.max(Math.max(1024, 2 * asked) * Math.min(8, size), states / 2); }
  /** The most places that a worker has asked for in vain; and how many phases in a row have ended for want of room before anything was done. */
  private long asked; private int vain;
  boolean busy() { return busy; }
  /** The store has its own numbers again. */
  void rests() { busy = false; }
  void again(int row, int n) { begun.put(row, n); }
  /** So many workers search together: as many as TLC would have, if there are so many processors. `-Dstla.compile.crew=N`, for tests: so many in any case; 0 or 1: the store works alone. */
  static int workers() { return Integer.getInteger("stla.compile.crew", Math.min(tlc2.TLCGlobals.getNumWorkers(), Runtime.getRuntime().availableProcessors())); }
  synchronized long states() { return states; }
  /** How many states were done in the last phase. */
  long finished() { return done - before; }
  synchronized long open() { return Math.max(0, states - done); }
  private void finish(int w) { if (ending) return; ending = true; why = w; notifyAll(); }
  /** Somebody wants the workers to stop. */
  synchronized void stop() { if (busy) finish(STOP); }
  /** The store does not need the helpers any more. */
  synchronized void close() {
    over = true; for (Hand h : hands) synchronized (h) { h.notify(); } if (phases == 0) return;
    StringBuilder b = new StringBuilder("crew of " + size + ", at most " + highest + " at once: " + phases + " phases"); for (int i = 0; i < WHY.length; i++) if (ends[i] > 0) b.append(", ").append(WHY[i]).append(' ').append(ends[i]); Run.count(b.append("; ").append(pieces).append(" pieces, taken ").append(takes).append(" times").toString()); phases = 0;
  }

  /** So many parts of the work wait. If they are enough for more than the workers of now, others come. Those that have nothing to do come first, and somebody else has told them. */
  private void more(int parts) { for (int i = 0; i < 2 && joined < size && idle == 0 && parts > joined; i++) { joined++; active++; highest = Math.max(highest, joined); } }
  /** They come now. To start a thread takes a while, so that is outside of the monitor. If there can't be so many threads, there are no more workers than that: one that can't come leaves at once. */
  private void call(int from, int to) { for (int i = from; i < to; i++) if (!hands[i].call()) synchronized (this) { size = Math.min(size, i); leave(); } }
  /** Whether there is no room for what they need, however often they try. */
  boolean stands() { return vain > 3; }

  /** One phase. All states that wait are in the list. `rows`: how many rows are in use, with holes; `valid`: how many of them have a state. Afterwards {@link #top} and {@link #states} say the same. */
  void search(int rows, long valid) {
    top = rows; most = s.most; states = given = valid; before = done = valid - waiting; tested = 0;
    // All of them together ask for an eighth of the places at once.
    run = (int) Math.max(BLOCK, Math.min(MANY * BLOCK, (most - valid) / (16L * size) & -BLOCK)); credit = (int) Math.max(BLOCK, Math.min(4 * MANY * BLOCK, (most - valid) / (8L * size)));
    s.engine.terms.again();
    phases++; busy = true; begin = System.nanoTime(); all(false); ends[why]++; judge(System.nanoTime() - begin); vain = why == GROW && done == before ? vain + 1 : 0;
    if (Terms.TWICE) s.engine.terms.sound(); for (int i = 0; i < joined; i++) hands[i].end(); for (int i = 0; i < joined; i++) hands[i].rest(); for (int i = 0; i < joined; i++) hands[i].stuck(); s.host.done(made, NONE, 0, 0); made = 0;
    if (states - done != waiting) throw new IllegalStateException("of " + states + " states " + done + " are done, but " + waiting + " wait");
  }
  /** Whether they fill a larger table now. */
  private boolean moving;
  /** The store's thread begins with something, others come, and it waits for the last one. */
  private void all(boolean move) {
    synchronized (this) { moving = move; ending = false; idle = 0; joined = active = 1; }
    try { hands[0].go(); } catch (Throwable e) { failed(e); }
    synchronized (this) { active--; while (active > 0) try { wait(); } catch (InterruptedException e) { } }
    if (bad != null) throw new IllegalStateException("a worker has failed: " + bad, bad);
  }
  private static final long[] NONE = new long[32];
  int top() { return top; }
  private synchronized void failed(Throwable e) { if (bad == null) bad = e; finish(STOP); }
  private synchronized void leave() { if (--active == 0) notifyAll(); }

  /**
   * It must not take longer than with one worker. So the crew knows how many states the store has done alone in a nanosecond, when it did so last; 0 if nobody knows. Together they have to be so much faster, and they get so many nanoseconds
   * to show it, in one phase or in several.
   */
  private double alone; private static final double GAIN = 1.1; private static final long WHILE = Long.getLong("stla.compile.crew.while", 2000000); private long looks, begin, together, nanos;
  /**
   * For how many states the store works alone before the next phase, if they were not faster together: each time in a row for twice as many. And whether it has to do some states alone to know how fast that is now: a larger table is slower.
   * `-Dstla.compile.crew.while=N`, for tests: the time to show it, or 0 if there are phases in any case.
   */
  private long pause, penalty = 1 << 12, single, spent; private boolean stale = FAST; private static final boolean FAST = WHILE > 0;
  /** The store has done some states alone. */
  void alone(long n, long nanos) {
    if (!FAST) return; pause -= n; single += n; spent += nanos; if (spent <= WHILE / 10 || single == 0) return;
    alone = (double) single / spent; single = spent = 0; stale = false; portion = (int) Math.max(1, Math.min(MOST, alone * 20000)); each = (int) Math.max(1, alone * 100000 / portion);
  }
  /** Whether they would have to be faster, if they have done so many states in so many nanoseconds more than those that are written down. */
  private boolean slow(long n, long t) { return FAST && alone > 0 && nanos + t > WHILE && together + n < (nanos + t) * alone * GAIN; }
  private void judge(long t) {
    if (slow(done - before, t)) { pause = penalty; penalty = Math.min(penalty * 2, 1 << 24); together = nanos = 0; } else if (nanos + t > WHILE) { penalty = 1 << 12; together = nanos = 0; } else { together += done - before; nanos += t; }
    stale = FAST && why == GROW;
  }

  // ---------------------------------------------------------------- what the workers share during a phase

  /**
   * What the workers share, and why each of them sees what the others have written, also on ARM, where another processor can see two writes in another order: the table of states and the rows, see {@link Loop}; the values and the answers, see `Mach.look`, `Terms.enter` and `Terms.write`. The list of pieces, blocks of rows, the numbers of
   * states, and all that is made before a phase begins, code included, go through the monitor of this object. While they fill a larger table (`move`), each one writes only its own slice, and the old one doesn't change; they meet at the monitor when they are done.
   */

  /** The next pieces for a worker whose last ones are done. False if the phase is over. */
  private boolean take(Hand h) { int from, to; boolean r; synchronized (this) { from = joined; r = next(h); to = joined; } if (to > from) call(from, to); return r; }
  private boolean next(Hand h) {
    h.tally(); h.part = part(); if (h.me == 0) look(); if (END > 0 && ++tested > END) finish(TESTED);
    if (idle > 0) h.close(); publish(h);
    while (!ending) {
      if (next < end) {
        // A large share for each of them only as long as enough is left for all.
        int n = Math.max(1, Math.min(MANY, shares() / (2 * joined))); takes++; h.at = h.has = 0;
        while (n-- > 0 && next < end) {
          long p = list[next]; if (level(p) >= Store.DEEP) break; int c = count(p), k = Math.min(c, portion);
          if (k == c) next++; else { list[next] = piece(first(p) + k, c - k, level(p)); p = piece(first(p), k, level(p)); } waiting -= k; h.mine[h.has++] = p;
        }
        pieces += h.has; more(shares() / each);
        if (h.has > 0) return true; finish(STOP); break;
      }
      // Nothing waits. What this worker has found itself comes first. If all others have nothing to do either, that was all.
      if (h.open() > 0) { h.close(); publish(h); continue; }
      if (idle == active - 1) { finish(LEFT); break; }
      idle++; try { wait(); } catch (InterruptedException e) { } idle--;
    }
    h.close(); publish(h); return false;
  }
  /** The first worker comes by: somebody can want the workers to stop, TLC's reports need the numbers of now, and it can turn out that the store would be faster alone. */
  private void look() {
    if (s.queue.wanted()) { finish(STOP); return; } s.host.done(made, NONE, 0, deepest); made = 0; if (++looks % LOOKS == 0 && slow(done - before, System.nanoTime() - begin)) finish(SLOW);
  }
  private int deepest; private static final int LOOKS = WHILE < 100000 ? 1 : 16;
  /** From now on, the pieces with new states of a worker wait for somebody. */
  private void publish(Hand h) { if (h.news == 0) return; for (int i = 0; i < h.news; i++) { long p = h.fresh[i]; if (end == list.length) room(); list[end++] = p; waiting += count(p); } for (int i = Math.min(idle, h.news); i > 0; i--) notify(); h.news = 0; }
  private synchronized void full(Hand h) { publish(h); }
  /** Others have nothing to do, so a worker gives away what it has not begun yet. */
  private synchronized void share(Hand h) { if (idle == 0 || ending) return; h.close(); publish(h); int n = h.has - h.at; while (h.has > h.at) { long p = h.mine[--h.has]; front(first(p), count(p), level(p)); } for (int i = Math.min(idle, n); i > 0; i--) notify(); }
  /** The block of a worker is full: it gets another one. There is room for it, see `room`. */
  private synchronized void block(Hand h) { h.block(top, run); top += run; }
  /** Whether a worker may find `n` new states. If there is no room for them, all have to stop, and the store makes more. */
  private synchronized boolean room(Hand h, long n) {
    if (ending) return false; long want = Math.max(n, credit) - h.credit; if (given + want > most) want = n - h.credit;
    // The places that are given away and not used yet need rows, and each worker can leave a block that is not full.
    if (given + want > most || !rows(top + (given + want - states) + (long) size * run)) { asked = Math.max(asked, n); finish(GROW); return false; }
    given += want; h.credit += want; return true;
  }
  private boolean rows(long n) {
    // No row moves when there are more, so the others can go on.
    return n <= s.rows.rooms() || n <= Rows.MOST && s.more(n);
  }

  /** The old table in slices, and the next one that nobody has taken; and what did not fit into its slice of the new one. */
  private long old, places, larger; private int narrower, times, slices, slice; private final List<Long> late = new ArrayList<>(); private static final int SLICES = Math.max(2, LARGE / 8);
  /** Several workers fill a table that is two or four times as large; `shift` is the one of the new table. Answers those for which there was no room where they should be. */
  List<Long> move(long from, long places, long to, int shift, int by) { old = from; this.places = places; larger = to; narrower = shift; times = by; slices = (int) Math.max(1, places / SLICES); slice = 0; late.clear(); all(true); return late; }
  /** The next slice; -1 if there is none. */
  private int slice() { int from, to, r; synchronized (this) { if (slice == slices || ending) return -1; r = slice++; from = joined; more(slices - r); to = joined; } if (to > from) call(from, to); return r; }

  // ---------------------------------------------------------------- one worker

  /** The first one is the thread that has the store. */
  private final class Hand {
    final int me; Hand(int i) { me = i; }
    private Thread thread; private boolean called;
    /** It takes part from now on. False if there can't be so many threads. */
    boolean call() {
      if (thread == null) { Thread t = new Thread(this::help, "helper-" + me); t.setDaemon(true); try { t.start(); } catch (OutOfMemoryError e) { return false; } thread = t; }
      synchronized (this) { called = true; notify(); } return true;
    }
    private void help() {
      for (; ; ) {
        synchronized (this) { while (!called) { if (over) return; try { wait(); } catch (InterruptedException e) { } } called = false; }
        try { go(); } catch (Throwable e) { failed(e); } leave();
      }
    }
    /** The words of {@link Loop}, the lists of next states, and the registers of the code: none of it shares a line of the processor's cache with that of another worker. */
    private long[] w, out, regs, tregs, answers; private final long[] none = new long[18];
    /** Its new states that nobody else knows of begin here and have this level. The next free row is in SIZE, and the end of the block in ROOM. */
    int from, level = -1; /** So many of them make a piece for the list. */ private int part = 1; /** New states that it may still find. */ long credit;
    /** The pieces that it has taken, how many, and the next one of them; and those with its new states that go to the others with the next visit there. */
    final long[] mine = new long[MANY], fresh = new long[4 * MANY]; int has, at, news;
    /** Cuts whole pieces off its new states; `close` also takes what is left of them. */
    private void cut() { while (open() >= part) cut(part); }
    void close() { cut(); if (open() > 0) cut(open()); }
    private void cut(int n) { if (news == fresh.length) full(this); fresh[news++] = Crew.piece(from, n, level); from += n; deepest = Math.max(deepest, level); }
    /** New states in blocks that are full, where counting began in the present one, and states that it has done, since the last time that somebody counted; and the highest level of a new state. */
    private int filled, base, did, deepest;
    /** What it could not do at the end: rows, their level, and the one that somebody else has to look at, or -1. */
    private int left, stop, deep, stuck = -1, found;
    int open() { return (int) w[Loop.SIZE] - from; }
    private int used() { return filled + (int) w[Loop.SIZE] - base; }

    void begin() {
      Store t = s; if (w == null) { w = new long[Loop.LENGTH + 32]; out = new long[4096]; } if (regs == null || regs.length != t.regs.length + 32) regs = new long[t.regs.length + 32]; if (tregs == null || tregs.length != t.tregs.length + 32) tregs = new long[t.tregs.length + 32];
      if (w.length != t.words.length + 32) w = Arrays.copyOf(w, t.words.length + 32); System.arraycopy(t.words, Loop.LENGTH, w, Loop.LENGTH, t.words.length - Loop.LENGTH); // which conditions of the invariants have to be looked at
      t.rows.tell(w); w[Loop.CODE] = t.code; System.arraycopy(t.testAt, 0, w, Loop.TEST, 4); if (out.length < 2 + 2 * t.mach.most) out = new long[2 + 2 * t.mach.most]; out[1] = out.length - t.mach.most;
      credit = 0; if (view == null) view = new Terms(t.engine.terms); view.look(); answers = view.table; stuck = -1; left = stop = has = at = news = 0;
      Images.Rows r = t.images(); fills = r != null; if (fills) { if (keys == null || !keys.of(r)) keys = r.view(view, hands.length); keys.look(); }
    }
    /** With a symmetry, what makes the words that are compared: its own tables of what it has found out. */ private Images.Rows keys; private boolean fills;
    /** What it has done since the last time. */
    void tally() {
      made += w[Loop.WORDS] / (s.width + 2); w[Loop.WORDS] = 0; done += did; did = 0;
      int n = used(); if (n > 0) { states += n; credit -= n; } Crew.this.deepest = Math.max(Crew.this.deepest, deepest); filled = 0; base = (int) w[Loop.SIZE];
    }
    void block(int k, int n) { long[] w = this.w; close(); filled += (int) w[Loop.ROOM] - base; w[Loop.START] += k - w[Loop.ROOM]; from = base = k; w[Loop.SIZE] = k; w[Loop.ROOM] = k + n; }
    /** After a phase: TLC gets the numbers. A row that another worker was faster with has no state. */
    void end() { if (view != null) view.gives(); answers = null; if (w == null) return; s.host.done(0, w, Loop.DEGREE, deepest); deepest = 0; int k = (int) w[Loop.SIZE]; if (k < w[Loop.ROOM]) s.rows.from(k, HOLE); }
    void rest() { while (has > at) { long p = mine[--has]; front(first(p), Crew.count(p), Crew.level(p)); } if (stuck < 0) { front(left, stop - left, deep); return; } front(stuck + 1, stop - stuck - 1, deep); front(left, stuck - left, deep); }
    void stuck() { if (stuck < 0) return; front(stuck, 1, deep); begun.put(stuck, found); }

    void go() { if (moving) move(); else work(); }
    private void work() {
      // Without memory for that, there is no such worker, and the store sees how it goes on.
      try { begin(); } catch (OutOfMemoryError e) { give(GROW); return; }
      while (take(this)) while (at < has && !ending) {
        long p = mine[at++]; if (level != Crew.level(p) + 1) { close(); level = Crew.level(p) + 1; }
        piece(p); cut(); if (idle > 0) share(this);
      }
    }
    /** Does the states of a piece, as far as the code can. */
    private void piece(long p) {
      Run.fails(); long[] w = this.w; int from = first(p), to = from + Crew.count(p), n = s.width + 2; w[Loop.HEAD] = from; w[Loop.LEVEL] = Crew.level(p);
      while (w[Loop.HEAD] < to) {
        int head = (int) w[Loop.HEAD]; w[Loop.AHEAD] = head; w[Loop.LISTS] = 0; w[Loop.LIMIT] = to; w[Loop.PHASE] = 0; w[Loop.STOP] = 1; asked = -1;
        boolean ok = lists(head) && fill(head); if (ok) { long k = used() + (out[0] - 2) / n; ok = !ending && (k <= credit || room(this, k)); }
        if (ok) { w[Loop.STOP] = 0; w[Loop.LIMIT] = head + w[Loop.LISTS]; ok = states(); }
        if (!ok) { left = (int) w[Loop.HEAD]; stop = to; deep = Crew.level(p); did += left - from; return; }
      }
      did += to - from;
    }
    private int search() { return Machine.search(s.shared, w, out, regs, tregs, answers, s.engine.terms.cells); }
    private boolean give(int why) { synchronized (Crew.this) { finish(why); } return false; }
    /** Makes the next states of the states from `head` on, of all or of the first ones. Nobody can see anything of that yet. */
    private boolean lists(int head) {
      long[] w = this.w; int most = s.mach.most;
      for (; ; w[Loop.PHASE] = 1) {
        int k = search(); if (k == Loop.LISTED) return true;
        if (k == Loop.CODE_SAYS + 3) { if (!answer(regs, s.whole.ask)) { stuck = head + (int) w[Loop.NEXT]; found = 0; return give(TERMS); } }
        else if (k == Loop.CODE_SAYS + 2) {
          // As in `Store.go`: too many for the lists means fewer states ahead. If those of one state are too many, TLC does it.
          if (out.length * 2L > Math.max(1 << 14, Engine.WORDS / size)) { int i = (int) w[Loop.NEXT]; if (i == 0) { stuck = head; found = 0; return give(TLC); } out[0] = w[Loop.AT + i]; w[Loop.COUNT] = i; k = search2(); if (k == Loop.LISTED) return true; throw new IllegalStateException("lists that do not end"); }
          try { out = Arrays.copyOf(out, Math.max(out.length * 2, (int) out[0] + 2 * most)); } catch (OutOfMemoryError e) { stuck = head + (int) w[Loop.NEXT]; found = 0; return give(TLC); } out[1] = out.length - most;
        } else throw new IllegalStateException("the code for a whole state asks");
      }
    }
    private int search2() { w[Loop.PHASE] = 2; return search(); }
    /**
     * Up to symmetry, the words that are compared are not in the lists yet, see `Store.fill`. Where TLC might fail to compare something, the states in front of that one are done now, and that one is the first of the next lists. When it is the first one, the store has to do it.
     */
    private boolean fill(int head) {
      if (!fills) return true; long[] w = this.w; int end = (int) out[0], at, i = 0, why = TLC; boolean room = true;
      try { at = keys.fill(out, 2, end); } catch (Terms.Crowd | Terms.Full e) { at = keys.at; room = false; } catch (OutOfMemoryError e) { at = keys.at; room = false; keys = null; } // something in it can be half done, so the next phase begins with another one
      if (Terms.TWICE && keys != null) twice(at);
      w[Loop.PHASE] = 3; if (room && at >= end) return true; while (i + 1 < w[Loop.LISTS] && w[Loop.AT + i + 1] <= at) i++;
      if (i == 0 || !room) { stuck = head + i; found = 0; return give(room ? TLC : TERMS); } w[Loop.LISTS] = i; out[0] = w[Loop.AT + i]; return true;
    }
    /** For tests: the store's own tables have to find the same words, for all next states in front of `end`. */
    private void twice(int end) {
      int n = s.width; long[] r = new long[n]; for (int p = 2; p < end; p += out[p] < 0 ? 2 : n + 2) if (out[p] >= 0) { System.arraycopy(out, p + 1, r, 0, n); try { if (!view.under(() -> s.images().key(r, 0))) continue; } catch (Terms.Crowd | Terms.Full | Code.Ask e) { continue; } for (int i = 0; i < n; i++) if (r[i] != out[p + 1 + i]) throw new IllegalStateException("another smallest state: word " + i + " is " + out[p + 1 + i] + ", but it should be " + r[i]); if (keys.hash(r) != out[p + 1 + n]) throw new IllegalStateException("another hash of the smallest state"); }
    }
    /** Looks for all of them. False if somebody else has to go on: then `stuck` says where, and nothing of the next state at that place has happened. */
    private boolean states() {
      long[] w = this.w;
      for (; ; ) {
        int k = search(); if (k == Loop.DONE) return true;
        if (k == Loop.FULL) { Crew.this.block(this); w[Loop.PHASE] = 4; continue; }
        if (k != Loop.HERE && k != Loop.BEFORE) throw new IllegalStateException("result " + k + " of the search");
        if (!asks(k)) { stuck = (int) w[Loop.HEAD]; found = (int) (w[Loop.SIZE] - w[Loop.START]); return give(TLC); }
        w[Loop.PHASE] = k == Loop.HERE ? 4 : 0;
      }
    }
    /** The place where the tests got their answers last. */
    private int asked;
    /** The code has stopped in front of a next state, or, if the constraints come first, of a state. Perhaps a test only needs an answer. So all tests get their answers here, and the code goes on. When it comes back to the same place, it is something else. */
    private boolean asks(int k) {
      int p = (int) w[Loop.PLACE], end = (int) w[Loop.AT + 1 + (int) (w[Loop.HEAD] - w[Loop.AHEAD])]; if (k == Loop.HERE && (p >= end || out[p] < 0)) return false;
      int at = 2 * p + (k == Loop.HERE ? 0 : 1); if (at == asked) return false; asked = at;
      do { if (out[p] >= 0) for (int i = 0; i < 4; i++) if (s.test[i] != null) look(i, p); p += out[p] < 0 ? 2 : s.width + 2; } while (k == Loop.BEFORE && p < end);
      return true;
    }
    private void look(int i, int p) {
      long[] r = tregs; int n = s.width, o = 1; if (i == Store.STEP || i == Store.IMPLIED) { s.row((int) w[Loop.HEAD], r, 1); o += n; } System.arraycopy(out, p + 1, r, o, n); if (i == Store.VALID) r[o + n] = s.masks[(int) out[p]];
      Code c = s.test[i]; if (c.leveled) r[c.level] = w[Loop.LEVEL] + (i == Store.STATE || i == Store.VALID ? 1 : 0); if (c.hold > 0) r[c.hold] = 0; while (Machine.exec(s.testAt[i], r, none, answers, s.engine.terms.cells) == 3) if (!answer(r, c.ask)) return;
    }
    /**
     * A slice of the old table goes into the larger one, see {@link Grow}. No other worker writes there: a state stands at its place, or behind it with no empty place in between. So those that belong to this slice are in it, or right behind it. Where the new
     * one has no room for one at the end of its slice, the store does that one afterwards.
     */
    private void move() { for (int i; (i = slice()) >= 0; ) move(places * i / slices, places * (i + 1) / slices); }
    private long[] slice;
    private void move(long lo, long hi) {
      long code = Grow.part(s.inside());
      if (code != 0) {
        if (slice == null) slice = new long[Grow.LATE + 1 + Grow.ROOM]; long[] w = slice; w[Grow.FROM] = lo; w[Grow.TO] = hi; w[Grow.SHIFT] = narrower; w[Grow.MASK] = places - 1; w[Grow.OLD] = old; w[Grow.NEW] = larger; w[Grow.START] = lo << times; w[Grow.STOP] = hi << times; w[Grow.END] = lo + places;
        do { w[Grow.LATE] = 0; Machine.run(code, w, none, none); if (w[Grow.LATE] > 0) synchronized (late) { for (int i = 0; i < w[Grow.LATE]; i++) late.add(w[Grow.LATE + 1 + i]); } } while (w[Grow.LATE] == Grow.ROOM); return;
      }
      long o = old, t = larger, m = places - 1, stop = hi << times; int z = narrower; boolean in = s.inside();
      for (long q = lo; q < lo + places; q++) {
        long x = Machine.get(o + 8 * (q & m)); if (x == 0) { if (q >= hi) return; continue; } long h = in ? Pack.hash(x & Long.MAX_VALUE) : x; long from = h >>> z + times; if (from < lo || from >= hi) continue;
        long k = h >>> z; while (k < stop && Machine.get(t + 8 * k) != 0) k++; if (k < stop) Machine.put(t + 8 * k, x); else synchronized (late) { late.add(x); }
      }
    }
    /** What it sees of the values. */ private Terms view;
    /** Answers the question that the code has left in `r`. False if there is no room for the answer. */
    private boolean answer(long[] r, int at) { boolean ok = view.asked(r, at); answers = view.table; return ok; }
  }
}
