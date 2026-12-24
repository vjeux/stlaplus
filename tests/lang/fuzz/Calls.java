import java.lang.reflect.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;
import java.util.stream.*;

/**
 * Calls the public methods of the Java library with random arguments and writes down what comes out, what is thrown and how the
 * objects look afterwards. Run it on the JVM and in the port and compare the lines.
 *
 *   Calls list CLASSES                  every public constructor and method of the classes named in a file
 *   Calls find METHODS                  those of them that this side has
 *   Calls run METHODS SEED COUNT [N]    COUNT objects of each class, a few calls on each; with N only that one, with the arguments
 *
 * METHODS has lines as `list` writes them, those that both sides have. Each object is a line of its own that depends on nothing else.
 */
public class Calls {
  // ---------------------------------------------------------------- random numbers that do not depend on the library

  static long state;
  static int next(int n) { state = state * 6364136223846793005L + 1442695040888963407L; long x = (state >>> 33) ^ (state >>> 17); return (int) ((x & 0x7fffffffL) % n); }
  static boolean p(int percent) { return next(100) < percent; }
  @SafeVarargs static <X> X pick(X... a) { return a[next(a.length)]; }

  // ---------------------------------------------------------------- arguments

  static final String[] TEXTS = {"", "a", "b", "Aa", "BB", "abc", " x y ", "12", "-7", "+3", "007", "0x1F", "2147483648", "-2147483648", "9223372036854775807", "1.5", "-0.0", "1e5", "1e400", "NaN", "Infinity", "1.0E-5", "\u00df", "\u0130i\u0131I",
      "\ud83d\ude00", "\ud83d", "x\ude00y", "a,b,,c,", "one two  three", "a.b.c", "(a|b)*", "[a-c]+", "\\d+", "\\", "$1", "%d", "%s %5d", "x=1", "k: v\nq = w\n#c\n", "\t\n\r", "TRUE", "true", "null", "AbCdE", "aaaa", "aXbXc", "\u00e9\u0301", "\u2028",
      "line1\nline2\r\nline3", "zz-top", "f1", "d1/f2", "./f1", "quite a long text that does not fit into sixteen characters, with \"quotes\" and 'more'", "ABC", "abcabcabc", "ca", "01", "1,234", "\u0000", "\uffff"};
  static String text() { return p(15) ? pick(TEXTS) + pick(TEXTS) : pick(TEXTS); }
  static int small() { return pick(0, 1, 2, 3, 4, 5, 7, 8, 16, -1, -2, 10); }
  static int number() { return p(70) ? small() : pick(Integer.MAX_VALUE, Integer.MIN_VALUE, 100, 127, 128, 255, 256, 65535, 65536, -128, 1000, 32, 31, 33, 64, 0x7ffffffe, -100, 97, 90, 0x1f600, 0xd83d, 36); }
  static long big() { return p(60) ? number() : pick(Long.MAX_VALUE, Long.MIN_VALUE, 4294967296L, -4294967297L, 1L << 53, (1L << 53) + 1, 10000000000L, 0x8000000000000000L + 1, 999999999999999999L); }
  static double real() { return p(50) ? number() : pick(0.0, -0.0, 0.5, 1.5, 2.5, -1.5, 0.1, 1e300, -1e-300, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.MIN_VALUE, Double.MAX_VALUE, 123456789.125, 1e21, 1e-7, 0.001, 9007199254740993.0, 2.2250738585072014E-308, 3.141592653589793, 100.0, 1e7, 12345678.9); }
  static float realf() { return p(50) ? (float) real() : pick(0f, -0f, 1.5f, 1e-45f, 3.4028235e38f, Float.NaN, 0.1f, 1e10f, 16777217f, 1.17549435E-38f); }

  /** What elements of collections are in the current object: 0 numbers, 1 texts, 2 anything. */
  static int theme;
  static Object element() {
    if (p(4)) return null;
    switch (theme) {
      case 0: return small();
      case 1: return pick("", "a", "b", "Aa", "BB", "abc", "zz", "C", "\u00e9", "12", "k");
      default: return pick((Object) small(), "a", "Aa", 'c', 5L, 2.5, 1.5f, true, (byte) 3, (short) 4, List.of(1, 2), new java.math.BigInteger("12"), Thread.State.NEW);
    }
  }
  static List<Object> elements() { List<Object> l = new ArrayList<>(); for (int n = next(7); n > 0; n--) l.add(element()); return l; }
  static <X extends Collection<Object>> X fill(X c) { for (Object o : elements()) try { c.add(o); } catch (RuntimeException e) { } return c; }
  static <X extends Map<Object, Object>> X fill(X m) { for (Object o : elements()) try { m.put(o, element()); } catch (RuntimeException e) { } return m; }

