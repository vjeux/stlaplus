package stla.spec;

import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.util.FP64;
import tlc2.value.IMVPerm;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * With VIEW or SYMMETRY, TLC takes the fingerprint of something else than the state: of the smallest state that the permutations make of it, or of the value of the view in that one. Two states are the same for TLC if
 * these are equal. The state itself stays as it was when TLC found the first one with that key. There are three ways to a key:
 *
 * - A view that has some variables as they are: only the words of these are compared, see {@link Front}.
 * - Symmetry, if the permutations form a group: the smallest words that they make of the row, see {@link Images}. With such a view beside it, only those of its variables are compared.
 * - Anything else: a value with a number like all others, a tuple of all variables or the value of the view.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the three ways to a key, a few permutations that give all others (`few`), and forms with room for all that the permutations make of their values (`close`), from src/keys.blood, src/sym.blood and docs/engine.md, section 15.
 */
final class Keys {
  private final Engine engine; final Terms terms; private final SemanticNode view; private final IMVPerm[] perms;
  private Keys(Engine e, SemanticNode v, IMVPerm[] p) {
    to = places(p); fair = fair(to); if (p != null) { int[] g = new int[p.length + 1]; g[0] = -1; for (int i = 0; i < p.length; i++) g[i + 1] = i; groups.add(g); } int m = p == null ? 1 : Integer.highestOneBit((int) Math.max(1024, Math.min(1 << 22, Engine.heap() / 1024))); key = new long[m]; made = new int[m]; engine = e; terms = e.terms; view = v; perms = p; terms.number(part); terms.number(least); terms.number(least1); }
  /**
   * What one of several workers has, see {@link Crew}. What never changes is that of all. What it finds out is its own: the groups, what permutations make of values, and the order of members. A group has another number for each worker, and nobody sees those of the others. The numbers of values are the same for all, so all find the same smallest words.
   *
   * `t`: what it sees of the values. `n`: so many workers have the memory for this together.
   */
  Keys(Keys of, Terms t, int n) {
    engine = of.engine; terms = t; view = of.view; perms = of.perms; to = of.to; fair = of.fair; in = of.in; images = of.images; few = of.few; warns = of.warns; much = of.much / n; groups.add(of.groups.get(0)); int m = Math.max(1024, of.key.length / Integer.highestOneBit(Math.max(1, 2 * n - 1))); key = new long[m]; made = new int[m];
  }
  /** Whether TLC looks at other states before it takes a fingerprint: a SYMMETRY can have no permutation but the one that changes nothing, for example with one model value. TLC warns then, and has no permutations. */
  static boolean symmetric(Tool t) { return t.hasSymmetry() && !(TLCState.Empty instanceof TLCStateMut && TLCStateMut.permutations() == null); }
  /**
   * Null if TLC takes the fingerprint of the state, or if this is not possible: nobody may notice how often the view is worked out, and when.
   *
   * TLC works the view out once, before anything else, and only keeps the fingerprint. A set such as `[a : S] \cup [a : T]` in the state still is what was written then, with a member twice if it stands on both sides. An invariant can list it later, and with SYMMETRY TLC lists it or not, as the values in front of it come out. `FoldSet` in the view then finds something else. A store that works out the
   * view of these states once more would have other ones than TLC: it took new states for known ones, and with them a violated invariant was lost. So there is no key for a view with such an operator, and TLC takes each fingerprint itself.
   */
  static Keys of(Engine e) {
    Tool t = e.tool; Pure q = new Pure(t); if (!can(t, q)) return null; Keys k = new Keys(e, t.getViewSpec(), t.hasSymmetry() ? TLCStateMut.permutations() : null); k.warns = q.warns; k.choose(); return k;
  }
  /** The same as a question, for someone who has no engine yet. */
  static boolean can(Tool t) { return can(t, new Pure(t)); }
  private static boolean can(Tool t, Pure q) { SemanticNode v = t.getViewSpec(); IMVPerm[] p = t.hasSymmetry() ? TLCStateMut.permutations() : null; return (v != null || p != null) && (p == null || p.length <= 50000 && typed(p)) && (v == null || q.of(v) && !q.folds); }
  /**
   * Whether the same question about the same state can have two answers while TLC makes its graph for temporal properties. Then TLC keeps that graph itself. `FoldSet` finds something else in a set before somebody has listed it and behind that. The fingerprint lists all sets of a state before anybody asks a property about it, but a VIEW only lists what it goes through:
   * - In the view: TLC asks the properties about all next states first, which can list their sets, and takes the fingerprints for its graph behind that. So its graph can know a state by another one than the search does, and the run ends with an error or finds other behaviors than there are. Ours would take the fingerprints first.
   * - In a property, a fairness condition, an action or a constraint: TLC asks the same part again for each way in which the properties can be wrong, and makes next states again. In between, `<<A>>_t` compares `t`, and that lists it. Ours asks once and keeps the answer.
   *
   * Nothing lists a constant before somebody compares it, and that can be in any state, with or without a VIEW: `D == [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]` has one member twice until then. If a state gets another node of the tableau after it was done, TLC asks for its next states and about these again, and finds the other answer. Without a tableau it asks each part once for a state, as ours does. Up to 1.60.0
   * nobody looked at constants here, and with `~>` a violated property was missed, or one was reported that isn't.
   */
  static boolean tells(Tool t) {
    boolean view = t.getViewSpec() != null; Pure q = asks(t, false); if (view && !q.of(t.getViewSpec())) return true;
    boolean pure = all(t, q); if (view) return !pure || q.folds;
    return pure && q.tells && !all(t, asks(t, true)); // if somebody could notice how often something is asked, nothing is left out here anyway, see `Live.quiet`
  }
  private static Pure asks(Tool t, boolean still) { Pure q = new Pure(t); q.ends = q.prints = q.level = true; q.still = still; return q; }
  /** All that TLC works out for its graph: the properties and the fairness, and the actions and constraints for the next states that it makes again. */
  private static boolean all(Tool t, Pure q) {
    for (Action[] l : new Action[][] {t.getTemporals(), t.getImpliedTemporals(), t.getActions()}) for (Action a : l) if (!q.of(a.pred) || !q.all(a.con)) return false;
    for (ExprNode[] l : new ExprNode[][] {t.getModelConstraints(), t.getActionConstraints()}) for (ExprNode e : l) if (!q.of(e)) return false; return true;
  }
  /** Whether no permutation gives a model value another type: only then TLC can compare the image of a value with the same things as the value. */
  private static boolean typed(IMVPerm[] p) { for (IMVPerm q : p) for (ModelValue m : ModelValue.mvs) { Object x = q.get(m); if (x != null && ((ModelValue) x).type != m.type) return false; } return true; }
  /** `-Dstla.compile.keys=false`: always the third way. */
  private static final boolean ROWS = !"false".equals(System.getProperty("stla.compile.keys"));
  /** The variables that the view is made of, or null; and whether it is about the smallest words. */
  private boolean[] in; private boolean images;
  /** Whether a variable counts for the key. */
  boolean sees(int i) { return in == null || in[i]; }
  /** A few permutations that give all others. */
  int[] few;
  private void choose() {
    if (!ROWS) return; boolean[] b = null; if (view != null && viewed(view, null, b = new boolean[TLCState.Empty.getVars().length], 0) == null) return;
    if (perms != null) { if (!fair) return; few = few(); images = few != null; if (!images) return; } in = b;
  }
  /** Whether the key is one word that the code has to ask for. */
  boolean asks() { return in == null && !images; }
  /** Which words of a row are compared, for these forms; null if it is the one for the key. */
  Front front(Shape[] s) { return images ? new Images(this, s) : in != null ? Front.of(s, in) : null; }
  /** What the view is made of, on a state; marks its variables. Null if it is more than some variables and constants in tuples. */
  private V viewed(SemanticNode e, V[] s, boolean[] b, int deep) {
    if (e instanceof NumeralNode || e instanceof StringNode) return known(engine.tool.eval(e, Context.Empty, TLCState.Empty)); if (!(e instanceof OpApplNode) || deep > 50) return null; OpApplNode n = (OpApplNode) e; SymbolNode o = n.getOperator(); int op = BuiltInOPs.getOpCode(o.getName());
    if (op == ToolGlobals.OPCODE_tup) { V[] l = new V[n.getArgs().length]; Value[] d = new Value[l.length]; for (int i = 0; i < l.length; i++) { d[i] = IntValue.gen(i + 1); if ((l[i] = viewed(n.getArgs()[i], s, b, deep + 1)) == null) return null; } return new V.Fcn(V.TUPLE, d, l); }
    if (op != 0 || n.getArgs().length > 0) return null; Object v = engine.tool.lookup(o, Context.Empty, false); if (v instanceof Value) return known(v);
    if (v == o && o.getKind() == tla2sany.semantic.ASTConstants.VariableDeclKind) { int k = o.getName().getVarLoc(); if (k < 0) return null; b[k] = true; return s == null ? new V.Int(0) : s[k]; }
    return v instanceof OpDefNode && ((OpDefNode) v).getArity() == 0 && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && ((OpDefNode) v).getBody() != null ? viewed(((OpDefNode) v).getBody(), s, b, deep + 1) : null;
  }
  /** A constant that TLC writes in one way, whatever happens: it is sorted, and all of it is listed. */
  private static V known(Object v) { return Compiler.plain((Value) v) && Print.can((Value) v) ? new V.Known((Value) v) : null; }
  private int[] few() {
    int n = to.length; java.util.Map<java.util.List<Integer>, Integer> number = new java.util.HashMap<>(); java.util.List<int[]> all = new java.util.ArrayList<>(java.util.Arrays.asList(to)); int[] same = new int[ModelValue.mvs.length]; for (int i = 0; i < same.length; i++) same[i] = i; all.add(same);
    for (int i = 0; i <= n; i++) number.put(ints(all.get(i)), i); boolean[] there = new boolean[n + 1]; int[] list = new int[n + 1], g = new int[n]; int m = 1, k = 0; list[0] = n; there[n] = true;
    for (int p = 0; p < n && m <= n; p++) if (!there[p]) {
      g[k++] = p; for (int i = 0; i < m; i++) for (int j = 0; j < k; j++) { int[] x = all.get(list[i]), y = to[g[j]], z = new int[x.length]; for (int q = 0; q < z.length; q++) z[q] = y[x[q]]; Integer c = number.get(ints(z)); if (c == null) return null; if (!there[c]) { there[c] = true; list[m++] = c; } }
    }
    return m <= n ? null : java.util.Arrays.copyOf(g, k);
  }
  private static java.util.List<Integer> ints(int[] l) { java.util.List<Integer> r = new java.util.ArrayList<>(l.length); for (int i : l) r.add(i); return r; }

