package tlc2.tool.impl;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Whether the class of an operator in Java is one that is known here. TLC calls such an operator as often as it comes to it. The compiler leaves calls out, keeps answers, and has code of its own for some of them, and all that is only right if it knows what the method does. It has lists for that, with the names of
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
  static <V> V of(Method m, V v) { works(m); if (is(m.getDeclaringClass())) all.add(v); return v; }
  /** The same for a method that gets the values of its arguments. TLC calls it at once if it has none and is `final`: so whose it is has to be known before. */
  static tlc2.value.impl.Value get(Method m, int level) { brings(m); final tlc2.value.impl.Value v = tlc2.value.impl.MethodValue.get(m, level); if (is(m.getDeclaringClass())) { all.add(v); return v; } return tlc2.value.impl.Claims.theirs(v); }
  /** One that works out its arguments itself, or does something later: it gets TLC's evaluator and the states. If it is the user's, nobody knows what it does with them. */
  static void works(Method m) { brings(m); if (!is(m.getDeclaringClass())) { tlc2.value.impl.Foreign.comes(); tla2sany.semantic.LevelNode.watched(); } } // it gets nodes of SANY, and can read all of their fields
  static void brings(Method m) { if (!is(m.getDeclaringClass())) { tlc2.value.impl.Claims.brings = true; look(m); } }
  /** An operator of the user's: whether its class can bring values that nobody here knows. If so, TLC does everything itself, from before the first evaluation on. In Java nobody asks: that is only for tests. */
  static void look(Method m) {
    final Class<?> c = m.getDeclaringClass(); if (tlc2.value.impl.Foreign.any || is(c)) return; String s = looked.get(c); if (s == null) { try { s = (String) Class.forName("java.lang.Harmless").getMethod("not", Class.class).invoke(null, c); } catch (ReflectiveOperationException e) { return; } looked.put(c, s == null ? s = "" : s); stla.spec.Run.said(c, s); }
    if (s.startsWith("~")) tlc2.value.impl.Claims.shares = true; else if (!s.isEmpty()) tlc2.value.impl.Foreign.comes();
  }
  private static final Map<Class<?>, String> looked = Collections.synchronizedMap(new IdentityHashMap<>());
  /** An operator of the user's that gets another operator has a value that TLC works out at each use, and can give it back. */
  static void look(tla2sany.semantic.OpDefNode d, Object v) { if (v instanceof tlc2.value.impl.OpValue && !(v instanceof tlc2.value.impl.OpLambdaValue || v instanceof tlc2.value.impl.OpRcdValue) && !has(v)) for (tla2sany.semantic.FormalParamNode p : d.getParams()) if (p.getArity() > 0) tlc2.value.impl.Foreign.comes(); }
  static boolean has(Object v) { return all.contains(v); }

  private static boolean is(Class<?> c) { Boolean b = known.get(c); if (b == null) { known.put(c, b = ask(c)); if (b && older(c)) tlc2.value.impl.Claims.reads = true; } return b; }
  /** Classes of the CommunityModules that read the names and values of a record where they are. This program's own ones ask for a `snapshot` first. All 100 releases up to December 2026 were looked at for that. */
  private static final Set<String> READ = new HashSet<>(Arrays.asList("tlc2.overrides.CBOR", "tlc2.overrides.CSV", "tlc2.overrides.IOUtils", "tlc2.overrides.Json", "tlc2.overrides.SVG"));
  /** Whether it is such a class from an older release. In Java nobody can say that. */
  private static boolean older(Class<?> c) { if (!READ.contains(c.getName())) return false; try { return (Boolean) Class.forName("java.lang.Overrides").getMethod("older", Class.class).invoke(null, c); } catch (ReflectiveOperationException e) { return false; } }
  private static boolean ask(Class<?> c) {
    try { return (Boolean) Class.forName("java.lang.Overrides").getMethod("ours", Class.class).invoke(null, c); } catch (ReflectiveOperationException e) { }
    // In Java there is no such class. That is only for tests, and there it counts where a class comes from: from TLC, from the compiler, or from where the index class of the CommunityModules is.
    String s = place(c); if (s == null) return false; if (s.equals(place(Ours.class)) || s.equals(place(tlc2.module.Naturals.class))) return true;
    try { return s.equals(place(Class.forName("tlc2.overrides.TLCOverrides", false, c.getClassLoader()))); } catch (ClassNotFoundException e) { return false; }
  }
  private static String place(Class<?> c) { java.security.CodeSource s = c.getProtectionDomain().getCodeSource(); return s == null || s.getLocation() == null ? null : s.getLocation().toString(); }
}
