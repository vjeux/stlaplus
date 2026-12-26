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
  /** The answer where TLC has to do it itself: it fails there, or something happens. */
  static final long NO = Long.MIN_VALUE;
  static final int INT = 1, BOOL = 2, STR = 3, MOD = 4, RANGE = 5, SET = 6, TUPLE = 7, INTERVAL = 8, RECORD = 9, FUNCTION = 10, LIST = 11;
  /** There is no room for another value. All states have to go back to TLC. */
  static final class Full extends RuntimeException { Full() { super("full", null, false, false); } }
  /** Whether that has happened. */
  boolean full;
  private Full full() { full = true; return new Full(); }
  Full much() { return full(); }

  private final Kept kept;
  /** The words of all forms, one after the other: the kind, how many parts there are, the parts. Where those of a form begin, and its class. */
  private int[] data = new int[1024], at = new int[256], cls = new int[256]; private int end, n = 1;
  private Value[] values = new Value[256];
  /** Places with the number of a form, and with that of a class; 0 for an empty one. */
  private int[] forms = new int[512], classes = new int[512]; private int many;
  /** Bytes that may still be used. */
  private long left;
  final Lists lists = new Lists(this);
  Terms(Kept kept, long bytes) { this.kept = kept; left = bytes; pair = new Pair(); number(pair); }

  // ---------------------------------------------------------------- values

  static int form(long w) { return (int) (w >>> 32); }
  long word(int f) { return (long) f << 32 | cls[f]; }
  int kind(int f) { return data[at[f]]; }
  /** The number of an INT, 1 or 0 for a BOOL, the name of a STR, the index of a MOD. */
  int atom(int f) { return data[at[f] + 1]; }
  int low(int f) { return data[at[f] + 1]; }
  int high(int f) { return data[at[f] + 2]; }
  boolean set(int f) { int k = kind(f); return k == SET || k == RANGE; }
  boolean function(int f) { int k = kind(f); return k >= TUPLE && k <= FUNCTION; }
  /** How many members a set has, or how many arguments a function. */
  int count(int f) { int a = at[f]; return data[a] == RANGE ? data[a + 1] > data[a + 2] ? 0 : data[a + 2] - data[a + 1] + 1 : data[a + 1]; }
  /** A member of a set, in TLC's order. */
  int member(int f, int i) { int a = at[f]; return data[a] == RANGE ? atom(INT, data[a + 1] + i) : data[a + 2 + i]; }
  /** What a function gives for its argument number i, in TLC's order. */
  int entry(int f, int i) { int a = at[f], k = data[a]; return data[a + 2 + (k == TUPLE || k == LIST ? 0 : k == INTERVAL ? 1 : data[a + 1]) + i]; }
  int argument(int f, int i) { int a = at[f]; switch (data[a]) { case TUPLE: return atom(INT, i + 1); case INTERVAL: return atom(INT, data[a + 2] + i); case RECORD: return atom(STR, data[a + 2 + i]); default: return data[a + 2 + i]; } }
  /** The domain of a function, as TLC makes it. */
  int domain(int f) {
    int a = at[f], m = data[a + 1];
    switch (data[a]) {
      case TUPLE: return range(1, m);
      case INTERVAL: return range(data[a + 2], data[a + 2] + m - 1);
      default: { int[] w = new int[m + 2]; w[0] = SET; w[1] = m; for (int i = 0; i < m; i++) w[2 + i] = argument(f, i); return add(w, m + 2); }
    }
  }
  /** The form of a value from its words, for a description with registers that follow each other from `at` on. */
  int form(V v, long[] w, int[] at) {
    if (v instanceof V.Known) return form(of(((V.Known) v).v)); if (v instanceof V.Any) return form(w[at[0]++]); if (v instanceof V.Int) return atom(INT, (int) w[at[0]++]); if (v instanceof V.Bool) return atom(BOOL, (int) w[at[0]++]); if (v instanceof V.Str) return atom(STR, (int) w[at[0]++]); if (v instanceof V.Mod) return atom(MOD, (int) w[at[0]++]);
    if (v instanceof V.Range) { int lo = (int) w[at[0]++]; return range(lo, (int) w[at[0]++]); }
    if (v instanceof V.Set) { V.Set s = (V.Set) v; int n = 0, m = 0; for (int j = 0; j < s.w.length; j++) n += Long.bitCount(w[at[0] + j]); int[] p = new int[n]; long[] l = lists.of(s.list).words; for (int j = 0; j < s.w.length; j++) for (long b = w[at[0]++]; b != 0; b &= b - 1) p[m++] = form(l[j * V.EACH + Long.numberOfTrailingZeros(b)]); return tuple(SET, p, n); }
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; int n = (int) w[at[0]++]; int[] p = new int[n]; for (int i = 0; i < s.vals.length; i++) if (i < n) p[i] = form(s.vals[i], w, at); else at[0] += V2.words(s.vals[i]); return tuple(TUPLE, p, n); }
    V.Fcn f = (V.Fcn) v; int m = f.vals.length; int[] p = new int[m], d; for (int i = 0; i < m; i++) p[i] = form(f.vals[i], w, at);
    if (f.kind == V.TUPLE) return tuple(TUPLE, p, m); if (f.kind == V.INTERVAL) return function(INTERVAL, new int[] {((IntValue) f.dom[0]).val}, p);
    d = new int[m]; if (f.kind == V.RECORD) for (int i = 0; i < m; i++) d[i] = kept.add(((StringValue) f.dom[i]).val); else { long[] l = lists.of(f.dom).words; for (int i = 0; i < m; i++) d[i] = form(l[i]); } return function(f.kind == V.RECORD ? RECORD : FUNCTION, d, p);
  }
  int atom(int kind, int x) { return add(new int[] {kind, x}, 2); }
  int range(int low, int high) { return add(new int[] {RANGE, low > high ? 1 : low, low > high ? 0 : high}, 3); }
  /** A tuple, or a list of values as TLC goes through them. */
  int tuple(int kind, int[] parts, int m) { int[] w = new int[m + 2]; w[0] = kind; w[1] = m; System.arraycopy(parts, 0, w, 2, m); return add(w, m + 2); }

  private static int mix(int h, int x) { h = (h ^ x) * 0x9e3779b1; return h ^ h >>> 15; }
  private static int spread(int h) { h *= 0x85ebca6b; return h ^ h >>> 13; }
  /** The form with these words. */
  private int add(int[] w, int m) {
    int h = 7; for (int i = 0; i < m; i++) h = mix(h, w[i]);
    int mask = forms.length - 1, q = spread(h) & mask, f;
    look: for (; (f = forms[q]) != 0; q = q + 1 & mask) { int a = at[f]; if (size(a) != m) continue; for (int i = 0; i < m; i++) if (data[a + i] != w[i]) continue look; return f; }
    room(m); f = n; at[f] = end; System.arraycopy(w, 0, data, end, m); end += m; n++;
    if ((n + many) * 2 > forms.length) grow(); else forms[q] = f;
    cls[f] = f; // for as long as it is looked for
    int c = first(f); cls[f] = c; return f; // `first` can make other values, and with them another array
  }
  private int size(int a) { switch (data[a]) { case INT: case BOOL: case STR: case MOD: return 2; case RANGE: return 3; case INTERVAL: return 3 + data[a + 1]; case RECORD: case FUNCTION: return 2 + 2 * data[a + 1]; default: return 2 + data[a + 1]; } }
  private void room(int m) {
    long need = (end + m > data.length ? Math.max(data.length, m) * 4L : 0) + (n == at.length ? at.length * 16L : 0) + ((n + 1 + many) * 2 > forms.length ? forms.length * 8L : 0);
    if (need > left || n > 1 << 29) throw full();
    try {
      if (end + m > data.length) data = Arrays.copyOf(data, data.length + Math.max(data.length, m));
      if (n == at.length) { int[] a = Arrays.copyOf(at, n * 2), c = Arrays.copyOf(cls, n * 2); Value[] v = Arrays.copyOf(values, n * 2); at = a; cls = c; values = v; }
    } catch (OutOfMemoryError e) { throw full(); }
    left -= need;
  }
  private void grow() {
    int k = forms.length * 2, mask = k - 1; int[] a = new int[k], b = new int[k];
    for (int f = 1; f < n; f++) { int h = 7, p = at[f], m = size(p); for (int i = 0; i < m; i++) h = mix(h, data[p + i]); int q = spread(h) & mask; while (a[q] != 0) q = q + 1 & mask; a[q] = f; }
    for (int c : classes) if (c != 0) { int q = spread(hash(c)) & mask; while (b[q] != 0) q = q + 1 & mask; b[q] = c; }
    forms = a; classes = b;
  }

  // The class of a form: the first one that TLC finds equal to it.
  private int first(int f) {
    int k = kind(f); if (k <= MOD || k == LIST) return f;
    int h = hash(f), mask = classes.length - 1, q = spread(h) & mask, c;
    for (; (c = classes[q]) != 0; q = q + 1 & mask) if (same(f, c)) return c;
    // `hash` can have made other values, and with them larger tables.
    mask = classes.length - 1; for (q = spread(h) & mask; (c = classes[q]) != 0; q = q + 1 & mask) if (same(f, c)) return c;
    classes[q] = f; many++; return f;
  }
  /** Whether a set has all numbers from its first one to its last one and nothing else, as an interval. */
  private boolean solid(int f) {
    int a = at[f]; if (data[a] == RANGE) return true; int m = data[a + 1]; if (m == 0) return true;
    int x = data[a + 2], y = data[a + 1 + m]; return kind(x) == INT && kind(y) == INT && (long) atom(y) - atom(x) == m - 1;
  }
  private int hash(int f) {
    int m = count(f), h = 11;
    if (set(f)) { if (m == 0) return h; if (solid(f)) return mix(mix(h, kind(f) == RANGE ? low(f) : atom(member(f, 0))), m); for (int i = 0; i < m; i++) h = mix(h, cls[member(f, i)]); return h; }
    h = 13; if (m == 0) return h; int d = domain(f); h = mix(h, cls[d]); // `domain` can make a value, and with it another array
    for (int i = 0; i < m; i++) h = mix(h, cls[entry(f, i)]); return h;
  }
  private boolean same(int f, int c) {
    int m = count(f); if (set(f) != set(c) || count(c) != m) return false; if (m == 0) return true;
    if (set(f)) {
      if (solid(f) || solid(c)) return solid(f) && solid(c) && (kind(f) == RANGE ? low(f) : atom(member(f, 0))) == (kind(c) == RANGE ? low(c) : atom(member(c, 0)));
      for (int i = 0; i < m; i++) if (cls[member(f, i)] != cls[member(c, i)]) return false; return true;
    }
    for (int i = 0; i < m; i++) if (cls[entry(f, i)] != cls[entry(c, i)]) return false; int d = domain(f), e = domain(c); return cls[d] == cls[e];
  }

  // ---------------------------------------------------------------- TLC's values

  private static Code.Ask no() { return new Code.Ask("a value that TLC has not listed"); }
  /** The word of a value; asks if it has none. */
  long of(Value v) { return word(number(v)); }
  private int number(Value v) {
    if (v instanceof IntValue) return atom(INT, ((IntValue) v).val);
    if (v instanceof BoolValue) return atom(BOOL, ((BoolValue) v).val ? 1 : 0);
    if (v instanceof StringValue) { if (kept.wide(((StringValue) v).val)) throw no(); return atom(STR, kept.add(((StringValue) v).val)); }
    if (v instanceof ModelValue) { if (((ModelValue) v).type != 0) throw no(); return atom(MOD, ((ModelValue) v).index); }
    if (v instanceof IntervalValue) { if (Shape.wide(v)) throw no(); return range(((IntervalValue) v).low, ((IntervalValue) v).high); }
    if (v instanceof TupleValue) { Value[] e = ((TupleValue) v).elems; int[] p = new int[e.length]; for (int i = 0; i < p.length; i++) p[i] = number(e[i]); return tuple(TUPLE, p, p.length); }
    if (!v.isNormalized()) throw no();
    if (v instanceof SetEnumValue) { ValueVec l = ((SetEnumValue) v).elems; int m = l.size(); int[] p = new int[m]; for (int i = 0; i < m; i++) p[i] = number(l.elementAt(i)); return tuple(SET, p, m); }
    if (v instanceof RecordValue) {
      RecordValue r = (RecordValue) v; int m = r.names.length; int[] w = new int[2 + 2 * m]; w[0] = RECORD; w[1] = m;
      for (int i = 0; i < m; i++) { if (kept.wide(r.names[i])) throw no(); w[2 + i] = kept.add(r.names[i]); w[2 + m + i] = number(r.values[i]); }
      return add(w, w.length);
    }
    if (v instanceof FcnRcdValue) {
      FcnRcdValue f = (FcnRcdValue) v; int m = f.values.length;
      if (f.intv != null) { if (f.intv.size() != m) throw no(); int[] w = new int[3 + m]; w[0] = INTERVAL; w[1] = m; w[2] = m == 0 ? 1 : f.intv.low; for (int i = 0; i < m; i++) w[3 + i] = number(f.values[i]); return add(w, w.length); }
      int[] w = new int[2 + 2 * m]; w[0] = FUNCTION; w[1] = m; for (int i = 0; i < m; i++) { w[2 + i] = number(f.domain[i]); w[2 + m + i] = number(f.values[i]); }
      return add(w, w.length);
    }
    throw no();
  }
  /** For messages. */
  String show(long w, int want) { return w == NO ? "nothing" : want == Questions.INT || want == Questions.BOOL ? "" + w : tlc(form(w)) + " (" + form(w) + ", " + (int) w + ")"; }
  /** TLC's value for a word. Values share their parts. */
  Value value(long w) { return tlc(form(w)); }
  private Value tlc(int f) { Value v = values[f]; return v != null ? v : (values[f] = make(f)); }
  private Value make(int f) {
    int a = at[f], m = data[a + 1];
    switch (data[a]) {
      case INT: return IntValue.gen(m);
      case BOOL: return m != 0 ? BoolValue.ValTrue : BoolValue.ValFalse;
      case STR: return kept.text(m);
      case MOD: return ModelValue.mvs[m];
      case RANGE: return new IntervalValue(m, data[a + 2]);
      case SET: { ValueVec l = new ValueVec(m); for (int i = 0; i < m; i++) l.addElement(tlc(data[a + 2 + i])); return new SetEnumValue(l, true); }
      default: {
        Value[] e = new Value[m]; for (int i = 0; i < m; i++) e[i] = tlc(entry(f, i));
        if (data[a] == TUPLE || data[a] == LIST) return new TupleValue(e);
        if (data[a] == INTERVAL) return new FcnRcdValue(new IntervalValue(data[a + 2], data[a + 2] + m - 1), e);
        if (data[a] == RECORD) { UniqueString[] s = new UniqueString[m]; for (int i = 0; i < m; i++) s[i] = kept.name(data[a + 2 + i]); return new RecordValue(s, e, true); }
        Value[] d = new Value[m]; for (int i = 0; i < m; i++) d[i] = tlc(data[a + 2 + i]); return new FcnRcdValue(d, e, true);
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
/** `f.compareTo(c)` */
int compare(int f, int c) {
  if (cls[f] == cls[c]) return 0;
  int a = at[f], b = at[c], j = data[a], k = data[b];
  if (k == MOD) return j == MOD ? token(data[a + 1]) - token(data[b + 1]) : 1; if (j == MOD) return -1;
  if (j <= STR) { if (j != k) throw no(); return j == INT ? Integer.compare(data[a + 1], data[b + 1]) : j == BOOL ? data[a + 1] - data[b + 1] : kept.order(data[a + 1]) - kept.order(data[b + 1]); }
  int m, d;
  if (sets(j)) {
    if (!sets(k)) throw no(); m = count(f); d = m - count(c); if (d != 0) return d; if (j == RANGE && k == RANGE) return Integer.compare(data[a + 1], data[b + 1]);
    for (int i = 0; i < m; i++) if ((d = compare(member(f, i), member(c, i))) != 0) return d; return 0;
  }
  if (!functions(j) || !functions(k)) throw no(); m = data[a + 1]; d = m - data[b + 1]; if (d != 0 || m == 0) return d;
  boolean s = j <= INTERVAL, t = k <= INTERVAL; long x = j == TUPLE ? 1 : data[a + 2], y = k == TUPLE ? 1 : data[b + 2];
  if (s && t) { if (x != y) return x < y ? -1 : 1; }
  else if (s) for (int i = 0; i < m; i++) { int e = argument(c, i); if (kind(e) != INT) throw no(); long v = atom(e); if (x + i != v) return x + i < v ? -1 : 1; }
  else if (t) for (int i = 0; i < m; i++) { int e = argument(f, i); if (kind(e) != INT) throw no(); long v = atom(e); if (v != y + i) return v < y + i ? -1 : 1; }
  else if (j == RECORD && k == RECORD) { for (int i = 0; i < m; i++) if ((d = kept.order(data[a + 2 + i]) - kept.order(data[b + 2 + i])) != 0) return d; }
  else for (int i = 0; i < m; i++) if ((d = compare(argument(f, i), argument(c, i))) != 0) return d;
  for (int i = 0; i < m; i++) if ((d = compare(entry(f, i), entry(c, i))) != 0) return d;
  return 0;
}
/** `f.equals(c)` */
boolean equal(int f, int c) {
  if (cls[f] == cls[c]) return true;
  int a = at[f], b = at[c], j = data[a], k = data[b]; if (j == MOD || k == MOD) return false; if (j <= STR) { if (j != k) throw no(); return false; }
  int m;
  if (sets(j)) { if (!sets(k)) throw no(); m = count(f); if (m != count(c) || j == RANGE && k == RANGE) return false; for (int i = 0; i < m; i++) if (!equal(member(f, i), member(c, i))) return false; return true; }
  if (!functions(j) || !functions(k)) throw no(); m = data[a + 1]; if (m != data[b + 1]) return false; if (m == 0) return true;
  boolean s = j <= INTERVAL, t = k <= INTERVAL; long x = j == TUPLE ? 1 : data[a + 2], y = k == TUPLE ? 1 : data[b + 2];
  if (s && t) { if (x != y) return false; }
  else if (s || t) for (int i = 0; i < m; i++) { int e = argument(s ? c : f, i); if (kind(e) != INT) throw no(); if (atom(e) != (s ? x : y) + i) return false; }
  else if (j == RECORD && k == RECORD) { for (int i = 0; i < m; i++) if (data[a + 2 + i] != data[b + 2 + i]) return false; }
  else for (int i = 0; i < m; i++) if (!equal(argument(f, i), argument(c, i))) return false;
  for (int i = 0; i < m; i++) if (!equal(entry(f, i), entry(c, i))) return false;
  return true;
}
/** `s.member(x)` */
boolean has(int s, int x) {
  if (kind(s) == RANGE) { if (kind(x) == INT) return atom(x) >= low(s) && atom(x) <= high(s); if (low(s) <= high(s) && kind(x) != MOD) throw no(); return false; }
  if (kind(s) != SET) throw no();
  int lo = 0, hi = count(s); while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, member(s, i)); if (d == 0) return true; if (d < 0) hi = i; else lo = i + 1; } return false;
}
/** `ValueVec.sort(true)`: the first of equal ones stays. Answers how many are left. */
private int sort(int[] p, int m) {
  int n = m == 0 ? 0 : 1;
  for (int i = 1; i < m; i++) {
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
  both(a, b); int m = count(a), k = count(b), n = m; if (m == 0) return b; int[] p = new int[m + k]; for (int i = 0; i < m; i++) p[i] = member(a, i);
  for (int i = 0; i < k; i++) { int e = member(b, i); if (!has(a, e)) p[n++] = e; } return listed(p, n);
}
/** `a.cap(b)`; with `in` = false `a.diff(b)`. */
int cap(int a, int b, boolean in) { both(a, b); int m = count(a), n = 0; int[] p = new int[m]; for (int i = 0; i < m; i++) { int e = member(a, i); if (has(b, e) == in) p[n++] = e; } return tuple(SET, p, n); }
/** `a.isSubsetEq(b)` */
boolean within(int a, int b) { both(a, b); for (int i = 0, m = count(a); i < m; i++) if (!has(b, member(a, i))) return false; return true; }
/** The place of an argument, or -1 if the function has none like that. */
private int place(int f, int x) {
  int a = at[f], m = data[a + 1], k = data[a];
  switch (k) {
    case TUPLE: case INTERVAL: { if (kind(x) != INT) throw no(); long i = (long) atom(x) - (k == TUPLE ? 1 : data[a + 2]); return i >= 0 && i < m ? (int) i : -1; }
    case RECORD: { if (kind(x) != STR) throw no(); int s = atom(x); for (int i = 0; i < m; i++) if (data[a + 2 + i] == s) return i; return -1; }
    case FUNCTION: { int lo = 0, hi = m; while (lo < hi) { int i = lo + (hi - lo >> 1), d = compare(x, data[a + 2 + i]); if (d == 0) return i; if (d < 0) hi = i; else lo = i + 1; } return -1; }
    default: throw no();
  }
}
/** What a function gives for an argument that it has. */
int apply(int f, int x) { int i = place(f, x); if (i < 0) throw no(); return entry(f, i); }
/** [f EXCEPT ![x] = g] for an argument that it has. */
int except(int f, int x, int g) { int i = place(f, x); if (i < 0) throw no(); int a = at[f], n = size(a); int[] w = Arrays.copyOfRange(data, a, a + n); w[n - data[a + 1] + i] = g; return add(w, n); }
/** A function of the form `kind` with these words in front of its values: names, or the forms of its arguments, or the first number. */
int function(int kind, int[] head, int[] vals) { int h = head.length, m = vals.length; int[] w = new int[2 + h + m]; w[0] = kind; w[1] = m; System.arraycopy(head, 0, w, 2, h); System.arraycopy(vals, 0, w, 2 + h, m); return add(w, w.length); }
/** What a permutation of the model values makes of a value; `to` has the place of the other one for each of them, `Keys` keeps the results. */
int permute(int f, int[] to, java.util.function.IntUnaryOperator part) {
  int a = at[f], m = data[a + 1];
  switch (data[a]) {
    case INT: case BOOL: case STR: case RANGE: return f;
    case MOD: return to[m] == m ? f : atom(MOD, to[m]);
    default: {
      int k = data[a], h = k == TUPLE || k == SET ? 0 : k == INTERVAL ? 1 : m; int[] v = new int[m]; boolean other = false; for (int i = 0; i < m; i++) { int x = data[a + 2 + h + i]; v[i] = part.applyAsInt(x); other |= v[i] != x; }
      if (k == SET) return other ? listed(v, m) : f; int[] d = Arrays.copyOfRange(data, a + 2, a + 2 + h); boolean moved = false; if (k == FUNCTION) for (int i = 0; i < m; i++) { int x = part.applyAsInt(d[i]); moved |= x != d[i]; d[i] = x; }
      if (!other && !moved) return f;
      // The arguments get another order. No two of them are equal, so any way to sort them gives the same.
      if (moved) for (int i = 1; i < m; i++) { int x = d[i], y = v[i], j = i; while (j > 0 && compare(x, d[j - 1]) < 0) { d[j] = d[j - 1]; v[j] = v[j - 1]; j--; } d[j] = x; v[j] = y; }
      return function(k, d, v);
    }
  }
}

/** TLC's fingerprint of a value, behind what `fp` has already. It only reads, so several threads can do that. */
  long print(int f, long fp) {
    int a = at[f], m = data[a + 1];
    switch (data[a]) {
      case INT: return FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), m);
      case BOOL: return FP64.Extend(FP64.Extend(fp, ValueConstants.BOOLVALUE), m != 0 ? 't' : 'f');
      case STR: { String s = kept.name(m).toString(); return FP64.Extend(FP64.Extend(FP64.Extend(fp, ValueConstants.STRINGVALUE), s.length()), s); }
      case MOD: return FP64.Extend(FP64.Extend(fp, ValueConstants.MODELVALUE), ModelValue.mvs[m].val.getTok());
      case RANGE: { int k = count(f); fp = FP64.Extend(FP64.Extend(fp, ValueConstants.SETENUMVALUE), k); for (int i = 0; i < k; i++) fp = FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), m + i); return fp; }
      case SET: fp = FP64.Extend(FP64.Extend(fp, ValueConstants.SETENUMVALUE), m); for (int i = 0; i < m; i++) fp = print(data[a + 2 + i], fp); return fp;
      default: {
        fp = FP64.Extend(FP64.Extend(fp, ValueConstants.FCNRCDVALUE), m);
        for (int i = 0; i < m; i++) {
          if (data[a] == FUNCTION) fp = print(data[a + 2 + i], fp);
          else if (data[a] == RECORD) { String s = kept.name(data[a + 2 + i]).toString(); fp = FP64.Extend(FP64.Extend(FP64.Extend(fp, ValueConstants.STRINGVALUE), s.length()), s); }
          else fp = FP64.Extend(FP64.Extend(fp, ValueConstants.INTVALUE), data[a] == INTERVAL ? data[a + 2] + i : i + 1);
          fp = print(entry(f, i), fp);
        }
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
      if (m < a.length) return false; if (left < m * 16L) return true;
      try { long[] x = Arrays.copyOf(a, m * 2), y = Arrays.copyOf(b, m * 2); a = x; b = y; } catch (OutOfMemoryError e) { return true; } left -= m * 16L; return false;
    }
    long first(long p) { return a[(int) p]; }
    long second(long p) { return b[(int) p]; }
  }

  /** The answers, for the machine code: behind four words with the number of places less one and what was missed last, four for each place: a, b, the question (0 for an empty place), the
   *  answer. */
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
    table[p] = a; table[p + 1] = b; table[p + 2] = k; table[p + 3] = v; used++; return v;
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
  private boolean wider() {
    long need = (table.length - 4) * 16L; if (need > left || table.length > 1 << 28) return false;
    long[] t; try { t = new long[4 + (table.length - 4) * 2]; } catch (OutOfMemoryError e) { return false; }
    left -= need; t[0] = table[0] * 2 + 1; for (int p = 4; p < table.length; p += 4) if (table[p + 2] != 0) { int q = -find(t, table[p + 2], table[p], table[p + 1]); System.arraycopy(table, p, t, q, 4); }
    table = t; return true;
  }
  /** Whether TLC has to do something once, and after that there is an answer: it lists one of its constants. */
  boolean soon; private List<long[]> again = new ArrayList<>();
  /** Asks these questions once more, some times. Only before the code of a state or of several states begins: what one of them has found stays as it is until it is done. */
  void again() {
    if (again.isEmpty()) return; List<long[]> l = again; again = new ArrayList<>(); int d = dropped;
    for (long[] x : l) { soon = false; long v = answer(x[0], x[1], x[2]); if (dropped != d) return; int p = find(table, x[0], x[1], x[2]); if (p > 0) table[p + 3] = v; if (v == NO && soon && ++x[3] < 5) again.add(x); }
  }
  /** Forgets all answers, and with them the pairs. */
  private void drop() { again.clear(); Arrays.fill(table, 1, table.length, 0); used = 0; pair.m = 0; dropped++; }
  /** Answers what the machine code has missed. */
  /** How many questions had no answer yet. */
  long misses;
  void missed() { misses++; int o = Run.doing(Run.ASKING); try { ask(table[3], table[1], table[2]); } finally { Run.doing(o); } }
}