  static Collection<Object> collection() {
    switch (next(9)) {
      case 0: return fill(new LinkedList<>());
      case 1: return fill(new HashSet<>());
      case 2: return fill(new LinkedHashSet<>());
      case 3: return fill(new TreeSet<>());
      case 4: return fill(new ArrayDeque<>());
      case 5: return fill(new Vector<>());
      case 6: return Collections.unmodifiableList(elements());
      default: return fill(new ArrayList<>());
    }
  }
  static Map<Object, Object> map() {
    switch (next(6)) { case 0: return fill(new TreeMap<>()); case 1: return fill(new LinkedHashMap<>()); case 2: return fill(new Hashtable<>()); case 3: return Collections.unmodifiableMap(fill(new HashMap<>())); default: return fill(new HashMap<>()); }
  }

  static final Pattern[] PATTERNS = {Pattern.compile("a"), Pattern.compile("(a)(b)?"), Pattern.compile("[a-z]+"), Pattern.compile("\\s*"), Pattern.compile("(?i)ab"), Pattern.compile("(?<n>\\d+)|x"), Pattern.compile("^.*$", Pattern.MULTILINE), Pattern.compile(",", Pattern.LITERAL), Pattern.compile("")};

  static int cmp(Object a, Object b) { return String.valueOf(a).compareTo(String.valueOf(b)); }
  static int size(Object a) { return String.valueOf(a).length(); }

  static Object function(String n) {
    int k = next(3);
    switch (n) {
      case "java.util.Comparator": { Comparator<Object> c = k == 0 ? Calls::cmp : k == 1 ? (a, b) -> cmp(b, a) : (a, b) -> Integer.compare(size(a), size(b)); return p(20) ? null : c; }
      case "java.util.function.Function": { Function<Object, Object> f = k == 0 ? x -> x : k == 1 ? x -> x + "!" : Calls::size; return f; }
      case "java.util.function.UnaryOperator": { UnaryOperator<Object> f = k == 0 ? x -> x : k == 1 ? x -> null : x -> x + "?"; return f; }
      case "java.util.function.BiFunction": { BiFunction<Object, Object, Object> f = k == 0 ? (x, y) -> x + "" + y : k == 1 ? (x, y) -> y : (x, y) -> null; return f; }
      case "java.util.function.BinaryOperator": { BinaryOperator<Object> f = k == 0 ? (x, y) -> x : k == 1 ? (x, y) -> y : (x, y) -> cmp(x, y) < 0 ? x : y; return f; }
      case "java.util.function.Predicate": { Predicate<Object> f = k == 0 ? x -> size(x) > 1 : k == 1 ? x -> true : x -> x == null; return f; }
      case "java.util.function.BiPredicate": { BiPredicate<Object, Object> f = (x, y) -> cmp(x, y) < 0; return f; }
      case "java.util.function.Consumer": { Consumer<Object> f = x -> say("saw " + show(x, 1)); return f; }
      case "java.util.function.BiConsumer": { BiConsumer<Object, Object> f = (x, y) -> say("saw " + show(x, 1) + " " + show(y, 1)); return f; }
      case "java.util.function.Supplier": { Object o = element(); Supplier<Object> f = () -> o; return f; }
      case "java.util.function.IntFunction": { IntFunction<Object> f = k == 0 ? x -> x * 2 : k == 1 ? x -> "n" + x : x -> new Object[Math.max(0, Math.min(x, 100))]; return f; }
      case "java.util.function.IntPredicate": { IntPredicate f = x -> x % 2 == 0; return f; }
      case "java.util.function.IntUnaryOperator": { IntUnaryOperator f = x -> x * 3 + 1; return f; }
      case "java.util.function.IntBinaryOperator": { IntBinaryOperator f = k == 0 ? (x, y) -> x - y : (x, y) -> x * 31 + y; return f; }
      case "java.util.function.IntConsumer": { IntConsumer f = x -> say("saw " + x); return f; }
      case "java.util.function.IntToLongFunction": { IntToLongFunction f = x -> x * 4294967296L; return f; }
      case "java.util.function.IntToDoubleFunction": { IntToDoubleFunction f = x -> x / 3.0; return f; }
      case "java.util.function.LongFunction": { LongFunction<Object> f = x -> x + "L"; return f; }
      case "java.util.function.LongPredicate": { LongPredicate f = x -> x > 0; return f; }
      case "java.util.function.LongUnaryOperator": { LongUnaryOperator f = x -> x * 3 + 1; return f; }
      case "java.util.function.LongBinaryOperator": { LongBinaryOperator f = (x, y) -> x * 31 + y; return f; }
      case "java.util.function.DoubleUnaryOperator": { DoubleUnaryOperator f = x -> x / 2; return f; }
      case "java.util.function.DoubleBinaryOperator": { DoubleBinaryOperator f = (x, y) -> x - y; return f; }
      case "java.util.function.DoublePredicate": { DoublePredicate f = x -> x > 0.5; return f; }
      case "java.util.function.DoubleFunction": { DoubleFunction<Object> f = x -> x + "D"; return f; }
      case "java.util.function.ToIntFunction": { ToIntFunction<Object> f = Calls::size; return f; }
      case "java.util.function.ToLongFunction": { ToLongFunction<Object> f = x -> size(x) * 5L; return f; }
      case "java.util.function.ToDoubleFunction": { ToDoubleFunction<Object> f = x -> size(x) / 2.0; return f; }
      case "java.lang.Runnable": { Runnable f = () -> say("ran"); return f; }
      case "java.util.concurrent.Callable": { java.util.concurrent.Callable<Object> f = () -> "called"; return f; }
      default: return null;
    }
  }

