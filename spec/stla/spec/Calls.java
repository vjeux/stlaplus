package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.value.impl.*;

/**
 * Operators that use themselves, as functions of machine code ({@link Function}). Such an operator is written out as long as it is known where it ends. If that depends on the state, each round would be a question
 * of its own, with numbers for whole sets. So there is code for it that gets what it needs in registers, sets as bits, and calls itself.
 *
 * The forms of its arguments and of its result are found by writing the code until nothing changes any more: each call inside of it adds what it passes on, and has the result that is known so far. What has no
 * form of this kind stays a question: functions and sets that TLC keeps without a list, operators that change from one call to the next, and whatever looks at the next state.
 *
 * The same holds for functions that use themselves: g[x \in S] == ... g[x \ {y}] ... TLC keeps such a function as it was written, looks for each application whether the argument is in the domain, and works out the body. So it is an operator here that looks at its arguments first, and gets the names of the place where it was made besides
 * them. If its value is a UNION, TLC has a list of that at once if it has one of each set in it, and so the function gives the number of the list, or asks.
 *
 * Operators that do not use themselves are written out wherever they are used. In a specification that a program has written (3.7 MB; in the first 200 seconds 299 operators were written out 106,810 times) that makes far too much code, so functions were tried for these, too. They made it slower, measured on its 183,062 states, in Java:
 *
 * - As it is: 104 and 111 seconds.
 * - A function for the operator with the most instructions (240 each, 5,332 times): 125. For all with more than 200 instructions, from the fourth time on: 138. 1,340 functions were made then, for 391 operators, and 119 times none could be made. To make them took 15 seconds longer, and what is left for TLC's evaluator stayed the same.
 * - A question of its own for each long operator, so that it has code of its own and its values are remembered: 118 and 119, with three settings.
 * - The same, and a question can end with a UNION: not at its end after 285. What was asked for all at once before is asked for in parts then, and TLC's evaluator takes longer for these.
 *
 * TLC's evaluator took 74 of the 111 seconds, 75 and 76 with functions, 88 to 90 with questions, and 249 of 285 in the last one. Shorter code does not change that, so the next idea has to be about what is asked.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: an operator that uses itself is written out if that comes to an end, else it is a function of machine code, whose forms are found in rounds.
 */
final class Calls {
  private final Compiler c; Calls(Compiler c) { this.c = c; }

  private static final class One {
    /** The operator, or the expression of the function: [x \in S |-> e] with a name for itself in it. */ final SemanticNode d; final int want; final boolean test;
    /** What it needs from outside: its arguments and other names, and variables; and the operators among these names, which are always the same ones. */
    SymbolNode[] names, vars; SymbolNode[] ops; Object[] is;
    /** For each name and then for each variable: its form; or its value as long as that is always the same. Whether a set with one member is among them, which can be any. */
    Shape[] in; V.Known[] same; boolean[] any; Shape out; Function f; boolean grown; int round;
    /** The first one around it that it calls: it is only finished together with that. */
    int low; final List<One> with = new ArrayList<>();
    One(SemanticNode d, int want, boolean test) { this.d = d; this.want = want; this.test = test; }
  }
  /** Those that are being written, one inside of the other, and all that are there. */
  private final List<One> open = new ArrayList<>(), done = new ArrayList<>();
  /** Operators for which none can be made, and those that had none at some place, with the reason for the report. A call that has no function for itself alone, such as one with too many names, does not take it away from the others. */
  private final Set<SemanticNode> none = Collections.newSetFromMap(new IdentityHashMap<>()); private final Map<SemanticNode, String> refused = new IdentityHashMap<>();
  private static String name(SemanticNode d) { return (d instanceof OpDefNode ? ((OpDefNode) d).getName() : ((OpApplNode) d).getUnbdedQuantSymbols()[0].getName()).toString(); }
  /** The forms of the states for which all of these were written. With others, everything is looked at again. */
  private Shape[] of; private final List<String> gone = new ArrayList<>();
  boolean can(SemanticNode d) { if (open.isEmpty() && !Arrays.equals(of, c.shapes)) { gone.addAll(lines()); done.clear(); none.clear(); refused.clear(); of = c.shapes == null ? null : c.shapes.clone(); } return !none.contains(d); }
  void no(SemanticNode d, Code.Ask why) { refused.put(d, "" + (why == null ? null : why.getMessage())); if (Infer.WHY) System.err.println("no function " + name(d) + ": " + (why == null ? null : why.getMessage())); }
  boolean open() { return !open.isEmpty(); }
  boolean open(SemanticNode d) { for (One x : open) if (x.d == d) return true; return false; }
  /**
   * Rounds in which a range of numbers may grow before it has no end, the same for everything else, which then is the number of a value, and rounds until this is given up. How many functions there can be for one form of the states, how many of them inside
   * of each other, how many names one can get, and how many words for these or for its result.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `NUMBERS_GROW`, `OTHERS_GROW`, `MOST_ROUNDS`, `MOST_FUNCTIONS`, `MOST_PARAMS` and `MOST_LEAVES`, from src/calls.blood, and `MOST_LISTS`, from src/tape.blood.
   */
  private static final int NUMBERS = 3, OTHERS = 6, ROUNDS = 16, FUNCTIONS = 24, INSIDE = 11, NAMES = 8, WORDS = 128;
  private static Code.Ask no(String why) { return new Code.Ask("a function: " + why); }
  /** A call of something whose result has no form yet: only what comes without it counts. */
  private static final Code.Ask NOTHING = new Code.Ask("nothing yet", true);

