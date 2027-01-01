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
  static final int INT = 0, BOOL = 1, STR = 2, MOD = 3, FCN = 4, SET = 5, HELD = 6, SEQ = 7, RANGE = 8, ANY = 9, /** One of some values, see `V.Place`: only its place in their list stands in the row. */ ONE = 10,
      /** A set of at most `most` sets, whose members are in `list`: how many there are, and one word of bits for each, see `V.Few`. */ SETS = 11,
      /** Only for what is wanted of an expression, see `Compiler.goal`: a set, each member of it for the form in `parts`. */ EACH = 12, /** Only for operators that use themselves: a set that TLC may keep as it was written, see `V.Loose`. */ LOOSE = 13;
  /** For LOOSE: values for all that such a set may be made of, see `V.Loose`. */ Value[] from;
  int kind, form, most;
  Value[] list;
  Shape[] parts;
  /** INT: all numbers that have a place. Every next state is tested for that, so the code can count on it. Behind the end of a sequence there are zeros, so 0 is always in the range of an element. */
  long lo = Integer.MIN_VALUE, hi = Integer.MAX_VALUE;
  Shape(int kind) { this.kind = kind; }
  static Shape number(long lo, long hi) { Shape s = new Shape(INT); s.lo = lo; s.hi = hi; return s; }
  /** How often it got more room because a value had none, and the same for the members of the sets in a set of sets, see `widen`. */ int times, inner;
  /** Counted as widened as often as the two that it was made of. */
  private static Shape often(Shape r, Shape a, Shape b) { if (r != a && r != b) { r.times = Math.max(a.times, b.times); r.inner = Math.max(a.inner, b.inner); } return r; }
  boolean bounded() { return kind == INT && (lo > Integer.MIN_VALUE || hi < Integer.MAX_VALUE); }
  /** Whether a number in it has a range. */
  boolean limits() { if (limits == 0) { boolean r = bounded(); if (parts != null) for (Shape p : parts) r |= p != null && p.limits(); limits = (byte) (r ? 1 : 2); } return limits == 1; }
  private byte limits;
  /** The same for an element of a sequence. */
  Shape element() { if (!limits()) return this; if (kind == INT) return lo <= 0 && hi >= 0 ? this : number(Math.min(lo, 0), Math.max(hi, 0)); Shape s = new Shape(kind); s.form = form; s.list = list; s.parts = new Shape[parts.length]; for (int i = 0; i < parts.length; i++) s.parts[i] = parts[i] == null ? null : i > 0 && parts[i] == parts[i - 1] ? s.parts[i - 1] : parts[i].element(); return s; }

  /** 1 numbers, 2 strings, 3 untyped model values, less than 0 the model values of a type such as `T_a`, each type has its number, 0 anything else. */
  static int atom(Value v) { return v instanceof IntValue ? 1 : v instanceof StringValue ? 2 : v instanceof ModelValue ? ((ModelValue) v).type == 0 ? 3 : -((ModelValue) v).type : 0; }
  /** Whether one of the numbers of `atom` is that of a model value. */
  static boolean model(int atom) { return atom == 3 || atom < 0; }
  /** Whether TLC can compare a model value of one kind with a value of another one: a model value without a type with everything, one with a type only with its own type and with those that have none. */
  static boolean meets(int a, int b) { return a == b || a == 3 || b == 3; }
  /** An interval that nobody may list while code is made: that would take all of the memory. */
  public static boolean long_(Value v) { return v instanceof IntervalValue && (long) ((IntervalValue) v).high - ((IntervalValue) v).low >= 1 << 20; }
  /** TLC's fingerprint takes the low eight bits of each character. So two states that differ only in the others are one state for TLC, and here they would be two. */
  static boolean wide(Value v) {
    if (v instanceof StringValue) return ((StringValue) v).val.wide();
    if (v instanceof IntervalValue) return (long) ((IntervalValue) v).high - ((IntervalValue) v).low > 100000; // its fingerprint takes all members
    if (v instanceof TupleValue) return wide(((TupleValue) v).elems);
    if (v instanceof RecordValue) { for (util.UniqueString s : ((RecordValue) v).names) if (s.wide()) return true; return wide(((RecordValue) v).values); }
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
  /** The same for the arguments of a function, where model values can stand in front of others: TLC can compare them with everything, and puts them first. Nodes and a "client" are such a domain, as the processes of a PlusCal algorithm often are. */
  static boolean domain(Value[] l) { int k = 0; while (k < l.length && atom(l[k]) == 3) k++; return all(k == 0 ? l : Arrays.copyOfRange(l, k, l.length)); }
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

  /** MOD: the type of the model values, as `atom` has it. */
  int type = 3;
  static Shape models(int type) { Shape s = new Shape(MOD); s.type = type; return s; }
  static Shape models(Value v) { return models(atom(v)); }
  static Shape of(Value v) { return wide(v) ? new Shape(HELD) : any(v); }
  private static Shape any(Value v) {
    if (v instanceof IntValue) return new Shape(INT);
    if (v instanceof BoolValue) return new Shape(BOOL);
    if (v instanceof StringValue) return new Shape(STR);
    if (model(atom(v))) return models(v);
    if (v instanceof IntervalValue) return new Shape(RANGE);
    V.Fcn f = V2.open(v);
    if (f != null) {
      Shape s = new Shape(FCN); s.form = f.kind; s.list = f.dom; s.parts = new Shape[f.vals.length];
      for (int i = 0; i < f.vals.length; i++) s.parts[i] = any(((V.Known) f.vals[i]).v);
      return s.even();
    }
    if (v instanceof SetEnumValue) { Value[] l = join(new Value[0], elements((SetEnumValue) v)); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
    return new Shape(Terms.keeps(v) ? ANY : HELD);
  }
  /** The values of a function are often of one kind. Then each of them gets the room that one of them needs: else each would grow on its own, and all code would be made again each time. */
  private Shape even() {
    if (form == V.RECORD || parts.length < 2) return this; Shape u = parts[0]; int n = 0; boolean some = false;
    for (Shape p : parts) { if (p != u) u = join(u, p); n += p.words(); some |= p.numbered(); }
    if (u.holds() || u.numbered() && !some || u.words() * parts.length > (form == V.TUPLE ? n : 2 * n + 8)) return this; Arrays.fill(parts, u); size = -1; return this;
  }
  static Shape each(Shape s) { if (s == null) return null; Shape r = new Shape(EACH); r.parts = new Shape[] {s}; return r; }
  static Shape few(Value[] l, int most) { Shape s = new Shape(SETS); s.list = l; s.most = most; return s; }
  /** The members of all sets in a list, if it only has sets that TLC has listed; null if one is something else, or if there are more than one word has bits for. */
  static Value[] inner(Value[] l) { Value[] r = new Value[0]; for (Value v : l) if (!(v instanceof SetEnumValue) || (r = join(r, elements((SetEnumValue) v))) == null || r.length > V.EACH) return null; return r; }
  /** Room for all sets of the first form and the second one. If a set has got larger, there is room for twice as many. */
  private static Shape sets(Shape a, Shape b) {
    if (a.kind != SETS) return sets(b, a); int n = b.kind == SETS ? b.most : b.list.length; Value[] x = b.kind == SETS ? b.list : inner(b.list), l = x == null ? null : join(a.list, x); if (n > a.most) n = Math.max(n, 2 * a.most);
    if (l == null || l.length > V.EACH || !room(Math.max(n, a.most), l.length)) return new Shape(ANY); return n <= a.most && l.length == a.list.length ? a : few(l, Math.max(n, a.most));
  }
  /** Whether a part of it has the form `SETS`. That can't stand behind the end of a sequence. */
  private boolean sets() { if (kind == SETS) return true; if (parts != null) for (Shape p : parts) if (p != null && p.sets()) return true; return false; }
  /** Two forms that have nothing in common. */
  private static Shape mixed(Shape a, Shape b) { return new Shape(a.holds() || b.holds() ? HELD : ANY); }
  /** Tuples of different lengths: room for one element more than any had so far. */
  private static Shape seq(Shape a, Shape b) {
    Shape e = null; int n = 0;
    for (Shape s : new Shape[] {a, b}) { n = Math.max(n, s.kind == SEQ ? s.parts.length : s.parts.length + 1); for (Shape p : s.parts) if (p != null) e = e == null ? p : join(e, p); }
    // Where the elements have numbers, or many words together, one number for all of it is less work.
    if (e != null && !row(n, e)) return often(mixed(a, b), a, b);
    Shape s = new Shape(SEQ); s.parts = new Shape[n]; Arrays.fill(s.parts, e == null ? null : e.element()); return often(s, a, b);
  }
  /**
   * How many bits a value of this form takes in blood-tla: those of an element and of all of a sequence, or a set of sets, decide whether it has a form of its own.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `width`, `row_of`, `WORD` and `WIDEST`, from src/shape.blood.
   */
  int bits() { switch (kind) { case INT: return width((long) hi - lo + 1); case MOD: return width(tlc2.value.impl.ModelValue.mvs == null ? 0 : tlc2.value.impl.ModelValue.mvs.length); case BOOL: return 1; case ONE: return width(list.length); case SET: return list.length; case FCN: { int n = 0; for (Shape p : parts) n += p == null ? 0 : p.bits(); return n; } case SEQ: return width(parts.length + 1) + (parts.length == 0 || parts[0] == null ? 0 : parts.length * parts[0].bits()); case SETS: return width(most + 1) + most * list.length; default: return 32; } }
  /** The bits that so many different values need. */
  static int width(long n) { return n <= 1 ? 0 : 64 - Long.numberOfLeadingZeros(n - 1); }
  static final int WORD = 64, WIDEST = 256;
  /** Whether there is room for so many parts with so many bits each, and for how many there are. */
  static boolean room(int most, int bits) { return bits <= WORD && width(most + 1L) + (long) most * bits <= WIDEST; }
  /** Whether there is room for so many of them in a row. */
  static boolean row(int most, Shape e) { return e.kind != FCN && e.kind != ANY && e.kind != HELD && !e.sets() && room(most, e.bits()); }
  /**
   * How many words of 64 bits a state of these forms takes in blood-tla, where no part crosses a word: what costs none of them more is room for nothing.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `place`, `settle` and `leaf_at`, from src/shape.blood.
   */
  static long place(Shape[] l) { long used = 0; for (Shape s : l) if (s != null) used = s.settle(used); return used == 0 ? 1 : (used + WORD - 1) / WORD; }
  private long settle(long used) {
    if (kind == FCN) { for (Shape p : parts) if (p != null) used = p.settle(used); return used; } int all = bits(); if (all == 0) return used;
    boolean counted = kind == SEQ || kind == SETS; int most = kind == SEQ ? parts.length : this.most, head = all <= WORD ? all : counted ? width(most + 1L) : WORD; if (used % WORD + head > WORD) used = (used + WORD - 1) / WORD * WORD; if (all <= WORD || !counted) return used + all;
    int each = kind == SEQ ? parts[0].bits() : list.length; long first = (WORD - used % WORD - head) / each; if (most <= first) return used + head + (long) most * each; long k = most - 1 - first; return (used / WORD + 1 + k / (WORD / each)) * WORD + k % (WORD / each) * each + each;
  }
  /** Whether a part of it is kept as TLC's value. */
  boolean holds() { if (kind == HELD) return true; if (parts != null) for (Shape p : parts) if (p != null && p.holds()) return true; return false; }
  /** Whether a part of it is the number of a value. */
  boolean numbered() { if (kind == ANY) return true; if (parts != null) for (Shape p : parts) if (p != null && p.numbered()) return true; return false; }
  private boolean tuple() { return kind == SEQ || kind == FCN && form == V.TUPLE; }
  /**
   * So many values can be in a list of this kind.
   *
   * The design of ONE follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: docs/engine.md, section 2.
   */
  static final int FEW = 256;
  /** All of these values in TLC's order, each of them once. Null if TLC can't compare them, if there are too many, or if two equal ones are written in different ways. */
  static Value[] few(List<Value> l) {
    List<Value> r = new ArrayList<>(); if (l.size() > 1 << 14) return null; for (Value v : l) if (!Compiler.plain(v) || !Print.can(v)) return null; if (!Questions.near(l.toArray(new Value[0]))) return null;
    for (Value v : l) { int lo = 0, hi = r.size(), c = 1; while (lo < hi) { int m = lo + hi >>> 1; c = v.compareTo(r.get(m)); if (c == 0) { if (!Questions.written(v, r.get(m))) return null; break; } if (c < 0) hi = m; else lo = m + 1; } if (c == 0 && lo < hi) continue; if (r.size() == FEW) return null; r.add(lo, v); }
    return r.toArray(new Value[0]);
  }
  private static Shape one(Value[] l) { if (l == null || l.length == 0) return new Shape(ANY); Shape s = new Shape(ONE); s.list = l; return s; }
  static List<Value> both(Value[] a, Value... b) { List<Value> l = new ArrayList<>(Arrays.asList(a)); l.addAll(Arrays.asList(b)); return l; }
  /**
   * The form of a variable after a value of it had no place. All parts of the form that was too small get the new one, so nobody learns the same thing for each argument of a function. A number gets 8 bits, then 32. A list takes in the new values, and a
   * sequence or a set of sets has room for twice as many; the second time, both become the number of the value. So the rows are only written again a few times for each form.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `widen`, `wider`, `same_form` and `replaced`, from src/shape.blood.
   */
  Shape widen(Value v, Kept kept) {
    Shape s = this; Value x = v; int depth = 0; boolean of = false;
    look: while (true) {
      if (s.kind == FCN) { Value[] l = s.values(x); if (l != null) for (int i = 0; i < l.length; i++) if (!s.parts[i].fits(l[i], kept)) { x = l[i]; s = s.parts[i]; depth++; continue look; } }
      if (s.kind == SEQ && x instanceof TupleValue && ((TupleValue) x).elems.length <= s.parts.length && s.parts[0] != null) for (Value y : ((TupleValue) x).elems) if (!s.parts[0].fits(y, kept)) { x = y; s = s.parts[0]; depth++; continue look; }
      of = s.kind == SETS && x instanceof SetEnumValue && elements((SetEnumValue) x).length <= s.most; break;
    }
    Shape by = s.wider(x, of); if (by.kind == s.kind && by.kind != INT || by.kind == INT && s.kind == INT) { by.times = s.times + (of ? 0 : 1); by.inner = s.inner + (of ? 1 : 0); } return replaced(s, by, 0, depth);
  }
  private boolean fits(Value v, Kept kept) { return write(v, new long[words()], new int[1], kept); }
  /** `of`: a member of one of its sets has no place. */
  private Shape wider(Value v, boolean of) {
    if (kind == ANY || wide(v) || !Terms.keeps(v)) return new Shape(HELD); if (!Compiler.plain(v)) return new Shape(ANY); boolean first = times == 0;
    if (kind == INT && v instanceof IntValue) { int k = ((IntValue) v).val; long l = Math.min(lo, k), h = Math.max(hi, k); if (first && l >= 0 && h <= 255) return number(0, 255); if (first && l >= -128 && h <= 127) return number(-128, 127); return new Shape(INT); }
    if (first && kind == ONE) return one(few(both(list, v)));
    if (first && kind == SET && v instanceof SetEnumValue) { Value[] l = join(list, elements((SetEnumValue) v)); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
    // A sequence gets twice the room, and the same once more: the first form is often a guess.
    if (times < 2 && kind == SEQ && v instanceof TupleValue && parts.length > 0 && parts[0] != null) { int n = Math.max(((TupleValue) v).elems.length, 2 * parts.length); if (row(n, parts[0])) { Shape s = new Shape(SEQ); s.parts = new Shape[n]; Arrays.fill(s.parts, parts[0]); return s; } }
    if (kind == SETS && v instanceof SetEnumValue && (of ? inner == 0 : first)) { Value[] e = elements((SetEnumValue) v), l = list; int n = of ? most : Math.max(e.length, 2 * most); if (of) { Value[] y = inner(e); l = y == null ? null : join(list, y); } if (l != null && l.length <= V.EACH && room(n, l.length)) return few(l, n); }
    return new Shape(ANY);
  }
  /** Whether the same words mean the same values in both. */
  static boolean alike(Shape[] a, Shape[] b) { if (a == null || b == null || a.length != b.length) return false; for (int i = 0; i < a.length; i++) if (!alike(a[i], b[i])) return false; return true; }
  private static boolean alike(Shape a, Shape b) { return a == b || a != null && b != null && a.same(b) && (a.kind != FCN || a.form == b.form && V2.same(a.list, b.list) && alike(a.parts, b.parts)) && (a.kind != SEQ || alike(a.parts, b.parts)); }
  /** Whether it is the same form: for functions, only the domain counts. */
  private boolean same(Shape t) {
    if (this == t) return true; if (kind != t.kind) return false; switch (kind) { case INT: return lo == t.lo && hi == t.hi; case MOD: return type == t.type; case ONE: case SET: return V2.same(list, t.list); case SETS: return most == t.most && V2.same(list, t.list); case SEQ: return parts.length == t.parts.length && (parts.length == 0 || parts[0] == t.parts[0] || parts[0] != null && t.parts[0] != null && parts[0].same(t.parts[0])); case FCN: return form == t.form && parts.length == t.parts.length && V2.same(list, t.list); default: return true; }
  }
  /** With `by` in place of everything that has the form of `node`, functions only at the same depth. */
  private Shape replaced(Shape node, Shape by, int d, int depth) {
    if (same(node) && (kind != FCN || d == depth)) return by; if (kind == SEQ && parts.length > 0 && parts[0] != null) { Shape e = parts[0].replaced(node, by, d + 1, depth); if (e == parts[0]) return this; if (e.kind == HELD) return e; if (!row(parts.length, e)) return new Shape(ANY); Shape s = new Shape(SEQ); s.parts = new Shape[parts.length]; Arrays.fill(s.parts, e.element()); s.times = times; return s; }
    if (kind != FCN) return this; Shape s = new Shape(FCN); s.form = form; s.list = list; s.parts = parts.clone(); boolean other = false; for (int i = 0; i < parts.length; i++) { s.parts[i] = i > 0 && parts[i] == parts[i - 1] ? s.parts[i - 1] : parts[i].replaced(node, by, d + 1, depth); other |= s.parts[i] != parts[i]; } return other ? s : this;
  }
  /** Room for the values of both. */
  static Shape join(Shape a, Shape b) { return often(joined(a, b), a, b); }
  private static Shape joined(Shape a, Shape b) {
    if (a.tuple() && b.tuple() && (a.kind == SEQ || b.kind == SEQ || a.parts.length != b.parts.length)) return seq(a, b);
    if (a.kind == RANGE && b.kind == RANGE) return a; if (a.kind == SETS && (b.kind == SETS || b.kind == SET) || a.kind == SET && b.kind == SETS) return sets(a, b);
    if (a.kind == b.kind) {
      if (a.kind == INT) return a.has(b) ? a : b.has(a) ? b : number(Math.min(a.lo, b.lo), Math.max(a.hi, b.hi)); if (a.kind == MOD && a.type != b.type) return mixed(a, b); if (a.kind < FCN || a.kind == HELD || a.kind == ANY) return a; if (a.kind == ONE) return one(few(both(a.list, b.list)));
      if (a.kind == SET) { Value[] l = join(a.list, b.list); if (l != null) { Shape s = new Shape(SET); s.list = l; return s; } }
      else if (a.form == b.form && V2.same(a.list, b.list)) { Shape s = new Shape(FCN); s.form = a.form; s.list = a.list; s.parts = new Shape[a.parts.length]; for (int i = 0; i < s.parts.length; i++) s.parts[i] = join(a.parts[i], b.parts[i]); return s.even(); }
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
      case ONE: { List<Value> l = new ArrayList<>(); boolean other = false; for (Value v : list) { Value w = to.apply(v); other |= w != v; l.add(w); } if (!other) return this; Value[] m = few(l); return m == null ? new Shape(ANY) : lists.same(m, list) ? this : one(m); }
      case SETS: return new Shape(ANY);
      default: return this;
    }
  }
  /** Room for the values of the other form, too, and this one if it has that already. */
  Shape with(Shape b) { return has(b) ? this : join(this, b); }
  /** Whether all values of the other form have room in this one. */
  private boolean has(Shape b) {
    if (this == b) return true; if (kind == SEQ) { if (!b.tuple() || b.parts.length > parts.length) return false; for (Shape p : b.parts) if (p != null && (parts[0] == null || !parts[0].has(p))) return false; return true; }
    if (kind == SETS && (b.kind == SET || b.kind == SETS)) return sets(this, b) == this; if (kind != b.kind || kind == MOD && type != b.type) return false; if (kind == INT) return lo <= b.lo && hi >= b.hi; if (kind == ONE) { Value[] l = few(both(list, b.list)); return l != null && l.length == list.length; } if (kind == SET) { Value[] l = join(list, b.list); return l != null && l.length == list.length; }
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
  private int count() { if (kind == RANGE) return 2; if (kind == SETS) return 1 + most; if (kind == SET || kind == LOOSE) return V.words(list.length); if (kind != FCN && kind != SEQ) return 1; int n = kind == SEQ ? 1 : 0; for (Shape p : parts) if (p != null) n += p.words(); return n; }
  V value(int[] next) {
    switch (kind) {
      case INT: return new V.Int(next[0]++, lo, hi);
      case BOOL: return new V.Bool(next[0]++);
      case STR: return new V.Str(next[0]++);
      case MOD: return new V.Mod(next[0]++, type);
      case SET: { int[] w = new int[V.words(list.length)]; for (int i = 0; i < w.length; i++) w[i] = next[0]++; return new V.Set(list, w); }
      case LOOSE: { int[] w = new int[V.words(list.length)]; for (int i = 0; i < w.length; i++) w[i] = next[0]++; return new V.Loose(new V.Set(list, w), from); }
      case HELD: return new V.Held(next[0]++);
      case ANY: return new V.Any(next[0]++);
      case ONE: return new V.Place(list, next[0]++);
      case SETS: { int n = next[0]++; V[] v = new V[most]; for (int i = 0; i < most; i++) v[i] = new V.Set(list, next[0]++); return new V.Few(n, v); }
      case RANGE: { int r = next[0]; next[0] += 2; return new V.Range(r, r + 1); }
      case SEQ: { int n = next[0]++; V[] v = new V[parts.length == 0 || parts[0] == null ? 0 : parts.length]; for (int i = 0; i < v.length; i++) v[i] = parts[i].value(next); return new V.Seq(n, v); }
      default: { V[] v = new V[parts.length]; for (int i = 0; i < v.length; i++) v[i] = parts[i].value(next); return new V.Fcn(form, list, v); }
    }
  }
  /** Whether no value that has words here is equal to `v`, for certain: a number that is too small or too large, a set with a member that no set here has had. False if that isn't certain: a set or a function can be there in another way of writing. */
  boolean beyond(Value v, Kept kept) {
    switch (kind) {
      case INT: return !(v instanceof IntValue) || ((IntValue) v).val < lo || ((IntValue) v).val > hi;
      case BOOL: return !(v instanceof BoolValue); case STR: return !(v instanceof StringValue); case MOD: return atom(v) != type;
      case SEQ: if (!(v instanceof TupleValue)) return false; { Value[] e = ((TupleValue) v).elems; if (e.length > parts.length) return true; for (int i = 0; i < e.length; i++) if (parts[i] != null && parts[i].beyond(e[i], kept)) return true; return false; }
      case FCN: { Value[] l = values(v); if (l != null) for (int i = 0; i < parts.length; i++) if (parts[i].beyond(l[i], kept)) return true; return false; }
      case ONE: return kept.terms.lists.of(list).alike(kept.terms.of(v)) < 0;
      case SET: { if (!(v instanceof SetEnumValue)) return false; Lists.One o = kept.terms.lists.of(list); for (Value x : elements((SetEnumValue) v)) if (o.alike(kept.terms.of(x)) < 0) return true; return false; }
      default: return false;
    }
  }
  /** Writes a value into registers; false if it has another form. */
  boolean write(Value v, long[] r, int[] at, Kept kept) {
    switch (kind) {
      case INT: if (!(v instanceof IntValue) || ((IntValue) v).val < lo || ((IntValue) v).val > hi) return false; r[at[0]++] = ((IntValue) v).val; return true;
      case BOOL: if (!(v instanceof BoolValue)) return false; r[at[0]++] = ((BoolValue) v).val ? 1 : 0; return true;
      case STR: if (!(v instanceof StringValue) || kept.wide(((StringValue) v).val)) return false; r[at[0]++] = kept.add(((StringValue) v).val); return true;
      case MOD: if (atom(v) != type) return false; r[at[0]++] = ((ModelValue) v).index; return true;
      case HELD: r[at[0]++] = kept.add(v); return true;
      case ANY: try { r[at[0]++] = kept.terms.given(v); return true; } catch (Code.Ask e) { return false; }
      case ONE: try { int k = kept.terms.lists.of(list).place(kept.terms.of(v)); if (k < 0) return false; r[at[0]++] = k; return true; } catch (Code.Ask e) { return false; }
      case RANGE: if (!(v instanceof IntervalValue)) return false; { IntervalValue i = (IntervalValue) v; if ((long) i.high - i.low >= Integer.MAX_VALUE) throw new Code.Ask("an interval that TLC finds too long"); boolean none = i.low > i.high; r[at[0]++] = none ? 1 : i.low; r[at[0]++] = none ? 0 : i.high; return true; }
      case SETS: try {
        if (!(v instanceof SetEnumValue)) return false; Value[] e = elements((SetEnumValue) v); if (e.length > most) return false; int from = at[0]; at[0] += 1 + most; Arrays.fill(r, from, at[0], 0); r[from] = e.length; Lists.One o = kept.terms.lists.of(list);
        for (int i = 0; i < e.length; i++) { if (!(e[i] instanceof SetEnumValue)) return false; for (Value x : elements((SetEnumValue) e[i])) { int k = o.place(kept.terms.of(x)); if (k < 0) return false; r[from + 1 + i] |= 1L << k; } }
        return true;
      } catch (Code.Ask e) { return false; }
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