  /** Forms that have room for all that the permutations make of their values. */
  Shape[] close(Shape[] l) {
    if (!images) return l; Shape[] r = l.clone();
    for (int i = 0; i < r.length; i++) if (r[i] != null && !r[i].holds()) try {
      boolean again = true; for (int n = 0; again; n++) { again = false; if (n > 100) { r[i] = new Shape(Shape.ANY); break; } for (int p : few) { Shape s = r[i], t = s.with(s.image(v -> terms.value(terms.word(moved(Terms.form(terms.of(v)), p))), terms.lists)); if (t != s) { r[i] = t; again = true; } } }
    } catch (Code.Ask e) { r[i] = new Shape(Shape.ANY); } catch (Terms.Full e) { r[i] = new Shape(Shape.HELD); }
    return r;
  }
  /**
   * A list of values with all that the permutations make of them, in TLC's order; the same array if nothing is missing. Null if these are more than `most`, or if TLC can't compare each of them with each other one. A model value can be
   * compared with everything.
   */
  Value[] close(Value[] l, int most) {
    if (!images) return l; Mould m = new Mould(terms, new Mould.Known()); java.util.List<Integer> all = new java.util.ArrayList<>(); java.util.Set<Integer> in = new java.util.HashSet<>();
    try {
      for (Value v : l) { int f = Terms.form(terms.of(v)); if (in.add((int) terms.word(f))) all.add(f); }
      for (int i = 0; i < all.size(); i++) { if (all.size() > most || !m.takes(all.get(i))) return null; for (int p : few) { int f = moved(all.get(i), p); if (in.add((int) terms.word(f))) all.add(f); } }
      if (all.size() == l.length) return l; all.sort(terms::compare); Value[] r = new Value[all.size()]; for (int i = 0; i < r.length; i++) r[i] = terms.value(terms.word(all.get(i))); return r;
    } catch (Code.Ask | Terms.Full e) { return null; }
  }
  /** How many permutations there are, with the one that changes nothing; it has the number -1. */
  int count() { return to.length + 1; }
  int[] group(int i) { return groups.get(i); }
  int model(int m, int p) { return p < 0 ? m : to[p][m]; }
  /** The class of what a permutation makes of a class. */
  int image(int c, int p) { return p < 0 ? c : (int) terms.word(moved(c, p)); }

