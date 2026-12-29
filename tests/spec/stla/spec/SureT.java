package stla.spec;

import java.util.*;

/**
 * SureT SEED COUNT: what `Sure` says is certain, against the plain definition. An action and a predicate are random pieces of code over the same few words, records, comparisons and questions. `Sure.asks` leaves of the predicate only what can still ask in a state in which the action has not asked. So for each random state in which
 * the interpreter gets through the action, the predicate must ask exactly if what is left of it asks.
 *
 * And the predicate for a row (`Whole.test`) has to say in each state what it says for the words: the same number, or it asks, too.
 */
public final class SureT {
  static Random r; static Code c; static int inputs; static Terms t; static long[] records; static int[] names;
  static int value(int deep) {
    switch (r.nextInt(deep > 0 ? 7 : 3)) {
      case 0: return c.constant(r.nextInt(4)); case 1: case 2: return 1 + r.nextInt(inputs - 1 - 2);
      case 3: return c.field(record(), names[r.nextInt(names.length)]);
      case 4: return c.op(Code.AND, c.field(record(), names[r.nextInt(names.length)]), c.constant(3));
      case 5: return c.op(r.nextBoolean() ? Code.ADD : Code.XOR, value(deep - 1), value(deep - 1));
      default: return c.pick(test(deep - 1), value(deep - 1), value(deep - 1));
    }
  }
  /** One of the last two words is the word of a record. */
  static int record() { return inputs - 1 - r.nextInt(2); }
  static int test(int deep) {
    if (deep > 0 && r.nextInt(3) == 0) { int a = test(deep - 1), b = test(deep - 1); return r.nextBoolean() ? c.and(a, b) : c.not(c.and(c.not(a), c.not(b))); }
    if (r.nextInt(4) == 0) return c.op(Code.EQ, c.field(record(), names[r.nextInt(names.length)]), c.constant(0));
    int x = c.op(r.nextBoolean() ? Code.EQ : Code.LT, value(deep), value(deep)); return r.nextInt(3) == 0 ? c.not(x) : x;
  }
  static void write(int n, int deep) {
    for (int i = 0; i < n; i++) switch (r.nextInt(4)) {
      case 0: case 1: { int k = test(2); if (c.known(k) == null) c.need(k, "a question"); break; }
      default: if (deep > 0) { int k = test(1); if (c.known(k) == null) { Code.Text a = c.block(() -> write(1 + r.nextInt(2), deep - 1)), b = r.nextBoolean() ? c.block(() -> write(1, deep - 1)) : new Code.Text(); if (!Code.ends(a) && !Code.ends(b)) c.branch(k, a, b); } }
    }
  }
  static Code code(int size) { while (true) { c = new Code(inputs, 5000); c.terms = t; try { write(size, 2); c.add(new Code.Ins(Code.RESULT, 0, value(3), 0, 0, 0)); c.verify(inputs); return c; } catch (Code.Ask e) { } } }
  static boolean runs(Code k, long[] in) { return result(k, in) != null; }
  /** The number that the code gives, or null if it asks. */
  static Long result(Code k, long[] in) { long[] g = Arrays.copyOf(in, Math.max(k.regs, in.length)); return Code.run(k, g, new ArrayList<>(), new ArrayList<>(), t) ? g[0] : null; }
  /** Rows for such states: numbers of up to 8 bits, and two words of `Terms`. */
  static Pack pack() { Shape[] l = new Shape[inputs - 1]; for (int i = 0; i < l.length; i++) l[i] = new Shape(i < l.length - 2 ? Shape.INT : Shape.ANY); Pack.Seen z = new Pack.Seen(inputs - 1); long[] w = new long[inputs]; for (int i = 0; i < 2; i++) { w[inputs - 2] = w[inputs - 1] = records[i]; z.add(w, 1); } return Pack.of(l, z, false).placed(); }
  public static void main(String[] a) {
    long seed = Long.parseLong(a[0]); int count = Integer.parseInt(a[1]), less = 0, none = 0, bad = 0; long states = 0, asked = 0;
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); Kept kept = new Kept(); t = new Terms(kept, 1 << 22); kept.terms = t; inputs = 1 + 3 + 2;
      int[] all = {3, 5, 8, 13}; names = new int[all.length]; for (int i = 0; i < all.length; i++) names[i] = t.cls(t.atom(Terms.STR, all[i]));
      records = new long[24]; for (int i = 0; i < records.length; i++) { List<Integer> p = new ArrayList<>(), v = new ArrayList<>(); for (int x : all) if (r.nextInt(3) > 0) { p.add(x); v.add(t.atom(r.nextInt(3) == 0 ? Terms.STR : Terms.INT, r.nextInt(4))); } if (p.isEmpty()) { p.add(all[0]); v.add(t.atom(Terms.INT, 1)); } records[i] = t.word(t.function(Terms.RECORD, p.stream().mapToInt(x -> x).toArray(), v.stream().mapToInt(x -> x).toArray())); }
      Code act = code(1 + r.nextInt(4)), pred = code(1 + r.nextInt(3)); Sure s = new Sure(); s.made(act, inputs - 1); Code left = s.asks(pred); if (left == null) none++; else if (left.size < pred.size) less++; Pack p = pack(); Code rows = Whole.test(pred, p, 1);
      for (int i = 0; i < 60 && bad == 0; i++) {
        long[] in = new long[inputs]; for (int j = 1; j < inputs - 2; j++) in[j] = r.nextInt(5); in[inputs - 2] = records[r.nextInt(records.length)]; in[inputs - 1] = records[r.nextInt(records.length)];
        if (!runs(act, in)) continue; states++; boolean asks = !runs(pred, in), says = left != null && !runs(left, in); if (asks) asked++;
        long[] row = new long[p.total + 1]; if (!p.pack(in, 1, row, 1)) throw new IllegalStateException("a state without a row"); Long x = result(pred, in), y = result(rows, row); if (!Objects.equals(x, y)) { bad++; System.out.println("DIFFERENT " + seed + "/" + k + ": the predicate says " + x + " in the state " + Arrays.toString(in) + ", and for its row " + y); }
        if (asks != says) { bad++; System.out.println("DIFFERENT " + seed + "/" + k + ": the predicate " + (asks ? "asks" : "doesn't ask") + " in the state " + Arrays.toString(in) + ", and what is left of it says the opposite"); }
      }
      if (bad > 0) System.exit(1);
    }
    System.out.println(count + " pairs, 0 different; nothing was left of " + none + ", and less of " + less + "; " + states + " states without a question of the action, the predicate asked in " + asked + "; for the rows it said the same");
  }
}
