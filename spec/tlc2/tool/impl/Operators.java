package tlc2.tool.impl;

import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/** For the translator: this method stays a function of its own. */
@interface Apart { }
/** For the translator: this method stays a function of its own, too, but it only decides who goes on. As long as all of these have a frame, it needs none. */
@interface Jump { }
/** For the translator: this method stands in whoever calls it, however long it is. */
@interface Here { }

/**
 * The operators in Java that come most often: + - * \div % < &lt;= > >= .. and Len, Head, Tail, Append, \o, SubSeq. For each of them TLC makes a list of the arguments and calls the method by reflection, and each number on the way becomes a value, so in i + 1 the sum is the smallest part of the work.
 *
 * Here the same evaluator works out the arguments, in the same order. If they are what the method expects, and it can't fail for them, its result is there at once. In all other cases the method itself gets them, so its errors stay as they are. In (i - 1) \div 8 + 1, only the last number becomes a value.
 *
 * Only {@link FastTool} does this, and not with -coverage: everybody else wants to see each expression. After an error, TLC works it out once more with `CallStackTool`, which lists the expressions that it was in.
 */
final class Operators {
  private Operators() { }
  /** Up to `LEN`, the result is a number in all cases. */
  static final byte PLUS = 1, MINUS = 2, TIMES = 3, DIV = 4, MOD = 5, NEG = 6, LEN = 7, LT = 8, LE = 9, GT = 10, GE = 11, RANGE = 12, HEAD = 13, TAIL = 14, APPEND = 15, CONCAT = 16, SUB = 17;

  /** Which one TLC has for `d`; 0 for everything else, also if a configuration puts one in its place that takes another number of arguments: then TLC fails. */
  static byte kind(final OpDefNode d, final Object v) { final byte k = v instanceof MethodValue ? kind(QuietTool.method(v)) : 0; return d.getArity() == (k == SUB ? 3 : k == NEG || k == LEN || k == HEAD || k == TAIL ? 1 : 2) ? k : 0; }
  /** The class of the method counts, too, see `Ours`. */
  private static byte kind(final String m) {
    if (m.startsWith("tlc2.module.Sequences.")) switch (m.substring(22)) {
      case "Len": return LEN; case "Head": return HEAD; case "Tail": return TAIL; case "Append": return APPEND; case "Concat": return CONCAT; case "SubSeq": return SUB; default: return 0;
    }
    if (!m.startsWith("tlc2.module.Integers.") && !m.startsWith("tlc2.module.Naturals.")) return 0;
    switch (m.substring(21)) {
      case "Plus": return PLUS; case "Minus": return MINUS; case "Times": return TIMES; case "Divide": return DIV; case "Mod": return MOD; case "Neg": return NEG;
      case "LT": return LT; case "LE": return LE; case "GT": return GT; case "GEQ": return GE; case "DotDot": return RANGE; default: return 0;
    }
  }
  /** Which operator an argument begins with, if its result is a number; else 0. As long as nobody has looked at the node, that is 0, too: then the number comes as a value. */
  static int of(final Expr e) { return e.form == Forms.JAVA && e.sort <= LEN ? e.sort : 0; }
  static boolean orders(final int k) { return k >= LT && k <= GE; }
  /** For a node that `Forms.java` has just looked at: this one has been counted. */
  static Value worked(final Tool t, final Expr e, final Context c, final Moment m) { return orders(e.sort) ? order(t, e, e.sort, c, m) ? BoolValue.ValTrue : BoolValue.ValFalse : value(t, e, e.sort, c, m); }
  @Apart static Value value(final Tool t, final Expr e, final Context c, final Moment m) { t.tick(); return value(t, e, e.sort, c, m); }