  /**
   * Writes the words that are compared, and the hash, into the next states from `at` to `end` in the list that the code has made. False if TLC might fail to compare something there: then it has to do
   * that itself.
   */
  boolean fill(Pack p, long[] out, int at, int end) {
    return p.images().fill(out, at, end) >= end;
  }
  /** TLC's fingerprint of a row where its words are compared: `w` has the words of the state from 1 on, and may have others afterwards. */
  long print(long[] w, Front f) { least(w, f); if (one == null || one.of != engine.old) one = viewed(); return one.of(w); }
  /** Up to symmetry, TLC takes the fingerprint of the smallest state. Only one thread may do this. */
  void least(long[] w, Front f) { if (images) ((Images) f).smallest(w); }
  /** The fingerprint of the state or view after that. Each thread needs its own. */
  Viewed viewed() { return new Viewed(); }
  private Viewed one;
  final class Viewed {
    private final V[] of = engine.old; private final Print print; private final int[] from; private final long[] words;
    private Viewed() { V[] v = view == null ? of : new V[] {Keys.this.viewed(view, of, new boolean[of.length], 0)}; print = new Print(v); java.util.List<Integer> l = new java.util.ArrayList<>(); for (V x : v) V2.registers(x, l); from = new int[l.size()]; for (int i = 0; i < from.length; i++) from[i] = l.get(i); words = new long[from.length + 1]; }
    long of(long[] w) { return of(w, 0); }
    /** The words stand behind `at`. */
    long of(long[] w, int at) { for (int i = 0; i < from.length; i++) words[i + 1] = w[at + from[i]]; return print.of(words, 1, engine.kept); }
  }
  /** For tests: two rows have the same words in front exactly if TLC finds the same smallest state. */
  void check(Pack p, long[] row, int at) {
    if (!images) return; long[] w = new long[p.bits.length + 2]; p.unpack(row, at, w, 1); V[] s = engine.old; long[] v = new long[s.length]; int[] q = {1}; for (int i = 0; i < v.length; i++) v[i] = terms.word(terms.form(s[i], w, q)); int k = (int) smallest(v);
    if (in != null) { int[] e = new int[s.length]; int n = 0; for (int i = 0; i < e.length; i++) if (in[i]) e[n++] = terms.entry(k, i); k = (int) terms.word(terms.tuple(Terms.TUPLE, e, n)); }
    java.util.List<Long> l = new java.util.ArrayList<>(); for (int i = 0; i < p.width; i++) l.add(row[at + i]); if (pack != p) { pack = p; front.clear(); back.clear(); } Integer o = front.putIfAbsent(l, k); java.util.List<Long> b = back.putIfAbsent(k, l);
    if (o != null && o != k || b != null && !b.equals(l)) throw new IllegalStateException("other states are the same up to symmetry: " + terms.value(terms.word(k)));
  }
  private Pack pack; private final java.util.Map<java.util.List<Long>, Integer> front = new java.util.HashMap<>(); private final java.util.Map<Integer, java.util.List<Long>> back = new java.util.HashMap<>();

