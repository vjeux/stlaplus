package tlc2.value.impl;

import tlc2.output.MP;
import tlc2.tool.impl.FastTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;

/**
 * The members of a constant such as K == {f \in [S -> T] : P(f)}, for whoever goes through them again. TLC only keeps a list of them if somebody compares K or counts its members. A quantifier over K, a CHOOSE, a set {e : f \in K} or a filter over K goes through [S -> T] each time and works out P for each function,
 * and then throws the list away.
 *
 * Nobody can notice that the members come from a list the second time, because all of this holds:
 * - P can be worked out as often as somebody likes: nothing in it prints, stores, draws by chance, or asks for the time or the level (`Pure`). There was no warning while the members came.
 * - It gives the same again: all constants in it are listed and sorted, so nobody changes them any more, and it reads no state and no name of whoever stands around it. While TLC still works out the definitions, a condition with a text of a value doesn't count: one that has no value yet is written in another way
 *   then.
 * - The set below comes in the same order each time, whether TLC has a list of it by then or not: functions, records, tuples and subsets of sets that are listed and sorted. If it is another filter, TLC works out the condition of that one again, too, so that one must have such a list itself, or TLC's.
 * - The members are listed and sorted with all of their parts, so it doesn't matter that they are the same objects.
 * - All of that holds before the condition is worked out, and not only behind it, if something in it can tell whether somebody has sorted a constant already (`QuietTool.tells`): the condition itself can sort it, as in `ToString(D) = "..." /\\ D = D`, and then TLC finds other members the next time. Up to 1.59.0 it was only asked behind it.
 * While TLC works out the definitions, that is only known for now: a definition that has no value yet is worked out anew at each use, but as soon as it has one that is kept as it was written, `UNION {{3, 0}, 1..2}` say, the condition lists it,
 * and whoever goes through it afterwards finds the members in another order. And it is sorted from then on, where it was worked out as it is written before: so with something that can tell there is no list as long as TLC works out the definitions. So each time another definition has its value, all of this is looked at once more, and if it doesn't hold any longer, the list is gone (`holds`).
 * TLC's own list, `inVal` with `converted`, is made when TLC makes it and not before: that can be noticed.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: a filter keeps its plain value for the next use (`force_closure` and `list_filter` in src/eval.blood, `keep` in src/value.blood).
 */
public final class Again {
  /** `-Dstla.again=false`: TLC goes through all of it each time. */
  private static final boolean ON = !"false".equals(System.getProperty("stla.again"));
  /** So many members all of these lists have together, each with its parts: a member can be a function with a thousand values. That is some 20 MB, or less in a small heap. */
  private static final int MOST = Integer.getInteger("stla.again.most", (int) Math.min(1 << 20, Runtime.getRuntime().maxMemory() >> 9));
  private static int all;
  /** Whether all definitions have their values: until then, the tool is not finished. */
  private static boolean ready(final Tool t) { return t.getSpecProcessor() != null; }

  /** How many definitions have got a value so far. One thread works them out, before there are any others. */
  private static volatile int values; public static int values() { return values; }
  /** Another definition has its value. */
  public static void valued() { values++; }

  /** The value of a constant definition. The filters that it is made of can be gone through again, too. */
  public static void constant(final Object v) { if (ON && v instanceof Value) constant((Value) v, 8); }
  private static void constant(final Value v, final int deep) {
    if (deep == 0 || stla.spec.Engine.listed(v)) return;
    if (v instanceof SetPredValue) ((SetPredValue) v).constant = true;
    for (final Value x : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : Filled.parts(v)) constant(x, deep - 1);
  }

  /** For a filter whose members may be kept; null if they may not be this time. */
  static Again of(final SetPredValue f) {
    if (!f.constant) return null; if (f.tells == 0) f.tells = (byte) (Foreign.any || !(f.tool instanceof FastTool) || stla.spec.Engine.tells((Tool) f.tool, f.pred) ? 2 : 1); if (f.tells == 1) return new Again();
    if (!(f.tool instanceof FastTool) || !ready((Tool) f.tool)) return null; if (holds(f)) return new Again(); f.constant = false; return null;
  }
  private final int warned = MP.warned; private Value[] list = new Value[16]; private int n, size;
  /** One more member. False if there are too many. */
  boolean add(final Value v) {
    size += 1 + (v instanceof FcnRcdValue ? ((FcnRcdValue) v).values.length : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.size() : v instanceof TupleValue ? ((TupleValue) v).elems.length : v instanceof RecordValue ? ((RecordValue) v).values.length : 0);
    if (size > MOST || size < 0) return false;
    if (n == list.length) list = java.util.Arrays.copyOf(list, 2 * n);
    list[n++] = v; return true;
  }
  /** Whether nobody can notice now that the condition isn't worked out again. */
  static boolean holds(final SetPredValue f) {
    if (Foreign.any || f.coverage || !(f.tool instanceof FastTool) || !names(f.con) || !same(f.inVal)) return false;
    try { return ready((Tool) f.tool) ? stla.spec.Engine.still((Tool) f.tool, f.pred) : stla.spec.Engine.early((Tool) f.tool, f.pred); } catch (RuntimeException | StackOverflowError e) { return false; }
  }
  /** They were all. Null if TLC has to go through the set again. */
  Value[] all(final SetPredValue f) {
    if (MP.warned != warned || !holds(f)) return null;
    for (int i = 0; i < n; i++) if (!stla.spec.Engine.listed(list[i])) return null;
    synchronized (Again.class) { if (size > MOST - all) return null; all += size; }
    f.looked = values;
    return java.util.Arrays.copyOf(list, n);
  }
  private static boolean names(Context c) { for (; c != null && !c.isEmpty(); c = c.next()) { final Object v = c.getValue(); if (v != null && !(v instanceof Value && stla.spec.Engine.listed((Value) v))) return false; } return true; }
  /** Whether the members of a set that TLC has not listed come in the same order each time. */
  private static boolean same(final Value s) {
    if (s instanceof SetPredValue) return ((SetPredValue) s).kept();
    if (!(s instanceof SetOfFcnsValue || s instanceof SetOfRcdsValue || s instanceof SetOfTuplesValue || s instanceof SubsetValue && !(s instanceof KSubsetValue))) return false;
    for (final Value x : Filled.parts(s)) if (!stla.spec.Engine.listed(x)) return false; return true;
  }

  static final class Members implements ValueEnumeration {
    private final Value[] l; private int i; Members(final Value[] l) { this.l = l; }
    @Override public void reset() { i = 0; }
    @Override public Value nextElement() { return i < l.length ? l[i++] : null; }
  }
}
