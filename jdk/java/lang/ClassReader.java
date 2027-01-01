package java.lang;

import java.lang.UserClass.*;
import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;

/** Reads a .class file into a {@link UserClass}, and knows its constant pool. */
final class ClassReader {
  static final class Handle { final int kind; final Object target; Handle(int kind, Object target) { this.kind = kind; this.target = target; } }
  static final class Type { final String desc; Type(String desc) { this.desc = desc; } }
  static final class Bootstrap { int handle; int[] args; }

  final byte[] file;
  final int[] at;
  /** What each constant stands for so far: values, classes, fields and methods. */
  final Object[] pool;
  final UserClass cls;
  Bootstrap[] bootstraps = {};
  private int pos;

  private int u2() { pos += 2; return u2(pos - 2); }
  private int u4() { pos += 4; return i4(pos - 4); }
  int u2(int p) { return (file[p] & 255) << 8 | file[p + 1] & 255; }
  int i4(int p) { return u2(p) << 16 | u2(p + 2); }

  static Class<?> define(ClassLoader loader, String expected, byte[] b) { return new ClassReader(loader, expected == null ? null : expected.replace('.', '/'), b).cls.self; }

  private ClassReader(ClassLoader loader, String expected, byte[] b) {
    file = b;
    String shown = expected == null ? "Unknown" : expected;
    if (b.length >= 4 && i4(0) != 0xcafebabe) throw new ClassFormatError("Incompatible magic value " + Integer.toUnsignedString(i4(0)) + " in class file " + shown);
    if (b.length < 10) throw new ClassFormatError("Truncated class file");
    int minor = u2(4), major = u2(6), n = u2(8);
    if (major > 65) throw new UnsupportedClassVersionError(shown + " has been compiled by a more recent version of the Java Runtime (class file version " + major + "." + minor + "), this version of the Java Runtime only recognizes class file versions up to 65.0");
    at = new int[n];
    pool = new Object[n];
    int p = 10;
    try {
      for (int i = 1; i < n; i++) {
        at[i] = p;
        switch (b[p]) {
          case 1: p += 3 + u2(p + 1); break;
          case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: p += 5; break;
          case 5: case 6: p += 9; i++; break;
          case 7: case 8: case 16: case 19: case 20: p += 3; break;
          case 15: p += 4; break;
          default: throw new ClassFormatError("Unknown constant tag " + b[p] + " in class file " + shown);
        }
      }
      pos = p + 2;
      String name = className(u2());
      if (expected != null && !name.equals(expected.replace('/', '.'))) throw new NoClassDefFoundError(expected + " (wrong name: " + name.replace('.', '/') + ")");
      cls = new UserClass(loader, name);
      cls.file = this;
      cls.access = u2(p);
      read();
    } catch (ArrayIndexOutOfBoundsException e) { throw new ClassFormatError("Truncated class file"); }
    cls.link();
  }

  String utf(int i) {
    int p = at[i], n = u2(p + 1), end = p + 3 + n, k = 0;
    p += 3;
    char[] r = new char[n];
    while (p < end) {
      int c = file[p++] & 255;
      if (c >= 0xe0) { c = (c & 15) << 12 | (file[p] & 63) << 6 | file[p + 1] & 63; p += 2; } else if (c >= 0xc0) c = (c & 31) << 6 | file[p++] & 63;
      r[k++] = (char) c;
    }
    return new String(r, 0, k);
  }
  /** What Java says when an instruction meets a null. */
  NullPointerException nullAt(Meth m, int pc) { return new NullPointerException(0, new NullText(new NullFlow(file, at, m.code, m.handlers, pc), m.attributes, m.isStatic(), m.desc).at(pc)); }
  String className(int i) { return utf(u2(at[i] + 1)).replace('/', '.'); }

