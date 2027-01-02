package stla.spec;

import java.util.*;
import tlc2.util.FP64;
import tlc2.value.ValueConstants;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * All values that the code has met, each with a number, and the answers to the questions that it has asked about them. See `spec/ENGINE.md`.
 *
 * A word stands for a value: the number of its form in the upper half, that of its class in the lower one. Two values have the same class exactly when TLC finds them equal. They have
 * the same form if TLC also prints and lists them alike. A class has the number of its first form, so for nearly all values the two are the same.
 * Only values whose parts are all listed and sorted have a number: nobody changes these any more.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: each value is kept once and has a number, and results are remembered by what they were made from.
 */
final class Terms {
  /** `-Dstla.compile.cells=false`, for tests: the code asks for everything, as if it could not read values itself. */
  static final boolean READS = !"false".equals(System.getProperty("stla.compile.cells"));
  /** The answer where TLC has to do it itself: it fails there, or something happens. */
  static final long NO = Long.MIN_VALUE;
  static final int INT = 1, BOOL = 2, STR = 3, MOD = 4, RANGE = 5, SET = 6, TUPLE = 7, INTERVAL = 8, RECORD = 9, FUNCTION = 10, /** A set that TLC keeps as it was written, see `kept`. */ WRITTEN = 11;
  /** There is no room for another value. All states have to go back to TLC. */
  static final class Full extends RuntimeException { Full() { super("full", null, false, false); } }
  /** Whether that has happened. */
  boolean full;
  private Full full() { full = true; return new Full(); }
  /** For the report: how many values of each kind there are, what the parts of this take, and how much of all memory is in use. */
  String size() {
    long[] c = new long[16], w = new long[16]; for (int f = 1; f < end; ) { if (cells[f] < 0) { f -= (int) cells[f]; continue; } int k = kind(f), m = k <= MOD ? 1 : k == RANGE ? 2 : k == SET ? count(f) : k == WRITTEN ? 2 + parts(f) : 1 + count(f); c[k]++; w[k] += m + 2; f += m + 2; }
    StringBuilder b = new StringBuilder("memory: ").append(n).append(" values, ").append(visits).append(" times for one of several workers, in ").append(end >> 17).append(" of ").append(cells.length >> 17).append(" MB:"); for (int k = 0; k < 16; k++) if (c[k] > 0) b.append(" kind ").append(k).append(": ").append(c[k]).append(" in ").append(w[k] >> 17).append(" MB,");
    return b.append(" their hashes ").append((forms.length + classes.length >> 18) + (runs.length >> 17)).append(" MB, answers ").append(table.length >> 17).append(" MB, dropped ").append(dropped).append(" times, pairs ").append(pair.most() >> 16).append(" MB; in use ").append(share.used() >> 20).append(" of ").append(share.most() >> 20).append(" MB, ").append(share.lent() >> 20).append(" of it states").toString();
  }
  Full much() { return full(); }

  private final Kept kept;
  /**
   * All forms, in cells of 64 bits. The machine code reads them, too: the second word of `table` has the address of the first cell. When there is no room for another value, all of them move to an array that is twice as large. The code gets the new
   * address with its next call, and as long as other workers run code nothing moves, see {@link Crowd}. The number of a form is the place of its first cell. The cells of a form, which never change:
   *
   * 0: the number for TLC's value | its class
   * 1: the type, see {@link #type}; in 4 bits the kind | how many members a set has, or how many arguments a function
   * 2: the number of an INT, 1 or 0 for a BOOL, the name of a STR, the index of a MOD; the two ends of a RANGE; for a SET its members from here on; for a function its domain, and from 3 on its values. Members, domains and values are words, see
   *    {@link #word}, so nobody has to look for their classes.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: values in rows that never move and that generated code reads, from docs/engine.md, "Held values".
   */
  long[] cells = new long[1 << 10]; private int end = 1;
  /** TLC's objects for the forms that somebody has asked for. They only stay as long as nobody needs their place, see `Share`. */
  private Value[] values = new Value[256]; private int n = 1;
  /** Places with the number of a form, and with that of a class; 0 for an empty one. */
  private int[] forms = new int[512], classes = new int[512]; private int many;
  /** The memory for all of this, together with the states of the store. */
  final Share share;
  final Lists lists = new Lists(this);
  /**
   * The values themselves, if this is only what one of several workers sees of them while the others go on, see {@link Crew}; else null. The cells of a value never change once somebody else has its number, and they don't move while there are several workers, so everybody can read them without waiting. A worker makes a
   * value in a place of its own (`aside`) and looks whether there is one like that. Only if there is none it puts it in, see `enter`, and it needs the monitor of `base` only for more cells or numbers. What else can be replaced by something larger meanwhile, everybody reads from `base` each time: `shown`, `known`, `answers`, and
   * the names in `Kept`. All that needs TLC's objects or its evaluator is done under the monitor by `base` itself, and a worker that comes to such a place asks (`no`). Why that is right: `spec/WHY.md`, section "Several workers that search together".
   */
  private final Terms base; /** All questions that there are when the phase begins. */ private Question[] all = new Question[0];
  Terms(Terms of) { base = of; kept = of.kept; share = of.share; pair = of.pair; locks = null; }
  /** Before a phase begins. The values stay where they are until it ends. */
  void look() { synchronized (base) { cells = base.cells; base.shown = base.runs; base.known = base.forms; base.answers = table = base.table; some = (byte) base.types(); if (drops != base.dropped) { drops = base.dropped; next = until = 0; } if (all.length != base.questions.size()) all = base.questions.toArray(all); } }
  /** `runs` for the others: a larger array only stands here when all is in it. */
  private volatile long[] shown; /** The same for `forms`. */ private volatile int[] known; /** And for the table with the answers. */ private volatile long[] answers;
  /**
   * A value that a worker has made, with its hash and its type, or -1: the number of the one that is there already, or of a new one. In most cases somebody has made it before, and nobody has to wait for that: a value stands in `forms` only when all of it is there. What isn't there can come at any
   * time, so whoever doesn't find it looks again under one of `locks`. Its hash says which one, so nobody else can put in the same value meanwhile. Another value can take the same place in the table: then this one goes to the next (`Machine.takes`). The cells and the number of a new value come from a block
   * that belongs to this worker, so that it needs nothing else that belongs to all.
   */
  private int enter(int kind, int k, long[] w, int m, long r, int h, int t) {
    int f = seek(base.known, kind, k, w, m, h); if (f > 0) return f; visits++;
    if (t < 0 || t == 0 && kind == SET) { t = type(kind, k, w, 0); if (kind == SET && t == 0) whole(w, m); }
    if (TWICE && (kind >= SET && r != run(NOTHING, w, kind == SET ? 0 : 1, m) || h != hash(kind, k, r, w, 0, m) || t != type(kind, k, w, 0))) throw new IllegalStateException("another hash or type of a value");
    // Before the lock: whoever has the monitor of `base` may wait for one of the locks, so nobody waits for that monitor with a lock.
    if (stop - from < m + 2 || no1 == last1) base.supply(this, m + 2); f = from; long[] p = cells; System.arraycopy(w, 0, p, f + 2, m); p[f + 1] = (long) t << 36 | (long) kind << 32 | k;
    synchronized (base.lock(h)) {
      int g = base.seek(base.forms, kind, k, w, m, h); if (g > 0) return g; base.runs[no1] = r; p[f] = (long) no1++ << 32 | f; from += m + 2; if (from < stop) p[from] = from - stop; if (base.enters(f, h) != f) extra++; return f;
    }
  }
  /** The form that has these words, or 0, while others put in new ones. */
  private int seek(int[] l, int kind, int k, long[] w, int m, int h) {
    int mask = l.length - 1, f; long top = (long) kind << 32 | k; long[] p = cells;
    look: for (int q = spread(h) & mask; (f = Machine.shown(l, q)) != 0; q = q + 1 & mask) { if ((p[f + 1] & 0xfffffffffL) != top) continue; for (int i = 0; i < m; i++) if (p[f + 2 + i] != w[i]) continue look; return f; } return 0;
  }
  /** A new value goes into the tables while others do the same with other ones; whoever calls this has the lock for its hash. All of it is there, and it stands for itself. Answers its class, which has to be there before anybody finds the value. */
  private int enters(int f, int h) {
    if (kind(f) == FUNCTION && count(f) > 0) marks(f); int c = f;
    if (kind(f) == WRITTEN) c = cls(form(cell(f, 2))); else if (kind(f) > MOD) {
      // Two values of one class can come at the same moment. They begin at the same place, so the second one meets the first one at the latest where that one has been faster.
      int[] l = classes; int mask = l.length - 1, q = spread(hash(f)) & mask; for (; ; q = q + 1 & mask) { int g = Machine.shown(l, q); if (g == 0) { if (Machine.takes(l, q, f)) break; g = Machine.shown(l, q); } if (same(f, g)) { c = g; break; } }
    }
    cells[f] = cells[f] & -1L << 32 | c; int[] l = forms; int mask = l.length - 1, q = spread(h) & mask; while (Machine.shown(l, q) != 0 || !Machine.takes(l, q, f)) q = q + 1 & mask; return c;
  }
  /** For {@link #apart}: what the arguments of a function are. A model value is the first one. */
  private void marks(int f) {
    int d = form(cells[f + 2]), a = kind(d) == SET ? kind(member(d, 0)) : INT; long b = 1L << Math.min(count(f), 63); if (a == INT ? (numbers & b) != 0 : a != MOD || (named & b) != 0) return; // all but the first few
    synchronized (marked) { if (a == INT) numbers |= b; else named |= b; }
  }
  private final Object marked = new Object();
  /** Who puts in a value while others do the same, or looks for one that isn't there, has one of these, by the hash of the value. Who makes the tables larger has all of them, and the monitor of `base`. None of them shares a line of the processor's cache with another one. */
  private static final class Lock { long a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p; } private static final int LOCKS = 64; private final Lock[] locks;
  private Lock lock(int h) { return locks[(h * 0x9e3779b1) >>> 26]; }
  private void all(int i, Runnable r) { if (i == LOCKS) r.run(); else synchronized (locks[i]) { all(i + 1, r); } }
  /** For one of several workers: the next free cell of its block and the end of it; the next number that it may give and the end of these. It keeps them until there is no crew any more. What is left of a block has less than 0 in its first cell: how long it is. */
  private int from, stop, no1, last1; /** So many of its values were not the first of their class, since it got numbers. */ private int extra;
  /** The most cells and numbers that a worker gets at once. */ private static final int BLOCK = 1 << 12, NUMBERS = 64;
  /** A new block for a worker where the old one has no more room for `need` cells, or no more numbers. */
  private synchronized void supply(Terms v, int need) {
    boolean was = crowd; crowd = true; try {
      if (v.stop - v.from < need) { int left = cells.length - end; if (left < need) throw new Crowd(); int n = Math.max(need, Math.min(left >> 8, Math.max(BLOCK, (int) Math.min(8L * need, 1 << 20)))); v.from = end; v.stop = end += n; cells[v.from] = -n; }
      // Each number counts as one more class until it is known that it isn't. So the tables always have enough room.
      if (v.no1 == v.last1) { many -= v.extra; v.extra = 0; more(); int k = Math.max(1, Math.min(Math.min(NUMBERS, runs.length - n), (forms.length - n - many) / 256)); v.no1 = n; v.last1 = n += k; many += k; }
    } finally { crowd = was; }
  }
  /** How often one of several workers did not find a value at once. */ private long visits; long visits() { return visits; }
  /** Where the words of a function that is made can stand until `here`: they begin at `at`. */
  private long[] space(int m) { if (base != null) { at = 0; return aside(m); } room(m); at = end + 2; return cells; } private int at;
  Terms(Kept kept, long bytes) { locks = new Lock[LOCKS]; for (int i = 0; i < LOCKS; i++) locks[i] = new Lock(); this.kept = kept; share = new Share(bytes); share.spare(this::loose); base = null; pair = new Pair(); number(pair); place(table); /* The first form of the class: a specification writes `{}` much more often than `1..0`, see `Pack`. */ tuple(SET, new int[0], 0); }

  // ---------------------------------------------------------------- values

