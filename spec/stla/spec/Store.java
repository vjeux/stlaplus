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
 * queue and the trace that it sees are the classes at the end of this file. Whoever needs TLC's own files, for a trace or a checkpoint, makes
 * the store hand over everything first. This can happen at any time, also in the middle of a state. Then TLC goes on alone, as if there had
 * never been a store. So errors, traces and checkpoints are always TLC's, and nothing is evaluated twice.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: next states are made for up to 64 states ahead, their places in the table are fetched together, and a state is compared as a whole.
 */
final class Store implements States {
  private static final int BITS = 14, PART = 1 << BITS;
  /** For tests: leaves the store after so many states; TLC does every n-th state; everything is handed over when TLC has found the n-th new state,
   *  before it goes on; the first layout is too narrow. */
  static final int LEAVE = Integer.getInteger("stla.compile.leave", 0);
  private static final int EVERY = Integer.getInteger("stla.compile.every", 0), HAND = Integer.getInteger("stla.compile.hand", 0), NARROW = Integer.getInteger("stla.compile.narrow", 0);
  static final boolean TEST = LEAVE > 0 || HAND > 0;
  private int turn, hands;
  /** TLC can't write states with a higher level to its queue on disk, and says so when it does. So from here on it goes on alone. */
  private static final int DEEP = Short.MAX_VALUE - 1;

  private final Run run; private final Engine engine; private final Worker host; private final Set set; private final Queue queue; private final Trace trace;

  // ---------------------------------------------------------------- rows

  private Pack pack; /** All words of a row, and those that are compared: see {@link Pack}. */ private int width, compared;
  private long[][] rows = new long[16][]; private int parts;
  /** For each row the one that it came from; -1 for those that came from TLC, -2 for a state that TLC had found before and that is done. */
  private int[][] parents = new int[16][];
  /** For the rows from TLC, the first `roots` ones: where they stand in its files. */
  private long[] rootAt = new long[64]; private int[] rootBy = new int[64]; private int roots;
  /** So many of these are in TLC's files and in its set. The others are initial states that only the store knows. */
  private int known;
  /** Rows that are done or in work, all rows, and those among them that count for nothing. */
  private volatile int head, size, ghosts; private int behind;
  /** Levels as pairs: the first row, and the level of all from there on. */
  private int[] levels = new int[16]; private int steps, step;
  /** Places with 32 bits of the hash and the number of a row, from 1; 0 for an empty one. */
  private long[] table = new long[1 << 12]; private int shift = 64 - 12;
  /** Words that may still be used. */
  private long left;
  /** Fingerprints of all states that TLC had found, if not all of them have a row. */
  private Table old;

  /** Temporal properties, and what their predicates say; null if there are none. */
  private final Live live; private final Tests said;
  /** With a view or symmetry, the next states of the present state as TLC has them at hand; else null. */
  private final Kin kin;

  private Store(Run r, Engine e, Worker h, Set s, Queue q, Trace t, long bytes) { live = r.live; said = live == null ? null : new Tests(live, e); kin = live != null && live.keyed ? new Kin(this) : null; run = r; engine = e; host = h; set = s; queue = q; trace = t; left = bytes / 8 - table.length; }

  long distinct() { return (old != null ? old.size() + size - roots : size) - ghosts + (fresh != null ? 1 : 0); }
  long open() { return Math.max(0, size - head - (ghosts - behind)); }
  /** Whether it had to end for want of memory. */
  boolean full;
  /** False as soon as everything was handed over. */
  boolean used() { return trace.store == this; }

  /** The number of a row that is there, or -1. */
  private int find(long[] w, int at, long h) {
    long[] t = table; int m = t.length - 1, n = width, c = compared; long x;
    for (int q = (int) (h >>> shift); (x = t[q]) != 0; q = q + 1 & m) if ((x ^ h) >>> 32 == 0) {
      int k = (int) x - 1; long[] r = rows[k >> BITS]; int j = (k & PART - 1) * n, i = 0;
      while (i < c && r[j + i] == w[at + i]) i++;
      if (i == c) return k;
    }
    return -1;
  }
  private static void enter(long[] t, int shift, long x) { int m = t.length - 1, q = (int) (x >>> shift); while (t[q] != 0) q = q + 1 & m; t[q] = x; }
  /** Adds a row that is not there. There has to be room for it. */
  private void put(long[] w, int at, long h, int parent, int level) {
    int k = size, p = k >> BITS, i = k & PART - 1, n = width; long[] r = rows[p];
    for (int j = 0, o = i * n; j < n; j++) r[o + j] = w[at + j];
    parents[p][i] = parent; enter(table, shift, h & 0xffffffff00000000L | k + 1);
    if (steps == 0 || levels[steps - 1] != level) { if (steps + 2 > levels.length) levels = Arrays.copyOf(levels, steps * 2); levels[steps++] = k; levels[steps++] = level; }
    if (parent == -2) ghosts++;
    size = k + 1;
  }
  /** Makes room for `n` more rows; false if there is none. */
  private boolean room(int n) { return !(full |= !space(n)); }
  private boolean space(int n) {
    if ((long) size + n > 1 << 30) return false;
    try {
      while ((long) parts << BITS < (long) size + n) {
        // Also for the places in the file that `leave` needs.
        long need = (long) PART * width + PART * 5L / 2; if (left < need) return false;
        if (parts == rows.length) { long[][] a = Arrays.copyOf(rows, parts * 2); int[][] b = Arrays.copyOf(parents, parts * 2); rows = a; parents = b; }
        long[] a = new long[PART * width]; int[] b = new int[PART]; rows[parts] = a; parents[parts++] = b; left -= need;
      }
      while (((long) size + n) * 2 > table.length) {
        long need = table.length * 2L; if (left < need || need > 1 << 30) return false;
        long[] t = new long[(int) need]; for (long x : table) if (x != 0) enter(t, shift - 1, x);
        left += table.length - need; table = t; shift--;
      }
    } catch (OutOfMemoryError e) { return false; }
    return true;
  }
  /** The level of a row that is not in front of the last one that was asked for. */
  private int level(int k) { while (step + 2 < steps && levels[step + 2] <= k) step += 2; return levels[step + 1]; }
  private boolean ghost(int k) { return parents[k >> BITS][k & PART - 1] == -2; }