  /** The value of an operator with these arguments. Asks if there is no function for it. */
  V call(OpDefNode d, OpApplNode e, Compiler.Scope s, V[] s0, V[] s1, int want) { return call(d, c.needs(c.uses(d.getBody()), c.call(d, e.getArgs(), s)), s0, s1, want); }
  /** The same for a function that uses itself. What its domains and its body need are its arguments, and the names and states of the place where it was made. */
  V call(V.Lam f, V a) { return call(f.expr, c.needs(c.inner(f.expr), c.bound(f, a)), f.s0, f.s1, Questions.ANY); }
  private V call(SemanticNode d, Compiler.Needs n, V[] s0, V[] s1, int want) {
    List<SymbolNode> names = new ArrayList<>(), ops = new ArrayList<>(); List<Object> is = new ArrayList<>(); List<V> a = new ArrayList<>();
    for (int i = 0; i < n.bound.length; i++) {
      Object v = n.bound[i].value; if (n.at[i] != Compiler.NOW) throw no("the next state");
      if (v instanceof OpDefNode) { ops.add(n.bound[i].name); is.add(v); continue; } if (!(v instanceof V || v instanceof Compiler.Lazy)) throw no("an operator in Java");
      // Its names have values, and those of this step.
      if (n.enables && v instanceof Compiler.Lazy && c.again((Compiler.Lazy) v)) throw no("something about the next state in ENABLED");
      names.add(n.bound[i].name); a.add(v instanceof V ? c.sorted((V) v) : c.lazy((Compiler.Lazy) v, s0, s1, Questions.ANY)); if (v instanceof Compiler.Lazy) c.passed((Compiler.Lazy) v);
    }
    for (int i = 0; i < n.vars.length; i++) { int k = n.vars[i].getName().getVarLoc(); if (n.in[i] != Compiler.NOW || k < 0 || s0 == null || k >= s0.length || s0[k] == null) throw no("the next state"); a.add(s0[k]); }
    // A set that TLC does not list is worked out here: what the operator does with it can't show whether TLC has a list.
    for (int i = 0; i < a.size(); i++) a.set(i, c.united(a.get(i))); for (int i = 0; i < a.size(); i++) if (Compiler.open(a.get(i)) && !(a.get(i) instanceof V.Lam || a.get(i) instanceof V.Open)) a.set(i, c.loose(a.get(i)));
    Shape[] in = new Shape[a.size()]; for (int i = 0; i < in.length; i++) if ((in[i] = form(a.get(i))) == null) throw no("a value without a list");
    One x = null; for (int i = open.size() - 1; i >= 0 && x == null; i--) if (open.get(i).d == d && open.get(i).want == want && open.get(i).test == c.test && alike(open.get(i), names, n.vars, ops, is)) { x = open.get(i); for (int j = i + 1; j < open.size(); j++) open.get(j).low = Math.min(open.get(j).low, i); }
    if (x != null) {
      int[] at = place(x, names); for (int i = 0; i < in.length; i++) add(x, at[i], a.get(i), in[i]);
      if (x.out == null) throw NOTHING; if (x.grown) { int first = c.code.regs; for (int i = x.out.words(); i > 0; i--) c.code.later(0); return ranges(x.out.value(new int[] {first})); }
      return run(x, at, a);
    }
    if (names.size() > NAMES) throw no("too many names"); List<One> l = new ArrayList<>(done); for (One o : open) l.addAll(o.with);
    for (One o : l) if (o.d == d && o.want == want && o.test == c.test && alike(o, names, n.vars, ops, is)) { int[] at = place(o, names); boolean fits = true; for (int i = 0; i < in.length; i++) { V v = a.get(i); int k = at[i]; fits &= o.same[k] != null ? same(o.same[k], v) : room(o.in[k], in[i]) && (!(v instanceof V.One) || o.any[k]); } if (fits) return run(o, at, a); }
    if (l.size() + open.size() + none.size() >= FUNCTIONS || open.size() >= INSIDE) throw no("too many of them"); x = new One(d, want, c.test); x.names = names.toArray(new SymbolNode[0]); x.vars = n.vars; x.ops = ops.toArray(new SymbolNode[0]); x.is = is.toArray(); x.in = in; x.same = new V.Known[in.length]; x.any = new boolean[in.length];
    int[] at = new int[in.length]; for (int i = 0; i < in.length; i++) { at[i] = i; if (a.get(i) instanceof V.Known) x.same[i] = (V.Known) a.get(i); x.any[i] = a.get(i) instanceof V.One; }
    make(x); return run(x, at, a);
  }
  private static boolean alike(One x, List<SymbolNode> names, SymbolNode[] vars, List<SymbolNode> ops, List<Object> is) {
    if (x.names.length != names.size() || x.ops.length != ops.size() || !Arrays.equals(x.vars, vars)) return false;
    for (SymbolNode n : x.names) if (!names.contains(n)) return false; for (int i = 0; i < x.ops.length; i++) { int k = ops.indexOf(x.ops[i]); if (k < 0 || is.get(k) != x.is[i]) return false; } return true;
  }
  /** Where the names stand in `x`, and behind them the variables. */
  private static int[] place(One x, List<SymbolNode> names) { int n = names.size(); int[] r = new int[n + x.vars.length]; for (int i = 0; i < r.length; i++) r[i] = i < n ? Arrays.asList(x.names).indexOf(names.get(i)) : i; return r; }
  /** Whether both are known and the same value, written in the same way. */
  private boolean same(V.Known a, V b) { if (!(b instanceof V.Known)) return false; Value v = a.v, w = ((V.Known) b).v; return v == w || Compiler.plain(a) && Compiler.plain(b) && c.terms.of(v) == c.terms.of(w); }

