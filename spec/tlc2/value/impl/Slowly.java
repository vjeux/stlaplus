package tlc2.value.impl;

import util.UniqueString;

/**
 * For tests, `-Dstla.sorts=slow`. TLC sorts a record or a function where it stands, and with several workers others can have the same one. So TLC's rule is that whoever reads one that isn't sorted yet has its lock. Without the lock it could find the names in order already and the values not yet, and take one field for another. That takes some
 * nanoseconds, so a mistake there shows once in thousands of runs, or never.
 *
 * With this option the names stand in order for some microseconds, and the values don't yet: every second time they are the old ones, as in TLC in the middle of it, and else a text stands in place of each of them that says what has happened. So whoever reads without the lock gets another record, or something that is nowhere in the specification.
 */
final class Slowly {
  private Slowly() { }
  static final boolean ON = "slow".equals(System.getProperty("stla.sorts")); private static final Value GONE = ON ? new StringValue("a value that was read while another worker sorted it") : null;
  /** So many of them take long. Afterwards it's one of 64, or a large model would never end. */ private static volatile int left = 100000; private static volatile int spun;
  private static void waits(final int n) { if (n < 0 && (n & 126) != 0) return; for (final long t = System.nanoTime(); System.nanoTime() - t < 20000; ) spun = n; }
  /** Somebody has sorted copies, `n` or `d` and `l`, and has the lock: now they come to where the others can see them. The values come last, as TLC moves them. */
  static void moves(final Object[] names, final Object[] n, final Value[] values, final Value[] l) {
    final int k = left = left - 1; System.arraycopy(n, 0, names, 0, n.length); if ((k & 1) != 0) java.util.Arrays.fill(values, 0, n.length, GONE); waits(k); System.arraycopy(l, 0, values, 0, n.length);
  }
  /** Whether each name is there once. Else TLC fails in the middle, and the record stays half sorted. */
  static boolean once(final UniqueString[] n) { for (int i = 0; i < n.length; i++) for (int j = 0; j < i; j++) if (n[i] == null || n[j] == null || n[i].equals(n[j])) return false; return true; }
}
