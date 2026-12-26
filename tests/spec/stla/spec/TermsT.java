package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/** TermsT SEED COUNT: numbers for random values, against what TLC says about the values themselves: equality, order, text, fingerprint, members and arguments, and that a value that comes back is the same one. Append, Tail, SubSeq, \o and EXCEPT
 * on the numbers have to give what TLC's operators give, or ask. */
public final class TermsT {
  static Random r; static Value[] mod;
  static Value value(int d) {
    switch (r.nextInt(d <= 0 ? 5 : 14)) {
      case 0: return IntValue.gen(r.nextInt(5) - 1);
      case 1: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse;
      case 2: return new StringValue(new String[] {"a", "b", "c", "aa", ""}[r.nextInt(5)]);
      case 3: return mod[r.nextInt(mod.length)];
      case 4: { int a = r.nextInt(5) - 1; return new IntervalValue(a, a + r.nextInt(5) - 1); }
      case 5: case 6: return set(d);
      case 7: case 8: { Value[] e = new Value[r.nextInt(4)]; for (int i = 0; i < e.length; i++) e[i] = value(d - 1); return new TupleValue(e); }
      case 9: { List<String> n = new ArrayList<>(List.of("a", "b", "c", "aa")); Collections.shuffle(n, r); int m = 1 + r.nextInt(3); UniqueString[] s = new UniqueString[m]; Value[] v = new Value[m]; for (int i = 0; i < m; i++) { s[i] = UniqueString.of(n.get(i)); v[i] = value(d - 1); } return new RecordValue(s, v, false); }
      case 10: { int a = r.nextInt(3), m = r.nextInt(4); Value[] v = new Value[m]; for (int i = 0; i < m; i++) v[i] = value(d - 1); return new FcnRcdValue(new IntervalValue(a, a + m - 1), v); }
      case 11: { int m = r.nextInt(4); Value[] v = new Value[m]; for (int i = 0; i < m; i++) v[i] = value(d - 1); Value[] k = new Value[m]; for (int i = 0; i < m; i++) k[i] = IntValue.gen(i + 1); return new FcnRcdValue(k, v, false); }
      case 12: { Value s = set(d); try { s.deepNormalize(); } catch (RuntimeException e) { return s; } Value l = s.toSetEnum(); int m = ((SetEnumValue) l).elems.size(); Value[] k = ((SetEnumValue) l).elems.toArray(), v = new Value[m]; for (int i = 0; i < m; i++) v[i] = value(d - 1); return new FcnRcdValue(k, v, true); }
      default: { Value[] k = {new StringValue("a"), new StringValue("b")}, v = {value(d - 1), value(d - 1)}; return new FcnRcdValue(k, v, false); }
    }
  }
  /** Sets whose members TLC can compare, most of the time. */
  static Value set(int d) { ValueVec v = new ValueVec(); int m = r.nextInt(5), k = r.nextInt(6); for (int i = 0; i < m; i++) v.addElement(k == 0 ? value(d - 1) : k == 1 ? IntValue.gen(r.nextInt(6)) : k == 2 ? new StringValue("" + (char) ('a' + r.nextInt(4))) : k == 3 ? new TupleValue(new Value[] {IntValue.gen(r.nextInt(2)), value(0)}) : k == 4 ? mod[r.nextInt(mod.length)] : new IntervalValue(r.nextInt(3), r.nextInt(4))); return new SetEnumValue(v, false); }
  /** The same value with other objects, sometimes in another form that TLC finds equal. */
  static Value like(Value v) {
    if (r.nextInt(3) == 0) return v;
    if (v instanceof TupleValue) { Value[] e = ((TupleValue) v).elems, f = new Value[e.length]; for (int i = 0; i < f.length; i++) f[i] = like(e[i]); return r.nextInt(3) == 0 ? new FcnRcdValue(new IntervalValue(1, f.length), f) : new TupleValue(f); }
    if (v instanceof IntervalValue && r.nextBoolean()) return v.toSetEnum();
    if (v instanceof SetEnumValue) { ValueVec l = new ValueVec(); Value[] e = ((SetEnumValue) v).elems.toArray(); for (Value x : e) l.addElement(like(x)); return new SetEnumValue(l, false); }
    if (v instanceof RecordValue && r.nextBoolean()) return v.toFcnRcd();
    if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; if (f.intv == null) return f.toRcd() != null && r.nextBoolean() ? f.toRcd() : f; Value[] k = f.getDomainAsValues(); return new FcnRcdValue(k, f.values, false); }
    return v;
  }
  static String text(Value v) { return v.toString(); }
  interface Form { int of(); } interface Made { Value of(); } static long made, asked;
  /** `f` has to give the number of what TLC makes, or to ask; and to ask where TLC fails. */
  static void same(Terms t, String what, Form f, Made m) {
    Value v; try { v = m.of(); } catch (RuntimeException e) { v = null; } int x; try { x = f.of(); } catch (Code.Ask e) { asked++; return; } if (v == null) throw new RuntimeException("TLC fails at " + what + ", and there is " + text(t.value(t.word(x)))); made++;
    v.deepNormalize(); if (t.of(v) != t.word(x)) throw new RuntimeException(what + " is " + text(v) + " and not " + text(t.value(t.word(x)))); if (t.print(x, 17) != v.fingerPrint(17)) throw new RuntimeException("fingerprint of " + what);
  }
  /** Sequences that grow, get shorter and change, also long ones. */
  static void rows(Terms t, List<Value> l) {
    Value s = TupleValue.EmptyTuple; int most = r.nextInt(8) == 0 ? 700 : 12, one = r.nextInt(3);
    for (int i = 0; i < 2 * most; i++) {
      Value v = one == 0 ? IntValue.gen(r.nextInt(4)) : l.get(r.nextInt(l.size())), q = r.nextInt(6) == 0 ? l.get(r.nextInt(l.size())) : s, p = r.nextInt(3) == 0 ? l.get(r.nextInt(l.size())) : s; if (r.nextInt(9) == 0) q = new FcnRcdValue(new IntervalValue(1, ((TupleValue) s).elems.length), ((TupleValue) s).elems);
      int f, g, h; try { f = Terms.form(t.of(q)); g = Terms.form(t.of(v)); h = Terms.form(t.of(p)); } catch (Code.Ask e) { continue; } int n = q instanceof TupleValue ? ((TupleValue) q).elems.length : 2, from = r.nextInt(n + 3) - 1, to = r.nextInt(n + 3) - 1; Value w = q, u = p; Value next = null;
      switch (r.nextInt(8)) {
        case 0: case 1: case 2: case 3: same(t, "Append(" + q + ", " + v + ")", () -> t.append(f, g), () -> tlc2.module.Sequences.Append(w, v)); if (q == s) next = tlc2.module.Sequences.Append(s, v); break;
        case 4: same(t, "Tail(" + q + ")", () -> t.tail(f), () -> tlc2.module.Sequences.Tail(w)); if (q == s && n > 0 && r.nextInt(3) == 0) next = tlc2.module.Sequences.Tail(s); break;
        case 5: same(t, "SubSeq(" + q + ", " + from + ", " + to + ")", () -> t.part(f, from, to), () -> tlc2.module.Sequences.SubSeq(w, IntValue.gen(from), IntValue.gen(to))); break;
        case 6: same(t, q + " \\o " + p, () -> t.concat(f, h), () -> tlc2.module.Sequences.Concat(w, u)); if (q == s && p instanceof TupleValue && n < most / 2) next = tlc2.module.Sequences.Concat(s, p); break;
        default: if (n > 0 && from > 0 && from <= n && q instanceof TupleValue) { Value[] e = ((TupleValue) q).elems.clone(); e[from - 1] = v; int x = Terms.form(t.of(IntValue.gen(from))); same(t, q + " with " + v + " at " + from, () -> t.except(f, x, g), () -> new TupleValue(e)); if (q == s) next = new TupleValue(e); }
      }
      if (next != null && ((TupleValue) next).elems.length <= most) s = next;
    }
  }
  public static void main(String[] a) {
    long seed = Long.parseLong(a[0]); int count = Integer.parseInt(a[1]); tlc2.util.FP64.Init((int) (seed % 100)); long values = 0, none = 0, pairs = 0, equal = 0, fail = 0, alike = 0;
    mod = new Value[] {ModelValue.make("m1"), ModelValue.make("m2"), ModelValue.make("m3")}; ModelValue.setValues();
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); Kept kept = new Kept(); Terms t = new Terms(kept, 1 << 26); kept.terms = t;
      List<Value> l = new ArrayList<>(); List<Long> w = new ArrayList<>(), prints = new ArrayList<>();
      for (int i = 0; i < 60; i++) {
        Value v = i > 0 && r.nextInt(3) == 0 && !l.isEmpty() ? like(l.get(r.nextInt(l.size()))) : value(3); String s; long fp;
        try { v.deepNormalize(); s = text(v); fp = v.fingerPrint(17); v.deepNormalize(); } catch (RuntimeException e) { none++; continue; }
        long x; try { x = t.of(v); } catch (Code.Ask e) { none++; continue; }
        values++; Value y = t.value(x); String q = text(y);
        if (!q.equals(s)) throw new RuntimeException("text " + s + " / " + q); if (y.fingerPrint(17) != fp || t.print(Terms.form(x), 17) != fp) throw new RuntimeException("fingerprint of " + s); if (t.of(y) != x) throw new RuntimeException("another number for " + s); if (y.getKind() != v.getKind()) throw new RuntimeException("kind of " + s);
        int f = Terms.form(x);
        if (t.set(f)) { Value e = v.toSetEnum(); int m = v.size(); if (t.count(f) != m) throw new RuntimeException("size of " + s); ValueEnumeration n = ((Enumerable) v).elements(); for (int j = 0; j < m; j++) if (!text(n.nextElement()).equals(text(t.value(t.word(t.member(f, j)))))) throw new RuntimeException("member " + j + " of " + s); }
        if (t.function(f)) { Value[] d = v instanceof FcnRcdValue ? ((FcnRcdValue) v).getDomainAsValues() : null; Value g = ((FunctionValue) v).getDomain(); if (!text(g).equals(text(t.value(t.word(t.domain(f)))))) throw new RuntimeException("domain of " + s); int m = v.size(); if (t.count(f) != m) throw new RuntimeException("arguments of " + s); ValueEnumeration n = ((Enumerable) g).elements(); for (int j = 0; j < m; j++) { Value z = n.nextElement(); if (!text(z).equals(text(t.value(t.word(t.argument(f, j)))))) throw new RuntimeException("argument " + j + " of " + s); Value u = ((FunctionValue) v).select(z); if (u == null || !text(u).equals(text(t.value(t.word(t.entry(f, j)))))) throw new RuntimeException("value " + j + " of " + s); } }
        for (int j = 0; j < l.size(); j++) {
          if ((prints.get(j) == fp) != ((int) x == (int) (long) w.get(j))) throw new RuntimeException("fingerprints and classes of " + s + " and " + text(l.get(j)));
          int ty = t.type(f), tz = t.type(Terms.form(w.get(j))); if (ty != 0 && ty == tz) { alike++; try { v.equals(l.get(j)); l.get(j).equals(v); v.compareTo(l.get(j)); l.get(j).compareTo(v); } catch (RuntimeException e) { throw new RuntimeException("one type, but TLC can't compare " + s + " and " + text(l.get(j))); } }
          boolean same; try { same = v.equals(l.get(j)); } catch (RuntimeException e) { fail++; if ((int) x == (int) (long) w.get(j)) throw new RuntimeException("equal, but TLC fails: " + s + " and " + text(l.get(j))); continue; }
          pairs++; if (same) equal++; if (same != ((int) x == (int) (long) w.get(j))) throw new RuntimeException("run " + k + ": TLC says " + same + " for " + s + " and " + text(l.get(j)));
          if (Terms.form(x) == Terms.form(w.get(j)) && !(text(l.get(j)).equals(s) && l.get(j).getKind() == v.getKind())) throw new RuntimeException("one form for " + s + " and " + text(l.get(j)));
          if (Terms.form(x) != Terms.form(w.get(j)) && text(l.get(j)).equals(s) && l.get(j).getKind() == v.getKind() && same && inner(v, l.get(j))) throw new RuntimeException("two forms for " + s);
        }
        l.add(v); w.add(x); prints.add(fp);
      }
      if (!l.isEmpty()) rows(t, l);
    }
    System.out.println(values + " values, " + none + " without a number, " + pairs + " pairs compared, " + equal + " equal, " + fail + " where TLC fails, " + alike + " of one type; " + made + " sequences made on the numbers, " + asked + " left to TLC");
  }
  /** Whether both are made of the same kinds all the way down. */
  static boolean inner(Value a, Value b) {
    if (a.getKind() != b.getKind()) return false;
    if (a instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = ((TupleValue) b).elems; for (int i = 0; i < x.length; i++) if (!inner(x[i], y[i])) return false; }
    else if (a instanceof SetEnumValue) { Value[] x = ((SetEnumValue) a).elems.toArray(), y = ((SetEnumValue) b).elems.toArray(); for (int i = 0; i < x.length; i++) if (!inner(x[i], y[i])) return false; }
    else if (a instanceof RecordValue) { Value[] x = ((RecordValue) a).values, y = ((RecordValue) b).values; for (int i = 0; i < x.length; i++) if (!inner(x[i], y[i])) return false; }
    else if (a instanceof FcnRcdValue) { FcnRcdValue x = (FcnRcdValue) a, y = (FcnRcdValue) b; if ((x.intv == null) != (y.intv == null)) return false; for (int i = 0; i < x.values.length; i++) if (!inner(x.values[i], y.values[i])) return false; if (x.intv == null) for (int i = 0; i < x.domain.length; i++) if (!inner(x.domain[i], y.domain[i])) return false; }
    return true;
  }
}