  /** Another value for something that it needs. */
  private void add(One x, int i, V v, Shape s) {
    if (x.same[i] != null) { if (same(x.same[i], v)) return; x.same[i] = null; x.grown = true; }
    if (v instanceof V.One && !x.any[i]) x.any[i] = x.grown = true; if (room(x.in[i], s)) return; x.in[i] = join(x, x.in[i], s); x.grown = true;
  }
  /**
   * Room for the values of both. What has grown for too many rounds gets room for everything.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `wider`, from src/calls.blood.
   */
  private Shape join(One x, Shape a, Shape b) {
    if (room(a, b)) return a;
    if (a.kind == Shape.LOOSE || b.kind == Shape.LOOSE) {
      if (a.kind != Shape.LOOSE && a.kind != Shape.SET || b.kind != Shape.LOOSE && b.kind != Shape.SET || x.round >= OTHERS) throw no("a set that TLC does not list, and something else"); Shape s = new Shape(Shape.LOOSE); s.list = c.terms.lists.join(a.list, b.list); if (s.list == null) throw no("sets that don't fit");
      s.from = c.beside(a.kind == Shape.SET ? a.list : a.from, b.kind == Shape.SET ? b.list : b.from); return s;
    }
    if (a.kind == Shape.FCN && b.kind == Shape.FCN && a.form == b.form && a.parts.length == b.parts.length && V2.same(a.list, b.list)) { Shape s = new Shape(Shape.FCN); s.form = a.form; s.list = a.list; s.parts = new Shape[a.parts.length]; for (int i = 0; i < s.parts.length; i++) s.parts[i] = join(x, a.parts[i], b.parts[i]); return s; }
    if (a.kind == Shape.INT && b.kind == Shape.INT) { boolean end = x.round >= NUMBERS; return Shape.number(b.lo >= a.lo ? a.lo : end ? Integer.MIN_VALUE : b.lo, b.hi <= a.hi ? a.hi : end ? Integer.MAX_VALUE : b.hi); }
    Shape s = x.round >= OTHERS ? new Shape(Shape.ANY) : together(a, b); if (s == null) s = simple(Shape.join(a, b)); if (s == null) throw no("a value without a list"); return s;
  }
  /**
   * One list for the values of both, if there are few of them and TLC can compare them all; else null. Strings of which nobody knows the text have their number instead, and so do model values.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `in_one_list` and `list_of`, from src/code.blood.
   */
  private static Shape together(Shape a, Shape b) {
    if (a.kind == Shape.STR && strings(b, 2) || b.kind == Shape.STR && strings(a, 2)) return new Shape(Shape.STR); if (a.kind == Shape.MOD && strings(b, a.type)) return a; if (b.kind == Shape.MOD && strings(a, b.type)) return b;
    if (a.kind == Shape.MOD && b.kind == Shape.MOD && a.type != b.type) return new Shape(Shape.ANY); if (a.kind == b.kind && a.kind != Shape.ONE && a.kind != Shape.FCN || a.kind == Shape.SET || b.kind == Shape.SET) return null; Value[] l = list(a), m = list(b); if (l == null || m == null || (l = Shape.few(Shape.both(l, m))) == null) return null; Shape s = new Shape(Shape.ONE); s.list = l; return s;
  }
  private static boolean strings(Shape s, int kind) { return s.kind == Shape.ONE && Shape.atom(s.list[0]) == kind && Shape.atoms(s.list); }
  /** All values of a form, null if they are too many. */
  private static Value[] list(Shape s) { int n = s.kind == Shape.SET ? 0 : many(s); if (n == 0 || n > Shape.FEW) return null; Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = nth(s, i); return l; }
  private static int many(Shape s) {
    switch (s.kind) { case Shape.ONE: return s.list.length; case Shape.BOOL: return 2; case Shape.INT: return (long) s.hi - s.lo < Shape.FEW ? (int) (s.hi - s.lo) + 1 : 0; case Shape.SET: return s.list.length <= 8 ? 1 << s.list.length : 0; case Shape.FCN: { int n = 1; for (Shape q : s.parts) { int k = many(q); if (k == 0 || n * k > 1024) return 0; n *= k; } return n; } default: return 0; }
  }
  private static Value nth(Shape s, int k) {
    switch (s.kind) { case Shape.ONE: return s.list[k]; case Shape.BOOL: return k == 1 ? BoolValue.ValTrue : BoolValue.ValFalse; case Shape.INT: return IntValue.gen((int) s.lo + k); case Shape.SET: { ValueVec w = new ValueVec(); for (int i = 0; i < s.list.length; i++) if ((k >> i & 1) != 0) w.addElement(s.list[i]); return new SetEnumValue(w, true); } }
    Value[] e = new Value[s.parts.length]; for (int i = e.length - 1; i >= 0; i--) { int n = many(s.parts[i]); e[i] = nth(s.parts[i], k % n); k /= n; } return V2.whole(new V.Fcn(s.form, s.list, null), e);
  }
  /** The registers of a result have the ranges that its form says. */
  private V ranges(V v) { if (v instanceof V.Int) { V.Int i = (V.Int) v; if (c.code.known(i.r) == null && c.code.span(i.r) == null) c.code.span(i.r, i.lo, i.hi); } else if (v instanceof V.Fcn) for (V y : ((V.Fcn) v).vals) ranges(y); return v; }
  /** The code that calls it. */
  private V run(One x, int[] at, List<V> a) {
    V[] v = new V[at.length]; for (int i = 0; i < at.length; i++) v[at[i]] = a.get(i); List<Integer> l = new ArrayList<>(); for (int i = 0; i < v.length; i++) if (x.same[i] == null) words(v[i], x.in[i], l);
    int[] in = new int[l.size()]; for (int i = 0; i < in.length; i++) in[i] = l.get(i); return ranges(x.out.value(new int[] {c.code.call(x.f, in)}));
  }

