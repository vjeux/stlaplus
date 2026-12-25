package stla.spec;

import tla2sany.semantic.SemanticNode;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.util.FP64;
import tlc2.value.IMVPerm;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * With VIEW or SYMMETRY, TLC takes the fingerprint of something else than the state: of the smallest state that the permutations make of it, or of the value of the view in that one. Two states are the same for TLC if
 * these are equal. Here it is a value with a number like all others, the key of the state: a tuple of all variables, or the value of the view. The state itself stays as it was when TLC found the first one with that key.
 */
final class Keys {
  private final Engine engine; private final Terms terms; private final SemanticNode view; private final IMVPerm[] perms;
  private Keys(Engine e, SemanticNode v, IMVPerm[] p) {
    to = places(p); fair = fair(to); if (p != null) { int[] g = new int[p.length + 1]; g[0] = -1; for (int i = 0; i < p.length; i++) g[i + 1] = i; groups.add(g); } int m = p == null ? 1 : Integer.highestOneBit((int) Math.max(1024, Math.min(1 << 22, Engine.heap() / 1024))); key = new long[m]; made = new int[m]; engine = e; terms = e.terms; view = v; perms = p; terms.number(part); terms.number(least); terms.number(least1); }
  /** Null if TLC takes the fingerprint of the state, or if this is not possible: nobody may notice how often the view is worked out. */
  static Keys of(Engine e) {
    Tool t = e.tool; SemanticNode v = t.getViewSpec(); IMVPerm[] p = t.hasSymmetry() ? TLCStateMut.permutations() : null;
    return v == null && p == null || p != null && p.length > 50000 || v != null && !new Pure(t).of(v) ? null : new Keys(e, v, p);
  }

  /** The register with the key of a next state. */
  int of(Compiler c, V[] s) {
    if (perms == null) return c.view(view, s);
    // All variables as one word: a state that comes again has its answer already.
    Code k = c.code; int n = s.length, all = c.box(s[0]); for (int i = 1; i < n; i++) all = k.pair(all, c.box(s[i]));
    int min = k.look(n == 1 ? least1 : least, all, k.constant(n)); if (view == null) return min;
    V[] t = new V[n]; for (int i = 0; i < n; i++) t[i] = new V.Any(k.look(part, min, k.constant(i))); return c.view(view, t);
  }
  /** The key of a state that TLC has made. Its values are sorted. Asks if there is none. */
  long of(TLCState s) {
    long k; UniqueString[] n = engine.names(s);
    if (perms == null) k = view(s);
    else {
      long[] w = new long[n.length]; for (int i = 0; i < w.length; i++) w[i] = terms.of((Value) s.lookup(n[i]));
      k = smallest(w); if (k == Terms.NO) throw new Code.Ask("states that can't be compared");
      if (view != null) { TLCState t = TLCState.Empty.createEmpty(); for (int i = 0; i < w.length; i++) t.bind(n[i], terms.value(terms.word(terms.entry(Terms.form(k), i)))); k = view(t); }
    }
    return k & 0xffffffffL;
  }
  private long view(TLCState s) { Value v = (Value) engine.tool.eval(view, Context.Empty, s); v.deepNormalize(); return terms.of(v); }
  /** TLC's fingerprint of all states with that key. The number of a class is that of one of its forms. */
  long print(long key) {
    long fp = FP64.New(); int f = (int) key; if (view != null) return terms.print(f, fp);
    for (int i = 0, n = terms.count(f); i < n; i++) fp = terms.print(terms.entry(f, i), fp); return fp;
  }