  static final Object NONE = new Object();
  static boolean tame;

  /** An argument of this type, or NONE if there is no way to make one. */
  static Object arg(Class<?> t) throws Exception {
    // As the scale of a decimal or a power, a large number takes forever on both sides.
    if (t == int.class) return tame ? small() : number();
    if (t == long.class) return big();
    if (t == boolean.class) return p(50);
    if (t == char.class) return pick('a', 'b', 'X', ' ', ',', '.', '0', '9', '\n', '\u00df', '\u0130', '\ud83d', '\ude00', '\uffff', '\\', '$');
    if (t == double.class) return real();
    if (t == float.class) return realf();
    if (t == byte.class) return (byte) number();
    if (t == short.class) return (short) number();
    String n = t.getName();
    if (p(3) && !n.startsWith("java.util.function.") && !n.equals("java.nio.file.Path")) return null;
    switch (n) {
      case "java.lang.String": return text();
      case "java.lang.CharSequence": return p(30) ? new StringBuilder(text()) : text();
      case "java.lang.StringBuilder": return new StringBuilder(text());
      case "java.lang.StringBuffer": return new StringBuffer(text());
      case "java.lang.Object": case "java.lang.Comparable": return p(85) ? element() : pick((Object) text(), number(), real(), big());
      case "java.lang.Number": return pick((Number) number(), real(), big(), new java.math.BigDecimal("1.50"));
      case "java.lang.Integer": return number();
      case "java.lang.Long": return big();
      case "java.lang.Double": return real();
      case "java.lang.Float": return realf();
      case "java.lang.Boolean": return p(50);
      case "java.lang.Character": return pick('a', 'Z', '\u00e9');
      case "java.lang.Byte": return (byte) number();
      case "java.lang.Short": return (short) number();
      case "java.lang.Class": return pick(String.class, Integer.class, Object.class, int.class, int[].class, String[].class, List.class, Thread.State.class);
      case "java.util.Collection": case "java.lang.Iterable": return collection();
      case "java.util.List": return p(80) ? fill(p(50) ? new ArrayList<>() : new LinkedList<>()) : Arrays.asList(elements().toArray());
      case "java.util.Set": return p(50) ? fill(new HashSet<>()) : fill(new TreeSet<>());
      case "java.util.Map": return map();
      case "java.util.Iterator": return collection().iterator();
      case "java.util.Enumeration": return Collections.enumeration(collection());
      case "java.util.SortedMap": return fill(new TreeMap<>());
      case "java.util.SortedSet": return fill(new TreeSet<>());
      case "java.util.Locale": return pick(Locale.ROOT, Locale.US, Locale.ENGLISH);
      case "java.util.Random": return new Random(big());
      case "java.util.BitSet": { BitSet b = new BitSet(); for (int i = next(6); i > 0; i--) b.set(next(130)); return b; }
      case "java.util.Properties": { Properties q = new Properties(); for (int i = next(4); i > 0; i--) q.setProperty(text(), text()); return q; }
      case "java.util.Date": return new Date(p(50) ? big() % 4000000000000L : 1700000000000L);
      case "java.util.regex.Pattern": return pick(PATTERNS);
      case "java.util.stream.Stream": return elements().stream();
      case "java.util.stream.IntStream": return IntStream.range(0, next(5));
      case "java.util.stream.Collector": return pick(Collectors.toList(), Collectors.joining(","), Collectors.toSet(), Collectors.counting());
      case "java.util.Optional": return Optional.ofNullable(element());
      case "java.math.BigInteger": return pick(java.math.BigInteger.ZERO, java.math.BigInteger.ONE, new java.math.BigInteger("-1"), java.math.BigInteger.valueOf(big()), new java.math.BigInteger("123456789012345678901234567890"), new java.math.BigInteger("-340282366920938463463374607431768211456"), java.math.BigInteger.valueOf(small()), java.math.BigInteger.valueOf(number()));
      case "java.math.BigDecimal": return pick(new java.math.BigDecimal("0"), new java.math.BigDecimal("0.00"), new java.math.BigDecimal("1.50"), new java.math.BigDecimal("-12345.6789"), new java.math.BigDecimal("1E+3"), new java.math.BigDecimal("9.99E-10"), java.math.BigDecimal.valueOf(big()), new java.math.BigDecimal(small()), new java.math.BigDecimal("0.3333333333333333333333"));
      case "java.math.MathContext": return pick(java.math.MathContext.DECIMAL32, java.math.MathContext.DECIMAL64, java.math.MathContext.DECIMAL128, java.math.MathContext.UNLIMITED, new java.math.MathContext(3));
      case "java.nio.charset.Charset": return pick(StandardCharsets.UTF_8, StandardCharsets.US_ASCII, StandardCharsets.ISO_8859_1, StandardCharsets.UTF_16, StandardCharsets.UTF_16BE, StandardCharsets.UTF_16LE);
      case "java.nio.file.Path": return Paths.get(pick("f1", "d1", "d1/f2", "a/./b/../c", "x.txt", "", "/abs/x", "a//b"));
      case "java.io.File": return new java.io.File(pick("f1", "d1", "d1/f2", "x.txt", "", "/abs/x"));
      case "java.io.InputStream": case "java.io.ByteArrayInputStream": return new java.io.ByteArrayInputStream(bytes());
      case "java.io.OutputStream": case "java.io.ByteArrayOutputStream": return new java.io.ByteArrayOutputStream();
      case "java.io.Reader": case "java.io.StringReader": return new java.io.StringReader(text());
      case "java.io.Writer": case "java.io.StringWriter": case "java.lang.Appendable": return new java.io.StringWriter();
      case "java.io.PrintStream": return new java.io.PrintStream(new java.io.ByteArrayOutputStream());
      case "java.io.PrintWriter": return new java.io.PrintWriter(new java.io.StringWriter());
      case "java.nio.CharBuffer": return java.nio.CharBuffer.wrap(text());
      case "java.nio.ByteBuffer": return java.nio.ByteBuffer.wrap(bytes());
      case "java.lang.Throwable": return p(50) ? new RuntimeException(text()) : new Exception("e", new Error("cause"));
      case "java.lang.StringBuilder[]": return NONE;
      default:
    }
    if (t.isArray()) {
      Class<?> e = t.getComponentType();
      if (t == byte[].class) return bytes();
      if (t == char[].class) return text().toCharArray();
      int k = next(6);
      Object a = Array.newInstance(e, k);
      for (int i = 0; i < k; i++) { Object x = arg(e); if (x == NONE) return NONE; Array.set(a, i, x); }
      return a;
    }
    if (t.isEnum()) return pick(t.getEnumConstants());
    if (n.startsWith("java.util.function.") || t.isInterface()) { Object f = function(n); return f == null && !n.equals("java.util.Comparator") ? NONE : f; }
    return NONE;
  }
  static byte[] bytes() { if (p(60)) return text().getBytes(StandardCharsets.UTF_8); byte[] b = new byte[next(12)]; for (int i = 0; i < b.length; i++) b[i] = (byte) next(256); return b; }

