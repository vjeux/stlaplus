package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/**
 * What can be known of a value before the search: that it is one value, one of a list, a number in a range, a set, function or sequence of such ones, or nothing. null: there is no value. {@link Infer} works with them.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the descriptions and how two of them are joined, met and grown, from src/infer.blood and docs/engine.md, section 2.
 * Here a function also has the way in which TLC keeps it, and a set whether it can be an interval: TLC prints these differently, so they never share a place in a row.
 */
class Descriptions {
  static final int ANY = 1, SAME = 2, LIST = 3, NUM = 4, SET = 5, FCN = 6, SEQ = 7;
  static final long LOWEST = Integer.MIN_VALUE, HIGHEST = Integer.MAX_VALUE; static final int MANY = 1 << 20, LONGEST = 256, MOST_SETS = 64;
  /** Whether a set can be one that TLC has listed, an interval, or one that TLC keeps as it was written. */
  static final int LISTED = 1, INTERVAL = 2, WRITTEN = 4;
  /** The same for what an operator makes of sets that can be so: TLC lists it, unless they are kept as they were written. */
  static int made(int how) { return LISTED | how & WRITTEN; }
  static final class D {
    final int kind; /** SAME. */ Value v; /** SAME: a set that TLC does not list. */ boolean lazy; /** SAME: `v` is the list, but TLC keeps the set as it was written, and so does a state. */ boolean written; /** LIST, in TLC's order. */ Value[] list; /** NUM. */ long lo, hi;
    /** SET, SEQ: what the members are, null if there are none, and how many there can be. */ D e; int most; /** SET. */ int how; /** SET: it is 1..n. */ boolean ones; /** FCN: as in `V.Fcn`. */ int form; Value[] dom; D[] parts; /** FCN: only the initial states say so. */ boolean loose;
    /** SAME: its word, see `word`. */ private long word; private int hash; /** LIST: what each of them has at an argument, by the word of that. LIST: the same as numbers, sets or functions, see `of`. */ private Map<Long, D> at1; private D[] as; D at(long w) { return at1 == null ? null : at1.get(w); } void at(long w, D d) { if (at1 == null) at1 = new HashMap<>(); at1.put(w, d); }
    /** In how many rounds it grew, the last one of them, and how many members there were at first. NUM: `first` is 1 if a number of more than 8 bits is written somewhere. */ int grown, at, first; private D lifted; private Lists.One of; /** All values that it allows, and what that took, as soon as somebody has asked for them; and how many they are, 0 if that is not known yet. Nothing changes a description after such a question. */ private Value[] values; private long took; private int count; /** What came out for the last other one. */ private D with, met; /** While coming down: what a step leaves as it was. */ boolean marked;
    D(int k) { kind = k; }
  }
  /** All that may be done is done. */
  static final class Enough extends RuntimeException { Enough() { super("enough", null, false, false); } }
  final Terms terms; long left; int round; private long looked; Descriptions(Terms t) { terms = t; looked = t.looked; }
  /** What was looked at in values since the last time counts, too. */
  void spend(long n) { long l = terms.looked; n += l - looked; looked = l; if ((left -= n) < 0) throw new Enough(); }

  static final D NOTHING = new D(ANY); final D yes = one(BoolValue.ValTrue), no = one(BoolValue.ValFalse), bools = some(new Value[] {BoolValue.ValFalse, BoolValue.ValTrue});
  static D any() { return NOTHING; }
  private static D one(Value v) { D d = new D(SAME); d.v = v; return d; }
  /** The same with a list, for a small set that TLC keeps as it was written. */
  static D written(D d) { if (d.kind != SAME) return d; D r = one(d.v); r.written = true; return r; }
  private static D some(Value[] l) { D d = new D(LIST); d.list = l; return d; }
  D range(long lo, long hi) { spend(4); lo = Math.max(lo, LOWEST); hi = Math.min(hi, HIGHEST); if (lo > hi) return null; D d = new D(NUM); d.lo = lo; d.hi = hi; return d; }
  D number(long lo, long hi) { D d = range(lo, hi); if (d != null && (lo < -128 || hi > (lo < 0 ? 127 : 255))) d.first = 1; return d; }
  D set(D e, long most, int how) { return row(SET, e, most, 0, how, false); }
  D sequence(D e, long most) { return row(SEQ, e, most, 0, 0, false); }
  D row(int kind, D e, long most, int first, int how, boolean ones) { spend(6); D d = new D(kind); d.e = e; d.most = e == null || most < 0 ? 0 : (int) Math.min(most, MANY); d.first = first; d.how = how; d.ones = ones; return d; }
  D function(int form, Value[] dom, D[] parts) { spend(4 + parts.length); D d = new D(FCN); d.form = form; d.dom = dom; d.parts = parts; return d; }
  D with(D f, int i, D x) { if (f.parts[i] == x) return f; D[] p = f.parts.clone(); p[i] = x; D d = function(f.form, f.dom, p); d.loose = f.loose; d.of = f.of; return d; }
  /** The arguments of a function. */
  Lists.One domain(D f) { Lists.One l = f.of; if (l == null) l = f.of = list(f.dom); return l; }
  /** Whether two functions have the same arguments. */
  boolean over(D f, D g) { return f.dom == g.dom || f.dom.length == g.dom.length && domain(f) == domain(g); }
  /** Whether it is one value that is listed. */
  static boolean known(D d) { return d != null && d.kind == SAME && !d.lazy; }
  static boolean unbounded(D d) { return d.lo == LOWEST || d.hi == HIGHEST; }

