package java.lang;

import java.io.IOException;
import java.util.*;

/**
 * Whether a class of the user's with operators for TLC can only bring values that everybody here knows. That is found out from the class files, before TLC works anything out, and without loading a class: so nothing of the user's runs, and nobody can notice it. What isn't known counts as harmful: then TLC does everything itself, see `tlc2.value.impl.Foreign`, which
 * is only slower.
 *
 * A class is harmless if it, and each class of the user's that it names,
 * - names nothing of the tools but the plain values and some helpers (`KNOWN`): no `OpValue` or `LazyValue`, which TLC works out at each use, no `Tool`, no state,
 * - extends nothing of the tools but `UserObj`, whose sets are known to be the user's (`Filled.own`), and implements no interface of theirs,
 * - has no way to load a class, or to find a method, by its name,
 * - writes into no list that it hasn't made itself ({@link Writes}),
 * - says of no list that it is sorted, but with the word `false`. TLC believes that, looks for a value by halves, and doesn't find one that is there. Whoever says it in a way that nobody sees here is found out by the look at each result (`tlc2.value.impl.Claims`).
 */
public final class Harmless {
  private Harmless() { }
  private static final String V = "tlc2/value/impl/";
  private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(V + "Value", V + "IntValue", V + "StringValue", V + "BoolValue", V + "ModelValue", V + "TupleValue", V + "RecordValue", V + "FcnRcdValue", V + "SetEnumValue", V + "IntervalValue", V + "SetCupValue", V + "SetCapValue", V + "SetDiffValue", V + "UnionValue",
    V + "SubsetValue", V + "KSubsetValue", V + "SetOfFcnsValue", V + "SetOfRcdsValue", V + "SetOfTuplesValue", V + "UserValue", V + "UserObj", V + "EnumerableValue", V + "FunctionValue", V + "Enumerable", V + "Enumerable$Ordering", V + "Reducible", V + "ValueEnumeration", V + "ValueVec", "tlc2/value/IValue", "tlc2/value/IBoolValue", "tlc2/value/Values", "util/UniqueString", "util/Assert",
    "util/ToolIO", "tlc2/tool/EvalException", "tlc2/output/EC", "tlc2/output/MP", "tlc2/tool/EvalControl", "tlc2/overrides/TLAPlusOperator", "tlc2/overrides/ITLCOverrides"));
  /** For a lambda, a record or a text that is put together, the compiler of Java writes these down itself. */
  private static final Set<String> BY_JAVAC = new HashSet<>(Arrays.asList("java/lang/invoke/LambdaMetafactory", "java/lang/invoke/StringConcatFactory", "java/lang/runtime/ObjectMethods", "java/lang/runtime/SwitchBootstraps")), OF_THESE = new HashSet<>(Arrays.asList("java/lang/invoke/MethodHandles", "java/lang/invoke/MethodHandles$Lookup", "java/lang/invoke/MethodType", "java/lang/invoke/CallSite", "java/lang/invoke/MethodHandle", "java/lang/invoke/TypeDescriptor"));
  private static final Set<String> OF_A_CLASS = new HashSet<>(Arrays.asList("getName", "getSimpleName", "getTypeName", "hashCode", "equals", "toString", "desiredAssertionStatus", "isInstance", "cast", "getComponentType", "isArray"));
  private static final String[] NEVER = {"java/lang/reflect/", "java/lang/invoke/", "java/lang/runtime/", "java/lang/module/", "java/lang/instrument/", "java/lang/ClassLoader", "java/lang/ClassValue", "java/lang/ModuleLayer", "java/net/URLClassLoader", "java/util/ServiceLoader", "java/io/ObjectInputStream", "java/io/ObjectInput", "java/beans/", "java/rmi/"};

  /** Null if it is harmless, else the reason. If that begins with `~`, only values with a list that TLC would sort can do any harm, see `Writes.SHARES`. */
  public static String not(Class<?> c) {
    String twice = null;
    if (c.user == null || c.user.file == null) return "no class file"; Set<String> seen = new HashSet<>(); ArrayDeque<String> next = new ArrayDeque<>(); Map<String, byte[]> files = new HashMap<>(); String n = c.getName().replace('.', '/'); seen.add(n); next.add(n); files.put(n, c.user.file.file);
    while (!next.isEmpty()) {
      String k = next.poll(); byte[] b = files.remove(k); try { if (b == null) b = Resources.outside(k + ".class", k.indexOf('/') >= 0); if (b == null) try (java.io.InputStream in = c.getClassLoader().getResourceAsStream(k + ".class")) { if (in != null) b = in.readAllBytes(); } } catch (IOException e) { } // beside the module, where TLC has a loader of its own: Java asks the class path first, too
      if (b == null) return k + " that isn't there"; if (seen.size() > 2000) return "many classes"; String r; try { r = look(k, b, seen, next); } catch (RuntimeException e) { r = "a class file that can't be read"; } if (r != null && r.startsWith("~")) { twice = r; continue; } if (r != null) return k.equals(n) ? r : r + " in " + k;
    }
    return twice;
  }
  private static int u2(byte[] b, int p) { return (b[p] & 255) << 8 | b[p + 1] & 255; }
  private static String look(String self, byte[] b, Set<String> seen, ArrayDeque<String> next) {
    int n = u2(b, 8), p = 10; int[] at = new int[n];
    for (int i = 1; i < n; i++) { at[i] = p; switch (b[p]) { case 1: p += 3 + u2(b, p + 1); break; case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: p += 5; break; case 5: case 6: p += 9; i++; break; case 7: case 8: case 16: case 19: case 20: p += 3; break; case 15: p += 4; break; default: return "an unknown constant"; } }
    if (u2(b, p + 4) != 0) { String up = name(b, at, u2(b, p + 4)); if (tools(up) && !up.equals(V + "UserObj")) return "it extends " + up; } for (int i = 0, k = u2(b, p + 6); i < k; i++) { String f = name(b, at, u2(b, p + 8 + 2 * i)); if (tools(f) && !f.equals("tlc2/overrides/ITLCOverrides")) return "it implements " + f; }
    Set<String> all = new HashSet<>();
    for (int i = 1; i < n; i++) {
      if (at[i] == 0) continue; int t = b[at[i]];
      if (t == 7) { String s = name(b, at, i); if (s.startsWith("[")) types(s, all); else all.add(s); }
      else if (t == 1) types(text(b, at, i), all); // each text that can be the type of a field or a method: too many is no mistake
      else if (t == 9 || t == 10 || t == 11) {
        String of = name(b, at, u2(b, at[i] + 1)); int d = at[u2(b, at[i] + 3)]; String m = text(b, at, u2(b, d + 1));
        if (of.equals("java/lang/Class") && t != 9 && !OF_A_CLASS.contains(m)) return "Class." + m; if (of.startsWith("java/lang/invoke/") && !BY_JAVAC.contains(of)) return of + "." + m;
        if ((m.equals("setData") || m.equals("getData")) && tools(of)) return of + "." + m;
        if (t != 9 && (of.equals("util/UniqueString") && (m.equals("initialize") || m.startsWith("set")) || of.equals(V + "ModelValue") && m.equals("init"))) return of + "." + m; // then numbers that others have kept stand for something else
      }
    }
    for (String s : all) {
      if (s.equals(self) || !seen.add(s)) continue; if (tools(s)) { if (!KNOWN.contains(s)) return s; continue; }
      if (s.startsWith("java/")) { if (BY_JAVAC.contains(s) || OF_THESE.contains(s)) continue; for (String x : NEVER) if (s.startsWith(x)) return s; continue; }
      if (Class.program(s.replace('/', '.')) != null) return s; next.add(s); // a class of the user's, or none at all
    }
    return Writes.of(b, at, p);
  }
  /** Whether it belongs to the tools, also if the user has one with such a name. */
  private static boolean tools(String s) { return s.startsWith("tlc2/") || s.startsWith("util/") || s.startsWith("tla2sany/") || s.startsWith("pcal/") || s.startsWith("tla2tex/") || s.startsWith("stla/"); }
  private static String text(byte[] b, int[] at, int i) { int p = at[i]; if (b[p] != 1) throw new IllegalArgumentException(); return new String(b, p + 3, u2(b, p + 1), java.nio.charset.StandardCharsets.UTF_8); }
  private static String name(byte[] b, int[] at, int i) { return text(b, at, u2(b, at[i] + 1)); }
  /** The classes in something that is written like a type: `L`, a name, and `;` or `<`. */
  private static void types(String s, Set<String> to) {
    if (s.indexOf(';') < 0) return;
    for (int i = 0; i < s.length(); i++) if (s.charAt(i) == 'L' && (i == 0 || "([);<+-*:^BCDFIJSZV".indexOf(s.charAt(i - 1)) >= 0)) { int j = i + 1; while (j < s.length() && (Character.isJavaIdentifierPart(s.charAt(j)) || s.charAt(j) == '/')) j++; if (j < s.length() && j > i + 1 && (s.charAt(j) == ';' || s.charAt(j) == '<')) { to.add(s.substring(i + 1, j)); i = j; } }
  }
}