  // ---------------------------------------------------------------- results as text

  static StringBuilder said;
  static void say(String s) { said.append(" {").append(s).append('}'); }

  static String quote(String s) {
    s = s.replaceAll("@[0-9a-f]{4,}", "@");
    StringBuilder b = new StringBuilder("\"");
    for (int i = 0; i < s.length() && i < 200; i++) { char c = s.charAt(i); if (c < 32 || c > 126) { String h = Integer.toHexString(c); b.append("\\u").append("0000".substring(h.length())).append(h); } else b.append(c); }
    if (s.length() > 200) b.append("...").append(s.length()).append(' ').append(s.hashCode());
    return b.append('"').toString();
  }

  static String show(Object o, int depth) { try { return text(o, depth); } catch (RuntimeException e) { return "no text: " + failure(e); } }
  static String text(Object o, int depth) {
    if (o == null) return "null";
    if (o instanceof String) return quote((String) o);
    if (o instanceof Number || o instanceof Boolean) return o.getClass().getSimpleName() + ":" + (o.getClass().getName().contains("$") || o.getClass().getName().contains("Lazily") ? "" : o.toString());
    if (o instanceof Character) return "Character:" + (int) (Character) o;
    if (o instanceof Enum) return ((Enum<?>) o).name();
    if (o instanceof Class) return ((Class<?>) o).getName();
    if (o instanceof Throwable) return failure((Throwable) o);
    if (depth > 4) return "...";
    StringBuilder b = new StringBuilder();
    Class<?> c = o.getClass();
    if (c.isArray()) { int n = Array.getLength(o); b.append(c.getComponentType().getSimpleName()).append('['); for (int i = 0; i < n && i < 40; i++) b.append(i > 0 ? ", " : "").append(show(Array.get(o, i), depth + 1)); return b.append(n > 40 ? "..." + n : "").append(']').toString(); }
    if (o instanceof CharSequence) return c.getSimpleName() + quote(o.toString());
    if (o instanceof Map.Entry) return show(((Map.Entry<?, ?>) o).getKey(), depth + 1) + "=" + show(((Map.Entry<?, ?>) o).getValue(), depth + 1);
    try {
      if (o instanceof Collection) {
        Collection<?> l = (Collection<?>) o;
        b.append(o instanceof List ? "List" : o instanceof Set ? "Set" : "Collection").append(l.size()).append('[');
        int i = 0;
        for (Object x : l) { b.append(i > 0 ? ", " : "").append(show(x, depth + 1)); if (++i > 40) break; }
        return b.append(']').toString();
      }
      if (o instanceof Map) {
        Map<?, ?> m = (Map<?, ?>) o;
        b.append("Map").append(m.size()).append('{');
        int i = 0;
        for (Map.Entry<?, ?> x : m.entrySet()) { b.append(i > 0 ? ", " : "").append(show(x, depth + 1)); if (++i > 40) break; }
        return b.append('}').toString();
      }
    } catch (RuntimeException e) { return b.append(failure(e)).toString(); }
    if (o instanceof java.io.ByteArrayOutputStream) return "bytes" + show(((java.io.ByteArrayOutputStream) o).toByteArray(), depth + 1);
    if (o instanceof java.io.StringWriter) return "written" + quote(o.toString());
    if (o instanceof Pattern) return "Pattern" + quote(((Pattern) o).pattern()) + ((Pattern) o).flags();
    if (o instanceof java.util.stream.BaseStream || o instanceof Iterator || o instanceof Enumeration) return "...";
    if (o instanceof Random || o instanceof java.io.InputStream || o instanceof java.io.OutputStream || o instanceof java.io.Reader || o instanceof java.io.Writer || o instanceof Comparator || o instanceof Thread) return "object";
    // Only what has a text of its own.
    try { if (c.getMethod("toString").getDeclaringClass() == Object.class) return "object"; } catch (NoSuchMethodException e) { return "object"; }
    String s = o.toString();
    return s == null ? "null!" : s.contains("$$Lambda") || s.matches("(?s).*@[0-9a-f]{4,}.*") ? "object" : c.getSimpleName() + quote(s);
  }