  static int form(long w) { return (int) (w >>> 32); }
  long word(int f) { return (long) f << 32 | cls(f); }
  int cls(int f) { return (int) cells[f]; }
  int kind(int f) { return (int) (cells[f + 1] >>> 32) & 15; }
  int type(int f) { return (int) (cells[f + 1] >>> 36); }
  long cell(int f, int i) { return cells[f + i]; }
  /** The same for a cell that belongs to the value for certain: behind its last one stands the next value. */
  long part(int f, long i) { int k = kind(f); if (i < 0 || i > (k <= MOD ? 2 : k == RANGE ? 3 : k == SET ? 1L + count(f) : k == WRITTEN ? 3L + parts(f) : 2L + count(f))) throw new IllegalStateException("not a part of a value"); return cells[f + (int) i]; }
  /** The number of an INT, 1 or 0 for a BOOL, the name of a STR, the index of a MOD. */
  int atom(int f) { return (int) cell(f, 2); }
  int low(int f) { return (int) cell(f, 2); }
  int high(int f) { return (int) cell(f, 3); }
  boolean set(int f) { int k = kind(f); return k == SET || k == RANGE; }
  boolean function(int f) { int k = kind(f); return k >= TUPLE && k <= FUNCTION; }
  /** How many members a set has, or how many arguments a function. */
  int count(int f) { return (int) cell(f, 1); }
  /** A member of a set, in TLC's order. */
  int member(int f, int i) { return kind(f) == RANGE ? atom(INT, low(f) + i) : form(cell(f, 2 + i)); }
  /** The domain of a function, as TLC makes it: its arguments are the members, in the same order. */
  int domain(int f) { return form(cell(f, 2)); }
  /** What a function gives for its argument number i, in TLC's order. */
  int entry(int f, int i) { return form(cell(f, 3 + i)); }
  int argument(int f, int i) { return member(domain(f), i); }
  /** The word of what a record has in the field whose name has this class; 0 if there is none, which is no word of a value. */
  long field(int f, int name) { if (kind(f) != RECORD) throw new IllegalStateException("a field of something else"); int d = domain(f); for (int i = 0, m = count(f); i < m; i++) if ((int) cell(d, 2 + i) == name) return cell(f, 3 + i); return 0; }
  /** The form of a value from its words, for a description with registers that follow each other from `at` on. */
  int form(V v, long[] w, int[] at) {
    if (v instanceof V.Known) return form(of(((V.Known) v).v)); if (v instanceof V.Place) return form(lists.of(((V.Place) v).list).words[(int) w[at[0]++]]); if (v instanceof V.Any) return form(w[at[0]++]); if (v instanceof V.Int) return atom(INT, (int) w[at[0]++]); if (v instanceof V.Bool) return atom(BOOL, (int) w[at[0]++]); if (v instanceof V.Str) return atom(STR, (int) w[at[0]++]); if (v instanceof V.Mod) return atom(MOD, (int) w[at[0]++]);
    if (v instanceof V.Range) { int lo = (int) w[at[0]++]; return range(lo, (int) w[at[0]++]); }
    if (v instanceof V.Set) { V.Set s = (V.Set) v; int n = 0, m = 0; for (int j = 0; j < s.w.length; j++) n += Long.bitCount(w[at[0] + j]); int[] p = new int[n]; long[] l = lists.of(s.list).words; for (int j = 0; j < s.w.length; j++) for (long b = w[at[0]++]; b != 0; b &= b - 1) p[m++] = form(l[j * V.EACH + Long.numberOfTrailingZeros(b)]); return tuple(SET, p, n); }
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; int n = (int) w[at[0]++]; int[] p = new int[n]; for (int i = 0; i < s.vals.length; i++) if (i < n) p[i] = form(s.vals[i], w, at); else at[0] += V2.words(s.vals[i]); return tuple(TUPLE, p, n); }
    if (v instanceof V.Few) { V.Few s = (V.Few) v; long[] h = new long[s.head().length]; for (int i = 0; i < h.length; i++) h[i] = w[at[0]++]; int[] p = new int[s.vals.length]; int n = 0; for (int i = 0; i < p.length; i++) if (s.has(h, i)) p[n++] = form(s.vals[i], w, at); else at[0] += V2.words(s.vals[i]); return s.row() ? tuple(SET, p, n) : listed(p, n); }
    V.Fcn f = (V.Fcn) v; int m = f.vals.length; int[] p = new int[m], d; for (int i = 0; i < m; i++) p[i] = form(f.vals[i], w, at);
    if (f.kind == V.TUPLE) return tuple(TUPLE, p, m); if (f.kind == V.INTERVAL) return function(INTERVAL, new int[] {((IntValue) f.dom[0]).val}, p);
    d = new int[m]; if (f.kind == V.RECORD) for (int i = 0; i < m; i++) d[i] = kept.add(((StringValue) f.dom[i]).val); else { long[] l = lists.of(f.dom).words; for (int i = 0; i < m; i++) d[i] = form(l[i]); } return function(f.kind == V.RECORD ? RECORD : FUNCTION, d, p);
  }
  int atom(int kind, int x) { int i = x + 64; if (i >>> 9 != 0) return add(kind, 1, new long[] {x}); i |= kind << 9; int f = atoms[i]; return f != 0 ? f : (atoms[i] = add(kind, 1, new long[] {x})); }
  /** The forms of small numbers, and of names and model values with small numbers: they are asked for all the time, and a form never changes. */ private final int[] atoms = new int[SET << 9];
  /** TLC does not count more than so many members. */
  int range(int low, int high) { if ((long) high - low >= Integer.MAX_VALUE) throw no(); return low > high ? add(RANGE, 0, new long[] {1, 0}) : add(RANGE, high - low + 1, new long[] {low, high}); }
  /** A set of these members, or a tuple. */
  int tuple(int kind, int[] parts, int m) { long[] w = new long[kind == SET ? m : m + 1]; int k = 0; if (kind != SET) w[k++] = numbers(m); for (int i = 0; i < m; i++) w[k++] = word(parts[i]); return add(kind, m, w); }
  /** The word of 1..m. */
  private long numbers(int m) { if (m >= ones.length) return word(range(1, m)); if (ones[m] == 0) ones[m] = word(range(1, m)); return ones[m]; }
  private final long[] ones = new long[32];

  private static int mix(int h, int x) { h = (h ^ x) * 0x9e3779b1; return h ^ h >>> 15; }
  private static int spread(int h) { h *= 0x85ebca6b; return h ^ h >>> 13; }
  /**
   * For each value that is made of others: two hashes of its members or of what it gives, one of their forms and one of their classes, the last one mixed in last. So the hash of a sequence with one more element goes on where the one of the old sequence
   * ends, and nobody has to read a value again when the tables grow. The value has the number that is in the upper half of its first cell.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: each stored row has its hash, from src/value.blood, `make`.
   */
  private long[] runs = new long[256]; private static final long NOTHING = 7L << 32 | 13;
  private static long run(long r, long w) { return (long) mix((int) (r >>> 32), (int) (w >>> 32)) << 32 | mix((int) r, (int) w) & 0xffffffffL; }
  /** The same for some words, one after the other. */
  private static long run(long r, long[] w, int from, int to) { int a = (int) (r >>> 32), b = (int) r; for (int i = from; i < to; i++) { long x = w[i]; a = mix(a, (int) (x >>> 32)); b = mix(b, (int) x); } return (long) a << 32 | b & 0xffffffffL; }
  private long run(int f) { return (base == null ? runs : base.shown)[(int) (cells[f] >>> 32)]; }
  /** The hash of a form from its words, which stand in `w` from `o` on, `m` of them; `r` as in `runs`. */
  private static int hash(int kind, int k, long r, long[] w, int o, int m) {
    if (kind < SET) { int h = mix(mix(7, kind), k); for (int i = o; i < o + m; i++) h = mix(mix(h, (int) (w[i] >>> 32)), (int) w[i]); return h; }
    int h = mix(mix((int) (r >>> 32), kind), k); return kind == SET ? h : mix(h, (int) (w[o] >>> 32));
  }
  /** The form with these cells behind the two in front, and with `k` members or arguments. */
  private int add(int kind, int k, long[] w) {
    int m = w.length; long r = kind < SET ? 0 : run(NOTHING, w, kind == SET ? 0 : 1, m); int h = hash(kind, k, r, w, 0, m); if (base != null) return enter(kind, k, w, m, r, h, -1); int f = find(kind, k, w, 0, m, h); if (f > 0) return f;
    int t = type(kind, k, w, 0); if (kind == SET && t == 0) whole(w, m); room(m); more(); System.arraycopy(w, 0, cells, end + 2, m); return put(kind, k, m, r, h, t);
  }
  /** The same for a function whose words stand at their place already, behind all that is there, see `room`. `r`: its hash, as in `runs`; `t`: its type, or -1 if nobody knows it yet. */
  private int here(int kind, int k, long r, int t) {
    if (base != null) return enter(kind, k, aside, k + 1, r, hash(kind, k, r, aside, 0, k + 1), t);
    int o = end + 2, m = k + 1; if (Run.MACHINE == 2 && (r != run(NOTHING, cells, o + 1, o + m) || t >= 0 && t != type(kind, k, cells, o))) throw new IllegalStateException("another hash or type of a value");
    int h = hash(kind, k, r, cells, o, m), f = find(kind, k, cells, o, m, h); if (f > 0) return f; if (t < 0) t = type(kind, k, cells, o); more(); return put(kind, k, m, r, h, t);
  }
  /** The set with the first `n` words that stand in `aside`, in TLC's order. `t`: its type, or -1 if nobody knows it yet. */
  private int put(int n, int t) {
    if (base != null) { long r = run(NOTHING, aside, 0, n); return enter(SET, n, aside, n, r, hash(SET, n, r, aside, 0, n), t); }
    if (t <= 0 && apart() && (t = type(SET, n, aside, 0)) == 0) whole(aside.clone(), n); room(n); System.arraycopy(aside, 0, cells, end + 2, n); int o = end + 2; long r = run(NOTHING, cells, o, o + n); if (Run.MACHINE == 2 && t >= 0 && t != type(SET, n, cells, o)) throw new IllegalStateException("another type of a set");
    int h = hash(SET, n, r, cells, o, n), f = find(SET, n, cells, o, n, h); if (f > 0) return f; if (t < 0) t = type(SET, n, cells, o); more(); return put(SET, n, n, r, h, t);
  }
  /** Room for the words of a result. It is not in the store: while they are looked for, a comparison can put a value there that nobody has needed so far, such as a member of an interval. */
  private long[] aside(int n) { if (n > aside.length) aside = new long[2 * n]; return aside; } private long[] aside = new long[64];
  /** The form that has these words, or 0. */
  private int find(int kind, int k, long[] w, int o, int m, int h) {
    if (crowd) return seek(forms, kind, k, o == 0 ? w : Arrays.copyOfRange(w, o, o + m), m, h);
    int mask = forms.length - 1, f; long top = (long) kind << 32 | k; long[] p = cells;
    look: for (int q = spread(h) & mask; (f = forms[q]) != 0; q = q + 1 & mask) { if ((p[f + 1] & 0xfffffffffL) != top) continue; for (int i = 0; i < m; i++) if (p[f + 2 + i] != w[o + i]) continue look; return f; } return 0;
  }
  private int put(int kind, int k, int m, long r, int h, int t) {
    if (crowd) synchronized (lock(h)) {
      // Another worker can have made it since somebody has looked. Then its words stand behind the end, and count for nothing.
      int f = end, g = seek(forms, kind, k, Arrays.copyOfRange(cells, f + 2, f + 2 + m), m, h); if (g > 0) return g; cells[f + 1] = (long) t << 36 | (long) kind << 32 | k; runs[n] = r; cells[f] = (long) n++ << 32 | f; end += m + 2; if (enters(f, h) == f) many++; return f;
    }
    if (wide > forms.length) grow(); // first of all: without memory for that, there is no such value
    int f = end; long[] p = cells; p[f + 1] = (long) t << 36 | (long) kind << 32 | k; end += m + 2; runs[n] = r; if (kind == FUNCTION && k > 0) marks(f);
    p[f] = (long) n++ << 32 | f; // it stands for itself as long as its class is looked for
    int c = first(f); cells[f] = cells[f] & -1L << 32 | c;
    int[] l = forms; int mask = l.length - 1, q = spread(h) & mask; while (l[q] != 0) q = q + 1 & mask; l[q] = f; return f;
  }
  /**
   * A number for what TLC would find in a value when it compares it with another one. If two values have the same one and it is not 0, TLC can compare them, whatever they are: atoms of one kind, sets whose members have one type, functions whose
   * arguments have one type and whose values have one type, or functions with the same arguments and with values of the same types in the same places. 0 for all others. The words stand in `w` from `o` on.
   */
  private int type(int kind, int k, long[] w, int o) {
    switch (kind) {
      case INT: case BOOL: case STR: return kind; case MOD: { int t = ModelValue.mvs[(int) w[o]].type; return t == 0 ? MOD : type(MODEL, t); }
      case RANGE: return k == 0 ? NONE : type(SET, INT); case WRITTEN: return type(form(w[o]));
      case SET: { if (k == 0) return NONE; int t = common(w, o, o + k); return t == 0 ? 0 : type(SET, t); }
      default: {
        if (k == 0) return EMPTY; int d = form(w[o]), a = kind(d) == RANGE ? INT : type(form(cell(d, 2))), v = common(w, o + 1, o + k + 1); for (int i = 1; i < k && a != 0 && kind(d) != RANGE; i++) if (type(form(cell(d, 2 + i))) != a) a = 0; if (a != 0 && v != 0) return type(type(FUNCTION, a), v);
        int t = types(w, o + 1, k); return t == 0 ? 0 : type(type(RECORD, (int) w[o]), t);
      }
    }
  }
  /** The types of so many values one after the other, as one number: that of the first half and that of the second one. So another value at one place only makes some new numbers, also in a function with thousands of values. */
  private int types(long[] w, int o, int k) { if (k == 1) return type(form(w[o])); int a = types(w, o, k >> 1), b = a == 0 ? 0 : types(w, o + (k >> 1), k - (k >> 1)); return b == 0 ? 0 : type(HALF | a, b); }
  /** The types of an empty set and of a function without arguments; all numbers from `NEXT` on are for pairs. What stands in front of a pair says what it is for: SET, RECORD, FUNCTION, `MODEL` for a type of model values, or the number of a pair with one of the last two, or `HALF` with the number of the first half. */
  static final int NONE = 5, EMPTY = 6, MODEL = 12, NEXT = 16; private static final int HALF = 1 << 28;
  private int common(long[] w, int from, int to) { int t = type(form(w[from])); for (int i = from + 1; i < to && t != 0; i++) if (type(form(w[i])) != t) t = 0; return t; }
  /**
   * The numbers of pairs, also while several workers put in new ones. A place is empty (0), or somebody is about to fill it (-1), or it has the number of a pair, which stands at the same place of `keys`. The pair is written first, so whoever sees the number mostly sees the pair, too; if not, it only looks once more under the lock. Whoever puts one in has the lock for its hash, so nobody else can put in the
   * same one meanwhile. Somebody with another lock can want the same place, so a place is taken in one step. A larger table is another object: then both arrays of it are there.
   */
  private static final class Types {
    final long[] keys; final int[] numbers; Types(int places) { keys = new long[places]; numbers = new int[places]; }
    static int hash(long k) { long h = k * 0x9e3779b97f4a7c15L; return (int) (h ^ h >>> 32); }
    /** The number of a pair, or 0, when nobody else is at work. */
    int find(long k, int h) { int m = keys.length - 1, x; for (int i = h & m; (x = numbers[i]) != 0; i = i + 1 & m) if (keys[i] == k) return x; return 0; }
    /** The same while others put in new ones. */
    int get(long k, int h) { int m = keys.length - 1, x; for (int i = h & m; (x = Machine.shown(numbers, i)) != 0; i = i + 1 & m) if (x > 0 && keys[i] == k) return x; return 0; }
    void add(long k, int h, int x) { int m = keys.length - 1, i = h & m; while (numbers[i] != 0) i = i + 1 & m; keys[i] = k; numbers[i] = x; }
    void put(long k, int h, int x) { int m = keys.length - 1, i = h & m; while (Machine.shown(numbers, i) != 0 || !Machine.takes(numbers, i, -1)) i = i + 1 & m; keys[i] = k; Machine.show(numbers, i, x); }
  }
  private volatile Types types = new Types(64); /** The next number. Those in front of it were given away, and each of them can stand in the table. */ private int typed = NEXT; /** There are no more of them: then a new type has no number, and 0 stands for it. */ private static final int TYPES = 1 << 27;
  /** For one of several workers: the next number that it may give to a type, and the end of these. It keeps them until there is no crew any more. */ private int type1, types1;
  private int type(int a, int b) {
    if (a == 0) return 0; long k = (long) a << 32 | b & 0xffffffffL; int h = Types.hash(k), t; if (base == null && !crowd) { if ((t = types.find(k, h)) != 0) return t; if (typed >= TYPES) return 0; places(1); types.add(k, h, typed); return typed++; }
    Terms o = base == null ? this : base; if ((t = o.types.get(k, h)) != 0) return t;
    // Before the lock, as for a value: whoever makes the table larger has the monitor of `base` and wants all locks.
    if (base == null) { if (typed >= TYPES) return 0; places(1); t = typed++; } else { if (type1 == types1 && !base.types(this)) return 0; t = type1; }
    synchronized (o.lock(h)) { Types l = o.types; int x = l.get(k, h); if (x != 0) return x; l.put(k, h, t); } if (base != null) type1++; return t;
  }
  /** Some numbers for a worker; false if there are none left. */
  private synchronized boolean types(Terms v) { int n = Math.max(1, Math.min(NUMBERS, typed >> 5)); if (typed + n > TYPES) return false; boolean was = crowd; crowd = true; try { places(n); } finally { crowd = was; } v.type1 = typed; v.types1 = typed += n; return true; }
  /** Makes room for `n` more types. No more than half of the table is in use. */
  private void places(int n) {
    int had = types.keys.length, want = had; while ((typed - NEXT + n) * 2L > want) want *= 2; if (want == had) return; long need = want * 12L; if (!share.has(need)) throw full(); Types l; try { l = new Types(want); } catch (OutOfMemoryError e) { throw full(); }
    Runnable r = () -> { Types o = types; for (int i = 0; i < o.keys.length; i++) if (o.numbers[i] != 0) l.add(o.keys[i], Types.hash(o.keys[i]), o.numbers[i]); types = l; }; if (crowd) all(0, r); else r.run(); share.take(need - had * 12L);
  }

  /** Room for a value with so many cells behind the two in front. Whoever has it can write them there, and `here` makes them a value if there is none like that yet. */
  private void room(int m) {
    long size = cells.length; while (end + 2L + m > size) size *= 2; if (size == cells.length) return; if (crowd) throw new Crowd();
    // The old array is still there while the new one is filled, but only for that moment: so it may take memory that is kept free for TLC, see `Share.swap`. The states need what is left, too, and they grow with the values. So a larger array only takes a part of it: twice as large as long as that is little,
    // later a quarter more, or an eighth, and at the end a 32nd.
    int now = cells.length, least = 2 + m; long left = share.left(); for (long next : new long[] {size, now + (now >> 2) + least, now + (now >> 3) + least, now + (now >> 5) + least}) {
      if (next > 1 << 30 || next > now + (now >> 5) + least && (next - now) * 8L > left / 4 || !share.swap(now * 8L, next * 8L)) continue;
      try { long[] c = Arrays.copyOf(cells, (int) next); share.take((next - now) * 8L); cells = c; place(table); return; } catch (OutOfMemoryError e) { }
    }
    throw full();
  }
  /** Room for the number of one more value, and in the tables. */
  private void more() {
    // The states need what is left, too, so the numbers only get an eighth more when twice as many would take a large part of it. The tables only work with a power of two. Usually no more than half of one is in use; where twice as long ones would take a large part, they get fuller, up to three quarters, and it takes longer to find a value there.
    long left = share.left(); int have = forms.length, more = n < values.length ? 0 : n * 12L <= left / 4 ? n : Math.max(1 << 10, n >> 3); long need = more * 12L + ((n + 1L + many) * 2 > have && (have * 8L <= left / 4 || (n + 1L) * 4 > have * 3L) ? have * 8L : 0); if (need == 0) return; if (!share.has(need)) throw full();
    if (crowd) { all(0, () -> more(more, need, have)); return; } more(more, need, have);
  }
  private void more(int more, long need, int have) {
    if (more > 0) try { Value[] v = Arrays.copyOf(values, n + more); runs = Arrays.copyOf(runs, n + more); values = v; if (crowd) shown = runs; } catch (OutOfMemoryError e) { throw full(); } if (need > more * 12L) wide = have * 2; share.take(need); if (crowd && wide > forms.length) grow();
  }
  /** Writes down in a table of answers where the cells stand. */
  private void place(long[] table) { if (Run.MACHINE > 0) try { Machine.cells(table, cells); } catch (LinkageError e) { } }
  /** How long the tables shall be, see `more`. */ private int wide;
  /** Larger tables. */
  private void grow() {
    // In the order in which the values stand in memory. In that of the old tables nearly every one of them comes from another place: with 2 million values that took 1.7 times as long.
    int k = forms.length * 2, mask = k - 1; int[] a = new int[k], b = new int[k]; for (int f = 1; f < end; ) { if (cells[f] < 0) { f -= (int) cells[f]; continue; } int z = kind(f); place(a, mask, f, key(f)); if (z > MOD && z != WRITTEN && cls(f) == f) place(b, mask, f, hash(f)); f += room1(f); }
    forms = a; classes = b; if (crowd) known = a;
  }
  /** So many cells a value takes. */
  private int room1(int f) { int k = kind(f); return 2 + (k <= MOD ? 1 : k == RANGE ? 2 : k == SET ? count(f) : k == WRITTEN ? 2 + parts(f) : 1 + count(f)); }
  private static void place(int[] t, int mask, int f, int h) { int q = spread(h) & mask; while (t[q] != 0) q = q + 1 & mask; t[q] = f; }
  /** The hash of a form that is there. */
  private int key(int f) { int k = kind(f), m = count(f); return hash(k, m, k < SET ? 0 : run(f), cells, f + 2, k < SET ? k == RANGE ? 2 : 1 : 0); }

  // The class of a form: the first one that TLC finds equal to it.
  private int first(int f) {
    if (kind(f) <= MOD) return f; if (kind(f) == WRITTEN) return cls(form(cell(f, 2)));
    int mask = classes.length - 1, q = spread(hash(f)) & mask, c; for (; (c = classes[q]) != 0; q = q + 1 & mask) if (same(f, c)) return c;
    classes[q] = f; many++; return f;
  }
  /** Whether a set has all numbers from its first one to its last one and nothing else, as an interval. */
  boolean solid(int f) {
    if (kind(f) == RANGE) return true; int m = count(f); if (m == 0) return true;
    int x = member(f, 0), y = member(f, m - 1); return kind(x) == INT && kind(y) == INT && (long) atom(y) - atom(x) == m - 1;
  }
  private int hash(int f) {
    int m = count(f); boolean s = set(f); if (m == 0) return s ? 11 : 13; if (s && solid(f)) return mix(mix(11, kind(f) == RANGE ? low(f) : atom(member(f, 0))), m);
    int h = mix((int) run(f), m); return s ? h : mix(h, cls(domain(f)));
  }
  private boolean same(int f, int c) {
    int m = count(f); boolean s = set(f); if (s != set(c) || count(c) != m) return false; if (m == 0) return true;
    if (s && (solid(f) || solid(c))) return solid(f) && solid(c) && (kind(f) == RANGE ? low(f) : atom(member(f, 0))) == (kind(c) == RANGE ? low(c) : atom(member(c, 0)));
    // The lower half of a word is the class of the part that it stands for.
    if ((int) run(f) != (int) run(c)) return false; long[] p = cells; for (int i = 0, o = s ? 2 : 3; i < m; i++) if ((int) p[f + o + i] != (int) p[c + o + i]) return false; return s || cls(domain(f)) == cls(domain(c));
  }

  // ---------------------------------------------------------------- TLC's values

  private static Code.Ask no() { return new Code.Ask("a value that TLC has not listed"); }
  /** How many parts of values were looked at one after the other. For those that may only do so much: a value can be small and still take long, because it lies in another one that lies in another one. */
  long looked;
  /** The word of a value; asks if it has none. */
  long of(Value v) { return word(number(v)); }
  /**
   * The same for a value in a state. In it can be sets that TLC keeps as they were written, such as S \X T: for its fingerprint TLC has listed them, but they stay what they are. So such a set is equal to the one with a list, as 1..3 is to {1, 2, 3}, but it
   * has a form of its own. That has the word of the list, a number for the kind of set, and the words of its parts. TLC goes through its members in the order of the list now; whether something is in it, and how it is written if it is large, goes by the
   * parts. So for anything but its members the code asks for what TLC's own object says.
   */
  long kept(Value v) { boolean o = keeping; keeping = true; try { return word(number(v)); } finally { keeping = o; } }
  /** The same for a value that is in no state yet, such as S \X T without one of its members: 0 if it makes a difference whether TLC has listed the sets in it. */
  long open(Value v) { boolean o = opening; opening = true; try { return kept(v); } catch (Code.Ask e) { return 0; } finally { opening = o; } }
  private boolean opening;
  private boolean keeping; /** Whether there is any. */ boolean written; /** With a VIEW, TLC only lists what is in the view. So a set may only be here if nobody can notice whether it has a list. */ boolean viewed;
  /** So many members it may have. */ static final int WRITTEN_MOST = 1 << 14;
  private static final int RECORDS = 1, FUNCTIONS = 2, PRODUCT = 3, SUBSETS = 4, CUP = 5, CAP = 6, DIFF = 7, UNION = 8, FILTER = 9;
  /** Its parts, and in front of them the kind of set; null if it is something else. A filter has none: as soon as it has a list, TLC asks nothing else any more. But with `-terse` it writes where the condition of a filter stands, so two equal ones can have different texts, and then none has a number. */
  private static Object[] ways(Value v) {
    if (v instanceof SetOfRcdsValue) { SetOfRcdsValue r = (SetOfRcdsValue) v; Object[] p = new Object[1 + 2 * r.names.length]; p[0] = RECORDS; for (int i = 0; i < r.names.length; i++) { p[1 + 2 * i] = new StringValue(r.names[i]); p[2 + 2 * i] = r.values[i]; } return p; }
    if (v instanceof SetOfFcnsValue) return new Object[] {FUNCTIONS, ((SetOfFcnsValue) v).domain, ((SetOfFcnsValue) v).range}; if (v instanceof SetOfTuplesValue) { Value[] l = ((SetOfTuplesValue) v).sets; Object[] p = new Object[1 + l.length]; p[0] = PRODUCT; System.arraycopy(l, 0, p, 1, l.length); return p; }
    if (v instanceof SubsetValue) return v instanceof KSubsetValue ? null : new Object[] {SUBSETS, ((SubsetValue) v).set}; if (v instanceof SetCupValue) return new Object[] {CUP, ((SetCupValue) v).set1, ((SetCupValue) v).set2}; if (v instanceof SetCapValue) return new Object[] {CAP, ((SetCapValue) v).set1, ((SetCapValue) v).set2};
    if (v instanceof SetDiffValue) return new Object[] {DIFF, ((SetDiffValue) v).set1, ((SetDiffValue) v).set2}; if (v instanceof UnionValue) return new Object[] {UNION, ((UnionValue) v).set}; return v instanceof SetPredValue && tlc2.TLCGlobals.expand ? new Object[] {FILTER} : null;
  }
  /**
   * Whether it makes a difference for this set when TLC lists it. With a VIEW, TLC may never do that, and then nobody may do it to TLC's own object: so this goes through another one. And it may be a set that TLC can't list at all, such as SUBSET Nat.
   */
  private static boolean waits(Value v) {
    if (tlc2.value.impl.Filled.itself(v)) return false; if (v instanceof SetPredValue) return true;
    try { return !Questions.steady(Compiler.fresh(v)); } catch (IllegalStateException e) { throw e; } catch (RuntimeException | StackOverflowError e) { return true; }
  }
  /** Whether a value of a state can have such a word. TLC has listed it, or could do so at any time and nobody would notice. */
  static boolean keeps(Value v) {
    if (Compiler.plain(v)) return true; if (v instanceof TupleValue) return keeps(((TupleValue) v).elems); if (v instanceof RecordValue) return v.isNormalized() && keeps(((RecordValue) v).values); if (v instanceof FcnRcdValue) return v.isNormalized() && keeps(((FcnRcdValue) v).values) && (((FcnRcdValue) v).domain == null || keeps(((FcnRcdValue) v).domain));
    if (v instanceof SetEnumValue) return v.isNormalized() && keeps(((SetEnumValue) v).elems.toArray()); Object[] p = ways(v); if (p == null || Nests.none(v, null, false) || waits(v) || !calm(p)) return false; try { boolean few = Nests.parts(v, SMALL + 1, null) <= SMALL; for (int i = 1; i < p.length; i++) if (few) settled((Value) p[i], null); else if (!copies((Value) p[i])) return false; return !Compiler.more(v, WRITTEN_MOST); } catch (RuntimeException | StackOverflowError e) { return false; }
  }
  /** Up to so many parts it is tried whether they can be copied. This is asked for each state that TLC does before there is a store, and a set can have a part more each time. */ private static final int SMALL = 100;
  /** Whether `settled` can copy it, as far as its class says that. */
  private static boolean copies(Value v) {
    if (Compiler.plain(v)) return true; if (v instanceof SetPredValue) return tlc2.TLCGlobals.expand && tlc2.value.impl.Filled.itself(v) && copies(((SetPredValue) v).inVal); if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) if (!copies(x)) return false;
    Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : v instanceof TupleValue || v instanceof RecordValue || ways(v) != null ? tlc2.value.impl.Filled.parts(v) : null; if (l == null) return false; for (Value x : l) if (!copies(x)) return false; return true;
  }
  private static boolean calm(Object[] p) { for (int i = 1; i < p.length; i++) if (!tlc2.value.impl.Filled.calm((Value) p[i])) return false; return true; }
  /** The same for somebody who has the sets of the states: one that stands in a state has its number, and so all that it is made of was looked at. */
  private boolean calm1(Object[] p) { for (int i = 1; i < p.length; i++) if (!calm((Value) p[i])) return false; return true; }
  private boolean calm(Value x) { return !(x instanceof SetPredValue) && own(x) || tlc2.value.impl.Filled.calm(x, calms); }
  private final java.util.Set<Value> calms = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
  private static boolean keeps(Value[] l) { for (Value v : l) if (!keeps(v)) return false; return true; }
  /**
   * A part of such a set as another object, with all lists in it sorted. As soon as TLC has listed the whole, it only asks the parts what is in them. It gets the same answer from a list in any order, and fails for the same values: neighbors in a sorted list were compared, so
   * a value that can't be compared with one of them can't be compared with the others either. A filter with a list is that list. One without goes by its condition, and that can be about anything: then the set has no number. `t`: a set of its states stays the same object: TLC has listed it, and it has a number.
   */
  private static Value settled(Value v, Terms t) {
    if (Compiler.plain(v) || t != null && !(v instanceof SetPredValue) && t.own(v)) return v; if (v instanceof TupleValue) return new TupleValue(settled(((TupleValue) v).elems, t)); if (v instanceof RecordValue) { RecordValue r = ((RecordValue) v).snapshot(); return new RecordValue(r.names.clone(), settled(r.values, t), false).normalize(); }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = ((FcnRcdValue) v).snapshot(); return f.intv != null ? new FcnRcdValue(f.intv, settled(f.values, t)) : new FcnRcdValue(settled(f.domain, t), settled(f.values, t), false).normalize(); } if (v instanceof SetEnumValue) return new SetEnumValue(settled(((SetEnumValue) v).elems.toArray(), t), false).normalize();
    if (v instanceof SetPredValue && tlc2.TLCGlobals.expand && tlc2.value.impl.Filled.itself(v)) return settled(((SetPredValue) v).inVal, t); if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return new SubsetValue(settled(((SubsetValue) v).set, t)); if (v instanceof UnionValue) return new UnionValue(settled(((UnionValue) v).set, t));
    if (v instanceof SetCupValue) return new SetCupValue(settled(((SetCupValue) v).set1, t), settled(((SetCupValue) v).set2, t)); if (v instanceof SetCapValue) return new SetCapValue(settled(((SetCapValue) v).set1, t), settled(((SetCapValue) v).set2, t)); if (v instanceof SetDiffValue) return new SetDiffValue(settled(((SetDiffValue) v).set1, t), settled(((SetDiffValue) v).set2, t));
    if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(settled(((SetOfFcnsValue) v).domain, t), settled(((SetOfFcnsValue) v).range, t)); if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), settled(((SetOfRcdsValue) v).values, t), true); if (v instanceof SetOfTuplesValue) return new SetOfTuplesValue(settled(((SetOfTuplesValue) v).sets, t)); throw no();
  }
  private static Value[] settled(Value[] l, Terms t) { Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = settled(l[i], t); return r; }
  /** The set of a state is one that TLC has listed: a copy of it has no list, and in another order it could look as if it made a difference. A filter is its list by then. */
  private int part(Value v) { Integer f = v instanceof SetPredValue ? null : mine(v); if (f != null) return f; boolean o = copied; try { Value c = o ? v : settled(v, this); copied = true; return number(c); } catch (Full | Code.Ask e) { throw e; } catch (RuntimeException e) { throw no(); } finally { copied = o; } }
  /** Whether what gets a number now is such a copy already: then nobody has to copy, count or look at the levels in it once more. */ private boolean copied;
  private int written(Value v) {
    Object[] p = ways(v); if (p == null || !copied && Nests.none(v, this, true)) throw no();
    // For a copy this is asked before the parts have lists, from the outermost level on, and for each level once.
    try { if (!calm1(p)) throw no(); } finally { if (!copied) calms.clear(); } if ((viewed || opening) && waits(v)) throw no();
    // The parts come first. They have lists and numbers then, so each level costs what is new in it. A state can come with hundreds of levels at once: those that TLC has done before there was code.
    int[] of = new int[p.length]; for (int i = 1; i < p.length; i++) of[i] = part((Value) p[i]);
    try { if (Compiler.more(v, WRITTEN_MOST)) throw no(); v.fingerPrint(FP64.New()); } catch (RuntimeException e) { throw no(); }
    Value l = Questions.list(v, viewed ? null : this); if (l == null || !(l instanceof SetEnumValue)) throw no(); boolean o = keeping; keeping = false; int f; try { f = number(l); } finally { keeping = o; }
    long[] w = new long[p.length + 1]; w[0] = word(f); w[1] = (Integer) p[0]; for (int i = 1; i < p.length; i++) w[1 + i] = word(of[i]); int r = add(WRITTEN, count(f), w), i = (int) (cell(r, 0) >>> 32); sizes.put(r, p.length - 1); if (values[i] == null) { int k = Nests.parts(v, Nests.MOST, this); stands(r, i, v); nests.put(r, k); } else if (given || copied) { members += 8 + count(f); if (members > ALSO) { also.clear(); lost.clear(); members = 8 + count(f); } also.put(v, r); } written = true; return r;
  }
  /** `v` is TLC's object for the new form `r`, whose number is `i`. It stays, with its list and with what stands here about it: that is counted as about so many bytes. */
  private void stands(int r, int i, Value v) { share.stands(320 + 4L * count(r)); values[i] = v; own.put(v, r); if (stays == stay.length) stay = Arrays.copyOf(stay, 2 * stays); if (stays > 0 && stay[stays - 1] >= i) throw new IllegalStateException("a set that TLC keeps as it was written, twice"); stay[stays++] = i; }
  /**
   * The word of a \cup b, for the set `a` of a state and another set `b`, see `added`, if TLC keeps the union as it was written: the same that `kept` finds, without TLC's own list. Both lists are sorted and all of their members have numbers, so these are put together. If two members can't be compared, this asks, and then TLC does it. 0 if TLC's way has
   * to do it: for too many members or levels, and where TLC can come to a member that it can't compare before it finds an equal one, see `apart`. This way finds that one at once.
   */
  long join(int a, int b) {
    int x = list(a), y = list(b), m = count(x), k = count(y), n = 1 + nested(a) + nested(b); if (n > Nests.MOST || m + k > WRITTEN_MOST || apart() && (type(x) == 0 || type(x) != type(y))) return 0;
    Value v = tlc(a), q = tlc(b); SetEnumValue p = tlc2.value.impl.Filled.list(v), o = tlc2.value.impl.Filled.list(q); if (p == null || o == null || p.elems.size() != m || o.elems.size() != k) return 0;
    int l = joined(x, y, p.elems, o.elems); Value[] e = both; both = null; int r = add(WRITTEN, count(l), new long[] {word(l), CUP, word(counts(a)), word(counts(b))}), i = (int) (cell(r, 0) >>> 32); if (values[i] != null) return word(r);
    sizes.put(r, 2); nests.put(r, n); stands(r, i, tlc2.value.impl.Filled.cup(v, q, e == null ? p : new SetEnumValue(e, true))); return word(r);
  }
  /** How many others stand in a set of a state, with itself, as `Nests` counts them. */
  private int nested(int f) { return kind(f) == WRITTEN ? nests.getOrDefault(f, 1) : Nests.parts(tlc(f), Nests.MOST, this); }
  /**
   * The members of two sorted lists in one. Of two equal ones that of `a` stays, as in TLC, which goes through `a` first. Those of `b` come in order, so each one stands behind the one before it, and whoever can be compared with one of two neighbors can be compared with the other one, see `sort`. `p` and `o`: the same members as TLC's objects. `both` gets
   * them for the new list, and stays null if that is the one of `a`. So each set has the objects of the one before it in its list, as in TLC: made again for each set, they would take most of the memory.
   */
  private int joined(int a, int b, ValueVec p, ValueVec o) {
    int m = count(a), k = count(b), n = m, at = 0; long[] w = aside(m + k), q = cells; System.arraycopy(q, a + 2, w, 0, m); both = null;
    for (int i = 0; i < k; i++) {
      long v = q[b + 2 + i]; int x = form(v), lo = at, hi = n; boolean there = false; while (lo < hi && !there) { int j = lo + (hi - lo >> 1), d = compare(x, form(w[j])); if (d == 0) { there = true; lo = j; } else if (d < 0) hi = j; else lo = j + 1; }
      at = lo + 1; if (there) continue; if (both == null) { both = new Value[m + k]; for (int j = 0; j < m; j++) both[j] = p.elementAt(j); }
      System.arraycopy(w, lo, w, lo + 1, n - lo); w[lo] = v; System.arraycopy(both, lo, both, lo + 1, n - lo); both[lo] = o.elementAt(i); n++;
    }
    if (n == m) return a; if (n < m + k) both = Arrays.copyOf(both, n); if (Run.MACHINE == 2) for (int j = 0; j < n; j++) if (number(both[j]) != form(w[j])) throw new IllegalStateException("another member in the list of a union: " + both[j]);
    return put(n, type(a) != 0 && type(a) == type(b) ? type(a) : -1);
  }
  private Value[] both;
  /**
   * The form of a set that is about to be a part of a union, or 0 if TLC's way has to do it: because TLC doesn't keep it as it was written, or because it makes a difference that TLC lists the whole and not this part, see `written`.
   */
  int added(Value v) { try { if (ways(v) == null || !calm(v)) return 0; } finally { calms.clear(); } return form(kept(v)); }
  /** What a set is as a part of another one: a filter only counts by its members there, see `part`. */
  private int counts(int f) { return kind(f) == WRITTEN && cell(f, 3) == FILTER ? list(f) : f; }
  /** The same for a filter whose members are there, as a set with a list. */
  long filtered(int f) {
    if (viewed || kind(f) != SET || count(f) > WRITTEN_MOST) throw no(); int r = add(WRITTEN, count(f), new long[] {word(f), FILTER}), i = (int) (cell(r, 0) >>> 32); sizes.put(r, 0);
    if (values[i] == null) stands(r, i, tlc2.value.impl.Filled.filter((SetEnumValue) tlc(f)));
    written = true; return word(r);
  }
  /** What a value is after TLC has written it to its disk and has read it from there: each set in it that was kept as it was written has a list then, and is one like any other. */
  int unwritten(int f) {
    int i = (int) (cells[f] >>> 32); if (i >= lists1.length) lists1 = Arrays.copyOf(lists1, values.length); int r = lists1[i]; if (r != 0) return r; int k = kind(f);
    if (k <= RANGE) r = f; else if (k == WRITTEN) r = unwritten(list(f)); else {
      int m = count(f), d = 0; boolean other = false; int[] v = new int[m]; for (int j = 0; j < m; j++) { int e = k == SET ? member(f, j) : entry(f, j); v[j] = unwritten(e); other |= v[j] != e; }
      if (k != SET) { d = domain(f); int e = unwritten(d); other |= e != d; d = e; } r = !other ? f : k == SET ? tuple(SET, v, m) : over(k, d, v);
    } i = (int) (cells[f] >>> 32); lists1[i] = r; return r;
  }
  private int[] lists1 = new int[0];
  /** TLC's objects in the states: whoever gets one of them has the set of a state, and TLC has listed that. */
  private final Map<Value, Integer> own = new IdentityHashMap<>(); boolean own(Value v) { return mine(v) != null; }
  /** Others that are equal to one of them: TLC's own states can have several, and the next state has the same object in its set again. As soon as they have more than so many members together, all of them are forgotten: TLC needs them no more. */
  private final Map<Value, Integer> also = new IdentityHashMap<>(); private static final int ALSO = 1 << 18; private long members; private boolean given;
  /** Only a set that TLC keeps as it was written can stand there, see `ways`. Nearly everybody who asks has a record, a function or a list of members. */
  private Integer mine(Value v) { if (!written || v instanceof RecordValue || v instanceof SetEnumValue || v instanceof FcnRcdValue || v instanceof TupleValue || Compiler.plain(v)) return null; Integer f = own.get(v); return f != null || also.isEmpty() ? f : also.get(v); }
  /** The word of a value in a state of TLC's own. TLC has listed all sets in it. */
  long given(Value v) { boolean o = given; given = !viewed; try { return kept(v); } finally { given = o; } }
  /** For `Nests`: how many new ones it has just found, what those with many of them have cost, and whether that is too much. */ int fresh; long work; boolean tired;
  /** How many others stand in one of them, see `Nests`; 0 if it is none. */
  int nests(Value v) { Integer f = mine(v); return f == null ? 0 : nests.getOrDefault(f, 1); } private final Map<Integer, Integer> nests = new HashMap<>();
  /** What `Questions.loses` has said about them. */ final Map<Value, Boolean> lost = new IdentityHashMap<>();
  /** How many parts it has. */
  private int parts(int f) { if (base != null) throw no(); return sizes.get(f); } private final Map<Integer, Integer> sizes = new HashMap<>();
  /** The set with a list that a set is equal to. */
  int list(int f) { return kind(f) == WRITTEN ? form(cell(f, 2)) : f; }
  private int number(Value v) {
    if (base != null) throw no(); looked++; if (v instanceof IntValue) return atom(INT, ((IntValue) v).val);
    if (v instanceof BoolValue) return atom(BOOL, ((BoolValue) v).val ? 1 : 0);
    if (v instanceof StringValue) { if (kept.wide(((StringValue) v).val)) throw no(); return atom(STR, kept.add(((StringValue) v).val)); }
    if (v instanceof ModelValue) { if (models == null) models = ModelValue.mvs; if (((ModelValue) v).index >= models.length) throw no(); return atom(MOD, ((ModelValue) v).index); }
    if (v instanceof IntervalValue) { if (Shape.wide(v)) throw no(); return range(((IntervalValue) v).low, ((IntervalValue) v).high); }
    if (v instanceof TupleValue) { Value[] e = ((TupleValue) v).elems; int[] p = new int[e.length]; for (int i = 0; i < p.length; i++) p[i] = number(e[i]); return tuple(TUPLE, p, p.length); }
    Integer had = mine(v); if (had != null) return had; if (keeping && ways(v) != null) return written(v); if (!v.isNormalized()) throw no();
    if (v instanceof SetEnumValue) { ValueVec l = ((SetEnumValue) v).elems; int m = l.size(); int[] p = new int[m]; for (int i = 0; i < m; i++) p[i] = number(l.elementAt(i)); return tuple(SET, p, m); }
    if (v instanceof RecordValue) { RecordValue r = (RecordValue) v; int m = r.names.length; int[] d = new int[m], p = new int[m]; for (int i = 0; i < m; i++) { if (kept.wide(r.names[i])) throw no(); d[i] = kept.add(r.names[i]); p[i] = number(r.values[i]); } return function(RECORD, d, p); }
    if (v instanceof FcnRcdValue) {
      FcnRcdValue f = (FcnRcdValue) v; int m = f.values.length; int[] p = new int[m];
      if (f.intv != null) { if (f.intv.size() != m) throw no(); for (int i = 0; i < m; i++) p[i] = number(f.values[i]); return function(INTERVAL, new int[] {m == 0 ? 1 : f.intv.low}, p); }
      int[] d = new int[m]; for (int i = 0; i < m; i++) { d[i] = number(f.domain[i]); p[i] = number(f.values[i]); } return function(FUNCTION, d, p);
    }
    throw no();
  }
  /** For messages. */
  String show(long w, int want) { return w == NO ? "nothing" : want == Questions.INT || want == Questions.BOOL ? "" + w : tlc(form(w)) + " (" + form(w) + ", " + (int) w + ")"; }
  /** TLC's value for a word. Values share their parts. */
  Value value(long w) { return tlc(form(w)); }
  private Value tlc(int f) {
    if (base != null) throw no(); // TLC's objects are for one at a time
    int i = (int) (cell(f, 0) >>> 32); Value v = values[i]; if (v != null) return v; v = make(f); if (!share.keep(bytes(f))) return v;
    if (brief) { if (last == lately.length) lately = Arrays.copyOf(lately, 2 * last); lately[last++] = f; } return values[i] = v;
  }
  /** What TLC's object for a form takes, without its parts. */
  private long bytes(int f) { int k = kind(f); return k == INT ? 24 : k < RANGE ? 0 : k == RANGE ? 40 : 80 + 4L * count(f) * (k == RECORD || k == FUNCTION ? 2 : 1); }
  /** Whether the values that are made from now on are only needed for a while, and which of them there are: when the store hands over, all states that wait are made at once, and TLC writes most of them to its queue on the disk. */
  private boolean brief; private int[] lately = new int[256]; private int last;
  void brief() { brief = true; }
  void forget() { while (last > 0) { int f = lately[--last], i = (int) (cell(f, 0) >>> 32); if (values[i] != null) { values[i] = null; share.loose(bytes(f)); } } }
  /** Nobody needs TLC's objects, all of them can be made again. Only one for a set that TLC keeps as it was written has to stay: nothing else knows what that is. */
  private void loose() { int at = 0; for (int k = 0; k < stays; k++) { Arrays.fill(values, at, stay[k], null); at = stay[k] + 1; } Arrays.fill(values, at, values.length, null); }
  /** Where those stand, one behind the other. */ private int[] stay = new int[4]; private int stays;
  private Value make(int f) {
    int m = count(f), k = kind(f);
    switch (k) {
      case WRITTEN: throw new IllegalStateException("a set that TLC keeps as it was written is gone");
      case INT: return IntValue.gen(atom(f));
      case BOOL: return atom(f) != 0 ? BoolValue.ValTrue : BoolValue.ValFalse;
      case STR: return kept.text(atom(f));
      case MOD: return ModelValue.mvs[atom(f)];
      case RANGE: return new IntervalValue(low(f), high(f));
      case SET: { ValueVec l = new ValueVec(m); for (int i = 0; i < m; i++) l.addElement(tlc(member(f, i))); return new SetEnumValue(l, true); }
      default: {
        Value[] e = new Value[m]; for (int i = 0; i < m; i++) e[i] = tlc(entry(f, i));
        if (k == TUPLE) return new TupleValue(e);
        if (k == INTERVAL) { int d = domain(f); return new FcnRcdValue(new IntervalValue(low(d), high(d)), e); }
        if (k == RECORD) { UniqueString[] s = new UniqueString[m]; for (int i = 0; i < m; i++) s[i] = kept.name(atom(argument(f, i))); return new RecordValue(s, e, true); }
        Value[] d = new Value[m]; for (int i = 0; i < m; i++) d[i] = tlc(argument(f, i)); return new FcnRcdValue(d, e, true);
      }
    }
  }

