package tlc2.tool.impl;

import java.util.Arrays;
import tla2sany.semantic.*;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * A table that stands in the text as `1 :> "a" @@ 2 :> "b" @@ 3 :> "c"`, and so on. For TLC, each @@ is a method in Java that makes a new function out of two, with all that was in the first one. So the time for a table grows with the square of its length, and nobody ever sees the functions in between.
 *
 * Here the functions are worked out one after the other, as in TLC, and what they have goes into one list. Of two values for one argument, the first one counts. To find out whether an argument is there already, TLC compares it with all others, which can fail. That never happens if all of them are numbers, or all strings, and then a table of their numbers
 * says it. For everything else, TLC's own method gets the function that there would be by now: if two arguments can't be compared, if something is no function, or if it has to be worked out first. So every error comes from there, at the same moment.
 */
final class Merge {
  /** From how many functions on. With fewer of them, a new one each time costs no more than the list. `-Dstla.rows=1000000`, for tests: never. */
  static final int LEAST = Integer.getInteger("stla.rows", 8);

  /** Whether `a` has that many functions in a row, and its operator, which stands for `v`, is TLC's own @@. */
  static boolean is(final OpApplNode a, final Object v) {
    final SymbolNode n = a.getOperator(); SemanticNode x = a; for (int i = 1; i < LEAST; i++) { if (!(x instanceof OpApplNode) || ((OpApplNode) x).getOperator() != n) return false; final ExprOrOpArgNode[] l = ((OpApplNode) x).args(); if (l.length != 2) return false; x = l[0]; }
    return !Foreign.any && QuietTool.method(v).equals("tlc2.module.TLC.CombineFcn");
  }
  /** These functions, from the left. */
  static ExprOrOpArgNode[] parts(final OpApplNode a) {
    final SymbolNode n = a.getOperator(); int k = 1; SemanticNode x = a; for (; x instanceof OpApplNode && ((OpApplNode) x).getOperator() == n; x = ((OpApplNode) x).args()[0]) k++;
    final ExprOrOpArgNode[] r = new ExprOrOpArgNode[k]; x = a; for (int i = k - 1; i > 0; i--) { final ExprOrOpArgNode[] l = ((OpApplNode) x).args(); r[i] = l[1]; x = l[0]; } r[0] = (ExprOrOpArgNode) x; return r;
  }

  /** The value of `a`, whose own expression has been counted. */
  static Value of(final Tool t, final OpApplNode a, final OpValue v, final Context c, final Moment m) {
    final ExprOrOpArgNode[] l = parts(a); t.ticks(l.length - 2); Merge q = new Merge(v, t.part(l[0], c, m), t.part(l[1], c, m), m);
    for (int i = 2; i < l.length; i++) { final Value f = t.part(l[i], c, m); if (!q.add(f)) q = new Merge(v, q.value(), f, m); } return q.value();
  }
  /** The same for a node that knows its parts, see `Forms.TABLE`. */
  static Value of(final Tool t, final Expr e, final Context c, final Moment m) {
    final Expr[] l = e.all; final OpValue v = (OpValue) e.value; t.ticks(l.length - 1); Merge q = new Merge(v, t.go(l[0], c, m), t.go(l[1], c, m), m);
    for (int i = 2; i < l.length; i++) { final Value f = t.go(l[i], c, m); if (!q.add(f)) q = new Merge(v, q.value(), f, m); } return q.value();
  }

  /** What all arguments are: nothing is there yet, numbers, strings, or something else. */
  private static final int NOTHING = 0, NUMBERS = 1, STRINGS = 2, OTHER = 3;
  private static int kind(final Value x) { return x instanceof IntValue ? NUMBERS : x instanceof StringValue ? STRINGS : OTHER; }
  private static int key(final Value x) { return x instanceof IntValue ? ((IntValue) x).val : ((StringValue) x).val.getTok(); }

  /** What TLC's method has made, as long as nothing has come in here. */ private Value same;
  private Value[] domain, values; private int size, kind;
  /** For each argument one more than its place, by its number or that of its name. Three of four are empty at least. */
  private int[] places;

  /** Begins with f @@ g, from TLC's own method. */
  private Merge(final OpValue v, final Value f, final Value g, final Moment m) {
    same = v.eval(new Value[] {f, g}, m.control); final FcnRcdValue r = (FcnRcdValue) same; for (final Value x : r.domain) { final int k = kind(x); if (kind == NOTHING) kind = k; if (kind != k) kind = OTHER; if (kind == OTHER) return; }
    size = r.values.length; domain = Arrays.copyOf(r.domain, Math.max(16, 2 * size)); values = Arrays.copyOf(r.values, domain.length); list();
  }
  private Value value() { return same != null ? same : new FcnRcdValue(Arrays.copyOf(domain, size), Arrays.copyOf(values, size), false); }

  private void list() { places = new int[Integer.highestOneBit(domain.length) * 4]; for (int i = 0; i < size; i++) put(key(domain[i]), i); }
  private int first(final int key) { final int h = key * 0x9E3779B9; return (h ^ h >>> 15) & places.length - 1; }
  private int place(final int key) { for (int h = first(key); ; h = h + 1 & places.length - 1) { final int i = places[h] - 1; if (i < 0 || key(domain[i]) == key) return i; } }
  private void put(final int key, final int i) { int h = first(key); while (places[h] != 0) h = h + 1 & places.length - 1; places[h] = i + 1; }

  /** Puts in what `f` has for new arguments. False, and nothing has happened, if that isn't for here. */
  private boolean add(final Value f) {
    if (!(f instanceof FcnRcdValue || f instanceof RecordValue || f instanceof TupleValue) || kind == OTHER || Foreign.any) return false;
    final FcnRcdValue g = ((FcnRcdValue) f.toFcnRcd()).snapshot(); final Value[] d = g.domain, v = g.values; if (v.length == 0) return true;
    int k = kind; if (d == null) { if (k != NUMBERS && k != NOTHING) return false; k = NUMBERS; } else for (final Value x : d) { if (k == NOTHING) k = kind(x); if (k == OTHER || kind(x) != k) return false; }
    kind = k; same = null;
    for (int i = 0; i < v.length; i++) {
      final Value x = d != null ? d[i] : IntValue.gen(g.intv.low + i); final int key = key(x); if (place(key) >= 0) continue;
      if (size == domain.length) { domain = Arrays.copyOf(domain, 2 * size); values = Arrays.copyOf(values, 2 * size); list(); }
      domain[size] = x; values[size] = v[i]; put(key, size++);
    }
    return true;
  }
}