  // ---------------------------------------------------------------- code

  /** The code for the layout `made`, and the action of each of its next states. */
  private Pack made; private Mach mach; private Code whole; private long code; private final List<Integer> actions = new ArrayList<>();
  /** The row of the state is in `regs` from 1 on. In `out` stand the next states from 2 to out[0]: a number, the row, its hash. Or a mark: -1 -
   *  the number of an action that asks, and why. */
  private long[] regs, out = new long[4096];
  /** The row of the state that is in work, for the code. */
  private long[] now;
  /** Tests: constraints on the next state, constraints on the step, implied actions, invariants. */
  private static final int STATE = 0, STEP = 1, IMPLIED = 2, VALID = 3;
  private final Code[] plain = new Code[4], test = new Code[4]; private final long[] testAt = new long[4]; private final int[] testSize = new int[4]; private long[] tregs; private final long[] none = new long[2];
  /** The code of the single actions that belongs to `plain`. */
  private Code[] codes;
  /** Whether the first test never asks. Then it holds for each state that is there. */
  private boolean sure;

  private void free() { if (said != null) said.free(); if (code != 0) Machine.free(code, mach.n); code = 0; for (int i = 0; i < 4; i++) { if (testAt[i] != 0) Machine.free(testAt[i], testSize[i]); testAt[i] = 0; } }
  /** Makes the code for the present layout; false if that is not possible. */
  private boolean make() { int o = Run.doing(Run.MAKING); try { return make1(); } finally { Run.doing(o); } }
  private boolean make1() {
    free();
    try {
      if (engine.codes == null) { engine.compile(); if (Run.MACHINE == 2 && !engine.machine()) return false; }
      if (codes != engine.codes) { codes = engine.codes; System.arraycopy(engine.tests(), 0, plain, 0, 4); }
      actions.clear(); whole = Whole.next(engine.codes, engine.shapes, pack, engine.kept, actions); mach = new Mach(whole, false); code = Machine.code(mach.code()); if (code == 0) return false;
      int most = 2 * width + 1;
      for (int i = 0; i < 4; i++) if (plain[i] != null) { test[i] = Whole.test(plain[i], pack, i == STEP || i == IMPLIED ? 2 : 1); Mach m = new Mach(test[i], false); testSize[i] = m.n; testAt[i] = Machine.code(m.code()); if (testAt[i] == 0) return false; most = Math.max(most, test[i].slots); }
      regs = new long[Math.max(mach.slots, whole.inputs)]; now = new long[width + 1]; tregs = new long[most]; sure = test[STATE] == null || !Code.asks(test[STATE].all);
      before = (test[STATE] != null || test[STEP] != null) && (!sure || test[STEP] != null && Code.asks(test[STEP].all) || test[IMPLIED] != null || test[VALID] != null);
      if (said != null && !said.make(pack)) return false;
    } catch (Code.TooLong | StackOverflowError | Terms.Full e) { return false; } catch (OutOfMemoryError e) { made = null; whole = null; mach = null; engine.drop(); return false; }
    made = pack; lists = 0; return true;
  }
  /**
   * Next states are made for some states ahead, because most of the time goes into waiting for memory, and the processor can wait for many places at
   * once. This changes nothing: they depend on the row of their state alone, and are looked at one after the other. Those of row `ahead` + i, for i
   * below `lists`, stand in `out` from `at[i]` to `at[i + 1]`.
   */
  private static final int AHEAD = Integer.getInteger("stla.compile.ahead", 64); private final int[] at = new int[AHEAD + 1]; private int ahead, lists; private int touched;
  private void expand(int me, int count) { int o = Run.doing(Run.CODE); try { expand1(me, count); } finally { Run.doing(o); } }
  private void expand1(int me, int count) {
    engine.terms.again();
    int n = width; out[0] = 2;
    for (int i = 0; i < count; ) {
      if (out.length < out[0] + mach.most) { if (i > 0 && out.length * 2L > Engine.WORDS) { count = i; break; } out = Arrays.copyOf(out, Math.max(out.length * 2, (int) out[0] + mach.most)); }
      out[1] = out.length - mach.most; at[i] = (int) out[0];
      long[] r = rows[me + i >> BITS]; for (int j = 0, o = (me + i & PART - 1) * n; j < n; j++) regs[1 + j] = r[o + j];
      int k; try { k = Machine.go(code, regs, out, engine.terms, whole); } catch (Terms.Full e) { out[0] = 2; count = 0; break; } if (k == 1) { i++; continue; }
      if (k != 2) throw new IllegalStateException("the code for a whole state asks");
      // Too many for the lists: fewer states ahead. If those of one state are too many, TLC does it, one after the other.
      if (out.length * 2L > Engine.WORDS) { out[0] = i > 0 ? out[0] : 2; count = i; break; }
      out = Arrays.copyOf(out, out.length * 2);
    }
    int end = (int) out[0], x = 0; long[] l = out, h = table; ahead = me; lists = count; at[count] = end;
    for (int p = 2; p < end; ) if (l[p] < 0) p += 2; else { x ^= (int) h[(int) (l[p + n + 1] >>> shift)]; p += n + 2; }
    for (int p = 2; p < end; ) if (l[p] < 0) p += 2; else { long y = l[p + n + 1], e = h[(int) (y >>> shift)]; if (e != 0 && (e ^ y) >>> 32 == 0) { int k = (int) e - 1; x ^= (int) rows[k >> BITS][(k & PART - 1) * n]; } p += n + 2; }
    touched = x;
  }
  /** What a test says about the row at `p`: 1, 0, or 2 if TLC has to look itself. */
  private int look(int i, long[] w, int p) {
    long[] t = tregs; int o = 1, n = made.total;
    if (i == STEP || i == IMPLIED) { for (int j = 1; j <= n; j++) t[j] = now[j]; o += n; }
    for (int j = 0; j < n; j++) t[o + j] = w[p + j];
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
      int a = actions.get((int) l[p]), q = p; boolean clear = true;
      for (; q < end && l[q] >= 0 && actions.get((int) l[q]) == a; q += n + 2) if (clear) {
        int in = test[STATE] == null ? 1 : look(STATE, l, q + 1); if (in == 1 && test[STEP] != null) in = look(STEP, l, q + 1);
        if (in == 0 && (test[IMPLIED] != null && look(IMPLIED, l, q + 1) != 1 || test[VALID] != null && look(VALID, l, q + 1) != 1)) in = 2;
        if (in == 2) clear = false; else told[q - from] = (byte) in;
      }
      if (!clear) for (int k = p; k < q; k += n + 2) told[k - from] = 3;
      p = q;
    }
  }
  /** Whether TLC does the whole action of the entry at `p`. */
  private boolean whole(int p) { return out[p] < 0 || before && told[p - toldAt] == 3; }
  /** The next entry behind the one at `p`; behind all of its action, if TLC does that. */
  private int behind(int p, int end) { long[] l = out; if (l[p] < 0) return p + 2; int n = made.total + 2, q = p + n; if (whole(p)) { int a = actions.get((int) l[p]); while (q < end && l[q] >= 0 && actions.get((int) l[q]) == a) q += n; } return q; }

  /** States that the code has done of the present one: how many there were, and how many of them were new. */
  private int generated, unseen;
  /**
   * Does one next state as far as the code can say. `w` has its row for the code at `p`, `r` the one for the table at `q`, `h` is the hash.
   * The answer is 0 if it is done, 1 if TLC has to do it, and 2 if it is new and only the invariants and implied actions are left for TLC. If there is no room for
   * another row, it is 1, and nothing has happened.
   */
  private int one(long[] w, int p, long[] r, int q, long h, int me, int level) {
    if (((size >> BITS) >= parts || (size + 1) * 2L > table.length) && !room(1)) return 1;
    int k = find(r, q, h), in = 1;
    if (before) in = told[p - 1 - toldAt];
    else {
      if (test[STATE] != null && !(k >= 0 && sure && !made.keyed)) in = look(STATE, w, p);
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
    if (fresh != null) { leave(); return; } // after an error
    int count = 0; mine = null;
    while (head < size) {
      if (queue.suspended) { queue.pause(); if (!used()) return; } // somebody has taken everything for TLC meanwhile
      int me = head;
      if (old != null && ghost(me)) { behind++; head = me + 1; continue; }
      int level = level(me);
      alone = EVERY > 0 && ++turn % EVERY == 0;
      if (made != pack) if (lessons > 0) { lessons--; alone = true; } else if (!make()) { full = true; leave(); return; } // there is no other try
      if (engine.terms.full) { full = true; leave(); return; }
      if (queue.finished || level >= DEEP || LEAVE > 0 && ++count > LEAVE) { leave(); return; }
      int n = width, p = 0, end = 0;
      if (!alone) {
        if (me - ahead >= lists) { expand(me, Math.min(AHEAD, size - me)); if (engine.terms.full) continue; if (lists == 0) alone = true; }
      }
      if (!alone) {
        long[] part = rows[me >> BITS]; for (int j = 0, o = (me & PART - 1) * n; j < n; j++) now[1 + j] = part[o + j];
        p = at[me - ahead]; end = at[me - ahead + 1];
      }
      long[] l = out;
      if (Run.MACHINE == 2 && !alone) check(me, level, p, end);
      if (!alone) tell(p, end);
      head = me + 1; generated = unseen = 0; if (live != null) { live.begin(); refused = false; if (kin != null) { kin.begin(); from = null; } }
      while (p < end && !whole(p) && one(l, p + 1, l, p + 1, l[p + n + 1], me, level) == 0) p += n + 2;
      if (p < end || alone || generated == 0 && host.checksDeadlock() || live != null && (refused = !live(me, null))) {
        long at = me < known ? rootAt[me] : LATER; int by = me < known ? rootBy[me] : host.myGetId();
        mine = state(me, at, by); mineRow = me; mineLevel = level; place = p; last = end; given = true; Run.byTlc++; return;
      }
      host.done(generated, unseen, unseen > 0 ? level + 1 : 0); Run.byCode++;
      if (Run.PEEK > 0) { host.peek(); if (!used()) return; }
    }
  }

  // ---------------------------------------------------------------- temporal properties

  /** All next states of a state have been found: it goes into the behavior graph. False if TLC has to do that. */
  private boolean live(int me, TLCState s) { return kin != null ? alike(me, s) : live.add(me) && said.tell(this, me, s) && live.added(me); }
  /** TLC puts a next state into its set: the one with the number `k`. Its row with the layout `q` stands in `w` from `p` on. `s`: the state itself, if TLC has it. */
  private void saw(int k, long[] w, int p, Pack q, TLCState s) { live.saw(k); if (kin != null) kin.add(k, w, p, q, s); }
  /** The same with a view or symmetry: see {@link Alike}. */
  private boolean alike(int me, TLCState s) {
    if (live.stopped()) return false;
    kin.close(me, rows[me >> BITS], (me & PART - 1) * width, pack); int n = kin.n; long[] fp = new long[n]; for (int i = 0; i < n; i++) { int k = kin.number[i]; fp[i] = engine.keys.print(rows[k >> BITS][(k & PART - 1) * width]); }
    Alike.Near x = said.near(this, me, s, kin, Live.order(fp, n, kin.own(), live.places())); if (x == null) return false;
    return live.add(me, x, live.source(engine.tool, w -> w instanceof Integer ? kin.state((Integer) w) : (TLCState) w), Live.grown(n, kin.own(), live.places()));
  }
  /** The state that the ones in `kin` come from, as an object. */
  private TLCState from;
  /** A next state of the present state from its row. */
  TLCState next(Pack q, long[] w, int p) { if (from == null) from = mine != null ? mine : state(head - 1); long[] u = new long[engine.words + 2]; q.unpack(w, p, u, 1); return engine.next(from, null, u); }
  /** The number of a state that TLC has made, or -1. With a view or symmetry, that of the one that stands for it. */
  @Override public int number(TLCState s) { s.fingerPrint(); long[] w = engine.all(s); if (w == null) return -1; long[] r = new long[width]; if (pack.keyed) r[0] = w[engine.words + 1]; else if (!pack.fits(w, 1) || !pack.pack(w, 1, r, 0)) return -1; return find(r, 0, pack.hash(r, 0)); }
  /** TLC's worker has found all next states of its state. False if it also has to put the state into the graph; then it has all states again. */
  boolean lived() throws IOException { if (!refused && live(mineRow, mine)) return true; leave(); return false; }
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
  /** States that TLC does before the code is made again. Changes come one soon after the other, and each time everything has to be made again. */
  private int lessons;
  private void learn() { lessons = Math.min(size, Math.max(20, whole == null ? 100 : whole.size / 200)); }
  /** The state that TLC has to do, once. */
  private TLCState take() { if (!given) return null; given = false; return mine; }
  /** TLC's worker does what is left of its state. False if that is none of the store. */
  boolean next(Tool tool, Worker to, TLCState s) {
    if (s != mine) return false;
    if (alone) { tool.getNextStates(to, s); rest = null; return true; }
    to.some(generated, unseen, mineLevel + 1);
    long[] l = out, w = new long[engine.words + 2]; int end = last; Pack q = made; tlc2.tool.Action[] a = tool.getActions(); rest = null;
    while (place < end && rest == null) {
      int p = place;
      if (whole(p)) { place = behind(p, end); tool.getNextStates(to, s, a[l[p] < 0 ? (int) (-1 - l[p]) : actions.get((int) l[p])]); continue; }
      place += q.total + 2; int k = 1, i = actions.get((int) l[p]); long[] r = l; int o = p + 1; long h = l[p + q.total + 1];
      if (used()) {
        if (pack != q) { q.unpack(l, p + 1, w, 1); r = new long[width]; o = 0; pack.pack(w, 1, r, 0); h = pack.hash(r, 0); }
        generated = unseen = 0;
        if (room(1)) k = one(l, p + 1, r, o, h, mineRow, mineLevel); else try { leave(); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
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
  /** When the forms change in the middle of a state: what was left of it, as states; null for an action that TLC does; and the actions. */
  private List<TLCState> rest; private List<Integer> restOf;
  /** TLC asks whether it has seen a state. `fp` is its fingerprint. */
  boolean seen(long fp, TLCState s) throws IOException {
    if (fresh != null || mine == null) throw new IllegalStateException("a state that nobody has asked for");
    long[] w = engine.all(s);
    if (w == null && reform(s)) w = engine.all(s);
    if (w == null || !pack.fits(w, 1) && !widen(w) || !room(1)) { leave(); return set.tlc.put(fp); }
    if (Run.MACHINE == 2 && (pack.keyed ? engine.keys.print(w[engine.words + 1]) : engine.print().of(w, 1, engine.kept)) != fp) throw wrong("another fingerprint from the words of\n" + s);
    long[] r = new long[width]; pack.pack(w, 1, r, 0); long h = pack.hash(r, 0);
    int k = find(r, 0, h); if (k >= 0) { if (live != null) saw(k, r, 0, pack, s); return true; }
    if (old != null && old.contains(fp)) { put(r, 0, h, -2, mineLevel + 1); return true; }
    if (live != null) saw(size, r, 0, pack, s); // it will get this number
    fresh = s; counts = false; freshRow = r; freshHash = h; fresh.uid = LATER; return false;
  }
  /** TLC would write into its file now that `s` comes from the state that it does. */
  void wrote(TLCState s) throws IOException {
    if (s != fresh) throw new IllegalStateException("a new state that nobody has looked for");
    if (HAND > 0 && ++hands % HAND == 0) leave();
  }
  /** TLC puts it into the queue. */
  private void append(TLCState s) throws IOException {
    if (s != fresh) throw new IllegalStateException("a state in the queue that nobody has found");
    if (!room(1)) { leave(); queue.tlc.sEnqueue(s); return; }
    fresh = null; put(freshRow, 0, freshHash, mineRow, mineLevel + 1);
  }

  /** Gives all rows a layout in which `w` has a place. The code comes later: what it has written stays as it is. */
  private boolean widen(long[] w) { int o = Run.doing(Run.MOVING); try { return widen1(w); } finally { Run.doing(o); } }
  private boolean widen1(long[] w) {
    if (dear()) return false;
    Pack p = pack.with(w, 1), q = pack; long need = (long) parts * PART * (p.total - q.total) + table.length; if (left < need) { full = true; return false; }
    try {
      long[][] a = new long[rows.length][]; for (int i = 0; i < parts; i++) a[i] = new long[PART * p.total];
      long[] t = new long[table.length], u = new long[engine.words + 2]; full = false;
      for (int k = 0; k < size; k++) { long[] r = a[k >> BITS]; int i = k & PART - 1; q.unpack(rows[k >> BITS], i * q.total, u, 1); if (!p.pack(u, 1, r, i * p.total)) throw new IllegalStateException("a row without a place in a wider layout"); enter(t, shift, p.hash(r, i * p.total) & 0xffffffff00000000L | k + 1); }
      rows = a; table = t; pack = p; width = p.total; compared = p.width; left -= need - table.length; learn(); return true;
    } catch (OutOfMemoryError e) { full = true; return false; }
  }

  /** How many words of rows were written again, for wider layouts and for new forms. */
  private long moved;
  /** Whether writing them all once more would take most of the time. Then the states go back to TLC. */
  private boolean dear() { long n = (long) size * engine.words; return (moved += n) > 4 * (n + 5000000); }
  /** Gives all rows forms that have room for `s`, too. False if that is not possible; then nothing has changed. */
  private boolean reform(TLCState s) { int o = Run.doing(Run.MOVING); try { return reform1(s); } catch (Terms.Full | Code.Ask e) { return false; } finally { Run.doing(o); } }
  private boolean reform1(TLCState s) {
    // All rows are written again each time. When that has taken much of the time, a value that still changes its form becomes a number.
    long n = (long) size * engine.words; Shape[] to = engine.wider(s, moved + n > n + 5000000); if (to == null) return false;
    Fit f = Fit.of(engine.old, to, engine.kept, true); if (f == null) return false;
    if (dear()) return false;
    long[] u = new long[engine.words + 2], w = new long[f.words + 2]; int[] at = {1}; Pack.Seen seen = new Pack.Seen(f.words); Pack q = pack;
    for (int i = 0; i < to.length; i++) if (!to[i].write(Engine.value(s, i), w, at, engine.kept)) return false;
    seen.add(w, 1);
    for (int k = 0; k < size; k++) { q.unpack(rows[k >> BITS], (k & PART - 1) * q.total, u, 1); if (!f.of(u, 1, w, 1)) return false; seen.add(w, 1); }
    Pack p = Pack.of(to, seen, q.keyed); long need = (long) parts * PART * (p.total - q.total) + table.length; if (left < need) { full = true; return false; }
    try {
      long[][] a = new long[rows.length][]; for (int i = 0; i < parts; i++) a[i] = new long[PART * p.total];
      long[] t = new long[table.length];
      for (int k = 0; k < size; k++) { long[] r = a[k >> BITS]; int i = k & PART - 1; q.unpack(rows[k >> BITS], i * q.total, u, 1); f.of(u, 1, w, 1); w[f.words + 1] = u[engine.words + 1]; if (!p.pack(w, 1, r, i * p.total)) throw wrong("a row without a place in other forms"); enter(t, shift, p.hash(r, i * p.total) & 0xffffffff00000000L | k + 1); }
      List<TLCState> l = new ArrayList<>(); List<Integer> of = new ArrayList<>();
      if (!alone && rest == null) for (int i = place, end = last; i < end; ) if (whole(i)) { l.add(null); of.add(out[i] < 0 ? (int) (-1 - out[i]) : actions.get((int) out[i])); i = behind(i, end); } else { made.unpack(out, i + 1, u, 1); int x = actions.get((int) out[i]); l.add(engine.next(mine, engine.actions[x], u)); of.add(x); i += made.total + 2; }
      if (rest == null) { rest = l; restOf = of; }
      if (kin != null) kin.read(); engine.take(to); rows = a; table = t; pack = p; width = p.total; compared = p.width; left -= need - table.length; printer = null; free(); made = null; learn(); return true;
    } catch (OutOfMemoryError e) { return false; }
  }

  // ---------------------------------------------------------------- from TLC and back

  private int parent(int k) { return parents[k >> BITS][k & PART - 1]; }
  private TLCState state(int k, long at, int by) { long[] w = new long[engine.words + 2]; pack.unpack(rows[k >> BITS], (k & PART - 1) * width, w, 1); w[0] = levelOf(k); TLCState s = engine.state(w, 0); s.uid = at; s.workerId = (short) by; return s; }
  private int levelOf(int k) { int i = 0; for (int j = steps - 2, lo = 0; lo <= j; ) { int m = (lo + j) / 4 * 2; if (levels[m] <= k) { i = m; lo = m + 2; } else j = m - 2; } return levels[i + 1]; }

  /** Takes over what TLC has. Null if it can't: then TLC still has everything, in the same order. `done` has the states that are not in the queue
   *  any more, or is null if nobody knows them. */
  static Store enter(Run r, Engine e, Worker h, Set s, Queue q, Trace f, List<TLCState> done) throws IOException {
    // Whoever wants to stop the workers waits here until the store has all states or none.
    synchronized (q) { return begin(r, e, h, s, q, f, done); }
  }
  /**
   * All initial states, as the code has made them: they do not go through TLC's queue, set and file first. TLC has made the first ones itself, and these are there already. Null if there can't be a store; then nothing
   * has changed.
   */
  static Store first(Run r, Engine e, Worker h, Set s, Queue q, Trace f, Start x) {
    synchronized (q) {
      int n = x.size(), k = x.known(); if (q.wanted() || q.tlc.size() != k || s.tlc.size() != k || e.terms.full) return null;
      if (e.codes == null) { e.compile(); if (!e.helps() || Run.MACHINE == 2 && !e.machine()) return null; }
      Store t = new Store(r, e, h, s, q, f, Runtime.getRuntime().maxMemory() / 4);
      t.pack = x.pack(); t.width = t.pack.total; t.compared = t.pack.width; t.rows = x.rows(); t.table = x.table(); t.shift = x.shift(); t.parts = n + PART - 1 >> BITS;
      t.left -= t.table.length + (long) t.parts * (PART * (long) t.width + PART * 5L / 2); if (t.left < 0) return null;
      t.parents = new int[t.rows.length][]; for (int i = 0; i < t.parts; i++) { t.parents[i] = new int[PART]; Arrays.fill(t.parents[i], -1); }
      t.levels[0] = 0; t.levels[1] = TLCState.INIT_LEVEL; t.steps = 2; t.roots = t.size = n; t.known = k; t.rootAt = new long[k]; t.rootBy = new int[k];
      t.pages = q.disk.pages(); for (int i = k; i < n; i++) enter(t.pages);
      if (r.live != null) { if (r.live.inits() != k || !t.make() || !t.said.first(t, k, n)) { t.free(); r.live.forget(k); return null; } r.live.begun(n); if (!r.live.take(t, 0, n)) throw wrong("a behavior graph of other states"); }
      for (int i = 0; i < k; i++) { TLCState y = q.tlc.sDequeue(); t.rootAt[i] = y.uid; t.rootBy[i] = y.workerId; }
      s.store = t; f.store = t; q.store = t; return t;
    }
  }
  private static Store begin(Run r, Engine e, Worker h, Set s, Queue q, Trace f, List<TLCState> done) throws IOException {
    if (!e.ready()) throw new IllegalStateException("no code for these forms");
    long all = q.tlc.size(); if (q.wanted() || all == 0 || all > 1 << 28) return null;
    // States that wait can have other forms than those that were learnt from. As long as it is not certain that there will be a store, they stay where they are: see `DiskStateQueue.each`.
    boolean[] other = {false}; if (done != null) for (TLCState x : done) other[0] |= e.widen(x);
    // If a page can't be read, TLC goes on alone, and says so when it comes to that page.
    long[] seenAll = {0}; try { q.disk.each(x -> { seenAll[0]++; other[0] |= e.widen(x); }); } catch (IOException y) { r.full = true; return null; } if (seenAll[0] != all) throw new IllegalStateException("the queue has another number of states than it says");
    if (other[0]) { e.compile(); if (!e.helps() || !e.machine()) return null; }
    for (Shape x : e.shapes) if (x.holds()) return null;
    long most = Runtime.getRuntime().maxMemory() / 4;
    // All that is needed on the way, before the first state leaves TLC's queue: the words of each state twice, its place in the table and in the file, and the table with
    // the fingerprints of the others.
    if (s.tlc.size() * 32 + (all + (done == null ? 0 : done.size())) * (80 + 16L * e.words) > most / 2) { r.full = true; return null; }
    Store t = new Store(r, e, h, s, q, f, most);
    int n = e.words + 1; List<long[]> w = new ArrayList<>(); Pack.Seen seen = new Pack.Seen(e.words); // the words of the states, and their levels in front of them
    if (done != null && done.size() + all == s.tlc.size()) for (TLCState x : done) { long[] a = e.all(x); if (a == null) break; a[0] = x.getLevel(); w.add(a); seen.add(a, 1); }
    int first = w.size();
    if (r.live != null && (done == null || first + all != s.tlc.size())) return null; // for temporal properties, all states have to be here
    if (done == null || first + all != s.tlc.size()) { // some are only known by their fingerprints
      w.clear(); first = 0; h.flush(); t.old = new Table(t.left); TLCTrace.Enumerator known = f.elements();
      try { long k = 0; while (known.nextPos() != -1) { long fp = known.nextFP(); k++; if (!t.old.room(1)) { r.full = true; return null; } if (!t.old.add(fp)) return null; } if (k != s.tlc.size()) return null; } finally { known.close(); }
    }
    if (all * n > t.left) { r.full = true; return null; }
    t.rootAt = new long[first + (int) all]; t.rootBy = new int[first + (int) all];
    boolean[] no = {false};
    try {
      q.disk.each(x -> {
        if (no[0]) return; long[] a = x.getLevel() >= DEEP ? null : e.all(x); if (a == null) { no[0] = true; return; }
        seen.add(a, 1); t.rootAt[w.size()] = x.uid; t.rootBy[w.size()] = x.workerId; a[0] = x.getLevel(); w.add(a);
      });
    } catch (OutOfMemoryError | IOException y) { r.full = true; return null; }
    if (no[0]) return null;
    t.pack = Pack.of(e.shapes, seen, e.keys != null); if (NARROW > 0) { t.pack = t.pack.squeeze(new Random(NARROW)); for (long[] a : w) if (!t.pack.fits(a, 1)) t.pack = t.pack.with(a, 1); }
    t.width = t.pack.total; t.compared = t.pack.width;
    if (!t.room(w.size())) { r.full = true; return null; }
    long[] row = new long[t.width];
    for (long[] a : w) { if (!t.pack.pack(a, 1, row, 0)) throw new IllegalStateException("a state without a place"); long k = t.pack.hash(row, 0); if (t.find(row, 0, k) >= 0) throw new IllegalStateException("a state that is there twice"); t.put(row, 0, k, -1, (int) a[0]); }
    if (Run.MACHINE == 2) { long[] x = t.prints(0); for (int i = 0; i < x.length; i++) if (e.state(w.get(i), 0).fingerPrint() != x[i] || !s.tlc.contains(x[i])) throw wrong("a state that TLC does not know\n" + e.state(w.get(i), 0)); }
    t.roots = t.known = w.size(); t.head = t.begun = first; t.pages = q.disk.pages();
    if (r.live != null) { if (Run.MACHINE == 2 && !r.live.same(t.prints(0))) throw wrong("other states than those of the behavior graph"); if (!r.live.take(t, first, t.size)) { if (Run.MACHINE == 2) throw new IllegalStateException("a behavior graph of other states"); return null; } }
    for (long i = 0; i < all; i++) if (q.tlc.sDequeue() == null) throw new IllegalStateException("the queue has fewer states than it says");
    s.store = t; f.store = t; q.store = t; return t;
  }

  /**
   * Gives everything to TLC: fingerprints, where each state came from, and the states that are still to be done, in order. The records in the
   * file are the same ones, at the same places, as if TLC had written them itself.
   */
  @Override public void leave() throws IOException { try { give(); } finally { set.store = null; trace.store = null; free(); queue.left(); } } // once, also if the disk is full
  /** TLC's queue as it was when the store began: see `DiskStateQueue.pages`; and the first state that waited then. */
  private int[] pages; private int begun;
  /** What happens to the pages when TLC adds a state, and when it takes one. */
  private static void enter(int[] p) { if (p[2] == p[3]) { p[1]++; p[2] = 0; } p[2]++; }
  private static void take(int[] p) { if (p[0] == 0) { if (p[1] > 0) { p[1]--; p[0] = p[3]; } else { p[0] = p[2]; p[2] = 0; } } p[0]--; }
  /** How many states TLC would have now in the page that it reads: it has taken all states before `head`, and after each of them it has added those that come from there. */
  private int divide() {
    int[] p = pages; int i = roots; long n = 0;
    for (int me = begun; me < head; me++) { if (ghost(me)) continue; take(p); for (; i < size; i++) { int from = parent(i); if (from == -2) continue; if (from != me) break; enter(p); } }
    for (int k = head; k < size; k++) if (!ghost(k)) n++;
    if (p[0] < 0 || p[0] + (long) p[1] * p[3] + p[2] != n) { if (Run.MACHINE == 2) throw wrong("other pages than TLC has: " + Arrays.toString(p) + " for " + n + " states"); return 0; }
    return p[0];
  }
  private void give() throws IOException {
    int a = live != null ? 0 : known, me = host.myGetId(); long[] at = Arrays.copyOf(rootAt, size), fp = prints(a); long x = 0;
    for (int i = known; i < roots; i++) { set.tlc.put(fp[i - a]); at[i] = host.initial(fp[i - a]); }
    for (int i = roots; i < size; i++) {
      int from = parent(i); if (from == -2) continue;
      set.tlc.put(fp[i - a]); at[i] = host.record(at[from], from < known ? rootBy[from] : me, fp[i - a]);
    }
    if (mine != null) { mine.uid = at[mineRow]; mine.workerId = (short) (mineRow < known ? rootBy[mineRow] : me); }
    if (fresh != null) { x = fresh.fingerPrint(); set.tlc.put(x); fresh.uid = host.record(mine.uid, mine.workerId, x); fresh.workerId = (short) me; }
    int turn = divide(); for (int i = head; i < size; i++) if (!ghost(i)) { queue.tlc.sEnqueue(state(i, at[i], i < known ? rootBy[i] : me)); if (--turn == 0) queue.disk.turn(); }
    if (live == null) return;
    if (fresh != null) { fp = Arrays.copyOf(fp, size + 1); fp[size] = x; }
    live.back(fp); host.places(live.places()); if (mine == null || live.done > mineRow) return;
    // In the middle of a state: TLC gets the next states that were found so far.
    tlc2.util.SetOfStates l = new tlc2.util.SetOfStates(live.places() * 16);
    if (kin != null) for (int i = 0; i < kin.found(); i++) { int k = kin.number[i]; if (k < size) l.put(fp[k], kin.state(i)); else if (counts) l.put(x, fresh); }
    else for (int i = 0; i < live.found(); i++) { int k = live.list[i]; if (k < size) l.put(fp[k], next(mine, k)); else if (counts) l.put(x, fresh); }
    host.successors(l);
  }

  private Print printer; private long[] printed;
  /** TLC's fingerprint of a row for the code. */
  private long print(long[] w, int p) { if (made.keyed) return engine.keys.print(w[p]); if (printer == null) { printer = engine.print(); printed = new long[engine.words + 2]; } made.unpack(w, p, printed, 1); return printer.of(printed, 1, engine.kept); }
  /** Those of all rows from `from` on; 0 for the ones that count for nothing. Many of them are made by several threads. */
  private long[] prints(int from) { int o = Run.doing(Run.PRINTS); try { return prints1(from); } finally { Run.doing(o); } }
  private long[] prints1(int from) {
    long[] r = new long[size - from]; int n = r.length, k = n < 20000 ? 1 : Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
    Thread[] t = new Thread[k]; Throwable[] bad = new Throwable[1];
    for (int j = 0; j < k; j++) {
      int a = (int) ((long) n * j / k), z = (int) ((long) n * (j + 1) / k); Print p = engine.print();
      Runnable x = () -> { long[] w = new long[engine.words + 2]; for (int i = a; i < z; i++) { int q = from + i; if (ghost(q)) continue; if (pack.keyed) { r[i] = engine.keys.print(rows[q >> BITS][(q & PART - 1) * width]); continue; } pack.unpack(rows[q >> BITS], (q & PART - 1) * width, w, 1); r[i] = p.of(w, 1, engine.kept); } };
      if (k == 1) { x.run(); return r; }
      t[j] = new Thread(x, "fingerprints"); t[j].setUncaughtExceptionHandler((q, e) -> bad[0] = e); t[j].start();
    }
    for (Thread x : t) while (x.isAlive()) try { x.join(); } catch (InterruptedException e) { }
    if (bad[0] != null) throw new IllegalStateException("a fingerprint that can't be made", bad[0]);
    return r;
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
    List<V[]> o = new ArrayList<>(); List<long[]> g = new ArrayList<>();
    if (!Code.run(whole.all, Arrays.copyOf(now, whole.regs), o, g, engine.terms)) throw wrong("the interpreter asks for\n" + s);
    long[] w = new long[engine.words + 2]; pack.unpack(now, 1, w, 1); int i = 0;
    for (int a = 0; a < engine.codes.length; a++) {
      System.arraycopy(w, 1, engine.regs, 1, engine.words); boolean ok = engine.go(a); run.verify(a, s, w);
      if (p < end && l[p] == -1 - a) {
        if (i >= o.size() || o.get(i) != null || g.get(i)[0] != a || g.get(i)[1] != l[p + 1]) throw wrong("a mark that the interpreter does not make for\n" + s);
        if (ok && l[p + 1] >= Whole.OWN) throw wrong("a mark for an action that does not ask, for\n" + s);
        i++; p += 2; continue;
      }
      if (!ok) throw wrong("no mark for an action that asks, for\n" + s);
      for (int q = 2; q < engine.out[0]; q = engine.after(a, q), i++, p += n + 2) {
        TLCState t = engine.state(a, s, q); long[] u = engine.all(t), r = new long[n];
        if (p >= end || l[p] < 0 || actions.get((int) l[p]) != a || u == null || !pack.pack(u, 1, r, 0) || i >= o.size() || o.get(i) == null) throw wrong("a next state is missing for\n" + s + "\n" + t);
        for (int j = 0; j < n; j++) if (r[j] != l[p + 1 + j] || g.get(i)[((V.Int) o.get(i)[j]).r] != r[j]) throw wrong("another row for\n" + t);
        long h = pack.hash(r, 0); if (h != l[p + 1 + n] || g.get(i)[((V.Int) o.get(i)[n]).r] != h) throw wrong("another hash for\n" + t);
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
    System.arraycopy(w, p, r, o, width); System.arraycopy(unpacked(w, p), 1, u, v, engine.words);
    b = Code.run(test[k].all, r, null, null, engine.terms) ? (int) r[0] : 2; int c = Code.run(plain[k].all, u, null, null, engine.terms) ? (int) u[0] : 2;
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
    public void close() { tlc.close(); }
    public void addThread() throws IOException { tlc.addThread(); }
    public void exit(boolean cleanup) throws IOException { tlc.exit(cleanup); }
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
    private void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    @Override public TLCStateInfo[] getTrace(TLCState s) throws IOException { complete(); return super.getTrace(s); }
    @Override public TLCStateInfo[] getTrace(TLCState from, TLCState to) throws IOException { complete(); return super.getTrace(from, to); }
    @Override public void printTrace(TLCState a, TLCState b) throws IOException, WorkerException { complete(); super.printTrace(a, b); }
  }

  /**
   * The queue. Whoever stops the workers for good makes the store hand over everything first: TLC may write a checkpoint afterwards, and
   * its queue can't take many states any more after its own `finishAll`, because the thread that writes them to the disk has ended. So that comes last.
   */
  static final class Queue implements IStateQueue {
    final IStateQueue tlc; final DiskStateQueue disk; volatile Store store; private volatile boolean suspended, finished;
    /** Whether the workers shall stop, or wait. */
    boolean wanted() { return suspended || finished; }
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
    public TLCState sDequeue() { Store t = store; TLCState s = t == null ? null : t.take(); return s != null ? s : tlc.sDequeue(); }
    public TLCState sPeek() { return tlc.sPeek(); }
    public TLCState[] sDequeue(int n) { return tlc.sDequeue(n); }
    public void finishAll() {
      Store s;
      // As long as there is a store, only the worker ends TLC's queue: when it sees `finished`, or itself with the last state. See `left`.
      synchronized (this) { finished = true; notifyAll(); s = store; if (s != null && Thread.currentThread() != s.host) return; }
      // In the middle of a state more states may come, so TLC gets everything then, too.
      try { if (s != null && (s.open() > 0 || s.mine != null)) s.leave(); } catch (IOException e) { throw new java.io.UncheckedIOException(e); } finally { tlc.finishAll(); }
    }
    /** The store has given everything to TLC. */
    private void left() { boolean f; synchronized (this) { store = null; f = finished; notifyAll(); } if (f) tlc.finishAll(); }
    private void complete() throws IOException { Store s = store; if (s != null) s.leave(); }
    public boolean suspendAll() {
      // As long as there is a store, its worker stops between two states of it, and not in TLC's queue.
      synchronized (this) { suspended = true; while (store != null && !paused && !finished) try { wait(); } catch (InterruptedException e) { } if (store != null) return !finished; }
      return tlc.suspendAll();
    }
    public void resumeAll() { synchronized (this) { suspended = false; notifyAll(); } tlc.resumeAll(); }
    public void resumeAllStuck() { tlc.resumeAllStuck(); }
    public long size() { Store s = store; return s != null ? s.open() : tlc.size(); }
    public boolean isEmpty() { return size() < 1; }
    public void beginChkpt() throws IOException { complete(); tlc.beginChkpt(); }
    public void commitChkpt() throws IOException { tlc.commitChkpt(); }
    public void recover() throws IOException { tlc.recover(); }
    public void delete() throws IOException { ((DiskStateQueue) tlc).delete(); }
  }
}
