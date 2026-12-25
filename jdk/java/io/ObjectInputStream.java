package java.io;

import java.util.*;

/** Reads what {@link ObjectOutputStream} wrote, here or in Java. */
public class ObjectInputStream extends InputStream implements ObjectInput, ObjectStreamConstants {
  private final InputStream in;
  private int peeked = -2;         // the next byte if it was looked at, -1 at the end, -2 if not
  private boolean blocks;          // reads data inside of blocks
  private int left;                // bytes that remain in the block, -1 after the last one
  private boolean dataEnd;         // the default data of an object ended, nothing else may be read
  private int depth;
  private final List<Object> handles = new ArrayList<>();
  private Object current;
  private Desc currentClass;

  /** A class as the stream describes it, with the fields that the local class has too. */
  private static final class Desc { String name; int flags; ObjectStreamClass local; ObjectStreamClass.Fld[] fields; Desc sup; Class<?> type; }

  public ObjectInputStream(InputStream in) throws IOException {
    this.in = Objects.requireNonNull(in);
    int magic = readUnsignedShort(), version = readUnsignedShort();
    if (magic != (STREAM_MAGIC & 0xffff) || version != STREAM_VERSION) throw new StreamCorruptedException(String.format("invalid stream header: %04X%04X", magic, version));
    blocks = true;
  }

  // ---------------------------------------------------------------- data