  private void make(One x) {
    int me = open.size(); open.add(x); x.low = me;
    try {
      for (int round = 0; ; round++) {
        if (round >= ROUNDS) throw no("forms without an end"); x.round = round; x.grown = false; x.with.clear();
        for (int i = 0; i < x.in.length; i++) if (x.any[i] && x.in[i].kind == Shape.SET && x.in[i].list.length == 0 && x.same[i] == null) x.in[i] = new Shape(Shape.ANY);
        int args = 0, mine = 0; for (int i = 0; i < x.in.length; i++) if (x.same[i] == null) { args += x.in[i].words(); if (i < x.names.length) mine += x.in[i].words(); } Shape was = x.out; if (mine > WORDS || was != null && was.words() > WORDS) throw no("too many words"); Function f = x.f = new Function(name(x.d), args, was == null ? 0 : was.words());
        Code k = new Code(f.inputs(), Compiler.ROOM); k.terms = c.terms;
        // As long as nothing is known of what it gives, a way with a call of itself is not followed any further. If all ways have one, what the call passes on can still be more than before, and then the next round finds another way.
        try { c.apart(k, () -> {
          int[] at = {Function.HEAD}; Compiler.Scope s = Compiler.Scope.Empty; V[] s0 = new V[c.old.length]; int n = x.names.length;
          for (int i = 0; i < x.ops.length; i++) s = s.cons(x.ops[i], x.is[i]);
          for (int i = 0; i < x.in.length; i++) { V v = x.same[i] != null ? x.same[i] : x.in[i].value(at); if (i < n) s = s.cons(x.names[i], v); else s0[x.vars[i - n].getName().getVarLoc()] = v; }
          V r = c.united(x.d instanceof OpDefNode ? c.eval(((OpDefNode) x.d).getBody(), s, s0, null, x.want) : c.inside((OpApplNode) x.d, s, s0)); if (x.want == Questions.BOOL) r = new V.Bool(c.bool(r)); if (Compiler.open(r) && !(r instanceof V.Lam || r instanceof V.Open) || x.out != null && x.out.kind == Shape.LOOSE) r = c.loose(r); Shape o = form(r); if (o == null) throw no("a value without a list"); if (r instanceof V.One) o = new Shape(Shape.ANY);
          if (x.out == null || !room(x.out, o)) { x.out = x.out == null ? o : join(x, x.out, o); x.grown = true; } if (x.grown) return;
          List<Integer> l = new ArrayList<>(); words(r, x.out, l); int[] in = new int[l.size()]; for (int i = 0; i < in.length; i++) in[i] = l.get(i); k.results(f, in); k.verify(f.inputs()); Clean.drop(k); f.code = k;
        }); } catch (Code.Ask e) { if (e != NOTHING || !x.grown) throw e; }
        if (!x.grown) break;
      }
    } catch (Code.Ask e) { none.add(x.d); throw e; } finally { open.remove(me); }
    if (Infer.WHY && !hidden()) System.err.println("function " + name(x.d) + ": " + shown(x));
    if (x.low == me) { done.add(x); done.addAll(x.with); return; }
    One o = open.get(x.low); o.with.add(x); o.with.addAll(x.with); for (int i = x.low + 1; i < me; i++) open.get(i).low = Math.min(open.get(i).low, x.low);
  }