  /** The register with the key of a next state. */
  int of(Compiler c, V[] s) {
    if (perms == null) return c.view(view, s);
    // All variables as one word: a state that comes again has its answer already.
    Code k = c.code; int n = s.length, all = c.box(s[0]); for (int i = 1; i < n; i++) all = k.pair(all, c.box(s[i]));
    int min = k.look(n == 1 ? least1 : least, all, k.constant(n)); if (view == null) return min;
    V[] t = new V[n]; for (int i = 0; i < n; i++) t[i] = new V.Any(Terms.READS ? k.read(min, k.constant(0), 3 + i) : k.look(part, min, k.constant(i))); return c.view(view, t);
  }
  /** The key of a state that TLC has made. Its values are sorted. Asks if there is none. */
  long of(TLCState s) {
    long k; UniqueString[] n = engine.names(s);
    if (perms == null) k = view(s);
    else {
      long[] w = new long[n.length]; for (int i = 0; i < w.length; i++) w[i] = terms.kept(engine.open((Value) s.lookup(n[i])));
      k = smallest(w); if (k == Terms.NO) throw new Code.Ask("states that can't be compared");
      if (view != null) { TLCState t = TLCState.Empty.createEmpty(); for (int i = 0; i < w.length; i++) t.bind(n[i], terms.value(terms.word(terms.entry(Terms.form(k), i)))); k = view(t); }
    }
    return k & 0xffffffffL;
  }
  private long view(TLCState s) { if (!warns) return view1(s); int o = Hush.stop(); try { return view1(s); } finally { Hush.back(o); } }
  private long view1(TLCState s) { Value v = (Value) engine.tool.eval(view, Context.Empty, s); v.deepNormalize(); return terms.kept(v); }
  /** Whether the view can print a warning. */
  private boolean warns;
  /** TLC's fingerprint of all states with that key. The number of a class is that of one of its forms. */
  long print(long key) {
    long fp = FP64.New(); int f = (int) key; if (view != null) return terms.print(f, fp);
    for (int i = 0, n = terms.count(f); i < n; i++) fp = terms.print(terms.entry(f, i), fp); return fp;
  }

