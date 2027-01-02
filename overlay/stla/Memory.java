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

  /**
   * An array with answers that can be worked out again: sTLA+ sets its elements to null when it looks through all of its memory, see `java.lang.Lasting.soft` there. So each element can be gone after any call that makes an object: take it out once, and look whether
   * it is null. False if the array should not be used for that. In Java nobody takes them away, so its owner has to see to it that they are not too many.
   */
  public static boolean soft(Object[] a) {
    Class<?> lasting;
    try { lasting = Class.forName("java.lang.Lasting"); } catch (ClassNotFoundException e) { return true; }
    // If only the method were missing, the elements would stay, and nobody would notice.
    try { return (Boolean) lasting.getMethod("soft", Object[].class).invoke(null, (Object) a); } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
  }

  /** The characters of a string for somebody who never changes one. sTLA+ has them in an array already and gives that one away, see `java.lang.Lasting.text`. In Java a string keeps them in another way, so they are a copy. */
  public static char[] text(final String s) {
    try { return (char[]) Class.forName("java.lang.Lasting").getMethod("text", String.class).invoke(null, s); } catch (ReflectiveOperationException e) { return s.toCharArray(); }
  }

  /** SANY begins to read a specification, or has read it. Nearly all that it makes meanwhile is needed until the end, so looking for free memory in the middle takes time and finds little. */
  public static void reading(boolean on) {
    try { Class.forName("java.lang.Lasting").getMethod("reading", boolean.class).invoke(null, on); } catch (ReflectiveOperationException e) { }
  }
}