  /** The word of a value; 0 if it has none. */
  long word(Value v) { if (v instanceof IntValue || v instanceof BoolValue) return terms.of(v); Long w = words.get(v); if (w == null) { long x; try { x = terms.of(v); } catch (Code.Ask e) { x = 0; } words.put(v, w = x); } return w; }
  private final Map<Value, Long> words = new IdentityHashMap<>(); private final Map<Value, D> knows = new IdentityHashMap<>();
  /** The same for one that is known. */
  long word(D d) { long w = d.word; if (w == 0) w = d.word = word(d.v); return w; }
  /** The list of these values as `Lists` has it; null if one of them has no word. */
  Lists.One list(Value[] l) {
    Lists.One o = terms.lists.had(l); if (o != null) return o; int n = l.length; if (n > row.length) row = new long[2 * n]; long[] w = row; for (int i = 0; i < n; i++) if ((w[i] = word(l[i])) == 0) return null; return terms.lists.of(l, w);
  }
  private long[] row = new long[64];
  /** The number that equal values have in common, however they are written. */
  int equal(Value v) { return (int) word(v); }
  /** The value with all its parts listed and sorted, or null. */
  Value plain(Value v) { try { Value w = Questions.sorted(v); return w == null || Shape.wide(w) || word(w) == 0 ? null : w; } catch (RuntimeException | StackOverflowError e) { return null; } }
  D know(Value v) { if (v instanceof BoolValue) return ((BoolValue) v).val ? yes : no; D d = knows.get(v); if (d == null) { spend(8); knows.put(v, d = known(v)); } else spend(1); return d; }
  private D known(Value v) {
    Value w = plain(v); if (w != null) return one(w);
    if (v instanceof SetPredValue || v instanceof SetDiffValue || v instanceof SetCapValue || v instanceof SetCupValue || v instanceof UnionValue || v instanceof SubsetValue || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue || v instanceof UserValue) { D d = one(v); d.lazy = true; return d; }
    return any();
  }
  /** One of these values, which are in TLC's order. */
  D listed(Value[] l) {
    if (l.length == 0) return null; if (l.length == 1) return know(l[0]); spend(l.length); if (l.length <= LONGEST) return some(l); D r = null; for (long i = 0; i < 64; i++) r = join(r, know(l[(int) (i * (l.length - 1) / 63)])); return r;
  }
  /** What the members of a set are, without listing it. */
  D members(Value s) {
    spend(8); if (s instanceof SetEnumValue) { Value w = plain(s); if (w != null) return listed(elements(w)); D r = null; for (Value v : elements(s)) r = join(r, know(v)); return r; } if (s instanceof IntervalValue) return number(((IntervalValue) s).low, ((IntervalValue) s).high);
    if (s instanceof KSubsetValue) return any(); if (s instanceof SubsetValue) { D e = members(((SubsetValue) s).set); return set(e, count(e), LISTED); }
    if (s instanceof SetCupValue) return unite(members(((SetCupValue) s).set1), members(((SetCupValue) s).set2)); if (s instanceof SetCapValue) return meet(members(((SetCapValue) s).set1), members(((SetCapValue) s).set2));
    if (s instanceof SetDiffValue) { D d = members(((SetDiffValue) s).set1); Value w = plain(((SetDiffValue) s).set2); return w instanceof SetEnumValue ? without(d, elements(w)) : d; }
    if (s instanceof SetPredValue) return members(((SetPredValue) s).inVal); if (s instanceof UnionValue) return each(members(((UnionValue) s).set));
    if (s instanceof SetOfFcnsValue) { D d = know(((SetOfFcnsValue) s).domain); return d != null && known(d) ? over(d.v, members(((SetOfFcnsValue) s).range)) : any(); }
    if (s instanceof SetOfRcdsValue) {
      SetOfRcdsValue r = (SetOfRcdsValue) s; Integer[] o = new Integer[r.names.length]; for (int i = 0; i < o.length; i++) o[i] = i; Arrays.sort(o, (a, b) -> r.names[a].compareTo(r.names[b]));
      Value[] n = new Value[o.length]; D[] p = new D[n.length]; for (int i = 0; i < n.length; i++) { n[i] = new StringValue(r.names[o[i]]); if ((p[i] = members(r.values[o[i]])) == null) return null; } return function(V.RECORD, n, p);
    }
    if (s instanceof SetOfTuplesValue) { Value[] l = ((SetOfTuplesValue) s).sets; D[] p = new D[l.length]; for (int i = 0; i < p.length; i++) if ((p[i] = members(l[i])) == null) return null; return function(V.TUPLE, V2.numbers(1, p.length), p); }
    if (s instanceof UserValue) { Object u = ((UserValue) s).userObj; if (u instanceof tlc2.module.Naturals) return range(0, HIGHEST); if (u instanceof tlc2.module.Integers) return range(LOWEST, HIGHEST); Value e = elementsOf(s); if (e != null) return sequence(members(e), MANY); }
    return any();
  }
  /** The set S, if `s` is Seq(S) and somebody knows it; else null. */
  Value elementsOf(Value s) { return null; }
  static Value[] elements(Value s) { return ((SetEnumValue) s).elems.toArray(); }
  /** The arguments of a function over this set, and the way in which TLC keeps it; null if there are too many. */
  private Value[] arguments; private int way;
  private boolean domain(Value s) {
    if (s instanceof IntervalValue) { long n = (long) ((IntervalValue) s).high - ((IntervalValue) s).low + 1; if (n > LONGEST || n <= 0) return false; arguments = V2.numbers(((IntervalValue) s).low, (int) n); way = V.INTERVAL; return true; }
    if (!(s instanceof SetEnumValue) || !s.isNormalized() || ((SetEnumValue) s).elems.size() > LONGEST || ((SetEnumValue) s).elems.size() == 0) return false; arguments = elements(s); way = V.FUNCTION; return Shape.domain(arguments);
  }
  /** Functions over a set that all have such values. */
  D over(Value s, D e) { if (!domain(s)) return any(); if (e == null) return null; D[] p = new D[arguments.length]; Arrays.fill(p, e); return function(way, arguments, p); }
  D over(Value s, java.util.function.Function<Value, D> f) { if (!domain(s)) return any(); int k = way; Value[] d = arguments; D[] p = new D[d.length]; for (int i = 0; i < p.length; i++) if ((p[i] = f.apply(d[i])) == null) return null; return whole(function(k, d, p)); }
  /** What the members of the sets are that this can be. */
  D each(D d) { D l = of(d, SET); return l == null ? null : l.kind == SET ? l.e : l.kind == ANY ? l : null; }