// ---------------------------------------------------------------- what TLC does with values, on their forms
// Each of these takes the steps of the method in TLC's classes, with the same comparisons in the same order. So it asks exactly where TLC fails. Where there is only a part of what
// TLC does, it asks for the rest, too: `Questions.Work` lets TLC do it then.

private int[] tokens = new int[0];
/** What TLC compares for a string, see `Kept.order`. */
int order(long name) { return kept.order(name); }
int token(int model) { if (tokens.length == 0) { ModelValue[] l = ModelValue.mvs; int[] t = new int[l.length]; for (int i = 0; i < t.length; i++) t[i] = l[i].val.getTok(); tokens = t; } return tokens[model]; }
private static boolean sets(int k) { return k == SET || k == RANGE; }
private static boolean functions(int k) { return k >= TUPLE && k <= FUNCTION; }
/** What comes before the arguments of a TUPLE or INTERVAL, one after the other: the first of them. */
long start(int f) { return low(domain(f)); }
/** All model values as they were when the first one got a number. A specification can make new ones (`TLCModelValue`): these have none. */ private ModelValue[] models;
/** The type of a model value, 0 if it has none or if it is something else. */
int model(int f) { return kind(f) == MOD ? ModelValue.mvs[atom(f)].type : 0; }
/** Whether there is a model value with a type. */
boolean typed() { return types() > 1; }
/** 1: no model value has a type; 2: all of them have one; 3: some. */
private int types() { if (some == 0) { boolean a = false, b = false; if (ModelValue.mvs != null) for (ModelValue m : ModelValue.mvs) if (m.type != 0) a = true; else b = true; some = (byte) (!a ? 1 : b ? 3 : 2); } return some; } private byte some;
/**
 * Asks if TLC could not compare some two of these members. Everywhere else it is enough that neighbors in a set were compared when it was made. But a model value without a type can be compared with everything, and if n stands between A_1 and B_1, TLC can
 * have the set {A_1, n, B_1} without ever comparing A_1 with B_1. When it sorts a larger set with these members, it may do so, and fail.
 */
