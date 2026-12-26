package stla.spec;

import java.util.*;
import tla2sany.semantic.FormalParamNode;
import tlc2.value.impl.*;

/**
 * {x \in S : P(x)} for a large set S that TLC does not list, because it is made of other sets: functions, records, tuples, subsets, and unions of such sets. TLC makes each member of S and works P out for it. Here
 * the parts of a member are places in lists of what they can be, loops go through all of them, and only those members become values for which P holds. The order is TLC's.
 *
 * It is only for a filter that depends on nothing but constants. Where the code asks for a single member, TLC does all of it.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: a filter over a large set of functions, records or tuples as loops, one for each part, the last one innermost.
 */
final class Sieve {
  /** Fewer members are not worth it, and more would take long without an end in sight. */
  private static final int LEAST = Run.MACHINE == 2 ? 30 : 500; private static final long MOST = 1L << 28;
  private final Engine engine; private final Compiler c; Sieve(Engine e) { engine = e; c = e.comp; }

  /** Its members in TLC's order; null if TLC has to do it. */
  List<Value> of(SetPredValue v) {
    if (!(v.vars instanceof FormalParamNode) || v.tool == null || engine.writing) return null;
    try {
      for (tla2sany.semantic.SymbolNode n : c.uses(v.pred).names.keySet()) if (n.getKind() == tla2sany.semantic.ASTConstants.VariableDeclKind) return null;
      List<Value> l = new ArrayList<>(); if (!(size(v.inVal) >= LEAST) || !add(v.inVal, v, l)) return null; if (Run.MACHINE == 2) check(v, l); return l;
    } catch (IllegalStateException e) { throw e; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); return null; }
  }
  private static void check(SetPredValue v, List<Value> l) {
    try { compare(v, l); } catch (IllegalStateException e) { throw e; } catch (RuntimeException | StackOverflowError e) { throw new IllegalStateException("a filter that TLC can't compare: " + e); }
  }
  private static void compare(SetPredValue v, List<Value> l) {
    int k = 0; ValueEnumeration n = v.elements(); Value x; while ((x = n.nextElement()) != null) if (k == l.size() || !x.equals(l.get(k)) || !Questions.written(x, l.get(k++))) throw new IllegalStateException("another member of a filter: " + x); if (k != l.size()) throw new IllegalStateException("more members of a filter than TLC has");
  }

  /** What its members are made of, in the order in which they change, the last one fastest; null for a set of another kind. */
  private static Value[] parts(Value s) {
    if (s instanceof SetOfFcnsValue) { Value[] r = new Value[((SetOfFcnsValue) s).domain.size()]; Arrays.fill(r, ((SetOfFcnsValue) s).range); return r; }
    return s instanceof SetOfRcdsValue ? ((SetOfRcdsValue) s).values : s instanceof SetOfTuplesValue ? ((SetOfTuplesValue) s).sets : null;
  }
  /** So many members it has, or -1 if it is a set of another kind or too large. */
  private static double size(Value s) {
    if (s instanceof UnionValue) { double n = 0; Value u = ((UnionValue) s).set; if (!(u instanceof SetEnumValue)) return -1; for (Value x : ((SetEnumValue) u).elems.toArray()) { double k = size(x); if (k < 0) return -1; n += k; } return n; }
    if (s instanceof SubsetValue && !(s instanceof KSubsetValue)) { Value x = ((SubsetValue) s).set; double k = x instanceof SetEnumValue || x instanceof IntervalValue ? x.size() : size(x); return k >= 0 && k < 28 ? 1L << (int) k : -1; }
    Value[] p = parts(s); if (p == null || p.length == 0 || p.length > 60) return -1; double n = 1; Value was = null; double k = 0; for (Value x : p) { if (x != was) k = x instanceof SetEnumValue || x instanceof IntervalValue ? x.size() : size(x); was = x; if (k < 0 || k > 10000) return -1; n *= k; } return n <= MOST ? n : -1;
  }
  private static Value[] members(Value s) { List<Value> l = new ArrayList<>(); ValueEnumeration n = ((Enumerable) s).elements(); Value x; while ((x = n.nextElement()) != null) l.add(x); return l.toArray(new Value[0]); }

  private boolean add(Value s, SetPredValue v, List<Value> l) {
    if (s instanceof UnionValue) {
      // A member of two of the sets comes twice in TLC. Functions over sets of different sizes are never the same.
      Set<Integer> sizes = new HashSet<>(); Value[] u = members(((UnionValue) s).set); for (Value x : u) if (!(x instanceof SetOfFcnsValue) || !sizes.add(((SetOfFcnsValue) x).domain.size())) return false;
      for (Value x : u) if (!add(x, v, l)) return false; return true;
    }
    Value one = ((Enumerable) s).elements().nextElement(); if (one == null) return true;
    if (s instanceof SubsetValue) return subsets((SubsetValue) s, v, l);
    if (one instanceof RecordValue && !one.isNormalized()) return false; V.Fcn f = V2.open(one); Value[] p = parts(s); if (f == null || f.vals.length != p.length) return false; int k = p.length;
    Value[][] of = new Value[k][]; for (int i = 0; i < k; i++) { of[i] = i > 0 && p[i] == p[i - 1] ? of[i - 1] : members(p[i]); if (!Compiler.plain(of[i])) return false; }
    int[] at = new int[k]; V[] parts = new V[k]; Object[] is = new Object[1];
    return run(v, new Engine.Part() { @Override public void write() { go(0); }
      private void go(int i) { if (i == k) { test(v, new V.Fcn(f.kind, f.dom, parts.clone()), at); return; } c.code.loop(c.code.constant(of[i].length), r -> { at[i] = r; parts[i] = c.nth(of[i], r); go(i + 1); }); } }, k, w -> {
      Value[] e = new Value[k]; for (int i = 0; i < k; i++) e[i] = of[i][(int) w[i]]; l.add(V2.whole(f, e)); });
  }
  /** The bits of the number of a round are the members. TLC has them by size, and then in the order of their members. */
  private boolean subsets(SubsetValue s, SetPredValue v, List<Value> l) {
    Value[] all = Shape.elements((SetEnumValue) new SetEnumValue(members(s.set), false).normalize()); if (all.length == 0 || all.length > 27 || !Compiler.plain(all) || Shape.join(new Value[0], all) == null) return false; List<Long> m = new ArrayList<>();
    if (!run(v, () -> c.code.loop(c.code.constant(1L << all.length), r -> test(v, new V.Set(all, r), new int[] {r})), 1, w -> m.add(w[0]))) return false;
    m.sort((x, y) -> Long.bitCount(x) != Long.bitCount(y) ? Long.bitCount(x) - Long.bitCount(y) : x.equals(y) ? 0 : (x & Long.lowestOneBit(x ^ y)) != 0 ? -1 : 1);
    for (long x : m) { Value[] e = new Value[Long.bitCount(x)]; int k = 0; for (long b = x; b != 0; b &= b - 1) e[k++] = all[Long.numberOfTrailingZeros(b)]; l.add(new SetEnumValue(e, true)); } return true;
  }

  /** The end of a round: a member for which the condition holds is put down with its numbers. */
  private void test(SetPredValue v, V x, int[] at) {
    int k = c.truth(v.pred, c.scope(v.con).cons((FormalParamNode) v.vars, x), none(), null); V[] n = new V[at.length]; for (int i = 0; i < n.length; i++) n[i] = new V.Int(at[i]);
    c.code.when(k, () -> { Code.Ins i = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); i.state = n; c.code.add(i); });
  }
  private static V[] none() { return new V[tlc2.tool.TLCState.Empty.getVars().length]; }
  private interface To { void at(long[] w); }
  /** Runs the loops. False if they ask. */
  private boolean run(SetPredValue v, Engine.Part p, int words, To to) {
    Code k = engine.extra(none(), 1, p); if (k == null) return false; Clean.drop(k); Mach m = new Mach(k, false); long at = 0; long[] w = new long[words];
    if (Run.MACHINE > 0) try { at = Machine.code(m.code()); } catch (LinkageError e) { }
    if (at == 0) { List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); if (!Code.run(k, new long[k.regs], out, regs, engine.terms)) return false; for (int i = 0; i < out.size(); i++) { for (int j = 0; j < words; j++) w[j] = regs.get(i)[((V.Int) out.get(i)[j]).r]; to.at(w); } return true; }
    try {
      long[] regs = new long[m.slots + 1], out = new long[1 << 14];
      while (true) { out[0] = 2; out[1] = out.length - m.most; int r = Machine.go(at, regs, out, engine.terms, k); if (r == 1) break; if (r != 2 || out.length * 2L > engine.lists) return false; out = new long[out.length * 4]; }
      for (int i = 2, end = (int) out[0]; i < end; i += 1 + words) { System.arraycopy(out, i + 1, w, 0, words); to.at(w); } return true;
    } finally { Machine.free(at, m.n); }
  }
}
