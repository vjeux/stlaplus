package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.tool.impl.QuietTool;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What the code asks {@link Terms}, and who answers: TLC's own classes. A question puts values together from the words of the code, lets TLC do one thing with them, and gives the result as a
 * word again. So the rules of the language are written down only once, in TLC.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the evaluator works out what has no code of its own, once for the same inputs.
 */
final class Questions {
  /** What an answer is: the word of a value, a number, 1 or 0; or the word of a set with all its members in order, for a loop: nobody else sees that one. */
  static final int ANY = 0, INT = 1, BOOL = 2, LIST = 3, ORDER = 4, /** For a state, see `Terms.kept`. */ KEPT = 5;
  /** TLC does something with values. Null, or anything thrown: it does it itself. */
  interface Does { Value of(Value[] v); }
  /** UNION of a set. */
  final Does union = v -> { Value u = UnionValue.union(v[0]); if (u instanceof SetEnumValue) once((SetEnumValue) v[0], (SetEnumValue) u); return u; };

  final Terms terms; final QuietTool quiet; final Kept kept; Engine engine;
  /** Whether an operator in Java goes through a set as TLC holds it, in another order or with members that come twice. */
  boolean folds; /** Whether IsFiniteSet or IsInjective can be reached: they tell whether TLC has kept a function as it was written. */ boolean finite; /** Whether an operator can be reached that the user has written in Java. */ boolean strange;
  /**
   * Whether a function can be made that has several arguments or a domain that TLC may not list. As long as TLC keeps such a function as it was written, its domain is S \X T, say; as soon as somebody has asked for all of it, the domain is a list. For what is
   * no tuple, one fails and the other one says that it is not there. So TLC does DOMAIN itself if such a function can come out of what stands behind it, see `Compiler.domains`.
   */
  boolean odd;
  Questions(Terms terms, QuietTool quiet, Kept kept) { this.terms = terms; terms.about = this; this.quiet = quiet; this.kept = kept; }

  /** `s.member(x)` on the form of `x`, as far as nothing can fail: else this asks, and TLC looks itself. */
  private boolean among(Value s, int x) {
    int k = terms.kind(x);
    if (s instanceof IntervalValue) { if (k != Terms.INT) throw no("no number"); int v = terms.atom(x); return v >= ((IntervalValue) s).low && v <= ((IntervalValue) s).high; }
    if (s instanceof SetEnumValue) return terms.has(formed.computeIfAbsent(s, v -> Terms.form(terms.of(v))), x);
    if (s instanceof UserValue) { Object u = ((UserValue) s).userObj; if (k == Terms.INT && u instanceof tlc2.module.Naturals) return terms.atom(x) >= 0; if (k == Terms.INT && u instanceof tlc2.module.Integers || k == Terms.STR && u instanceof tlc2.module.Strings) return true; throw no("no short way"); }
    if (s instanceof SetOfFcnsValue) {
      SetOfFcnsValue f = (SetOfFcnsValue) s; if (!terms.function(x)) throw no("no function"); if (!terms.equal(formed.computeIfAbsent(f.domain, v -> Terms.form(terms.of(v))), terms.domain(x))) return false;
      for (int i = 0, n = terms.count(x); i < n; i++) if (!among(f.range, terms.entry(x, i))) return false; return true;
    }
    if (s instanceof SetOfRcdsValue) {
      SetOfRcdsValue r = (SetOfRcdsValue) s; if (k != Terms.RECORD) throw no("no record"); if (terms.count(x) != r.names.length) return false;
      for (int i = 0; i < r.names.length; i++) if (terms.atom(terms.argument(x, i)) != kept.add(r.names[i]) || !among(r.values[i], terms.entry(x, i))) return false; return true;
    }
    if (s instanceof SetOfTuplesValue) { Value[] l = ((SetOfTuplesValue) s).sets; if (k != Terms.TUPLE) throw no("no tuple"); if (terms.count(x) != l.length) return false; for (int i = 0; i < l.length; i++) if (!among(l[i], terms.entry(x, i))) return false; return true; }
    if (s instanceof SubsetValue && !(s instanceof KSubsetValue)) { if (k != Terms.SET && (k != Terms.RANGE || terms.count(x) > 10000)) throw no("no set"); for (int i = 0, n = terms.count(x); i < n; i++) if (!among(((SubsetValue) s).set, terms.member(x, i))) return false; return true; }
    if (s instanceof SetCupValue) return among(((SetCupValue) s).set1, x) || among(((SetCupValue) s).set2, x);
    if (s instanceof SetCapValue) return among(((SetCapValue) s).set1, x) && among(((SetCapValue) s).set2, x);
    if (s instanceof SetDiffValue) return among(((SetDiffValue) s).set1, x) && !among(((SetDiffValue) s).set2, x);
    if (s instanceof UnionValue) return any(((UnionValue) s).set, x);
    throw no("no short way");
  }
  /** `x` is in one of these sets of a constant UNION. Which of them TLC looks at first depends on their order, so all of them have to say something. */
  private boolean any(Value sets, int x) {
    if (!(sets instanceof SetEnumValue) || !sorts(sets)) throw no("no short way"); boolean r = false; for (Value y : ((SetEnumValue) sets).elems.toArray()) r |= among(y, x); return r;
  }
  /**
   * Whether TLC can sort the sets of a constant UNION, and nobody notices that. It does that before it looks for something in them. In what it has worked out before the search they are sorted already. What it works out each time again, it also sorts
   * each time, and always in the same way: so one try says whether that works. If it lists a constant of the specification for it, TLC has to do that itself once.
   */
  private boolean sorts(Value sets) {
    if (sets.isNormalized()) return true; Boolean b = sorted.get(sets); if (b != null) return b; java.util.function.Supplier<Value> s = renew.get(sets); if (s == null) return false;
    int q = tlc2.value.impl.Filled.begin(); try { ((SetEnumValue) s.get()).elements(); tlc2.value.impl.Filled.sure(q); b = true; } catch (RuntimeException | StackOverflowError e) { b = false; } finally { tlc2.value.impl.Filled.end(q); }
    if (quiet.filled()) return false; sorted.put(sets, b); return b;
  }
  private final Map<Value, Boolean> sorted = new IdentityHashMap<>();
  /** Whether TLC lists the members of the UNION of this set at once: it does if all sets in it are listed. For that it compares their members with each other, and that can fail. */
  private static boolean combines(Value sets) { if (!(sets instanceof SetEnumValue)) return false; for (Value v : ((SetEnumValue) sets).elems.toArray()) if (!(v instanceof SetEnumValue)) return false; return true; }
  private final Map<Value, Integer> formed = new IdentityHashMap<>();

  // ---------------------------------------------------------------- values from words

  /** How to put one value together. */
  abstract static class Part { abstract Value make(long[] w); /** The number of its form without the value itself. Asks if there is no such way. */ int form(Terms t, long[] w) { throw no("no short way"); }
    /** `s.member(x)` for this set and the value with form `x`. */ boolean has(Terms t, long[] w, int x) { return t.has(form(t, w), x); } }
  /** For what only the values themselves can do. Whoever has a view of them comes back under the monitor, and what is found there once is kept. */
  private Terms own(Terms t) { if (t != terms) throw no("not beside the others"); return t; }
  private final class Constant extends Part { final Value v; final boolean kept; private volatile int f; Constant(Value v) { this.v = v; kept = !Compiler.plain(v); } @Override Value make(long[] w) { if (kept) quiet.uses(); return v; } @Override int form(Terms t, long[] w) { return f != 0 ? f : (f = Terms.form(own(t).of(v))); } @Override boolean has(Terms t, long[] w, int x) { own(t); return among(v, x); } }
  /** A constant that is made again each time, see `renew`. `like`: the one that is kept here. Nobody gets it, so it never has a list, and the short way only looks at what it is made of. */
  private final class Again extends Part { final java.util.function.Supplier<Value> value; final Value like; Again(java.util.function.Supplier<Value> v, Value like) { value = v; this.like = like; } @Override Value make(long[] w) { return value.get(); } @Override boolean has(Terms t, long[] w, int x) { own(t); return among(like, x); } }
  /** What TLC has for a name of the specification, made again: its own object must stay as it is. */
  private final class Own extends Part { final SymbolNode name; Own(SymbolNode n) { name = n; } @Override Value make(long[] w) { return quiet.own(name); } @Override boolean has(Terms t, long[] w, int x) { own(t); quiet.allow(Integer.MAX_VALUE); return among(quiet.own(name), x); } }
  /** A description whose registers are places in the list of words. It has no parts that are descriptions. */
  private final class Put extends Part { final V like; Put(V like) { this.like = like; } @Override Value make(long[] w) { return V2.build(like, w, kept); }
    @Override int form(Terms t, long[] w) {
      if (like instanceof V.Any) return Terms.form(w[((V.Any) like).r]); if (like instanceof V.Int) return t.atom(Terms.INT, (int) w[((V.Int) like).r]); if (like instanceof V.Bool) return t.atom(Terms.BOOL, w[((V.Bool) like).r] != 0 ? 1 : 0);
      if (like instanceof V.Str) return t.atom(Terms.STR, (int) w[((V.Str) like).r]); if (like instanceof V.Mod) return t.atom(Terms.MOD, (int) w[((V.Mod) like).r]);
      if (like instanceof V.Set) {
        V.Set s = (V.Set) like; if (members == null) { int[] all = new int[s.list.length]; for (int i = 0; i < all.length; i++) all[i] = Terms.form(own(t).of(s.list[i])); members = all; }
        int n = 0; for (int r : s.w) n += Long.bitCount(w[r]); int[] f = new int[n]; n = 0; for (int j = 0; j < s.w.length; j++) for (long b = w[s.w[j]]; b != 0; b &= b - 1) f[n++] = members[j * V.EACH + Long.numberOfTrailingZeros(b)]; return t.tuple(Terms.SET, f, n);
      }
      if (like instanceof V.Place) {
        // One of some values: the form of each is looked up once, and then other workers can use it, too. They only see it with all that belongs to it, so there is a new array for each one more. A value that stays as TLC has it gets a new number each time.
        V.Place x = (V.Place) like; int i = (int) w[x.r]; int[] l = members; if (l != null && l[i] != 0) return l[i]; int f = Terms.form(own(t).of(x.list[i])); if (Compiler.plain(x.list[i])) { l = l == null ? new int[x.list.length] : l.clone(); l[i] = f; members = l; } return f;
      }
      return Terms.form(own(t).of(make(w)));
    }
    /** For a set with bits, and for one of some values: the forms of all that can be there, in the order of the list. */
    private volatile int[] members;
  }
  private static int[] forms(Terms t, Part[] p, int n, long[] w) { int[] r = new int[n]; for (int i = 0; i < n; i++) r[i] = p[i].form(t, w); return r; }
  private static Value[] make(Part[] p, int n, long[] w) { Value[] r = new Value[n]; for (int i = 0; i < n; i++) r[i] = p[i].make(w); return r; }
  private final class Function extends Part { final V.Fcn like; final Part[] parts; private volatile int[] head; Function(V.Fcn l, Part[] p) { like = l; parts = p; }
    @Override int form(Terms t, long[] w) {
      int[] v = forms(t, parts, parts.length, w); if (like.kind == V.TUPLE) return t.tuple(Terms.TUPLE, v, v.length);
      if (head == null) { own(t); Value[] d = like.dom; int[] h = new int[like.kind == V.INTERVAL ? 1 : d.length]; for (int i = 0; i < h.length; i++) h[i] = like.kind == V.INTERVAL ? d.length == 0 ? 1 : ((IntValue) d[0]).val : like.kind == V.RECORD ? kept.add(((StringValue) d[i]).val) : Terms.form(terms.of(d[i])); head = h; }
      return t.function(like.kind == V.INTERVAL ? Terms.INTERVAL : like.kind == V.RECORD ? Terms.RECORD : Terms.FUNCTION, head, v);
    }
 @Override Value make(long[] w) { return V2.whole(like, Questions.make(parts, parts.length, w)); } }
  private final class Sequence extends Part { @Override int form(Terms t, long[] w) { int[] v = forms(t, parts, (int) w[len], w); return t.tuple(Terms.TUPLE, v, v.length); } final int len; final Part[] parts; Sequence(int n, Part[] p) { len = n; parts = p; } @Override Value make(long[] w) { return new TupleValue(Questions.make(parts, (int) w[len], w)); } }
  private final class Single extends Part { final Part of; Single(Part p) { of = p; } @Override int form(Terms t, long[] w) { return t.listed(new int[] {of.form(t, w)}, 1); } @Override Value make(long[] w) { return new SetEnumValue(new Value[] {of.make(w)}, true); } }
  private final class Some extends Part {
    final V.Few like; final int[] head; final Part[] parts; Some(V.Few l, int[] h, Part[] p) { like = l; head = h; parts = p; }
    private boolean has(long[] w, int i) { return like.row() ? i < w[head[0]] : w[head[i]] != 0; }
    @Override int form(Terms t, long[] w) { int[] f = new int[parts.length]; int n = 0; for (int i = 0; i < f.length; i++) if (has(w, i)) f[n++] = parts[i].form(t, w); return like.row() ? t.tuple(Terms.SET, f, n) : t.listed(f, n); }
    @Override Value make(long[] w) { ValueVec l = new ValueVec(parts.length); for (int i = 0; i < parts.length; i++) if (has(w, i)) l.addElement(parts[i].make(w)); return V2.few(like, l); }
  }
  /** A filter for someone who only gets to know its members, see `SetPredValue.only`. */
  private static final class Only extends Part { final Part list; Only(Part l) { list = l; } @Override Value make(long[] w) { return tlc2.value.impl.Filled.only((SetEnumValue) list.make(w).toSetEnum()); } }
  /** A set that TLC keeps as it was written. */
  private final class Lots extends Part {
    final V.Lots like; final Part[] parts; Lots(V.Lots l, Part[] p) { like = l; parts = p; }
    @Override int form(Terms t, long[] w) { return like.kind == V.Lots.UNION ? t.union(parts[0].form(t, w)) : super.form(t, w); }
    @Override boolean has(Terms t, long[] w, int x) {
      int k = own(t).kind(x);
      switch (like.kind) {
        case V.Lots.PRODUCT: if (k != Terms.TUPLE) throw no("no tuple"); if (t.count(x) != parts.length) return false; for (int i = 0; i < parts.length; i++) if (!parts[i].has(t, w, t.entry(x, i))) return false; return true;
        case V.Lots.FUNCTIONS: if (!t.function(x)) throw no("no function"); if (!t.equal(parts[0].form(t, w), t.domain(x))) return false; for (int i = 0, n = t.count(x); i < n; i++) if (!parts[1].has(t, w, t.entry(x, i))) return false; return true;
        case V.Lots.RECORDS: if (k != Terms.RECORD) throw no("no record"); if (t.count(x) != parts.length) return false; for (int i = 0; i < parts.length; i++) if (t.atom(t.argument(x, i)) != kept.add(like.names[i]) || !parts[i].has(t, w, t.entry(x, i))) return false; return true;
        case V.Lots.SUBSETS: if (k != Terms.SET && (k != Terms.RANGE || t.count(x) > 10000)) throw no("no set"); for (int i = 0, n = t.count(x); i < n; i++) if (!parts[0].has(t, w, t.member(x, i))) return false; return true;
        case V.Lots.CUP: return parts[0].has(t, w, x) || parts[1].has(t, w, x);
        case V.Lots.CAP: return parts[0].has(t, w, x) && parts[1].has(t, w, x);
        case V.Lots.DIFF: return parts[0].has(t, w, x) && !parts[1].has(t, w, x);
        case V.Lots.UNION: { Value l = parts[0] instanceof Again ? ((Again) parts[0]).like : parts[0] instanceof Constant ? ((Constant) parts[0]).v : null; if (l == null || combines(l)) throw no("no short way"); return any(l, x); }
        case V.Lots.SEQUENCES: if (k != Terms.TUPLE) throw no("no sequence"); for (int i = 0, n = t.count(x); i < n; i++) if (!parts[0].has(t, w, t.entry(x, i))) return false; return true;
        default: throw no("no short way");
      }
    }
    @Override Value make(long[] w) {
      Value[] v = Questions.make(parts, parts.length, w);
      switch (like.kind) {
        case V.Lots.PRODUCT: return new SetOfTuplesValue(v);
        case V.Lots.FUNCTIONS: return new SetOfFcnsValue(v[0], v[1]);
        case V.Lots.RECORDS: return new SetOfRcdsValue(like.names.clone(), v, true);
        case V.Lots.SUBSETS: return new SubsetValue(v[0]);
        case V.Lots.CUP: return Compiler.reduce(ToolGlobals.OPCODE_cup, v[0], v[1]);
        case V.Lots.CAP: return Compiler.reduce(ToolGlobals.OPCODE_cap, v[0], v[1]);
        case V.Lots.DIFF: return Compiler.reduce(ToolGlobals.OPCODE_setdiff, v[0], v[1]);
        case V.Lots.UNION: return union.of(v);
        case V.Lots.SET: return new SetEnumValue(v, false);
        default: return tlc2.module.Sequences.Seq(v[0]);
      }
    }
  }
  /**
   * TLC takes the sets of a UNION in the order in which they were written or found, unless it has sorted them already. Here they are sorted. That only makes a difference where members are equal but not
   * the same, like 0..0 and {0}: the first one stays.
   */
  private void once(SetEnumValue sets, SetEnumValue all) {
    Map<Integer, Long> m = new HashMap<>();
    for (Value s : sets.elems.toArray()) for (Value x : ((SetEnumValue) s).elems.toArray()) { long w = terms.of(x); Long o = m.putIfAbsent((int) w, w); if (o != null && o != w) throw no("equal members of a union that are not the same"); }
  }
  /** Something for TLC's evaluator. */
  private final class Plan extends Part {
    final SemanticNode expr; final Names names; final Part[] now, then; final int steps, control; final SemanticNode[] nodes; final Part[] given; final boolean unsure;
    Plan(SemanticNode e, Names n, Reader r, int steps, int control, SemanticNode[] nodes, Part[] given) { expr = e; names = n; now = r.read[0]; then = r.read[1]; this.steps = steps; this.control = control; this.nodes = nodes; this.given = given; unsure = r.unsure; reader = r; }
    private final Reader reader;
    @Override Value make(long[] w) { LazyValue[] had = run; run = new LazyValue[reader.laters]; Context c; try { c = names.make(w); } finally { run = had; } Value v = quiet.value(expr, c, state(now, w), state(then, w), steps, control, nodes, given == null ? null : Questions.make(given, given.length, w)); if (unsure && functions(v)) throw no("a function that TLC may keep without its values"); return v; }
  }
  private static boolean functions(Value v) {
    if (v instanceof FcnRcdValue || v instanceof FcnLambdaValue) return true; if (v instanceof TupleValue) return functions(((TupleValue) v).elems); if (v instanceof RecordValue) return functions(((RecordValue) v).values);
    return v instanceof SetEnumValue && functions(((SetEnumValue) v).elems.toArray());
  }
  private static boolean functions(Value[] l) { for (Value v : l) if (functions(v)) return true; return false; }
  private static TLCState state(Part[] p, long[] w) {
    TLCState s = null;
    for (int i = 0; i < p.length; i++) if (p[i] != null) { if (s == null) s = TLCState.Empty.createEmpty(); s.bind(s.getVars()[i].getName(), p[i].make(w)); }
    return s == null ? TLCState.Empty : s;
  }
  /** Names, and what stands for them: a part, another expression with its own names, or what TLC has. `scope`: the same for the compiler. */
  private final class Names {
    final SymbolNode[] name; final Object[] what; final Compiler.Scope scope; /** The names that no definition of a module can mean, see `Context.isOpen`. */ private final boolean[] own;
    Names(SymbolNode[] n, Object[] w, Compiler.Scope s, boolean[] own) { name = n; what = w; scope = s; this.own = own; }
    Context make(long[] w) {
      Context c = Context.Empty;
      for (int i = name.length - 1; i >= 0; i--) { Object x = what[i], v = x instanceof Part ? ((Part) x).make(w) : x instanceof Later ? ((Later) x).make(w) : x; c = own[i] ? c.let(name[i], v) : c.cons(name[i], v); }
      return c;
    }
  }
  /**
   * An argument or a definition: TLC works it out when it is needed, and keeps the value for all others who ask. So there is one of it in a question, whoever comes to it: with one for each place, a chain of names in which each one uses those before it twice would be worked out twice as often with each of them.
   */
  private final class Later {
    final SemanticNode expr; final Reader in; final boolean kept, fresh; Names names; /** Its place in `run`, its number in the text of the question, and what it is for the compiler. */ final int place, number; Compiler.Lazy own;
    Later(SemanticNode e, Reader r, boolean k, boolean f) { expr = e; in = r; kept = k; fresh = f; place = r.laters++; number = r.k.laters++; }
    /** If TLC has worked it out for f[x] already, it has a function in it without a list of its values. */
    LazyValue make(long[] w) { LazyValue v = run[place]; if (v != null) return v; run[place] = v = new LazyValue(expr, names.make(w), !fresh, CostModel.DO_NOT_RECORD); if (kept) v.getValue(quiet, state(in.read[0], w), state(in.read[1], w), EvalControl.KeepLazy); return v; }
  }

