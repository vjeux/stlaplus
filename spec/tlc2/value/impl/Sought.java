package tlc2.value.impl;

/**
 * Looks for many values in a list that nobody has sorted. For A \cup B, TLC goes through all of A for each member of B, and the same for \cap, \, \subseteq, UNION and x \in A in a filter. With 50,000 members in both that is a billion comparisons, or ten seconds. With a table it takes as long as to read both once.
 *
 * What TLC compares can be noticed: a comparison sorts the parts of a value that nobody has sorted yet, and it fails if two values can't be compared. So the table only answers if no comparison can do either of it: all values are listed and sorted with all of their parts (`Itself`), and TLC can compare each two of them (`Engine.Fits`).
 * Then all that TLC finds out is whether an equal value is there. Everything else stays with TLC's own loop: the order of the members, equal ones that count each time, and the limit for all of them.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: there, sets are always in order, and nobody looks for a value in a list one by one (`member` in src/value.blood).
 */
final class Sought {
  /** Shorter lists are as fast without a table, and so are the first values that somebody looks for: to make it takes as long as to go through the list some times. */
  static final int SHORT = 32; private static final int LEAST = 12;
  private int asked; private Table table; private boolean never;

  /** Whether a value is in this list: 1 yes, 0 no, -1 if TLC has to look. Several workers can ask at once. */
  synchronized int has(final ValueVec l, final Value v) {
    if (never || asked < LEAST && ++asked < LEAST || Mixed.apart || Foreign.any) return -1; final int n = l.size();
    if (table == null) { if (off()) { never = true; return -1; } final Table t = new Table(n); for (int i = 0; i < n; i++) if (!t.fits(l.elementAt(i))) { never = true; return -1; } else t.add(l.elementAt(i)); t.n = n; table = t; }
    // Whoever still adds something to the list has a table of his own, see `union`.
    if (table.n != n || !table.fits(v)) { never = true; table = null; return -1; } return table.at[table.place(v)] != null ? 1 : 0;
  }
  /** The members of these listed sets, each of them once, in the order in which TLC finds them. Null if TLC has to do it in its own way. */
  static ValueVec union(final ValueVec sets) {
    long n = 0; for (int i = 0; i < sets.size(); i++) { final ValueVec l = ((SetEnumValue) sets.elementAt(i)).elems; if (l == null) return null; n += l.size(); } if (n < 100 || n > 1 << 28 || off()) return null;
    final Table t = new Table((int) n); for (int i = 0; i < sets.size(); i++) { final ValueVec l = ((SetEnumValue) sets.elementAt(i)).elems; for (int j = 0; j < l.size(); j++) if (!t.fits(l.elementAt(j))) return null; }
    final ValueVec r = new ValueVec(); for (int i = 0; i < sets.size(); i++) { final ValueVec l = ((SetEnumValue) sets.elementAt(i)).elems; for (int j = 0; j < l.size(); j++) if (t.add(l.elementAt(j))) r.addElement(l.elementAt(j)); } return r;
  }
  private static boolean off() { return Value.coverage || Foreign.any || Mixed.apart || Filled.types() != 1; }

  private static final class Table {
    final Value[] at; private final int mask; int n; private stla.spec.Engine.Fits all; private Value number;
    Table(final int n) { int k = 64; while (k < 2L * n) k *= 2; at = new Value[k]; mask = k - 1; }
    /** Whether TLC can compare it with all that came before, and nobody notices. */
    boolean fits(final Value v) {
      if (all == null && v instanceof IntValue) { number = v; return true; } // of numbers alone, one says it all
      try { if (all == null) { all = new stla.spec.Engine.Fits(); if (number != null && !all.add(number)) return false; } return Itself.clear(v) && all.add(v); } catch (RuntimeException | StackOverflowError e) { return false; }
    }
    int place(final Value v) { int i = mix(hash(v, 4), 0) & mask; while (at[i] != null && !at[i].equals(v)) i = i + 1 & mask; return i; }
    /** False if it is there already. */
    boolean add(final Value v) { final int i = place(v); if (at[i] != null) return false; at[i] = v; return true; }
  }
  /**
   * The same number for equal values. TLC has some of them in several ways: a tuple or a record can be a function, and an interval can be a list. All parts are sorted here, so equal functions have the same values in the same order, and equal sets the same members.
   * `Value.hashCode` won't do: it goes through each member of an interval.
   */
  private static int hash(final Value v, final int deep) {
    if (v instanceof IntValue) return ((IntValue) v).val; if (v instanceof StringValue) return ((StringValue) v).val.getTok(); if (v instanceof ModelValue) return ((ModelValue) v).val.getTok(); if (v instanceof BoolValue) return ((BoolValue) v).val ? 1 : 2; if (deep == 0) return 7;
    if (v instanceof IntervalValue) { final IntervalValue i = (IntervalValue) v; final int n = i.low > i.high ? 0 : i.high - i.low + 1; int h = mix(n, 17); for (int j = 0; j < n && j < 16; j++) h = mix(h, i.low + j); return n == 0 ? h : mix(h, i.high); }
    if (v instanceof SetEnumValue) { final ValueVec l = ((SetEnumValue) v).elems; final int n = l.size(); int h = mix(n, 17); for (int j = 0; j < n && j < 16; j++) h = mix(h, hash(l.elementAt(j), deep - 1)); return n == 0 ? h : mix(h, hash(l.elementAt(n - 1), deep - 1)); }
    final Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : null; if (l == null) return 7; int h = mix(l.length, 19); for (final Value x : l) h = mix(h, hash(x, deep - 1)); return h;
  }
  private static int mix(int h, final int x) { h = (h ^ x) * 0x9E3779B1; return h ^ h >>> 15; }
}