private void whole(long[] w, int m) { if (!apart()) return; Mould u = new Mould(this, new Mould.Known()); for (int i = 0; i < m; i++) if (!u.takes(form(w[i]))) throw no(); }
/** Whether TLC can compare two values of which one is a model value, see `Shape.meets`. */
private boolean meet(int f, int c) { int a = model(f), b = model(c); return a == b && (a != 0 || kind(f) == MOD || kind(c) == MOD) || a == 0 && kind(f) == MOD || b == 0 && kind(c) == MOD; }
/** `f.compareTo(c)` */
int compare(int f, int c) {
  if (cls(f) == cls(c)) return 0; looked++;
    f = list(f); c = list(c); int j = kind(f), k = kind(c);
    if (j == MOD || k == MOD) { if (!meet(f, c)) throw no(); return k != MOD ? -1 : j != MOD ? 1 : token(atom(f)) - token(atom(c)); }
  if (j <= STR) { if (j != k) throw no(); return j == INT ? Integer.compare(atom(f), atom(c)) : j == BOOL ? atom(f) - atom(c) : kept.order(atom(f)) - kept.order(atom(c)); }
  int m, d;
  if (sets(j)) {
    if (!sets(k)) throw no(); m = count(f); d = m - count(c); if (d != 0) return d; if (j == RANGE && k == RANGE) return Integer.compare(low(f), low(c));
    for (int i = 0; i < m; i++) if ((d = compare(member(f, i), member(c, i))) != 0) return d; return 0;
  }
  if (!functions(j) || !functions(k)) throw no(); m = count(f); d = m - count(c); if (d != 0 || m == 0) return d;
  boolean s = j <= INTERVAL, t = k <= INTERVAL; long x = s ? start(f) : 0, y = t ? start(c) : 0;
  if (s && t) { if (x != y) return x < y ? -1 : 1; }
  else if (s) for (int i = 0; i < m; i++) { int e = argument(c, i); if (kind(e) != INT) throw no(); long v = atom(e); if (x + i != v) return x + i < v ? -1 : 1; }
  else if (t) for (int i = 0; i < m; i++) { int e = argument(f, i); if (kind(e) != INT) throw no(); long v = atom(e); if (v != y + i) return v < y + i ? -1 : 1; }
  else if (j == RECORD && k == RECORD) { for (int i = 0; i < m; i++) if ((d = kept.order(atom(argument(f, i))) - kept.order(atom(argument(c, i)))) != 0) return d; }
  else for (int i = 0; i < m; i++) if ((d = compare(argument(f, i), argument(c, i))) != 0) return d;
  for (int i = 0; i < m; i++) if ((d = compare(entry(f, i), entry(c, i))) != 0) return d;
  return 0;
}
/** `f.equals(c)` */
boolean equal(int f, int c) {
  if (cls(f) == cls(c)) return true;
  // TLC compares two sets of the same kind part by part, in this order, and that can fail where their members can be compared, or the other way around.
  if (kind(f) == WRITTEN && kind(c) == WRITTEN && cell(f, 3) == cell(c, 3) && cell(f, 3) <= SUBSETS) {
    int n = parts(f); if (count(f) == 0 || count(c) == 0 || n != parts(c)) return false; if (cell(f, 3) == FUNCTIONS) { boolean a = count(list(form(cell(f, 4)))) == 0, b = count(list(form(cell(c, 4)))) == 0; if (a || b) return false; }
    for (int i = 0; i < n; i++) if (!equal(form(cell(f, 4 + i)), form(cell(c, 4 + i)))) return false; return true;
  }
  f = list(f); c = list(c); int j = kind(f), k = kind(c); if (j == MOD || k == MOD) { if (!meet(f, c)) throw no(); return false; } if (j <= STR) { if (j != k) throw no(); return false; }
  int m;
  if (sets(j)) { if (!sets(k)) throw no(); m = count(f); if (m != count(c) || j == RANGE && k == RANGE) return false; for (int i = 0; i < m; i++) if (!equal(member(f, i), member(c, i))) return false; return true; }
  if (!functions(j) || !functions(k)) throw no(); m = count(f); if (m != count(c)) return false; if (m == 0) return true;
  boolean s = j <= INTERVAL, t = k <= INTERVAL; long x = s ? start(f) : 0, y = t ? start(c) : 0;
  if (s && t) { if (x != y) return false; }
  else if (s || t) for (int i = 0; i < m; i++) { int e = argument(s ? c : f, i); if (kind(e) != INT) throw no(); if (atom(e) != (s ? x : y) + i) return false; }
  else if (j == RECORD && k == RECORD) { for (int i = 0; i < m; i++) if (argument(f, i) != argument(c, i)) return false; }
  else for (int i = 0; i < m; i++) if (!equal(argument(f, i), argument(c, i))) return false;
  for (int i = 0; i < m; i++) if (!equal(entry(f, i), entry(c, i))) return false;
  return true;
}
/**
 * Asks if TLC can't compare a value with one of the members of a set. A set that nobody has sorted yet is searched from its first member on, a sorted one by halves, and here it is always sorted. Without types both fail for the same values. But a model
 * value without a type can stand between x and a member of another type, and then only one of the two ways gets to that member.
 */