  static String failure(Throwable e) { String m; try { m = e.getMessage(); } catch (RuntimeException x) { m = "message fails: " + x; } return e.getClass().getName() + (m == null ? "" : ": " + quote(m.replaceAll("@[0-9a-f]{4,}", "@"))); }

  // ---------------------------------------------------------------- methods

  static Class<?>[] params(Object e) { return e instanceof Constructor ? ((Constructor<?>) e).getParameterTypes() : ((Method) e).getParameterTypes(); }
  static String name(Object e) { StringBuilder b = new StringBuilder(e instanceof Constructor ? "new" : ((Method) e).getName()).append('('); String s = ""; for (Class<?> t : params(e)) { b.append(s).append(t.getName()); s = ","; } return b.append(')').toString(); }

  static void list(String file) throws Exception {
    for (String c : Files.readAllLines(Paths.get(file))) {
      Class<?> k;
      try { k = Class.forName(c, false, ClassLoader.getSystemClassLoader()); } catch (Throwable e) { continue; }
      if (!Modifier.isPublic(k.getModifiers())) continue;
      if (!Modifier.isAbstract(k.getModifiers())) for (Constructor<?> x : k.getConstructors()) System.out.println(c + "\t" + name(x));
      // What Object gives is a number that changes from run to run.
      for (Method m : k.getMethods()) if (!m.isBridge() && !m.isSynthetic() && !(m.getDeclaringClass() == Object.class && (m.getName().equals("hashCode") || m.getName().equals("toString")))) System.out.println(c + "\t" + name(m) + (Modifier.isStatic(m.getModifiers()) ? "\tstatic" : ""));
    }
  }

static Object find(String[] x) throws Exception { Class<?> c = Class.forName(x[0], false, ClassLoader.getSystemClassLoader()); return x[1].startsWith("new(") ? c.getConstructor(types(x[1])) : c.getMethod(x[1].substring(0, x[1].indexOf('(')), types(x[1])); }
static void find(String file) throws Exception {
  for (String l : Files.readAllLines(Paths.get(file))) try { if (find(l.split("\t")) != null) System.out.println(l); } catch (ClassNotFoundException | NoSuchMethodException | LinkageError e) { }
}

static Class<?> type(String n) throws ClassNotFoundException {
    switch (n) { case "int": return int.class; case "long": return long.class; case "boolean": return boolean.class; case "char": return char.class; case "byte": return byte.class; case "short": return short.class; case "float": return float.class; case "double": return double.class; default: return Class.forName(n); }
  }
  static Class<?>[] types(String sig) throws ClassNotFoundException {
    String in = sig.substring(sig.indexOf('(') + 1, sig.length() - 1);
    if (in.isEmpty()) return new Class<?>[0];
    String[] l = in.split(",");
    Class<?>[] r = new Class<?>[l.length];
    for (int i = 0; i < l.length; i++) r[i] = type(l[i]);
    return r;
  }

