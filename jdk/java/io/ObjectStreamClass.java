package java.io;

import java.lang.reflect.Modifier;
import java.util.*;

/** What serialization knows about a class. The translator writes most of it, see {@link Reflection#serial}. */
public class ObjectStreamClass implements Serializable {
  static final class Fld {
    final char type;   // as in the format: B C D F I J S Z L [
    final String name, signature;
    final int at;      // word in the object, -1 if the class has no such field
    Fld(char type, String name, String signature, int at) { this.type = type; this.name = name; this.signature = signature; this.at = at; }
    boolean primitive() { return type != 'L' && type != '['; }
  }
  private static final Map<Class<?>, ObjectStreamClass> KNOWN = new HashMap<>();
  private static final Map<String, String> SIGNATURES = new HashMap<>();

  final Class<?> type;
  final String name;
  final long suid;
  final int flags;
  final Fld[] fields;
  ObjectStreamClass sup;
  /** Numbers of the methods writeObject, readObject, writeReplace, readResolve, or -1. */
  int write = -1, read = -1, replace = -1, resolve = -1;
  /** Number of the constructor of the first superclass that is not serializable, for new objects. */
  int start = -1;

  ObjectStreamClass(Class<?> type, String name, long suid, int flags, Fld[] fields) { this.type = type; this.name = name; this.suid = suid; this.flags = flags; this.fields = fields; }
  public String getName() { return name; }
  public long getSerialVersionUID() { return suid; }
  public Class<?> forClass() { return type; }
  @Override public String toString() { return name + ": static final long serialVersionUID = " + suid + "L;"; }

  /** Null if the class is not serializable. */
  public static ObjectStreamClass lookup(Class<?> cl) { return cl == Enum.class || Serializable.class.isAssignableFrom(cl) ? of(cl) : null; }
  /** Equal signatures are the same object, so that streams have them only once. */
  static String signature(String s) { String r = SIGNATURES.putIfAbsent(s, s); return r == null ? s : r; }

  static ObjectStreamClass of(Class<?> c) {
    synchronized (KNOWN) {
      ObjectStreamClass d = KNOWN.get(c);
      if (d != null) return d;
      int serial = ObjectStreamConstants.SC_SERIALIZABLE;
      if (Enum.class.isAssignableFrom(c)) {
        d = new ObjectStreamClass(c, c.getName(), 0, serial | ObjectStreamConstants.SC_ENUM, new Fld[0]);
        if (c != Enum.class) d.sup = of(c.getSuperclass());
      } else if (c.isArray()) d = new ObjectStreamClass(c, c.getName(), arrayId(c), serial, new Fld[0]);
      else if (!Serializable.class.isAssignableFrom(c)) d = new ObjectStreamClass(c, c.getName(), 0, 0, new Fld[0]);
      else {
        // number, flags, the four methods; then for each field: type, name, signature, word
        String[] l = Reflection.serial(c).split("\n"), h = l[0].split(" ");
        if (h.length < 6) throw new IllegalStateException("no data about " + c.getName());
        Fld[] f = new Fld[l.length - 1];
        for (int i = 0; i < f.length; i++) { String[] x = l[i + 1].split(" "); f[i] = new Fld(x[0].charAt(0), x[1], signature(x[2]), Integer.parseInt(x[3])); }
        // A class can say itself what its fields are.
        if (h.length > 6 && !h[6].equals("-1")) {
          ObjectStreamField[] own = ((ObjectStreamField[]) Reflection.invokeDirect(Integer.parseInt(h[6]), null, null)).clone();
          Arrays.sort(own);
          Fld[] g = new Fld[own.length];
          for (int i = 0; i < g.length; i++) {
            String t = own[i].signature();
            int at = -1;
            for (Fld x : f) if (x.name.equals(own[i].getName()) && (x.primitive() ? t.charAt(0) == x.type : t.equals(x.signature))) at = x.at;
            g[i] = new Fld(t.charAt(0), own[i].getName(), t.length() > 1 ? signature(t) : "-", at);
          }
          f = g;
        }
        d = new ObjectStreamClass(c, c.getName(), Long.parseLong(h[0]), Integer.parseInt(h[1]), f);
        if (java.lang.reflect.Proxy.isProxyClass(c)) d = new ObjectStreamClass(c, c.getName(), 0, serial, new Fld[0]);
        d.write = Integer.parseInt(h[2]); d.read = Integer.parseInt(h[3]); d.replace = Integer.parseInt(h[4]); d.resolve = Integer.parseInt(h[5]);
        if (h.length > 7) d.start = Integer.parseInt(h[7]);
        Class<?> s = c.getSuperclass();
        if (s != null && Serializable.class.isAssignableFrom(s)) d.sup = of(s);
      }
      KNOWN.put(c, d);
      return d;
    }
  }

  /** The number that Java computes for classes without a serialVersionUID, here for arrays: they have no members. */
  private static long arrayId(Class<?> c) {
    try {
      Class<?> e = c;
      while (e.isArray()) e = e.getComponentType();
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      DataOutputStream o = new DataOutputStream(b);
      o.writeUTF(c.getName());
      o.writeInt((e.isPrimitive() ? Modifier.PUBLIC : e.getModifiers() & Modifier.PUBLIC) | Modifier.FINAL | Modifier.ABSTRACT);
      int[] h = sha1(b.toByteArray());
      return Integer.reverseBytes(h[1]) * (1L << 32) | Integer.reverseBytes(h[0]) & 0xffffffffL;
    } catch (IOException e) { throw new InternalError(e); }
  }
  private static int[] sha1(byte[] m) {
    int[] h = {0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476, 0xc3d2e1f0}, w = new int[80];
    byte[] p = Arrays.copyOf(m, (m.length + 9 + 63) / 64 * 64);
    p[m.length] = (byte) 0x80;
    for (int i = 0; i < 8; i++) p[p.length - 1 - i] = (byte) (8L * m.length >> 8 * i);
    for (int at = 0; at < p.length; at += 64) {
      for (int i = 0; i < 16; i++) w[i] = p[at + 4 * i] << 24 | (p[at + 4 * i + 1] & 255) << 16 | (p[at + 4 * i + 2] & 255) << 8 | p[at + 4 * i + 3] & 255;
      for (int i = 16; i < 80; i++) w[i] = Integer.rotateLeft(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);
      int a = h[0], b = h[1], c = h[2], d = h[3], e = h[4];
      for (int i = 0; i < 80; i++) {
        int f = i < 20 ? (b & c | ~b & d) + 0x5a827999 : i < 40 ? (b ^ c ^ d) + 0x6ed9eba1 : i < 60 ? (b & c | b & d | c & d) + 0x8f1bbcdc : (b ^ c ^ d) + 0xca62c1d6;
        int t = Integer.rotateLeft(a, 5) + f + e + w[i];
        e = d; d = c; c = Integer.rotateLeft(b, 30); b = a; a = t;
      }
      h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e;
    }
    return h;
  }
  /** The class and its serializable superclasses, the topmost first. */
  List<ObjectStreamClass> slots() { LinkedList<ObjectStreamClass> l = new LinkedList<>(); for (ObjectStreamClass d = this; d != null; d = d.sup) l.addFirst(d); return l; }
}