private void each(int s, int m, int x) { if (apart()) for (int i = 0; i < m; i++) compare(x, member(s, i)); }
/**
 * Whether there can be three values of which TLC can compare the second one with both others, but not the first one with the third one: model values with and without a type, or functions over 0..2, {0, 1, 2} and {m, 1, 2}, see `Mixed.apart`.
 */
private boolean apart() { return ((base == null ? this : base).numbers & (base == null ? this : base).named) != 0 || types() == 3; }
/** How many arguments there were in functions whose arguments are numbers in a list, and in those with a model value among them, one bit for each number: only functions with equally many are compared further. Whoever finds a value also finds what stands here about it. */ private volatile long numbers, named;
/** `s.member(x)` */
/** Members that are looked at one after the other. */ private static final int FEW = 16;
/** Whether a value is of the type that all members of a set have. Then TLC can compare it with each of them, and only one of its class is equal to it. The set has members. */
private boolean kin(int s, int x) { return kind(s) == SET && type(s) != 0 && type(form(cells[s + 2])) == type(x); }
/** The same if the set has only a few: whether one of them is of the class of `x`. */
private boolean near(int s, int m, int x) { int c = cls(x); long[] p = cells; for (int i = s + 2, e = i + m; i < e; i++) if ((int) p[i] == c) return true; return false; }
/**
 * Whether a value is a member.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `member`, from src/value.blood.
 */