  private int peek() throws IOException { if (peeked == -2) peeked = in.read(); return peeked; }
  private int next() throws IOException { int b = peek(); peeked = -2; return b; }
  private int need() throws IOException { int b = next(); if (b < 0) throw new EOFException(); return b; }
  private int raw(int n) throws IOException { int v = 0; while (n-- > 0) v = v << 8 | need(); return v; }
  /** Goes to the next block. False if objects or the end follow. */
  private boolean block() throws IOException {
    while (left == 0) {
      if (dataEnd) return false;
      int t = peek();
      if (t == TC_BLOCKDATA) { next(); left = raw(1); }
      else if (t == TC_BLOCKDATALONG) { next(); left = raw(4); if (left < 0) throw new StreamCorruptedException("illegal block data header length: " + left); }
      else if (t == TC_RESET) { next(); handles.clear(); }
      else if (t >= 0 && (t < TC_NULL || t > TC_ENUM)) throw new StreamCorruptedException(String.format("invalid type code: %02X", t));
      else return false;
    }
    return true;
  }
  @Override public int read() throws IOException { if (!blocks) return next(); if (!block()) return -1; left--; return need(); }
  @Override public int read(byte[] b) throws IOException { return read(b, 0, b.length); }
  @Override public int read(byte[] buf, int off, int n) throws IOException {
    Objects.checkFromIndexSize(off, n, buf.length);
    if (n == 0) return 0;
    if (blocks) { if (!block()) return -1; n = Math.min(n, left); }
    int k = 0;
    if (peeked != -2) { int c = next(); if (c < 0) return -1; buf[off] = (byte) c; k = 1; }
    if (k < n) { int r = in.read(buf, off + k, n - k); if (r > 0) k += r; else if (k == 0) { if (blocks) throw new StreamCorruptedException("unexpected EOF in middle of data block"); return -1; } }
    if (blocks) left -= k;
    return k;
  }
  /** What can be read without waiting. */
  @Override public int available() throws IOException { return !blocks ? in.available() : left == 0 && peeked == -2 && in.available() == 0 ? 0 : block() ? left : 0; }
  @Override public void close() throws IOException { handles.clear(); in.close(); }
  @Override public void readFully(byte[] buf) throws IOException { readFully(buf, 0, buf.length); }
  @Override public void readFully(byte[] buf, int off, int n) throws IOException { while (n > 0) { int k = read(buf, off, n); if (k < 0) throw new EOFException(); off += k; n -= k; } }
  @Override public int skipBytes(int n) throws IOException { int k = 0; while (k < n && read() >= 0) k++; return k; }
  @Override public int readUnsignedByte() throws IOException { int b = read(); if (b < 0) throw new EOFException(); return b; }
  @Override public byte readByte() throws IOException { return (byte) readUnsignedByte(); }
  @Override public boolean readBoolean() throws IOException { return readUnsignedByte() != 0; }
  @Override public int readUnsignedShort() throws IOException { int a = readUnsignedByte(); return a << 8 | readUnsignedByte(); }
  @Override public short readShort() throws IOException { return (short) readUnsignedShort(); }
  @Override public char readChar() throws IOException { return (char) readUnsignedShort(); }
  @Override public int readInt() throws IOException { int a = readUnsignedShort(); return a << 16 | readUnsignedShort(); }
  @Override public long readLong() throws IOException { long a = readInt(); return a << 32 | readInt() & 0xffffffffL; }
  @Override public float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
  @Override public double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }
  @Override public String readUTF() throws IOException { return text(readUnsignedShort()); }
  private String text(long n) throws IOException { byte[] b = new byte[(int) n]; readFully(b); return DataInputStream.utf(b, b.length); }
  @Deprecated @Override public String readLine() throws IOException {
    StringBuilder b = new StringBuilder();
    int c = read();
    if (c < 0) return null;
    for (; c >= 0 && c != '\n'; c = read()) if (c != '\r') b.append((char) c);
    return b.toString();
  }

  // ---------------------------------------------------------------- objects

  @Override public final Object readObject() throws IOException, ClassNotFoundException {
    boolean before = blocks;
    if (before) {
      if (left > 0) throw new OptionalDataException(left);
      if (dataEnd) throw new OptionalDataException(true);
      blocks = false;
    }
    depth++;
    try { return object(before); } finally { depth--; blocks = before; }
  }
  /** Reads the fields of the current object. */
  public void defaultReadObject() throws IOException, ClassNotFoundException {
    if (current == null) throw new NotActiveException("not in call to readObject");
    blocks = false;
    fields(current, currentClass);
    blocks = true;
    left = 0;
    if ((currentClass.flags & SC_WRITE_METHOD) == 0) dataEnd = true;
  }
  /** The fields of the current object by name. */
  public abstract static class GetField {
    public abstract ObjectStreamClass getObjectStreamClass();
    /** Whether the stream has no such field. */
    public abstract boolean defaulted(String name) throws IOException;
    public abstract boolean get(String name, boolean other) throws IOException;
    public abstract byte get(String name, byte other) throws IOException;
    public abstract char get(String name, char other) throws IOException;
    public abstract short get(String name, short other) throws IOException;
    public abstract int get(String name, int other) throws IOException;
    public abstract long get(String name, long other) throws IOException;
    public abstract float get(String name, float other) throws IOException;
    public abstract double get(String name, double other) throws IOException;
    public abstract Object get(String name, Object other) throws IOException, ClassNotFoundException;
  }
  private final class Get extends GetField {
    final ObjectStreamClass d;
    final Map<String, Object> v = new HashMap<>();
    Get(Desc k) throws IOException, ClassNotFoundException {
      d = k.local;
      for (ObjectStreamClass.Fld f : k.fields) {
        Object x;
        switch (f.type) {
          case 'B': x = readByte(); break;
          case 'Z': x = readBoolean(); break;
          case 'C': x = readChar(); break;
          case 'S': x = readShort(); break;
          case 'I': x = readInt(); break;
          case 'J': x = readLong(); break;
          case 'F': x = readFloat(); break;
          case 'D': x = readDouble(); break;
          default: x = object(false);
        }
        v.put(f.name, x);
      }
    }
    public ObjectStreamClass getObjectStreamClass() { return d; }
    public boolean defaulted(String n) { return !v.containsKey(n); }
    public boolean get(String n, boolean o) { return v.containsKey(n) ? (Boolean) v.get(n) : o; }
    public byte get(String n, byte o) { return v.containsKey(n) ? (Byte) v.get(n) : o; }
    public char get(String n, char o) { return v.containsKey(n) ? (Character) v.get(n) : o; }
    public short get(String n, short o) { return v.containsKey(n) ? (Short) v.get(n) : o; }
    public int get(String n, int o) { return v.containsKey(n) ? (Integer) v.get(n) : o; }
    public long get(String n, long o) { return v.containsKey(n) ? (Long) v.get(n) : o; }
    public float get(String n, float o) { return v.containsKey(n) ? (Float) v.get(n) : o; }
    public double get(String n, double o) { return v.containsKey(n) ? (Double) v.get(n) : o; }
    public Object get(String n, Object o) { return v.containsKey(n) ? v.get(n) : o; }
  }
  public GetField readFields() throws IOException, ClassNotFoundException {
    if (current == null) throw new NotActiveException("not in call to readObject");
    blocks = false;
    Get g = new Get(currentClass);
    blocks = true;
    left = 0;
    if ((currentClass.flags & SC_WRITE_METHOD) == 0) dataEnd = true;
    return g;
  }
  /** Makes an object of a class. Subclasses may look elsewhere. */
  protected Class<?> resolveClass(String name) throws IOException, ClassNotFoundException { return Class.forName(name, false, Thread.currentThread().getContextClassLoader()); }
  protected Class<?> resolveProxyClass(String[] interfaces) throws IOException, ClassNotFoundException {
    Class<?>[] l = new Class<?>[interfaces.length];
    for (int i = 0; i < l.length; i++) l[i] = resolveClass(interfaces[i]);
    return java.lang.reflect.Proxy.getProxyClass(Thread.currentThread().getContextClassLoader(), l);
  }
  /** For subclasses: reads what annotateClass wrote. */
  protected void readAnnotation() throws IOException, ClassNotFoundException {}

  private Object object(boolean inData) throws IOException, ClassNotFoundException {
    int t = need();
    while (t == TC_RESET) { handles.clear(); t = need(); }
    switch (t) {
      case TC_NULL: return null;
      case TC_REFERENCE: return handle();
      case TC_CLASS: { Desc d = describe(); handles.add(d.type); if (d.type == null) throw new ClassNotFoundException(d.name); return d.type; }
      case TC_CLASSDESC: { Desc d = newClass(); return d.local; }
      case TC_PROXYCLASSDESC: { Desc d = proxyClass(); return d.local; }
      case TC_STRING: case TC_LONGSTRING: return string(t);
      case TC_ARRAY: return array();
      case TC_ENUM: return constant();
      case TC_OBJECT: return ordinary();
      case TC_EXCEPTION: { handles.clear(); IOException e = (IOException) object(false); handles.clear(); throw new WriteAbortedException("writing aborted", e); }
      case TC_BLOCKDATA: case TC_BLOCKDATALONG:
        if (!inData) throw new StreamCorruptedException("unexpected block data");
        left = raw(t == TC_BLOCKDATA ? 1 : 4);
        throw new OptionalDataException(left);
      case TC_ENDBLOCKDATA:
        if (!inData) throw new StreamCorruptedException("unexpected end of block data");
        peeked = t;
        throw new OptionalDataException(true);
      default: throw new StreamCorruptedException(String.format("invalid type code: %02X", t));
    }
  }
  private Object handle() throws IOException {
    int h = raw(4) - baseWireHandle;
    if (h < 0 || h >= handles.size()) throw new StreamCorruptedException(String.format("invalid handle value: %08X", h + baseWireHandle));
    Object o = handles.get(h);
    return o instanceof Desc ? ((Desc) o).local : o;
  }
  private String string(int t) throws IOException { String s = text(t == TC_STRING ? readUnsignedShort() : readLong()); handles.add(s); return s; }

  private Desc describe() throws IOException, ClassNotFoundException {
    int t = need();
    switch (t) {
      case TC_NULL: return null;
      case TC_REFERENCE: { int h = raw(4) - baseWireHandle; if (h < 0 || h >= handles.size() || !(handles.get(h) instanceof Desc)) throw new StreamCorruptedException(String.format("invalid handle value: %08X", h + baseWireHandle)); return (Desc) handles.get(h); }
      case TC_CLASSDESC: return newClass();
      case TC_PROXYCLASSDESC: return proxyClass();
      default: throw new StreamCorruptedException(String.format("invalid type code: %02X", t));
    }
  }
  private Desc newClass() throws IOException, ClassNotFoundException {
    Desc d = new Desc();
    handles.add(d);
    d.name = readUTF();
    long suid = readLong();
    d.flags = readUnsignedByte();
    d.fields = new ObjectStreamClass.Fld[readUnsignedShort()];
    for (int i = 0; i < d.fields.length; i++) {
      char k = (char) readUnsignedByte();
      String n = readUTF(), s = "-";
      if (k == 'L' || k == '[') { int t = need(); s = t == TC_REFERENCE ? (String) handle() : string(t); }
      d.fields[i] = new ObjectStreamClass.Fld(k, n, s, -1);
    }
    try { d.type = resolveClass(d.name); } catch (ClassNotFoundException e) { }
    annotation();
    d.sup = describe();
    if (d.type == null) return d;
    ObjectStreamClass l = d.local = ObjectStreamClass.of(d.type);
    if (l.suid != suid && !d.type.isArray()) throw new InvalidClassException(d.name, "local class incompatible: stream classdesc serialVersionUID = " + suid + ", local class serialVersionUID = " + l.suid);
    // Fields go by name.
    for (int i = 0; i < d.fields.length; i++) for (ObjectStreamClass.Fld f : l.fields) if (f.name.equals(d.fields[i].name)) {
      if (f.type != d.fields[i].type) throw new InvalidClassException(d.name, "incompatible types for field " + f.name);
      d.fields[i] = f;
    }
    return d;
  }
  private void annotation() throws IOException, ClassNotFoundException {
    dataEnd = false;
    blocks = true;
    left = 0;
    readAnnotation();
    skipData();
  }
  private Desc proxyClass() throws IOException, ClassNotFoundException {
    Desc d = new Desc();
    handles.add(d);
    String[] ifs = new String[readInt()];
    for (int i = 0; i < ifs.length; i++) ifs[i] = readUTF();
    d.flags = SC_SERIALIZABLE;
    d.fields = new ObjectStreamClass.Fld[0];
    d.type = resolveProxyClass(ifs);
    d.name = d.type.getName();
    d.local = ObjectStreamClass.of(d.type);
    annotation();
    d.sup = describe();
    return d;
  }
  /** Skips what a writeObject wrote and nobody read, up to the end mark. */
  private void skipData() throws IOException, ClassNotFoundException {
    dataEnd = false;
    for (;;) {
      blocks = true;
      while (block()) while (left > 0) read();
      blocks = false;
      if (peek() == TC_ENDBLOCKDATA) { next(); return; }
      object(false);
    }
  }

  private Object ordinary() throws IOException, ClassNotFoundException {
    Desc d = describe();
    if (d.type == null) throw new ClassNotFoundException(d.name);
    if (d.type == String.class || d.type == Class.class || d.type.isArray() || d.type.isEnum()) throw new InvalidClassException(d.name, "invalid class descriptor");
    if (!Serializable.class.isAssignableFrom(d.type)) throw new InvalidClassException(d.name, "class invalid for deserialization");
    Object o = Reflection.fresh(d.type, d.local.start);
    if (o == null) throw new InvalidClassException(d.name, "no valid constructor");
    int h = handles.size();
    handles.add(o);
    LinkedList<Desc> slots = new LinkedList<>();
    for (Desc k = d; k != null; k = k.sup) slots.addFirst(k);
    for (Desc k : slots) {
      if (k.local != null && k.local.read != -1) {
        Object c = current;
        Desc cc = currentClass;
        current = o;
        currentClass = k;
        blocks = true;
        left = 0;
        dataEnd = false;
        try { call(k.local.read, o, this); } finally { current = c; currentClass = cc; }
        dataEnd = false;
      } else { blocks = false; dataEnd = false; fields(o, k); }
      if ((k.flags & SC_WRITE_METHOD) != 0) skipData(); else blocks = false;
    }
    if (d.local.resolve != -1) { o = call(d.local.resolve, o, null); handles.set(h, o); }
    return o;
  }
  private static Object call(int method, Object self, Object arg) throws IOException, ClassNotFoundException {
    try { return Reflection.invoke(method, self, arg == null ? new Object[0] : new Object[] {arg}); }
    catch (java.lang.reflect.InvocationTargetException e) {
      Throwable t = e.getCause();
      if (t instanceof IOException) throw (IOException) t;
      if (t instanceof ClassNotFoundException) throw (ClassNotFoundException) t;
      throw Reflection.sneak(t);
    }
  }
  private void fields(Object o, Desc d) throws IOException, ClassNotFoundException {
    for (ObjectStreamClass.Fld f : d.fields) {
      long v = 0;
      Object x = null;
      switch (f.type) {
        case 'B': v = readByte(); break;
        case 'Z': v = readBoolean() ? 1 : 0; break;
        case 'C': v = readChar(); break;
        case 'S': v = readShort(); break;
        case 'I': case 'F': v = readInt(); break;
        case 'J': case 'D': v = readLong(); break;
        default: x = object(false);
      }
      if (f.at < 0) continue;
      if (f.type == 'J' || f.type == 'D') Raw.putLong(o, f.at, v);
      else if (f.primitive()) Raw.putInt(o, f.at, (int) v);
      else {
        Class<?> c = Reflection.type(f.signature.replace('/', '.'));
        if (x != null && !c.isInstance(x)) throw new ClassCastException("cannot assign instance of " + x.getClass().getName() + " to field " + d.name + "." + f.name + " of type " + c.getName() + " in instance of " + o.getClass().getName());
        Raw.putObject(o, f.at, x);
      }
    }
  }
  private Object constant() throws IOException, ClassNotFoundException {
    Desc d = describe();
    int h = handles.size();
    handles.add(null);
    int t = need();
    String n = t == TC_REFERENCE ? (String) handle() : string(t);
    if (d.type == null) throw new ClassNotFoundException(d.name);
    for (Object c : d.type.getEnumConstants()) if (((Enum<?>) c).name().equals(n)) { handles.set(h, c); return c; }
    throw new InvalidObjectException("enum constant " + n + " does not exist in " + d.type);
  }
  private Object array() throws IOException, ClassNotFoundException {
    Desc d = describe();
    int n = readInt();
    if (d.type == null) throw new ClassNotFoundException(d.name);
    if (n < 0) throw new StreamCorruptedException("Array length is negative");
    Object o = java.lang.reflect.Array.newInstance(d.type.getComponentType(), n);
    handles.add(o);
    if (o instanceof Object[]) { Object[] a = (Object[]) o; for (int i = 0; i < n; i++) a[i] = object(false); }
    else if (o instanceof byte[]) readFully((byte[]) o);
    else if (o instanceof int[]) { int[] a = (int[]) o; for (int i = 0; i < n; i++) a[i] = readInt(); }
    else if (o instanceof long[]) { long[] a = (long[]) o; for (int i = 0; i < n; i++) a[i] = readLong(); }
    else if (o instanceof char[]) { char[] a = (char[]) o; for (int i = 0; i < n; i++) a[i] = readChar(); }
    else if (o instanceof boolean[]) { boolean[] a = (boolean[]) o; for (int i = 0; i < n; i++) a[i] = readBoolean(); }
    else if (o instanceof short[]) { short[] a = (short[]) o; for (int i = 0; i < n; i++) a[i] = readShort(); }
    else if (o instanceof double[]) { double[] a = (double[]) o; for (int i = 0; i < n; i++) a[i] = readDouble(); }
    else { float[] a = (float[]) o; for (int i = 0; i < n; i++) a[i] = readFloat(); }
    return o;
  }
}
