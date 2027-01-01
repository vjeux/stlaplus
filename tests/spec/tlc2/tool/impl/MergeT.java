package tlc2.tool.impl;

import java.lang.reflect.*;
import java.util.*;
import tlc2.value.impl.*;

/**
 * MergeT [ROUNDS]: while one thread sorts a function, another one puts it into a row, see `Merge`. TLC sorts a function where it is, and a value of a state belongs to all workers. So whoever reads one that isn't sorted needs a copy, or he finds an argument twice, another one not at all, or a value at the wrong one.
 *
 *   java -cp ... tlc2.tool.impl.MergeT 3000
 */
public class MergeT {
  public static void main(final String[] a) throws Exception {
    final Method m = tlc2.module.TLC.class.getMethod("CombineFcn", Value.class, Value.class); final OpValue v = (OpValue) MethodValue.get(m, 0); final Constructor<?> c = Merge.class.getDeclaredConstructor(OpValue.class, Value.class, Value.class, Moment.class); c.setAccessible(true); final Method add = Merge.class.getDeclaredMethod("add", Value.class), value = Merge.class.getDeclaredMethod("value"); add.setAccessible(true); value.setAccessible(true);
    final int rounds = a.length > 0 ? Integer.parseInt(a[0]) : 3000, size = 600; int wrong = 0, met = 0; final Random r = new Random(7); final Moment none = new Moment(null, null, tlc2.tool.EvalControl.Clear, null);
    for (int i = 0; i < rounds; i++) {
      final List<Integer> l = new ArrayList<>(); for (int k = 0; k < size; k++) l.add(k); Collections.shuffle(l, r); final Value[] d = new Value[size], w = new Value[size]; for (int k = 0; k < size; k++) { d[k] = IntValue.gen(l.get(k)); w[k] = IntValue.gen(-l.get(k)); }
      final FcnRcdValue f = new FcnRcdValue(d, w, false); final java.util.concurrent.CyclicBarrier b = new java.util.concurrent.CyclicBarrier(2); final Thread t = new Thread(() -> { try { b.await(); } catch (Exception e) { } f.normalize(); }); t.start(); b.await(); if (i % 3 > 0) Thread.onSpinWait();
      final Object q = c.newInstance(v, tlc2.module.TLC.MakeFcn(IntValue.gen(-1), IntValue.gen(1)), tlc2.module.TLC.MakeFcn(IntValue.gen(-2), IntValue.gen(2)), none); final boolean done = f.isNormalized(); if (!(Boolean) add.invoke(q, f)) throw new IllegalStateException("not put in"); if (!done) met++; final FcnRcdValue g = (FcnRcdValue) value.invoke(q); t.join();
      boolean good = g.values.length == size + 2; final BitSet all = new BitSet(); for (int k = 2; good && k < g.values.length; k++) { final int x = ((IntValue) g.domain[k]).val; good = ((IntValue) g.values[k]).val == -x; all.set(x); } if (!good || all.cardinality() != size) wrong++;
    }
    System.out.println(rounds + " functions, " + met + " of them not sorted yet when the row came, " + wrong + " wrong"); if (wrong > 0 || met == 0) System.exit(1);
  }
}