boolean has(int s, int x) {
  if (kind(s) == RANGE) { if (kind(x) == INT) return atom(x) >= low(s) && atom(x) <= high(s); if (low(s) <= high(s) && (kind(x) != MOD || model(x) != 0)) throw no(); return false; }
  if (kind(s) != SET) throw no(); int m = count(s); if (m == 0) return false; boolean one = kin(s, x); if (one && m <= FEW) return near(s, m, x); if (!one) each(s, m, x);
  int lo = 0, hi = m; while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, member(s, i)); if (d == 0) return true; if (d < 0) hi = i; else lo = i + 1; } return false;
}
/** `ValueVec.sort(true)`: the first of equal ones stays. Answers how many are left. */
private int sort(int[] p, int m) { return sort(p, m, 0); }
/**
 * The same if the first `had` of them are the members of a set, in its order. TLC puts each of these behind the ones before it again: that changes nothing, and it can't fail there. Neighbors in a set were compared when it was made, and whoever can
 * be compared with one of two values that were compared can be compared with the other one, too: an error only comes from two atoms of different kinds, at the first place where two values differ.
 */
private int sort(int[] p, int m, int had) {
  int n = had > 0 ? had : m == 0 ? 0 : 1;
  for (int i = n; i < m; i++) {
    int e = p[i], d = 0, j = 0, lo = 0, hi = n; while (lo < hi) { j = lo + (hi - lo >> 1); d = compare(e, p[j]); if (d == 0) break; if (d < 0) hi = j; else lo = j + 1; }
    if (d == 0) continue; if (d > 0) j++; for (int q = n; q > j; q--) p[q] = p[q - 1]; p[j] = e; n++;
  }
  return n;
}
/** The set of these. */
int listed(int[] p, int m) { return tuple(SET, p, sort(p, m)); }
/** The same for {a, b, ...}, where TLC still has all of them: see `Questions.hides`. */
int enumerated(int[] f) { int[] p = f.clone(); int n = sort(p, p.length); if (n < f.length) for (int x : f) { boolean same = false; for (int i = 0; i < n && !same; i++) same = p[i] == x; if (!same) throw no(); } return tuple(SET, p, n); }
private static final int MANY = 1 << 12;
private void both(int a, int b) { if (!set(a) || !set(b) || count(a) > MANY || count(b) > MANY) throw no(); }
/** `a.cup(b)`, and sorted. */
int cup(int a, int b) {
both(a, b); int m = count(a), k = count(b), n = m; if (m == 0) return b; if (k == 0 && kind(a) == SET) return a;
if (kind(a) == SET && kind(b) == SET && type(a) != 0 && type(a) == type(b)) {
  // All of them can be compared. Those of `b` come in order, so each one stands behind the one before it.
  long[] w = aside(m + k), q = cells; System.arraycopy(q, a + 2, w, 0, m); int at = 0;
  for (int i = b + 2, e = i + k; i < e; i++) {
    long v = q[i]; int x = form(v); if (m <= FEW && near(a, m, x)) continue; int lo = at, hi = n; boolean there = false; while (lo < hi && !there) { int j = lo + (hi - lo >> 1), d = compare(x, form(w[j])); if (d == 0) there = true; else if (d < 0) hi = j; else lo = j + 1; }
    if (there) continue; System.arraycopy(w, lo, w, lo + 1, n - lo); w[lo] = v; n++; at = lo + 1;
  }
  return n == m ? a : put(n, type(a));
}
int[] p = new int[m + k]; for (int i = 0; i < m; i++) p[i] = member(a, i);
  for (int i = 0; i < k; i++) { int e = member(b, i); if (!has(a, e)) p[n++] = e; } return n == m ? tuple(SET, p, m) : tuple(SET, p, sort(p, n, m));
}
/** `a.cap(b)`; with `in` = false `a.diff(b)`. */
int cap(int a, int b, boolean in) {
  both(a, b); int m = count(a), n = 0; if (kind(a) == SET) { long[] w = aside(m), q = cells; for (int i = a + 2, e = i + m; i < e; i++) if (has(b, form(q[i])) == in) w[n++] = q[i]; return n == m ? a : some(a, n); }
  int[] p = new int[m]; for (int i = 0; i < m; i++) { int e = member(a, i); if (has(b, e) == in) p[n++] = e; } return tuple(SET, p, n); }
/** Of the members of `a` those that stand in `aside`. */
private int some(int a, int n) { return put(n, n == 0 ? NONE : type(a) != 0 ? type(a) : -1); }
/**
 * S \cup {x}, without a set for x. TLC looks for x with the same steps when it asks whether it is there, and when it sorts the result.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `H_ADD`, from src/held.blood.
 */
int with(int a, int x) {
  if (!set(a) || count(a) > MANY) throw no(); int m = count(a); if (m == 0 || kind(a) != SET) return cup(a, tuple(SET, new int[] {x}, 1)); boolean one = kin(a, x); if (one && m <= FEW && near(a, m, x)) return a; if (!one) each(a, m, x);
  int lo = 0, hi = m; while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, form(cells[a + 2 + i])); if (d == 0) return a; if (d < 0) hi = i; else lo = i + 1; }
  long[] w = aside(m + 1), q = cells; System.arraycopy(q, a + 2, w, 0, lo); w[lo] = word(x); System.arraycopy(q, a + 2 + lo, w, lo + 1, m - lo); return put(m + 1, one ? type(a) : -1);
}
/** S \ {x}, in the same way. TLC asks for each member of S whether it is in {x}. */
int without(int a, int x) {
  if (!set(a) || count(a) > MANY) throw no(); int m = count(a), n = 0; if (m == 0 || kind(a) != SET) return cap(a, tuple(SET, new int[] {x}, 1), false);
  boolean one = kin(a, x); int c = cls(x); long[] w = aside(m), q = cells; for (int i = a + 2, e = i + m; i < e; i++) if ((int) q[i] != c && (one || compare(form(q[i]), x) != 0)) w[n++] = q[i]; return n == m ? a : some(a, n);
}
/**
 * UNION of a set of sets, if TLC has a list of each of them. It compares each member with all that it has so far, and keeps the first of equal ones, in the order in which it found the sets. Here they are sorted. So this asks if some can't be compared, or if two equal ones
 * are not written in the same way.
 */
int union(int a) {
  if (kind(a) != SET || count(a) > MANY) throw no(); int m = count(a), n = 0; for (int i = 0; i < m; i++) { int s = member(a, i); if (kind(s) != SET) throw no(); n += count(s); if (n > MANY) throw no(); }
  int[] p = new int[n]; n = 0; for (int i = 0; i < m; i++) { int s = member(a, i); for (int j = 0, k = count(s); j < k; j++) p[n++] = member(s, j); }
  for (int f : p) if (type(f) == 0 || type(f) != type(p[0])) throw no(); return enumerated(p);
}
/** `a.isSubsetEq(b)` */
boolean within(int a, int b) { both(a, b); for (int i = 0, m = count(a); i < m; i++) if (!has(b, member(a, i))) return false; return true; }
/** The place of an argument, or -1 if the function has none like that. */
private int place(int f, int x) {
  int m = count(f), k = kind(f);
  switch (k) {
    case TUPLE: case INTERVAL: { if (kind(x) != INT) throw no(); long i = (long) atom(x) - start(f); return i >= 0 && i < m ? (int) i : -1; }
    case RECORD: { if (kind(x) != STR) throw no(); for (int i = 0; i < m; i++) if (argument(f, i) == x) return i; return -1; }
    case FUNCTION: { if (apart() && !kin(domain(f), x)) for (int i = 0; i < m; i++) compare(x, argument(f, i)); int lo = 0, hi = m; while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, argument(f, i)); if (d == 0) return i; if (d < 0) hi = i; else lo = i + 1; } return -1; }
    default: throw no();
  }
}
/**
 * `f @@ g`. TLC looks for each argument of g among those of f, and then puts all of them in order: it makes the result anew, also if g adds nothing. Both have their arguments in order, so here each one of g is looked for by halves, behind the one before it. That compares it with both of its
 * neighbors, and if TLC can compare these, it can compare all of them, see `sort`. Where that's not so, see `apart`, or where TLC compares sets by what they were made of, see `equal`, it is compared with all of them, as in TLC. So the arguments don't need to have one type: messages are often
 * records with different fields.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `combine`, from src/value.blood.
 */
int merge(int f, int g) {
  if (!function(f) || !function(g)) throw no(); int a = domain(f), b = domain(g), m = count(f), n = count(g), k = m, from = 0; if (m > MANY || n > MANY) throw no(); boolean all = (base == null ? this : base).written || apart();
  int[] d = new int[m + n], v = new int[m + n]; for (int i = 0; i < m; i++) { d[i] = member(a, i); v[i] = entry(f, i); }
  for (int j = 0; j < n; j++) {
    int y = member(b, j), lo = from, hi = k; if (all && !kin(a, y)) for (int i = 0; i < m; i++) equal(y, member(a, i)); boolean there = false; while (lo < hi && !there) { int i = lo + (hi - lo >> 1), c = compare(y, d[i]); if (c == 0) { there = true; lo = i; } else if (c < 0) hi = i; else lo = i + 1; }
    if (!there) { System.arraycopy(d, lo, d, lo + 1, k - lo); System.arraycopy(v, lo, v, lo + 1, k - lo); d[lo] = y; v[lo] = entry(g, j); k++; } from = lo + 1;
  }
  return over(FUNCTION, tuple(SET, d, k), Arrays.copyOf(v, k));
}
/** What a function gives for an argument that it has. */
int apply(int f, int x) { int i = place(f, x); if (i < 0) throw no(); return entry(f, i); }
/** [f EXCEPT ![x] = g] for an argument that it has. */
int except(int f, int x, int g) {
  int i = place(f, x); if (i < 0) throw no(); int m = count(f), t = type(entry(f, i)) == type(g) ? type(f) : -1; long v = word(g); long[] p = space(m + 1); int o = at; System.arraycopy(cells, f + 2, p, o, m + 1); p[o + 1 + i] = v;
  return here(kind(f), m, run(NOTHING, p, o + 1, o + 1 + m), t);
}

