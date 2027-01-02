package tlc2.tool.impl;

import tla2sany.semantic.*;
import tlc2.TLCGlobals;
import tlc2.output.EC;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.Assert;
import util.UniqueString;

/**
 * Expressions for which TLC makes a set, a list or a chain that only this expression gets to see: x \in {"a", "b"}, x \in DOMAIN f, \E i \in DOMAIN q : ..., and CASE t = "a" -> ... [] t = "b" -> .... Here nobody makes them, and `spec/WHY.md`, "Sets that nobody sees", says why nobody can notice that. Whatever isn't of one of
 * these kinds goes TLC's way, with the values that are there already.
 *
 * Only {@link FastTool} does this, and not with -coverage.
 */
final class Loops implements ToolGlobals {
  private Loops() { }

  /** What `OpApplNode.loop` says about an expression: nobody has looked yet; none of these; x \in {1, "a"} with members that stand there; x \in DOMAIN f; a loop over DOMAIN f with one name; one over another set; and CASE that asks for the same name or field each time. */
  static final byte NEW = 0, NONE = 1, WORDS = 2, FIELDS = 3, PLACES = 4, EACH = 5, CASE = -1;

  static int of(final OpApplNode e, final int op) { final byte k = e.loop; return k != NEW ? k : look(e, op); }
  private static byte look(final OpApplNode e, final int op) {
    byte k = NONE; final ExprOrOpArgNode[] l = e.getArgs();
    if (Calls.code(e.getOperator()) == op) switch (op) { // and no operator that somebody has given another name
      case OPCODE_in: case OPCODE_notin: k = is(l[1], OPCODE_se) && words(((OpApplNode) l[1]).getArgs()) ? WORDS : is(l[1], OPCODE_domain) ? FIELDS : NONE; break;
      case OPCODE_be: case OPCODE_bf: case OPCODE_soa: case OPCODE_sso: {
        final FormalParamNode[][] n = e.getBdedQuantSymbolLists(); if (n == null || n.length != 1 || n[0].length != 1 || e.isBdedQuantATuple()[0]) break; k = is(e.getBdedQuantBounds()[0], OPCODE_domain) ? PLACES : EACH; break;
      }
      case OPCODE_bc: { final FormalParamNode[][] n = e.getBdedQuantSymbolLists(); if (n != null && n.length == 1 && n[0].length == 1 && !e.isBdedQuantATuple()[0]) k = EACH; break; }
      case OPCODE_fc: case OPCODE_nrfs: { final FormalParamNode[][] n = e.getBdedQuantSymbolLists(); if (n != null && n.length == 1 && n[0].length == 1 && !e.isBdedQuantATuple()[0] && e.getUnbdedQuantSymbols() == null) k = EACH; break; }
      case OPCODE_case: k = same(l) ? CASE : NONE; break;
      default: break;
    }
    e.loop = k; return k;
  }
  private static boolean is(final SemanticNode e, final int op) { return e instanceof OpApplNode && ((OpApplNode) e).getArgs().length > 0 && Calls.code(((OpApplNode) e).getOperator()) == op; }
  private static boolean name(final SemanticNode e) { return e instanceof OpApplNode && ((OpApplNode) e).getArgs().length == 0 && Calls.code(((OpApplNode) e).getOperator()) == 0; }

  // ---------------------------------------------------------------- x \in {"a", "b"} and x \in DOMAIN f

