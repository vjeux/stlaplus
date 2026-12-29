package stla.spec;

import tlc2.util.FP64;

/**
 * What a value does to a fingerprint. TLC puts one value after the other into it, byte by byte, and each byte is a step that is linear: the fingerprint is a polynomial, it gets multiplied by x^8, and the byte is added. So a whole value multiplies it by one
 * number and adds another one, whatever the fingerprint was before. A state often shares nearly all of its large values with the state that it comes from, and then two numbers do for each of them.
 *
 * A value gets its numbers when somebody asks for the second time: many are only asked once. The first time is TLC's own way, with everything that can happen there: it sorts the value, and it can fail. After that nothing changes a value any more but the order
 * of its parts, and TLC has sorted them by then.
 */
public final class Stamp {
  /** For a value that was asked once. */ public static final Stamp ONCE = new Stamp(0, 0, -1);
  /** The two numbers, and for which polynomial they are: TLC can take another one for the next run in the same program. */
  public final long times, plus; public final int turn;
  public Stamp(long t, long p, int n) { times = t; plus = p; turn = n; }
  /** Whether there is an instruction for that. Without one, TLC's way is as fast. */
  public static final boolean ON = !"false".equals(System.getProperty("stla.print")) && can();
  private static boolean can() {
    try {
      if (Machine.kind() == 0) return false; Stamp s = of(FP64.Extend(FP64.One, 0x12345678), FP64.Extend(0L, 0x12345678)); long x = FP64.getIrredPoly();
      for (int i = 0; i < 8; i++) { if (s.on(x) != FP64.Extend(x, 0x12345678)) return false; x = x * 0x9E3779B97F4A7C15L + 1; } return true;
    } catch (LinkageError e) { return false; }
  }
  /** The numbers of something that makes `one` out of the fingerprint 1 and `zero` out of 0. */
  public static Stamp of(long one, long zero) { return new Stamp(one ^ zero, zero, FP64.turn); }
  public long on(long fp) { return times(fp, times) ^ plus; }
  /** `a` times `b` modulo the polynomial that TLC has now. */
  public static long times(long a, long b) { return Machine.times(a, b, FP64.getIrredPoly(), FP64.inverse); }
}
