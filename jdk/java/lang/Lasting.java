package java.lang;

import java.io.Raw;
import java.util.Arrays;

/**
 * Objects that stay in memory although nothing may refer to them any more: those of the classes that `Build.LASTING` in the translator names, and arrays that they once had. Methods do not tell
 * the collector which of them they are using, and that makes TLC's evaluator faster.
 */
public final class Lasting {
  private Lasting() { }
  private static Object[] all;
  private static int n, before;

  /** Every such object comes here when it is made, before its constructor runs. */
  static synchronized void add(Object o) {
    if (all == null) all = new Object[4096]; else if (n == all.length) all = Arrays.copyOf(all, n * 2);
    all[n++] = o;
  }

  /**
   * For a program that is done with one specification and goes on with another one: what nobody can reach any more is free again. No thread may be in a method that still uses such an object.
   * Finding out who can be reached takes a collection, so this waits until there is something to gain: a few specifications later, or sooner where the heap is small.
   */
  public static synchronized void forget() {
    if (n - before < Math.min(5000, Runtime.getRuntime().maxMemory() >> 15)) return;
    Raw.collect(all);
    int k = 0;
    for (int i = 0; i < n; i++) if (all[i] != null) all[k++] = all[i];
    Arrays.fill(all, k, n, null);
    n = before = k;
  }

  /** Whether a specification is being read, see `Raw.reading`. */
  public static void reading(boolean on) { Raw.reading(on); }
}