/*
 * What TLC's operators for sequences make of tuples. They ask for everything else: TLC takes a function over 1..n for a sequence, too, and some of them do something with strings.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the new row is made from the old one, from src/seqs.blood, `work_out`.
 */
private void row(int f) { if (kind(f) != TUPLE) throw no(); }
/** The type of all sequences whose elements have the type of `x`, but the empty one; 0 if it has none. */
private int rows(int x) { int t = type(x); return t == 0 ? 0 : type(type(FUNCTION, INT), t); }
/** `Append(f, x)` */
int append(int f, int x) {
  row(f); int m = count(f), t = rows(x); long d = numbers(m + 1), v = word(x); long[] p = space(m + 2); int o = at; p[o] = d; System.arraycopy(cells, f + 3, p, o + 1, m); p[o + 1 + m] = v;
  return here(TUPLE, m + 1, run(run(f), v), t != 0 && (m == 0 || type(f) == t) ? t : -1);
}
/** `SubSeq(f, from, to)` */
int part(int f, int from, int to) {
  row(f); int n = count(f), m = to - from + 1; if (from > to) return tuple(TUPLE, new int[0], 0); if (from < 1 || to > n) throw no(); if (m == n) return f;
  int t = rows(entry(f, from - 1)); long d = numbers(m); long[] p = space(m + 1); int o = at; p[o] = d; System.arraycopy(cells, f + 2 + from, p, o + 1, m); return here(TUPLE, m, run(NOTHING, p, o + 1, o + 1 + m), t != 0 && type(f) == t ? t : -1);
}
/** `Tail(f)` */
int tail(int f) { row(f); int m = count(f); if (m == 0) throw no(); return part(f, 2, m); }
/** `f \o g` */
int concat(int f, int g) {
  row(f); row(g); int m = count(f), n = count(g); if (m == 0) return g; if (n == 0) return f; int t = rows(entry(f, 0)); long d = numbers(m + n); long[] p = space(m + n + 1); int o = at; p[o] = d; System.arraycopy(cells, f + 3, p, o + 1, m); System.arraycopy(cells, g + 3, p, o + 1 + m, n);
  return here(TUPLE, m + n, run(run(f), p, o + 1 + m, o + 1 + m + n), t != 0 && type(f) == t && type(g) == t ? t : -1);
}
/** A function of the form `kind` with these words in front of its values: names, or the forms of its arguments, or the first number. */
int function(int kind, int[] head, int[] vals) {
  int m = vals.length, d; if (kind == INTERVAL) d = range(head[0], head[0] + m - 1); else { if (kind == RECORD) { head = head.clone(); for (int i = 0; i < m; i++) head[i] = atom(STR, head[i]); } d = tuple(SET, head, m); } return over(kind, d, vals);
}
/** The same with a domain that is there. */
int over(int kind, int domain, int[] vals) { long[] w = new long[vals.length + 1]; w[0] = word(domain); for (int i = 0; i < vals.length; i++) w[1 + i] = word(vals[i]); return add(kind, vals.length, w); }
/** What a permutation of the model values makes of a value; `to` has the place of the other one for each of them, `Keys` keeps the results. */
int permute(int f, int[] to, java.util.function.IntUnaryOperator part) {
  f = list(f); int m = count(f), k = kind(f);
  switch (k) {
    case INT: case BOOL: case STR: case RANGE: return f;
    case MOD: { int x = atom(f); return to[x] == x ? f : atom(MOD, to[x]); }
    default: {
      int[] v = new int[m]; boolean other = false; for (int i = 0; i < m; i++) { int x = k == SET ? member(f, i) : entry(f, i); v[i] = part.applyAsInt(x); other |= v[i] != x; }
      if (k == SET) return other ? listed(v, m) : f; if (k != FUNCTION) return other ? over(k, domain(f), v) : f;
      int[] d = new int[m]; boolean moved = false; for (int i = 0; i < m; i++) { int x = argument(f, i); d[i] = part.applyAsInt(x); moved |= d[i] != x; }
      if (!other && !moved) return f;
      // The arguments get another order. No two of them are equal, so any way to sort them gives the same.
      if (moved) for (int i = 1; i < m; i++) { int x = d[i], y = v[i], j = i; while (j > 0 && compare(x, d[j - 1]) < 0) { d[j] = d[j - 1]; v[j] = v[j - 1]; j--; } d[j] = x; v[j] = y; }
      return function(k, d, v);
    }
  }
}
/** TLC's fingerprint of a value, behind what `fp` has already. It only reads, so several threads can do that. */
  long print(int f, long fp) {
    f = list(f); int m = count(f), kind = kind(f);
    switch (kind) {
      case INT: return FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), atom(f));
      case BOOL: return FP64.Extend(FP64.Extend(fp, ValueConstants.BOOLVALUE), atom(f) != 0 ? 't' : 'f');
      case STR: { String s = kept.name(atom(f)).toString(); return FP64.Extend(FP64.Extend(FP64.Extend(fp, ValueConstants.STRINGVALUE), s.length()), s); }
      case MOD: return FP64.Extend(FP64.Extend(fp, ValueConstants.MODELVALUE), ModelValue.mvs[atom(f)].val.getTok());
      case RANGE: { int k = count(f), a = low(f); fp = FP64.Extend(FP64.Extend(fp, ValueConstants.SETENUMVALUE), k); for (int i = 0; i < k; i++) fp = FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), a + i); return fp; }
      case SET: fp = FP64.Extend(FP64.Extend(fp, ValueConstants.SETENUMVALUE), m); for (int i = 0; i < m; i++) fp = print(member(f, i), fp); return fp;
      default: {
        fp = FP64.Extend(FP64.Extend(fp, ValueConstants.FCNRCDVALUE), m); int a = kind == INTERVAL ? low(domain(f)) : 1;
        for (int i = 0; i < m; i++) { fp = kind == FUNCTION || kind == RECORD ? print(argument(f, i), fp) : FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), a + i); fp = print(entry(f, i), fp); }
        return fp;
      }
    }
  }

  // ---------------------------------------------------------------- questions

  /** Something that the code can ask about two words. The answer depends on nothing else, and working it out changes nothing. */
  abstract static class Question {
    int number; /** Whether there always is an answer. */ boolean sure; /** Whether it is about something that TLC does at some time, nobody knows when: then it is asked again as often as it takes. */ boolean waits;
    /** `NO` where TLC has to do it itself; also for whatever this throws, but `Full`. */
    abstract long answer(long a, long b);
    /** The same for one of several workers, on its own view of the values and without the monitor. `LATER` where it needs that, and where TLC has to do it itself: then `answer` comes. */
    long beside(Terms t, long a, long b) { return LATER; }
  }
  static final long LATER = NO + 1;
  private final List<Question> questions = new ArrayList<>();
  int number(Question q) { if (q.number == 0) { questions.add(q); q.number = questions.size(); } return q.number; }
  /** Two words as one: a number that stands for both. */
  final Pair pair;
  /** Who made the questions. */
  Questions about;
  final class Pair extends Question {
    /** The two words of each pair, in pieces that stay where they are: some workers read them while others make new ones. The first piece has 64 pairs, and each one has room for twice as many as the one before it. */
    private final long[][] pieces = new long[24][]; private int m, rooms;
    private Pair() { sure = true; }
    private int piece(int p) { return 25 - Integer.numberOfLeadingZeros(p + 64); } private int place(int p, int piece) { return 2 * (p + 64 - (64 << piece)); }
    private long made(int p, long x, long y) { int k = piece(p), i = place(p, k); long[] l = pieces[k]; l[i] = x; l[i + 1] = y; return p; }
    @Override long answer(long x, long y) { return made(m++, x, y); }
    @Override long beside(Terms t, long x, long y) { if (t.next == t.until && !t.pairs()) throw new Crowd(); return made(t.next++, x, y); }
    /** So many there may be now. */ private int most() { return (64 << rooms) - 64; }
    /** Makes room for `n` more; true if there is none. */
    private boolean full(int n) {
      while (m + n > most()) { long need = 1024L << rooms; if (rooms == pieces.length || rooms > 0 && !share.has(need)) return true; try { pieces[rooms] = new long[128 << rooms]; } catch (OutOfMemoryError e) { return true; } if (rooms++ > 0) share.take(need); } return false;
    }
    long first(long p) { int k = piece((int) p); return pieces[k][place((int) p, k)]; }
    long second(long p) { int k = piece((int) p); return pieces[k][place((int) p, k) + 1]; }
  }
  /** Numbers of pairs that only this worker gives away. If two workers make the same pair at once, it can have two numbers: then somebody asks once more about it, and nothing else comes of it. */ private int next, until, drops; private static final int PAIRS = 64;
  private boolean pairs() { synchronized (base) { if (pair.full(PAIRS)) return false; next = pair.m; until = pair.m += PAIRS; return true; } }

  /** The answers, for the machine code: behind four words, the first of them with the number of places less one and the second one with the address of `cells`, four for each place: a, b, the question (0 for an empty place), the answer. */
  long[] table = new long[4 + 4 * 256]; private int used; { table[0] = 255; }
  /** The last question that TLC had to answer itself. */
  long no;
  /** How often all answers were dropped for want of memory. */
  int dropped;
  static final long MIX = Pack.MIX;
  static long hash(long k, long a, long b) { long h = (a ^ k * 0xff51afd7ed558ccdL) * MIX; h = (h ^ h >>> 32 ^ b) * MIX; return h ^ h >>> 32; }
  private int find(long[] t, long k, long a, long b) { long m = t[0], i = hash(k, a, b) & m; for (; ; i = i + 1 & m) { int p = (int) (4 + 4 * i); if (t[p + 2] == 0) return -p; if (t[p + 2] == k && t[p] == a && t[p + 1] == b) return p; } }
  /**
   * The same while other workers write answers, too: the number of the question comes last, so whoever sees it sees the rest of its place. Where somebody is about to write (`TAKEN`), this waits for the few instructions that it takes: it can be the answer that is looked for, and no question may have two.
   */
  private static int look(long[] t, long k, long a, long b) {
    long m = t[0], i = hash(k, a, b) & m;
    for (; ; i = i + 1 & m) {
      int p = (int) (4 + 4 * i), q = Machine.answered(t, p + 2); for (int n = 0; q == TAKEN; q = Machine.answered(t, p + 2)) if (++n > 100) Thread.yield();
      if (q == 0) return -p; if (q == (int) k && t[p] == a && t[p + 1] == b) return p;
    }
  }
  /** Stands for the question at a place that somebody has taken, until the rest is there. No question has this number. */ private static final int TAKEN = Integer.MAX_VALUE;
  /** Writes an answer while others do the same. The place belongs to whoever takes it first. False if the answer is there already. */
  private static boolean write(long[] t, long k, long a, long b, long v) {
    int p; do if ((p = look(t, k, a, b)) > 0) return false; while (!Machine.claim(t, 2 - p, TAKEN)); p = -p; t[p] = a; t[p + 1] = b; t[p + 3] = v; Machine.answer(t, p + 2, k); return true;
  }
  /** The answer to question `k`. */
  long ask(long k, long a, long b) {
    int p = crowd ? look(table, k, a, b) : find(table, k, a, b); if (p > 0) { if (table[p + 3] == NO) no = k; return table[p + 3]; }
    if (k == pair.number && pair.full(1)) { drop(); return 0; } // as below
    boolean was = anew; anew = false;
    int d = dropped; soon = false; long v = answer(k, a, b); if (v == NO) { no = k; if ((soon || anew) && dropped == d) again.add(new long[] {k, a, b, anew ? -1 : 0}); } boolean open = soon || anew; anew |= was; if (Run.MACHINE == 2 && k != pair.number && dropped == d && !open) { long u = answer(k, a, b); if (u != v && dropped == d) throw new IllegalStateException("another answer the second time: " + v + " and " + u + " for " + Questions.what(this, k)); }
    if (dropped != d) return v; // code that has worked it out needed more room than there was, so `a` and `b` can stand for something else by now
    p = -(crowd ? look(table, k, a, b) : find(table, k, a, b)); if (p < 0) return table[-p + 3]; // somebody has asked it meanwhile
    if ((used + 1) * 2L > table[0] + 1) {
      // Whoever has asked holds numbers of pairs that stand for something else from now on. It has to start again, and to ask again: `dropped` tells it.
      if (gone > used / 2 ? !filled(table.length) : !wider()) { drop(); return v; }
      p = -find(table, k, a, b);
    }
    if (crowd) { if (write(table, k, a, b, v)) used++; return v; } table[p] = a; table[p + 1] = b; table[p + 3] = v; used++; table[p + 2] = k; return v;
  }
  /** How many answers are being worked out, each of them for the one before. */
  private int depth;
  private long answer(long k, long a, long b) {
    if (!Run.COUNTS) return answer1(k, a, b); long was = within, t = System.nanoTime(); within = 0; try { return answer1(k, a, b); }
    finally { long x = System.nanoTime() - t; took(k, x - within, 1); within = was + x; }
  }
  /** For the report: the time in each question itself, without others that it asks, and how often; and the time in those. */
  private long[] took = new long[64], times = new long[64]; private long within;
  List<String> report() { List<String> l = new ArrayList<>(); for (int i = 1; i <= questions.size() && i < took.length; i++) if (took[i] >= 1000000) l.add(took[i] / 1000 + "\t" + times[i] + "\t" + (about == null ? "question " + i : about.place(questions.get(i - 1)))); return l; }
  private long answer1(long k, long a, long b) { if (depth >= 200) return NO; depth++; Question q = questions.get((int) k - 1); try { if (!q.sure) Run.slips(); return q.answer(a, b); } catch (Full e) { throw e; } catch (IllegalStateException e) { if (q.sure) throw e; Run.slip(e, "in an answer"); return NO; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); return NO; } finally { depth--; } }
  /**
   * The table never gets more than about so many places: a 32nd of the heap. When it is full, everything is forgotten. Most answers are about the state that the code is at, or about one that is near: in the models with the most answers, 4 million places are as
   * fast as 64 million, and the states need the memory more. `-Dstla.compile.answers=N`, for tests.
   */
  private static final int MOST = Integer.getInteger("stla.compile.answers", (int) Long.highestOneBit(Math.max(1 << 14, Math.min(1 << 26, Engine.heap() >> 10))));
  private boolean wider() { long need = (table.length - 4) * 16L; if (!share.has(need) || table[0] >= MOST || !filled(4 + (table.length - 4) * 2)) return false; share.take(need); return true; }
  /** Puts all answers into a new table of this length, without the places that nobody finds any more. */
  private boolean filled(int n) {
    long[] t; try { t = new long[n]; } catch (OutOfMemoryError e) { return false; }
    t[0] = (n - 4) / 4 - 1; place(t); used -= gone; gone = 0;
    // Other workers can write into the old one meanwhile. What gets there too late is asked for again.
    for (int p = 4; p < table.length; p += 4) { int k = crowd ? Machine.answered(table, p + 2) : (int) table[p + 2]; if (k <= 0 || k == TAKEN) continue; int q = -find(t, k, table[p], table[p + 1]); if (q < 0) continue; t[q] = table[p]; t[q + 1] = table[p + 1]; t[q + 2] = k; t[q + 3] = table[p + 3]; }
    table = t; if (crowd) answers = t; return true;
  }
  /** Whether TLC has to do something once, and after that there is an answer: it lists one of its constants. */
  boolean soon; private List<long[]> again = new ArrayList<>();
  /**
   * Whether TLC has to make a string first. In many specifications every state has new ones, so nobody asks for them again by himself: the answer is forgotten before the next state, and who needs it asks once more. The place keeps a number that no question has, because others can stand behind it.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `answer` in src/tables.blood, which doesn't remember what makes a string.
   */
  boolean anew; private int gone; private static final long GONE = -1;
  /** Asks these questions once more, some times. Only before the code of a state or of several states begins: what one of them has found stays as it is until it is done. */
  void again() {
    if (again.isEmpty()) return; List<long[]> l = again; again = new ArrayList<>(); int d = dropped;
    for (long[] x : l) {
      if (x[3] < 0) { int p = find(table, x[0], x[1], x[2]); if (p > 0 && table[p + 3] == NO) { table[p + 2] = GONE; gone++; } continue; }
      soon = false; long v = answer(x[0], x[1], x[2]); if (dropped != d) return; int p = find(table, x[0], x[1], x[2]); if (p > 0) table[p + 3] = v; if (v == NO && soon && (++x[3] < 5 || questions.get((int) x[0] - 1).waits)) again.add(x);
    }
  }
  /** Whether other workers read the table at this moment. They look at the number of the question first, so that is written last, with a release (`Machine.answer`), and the code reads it with an acquire: with it, a worker also sees the cells of the value that the answer stands for. The cells never move meanwhile. */
  private boolean crowd;
  /** There is no room for an answer unless all others are forgotten, and that is not possible while other workers read them. Nobody but {@link #shared} knows this one. */
  static final class Crowd extends Error { Crowd() { super("no room for an answer"); } }
  /** For the view of a worker: something that only `base` can do, while the others go on. Nothing moves. */
  <T> T under(java.util.function.Supplier<T> s) { synchronized (base) { boolean was = base.crowd; base.crowd = true; try { return s.get(); } finally { base.crowd = was; } } }
  /** What {@link #missed} does, for one of several workers while the others go on: it has the monitor of this object. False if there is no room for the answer now. */
  boolean shared(long[] w, int at) { crowd = true; try { ask(w[at + 2], w[at], w[at + 1]); return true; } catch (Crowd | Full e) { return false; } finally { crowd = false; } }
  /**
   * The same on the view of a worker, which has no monitor. If two of them work out the same answer, the first one stays, and a value that is made twice has one number. Whatever fails here comes up again under the monitor, for the worker that has asked.
   */
  boolean asked(long[] w, int at) {
    long k = w[at + 2], a = w[at], b = w[at + 1], v = LATER; if (look(table = base.answers, k, a, b) > 0) return true;
    // A question that came up since the phase began is not in `all`.
    if (k <= all.length) try { Run.slips(); long t = Run.COUNTS ? System.nanoTime() : 0; v = all[(int) k - 1].beside(this, a, b); if (Run.COUNTS && v != LATER) took(k, System.nanoTime() - t, 1); }
    catch (Crowd | Full | OutOfMemoryError e) { return false; } catch (IllegalStateException e) { Run.slip(e, "in an answer beside the others"); } catch (RuntimeException | StackOverflowError e) { Run.mine(e); }
    // Whether TLC has to do it, and whether somebody has to ask again later, is only decided there: see `soon` and `anew`.
    if (v == LATER || v == NO || TWICE) synchronized (base) { try { if (!base.shared(w, at)) return false; if (v != LATER && v != NO && k != pair.number) base.same(k, a, b, v); return true; } finally { table = base.table; } }
    if (rest == 0 && (rest = base.rests()) == 0) return false; if (write(table = base.answers, k, a, b, v)) rest--; return true;
  }
  /** For the code of a question that a worker runs beside the others, see {@link Alone}: registers that nobody uses, because the same code can come up again in what it asks; how deep that is; and how often there was such code. */
  private final ArrayDeque<long[]> free = new ArrayDeque<>(); final long[] none = new long[8]; int deep, turns;
  long[] registers(int n) { long[] r = free.poll(); return r == null || r.length < n ? new long[n] : r; }
  void registers(long[] r) { free.push(r); }
  long[] cells() { return cells; }
  /** For tests, when nobody else is at work: every value that is there can be found without the monitor. */
  void finds() {
    look(); long v = visits; for (int f = 1; f < base.end; ) { if (cells[f] < 0) { f -= (int) cells[f]; continue; } int k = kind(f), c = count(f), l = k <= MOD ? 1 : k == RANGE ? 2 : k == SET ? c : k == WRITTEN ? 2 + base.parts(f) : 1 + c; if (k != WRITTEN && add(k, c, Arrays.copyOfRange(cells, f + 2, f + 2 + l)) != f) throw new IllegalStateException("another number for a value"); f += l + 2; }
    if (visits != v) throw new IllegalStateException("a value that nobody finds without the monitor");
  }
  /** For tests: what `asked` has found, in the table that this worker looks at now. */
  long said(long k, long a, long b) { return table[look(table, k, a, b) + 3]; }
  /** So many answers more this worker may write before it has to ask for room again; `gives` gives them back after a phase. */ private int rest;
  /** Room for some answers of one worker: the table is never more than half full. 0 if there is none. */
  private synchronized int rests() {
    crowd = true; try { long half = table[0] + 1 >> 1; if (used >= half) { if (gone > used / 2 ? !filled(table.length) : !wider()) return 0; half = table[0] + 1 >> 1; } int r = (int) Math.max(1, Math.min(64, half - used >> 5)); used += r; return r; } finally { crowd = false; }
  }
  /** After a phase, when nobody else is at work: what it has not used, and the arrays, so that nobody keeps old ones. */
  void gives() { synchronized (base) { base.visits += visits; visits = 0; base.many -= extra; extra = 0; base.used -= rest; rest = 0; cells = table = base.shown = base.answers = null; base.known = null; for (int i = 1; i < times.length; i++) if (times[i] > 0) { base.took(i, took[i], times[i]); took[i] = times[i] = 0; } } }
  private void took(long k, long t, long n) { int i = (int) k; if (i >= took.length) { took = Arrays.copyOf(took, 2 * i); times = Arrays.copyOf(times, 2 * i); } took[i] += t; times[i] += n; }
  /** `-Dstla.compile.crew.twice=true`, for tests: what a worker works out beside the others is worked out once more under the monitor, and after each phase everything is looked through, see `sound`. The code for each state alone, which `stla.compile.machine=2` compares with TLC, has no crew. */
  static final boolean TWICE = Boolean.getBoolean("stla.compile.crew.twice");
  /** For tests, when nobody else is at work: each value is there once and can be found, its class is the first one that is equal to it, and no question has two answers. */
  void sound() {
    Map<String, Integer> had = new HashMap<>(); int m = 1, own = 0; BitSet given = new BitSet(), firsts = new BitSet(); for (int c : classes) if (c != 0) firsts.set(c);
    for (int f = 1; f < end; m++) {
      if (cells[f] < 0) { f -= (int) cells[f]; m--; continue; } int k = kind(f), c = count(f), l = k <= MOD ? 1 : k == RANGE ? 2 : k == SET ? c : k == WRITTEN ? 2 + parts(f) : 1 + c; long[] w = Arrays.copyOfRange(cells, f + 2, f + 2 + l); Integer o = had.put(k + " " + c + " " + Arrays.toString(w), f);
      if (o != null) throw new IllegalStateException("a value has two numbers: " + tlc(o) + ", " + o + " and " + f); int i = (int) (cells[f] >>> 32); if (i <= 0 || i >= n || given.get(i)) throw new IllegalStateException("a value with the number of another one, or with none"); given.set(i);
      if (find(k, c, w, 0, l, hash(k, c, k < SET ? 0 : run(NOTHING, w, k == SET ? 0 : 1, l), w, 0, l)) != f) throw new IllegalStateException("a value that nobody finds: " + tlc(f)); if (k > MOD && k != WRITTEN && cls(f) == f) { own++; if (!firsts.get(f)) throw new IllegalStateException("a class that nobody finds: " + tlc(f)); } if (cls(f) != first(f)) throw new IllegalStateException("another class for " + tlc(f)); if (k == FUNCTION && c > 0) { int d = domain(f), z = kind(d) == SET ? kind(member(d, 0)) : INT; if (z == INT && (numbers >>> Math.min(c, 63) & 1) == 0 || z == MOD && (named >>> Math.min(c, 63) & 1) == 0) throw new IllegalStateException("nobody knows of the arguments of " + tlc(f)); }
      if (type(f) != type(k, c, w, 0)) throw new IllegalStateException("another type for " + tlc(f)); f += l + 2;
    }
    Types y = types; Set<Long> pairs = new HashSet<>(); BitSet numbered = new BitSet(); for (int i = 0; i < y.keys.length; i++) if (y.numbers[i] != 0) { int x = y.numbers[i]; if (x < NEXT || x >= typed || numbered.get(x) || !pairs.add(y.keys[i]) || y.find(y.keys[i], Types.hash(y.keys[i])) != x) throw new IllegalStateException("a type with the number of another one, with two, or that nobody finds"); numbered.set(x); }
    if (m > n) throw new IllegalStateException("more values than numbers"); int places = 0; for (int f : forms) if (f != 0) places++;
    if (firsts.cardinality() != own || own > many || places != m - 1 || (n + many) * 4L > forms.length * 3L + 4L * LOCKS) throw new IllegalStateException(own + " classes, " + firsts.cardinality() + " of them in their table, and " + places + " values in tables with " + forms.length + " places, but " + many + " and " + (m - 1) + " were counted"); if (shown != null && (shown != runs || known != forms || answers != table)) throw new IllegalStateException("workers look into an old table"); had.clear(); int answers = 0;
    for (int p = 4; p < table.length; p += 4) { long k = table[p + 2]; if (k == 0) continue; answers++; if (k == GONE) continue; if (k < 0 || k > questions.size()) throw new IllegalStateException("a place without a question"); if (had.put(k + " " + table[p] + " " + table[p + 1], p) != null) throw new IllegalStateException("a question with two answers: " + Questions.what(this, k)); if (find(table, k, table[p], table[p + 1]) != p) throw new IllegalStateException("an answer that nobody finds"); }
    if (answers > used) throw new IllegalStateException("more answers than somebody has counted: " + answers + " and " + used);
  }
  /** For tests: what a worker has worked out beside the others has to be the same as under the monitor. */
  private void same(long k, long a, long b, long v) { int p = look(table, k, a, b); if (p > 0 && table[p + 3] != v) throw new IllegalStateException("another answer beside the others: " + v + " and " + table[p + 3] + " for " + Questions.what(this, k)); }
  /** Forgets all answers, and with them the pairs. */
  private void drop() { if (crowd) throw new Crowd(); again.clear(); Arrays.fill(table, 4, table.length, 0); used = gone = 0; pair.m = 0; dropped++; }
  /** Answers what the machine code has missed: the question stands in `w`, see {@link Code#ask}. */
  void missed(long[] w, int at) { int o = Run.doing(Run.ASKING); try { ask(w[at + 2], w[at], w[at + 1]); } finally { Run.doing(o); } }
}
