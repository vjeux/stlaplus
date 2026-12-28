package stla.spec;

import java.io.IOException;
import java.util.*;
import tlc2.tool.*;
import tlc2.tool.fp.*;
import tlc2.tool.impl.Tool;
import tlc2.tool.queue.*;

/**
 * The search on rows of plain numbers, for one worker: first in, first out, as TLC does it. TLC's own set, queue and trace stand still
 * meanwhile. A row has all words of a state in as few bits as they need ({@link Pack}); whether a state is known is decided by its whole row.
 * TLC's fingerprints are only made when somebody asks for them.
 *
 * One piece of code makes all next states of a state ({@link Whole}), in TLC's order. Where an action or a test is not certain, TLC's `Worker`
 * goes on from there: it gets the state from the queue as always, does what is left of it, and what it finds goes to the store. The set, the
 * queue and the trace that it sees are the classes at the end of this file. Whoever needs TLC's own files, for a checkpoint or to go on after an
 * error, makes the store hand over everything first; for the trace at the end of a run the way to the error is enough, see `ends`. This can happen at any time, also in the middle of a state. Then TLC goes on alone, as if there had
 * never been a store. So errors, traces and checkpoints are always TLC's, and nothing is evaluated twice.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: next states are made for up to 64 states ahead, their places in the table are fetched together, and a state is compared as a whole; up to symmetry, `fill` works out what is compared for all of them at once, and TLC does those with values that can't be compared.
 */
final class Store implements States {
  /** The rows stand in pieces of so many. `-Dstla.compile.piece=N`, for tests: 1 << N, at least 128. */ static final int BITS = Math.max(7, Integer.getInteger("stla.compile.piece", 14)), PART = 1 << BITS;
  /** For tests: leaves the store after so many states; TLC does every n-th state; everything is handed over when TLC has found the n-th new state,
   *  before it goes on; the first layout is too narrow. */
  static final int LEAVE = Integer.getInteger("stla.compile.leave", 0);
  private static final int EVERY = Integer.getInteger("stla.compile.every", 0), HAND = Integer.getInteger("stla.compile.hand", 0), NARROW = Integer.getInteger("stla.compile.narrow", 0);
  static final boolean TEST = LEAVE > 0 || HAND > 0;
  /** `-Dstla.compile.rows=N`, for tests: there is only room for so many new states, so that another store begins soon, see `anew`. */ private static final int ROWS = Integer.getInteger("stla.compile.rows", 0);
  private int last() { return ROWS > 0 && used() ? Math.max(begun, roots) + ROWS : Integer.MAX_VALUE; }
  private int turn, hands;
  /**
   * TLC can't write states with a higher level to its queue on disk, and says so when it does. It writes a page only when one is full and another one is not empty yet. So from here on fewer states than a page has may wait: `cap` is the row that must
   * not be there any more. The state that would be one too many is TLC's, together with all others. `-Dstla.compile.deep=N`, for tests: from this level on.
   */
  static final int DEEP = Integer.getInteger("stla.compile.deep", Short.MAX_VALUE - 1); private int cap = Integer.MAX_VALUE;

  private final Run run; final Engine engine; final Worker host; private final Set set; final Queue queue; private final Trace trace;

  // ---------------------------------------------------------------- rows

  private Pack pack; /** All words of a row, and those that are compared: see {@link Pack}. */ int width; private int compared;
  long[][] rows = new long[16][]; int parts;
  /** For each row the one that it came from; -1 for those that came from TLC, -2 for a state that TLC had found before and that is done, and `Crew.HOLE` for a row without a state. */
  int[][] parents = new int[16][];
  /** For the rows from TLC, the first `roots` ones: where they stand in its files. */
  private long[] rootAt = new long[64]; private int[] rootBy = new int[64]; private int roots;
  /** So many of these are in TLC's files and in its set. The others are initial states that only the store knows. */
  private int known; /** So many rows stay as they are: those of the initial states, if code has made them. A trace begins with one of these. */ private int stays;
  /** Rows that are done or in work, all rows, and those among them that count for nothing. */
  private volatile int head, size, ghosts; private int behind;
  /** Levels as pairs: the first row, and the level of all from there on. */
  private int[] levels = new int[16]; private int steps, step;
  /** Places with 32 bits of the hash and the number of a row, from 1; 0 for an empty one. */
  long[] table = new long[1 << 13]; int shift = 64 - 13;
  /**
   * How many states it may have. Half of the places stay empty, as long as there is memory for a larger one: the fuller it is, the more places have to be looked at. If there is none, it goes on until seven eighths are taken. Then some thirty
   * places have to be looked at for a new state, one behind the other, and TLC alone would still take many times as long.
   */
  int most = table.length / 2;
  /** Whether the table has the states themselves, with the highest bit set, instead of hashes and numbers of rows: if a state is one word and nobody needs the number of a state that is known. Then a known state costs one look into memory. */
  private boolean inside;
  /** The memory for the states, and the words of it that they have. With a behavior graph they have a part of their own, else one together with the values. */
  private final Share share; private long have;
  /**
   * What so many parts need, with a table of this size. When the store hands over, each state needs a place in TLC's file, one word, and with several workers or a behavior graph also its fingerprint, before anything can be given back. The table is not
   * needed any more by then.
   */
  private long need(long parts, int width, long table) { return parts * (PART * (long) width + PART / 2) - (thin - fat) * (long) PART * (width - compared) + Math.max(table, parts * PART * (live != null || crews > 1 ? 2 : 1)); }
  /** Counts what there is now. False if it is too much; then nothing is counted. */
  private boolean count(long parts, int width, long table) { long n = need(parts, width, table) - have; if (n > 0) { if (!share.lend(n * 8)) return false; } else share.returned(-n * 8); have += n; return true; } // `lend` can make rows thin, and then `have` is less than before
  /**
   * Nobody goes on from a state that is done: of its row only the words are needed that are compared. With a view or symmetry the others are often more than half of it. So when there is no more room, the pieces of these rows are written again without them. From then on the code looks into these at another
   * distance (`Loop.known`), and two states are still only the same if all these words are. What TLC needs of such a state is its fingerprint, and that follows from them, see `unpack`. The pieces up to `fat` have the initial states that the code has made, with which a trace begins, and stay; those from there up to `thin` have such rows.
   * After that, the rows can't get another layout.
   */
  private void slim() {
    int from = Math.max(thin, stays + PART - 1 >> BITS), to = head - 1 >> BITS; if (moving || live != null || crew != null || crews > 1 && !pack.keyed && !pack.fills() || PROOF || over || compared == width || size == 0 || from >= to) return;
    if (!bare) {
      some = new long[engine.words + 2]; pack.unpack(rows[0], 0, some, 1); fat = thin = from; bare = true;
      if (made == pack && loopAt != 0) { Loop l = null; long a = 0; int n = 0; try { l = loop(false); byte[] b = l.code(); n = b.length; a = Machine.code(b); } catch (OutOfMemoryError e) { } catch (IllegalStateException e) { Run.slip(e, "while code was made"); } if (a == 0) { fat = thin = 0; bare = false; return; } Machine.free(loopAt, loopSize); loop = l; loopAt = a; loopSize = n; } if (Run.COUNTS) Run.count("thin rows from " + size + " states on: " + compared + " words of " + width);
    }
    for (int p = from, n = width, m = compared; p < to; p++) {
      long[] a = rows[p], b; try { b = new long[PART * m]; } catch (OutOfMemoryError e) { break; }
      for (int x = 0, y = 0; y < b.length; x += n, y += m) for (int j = 0; j < m; j++) b[y + j] = a[x + j]; rows[p] = b; thin = p + 1; if (FULL) { if (p >= beside.length) beside = Arrays.copyOf(beside, 2 * p + 2); beside[p] = a; }
    }
    placed = Math.min(placed, from); places(); count(parts, width, table.length);
  }
  private int fat, thin; /** Whether there are such pieces, or will be in a moment. */ private boolean bare; /** While all rows are written again, for another layout or other forms: a value can come up there that needs more room. */ private boolean moving; /** The words of the first state: what stands for the variables that a thin row says nothing about. */ private long[] some;
  /** `-Dstla.compile.thin=true`, for tests: as soon as a piece is done. */ private static final boolean THIN = Boolean.getBoolean("stla.compile.thin");
  /**
   * `-Dstla.compile.full=true`, for tests: the whole rows stay beside the thin ones, with a table of their own. After each search, every state that was taken for a new one is looked for among them, and so is every next state that was taken for a known one. With several workers there are no thin rows.
   */
  private static final boolean FULL = Boolean.getBoolean("stla.compile.full");
  private long[][] beside = new long[0][]; private int[] twins = new int[1 << 10]; private int compares; private Pack twinned; private long looks; private long[] full(int p) { return p >= fat && p < thin ? beside[p] : rows[p]; }
  private String shown(int k) { long[] u = new long[engine.words + 2]; pack.unpack(full(k >> BITS), (k & PART - 1) * width, u, 1); return String.valueOf(engine.state(u, 0)); }
  /** The row that has the same words to compare as the one in `w` at `p`, by the whole rows; or -1. `add`: it gets this number. */
  private int twin(long[] w, int p, int add) {
    int m = twins.length - 1; for (int q = (int) (pack.hash(w, p) >>> 40) & m, k; ; q = q + 1 & m) {
      if ((k = twins[q] - 1) < 0) { if (add >= 0) twins[q] = add + 1; return -1; } int i = 0, o = (k & PART - 1) * width; long[] r = full(k >> BITS); while (i < compared && r[o + i] == w[p + i]) i++; if (i == compared) return k;
    }
  }
  private void compare() {
    if (size * 2 > twins.length || twinned != pack) { twins = new int[Math.max(twins.length, Integer.highestOneBit(size) * 4)]; compares = 0; twinned = pack; }
    for (; compares < size; compares++) { int k = compares, j = twin(full(k >> BITS), (k & PART - 1) * width, k); if (j >= 0) throw wrong("state " + k + " was taken for a new one, but it is state " + j + ":\n" + shown(j)); }
  }
  /** The next states in the lists that the code has just made and looked for. */
  private void compare(long[] w) {
    if (made != pack || made == null) return; compare(); long[] l = out; for (int s = 0, n = (int) Math.min(w[Loop.LISTS], w[Loop.HEAD] - w[Loop.AHEAD]); s < n; s++) for (int q = (int) w[Loop.AT + s], z = (int) w[Loop.AT + s + 1]; q < z; q += l[q] < 0 ? 2 : width + 2)
      if (l[q] >= 0 && l[q] >>> Loop.OUTSIDE == 0) { looks++; if (twin(l, q + 1, -1) < 0 && test[STATE] == null && test[STEP] == null) { long[] u = new long[engine.words + 2]; pack.unpack(l, q + 1, u, 1); throw wrong("a next state was taken for a known one, but it is a new one, by action " + action(l[q]) + " of state " + (w[Loop.AHEAD] + s) + " of " + size + (old != null ? ", with old fingerprints" : "") + ":\n" + shown((int) w[Loop.AHEAD] + s) + "\nthe next state:\n" + engine.state(u, 0)); } }
  }
  /** The words of a row, from 1 on. For a thin one those of a state that counts as the same one. */
  private void unpack(int k, long[] w) { int p = k >> BITS; if (p < fat || p >= thin) { pack.unpack(rows[p], (k & PART - 1) * width, w, 1); return; } System.arraycopy(some, 1, w, 1, engine.words); pack.known(rows[p], (k & PART - 1) * compared, w, 1); }
  /** For tests: the fingerprints of the states that will be thin soon, before and after that. */
  private void slims() { int from = Math.max(thin, stays + PART - 1 >> BITS), to = head - 1 >> BITS; if (from >= to) return; boolean two = Run.MACHINE == 2; long[] a = two ? prints(from << BITS, to << BITS) : null; slim(); if (two && !Arrays.equals(a, prints(from << BITS, to << BITS))) throw wrong("other fingerprints from thin rows"); }
  /** One more part of the rows. False if there is no memory for it. */
  boolean part() {
    if (!count(parts + 1, width, table.length)) return false;
    try {
      if (parts == rows.length) { long[][] a = Arrays.copyOf(rows, parts * 2); int[][] b = Arrays.copyOf(parents, parts * 2); rows = a; parents = b; }
      long[] a = new long[PART * width]; int[] b = new int[PART]; rows[parts] = a; parents[parts++] = b; return true;
    } catch (OutOfMemoryError e) { count(parts, width, table.length); return false; }
  }
  /** Fingerprints of all states that TLC had found, if not all of them have a row. */
  private Table old;

  /** Several workers that search on these rows together; null as long as there are none. So many there can be. */
  private volatile Crew crew; private int crews = Crew.workers(); /** States that the store has done before there were any, and how long it took for them. */ private long single, spent;
  /**
   * With them, the states that wait are pieces of rows in `crew`. The one that the store has at the moment goes from `head` to `stop`, and `deep` is its level, or 0 if `levels` says that. After all of these come the rows from `tail` on: new states that the
   * store has found itself. So many rows have no state. Then a row can also come from one behind it, and `levels` knows nothing about the rows of the others.
   */
  private int stop, deep, tail, holes;
  /** Whether there is another state to do, at `head`. */
  private boolean more() {
    if (crew == null) return head < size; if (head < stop) return true;
    long p = crew.next(); if (p != 0) { head = Crew.first(p); stop = head + Crew.count(p); deep = Crew.level(p); } else if (tail < size) { head = tail; stop = tail = size; deep = 0; } else return false;
    words[Loop.AHEAD] = head; words[Loop.LISTS] = 0; return true;
  }
  /** Puts rows of the store into the list of the others, in pieces with one level each. */
  private void hand(int from, int to) { while (from < to) { int l = level(from), z = step + 2 < steps ? Math.min(to, levels[step + 2]) : to; crew.add(from, z - from, l); from = z; } }
  /** Several workers search together, if that is possible and worth it. True if they did. */
  private boolean together() {
    if (crews < 2 || pack.keyed || pack.fills() || bare) return false; long open = open(); Crew c = crew;
    if (c != null ? !c.ready(open) : open < Crew.least(single, spent)) return false; if (c == null) { if (old != null || live != null) { crews = 0; return false; } c = new Crew(this, crews); c.alone(single, spent); stop = tail = size; deep = 0; crew = c; }
    if (!share()) { crews = 0; return false; } if (!c.ready(open)) return false; long n = distinct(); if (!table(n + c.wants(n)) && !table(n + n / 8)) { crews = 0; return false; }
    if (deep > 0) c.front(head, stop - head, deep); else hand(head, stop); hand(tail, size); stop = head;
    int o = Run.doing(Run.CODE); try { c.search(size, n); } finally { Run.doing(o); } size = c.top(); holes = (int) (size - c.states()); Run.byCode += c.finished(); if (c.stands()) crews = 0; head = stop = tail = size; deep = 0; c.rests(); return true;
  }

