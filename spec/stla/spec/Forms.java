package stla.spec;

import java.util.Arrays;
import tlc2.value.impl.*;

/** Between a word that stands for a value of any form ({@link Terms}) and the registers of the fast forms. */
final class Forms {
  private final Terms t; private final Kept kept;
  /** The kind of a value, as in `Terms`; how many members or arguments it has; one of them, in TLC's order: a member, or what the function gives. */
  final Terms.Question kind, count, nth;
  /** What a number, a boolean, a string or a model value is made of. The other way, for `b` = its kind. */
  final Terms.Question atom, box;
  /** The two ends of an interval as a word, and an interval from its ends. */
  final Terms.Question low, high, range;
  /** Whether the lower halves are the same: the values are equal. If not, TLC may fail, so ask `equal` then. */
  Forms(Terms t, Kept kept) {
    this.t = t; this.kept = kept;
    kind = sure((v, a, b) -> v.kind(Terms.form(a)));
    count = some((v, a, b) -> { int f = Terms.form(a); return v.set(f) || v.function(f) ? v.count(f) : Terms.NO; });
    nth = some((v, a, b) -> { int f = Terms.form(a); return v.word(v.set(f) ? v.member(f, (int) b) : v.entry(f, (int) b)); });
    atom = some((v, a, b) -> { int f = Terms.form(a); return v.kind(f) == b ? v.atom(f) : Terms.NO; });
    box = sure((v, a, b) -> v.word(v.atom((int) b, (int) a)));
    low = some((v, a, b) -> { int f = Terms.form(a); return v.kind(f) == Terms.RANGE ? v.low(f) : Terms.NO; });
    high = some((v, a, b) -> { int f = Terms.form(a); return v.kind(f) == Terms.RANGE ? v.high(f) : Terms.NO; });
    range = some((v, a, b) -> b - a >= 100000 ? Terms.NO : v.word(v.range((int) a, (int) b)));
  }
  /** `v`: the values themselves, or what one of several workers sees of them, see `Terms.look`. */
  interface Two { long of(Terms v, long a, long b); }
  Terms.Question sure(Two f) { Terms.Question q = some(f); q.sure = true; return q; }
  Terms.Question some(Two f) { Terms.Question q = new Terms.Question() { @Override long answer(long a, long b) { return f.of(t, a, b); } @Override long beside(Terms v, long a, long b) { return f.of(v, a, b); } }; t.number(q); return q; }

  /** What a number, a boolean, a string or a model value is made of. The code asks if the value is something else. */
  int atom(Code c, int any, int kind) { if (!Terms.READS) return c.look(atom, any, c.constant(kind)); c.need(c.op(Code.EQ, c.kind(any), c.constant(kind)), "something that TLC has to do"); return c.read(any, c.constant(0), 2); }

  // ---------------------------------------------------------------- from a word to a fast form

  /** The words of the form `s` of a value that `any` stands for. The code asks if the value does not have that form. */
  V open(Code c, int any, Shape s) {
    switch (s.kind) {
      case Shape.ANY: return new V.Any(any);
      case Shape.INT: return new V.Int(atom(c, any, Terms.INT));
      case Shape.BOOL: return new V.Bool(atom(c, any, Terms.BOOL));
      case Shape.STR: return new V.Str(atom(c, any, Terms.STR));
      case Shape.MOD: { int r = atom(c, any, Terms.MOD); if (!t.typed()) return new V.Mod(r, s.type); long[] of = new long[ModelValue.mvs.length]; for (int i = 0; i < of.length; i++) of[i] = Shape.atom(ModelValue.mvs[i]) == s.type ? 1 : 0; c.need(c.table(of, r), "a model value of another type"); return new V.Mod(r, s.type); }
      case Shape.RANGE: if (Terms.READS) { c.need(c.op(Code.EQ, c.kind(any), c.constant(Terms.RANGE)), "something that TLC has to do"); return new V.Range(c.read(any, c.constant(0), 2), c.read(any, c.constant(0), 3)); } return new V.Range(c.look(low, any, c.constant(0)), c.look(high, any, c.constant(0)));
      case Shape.HELD: throw new Code.Ask("a value that has no number");
      default: {
        // One question for each word of the form: all of them are in the same table, and most values come more than once.
        Terms.Question q = words(s); int n = s.words(); int[] at = {0}; V v = s.value(new int[] {0});
        if (n == 0) c.look(q, any, c.constant(0)); // there is only one value of this form
        int[] r = new int[n]; for (int i = 0; i < n; i++) r[i] = c.look(q, any, c.constant(i));
        return put(v, r, at);
      }
    }
  }
  /** The same description with these registers. */
  static V put(V v, int[] r, int[] at) {
    if (v instanceof V.Int) return new V.Int(r[at[0]++]);
    if (v instanceof V.Bool) return new V.Bool(r[at[0]++]);
    if (v instanceof V.Str) return new V.Str(r[at[0]++]);
    if (v instanceof V.Mod) return new V.Mod(r[at[0]++], ((V.Mod) v).type);
    if (v instanceof V.Any) return new V.Any(r[at[0]++]);
    if (v instanceof V.Place) return new V.Place(((V.Place) v).list, r[at[0]++]);
    if (v instanceof V.Set) { int[] w = new int[((V.Set) v).w.length]; for (int i = 0; i < w.length; i++) w[i] = r[at[0]++]; return new V.Set(((V.Set) v).list, w); }
    if (v instanceof V.Range) { int lo = r[at[0]++]; return new V.Range(lo, r[at[0]++]); }
    if (v instanceof V.Seq) { int n = r[at[0]++]; return new V.Seq(n, put(((V.Seq) v).vals, r, at)); }
    if (v instanceof V.Few) { V.Few f = (V.Few) v; int[] h = new int[f.head().length]; for (int i = 0; i < h.length; i++) h[i] = r[at[0]++]; return f.with(h, put(f.vals, r, at)); }
    if (v instanceof V.Fcn) return new V.Fcn(((V.Fcn) v).kind, ((V.Fcn) v).dom, put(((V.Fcn) v).vals, r, at));
    throw new Code.Ask("a value that has no number");
  }
  private static V[] put(V[] l, int[] r, int[] at) { V[] w = new V[l.length]; for (int i = 0; i < w.length; i++) w[i] = put(l[i], r, at); return w; }
  private final java.util.Map<Shape, Terms.Question> words = new java.util.IdentityHashMap<>();
  /** The words of one form, by their place. */
  private Terms.Question words(Shape s) {
    return words.computeIfAbsent(s, x -> some(new Two() {
      private long last = Terms.NO; private long[] w;
      @Override public long of(Terms v, long a, long b) {
        if (v != t) return Terms.LATER;
        if (last != a) { long[] r = new long[Math.max(1, s.words())]; w = null; last = a; if (s.write(t.value(a), r, new int[1], kept)) w = r; }
        return w == null ? Terms.NO : w[(int) b];
      }
    }));
  }
}
