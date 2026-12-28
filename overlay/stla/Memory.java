package stla;

/** What the tools can say about memory where there is more to say than in Java. */
public final class Memory {
  private Memory() { }

  /**
   * The specification that was read last is not needed any more, and nobody is using it. sTLA+ keeps its nodes until then, see `java.lang.Lasting` there; in Java there is no such class, and nothing to
   * do.
   */
  public static void forget() {
    try { Class.forName("java.lang.Lasting").getMethod("forget").invoke(null); } catch (ReflectiveOperationException e) { }
  }

  /** SANY begins to read a specification, or has read it. Nearly all that it makes meanwhile is needed until the end, so looking for free memory in the middle takes time and finds little. */
  public static void reading(boolean on) {
    try { Class.forName("java.lang.Lasting").getMethod("reading", boolean.class).invoke(null, on); } catch (ReflectiveOperationException e) { }
  }
}