  /** Temporal properties, and what their predicates say; null if there are none. */
  private final Live live; private final Tests said;
  /** With a view or symmetry, the next states of the present state as TLC has them at hand; else null. */
  private final Kin kin;

  private Store(Run r, Engine e, Worker h, Set s, Queue q, Trace t) { live = r.live; said = live == null ? null : new Tests(live, e); if (live != null) live.late((l, n) -> said.late(this, l, n)); kin = live != null && live.keyed ? new Kin(this) : null; hand = live != null && live.loud && kin == null ? new Hand(this) : null; run = r; engine = e; host = h; set = s; queue = q; trace = t; if (live != null) share = new Share(Share.quarter(Runtime.getRuntime().maxMemory())); else { share = e.terms.share; share.later(s.later()); share.most(Share.all()); share.last(this::slim); } }
  /** Whether there can be a second copy of the rows with another layout, and a table beside the one of now. */
  private boolean twice(Pack p) { return !bare && share.has((parts * (PART * (long) p.total) + table.length) * 8); }

  long distinct() { Crew c = crew; if (c != null) return c.busy() ? c.states() : size - holes + (fresh != null ? 1 : 0); return (old != null ? old.size() + size - roots : size) - ghosts + (fresh != null ? 1 : 0); }
  long open() { Crew c = crew; if (c != null) return c.busy() ? c.open() : Math.max(0, stop - head + c.waiting() + size - tail); return Math.max(0, size - head - (ghosts - behind)); }
  /** Whether it had to end for want of memory. */
  boolean full;
  /** False as soon as everything was handed over. */
  boolean used() { return trace.store == this; }

  /** The number of a row that is there, or -1. */
  private int find(long[] w, int at, long h) {
    long[] t = table; int m = t.length - 1, n = width, c = compared; long x;
    if (inside) { long y = w[at] | Long.MIN_VALUE; for (int q = (int) (h >>> shift); (x = t[q]) != 0; q = q + 1 & m) if (x == y) return 0; return -1; }
    for (int q = (int) (h >>> shift); (x = t[q]) != 0; q = q + 1 & m) if ((x ^ h) >>> 32 == 0) {
      int k = (int) x - 1, p = k >> BITS; long[] r = rows[p]; int j = (k & PART - 1) * (p >= fat && p < thin ? compared : n), i = 0;
      while (i < c && r[j + i] == w[at + i]) i++;
      if (i == c) return k;
    }
    return -1;
  }
  private static void enter(long[] t, int shift, long h, long x) { int m = t.length - 1, q = (int) (h >>> shift); while (t[q] != 0) q = q + 1 & m; t[q] = x; }
  /** What stands in the table for the row `k`, which is at `i` in `r`. */
  private static long entry(boolean inside, long[] r, int i, long h, int k) { return inside ? r[i] | Long.MIN_VALUE : h & 0xffffffff00000000L | k + 1; }
  boolean inside() { return inside; }
  private boolean inside(Pack p) { return live == null && p.small(); }
  /** Adds a row that is not there. There has to be room for it. */
  private void put(long[] w, int at, long h, int parent, int level) {
    int k = size, p = k >> BITS, i = k & PART - 1, n = width; long[] r = rows[p];
    for (int j = 0, o = i * n; j < n; j++) r[o + j] = w[at + j];
    parents[p][i] = parent; enter(table, shift, h, entry(inside, r, i * n, h, k));
    rise(k, level);
    if (parent == -2) ghosts++;
    size = k + 1;
  }
  /** From row `k` on, all have this level. */
  private void rise(int k, int level) { if (steps > 0 && levels[steps - 1] == level) return; if (steps + 2 > levels.length) levels = Arrays.copyOf(levels, steps * 2); levels[steps++] = k; levels[steps++] = level; }
  /** Makes room for `n` more rows; false if there is none. */
  private boolean room(int n) { if (space(n)) return !full; if ((long) size + n <= cap) return tight(); return !(full = true); } // beyond `cap` it is TLC's queue that ends
  /** There is no memory for more. */ private boolean tight() { full = shut = true; waits = open(); return false; }
  private boolean space(int n) {
    if ((long) size + n > cap || (long) size + n > last()) return false;
    if ((long) size + n > 1 << 30) return false; while ((long) parts << BITS < (long) size + n) if (!part()) return false; return table((long) size + n);
  }
  /** Room in the table for so many states. */
  private boolean table(long n) {
    try {
      while (n > most) {
        // Four times as large, as long as that is not much of the memory that is left: the fuller it is, the more places have to be looked at.
        int by = table.length * 4L <= 1 << 30 && share.left() / 64 >= table.length * 4L ? 2 : 1; long need = (long) table.length << by; if (need > 1 << 30 || !share.has(need * 8)) return tight(n);
        long[] t = new long[(int) need]; if (!count(parts, width, need)) return tight(n); Crew c = crew;
        if (c != null && table.length >= Crew.LARGE) { for (long x : c.move(table, t, shift - by)) enter(t, shift - by, inside ? Pack.hash(x & Long.MAX_VALUE) : x, x); } else if (table.length >= GROW && Grow.move(table, t, shift - by, inside)) { } else if (inside) { for (long x : table) if (x != 0) enter(t, shift - by, Pack.hash(x & Long.MAX_VALUE), x); } else for (long x : table) if (x != 0) enter(t, shift - by, x, x);
        table = t; shift -= by; most = t.length / 2;
      }
    } catch (OutOfMemoryError e) { return tight(n); }
    return true;
  }
  /** `-Dstla.compile.grow=N`, for tests: from so many places on, machine code moves what stands in a table into the next one, see {@link Grow}. */ private static final int GROW = Integer.getInteger("stla.compile.grow", 1 << 14);
  /** There can't be a larger table. */
  private boolean tight(long n) { most = table.length / 8 * 7; return n <= most; }
  /** The level of a row that is not in front of the last one that was asked for. */
  private int level(int k) { while (step + 2 < steps && levels[step + 2] <= k) step += 2; return levels[step + 1]; }
  /** Whether a row counts for nothing. */
  private boolean ghost(int k) { return parents[k >> BITS][k & PART - 1] < -1; }
  private boolean hole(int k) { return parents[k >> BITS][k & PART - 1] == Crew.HOLE; }

  // ---------------------------------------------------------------- code

  /** The code for the layout `made`, and the action of each of its next states. */
  private Pack made; Mach mach; Code whole; long code; /** How long `code` is: if something fails behind it, there is no `mach` any more. */ private int codeSize; private final List<Integer> actions = new ArrayList<>(), each = new ArrayList<>();
  /** The row of the state is in `regs` from 1 on. In `out` stand the next states from 2 to out[0]: a number, the row, its hash. Or a mark: -1 -
   *  the number of an action that asks, and why. */
  long[] regs; private long[] out = new long[Integer.getInteger("stla.compile.out", 4096)];
  /** The row of the state that is in work, for the code. */
  private long[] now;
  /** Tests: constraints on the next state, constraints on the step, implied actions, invariants. */
  static final int STATE = 0, STEP = 1, IMPLIED = 2, VALID = 3;
  /**
   * For each next state in the code: the conditions of the invariants that have to be looked at, one bit for each, see `Compiler.hold`. The state that it comes from has passed all of them, so those that read nothing of what is changed
   * hold. TLC and the code only go on from states in which all invariants hold: after a violation the run ends. With `-continue` it goes on, and after `-recover` nobody has looked at the states that were there. Then every condition is
   * looked at each time.
   */
  private final List<BitSet> changed = new ArrayList<>(); private BitSet[] about;
  /** One that is overlooked there would be a violated invariant that nobody reports. So `ReadsT` asks directly what each condition depends on, and `machine=2` whether any that is left out reads a word that has changed. */
  private static final boolean LESS = !"false".equals(System.getProperty("stla.compile.less"));
  private static boolean less() { return LESS && !tlc2.TLCGlobals.continuation && !(tlc2.TLCGlobals.mainChecker != null && tlc2.TLCGlobals.mainChecker.isRecovery()); }
  /** Whether every condition is looked at each time, because TLC could print a warning again there, see {@link Hush}; and the places in the invariants. */
  private boolean all; private java.util.Set<String> spots;
  private boolean spots() { if (about == null || !Hush.again()) return false; if (spots == null) { spots = new HashSet<>(); for (tlc2.tool.Action a : engine.tool.getInvariants()) { Pure p = new Pure(engine.tool); p.places = spots; if (p.of(a.pred)) p.all(a.con); } } return Hush.again(spots); }
  /** Changes that. False if there is no code for the search any more. */
  private boolean all(boolean now) { all = now; forget(); for (int k = 0; k < masks.length; k++) words[Loop.LENGTH + k] = masks[k] = mask(changed.get(k)); return again(); }
  private boolean again() { end(); try { return begin(); } catch (OutOfMemoryError e) { return false; } catch (IllegalStateException e) { Run.slip(e, "while code was made"); return false; } }
  /** Gives the search back. What is behind this can fail at any place, so nobody may find an address here that is not ours any more, and how long a piece is must be known without the object that made it. */
  private void end() { if (loopAt != 0) Machine.free(loopAt, loopSize); loopAt = 0; if (shared != 0) Machine.free(shared, sharedSize); shared = 0; }
  private boolean begin() { Loop l = loop(false); byte[] b = l.code(); loopSize = b.length; loopAt = Machine.code(b); loop = l; Run.fails(); return loopAt != 0; }
  private long mask(BitSet c) {
    if (about == null || all) return -1; long m = 0;
    for (int b = 0; b < about.length; b++) if (about[b] != null) { boolean some = about[b].get(0); for (int r = about[b].nextSetBit(1); r >= 0 && !some; r = about[b].nextSetBit(r + 1)) some = c.get(r - 1); if (some) m |= 1L << b; } return m;
  }
  private final Code[] plain = new Code[4]; final Code[] test = new Code[4]; final long[] testAt = new long[4]; private final int[] testSize = new int[4]; long[] tregs; private final long[] none = new long[2];
  /** The code of the single actions that belongs to `plain`. */
  private Code[] codes;
  /** Whether the first test never asks. Then it holds for each state that is there. */
  private boolean sure;