  private Terms.Question make(Forms.Two f) { return new Terms.Question() { @Override long answer(long a, long b) { return f.of(terms, a, b); } }; }
  /** The entry of a tuple. */
  private final Terms.Question part = make((v, a, b) -> value(a, (int) b));
  private long value(long a, int i) { return terms.word(terms.entry(Terms.form(a), i)); }
  private final Terms.Question least = make((v, a, b) -> { long[] w = new long[(int) b]; for (int i = w.length - 1; i > 0; i--) { w[i] = second(a); a = first(a); } w[0] = a; return smallest(w); }), least1 = make((v, a, b) -> smallest(new long[] {a}));
  private long first(long p) { return terms.pair.first(p); } private long second(long p) { return terms.pair.second(p); }
  /** The smallest state that the permutations make of one, as `TLCStateMut.fingerPrint` finds it: it compares the same values in the same order. So where TLC fails, there is no answer. */
  private long smallest(long[] w) {
    int n = w.length; int[] own = new int[n], min = own, v = new int[n]; for (int i = 0; i < n; i++) own[i] = Terms.form(w[i]);
    next: for (int p = 0; p < to.length; p++) {
      int c = 0; for (int i = 0; i < n; i++) { v[i] = moved(own[i], p); if (c == 0 && v[i] != min[i] && (c = terms.compare(v[i], min[i])) > 0) continue next; }
      if (c < 0) { int[] o = min; min = v; v = o == own ? new int[n] : o; }
    }
    return terms.word(terms.tuple(Terms.TUPLE, min, n));
  }