  /** What an operator can take of it: numbers (NUM), sets, or functions and sequences (FCN). The others are an error, so nothing goes on with them. */
  D of(D d, int kind) {
    if (d == null) return null; D l = lift(d); if (l.kind != LIST) return l; int k = kind == NUM ? 0 : kind == SET ? 1 : 2; if (l.as == null) l.as = new D[3]; D x = l.as[k]; if (x == null) x = l.as[k] = only(l, kind); return x == NONE ? null : x;
  }
  private D only(D l, int kind) {
    List<Value> r = new ArrayList<>(); for (Value v : l.list) if (kind == NUM ? v instanceof IntValue : kind == SET ? v instanceof SetEnumValue || v instanceof IntervalValue : v instanceof TupleValue || v instanceof RecordValue || v instanceof FcnRcdValue) r.add(v);
    D x = listed(r.toArray(new Value[0])); return x == null ? NONE : lift(x);
  }
  /** The same as a range, a set, a function or a sequence, if all values allow that. */
  D lift(D d) { if (d.kind != SAME && d.kind != LIST) return d; if (d.lifted == null) d.lifted = lifted(d); return d.lifted; }
  private D lifted(D d) {
    if (d.kind == SAME) {
      Value v = d.v; if (v instanceof IntValue) return number(((IntValue) v).val, ((IntValue) v).val);
      if (d.lazy) { D e = members(v); return set(e, count(e), WRITTEN); } if (v instanceof IntervalValue) { D e = members(v); return row(SET, e, count(e), 0, INTERVAL, e == null || e.lo == 1); }
      if (v instanceof SetEnumValue) { D e = members(v); return row(SET, e, ((SetEnumValue) v).elems.size(), 0, d.written ? WRITTEN : LISTED, false); }
      V.Fcn f; try { f = V2.open(v); } catch (Code.Ask x) { return any(); } if (f == null) return d; if (f.vals.length > LONGEST) return any(); D[] p = new D[f.vals.length]; for (int i = 0; i < p.length; i++) p[i] = know(((V.Known) f.vals[i]).v); return function(f.kind, f.dom, p);
    }
    Value[] l = d.list; boolean n = true, s = true, f = true; for (Value v : l) { n &= v instanceof IntValue; s &= v instanceof SetEnumValue || v instanceof IntervalValue; f &= v instanceof TupleValue || v instanceof RecordValue || v instanceof FcnRcdValue; }
    if (n) return number(((IntValue) l[0]).val, ((IntValue) l[l.length - 1]).val); if (!s && !f) return d; D r = null; for (Value v : l) { D x = lift(know(v)); if (f && r != null && !(tuple(r) && tuple(x)) && !(r.kind == FCN && x.kind == FCN && r.form == x.form && over(r, x))) return d; r = join(r, x); if (r.kind == ANY) return d; } return r;
  }
  /** Whether it is a function on 1..n, however it is written: TLC takes each of them for a member of Seq(S). */
  static boolean row(D d) { if (d.kind != FCN || d.form == V.RECORD) return false; if (d.form != V.TUPLE) for (int i = 0; i < d.dom.length; i++) if (!(d.dom[i] instanceof IntValue) || ((IntValue) d.dom[i]).val != i + 1) return false; return true; }
  static boolean tuple(D d) { return d.kind == SEQ || d.kind == FCN && d.form == V.TUPLE; }