  /** For each next state in the code the conditions of the invariants that have to be looked at. */
  long[] masks = new long[0];
  /**
   * With `apart`, the invariants have code of their own for each of these: only the conditions that have to be looked at there, without a look at their bits. It is made when the code has done some states: code that will soon be made again is
   * not worth it. `own` has the pieces, each with its place and its length. `since`: how many states there were when the code was made.
   */
  private boolean apart, tried; private int since; private final List<long[]> own = new ArrayList<>(); static final int SPLIT = Integer.getInteger("stla.compile.split", 1 << 14), LONG = 30000;
  private void forget() { for (long[] x : own) Machine.free(x[0], x[1]); own.clear(); apart = tried = false; }
  /** Makes it. The conditions have to belong to the layout that the rows have: TLC does some states before there is new code for other forms. False if there is no code for the search any more. */
  private boolean special() {
    int o = Run.doing(Run.MAKING); try {
      tried = true; if (test[VALID] == null) return true; Map<Long, Long> at = new HashMap<>(); int all = 0, most = tregs.length;
      try {
        for (long m : masks) if (m != 0 && !at.containsKey(m)) {
          Code c = Whole.test(plain[VALID], made, 1, 1, m); if ((all += c.size) > LONG) throw new Code.TooLong(); Mach x = new Mach(c, false, false, true); long a = Machine.code(x.code()); if (a == 0) throw new Code.TooLong();
          own.add(new long[] {a, x.n}); at.put(m, a); most = Math.max(most, c.slots);
        }
        if (most > tregs.length) tregs = new long[most];
      } catch (Code.TooLong | StackOverflowError | Terms.Full | OutOfMemoryError e) { forget(); tried = true; return true; } catch (IllegalStateException e) { Run.slip(e, "while code was made"); forget(); tried = true; return true; }
      for (int k = 0; k < masks.length; k++) words[Loop.LENGTH + k] = masks[k] == 0 ? 0 : at.get(masks[k]); apart = true; return again();
    } finally { Run.doing(o); }
  }
  private void free() { forget(); if (said != null) said.free(); if (made != null) made.drop(); if (pack != null) pack.drop(); if (code != 0) Machine.free(code, codeSize); code = 0; end(); for (int i = 0; i < 4; i++) { if (testAt[i] != 0) Machine.free(testAt[i], testSize[i]); testAt[i] = 0; } }
  /** Makes the code for the present layout; false if that is not possible. */
  private boolean make() {
    // A mistake here has not changed anything yet: TLC goes on without code. For tests, it ends the run.
    int o = Run.doing(Run.MAKING); try { return make1(); } catch (IllegalStateException e) { Run.slip(e, "while code was made"); made = null; whole = null; mach = null; return false; } catch (OutOfMemoryError e) { made = null; whole = null; mach = null; engine.drop(); return false; } finally { Run.doing(o); }
  }
  /** For the report: the tests by name. */
  private static final String[] NAMES = {"constraint", "step", "implied", "invariant"};
  private boolean make1() {
    free(); if (engine.surprised()) engine.anew();
    try {
      if (engine.codes == null) { engine.compile(); if (Run.MACHINE == 2 && !engine.machine()) return false; }
      if (codes != engine.codes) { codes = engine.codes; System.arraycopy(engine.tests(), 0, plain, 0, 4); about = plain[VALID] == null || !less() ? null : engine.comp.reads(plain[VALID], engine.old); }
      actions.clear(); each.clear(); changed.clear(); whole = Whole.next(engine.codes, engine.groups, engine.shapes, pack, engine.kept, actions, each, changed); mach = new Mach(whole, false, !pack.fills(), false); code = Machine.code(mach.code()); codeSize = mach.n; if (code == 0) return false; Run.slips(); Run.fails();
      int most = 2 * width + 2;
      for (int i = 0; i < 4; i++) if (plain[i] != null) { test[i] = Whole.test(plain[i], pack, i == STEP || i == IMPLIED ? 2 : 1, i == VALID ? 1 : 0); Mach m = new Mach(test[i], false); testSize[i] = m.n; testAt[i] = Machine.code(m.code()); if (testAt[i] == 0) return false; most = Math.max(most, test[i].slots); }
      regs = new long[Math.max(mach.slots, whole.inputs)]; now = new long[width + 1]; tregs = new long[most]; sure = test[STATE] == null || !Code.asks(test[STATE].all);
      // The behavior graph has no step outside of the constraints, also if it leads to a state that is known. So there the constraints of steps come first, too.
      before = (test[STATE] != null || test[STEP] != null) && (!sure || test[STEP] != null && (live != null || Code.asks(test[STEP].all)) || test[IMPLIED] != null || test[VALID] != null);
      if (said != null && !said.make(pack)) return false; graph = said != null && GRAPH && !oneByOne && kin == null && Run.MACHINE == 1 && !live.stops() && said.known(this) ? said.graph(Loop.LENGTH + changed.size(), width) : null;
    } catch (Code.TooLong | StackOverflowError | Terms.Full e) { return false; } catch (OutOfMemoryError e) { made = null; whole = null; mach = null; engine.drop(); return false; }
    if (!begin()) return false; words[Loop.CODE] = code; System.arraycopy(testAt, 0, words, Loop.TEST, 4); words[Loop.LISTS] = 0; cant = null; out[1] = out.length - mach.most; if (pack.fills()) pack.images().make();
    words = graph != null ? graph.make(words, out.length) : Arrays.copyOf(words, Loop.LENGTH + changed.size()); if (graph != null) said.addresses(words, graph); masks = new long[changed.size()]; all = spots(); for (int k = 0; k < masks.length; k++) words[Loop.LENGTH + k] = masks[k] = mask(changed.get(k)); since = size;
    if (Run.COUNTS) { Run.count("piece loop " + Long.toHexString(loopAt) + " " + loop.n); Run.count("piece next " + Long.toHexString(code) + " " + mach.n); for (int i = 0; i < 4; i++) if (testAt[i] != 0) Run.count("piece " + NAMES[i] + " " + Long.toHexString(testAt[i]) + " " + testSize[i]); }
    made = pack; return Run.MACHINE != 2 || special();
  }
  /**
   * Next states are made for some states ahead, because most of the time goes into waiting for memory, and the processor can wait for many places at
   * once. This changes nothing: they depend on the row of their state alone, and are looked at one after the other.
   */
  private static final int AHEAD = Math.max(1, Math.min(Loop.MANY, Integer.getInteger("stla.compile.ahead", Loop.MANY)));
  /** The search as machine code, its place, and the array that it works with: see {@link Loop}. */
  private Loop loop; private long loopAt; private int loopSize; long[] words = new long[Loop.LENGTH];
  private Loop loop(boolean several) { Run.fails(); int[] holds = new int[4]; for (int i = 0; i < 4; i++) holds[i] = test[i] == null ? -1 : test[i].hold; return new Loop(width, compared, inside, AHEAD, whole.hold, holds, before, host.checksDeadlock(), pack.fills(), several, apart, several ? null : graph, bare); }
  /**
   * For temporal properties: where the search writes down the behavior graph itself, see {@link Graph}. Null if each state goes into it one by one, after the search has found its next states: with a view or symmetry, where TLC can end the search
   * in the middle, where a predicate has no code, or where there is not enough memory for many states at once. `-Dstla.compile.graph=false`, for tests: always one by one.
   */
  private Graph graph; private boolean oneByOne; private static final boolean GRAPH = !"false".equals(System.getProperty("stla.compile.graph"));
  /** There are more initial states than before. If it is not certain with which nodes they go, the code can't write the graph. */
  private void asks() { if (graph != null && !said.known(this)) { oneByOne = true; made = null; } }
  /** The same for several workers at once; 0 if nobody has needed it since the code was made. */
  long shared; private int sharedSize;
  private boolean share() { if (shared != 0) return true; try { byte[] b = loop(true).code(); sharedSize = b.length; shared = Machine.code(b); Run.fails(); return shared != 0; } catch (OutOfMemoryError e) { return false; } catch (IllegalStateException e) { Run.slip(e, "while code was made"); return false; } }
  /** Where the pieces of `rows` and `parents` stand, for the code; so many of them are written down. */
  long[] places = new long[32]; int placed;
  private void places() { if (parts * 2 > places.length) { places = Arrays.copyOf(places, parts * 4); placed = 0; } if (placed < parts) { Machine.places(rows, parents, placed, parts, places); for (int i = Math.max(placed, fat); i < thin; i++) places[2 * i] |= 1; placed = parts; } }
  /** Runs {@link Sweep} on the rows. `w` has its words, `said` gets what the pieces of code say, and `r` is an array of registers that is long enough for all of them. */
  void sweep(long at, long[] w, long[] said, long[] r) { places(); Machine.search(at, w, places, rows, parents, parts, table, said, r, r, engine.terms.table, engine.terms.cells); }
  /** The states with a list whose next states TLC might fail to compare up to symmetry; null if there are none. */
  private boolean[] cant;
  /** Writes the words that are compared into the lists that there are now, see {@link Keys#fill}. */
  private void fill(long[] w) {
    int n = (int) w[Loop.LISTS]; cant = null; int o = Run.doing(Run.KEYS);
    try { if (n > 0 && !engine.keys.fill(made, out, 2, (int) w[Loop.AT + n])) { cant = new boolean[n]; for (int i = 0; i < n; i++) cant[i] = !engine.keys.fill(made, out, (int) w[Loop.AT + i], (int) w[Loop.AT + i + 1]); } } catch (Terms.Full e) { w[Loop.LISTS] = 0; } finally { Run.doing(o); }
  }
  /** Runs the code until it has a result. `until`: the first state that it does not do; `one`: it only makes the lists. */
  private int go(int until, boolean one) {
    if (crew == null && bound > head && engine.terms.written) until = Math.min(until, bound); places(); if (graph != null) words = graph.begin(words, out.length); long[] w = words; w[Loop.HEAD] = head; w[Loop.SIZE] = w[Loop.START] = size; w[Loop.LIMIT] = until; w[Loop.SHIFT] = shift; w[Loop.MASK] = table.length - 1; w[Loop.STOP] = one ? 1 : 0; w[Loop.PHASE] = 0;
    w[Loop.ROOM] = Math.min(Math.min((long) parts << BITS, most), Math.min(cap, last()));
    Terms t = engine.terms; t.again();
    // Whatever ends this, also an error: what the code has done is done. Its new states are in the table, so they have to be in the rows, too, or nobody would ever go on from them.
    try { return go(w, t, t.dropped, 0); } finally { size = (int) words[Loop.SIZE]; head = (int) words[Loop.HEAD]; if (FULL && !one && crew == null) compare(words); }
  }
  private int go(long[] w, Terms t, int d, int n) {
    for (; ; ) {
      int k = Machine.search(loopAt, w, places, rows, parents, parts, table, out, regs, tregs, t.table, t.cells);
      // The lists are there, but not the words that are compared. If TLC has to do one of these states, all of them are done one by one.
      if (k == Loop.LISTED && made.fills()) { fill(w); if (engine.terms.full || cant != null || w[Loop.STOP] == 1) return w[Loop.STOP] == 1 ? k : Loop.DONE; w[Loop.PHASE] = 3; continue; }
      if (k < Loop.CODE_SAYS) return k;
      if (k == Loop.CODE_SAYS + 3) {
        // An answer is missing. If all answers are gone meanwhile, the code of this state begins again: see `Machine.go`.
        try { t.missed(regs, whole.ask); if (t.dropped != d) { d = t.dropped; if (++n > 2 * AHEAD) throw t.much(); if (whole.hold > 0) regs[whole.hold] = 0; } } catch (Terms.Full e) { w[Loop.LISTS] = 0; return Loop.DONE; }
      } else if (k == Loop.CODE_SAYS + 2) {
        // No room for the next states of this state. Too many for the lists: fewer states ahead. If those of one state are too many, TLC does it, one after the other.
        if (out.length * 2L > Engine.WORDS) { int i = (int) w[Loop.NEXT]; if (i == 0) { w[Loop.LISTS] = 0; return Loop.DONE; } out[0] = w[Loop.AT + i]; w[Loop.COUNT] = i; w[Loop.PHASE] = 2; continue; }
        int more = Math.max(out.length * 2, (int) out[0] + 2 * mach.most);
        // Longer lists can have more new states. If there is no memory for these in the behavior graph, the code is made once more without it. All states before the lists are done, so nothing is lost.
        if (graph != null && !live.fits(graph.more(w, more), graph.more(w, more) / graph.each)) { w[Loop.LISTS] = 0; oneByOne = true; made = null; return Loop.DONE; }
        out = Arrays.copyOf(out, more); out[1] = out.length - mach.most; if (graph != null) words = w = graph.grow(w, out.length);
      } else throw new IllegalStateException("the code for a whole state asks");
      w[Loop.PHASE] = 1;
    }
  }
  /** Whether the state has a list. */
  private boolean listed(int me) { long i = me - words[Loop.AHEAD]; return i >= 0 && i < words[Loop.LISTS]; }
  private int at(int me) { return (int) words[Loop.AT + me - (int) words[Loop.AHEAD]]; }
  /** What a test says about the row at `p`: 1, 0, or 2 if TLC has to look itself. */
  private int look(int i, long[] w, int p) { return look(i, w, p, -1); }
  /** The same for one of the pieces in `own`; 2 also if an answer is missing. */
  private int piece(long at, long[] w, int p) { long[] t = tregs; for (int j = 0; j < made.total; j++) t[1 + j] = w[p + j]; return Machine.exec(at, t, none, engine.terms.table, engine.terms.cells) == 1 ? (int) t[0] : 2; }
  private int look(int i, long[] w, int p, long mask) {
    long[] t = tregs; int o = 1, n = made.total;
    if (i == STEP || i == IMPLIED) { for (int j = 1; j <= n; j++) t[j] = now[j]; o += n; }
    for (int j = 0; j < n; j++) t[o + j] = w[p + j]; if (i == VALID) t[o + n] = mask;
    try { return Machine.go(testAt[i], t, none, engine.terms, test[i]) == 1 ? (int) t[0] : 2; } catch (Terms.Full e) { return 2; }
  }

  // ---------------------------------------------------------------- the search

  /**
   * TLC looks at the constraints before it makes the fingerprint, which sorts the values, and for a state outside of them it never makes one. The next states of
   * one action can also share values. So where a constraint may print something or fail, or where TLC has to look at a state outside of the constraints, all
   * next states of this action have to be TLC's own objects from the start. That is known before the first one of them counts. For the entry at `p` of the
   * present state, `told[p - toldAt]` is 1 or 0 for inside or outside, and 3 if TLC does the whole action; without `before`, nothing is told.
   */
  private byte[] told = new byte[0]; private int toldAt; private boolean before;
  private void tell(int from, int end) {
    toldAt = from; if (!before || from >= end) return;
    if (told.length < end - from) told = new byte[(end - from) * 2];
    long[] l = out; int n = made.total;
    for (int p = from; p < end; ) {
      if (l[p] < 0) { p += 2; continue; }
      int a = action(l[p]), q = p; boolean clear = true;
      for (; q < end && l[q] >= 0 && action(l[q]) == a; q += n + 2) if (clear) {
        int in = test[STATE] == null ? 1 : look(STATE, l, q + 1); if (in == 1 && test[STEP] != null) in = look(STEP, l, q + 1);
        if (in == 0 && (test[IMPLIED] != null && look(IMPLIED, l, q + 1) != 1 || test[VALID] != null && look(VALID, l, q + 1) != 1)) in = 2;
        if (in == 2) clear = false; else told[q - from] = (byte) in;
      }
      if (!clear) for (int k = p; k < q; k += n + 2) told[k - from] = 3;
      p = q;
    }
  }
  /** The action of a next state, by its first word: the number of its EMIT, and in front of it the member of a group of actions, see `Engine.Group`. */
  private int action(long x) { int e = (int) x; return actions.get(e) + each.get(e) * (int) (x >>> 32); }
  /** Whether TLC does the whole action of the entry at `p`. */
  private boolean whole(int p) { return out[p] < 0 || before && told[p - toldAt] == 3; }
  /** The next entry behind the one at `p`; behind all of its action, if TLC does that. */
  private int behind(int p, int end) { long[] l = out; if (l[p] < 0) return p + 2; int n = made.total + 2, q = p + n; if (whole(p)) { int a = action(l[p]); while (q < end && l[q] >= 0 && action(l[q]) == a) q += n; } return q; }

  /** States that the code has done of the present one: how many there were, and how many of them were new. */
  private int generated, unseen;
  /**
   * Does one next state as far as the code can say. `w` has its row for the code at `p`, `r` the one for the table at `q`, `h` is the hash.
   * The answer is 0 if it is done, 1 if TLC has to do it, and 2 if it is new and only the invariants and implied actions are left for TLC. If there is no room for
   * another row, it is 1, and nothing has happened.
   */
  private int one(long[] w, int p, long[] r, int q, long h, int me, int level) {
    if (((size >> BITS) >= parts || size >= most || size >= cap || size >= last()) && !room(1)) return 1;
    int k = find(r, q, h), in = 1;
    if (before) in = told[p - 1 - toldAt];
    else {
      if (test[STATE] != null && !(k >= 0 && sure && !made.keyed && made.front == null)) in = look(STATE, w, p);
      if (in == 1 && test[STEP] != null) in = look(STEP, w, p);
      if (in == 2) throw new IllegalStateException("a constraint that asks");
    }
    boolean holds = test[IMPLIED] == null || look(IMPLIED, w, p) == 1;
    if (in == 1 && k < 0 && old != null && old.contains(print(w, p))) { put(r, q, h, -2, level + 1); k = 0; }
    if (in == 1 && k >= 0) { if (!holds) return 1; generated++; if (live != null) saw(k, w, p, made, null); return 0; }
    boolean valid = test[VALID] == null || look(VALID, w, p) == 1;
    if (!holds || !valid) { if (in == 1 && live != null) saw(size, w, p, made, null); return in == 1 ? 2 : 1; }
    generated++;
    if (in == 1) { if (live != null) saw(size, w, p, made, null); put(r, q, h, me, level + 1); unseen++; }
    return 0;
  }

  // What TLC does itself at the moment: a state and its row. `given`: it still has to take it from the queue. `alone`: it does all of it. Else it
  // goes on in `out` at `place`, up to `last`.
  /** The place in the file of a state that will be written when somebody needs the file. TLC must not take it for one that nobody writes. */
  private static final long LATER = 0;
  private TLCState mine; private int mineRow, mineLevel, place, last; private boolean given, alone;
  /** The last new state that TLC has found, as long as it is not in the queue. */
  private TLCState fresh; private long[] freshRow = new long[0]; private long freshHash;