  /** Numbers and strings that stand there, or names that aren't those of an argument: constants, most of the time. */
  private static boolean words(final ExprOrOpArgNode[] l) { for (final ExprOrOpArgNode x : l) if (!(x instanceof NumeralNode || x instanceof StringNode || name(x) && !(((OpApplNode) x).getOperator() instanceof FormalParamNode))) return false; return true; }
  /** The value of a number, a string, or a constant that has one; null if somebody has to look for it. */
  private static Value there(final ExprOrOpArgNode e) {
    if (!(e instanceof OpApplNode)) return (Value) e.getToolObject(Tool.toolId);
    final SymbolNode n = ((OpApplNode) e).getOperator(); if (n.bound) return null; final Object v = n.stands; return v instanceof StringValue || v instanceof IntValue || v instanceof ModelValue ? (Value) v : null;
  }
  /**
   * x \in {c1, ..., cn}, where the value of x is there. TLC takes the members from the left to the right and then compares each one with x, up to the first that is the same. For longer lists it makes a table. If all members have their value already, nothing is printed and nothing fails while they are taken, so they can be
   * compared as they come. A string and a number can't be compared, and neither can model values of two types: then TLC does it.
   */
  static boolean among(final Tool t, final Expr e, final Value x, final Context c, final Moment m) {
    final Words w = (Words) e.known; final byte k = sort(x);
    if (w != null && k != 0) {
      final Value[] l = w.values; boolean found = false; int i = 0; for (; i < l.length && !found; i++) { final Value v = l[i]; if (sort(v) == k) found = Among.equal(v, x); else if (k != 3 && !(v instanceof ModelValue && ((ModelValue) v).type == 0)) break; }
      if (found || i == l.length) { t.ticks(w.count); return found; }
    }
    return member(t.go(e.two, c, m), x);
  }
  /** The members of such a list, and how many expressions TLC counts when it makes the set. */
  static final class Words extends Known { final Value[] values; final int count; /** Whether all are strings, or model values that can be compared with everything: then a string is one of them or not, and nobody compares anything else. */ final boolean plain; /** Whether all are model values that can be compared with everything: a number, a record and so on is none of them. */ final boolean models; Words(final Value[] v, final int n) { values = v; count = n; boolean p = true, q = true; for (final Value x : v) { final boolean y = x instanceof ModelValue && ((ModelValue) x).type == 0; p &= x instanceof StringValue || y; q &= y; } plain = p; models = q; } }
  /** Null if somebody has to look for one of them each time, or if there are so many that TLC makes a table. */
  static Words words(final Tool t, final Expr e, final ExprOrOpArgNode[] l) {
    if (l.length >= MOST) return null; final Value[] v = new Value[l.length]; int n = 1;
    for (int i = 0; i < v.length; i++) { if (l[i] instanceof OpApplNode) { n++; final SymbolNode s = ((OpApplNode) l[i]).getOperator(); if (!s.unbound(e)) return null; if (s.stands == null) Calls.stands(t, s); } v[i] = there(l[i]); if (v[i] == null) return null; }
    return new Words(v, n);
  }
  /** TLC makes a list of an interval to compare it with a set. For so many members, that could be more than there is memory for. */ private static final int FEW = 1 << 16;
  /** x = {} for the value of x, or x # {}: 1 if it is TRUE, 0 if not; -1 if somebody has to compare them, because TLC sorts x first and could fail, or makes a list that is very long. An interval has a list of its own for that, which nobody else gets to see. */
  static int empty(final Value x, final boolean yes) {
    final boolean b; if (x instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) x; if (!s.isNormalized()) return -1; b = s.elems.size() == 0; } else if (x instanceof IntervalValue) { final IntervalValue i = (IntervalValue) x; if ((long) i.high - i.low >= FEW) return -1; b = i.high < i.low; } else return -1;
    return b == yes ? 1 : 0;
  }
  /** Whether it is in there. If TLC never got to the set, Java's text says so, with the name that it has in TLC's method. */ static boolean member(final Value arg2, final Value arg1) { return arg2.member(arg1); }
  /** Up to here TLC compares one after the other, see `Sought`. */ private static final int MOST = 32;
  /** 1 for a string, 2 for a number, 3 for a model value that can be compared with everything, 0 for all others. */
  private static byte sort(final Value v) { return (byte) (v instanceof StringValue ? 1 : v instanceof IntValue ? 2 : v instanceof ModelValue && ((ModelValue) v).type == 0 ? 3 : 0); }

  /** x \in DOMAIN f, where the value of x is there. DOMAIN of a record is a list of its names, that of a sequence an interval. A record from an operator of the user's can say that its names are in order when they aren't, and then TLC doesn't find each of them. */
  static boolean has(final Tool t, final Expr e, final Value x, final Context c, final Moment m) {
    t.tick(); final Value f = t.one(e.two, c, m);
    if (x instanceof StringValue) { if (!t.guests && f instanceof RecordValue && (((RecordValue) f).stays() || TLCGlobals.alone())) { final UniqueString s = ((StringValue) x).val; for (final UniqueString n : ((RecordValue) f).names) if (n == s || n.equals(s)) return true; return false; } }
    else if (x instanceof IntValue) { final int i = ((IntValue) x).val; if (f instanceof TupleValue) return i > 0 && i <= ((TupleValue) f).elems.length; if (f instanceof FcnRcdValue) { final IntervalValue v = ((FcnRcdValue) f).intv; if (v != null) return i >= v.low && i <= v.high; } }
    return f instanceof FcnRcdValue ? ((FcnRcdValue) f).has(x) : domain((OpApplNode) e.two.node, f, c).member(x);
  }
  private static Value domain(final OpApplNode d, final Value arg, final Context c) {
    if (!(arg instanceof FunctionValue)) Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" + arg.getKindString() + ")\n" + d, d, c); return ((FunctionValue) arg).getDomain();
  }

  // ---------------------------------------------------------------- loops with one name

  /** For `Answers`: works such a loop out. */
  static Value work(final Tool t, final Reads r, final Context c, final Moment m) { final byte k = r.kind; final Expr e = r.loop; return k == Forms.FUNCTION ? function0(t, e, c, m) : k == Forms.CHOOSE ? choose0(t, e, c, m) : each0(t, e, c, m); }

  /**
   * \E x \in S : p, \A x \in S : p, {e : x \in S} and {x \in S : p}. TLC takes the next member before it works out the body for this one, but not in a filter. It stops at a null: an operator of the user's can give {null}, and then `Foreign.any` is set, also in the middle of this. The members of an interval, and those of DOMAIN of a sequence, are numbers one after the other, and nobody needs a list of them.
   */
  @Jump static Value each(final Tool t, final Expr e, final Context c, final Moment m) { final Known r = e.known; return r != null ? Answers.of(t, (Reads) r, c, m) : each0(t, e, c, m); }
  @Apart private static Value each0(final Tool t, final Expr e, final Context c, final Moment m) {
    t.tick(); final int op = e.place; final Expr bound = e.one, body = e.two; final SymbolNode x = (SymbolNode) e.held; Value boundSet;
    if (e.sort == PLACES) {
      t.tick(); final Value f = t.go(e.three, c, m); if (f instanceof TupleValue && ((TupleValue) f).elems.length <= TLCGlobals.setBound) return parts(t, e, op, x, body, 1, ((TupleValue) f).elems.length, c, m); boundSet = domain((OpApplNode) bound.node, f, c);
    } else boundSet = t.go(bound, c, m);
    if (boundSet instanceof IntervalValue) { final IntervalValue i = (IntervalValue) boundSet; if ((long) i.high - i.low < TLCGlobals.setBound) return parts(t, e, op, x, body, i.low, i.high, c, m); }
    if (op == OPCODE_sso) {
      if (!(boundSet instanceof Reducible)) return new SetPredValue(x, boundSet, body.node, t, c, m.s0, m.s1, m.control, m.cm); final ValueVec l = new ValueVec(); final ValueEnumeration n = ((Enumerable) boundSet).elements();
      for (Value v; (v = n.nextElement()) != null; ) { final Context c1 = c.with(x, v); if (holds(t.go(body, c1, m), e, op, body, c1)) l.addElement(v); } return new SetEnumValue(l, boundSet.isNormalized(), m.cm);
    }
    if (boundSet instanceof SetEnumValue && !Foreign.any) { boundSet.normalize(); return members(t, e, op, x, body, ((SetEnumValue) boundSet).elems, c, m); }
    if (!(boundSet instanceof Enumerable)) Assert.fail(boundSet.getNonEnumerableErrorMsg((ExprNode) bound.node), bound.node, c); final ValueEnumeration n = ((Enumerable) boundSet).elements(Enumerable.Ordering.NORMALIZED); Value next = n.nextElement();
    if (op == OPCODE_soa) { final ValueVec l = new ValueVec(); while (next != null) { final Context c1 = c.with(x, next); next = n.nextElement(); l.addElement(t.go(body, c1, m)); } return new SetEnumValue(l, false, m.cm); }
    final boolean end = op == OPCODE_be; while (next != null) { final Context c1 = c.with(x, next); next = n.nextElement(); if (holds(t.go(body, c1, m), e, op, body, c1) == end) return end ? BoolValue.ValTrue : BoolValue.ValFalse; } return end ? BoolValue.ValFalse : BoolValue.ValTrue;
  }
  /**
   * [x \in S |-> e], where S is a set that TLC lists at once: the values one after the other, in the order that `FcnLambdaValue.toFcnRcd` has them, with the same names. TLC makes a function that keeps the expression first, and lists that; nobody else sees it, but if somebody has to hear of each one that is listed (`Hush`), or if only the
   * expression is wanted, TLC does it.
   */
  @Jump static Value function(final Tool t, final Expr e, final Context c, final Moment m) { final Known r = e.known; return r != null && !EvalControl.isKeepLazy(m.control) ? Answers.of(t, (Reads) r, c, m) : function0(t, e, c, m); }
  @Apart private static Value function0(final Tool t, final Expr e, final Context c, final Moment m) {
    t.tick(); final Value s = t.go(e.one, c, m); final SymbolNode x = (SymbolNode) e.held; final Expr body = e.two;
    if (!(s instanceof Reducible) || !(s instanceof Enumerable) || EvalControl.isKeepLazy(m.control) || stla.spec.Hush.hears() || m.s0 == null) { // TLC's own one keeps a copy of the state, and fails without one: that is so for a prime of a prime, which the configuration can make
      final OpApplNode a = (OpApplNode) e.node; final tlc2.value.impl.FcnLambdaValue f = new FcnLambdaValue(new FcnParams(a.getBdedQuantSymbolLists(), a.isBdedQuantATuple(), new Value[] {s}), a.getArgs()[0], t, c, m.s0, m.s1, m.control, m.cm); return s instanceof Reducible && !EvalControl.isKeepLazy(m.control) ? (Value) f.toFcnRcd() : f;
    }
    if (s instanceof IntervalValue) {
      final IntervalValue i = (IntervalValue) s; final Value[] l = new Value[i.size()]; for (int k = 0; k < l.length; k++) l[k] = t.go(body, c.with(x, IntValue.gen(i.low + k)), m); return new FcnRcdValue(i, l, m.cm);
    }
    final Value[] l = new Value[s.size()], d = new Value[l.length]; final ValueEnumeration n = ((Enumerable) s).elements(); int k = 0; for (Value v; (v = n.nextElement()) != null; k++) { d[k] = v; l[k] = t.go(body, c.with(x, v), m); }
    final FcnRcdValue r = new FcnRcdValue(d, l, false, m.cm); r.normalize(); return r;
  }
  /** CHOOSE x \in S : p. TLC sorts S and takes the first member for which p holds. It asks for the next one only when p was FALSE. */
  @Jump static Value choose(final Tool t, final Expr e, final Context c, final Moment m) { final Known r = e.known; return r != null ? Answers.of(t, (Reads) r, c, m) : choose0(t, e, c, m); }
  @Apart private static Value choose0(final Tool t, final Expr e, final Context c, final Moment m) {
    t.tick(); final Value inVal = t.go(e.one, c, m); final Expr body = e.two; final SymbolNode x = (SymbolNode) e.held;
    if (!(inVal instanceof Enumerable)) Assert.fail("Attempted to compute the value of an expression of\n" + "form CHOOSE x \\in S: P, but S was not enumerable.\n" + e, e.node, c);
    inVal.normalize();
    if (inVal instanceof SetEnumValue && !Foreign.any) { final ValueVec l = ((SetEnumValue) inVal).elems; for (int i = 0, n = l.size(); i < n; i++) { final Value v = l.elementAt(i); if (chooses(t, e, body, c.with(x, v), m)) return v; } }
    else if (inVal instanceof IntervalValue && (long) ((IntervalValue) inVal).high - ((IntervalValue) inVal).low < TLCGlobals.setBound) { for (long i = ((IntervalValue) inVal).low, n = ((IntervalValue) inVal).high; i <= n; i++) { final Value v = IntValue.gen((int) i); if (chooses(t, e, body, c.with(x, v), m)) return v; } }
    else { final ValueEnumeration enumSet = ((Enumerable) inVal).elements(Enumerable.Ordering.NORMALIZED); for (Value v; (v = enumSet.nextElement()) != null; ) if (chooses(t, e, body, c.with(x, v), m)) return v; }
    Assert.fail("Attempted to compute the value of an expression of form\n" + "CHOOSE x \\in S: P, but no element of S satisfied P.\n" + e, e.node, c); return null;
  }
  private static boolean chooses(final Tool t, final Expr e, final Expr body, final Context c1, final Moment m) { final Value bval = t.go(body, c1, m); if (!(bval instanceof BoolValue)) Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", e.toString()}, ((OpApplNode) e.node).getArgs()[0], c1); return ((BoolValue) bval).val; }
  /** The operators of sets, and <=>. */
  @Apart static Value sets(final Tool t, final Expr e, final Context c, final Moment m) {
    t.tick(); final int op = e.place;
    if (op == OPCODE_subset) return new SubsetValue(t.one(e, c, m), m.cm); if (op == OPCODE_union) return UnionValue.union(t.one(e, c, m));
    final Value arg1 = t.one(e, c, m), arg2 = t.two(e, c, m);
    switch (op) {
      case OPCODE_cup: return arg1 instanceof Reducible ? ((Reducible) arg1).cup(arg2) : arg2 instanceof Reducible ? ((Reducible) arg2).cup(arg1) : new SetCupValue(arg1, arg2, m.cm);
      case OPCODE_cap: return arg1 instanceof Reducible ? ((Reducible) arg1).cap(arg2) : arg2 instanceof Reducible ? ((Reducible) arg2).cap(arg1) : new SetCapValue(arg1, arg2);
      case OPCODE_setdiff: return arg1 instanceof Reducible ? ((Reducible) arg1).diff(arg2) : new SetDiffValue(arg1, arg2);
      case OPCODE_subseteq: if (!(arg1 instanceof Enumerable)) Assert.fail("Attempted to evaluate an expression of form S \\subseteq T," + " but S was not enumerable.\n" + e, e.node, c); return ((Enumerable) arg1).isSubsetEq(arg2);
      default: if (!(arg1 instanceof BoolValue) || !(arg2 instanceof BoolValue)) Assert.fail("Attempted to evaluate an expression of form P <=> Q" + " when P or Q was not a boolean.\n" + e, e.node, c); final BoolValue bval1 = (BoolValue) arg1, bval2 = (BoolValue) arg2; return bval1.val == bval2.val ? BoolValue.ValTrue : BoolValue.ValFalse;
    }
  }
  static SymbolNode bound(final OpApplNode e) { final SymbolNode x = e.getBdedQuantSymbolLists()[0][0]; if (!x.bound) x.bind(); return x; }
  /** The same for the members of a set that has them in a list, which is sorted: nobody changes that any more. */
  private static Value members(final Tool t, final Expr e, final int op, final SymbolNode x, final Expr body, final ValueVec s, final Context c, final Moment m) {
    final int n = s.size(); if (op == OPCODE_soa) { final ValueVec l = new ValueVec(); for (int i = 0; i < n; i++) l.addElement(t.go(body, c.with(x, s.elementAt(i)), m)); return new SetEnumValue(l, false, m.cm); }
    final boolean end = op == OPCODE_be; for (int i = 0; i < n; i++) { final Context c1 = c.with(x, s.elementAt(i)); if (holds(t.go(body, c1, m), e, op, body, c1) == end) return end ? BoolValue.ValTrue : BoolValue.ValFalse; } return end ? BoolValue.ValFalse : BoolValue.ValTrue;
  }
  /** The same for numbers, see `numbers`; many of them in parts, if the loop has some (`also`). */
  @Here private static Value parts(final Tool t, final Expr e, final int op, final SymbolNode x, final Expr body, final int low, final int high, final Context c, final Moment m) { Object p = e.also; if (p == null || (long) high - low < Parts.LEAST) return numbers(t, e, op, x, body, low, high, c, m); if (!(p instanceof Parts)) { Parts.look(t, e); return numbers(t, e, op, x, body, low, high, c, m); } return ((Parts) p).all(t, op, low, high, c, m); }
  /** The same for the numbers from `low` to `high`. */
  static Value numbers(final Tool t, final Expr e, final int op, final SymbolNode x, final Expr body, final int low, final int high, final Context c, final Moment m) {
    if (op == OPCODE_be || op == OPCODE_bf) { final boolean end = op == OPCODE_be; for (long i = low; i <= high; i++) { final Context c1 = c.with(x, IntValue.gen((int) i)); if (holds(t.go(body, c1, m), e, op, body, c1) == end) return end ? BoolValue.ValTrue : BoolValue.ValFalse; } return end ? BoolValue.ValFalse : BoolValue.ValTrue; }
    final ValueVec l = new ValueVec(); for (long i = low; i <= high; i++) { final Value v = IntValue.gen((int) i); final Context c1 = c.with(x, v); final Value b = t.go(body, c1, m); if (op == OPCODE_soa) l.addElement(b); else if (holds(b, e, op, body, c1)) l.addElement(v); } return new SetEnumValue(l, op == OPCODE_sso, m.cm);
  }
  /** Whether it is TRUE, or TLC's error if it is neither TRUE nor FALSE. */
  private static boolean holds(final Value bval, final Expr e, final int op, final Expr body, final Context c1) {
    if (!(bval instanceof BoolValue)) { if (op == OPCODE_sso) Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)} when P was " + bval.getKindString() + ".\n" + body, body.node, c1); else Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", e.toString()}, body.node, c1); } return ((BoolValue) bval).val;
  }

  // ---------------------------------------------------------------- CASE t = "a" -> ... [] t = "b" -> ...

  /** Whether each condition compares the same name, or the same field of a name, with a string that stands there. */
  private static boolean same(final ExprOrOpArgNode[] l) {
    if (l.length < 2) return false; SemanticNode first = null; for (int i = 0; i < l.length; i++) { final SemanticNode p = ((OpApplNode) l[i]).getArgs()[0]; if (p == null) { if (i < l.length - 1) return false; continue; } if (!is(p, OPCODE_eq)) return false; final ExprOrOpArgNode[] a = ((OpApplNode) p).getArgs(); if (!(a[1] instanceof StringNode)) return false; if (first == null) { first = a[0]; if (!asks(first)) return false; } else if (!same(first, a[0])) return false; }
    return first != null;
  }
  private static boolean asks(final SemanticNode e) { return name(e) || is(e, OPCODE_rs) && name(((OpApplNode) e).getArgs()[0]); }
  private static boolean same(final SemanticNode a, final SemanticNode b) {
    if (!asks(b)) return false; final OpApplNode x = (OpApplNode) a, y = (OpApplNode) b; if (name(x) || name(y)) return name(x) && name(y) && x.getOperator() == y.getOperator();
    return same(x.getArgs()[0], y.getArgs()[0]) && ((StringNode) x.getArgs()[1]).getRep().equals(((StringNode) y.getArgs()[1]).getRep());
  }
  /**
   * TLC works t out for each condition again. If its value is there after the first time, nothing happens when somebody asks once more, so nobody has to. Else it is worked out each time: a definition without arguments can print, and so can a name whose value TLC doesn't keep.
   */
  @Apart static Value chosen(final Tool t, final Expr e, final Context c, final Moment m) {
    final Choice h = (Choice) e.known; final Value[] l = h.words; t.ticks(2); Value arg1 = t.go(h.asked, c, m); int again = -1;
    for (int i = 0; i < l.length; i++) {
      if (i > 0) { t.tick(); if (again < 0) { final Value v = Calls.now(h.name, c, m); again = h.steps == 1 ? v != null ? 1 : 0 : v instanceof RecordValue ? 2 : 0; } if (again > 0) t.ticks(again); else arg1 = t.go(h.asked, c, m); }
      final Value w = l[i]; if (arg1 != null ? Among.equal(arg1, w) : arg1.equals(w)) return t.go(h.then[i], c, m);
    }
    if (h.other == null) Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + e, e.node, c); return t.go(h.other, c, m);
  }
  /** What everybody asks for in such a CASE, the strings, and what comes out for each. `name`: the name in it, and `steps`: how many expressions TLC counts if somebody asks once more for this name or field, and nothing else happens then. */
  static final class Choice extends Known {
    final Expr asked; final Value[] words; final Expr[] then; final Expr other; final SymbolNode name; final int steps;
    Choice(final OpApplNode e) {
      final ExprOrOpArgNode[] l = e.getArgs(); final ExprOrOpArgNode[] last = ((OpApplNode) l[l.length - 1]).getArgs(); other = last[0] == null ? Expr.of(last[1]) : null; words = new Value[other == null ? l.length : l.length - 1]; then = new Expr[words.length]; final OpApplNode a = (OpApplNode) ((OpApplNode) ((OpApplNode) l[0]).getArgs()[0]).getArgs()[0]; asked = Expr.of(a); steps = a.getArgs().length == 0 ? 1 : 2; name = steps == 1 ? a.getOperator() : ((OpApplNode) a.getArgs()[0]).getOperator();
      for (int i = 0; i < words.length; i++) { final ExprOrOpArgNode[] p = ((OpApplNode) l[i]).getArgs(); words[i] = (Value) ((OpApplNode) p[0]).getArgs()[1].getToolObject(Tool.toolId); then[i] = Expr.of(p[1]); }
    }
  }
}
