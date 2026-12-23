package org.junit;

public class Assume {
  public static void assumeTrue(boolean b) { assumeTrue("got: <false>, expected: is <true>", b); }
  public static void assumeTrue(String m, boolean b) { if (!b) throw new AssumptionViolatedException(m); }
  public static void assumeFalse(boolean b) { assumeTrue(!b); }
  public static void assumeFalse(String m, boolean b) { assumeTrue(m, !b); }
  public static void assumeNotNull(Object... o) { for (Object x : o) assumeTrue(x != null); }
  public static void assumeNoException(Throwable t) { if (t != null) throw new AssumptionViolatedException(t.toString(), t); }
}
