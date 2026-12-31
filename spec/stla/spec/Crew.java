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
 *
 * With a SYMMETRY or a VIEW the numbers of states can depend on the order. There, and at the beginning for all others, they work in the order of one worker, see {@link #line}: the helpers only make the lists of next states, and the thread that has the store takes these one after the other, as they stand in the queue.
 */
final class Crew {
  private static final int BLOCK = 64;
  /** So many pieces a worker takes at most at once, and so many blocks of 64 rows it gets at most. The more there is to do, the less often the workers should have to wait for each other. */
  private static final int MANY = 16;
  /** For tests: the most rows in a piece; how many states have to wait before a phase begins; it ends after so many pieces; and tables with so many places grow by the work of all. */
  static final int LARGE = Integer.getInteger("stla.compile.crew.large", 1 << 16);
  static final int LEAST = Integer.getInteger("stla.compile.crew.least", 4 * BLOCK); private static final int MOST = Math.max(1, Math.min(BLOCK, Integer.getInteger("stla.compile.crew.piece", BLOCK))), END = Integer.getInteger("stla.compile.crew.end", 0);
  /** `-Dstla.compile.crew.keyed=true`, for tests: with a SYMMETRY or a VIEW, too, they find the states in any order. Then the numbers of states can be others in each run, see `line`. */
  static final boolean KEYED = Boolean.getBoolean("stla.compile.crew.keyed");
  /** What stands there for a row without a state instead of the number of the row that it came from. */
  static final int HOLE = Rows.NONE;
  /** Why a phase ends: nothing is left; the table or the rows have to grow; TLC has to look at a state; the answers need more room than there is; somebody wants the workers to stop; a test wants it; the store is faster alone; it isn't certain how fast the store is alone. */
  private static final int LEFT = 0, GROW = 1, TLC = 2, TERMS = 3, STOP = 4, TESTED = 5, SLOW = 6, AGAIN = 7; private static final String[] WHY = {"nothing left", "more room", "TLC", "answers", "stopped", "test", "slow", "measured again"};

  private final Store s; private int size; private final Hand[] hands;
  /**
   * Whether the states are found in the order of one worker. Then the others only make the lists of next states, and the thread that has the store takes these in the order of the queue: it alone looks for the states and gives them their rows. So every run finds the same states in the same order, with the same numbers.
   */
  private final boolean order;
  /**
   * Without a SYMMETRY or VIEW, too, the workers search in the order of one until there are so many next states, and in any order from then on. Most specifications with an error have it before that. Then each run reports the same one, with the same trace: the one that TLC with one worker reports.
   * One thread takes all lists then, so it's the number of next states that says what this can cost, and not the number of states. For all of them it would cost too much where states are cheap. `-Dstla.compile.crew.first=N`, for tests; with less than usual in `LEAST` it is 0.
   */
  static final int FIRST = Integer.getInteger("stla.compile.crew.first", LEAST < 4 * BLOCK ? 0 : 1 << 22);
  /** `-Dstla.compile.crew.order=true`, for tests: always so. */ static final boolean ORDER = Boolean.getBoolean("stla.compile.crew.order");
  Crew(Store s, int n) { this(s, n, false); }
  Crew(Store s, int n, boolean order) { this.order = order; ring = new Lists[order ? 4 * n : 0]; for (int i = 0; i < ring.length; i++) ring[i] = new Lists(); this.s = s; size = n; hands = new Hand[n]; for (int i = 0; i < n; i++) hands[i] = new Hand(i); list = new long[2 * front() + 64]; turns = new long[list.length]; next = end = front(); }

  // ---------------------------------------------------------------- the states that wait

  /** Pieces of rows. In front of the first one there is room for those that somebody gives back. During a phase, this and all that the workers share belongs to whoever has the monitor of this object. */
  private long[] list; private int next, end; private long waiting;
  /**
   * The place of the first row of each piece: so many rows were put into the list before it. A row keeps its place when a worker takes its piece and gives it back, and the list is always in this order. So what is left at the end of a phase comes in the
   * order in which it would have been done. That can decide which error is found first.
   */
  private long[] turns; private long last;
  private int front() { return (3 + MANY) * size + 2; }
  private static long piece(int first, int n, int level) { return (long) first << 32 | (long) level << 8 | n; }
  static int first(long p) { return (int) (p >>> 32); }
  static int level(long p) { return (int) p >>> 8; }
  static int count(long p) { return (int) p & 255; }
  /** So many states make a piece, which should take about 20 microseconds, and longer with many workers, because all of them visit the same list; and so many pieces have to wait for each worker before another one comes, enough for five times as long. */
  private int portion = MOST, each = 1;
  /** How many nanoseconds the workers have needed for how many states lately. What the store has needed alone says little about it: it can have been the first states of all, for which everything comes up for the first time. In one model these took 80 microseconds each, and later ones 0.25. */
  private long cost2, did2;
  private void pace(Hand h) { cost2 += h.spent2; did2 += h.did; h.spent2 = 0; if (FAST && cost2 > 1000000) { pace((double) did2 / cost2); cost2 /= 2; did2 /= 2; } }
  private void pace(double speed) { long t = Math.max(20000, 5000L * joined); portion = (int) Math.max(1, Math.min(MOST, speed * t)); each = (int) Math.max(1, speed * 5 * t / portion); }
  /** How many states the store does alone in a nanosecond, or 0. */ double speed() { return alone; }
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
  void add(int first, int n, int level) { waiting += n; while (n > 0) { int k = Math.min(n, part()); if (end == list.length) room(); turns[end] = last; last += k; list[end++] = piece(first, k, level); first += k; n -= k; } }
  /** At most 64 rows that somebody has taken go back to their place. Nearly always that is in front of all others. */
  private void front(int first, int n, int level, long place) {
    if (n == 0) return; if (next == 0) room(); waiting += n; int i = --next; for (; i + 1 < end && turns[i + 1] < place; i++) { list[i] = list[i + 1]; turns[i] = turns[i + 1]; } list[i] = piece(first, n, level); turns[i] = place;
  }
  private void room() {
    int n = end - next, f = front(); boolean more = 2 * (n + f) > list.length; long[] l = more ? new long[2 * (n + f) + 64] : list, p = more ? new long[l.length] : turns;
    System.arraycopy(list, next, l, f, n); System.arraycopy(turns, next, p, f, n); list = l; turns = p; next = f; end = f + n;
  }
  /** The next piece for the store itself; 0 if there is none. `took`: the place of its rows, without their number. */
  long next() { if (next == end) return 0; took = turns[next]; long p = list[next++]; took -= first(p); waiting -= count(p); return p; }
  private long took;
  /** What is left of this piece. */
  void back(int first, int n, int level) { front(first, n, level, took + first); }
  long waiting() { return waiting; }
  /** The words that the list takes; how many pieces it has, and one of them. */
  long words() { return 2L * list.length; } int pieces() { return end - next; } long piece(int i) { return list[next + i]; }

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

  /** States that a worker could not do, and how many new states it had already found from each of them. The store does them before the next phase, and all that comes before them, too. */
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
  private void finish(int w) { if (ending) return; ending = true; why = w; notifyAll(); comes(); }
  /** One with this place has to be looked at by somebody else, for example because something is violated. What comes behind it waits. But the workers still do what comes before it: there can be another error. */
  private void until(long place, int w) { if (ending) return; if (limit == Long.MAX_VALUE) why = w; limit = Math.min(limit, place); notifyAll(); }
  private volatile long limit;
  /** Whether the row with this place has to wait. */
  private boolean waits(long place) { return ending || place >= limit; }
  /** Somebody wants the workers to stop. */
  synchronized void stop() { if (busy) finish(STOP); }
  /** The store does not need the helpers any more. */
  synchronized void close() {
    over = true; for (Hand h : hands) synchronized (h) { h.notify(); } if (phases == 0) return;
    StringBuilder b = new StringBuilder("crew of " + size + (order ? " in the order of one" : "") + ", at most " + highest + " at once: " + phases + " phases"); for (int i = 0; i < WHY.length; i++) if (ends[i] > 0) b.append(", ").append(WHY[i]).append(' ').append(ends[i]); if (paged > 0) b.append(", ").append(ends1).append(" of them at the end of a page of the queue, ").append(paged).append(" states up to there"); Run.count(b.append("; ").append(pieces).append(" pieces, taken ").append(takes).append(" times").toString()); phases = 0;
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
    if (Terms.TWICE) s.engine.terms.sound(); for (int i = 0; i < joined; i++) hands[i].end(); Hand[] l = Arrays.copyOf(hands, joined); Arrays.sort(l, (a, b) -> Long.compare(b.last(), a.last())); for (Hand h : l) h.rest(); if (END > 0) ordered(); s.host.done(made, NONE, 0, 0); made = 0;
    if (states - done != waiting) throw new IllegalStateException("of " + states + " states " + done + " are done, but " + waiting + " wait");
  }
  /** For tests, with `-Dstla.compile.crew.end=N`: the list is in the order of the places, and no row is in two pieces. */
  private void ordered() { for (int i = next; i + 1 < end; i++) if (turns[i] + count(list[i]) > turns[i + 1]) throw new IllegalStateException("piece " + (i - next) + " of the list is not in its place"); }
  /** Whether they fill a larger table now. */
  private boolean moving;
  /** The store's thread begins with something, others come, and it waits for the last one. */
  private void all(boolean move) {
    synchronized (this) { moving = move; ending = false; limit = Long.MAX_VALUE; idle = 0; joined = active = 1; }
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
    usual = usualTime > 0 ? usualStates / usualTime : 0; usualStates = usualStates * 7 / 8 + single; usualTime = usualTime * 7 / 8 + spent; alone = (double) single / spent; single = spent = 0; stale = false; pace(alone);
  }
  /**
   * What the measurements before the last one say together, the older ones less; 0 if there was none. The last one can have been a single state that took a hundred times as long as the others, for example because an array had to grow. Then all together look fast beside it, and in one model eight workers went on for five
   * seconds although one alone was four times as fast. So if they are slower than what was usual before, they stop, and it is measured once more. That doesn't say yet who is faster: in other models the states take very different times, and most of them long, so what counts is still the last measurement.
   */
  private double usual, usualStates, usualTime;
  /** Whether they are slower than the store usually was alone. */
  private boolean doubt(long n, long t) { return FAST && usual > 0 && nanos + t > WHILE && together + n < (nanos + t) * usual * GAIN; }
  /** `-Dstla.compile.crew.check=N`, for tests: each phase ends like that after so many nanoseconds. */ private static final long CHECK = Long.getLong("stla.compile.crew.check", 0);
  /** Whether they would have to be faster, if they have done so many states in so many nanoseconds more than those that are written down. */
  private boolean slow(long n, long t) { return FAST && alone > 0 && nanos + t > WHILE && together + n < (nanos + t) * alone * GAIN; }
  /**
   * How many phases in a row a state that only TLC can do has ended before the store alone would have needed as long for the states in it. Where one such state comes after the other, a phase costs as much as waking the others, and does nearly nothing. So after each of these the store works alone for twice as many states. In `delta_lake`, TLC does five of
   * six states: with 32 workers there were 381 phases for 257 states. Most other phases that end early have a question: after that the store goes on with code, and so do all others. In `StopWhen` there are more than a hundred of these at the beginning, and TLC never does a state. So it only counts if TLC has done one since the phase before (`tlc1`: how many it had done by then).
   */
  private int brief; private long tlc1;
  private void judge(long t) {
    final boolean soon = FAST && why == TLC && alone > 0 && done - before < t * alone && Run.byTlc > tlc1; tlc1 = Run.byTlc; if (!soon && done > before) brief = 0;
    if (why == AGAIN) { together = nanos = 0; usualStates = usualTime = 0; stale = FAST; return; } // the next measurement counts, whatever it says
    if (slow(done - before, t)) { pause = penalty; penalty = Math.min(penalty * 2, 1 << 24); together = nanos = 0; } else if (nanos + t > WHILE) { penalty = 1 << 12; together = nanos = 0; } else { together += done - before; nanos += t; }
    stale = FAST && why == GROW; if (soon) { pause = Math.max(pause, 64L << brief); if (brief < 16) brief++; }
  }

  // ---------------------------------------------------------------- in the order of one worker

  /** The lists of some states, one behind the other in the queue: for the first `n` of them they are there, and whoever takes them makes those of the others. */
  private static final class Lists { long number; long[] out; final long[] at = new long[Loop.MANY + 1]; int from, to, n, level; /** Its number and one more as soon as it is there. Whoever sees that also sees the rest. */ volatile long there; /** How many next states of the first k states are not in the lists any more, because they were known. */ final int[] gone = new int[Loop.MANY + 1]; /** What stands in {@link Loop#OWN}. */ final long[] own = new long[Loop.MANY]; }
  /** The lists that somebody makes or that wait: number k stands at the place k % length. So many were begun, and so many were taken. */
  private final Lists[] ring; private long begun1, taken;
  /**
   * What only the thread that takes the lists knows: how many it has taken, where the states end, and how many lists were begun when it was here the last time. It tells the others now and then ({@link #tell}), not after each list, because each of these is a visit to this monitor, and all others need it, too.
   */
  private long taken1, seen1; private int top1;
  /** The others get to know what this thread has done since the last time. */
  private void tell() { int had = ready1; taken = taken1; done = first1; states = top = top1; ready1 = Math.min(top1, until1); seen1 = begun1; if (idle > 0 && (ready1 > had || next1 < ready1) && begun1 - taken <= ring.length / 2) wakes(); }
  /** Whether it is time for that: after some lists, or if somebody waits who is needed. */
  private boolean tells() { long n = taken1 - taken; return n >= Math.min(8, ring.length / 4) || idle > 0 && seen1 - taken1 <= ring.length / 2; }
  /** The next state that nobody makes a list for, and the end of those that are there; the level of the state that is taken now, and where the next level begins. */
  private int next1, ready1, level1, turn1; /** The first state that this phase must not do; and for the report: how many phases ended there, and how many states were done in phases with such an end. */ private int until1, ends1, paged;
  /**
   * So many states get their lists together: as many as take about 50 microseconds, with many workers more. Each list means a visit to this monitor. When all lists were short, 32 workers waited for it or for work for 78 to 104 seconds in `VSR`, all together, in runs of 9 to 10 seconds. How long a list takes is measured all the time: at the beginning everything is slower.
   */
  private int share1 = 1; private long cost1, did1; private long time1() { return Math.max(50000, 12000L * joined); }
  /** Whether the thread that takes the lists waits for the next one, at a place of its own, so that nobody else is woken for it. */
  private boolean waits1, came; private final Object gate = new Object();
  /** The next list is there, or the phase is over. */
  private void comes() { if (waits1) { waits1 = false; synchronized (gate) { came = true; gate.notify(); } } }
  /** Wakes as many of those that wait for work as there are lists to make. */
  private void wakes() { for (int i = Math.min(idle, (ready1 - next1 + share1 - 1) / share1); i > 0; i--) notify(); }
  /** One phase. The states from `head` to `end` wait; the first of them has the level `level`, and those from `turn` on the next one. Nobody goes further than `until`. Afterwards {@link #first} is the first state that is not done, and {@link #top} the end of all. */
  void line(int head, int end, int level, int turn, int until) {
    until1 = until; next1 = first1 = head; top = end; ready1 = Math.min(end, until); level1 = level; turn1 = turn; begun1 = taken = taken1 = seen1 = 0; top1 = end; waits1 = false; for (Lists l : ring) l.there = 0; states = end; done = before = head; tested = 0; s.engine.terms.again();
    phases++; busy = true; begin = System.nanoTime(); synchronized (this) { moving = false; ending = false; idle = 0; joined = active = 1; }
    try { hands[0].takes(); } catch (Throwable e) { failed(e); } synchronized (this) { tell(); if (!ending) finish(STOP); active--; while (active > 0) try { wait(); } catch (InterruptedException e) { } }
    if (until1 < Integer.MAX_VALUE) { paged += first1 - head; if (first1 == until1) ends1++; }
    if (bad != null) throw new IllegalStateException("a worker has failed: " + bad, bad); ends[why]++; judge(System.nanoTime() - begin); if (FAST && done >= asks1) { asks1 = (long) done * 4; pause = 0; stale = true; } vain = why == GROW && done == before ? vain + 1 : 0;
    if (Terms.TWICE) s.engine.terms.sound(); for (int i = 0; i < joined; i++) hands[i].through();
  }
  private int first1; int first() { return first1; }
  /** After so many states the store does some alone again: at the beginning most of the time goes into what comes up for the first time, and what one worker does in a second is many times as much later. */ private long asks1 = 256;
  /** The next states to make lists for; null if there are none now, or too many lists wait. */
  private Lists claim() {
    // From this level on fewer states may wait than TLC's queue has on a page, see `Store.cap`. The store does these alone.
    if (ending || next1 == ready1 || begun1 - taken == ring.length || (next1 < turn1 ? level1 : level1 + 1) >= Store.DEEP) return null; Lists l = ring[(int) (begun1 % ring.length)]; l.number = begun1++; int z = next1 < turn1 ? Math.min(ready1, turn1) : ready1; if (s.live != null) z = Math.min(z, s.live.upto(next1));
    // Where few wait, all of them should get some.
    l.from = next1; l.level = next1 < turn1 ? level1 : level1 + 1; l.to = next1 = Math.min(z, next1 + Math.max(1, Math.min(share1, (ready1 - next1) / (2 * joined)))); l.n = 0; pieces++; return l;
  }

  // ---------------------------------------------------------------- what the workers share during a phase

  /**
   * What the workers share, and why each of them sees what the others have written, also on ARM, where another processor can see two writes in another order: the table of states and the rows, see {@link Loop}; the values and the answers, see `Mach.look`, `Terms.enter` and `Terms.write`. The list of pieces, blocks of rows, the numbers of
   * states, and all that is made before a phase begins, code included, go through the monitor of this object. While they fill a larger table (`move`), each one writes only its own slice, and the old one doesn't change; they meet at the monitor when they are done.
   */

  /** The next pieces for a worker whose last ones are done. False if the phase is over. */
  private boolean take(Hand h) { int from, to; boolean r; synchronized (this) { from = joined; r = next(h); to = joined; } if (to > from) call(from, to); return r; }
  private boolean next(Hand h) {
    pace(h); h.tally(); h.part = part(); if (h.me == 0) look(); if (END > 0 && ++tested > END) finish(TESTED);
    if (idle > 0) h.close(); publish(h);
    while (!ending && !h.rests()) {
      if (next < end && turns[next] < limit) {
        // A large share for each of them only as long as enough is left for all.
        int n = Math.max(1, Math.min(MANY, shares() / (2 * joined))); takes++; h.at = h.has = 0;
        while (n-- > 0 && next < end && turns[next] < limit) {
          long p = list[next], at = turns[next]; if (level(p) >= Store.DEEP) break; int c = count(p), k = Math.min(c, portion);
          if (k == c) next++; else { list[next] = piece(first(p) + k, c - k, level(p)); turns[next] += k; p = piece(first(p), k, level(p)); } waiting -= k; h.at(p, at);
        }
        pieces += h.has; more(shares() / each);
        if (h.has > 0) return true; finish(STOP); break;
      }
      if (limit < Long.MAX_VALUE) break;
      // Nothing waits. What this worker has found itself comes first. If all others have nothing to do either, that was all.
      if (h.open() > 0) { h.close(); publish(h); continue; }
      if (idle == active - 1) { finish(LEFT); break; }
      idle++; try { wait(); } catch (InterruptedException e) { } idle--;
    }
    h.close(); publish(h); return false;
  }
  /** The first worker comes by: somebody can want the workers to stop, TLC's reports need the numbers of now, and it can turn out that the store would be faster alone. */
  private void look() {
    if (s.queue.wanted()) { finish(STOP); return; } s.host.done(made, NONE, 0, deepest); made = 0; if (++looks % LOOKS != 0) return; long t = System.nanoTime() - begin; if (slow(done - before, t)) finish(SLOW); else if (doubt(done - before, t) || CHECK > 0 && done > before && t > CHECK) finish(AGAIN);
  }
  private int deepest; private static final int LOOKS = WHILE < 100000 ? 1 : 16;
  /** From now on, the pieces with new states of a worker wait for somebody. */
  private void publish(Hand h) { if (h.news == 0) return; for (int i = 0; i < h.news; i++) { long p = h.fresh[i]; if (end == list.length) room(); turns[end] = last; last += count(p); list[end++] = p; waiting += count(p); } for (int i = Math.min(idle, h.news); i > 0; i--) notify(); h.news = 0; }
  private synchronized void full(Hand h) { publish(h); }
  /** Others have nothing to do, so a worker gives away what it has not begun yet. */
  private synchronized void share(Hand h) { if (idle == 0 || ending || limit < Long.MAX_VALUE) return; h.close(); publish(h); int n = h.has - h.at; while (h.has > h.at) h.gives(); for (int i = Math.min(idle, n); i > 0; i--) notify(); }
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
    /** Their places; and the place of the rows of the present one, without their number. */
    private final long[] from0 = new long[MANY]; private long where;
    void at(long p, long place) { from0[has] = place; mine[has++] = p; }
    /** The last one goes back. */
    void gives() { long p = mine[--has]; front(first(p), Crew.count(p), Crew.level(p), from0[has]); }
    /** Cuts whole pieces off its new states; `close` also takes what is left of them. */
    private void cut() { while (open() >= part) cut(part); }
    void close() { cut(); if (open() > 0) cut(open()); }
    private void cut(int n) { if (news == fresh.length) full(this); fresh[news++] = Crew.piece(from, n, level); from += n; deepest = Math.max(deepest, level); }
    /** New states in blocks that are full, where counting began in the present one, and states that it has done, since the last time that somebody counted; and the highest level of a new state. */
    private int filled, base, did, deepest; /** How long it took for these. */ private long spent2;
    /** What it could not do at the end: rows, their level, and the one that somebody else has to look at, or -1. */
    private int left, stop, deep, stuck = -1, found;
    int open() { return (int) w[Loop.SIZE] - from; }
    private int used() { return filled + (int) w[Loop.SIZE] - base; }

    void begin() {
      Store t = s; graph = order && me == 0 && t.graph != null; if (w == null) { w = new long[Loop.LENGTH + 32]; out = new long[4096]; } if (regs == null || regs.length != t.regs.length + 32) regs = new long[t.regs.length + 32]; if (tregs == null || tregs.length != t.tregs.length + 32) tregs = new long[t.tregs.length + 32];
      // Behind the words of the loop stands which conditions of the invariants have to be looked at. Who writes the behavior graph needs all that comes behind that, too, so these are the words of the store itself.
      // Whoever makes lists has registers of its own there for the tests of steps.
      int m = t.graph == null ? t.masks.length : t.graph.two - Loop.LENGTH, all = 32 + (t.graph == null ? Loop.LENGTH + m : t.graph.from); if (graph) w = t.words; else { if (w == t.words || w.length != all) w = new long[all]; System.arraycopy(t.words, Loop.LENGTH, w, Loop.LENGTH, m); }
      t.rows.tell(w); w[Loop.CODE] = t.code; System.arraycopy(t.testAt, 0, w, Loop.TEST, 4); if (out == null || out.length < 2 + 2 * t.mach.most) out = new long[Math.max(4096, 2 + 2 * t.mach.most)]; out[1] = out.length - t.mach.most;
      credit = 0; if (view == null) view = new Terms(t.engine.terms); view.look(); answers = view.table; stuck = -1; left = stop = has = at = news = 0;
      Images.Rows r = t.images(); fills = r != null; if (fills) { if (keys == null || !keys.of(r)) keys = r.view(view, hands.length); keys.look(); }
    }
    /** Whether it writes the behavior graph while it takes the lists. */ private boolean graph; /** Whether somebody has looked at the lists that it takes now, see {@link Sift}. With a graph another search has to take the others: their hashes are whole. */ private boolean sifted;
    /** With a symmetry, what makes the words that are compared: its own tables of what it has found out. */ private Images.Rows keys; private boolean fills;
    /** What it has done since the last time. */
    void tally() {
      made += w[Loop.WORDS] / (s.width + 2); w[Loop.WORDS] = 0; done += did; did = 0;
      int n = used(); if (n > 0) { states += n; credit -= n; } Crew.this.deepest = Math.max(Crew.this.deepest, deepest); filled = 0; base = (int) w[Loop.SIZE];
    }
    void block(int k, int n) { long[] w = this.w; close(); filled += (int) w[Loop.ROOM] - base; w[Loop.START] += k - w[Loop.ROOM]; from = base = k; w[Loop.SIZE] = k; w[Loop.ROOM] = k + n; }
    /** After a phase: TLC gets the numbers. A row that another worker was faster with has no state. */
    void end() { if (view != null) view.gives(); answers = null; if (w == null) return; s.host.done(0, w, Loop.DEGREE, deepest); deepest = 0; int k = (int) w[Loop.SIZE]; if (k < w[Loop.ROOM]) s.rows.from(k, HOLE); }
    /** All that it has taken and not done goes back. A state that somebody else has to look at is a piece of its own. */
    void rest() {
      while (has > at) gives(); if (stuck < 0) { front(left, stop - left, deep, where + left); return; }
      front(stuck + 1, stop - stuck - 1, deep, where + stuck + 1); front(stuck, 1, deep, where + stuck); front(left, stuck - left, deep, where + left); begun.put(stuck, found);
    }
    /** Whether there is something that it has to give back; and the last place of that. */
    boolean rests() { return has > at || stop > left; }
    long last() { return has > at ? from0[has - 1] : stop > left ? where + left : -1; }

    void go() { if (moving) move(); else if (order) help1(); else work(); }

    /** In the order of one worker: this one makes lists until the phase is over. */
    private void help1() {
      try { begin(); } catch (OutOfMemoryError e) { return; }
      for (Lists l = null; ; work(l)) synchronized (Crew.this) { if (l != null) there(l); while ((l = claim()) == null) { if (ending) return; idle++; try { Crew.this.wait(); } catch (InterruptedException e) { } idle--; } }
    }
    /** Makes these lists, as far as that is possible while the others go on. What is not possible is for whoever takes them. */
    private void work(Lists l) {
      int n = 0; long t = System.nanoTime(); try { n = make(l.from, l.to, l.level); if (n > 0) { sift(l, n); long[] o = l.out; System.arraycopy(w, Loop.AT, l.at, 0, n + 1); l.out = out; out = o; } } catch (OutOfMemoryError e) { n = 0; }
      l.n = n; took1 = System.nanoTime() - t;
    }
    /** How long that took. */ private long took1;
    /** The lists are there. This has the monitor. */
    private void there(Lists l) {
      cost1 += took1; did1 += l.n; if (cost1 > 1000000) { share1 = (int) Math.max(1, Math.min(MOST, did1 * time1() / cost1)); cost1 /= 2; did1 /= 2; }
      l.there = l.number + 1; if (l.number == taken) comes();
    }
    /** Looks at the next states in these lists as far as possible, see {@link Sift}. */
    private void sift(Lists l, int n) {
      if (s.sift == 0) { Arrays.fill(l.gone, 0, n + 1, 0); return; } long[] w = this.w, had = l.at; System.arraycopy(w, Loop.AT, had, 0, n + 1); w[Loop.PHASE] = 0; asked = -1;
      open1 = -1; for (int k; (k = Machine.search(s.sift, w, out, regs, tregs, answers, s.engine.terms.cells)) != Loop.DONE; ) w[Loop.PHASE] = k == Loop.HERE ? asks(Loop.HERE) ? 1 : 2 : !says() ? 5 : w[Loop.NUMBER] < s.graph.asks + s.graph.enabled ? 3 : 4;
      if (s.graph != null) System.arraycopy(w, Loop.OWN, l.own, 0, n);
      int k = 0; for (int i = 0; i < n; i++) l.gone[i + 1] = k += (int) (had[i + 1] - had[i] - w[Loop.AT + i + 1] + w[Loop.AT + i]) / (s.width + 2);
    }
    /** The place where a piece of code asked last. */ private long open1; private long[] sregs = new long[0];
    /** A test of steps has stopped, see {@link Sift}. This gets it all answers, and says whether it gets through now. */
    private boolean says() {
      int i = (int) w[Loop.NUMBER], from = i < s.graph.asks + s.graph.enabled ? s.graph.one : s.graph.two; long at = w[Loop.HEAD] << 32 | w[Loop.PLACE] << 6 | i; if (w[Loop.ASKED] != 3 || at == open1) return false; open1 = at; Code c = s.graph.pieces[i]; long[] r = sregs.length < c.slots ? sregs = new long[c.slots] : sregs;
      System.arraycopy(w, from, r, 0, Math.min(c.slots, w.length - from)); if (c.hold > 0) r[c.hold] = 0; int k; while ((k = Machine.exec(w[s.graph.code + i], r, none, answers, s.engine.terms.cells)) == 3) if (!answer(r, c.ask)) return false; return k == 1;
    }
    /** How many of these states have their lists now, from the first one on. */
    private int make(int from, int to, int level) {
      Run.fails(); long[] w = this.w; if (out == null || out.length < 2 + 2 * s.mach.most) out = new long[Math.max(4096, 2 + 2 * s.mach.most)]; out[1] = out.length - s.mach.most;
      w[Loop.HEAD] = w[Loop.AHEAD] = from; w[Loop.LEVEL] = level; w[Loop.LISTS] = 0; w[Loop.LIMIT] = to; w[Loop.PHASE] = 0; w[Loop.STOP] = 1; mild = true; try { return lists(from) && fill(from) ? (int) w[Loop.LISTS] : 0; } finally { mild = false; stuck = -1; }
    }
    /** Whether nothing ends if it can't do something: it only makes lists. */ private boolean mild;

    /** The thread that has the store takes all lists, one after the other. */
    private void takes() {
      try { begin(); } catch (OutOfMemoryError e) { give(GROW); return; }
      long[] w = this.w; int n = s.width + 2; w[Loop.SIZE] = w[Loop.START] = top; w[Loop.ROOM] = room1(); from = base = top; deepest = 0; did = 0;
      while (!ending) {
        w = this.w; if ((taken1 & 7) == 0) { made += w[Loop.WORDS] / n; w[Loop.WORDS] = 0; synchronized (Crew.this) { tell(); Crew.this.look(); } if (ending) break; if (!s.first()) { give(STOP); break; } } else if (tells()) synchronized (Crew.this) { tell(); }
        if (END > 0 && ++tested > END) { give(TESTED); break; }
        // The store looks for an early counterexample at the same places as with one worker, see `Live.early`.
        if (graph && s.live.soon() && s.live.whole(first1) && s.live.due(s.host.generated() + made + w[Loop.WORDS] / n)) { give(STOP); break; }
        if (until1 == Integer.MAX_VALUE && s.engine.terms.written) { give(STOP); break; } // from now on the store has to look at each page of TLC's queue, and a phase ends where one ends, see `Store.turn`
        Lists l = ring[(int) (taken1 % ring.length)], mine = null; int more = 0;
        if (l.there != taken1 + 1) synchronized (Crew.this) {
          l = null; tell(); if (first1 == ready1) { finish(LEFT); break; } if (taken == begun1 && (first1 < turn1 ? level1 : level1 + 1) >= Store.DEEP) { finish(STOP); break; }
          Lists o = ring[(int) (taken % ring.length)]; if (o.there == taken + 1) l = o; else {
            // The next one is not there yet. So this one makes lists, too, and somebody else comes if there is enough for all.
            if (joined < size && idle == 0 && (ready1 - next1) / share1 > 2 * joined) { more = joined++; active++; highest = Math.max(highest, joined); }
            if ((mine = claim()) == null && !ending) { waits1 = true; came = false; }
          }
        }
        if (more > 0) Crew.this.call(more, more + 1); if (mine != null) { work(mine); synchronized (Crew.this) { there(mine); } continue; } if (ending) break;
        if (l == null) { synchronized (gate) { while (!came) try { gate.wait(); } catch (InterruptedException e) { } } continue; }
        int me = l.from, level = l.level; if (l.n > 0) { long[] o = out; out = l.out; l.out = o; System.arraycopy(l.at, 0, w, Loop.AT, l.n + 1); if (graph) { if (!s.records(out.length)) { give(GROW); break; } w = this.w = s.words; System.arraycopy(l.at, 0, w, Loop.AT, l.n + 1); System.arraycopy(l.own, 0, w, Loop.OWN, l.n); } sifted = s.taker != 0; boolean ok; try { ok = in(me, l.n, level); } finally { sifted = false; } made += l.gone[first1 - me]; if (!ok) break; me += l.n; }
        while (me < l.to && (l.n = make(me, l.to, level)) > 0) { if (!in(me, l.n, level)) break; me += l.n; } if (ending) break;
        if (me < l.to) { w[Loop.HEAD] = w[Loop.AHEAD] = me; w[Loop.LISTS] = 0; w[Loop.LIMIT] = me + 1; w[Loop.PHASE] = 0; w[Loop.STOP] = 1; w[Loop.LEVEL] = level; if (!lists(me) || !fill(me)) break; if (!in(me, 1, level)) break; if (me + 1 < l.to) { synchronized (Crew.this) { l.from = me + 1; l.n = 0; } continue; } }
        taken1++;
      }
      w = this.w; made += w[Loop.WORDS] / n; w[Loop.WORDS] = 0; if (stuck >= 0) Crew.this.begun.put(stuck, found);
    }
    private long room1() { return Math.min(Math.min(s.rows.rooms(), s.most), s.last()); }
    /** Looks for the next states of `n` states from `me` on, whose lists are there. False if the phase is over. */
    private boolean in(int me, int n, int level) {
      if (graph) { if (!s.records(out.length)) return give(GROW); this.w = s.words; } // the longer the lists, the more room there has to be for the records
      long[] w = this.w; int had = (int) w[Loop.SIZE]; long k = had + (out[0] - 2) / (s.width + 2);
      if (k > w[Loop.ROOM]) { if (k > Math.min(s.most, s.last()) || !rows(k)) { asked1(k - had); return give(GROW); } w[Loop.ROOM] = room1(); }
      if (me == turn1) { synchronized (Crew.this) { turn1 = had; level1++; } }
      w[Loop.HEAD] = w[Loop.AHEAD] = me; w[Loop.COUNT] = w[Loop.NEXT] = w[Loop.LISTS] = n; w[Loop.LIMIT] = me + n; w[Loop.LEVEL] = level; w[Loop.STOP] = 0; w[Loop.PHASE] = fills ? 3 : 2; asked = -1;
      boolean ok; try { ok = states(); } finally {
        int z = (int) w[Loop.SIZE]; if (graph) s.lived((int) w[Loop.HEAD]); if (z > had) { s.rise(had, level + 1); deepest = Math.max(deepest, level + 1); Crew.this.deepest = Math.max(Crew.this.deepest, level + 1); }
        first1 = (int) w[Loop.HEAD]; top1 = z;
      }
      return ok && !ending;
    }
    private void asked1(long n) { synchronized (Crew.this) { Crew.this.asked = Math.max(Crew.this.asked, n); } }
    /** After a phase. */
    void through() { if (view != null) view.gives(); answers = null; if (me == 0 && w != null) { s.host.done(made, w, Loop.DEGREE, deepest); made = 0; deepest = 0; } }
    private void work() {
      // Without memory for that, there is no such worker, and the store sees how it goes on.
      try { begin(); } catch (OutOfMemoryError e) { give(GROW); return; }
      for (long t; take(this); spent2 += System.nanoTime() - t) { t = System.nanoTime(); while (at < has && !waits(from0[at])) {
        where = from0[at]; long p = mine[at++]; where -= first(p); if (level != Crew.level(p) + 1) { close(); level = Crew.level(p) + 1; }
        piece(p); cut(); if (idle > 0) share(this);
      } }
    }
    /** Does the states of a piece, as far as the code can. */
    private void piece(long p) {
      Run.fails(); long[] w = this.w; int from = first(p), to = from + Crew.count(p), n = s.width + 2; w[Loop.HEAD] = from; w[Loop.LEVEL] = Crew.level(p);
      while (w[Loop.HEAD] < to) {
        int head = (int) w[Loop.HEAD]; w[Loop.AHEAD] = head; w[Loop.LISTS] = 0; w[Loop.LIMIT] = to; w[Loop.PHASE] = 0; w[Loop.STOP] = 1; asked = -1;
        boolean ok = lists(head) && fill(head); if (ok) { long k = used() + (out[0] - 2) / n; ok = !waits(where + head) && (k <= credit || room(this, k)); }
        if (ok) { w[Loop.STOP] = 0; w[Loop.LIMIT] = head + w[Loop.LISTS]; ok = states(); }
        if (!ok) { left = (int) w[Loop.HEAD]; stop = to; deep = Crew.level(p); did += left - from; return; }
      }
      did += to - from;
    }
    private int search() { return Machine.search(order && me == 0 && s.taker != 0 ? s.taker : s.shared, w, out, regs, tregs, answers, s.engine.terms.cells); }
    private boolean give(int why) { if (mild) return false; synchronized (Crew.this) { if (stuck < 0 || order) finish(why); else until(where + stuck, why); } return false; }
    /** Makes the next states of the states from `head` on, of all or of the first ones. Nobody can see anything of that yet. */
    private boolean lists(int head) {
      long[] w = this.w; int most = s.mach.most;
      for (; ; w[Loop.PHASE] = 1) {
        int k = search(); if (k == Loop.LISTED) return true;
        if (k == Loop.CODE_SAYS + 3) { if (!answer(regs, s.whole.ask)) { stuck = head + (int) w[Loop.NEXT]; found = 0; return give(TERMS); } }
        else if (k == Loop.CODE_SAYS + 2) {
          // As in `Store.go`: too many for the lists means fewer states ahead. If those of one state are too many, TLC does it.
          if (out.length * 2L > Math.max(1 << 14, Engine.WORDS / (order ? 5 * size : size))) { int i = (int) w[Loop.NEXT]; if (i == 0) { stuck = head; found = 0; return give(TLC); } out[0] = w[Loop.AT + i]; w[Loop.COUNT] = i; k = search2(); if (k == Loop.LISTED) return true; throw new IllegalStateException("lists that do not end"); }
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
        int k = graph ? Machine.search(sifted ? s.taker : s.loopAt, w, out, regs, tregs, answers, s.engine.terms.cells) : search(); if (k == Loop.DONE) return true;
        // A predicate of a temporal property asks. The next states of this state are all there, and the store does the rest of it.
        if (k == Loop.TESTS) { stuck = (int) w[Loop.HEAD]; found = (int) (w[Loop.SIZE] - w[Loop.START]); return give(TLC); }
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
      do { if (out[p] >>> Loop.SURE == 0) for (int i = 0; i < 4; i++) if (s.test[i] != null) look(i, p); p += out[p] < 0 ? 2 : s.width + 2; } while (k == Loop.BEFORE && p < end);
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
