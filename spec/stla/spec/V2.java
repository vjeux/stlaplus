package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/** Between TLC's values and descriptions. */
final class V2 {
  static boolean same(Value[] a, Value[] b) {
    if (a.length != b.length) return false;
    for (int i = 0; i < a.length; i++) if (a[i] != b[i]) { if (!Shape.fits(a[i], b[i]) || !a[i].equals(b[i])) return false; }
    return true;
  }
  /** TLC sorts a value when it needs that, and `Print` shows whether it has. So it is not up to this package to do it. */
  static void sorted(Value v) { if (!v.isNormalized()) throw new Code.Ask("a value that TLC has not sorted yet"); }
  static Value[] numbers(int low, int n) { Value[] d = new Value[n]; for (int i = 0; i < n; i++) d[i] = IntValue.gen(low + i); return d; }
  /** A function whose arguments are of one kind, or model values and one other kind; else null. */
  static V.Fcn open(Value v) {
    if (v instanceof TupleValue) { Value[] e = ((TupleValue) v).elems; return new V.Fcn(V.TUPLE, numbers(1, e.length), known(e)); }
    if (v instanceof RecordValue) { RecordValue r = (RecordValue) v; sorted(r); Value[] d = new Value[r.names.length]; for (int i = 0; i < d.length; i++) d[i] = new StringValue(r.names[i]); return new V.Fcn(V.RECORD, d, known(r.values)); }
    if (v instanceof FcnRcdValue) {
      FcnRcdValue f = (FcnRcdValue) v; sorted(f);
      // TLC puts functions over empty intervals in order by the lower bound, and nobody knows that from the row.
      if (f.intv != null) return f.intv.size() != f.values.length || f.values.length == 0 ? null : new V.Fcn(V.INTERVAL, numbers(f.intv.low, f.values.length), known(f.values));
      return f.domain.length == 0 || !Shape.domain(f.domain) ? null : new V.Fcn(V.FUNCTION, f.domain, known(f.values));
    }
    return null;
  }
  /** How many registers a description has. */
  static int words(V v) {
    if (v instanceof V.Known) return 0;
    if (v instanceof V.Range) return 2;
    if (v instanceof V.Set) return ((V.Set) v).w.length;
    if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; if (f.words < 0) { int n = 0; for (V x : f.vals) n += words(x); f.words = n; } return f.words; }
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; if (s.words < 0) { int n = 1; for (V x : s.vals) n += words(x); s.words = n; } return s.words; }
    if (v instanceof V.Few) { V.Few f = (V.Few) v; int n = f.head().length; for (V x : f.vals) n += words(x); return n; }
    return 1;
  }
  /** Whether a part of it is TLC's value itself, and the word only its number in {@link Kept}. */
  static boolean held(V v) {
    if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; if (f.held == 0) { f.held = 1; for (V x : f.vals) if (held(x)) { f.held = 2; break; } } return f.held == 2; }
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; if (s.held == 0) { s.held = 1; for (V x : s.vals) if (held(x)) { s.held = 2; break; } } return s.held == 2; }
    return v instanceof V.Held;
  }
  /** Those of a whole state. */
  static int[] registers(V[] l) { int n = 0; for (V v : l) n += words(v); int[] r = new int[n], at = {0}; for (V v : l) put(v, r, at); if (at[0] != n) throw new IllegalStateException("another number of registers"); return r; }
  private static void put(V v, int[] r, int[] at) {
    if (v instanceof V.Int) r[at[0]++] = ((V.Int) v).r; else if (v instanceof V.Fcn) for (V x : ((V.Fcn) v).vals) put(x, r, at); else if (v instanceof V.Seq) { r[at[0]++] = ((V.Seq) v).len; for (V x : ((V.Seq) v).vals) put(x, r, at); }
    else for (int k : registers(v, new ArrayList<>())) r[at[0]++] = k;
  }
  static List<Integer> registers(V v, List<Integer> l) {
    if (v instanceof V.Int) l.add(((V.Int) v).r); else if (v instanceof V.Bool) l.add(((V.Bool) v).r); else if (v instanceof V.Str) l.add(((V.Str) v).r); else if (v instanceof V.Mod) l.add(((V.Mod) v).r);
    else if (v instanceof V.Set) for (int r : ((V.Set) v).w) l.add(r); else if (v instanceof V.Any) l.add(((V.Any) v).r); else if (v instanceof V.Place) l.add(((V.Place) v).r); else if (v instanceof V.Held) l.add(((V.Held) v).r); else if (v instanceof V.Range) { l.add(((V.Range) v).lo); l.add(((V.Range) v).hi); }
    else if (v instanceof V.Fcn) for (V x : ((V.Fcn) v).vals) registers(x, l); else if (v instanceof V.Seq) { l.add(((V.Seq) v).len); for (V x : ((V.Seq) v).vals) registers(x, l); }
    else if (v instanceof V.Few) { for (int r : ((V.Few) v).head()) l.add(r); for (V x : ((V.Few) v).vals) registers(x, l); }
    else if (!(v instanceof V.Known)) throw new IllegalStateException("a description without registers");
    return l;
  }
  /** The same description on registers that follow each other from `next` on, in the order of {@link #registers}. */
  static V renumber(V v, int[] next) {
    if (v instanceof V.Int) return new V.Int(next[0]++, ((V.Int) v).lo, ((V.Int) v).hi);
    if (v instanceof V.Bool) return new V.Bool(next[0]++);
    if (v instanceof V.Str) return new V.Str(next[0]++);
    if (v instanceof V.Mod) return new V.Mod(next[0]++, ((V.Mod) v).type);
    if (v instanceof V.Set) { int[] w = new int[((V.Set) v).w.length]; for (int i = 0; i < w.length; i++) w[i] = next[0]++; return new V.Set(((V.Set) v).list, w); }
    if (v instanceof V.Any) return new V.Any(next[0]++);
    if (v instanceof V.Place) return new V.Place(((V.Place) v).list, next[0]++);
    if (v instanceof V.Held) return new V.Held(next[0]++);
    if (v instanceof V.Range) { int r = next[0]; next[0] += 2; return new V.Range(r, r + 1); }
    if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; return new V.Fcn(f.kind, f.dom, renumber(f.vals, next)); }
    if (v instanceof V.Seq) { int n = next[0]++; return new V.Seq(n, renumber(((V.Seq) v).vals, next)); }
    if (v instanceof V.Few) { V.Few f = (V.Few) v; int[] h = new int[f.head().length]; for (int i = 0; i < h.length; i++) h[i] = next[0]++; return f.with(h, renumber(f.vals, next)); }
    if (v instanceof V.Known) return v;
    throw new IllegalStateException("a description without registers");
  }
  static V[] renumber(V[] l, int[] next) { V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) r[i] = renumber(l[i], next); return r; }
  static V[] known(Value[] l) { V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) r[i] = new V.Known(l[i]); return r; }
  static Value members(V.Set s, long[] r) {
    int n = 0; for (int w : s.w) n += Long.bitCount(r[w]); ValueVec l = new ValueVec(n);
    for (int j = 0; j < s.w.length; j++) for (long b = r[s.w[j]]; b != 0; b &= b - 1) l.addElement(s.list[j * V.EACH + Long.numberOfTrailingZeros(b)]); return new SetEnumValue(l, true);
  }
  static Value build(V v, long[] r, Kept kept) {
    if (v instanceof V.Known) return ((V.Known) v).v;
    if (v instanceof V.Int) return IntValue.gen((int) r[((V.Int) v).r]);
    if (v instanceof V.Bool) return r[((V.Bool) v).r] != 0 ? BoolValue.ValTrue : BoolValue.ValFalse;
    if (v instanceof V.Str) return new StringValue(kept.name(r[((V.Str) v).r]));
    if (v instanceof V.Mod) return ModelValue.mvs[(int) r[((V.Mod) v).r]];
    if (v instanceof V.Any) return kept.terms.value(r[((V.Any) v).r]);
    if (v instanceof V.Place) return ((V.Place) v).list[(int) r[((V.Place) v).r]];
    if (v instanceof V.Held) return kept.value(r[((V.Held) v).r]);
    if (v instanceof V.Set) return members((V.Set) v, r);
    if (v instanceof V.Range) return new IntervalValue((int) r[((V.Range) v).lo], (int) r[((V.Range) v).hi]);
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; Value[] e = new Value[(int) r[s.len]]; for (int i = 0; i < e.length; i++) e[i] = build(s.vals[i], r, kept); return new TupleValue(e); }
    if (v instanceof V.Few) { V.Few f = (V.Few) v; int[] h = f.head(); long[] w = new long[h.length]; for (int i = 0; i < w.length; i++) w[i] = r[h[i]]; ValueVec l = new ValueVec(f.vals.length); for (int i = 0; i < f.vals.length; i++) if (f.has(w, i)) l.addElement(build(f.vals[i], r, kept)); return few(f, l); }
    V.Fcn f = (V.Fcn) v; Value[] e = new Value[f.vals.length];
    for (int i = 0; i < e.length; i++) e[i] = build(f.vals[i], r, kept);
    return whole(f, e);
  }
  /** The set with these members of `f`. */
  static Value few(V.Few f, ValueVec l) { return f.row() ? new SetEnumValue(l, true) : new SetEnumValue(l, false).normalize(); }
  static Value whole(V.Fcn f, Value[] e) {
    if (f.kind == V.TUPLE) return new TupleValue(e);
    if (f.kind == V.INTERVAL) { if (f.interval == null) { int low = ((IntValue) f.dom[0]).val; f.interval = new IntervalValue(low, low + e.length - 1); } return new FcnRcdValue(f.interval, e); }
    if (f.kind == V.FUNCTION) return new FcnRcdValue(f.dom, e, true);
    if (f.names == null) { UniqueString[] n = new UniqueString[e.length]; for (int i = 0; i < n.length; i++) n[i] = ((StringValue) f.dom[i]).val; f.names = n; }
    return new RecordValue(f.names, e, true);
  }
}