  /** How many values it allows, at most MANY. */
  int count(D d) { if (d == null) return 0; if (d.kind == LIST) return d.list.length; if (d.count == 0) d.count = counted(d); return d.count; }
  private int counted(D d) {
    long n = 1; switch (d.kind) {
      case SAME: return 1; case ANY: return MANY; case NUM: n = d.hi - d.lo + 1; break; case FCN: for (int i = 0; i < d.parts.length && n < MANY; i++) n *= count(d.parts[i]); break;
      default: { long c = count(d.e); if (d.kind == SET) { n = c > 20 ? MANY : 1L << c; break; } if (c <= 1) return c == 0 ? 1 : Math.min(d.most + 1, MANY); long p = 1; for (int i = 0; i < d.most && n < MANY; i++) { p *= c; n += p; } }
    } return (int) Math.min(n, MANY);
  }
  /** All values that it allows, in TLC's order; null if they are too many. */
  Value[] list(D d) {
    if (d.kind == LIST) return d.list; if (d.kind == SAME && (d.lazy || d.written)) return null; if (d.values != null) { spend(d.took); return d.values == NOT ? null : d.values; }
    long had = left; Value[] r = listed(d); d.took = had - left; d.values = r == null ? NOT : r; return r;
  }
  private static final Value[] NOT = new Value[0];
  private Value[] listed(D d) {
    if (d.kind == SAME) return new Value[] {d.v}; int c = count(d); if (c > LONGEST || (d.kind == SET || d.kind == SEQ) && c > MOST_SETS) return null; spend(4L * c); if (d.kind == NUM) return V2.numbers((int) d.lo, c);
    List<Value> r = new ArrayList<>();
    if (d.kind == SET) { if (d.how != LISTED) return null; Value[] l = d.e == null ? new Value[0] : list(d.e); if (l == null) return null; for (int m = 0; m < 1 << l.length; m++) { ValueVec w = new ValueVec(); for (int i = 0; i < l.length; i++) if ((m >> i & 1) != 0) w.addElement(l[i]); r.add(new SetEnumValue(w, true)); } }
    else if (d.kind == SEQ) { Value[] l = d.e == null ? new Value[0] : list(d.e); if (l == null) return null; List<Value[]> last = new ArrayList<>(); last.add(new Value[0]); r.add(new TupleValue(new Value[0])); for (int n = 1; n <= d.most && l.length > 0; n++) { List<Value[]> next = new ArrayList<>(); for (Value[] a : last) for (Value x : l) { Value[] b = Arrays.copyOf(a, n); b[n - 1] = x; next.add(b); r.add(new TupleValue(b)); } last = next; } }
    else { Value[][] l = new Value[d.parts.length][]; for (int i = 0; i < l.length; i++) if ((l[i] = list(d.parts[i])) == null) return null; V.Fcn f = new V.Fcn(d.form, d.dom, null); Value[] e = new Value[l.length]; int[] at = new int[l.length]; for (int k = 0; k < c; k++) { for (int i = 0; i < e.length; i++) e[i] = l[i][at[i]]; r.add(V2.whole(f, e.clone())); for (int i = e.length - 1; i >= 0 && ++at[i] == l[i].length; i--) at[i] = 0; } }
    return sort(r);
  }
  /** These values in TLC's order, each once; null if TLC can't compare them, or if two equal ones are written in different ways. */
  Value[] sort(List<Value> l) { int[] f = new int[l.size()]; try { for (int i = 0; i < f.length; i++) f[i] = Terms.form(terms.of(l.get(i))); return sort(f, f.length); } catch (Code.Ask e) { return null; } }
  /** The same for forms of {@link Terms}, whose numbers say whether two of them are equal. */
  private Value[] sort(int[] f, int n) {
    spend(4L * n); if (n > 1 << 14) return null; long h = n; for (int i = 0; i < n; i++) { h = (h ^ f[i]) * Pack.MIX; h ^= h >>> 32; } Sorted s = sorted.get(h); if (s != null && s.is(f, n)) return s.to; s = new Sorted(Arrays.copyOf(f, n)); s.to = sort1(f, n); sorted.put(h, s); return s.to;
  }
  /** What came out for values in this order. */
  private static final class Sorted { final int[] from; Value[] to; Sorted(int[] f) { from = f; } boolean is(int[] f, int n) { if (n != from.length) return false; for (int i = 0; i < n; i++) if (f[i] != from[i]) return false; return true; } }
  private final Map<Long, Sorted> sorted = new HashMap<>();
  private Value[] sort1(int[] f, int n) {
    if (parts == null) parts = new Mould.Known(); Mould m = new Mould(terms, parts); Map<Integer, Integer> seen = new HashMap<>(); int[] r = new int[n]; int k = 0;
    for (int i = 0; i < n; i++) { Integer o = seen.putIfAbsent((int) terms.word(f[i]), f[i]); if (o != null) { if (o != f[i]) return null; continue; } if (!m.takes(f[i])) return null; r[k++] = f[i]; if (k > LONGEST) return null; }
    Integer[] o = new Integer[k]; for (int i = 0; i < k; i++) o[i] = r[i]; Arrays.sort(o, terms::compare); Value[] v = new Value[k]; for (int i = 0; i < k; i++) { v[i] = terms.value(terms.word(o[i])); if (!printed(o[i], v[i])) return null; } return v;
  }
  private Mould.Known parts; private final Map<Integer, Boolean> prints = new HashMap<>();
  private boolean printed(int f, Value v) { Boolean b = prints.get(f); if (b == null) prints.put(f, b = Print.can(v)); return b; }
  private Value[] both(Value[] a, Value[] b) {
    if (a == b) return a; int n = a.length + b.length; spend(n); Lists.One x = list(a), y = list(b); if (x == null || y == null) return null; if (x == y) return a;
    long k = (long) x.id << 32 | y.id; int q = pair(k); if (pairs[q] != 0) { Value[] r = results[q]; if (r == ALL) return a; if (n <= 2 * LONGEST) spend(4L * n); return r; }
    Value[] r = both(x, y); if (++met * 2 > pairs.length) { long[] o = pairs; Value[][] v = results; pairs = new long[2 * o.length]; results = new Value[pairs.length][]; for (int i = 0; i < o.length; i++) if (o[i] != 0) { int p = pair(o[i]); pairs[p] = o[i]; results[p] = v[i]; } } q = pair(k); pairs[q] = k; results[q] = r; return r == ALL ? a : r;
  }
  /** What came out for two lists, by their numbers: the same two meet again and again. ALL: the first one has all that is in the second. */
  private long[] pairs = new long[256]; private Value[][] results = new Value[256][]; private int met; private static final Value[] ALL = new Value[0];
  private int pair(long k) { int m = pairs.length - 1, q = (int) (k * Pack.MIX >>> 32) & m; while (pairs[q] != 0 && pairs[q] != k) q = q + 1 & m; return q; }
  private Value[] both(Lists.One x, Lists.One y) {
    boolean all = true; for (long w : y.words) all &= x.place(w) >= 0; if (all) return ALL; Value[] a = x.list, b = y.list; try { if (a.length + b.length > 2 * LONGEST) return null; int[] f = new int[a.length + b.length]; int n = 0; for (long w : x.words) f[n++] = Terms.form(w); for (long w : y.words) f[n++] = Terms.form(w); return sort(f, n); } catch (Code.Ask e) { return null; }
  }

