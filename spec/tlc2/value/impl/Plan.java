package tlc2.value.impl;

import java.util.*;
import util.UniqueString;

/**
 * A value that can be made again, part for part as it is now: with the parts in the order in which they stand, with the same marks, and with one object where it has the same object twice. TLC changes values where they stand: it sorts a set when somebody compares it, and from then on it is
 * another text. What is sorted, with all of its parts, never changes any more, and stays the same object. Only the rest has to be made again, and what that is, is found out once and written down here, with lists of its own. So nobody who gets a value can change it for the others.
 */
public final class Plan {
  private static final int TUPLE = 0, RECORD = 1, SET = 2, FUNCTION = 3;
  /** A part that has to be made each time. `l` has its members or values, and `d` the domain of a function that has a list for it; what stands at the places `at` and `in` of them has to be made, too. */
  private static final class Part {
    final int kind; final boolean sorted; final UniqueString[] names; /** Then nobody moves the names, and all records can have the same list. */ final boolean fixed; final IntervalValue range; final Value[] l, d; final int[] at, in; final Part[] of, its; /** Its number if it stands in several places. */ int number = -1;
    Part(int k, boolean s, UniqueString[] n, IntervalValue r, Value[] l, Value[] d, Part[] of, Part[] its) { kind = k; sorted = s; names = n; fixed = n != null && order(n); range = r; this.l = l; this.d = d; at = places(of); this.of = few(of, at); in = places(its); this.its = few(its, in); }
    private static boolean order(UniqueString[] n) { for (int i = 1; i < n.length; i++) if (n[i - 1].compareTo(n[i]) >= 0) return false; return true; }
    private static int[] places(Part[] p) { int n = 0; if (p != null) for (Part x : p) if (x != null) n++; int[] r = new int[n]; for (int i = 0, j = 0; j < n; i++) if (p[i] != null) r[j++] = i; return r; }
    private static Part[] few(Part[] p, int[] at) { Part[] r = new Part[at.length]; for (int i = 0; i < r.length; i++) r[i] = p[at[i]]; return r; }
  }

  /** The value if nothing in it can change any more. */ private final Value whole; private final Part part; /** How many parts stand in several places. */ private int several;
  /** Only while it is found out what has to be made. */ private Map<Value, Part> had; private int left, deep; private boolean other; /** What is nested deeper is not made again: the stack could end. */ private static final int DEEP = 1000;
  private Plan(Value v, int most) { had = new IdentityHashMap<>(); left = most; part = part(v); whole = part == null ? v : null; had = null; }

  /** Null if there is something in it that TLC lists later, if more than so many parts would have to be made, or if it is nested too deeply. */
  public static Plan of(Value v, int most) { Plan a = new Plan(v, most); return a.other ? null : a; }
  public Value make() { return whole != null ? whole : make(part, several == 0 ? null : new Value[several]); }

  private static Value make(Part p, Value[] made) {
    if (p.number >= 0 && made[p.number] != null) return made[p.number]; Value[] l = p.l.clone(), d = p.d == null ? null : p.d.clone(); Value r;
    for (int i = 0; i < p.at.length; i++) l[p.at[i]] = make(p.of[i], made); for (int i = 0; i < p.in.length; i++) d[p.in[i]] = make(p.its[i], made);
    switch (p.kind) {
      case TUPLE: r = new TupleValue(l); break;
      case RECORD: r = new RecordValue(p.fixed ? p.names : p.names.clone(), l, p.sorted); break;
      case SET: r = new SetEnumValue(l, p.sorted); break;
      default: r = p.range != null ? new FcnRcdValue(p.range, l) : new FcnRcdValue(d, l, p.sorted);
    }
    if (p.number >= 0) made[p.number] = r; return r;
  }

  /** What has to be made for this value; null if it never changes. The parts come first: so each of them is looked at once, and not again for everything that it stands in. */
  private Part part(Value v) {
    if (other || v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue || v instanceof IntervalValue) return null;
    TupleValue t = v instanceof TupleValue ? (TupleValue) v : null; RecordValue q = v instanceof RecordValue ? (RecordValue) v : null; SetEnumValue s = v instanceof SetEnumValue ? (SetEnumValue) v : null; FcnRcdValue f = v instanceof FcnRcdValue ? (FcnRcdValue) v : null;
    if (t != null ? t.whole != 0 || t.plain : q != null ? q.whole != 0 || q.plain : s != null ? s.whole != 0 || s.plain : f != null && (f.whole != 0 || f.plain)) return null;
    if (t == null && q == null && s == null && f == null) { other = true; return null; }
    Part p = had.get(v); if (p != null) { if (p.number < 0) p.number = several++; return p; } if (++deep > DEEP) { other = true; return null; }
    if (q != null) q = q.snapshot(); if (f != null) f = f.snapshot(); // another worker can have a part of it, too, and be sorting it now: then this is a copy from before or after that
    boolean sorted = q != null ? q.isNormalized() : f != null ? f.isNormalized() : v.isNormalized(); Value[] l = t != null ? t.elems.clone() : q != null ? q.values.clone() : s != null ? s.elems.toArray() : f.values.clone(), d = f == null || f.domain == null ? null : f.domain.clone(); Part[] of = parts(l), its = d == null ? null : parts(d); deep--; if (other) return null;
    if (of == null && its == null && (t != null || sorted)) { Itself.clear(v); return null; }
    if (--left < 0) { other = true; return null; }
    had.put(v, p = new Part(t != null ? TUPLE : q != null ? RECORD : s != null ? SET : FUNCTION, sorted, q == null ? null : q.names.clone(), f == null ? null : f.intv, l, d, of, its)); return p;
  }
  private Part[] parts(Value[] l) { Part[] r = null; for (int i = 0; i < l.length && !other; i++) { Part p = part(l[i]); if (p != null) { if (r == null) r = new Part[l.length]; r[i] = p; } } return r; }
}