  /** Whether the result of a function around it can still change: then it is written once more. */
  private boolean hidden() { for (One o : open) if (o.grown || o.out == null) return true; return false; }
  private static String shown(One x) { StringBuilder b = new StringBuilder(); for (int i = 0; i < x.in.length; i++) b.append(i == 0 ? "" : ", ").append((i < x.names.length ? x.names[i] : x.vars[i - x.names.length]).getName()).append(' ').append(x.same[i] != null ? "always " + x.same[i].v : Infer.show(x.in[i])); return b.append(" gives ").append(Infer.show(x.out)).toString().replace('\n', ' '); }
  /** For the report: each function, with the words that it gets and gives, and how long it is. */
  List<String> report() { List<String> l = new ArrayList<>(gone); l.addAll(lines()); return l; }
  private List<String> lines() { List<String> l = new ArrayList<>(); for (One x : done) l.add(x.f.args + "\t" + x.f.results + "\t" + x.f.code.size + "\t" + x.f.name + " " + x.d.getLocation()); for (Map.Entry<SemanticNode, String> e : refused.entrySet()) l.add("0\t0\t0\tnone for " + name(e.getKey()) + ", " + e.getValue().replace('\n', ' ')); return l; }

  // ---------------------------------------------------------------- forms

  /** The form of a value, a number with the range that is known of it here; null if it has none. */
  private Shape form(V v) {
    if (v instanceof V.Loose) { Shape s = new Shape(Shape.LOOSE); s.list = ((V.Loose) v).set.list; s.from = ((V.Loose) v).from; return s; }
    if (v instanceof V.Known) return form(((V.Known) v).v);
    if (v instanceof V.Int) { long[] s = c.ends((V.Int) v); return Shape.number(Math.max(s[0], Integer.MIN_VALUE), Math.min(s[1], Integer.MAX_VALUE)); }
    if (v instanceof V.Place) { Value[] l = ((V.Place) v).list; if (Shape.atom(l[0]) == 1 && Shape.atoms(l)) return Shape.number(((IntValue) l[0]).val, ((IntValue) l[l.length - 1]).val); }
    if (v instanceof V.Bool) return new Shape(Shape.BOOL); if (v instanceof V.Str) return new Shape(Shape.STR); if (v instanceof V.Mod) return Shape.models(((V.Mod) v).type);
    if (v instanceof V.Place) { Shape s = new Shape(Shape.ONE); s.list = ((V.Place) v).list; return s; } if (v instanceof V.Range) return new Shape(Shape.RANGE); if (v instanceof V.Any || v instanceof V.Seq && Compiler.plain(v)) return new Shape(Shape.ANY);
    if (v instanceof V.Set || v instanceof V.One && Compiler.plain(v)) { Shape s = new Shape(Shape.SET); s.list = v instanceof V.Set ? ((V.Set) v).list : new Value[0]; return s; }
    if (v instanceof V.Few) return new Shape(Shape.ANY); if (!(v instanceof V.Fcn)) return null; V.Fcn f = (V.Fcn) v; Shape s = new Shape(Shape.FCN); s.form = f.kind; s.list = f.dom; s.parts = new Shape[f.vals.length];
    for (int i = 0; i < s.parts.length; i++) { V x = f.vals[i]; s.parts[i] = x instanceof V.One ? new Shape(Shape.ANY) : form(x); if (s.parts[i] == null) return null; } return s;
  }
  private static Shape form(Value v) { return simple(numbers(Shape.of(v), v)); }
  /** The same form with the range of just this value for each number, and a list with only this one for a string or a model value. */
  private static Shape numbers(Shape s, Value v) {
    if (s.kind == Shape.INT) return Shape.number(((IntValue) v).val, ((IntValue) v).val); if (s.kind == Shape.STR || s.kind == Shape.MOD) { Shape r = new Shape(Shape.ONE); r.list = new Value[] {v}; return r; } if (s.kind != Shape.FCN) return s; V.Fcn f = V2.open(v); Shape r = new Shape(Shape.FCN); r.form = s.form; r.list = s.list; r.parts = new Shape[s.parts.length];
    for (int i = 0; i < r.parts.length; i++) r.parts[i] = numbers(s.parts[i], ((V.Known) f.vals[i]).v); return r;
  }
  /** Tuples of different lengths are numbers of values here. */
  private static Shape simple(Shape s) {
    if (s.kind == Shape.SEQ || s.kind == Shape.SETS) return new Shape(Shape.ANY); if (s.kind == Shape.HELD) return null; if (s.kind != Shape.FCN) return s;
    Shape r = new Shape(Shape.FCN); r.form = s.form; r.list = s.list; r.parts = new Shape[s.parts.length]; for (int i = 0; i < r.parts.length; i++) if ((r.parts[i] = simple(s.parts[i])) == null) return null; return r;
  }
  /** Whether all values of the other form have room in this one. */
  private boolean room(Shape a, Shape b) {
    if (b.kind == Shape.LOOSE || a.kind == Shape.LOOSE) { if (a == b) return true; if (a.kind != Shape.LOOSE || b.kind != Shape.LOOSE && b.kind != Shape.SET) return false; for (int k : c.terms.lists.places(b.list, a.list)) if (k < 0) return false; Set<Long> l = new HashSet<>(); for (Value v : a.from) l.add(c.terms.of(v)); for (Value v : b.kind == Shape.SET ? b.list : b.from) if (!l.contains(c.terms.of(v))) return false; return true; }
    if (a == b || a.kind == Shape.ANY) return true; if (a.kind == Shape.STR && strings(b, 2) || a.kind == Shape.MOD && strings(b, a.type)) return true; if (a.kind == Shape.MOD) return b.kind == Shape.MOD && a.type == b.type; if (a.kind == Shape.ONE && b.kind != Shape.ONE) { Value[] l = list(b); if (l == null) return false; for (int k : c.terms.lists.places(l, a.list)) if (k < 0) return false; return true; } if (a.kind != b.kind) return false; if (a.kind == Shape.INT) return a.lo <= b.lo && a.hi >= b.hi;
    if (a.kind == Shape.ONE) { for (int k : c.terms.lists.places(b.list, a.list)) if (k < 0) return false; return true; }
    if (a.kind == Shape.SET) { if (c.terms.lists.same(a.list, b.list) || b.list.length == 0) return true; if (a.list.length < b.list.length) return false; for (int k : c.terms.lists.places(b.list, a.list)) if (k < 0) return false; return true; }
    if (a.kind != Shape.FCN) return true; if (a.form != b.form || a.parts.length != b.parts.length || !V2.same(a.list, b.list)) return false; for (int i = 0; i < a.parts.length; i++) if (!room(a.parts[i], b.parts[i])) return false; return true;
  }
  /** The registers of a value in this form, in the order of `Shape.value`. */
  private void words(V v, Shape s, List<Integer> l) {
    switch (s.kind) {
      case Shape.INT: l.add(c.num(v)); return;
      case Shape.BOOL: l.add(c.bool(v)); return;
      case Shape.STR: { int r = c.str(v); if (r < 0) throw no("no string"); l.add(r); return; }
      case Shape.MOD: { int r = Compiler.kind(v) == s.type ? c.mod(v) : -1; if (r < 0) throw no("no model value"); l.add(r); return; }
      case Shape.ANY: l.add(c.box(v)); return;
      case Shape.ONE: l.add(c.spot(v, s.list)); return;
      case Shape.RANGE: { if (!Compiler.interval(v)) throw no("no interval"); V.Range r = c.range(v); int none = c.code.op(Code.LT, r.hi, r.lo); l.add(c.code.pick(none, c.code.constant(1), r.lo)); l.add(c.code.pick(none, c.code.constant(0), r.hi)); return; }
      case Shape.LOOSE: { for (int r : c.move(c.loose(v).set, s.list)) l.add(r); return; }
      case Shape.SET: { if (Compiler.interval(v)) throw no("an interval"); for (int r : c.move(c.set(c.fit(v, s)), s.list)) l.add(r); return; }
      case Shape.FCN: { V.Fcn f = Compiler.functions(v); if (f == null || f.kind != s.form || f.vals.length != s.parts.length) throw no("another function"); for (int i = 0; i < f.vals.length; i++) words(f.vals[i], s.parts[i], l); return; }
      default: throw no("another form");
    }
  }
}