  /** What holds for both. The first one itself if it covers the second. */
  D join(D a, D b) { if (a == b || b == null) return a; D r = joined(a, b); return r == a && a.marked ? unmarked(a) : r; }
  D unmarked(D d) { if (!d.marked || d.kind == FCN) return d; D r = copy(d); r.marked = false; return r; }
  D copy(D d) { spend(8); D r = new D(d.kind); r.v = d.v; r.lazy = d.lazy; r.written = d.written; r.list = d.list; r.lo = d.lo; r.hi = d.hi; r.e = d.e; r.most = d.most; r.how = d.how; r.ones = d.ones; r.form = d.form; r.dom = d.dom; r.parts = d.parts; r.loose = d.loose; r.first = d.first; r.marked = d.marked; return r; }
  private D joined(D a, D b) {
    if (a == null) return b; if (a.kind == ANY) return a; if (b.kind == ANY) return b; if (a.kind == SAME && b.kind == SAME && (a.v == b.v && a.written == b.written || !a.lazy && !b.lazy && a.written == b.written && word(a.v) == word(b.v))) return a; D p = lift(a), q = lift(b);
    if (p.kind == ANY || q.kind == ANY) return any();
    if (p.kind == q.kind) switch (p.kind) {
      case NUM: { if (q.lo >= p.lo && q.hi <= p.hi) return p; D r = range(Math.min(p.lo, q.lo), Math.max(p.hi, q.hi)); r.first = Math.max(p.first, q.first); return r; }
      case SET: case SEQ: { D e = unite(p.e, q.e); int how = p.how | q.how; if (e == p.e && q.most <= p.most && how == p.how && (!p.ones || q.ones)) return p; return row(p.kind, e, Math.max(p.most, q.most), Math.max(p.first, q.first), how, p.ones && q.ones); }
      case FCN: if (p.form == q.form && over(p, q)) { D r = p; for (int i = 0; i < p.parts.length; i++) { D x = either(p.parts[i], q.parts[i]); if (x != p.parts[i]) { if (r == p) { r = function(p.form, p.dom, p.parts.clone()); r.loose = p.loose; } r.parts[i] = x; } } return r; }
    }
    if (tuple(p) && tuple(q)) { D x = sequence(p), y = sequence(q); return join(x, y); }
    Value[] l = list(a), m = l == null ? null : list(b); Value[] r = m == null ? null : both(l, m); return r == null ? any() : r == l && a.kind == LIST ? a : listed(r);
  }
  D sequence(D d) { if (d.kind == SEQ) return d; D e = null; for (D x : d.parts) e = unite(e, x); return sequence(e, d.parts.length); }
  /** The same for members of sets and elements of sequences: they stay a list as long as that is possible. */
  D unite(D a, D b) {
    if (a == b || b == null) return a; if (a == null || a.kind == ANY) return a == null ? b : a; if (b.kind == ANY) return b;
    Value[] l = list(a), m = l == null ? null : list(b); if (m != null) { Value[] r = both(l, m); if (r == l) return unmarked(a); if (r != null) return listed(r); } return join(a, b);
  }
  /** For the two sides of an IF: a few whole values stay whole values. */
  D either(D a, D b) { return a != null && b != null && (a.kind == SAME || a.kind == LIST) && (b.kind == SAME || b.kind == LIST) ? unite(a, b) : join(a, b); }