  /** What depends on the time, the machine or chance, waits, or changes the process. */
  static final Pattern SKIP = Pattern.compile("(?x) wait.* | notify.* | getClass.* | finalize.* | .*\\#(sleep|join|park|await|exit|halt|gc|random|currentTimeMillis|nanoTime|identityHashCode|getenv|load|loadLibrary|setIn|setOut|setErr|setProperties|setProperty|clearProperty|getProperties|setSecurityManager|inheritedChannel|console"
      + "|availableProcessors|freeMemory|totalMemory|maxMemory|exec|addShutdownHook|removeShutdownHook|now|randomUUID|getId|threadId|start|run|interrupt|stop|suspend|resume|setDaemon|setPriority|dumpStack|getStackTrace|printStackTrace|setStackTrace|fillInStackTrace|getAllStackTraces"
      + "|take|put\\(java.lang.Object,long.*|poll\\(long.*|offer\\(java.lang.Object,long.*|takeFirst|takeLast|putFirst|putLast|parallel.*|spliterator|stream\\(\\)x|lastModified|getFreeSpace|getTotalSpace|getUsableSpace|createTempFile|createTempDirectory|deleteOnExit|setLastModified"
      + "|getAbsolutePath|getAbsoluteFile|getCanonicalPath|getCanonicalFile|toAbsolutePath|toRealPath|toURI|toUri|toURL|listRoots|hash|checkAccess|getLocalHost|getContextClassLoader|getThreadGroup|getUncaughtExceptionHandler|getDefaultUncaughtExceptionHandler|activeCount|enumerate|onSpinWait|yield"
      + "|getProperty|getSecurityManager|lineSeparator|getLogger|runFinalization|traceInstructions|traceMethodCalls|version|limit.*x|generate|iterate|getModule|getProtectionDomain|getResource.*|getClassLoader|describeConstable|resolveConstantDesc|getSigners|desiredAssertionStatus|getPackage.*)(\\(.*)?");