  int group(int[] l) { Group k = new Group(l); Integer id = ids.get(k); if (id == null) { id = groups.size(); ids.put(k, id); groups.add(l); numbers += l.length + 16; } return id; }
  private static final class Group { final int[] l; Group(int[] l) { this.l = l; } @Override public int hashCode() { return java.util.Arrays.hashCode(l); } @Override public boolean equals(Object o) { return o instanceof Group && java.util.Arrays.equals(l, ((Group) o).l); } }
  /** Groups of permutations, the first one with all of them. A group is the permutations that make the smallest words of some that are looked at. */
  private final java.util.ArrayList<int[]> groups = new java.util.ArrayList<>(); private final java.util.HashMap<Group, Integer> ids = new java.util.HashMap<>();
  /** How many numbers all groups have together. When these are too many, they are all forgotten, and everybody who has numbers of groups has to forget these, too: `era` counts how often that has happened. */
  private long numbers; private int era;
  /** `-Dstla.compile.groups=N`: for tests, less room for them. */
  private static final long MUCH = Long.getLong("stla.compile.groups", Math.max(1 << 12, Engine.heap() / 256)); private long much = MUCH;
  int era() { if (numbers > much) { int[] g = groups.get(0); groups.clear(); groups.add(g); ids.clear(); numbers = 0; era++; } return era; }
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
    f = terms.list(f); if (terms.kind(f) <= Terms.STR) return f;
    long k = (long) f * to.length + p + 1; int i = (int) (k * Pack.MIX >>> 40) & key.length - 1; if (key[i] == k) return made[i];
    int r = terms.kind(f) == Terms.SET ? set(f, p) : terms.kind(f) == Terms.FUNCTION && terms.count(f) > 3 ? function(f, p) : terms.permute(f, to[p], x -> moved(x, p)); key[i] = k; made[i] = r; return r;
  }
  /**
   * A number that says what a permutation makes of a value. Equal values have the same one, however they are written, and others nearly always have others. Nobody has to make that value for it, so it is cheap to find out which one of many permutations makes the smallest number, and only what that one makes is needed.
   */
  long mark(int f, int p) {
    f = terms.list(f); int k = terms.kind(f); if (k <= Terms.MOD) return mix(k, k == Terms.MOD && p >= 0 ? to[p][terms.atom(f)] : terms.atom(f));
    int m = terms.count(f); boolean set = k == Terms.SET || k == Terms.RANGE; if (m == 0) return set ? 11 : 13; if (set && terms.solid(f)) return mix(mix(11, k == Terms.RANGE ? terms.low(f) : terms.atom(terms.member(f, 0))), m); long h = m;
    if (set) for (int i = 0; i < m; i++) h += mix(17, part(terms.member(f, i), p));
    // All functions are sets of arguments with their values here, also tuples and records: one of them can be equal to a function that is written in another way.
    else if (k == Terms.TUPLE || k == Terms.INTERVAL) { long s = terms.start(f); for (int i = 0; i < m; i++) h += mix(mix(Terms.INT, s + i), part(terms.entry(f, i), p)); }
    else for (int i = 0; i < m; i++) h += mix(part(terms.argument(f, i), p), part(terms.entry(f, i), p));
    return mix(set ? 19 : 23, h);
  }
  static long mix(long a, long b) { long h = (a ^ (b ^ b >>> 29) * 0xff51afd7ed558ccdL) * Pack.MIX; return (h ^ h >>> 32) * Pack.MIX; }
  /** The same for what a value is made of, which is in many values: those that came last are kept. */
  private long part(int f, int p) {
    if (terms.kind(f) <= Terms.RANGE) return mark(f, p); if (marked == null) { int m = Math.min(1 << 18, key.length); marked = new long[m]; marks = new long[m]; }
    long k = (long) f * (to.length + 1) + p + 2; int i = (int) (k * Pack.MIX >>> 40) & marked.length - 1; if (marked[i] == k) return marks[i]; long r = mark(f, p); marked[i] = k; return marks[i] = r;
  }
  private long[] marked, marks;
  /** The same for a set: a member at a time, and then in order. */
  private int set(int f, int p) {
    int m = terms.count(f); int[] v = new int[m]; boolean other = false; for (int i = 0; i < m; i++) { int x = terms.member(f, i); v[i] = moved(x, p); other |= v[i] != x; } if (!other) return f;
    if (m > 3) { int k = terms.kind(v[0]); if (orders[k] == null) orders[k] = new Order(); if (orders[k].sort(v)) return terms.tuple(Terms.SET, v, m); } return terms.listed(v, m);
  }
  /** The same for a function that says its arguments one by one: these get another order, and the values go with them. */
  private int function(int f, int p) {
    int m = terms.count(f); int[] d = new int[m], v = new int[m]; boolean moved = false, other = false; for (int i = 0; i < m; i++) { int x = terms.argument(f, i), y = terms.entry(f, i); d[i] = moved(x, p); v[i] = moved(y, p); moved |= d[i] != x; other |= v[i] != y; }
    if (!moved && !other) return f; if (!moved) return terms.function(Terms.FUNCTION, d, v); int k = terms.kind(d[0]); if (orders[k] == null) orders[k] = new Order(); int[] by = orders[k].order(d); if (by == null) return terms.permute(f, to[p], x -> moved(x, p));
    int[] a = new int[m], b = new int[m]; for (int i = 0; i < m; i++) { a[i] = d[by[i]]; b[i] = v[by[i]]; } return terms.function(Terms.FUNCTION, a, b);
  }
  /** By the kind of the first member, see `Terms`. */
  private final Order[] orders = new Order[Terms.FUNCTION + 1];
  /**
   * Values of one kind that were members of sets, in TLC's order. Each of them can be compared with each other one, so each has a place, and to put the members of a new set in order it is enough to look at their places. To compare the
   * values themselves takes long: that goes through all of their parts.
   */
  private final class Order {
    private static final int MOST = 1 << 12;
    private final Mould mould = new Mould(terms, new Mould.Known()); private int n;
    /** Each of them has a number, by the class. By number: a form, and the place in the order. By place: the number. */
    private final java.util.HashMap<Integer, Integer> numbers = new java.util.HashMap<>(); private int[] form = new int[64], place = new int[64], sorted = new int[64];
    /** The number of a form; -1 if it can't be compared with all others, or if there are too many. */
    private int number(int f) {
      int c = (int) terms.word(f); Integer k = numbers.get(c); if (k != null) return k; if (n == MOST || mould.apart) return -1; if (!mould.takes(f)) { mould.apart = true; return -1; }
      int lo = 0, hi = n; while (lo < hi) { int j = lo + hi >>> 1; if (terms.compare(f, form[sorted[j]]) < 0) hi = j; else lo = j + 1; }
      if (n == form.length) { form = java.util.Arrays.copyOf(form, 2 * n); place = java.util.Arrays.copyOf(place, 2 * n); sorted = java.util.Arrays.copyOf(sorted, 2 * n); }
      for (int j = n; j > lo; j--) place[sorted[j] = sorted[j - 1]] = j; sorted[lo] = n; place[n] = lo; form[n] = f; numbers.put(c, n); return n++;
    }
    /** For each place in the order which of these forms stands there. Null if it does not know that, or if two of them are equal. */
    int[] order(int[] v) {
      int m = v.length; long[] l = new long[m]; for (int i = 0; i < m; i++) if ((l[i] = number(v[i])) < 0) return null; for (int i = 0; i < m; i++) l[i] = (long) place[(int) l[i]] << 32 | i;
      for (int i = 1; i < m; i++) { long x = l[i]; int j = i; for (; j > 0 && l[j - 1] > x; j--) l[j] = l[j - 1]; l[j] = x; } int[] r = new int[m]; for (int i = 0; i < m; i++) { if (i > 0 && l[i] >>> 32 == l[i - 1] >>> 32) return null; r[i] = (int) l[i]; } return r;
    }
    /** Puts forms in order. False if it does not know how, or if two of them are equal: then nothing has changed. */
    boolean sort(int[] v) {
      int m = v.length; int[] at = new int[m]; for (int i = 0; i < m; i++) if ((at[i] = number(v[i])) < 0) return false; long[] l = new long[m]; for (int i = 0; i < m; i++) l[i] = (long) place[at[i]] << 32 | v[i];
      for (int i = 1; i < m; i++) { long x = l[i]; int j = i; for (; j > 0 && l[j - 1] > x; j--) l[j] = l[j - 1]; l[j] = x; } for (int i = 1; i < m; i++) if (l[i] >>> 32 == l[i - 1] >>> 32) return false; for (int i = 0; i < m; i++) v[i] = (int) l[i]; return true;
    }
  }
}