  boolean fits(Value v, D d) {
    if (d == null) return false; spend(2); switch (d.kind) {
      case ANY: return true; case SAME: return d.lazy ? fits(v, lift(d)) : equal(v) == (int) word(d); case LIST: return among(d, v);
      case NUM: return v instanceof IntValue && ((IntValue) v).val >= d.lo && ((IntValue) v).val <= d.hi;
      case SET: { if (v instanceof IntervalValue) { int n = v.size(); return n <= d.most && (n == 0 || n > LONGEST || fits(IntValue.gen(((IntervalValue) v).low), d.e) && fits(IntValue.gen(((IntervalValue) v).high), d.e)); } if (!(v instanceof SetEnumValue)) return false; Value[] l = elements(v); if (l.length > d.most) return false; for (Value x : l) if (!fits(x, d.e)) return false; return true; }
      // A function on 1..n is a sequence, too: TLC finds it in Seq(S).
      case SEQ: { if (v instanceof TupleValue) { if (((TupleValue) v).elems.length > d.most) return false; for (Value x : ((TupleValue) v).elems) if (!fits(x, d.e)) return false; return true; } if (!(v instanceof FcnRcdValue)) return false; D l = lift(know(v)); if (!row(l) || l.parts.length > d.most) return false; for (D q : l.parts) if (!known(q) || !fits(q.v, d.e)) return false; return true; }
      // A frame says where an invariant can say something, and not what is allowed: <<0, 0>> goes with one that <<-1, -1, -1>> gave.
      default: { D l = lift(know(v)); if (l.kind != FCN || !over(l, d)) return d.loose; for (int i = 0; i < l.parts.length; i++) if (!known(l.parts[i]) || !fits(l.parts[i].v, d.parts[i])) return false; return true; }
    }
  }
  /** Whether TLC would write it in this way in a state: 1..2 is equal to {1, 2}, and a condition with the one says nothing about how a variable has the other. */
  private boolean written(Value v, D d) {
    if (d == null) return false; spend(2); switch (d.kind) {
      case ANY: case NUM: return true; case SAME: return d.lazy || word(v) == word(d.v); case LIST: { Lists.One l = among(d); long w = word(v); return l != null && w != 0 && l.place(w) >= 0; }
      case SET: if (v instanceof IntervalValue) return d.how == INTERVAL; if (d.how != LISTED || !(v instanceof SetEnumValue)) return false; for (Value x : elements(v)) if (!written(x, d.e)) return false; return true;
      case SEQ: if (!(v instanceof TupleValue)) return false; for (Value x : ((TupleValue) v).elems) if (!written(x, d.e)) return false; return true;
      default: { D l = lift(know(v)); if (d.loose && !(l.kind == FCN && over(l, d))) return true; if (l.kind != FCN || l.form != d.form) return false; for (int i = 0; i < l.parts.length; i++) if (!known(l.parts[i]) || !written(l.parts[i].v, d.parts[i])) return false; return true; }
    }
  }
  private Lists.One among(D d) { Lists.One l = d.of; if (l == null) l = d.of = list(d.list); return l; }
  private boolean among(D d, Value v) { Lists.One l = among(d); long w = word(v); return l != null && w != 0 && l.alike(w) >= 0; }
  /** Those of the values that pass a test. */
  D kept(D d, java.util.function.Predicate<Value> good) { Value[] l = d.kind == SAME ? new Value[] {d.v} : d.list; List<Value> r = new ArrayList<>(); for (Value v : l) { spend(4); if (good.test(v)) r.add(v); } return r.size() == l.length ? d : listed(r.toArray(new Value[0])); }
  static final D NONE = new D(ANY);
  private static boolean whole(int kind) { return kind == SAME || kind == LIST; }
  /** What both allow; the first one itself if the second allows all of it. */
  D meet(D a, D b) { if (a == b) return a; if (a == null || b == null) return null; if (b.kind == ANY) return a; if (a.with == b) { spend(1); return a.met == NONE ? null : a.met; } D r = met(a, b); a.with = b; a.met = r == null ? NONE : r; return r; }
  private D met(D a, D b) {
    if (a == b) return a; if (a == null || b == null) return null; if (b.kind == ANY) return a; if (b.loose && !(lift(a).kind == FCN && over(lift(a), b))) return a; if (a.loose && !(lift(b).kind == FCN && over(lift(b), a))) return b; if (a.kind == ANY) return b;
    if (whole(a.kind) && !a.lazy) { if (a.kind == LIST && b.kind == LIST && (a.list == b.list || a.list.length == b.list.length && among(a) == among(b) && among(a) != null)) return a; return kept(a, v -> fits(v, b)); } if (whole(b.kind) && !b.lazy) { D r = kept(b, v -> fits(v, a)); if (r != null) for (Value v : r.kind == SAME ? new Value[] {r.v} : r.list) if (!written(v, a)) return a; return r; } D p = lift(a), q = lift(b);
    if (p.kind == NUM && q.kind == NUM) return p.lo >= q.lo && p.hi <= q.hi ? a : range(Math.max(p.lo, q.lo), Math.min(p.hi, q.hi));
    if (p.kind == q.kind && (p.kind == SET || p.kind == SEQ)) { D e = meet(p.e, q.e); if (e == p.e && p.most <= q.most) return a; return row(p.kind, e, Math.min(p.most, q.most), p.first, p.how, p.ones); }
    if (p.kind == FCN && q.kind == FCN) { if (!over(p, q)) return null; D r = p; for (int i = 0; i < p.parts.length; i++) { D x = meet(p.parts[i], q.parts[i]); if (x == null) return null; r = with(r, i, x); } if (p.loose && !q.loose) { r = function(r.form, r.dom, r.parts); return r; } return r == p ? a : r; }
    if (p.kind == SEQ && row(q) && q.parts.length <= p.most) return parts(tuple(q) ? q : function(V.TUPLE, q.dom, q.parts), p.e); if (q.kind == SEQ && row(p) && p.parts.length <= q.most) return parts(p, q.e); return null;
  }
  private boolean alike(D a, D b) { return a.kind == FCN && b.kind == FCN && a.form == b.form && over(a, b); }
  private D parts(D f, D e) { D r = f; for (int i = 0; i < f.parts.length; i++) { D x = meet(f.parts[i], e); if (x == null) return null; r = with(r, i, x); } return r; }
  D within(D a, D s) { return a == null || s == null ? null : s.kind == ANY ? a : meet(a, each(s)); }
  D without(D a, Value[] s) {
    if (a == null || s.length > LONGEST) return a; Set<Integer> w = new HashSet<>(); for (Value v : s) w.add(equal(v)); if (whole(a.kind) && !a.lazy) return kept(a, v -> !w.contains(equal(v)));
    if (a.kind == NUM) { long lo = a.lo, hi = a.hi; while (lo <= hi && w.contains(equal(IntValue.gen((int) lo)))) lo++; while (lo <= hi && w.contains(equal(IntValue.gen((int) hi)))) hi--; return lo == a.lo && hi == a.hi ? a : range(lo, hi); } return a;
  }