  static void run(String[] a) throws Exception {
    Map<String, List<Object>> by = new LinkedHashMap<>();
    for (String l : Files.readAllLines(Paths.get(a[1]))) {
      String[] x = l.split("\t");
      if (SKIP.matcher(x[1]).matches() || SKIP.matcher("#" + x[1]).matches() || SKIP.matcher("#" + x[1].substring(0, x[1].indexOf('('))).matches()) continue;
      Object e = find(x);
      by.computeIfAbsent(x[0], k -> new ArrayList<>()).add(e);
    }
    long seed = Long.parseLong(a[2]);
    int count = Integer.parseInt(a[3]), only = a.length > 4 ? Integer.parseInt(a[4]) : -1, n = 0;
    for (Map.Entry<String, List<Object>> e : by.entrySet()) {
      Class<?> c = Class.forName(e.getKey());
      List<Object> makers = new ArrayList<>(), calls = new ArrayList<>(), statics = new ArrayList<>();
      for (Object x : e.getValue()) if (x instanceof Constructor) makers.add(x); else if (x instanceof Method && Modifier.isStatic(((Method) x).getModifiers())) { statics.add(x); if (c.isAssignableFrom(((Method) x).getReturnType())) makers.add(x); } else calls.add(x);
      tame = e.getKey().equals("java.math.BigDecimal") || e.getKey().equals("java.math.BigInteger") || e.getKey().equals("java.math.MathContext");
      for (int i = 0; i < count; i++, n++) {
        if (only >= 0 && n != only) continue;
        state = (seed * 1000003 + e.getKey().hashCode()) * 1000003 + i;
        for (int k = 0; k < 4; k++) next(2);
        theme = p(45) ? 0 : p(80) ? 1 : 2;
        System.out.println(n + " " + e.getKey() + one(c, makers, calls, statics, only >= 0));
      }
    }
  }

  static Object call(Object x, Object on, StringBuilder b, boolean args) throws Exception {
    Class<?>[] ts = params(x);
    Object[] v = new Object[ts.length];
    for (int i = 0; i < v.length; i++) { v[i] = arg(ts[i]); if (v[i] == NONE) return NONE; }
    b.append(" | ").append(name(x));
    if (args) for (Object o : v) b.append(' ').append(show(o, 1));
    said = b;
    Object r = null;
    try { r = x instanceof Constructor ? ((Constructor<?>) x).newInstance(v) : ((Method) x).invoke(on, v); if (!(x instanceof Constructor)) b.append(" -> ").append(show(r, 0)); }
    catch (InvocationTargetException e) { b.append(" !! ").append(failure(e.getCause())); }
    catch (IllegalArgumentException e) { b.append(" !! ").append(failure(e.getCause() == null ? e : e.getCause())); } // null where native code wants an array
    catch (IllegalAccessException e) { return NONE; }
    // What it did to its arguments.
    for (Object o : v) if (o != null && (o.getClass().isArray() || o instanceof Collection || o instanceof Map || o instanceof StringBuilder || o instanceof java.io.ByteArrayOutputStream || o instanceof java.io.StringWriter)) b.append(" & ").append(show(o, 1));
    return r;
  }

