package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/** The form that the values of a variable had so far. A value of another form goes to TLC's evaluator. */
public final class Shape {
  static final int INT = 0, BOOL = 1, STR = 2, MOD = 3, FCN = 4, SET = 5, HELD = 6, SEQ = 7, RANGE = 8;
  int kind, form;
  Value[] list;
  Shape[] parts;
  Shape(int kind) { this.kind = kind; }

  /** 1 numbers, 2 strings, 3 untyped model values, 0 anything else. */
  static int atom(Value v) { return v instanceof IntValue ? 1 : v instanceof StringValue ? 2 : v instanceof ModelValue && ((ModelValue) v).type == 0 ? 3 : 0; }
  /** An interval that nobody may list while code is made: that would take all of the memory. */
  public static boolean long_(Value v) { return v instanceof IntervalValue && (long) ((IntervalValue) v).high - ((IntervalValue) v).low >= 1 << 20; }
  /** TLC's fingerprint takes the low eight bits of each character. So two states that differ only in the others are one state for TLC, and here they would be two. */
  static boolean wide(Value v) {
    if (v instanceof StringValue) return wide(((StringValue) v).val.toString());
    if (v instanceof IntervalValue) return (long) ((IntervalValue) v).high - ((IntervalValue) v).low > 100000; // its fingerprint takes all members
    if (v instanceof TupleValue) return wide(((TupleValue) v).elems);
    if (v instanceof RecordValue) { for (util.UniqueString s : ((RecordValue) v).names) if (wide(s.toString())) return true; return wide(((RecordValue) v).values); }
    if (v instanceof FcnRcdValue) return ((FcnRcdValue) v).domain != null && wide(((FcnRcdValue) v).domain) || wide(((FcnRcdValue) v).values);
    return v instanceof SetEnumValue && wide(((SetEnumValue) v).elems.toArray());
  }
  private static boolean wide(Value[] l) { for (Value v : l) if (wide(v)) return true; return false; }
  private static boolean wide(String s) { for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 255) return true; return false; }
  /** Whether TLC can compare two values without an error, whatever is in them. They are sorted already. */
  static boolean fits(Value a, Value b) {
    int k = atom(a);
    if (k != 0 || atom(b) != 0) return k == atom(b);
    if (a instanceof BoolValue) return b instanceof BoolValue;
    if (a instanceof TupleValue && b instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = ((TupleValue) b).elems; return x.length != y.length ? parts(x) && parts(y) : pairs(x, y); }
    if (a instanceof RecordValue && b instanceof RecordValue) { RecordValue x = (RecordValue) a, y = (RecordValue) b; if (!x.isNormalized() || !y.isNormalized()) return false; if (!Arrays.equals(x.names, y.names)) return parts(x.values) && parts(y.values); return pairs(x.values, y.values); }
    if (a instanceof SetEnumValue && b instanceof SetEnumValue) { if (!a.isNormalized() || !b.isNormalized()) return false; for (Value x : elements((SetEnumValue) a)) for (Value y : elements((SetEnumValue) b)) if (!fits(x, y)) return false; return parts(elements((SetEnumValue) a)) && parts(elements((SetEnumValue) b)); }
    return false;
  }
  private static boolean parts(Value[] l) { for (Value v : l) if (!fits(v, v)) return false; return true; }
  private static boolean pairs(Value[] a, Value[] b) { for (int i = 0; i < a.length; i++) if (!fits(a[i], b[i])) return false; return true; }
  /** Whether the members of a list fit together. */
  static boolean all(Value[] l) { for (int i = 0; i < l.length; i++) for (int j = i == 0 ? 0 : i - 1; j < i + 1; j++) if (!fits(l[j], l[i])) return false; for (Value a : l) if (!fits(a, l[0])) { for (Value x : l) for (Value y : l) if (!fits(x, y)) return false; return true; } return true; }
  static boolean atoms(Value[] l) { for (Value v : l) if (atom(v) == 0 || atom(v) != atom(l[0])) return false; return true; }

  /** The list of both, in TLC's order; null if it can't be put in order or is too long. */
  static Value[] join(Value[] a, Value[] b) {
    if (Math.max(a.length, b.length) > 63) return null;
    List<Value> l = new ArrayList<>(Arrays.asList(a));
    for (Value v : b) { int i = 0, c = 1; for (Value x : l) if (!fits(x, v)) return null; if (!fits(v, v)) return null; while (i < l.size() && (c = l.get(i).compareTo(v)) < 0) i++; if (i == l.size() || c != 0) l.add(i, v); }
    Value[] r = l.toArray(new Value[0]);
    return r.length > 63 ? null : r;
  }
  static Value[] elements(SetEnumValue s) { V2.sorted(s); return s.elems.toArray(); }

  static Shape of(Value v) { return wide(v) ? new Shape(HELD) : any(v); }
  private static Shape any(Value v) {
    if (v instanceof IntValue) return new Shape(INT);
    if (v instanceof BoolValue) return new Shape(BOOL);
    if (v instanceof StringValue) return new Shape(STR);
    if (atom(v) == 3) return new Shape(MOD);
    if (v instanceof IntervalValue) return new Shape(RANGE);
    V.Fcn f = V2.open(v);
    if (f != null) {
      Shape s = new Shape(FCN); s.form = f.kind; s.list = f.dom; s.parts = new Shape[f.vals.length];
      for (int i = 0; i < f.vals.length; i++) s.parts[i] = any(((V.Known) f.vals[i]).v);
      return s;
    }
    if (v instanceof SetEnumValue) { Value[] l = join(new Value[0], elements((SetEnumValue) v)); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
    return new Shape(HELD);
  }
  /** Tuples of different lengths: room for one element more than any had so far. */
  private static Shape seq(Shape a, Shape b) {
    Shape e = null; int n = 0;
    for (Shape s : new Shape[] {a, b}) { n = Math.max(n, s.kind == SEQ ? s.parts.length : s.parts.length + 1); for (Shape p : s.parts) if (p != null) e = e == null ? p : join(e, p); }
    if (n > 12 || e != null && e.holds()) return new Shape(HELD);
    Shape s = new Shape(SEQ); s.parts = new Shape[n]; Arrays.fill(s.parts, e); return s;
  }
  /** Whether a part of it is kept as TLC's value. */
  boolean holds() { if (kind == HELD) return true; if (parts != null) for (Shape p : parts) if (p != null && p.holds()) return true; return false; }
  private boolean tuple() { return kind == SEQ || kind == FCN && form == V.TUPLE; }
  static Shape join(Shape a, Shape b) {
    if (a.tuple() && b.tuple() && (a.kind == SEQ || b.kind == SEQ || a.parts.length != b.parts.length)) return seq(a, b);
    if (a.kind == RANGE && b.kind == RANGE) return a;
    if (a.kind == b.kind) {
      if (a.kind < FCN || a.kind == HELD) return a;
      if (a.kind == SET) { Value[] l = join(a.list, b.list); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
      else if (a.form == b.form && V2.same(a.list, b.list)) { Shape s = new Shape(FCN); s.form = a.form; s.list = a.list; s.parts = new Shape[a.parts.length]; for (int i = 0; i < s.parts.length; i++) s.parts[i] = join(a.parts[i], b.parts[i]); return s; }
    }
    return new Shape(HELD);
  }

  /** The values of a function, record or tuple that has this form and domain, else null. */
  private Value[] values(Value v) {
    if (v instanceof TupleValue) { Value[] l = ((TupleValue) v).elems; return form == V.TUPLE && l.length == parts.length ? l : null; }
    if (v instanceof RecordValue) {
      RecordValue q = (RecordValue) v; V2.sorted(q);
      if (form != V.RECORD || q.names.length != list.length) return null;
      for (int i = 0; i < list.length; i++) if (!q.names[i].equals(((StringValue) list[i]).val)) return null;
      return q.values;
    }
    if (v instanceof FcnRcdValue) {
      FcnRcdValue f = (FcnRcdValue) v; V2.sorted(f);
      if (f.intv != null) return form == V.INTERVAL && f.intv.size() == f.values.length && f.values.length == list.length && (list.length == 0 || f.intv.low == ((IntValue) list[0]).val) ? f.values : null;
      return form == V.FUNCTION && (f.domain == list || f.domain.length > 0 && V2.same(f.domain, list)) ? f.values : null;
    }
    return null;
  }
  private int size = -1;
  int words() { return size >= 0 ? size : (size = count()); }
  private int count() { if (kind == RANGE) return 2; if (kind != FCN && kind != SEQ) return 1; int n = kind == SEQ ? 1 : 0; for (Shape p : parts) if (p != null) n += p.words(); return n; }
  V value(int[] next) {
    switch (kind) {
      case INT: return new V.Int(next[0]++);
      case BOOL: return new V.Bool(next[0]++);
      case STR: return new V.Str(next[0]++);
      case MOD: return new V.Mod(next[0]++);
      case SET: return new V.Set(list, next[0]++);
      case HELD: return new V.Held(next[0]++);
      case RANGE: { int r = next[0]; next[0] += 2; return new V.Range(r, r + 1); }
      case SEQ: { int n = next[0]++; V[] v = new V[parts.length == 0 || parts[0] == null ? 0 : parts.length]; for (int i = 0; i < v.length; i++) v[i] = parts[i].value(next); return new V.Seq(n, v); }
      default: { V[] v = new V[parts.length]; for (int i = 0; i < v.length; i++) v[i] = parts[i].value(next); return new V.Fcn(form, list, v); }
    }
  }
  /** Writes a value into registers; false if it has another form. */
  boolean write(Value v, long[] r, int[] at, Kept kept) {
    switch (kind) {
      case INT: if (!(v instanceof IntValue)) return false; r[at[0]++] = ((IntValue) v).val; return true;
      case BOOL: if (!(v instanceof BoolValue)) return false; r[at[0]++] = ((BoolValue) v).val ? 1 : 0; return true;
      case STR: if (!(v instanceof StringValue) || wide(v)) return false; r[at[0]++] = kept.add(((StringValue) v).val); return true;
      case MOD: if (atom(v) != 3) return false; r[at[0]++] = ((ModelValue) v).index; return true;
      case HELD: r[at[0]++] = kept.add(v); return true;
      case RANGE: if (!(v instanceof IntervalValue)) return false; { IntervalValue i = (IntervalValue) v; if ((long) i.high - i.low >= Integer.MAX_VALUE) throw new Code.Ask("an interval that TLC finds too long"); boolean none = i.low > i.high; r[at[0]++] = none ? 1 : i.low; r[at[0]++] = none ? 0 : i.high; return true; }
      case SEQ: {
        if (!(v instanceof TupleValue)) return false;
        Value[] e = ((TupleValue) v).elems;
        if (e.length > parts.length || e.length > 0 && parts[0] == null) return false;
        r[at[0]++] = e.length;
        for (int i = 0; i < parts.length; i++) if (parts[i] != null) { if (i < e.length) { if (!parts[i].write(e[i], r, at, kept)) return false; } else { int n = parts[i].words(); Arrays.fill(r, at[0], at[0] + n, 0); at[0] += n; } }
        return true;
      }
      case SET: {
        if (!(v instanceof SetEnumValue)) return false;
        Value[] e = elements((SetEnumValue) v); long bits = 0; int j = 0;
        // All members of the list can be compared with each other. So can `x` as soon as it is one of them: equal values have the same form.
        for (Value x : e) { for (; ; j++) { if (j == list.length) return false; Value y = list[j]; if (x == y) break; if (!fits(x, y)) return false; if (y.equals(x)) break; } bits |= 1L << j++; }
        r[at[0]++] = bits; return true;
      }
      default: { Value[] l = values(v); if (l == null) return false; for (int i = 0; i < parts.length; i++) if (!parts[i].write(l[i], r, at, kept)) return false; return true; }
    }
  }
}