  /** The value of `e`, whose operator is of the kind `k`. */
  private static Value value(final Tool t, final Expr e, final int k, final Context c, final Moment m) {
    if (k <= LEN) return IntValue.gen(number(t, e, k, c, m));
    final Expr[] l = e.all;
    if (k == RANGE) {
      Value a = null, b = null; int x = 0, y = 0; boolean good = true; final Expr p = e.one, q = e.two; final int i = of(p), j = of(q);
      if (p.form == Forms.NUMBER) x = p.place; else if (i != 0) { t.tick(); x = number(t, p, i, c, m); } else { a = t.one(e, c, m); if (a instanceof IntValue) x = ((IntValue) a).val; else good = false; }
      if (e.value != null) y = e.place; else if (j != 0) { t.tick(); y = number(t, q, j, c, m); } else { b = t.two(e, c, m); if (b instanceof IntValue) y = ((IntValue) b).val; else good = false; }
      return good ? new IntervalValue(x, y) : call(t, e, c, m, i != 0 || p.form == Forms.NUMBER ? IntValue.gen(x) : a, j != 0 || e.value != null ? IntValue.gen(y) : b);
    }
    final Value a = t.one(e, c, m);
    if (l.length == 1) {
      if (a instanceof TupleValue) {
        final Value[] x = ((TupleValue) a).elems;
        if (x.length > 0) { if (k == HEAD) return x[0]; final Value[] y = new Value[x.length - 1]; System.arraycopy(x, 1, y, 0, y.length); return new TupleValue(y); }
      }
      return call(t, e, c, m, a);
    }
    if (l.length == 2) {
      final Value b = t.two(e, c, m);
      if (a instanceof TupleValue) {
        final Value[] x = ((TupleValue) a).elems;
        if (k == APPEND) { final Value[] y = new Value[x.length + 1]; System.arraycopy(x, 0, y, 0, x.length); y[x.length] = b; return new TupleValue(y); }
        if (b instanceof TupleValue) return tlc2.module.Sequences.Concat(a, b);
      }
      return call(t, e, c, m, a, b);
    }
    final Value b = t.two(e, c, m), n = t.go(l[2], c, m);
    if (a instanceof TupleValue && b instanceof IntValue && n instanceof IntValue) {
      final Value[] x = ((TupleValue) a).elems; final int from = ((IntValue) b).val, to = ((IntValue) n).val;
      if (from > to) return TupleValue.EmptyTuple;
      if (from > 0 && to <= x.length) { final Value[] y = new Value[to - from + 1]; System.arraycopy(x, from - 1, y, 0, y.length); return new TupleValue(y); }
    }
    return call(t, e, c, m, a, b, n);
  }

  /** The same for two numbers: 1 if it is TRUE, else 0. */
  @Here static int ordered(final int k, final int x, final int y) { return (k == LT ? x < y : k == LE ? x <= y : k == GT ? x > y : x >= y) ? 1 : 0; }
  /** x < y and so on: whether it is TRUE. If one of them is no number, Java's method fails. */
  @Apart static boolean order(final Tool t, final Expr e, final int k, final Context c, final Moment m) {
    Value a = null, b = null; int x = 0, y = 0; boolean good = true; final Expr p = e.one, q = e.two; final int i = of(p), j = of(q);
    if (p.form == Forms.NUMBER) x = p.place; else if (i != 0) { t.tick(); x = number(t, p, i, c, m); } else { a = t.one(e, c, m); if (a instanceof IntValue) x = ((IntValue) a).val; else good = false; }
    if (e.value != null) y = e.place; else if (j != 0) { t.tick(); y = number(t, q, j, c, m); } else { b = t.two(e, c, m); if (b instanceof IntValue) y = ((IntValue) b).val; else good = false; }
    if (good) return k == LT ? x < y : k == LE ? x <= y : k == GT ? x > y : x >= y;
    return ((BoolValue) call(t, e, c, m, i != 0 || p.form == Forms.NUMBER ? IntValue.gen(x) : a, j != 0 || e.value != null ? IntValue.gen(y) : b)).val;
  }