  static String one(Class<?> c, List<Object> makers, List<Object> calls, List<Object> statics, boolean args) throws Exception {
    StringBuilder b = new StringBuilder();
    Object on = known(c);
    if (on == null && !makers.isEmpty() && !calls.isEmpty()) for (int i = 0; i < 6 && (on == null || on == NONE); i++) on = call(makers.get(next(makers.size())), null, b, args);
    if (on == null || on == NONE || calls.isEmpty() || p(statics.size() * 100 / (statics.size() + calls.size()))) {
      for (int i = 0; i < 6 && !statics.isEmpty(); i++) call(statics.get(next(statics.size())), null, b, args);
      return b.toString();
    }
    b.append(" = ").append(show(on, 0));
    for (int i = 1 + next(8); i > 0; i--) {
      Object x = calls.get(next(calls.size()));
      int at = b.length();
      Object r = call(x, on, b, args);
      if (r == NONE) { b.setLength(at); continue; }
      b.append(" : ").append(show(on, 1));
      // Goes on with what came out now and then: a part of a list, the entries of a map, an iterator.
      if (r != null && r != on && p(40) && (r instanceof Iterator || r instanceof Collection || r instanceof Map || r instanceof Map.Entry || r instanceof java.util.stream.BaseStream || r instanceof java.util.regex.Matcher || r instanceof Optional)) follow(r, b, args);
    }
    return b.toString();
  }

  /** Calls on an object that came out of another one, by the interface that everybody knows. */
  static void follow(Object r, StringBuilder b, boolean args) throws Exception {
    Class<?> t = r instanceof ListIterator ? ListIterator.class : r instanceof Iterator ? Iterator.class : r instanceof List ? List.class : r instanceof Set ? Set.class : r instanceof Collection ? Collection.class : r instanceof Map ? Map.class : r instanceof Map.Entry ? Map.Entry.class
        : r instanceof Stream ? Stream.class : r instanceof IntStream ? IntStream.class : r instanceof java.util.regex.Matcher ? java.util.regex.Matcher.class : r instanceof Optional ? Optional.class : null;
    if (t == null) return;
    List<Object> l = FOLLOW.get(t.getName());
    if (l == null || l.isEmpty()) return;
    b.append(" (");
    for (int i = 1 + next(4); i > 0; i--) { int at = b.length(); Object x = call(l.get(next(l.size())), r, b, args); if (x == NONE) b.setLength(at); }
    b.append(" )");
  }
  static final Map<String, List<Object>> FOLLOW = new HashMap<>();

  /** Objects of classes that nothing in the list makes. */
  static Object known(Class<?> c) throws Exception {
    switch (c.getName()) {
      case "java.util.regex.Matcher": return pick(PATTERNS).matcher(text());
      case "java.util.stream.Stream": return elements().stream();
      case "java.util.stream.IntStream": return IntStream.of(number(), small(), small()).limit(next(4));
      case "java.util.stream.LongStream": return LongStream.of(big(), small(), small()).limit(next(4));
      case "java.util.stream.DoubleStream": return DoubleStream.of(real(), small(), real()).limit(next(4));
      case "java.util.Iterator": return fill(new ArrayList<>()).iterator();
      case "java.util.ListIterator": return fill(p(50) ? new ArrayList<>() : new LinkedList<>()).listIterator();
      case "java.util.List": return p(30) ? Arrays.asList(elements().toArray()) : p(50) ? fill(new ArrayList<>()).subList(0, 0) : fill(new Vector<>());
      case "java.util.Map": return map();
      case "java.util.Set": return p(30) ? map().keySet() : fill(new HashSet<>());
      case "java.util.Collection": return p(30) ? map().values() : collection();
      case "java.util.AbstractMap$SimpleEntry": return new AbstractMap.SimpleEntry<>(element(), element());
      case "java.lang.String": return p(50) ? text() : null;
      case "java.math.BigInteger": case "java.math.BigDecimal": case "java.lang.Integer": case "java.lang.Long": case "java.lang.Double": return p(70) ? arg(c) : null;
      default: return null;
    }
  }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("list")) { list(a[1]); return; }
    if (a[0].equals("find")) { find(a[1]); return; }
    for (String l : Files.readAllLines(Paths.get(a[1]))) {
      String[] x = l.split("\t");
      if (!x[0].matches("java\\.util\\.(ListIterator|Iterator|List|Set|Collection|Map|Map\\$Entry|Optional|stream\\.Stream|stream\\.IntStream|regex\\.Matcher)") || x.length > 2 || SKIP.matcher("#" + x[1].substring(0, x[1].indexOf('('))).matches() || SKIP.matcher(x[1]).matches()) continue;
      Class<?> c = Class.forName(x[0]);
      FOLLOW.computeIfAbsent(x[0], k -> new ArrayList<>()).add(c.getMethod(x[1].substring(0, x[1].indexOf('(')), types(x[1])));
    }
    run(a);
  }
}