  private static Terms.Question make(Forms.Two f) { return new Terms.Question() { @Override long answer(long a, long b) { return f.of(a, b); } }; }
  /** The entry of a tuple. */
  private final Terms.Question part = make((a, b) -> value(a, (int) b));
  private long value(long a, int i) { return terms.word(terms.entry(Terms.form(a), i)); }
  private final Terms.Question least = make((a, b) -> { long[] w = new long[(int) b]; for (int i = w.length - 1; i > 0; i--) { w[i] = second(a); a = first(a); } w[0] = a; return smallest(w); }), least1 = make((a, b) -> smallest(new long[] {a}));
  private long first(long p) { return terms.pair.first(p); } private long second(long p) { return terms.pair.second(p); }
  /** The smallest state that the permutations make of one, as `TLCStateMut.fingerPrint` finds it: it compares the same values in the same order. So where TLC fails, there is no answer. */
  private long smallest(long[] w) {
    if (view == null && to.length > 3) {
      int n = w.length; boolean ok = true; for (int i = 0; i < n && ok; i++) ok = steady(Terms.form(w[i]));
      if (ok) { long k = staged(w); if (Run.MACHINE == 2 && (int) k != (int) exact(w)) throw new IllegalStateException("another smallest state"); return k; }
    }
    return exact(w);
  }
  /**
   * The same, one variable after the other: the smallest value that the permutations make of the first one, and those of them that make it; the smallest value that these make of the second one, and so on. A variable has few
   * values, so nearly every step has been done before. TLC also compares later variables of states that are not the smallest ones in the end. So this is only for values where no comparison can fail.
   */
  private long staged(long[] w) {
    int n = w.length, group = 0; int[] min = new int[n];
    for (int i = 0; i < n; i++) {
      int f = Terms.form(w[i]); if (terms.kind(f) <= Terms.STR) { min[i] = f; continue; }
      long k = (long) f << 32 | group; long[] r = steps.get(k); if (r == null) { if (steps.size() >= most) steps.clear(); steps.put(k, r = step(i, f, groups.get(group))); } min[i] = (int) r[0]; group = (int) r[1];
    }
    return terms.word(terms.tuple(Terms.TUPLE, min, n));
  }
  /** `g`: numbers of permutations, -1 for none at all. `i`: the variable. */
  private long[] step(int i, int f, int[] g) {
    if (terms.kind(f) == Terms.SET && g.length > 1 && fair) { if (orders == null) orders = new Order[engine.shapes.length]; if (orders[i] == null) orders[i] = new Order(); long[] r = orders[i].least(f, g); if (r != null) return r; }
    int min = 0, m = 0; int[] l = new int[g.length];
    for (int p : g) { int v = p < 0 ? f : moved(f, p), c = m == 0 ? -1 : v == min ? 0 : terms.compare(v, min); if (c > 0) continue; if (c < 0) { min = v; m = 0; } l[m++] = p; }
    return new long[] {min, group(java.util.Arrays.copyOf(l, m))};
  }
  private int group(int[] l) { Group k = new Group(l); Integer id = ids.get(k); if (id == null) { id = groups.size(); ids.put(k, id); groups.add(l); } return id; }
  private static final class Group { final int[] l; Group(int[] l) { this.l = l; } @Override public int hashCode() { return java.util.Arrays.hashCode(l); } @Override public boolean equals(Object o) { return o instanceof Group && java.util.Arrays.equals(l, ((Group) o).l); } }
  /**
   * Sets of one variable. All members that these sets had so far, and all that the permutations make of them, have a place in TLC's order. Two sets with as many members are in the order of the first place that only one of
   * them has: that one is the smaller one. So with the first place as the highest bit, the smallest set is the largest number, and what a permutation makes of a set is one bit for each member. Nothing is put in order again,
   * and only the smallest set gets a number of its own.
   */
  private final class Order {
    private static final int MOST = 512;
    /** Of each member, by the order in which they came: a form, its place, and what the permutations make of it, the first one without any. */
    private int n; private final int[] form = new int[MOST], place = new int[MOST]; private final int[][] image = new int[MOST][];
    /** The members in TLC's order. */
    private final int[] sorted = new int[MOST];
    /** By class: the number of a member and one more. */
    private final java.util.HashMap<Integer, Integer> numbers = new java.util.HashMap<>(); private boolean off;
    /** The number of a member, or -1. Every two of them can be compared without an error, else the places would mean nothing. */
    private int number(int f) {
      int c = (int) terms.word(f); Integer k = numbers.get(c); if (k != null) return k; if (n == MOST) return -1;
      Value v = terms.value(terms.word(f)); for (int i = 0; i < n; i++) if (!Questions.alike(v, terms.value(terms.word(form[i])))) return -1; if (!Questions.alike(v, v)) return -1;
      int lo = 0, hi = n; while (lo < hi) { int j = lo + hi >>> 1, d = terms.compare(f, form[sorted[j]]); if (d == 0) return -1; if (d < 0) hi = j; else lo = j + 1; }
      for (int j = n; j > lo; j--) { sorted[j] = sorted[j - 1]; place[sorted[j]] = j; } sorted[lo] = n; place[n] = lo; form[n] = f; numbers.put(c, n); return n++;
    }
    private int[] image(int f) {
      int k = number(f); if (k < 0) return null; if (image[k] != null) return image[k];
      int[] r = new int[to.length + 1]; r[0] = k; for (int p = 0; p < to.length; p++) if ((r[p + 1] = number(moved(f, p))) < 0) return null; return image[k] = r;
    }
    /** The smallest set that the permutations `g` make of a set, and the group of those that make it. Null if this does not work here. */
    long[] least(int f, int[] g) {
      if (off || (long) to.length * MOST > most * 16L) return null; int m = terms.count(f); int[][] a = new int[m][];
      for (int j = 0; j < m; j++) if ((a[j] = image(terms.member(f, j))) == null) { off = true; return null; }
      int k = n + 63 >> 6, c = 0; long[] best = new long[k], now = new long[k]; int[] l = new int[g.length];
      for (int p : g) {
        for (int j = 0; j < k; j++) now[j] = 0; for (int[] x : a) { int q = place[x[p + 1]]; now[q >> 6] |= Long.MIN_VALUE >>> (q & 63); }
        int d = c == 0 ? 1 : 0; for (int j = 0; d == 0 && j < k; j++) d = Long.compareUnsigned(now[j], best[j]);
        if (d < 0) continue; if (d > 0) { long[] x = best; best = now; now = x; c = 0; } l[c++] = p;
      }
      int[] r = new int[m]; int q = 0; for (int j = 0; j < k; j++) for (long b = best[j]; b != 0; ) { int x = Long.numberOfLeadingZeros(b); b &= ~(Long.MIN_VALUE >>> x); r[q++] = form[sorted[j * 64 + x]]; }
      if (q != m) throw new IllegalStateException("another number of members"); return new long[] {terms.tuple(Terms.SET, r, m), group(java.util.Arrays.copyOf(l, c))};
    }
  }
  private Order[] orders;
  /** Groups of permutations, the first one with all of them; and the steps that were done: a form and a group, with the smallest form and the group that makes it. */
  private final java.util.ArrayList<int[]> groups = new java.util.ArrayList<>(); private final java.util.HashMap<Group, Integer> ids = new java.util.HashMap<>();
  private final java.util.HashMap<Long, long[]> steps = new java.util.HashMap<>(); private final int most = (int) Math.max(1000, Math.min(1 << 20, Engine.heap() / 4096));
  /** Whether everything that the permutations can make of a form can be compared without an error, in all of its parts: 1 or 2 for each form. */
  private byte[] sure = new byte[256];
  private boolean steady(int f) {
    if (f >= sure.length) sure = java.util.Arrays.copyOf(sure, Math.max(f + 1, sure.length * 2));
    if (sure[f] == 0) { Value v = terms.value(terms.word(f)); sure[f] = (byte) (Questions.alike(v, v) ? 1 : 2); } return sure[f] == 1;
  }
  private long exact(long[] w) {
    int n = w.length; int[] own = new int[n], min = own, v = new int[n]; for (int i = 0; i < n; i++) own[i] = Terms.form(w[i]);
    next: for (int p = 0; p < to.length; p++) {
      int c = 0; for (int i = 0; i < n; i++) { v[i] = moved(own[i], p); if (c == 0 && v[i] != min[i] && (c = terms.compare(v[i], min[i])) > 0) continue next; }
      if (c < 0) { int[] o = min; min = v; v = o == own ? new int[n] : o; }
    }
    return terms.word(terms.tuple(Terms.TUPLE, min, n));
  }
  /** For each permutation the place of the model value that it makes of each. */
  private final int[][] to;
  /** Whether no permutation makes the same of two values. TLC takes any functions for SYMMETRY, also some that make a set smaller. */
  private final boolean fair;
  private static boolean fair(int[][] t) { if (t != null) for (int[] x : t) { boolean[] in = new boolean[x.length]; for (int i : x) { if (in[i]) return false; in[i] = true; } } return true; }
  private static int[][] places(IMVPerm[] p) {
    if (p == null) return null; ModelValue[] m = ModelValue.mvs; int[][] r = new int[p.length][m.length];
    for (int i = 0; i < p.length; i++) for (int j = 0; j < m.length; j++) { Object x = p[i].get(m[j]); r[i][j] = x == null ? j : ((ModelValue) x).index; } return r;
  }
  /** What a permutation has made of a form, for those that came last: a value of a state is in many states. */
  private final long[] key; private final int[] made;
  private int moved(int f, int p) {
    if (terms.kind(f) <= Terms.STR) return f;
    long k = (long) f * to.length + p + 1; int i = (int) (k * Pack.MIX >>> 40) & key.length - 1; if (key[i] == k) return made[i];
    int r = terms.permute(f, to[p], x -> moved(x, p)); key[i] = k; made[i] = r; return r;
  }
}