  private void read() {
    int up = u2();
    cls.sup = up == 0 ? null : cls.load(className(up));
    cls.ifs = new Class<?>[u2()];
    for (int i = 0; i < cls.ifs.length; i++) cls.ifs[i] = cls.load(className(u2()));
    for (int n = u2(); n > 0; n--) {
      Fld v = new Fld();
      v.flags = u2(); v.name = utf(u2()); v.type = utf(u2()).replace('/', '.');
      for (int k = u2(); k > 0; k--) {
        String a = utf(u2());
        int next = u4() + pos;
        if (a.equals("ConstantValue")) v.constant = constant(u2()); else if (a.equals("RuntimeVisibleAnnotations")) v.notes = Arrays.copyOfRange(file, pos, next);
        pos = next;
      }
      cls.fields.add(v);
    }
    for (int n = u2(); n > 0; n--) {
      Meth m = new Meth();
      m.flags = u2(); m.name = utf(u2()); m.desc = utf(u2()).replace('/', '.');
      for (int k = u2(); k > 0; k--) {
        String a = utf(u2());
        int next = u4() + pos;
        if (a.equals("Code")) {
          m.stack = u2(); m.locals = u2();
          int len = u4();
          m.code = Arrays.copyOfRange(file, pos, pos + len);
          pos += len;
          m.handlers = new int[u2() * 4];
          for (int i = 0; i < m.handlers.length; i++) m.handlers[i] = u2();
          m.attributes = pos;
        } else if (a.equals("RuntimeVisibleAnnotations")) m.notes = Arrays.copyOfRange(file, pos, next);
        else if (a.equals("AnnotationDefault")) m.standard = Arrays.copyOfRange(file, pos, next);
        else if (a.equals("Exceptions")) { StringJoiner j = new StringJoiner(","); for (int i = u2(); i > 0; i--) j.add(className(u2())); m.thrown = j.toString(); }
        pos = next;
      }
      cls.add(m);
    }
    for (int k = u2(); k > 0; k--) {
      String a = utf(u2());
      int next = u4() + pos;
      if (a.equals("RuntimeVisibleAnnotations")) cls.notes = Arrays.copyOfRange(file, pos, next);
      else if (a.equals("InnerClasses")) for (int i = u2(); i > 0; i--) { int c = u2(); u2(); u2(); int f = u2(); if (className(c).equals(cls.name)) cls.modifiers = f; }
      else if (a.equals("NestHost")) cls.nest = className(u2());
      else if (a.equals("Signature")) cls.compares = compares(utf(u2()), "Ljava/lang/Comparable<L" + cls.name.replace('.', '/') + ";>;");
      else if (a.equals("BootstrapMethods")) {
        bootstraps = new Bootstrap[u2()];
        for (int i = 0; i < bootstraps.length; i++) {
          Bootstrap x = bootstraps[i] = new Bootstrap();
          x.handle = u2();
          x.args = new int[u2()];
          for (int j = 0; j < x.args.length; j++) x.args[j] = u2();
        }
      }
      pos = next;
    }
  }