  // Rounds in which a range, a length and the members of a set may grow before they become a guess.
  private static final int NUMBERS = 6, LENGTHS = 3, ELEMENTS = 16;
  /** Joins `b` into what a variable can be. What keeps growing takes the limit that the invariants give, or has no end. */
  D grow(D a, D b, D limit) {
    if (a == b || b == null) return a; if (a == null) return settled(b); if (a.kind == ANY) return a; D p = lift(a), q = lift(b);
    if (p.kind == FCN && q.kind == FCN && alike(p, q)) { boolean s = limit != null && alike(limit, p); D r = p; for (int i = 0; i < p.parts.length; i++) r = with(r, i, grow(p.parts[i], q.parts[i], s ? limit.parts[i] : null)); return r == p && whole(a.kind) && whole(b.kind) ? a : r; }
    D made = join(a, b); if (made == a || made == p || made.kind == ANY || made.kind == FCN || whole(made.kind)) return made; D r = copy(made); r.marked = false; D old = made.kind == SEQ && p.kind == FCN ? sequence(p) : p; r.grown = old.grown + (old.at == round ? 0 : 1); r.at = round;
    if (r.kind == NUM && p.kind == NUM && r.grown > NUMBERS) { boolean k = limit != null && limit.kind == NUM; if (r.lo < p.lo) r.lo = k ? limit.lo : LOWEST; if (r.hi > p.hi) r.hi = k ? limit.hi : HIGHEST; }
    if ((r.kind == SET || r.kind == SEQ) && old.kind == r.kind) { r.first = old.first > 0 ? old.first : old.most; if (r.most > old.most && r.grown > LENGTHS) r.most = limit != null && limit.kind == r.kind ? limit.most : MANY; if (r.e != old.e && r.grown > ELEMENTS) r.e = any(); }
    return r;
  }
  /** As a variable holds it: functions by their parts. */
  D settled(D d) { if (d.kind == SAME) return d; D l = lift(d); if (l.kind == NUM && !unbounded(l)) return number(l.lo, l.hi); if (l.kind != FCN) return l; D r = l; for (int i = 0; i < l.parts.length; i++) r = with(r, i, settled(l.parts[i])); return r; }
  /** A function whose parts are all known is a known value. */
  D whole(D f) { for (D p : f.parts) if (!known(p) || p.written) return f; Value[] e = new Value[f.parts.length]; for (int i = 0; i < e.length; i++) e[i] = f.parts[i].v; Value v = V2.whole(new V.Fcn(f.form, f.dom, null), e); if (word(v) == 0) return f; D r = one(v); r.lifted = f; return r; }
  /** For messages. */
  static String say(D d) {
    if (d == null) return "none"; switch (d.kind) { case ANY: return "any"; case SAME: { String t = String.valueOf(d.v); return (d.lazy ? "unlisted " : "") + d.v.getClass().getSimpleName().replace("Value", " ") + (t.length() > 60 ? t.substring(0, 60) + "..." : t); } case LIST: { String t = Arrays.toString(d.list); return "one of " + d.list.length + " " + (t.length() > 60 ? t.substring(0, 60) + "..." : t); } case NUM: return (d.lo == LOWEST ? "" : d.lo) + ".." + (d.hi == HIGHEST ? "" : d.hi); case SET: return "set" + (d.how == LISTED ? "" : d.how == INTERVAL ? " as interval" : " both ways") + " of " + d.most + " from {" + say(d.e) + "}"; case SEQ: return "sequence of " + d.most + " from {" + say(d.e) + "}"; }
    StringBuilder b = new StringBuilder(d.form == V.TUPLE ? "<<" : d.form == V.RECORD ? "[" : d.form == V.INTERVAL ? "interval[" : "function["); for (int i = 0; i < d.parts.length && i < 4; i++) b.append(i > 0 ? ", " : "").append(say(d.parts[i])); return b.append(d.parts.length > 4 ? ", ... " + d.parts.length : "").append("]").toString();
  }
  /** Whether two of them say the same. */
  /** The same number for equal descriptions. */
  int hash(D d) { if (d == null) return 0; if (d.hash == 0) d.hash = hashed(d); return d.hash; }
  private int hashed(D d) {
    int h = d.kind * 31 + 7; switch (d.kind) { case ANY: return h; case SAME: return d.lazy ? h + 1 : h + (int) word(d); case LIST: { Lists.One l = among(d); return l == null ? h : h + l.id; } case NUM: return (h + (int) d.lo) * 31 + (int) d.hi; case FCN: h += d.parts.length; for (D p : d.parts) h = h * 31 + hash(p); return h; default: return (h + d.most) * 31 + hash(d.e); }
  }
  /**
   * Whether both are one node in blood-tla, see `one` in src/infer.blood: equal ones are, also in what only a guess starts from. One that grew keeps its own counts.
   */
  boolean one(D a, D b) {
    if (a == b) return true; if (a == null || b == null || a.kind != b.kind || a.grown != 0 || b.grown != 0 || a.loose || b.loose) return false; spend(1); switch (a.kind) {
      case ANY: case SAME: case LIST: return same(a, b); case NUM: return a.first == b.first && same(a, b); case FCN: if (!alike(a, b)) return false; for (int i = 0; i < a.parts.length; i++) if (!one(a.parts[i], b.parts[i])) return false; return true;
      default: return a.most == b.most && a.how == b.how && a.ones == b.ones && a.first == b.first && one(a.e, b.e);
    }
  }
  boolean same(D a, D b) {
    if (a == b) return true; if (a == null || b == null || a.kind != b.kind) return false; spend(1); switch (a.kind) {
      case ANY: return true; case SAME: return a.written == b.written && (a.v == b.v || !a.lazy && !b.lazy && word(a.v) == word(b.v)); case LIST: return a.list == b.list || a.list.length == b.list.length && among(a) == among(b) && among(a) != null; case NUM: return a.lo == b.lo && a.hi == b.hi;
      case FCN: if (!alike(a, b)) return false; for (int i = 0; i < a.parts.length; i++) if (!same(a.parts[i], b.parts[i])) return false; return true; default: return a.most == b.most && a.how == b.how && a.ones == b.ones && same(a.e, b.e);
    }
  }
}
