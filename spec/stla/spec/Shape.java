package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * The form that the values of a variable had so far. A value of another form goes to TLC's evaluator.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: each variable has a form, sets are one bit for each value of a list, and sequences have room for so many elements.
 */
public final class Shape {
  static final int INT = 0, BOOL = 1, STR = 2, MOD = 3, FCN = 4, SET = 5, HELD = 6, SEQ = 7, RANGE = 8, ANY = 9;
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
  static boolean wide(String s) { for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 255) return true; return false; }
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
    if (Math.max(a.length, b.length) > V.MOST) return null; if (a == b || b.length == 0 && all(a)) return a;
    List<Value> l = new ArrayList<>(Arrays.asList(a)); int i = 0;
    for (Value v : b) {
      int c = 1; for (; i < l.size(); i++) { if (!fits(l.get(i), v)) return null; c = l.get(i).compareTo(v); if (c >= 0) break; }
      if (i < l.size() && c == 0) continue; if (!fits(v, v)) return null; for (Value x : l) if (!fits(x, v)) return null; l.add(i, v);
    }
    if (l.size() == a.length) return a;
    Value[] r = l.toArray(new Value[0]);
    return r.length > V.MOST ? null : r;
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
      return s.even();
    }
    if (v instanceof SetEnumValue) { Value[] l = join(new Value[0], elements((SetEnumValue) v)); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
    return new Shape(Compiler.plain(v) ? ANY : HELD);
  }
  /** The values of a function are often of one kind. Then each of them gets the room that one of them needs: else each would grow on its own, and all code would be made again each time. */
  private Shape even() {
    if (form == V.RECORD || parts.length < 2) return this; Shape u = parts[0]; int n = 0; boolean some = false;
    for (Shape p : parts) { if (p != u) u = join(u, p); n += p.words(); some |= p.numbered(); }
    if (u.holds() || u.numbered() && !some || u.words() * parts.length > (form == V.TUPLE ? n : 2 * n + 8)) return this; Arrays.fill(parts, u); size = -1; return this;
  }
  /** Two forms that have nothing in common. */
  private static Shape mixed(Shape a, Shape b) { return new Shape(a.holds() || b.holds() ? HELD : ANY); }
  /** Tuples of different lengths: room for one element more than any had so far. */
  private static Shape seq(Shape a, Shape b) {
    Shape e = null; int n = 0;
    for (Shape s : new Shape[] {a, b}) { n = Math.max(n, s.kind == SEQ ? s.parts.length : s.parts.length + 1); for (Shape p : s.parts) if (p != null) e = e == null ? p : join(e, p); }
    // Where the elements have numbers, or many words together, one number for all of it is less work.
    if (n > 12 || e != null && (e.holds() || e.kind == ANY || e.words() * n > 24)) return mixed(a, b);
    Shape s = new Shape(SEQ); s.parts = new Shape[n]; Arrays.fill(s.parts, e); return s;
  }
  /** Whether a part of it is kept as TLC's value. */
  boolean holds() { if (kind == HELD) return true; if (parts != null) for (Shape p : parts) if (p != null && p.holds()) return true; return false; }
  /** Whether it can need more room when other states come. */
  boolean grows() { if (kind == SET || kind == SEQ) return true; if (kind == FCN) for (Shape p : parts) if (p.grows()) return true; return false; }
  /** Whether a part of it is the number of a value. */
  boolean numbered() { if (kind == ANY) return true; if (parts != null) for (Shape p : parts) if (p != null && p.numbered()) return true; return false; }
  private boolean tuple() { return kind == SEQ || kind == FCN && form == V.TUPLE; }
  static Shape join(Shape a, Shape b) { return join(a, b, false); }
  /** `last`: what has changed gets a form that has room for all values. */
  static Shape join(Shape a, Shape b, boolean last) {
    if (last && (a.kind == SET || a.kind == SEQ || a.tuple() && b.tuple() && a.parts.length != b.parts.length) && !a.has(b)) return mixed(a, b);
    if (a.tuple() && b.tuple() && (a.kind == SEQ || b.kind == SEQ || a.parts.length != b.parts.length)) return seq(a, b);
    if (a.kind == RANGE && b.kind == RANGE) return a;
    if (a.kind == b.kind) {
      if (a.kind < FCN || a.kind == HELD || a.kind == ANY) return a;
      if (a.kind == SET) { Value[] l = join(a.list, b.list); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
      else if (a.form == b.form && V2.same(a.list, b.list)) { Shape s = new Shape(FCN); s.form = a.form; s.list = a.list; s.parts = new Shape[a.parts.length]; for (int i = 0; i < s.parts.length; i++) s.parts[i] = join(a.parts[i], b.parts[i], last); return s.even(); }
    }
    return mixed(a, b);
  }

  /**
   * What a permutation of model values makes of the values of a form. `to` makes the new value of one, `lists` puts them in order. A form for values of any kind if there is no other.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the form for all that a permutation makes of the values of a form, from src/keys.blood and docs/engine.md, section 15.
   */
  Shape image(java.util.function.UnaryOperator<Value> to, Lists lists) {
    switch (kind) {
      case SET: { List<Value> l = new ArrayList<>(); for (Value v : list) l.add(to.apply(v)); Value[] m = lists.from(l); if (m == null) return new Shape(ANY); if (lists.same(m, list)) return this; Shape s = new Shape(SET); s.list = m; return s; }
      case SEQ: { if (parts.length == 0 || parts[0] == null) return this; Shape e = parts[0].image(to, lists); if (e == parts[0]) return this; Shape s = new Shape(SEQ); s.parts = new Shape[parts.length]; Arrays.fill(s.parts, e); return s; }
      case FCN: {
        Shape s = new Shape(FCN); s.form = form; s.list = list; s.parts = new Shape[parts.length]; boolean other = false; int[] at = null;
        if (form == V.FUNCTION) { List<Value> l = new ArrayList<>(); for (Value v : list) l.add(to.apply(v)); Value[] m = lists.from(l); if (m == null || !lists.same(m, list)) return new Shape(ANY); at = new int[list.length]; for (int i = 0; i < at.length; i++) at[i] = lists.of(list).alike(lists.word(l.get(i))); }
        for (int i = 0; i < parts.length; i++) { int j = at == null ? i : at[i]; if (j < 0) return new Shape(ANY); s.parts[j] = parts[i].image(to, lists); other |= s.parts[j] != parts[j]; } return other ? s : this;
      }
      default: return this;
    }
  }
  /** Room for the values of the other form, too, and this one if it has that already. */
  Shape with(Shape b) { return has(b) ? this : join(this, b); }
  /** Whether all values of the other form have room in this one. */
  private boolean has(Shape b) {
    if (this == b) return true; if (kind == SEQ) { if (!b.tuple() || b.parts.length > parts.length) return false; for (Shape p : b.parts) if (p != null && (parts[0] == null || !parts[0].has(p))) return false; return true; }
    if (kind != b.kind) return false; if (kind == SET) { Value[] l = join(list, b.list); return l != null && l.length == list.length; }
    if (kind != FCN) return true; if (form != b.form || parts.length != b.parts.length || !V2.same(list, b.list)) return false; for (int i = 0; i < parts.length; i++) if (!parts[i].has(b.parts[i])) return false; return true;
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
  private int count() { if (kind == RANGE) return 2; if (kind == SET) return V.words(list.length); if (kind != FCN && kind != SEQ) return 1; int n = kind == SEQ ? 1 : 0; for (Shape p : parts) if (p != null) n += p.words(); return n; }
  V value(int[] next) {
    switch (kind) {
      case INT: return new V.Int(next[0]++);
      case BOOL: return new V.Bool(next[0]++);
      case STR: return new V.Str(next[0]++);
      case MOD: return new V.Mod(next[0]++);
      case SET: { int[] w = new int[V.words(list.length)]; for (int i = 0; i < w.length; i++) w[i] = next[0]++; return new V.Set(list, w); }
      case HELD: return new V.Held(next[0]++);
      case ANY: return new V.Any(next[0]++);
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
      case STR: if (!(v instanceof StringValue) || kept.wide(((StringValue) v).val)) return false; r[at[0]++] = kept.add(((StringValue) v).val); return true;
      case MOD: if (atom(v) != 3) return false; r[at[0]++] = ((ModelValue) v).index; return true;
      case HELD: r[at[0]++] = kept.add(v); return true;
      case ANY: try { r[at[0]++] = kept.terms.of(v); return true; } catch (Code.Ask e) { return false; }
      case RANGE: if (!(v instanceof IntervalValue)) return false; { IntervalValue i = (IntervalValue) v; if ((long) i.high - i.low >= Integer.MAX_VALUE) throw new Code.Ask("an interval that TLC finds too long"); boolean none = i.low > i.high; r[at[0]++] = none ? 1 : i.low; r[at[0]++] = none ? 0 : i.high; return true; }
      case SEQ: {
        if (!(v instanceof TupleValue)) return false;
        Value[] e = ((TupleValue) v).elems;
        if (e.length > parts.length || e.length > 0 && parts[0] == null) return false;
        r[at[0]++] = e.length;
        for (int i = 0; i < parts.length; i++) if (parts[i] != null) { if (i < e.length) { if (!parts[i].write(e[i], r, at, kept)) return false; } else { int n = parts[i].words(); Arrays.fill(r, at[0], at[0] + n, 0); at[0] += n; } }
        return true;
      }
      case SET: try {
        if (!(v instanceof SetEnumValue)) return false;
        Value[] e = elements((SetEnumValue) v); int from = at[0], j = 0; at[0] += V.words(list.length); Arrays.fill(r, from, at[0], 0);
        if (list.length > 8 && atom(list[0]) == 0) { Lists.One o = kept.terms.lists.of(list); for (Value x : e) { int k = o.place(kept.terms.of(x)); if (k < 0) return false; r[from + k / V.EACH] |= 1L << k % V.EACH; } return true; }
        // All members of the list can be compared with each other. So can `x` as soon as it is one of them: equal values have the same form.
        for (Value x : e) { for (; ; j++) { if (j == list.length) return false; Value y = list[j]; if (x == y) break; if (!fits(x, y)) return false; if (y.equals(x)) break; } r[from + j / V.EACH] |= 1L << j % V.EACH; j++; }
        return true;
      } catch (Code.Ask e) { return false; }
      default: { Value[] l = values(v); if (l == null) return false; for (int i = 0; i < parts.length; i++) if (!parts[i].write(l[i], r, at, kept)) return false; return true; }
    }
  }
}