  /** Whether a generic class names this interface, and not only inside of another type. */
  private static boolean compares(String s, String type) {
    int depth = 0;
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (depth == 0 && s.startsWith(type, i)) return true; if (c == '<') depth++; else if (c == '>') depth--; }
    return false;
  }

  /** The value of a constant; classes, fields and methods are looked up. */
  Object constant(int i) {
    Object o = pool[i];
    if (o != null) return o;
    int p = at[i];
    switch (file[p]) {
      case 3: o = i4(p + 1); break;
      case 4: o = Float.intBitsToFloat(i4(p + 1)); break;
      case 5: o = (long) i4(p + 1) << 32 | i4(p + 5) & 0xffffffffL; break;
      case 6: o = Double.longBitsToDouble((long) i4(p + 1) << 32 | i4(p + 5) & 0xffffffffL); break;
      case 7: o = cls.load(className(i)); break;
      case 8: o = utf(u2(p + 1)).intern(); break;
      case 9: { int nt = at[u2(p + 3)]; o = UserClass.field((Class<?>) constant(u2(p + 1)), utf(u2(nt + 1)), utf(u2(nt + 3)).replace('/', '.')); break; }
      case 10: case 11: { int nt = at[u2(p + 3)]; o = UserClass.method((Class<?>) constant(u2(p + 1)), utf(u2(nt + 1)), utf(u2(nt + 3)).replace('/', '.')); break; }
      case 15: o = new Handle(file[p + 1], constant(u2(p + 2))); break;
      case 16: o = new Type(utf(u2(p + 1)).replace('/', '.')); break;
      default: throw new ClassFormatError("constant " + file[p] + " in " + cls.name);
    }
    put(pool, i, o);
    return o;
  }
  /** Puts an object where others find it without a lock: all that it has comes before. */
  static void put(Object[] l, int i, Object o) { java.io.Raw.putObjectV(l, 3 + i, o); }

  // ---------------------------------------------------------------- annotations

  // They are proxies, with numbers below 0 for java.lang.Reflection.
  private static final List<Annotation> NOTES = new ArrayList<>();
  static Annotation note(int n) { synchronized (NOTES) { return NOTES.get(-n - 1); } }
  private final Map<byte[], String> known = new IdentityHashMap<>();
  synchronized String notes(byte[] b) {
    if (b == null) return "-";
    String k = known.get(b);
    if (k != null) return k;
    StringBuilder s = new StringBuilder();
    for (Annotation a : annotations(b)) synchronized (NOTES) { NOTES.add(a); s.append(s.length() > 0 ? "," : "").append(-NOTES.size()); }
    k = s.length() == 0 ? "-" : s.toString();
    known.put(b, k);
    return k;
  }
  List<Annotation> annotations(byte[] b) {
    List<Annotation> l = new ArrayList<>();
    if (b == null) return l;
    int[] p = {2};
    for (int n = (b[0] & 255) << 8 | b[1] & 255; n > 0; n--) { Annotation a = annotation(b, p); if (a != null) l.add(a); }
    return l;
  }
  private static int u2(byte[] b, int[] p) { int v = (b[p[0]] & 255) << 8 | b[p[0] + 1] & 255; p[0] += 2; return v; }

  private Annotation annotation(byte[] b, int[] p) {
    String t = utf(u2(b, p)).replace('/', '.');
    Class<?> c = null;
    try { c = cls.type(t); } catch (NoClassDefFoundError e) { }
    // The elements that have a default come first, in the order of a HashMap. That is the order in which an annotation is printed.
    Map<String, Object> d = new HashMap<>(0);
    if (c != null && c.user == null) { for (String[] x : Reflection.members(c, "E")) if (!x[3].equals("-")) d.put(x[1], standard(x[2], x[3])); }
    else if (c != null && c.user.file != null) for (Meth m : c.user.meths) if (m.standard != null) d.put(m.name, c.user.file.element(m.standard, new int[1], c, m.name));
    Map<String, Object> v = new LinkedHashMap<>(d);
    for (int n = u2(b, p); n > 0; n--) { String k = utf(u2(b, p)); v.put(k, element(b, p, c, k)); }
    if (c == null) return null;
    return (Annotation) Proxy.newProxyInstance(cls.loader, new Class<?>[] {c}, new Values(c, v));
  }
  /** The value of an element that the annotation does not mention, as the translator writes it. */
  private static Object standard(String type, String s) {
    if (s.charAt(0) == 's') { StringBuilder b = new StringBuilder(); for (int i = 1; i < s.length(); i += 4) b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); return b.toString(); }
    String v = s.substring(1);
    if (s.charAt(0) == 'c') return Reflection.type("L" + v + ";");
    switch (type.charAt(0)) {
      case 'I': return Integer.valueOf(v);
      case 'J': return Long.valueOf(v);
      case 'Z': return v.equals("1") || v.equals("true");
      case 'D': return Double.valueOf(v);
      default: return v;
    }
  }
  private Object element(byte[] b, int[] p, Class<?> c, String key) {
    int tag = b[p[0]++];
    switch (tag) {
      case 's': return utf(u2(b, p));
      case 'Z': return !constant(u2(b, p)).equals(0);
      case 'B': return ((Integer) constant(u2(b, p))).byteValue();
      case 'C': return (char) ((Integer) constant(u2(b, p))).intValue();
      case 'S': return ((Integer) constant(u2(b, p))).shortValue();
      case 'I': case 'J': case 'F': case 'D': return constant(u2(b, p));
      case 'c': return cls.type(utf(u2(b, p)).replace('/', '.'));
      case 'e': {
        Class<?> t = cls.type(utf(u2(b, p)).replace('/', '.'));
        String n = utf(u2(b, p));
        for (Object o : t.getEnumConstants()) if (((Enum<?>) o).name().equals(n)) return o;
        return null;
      }
      case '@': return annotation(b, p);
      default: {
        Object[] l = new Object[u2(b, p)];
        for (int i = 0; i < l.length; i++) l[i] = element(b, p, c, key);
        Class<?> t = Object.class;
        if (c != null) for (Method m : c.getDeclaredMethods()) if (m.getName().equals(key)) t = m.getReturnType().getComponentType();
        Object r = java.lang.reflect.Array.newInstance(t, l.length);
        for (int i = 0; i < l.length; i++) java.lang.reflect.Array.set(r, i, l[i]);
        return r;
      }
    }
  }

  /** Answers the calls of an annotation. */
  private static final class Values implements InvocationHandler {
    final Class<?> type;
    final Map<String, Object> values;
    Values(Class<?> type, Map<String, Object> values) { this.type = type; this.values = values; }
    /** An element as it would stand in the source. */
    private static String text(Object o) {
      if (o instanceof String) { StringBuilder b = new StringBuilder("\""); for (int i = 0; i < ((String) o).length(); i++) b.append(text(((String) o).charAt(i))); return b.append('"').toString(); }
      if (o instanceof Character) return "'" + text(((Character) o).charValue()) + "'";
      if (o instanceof Class) return ((Class<?>) o).getCanonicalName() + ".class";
      if (o instanceof Long) return o + "L";
      if (o instanceof Byte) return "(byte)0x" + String.format("%02x", o);
      if (o instanceof Float) { float f = (Float) o; return Float.isNaN(f) ? "0.0f/0.0f" : Float.isInfinite(f) ? f > 0 ? "1.0f/0.0f" : "-1.0f/0.0f" : f + "f"; }
      if (o instanceof Double) { double f = (Double) o; return Double.isNaN(f) ? "0.0/0.0" : Double.isInfinite(f) ? f > 0 ? "1.0/0.0" : "-1.0/0.0" : String.valueOf(f); }
      if (o instanceof Enum) return ((Enum<?>) o).name();
      if (o == null || !o.getClass().isArray()) return String.valueOf(o);
      StringJoiner j = new StringJoiner(", ", "{", "}");
      for (int i = 0; i < java.lang.reflect.Array.getLength(o); i++) j.add(text(java.lang.reflect.Array.get(o, i)));
      return j.toString();
    }
    private static String text(char c) {
      int i = "\b\f\n\r\t'\"\\".indexOf(c);
      return i >= 0 ? "\\" + "bfnrt'\"\\".charAt(i) : c >= ' ' && c < 127 ? String.valueOf(c) : String.format("\\u%04x", (int) c);
    }
    @Override public String toString() {
      StringBuilder b = new StringBuilder("@").append(type.getCanonicalName()).append('(');
      boolean one = values.size() == 1 && values.containsKey("value"), first = true;
      for (Map.Entry<String, Object> e : values.entrySet()) { if (!first) b.append(", "); first = false; if (!one) b.append(e.getKey()).append('='); b.append(text(e.getValue())); }
      return b.append(')').toString();
    }
    private static Object[] all(Object o) { return new Object[] {o}; }
    private static int hash(Object o) { return o.getClass().isArray() ? Arrays.deepHashCode(all(o)) - 31 : o.hashCode(); }
    private boolean same(Object o) throws Throwable {
      if (!type.isInstance(o)) return false;
      for (Map.Entry<String, Object> e : values.entrySet()) if (!Arrays.deepEquals(all(e.getValue()), all(type.getMethod(e.getKey()).invoke(o)))) return false;
      return true;
    }
    @Override public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
      String n = m.getName();
      if (n.equals("annotationType")) return type;
      if (n.equals("toString") && m.getParameterCount() == 0) return toString();
      if (n.equals("hashCode") && m.getParameterCount() == 0) { int h = 0; for (Map.Entry<String, Object> e : values.entrySet()) h += 127 * e.getKey().hashCode() ^ hash(e.getValue()); return h; }
      if (n.equals("equals") && m.getParameterCount() == 1) return args[0] == proxy || same(args[0]);
      Object v = values.get(n);
      if (v == null) throw new java.lang.annotation.IncompleteAnnotationException((Class<? extends Annotation>) type.asSubclass(Annotation.class), n);
      if (!v.getClass().isArray() || java.lang.reflect.Array.getLength(v) == 0) return v;
      // Whoever changes the array does not change the annotation.
      int k = java.lang.reflect.Array.getLength(v);
      Object c = java.lang.reflect.Array.newInstance(v.getClass().getComponentType(), k);
      System.arraycopy(v, 0, c, 0, k);
      return c;
    }
  }
}