  /** Goes on until TLC has to do something: the next state from the queue, or nothing more, because all states are done. */
  void run() throws IOException {
    if (given) throw new IllegalStateException("TLC has not taken a state");
    if (over) return; if (fresh != null) { leave(); return; } // after an error
    int count = 0; mine = null;
    while (more()) {
      if (queue.suspended) { queue.pause(); if (!used()) return; } // somebody has taken everything for TLC meanwhile
      Run.fails(); int me = head;
      if (engine.terms.written && crew == null) {
        // From now on a value can be written in another way after it was on TLC's disk, also if it was the first one of its class. So each form needs a place.
        if (!moved(pack.placed())) { leave("no memory for more states"); return; } try { turn(); } catch (Terms.Full e) { }
      }
      if (old != null && ghost(me)) { behind++; head = me + 1; continue; } if (THIN) slims();
      int level = deep > 0 ? deep : level(me);
      alone = EVERY > 0 && ++turn % EVERY == 0;
      if (made == pack && all != spots() && !all(!all)) { full = true; leave("a condition that warns"); return; } // no condition that warns again may be left out; for the graph, see `lived`
      if (engine.comp.fair && engine.comp.alien) { engine.comp.fair = false; engine.anew(); made = null; }
      if ((made != pack || engine.surprised()) && !make()) { full = true; leave("the code for whole states gets too long, or there is no memory"); return; } // there is no other try
      if (engine.terms.full || engine.terms.share.tight()) { tight(); leave("no room for more values"); return; }
      cap = level >= DEEP ? me + pages[3] - (crew == null ? 0 : holes) : Integer.MAX_VALUE; if (size > cap || level >= DEEP && open() >= pages[3]) { leave("too many steps for TLC's queue"); return; }
      if (queue.finished || LEAVE > 0 && ++count > LEAVE) { leave(); return; }
      if (!tried && made == pack && Run.MACHINE == 1 && size - since >= SPLIT && !special()) { full = true; leave("the code for whole states gets too long"); return; }
      // Another worker has begun with this state, and has found so many new states: they are there, but nobody has counted them for it.
      int n = width, p = 0, end = 0, had = crew == null ? -1 : crew.begun(me);
      if (had < 0 && !alone && level < DEEP && whole() && together()) continue;
      if (had < 0 && !alone && whole() && !(cant != null && listed(me)) && batch(me, level, Run.PEEK > 0 ? 1 : LEAVE > 0 ? Math.min(BATCH, LEAVE - count + 1) : BATCH)) { if (given || !used()) return; count += head - me - 1; if (Run.PEEK > 0) { host.peek(); if (!used()) return; } continue; }
      if (!alone && !listed(me)) { go(crew == null ? size : stop, true); if (engine.terms.full) { if (had >= 0) crew.again(me, had); continue; } if (!listed(me)) alone = true; }
      if (!alone && cant != null && cant[me - (int) words[Loop.AHEAD]]) alone = true;
      if (!alone) {
        long[] part = rows[me >> BITS]; for (int j = 0, o = (me & PART - 1) * n; j < n; j++) now[1 + j] = part[o + j];
        p = at(me); end = at(me + 1);
      }
      long[] l = out;
      if (Run.MACHINE == 2 && !alone) check(me, level, p, end);
      if (!alone) tell(p, end);
      head = me + 1; mark = size; generated = 0; unseen = Math.max(0, had); if (live != null) { live.begin(); refused = false; if (kin != null) kin.begin(); if (hand != null) hand.begin(); from = null; }
      while (p < end && !whole(p) && one(l, p + 1, l, p + 1, l[p + n + 1], me, level) == 0) p += n + 2;
      if (p < end || alone || generated == 0 && host.checksDeadlock() || live != null && (refused = !live(me, null))) { if (!wide(me, level)) give(me, level, p, end); return; }
      host.done(generated, unseen, unseen > 0 ? level + 1 : 0); Run.byCode++;
      if (Run.PEEK > 0) { host.peek(); if (!used()) return; }
    }
    if (crew != null) crew.close(); if (PROOF && old == null) { int o = Hush.mute(); try { proof(); } finally { Hush.back(o); } }
  }
  /**
   * `-Dstla.compile.proof=true`, for tests: at the end TLC works out the next states of all states once more. There have to be as many as all workers have counted, and each one that TLC would keep has to be there. All states but the first
   * ones have to be counted as new once, the highest level has to be the one that TLC reports, and the table has to have each state once. This does not depend on the order in which the states were done, so it also holds with several workers.
   */
  private static final boolean PROOF = Boolean.getBoolean("stla.compile.proof");
  private void proof() {
    long n = 0; int k = 0; Tool tool = engine.tool; java.util.Set<Long> known = null;
    for (; k < size; k++) { if (ghost(k)) continue; TLCState s = state(k); for (tlc2.tool.Action a : tool.getActions()) { StateVec v = tool.getNextStates(a, s); for (int i = 0; i < v.size(); i++) { TLCState t = v.elementAt(i); n++; if (!tool.isInModel(t) || !tool.isInActions(s, t) || number(t) >= 0) continue;
      // A state that TLC does not list, or that has no smallest one here, has no words. Then its fingerprint says whether it is there.
      if (engine.all(t) == null) { if (known == null) { known = new HashSet<>(); for (long x : prints(0)) known.add(x); } if (known.contains(t.fingerPrint())) continue; } throw wrong("a state is missing:\n" + t + "\nIt comes from\n" + s); } } }
    if (n != host.all()) throw wrong("the states have " + n + " next states, and " + host.all() + " were counted");
    long all = 0, first = 0, deep = 0; for (int i = 0; i < size; i++) if (!ghost(i)) { all++; int l = levelOf(i); deep = Math.max(deep, l); if (l == TLCState.INIT_LEVEL) first++; }
    long[] c = host.counted(); if (c[0] != all || c[1] >= 0 && c[1] != all - first || c[2] > 1 && c[2] != deep) throw wrong("there are " + all + " states, " + first + " of them initial ones, up to level " + deep + ", but TLC counts " + c[0] + " with " + c[1] + " new ones up to level " + c[2]);
    long in = 0; for (long x : table) if (x != 0) in++; if (in != all) throw wrong("the table has " + in + " states, but there are " + all);
    Run.count("proof: " + all + " states, " + n + " next states");
  }
  /** For a report: what TLC has to do in the present state, from the entry at `p` on, and why. */
  private void says(int p, int end) {
    if (alone) { Deopt.tlc++; Deopt.add("state", "", "", engine.terms.full ? "no room for more values" : "its next states have no place, or their order is not certain"); return; }
    Deopt.partly++; boolean some = false;
    for (int q = p; q < end; ) if (out[q] < 0) { Deopt.action(engine, (int) (-1 - out[q]), whole, out[q + 1]); some = true; q += 2; } else if (whole(q)) { if (!says(q)) Deopt.action(engine, action(out[q]), "a constraint or another check that TLC has to look at"); some = true; q = behind(q, end); } else q += made.total + 2;
    if (some) return; if (p < end) { if (!says(p)) Deopt.add("check", "", "", "something does not hold, or there is no room"); } else if (refused) Deopt.add("check", "temporal properties", "", "TLC has to look at this state itself"); else Deopt.add("state", "", "", "no next state: a deadlock");
  }
  /** The same for the checks of one next state. */
  private boolean says(int q) { boolean some = false; for (int i = 0; i < 4; i++) if (test[i] != null && look(i, out, q + 1) == 2) { Deopt.check(engine, NAMES[i], test[i], tregs[0]); some = true; } return some; }
  /** Why the last try to begin a store has failed. */
  static String why = "";
  /** The store ends before the search does. */
  private void leave(String why) throws IOException { if (Deopt.ON) Deopt.add("store", "", "", "it ends: " + why); leave(); }
  /** The first row that came from the present state; all behind it did, too. */
  private int mark;
  /** Nothing of the present state has happened: it waits again, in front of all others, and its new states are gone. What other workers have found from it before (`Crew.begun`) stays, that can't be told apart from what another state leads to. */
  private void back(int me) { for (int k = mark; k < size; k++) if (ghost(k)) ghosts--; size = mark; head = me; mine = fresh = null; rest = null; given = false; }
  /**
   * With several workers TLC's queue does not get as full as with one, because the others take states while one of them adds some. So a state that has more next states than there is room for on such a high level is TLC's with all of them, and
   * so is everything else.
   */
  private boolean wide(int me, int level) throws IOException { if (level < DEEP || size < cap || tlc2.TLCGlobals.getNumWorkers() == 1) return false; back(me); leave("too many steps for TLC's queue"); return true; }
  /** The state goes to TLC, which goes on with its next states at `p`. */
  private void give(int me, int level, int p, int end) {
    if (Deopt.ON) says(p, end);
    if (PROOF && level != levelOf(me)) throw wrong("level " + level + " for a state with level " + levelOf(me));
    long at = me < known ? rootAt[me] : LATER; int by = me < known ? rootBy[me] : host.myGetId();
    mine = state(me, level, at, by); mineRow = me; mineLevel = level; place = p; last = end; given = true; Run.byTlc++;
  }
  /** Whether nothing has to be done between two states, so that the code can do many of them at once. */
  private boolean whole() { return (graph != null || live == null && Run.PEEK == 0) && old == null && Run.MACHINE == 1 && EVERY == 0 && HAND == 0; }
  /** So many states at once: whoever wants to stop this thread, as the collector does, waits until they are done. */
  private static final int BATCH = 2048;
  /**
   * The code does the states from `me` on, as far as they have the same level. Answers false if nothing has come of it: then the state is done as if there were no such code. Else either some states are done, or TLC has got one of them, and the
   * search ends in between.
   */
  private boolean batch(int me, int level, int most) throws IOException {
    if (FULL && crew == null) { compare(); most = Math.min(most, AHEAD); } int until = Math.min(crew == null ? size : stop, me + most); if (deep == 0 && step + 2 < steps) until = Math.min(until, levels[step + 2]); int had = size;
    if ((size >> BITS) >= parts || size >= most) space(1); // if there is none, the code stops at the first new state
    if (graph != null) { words = graph.begin(words, out.length); if (!live.fits(graph.room(), graph.most())) { oneByOne = true; made = null; return true; } } // the code is made once more, without the graph
    int doing = Run.doing(Run.CODE), k; long t = crews > 1 ? System.nanoTime() : 0; try { k = go(until, false); } finally { Run.doing(doing); if (size > had) rise(had, level + 1); if (graph != null) live.done(words, graph, head); } int done = head - me; long[] l = out, w = words;
    if (crews > 1) if (crew != null) crew.alone(done, System.nanoTime() - t); else { single += done; spent += System.nanoTime() - t; }
    mark = k == Loop.DONE ? size : (int) w[Loop.START];
    if (done > 0) { long g = w[Loop.WORDS] / (width + 2); w[Loop.WORDS] = 0; host.done(g, w, Loop.DEGREE, mark > had ? level + 1 : 0); Run.byCode += done; }
    if (k == Loop.DONE) return done > 0 || made == null;
    // Somebody has to go on in the middle of a state: at `p` stands what the code has not done.
    me = head; int p = (int) w[Loop.PLACE], from = at(me), end = at(me + 1), some = size - (int) w[Loop.START];
    if (before) { toldAt = from; if (told.length < end - from) told = new byte[(end - from) * 2]; for (int q = from; q < end; q += l[q] < 0 ? 2 : width + 2) if (l[q] >= 0) { told[q - from] = (byte) (l[q] >>> Loop.OUTSIDE != 0 ? 0 : 1); l[q] &= (1L << Loop.OUTSIDE) - 1; } }
    if (k == Loop.BEFORE) return done > 0; // the constraints of this one are not certain
    if (k == Loop.TESTS) p = end;
    if (graph != null) { this.from = null; if (hand != null) hand.begin(); int[] q = {from}; live.begun(w, graph, k == Loop.TESTS, hand == null ? null : (state, first) -> { q[0] = entry(q[0], state); if (first) hand.saw(live.n - 1, state, out, q[0] + 1, made, null); q[0] += width + 2; }); refused = false; }
    long[] part = rows[me >> BITS]; for (int j = 0, o = (me & PART - 1) * width; j < width; j++) now[1 + j] = part[o + j];
    head = me + 1; generated = (p - from) / (width + 2); unseen = some;
    while (p < end && !whole(p) && one(l, p + 1, l, p + 1, l[p + width + 1], me, level) == 0) p += width + 2;
    if (p < end || generated == 0 && host.checksDeadlock() || live != null && (refused = !live(me, null))) { if (!wide(me, level)) give(me, level, p, end); return true; }
    host.done(generated, unseen, unseen > 0 ? level + 1 : 0); Run.byCode++; return true;
  }

  // ---------------------------------------------------------------- temporal properties

