package tojava;

/** `a == b` in Scala, if none of them can be a number in a box. */
public final class Eq {
  private Eq() { }
  public static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }
}