  /** Those of the question that is put together at the moment. */ private LazyValue[] run;

  static final int INPUTS = 64;
  /** The words of one question, each register once; and in `key` everything else that it depends on. */
  final class Words {
    final Compiler comp; final List<Integer> regs = new ArrayList<>(); final StringBuilder key = new StringBuilder();
    /** Whether TLC's evaluator has to work out an expression of the specification for it. */
    boolean works; /** Whether there is a filter in it of which only the members are known. */ boolean only; /** How many names in it are worked out later. */ private int laters;
    /** Whether one of the words is the number of a value. */
    boolean any;
    /** Which of them are. */
    final BitSet values = new BitSet();
    /** Whether all values can stand in the registers of code for this question alone: its words from 1 on, and from `INPUTS` on numbers that are known. */
    boolean alone = true; final List<Long> fixed = new ArrayList<>();
    private int own(int r) {
      Long x = comp.code.known(r); if (x != null) { int i = fixed.indexOf(x); if (i < 0) { i = fixed.size(); fixed.add(x); } return INPUTS + i; }
      Integer i = places.get(r); if (i == null || i >= INPUTS - 1) { alone = false; return 0; } return i + 1;
    }
    private V[] own(V[] l) { V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) r[i] = own(l[i]); return r; }
    V own(V v) {
      if (v instanceof V.Known) return v; if (v instanceof V.Place) return new V.Place(((V.Place) v).list, own(((V.Place) v).r)); if (v instanceof V.Any) return new V.Any(own(((V.Any) v).r)); if (v instanceof V.Int) return new V.Int(own(((V.Int) v).r)); if (v instanceof V.Bool) return new V.Bool(own(((V.Bool) v).r));
      if (v instanceof V.Str) return new V.Str(own(((V.Str) v).r)); if (v instanceof V.Mod) return new V.Mod(own(((V.Mod) v).r), ((V.Mod) v).type); if (v instanceof V.Range) return new V.Range(own(((V.Range) v).lo), own(((V.Range) v).hi)); if (v instanceof V.One) return new V.One(own(((V.One) v).of));
      if (v instanceof V.Set) { int[] w = ((V.Set) v).w.clone(); for (int i = 0; i < w.length; i++) w[i] = own(w[i]); return new V.Set(((V.Set) v).list, w); }
      if (v instanceof V.Seq) return new V.Seq(own(((V.Seq) v).len), own(((V.Seq) v).vals)); if (v instanceof V.Fcn) return new V.Fcn(((V.Fcn) v).kind, ((V.Fcn) v).dom, own(((V.Fcn) v).vals));
      if (v instanceof V.Few) { V.Few f = (V.Few) v; int[] h = f.head().clone(); for (int i = 0; i < h.length; i++) h[i] = own(h[i]); return f.with(h, own(f.vals)); }
      alone = false; return v;
    }
    Words(Compiler comp) { this.comp = comp; }
    /** What a register can have: `n` numbers from the first one on. A register that is not here can have anything. */
    final Map<Integer, long[]> can = new HashMap<>(); private void can(int r, long low, long n) { if (n > 0 && n <= WORKED) can.put(r, new long[] {low, n}); }
    int at(int r) { Integer i = places.get(r); if (i == null) { places.put(r, i = regs.size()); regs.add(r); } return i; }
    private final Map<Integer, Integer> places = new HashMap<>();
    private int put(char c, int r) { Long k = comp.code.known(r); if (k != null) { key.append('=').append(c).append(k).append(' '); return -1; } int i = at(r); key.append(c).append(i).append(' '); return i; }
    private void list(Value[] l) { key.append('[').append(content(l)).append(']'); }
    private Part[] parts(V[] l) { Part[] r = new Part[l.length]; for (int i = 0; i < l.length; i++) r[i] = part(l[i]); return r; }
    private Part atom(char c, int r, java.util.function.IntFunction<V> like) { int i = put(c, r); if (i >= 0 && c == 'a') values.set(i); if (i >= 0) return new Put(like.apply(i)); long[] w = {comp.code.known(r)}; if (c == 's' && w[0] == 0) throw no("nothing stands behind the end of a sequence"); Value v = V2.build(like.apply(0), w, kept); return new Constant(v); }
    /** The part for a description. */
    Part part(V v) {
      if (v instanceof V.Known) { Value x = ((V.Known) v).v; key.append('k').append(terms.of(x)).append(' '); return new Constant(x); }
      if (v instanceof V.Other) { SymbolNode n = ((V.Other) v).name; key.append('o').append(number(n == null ? ((V.Other) v).v : n)).append(' '); if (n != null) return new Own(n); Value x = ((V.Other) v).v; if (foreign(x)) throw no("a set that TLC may have listed or not"); if (renew.containsKey(x)) return new Again(renew.get(x), x); if (loose(x)) throw no("a set that is not sorted yet"); return new Constant(x); }
      if (v instanceof V.Any) { any |= comp.code.known(((V.Any) v).r) == null; return atom('a', ((V.Any) v).r, V.Any::new); }
      if (v instanceof V.Place) { Value[] l = ((V.Place) v).list; key.append('P'); list(l); can(((V.Place) v).r, 0, l.length); return atom('p', ((V.Place) v).r, i -> new V.Place(l, i)); }
      if (v instanceof V.Int) { int x = ((V.Int) v).r; long[] s = comp.code.span(x); if (s != null && s[1] - s[0] >= 0 && s[1] - s[0] < WORKED) can(x, s[0], s[1] - s[0] + 1); return atom('i', x, V.Int::new); }
      if (v instanceof V.Bool) { can(((V.Bool) v).r, 0, 2); return atom('b', ((V.Bool) v).r, V.Bool::new); }
      if (v instanceof V.Str) return atom('s', ((V.Str) v).r, V.Str::new);
      if (v instanceof V.Mod) { int y = ((V.Mod) v).type; return atom('m', ((V.Mod) v).r, i -> new V.Mod(i, y)); }
      if (v instanceof V.Range) { int l = ((V.Range) v).lo, h = ((V.Range) v).hi; key.append('r'); return new Put(new V.Range(must(l), must(h))); }
      if (v instanceof V.Set) { Value[] l = ((V.Set) v).list; list(l); int[] w = ((V.Set) v).w.clone(); if (l.length <= 8) can(w[0], 0, 1 << l.length); for (int i = 0; i < w.length; i++) w[i] = must(w[i]); return new Put(new V.Set(l, w)); }
      if (v instanceof V.One) { key.append('1'); Part x = part(((V.One) v).of); return new Single(x); }
      if (v instanceof V.Seq) { key.append("q("); int n = must(((V.Seq) v).len); Part[] l = parts(((V.Seq) v).vals); key.append(')'); return new Sequence(n, l); }
      if (v instanceof V.Few) { V.Few f = (V.Few) v; key.append(f.row() ? "w" : "W" + f.holes + Arrays.toString(f.run)).append(f.vals.length).append('('); int[] h = f.head().clone(); for (int i = 0; i < h.length; i++) h[i] = must(h[i]); Part[] l = parts(f.vals); key.append(')'); return new Some(f, h, l); }
      if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; key.append('f').append(f.kind); list(f.dom); key.append('('); Part[] l = parts(f.vals); key.append(')'); return new Function(f, l); }
      if (v instanceof V.Only) { key.append('O'); only = true; return new Only(part(((V.Only) v).list)); }
      if (v instanceof V.Lots) { V.Lots s = (V.Lots) v; key.append('L').append(s.kind); if (s.names != null) for (UniqueString n : s.names) key.append(n.getTok()).append(','); key.append('('); Part[] l = parts(s.parts); key.append(')'); return new Lots(s, l); }
      if (v instanceof V.Lam) { V.Lam f = (V.Lam) v; return plan(f.expr, f.scope, f.s0, f.s1, EvalControl.KeepLazy); }
      if (v instanceof V.Filter) { V.Filter f = (V.Filter) v; return plan(f.expr, f.scope, f.s0, f.s1, EvalControl.Clear); }
      if (v instanceof V.Open) { V.Open f = (V.Open) v; return plan(f.expr, f.scope, f.s0, f.s1, f.control); }
      throw new Code.Ask("a value that can't be put into a question");
    }
    /** A register that has a place also if it is known: a part of something larger. */
    private int must(int r) { int i = at(r); key.append(i).append(' '); return i; }
    private Part plan(SemanticNode e, Compiler.Scope c, V[] s0, V[] s1, int control) { works = true; key.append('p').append(control).append(',').append(number(e)).append('('); Reader r = new Reader(this, s0, s1); Names n = r.names(comp.uses(e), c, Compiler.NOW); key.append(')'); return new Plan(e, n, r, Integer.MAX_VALUE, control, null, null); }
  }
  /** A number for a list of values: the same for lists with the same values. */
  private int content(Value[] l) { return terms.lists.of(l).id; }
  private final Map<Object, Integer> numbers = new IdentityHashMap<>();
  int number(Object o) { Integer n = numbers.get(o); if (n == null) numbers.put(o, n = numbers.size() + 1); return n; }

  // ---------------------------------------------------------------- questions

  /** `-Dstla.compile.soon=N`, for tests: a question has its code after so many answers of TLC's evaluator. Then many more of them come to it, also where several workers ask. */
  private static final int SOON = Integer.getInteger("stla.compile.soon", -1);
  final class Work extends Terms.Question {
    /** For a set that a state gets, see `Join`. */ Join join;
    final Part[] parts; final int n, want; final Does does; final Short_ quick; /** Null if its words are the two of the question, or pairs. */ Pressed pressed;
    Work(Part[] parts, int n, int want, Does does, Short_ quick) { this.parts = parts; this.n = n; this.want = want; this.does = does; this.quick = quick; }
    /** Writes code for it, and the numbers that stand behind the inputs; null if that is not possible, or if it is there already. */
    Engine.Part write; List<Long> fixed; /** The same for code that works out what the names stand for, and asks TLC's evaluator about these values: if there is no other code, or if that asks too often. See `Compiler.valued`. */ Engine.Part valued;
    /** Other workers run it, too, see `Alone.beside`. */ private volatile Alone alone;
    /** Whether a filter can be in it of which only the members are known: that one must not get into the answer, where it would be one that TLC has listed. */ boolean members;
    /** How often TLC's evaluator has worked it out, how long that took, and why there was no code for it. */
    int times; long took; String open;
    private long slow(long[] w) { long t = System.nanoTime(); times++; try { return tlc(w); } finally { took += System.nanoTime() - t; } }
    @Override long answer(long a, long b) {
      long[] w = pressed == null ? words(terms, a, b, n) : pressed.read(terms, words(terms, a, b, pressed.words));
      if (sets != 0) {
        long d; try { d = part(terms, w) ? 1 : 0; } catch (Code.Ask e) { return slow(w); } check(d, w); return d;
      }
      Alone own = alone; // it can ask this question again, for other words
      if (own != null) { long t = own.asks == null ? 0 : System.nanoTime(), r = own.of(w); if (own.asks != null) own.spent += System.nanoTime() - t; if (own.bad(took, times)) alone = null; if (own.good) return r; open = own.why(); return slow(w); }
      if ((write == null || VALUES > 1) && valued != null && !engine.writing) {
        // There is no code for it, or not any more. Then the values of the names in it may be enough to know the answer.
        Engine.Part p = valued; valued = null; inner = null; String o = open; Alone r = Alone.of(Questions.this, this, p); if (r == null || inner == null) open = o; else { r.asks = inner; alone = r; if (Run.COUNTS) Run.count("a question about the values of names: " + place(this)); return answer(a, b); }
      }
      if (write != null && !engine.writing) {
        // TLC's evaluator takes much longer than code, but code has to be made. So that is done when the evaluator has taken about as long.
        if (SOON >= 0 ? times >= SOON : times > (Run.MACHINE == 2 ? 1 : 10) && (Run.MACHINE == 2 || (Mach.seen != null ? times > 200 : took > 3000000))) { Engine.Part p = write; write = null; alone = Alone.of(Questions.this, this, p); return answer(a, b); }
        return slow(w);
      }
      if (join != null) { long r = join.of(this, w); if (r != 0) { check(r, w); return r; } }
      if (quick == null) return slow(w);
      long d; try { d = quick instanceof More ? terms.word(((More) quick).to.of(terms, parts[0].form(terms, w), ((Single) parts[1]).of.form(terms, w))) : quick.of(terms, forms(terms, parts, parts.length, w)); } catch (Code.Ask e) { return slow(w); }
      check(d, w); return d;
    }
    /** What has a short way. All that TLC's evaluator does, and what has code of its own, waits for the monitor. */
    @Override long beside(Terms t, long a, long b) {
      Alone own = alone; if (own == null && quick == null && sets == 0) return Terms.LATER; long[] w = pressed == null ? words(t, a, b, n) : pressed.read(t, words(t, a, b, pressed.words)); if (own != null && sets == 0) return own.beside(t, w);
      try { return sets != 0 ? part(t, w) ? 1 : 0 : quick instanceof More ? t.word(((More) quick).to.of(t, parts[0].form(t, w), ((Single) parts[1]).of.form(t, w))) : quick.of(t, forms(t, parts, parts.length, w)); } catch (Code.Ask e) { return Terms.LATER; }
    }
    private void check(long d, long[] w) { if (Run.MACHINE != 2) return; boolean s = terms.soon, m = terms.anew; terms.soon = terms.anew = false; long r; try { r = tlc(w); } catch (IllegalStateException | Terms.Full e) { throw e; } catch (QuietTool.Stop e) { terms.soon = s; terms.anew = m; return; } catch (RuntimeException e) { r = Terms.NO; } boolean lists = terms.soon || terms.anew; terms.soon = s; terms.anew = m; if (lists) return; if (join != null) checks++; if (r != d) throw new IllegalStateException("the short way gives " + terms.show(d, want) + ", TLC " + terms.show(r, want) + " for " + why(number)); }
    /** 1: whether the first value is a member of the second one; 2: whether all of its members are. The second one can be a set that TLC keeps as it was written. */
    int sets;
    private boolean part(Terms t, long[] w) { int x = parts[0].form(t, w); if (sets == 1) return parts[1].has(t, w, x); if (!t.set(x) || t.count(x) > 10000) throw no("no set"); for (int i = 0, n = t.count(x); i < n; i++) if (!parts[1].has(t, w, t.member(x, i))) return false; return true; }
    long tlc(long[] w) { return quietly(() -> word(does.of(make(parts, parts.length, w)), want, members)); }
    /** What TLC's own classes do, for a part of an answer, too: whatever they give a list to is noticed. */
    private long quietly(java.util.function.LongSupplier s) { try { return quietly1(s); } catch (tlc2.value.impl.Filled.Late e) { return quietly1(s); } }
    private long quietly1(java.util.function.LongSupplier s) {
      quiet.allow(Integer.MAX_VALUE); quiet.begin(); int q = tlc2.value.impl.Filled.begin();
      try { long r = s.getAsLong(); tlc2.value.impl.Filled.sure(q); if (quiet.filled()) { terms.soon = true; throw no("a constant that TLC lists now"); } return r; } catch (tlc2.value.impl.Filled.Late e) { quiet.filled(); throw e; } catch (QuietTool.NewString e) { quiet.filled(); terms.anew = true; why.putIfAbsent(number, e); throw e; } catch (RuntimeException | StackOverflowError e) { quiet.filled(); why.putIfAbsent(number, e); throw e; } finally { tlc2.value.impl.Filled.end(q); }
    }
  }
  /**
   * msgs' = msgs \cup [type : {t}, from : {p}, to : S]: TLC keeps that as it was written, and lists it for the fingerprint of the state. The set of the state has a number already, and the other one gets its own here. Then nobody has to make TLC's list of both, to sort it and to look for the number of each member: `Terms.join` puts the lists
   * together. What `Compiler.apart` and `Terms.written` ask about the other set only depends on the words in it. And a constraint, which looks at the next state before TLC has sorted it, finds the same in the two as afterwards: with a list in it that isn't sorted, no set has a number (`Filled.calm`).
   */
  private final class Join {
    private final int first; private final Part second; private final int[] at; private final long id = ++joined; private Join(int a, Part b, int[] l) { first = a; second = b; at = l; }
    private List<Long> key(long[] w) { Long[] k = new Long[at.length + 1]; k[0] = id; for (int i = 0; i < at.length; i++) k[i + 1] = w[at[i]]; return Arrays.asList(k); }
    /** A set as it stands in the next state, as a part of a union: TLC lists the union for the fingerprint and goes through this one for that, but this one gets no list of its own. */
    private Value part(Work q, Value v) { return tlc2.value.impl.Filled.parts(q.does.of(new Value[] {new SetCupValue(new SetEnumValue(new ValueVec(), true), v)}))[1]; }
    /** The word, or 0 if TLC's way has to do it. {} \cup S is S itself, and a tuple is no set. */
    long of(Work q, long[] w) {
      int a = Terms.form(w[first]), k = terms.kind(a); if (k != Terms.WRITTEN && (k != Terms.SET || terms.count(a) == 0)) return 0;
      List<Long> x = key(w); Integer b = others.get(x); if (b == null) { b = (int) q.quietly(() -> terms.added(part(q, second.make(w)))); if ((words += x.size() + 4) > JOINS) { others.clear(); words = x.size() + 4; } others.put(x, b); }
      long r = b == 0 ? 0 : terms.join(a, b); if (r != 0) joins++; return r;
    }
  }
  /** The forms of the other sets, by the number of the question and the words in it. `-Dstla.compile.joins=N`, for tests: about so many words, then all of them are worked out again. */ private final Map<List<Long>, Integer> others = new HashMap<>(); private static final int JOINS = Integer.getInteger("stla.compile.joins", 1 << 17); private int words; private long joined;
  /** How often that was enough, and how often TLC's way was beside it, for tests. */ long joins, checks;
  /** Null if the question is another one. */
  private Join join(Part[] p) {
    if (terms.viewed || p.length != 1 || !(p[0] instanceof Lots) || ((Lots) p[0]).like.kind != V.Lots.CUP) return null; Part a = ((Lots) p[0]).parts[0], b = ((Lots) p[0]).parts[1]; List<Integer> l = new ArrayList<>(); if (!(a instanceof Put) || !(((Put) a).like instanceof V.Any) || !known(l, b)) return null;
    int[] at = new int[l.size()]; for (int i = 0; i < at.length; i++) at[i] = l.get(i); return new Join(((V.Any) ((Put) a).like).r, b, at);
  }
  /** Whether the words of the question say all about these parts; `l` gets the places of those that they depend on. An expression can depend on any of them. */
  private static boolean known(List<Integer> l, Part... p) {
    for (Part x : p) {
      if (x instanceof Put) l.addAll(V2.registers(((Put) x).like, new ArrayList<>())); else if (x instanceof Sequence) { l.add(((Sequence) x).len); if (!known(l, ((Sequence) x).parts)) return false; } else if (x instanceof Some) { for (int i : ((Some) x).head) l.add(i); if (!known(l, ((Some) x).parts)) return false; }
      else if (!(x instanceof Constant || x instanceof Own || x instanceof Again || x instanceof Single && known(l, ((Single) x).of) || x instanceof Function && known(l, ((Function) x).parts) || x instanceof Lots && known(l, ((Lots) x).parts))) return false;
    }
    return true;
  }
  /** For the report: what TLC's evaluator had to work out, with the time, how often, and why. */
  List<String> report() {
    List<String> l = new ArrayList<>();
    for (Map.Entry<String, Terms.Question> e : made.entrySet()) if (e.getValue() instanceof Work && ((Work) e.getValue()).times > 0) {
      Work w = (Work) e.getValue(); String k = e.getKey(), at = place(k);
      l.add(w.took / 1000 + "\t" + w.times + "\t" + (at.isEmpty() ? k.replaceAll("[ ,].*", "") + ": no short way" : w.open != null ? w.open.replace('\n', ' ').replace('\t', ' ') : "seldom") + "\t" + (at.isEmpty() ? k.length() > 80 ? k.substring(0, 80) : k : at));
    }
    return l;
  }
  /** Where the expression stands that a question is about; nothing for the others. */
  private String place(String k) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^recall\\d(?:keep)? (\\d+)").matcher(k); if (!m.find()) return ""; int n = Integer.parseInt(m.group(1));
    for (Map.Entry<Object, Integer> e : numbers.entrySet()) if (e.getValue() == n && e.getKey() instanceof SemanticNode) return "" + ((SemanticNode) e.getKey()).getLocation(); return "";
  }
  String place(Terms.Question q) { for (Map.Entry<String, Terms.Question> e : made.entrySet()) if (e.getValue() == q) { String k = e.getKey(), at = place(k); return at.isEmpty() ? k.length() > 60 ? k.substring(0, 60) : k : at; } return q.getClass().getSimpleName() + " " + q.number; }
  /** What a question is about, for messages. */
  static String what(Terms t, long k) { Questions q = t.about; return q == null ? "question " + k : q.why(k); }
  /** For each question what came up when it had no answer for the first time. */
  private final Map<Integer, Throwable> why = new HashMap<>();
  /** What came up when this question had no answer for the first time; null if nobody knows. */
  String reason(long k) { Throwable t = why.get((int) k); return t == null ? null : t.getMessage() == null ? t.toString() : t.getMessage(); }
  String why(long k) { Throwable t = why.get((int) k); return (t == null ? "" : t + " in ") + key(k); }
  /** The text that a question is found by. */
  String key(long k) { for (Map.Entry<String, Terms.Question> e : made.entrySet()) if (e.getValue().number == k) return e.getKey(); return "question " + k; }
  /** `listed`: only an answer with a list of all of its parts counts. */
  private long word(Value r, int want, boolean listed) {
    if (r == null) return Terms.NO; if (listed && want == ANY && !Compiler.plain(r) && sorted(r) == null) throw no("a filter of which only the members are known, in an answer");
    switch (want) {
      case INT: return r instanceof IntValue ? ((IntValue) r).val : Terms.NO;
      case BOOL: return r instanceof BoolValue ? ((BoolValue) r).val ? 1 : 0 : Terms.NO;
      case LIST: { Value l = list(r); return l == null ? Terms.NO : terms.of(l); }
      case ORDER: { if (!(r instanceof Enumerable) || !steady(r)) return Terms.NO; Value l = list(r); return l == null ? Terms.NO : terms.of(l); }
      case KEPT: return terms.kept(r);
      default: { Value w = sorted(r, terms); if (w != null) return terms.of(w); long k = terms.written ? terms.open(r) : 0; if (k != 0) return k; return terms.of(whole(r)); }
    }
  }
  /** The words behind the two of a question. */
  private static long[] words(Terms t, long a, long b, int n) {
    long[] w = new long[Math.max(2, n)]; w[0] = a; w[1] = b; if (n <= 2) return w;
    w[n - 1] = b; for (int i = n - 2; i > 0; i--) { w[i] = t.pair.second(a); a = t.pair.first(a); } w[0] = a; return w;
  }
  private final Map<String, Terms.Question> made = new HashMap<>();
  private static boolean constant(Compiler c, Words k) { for (int r : k.regs) if (c.code.known(r) == null) return false; return true; }
  /** The register with the answer of `does` for these values. `name` says what it does. */
  /** The same as `Does`, on the forms: the answer as a word. Asks where TLC fails, and where there is no such way. */
  interface Short_ { long of(Terms t, int[] f); }
  /** The same for a set and one value, which it gets or loses: nobody makes a set for that one. */
  private static final class More implements Short_ { interface To { int of(Terms t, int a, int x); } final To to; More(To o) { to = o; } @Override public long of(Terms t, int[] f) { throw new IllegalStateException("a set and a value"); } }
  private static Short_ quick(String name, int want, Part[] p) {
    if (want == ANY && p.length == 2 && p[1] instanceof Single && !(p[0] instanceof Single)) {
      if (name.equals("s" + ToolGlobals.OPCODE_cup)) return new More(Terms::with); if (name.equals("s" + ToolGlobals.OPCODE_setdiff)) return new More(Terms::without);
    }
    if (want == INT && name.equals("java tlc2.module.FiniteSets.Cardinality")) return (t, f) -> { if (!t.set(f[0])) throw no("no set"); return t.count(f[0]); };
    if (want == INT && (name.equals("length") || name.equals("java tlc2.module.Sequences.Len"))) return (t, f) -> { if (t.kind(f[0]) != Terms.TUPLE) throw no("not a tuple"); return t.count(f[0]); };
    if (want == ANY) switch (name) {
      case "": return (t, f) -> t.word(f[0]);
      case "s" + ToolGlobals.OPCODE_cup: return (t, f) -> t.word(t.cup(f[0], f[1]));
      case "s" + ToolGlobals.OPCODE_cap: return (t, f) -> t.word(t.cap(f[0], f[1], true));
      case "s" + ToolGlobals.OPCODE_setdiff: return (t, f) -> t.word(t.cap(f[0], f[1], false));
      case "set": return (t, f) -> t.word(t.enumerated(f));
      case "entry": return (t, f) -> { if (t.kind(f[0]) != Terms.TUPLE || t.kind(f[1]) != Terms.INT || t.atom(f[1]) < 1 || t.atom(f[1]) > t.count(f[0])) throw no("not an element of a tuple"); return t.word(t.entry(f[0], t.atom(f[1]) - 1)); };
      case "at": case "select": return (t, f) -> t.word(t.apply(f[0], f[1]));
      case "except": return (t, f) -> t.word(t.except(f[0], f[1], f[2]));
      case "java tlc2.module.TLC.CombineFcn": return (t, f) -> t.word(t.merge(f[0], f[1]));
      case "java tlc2.module.TLC.MakeFcn": return (t, f) -> t.word(t.function(Terms.FUNCTION, new int[] {f[0]}, new int[] {f[1]}));
      case "java tlc2.module.Sequences.Append": return (t, f) -> t.word(t.append(f[0], f[1]));
      case "java tlc2.module.Sequences.Tail": return (t, f) -> t.word(t.tail(f[0]));
      case "java tlc2.module.Sequences.Concat": return (t, f) -> t.word(t.concat(f[0], f[1]));
      case "java tlc2.module.Sequences.SubSeq": return (t, f) -> { if (t.kind(f[1]) != Terms.INT || t.kind(f[2]) != Terms.INT) throw no("no number"); return t.word(t.part(f[0], t.atom(f[1]), t.atom(f[2]))); };
      case "domain": return (t, f) -> { if (!t.function(f[0])) throw no("not a function"); return t.word(t.domain(f[0])); };
      default: return null;
    }
    if (want == BOOL) switch (name) {
      case "=": return (t, f) -> t.equal(f[0], f[1]) ? 1 : 0;
      case "fine": return (t, f) -> 1; // the values are there
      default: return null;
    }
    return null;
  }
  int ask(Compiler comp, String name, int want, Does does, V... l) {
    Words k = new Words(comp); k.key.append(name).append(',').append(want).append(' '); Part[] p = k.parts(l); return ask(comp, k, () -> { Work x = new Work(p, k.regs.size(), want, does, quick(name, want, p)); if (want == BOOL) x.sets = name.equals("in") ? 1 : name.equals("sub") ? 2 : 0; if (want == KEPT && !comp.raw) x.join = join(p); return x; }, want);
  }
  /** The same for a filter: after some answers there is code for it, see `Compiler.sieve`. */
  int sieve(Compiler comp, String name, int want, Does does, V.Filter f) {
    Words k = new Words(comp); k.key.append(name).append(',').append(want).append(' '); Plan p = (Plan) k.part(f); boolean test = comp.test;
    for (int i = 0; i < k.regs.size(); i++) { Long x = comp.code.known(k.regs.get(i)); if (x != null) k.key.append(i).append('=').append(x).append(' '); }
    return ask(comp, k, () -> { Work x = new Work(new Part[] {p}, k.regs.size(), want, does, null); if (k.alone && !p.unsure && !(want == KEPT && (terms.viewed || comp.raw))) { x.write = () -> { boolean o = comp.test; comp.test = test; try { comp.sieve(f.expr, p.names.scope, p.reader.own[0], p.reader.own[1], want); } finally { comp.test = o; } }; x.fixed = k.fixed; } return x; }, want);
  }
  /** The members of a set that a chain of words says, see `Compiler.sieve`: 32 bits, and in front of them the number of the first of these members, divided by 32. */
  int chosen(Code code, int set, int chain) { return direct(code, "chosen", new Open() { @Override long of(Terms t, long a, long b) {
    int f = Terms.form(a), n = 0; for (long p = b; p != NIL; p = t.pair.first(p)) n += Integer.bitCount((int) t.pair.second(p)); int[] m = new int[n];
    for (long p = b; p != NIL; p = t.pair.first(p)) { long w = t.pair.second(p); int from = (int) (w >>> 32) << 5; for (int i = 31; i >= 0; i--) if ((w >>> i & 1) != 0) m[--n] = t.member(f, from + i); } return t.word(t.tuple(Terms.SET, m, m.length)); } }, set, chain); }
  /** The number for a filter with these members, as it stands in a state. */
  int filtered(Code code, int list) { return direct(code, "filtered", new Terms.Question() { @Override long answer(long a, long b) { return terms.filtered(Terms.form(a)); } }, list, code.constant(0)); }
  private boolean later;
  private int ask(Compiler comp, Words k, java.util.function.Supplier<Terms.Question> make, int want) {
    Code code = comp.code; int n = k.regs.size(); Pressed p = n > 2 && !later && PRESS ? new Pressed(code, k) : null; String s = p == null ? k.key.toString() : k.key + p.toString(); Terms.Question q = made.get(s); if (q == null) { made.put(s, q = make.get()); if (p != null) ((Work) q).pressed = p; terms.number(q); } if (values != null && q instanceof Work) inner = (Work) q;
    List<Integer> l = p == null ? k.regs : p.write(code, k.regs); int m = l.size(), a = m == 0 ? code.constant(0) : l.get(0); if (later) a = code.later(code.known(a)); for (int i = 1; i < m - 1; i++) a = code.pair(a, l.get(i));
    int r = code.look(q, a, m < 2 ? code.constant(0) : l.get(m - 1));
    if (k.works && code.known(r) == null) code.worked.put(r, k.regs.stream().filter(x -> code.known(x) == null).mapToInt(x -> x).toArray());
    if (code.known(r) == null) { if (want == INT) code.span(r, Integer.MIN_VALUE, Integer.MAX_VALUE); else if (want == BOOL) code.span(r, 0, 1); }
    return r;
  }
  /** `-Dstla.compile.press=false`, for tests: each word more than two is a question of its own, for the number of a pair. */
  private static final boolean PRESS = !"false".equals(System.getProperty("stla.compile.press"));
  /**
   * How the words of a question stand in fewer ones: of a value there is only the number of its form, which says all, and of anything else as many bits as it needs for all that it can be. So the two words that the table knows are nearly always
   * enough. What a register can be is a part of what the question is found by, since the same words can have other limits at another place of the code.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: numbers of values side by side in the key of a table, from src/tables.blood, `operation`.
   */
  private static final class Pressed {
    private final int n; private int words = 1; private final int[] word, shift, bits; private final long[] low; private final boolean[] value;
    Pressed(Code code, Words k) {
      n = k.regs.size(); word = new int[n]; shift = new int[n]; bits = new int[n]; low = new long[n]; value = new boolean[n]; int[] room = new int[n];
      for (int i = 0; i < n; i++) {
        int r = k.regs.get(i); Long x = code.known(r); long[] s = code.span(r);
        if (x != null) low[i] = x; else if (k.values.get(i)) { value[i] = true; bits[i] = 32; } else {
          bits[i] = 64 - Long.numberOfLeadingZeros(code.may(r)); if (s != null && s[0] <= s[1] && s[1] - s[0] >= 0) { int d = 64 - Long.numberOfLeadingZeros(s[1] - s[0]); if (d < bits[i]) { bits[i] = d; low[i] = s[0]; } }
        }
        int w = 0; while (room[w] + bits[i] > 64) w++; word[i] = w; shift[i] = bits[i] == 0 ? 0 : room[w]; room[w] += bits[i]; words = Math.max(words, w + 1);
      }
    }
    List<Integer> write(Code code, List<Integer> regs) {
      int[] p = new int[words]; Arrays.fill(p, code.constant(0));
      for (int i = 0; i < n; i++) if (bits[i] > 0) { int x = regs.get(i); if (value[i]) x = code.op(Code.SHR, x, code.constant(32)); else if (low[i] != 0) x = code.op(Code.SUB, x, code.constant(low[i])); p[word[i]] = code.op(Code.OR, p[word[i]], shift[i] == 0 ? x : code.op(Code.SHL, x, code.constant(shift[i]))); }
      List<Integer> l = new ArrayList<>(); for (int x : p) l.add(x); return l;
    }
    /** The words as they were. */
    long[] read(Terms t, long[] p) { long[] w = new long[n]; for (int i = 0; i < n; i++) { long x = bits[i] == 64 ? p[word[i]] : p[word[i]] >>> shift[i] & (1L << bits[i]) - 1; w[i] = value[i] ? t.word((int) x) : x + low[i]; } return w; }
    @Override public String toString() { StringBuilder s = new StringBuilder(" pressed"); for (int i = 0; i < n; i++) s.append(value[i] ? " v" : " ").append(word[i]).append('.').append(shift[i]).append('.').append(bits[i]).append('.').append(low[i]); return s.toString(); }
  }
  /** Asks until TLC has sorted this object, see `Compiler.waits`. The answer is looked up in each state, also if there is one while the code is written. */
  void sorted(Code code, Value own) { Terms.Question t = made.get("sorted " + number(own)); if (t == null) { made.put("sorted " + number(own), t = new Terms.Question() { { waits = true; } @Override long answer(long a, long b) { if (Compiler.plain(own)) return 1; terms.soon = true; return Terms.NO; } }); terms.number(t); } code.look(t, code.later(0), code.constant(0)); }
  /** A question that only looks at the forms of values: any worker can answer it beside the others. */
  private abstract class Open extends Terms.Question { abstract long of(Terms t, long a, long b); @Override long answer(long a, long b) { return of(terms, a, b); } @Override long beside(Terms t, long a, long b) { return of(t, a, b); } }
  /** Something that needs no value of TLC. */
  private int direct(Code code, String name, Terms.Question q, int a, int b) { Terms.Question o = made.get(name); if (o == null) { made.put(name, o = q); terms.number(o); } return code.look(o, a, b); }

  // Sets and functions as numbers.
  /** Whether a state can have a set that TLC keeps as it was written, see `Engine.expects`: then the code looks whether one is. */ boolean expects;
  /** For a set that TLC keeps as it was written, and that is a part of a state, the set with a list of its members: TLC goes through them in that order. */
  int listed(Code code, int set) {
    if (!expects || !Terms.READS) return set; Long k = code.known(set); if (k != null) return code.constant(terms.word(terms.list(Terms.form(k))));
    int r = code.regs++; Code.Text a = code.block(() -> code.set(r, code.read(set, code.constant(0), 2))), b = code.block(() -> code.set(r, set)); code.branch(code.op(Code.EQ, code.kind(set), code.constant(Terms.WRITTEN)), a, b); Integer of = code.domains.get(set); if (of != null) code.domains.put(r, of); return r;
  }
  int count(Code code, int set) {
    if (Terms.READS) { code.need(code.set(set), "something that TLC has to do"); return code.parts(set); }
    int r = direct(code, "count", new Open() { @Override long of(Terms t, long a, long b) { int f = Terms.form(a); return t.set(f) ? t.count(f) : Terms.NO; } }, set, code.constant(0)); if (code.known(r) == null) code.span(r, 0, Integer.MAX_VALUE); return r;
  }
  /** A member of a set that is known to have one there. */
  int nth(Code code, int set, int i) {
    Terms.Question q = new Open() { @Override long of(Terms t, long a, long b) { return t.word(t.member(Terms.form(a), (int) b)); } }; if (!Terms.READS) return direct(code, "nth", q, set, i);
    // The members of an interval stand nowhere.
    int range = code.op(Code.EQ, code.kind(set), code.constant(Terms.RANGE)); Long k = code.known(range); if (k != null) { int r = k != 0 ? direct(code, "nth", q, set, i) : code.read(set, i, 2); if (code.known(r) == null) code.members.put(r, new int[] {set, i}); return r; }
    int r = code.regs++; Code.Text a = code.block(() -> code.set(r, direct(code, "nth", q, set, i))), b = code.block(() -> code.set(r, code.read(set, i, 2))); code.branch(range, a, b); code.members.put(r, new int[] {set, i}); return r;
  }
  /**
   * The place of an argument that was taken out of the domain of the same function, as `m` in `\E m \in DOMAIN f : f[m] > 0`; -1 for all others. The members of the domain and the values of the function stand in the same order. Whoever has such an
   * argument has made the test that this is a function.
   */
  int own(Code code, int f, V x) { int[] m = Terms.READS && x instanceof V.Any ? code.members.get(((V.Any) x).r) : null; Integer of = m == null ? null : code.domains.get(m[0]); return of != null && of == f ? m[1] : -1; }
  /**
   * What a function gives for an argument. For a number, a tuple has the value at that place, and a function over an interval at the place that is so far from its first one. For a name that is known, a record has it at one of its places (`Code.FIELD`).
   * What is none of these, or outside of the domain, is asked for as before: `other`.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `held_at`, `indexed` and `field_in`, from src/seqs.blood.
   */
  int at(Compiler c, int f, V x, Compiler.Reg other) {
    Code code = c.code; boolean number = Compiler.kind(x) == 1; Long name = x instanceof V.Known && Compiler.kind(x) == 2 ? (long) terms.of(((V.Known) x).v) : null; if (!number && name == null) return other.get();
    int kind = code.kind(f), zero = code.constant(0); if (!number) { int v = c.lazily(code.op(Code.EQ, kind, code.constant(Terms.RECORD)), () -> code.field(f, (int) (long) name), 0); return c.lazily(code.not(code.op(Code.EQ, v, zero)), () -> v, other); }
    int n = c.num(x); return c.lazily(code.and(code.op(Code.LT, code.constant(Terms.TUPLE - 1), kind), code.op(Code.LT, kind, code.constant(Terms.INTERVAL + 1))), () -> {
      // Two cells of the domain are its ends. A tuple begins with 1.
      int i = code.op(Code.SUB, n, code.pick(code.op(Code.EQ, kind, code.constant(Terms.TUPLE)), code.constant(1), code.read(code.read(f, zero, 2), zero, 2)));
      return c.lazily(code.and(code.not(code.op(Code.LT, i, zero)), code.op(Code.LT, i, code.parts(f))), () -> code.read(f, i, 3), other);
    }, other);
  }
  /** The members of a set whose bits are 1, in a set of up to 63. */
  int some(Code code, int set, int bits) { return direct(code, "some", new Open() { @Override long of(Terms t, long a, long b) {
    int f = Terms.form(a), n = t.count(f), m = 0; if (n > 63) return Terms.NO; int[] p = new int[Long.bitCount(b)]; for (int i = 0; i < n; i++) if ((b >>> i & 1) != 0) p[m++] = t.member(f, i); return t.word(t.tuple(Terms.SET, p, m)); } }, set, bits); }
  /** Part number i of a tuple with n of them, or a function that TLC takes for one. */
  int part(Code code, int tuple, int n, int i) {
    if (Terms.READS && n > 0) {
      code.need(code.function(tuple), "something that TLC has to do"); code.need(code.op(Code.EQ, code.parts(tuple), code.constant(n)), "something that TLC has to do");
      code.need(code.op(Code.EQ, code.op(Code.AND, code.read(tuple, code.constant(0), 2), code.constant(0xffffffffL)), code.constant(terms.word(terms.range(1, n)) & 0xffffffffL)), "something that TLC has to do"); return code.read(tuple, code.constant(i), 3);
    }
    return direct(code, "part" + n, new Terms.Question() { @Override long answer(long a, long b) { Value t = terms.value(a).toTuple(); return t instanceof TupleValue && ((TupleValue) t).elems.length == n ? terms.of(((TupleValue) t).elems[(int) b]) : Terms.NO; } }, tuple, code.constant(i));
  }
  /** The place of a value in a list, see `V.place`; -1 if it is not there. Every member has to be one that TLC can compare it with, and one that is equal has to be the same: 0..0 has no place where {0} is. */
  int index(Code code, Value[] list, int v) {
    String s = "index" + content(list); long[] w = new long[list.length]; if (!made.containsKey(s)) for (int i = 0; i < w.length; i++) w[i] = terms.of(list[i]);
    int r = direct(code, s, new Terms.Question() { @Override long answer(long a, long b) { int at = -1; Value x = terms.value(a); for (int i = 0; i < w.length; i++) if ((int) w[i] == (int) a) { if (w[i] != a) return Terms.NO; at = i; } for (Value y : list) if (!alike(x, y, false)) return Terms.NO; return at < 0 ? at : V.place(at); } }, v, code.constant(0));
    if (code.known(r) == null) code.span(r, -1, Math.max(0, V.place(Math.max(0, list.length - 1)))); return r;
  }
  /** The place of a value in a list, see `V.Place`; -1 if it is not there. */
  int spot(Code code, Value[] list, int v) {
    Lists.One o = terms.lists.of(list); int r = direct(code, "spot" + o.id, new Terms.Question() { { sure = true; } @Override long answer(long a, long b) { return Math.max(-1, o.place(a)); } }, v, code.constant(0)); if (code.known(r) == null) code.span(r, -1, list.length - 1); return r;
  }
  /** The members of a set as bits of a list, see `V.Set`: word number `j`. All other members have to be comparable with those of the list, but nobody hears of them. */
  int bits(Code code, Value[] list, int set, int j) { Among q = among(list); return direct(code, "bits" + content(list), new Terms.Question() { @Override long answer(long a, long b) { return q.of(a) ? q.bits[(int) b] : Terms.NO; } }, set, code.constant(j)); }
  /** Whether all members of a set have a place in a list. `how` = 1: a model value has none, so it is no such set, but for one with a type (`A_1`): TLC ends if it has to compare that with a set; 2: an interval is none either. */
  int inside(Code code, Value[] list, int set, int how) { Among q = among(list); int r = direct(code, "inside" + how + "," + content(list), new Terms.Question() { @Override long answer(long a, long b) { int k = terms.kind(Terms.form(a)); return how == 1 && k == Terms.MOD && ((ModelValue) terms.value(a)).type == 0 || how == 2 && k == Terms.RANGE ? 0 : q.of(a) ? q.all ? 1 : 0 : Terms.NO; } }, set, code.constant(0)); if (code.known(r) == null) code.span(r, 0, 1); return r; }
  private final Map<Integer, Among> lists = new HashMap<>();
  private Among among(Value[] l) { return lists.computeIfAbsent(content(l), k -> new Among(l)); }
  /** The place of each member of the last set in a list. */
  private final class Among {
    final Value[] list; final long[] w, bits; boolean all; private long last = Terms.NO; private boolean good; private final Map<Integer, Integer> at = new HashMap<>();
    Among(Value[] l) { list = l; w = new long[l.length]; bits = new long[V.words(l.length)]; for (int i = 0; i < w.length; i++) at.put((int) (w[i] = terms.of(l[i])), i); }
    /** False where TLC has to look itself. */
    boolean of(long a) {
      if (a == last) return good; last = a; good = false; int f = Terms.form(a); if (!terms.set(f) || terms.count(f) > 10000) return false; Arrays.fill(bits, 0); all = true;
      for (int i = 0, n = terms.count(f); i < n; i++) {
        long x = terms.word(terms.member(f, i)); Integer k = at.get((int) x); if (k != null) { if (w[k] != x) return false; bits[k / V.EACH] |= 1L << k % V.EACH; continue; }
        all = false; Value v = terms.value(x); for (Value y : list) if (!alike(v, y, false)) return false;
      }
      return good = true;
    }
  }
  /** What stands at a place of a list. */
  int from(Code code, Value[] list, int i) {
    String s = "from" + content(list); long[] w = new long[list.length]; if (!made.containsKey(s)) for (int k = 0; k < w.length; k++) w[k] = terms.of(list[k]);
    return direct(code, s, new Terms.Question() { { sure = true; } @Override long answer(long a, long b) { return w[(int) a]; } }, i, code.constant(0));
  }
  /** Values that were put together in a chain of pairs, from `NIL` on. */
  static final long NIL = -1;
  /** The forms of the values in a chain, in the order in which they came. Whoever makes one value of them needs none of TLC's objects for that. */
  private static int[] linked(Terms t, long p) { int n = 0; for (long q = p; q != NIL; q = t.pair.first(q)) n++; int[] f = new int[n]; for (; p != NIL; p = t.pair.first(p)) f[--n] = Terms.form(t.pair.second(p)); return f; }
  /** For tests: the same by TLC's own objects. */
  private long twice(Terms t, long w, java.util.function.LongSupplier tlc) { if (Run.MACHINE == 2 && t == terms) { long r; try { r = tlc.getAsLong(); } catch (IllegalStateException | Terms.Full e) { throw e; } catch (RuntimeException e) { r = Terms.NO; } if (r != w) throw new IllegalStateException("a value from a chain: " + terms.show(w, ANY) + ", TLC " + terms.show(r, ANY)); } return w; }
  private Value[] chain(long p) { ArrayDeque<Value> l = new ArrayDeque<>(); for (; p != NIL; p = terms.pair.first(p)) l.addFirst(terms.value(terms.pair.second(p))); return l.toArray(new Value[0]); }
  /**
   * TLC lists at most `-maxSetSize` members for a filter or for {e : x \in S}, and fails with one more (`ValueVec`). For {e : x \in S} equal ones count each time. Whoever makes such a set out of a chain counts here, and if there are more, TLC does it and says so. All other sets that code makes have at most some thousand members, and a filter over a set that TLC doesn't list goes through a list of that one, which one of TLC's own classes has made.
   * With a smaller limit than this, TLC does everything.
   */
  static final int LIMIT = 1 << 14; static boolean many(long n) { return n > tlc2.TLCGlobals.setBound; }
  /** The set of all in a chain. */
  int set(Code code, int chain) { return direct(code, "set", new Open() { @Override long of(Terms t, long a, long b) {
    int[] f = linked(t, a); if (many(f.length)) return Terms.NO; if (f.length > SHORT) return t != terms ? Terms.LATER : terms.of(whole(new SetEnumValue(chain(a), false))); long r; try { r = t.word(t.enumerated(f)); } catch (Code.Ask e) { r = Terms.NO; } return twice(t, r, () -> terms.of(whole(new SetEnumValue(chain(a), false)))); } }, chain, code.constant(0)); }
  /** So many members are put in order one after the other. TLC's own way is the better one for more. */ private static final int SHORT = 1 << 10;
  /** The same if they are in TLC's order already. */
  int ordered(Code code, int chain) { return direct(code, "ordered", new Open() { @Override long of(Terms t, long a, long b) { int[] f = linked(t, a); return many(f.length) ? Terms.NO : t.word(t.tuple(Terms.SET, f, f.length)); } }, chain, code.constant(0)); }
  /** The same for `SelectSeq`, which has the same limit in TLC. */
  int tuple(Code code, int chain) { return direct(code, "tuple", new Open() { @Override long of(Terms t, long a, long b) { int[] f = linked(t, a); return many(f.length) ? Terms.NO : twice(t, t.word(t.tuple(Terms.TUPLE, f, f.length)), () -> terms.of(new TupleValue(chain(a)))); } }, chain, code.constant(0)); }
  /** The function with a domain that is listed, and with the values in a chain, in the order of the domain. */
  int function(Code code, int domain, int chain) { return direct(code, "function", new Open() { @Override long of(Terms t, long a, long b) {
    int d = Terms.form(a), k = t.kind(d); int[] v = linked(t, b); if (k != Terms.RANGE && k != Terms.SET || t.count(d) != v.length) return Terms.NO;
    return twice(t, t.word(t.over(k == Terms.RANGE ? Terms.INTERVAL : Terms.FUNCTION, d, v)), () -> { Value x = terms.value(a); Value[] l = chain(b); return terms.of(whole(x instanceof IntervalValue ? new FcnRcdValue((IntervalValue) x, l) : new FcnRcdValue(((SetEnumValue) x).elems.toArray(), l, true))); }); } }, domain, chain); }

  // ---------------------------------------------------------------- recall

  /** The names that an expression needs, for one question. States: 0 is the one that it stands in, 1 the next one. */
  private final class Reader {
    final Compiler comp; final Words k; final V[][] states, own; final Part[][] read;
    /** Each name with what stands for the names in it, for each way to look at it: in this state, in the next one, or in both. A name in it can have a value already, and that is only the one for this state. */
    private final Map<Integer, Map<Compiler.Lazy, Compiler.Lazy>> lazies = new HashMap<>();
    Reader(Words k, V[] s0, V[] s1) { this.comp = k.comp; this.k = k; states = new V[][] {s0, s1}; int n = TLCState.Empty.getVars().length; read = new Part[][] {new Part[n], new Part[n]}; own = new V[][] {new V[n], s1 == null ? null : new V[n]}; }
    private void variable(int state, SymbolNode n) {
      int i = n.getName().getVarLoc(); V[] s = states[state]; if (i < 0) throw new Code.Ask("a variable that is not known"); if (looked(state) && s[i] == null) throw new Code.Ask("a variable without a value");
      if (read[state][i] != null) return; if (s == null || s[i] == null) { k.key.append('u').append(state).append(',').append(i).append(' '); return; } // TLC fails if it gets there
      k.key.append('v').append(state).append(',').append(i).append('='); read[state][i] = k.part(s[i]); own[state][i] = k.own(s[i]);
    }
    /**
     * Whether this is the next state that an ENABLED around this looks for; under a prime it stands in the first place. A variable of an instance is one of its own there under a prime, whatever the instance puts in its place, and TLC's evaluator only knows that if it comes from an ENABLED itself. Without a prime it is what the instance puts in.
     *
     * The rule is the one of blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: inside of ENABLED an expression is remembered unless it, a definition that it uses, or a name in it reads such a variable under a prime (docs/engine.md, "`ENABLED` in an instance").
     */
    private boolean looked(int state) { return states[state] != null && states[state].length > read[state].length; }
    /** `at`: in which states it is looked at. */
    Names names(Compiler.Uses u, Compiler.Scope c, int at) {
      enables |= u.enables; Names n = names(comp.needs(u, c), at);
      // TLC may work any of them out while it answers, and then it may keep a function in it without a list. With an ENABLED somewhere in the question it may do that once more.
      if (!dry) for (Map<Compiler.Lazy, Later> m : later.values()) for (Compiler.Lazy z : m.keySet()) if (enables) comp.passed(z); else comp.touched(z, states[0], states[1]);
      return n;
    }
    private Names names(Compiler.Needs u, int at) {
      enables |= u.enables;
      for (int i = 0; i < u.vars.length; i++) { int m = Compiler.in(at, u.in[i]); if ((m & Compiler.NOW) != 0) variable(0, u.vars[i]); if ((m & Compiler.THEN) != 0) variable(1, u.vars[i]); }
      SymbolNode[] name = new SymbolNode[u.bound.length]; Object[] what = new Object[name.length], mine = new Object[name.length];
      for (int i = 0; i < name.length; i++) { Compiler.Scope s = u.bound[i]; name[i] = s.name; int m = Compiler.in(at, u.at[i]); if (s.name.getKind() == ASTConstants.VariableDeclKind && ((m & Compiler.NOW) != 0 && looked(0) || (m & Compiler.THEN) != 0 && looked(1))) throw new Code.Ask("a variable of an instance in the next state, inside of ENABLED"); k.key.append('n').append(number(s.name)).append('='); what[i] = value(s.value, Compiler.in(at, u.at[i])); mine[i] = same; }
      Compiler.Scope t = Compiler.Scope.Empty; for (int i = name.length - 1; i >= 0; i--) t = t.cons(name[i], mine[i]); boolean[] own = new boolean[name.length]; for (int i = 0; i < own.length; i++) own[i] = name[i] == ToolGlobals.EXCEPT_AT || let(u.bound[i]); return new Names(name, what, t, own);
    }
    /** Whether a name was defined in a LET: it stands for its own text. */
    private boolean let(Compiler.Scope s) { return s.name instanceof OpDefNode && s.value instanceof Compiler.Lazy && ((Compiler.Lazy) s.value).expr == ((OpDefNode) s.name).getBody(); }
    /** What the last call of `value` stands for in the compiler. */
    private Object same;
    private Part part(V v) { Part p = k.part(v); same = k.own(v); return p; }
    private Object value(Object v, int at) {
      if (values != null && at == Compiler.NOW) { V x = values.get(v); if (x != null) return part(x); }
      if (v instanceof Compiler.Lazy && !dry) comp.use((Compiler.Lazy) v, false);
      // TLC works a name out once more for an ENABLED, and remembers what it finds then: so the value that it has here does not count for the second place where it stands.
      boolean twice = v instanceof Compiler.Lazy && twice((Compiler.Lazy) v);
      if (v instanceof Compiler.Lazy && at == Compiler.NOW && !(enables && (twice || comp.again((Compiler.Lazy) v)))) { V x = comp.have((Compiler.Lazy) v, states[0], states[1]); if (x != null) return part(x); if (comp.doubt((Compiler.Lazy) v, states[0], states[1])) throw new Code.Ask("a function that TLC may keep without its values"); }
      if (k.key.length() > 20000) throw new Code.Ask("a question that is too long");
      if (v instanceof Compiler.Lazy) { Compiler.Lazy z = (Compiler.Lazy) v; Later one = later.computeIfAbsent(at, x -> new IdentityHashMap<>()).get(z); if (one != null) { k.key.append('^').append(one.number).append(' '); same = one.own; return one; } enables |= comp.uses(z.expr).enables; k.key.append('e').append(number(z.expr)).append('('); if (++depth > 60) throw new Code.Ask("arguments inside of arguments"); try { boolean sure = comp.surely(z, states[0], states[1]), other = comp.unsure(z, states[0], states[1], twice); k.key.append(sure ? "kept" : ""); if (other) { boolean in = comp.inside(); k.key.append(in ? "unsure in " : "unsure "); unsure |= !in; } if (z.fresh) k.key.append("anew "); if (other && (finite || comp.odd(z))) throw new Code.Ask("a function that TLC may keep without its values"); Later l = new Later(z.expr, this, sure, z.fresh); l.names = names(comp.needs(z), at); k.key.append(')'); Map<Compiler.Lazy, Compiler.Lazy> have = lazies.computeIfAbsent(at, x -> new IdentityHashMap<>()); Compiler.Lazy y = have.get(z); if (y == null) { y = new Compiler.Lazy(z.expr, l.names.scope, false); y.kept = z.kept; y.fresh = z.fresh; y.always = sure; have.put(z, y); } l.own = y; later.get(at).put(z, l); same = y; return l; } finally { depth--; } }
      if (v instanceof V) return part(comp.sorted((V) v));
      if (v instanceof OpValue && (!QuietTool.pure(v) || QuietTool.made(v))) throw new Code.Ask("an operator in Java", true);
      k.key.append('d').append(number(v)).append(' '); same = v; return v;
    }
    /** Whether a name stands in the question already, for some way to look at it. */ private boolean twice(Compiler.Lazy z) { for (Map<Compiler.Lazy, Later> m : later.values()) if (m.containsKey(z)) return true; return false; }
    /** Those that are there already, for each way to look at them. */ private final Map<Integer, Map<Compiler.Lazy, Later>> later = new HashMap<>(); private int laters;
    private int depth; /** Whether somebody only wants to know what it reads. */ boolean dry; /** Whether nobody knows if TLC has kept some function in it without a list. */ boolean unsure; private boolean enables;
  }
  private Part[] given(Words k, V[] v) { if (v == null) return null; k.key.append("given "); return k.parts(v); }
  /** The registers that one question for all of an expression would read; null if there can't be one, or if nobody knows how TLC has a function in it. */
  int[] reads(Compiler comp, OpApplNode e, Compiler.Scope c, V[] s0, V[] s1) {
    Words k = new Words(comp); Reader r = new Reader(k, s0, s1); r.dry = true; try { comp.domains(e); r.names(comp.uses(e), c, Compiler.NOW); } catch (Code.Ask x) { return null; } return r.unsure ? null : k.regs.stream().filter(x -> comp.code.known(x) == null).mapToInt(x -> x).toArray();
  }
  /** The set as TLC has it, for whoever goes through it. If it has very many members, TLC makes them one by one, and the first ones may decide: then nobody lists them all. */
  private static final Does MEMBERS = v -> { if (many(v[0])) throw no("a large set of which few members may be needed"); return v[0]; };
  /** What TLC's evaluator makes of an expression: a question whose words are all that it reads. `nodes`: parts of it that have the values `given` already. */
  int recall(Compiler comp, OpApplNode e, Compiler.Scope c, V[] s0, V[] s1, int want, int control, SemanticNode[] nodes, V[] given) {
    comp.domains(e);
    Words k = new Words(comp); k.works = true; k.key.append("recall").append(want).append(control == EvalControl.Clear ? "" : "keep").append(' ').append(number(e)).append(comp.inside() ? " in " : " "); boolean test = comp.test; Part[] g = given(k, given); Reader r = new Reader(k, s0, s1); Names n = r.names(comp.uses(e, nodes), c, Compiler.NOW);
    // The words of a set or an interval have places also where they are known, see `must`. Code for the question counts on their values, so with other values there it is another question.
    for (int i = 0; i < k.regs.size(); i++) { Long x = comp.code.known(k.regs.get(i)); if (x != null) k.key.append(i).append('=').append(x).append(' '); }
    later = constant(comp, k); try { return ask(comp, k, () -> {
      Work x = new Work(new Part[] {new Plan(e, n, r, Integer.MAX_VALUE, control, nodes, g)}, k.regs.size(), want, want == LIST ? MEMBERS : v -> v[0], null); x.members = k.only; if ((want == ANY || want == INT || want == BOOL) && k.alone) { V[] l = given == null ? null : k.own(given); if (k.alone) x.write = () -> { boolean o = comp.test; comp.test = test; try { comp.result(comp.alone(e, n.scope, r.own[0], r.own[1], want, control, l)); } finally { comp.test = o; } }; x.fixed = k.fixed; if (VALUES > 0 && k.alone && nodes == null && control == EvalControl.Clear) x.valued = () -> { boolean o = comp.test; comp.test = test; try { comp.result(comp.valued(e, n.scope, r.own[0], r.own[1], want, k.regs.size())); } finally { comp.test = o; } }; } return x;
    }, want); } finally { later = false; }
  }
  /** `-Dstla.compile.values=N`, for tests: 0 for no such question; 2 for them wherever there can be one, whether the expression could have code of its own or not, and also if they don't pay. */ static final int VALUES = Integer.getInteger("stla.compile.values", 1);
  /** What some names stand for, while a question about these values is put together; and that question. */ private Map<Object, V> values; private Work inner;
  /** The same question about these values. The answer is a register, or -1 if it reads all that the question around it is about, which are the registers up to `n`: then it comes up as often. */
  int recall(Compiler comp, OpApplNode e, Compiler.Scope c, V[] s0, V[] s1, int want, Map<Object, V> known, int n) {
    values = known; try {
      int[] k = reads(comp, e, c, s0, s1); if (k == null) throw no("a question that can't be put together"); int m = 0; for (int r : k) if (r <= n) m++; return m == n ? -1 : recall(comp, e, c, s0, s1, want, EvalControl.Clear, null, null);
    } finally { values = null; }
  }
  /** Values of all names of an expression together, for `each`. */ static final int WORKED = 256;
  /** One value for each of the values that the names of an expression can have together, null where TLC's evaluator fails; and the number of the present ones. */
  static final class Each { final Value[] all; int at; Each(int n) { all = new Value[n]; } }
  /**
   * The value of an expression whose names have only a few values together: TLC's evaluator works it out for each of them, and the code looks the result up. The names have to be there already. Asks if they can have too many values.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `by_values` and `count_values`, from src/code.blood.
   */
  Each each(Compiler comp, OpApplNode e, Compiler.Scope c, V[] s0, V[] s1, int control) {
    Words k = new Words(comp); Reader r = new Reader(k, s0, s1); Names n = r.names(comp.uses(e), c, Compiler.NOW); int m = k.regs.size(), all = 1; long[][] can = new long[m][]; Code code = comp.code;
    for (int i = 0; i < m; i++) { Long x = code.known(k.regs.get(i)); can[i] = x != null ? new long[] {x, 1} : k.can.get(k.regs.get(i)); if (can[i] == null || can[i][1] * all > WORKED) throw new Code.Ask("names with many values"); all *= (int) can[i][1]; }
    Each a = new Each(all); int at = code.constant(0); for (int i = 0; i < m; i++) if (can[i][1] > 1) at = code.op(Code.ADD, code.op(Code.MUL, at, code.constant(can[i][1])), code.op(Code.SUB, k.regs.get(i), code.constant(can[i][0]))); a.at = at;
    for (int j = 0; j < all; j++) {
      long[] w = new long[m]; int left = j; for (int i = m - 1; i >= 0; i--) { w[i] = can[i][0] + left % can[i][1]; left /= can[i][1]; } if (comp.steps <= 0) throw new Code.Ask("a value that takes long"); int steps = Math.min(Compiler.STEPS, comp.may());
      try { a.all[j] = new Plan(e, n, r, steps, control, null, null).make(w); }
      catch (QuietTool.NewString x) { quiet.filled(); throw new Code.Ask("a new string"); }
      catch (QuietTool.Stop x) { quiet.filled(); if (quiet.left() < 0) { comp.steps -= steps; throw new Code.Ask("a value that takes long"); } }
      catch (Code.Ask x) { if (x.never) { quiet.filled(); throw x; } } catch (Terms.Full | IllegalStateException x) { quiet.filled(); throw x; } catch (RuntimeException | StackOverflowError x) { Run.mine(x); }
      if (quiet.filled()) throw new Code.Ask("a constant that TLC lists now", true); comp.steps -= Math.max(1000, steps - quiet.left()); quiet.allow(steps); if (a.all[j] != null && (a.all[j] = sorted(a.all[j])) == null) throw new Code.Ask("a value that is not listed");
    }
    return a;
  }
  /** The value of an expression that reads nothing that is only known later, in TLC's form; null if it does, or if that takes too long. */
  Value constant(Compiler comp, SemanticNode e, Compiler.Scope c, V[] s0, V[] s1, int steps, int control) {
    comp.domains(e);
    if (!comp.fixed(e, c, s0, s1)) return null;
    Words k = new Words(comp); k.key.append(control).append(',').append(number(e)).append(' '); Reader r = new Reader(k, s0, s1); Names n = r.names(comp.uses(e), c, Compiler.NOW); if (!constant(comp, k)) return null;
    for (int x : k.regs) k.key.append(' ').append(comp.code.known(x)); String s = k.key.toString(); Value v = constants.get(s); if (v != null) return v; String bad = failed.get(s); if (bad != null) throw new Failed(bad); int may = Math.min(steps, comp.may()); if (may <= 0) return null; Integer had = late.get(s); if (had != null && may <= had) return null;
    long[] w = new long[k.regs.size()]; for (int i = 0; i < w.length; i++) w[i] = comp.code.known(k.regs.get(i));
    try { v = new Plan(e, n, r, may, control, null, null).make(w); }
    catch (QuietTool.NewString x) { quiet.filled(); return null; } // it is asked for when the code runs
    catch (QuietTool.Stop x) { quiet.filled(); if (quiet.left() >= 0) { failed.put(s, "" + x.getMessage()); throw x; } comp.steps -= may; late.put(s, may); return null; }
    catch (Code.Ask | Terms.Full | IllegalStateException x) { quiet.filled(); throw x; } catch (RuntimeException | StackOverflowError x) { quiet.filled(); failed.put(s, "" + x.getMessage()); throw x; }
    if (quiet.filled()) throw new Code.Ask("a constant that TLC lists now", true);
    comp.steps -= Math.max(1000, may - quiet.left()); quiet.allow(steps); constants.put(s, v); if (settle(v) | !Compiler.plain(v)) { Plan again = new Plan(e, n, r, Integer.MAX_VALUE, control, null, null); anew(v, () -> again.make(w)); } return v;
  }
  /** Constants that took more steps than they may, with that number: with no more than that nobody tries them again. */ private final Map<String, Integer> late = new HashMap<>();
  /** The same for the parts of it: the code can go on with one of them alone. */
  private void anew(Value v, java.util.function.Supplier<Value> s) {
    if (Compiler.plain(v) || renew.putIfAbsent(v, s) != null) return; Value[] l = tlc2.value.impl.Filled.parts(v);
    for (int i = 0; i < l.length; i++) { int j = i; anew(l[i], () -> tlc2.value.impl.Filled.parts(s.get())[j]); }
  }
  /**
   * How to make a constant again that has something in it which TLC has not listed or not sorted. TLC works it out each time, and whoever looks at it can list it: so nobody may get the one that is kept here. With a list, an empty filter says that a
   * string is not in it, where TLC fails, because it compares the string with the members of the set below. What belongs to a name of the specification is the same object each time, here too.
   */
  private final Map<Value, java.util.function.Supplier<Value>> renew = new IdentityHashMap<>();
  /** Sorts what is in a new value, wherever that loses nothing (see `hides`): then nobody can notice it. Answers whether there is something else in it. */
  private static boolean settle(Value v) {
    if (v instanceof SetEnumValue) {
      SetEnumValue s = (SetEnumValue) v; Value[] l = s.elems.toArray(); boolean r = settle(l); if (r || s.isNormalized()) return r;
      // To sort them, TLC lists the members, too, and that can be noticed.
      if (l.length > 1) { for (Value x : l) if (!Compiler.plain(x)) return true; try { if (hides(l, (SetEnumValue) new SetEnumValue(l, false).normalize())) return true; } catch (RuntimeException e) { return true; } }
      s.normalize(); return false;
    }
    if (v instanceof TupleValue) return settle(((TupleValue) v).elems);
    if (v instanceof RecordValue) { boolean r = settle(((RecordValue) v).values); if (!v.isNormalized()) v.normalize(); return r; }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; if (settle(f.values) | f.domain != null && settle(f.domain)) return true; if (v.isNormalized()) return false; for (Value x : f.domain) if (!Compiler.plain(x)) return true; try { v.normalize(); } catch (RuntimeException e) { return true; } return false; }
    if (v instanceof SubsetValue) return settle(((SubsetValue) v).set);
    if (v instanceof UnionValue) return settle(((UnionValue) v).set);
    if (v instanceof SetCupValue) return settle(((SetCupValue) v).set1) | settle(((SetCupValue) v).set2);
    if (v instanceof SetCapValue) return settle(((SetCapValue) v).set1) | settle(((SetCapValue) v).set2);
    if (v instanceof SetDiffValue) return settle(((SetDiffValue) v).set1) | settle(((SetDiffValue) v).set2);
    if (v instanceof SetOfFcnsValue) return settle(((SetOfFcnsValue) v).domain) | settle(((SetOfFcnsValue) v).range);
    if (v instanceof SetOfRcdsValue) return settle(((SetOfRcdsValue) v).values);
    if (v instanceof SetOfTuplesValue) return settle(((SetOfTuplesValue) v).sets);
    return v instanceof SetPredValue && settle(((SetPredValue) v).inVal);
  }
  private static boolean settle(Value[] l) { boolean r = false; for (Value v : l) r |= settle(v); return r; }
  /** Whether there is something in a value that is not sorted. */
  static boolean loose(Value v) {
    if (v instanceof SetEnumValue) return !v.isNormalized() || loose(((SetEnumValue) v).elems.toArray());
    if (v instanceof TupleValue) return loose(((TupleValue) v).elems);
    if (v instanceof RecordValue) return !v.isNormalized() || loose(((RecordValue) v).values);
    if (v instanceof FcnRcdValue) return !v.isNormalized() || loose(((FcnRcdValue) v).values) || ((FcnRcdValue) v).domain != null && loose(((FcnRcdValue) v).domain);
    if (v instanceof SubsetValue) return loose(((SubsetValue) v).set);
    if (v instanceof UnionValue) return loose(((UnionValue) v).set);
    if (v instanceof SetCupValue) return loose(((SetCupValue) v).set1) || loose(((SetCupValue) v).set2);
    if (v instanceof SetCapValue) return loose(((SetCapValue) v).set1) || loose(((SetCapValue) v).set2);
    if (v instanceof SetDiffValue) return loose(((SetDiffValue) v).set1) || loose(((SetDiffValue) v).set2);
    if (v instanceof SetOfFcnsValue) return loose(((SetOfFcnsValue) v).domain) || loose(((SetOfFcnsValue) v).range);
    if (v instanceof SetOfRcdsValue) return loose(((SetOfRcdsValue) v).values);
    if (v instanceof SetOfTuplesValue) return loose(((SetOfTuplesValue) v).sets);
    if (v instanceof FcnLambdaValue) return loose(((FcnLambdaValue) v).fcnRcd != null ? ((FcnLambdaValue) v).fcnRcd : ((FcnLambdaValue) v).getDomain());
    return v instanceof SetPredValue && loose(((SetPredValue) v).inVal);
  }
  private static boolean loose(Value[] l) { for (Value v : l) if (loose(v)) return true; return false; }
  private final Map<String, Value> constants = new HashMap<>();
  /** What TLC said where there is no value: the same parts come again and again, and a new error takes long. */
  private final Map<String, String> failed = new HashMap<>(); private static final class Failed extends RuntimeException { Failed(String s) { super(s, null, false, false); } }
  // ---------------------------------------------------------------- lists

  private static Code.Ask no(String why) { return new Code.Ask(why); }
  private static final int SETS = 1, FUNCTIONS = 2;
  private static int sort(Value v) { return v instanceof SetEnumValue || v instanceof IntervalValue ? SETS : v instanceof TupleValue || v instanceof RecordValue || v instanceof FcnRcdValue ? FUNCTIONS : 0; }
  /** Whether TLC can compare two listed values, and all that is in them, in any order without an error. `strict`: and one stands for the other when it is compared with something else: model values
   *  can be compared with everything, but nothing else can. */
  static boolean alike(Value a, Value b) { return alike(a, b, true); }
  private static boolean alike(Value a, Value b, boolean strict) { return same(new Value[] {a, b}, strict); }
  /**
   * What some values have in common, as far as it says whether TLC can compare each two of them. They are taken one after the other, so it takes as long as to read each of them once: to look at all pairs, and at all pairs of what is in them, takes far too long for sets of sets.
   * Two tuples are only compared as far as both go, and two records where both have a field, so each place and each field has its own. And two functions of any kind are only compared if they have equally many arguments: without `strict`, there is one of these
   * for each number of them.
   */
  static final class Common {
    private static final int NOTHING = 0, NUMBER = 1, STRING = 2, TRUTH = 3, SET = 4, TUPLE = 5, FUNCTION = 6, RECORD = 7;
    private final boolean strict; private int kind; /** Whether there is a model value among them; an interval that is too long to list; a set with a list; a function on numbers that has no list of them. */ private boolean model, wide, listed, numbers; /** The type of the model values that have one. */ private int type;
    /** The members of sets, or what functions give; the arguments of functions. */ private Common of, from; private List<Common> places; private List<TupleValue> tuples; private Map<Integer, Common> fields, sizes; /** Whether all functions here have equally many arguments. */ private boolean one;
    Common(boolean strict) { this.strict = strict; }
    /** False if TLC can't compare it with all that came before. */
    boolean add(Value v) {
      if (v instanceof ModelValue) { int t = ((ModelValue) v).type; if (strict) { if (kind != NOTHING || model && t != type) return false; type = t; model = true; return true; } if (t == 0) { model = true; return true; } if (kind != NOTHING || type != 0 && type != t) return false; type = t; return true; } if (strict && model || type != 0) return false;
      int k = v instanceof IntValue ? NUMBER : v instanceof StringValue ? STRING : v instanceof BoolValue ? TRUTH : sort(v) == SETS ? SET : v instanceof TupleValue ? TUPLE : v instanceof FcnRcdValue ? FUNCTION : v instanceof RecordValue ? RECORD : NOTHING; if (k == NOTHING) return false;
      if (!strict && !one && k >= TUPLE) {
        if (kind != NOTHING && kind != FUNCTION) return false; kind = FUNCTION; int n = v instanceof TupleValue ? ((TupleValue) v).elems.length : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values.length : ((RecordValue) v).values.length; if (n == 0) return true;
        if (sizes == null) sizes = new HashMap<>(); Common c = sizes.get(n); if (c == null) { sizes.put(n, c = new Common(false)); c.one = true; } return c.add(v);
      }
      if (kind == NOTHING) { kind = k; if (k == SET || k == FUNCTION) of = new Common(strict); if (k == FUNCTION) from = new Common(strict); if (k == TUPLE) { places = new ArrayList<>(); tuples = new ArrayList<>(); } if (k == RECORD) fields = new HashMap<>(); }
      else if (kind == TUPLE && k == FUNCTION) { kind = FUNCTION; of = new Common(strict); from = new Common(strict); for (TupleValue t : tuples) if (!tuple(t)) return false; }
      else if (kind != k && !(kind == FUNCTION && k == TUPLE)) return false;
      switch (kind) {
        case SET: if (v instanceof IntervalValue) { wide |= Shape.long_(v); IntervalValue i = (IntervalValue) v; return !(wide && listed) && (i.low > i.high || of.add(IntValue.gen(i.low))); } listed = true; return !wide && !Shape.long_(v) && of.all(((SetEnumValue) v).elems.toArray());
        case TUPLE: { TupleValue t = (TupleValue) v; tuples.add(t); for (int i = 0; i < t.elems.length; i++) { if (i == places.size()) places.add(new Common(strict)); if (!places.get(i).add(t.elems[i])) return false; } return true; }
        case FUNCTION: { if (v instanceof TupleValue) return tuple((TupleValue) v); FcnRcdValue f = (FcnRcdValue) v; if (f.domain == null) numbers = true; else if (!from.all(f.domain)) return false; return numbers() && of.all(f.values); }
        case RECORD: { RecordValue r = (RecordValue) v; for (int i = 0; i < r.names.length; i++) if (!fields.computeIfAbsent(r.names[i].getTok(), n -> new Common(strict)).add(r.values[i])) return false; return true; }
        default: return true;
      }
    }
    private boolean tuple(TupleValue t) { numbers = true; return numbers() && of.all(t.elems); }
    private boolean numbers() { return !numbers || !from.model && from.type == 0 && (from.kind == NOTHING || from.kind == NUMBER); }
    boolean all(Value[] l) { for (Value v : l) if (!add(v)) return false; return l.length <= 1 << 10 || kind <= TRUTH; }
  }
  static boolean same(Value[] l) { return same(l, true); }
  /** The same, but a model value can be among others. */
  static boolean near(Value[] l) { return same(l, false); }
  private static boolean same(Value[] l, boolean strict) { return new Common(strict).all(l); }
  /** The same for the first `n` of them, however many there are. */
  static boolean near(Value[] l, int n) { Common c = new Common(false); for (int i = 0; i < n; i++) if (!c.add(l[i])) return false; return true; }

  /** The members of a set; of an interval only the lowest, since all of them are numbers. */
  private static Value[] members(Value v) { return v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : ((IntervalValue) v).low > ((IntervalValue) v).high ? new Value[0] : new Value[] {IntValue.gen(((IntervalValue) v).low)}; }
  private static Value[] values(Value v) { return v instanceof TupleValue ? ((TupleValue) v).elems : ((FcnRcdValue) v).values; }
  /** Null: numbers. */
  private static Value[] arguments(Value v) { return v instanceof FcnRcdValue ? ((FcnRcdValue) v).domain : null; }
  static boolean numbers(Value[] l) { for (Value v : l) if (!(v instanceof IntValue)) return false; return true; }
  /** Whether TLC can compare a value with everything that a set may have as a member. Only what the set is made of counts, and nobody lists it for that. */
  static boolean meets(Value s, Value x) {
    if (x instanceof ModelValue && ((ModelValue) x).type == 0) return true; if (s instanceof IntervalValue) return x instanceof IntValue || ((IntervalValue) s).low > ((IntervalValue) s).high;
    if (s instanceof SetEnumValue) { boolean simple = sort(x) == 0; ValueVec l = ((SetEnumValue) s).elems; for (int i = 0; i < l.size(); i++) { Value y = l.elementAt(i); if (simple ? x instanceof ModelValue || y instanceof ModelValue ? !Shape.meets(Shape.atom(x), Shape.atom(y)) : y.getClass() != x.getClass() : !alike(y, x, false)) return false; } return true; }
    if (s instanceof UserValue) { Object u = ((UserValue) s).userObj; return x instanceof IntValue && (u instanceof tlc2.module.Naturals || u instanceof tlc2.module.Integers) || x instanceof StringValue && u instanceof tlc2.module.Strings; }
    if (s instanceof SetPredValue) return meets(((SetPredValue) s).inVal, x); if (s instanceof SetDiffValue) return meets(((SetDiffValue) s).set1, x);
    if (s instanceof SetCupValue) return meets(((SetCupValue) s).set1, x) && meets(((SetCupValue) s).set2, x); 
    // The members of S \cap T are those of S, as they are written there: an equal one in T can have {0, 1, 2} as its domain and not 0..2, and TLC compares that in another way.
    if (s instanceof SetCapValue) return meets(((SetCapValue) s).set1 instanceof Enumerable ? ((SetCapValue) s).set1 : ((SetCapValue) s).set2, x);
    if (s instanceof SubsetValue) { if (sort(x) != SETS || Shape.long_(x)) return false; // TLC lists an interval before it compares it with a set
      for (Value y : members(x)) if (!meets(((SubsetValue) s).set, y)) return false; return true; }
    if (s instanceof UnionValue) { Value t = ((UnionValue) s).set; if (t instanceof SubsetValue) return meets(((SubsetValue) t).set, x); if (!(t instanceof SetEnumValue)) return false; ValueVec l = ((SetEnumValue) t).elems; for (int i = 0; i < l.size(); i++) if (!meets(l.elementAt(i), x)) return false; return true; }
    if (s instanceof SetOfRcdsValue) { SetOfRcdsValue r = (SetOfRcdsValue) s; if (!(x instanceof RecordValue)) return false; RecordValue y = (RecordValue) x; for (int i = 0; i < r.names.length; i++) for (int j = 0; j < y.names.length; j++) if (r.names[i].equals(y.names[j]) && !meets(r.values[i], y.values[j])) return false; return true; }
    if (s instanceof SetOfTuplesValue) { Value[] l = ((SetOfTuplesValue) s).sets; if (!(x instanceof TupleValue)) return false; Value[] y = ((TupleValue) x).elems; for (int i = 0; i < l.length && i < y.length; i++) if (!meets(l[i], y[i])) return false; return true; } // it can stand for a shorter one, too
    if (!(s instanceof SetOfFcnsValue) || !(x instanceof TupleValue || x instanceof FcnRcdValue)) return false; SetOfFcnsValue f = (SetOfFcnsValue) s;
    // Where one of two functions has an interval as its domain, TLC takes nothing but numbers for the arguments of the other one, not even a model value.
    Value[] a = arguments(x); if (a == null) { if (values(x).length > 0 && !numbers(f.domain)) return false; } else if (f.domain instanceof IntervalValue) { if (!numbers(a)) return false; } else for (Value y : a) if (!meets(f.domain, y)) return false; for (Value y : values(x)) if (!meets(f.range, y)) return false; return true;
  }
  /** Whether there are only numbers in a set. */
  private static boolean numbers(Value s) {
    if (s instanceof IntervalValue) return true; if (s instanceof SetEnumValue) return numbers(((SetEnumValue) s).elems.toArray()); if (s instanceof SetPredValue) return numbers(((SetPredValue) s).inVal); if (s instanceof SetDiffValue) return numbers(((SetDiffValue) s).set1);
    if (s instanceof SetCupValue) return numbers(((SetCupValue) s).set1) && numbers(((SetCupValue) s).set2); return s instanceof SetCapValue && (numbers(((SetCapValue) s).set1) || numbers(((SetCapValue) s).set2));
  }
  /** Whether a set has no end, so that TLC never makes a list of it. If one part of a product is empty, there is a list, whatever the others are. */
  static boolean endless(Value s) {
    if (s instanceof UserValue) return true; if (s instanceof SetPredValue) return endless(((SetPredValue) s).inVal); if (s instanceof SubsetValue) return endless(((SubsetValue) s).set);
    if (s instanceof SetOfFcnsValue) return endless(((SetOfFcnsValue) s).range) && full(((SetOfFcnsValue) s).domain); if (s instanceof SetOfRcdsValue) return endless(((SetOfRcdsValue) s).values); return s instanceof SetOfTuplesValue && endless(((SetOfTuplesValue) s).sets);
  }
  private static boolean endless(Value[] l) { boolean r = false; for (Value v : l) { if (!full(v)) return false; r |= endless(v); } return r; }
  /** Whether a set certainly has a member. */
  private static boolean full(Value s) { return s instanceof UserValue || s instanceof SubsetValue || s instanceof SetEnumValue && ((SetEnumValue) s).elems.size() > 0 || s instanceof IntervalValue && ((IntervalValue) s).low <= ((IntervalValue) s).high; }
  /** Whether there is a filter in it that belongs to TLC and not to the evaluator here: TLC can list its members at any time. */
  private static boolean foreign(Value v) {
    if (v instanceof SetPredValue) return !(((SetPredValue) v).tool instanceof QuietTool) || foreign(((SetPredValue) v).inVal); if (Compiler.plain(v)) return false;
    if (v instanceof SubsetValue) return foreign(((SubsetValue) v).set); if (v instanceof UnionValue) return foreign(((UnionValue) v).set); if (v instanceof SetCupValue) return foreign(((SetCupValue) v).set1) || foreign(((SetCupValue) v).set2);
    if (v instanceof SetCapValue) return foreign(((SetCapValue) v).set1) || foreign(((SetCapValue) v).set2); if (v instanceof SetDiffValue) return foreign(((SetDiffValue) v).set1) || foreign(((SetDiffValue) v).set2);
    if (v instanceof SetOfFcnsValue) return foreign(((SetOfFcnsValue) v).domain) || foreign(((SetOfFcnsValue) v).range); if (v instanceof SetOfRcdsValue) return foreign(((SetOfRcdsValue) v).values); if (v instanceof SetOfTuplesValue) return foreign(((SetOfTuplesValue) v).sets);
    if (v instanceof TupleValue) return foreign(((TupleValue) v).elems); if (v instanceof RecordValue) return foreign(((RecordValue) v).values); if (v instanceof FcnRcdValue) return foreign(((FcnRcdValue) v).values); return v instanceof SetEnumValue && foreign(((SetEnumValue) v).elems.toArray());
  }
  private static boolean foreign(Value[] l) { for (Value v : l) if (foreign(v)) return true; return false; }

  /** The same value sorted, as it will be as soon as somebody compares it or stores it. It asks where a part of it is not listed: TLC keeps it like that, and it can fail or show itself in another way. */
  Value whole(Value v) { return whole(v, terms); }
  private static Value whole(Value v, Terms t) { Value w = sorted(v, t); if (w == null) throw no("a value that TLC does not list: " + v.getClass().getSimpleName()); return w; }
  /** The same, or null. */
  static Value sorted(Value v) { return sorted(v, null); }
  /** `t`: the sets of states may be in it, as they are. */
  private static Value sorted(Value v, Terms t) {
    if (Compiler.plain(v) || t != null && t.own(v)) return v;
    if (v instanceof TupleValue) { Value[] l = sorted(((TupleValue) v).elems, t); return l == null ? null : new TupleValue(l); }
    if (v instanceof RecordValue) { RecordValue r = ((RecordValue) v).snapshot(); Value[] l = sorted(r.values, t); return l == null ? null : new RecordValue(r.names.clone(), l, r.isNormalized()).normalize(); }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = ((FcnRcdValue) v).snapshot(); Value[] l = sorted(f.values, t); if (l == null) return null; if (f.intv != null) return new FcnRcdValue(f.intv, l); Value[] d = sorted(f.domain, t); return d == null ? null : new FcnRcdValue(d, l, false).normalize(); }
    if (v instanceof SetEnumValue) { Value[] l = sorted(((SetEnumValue) v).elems.toArray(), t); if (l == null) return null; SetEnumValue s = (SetEnumValue) new SetEnumValue(l, false).normalize(); return hides(l, s) ? null : s; }
    return null;
  }
  /**
   * TLC sorts a set only when it needs its members in order. Until then it has all that was written, equal members too, and UNION looks at each of them: `UNION {{1}, 1..1}` stays as it was written, because one of the two
   * is an interval, and what is in it twice counts twice. A set with a number is sorted. So there is none for a set that loses something by that which was written in another way than the member that stays.
   */
  static boolean hides(Value[] l, SetEnumValue s) {
    int n = s.elems.size(); if (n == l.length) return false; if (many(2L * l.length)) return true; // see `Compiler.reduce`
    for (Value x : l) { if (x instanceof IntValue || x instanceof StringValue || x instanceof ModelValue || x instanceof BoolValue) continue; int lo = 0, hi = n - 1; while (lo < hi) { int i = lo + hi >>> 1; if (s.elems.elementAt(i).compareTo(x) < 0) lo = i + 1; else hi = i; } if (!written(x, s.elems.elementAt(lo))) return true; }
    return false;
  }
  /**
   * Whether a set in a value loses a member when somebody sorts it, because an equal one was written in another way: see `hides`. TLC sorts a value of a state only for the fingerprint. Constraints look at the state before that, so do invariants if it is outside of the constraints, and
   * so does the rest of the action. All of them still find both members, and TLC can fail for one of the two and not for the other one. So whoever sorts a value before it has a number has to ask here first.
   */
  static boolean loses(Value v) { return loses(v, null); }
  /** `t`: each of the sets of its states is looked at once. */
  static boolean loses(Value v, Terms t) { if (t == null || !t.own(v)) return loses1(v, t); Boolean r = t.lost.get(v); if (r == null) t.lost.put(v, r = loses1(v, t)); return r; }
  private static boolean loses1(Value v, Terms t) {
    if (Compiler.plain(v)) return false; if (v instanceof SetEnumValue) { Value[] l = ((SetEnumValue) v).elems.toArray(); return loses(l, t) || !v.isNormalized() && hides(l, (SetEnumValue) new SetEnumValue(l.clone(), false).normalize()); }
    if (v instanceof TupleValue) return loses(((TupleValue) v).elems, t); if (v instanceof RecordValue) return loses(((RecordValue) v).values, t); if (v instanceof FcnRcdValue) return loses(((FcnRcdValue) v).values, t) || ((FcnRcdValue) v).domain != null && loses(((FcnRcdValue) v).domain, t);
    return v instanceof FcnLambdaValue && ((FcnLambdaValue) v).fcnRcd != null ? loses(((FcnLambdaValue) v).fcnRcd, t) : loses(tlc2.value.impl.Filled.parts(v), t);
  }
  private static boolean loses(Value[] l, Terms t) { for (Value x : l) if (loses(x, t)) return true; return false; }
  /** Whether two sorted values that are equal were also written in the same way: they are printed and listed alike. */
  static boolean written(Value a, Value b) {
    if (a == b) return true;
    if (a instanceof SetEnumValue) return b instanceof SetEnumValue && written(((SetEnumValue) a).elems.toArray(), ((SetEnumValue) b).elems.toArray());
    if (a instanceof TupleValue) return b instanceof TupleValue && written(((TupleValue) a).elems, ((TupleValue) b).elems);
    if (a instanceof RecordValue) return b instanceof RecordValue && written(((RecordValue) a).values, ((RecordValue) b).values);
    if (a instanceof FcnRcdValue) { if (!(b instanceof FcnRcdValue)) return false; FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; return (f.intv == null) == (g.intv == null) && written(f.values, g.values) && (f.intv != null || written(f.domain, g.domain)); }
    return a.getClass() == b.getClass() && (Compiler.plain(a) || !(a instanceof Enumerable));
  }
  private static boolean written(Value[] a, Value[] b) { if (a.length != b.length) return false; for (int i = 0; i < a.length; i++) if (!written(a[i], b[i])) return false; return true; }
  private static Value[] sorted(Value[] l, Terms t) { Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) if ((r[i] = sorted(l[i], t)) == null) return null; return r; }
  /** Whether TLC goes through a set in the same order before and after it has listed it. */
  static boolean steady(Value v) {
    if (Compiler.plain(v)) return true; if (!(v instanceof Enumerable)) return false;
    ValueEnumeration n = ((Enumerable) v).elements(); Value a = null, b; int k = 0;
    while ((b = n.nextElement()) != null) { if (++k > 1 << 20 || loses(b)) return false; b.deepNormalize(); if (a != null && a.compareTo(b) >= 0) return false; a = b; }
    return true;
  }
  /** Asks if sets of a UNION that TLC does not list have equal members that are not the same, wherever it is in `v`: the first one stays, but the order of the sets is not known here, see `once`. */
  private static void unions(Value v, Terms t) {
    if (t != null && t.own(v)) return;
    if (v instanceof SetCupValue) { unions(((SetCupValue) v).set1, t); unions(((SetCupValue) v).set2, t); } else if (v instanceof SetCapValue) { unions(((SetCapValue) v).set1, t); unions(((SetCapValue) v).set2, t); } else if (v instanceof SetDiffValue) unions(((SetDiffValue) v).set1, t); else if (v instanceof SetPredValue) unions(((SetPredValue) v).inVal, t);
    if (!(v instanceof UnionValue) || !(((UnionValue) v).set instanceof SetEnumValue)) return; ValueVec l = new ValueVec();
    for (Value x : ((SetEnumValue) ((UnionValue) v).set).elems.toArray()) { if (x instanceof IntervalValue || !(x instanceof Enumerable)) continue; unions(x, t); ValueEnumeration n = ((Enumerable) x).elements(); Value y; while ((y = n.nextElement()) != null) { if (Shape.atom(y) != 0) break; if (l.size() > 1 << 17) throw no("a large union"); l.addElement(whole(y, null)); } }
    if (l.size() > 1 && hides(l.toArray(), (SetEnumValue) new SetEnumValue(l.toArray(), false).normalize())) throw no("equal members of a union that are not the same");
  }
  /** Whether it has very many members that TLC makes one by one: the subsets of a set of more than 12, for example. */
  static boolean many(Value v) {
    if (v instanceof KSubsetValue) return false; if (v instanceof SubsetValue) { Value s = ((SubsetValue) v).set; return !(s instanceof SetEnumValue || s instanceof IntervalValue) || Compiler.bound(s) > 12; }
    if (v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue) return Compiler.more(v, 1 << 12); return false;
  }
  /** The same for a filter, for \cap and for \: to find their members, TLC goes through the first set in them. */
  static boolean long_(Value v) { while (v instanceof SetPredValue || v instanceof SetCapValue || v instanceof SetDiffValue) v = tlc2.value.impl.Filled.parts(v)[0]; return many(v); }
  /** A set as a list for loops over it. Nobody else gets it, so TLC may have it in any form, and it can be long. */
  static Value list(Value v) { return list(v, null); }
  /** `t`: the sets of its states may be in it. They have lists. */
  static Value list(Value v, Terms t) {
    if (v instanceof IntervalValue && !Shape.wide(v)) return v; if (Compiler.plain(v) && v instanceof SetEnumValue) return v; if (!(v instanceof Enumerable)) return null; unions(v, t);
    ValueVec l = new ValueVec(); ValueEnumeration n = ((Enumerable) v).elements(Enumerable.Ordering.NORMALIZED); Value a = null, b;
    while ((b = n.nextElement()) != null) { if (l.size() == 1 << 17) return null; b = whole(b, null); if (a != null && a.compareTo(b) >= 0) { if (a.equals(b)) continue; return null; } l.addElement(a = b); }
    return new SetEnumValue(l, true);
  }
}
