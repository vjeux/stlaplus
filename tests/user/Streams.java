import java.io.*;
import java.math.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Writes objects of the library and of its own classes, shows the bytes, and reads them again. */
public class Streams {
  static byte[] write(Object o) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); ObjectOutputStream s = new ObjectOutputStream(b); s.writeObject(o); s.close(); return b.toByteArray(); }
  static Object read(byte[] b) throws IOException, ClassNotFoundException { return new ObjectInputStream(new ByteArrayInputStream(b)).readObject(); }
  /** The bytes, readable where they are text. */
  static String text(byte[] b) {
    StringBuilder s = new StringBuilder();
    for (byte x : b) if (x > 32 && x < 127 && x != '\\') s.append((char) x); else s.append('\\').append(Integer.toHexString(x & 255 | 256).substring(1));
    return s.toString();
  }
  static void show(String name, Object o) {
    try {
      byte[] b = write(o);
      System.out.println(name + " " + b.length + " " + text(b));
      Object r = read(b);
      String c = r == null ? "null" : r.getClass().getName();
      System.out.println("  = " + c + " " + (r instanceof Object[] ? Arrays.deepToString((Object[]) r) : r instanceof Throwable ? r + " " + ((Throwable) r).getCause() + " " + Arrays.toString(((Throwable) r).getSuppressed()) + " " + Arrays.toString(((Throwable) r).getStackTrace()) : c.contains("$$") || r != null && r.toString().contains("@") ? "" : r));
      byte[] again = write(r);
      if (!Arrays.equals(b, again)) System.out.println("  again: " + text(again));
    } catch (Exception e) { System.out.println(name + " failed: " + e); }
  }

  static class Base { int hidden = 3; Base() { hidden = 4; } }
  static class Node extends Base implements Serializable {
    private static final long serialVersionUID = 77;
    int i = -5; long l = 1L << 40; double d = 0.1; float f = 1.5f; byte b = -2; short s = 300; char c = '\u20ac'; boolean z = true;
    String text = "text"; Object any; int[][] grid = {{1}, {}, null}; Node next; transient int gone = 9; static int count = 4;
    @Override public String toString() { return i + " " + l + " " + d + " " + f + " " + b + " " + s + " " + (int) c + " " + z + " " + text + " " + any + " " + Arrays.deepToString(grid) + " " + gone + " " + hidden + (next == null ? "" : next == this ? " self" : " (" + next + ")"); }
  }
  /** Without a number of its own: Java computes one of the name, the modifiers and the members. */
  static abstract class Plain implements Serializable, Comparable<Plain> { protected int a; private String secret = "s"; public static final int K = 3; static int count; static { count++; } abstract void f(int[] x, String s) throws IOException; private void g() {} public int compareTo(Plain o) { return 0; } }
  static class Plainer extends Plain { long q = 6; void f(int[] x, String s) {} Plainer() {} private Plainer(int a) {} public String toString() { return a + " " + q; } }
  static class Custom implements Serializable {
    private static final long serialVersionUID = 1;
    int x = 1; transient List<String> l = new ArrayList<>(List.of("a", "b"));
    private void writeObject(ObjectOutputStream o) throws IOException { o.defaultWriteObject(); o.writeInt(l.size()); for (String s : l) o.writeUTF(s); o.writeObject(l); o.writeByte(7); o.writeDouble(2.5); }
    private void readObject(ObjectInputStream i) throws IOException, ClassNotFoundException { i.defaultReadObject(); int n = i.readInt(); l = new LinkedList<>(); while (n-- > 0) l.add(i.readUTF()); l.add(i.readObject() + "" + i.readByte()); }
    @Override public String toString() { return x + " " + l; }
  }
  static class Fields implements Serializable {
    private static final long serialVersionUID = 2;
    private static final ObjectStreamField[] serialPersistentFields = {new ObjectStreamField("size", int.class), new ObjectStreamField("name", String.class), new ObjectStreamField("parts", int[].class), new ObjectStreamField("w", double.class)};
    int n = 5; String s = "fields";
    private void writeObject(ObjectOutputStream o) throws IOException { ObjectOutputStream.PutField f = o.putFields(); f.put("size", n); f.put("name", s); f.put("parts", new int[] {n, n}); o.writeFields(); o.writeInt(8); }
    private void readObject(ObjectInputStream i) throws IOException, ClassNotFoundException { ObjectInputStream.GetField f = i.readFields(); n = f.get("size", -1) + i.readInt(); s = f.get("name", null) + "!" + ((int[]) f.get("parts", null)).length + f.get("w", 3.0) + f.defaulted("w"); }
    @Override public String toString() { return n + " " + s; }
  }
  static class Single implements Serializable { static final Single ONE = new Single(); private Object readResolve() { return ONE; } @Override public String toString() { return "" + (this == ONE); } }
  static class Stand implements Serializable { String real; Stand(String s) { real = s; } private Object readResolve() { return new Hidden(real + "+"); } }
  static class Hidden implements Serializable { String s; Hidden(String s) { this.s = s; } private Object writeReplace() { return new Stand(s); } @Override public String toString() { return "hidden " + s; } }
  enum Color { RED, GREEN { @Override int v() { return 2; } }; int v() { return 1; } }
  interface Thing { int f(); }

  static <T extends Throwable> T bare(T t) { t.setStackTrace(new StackTraceElement[] {new StackTraceElement("a.B", "m", "B.java", 12), new StackTraceElement("C", "n", null, -2)}); return t; }

  public static void main(String[] a) throws Exception {
    show("null", null); show("string", "a\u0000\u00e9\u20ac\ud83d\ude00"); show("integer", 7); show("long", -7L); show("double", 1.5); show("char", 'c'); show("bool", true); show("byte", (byte) 1); show("short", (short) 2); show("float", 2f);
    show("ints", new int[] {1, -1}); show("strings", new String[] {"a", null, "a"}); show("bytes", new byte[300]); show("nested", new long[][] {{1}, {2, 3}}); show("doubles", new double[] {0.5}); show("bools", new boolean[] {true}); show("chars", new char[] {'x'}); show("floats", new float[] {1}); show("shorts", new short[] {1}); show("objects", new Object[] {1, "b", new Object[0]});
    Node n = new Node(); n.any = List.of(1); n.next = new Node(); n.next.next = n.next; show("node", n);
    show("plain", new Plainer()); show("custom", new Custom()); show("fields", new Fields()); show("single", new Single()); show("hidden", new Hidden("h"));
    show("enum", Color.RED); show("enum with body", Color.GREEN); show("enums", new Color[] {Color.GREEN, Color.RED, Color.GREEN}); show("class", String.class); show("classes", new Class<?>[] {Node.class, Color.class, int[].class});
    show("ArrayList", new ArrayList<>(List.of("a", "b"))); show("LinkedList", new LinkedList<>(List.of("a", "b"))); show("HashMap", new HashMap<>(Map.of("k", 1))); show("empty HashMap", new HashMap<>()); show("HashMap 40", new HashMap<>(40));
    Map<Object, Object> big = new HashMap<>(); for (int i = 0; i < 40; i++) big.put("key" + i, i % 3); show("big HashMap", big);
    Map<Object, Object> l = new LinkedHashMap<>(8, 0.5f, true); l.put("x", "y"); l.put("a", null); show("LinkedHashMap", l); show("HashSet", new HashSet<>(List.of("a", 3))); show("LinkedHashSet", new LinkedHashSet<>(List.of("z", "a"))); show("TreeMap", new TreeMap<>(Map.of("k", 1, "a", 2))); show("TreeSet", new TreeSet<>(List.of("a", "b"))); TreeSet<String> back = new TreeSet<>(Collections.reverseOrder()); back.add("a"); back.add("b"); show("TreeSet backward", back);
    Hashtable<String, Integer> h = new Hashtable<>(); for (int i = 0; i < 12; i++) h.put("h" + i, i); show("Hashtable", h); Properties p = new Properties(); p.setProperty("a", "1"); p.setProperty("b", "2"); show("Properties", p); Vector<String> v = new Vector<>(3, 2); v.add("a"); show("Vector", v); show("Stack", new Stack<>());
    show("ArrayDeque", new ArrayDeque<>(List.of("a", "b"))); show("PriorityQueue", new PriorityQueue<>(List.of("b", "a", "c"))); BitSet s = new BitSet(); s.set(70); show("BitSet", s); show("EnumSet", EnumSet.of(Color.RED, Color.GREEN));
    show("List.of", List.of("a", "b", "c")); show("List.of 0", List.of()); show("Set.of", Set.of("a")); show("Map.of", Map.of("a", 1)); show("asList", Arrays.asList("a", "b")); show("singletonList", Collections.singletonList("a")); show("singleton", Collections.singleton("a")); show("singletonMap", Collections.singletonMap("a", 1)); show("emptyList", Collections.emptyList()); show("emptyMap", Collections.emptyMap()); show("emptySet", Collections.emptySet());
    show("unmodifiableList", Collections.unmodifiableList(new ArrayList<>(List.of("a")))); show("unmodifiableList linked", Collections.unmodifiableList(new LinkedList<>())); show("unmodifiableMap", Collections.unmodifiableMap(new HashMap<>())); show("unmodifiableSet", Collections.unmodifiableSet(new HashSet<>())); show("synchronizedList", Collections.synchronizedList(new ArrayList<>())); show("synchronizedMap", Collections.synchronizedMap(new HashMap<>()));
    show("BigInteger", new BigInteger("-300")); show("BigInteger 0", BigInteger.ZERO); show("BigInteger big", new BigInteger("123456789012345678901234567890")); show("BigDecimal", new BigDecimal("12.50")); show("Date", new Date(5)); show("UUID", new UUID(1, 2)); show("Random", new Random(1)); show("AtomicBoolean", new AtomicBoolean(true)); show("AtomicInteger", new AtomicInteger(3)); show("AtomicLong", new AtomicLong(3)); show("AtomicIntegerArray", new AtomicIntegerArray(new int[] {1, 2}));
    show("StringBuilder", new StringBuilder("ab")); show("StringBuffer", new StringBuffer("ab")); show("URI", new java.net.URI("http://h/p?q#f")); show("URL", new java.net.URL("http://h:80/p#r")); show("InetAddress", java.net.InetAddress.getByAddress("h", new byte[] {1, 2, 3, 4}));
    show("exception", bare(new RuntimeException("m"))); Exception e = bare(new IOException("outer", bare(new IllegalStateException()))); e.addSuppressed(bare(new Error("s"))); show("exception with cause", e); show("ClassNotFound", bare(new ClassNotFoundException("x"))); show("trace", new StackTraceElement("C", "m", "f", 1)); show("SQL-like", bare(new java.rmi.RemoteException("r", bare(new IOException("i"))))); show("index", bare(new ArrayIndexOutOfBoundsException(3))); show("cast", bare(new ClassCastException("c")));
    show("not serializable", new Object()); show("inner not serializable", new Object[] {1, new Thread()}); Thing t = () -> 1; show("lambda", t);
    // One stream with many objects, and data in between.
    ByteArrayOutputStream b = new ByteArrayOutputStream(); ObjectOutputStream o = new ObjectOutputStream(b); o.writeInt(3); o.writeObject("a"); o.writeObject("a"); o.writeUTF("u"); o.write(new byte[2000]); o.reset(); o.writeObject("a"); o.writeObject(n); o.writeObject(n); o.flush(); o.writeLong(4); o.close();
    System.out.println(b.size() + " " + Arrays.hashCode(b.toByteArray()));
    ObjectInputStream i = new ObjectInputStream(new ByteArrayInputStream(b.toByteArray())); System.out.println(i.readInt() + " " + i.readObject() + " " + i.readObject() + " " + i.readUTF() + " " + i.skipBytes(2000) + " " + i.readObject() + " " + (i.readObject() == i.readObject()) + " " + i.readLong() + " " + i.available()); try { i.readObject(); } catch (EOFException x) { System.out.println("end"); }
    for (Class<?> c : new Class<?>[] {Plain.class, Plainer.class, Custom.class, Color.class, Node.class, Thing.class, int[].class, Node[].class, Object[][].class, Streams.class}) System.out.println(c.getName() + " " + ObjectStreamClass.lookup(c));
  }
}