  /**
   * For x + y and so on: a number, and not yet a value. `k`: which one, up to `LEN`.
   *
   * Most of these have a name as their first part, and a number that stands there as their second one. Then this node alone says what to do. As soon as something is no number or has no room in 32 bits, Java's method does that step.
   */
  @Jump static int number(final Tool t, final Expr e, final int k, final Context c, final Moment m) {
    if (e.way == Forms.SUM) { final long r = sum(t, e, c); if (r != NONE && t.passed(e.count)) return (int) r; }
    return numberFar(t, e, k, c, m);
  }
  /** Len of a sequence, or of a function on 1..n, which is one, too; else `NONE`. */
  @Here static long length(final Value a) { if (a instanceof TupleValue) return ((TupleValue) a).elems.length; if (a instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) a; if (f.intv != null && (f.intv.low == 1 || f.values.length == 0)) return f.values.length; } return NONE; }
  /** No number. */ static final long NONE = Long.MIN_VALUE;
  /** The same if all values are there and Java's method would neither fail nor do something else for them; else `NONE`, and nothing has happened. */
  @Jump static long sum(final Tool t, final Expr e, final Context c) {
    if (e.known != null) { final Row w = (Row) e.known; final Value a = w.name != null ? c.near(w.name) : t.simple(w.base, c); if (!(a instanceof IntValue)) return NONE; int x = ((IntValue) a).val; final int[] l = w.steps; for (int i = 0; i < l.length; i += 2) { final int y = l[i + 1]; if (!fits(l[i], x, y)) return NONE; x = made(l[i], x, y); } return x; }
    final int k = e.sort; final Value a = t.simple1(e, c); if (k == LEN) return length(a); if (!(a instanceof IntValue)) return NONE; final int x = ((IntValue) a).val; if (k == NEG) return x != Integer.MIN_VALUE ? -x : NONE;
    int y = e.place; if (e.value == null) { final Value b = t.simple2(e, c); if (!(b instanceof IntValue)) return NONE; y = ((IntValue) b).val; } return fits(k, x, y) ? made(k, x, y) : NONE;
  }
  /**
   * An operator whose second part is a number that stands there, and whose first part is one of the same kind, and so on, as in (i - 1) % n + 1: all of them in one row, from the inside to the outside, two numbers for each: which operator, and the number behind it. TLC works out the first part of each one first, so the innermost comes first,
   * and there is nothing in between that somebody could notice. `base`: the part in the middle; `nodes`: the expression for each step.
   */
  static final class Row extends Known {
    final Expr base; final Expr[] nodes; final int[] steps; /** The symbol of the middle, if it is only a name. */ Object name;
    Row(final Expr[] n, final int[] s) { nodes = n; steps = s; base = n[0].one; }
  }
  /** Null if there is only one. If a context gets one of these names later, `e` is looked at once more. */
  static Row row(final Expr e) {
    int n = 0; for (Expr p = e; steps(p); p = p.one) n++; if (n < 2) return null; final Expr[] l = new Expr[n]; final int[] s = new int[2 * n]; Expr p = e;
    for (int i = n - 1; i >= 0; i--, p = p.one) { if (!((OpApplNode) p.node).getOperator().unbound(e) || p.two.node instanceof OpApplNode && !((OpApplNode) p.two.node).getOperator().unbound(e)) return null; l[i] = p; s[2 * i] = p.sort; s[2 * i + 1] = p.place; } return new Row(l, s);
  }
  private static boolean steps(final Expr p) { return p.node instanceof OpApplNode && p.sort >= PLUS && p.sort <= MOD && p.value != null && (p.form == Forms.JAVA || p.form == 0) && ((OpApplNode) p.node).getOperator().java == p.sort; }
  /** Whether the result has room in 32 bits, and Java's method doesn't fail or do something else for these two; and the result. */
  @Here private static boolean fits(final int k, final int x, final int y) {
    if (k == MOD || k == DIV) return x >= 0 && y > 0; final long r = k == PLUS ? (long) x + y : k == MINUS ? (long) x - y : (long) x * y; return r == (int) r;
  }
  @Here private static int made(final int k, final int x, final int y) { return k == PLUS ? x + y : k == MINUS ? x - y : k == MOD ? x % y : k == DIV ? x / y : x * y; }
  /** The same if the middle has to be worked out, or if Java's method has to do one of the steps. */
  private static int row(final Tool t, final Row w, final Context c, final Moment m) {
    final int[] l = w.steps; if (l.length > 2) t.ticks(l.length / 2 - 1); final Expr p = w.base; final int k = of(p); int x = 0, i = 0;
    if (k != 0) { t.tick(); x = number(t, p, k, c, m); } else { final Value a = t.go(p, c, m); if (a instanceof IntValue) x = ((IntValue) a).val; else { x = failed(t, w.nodes[0], c, m, a, IntValue.gen(l[1]), true); i = 2; } }
    for (; i < l.length; i += 2) { final int y = l[i + 1]; x = fits(l[i], x, y) ? made(l[i], x, y) : failed(t, w.nodes[i / 2], c, m, IntValue.gen(x), IntValue.gen(y), true); } return x;
  }
  /** The same if a part isn't there yet, or if Java's method has to do it. */
  @Apart private static int numberFar(final Tool t, final Expr e, final int k, final Context c, final Moment m) {
    final Known w = e.known; if (w != null && k <= MOD) return row(t, (Row) w, c, m);
    if (k == LEN) { final Value a = t.one(e, c, m); final long n = length(a); return n != NONE ? (int) n : ((IntValue) call(t, e, c, m, a)).val; }
    int x = 0, y = 0; Value a = null, b = null; boolean one = true, two = true; if (e.held != null) a = t.one(e, c, m); else { final Expr p = e.one; final int i = of(p); if (i != 0) { t.tick(); x = number(t, p, i, c, m); one = false; } else a = t.go(p, c, m); }
    if (one && a instanceof IntValue) { x = ((IntValue) a).val; one = false; } // from here on: whether it is something else than a number, also null, see `spec/WHY.md`
    if (k == NEG) return !one && x != Integer.MIN_VALUE ? -x : failed(t, e, c, m, one ? a : IntValue.gen(x), null, false);
    if (e.value != null) { y = e.place; two = false; } else { final Expr q = e.two; final int j = of(q); if (j != 0) { t.tick(); y = number(t, q, j, c, m); two = false; } else { b = t.two(e, c, m); if (b instanceof IntValue) { y = ((IntValue) b).val; two = false; } } }
    if (!one && !two) {
      switch (k) {
        case PLUS: { final long r = (long) x + y; if (r == (int) r) return (int) r; break; }
        case MINUS: { final long r = (long) x - y; if (r == (int) r) return (int) r; break; }
        case TIMES: { final long r = (long) x * y; if (r == (int) r) return (int) r; break; }
        case DIV: if (x >= 0 && y > 0) return x / y; break; // -1 \div 2 is 0 in Naturals, and -1 in Integers
        default: if (y > 0) { final int r = x % y; return r < 0 ? r + y : r; } break;
      }
    }
    return failed(t, e, c, m, one ? a : IntValue.gen(x), two ? b : IntValue.gen(y), true);
  }
  /** Java's method gets the values. */
  @Apart private static int failed(final Tool t, final Expr e, final Context c, final Moment m, final Value a, final Value b, final boolean two) { return ((IntValue) (two ? call(t, e, c, m, a, b) : call(t, e, c, m, a))).val; }
  /** f[e] for a number: what the function has there, or its own error. */
  static Value at(final Tool t, final FunctionValue f, final Expr e, final int k, final Context c, final Moment m) {
    t.tick(); final int i = number(t, e, k, c, m); final Value r = entry((Value) f, i); return r != null ? r : f.apply(IntValue.gen(i), m.control);
  }
  /** What a sequence or a function on an interval has there; null if it has nothing there, or is something else. */
  @Here static Value entry(final Value f, final int i) {
    if (f instanceof TupleValue) { final Value[] l = ((TupleValue) f).elems; if (i > 0 && i <= l.length) return l[i - 1]; }
    else if (f instanceof FcnRcdValue) { final FcnRcdValue g = (FcnRcdValue) f; final IntervalValue d = g.intv; if (d != null && i >= d.low && i <= d.high && (long) i - d.low < g.values.length) { final Value v = g.values[i - d.low]; if (v != null) return v; } } // a number that TLC never gave a value: it says that the function is not defined there
    return null;
  }
  /** The same for a function whose arguments stand in a list, and are numbers or strings like `x`: null if it isn't there, or if somebody could notice something. */
  @Jump static Value listed(final Value f, final Value x) {
    if (!(f instanceof FcnRcdValue)) return null; final FcnRcdValue g = (FcnRcdValue) f; if (g.intv != null || !g.isNormalized() || Among.apart()) return null; final Value[] d = g.domain; if (d.length > 16) return null;
    if (x instanceof IntValue) { final int i = ((IntValue) x).val; for (int k = 0; k < d.length; k++) { final Value y = d[k]; if (!(y instanceof IntValue)) return null; if (((IntValue) y).val == i) return g.values[k]; } }
    else if (x instanceof StringValue) { final UniqueString s = ((StringValue) x).val; for (int k = 0; k < d.length; k++) { final Value y = d[k]; if (!(y instanceof StringValue)) return null; final UniqueString t = ((StringValue) y).val; if (s == t || s.equals(t)) return g.values[k]; } }
    return null;
  }
  /** Java's method gets the values, as in TLC. */
  private static Value call(final Tool t, final Expr e, final Context c, final Moment m, final Value... l) {
    return ((OpValue) t.lookup(((OpApplNode) e.node).getOperator(), c, m.s0, EvalControl.isPrimed(m.control))).eval(l, m.control);
  }
}