  /** All next states of a state have been found: it goes into the behavior graph. False if TLC has to do that. */
  private boolean live(int me, TLCState s) {
    if (kin != null) return alike(me, s); if (!live.loud) return live.add(me) && said.tell(this, me, s) && live.added(me);
    ArrayList<String> before = Live.hush(); boolean good = false; try { return good = live.add(me) && said.tell(this, me, s) && live.added(me); } finally { Hush.release(before, good); }
  }
  /** The fingerprints of these states. */
  long[] prints(int[] l, int n) { long[] r = new long[n], w = new long[engine.words + 2]; Print p = engine.print(); for (int i = 0; i < n; i++) { pack.unpack(rows[l[i] >> BITS], (l[i] & PART - 1) * width, w, 1); r[i] = p.of(w, 1, engine.kept); } return r; }
  /** TLC puts a next state into its set: the one with the number `k`. Its row with the layout `q` stands in `w` from `p` on. `s`: the state itself, if TLC has it. */
  private void saw(int k, long[] w, int p, Pack q, TLCState s) { boolean first = live.saw(k); if (kin != null) kin.add(k, w, p, q, s); else if (first && hand != null) hand.saw(live.n - 1, k, w, p, q, s); }
  /**
   * The next states as TLC has them at hand, if a predicate in a temporal property prints; else null. The first one that is equal to a state stands for it in the store, but TLC evaluates the predicates about the state that it has just made, and there
   * `{0}` can be `0..0`, or a function can be one that TLC keeps as it was written.
   */
  Hand hand;
  /** The same with a view or symmetry: see {@link Alike}. */
  private boolean alike(int me, TLCState s) {
    if (live.stopped()) return false; int hush = Hush.stop(); try { boolean r = alike1(me, s); if (!r) Hush.failed(); return r; } finally { Hush.back(hush); }
  }
  private boolean alike1(int me, TLCState s) {
    kin.close(me, rows[me >> BITS], (me & PART - 1) * width, pack); int n = kin.n; long[] fp = new long[n]; for (int i = 0; i < n; i++) { int k = kin.number[i]; fp[i] = print(rows[k >> BITS], (k & PART - 1) * width, pack); }
    Alike.Near x = said.near(this, me, s, kin, Live.order(fp, n, kin.own(), live.places())); if (x == null) return false;
    return live.add(me, x, live.source(engine.tool, w -> w instanceof Integer ? kin.state((Integer) w) : (TLCState) w), Live.grown(n, kin.own(), live.places()));
  }
  /** The state that the ones in `kin` come from, as an object. */
  private TLCState from;
  /** A next state of the present state from its row. */
  TLCState next(TLCState s, Pack q, long[] w, int p) { long[] u = new long[engine.words + 2]; q.unpack(w, p, u, 1); return engine.next(s, null, u); }
  /** Whether the row of the state with this number is the same as this one, bit for bit. One that is not there yet will get this row. */
  boolean stands(int k, long[] w, int p, Pack q) {
    if (k >= size) return true; long[] r = rows[k >> BITS]; int o = (k & PART - 1) * width; if (q == pack) { for (int j = 0; j < width; j++) if (r[o + j] != w[p + j]) return false; return true; }
    long[] a = new long[engine.words + 2], b = new long[engine.words + 2]; pack.unpack(r, o, a, 1); q.unpack(w, p, b, 1); for (int j = 1; j <= engine.words; j++) if (a[j] != b[j]) return false; return true;
  }
  TLCState next(Pack q, long[] w, int p) { if (from == null) from = mine != null ? mine : state(head - 1); long[] u = new long[engine.words + 2]; q.unpack(w, p, u, 1); return engine.next(from, null, u); }
  /** The number of a state that TLC has made, or -1 if it has none or nobody can say. With a view or symmetry, that of the one that stands for it. */
  @Override public int number(TLCState s) {
    if (!over) return number1(s); if (fresh != null && fresh.fingerPrint() == s.fingerPrint()) return size;
    // After an error it matters whether -1 means a new state. That is certain if the forms only have no room for one of its values, but not for a value that has no number.
    int k = number1(s); if (engine.terms.full || k < 0 && engine.all(s) == null && engine.wider(s) == null) throw new Code.Ask("nobody can say whether a state is new"); return k;
  }
  private int number1(TLCState s) { s.fingerPrint(); long[] w = engine.all(s); if (w == null) return -1; long[] r = new long[width]; if (pack.keyed) r[0] = w[engine.words + 1]; else if (!pack.fits(w, 1) || !packed(w, r)) return -1; return find(r, 0, pack.hash(r, 0)); }
  /** TLC's worker has found all next states of its state. False if it also has to put the state into the graph; then it has all states again. If TLC has just warned for the first time, it goes on with the graph alone, see `Live.again`. */
  boolean lived() throws IOException {
    if (over) { if (!live.again() && !engine.terms.full && (live.stopped() ? live.ended(engine.tool, mine) : !refused && live(mineRow, mine))) return true; leave("temporal properties that TLC has to look at after an error"); return false; }
    if (!refused && !live.again() && live(mineRow, mine)) return true; leave("temporal properties that TLC has to look at"); return false;
  }
  /** Whether the code has done the present state, but could not put it into the graph. */
  private boolean refused;
  /** TLC would put a next state into its own set for temporal properties now. This matters for `fresh`, if somebody wants this set before the state is in the queue. */
  void counts() { counts = true; }
  private boolean counts;
  Pack layout() { return pack; }
  int width() { return width; }
  /** The row of a state, into an array from a place on; its words, from 1 on; the state as an object of TLC, and as the next state of another one. */
  void row(int k, long[] to, int at) { long[] r = rows[k >> BITS]; for (int j = 0, o = (k & PART - 1) * width; j < width; j++) to[at + j] = r[o + j]; }
  long[] words(int k) { long[] w = new long[engine.words + 2]; pack.unpack(rows[k >> BITS], (k & PART - 1) * width, w, 1); return w; }
  TLCState state(int k) { return state(k, LATER, host.myGetId()); }
  TLCState next(TLCState s, int k) { return engine.next(s, null, words(k)); }
  /** The state that TLC has to do, once. */
  private TLCState take() { if (!given) return null; given = false; return mine; }
  /** TLC's worker does what is left of its state. False if that is none of the store. */
  boolean next(Tool tool, Worker to, TLCState s) {
    if (s != mine) return false;
    if (alone) { if (unseen > 0) to.some(0, unseen, mineLevel + 1); tool.getNextStates(to, s); rest = null; return true; }
    to.some(generated, unseen, mineLevel + 1);
    long[] l = out, w = new long[engine.words + 2]; int end = last; Pack q = made; tlc2.tool.Action[] a = tool.getActions(); rest = null;
    while (place < end && rest == null) {
      int p = place;
      if (whole(p)) { place = behind(p, end); tool.getNextStates(to, s, a[l[p] < 0 ? (int) (-1 - l[p]) : action(l[p])]); continue; }
      place += q.total + 2; int k = 1, i = action(l[p]); long[] r = l; int o = p + 1; long h = l[p + q.total + 1];
      if (used()) {
        boolean there = true; if (pack != q) { q.unpack(l, p + 1, w, 1); r = new long[width]; o = 0; there = packed(w, r); h = pack.hash(r, 0); }
        generated = unseen = 0;
        if (there && room(1)) k = one(l, p + 1, r, o, h, mineRow, mineLevel); else try { leave(); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
      }
      if (k == 0) to.some(generated, unseen, mineLevel + 1);
      else {
        q.unpack(l, p + 1, w, 1); TLCState t = engine.next(s, a[i], w);
        if (k == 1) to.addElement(s, a[i], t); else { fresh = t; counts = false; fresh.uid = LATER; freshRow = Arrays.copyOfRange(r, o, o + width); freshHash = h; to.finish(s, a[i], t); }
      }
    }
    if (rest != null) { List<TLCState> n = rest; place = end; for (int j = 0; j < n.size(); j++) if (n.get(j) == null) tool.getNextStates(to, s, a[restOf.get(j)]); else to.addElement(s, a[restOf.get(j)], n.get(j)); rest = null; }
    return true;
  }
  /** The next entry in the list of the state in work, from `p` on, that leads to the state with this number. The code does not write down those that are outside of the constraints. */
  private int entry(int p, int state) { long[] r = rows[state >> BITS]; int o = (state & PART - 1) * width; while (!pack.same(r, o, out, p + 1)) p += width + 2; return p; }
  /** When the forms change in the middle of a state: what was left of it, as states; null for an action that TLC does; and the actions. */
  private List<TLCState> rest; private List<Integer> restOf;
  /** TLC asks whether it has seen a state. `fp` is its fingerprint. */
  /** Fingerprints of states that were there when TLC asked for them. Most of the states that it makes come again soon, and to write the row of one can take longer than its fingerprint, for example if it has a set that TLC keeps as it was written. */
  private final long[] lately = new long[1 << 14];
  boolean seen(long fp, TLCState s) throws IOException {
    if (fresh != null || mine == null) throw new IllegalStateException("a state that nobody has asked for");
    int late = (int) (fp ^ fp >>> 32) & lately.length - 1; judged = null; if (lately[late] == fp && live == null && test[IMPLIED] == null && Run.MACHINE != 2) return true;
    long[] w = engine.all(s);
    if (w == null && reform(s)) w = engine.all(s);
    if (w == null || !pack.fits(w, 1) && !widen(w) || !room(1)) { leave(w == null ? "a value that has no form" : "no memory for more states"); return set.tlc.put(fp); }
    if (Run.MACHINE == 2 && (pack.keyed ? engine.keys.print(w[engine.words + 1]) : pack.front != null ? engine.keys.print(w.clone(), pack.front) : engine.print().of(w, 1, engine.kept)) != fp) throw wrong("another fingerprint from the words of\n" + s);
    long[] r = new long[width]; if (!packed(w, r)) { leave("a value that has no place"); return set.tlc.put(fp); } if (Run.MACHINE == 2 && pack.fills()) engine.keys.check(pack, r, 0); long h = pack.hash(r, 0);
    int k = find(r, 0, h); judge(s, r, k < 0); if (k >= 0) { lately[late] = fp; if (live != null) saw(k, r, 0, pack, s); return true; }
    if (old != null && old.contains(fp)) { put(r, 0, h, -2, mineLevel + 1); return true; }
    if (live != null) saw(size, r, 0, pack, s); // it will get this number
    fresh = s; counts = false; freshRow = r; freshHash = h; fresh.uid = LATER; return false;
  }
  /** The state that TLC has just asked for, and whether the code knows that all invariants and all implied actions hold for it. Only then: else TLC evaluates them itself, one after the other. */
  private TLCState judged; private boolean valid, implied;
  private void judge(TLCState s, long[] r, boolean fresh) {
    if (made != pack || test[IMPLIED] == null && (!fresh || test[VALID] == null)) return;
    System.arraycopy(rows[mineRow >> BITS], (mineRow & PART - 1) * width, now, 1, width); judged = s;
    implied = test[IMPLIED] != null && look(IMPLIED, r, 0) == 1; valid = fresh && test[VALID] != null && look(VALID, r, 0) == 1;
  }
  boolean holds(TLCState s, boolean step) {
    if (s != judged || !(step ? implied : valid)) return false; if (Run.MACHINE != 2) return true;
    int o = Hush.mute(); try { for (tlc2.tool.Action a : step ? engine.tool.getImpliedActions() : engine.tool.getInvariants()) if (!(step ? engine.tool.isValid(a, mine, s) : engine.tool.isValid(a, s))) throw wrong(a.getName() + " does not hold, but the code says so, for\n" + s); } finally { Hush.back(o); } return true;
  }
  /** Writes the row of a state. False if TLC might fail to compare something, or if there is no room for a value that a permutation makes. */
  private boolean packed(long[] w, long[] r) { try { return pack.pack(w, 1, r, 0); } catch (Terms.Full | Code.Ask e) { return false; } }
  /** TLC would write into its file now that `s` comes from the state that it does. */
  void wrote(TLCState s) throws IOException {
    if (s != fresh) throw new IllegalStateException("a new state that nobody has looked for");
    if (HAND > 0 && ++hands % HAND == 0) leave();
  }
  /** TLC puts it into the queue. */
  private void append(TLCState s) throws IOException {
    if (s != fresh) throw new IllegalStateException("a state in the queue that nobody has found");
    if (!room(1)) { leave("no memory for more states"); queue.tlc.sEnqueue(s); return; }
    fresh = null; put(freshRow, 0, freshHash, mineRow, mineLevel + 1);
  }

  /** Gives all rows a layout in which `w` has a place. The code comes later: what it has written stays as it is. */
  private boolean widen(long[] w) { return moved(pack.with(w, 1)); }
  /** Gives all rows this layout. */
  private boolean moved(Pack p) { if (p == pack) return true; if (bare) return tight(); int o = Run.doing(Run.MOVING); moving = true; try { return widen1(p); } catch (Terms.Full | Code.Ask e) { return false; } finally { moving = false; Run.doing(o); } }
  private boolean widen1(Pack p) {
    Pack q = pack; if (!twice(p)) return tight();
    try {
      long[][] a = new long[rows.length][]; for (int i = 0; i < parts; i++) a[i] = new long[PART * p.total];
      long[] t = new long[table.length], u = new long[engine.words + 2]; full = false; boolean in = inside(p);
      for (int k = 0; k < size; k++) { if (hole(k)) continue; long[] r = a[k >> BITS]; int i = k & PART - 1; q.unpack(rows[k >> BITS], i * q.total, u, 1); if (!p.pack(u, 1, r, i * p.total)) throw new IllegalStateException("a row without a place in a wider layout"); long h = p.hash(r, i * p.total); enter(t, shift, h, entry(in, r, i * p.total, h, k)); }
      rows = a; placed = 0; table = t; inside = in; pack = p; width = p.total; compared = p.width; count(parts, width, table.length); return true;
    } catch (OutOfMemoryError e) { full = true; return false; }
  }

  /** Gives all rows forms that have room for `s`, too. False if that is not possible; then nothing has changed. */
  private boolean reform(TLCState s) {
    Shape[] to = engine.wider(s); if (to == null) return false; int o = Run.doing(Run.MOVING); moving = true; try { return reform1(to, s); } catch (Terms.Full | Code.Ask e) { return false; } finally { moving = false; Run.doing(o); }
  }
  private boolean reform1(Shape[] to, TLCState s) {
    if (bare) return tight(); Fit f = Fit.of(engine.old, to, engine.kept, true); if (f == null) return false;
    long[] u = new long[engine.words + 2], w = new long[f.words + 2]; Pack.Seen seen = new Pack.Seen(f.words); Pack q = pack;
    int[] at = {1}; for (int i = 0; i < to.length; i++) if (!to[i].write(engine.given(s, i), w, at, engine.kept)) return false; seen.add(w, 1);
    for (int k = 0; k < size; k++) { if (hole(k)) continue; q.unpack(rows[k >> BITS], (k & PART - 1) * q.total, u, 1); if (!f.of(u, 1, w, 1)) return false; seen.add(w, 1); }
    Pack p = Pack.of(to, seen, q.keyed, engine.keys == null ? null : engine.keys.front(to)); if (!twice(p)) return tight();
    try {
      long[][] a = new long[rows.length][]; for (int i = 0; i < parts; i++) a[i] = new long[PART * p.total];
      long[] t = new long[table.length]; boolean in = inside(p);
      for (int k = 0; k < size; k++) { if (hole(k)) continue; long[] r = a[k >> BITS]; int i = k & PART - 1; q.unpack(rows[k >> BITS], i * q.total, u, 1); f.of(u, 1, w, 1); w[f.words + 1] = u[engine.words + 1]; if (!p.pack(w, 1, r, i * p.total)) { if (p.fills()) return false; throw wrong("a row without a place in other forms"); } long h = p.hash(r, i * p.total); enter(t, shift, h, entry(in, r, i * p.total, h, k)); }
      List<TLCState> l = new ArrayList<>(); List<Integer> of = new ArrayList<>();
      if (!alone && rest == null) for (int i = place, end = last; i < end; ) if (whole(i)) { l.add(null); of.add(out[i] < 0 ? (int) (-1 - out[i]) : action(out[i])); i = behind(i, end); } else { made.unpack(out, i + 1, u, 1); int x = action(out[i]); l.add(engine.next(mine, engine.actions[x], u)); of.add(x); i += made.total + 2; }
      if (rest == null) { rest = l; restOf = of; }
      if (kin != null) kin.read(); if (hand != null) hand.read(); engine.take(to); rows = a; placed = 0; table = t; inside = in; pack = p; width = p.total; compared = p.width; count(parts, width, table.length); printer = null; free(); made = null; return true;
    } catch (OutOfMemoryError e) { return false; }
  }

  // ---------------------------------------------------------------- from TLC and back

  private int parent(int k) { return parents[k >> BITS][k & PART - 1]; }
  private TLCState state(int k, long at, int by) { return state(k, levelOf(k), at, by); }
  private TLCState state(int k, int level, long at, int by) { long[] w = new long[engine.words + 2]; pack.unpack(rows[k >> BITS], (k & PART - 1) * width, w, 1); w[0] = level; TLCState s = engine.state(w, 0); s.uid = at; s.workerId = (short) by; return s; }
  private int levelOf(int k) { int n = 0; if (crew != null) for (int p; (p = parent(k)) >= 0; k = p) n++; return n + written(k); }
  private int written(int k) { int i = 0; for (int j = steps - 2, lo = 0; lo <= j; ) { int m = (lo + j) / 4 * 2; if (levels[m] <= k) { i = m; lo = m + 2; } else j = m - 2; } return levels[i + 1]; }

  /** Takes over what TLC has. Null if it can't: then TLC still has everything, in the same order. `done` has the states that are not in the queue
   *  any more, or is null if nobody knows them. */
  static Store enter(Run r, Engine e, Worker h, Set s, Queue q, Trace f, List<TLCState> done) throws IOException {
    // Whoever wants to stop the workers waits here until the store has all states or none.
    synchronized (q) { boolean good = false; try { Store t = begin(r, e, h, s, q, f, done); good = t != null; return t; } catch (Terms.Full y) { why = "no room for more values"; r.full = true; return null; } finally { if (!good) none(r, e); } }
  }
  /** There is no store: the values have their quarter for themselves. The graph may know one that did not get that far. */
  private static void none(Run r, Engine e) { none(e); if (r.live != null) r.live.late(null); }
  private static void none(Engine e) { Share x = e.terms.share; x.last(null); x.later(0); x.back(x.lent()); x.most(Share.quarter(Engine.heap())); }
  /** All initial states, as the code has made them: they do not go through TLC's queue, set and file first. Null if there can't be a store; then nothing has changed. */
  static Store first(Run r, Engine e, Worker h, Set s, Queue q, Trace f, Start x) {
    boolean good = false; try { Store t = first1(r, e, h, s, q, f, x); good = t != null; return t; } finally { if (!good) none(r, e); }
  }
  private static Store first1(Run r, Engine e, Worker h, Set s, Queue q, Trace f, Start x) {
    synchronized (q) {
      // TLC can have some of them already, the first ones.
      int n = x.size(), had = x.known(); if (n == 0 || q.wanted() || q.tlc.size() != had || s.tlc.size() != had || e.terms.full) return null;
      if (r.live != null) Tests.fair(r.live, e); if (e.codes == null && (!e.useful() || Run.MACHINE == 2 && !e.machine())) return null;
      Store t = new Store(r, e, h, s, q, f);
      t.pack = x.pack(); t.width = t.pack.total; t.compared = t.pack.width; t.rows = x.rows(); t.table = x.table(); t.shift = x.shift(); t.parts = n + PART - 1 >> BITS; if (t.inside = t.inside(t.pack)) { t.table = new long[t.table.length]; for (int i = 0; i < n; i++) { long[] y = t.rows[i >> BITS]; int j = i & PART - 1; long c = t.pack.hash(y, j); enter(t.table, t.shift, c, entry(true, y, j, c, i)); } }
      t.most = t.table.length / 2; if (!t.count(t.parts, t.width, t.table.length)) return null;
      t.parents = x.parents();
      t.levels[0] = 0; t.levels[1] = TLCState.INIT_LEVEL; t.steps = 2; t.roots = t.size = t.stays = n; t.known = had; t.rootAt = new long[had]; t.rootBy = new int[had]; int[] j = {0};
      try { q.disk.each(y -> { t.rootAt[j[0]] = y.uid; t.rootBy[j[0]++] = y.workerId; }); } catch (IOException y) { return null; }
      t.pages = q.disk.pages(); for (int i = had; i < n; i++) enter(t.pages);
      if (r.live != null) { if (r.live.inits() != had || !t.make() || !t.said.first(t, had, n)) { t.free(); r.live.forget(had); return null; } r.live.begun(n); if (!r.live.take(t, 0, n)) throw wrong("a behavior graph of other states"); t.asks(); }
      for (int i = 0; i < had; i++) if (q.out() == null) throw new IllegalStateException("the queue has fewer states than it says");
      s.store = t; f.store = t; q.store = t; return t;
    }
  }
  /** Whether a variable has values that have no number. */
  private static boolean holds(Engine e, List<TLCState> done) {
    for (int i = 0; i < e.shapes.length; i++) if (e.shapes[i].holds()) {
      if (Deopt.ON) { String k = "a value that TLC keeps as it is"; if (done != null) for (TLCState x : done) if (!Compiler.plain(Engine.value(x, i))) { k = Deopt.held(Engine.value(x, i)); break; } why = "variable " + TLCState.Empty.getVars()[i].getName() + " has " + k; for (int j = i + 1; j < e.shapes.length; j++) if (e.shapes[j].holds()) why += ", " + TLCState.Empty.getVars()[j].getName() + " too"; }
      return true;
    }
    return false;
  }
  private static Store begin(Run r, Engine e, Worker h, Set s, Queue q, Trace f, List<TLCState> done) throws IOException {
    if (!e.ready()) throw new IllegalStateException("no code for these forms");
    long all = q.tlc.size(); if (q.wanted() || all == 0 || all > 1 << 28) return null;
    // States that wait can have other forms than those that were learnt from. As long as it is not certain that there will be a store, they stay where they are: see `DiskStateQueue.each`.
    boolean[] other = {false}; if (done != null) for (TLCState x : done) other[0] |= e.widen(x); if (holds(e, done)) return null; // that can't get better, and it takes long to read a large queue
    // If a page can't be read, TLC goes on alone, and says so when it comes to that page.
    long[] seenAll = {0}; try { q.disk.each(x -> { seenAll[0]++; other[0] |= e.widen(x); }); } catch (IOException y) { r.full = true; return null; } if (seenAll[0] != all) throw new IllegalStateException("the queue has another number of states than it says");
    if (other[0] && (!e.useful() || !e.machine())) { why = "no code for these forms"; return null; }
    if (holds(e, done)) return null;
    long most = Share.quarter(Runtime.getRuntime().maxMemory());
    // All that is needed on the way, before the first state leaves TLC's queue: the words of each state twice, its place in the table and in the file, and the table with
    // the fingerprints of the others.
    // Those that are only known by their fingerprints have a part of the memory for as long as there is this store. Then some have been handed over before, so there is no other large thing beside it, and the states that wait may take more than at the first time.
    e.terms.share.later(s.later()); long number = s.tlc.size(), prints = done == null || done.size() + all != number ? Table.bytes(number) : 0, may = Math.min(prints == 0 ? most / 2 : (Share.all() - prints) / 2, e.terms.share.free() - prints);
    if (prints >= 1L << 33 || (all + (done == null ? 0 : done.size())) * (80 + 16L * e.words) > may) { why = "no memory for the states"; r.full = true; return null; }
    Store t = new Store(r, e, h, s, q, f);
    int n = e.words + 1; List<long[]> w = new ArrayList<>(); Pack.Seen seen = new Pack.Seen(e.words); // the words of the states, and their levels in front of them
    if (done != null && done.size() + all == s.tlc.size()) for (TLCState x : done) { long[] a = e.all(x); if (a == null) break; a[0] = x.getLevel(); w.add(a); seen.add(a, 1); }
    int first = w.size();
    if (r.live != null && (done == null || first + all != s.tlc.size())) return null; // for temporal properties, all states have to be here
    if (done == null || first + all != s.tlc.size()) { // some are only known by their fingerprints
      w.clear(); first = 0; h.flush(); for (Worker x : q.workers) x.flush(); try { t.old = new Table(number); } catch (OutOfMemoryError y) { why = "no memory for the fingerprints"; r.full = true; return null; } t.share.most(Share.all() - Table.bytes(number)); TLCTrace.Enumerator known = f.elements();
      try { long k = 0; while (known.nextPos() != -1) { long fp = known.nextFP(); if (++k > number || !t.old.add(fp)) return null; } if (k != number) return null; } finally { known.close(); }
    }
    if (all * n * 8 > may) { r.full = true; return null; }
    t.rootAt = new long[first + (int) all]; t.rootBy = new int[first + (int) all];
    boolean[] no = {false};
    try {
      q.disk.each(x -> {
        if (no[0]) return; long[] a = x.getLevel() >= DEEP ? null : e.all(x); if (a == null) { no[0] = true; return; }
        seen.add(a, 1); t.rootAt[w.size()] = x.uid; t.rootBy[w.size()] = x.workerId; a[0] = x.getLevel(); w.add(a);
      });
    } catch (OutOfMemoryError | IOException y) { r.full = true; return null; }
    if (no[0]) return null;
    t.pack = Pack.of(e.shapes, seen, e.keys != null && e.keys.asks(), e.keys == null ? null : e.keys.front(e.shapes)); if (NARROW > 0) { t.pack = t.pack.squeeze(new Random(NARROW)); for (long[] a : w) if (!t.pack.fits(a, 1)) t.pack = t.pack.with(a, 1); }
    t.width = t.pack.total; t.compared = t.pack.width; t.inside = t.inside(t.pack);
    // To hand over and to take over once more takes about as long as TLC alone needs for a fifth of all states. So there has to be room for some more than that.
    if (prints > 0 && t.share.left() < all * (8L * t.width + 20) + number / 4 * (8L * t.compared + 20)) { why = "no memory for many more states"; r.full = true; return null; }
    if (!t.room(w.size())) { r.full = true; return null; }
    long[] row = new long[t.width];
    for (long[] a : w) { if (!t.packed(a, row)) { if (t.pack.fills()) { r.full = true; return null; } throw new IllegalStateException("a state without a place"); } long k = t.pack.hash(row, 0); if (t.find(row, 0, k) >= 0) throw new IllegalStateException("a state that is there twice"); t.put(row, 0, k, -1, (int) a[0]); }
    if (Run.MACHINE == 2) { long[] x = t.prints(0); for (int i = 0; i < x.length; i++) if (e.state(w.get(i), 0).fingerPrint() != x[i] || !s.tlc.contains(x[i])) throw wrong("a state that TLC does not know\n" + e.state(w.get(i), 0)); }
    t.roots = t.known = w.size(); t.head = t.begun = first; t.pages = q.disk.pages();
    if (r.live != null) { if (Run.MACHINE == 2 && !r.live.same(t.prints(0))) throw wrong("other states than those of the behavior graph"); if (!r.live.take(t, first, t.size)) { if (Run.MACHINE == 2) throw new IllegalStateException("a behavior graph of other states"); return null; } }
    for (long i = 0; i < all; i++) if (q.out() == null) throw new IllegalStateException("the queue has fewer states than it says");
    s.store = t; f.store = t; q.store = t; return t;
  }

  /**
   * Gives everything to TLC: fingerprints, where each state came from, and the states that are still to be done, in order. The records in the
   * file are the same ones, at the same places, as if TLC had written them itself.
   */
  @Override public void leave() throws IOException {
    if (live != null) live.settle();
    if (Run.COUNTS) Run.count(engine.terms.size() + ", " + size + " rows of " + width + " words, " + (size - head) + " of them wait");
    share.last(null); try { give(); } finally { set.store = null; trace.store = null; try { free(); if (live != null) live.late(null); if (crew != null) crew.close(); rows = null; parents = null; if (live == null) { none(engine); if (share.over()) engine.terms.much(); } } finally { queue.left(); } } // once, also if the disk or the memory is full
  }
  /**
   * The first state on the way to an error. TLC only has its fingerprint, and makes all initial states once more to find it, which can take longer than the whole search. The store only has initial states that code has made. That is only done if
   * nobody can notice how often the initial predicate is evaluated, see `Start.of`.
   */
  static final class Beginning { final Tool tool; final long print; final TLCState state; Beginning(Tool t, long p, TLCState s) { tool = t; print = p; state = s; } }
  static volatile Beginning start;
  /**
   * Whether there was no more room, and there can be another store: with rows for the states that wait, and only the fingerprints of those that are done, see `old`. TLC has all states then, and goes on with fingerprints, too, so this takes nothing away. It has to be worth it: the rows of the
   * states that wait may take a quarter of the memory at most, so that there is room for as many again. And to begin takes a while, the longer the more states there are: a store that does few of them is the last one, for example if it is the values that take the memory.
   */
  boolean anew() { return AGAIN && shut && waits * (width + 1) * 8 < share.most() / 4 && (ROWS > 0 || old == null || head - begun >= FEW + old.size() / 32); }
  private static final int FEW = 1000;
  /** Whether it was the memory, and how many states waited then. */ private boolean shut; private long waits; /** `-Dstla.compile.more=false`: no other store after one that was full. */ private static final boolean AGAIN = !"false".equals(System.getProperty("stla.compile.more"));
  /** Whether the search has ended with an error, and TLC has got nothing but the way to it. */
  private boolean over;
  /**
   * After an error nobody goes on, see `Worker.ends`. Then the trace only needs the records of the states on the way to the last one, and for the numbers of states nobody needs the states themselves. So TLC's set, its queue and most of its file stay as
   * they are, and the store stays, too. Whoever asks for more afterwards gets everything, as always.
   */
  void ends() throws IOException {
    if (over) return; if (mine == null || !host.ends() || kin != null) { leave(); return; }
    int n = 0; int[] way = new int[64]; for (int k = mineRow; ; k = parent(k)) { if (n == way.length) way = Arrays.copyOf(way, 2 * n); way[n++] = k; if (k < roots) break; }
    long at = 0; int by = host.myGetId();
    while (n > 0) { int k = way[--n]; boolean had = k < known; if (had) { at = rootAt[k]; by = rootBy[k]; if (k >= stays) continue; } long fp = prints(k, k + 1)[0]; if (!had) { at = k < roots ? host.initial(fp) : host.record(at, by, fp); by = host.myGetId(); } if (k < roots) { TLCState s = state(k, TLCState.INIT_LEVEL, LATER, by); if (s.fingerPrint() == fp) start = new Beginning(engine.tool, fp, s); } }
    mine.uid = at; mine.workerId = (short) by; if (fresh != null) { fresh.uid = host.record(at, by, fresh.fingerPrint()); fresh.workerId = (short) host.myGetId(); }
    if (Run.COUNTS) Run.count(engine.terms.size() + ", " + size + " rows of " + width + " words");
    over = true; if (live == null) table = null; if (crew != null) crew.close(); Run.count("the end: only the way to the error");
  }
  /** For tests, with `-Dstla.compile.proof=true`: at the very end TLC gets all states after all. It has to count as many as it was told, and as many have to wait. */
  private void counted() throws IOException {
    if (!PROOF || !over || live != null) return; long n = distinct(), m = open(); leave(); if (set.tlc.size() != n || queue.tlc.size() != m) throw wrong("after the error there were " + n + " states and " + m + " of them waited, but TLC has " + set.tlc.size() + " and " + queue.tlc.size()); Run.count("the numbers at the end are right");
  }
  /** TLC's queue as it was when the store began: see `DiskStateQueue.pages`; and the first state that waited then. */
  private int[] pages; private int begun;
  /**
   * The first state behind the page that TLC reads now. TLC writes a full page to its disk as soon as another state comes, and there each set that it has kept as it was written becomes a list. So the states of such a page get these forms here, too, before
   * anybody goes on from them. If TLC has come to the end of its page, and there is none on the disk, it goes on with the states that it has.
   */
  private int bound = -1;
  private void turn() {
    if (bound < 0) bound = begun + pages[0]; int most = pages[3];
    while (bound <= head && bound < size) {
      int b = bound, i = b, n = 0; if (ghosts == 0) i = (int) Math.min(size, (long) b + most); else for (; i < size && n < most; i++) if (!ghost(i)) n++;
      // Another state has come behind these before TLC has taken the first one of them.
      if (i < size && (i < roots || parent(i) < b)) {
        for (int k = b, e; k < i; k = e) { e = Math.min(i, (k | PART - 1) + 1); if (k >> BITS >= fat && k >> BITS < thin) continue; pack.forms(rows[k >> BITS], (k & PART - 1) * width, e - k, engine.terms); } bound = i; continue;
      }
      // The first one that comes from a state of this page or a later one: new states stand in the order of those that they come from.
      if (ghosts != 0) { for (i = b; i < size && (i < roots || parent(i) < b); i++) { } bound = i; continue; }
      int lo = Math.max(b, roots), hi = size; while (lo < hi) { int m = lo + hi >>> 1; if (parent(m) < b) lo = m + 1; else hi = m; } bound = lo;
    }
  }
  /** What happens to the pages when TLC adds a state, and when it takes one. */
  /**
   * Writes down which states TLC would have written to its disk, by their places in the trace file: a page goes there as soon as another state comes behind it, if TLC has not taken its first state by then. The first page that counts is the one behind
   * the page that TLC was reading when the store began, which had `read` states then.
   */
  private void pages(long[] at, int read) {
    if (crew != null || tlc2.TLCGlobals.getNumWorkers() > 1) return; int b = begun + read, most = pages[3];
    while (b <= head && b < size) {
      int i = b, n = 0; for (; i < size && n < most; i++) if (!ghost(i)) n++; int last = i - 1; while (last > b && ghost(last)) last--; int next = i; while (next < size && ghost(next)) next++;
      if (next < size && (next < roots || parent(next) < b)) { queue.disk.written.put(at[b], at[last]); b = i; continue; }
      for (i = b; i < size && (i < roots || ghost(i) || parent(i) < b); i++) { } b = i;
    }
  }
  private static void enter(int[] p) { if (p[2] == p[3]) { p[1]++; p[2] = 0; } p[2]++; }
  private static void take(int[] p) { if (p[0] == 0) { if (p[1] > 0) { p[1]--; p[0] = p[3]; } else { p[0] = p[2]; p[2] = 0; } } p[0]--; }
  /** How many states TLC would have now in the page that it reads: it has taken all states before `head`, and after each of them it has added those that come from there. */
  private int divide() {
    if (crew != null) return 0; // with several workers TLC's pages depend on the time, too
    int[] p = pages; int i = roots; long n = 0;
    for (int me = begun; me < head; me++) { if (ghost(me)) continue; take(p); for (; i < size; i++) { int from = parent(i); if (from == -2) continue; if (from != me) break; enter(p); } }
    for (int k = head; k < size; k++) if (!ghost(k)) n++;
    if (p[0] < 0 || p[0] + (long) p[1] * p[3] + p[2] != n) { if (Run.MACHINE == 2) throw wrong("other pages than TLC has: " + Arrays.toString(p) + " for " + n + " states"); return 0; }
    return p[0];
  }
  /**
   * Whoever writes down that a new state was found. When TLC recovers from a checkpoint, it reads the files of its workers one after the other, and stops at the first one that is empty: then it does not know the states in the files behind it
   * (`ConcurrentTLCTrace.elements`), and counts too few. In TLC nearly every worker has found a state soon, but here most of them can stand still for all of the search. So each one without a record gets one of the new states. It could have found it.
   */
  private final java.util.ArrayDeque<Worker> blank = new java.util.ArrayDeque<>(); private final Map<Integer, Integer> others = new HashMap<>();
  private int by(int k) { if (k < known) return rootBy[k]; Integer w = others.isEmpty() ? null : others.get(k); return w == null ? host.myGetId() : w; }
  private long record(long[] at, int k, int from, long fp) throws IOException { Worker w = blank.poll(); if (w == null) return host.record(at[from], by(from), fp); others.put(k, (int) w.myGetId()); return w.record(at[from], by(from), fp); }
  /** So many pieces get their fingerprints at once, some by each of several threads. */
  private static final int MANY = 32;
  /**
   * Nothing here may need more memory than there is: a store often ends because it is full. So the table goes first, nobody looks for a state any more. Then come fingerprints, places in the file and rows piece by piece, and a piece of rows goes as soon as
   * nobody needs it. The states that wait are written to the disk by TLC's queue, so their values must not stay in `Terms` either.
   */
  private void give() throws IOException {
    for (Worker w : queue.workers) if (w != host && w.blank()) blank.add(w);
    table = null; engine.terms.brief(); int me = host.myGetId(); boolean all = live != null || crew != null || Run.MACHINE == 2; long x = 0; int read = pages[0], turn = divide(); // that changes `pages`
    // With a behavior graph, or after several workers, the fingerprints of all states are needed at once. Else those of one piece are enough.
    int a = live != null ? 0 : known; long[] at = Arrays.copyOf(rootAt, size), fp = all ? prints(a, size) : null;
    if (crew != null) { for (int i = known; i < roots; i++) { set.tlc.put(fp[i - a]); at[i] = host.initial(fp[i - a]); } deliver(at, fp, a, me); return; }
    int from0 = head >> BITS; // pieces in front of this one have no state that waits
    for (int lo = known, hi; lo < size; lo = hi) {
      hi = Math.min(size, (lo >> BITS) + MANY << BITS); int b = all ? a : lo; long[] f = all ? fp : prints(lo, hi);
      for (int i = lo; i < hi; i++) { if (i < roots) { set.tlc.put(f[i - b]); at[i] = host.initial(f[i - b]); continue; } int from = parent(i); if (from == -2) continue; set.tlc.put(f[i - b]); at[i] = record(at, i, from, f[i - b]); }
      if (!all) for (int p = lo >> BITS; p < hi >> BITS && p < from0; p++) rows[p] = null;
    }
    if (mine != null) { mine.uid = at[mineRow]; mine.workerId = (short) by(mineRow); } pages(at, read);
    if (fresh != null) { x = fresh.fingerPrint(); set.tlc.put(x); fresh.uid = host.record(mine.uid, mine.workerId, x); fresh.workerId = (short) me; }
    for (int i = head; i < size; i++) { if (!ghost(i)) { queue.tlc.sEnqueue(state(i, at[i], by(i))); if (--turn == 0) queue.disk.turn(); } if ((i & PART - 1) == PART - 1) { if (!all) rows[i >> BITS] = null; engine.terms.forget(); } }
    engine.terms.forget(); if (live == null) return;
    if (fresh != null) { fp = Arrays.copyOf(fp, size + 1); fp[size] = x; }
    live.back(fp); host.places(live.places()); if (mine == null || live.done > mineRow) return;
    // In the middle of a state: TLC gets the next states that were found so far.
    tlc2.util.SetOfStates l = new tlc2.util.SetOfStates(live.places() * 16);
    if (kin != null) for (int i = 0; i < kin.found(); i++) { int k = kin.number[i]; if (k < size) l.put(fp[k], kin.state(i)); else if (counts) l.put(x, fresh); }
    else for (int i = 0; i < live.found(); i++) { int k = live.list[i]; TLCState y = hand == null ? null : hand.state(i, mine); if (k < size) l.put(fp[k], y != null ? y : next(mine, k)); else if (counts) l.put(x, fresh); }
    host.successors(l);
  }

  /** The same after several workers have searched together. A state can stand in front of the one that it comes from, but TLC has to know that one first. And the states that wait are in pieces. */
  private void deliver(long[] at, long[] fp, int a, int me) throws IOException {
    boolean[] there = new boolean[size]; int[] way = new int[64];
    for (int i = roots; i < size; i++) {
      if (there[i] || ghost(i)) continue; int n = 0; for (int k = i; k >= roots && !there[k]; k = parent(k)) { if (n == way.length) way = Arrays.copyOf(way, 2 * n); way[n++] = k; }
      while (n > 0) { int k = way[--n], from = parent(k); set.tlc.put(fp[k - a]); at[k] = record(at, k, from, fp[k - a]); there[k] = true; }
    }
    if (mine != null) { mine.uid = at[mineRow]; mine.workerId = (short) by(mineRow); }
    if (fresh != null) { long x = fresh.fingerPrint(); set.tlc.put(x); fresh.uid = host.record(mine.uid, mine.workerId, x); fresh.workerId = (short) me; }
    deliver(head, stop, deep, at, me); for (long p : crew.all()) deliver(Crew.first(p), Crew.first(p) + Crew.count(p), Crew.level(p), at, me); deliver(tail, size, 0, at, me);
  }
  private void deliver(int from, int to, int level, long[] at, int me) { for (int i = from; i < to; i++) queue.tlc.sEnqueue(state(i, level > 0 ? level : levelOf(i), at[i], by(i))); }

  private Print printer; private long[] printed;
  /** TLC's fingerprint of a row for the code. */
  private long print(long[] w, int p, Pack q) { if (q.keyed) return engine.keys.print(w[p]); long[] u = new long[engine.words + 2]; q.unpack(w, p, u, 1); try { return engine.keys.print(u, q.front); } catch (Terms.Full | Code.Ask e) { q.unpack(w, p, u, 1); return engine.state(u, 0, 1).fingerPrint(); } }
  private long print(long[] w, int p) { if (made.keyed || made.front != null) return print(w, p, made); if (printer == null) { printer = engine.print(); printed = new long[engine.words + 2]; } made.unpack(w, p, printed, 1); return printer.of(printed, 1, engine.kept); }
  /** Those of all rows from `from` on; 0 for the ones that count for nothing. Many of them are made by several threads. */
  private long[] prints(int from) { return prints(from, size); }
  private long[] prints(int from, int to) { int o = Run.doing(Run.PRINTS); try { return prints1(from, to); } finally { Run.doing(o); } }
  private long[] prints1(int from, int to) {
    long[] r = new long[to - from]; int n = r.length, k = n < 20000 ? 1 : Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
    Thread[] t = new Thread[k]; Throwable[] bad = new Throwable[1]; if (pack.fills()) { images(from, r, k); return r; }
    for (int j = 0; j < k; j++) {
      int a = (int) ((long) n * j / k), z = (int) ((long) n * (j + 1) / k); Print p = engine.print(); Keys.Viewed v = pack.front != null ? engine.keys.viewed() : null;
      Runnable x = () -> { long[] w = new long[engine.words + 2]; for (int i = a; i < z; i++) { int q = from + i; if (ghost(q)) continue; if (pack.keyed) { int y = q >> BITS; r[i] = engine.keys.print(rows[y][(q & PART - 1) * (y >= fat && y < thin ? 1 : width)]); continue; } unpack(q, w); r[i] = v != null ? v.of(w) : p.of(w, 1, engine.kept); } };
      if (k == 1) { x.run(); return r; }
      t[j] = new Thread(x, "fingerprints"); t[j].setUncaughtExceptionHandler((q, e) -> bad[0] = e); t[j].start();
    }
    for (Thread x : t) while (x.isAlive()) try { x.join(); } catch (InterruptedException e) { }
    if (bad[0] != null) throw new IllegalStateException("a fingerprint that can't be made", bad[0]);
    return r;
  }
  private static void join(Thread[] t) { for (Thread x : t) while (x != null && x.isAlive()) try { x.join(); } catch (InterruptedException e) { } }
  /** The same up to symmetry. The smallest states are found by one thread, while the others make the fingerprints of those that it has found before. */
  private void images(int from, long[] r, int k) {
    int n = r.length, each = Math.min(n, 1 << 13), w = engine.words; boolean alone = ((Images) pack.front).numbered(); // new values can move those that the others are reading
    long[] a = new long[each * w], b = new long[each * w], u = new long[w + 2]; Keys.Viewed[] v = new Keys.Viewed[k]; for (int j = 0; j < k; j++) v[j] = engine.keys.viewed(); int had = 0, at = 0;
    for (int i = 0; i < n || had > 0; ) {
      Thread[] t = new Thread[k]; int begin = at, many = had; long[] x = a; Throwable[] bad = new Throwable[1];
      for (int j = 0; j < k && many > 0; j++) { int p = (int) ((long) many * j / k), z = (int) ((long) many * (j + 1) / k); Keys.Viewed y = v[j]; Runnable d = () -> { for (int q = p; q < z; q++) if (!ghost(from + begin + q) && r[begin + q] == 0) r[begin + q] = y.of(x, q * w - 1); }; if (k == 1) d.run(); else { t[j] = new Thread(d, "fingerprints"); t[j].setUncaughtExceptionHandler((q, e) -> bad[0] = e); t[j].start(); } }
      if (alone) join(t); int m = 0; for (; m < each && i + m < n; m++) {
        int q = from + i + m; if (ghost(q)) continue; unpack(q, u);
        // Where a variable outside of the view has a say, a thin row has the words of TLC's smallest state already.
        try { if (q >> BITS < fat || q >> BITS >= thin || !((Images) pack.front).exact) engine.keys.least(u, pack.front); System.arraycopy(u, 1, b, m * w, w); } catch (Terms.Full | Code.Ask e) { unpack(q, u); r[i + m] = engine.state(u, 0, 1).fingerPrint(); }
      }
      join(t);
      if (bad[0] != null) throw new IllegalStateException("a fingerprint that can't be made", bad[0]); at = i; had = m; i += m; a = b; b = x;
    }
  }
  /** What TLC's set says about its fingerprints at the end. */
  private long distance(int bits) {
    long[] a = old != null ? old.all() : new long[0], b = prints(old != null ? roots : 0); int n = a.length; a = Arrays.copyOf(a, n + b.length);
    for (int i = 0; i < b.length; i++) if (!ghost((old != null ? roots : 0) + i)) a[n++] = b[i];
    return Table.distance(Arrays.copyOf(a, n), bits);
  }

  // ---------------------------------------------------------------- checks

  private static IllegalStateException wrong(String s) { return new IllegalStateException(s); }
  /** Compares what stands in `out` with the interpreter, with the code of the single actions, and with TLC. */
  private void check(int me, int level, int p, int end) {
    long[] l = out; int n = width; TLCState s = state(me, 0, 0); if (s.getLevel() != level) throw wrong("another level");
    List<V[]> o = new ArrayList<>(); List<long[]> g = new Code.Small();
    if (!Code.run(whole, Arrays.copyOf(now, whole.regs), o, g, engine.terms)) throw wrong("the interpreter asks for\n" + s);
    long[] w = new long[engine.words + 2]; pack.unpack(now, 1, w, 1); int i = 0;
    for (int a = 0; a < engine.codes.length; a++) {
      System.arraycopy(w, 1, engine.regs, 1, engine.words); boolean ok = engine.go(a); run.verify(a, s, w);
      if (p < end && l[p] == -1 - a) {
        if (i >= o.size() || o.get(i) != null || g.get(i)[0] != a || g.get(i)[1] != l[p + 1]) throw wrong("a mark that the interpreter does not make for\n" + s);
        if (ok && l[p + 1] >= Whole.OWN) throw wrong("a mark for an action that does not ask, for\n" + s);
        i++; p += 2; continue;
      }
      if (!ok && engine.gave) { while (p < end && l[p] >= 0 && actions.get((int) l[p]) == a) { p += n + 2; i++; } continue; } // the store has room for more next states than the list of one action
      if (!ok) throw wrong("no mark for an action that asks, for\n" + s);
      for (int q = 2; q < engine.out[0]; q = engine.after(a, q), i++, p += n + 2) {
        TLCState t = engine.state(a, s, q); long[] u = engine.all(t), r = new long[n];
        if (p >= end || l[p] < 0 || action(l[p]) != a || u == null || !pack.pack(u, 1, r, 0) || i >= o.size() || o.get(i) == null) throw wrong("a next state is missing for\n" + s + "\n" + t);
        // A condition of the invariants may only be left out if no word that it reads has another value.
        if (about != null) { long m = masks[(int) l[p]]; for (int b = 0; b < about.length; b++) if (about[b] != null && (m >>> b & 1) == 0) for (int x = about[b].nextSetBit(0); x >= 0; x = about[b].nextSetBit(x + 1)) if (x == 0 || w[x] != u[x]) throw wrong("condition " + b + " of the invariants is left out, but it reads word " + x + ", which has changed, in\n" + t); }
        for (int j = 0; j < engine.words; j++) if (w[1 + j] != u[1 + j] && !changed.get((int) l[p]).get(j)) throw wrong("word " + j + " has changed, but the code does not say so, in\n" + t);
        for (int j = 0; j < n; j++) if (r[j] != l[p + 1 + j] || (j < pack.key || j >= pack.key + pack.moving) && g.get(i)[((V.Int) o.get(i)[j]).r] != r[j]) throw wrong("another row for\n" + t);
        long h = pack.hash(r, 0); if (pack.fills()) engine.keys.check(pack, r, 0); if (h != l[p + 1 + n] || !pack.fills() && g.get(i)[((V.Int) o.get(i)[n]).r] != h) throw wrong("another hash for\n" + t);
        if (print(l, p + 1) != t.fingerPrint()) throw wrong("another fingerprint for\n" + t);
        if (!engine.next(s, engine.actions[a], unpacked(l, p + 1)).toString().equals(t.toString())) throw wrong("another state from the row of\n" + t);
        for (int k = 0; k < 4; k++) if (plain[k] != null) test(k, s, t, l, p + 1);
      }
    }
    if (p != end || i != o.size()) throw wrong("too many next states for\n" + s);
  }
  private long[] unpacked(long[] w, int p) { long[] u = new long[engine.words + 2]; made.unpack(w, p, u, 1); return u; }
  private void test(int k, TLCState s, TLCState t, long[] w, int p) {
    int a = look(k, w, p), b; long[] r = new long[test[k].regs], u = new long[plain[k].regs]; int o = 1, v = 1;
    if (k == STEP || k == IMPLIED) { System.arraycopy(now, 1, r, 1, width); System.arraycopy(unpacked(now, 1), 1, u, 1, engine.words); o += width; v += engine.words; }
    System.arraycopy(w, p, r, o, width); System.arraycopy(unpacked(w, p), 1, u, v, engine.words); if (k == VALID) { r[o + width] = u[v + engine.words] = -1; int e = (int) w[p - 1], some = look(k, w, p, masks[e]); if (some == 1 && !engine.holds(k, s, t)) throw wrong("an invariant that was not looked at does not hold in\n" + t); if (apart) { long x = words[Loop.LENGTH + e]; int c = masks[e] == 0 ? 1 : piece(x, w, p); if (c != 2 && c != some) throw wrong("the code for some of the invariants says " + c + ", and that for all of them " + some + " for\n" + t); } }
    b = Code.run(test[k], r, null, null, engine.terms) ? (int) r[0] : 2; int c = Code.run(plain[k], u, null, null, engine.terms) ? (int) u[0] : 2;
    if (a != b || b != c) throw wrong("test " + k + ": " + a + ", " + b + ", " + c + " for\n" + t);
    if (a != 2 && a != (engine.holds(k, s, t) ? 1 : 0)) throw wrong("test " + k + ": " + a + " for\n" + t);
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
    // The store looks for states, not for fingerprints, see `seen`. Nobody else asks in the middle of a search but operators that talk to the user.
    private void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    public boolean put(long fp) throws IOException { complete(); return tlc.put(fp); }
    public boolean contains(long fp) throws IOException { complete(); return tlc.contains(fp); }
    public void close() { Store s = store; if (s != null) try { s.counted(); } catch (IOException e) { throw new java.io.UncheckedIOException(e); } tlc.close(); }
    public void addThread() throws IOException { tlc.addThread(); }
    public void exit(boolean cleanup) throws IOException { tlc.exit(cleanup); }
    /** Whether the store has found all states itself, or has got them from TLC one by one. */
    boolean exact() { Store s = store; return s != null && s.old == null; }
    /** What TLC's set may still take: it has a quarter of the heap, and each piece of 16 fingerprints is an array of its own. */
    long later() { long n = Runtime.getRuntime().maxMemory() / 4; for (FPSet x : ((MultiFPSet) tlc).getFPSets()) n -= ((MSBDiskFPSet) x).getBucketCapacity() * 9; return Math.max(0, n); }
    public long checkFPs() throws IOException { Store s = store; return s != null ? s.distance(bits) : tlc.checkFPs(); }
    public void beginChkpt() throws IOException { complete(); tlc.beginChkpt(); }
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
    void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    private void way() throws IOException { Store s = store; if (s != null) s.ends(); }
    /** What went through all records of the file. `CheckImpl` does that after the search. */
    @Override public Enumerator elements() throws IOException { complete(); return super.elements(); }
    @Override public TLCStateInfo[] getTrace(TLCState s) throws IOException { way(); return super.getTrace(s); }
    @Override public TLCStateInfo[] getTrace(TLCState from, TLCState to) throws IOException { way(); return super.getTrace(from, to); }
    @Override public void printTrace(TLCState a, TLCState b) throws IOException, WorkerException { way(); super.printTrace(a, b); }
  }

  /**
   * The queue. Whoever stops the workers for good makes the store hand over everything first: TLC may write a checkpoint afterwards, and
   * its queue can't take many states any more after its own `finishAll`, because the thread that writes them to the disk has ended. So that comes last.
   */
  static final class Queue implements IStateQueue {
    final IStateQueue tlc; final DiskStateQueue disk; volatile Store store; private volatile boolean suspended, finished;
    /** Whether the workers shall stop, or wait. */
    boolean wanted() { return suspended || finished; }
    /** Those that search together stop soon. */
    private void call() { Store s = store; Crew c = s == null ? null : s.crew; if (c != null) c.stop(); }
    /** The worker waits between two states as long as somebody wants that. Whoever it is may take everything for TLC meanwhile. */
    private boolean paused;
    synchronized void pause() { paused = true; notifyAll(); while (suspended && !finished) try { wait(); } catch (InterruptedException e) { } paused = false; }
    private Queue(DiskStateQueue q) { tlc = disk = q; }
    static IStateQueue of(IStateQueue q) { return q.getClass() == DiskStateQueue.class ? new Queue((DiskStateQueue) q) : q; }
    public void enqueue(TLCState s) { tlc.enqueue(s); }
    public TLCState dequeue() { return tlc.dequeue(); }
    public void sEnqueue(TLCState s) { Store t = store; if (t == null) { tlc.sEnqueue(s); return; } try { t.append(s); } catch (IOException e) { throw new java.io.UncheckedIOException(e); } }
    public void sEnqueue(TLCState[] s) { tlc.sEnqueue(s); }
    public void sEnqueue(StateVec s) { tlc.sEnqueue(s); }
    /**
     * With several workers, the first one has the store. The others wait in TLC's own queue then, as if somebody had stopped it (`closed`). So whoever wants the workers to stop waits only for the first one meanwhile, also as long
     * as it has no store yet or none any more: it takes its states without waiting, see `sDequeue`. With one worker, `first` is null and nothing is ever closed.
     */
    private volatile Thread first; private volatile boolean closed; /** Somebody stops the workers in TLC's own way. */ private boolean stopping;
    /** All workers, if there are several. */
    final List<Run> runs = new ArrayList<>(); final List<Worker> workers = new ArrayList<>();
    /** Whether the first one may still get a store soon, and whether there will be none any more. As long as there is hope, only that one learns. The others keep the states that they have done for it. */
    volatile boolean hope, over;
    /** Bytes that these states may still take, all together. */
    final java.util.concurrent.atomic.AtomicLong left = new java.util.concurrent.atomic.AtomicLong(Engine.heap() / 16);
    boolean closed() { return closed; }
    /** Whether a state has failed that only one worker had, how long it took, and how many states the others have begun since then: see `Run.others`. */
    volatile boolean failed; volatile long took; private int turns, enough = Integer.MAX_VALUE, waits; private boolean yields; private final Object turned = new Object();
    void turn() { synchronized (turned) { if (++turns >= enough) turned.notifyAll(); } }
    /** Waits for so many states of the others, until a certain time. Not if none of them has anything to do, because there is no state or because all have failed. Who fails first reports it first, as in TLC: those behind wait until it has. `late`: it lets them go first, see `Run.others`. */
    void turns(int n, long end, boolean late, java.util.function.BooleanSupplier over) {
      synchronized (turned) {
        boolean front = waits++ == 0; if (front) { enough = n; yields = late; } else { turned.notifyAll(); if (yields) return; end = System.nanoTime() + 2000000000L; }
        try {
          while (!over.getAsBoolean() && System.nanoTime() < end && !(front && (turns >= n || !late && waits >= tlc2.TLCGlobals.getNumWorkers() || disk.idle(waits)))) turned.wait(1);
        } catch (InterruptedException e) { }
      }
    }
    /** The next state out of TLC's queue, for the store. Nobody else takes any at that time. */
    TLCState out() { synchronized (tlc) { return tlc.dequeue(); } }
    /** Before the workers begin: the first one shall begin alone. */
    void begin(Thread w) { first = w; closed = true; disk.stopAll(); }
    /**
     * Whether somebody may hold a state now whose next states have too many steps for TLC's disk (see `DEEP`): each state is counted here before it waits. The others do not stop at once. One of them can be in the middle of a state with many next
     * states, and if nobody takes any of these meanwhile, they fill a page that would never get full in TLC.
     */
    boolean deep() { for (Worker w : workers) if (w.getMaxLevel() > DEEP) return true; return false; }
    /** The first worker wants to go on alone, between two states. False if somebody else wants the workers to stop now, or if the states are too deep for that. */
    boolean close(Thread w) {
      synchronized (this) { if (stopping || suspended || finished) return false; first = w; closed = true; }
      if (disk.stopOthers(this::deep)) return true;
      synchronized (this) { closed = false; notifyAll(); } return false;
    }
    /** All workers go on. */
    synchronized void open() { while (suspended && !finished) pause(); closed = false; notifyAll(); disk.resumeAll(); }
    /** The same in the middle of a state, after an error. If somebody wants the workers to stop now, that goes on in TLC's way, which waits for the end of the state. */
    synchronized void release() { closed = false; notifyAll(); if (!suspended) disk.resumeAll(); }
    public TLCState sDequeue() {
      if (first != null && Thread.currentThread() != first) return tlc.sDequeue();
      Store t = store; TLCState s = t == null ? null : t.take(); if (s != null) return s;
      if (closed) {
        synchronized (this) { if (suspended && !finished) pause(); }
        if (!finished) { s = out(); if (s != null) return s; }
        open(); // there is nothing left, so the search ends as soon as all of them wait
      }
      return tlc.sDequeue();
    }
    public TLCState sPeek() { return tlc.sPeek(); }
    public TLCState[] sDequeue(int n) { return tlc.sDequeue(n); }
    public void finishAll() {
      Store s;
      // As long as there is a store, only the worker ends TLC's queue: when it sees `finished`, or itself with the last state. See `left`.
      synchronized (this) { finished = true; notifyAll(); call(); s = store; if (s != null && Thread.currentThread() != s.host && (closed || first == null)) return; }
      // In the middle of a state more states may come, so TLC gets everything then, too.
      try { if (s != null && !s.over && (s.open() > 0 || s.mine != null)) s.leave(); } catch (IOException e) { throw new java.io.UncheckedIOException(e); } finally { tlc.finishAll(); }
    }
    /** The store has given everything to TLC. */
    private void left() { boolean f; synchronized (this) { store = null; f = finished; notifyAll(); } if (f) tlc.finishAll(); }
    private void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    public boolean suspendAll() {
      // As long as there is a store, its worker stops between two states of it, and not in TLC's queue.
      synchronized (this) { suspended = true; call(); while ((store != null || closed) && !paused && !finished) try { wait(); } catch (InterruptedException e) { } if (store != null || closed) return !finished; stopping = true; }
      boolean r = tlc.suspendAll(); if (!r) synchronized (this) { stopping = false; } return r;
    }
    public void resumeAll() { synchronized (this) { suspended = stopping = false; notifyAll(); if (closed) return; } tlc.resumeAll(); }
    public void resumeAllStuck() { tlc.resumeAllStuck(); }
    public long size() { Store s = store; return s != null ? s.open() : tlc.size(); }
    public boolean isEmpty() { return size() < 1; }
    public void beginChkpt() throws IOException { complete(); tlc.beginChkpt(); }
    public void commitChkpt() throws IOException { tlc.commitChkpt(); }
    public void recover() throws IOException { tlc.recover(); }
    public void delete() throws IOException { ((DiskStateQueue) tlc).delete(); }
  }
}
