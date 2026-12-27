package stla.spec;

import java.util.Arrays;
import tlc2.value.impl.*;

/**
 * Makes the values of a state from its words. A step of TLC makes only what it changes, so its states share all the rest, and a queue of large states needs little memory. States that
 * are made from words have to share, too: what was made lately from the same words is taken again. All of it is sorted, so nobody changes it later.
 */
final class Pool {
  private IntValue[] numbers = new IntValue[64]; private int others;
  private V[] of; private long[][] words; private Value[] made; private int shift;
  /** Words that all of these may have together, and those that they have. */
  private final long most; private long used;
  private static final int EACH = 8;
  /** How many places there are in the end. Most models are small, and a table that nobody fills costs as much time as all the rest of them: so there are few until as many values were made. */
  private final int size; private int fresh;
  /** `bytes` is about what it may take: some 64 for each word. */
  Pool(long bytes) {
    most = Math.max(1024, bytes / 64); size = 64 - Long.numberOfLeadingZeros(Math.min(most / EACH, 1 << 16) - 1); places(Math.min(size, 6));
  }
  private void places(int k) { shift = 64 - k; of = new V[1 << k]; words = new long[1 << k][]; made = new Value[1 << k]; used = 0; }
  private IntValue number(int x) {
    int i = x & numbers.length - 1; IntValue v = numbers[i]; if (v != null && v.val == x) return v; int n = 1 << Math.min(size + 3, 14); if (numbers.length < n && ++others > numbers.length) numbers = new IntValue[n];
    return numbers[x & numbers.length - 1] = IntValue.gen(x);
  }

  /** Like {@link V2#build}, from words that stand one after the other, in the order of {@link V2#registers}. */
  Value read(V v, long[] w, int[] at, Kept kept) {
    if (v instanceof V.Known) return ((V.Known) v).v;
    if (v instanceof V.Int) return number((int) w[at[0]++]);
    if (v instanceof V.Bool) return w[at[0]++] != 0 ? BoolValue.ValTrue : BoolValue.ValFalse;
    if (v instanceof V.Str) return kept.text(w[at[0]++]);
    if (v instanceof V.Mod) return ModelValue.mvs[(int) w[at[0]++]];
    if (v instanceof V.Any) return kept.terms.value(w[at[0]++]);
    if (v instanceof V.Place) return ((V.Place) v).list[(int) w[at[0]++]];
    if (v instanceof V.Held) return kept.value(w[at[0]++]);
    int from = at[0], n = V2.words(v);
    // The number of a value that is held means another one in the next state.
    if (V2.held(v)) return make(v, w, at, kept);
    long h = from; for (int i = from; i < from + n; i++) { h = (h ^ w[i]) * Pack.MIX; h ^= h >>> 32; }
    int k = (int) (h * Pack.MIX >>> shift);
    if (of[k] == v && same(words[k], w, from)) { at[0] = from + n; return made[k]; }
    Value r = make(v, w, at, kept);
    if (at[0] != from + n) throw new IllegalStateException("words of a value");
    if (n > most / 4) return r;
    if (of.length < 1 << size && ++fresh > of.length) { places(size); k = (int) (h * Pack.MIX >>> shift); }
    used += n + EACH - (of[k] == null ? 0 : words[k].length + EACH);
    if (used > most) { Arrays.fill(of, null); Arrays.fill(words, null); Arrays.fill(made, null); used = n + EACH; }
    of[k] = v; words[k] = Arrays.copyOfRange(w, from, from + n); made[k] = r;
    return r;
  }
  private static boolean same(long[] a, long[] w, int from) { for (int i = 0; i < a.length; i++) if (a[i] != w[from + i]) return false; return true; }
  private Value make(V v, long[] w, int[] at, Kept kept) {
    if (v instanceof V.Set) { V.Set s = (V.Set) v; int n = 0; for (int i = 0; i < s.w.length; i++) n += Long.bitCount(w[at[0] + i]); ValueVec l = new ValueVec(n); for (int i = 0; i < s.w.length; i++) for (long b = w[at[0]++]; b != 0; b &= b - 1) l.addElement(s.list[i * V.EACH + Long.numberOfTrailingZeros(b)]); return new SetEnumValue(l, true); }
    if (v instanceof V.Range) { int lo = (int) w[at[0]++]; return new IntervalValue(lo, (int) w[at[0]++]); }
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; int n = (int) w[at[0]++]; Value[] e = new Value[n]; for (int i = 0; i < s.vals.length; i++) if (i < n) e[i] = read(s.vals[i], w, at, kept); else at[0] += V2.words(s.vals[i]); return new TupleValue(e); }
    if (v instanceof V.Few) { V.Few f = (V.Few) v; long[] h = new long[f.head().length]; for (int i = 0; i < h.length; i++) h[i] = w[at[0]++]; ValueVec l = new ValueVec(f.vals.length); for (int i = 0; i < f.vals.length; i++) if (f.has(h, i)) l.addElement(read(f.vals[i], w, at, kept)); else at[0] += V2.words(f.vals[i]); return V2.few(f, l); }
    V.Fcn f = (V.Fcn) v; Value[] e = new Value[f.vals.length];
    for (int i = 0; i < e.length; i++) e[i] = read(f.vals[i], w, at, kept);
    return V2.whole(f, e);
  }
}
