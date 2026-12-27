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
  static final int INT = 1, BOOL = 2, STR = 3, MOD = 4, RANGE = 5, SET = 6, TUPLE = 7, INTERVAL = 8, RECORD = 9, FUNCTION = 10;
  /** There is no room for another value. All states have to go back to TLC. */
  static final class Full extends RuntimeException { Full() { super("full", null, false, false); } }
  /** Whether that has happened. */
  boolean full;
  private Full full() { full = true; return new Full(); }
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
  private Value[] values = new Value[256]; private int n = 1;
  /** Places with the number of a form, and with that of a class; 0 for an empty one. */
  private int[] forms = new int[512], classes = new int[512]; private int many;
  /** The memory for all of this, together with the states of the store. */
  final Share share;
  final Lists lists = new Lists(this);
  Terms(Kept kept, long bytes) { this.kept = kept; share = new Share(bytes); pair = new Pair(); number(pair); place(table); }

  // ---------------------------------------------------------------- values

  static int form(long w) { return (int) (w >>> 32); }
  long word(int f) { return (long) f << 32 | cls(f); }
  int cls(int f) { return (int) cells[f]; }
  int kind(int f) { return (int) (cells[f + 1] >>> 32) & 15; }
  int type(int f) { return (int) (cells[f + 1] >>> 36); }
  long cell(int f, int i) { return cells[f + i]; }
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
  int atom(int kind, int x) { return add(kind, 1, new long[] {x}); }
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
  private long run(int f) { return runs[(int) (cells[f] >>> 32)]; }
  /** The hash of a form from its words, which stand in `w` from `o` on, `m` of them; `r` as in `runs`. */
  private static int hash(int kind, int k, long r, long[] w, int o, int m) {
    if (kind < SET) { int h = mix(mix(7, kind), k); for (int i = o; i < o + m; i++) h = mix(mix(h, (int) (w[i] >>> 32)), (int) w[i]); return h; }
    int h = mix(mix((int) (r >>> 32), kind), k); return kind == SET ? h : mix(h, (int) (w[o] >>> 32));
  }
  /** The form with these cells behind the two in front, and with `k` members or arguments. */
  private int add(int kind, int k, long[] w) {
    int m = w.length; long r = kind < SET ? 0 : run(NOTHING, w, kind == SET ? 0 : 1, m); int h = hash(kind, k, r, w, 0, m), f = find(kind, k, w, 0, m, h); if (f > 0) return f;
    int t = type(kind, k, w, 0); room(m); more(); System.arraycopy(w, 0, cells, end + 2, m); return put(kind, k, m, r, h, t);
  }
  /** The same for a function whose words stand at their place already, behind all that is there, see `room`. `r`: its hash, as in `runs`; `t`: its type, or -1 if nobody knows it yet. */
  private int here(int kind, int k, long r, int t) {
    int o = end + 2, m = k + 1; if (Run.MACHINE == 2 && (r != run(NOTHING, cells, o + 1, o + m) || t >= 0 && t != type(kind, k, cells, o))) throw new IllegalStateException("another hash or type of a value");
    int h = hash(kind, k, r, cells, o, m), f = find(kind, k, cells, o, m, h); if (f > 0) return f; if (t < 0) t = type(kind, k, cells, o); more(); return put(kind, k, m, r, h, t);
  }
  /** The set with the first `n` words that stand in `aside`, in TLC's order. `t`: its type, or -1 if nobody knows it yet. */
  private int put(int n, int t) {
    room(n); System.arraycopy(aside, 0, cells, end + 2, n); int o = end + 2; long r = run(NOTHING, cells, o, o + n); if (Run.MACHINE == 2 && t >= 0 && t != type(SET, n, cells, o)) throw new IllegalStateException("another type of a set");
    int h = hash(SET, n, r, cells, o, n), f = find(SET, n, cells, o, n, h); if (f > 0) return f; if (t < 0) t = type(SET, n, cells, o); more(); return put(SET, n, n, r, h, t);
  }
  /** Room for the words of a result. It is not in the store: while they are looked for, a comparison can put a value there that nobody has needed so far, such as a member of an interval. */
  private long[] aside(int n) { if (n > aside.length) aside = new long[2 * n]; return aside; } private long[] aside = new long[64];
  /** The form that has these words, or 0. */
  private int find(int kind, int k, long[] w, int o, int m, int h) {
    int mask = forms.length - 1, f; long top = (long) kind << 32 | k; long[] p = cells;
    look: for (int q = spread(h) & mask; (f = forms[q]) != 0; q = q + 1 & mask) { if ((p[f + 1] & 0xfffffffffL) != top) continue; for (int i = 0; i < m; i++) if (p[f + 2 + i] != w[o + i]) continue look; return f; } return 0;
  }
  private int put(int kind, int k, int m, long r, int h, int t) {
    int f = end; long[] p = cells; p[f + 1] = (long) t << 36 | (long) kind << 32 | k; end += m + 2; runs[n] = r;
    p[f] = (long) n++ << 32 | f; // it stands for itself as long as its class is looked for
    if ((n + many) * 2 > forms.length) grow(f); else place(forms, forms.length - 1, f, h);
    int c = first(f); cells[f] = cells[f] & -1L << 32 | c; return f;
  }
  /**
   * A number for what TLC would find in a value when it compares it with another one. If two values have the same one and it is not 0, TLC can compare them, whatever they are: atoms of one kind, sets whose members have one type, functions whose
   * arguments have one type and whose values have one type, or functions with the same arguments and with values of the same types in the same places. 0 for all others. The words stand in `w` from `o` on.
   */
  private int type(int kind, int k, long[] w, int o) {
    switch (kind) {
      case INT: case BOOL: case STR: case MOD: return kind;
      case RANGE: return k == 0 ? NONE : type(SET, INT);
      case SET: { if (k == 0) return NONE; int t = common(w, o, o + k); return t == 0 ? 0 : type(SET, t); }
      default: {
        if (k == 0) return EMPTY; int d = form(w[o]), a = kind(d) == RANGE ? INT : type(form(cell(d, 2))), v = common(w, o + 1, o + k + 1); for (int i = 1; i < k && a != 0 && kind(d) != RANGE; i++) if (type(form(cell(d, 2 + i))) != a) a = 0; if (a != 0 && v != 0) return type(type(FUNCTION, a), v);
        int t = type(RECORD, (int) w[o]); for (int i = 1; i <= k && t != 0; i++) { int x = type(form(w[o + i])); t = x == 0 ? 0 : type(t, x); } return t;
      }
    }
  }
  /** The types of an empty set and of a function without arguments; all numbers from `NEXT` on are for pairs. */
  static final int NONE = 5, EMPTY = 6, NEXT = 16; private final Constants types = new Constants(); private int typed = NEXT;
  private int common(long[] w, int from, int to) { int t = type(form(w[from])); for (int i = from + 1; i < to && t != 0; i++) if (type(form(w[i])) != t) t = 0; return t; }
  private int type(int a, int b) { if (a == 0 || typed >= 1 << 27) return 0; long k = (long) a << 32 | b & 0xffffffffL; int t = types.get(k); if (t < 0) types.put(k, t = typed++); return t; }

  /** Room for a value with so many cells behind the two in front. Whoever has it can write them there, and `here` makes them a value if there is none like that yet. */
  private void room(int m) {
    long size = cells.length; while (end + 2L + m > size) size *= 2; if (size == cells.length) return; if (crowd) throw new Crowd(); if (!share.has(size * 8L) || size > 1 << 30) throw full();
    try { long[] c = Arrays.copyOf(cells, (int) size); share.take((size - cells.length) * 8L); cells = c; place(table); } catch (OutOfMemoryError e) { throw full(); }
  }
  /** Room for the number of one more value, and in the tables. */
  private void more() {
    long need = (n == values.length ? n * 12L : 0) + ((n + 1 + many) * 2 > forms.length ? forms.length * 8L : 0); if (need == 0) return; if (!share.has(need)) throw full();
    if (n == values.length) try { Value[] v = Arrays.copyOf(values, n * 2); runs = Arrays.copyOf(runs, n * 2); values = v; } catch (OutOfMemoryError e) { throw full(); } share.take(need);
  }
  /** Writes down in a table of answers where the cells stand. */
  private void place(long[] table) { if (Run.MACHINE > 0) try { Machine.cells(table, cells); } catch (LinkageError e) { } }
  /** Larger tables, with a form that is not in them yet. */
  private void grow(int f0) {
    int k = forms.length * 2, mask = k - 1; int[] a = new int[k], b = new int[k]; for (int f : forms) if (f != 0) place(a, mask, f, key(f)); place(a, mask, f0, key(f0));
    for (int c : classes) if (c != 0) place(b, mask, c, hash(c)); forms = a; classes = b;
  }
  private static void place(int[] t, int mask, int f, int h) { int q = spread(h) & mask; while (t[q] != 0) q = q + 1 & mask; t[q] = f; }
  /** The hash of a form that is there. */
  private int key(int f) { int k = kind(f), m = count(f); return hash(k, m, k < SET ? 0 : run(f), cells, f + 2, k < SET ? k == RANGE ? 2 : 1 : 0); }

  // The class of a form: the first one that TLC finds equal to it.
  private int first(int f) {
    if (kind(f) <= MOD) return f;
    int mask = classes.length - 1, q = spread(hash(f)) & mask, c; for (; (c = classes[q]) != 0; q = q + 1 & mask) if (same(f, c)) return c;
    classes[q] = f; many++; return f;
  }
  /** Whether a set has all numbers from its first one to its last one and nothing else, as an interval. */
  private boolean solid(int f) {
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
  private int number(Value v) {
    looked++; if (v instanceof IntValue) return atom(INT, ((IntValue) v).val);
    if (v instanceof BoolValue) return atom(BOOL, ((BoolValue) v).val ? 1 : 0);
    if (v instanceof StringValue) { if (kept.wide(((StringValue) v).val)) throw no(); return atom(STR, kept.add(((StringValue) v).val)); }
    if (v instanceof ModelValue) { if (((ModelValue) v).type != 0) throw no(); return atom(MOD, ((ModelValue) v).index); }
    if (v instanceof IntervalValue) { if (Shape.wide(v)) throw no(); return range(((IntervalValue) v).low, ((IntervalValue) v).high); }
    if (v instanceof TupleValue) { Value[] e = ((TupleValue) v).elems; int[] p = new int[e.length]; for (int i = 0; i < p.length; i++) p[i] = number(e[i]); return tuple(TUPLE, p, p.length); }
    if (!v.isNormalized()) throw no();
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
  private Value tlc(int f) { int i = (int) (cell(f, 0) >>> 32); Value v = values[i]; if (v != null) return v; if (brief) { if (last == lately.length) lately = Arrays.copyOf(lately, 2 * last); lately[last++] = i; } return values[i] = make(f); }
  /** Whether the values that are made from now on are only needed for a while, and which of them there are: when the store hands over, all states that wait are made at once, and TLC writes most of them to its queue on the disk. */
  private boolean brief; private int[] lately = new int[256]; private int last;
  void brief() { brief = true; }
  void forget() { while (last > 0) values[lately[--last]] = null; }
  private Value make(int f) {
    int m = count(f), k = kind(f);
    switch (k) {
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
int token(int model) { if (tokens.length == 0) { tokens = new int[ModelValue.mvs.length]; for (int i = 0; i < tokens.length; i++) tokens[i] = ModelValue.mvs[i].val.getTok(); } return tokens[model]; }
private static boolean sets(int k) { return k == SET || k == RANGE; }
private static boolean functions(int k) { return k >= TUPLE && k <= FUNCTION; }
/** What comes before the arguments of a TUPLE or INTERVAL, one after the other: the first of them. */
private long start(int f) { return low(domain(f)); }
/** `f.compareTo(c)` */
int compare(int f, int c) {
  if (cls(f) == cls(c)) return 0; looked++;
  int j = kind(f), k = kind(c);
  if (k == MOD) return j == MOD ? token(atom(f)) - token(atom(c)) : 1; if (j == MOD) return -1;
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
  int j = kind(f), k = kind(c); if (j == MOD || k == MOD) return false; if (j <= STR) { if (j != k) throw no(); return false; }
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
  if (kind(s) == RANGE) { if (kind(x) == INT) return atom(x) >= low(s) && atom(x) <= high(s); if (low(s) <= high(s) && kind(x) != MOD) throw no(); return false; }
  if (kind(s) != SET) throw no(); int m = count(s); if (m == 0) return false; if (m <= FEW && kin(s, x)) return near(s, m, x);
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
  if (!set(a) || count(a) > MANY) throw no(); int m = count(a); if (m == 0 || kind(a) != SET) return cup(a, tuple(SET, new int[] {x}, 1)); boolean one = kin(a, x); if (one && m <= FEW && near(a, m, x)) return a;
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
    case FUNCTION: { int lo = 0, hi = m; while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, argument(f, i)); if (d == 0) return i; if (d < 0) hi = i; else lo = i + 1; } return -1; }
    default: throw no();
  }
}
/** What a function gives for an argument that it has. */
int apply(int f, int x) { int i = place(f, x); if (i < 0) throw no(); return entry(f, i); }
/** [f EXCEPT ![x] = g] for an argument that it has. */
int except(int f, int x, int g) {
  int i = place(f, x); if (i < 0) throw no(); int m = count(f), t = type(entry(f, i)) == type(g) ? type(f) : -1; long v = word(g); room(m + 1); long[] p = cells; int o = end + 2; System.arraycopy(p, f + 2, p, o, m + 1); p[o + 1 + i] = v;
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
  row(f); int m = count(f), t = rows(x); long d = numbers(m + 1), v = word(x); room(m + 2); long[] p = cells; int o = end + 2; p[o] = d; System.arraycopy(p, f + 3, p, o + 1, m); p[o + 1 + m] = v;
  return here(TUPLE, m + 1, run(run(f), v), t != 0 && (m == 0 || type(f) == t) ? t : -1);
}
/** `SubSeq(f, from, to)` */
int part(int f, int from, int to) {
  row(f); int n = count(f), m = to - from + 1; if (from > to) return tuple(TUPLE, new int[0], 0); if (from < 1 || to > n) throw no(); if (m == n) return f;
  int t = rows(entry(f, from - 1)); long d = numbers(m); room(m + 1); long[] p = cells; int o = end + 2; p[o] = d; System.arraycopy(p, f + 2 + from, p, o + 1, m); return here(TUPLE, m, run(NOTHING, p, o + 1, o + 1 + m), t != 0 && type(f) == t ? t : -1);
}
/** `Tail(f)` */
int tail(int f) { row(f); int m = count(f); if (m == 0) throw no(); return part(f, 2, m); }
/** `f \o g` */
int concat(int f, int g) {
  row(f); row(g); int m = count(f), n = count(g); if (m == 0) return g; if (n == 0) return f; int t = rows(entry(f, 0)); long d = numbers(m + n); room(m + n + 1); long[] p = cells; int o = end + 2; p[o] = d; System.arraycopy(p, f + 3, p, o + 1, m); System.arraycopy(p, g + 3, p, o + 1 + m, n);
  return here(TUPLE, m + n, run(run(f), p, o + 1 + m, o + 1 + m + n), t != 0 && type(f) == t && type(g) == t ? t : -1);
}
/** A function of the form `kind` with these words in front of its values: names, or the forms of its arguments, or the first number. */
int function(int kind, int[] head, int[] vals) {
  int m = vals.length, d; if (kind == INTERVAL) d = range(head[0], head[0] + m - 1); else { if (kind == RECORD) { head = head.clone(); for (int i = 0; i < m; i++) head[i] = atom(STR, head[i]); } d = tuple(SET, head, m); } return over(kind, d, vals);
}
/** The same with a domain that is there. */
private int over(int kind, int domain, int[] vals) { long[] w = new long[vals.length + 1]; w[0] = word(domain); for (int i = 0; i < vals.length; i++) w[1 + i] = word(vals[i]); return add(kind, vals.length, w); }
/** What a permutation of the model values makes of a value; `to` has the place of the other one for each of them, `Keys` keeps the results. */
int permute(int f, int[] to, java.util.function.IntUnaryOperator part) {
  int m = count(f), k = kind(f);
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
    int m = count(f), kind = kind(f);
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
    int number; /** Whether there always is an answer. */ boolean sure;
    /** `NO` where TLC has to do it itself; also for whatever this throws, but `Full`. */
    abstract long answer(long a, long b);
  }
  private final List<Question> questions = new ArrayList<>();
  int number(Question q) { if (q.number == 0) { questions.add(q); q.number = questions.size(); } return q.number; }
  /** Two words as one: a number that stands for both. */
  final Pair pair;
  /** Who made the questions. */
  Questions about;
  final class Pair extends Question {
    private long[] a = new long[64], b = new long[64]; private int m;
    private Pair() { sure = true; }
    @Override long answer(long x, long y) { a[m] = x; b[m] = y; return m++; }
    /** Makes room for one more; true if there is none. */
    private boolean full() {
      if (m < a.length) return false; if (!share.has(m * 16L)) return true;
      try { long[] x = Arrays.copyOf(a, m * 2), y = Arrays.copyOf(b, m * 2); a = x; b = y; } catch (OutOfMemoryError e) { return true; } share.take(m * 8L * 2); return false;
    }
    long first(long p) { return a[(int) p]; }
    long second(long p) { return b[(int) p]; }
  }

  /** The answers, for the machine code: behind four words, the first of them with the number of places less one and the second one with the address of `cells`, four for each place: a, b, the question (0 for an empty place), the answer. */
  long[] table = new long[4 + 4 * 256]; private int used; { table[0] = 255; }
  /** The last question that TLC had to answer itself. */
  long no;
  /** How often all answers were dropped for want of memory. */
  int dropped;
  static final long MIX = Pack.MIX;
  static long hash(long k, long a, long b) { long h = (a ^ k * 0xff51afd7ed558ccdL) * MIX; h = (h ^ h >>> 32 ^ b) * MIX; return h ^ h >>> 32; }
  private int find(long[] t, long k, long a, long b) { long m = t[0], i = hash(k, a, b) & m; for (; ; i = i + 1 & m) { int p = (int) (4 + 4 * i); if (t[p + 2] == 0) return -p; if (t[p + 2] == k && t[p] == a && t[p + 1] == b) return p; } }
  /** The answer to question `k`. */
  long ask(long k, long a, long b) {
    int p = find(table, k, a, b); if (p > 0) { if (table[p + 3] == NO) no = k; return table[p + 3]; }
    if (k == pair.number && pair.full()) { drop(); return 0; } // as below
    int d = dropped; soon = false; long v = answer(k, a, b); if (v == NO) { no = k; if (soon && dropped == d) again.add(new long[] {k, a, b, 0}); } if (Run.MACHINE == 2 && k != pair.number && dropped == d && !soon) { long u = answer(k, a, b); if (u != v && dropped == d) throw new IllegalStateException("another answer the second time: " + v + " and " + u + " for " + Questions.what(this, k)); }
    if (dropped != d) return v; // code that has worked it out needed more room than there was, so `a` and `b` can stand for something else by now
    p = -find(table, k, a, b); if (p < 0) return table[-p + 3]; // somebody has asked it meanwhile
    if ((used + 1) * 2L > table[0] + 1) {
      // Whoever has asked holds numbers of pairs that stand for something else from now on. It has to start again, and to ask again: `dropped` tells it.
      if (!wider()) { drop(); return v; }
      p = -find(table, k, a, b);
    }
    table[p] = a; table[p + 1] = b; table[p + 3] = v; used++; if (crowd) Machine.answer(table, p + 2, k); else table[p + 2] = k; return v;
  }
  /** How many answers are being worked out, each of them for the one before. */
  private int depth;
  private long answer(long k, long a, long b) {
    if (!Run.COUNTS) return answer1(k, a, b); long was = within, t = System.nanoTime(); within = 0; try { return answer1(k, a, b); }
    finally { long x = System.nanoTime() - t; int i = (int) k; if (i >= took.length) { took = Arrays.copyOf(took, 2 * i); times = Arrays.copyOf(times, 2 * i); } took[i] += x - within; times[i]++; within = was + x; }
  }
  /** For the report: the time in each question itself, without others that it asks, and how often; and the time in those. */
  private long[] took = new long[64], times = new long[64]; private long within;
  List<String> report() { List<String> l = new ArrayList<>(); for (int i = 1; i <= questions.size() && i < took.length; i++) if (took[i] >= 1000000) l.add(took[i] / 1000 + "\t" + times[i] + "\t" + (about == null ? "question " + i : about.place(questions.get(i - 1)))); return l; }
  private long answer1(long k, long a, long b) { if (depth >= 200) return NO; depth++; try { return questions.get((int) k - 1).answer(a, b); } catch (Full | IllegalStateException e) { throw e; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); return NO; } finally { depth--; } }
  /** `-Dstla.compile.answers=N`, for tests: the table never gets more than about N places. */
  private static final int MOST = Integer.getInteger("stla.compile.answers", 1 << 26);
  private boolean wider() {
    long need = (table.length - 4) * 16L; if (!share.has(need) || table[0] >= MOST) return false;
    long[] t; try { t = new long[4 + (table.length - 4) * 2]; } catch (OutOfMemoryError e) { return false; }
    share.take(need); t[0] = table[0] * 2 + 1; place(t); for (int p = 4; p < table.length; p += 4) if (table[p + 2] != 0) { int q = -find(t, table[p + 2], table[p], table[p + 1]); System.arraycopy(table, p, t, q, 4); }
    table = t; return true;
  }
  /** Whether TLC has to do something once, and after that there is an answer: it lists one of its constants. */
  boolean soon; private List<long[]> again = new ArrayList<>();
  /** Asks these questions once more, some times. Only before the code of a state or of several states begins: what one of them has found stays as it is until it is done. */
  void again() {
    if (again.isEmpty()) return; List<long[]> l = again; again = new ArrayList<>(); int d = dropped;
    for (long[] x : l) { soon = false; long v = answer(x[0], x[1], x[2]); if (dropped != d) return; int p = find(table, x[0], x[1], x[2]); if (p > 0) table[p + 3] = v; if (v == NO && soon && ++x[3] < 5) again.add(x); }
  }
  /** Whether other workers read the table at this moment. They look at the number of the question first, so that is written last. */
  private boolean crowd;
  /** There is no room for an answer unless all others are forgotten, and that is not possible while other workers read them. Nobody but {@link #shared} knows this one. */
  private static final class Crowd extends Error { Crowd() { super("no room for an answer"); } }
  /** What {@link #missed} does, for one of several workers while the others go on: it has the monitor of this object. False if there is no room for the answer now. */
  boolean shared(long[] w, int at) { crowd = true; try { ask(w[at + 2], w[at], w[at + 1]); return true; } catch (Crowd | Full e) { return false; } finally { crowd = false; } }
  /** Forgets all answers, and with them the pairs. */
  private void drop() { if (crowd) throw new Crowd(); again.clear(); Arrays.fill(table, 4, table.length, 0); used = 0; pair.m = 0; dropped++; }
  /** Answers what the machine code has missed: the question stands in `w`, see {@link Code#ask}. */
  void missed(long[] w, int at) { int o = Run.doing(Run.ASKING); try { ask(w[at + 2], w[at], w[at + 1]); } finally { Run.doing(o); } }
}
