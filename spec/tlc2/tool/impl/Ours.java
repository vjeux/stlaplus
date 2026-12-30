package tlc2.tool.impl;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Whether the class of an operator in Java is one that is known here. TLC calls such an operator as often as it comes to it. The compiler and `Quick` leave calls out, keep answers, and have code of their own for some of them, and all that is only right if they know what the method does. They have lists for it, with the names of
 * classes and methods. But a name alone says nothing: a user can have a class `tlc2.overrides.SequencesExt` of his own in front of the CommunityModules, a class `Sequences` beside his specification, or one of his own in TLC's package `tlc2.module`, and TLC takes it. So the class counts, and a method of any other one has no name
 * here that is in one of these lists, see `QuietTool.method`.
 *
 * Known are TLC's own classes, and those of the CommunityModules whose files are byte by byte made from the sources that this program has, wherever they lie, or from older ones that somebody has read: `java.lang.StandIns` compares them.
 */
public final class Ours {
  private Ours() { }
  /** The operators whose class is known. One that nobody has told of here counts as the user's. */
  private static final Set<Object> all = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>())); private static final Map<Class<?>, Boolean> known = Collections.synchronizedMap(new IdentityHashMap<>());
  /** TLC has made `v` for a method in Java. */
  static <V> V of(Method m, V v) { if (is(m.getDeclaringClass())) all.add(v); return v; }
  static boolean has(Object v) { return all.contains(v); }

  private static boolean is(Class<?> c) { Boolean b = known.get(c); if (b == null) known.put(c, b = ask(c)); return b; }
  private static boolean ask(Class<?> c) {
    try { return (Boolean) Class.forName("java.lang.Overrides").getMethod("ours", Class.class).invoke(null, c); } catch (ReflectiveOperationException e) { }
    // In Java there is no such class. That is only for tests, and there it counts where a class comes from: from TLC, from the compiler, or from where the index class of the CommunityModules is.
    String s = place(c); if (s == null) return false; if (s.equals(place(Ours.class)) || s.equals(place(tlc2.module.Naturals.class))) return true;
    try { return s.equals(place(Class.forName("tlc2.overrides.TLCOverrides", false, c.getClassLoader()))); } catch (ClassNotFoundException e) { return false; }
  }
  private static String place(Class<?> c) { java.security.CodeSource s = c.getProtectionDomain().getCodeSource(); return s == null || s.getLocation() == null ? null : s.getLocation().toString(); }
}
