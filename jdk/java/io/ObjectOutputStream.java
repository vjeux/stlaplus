package java.io;

import java.util.*;

/** Writes objects in the format that the Java Object Serialization Specification describes. */
public class ObjectOutputStream extends OutputStream implements ObjectOutput, ObjectStreamConstants {
  private static final int BLOCK = 1024;
  private final OutputStream out;
  private final byte[] buf = new byte[BLOCK];
  private int pos, depth;
  private boolean blocks; // data is marked as such
  private final Map<Object, Integer> handles = new IdentityHashMap<>();
  private int next;
  private Object current;             // the object whose writeObject runs, and the class it belongs to
  private ObjectStreamClass currentClass;

  public ObjectOutputStream(OutputStream out) throws IOException {
    this.out = Objects.requireNonNull(out);
    writeShort(STREAM_MAGIC);
    writeShort(STREAM_VERSION);
    mode(true);
  }

  // ---------------------------------------------------------------- data

  private void drain() throws IOException {
    if (pos == 0) return;
    if (blocks) {
      if (pos <= 255) { out.write(TC_BLOCKDATA); out.write(pos); } else { out.write(TC_BLOCKDATALONG); for (int i = 24; i >= 0; i -= 8) out.write(pos >> i); }
    }
    out.write(buf, 0, pos);
    pos = 0;
  }
  private boolean mode(boolean b) throws IOException { if (blocks == b) return b; drain(); blocks = b; return !b; }
  @Override public void write(int b) throws IOException { if (pos >= BLOCK) drain(); buf[pos++] = (byte) b; }
  @Override public void write(byte[] buf) throws IOException { write(buf, 0, buf.length); }
  @Override public void write(byte[] b, int off, int n) throws IOException {
    Objects.checkFromIndexSize(off, n, b.length);
    while (n > 0) {
      if (pos >= BLOCK) drain();
      int k = Math.min(n, BLOCK - pos);
      System.arraycopy(b, off, buf, pos, k);
      pos += k; off += k; n -= k;
    }
  }
  @Override public void flush() throws IOException { drain(); out.flush(); }
  @Override public void close() throws IOException { flush(); handles.clear(); out.close(); }
  private void number(long v, int n) throws IOException { for (int i = 8 * n - 8; i >= 0; i -= 8) write((int) (v >> i)); }
  @Override public void writeBoolean(boolean v) throws IOException { write(v ? 1 : 0); }
  @Override public void writeByte(int v) throws IOException { write(v); }
  @Override public void writeShort(int v) throws IOException { number(v, 2); }
  @Override public void writeChar(int v) throws IOException { number(v, 2); }
  @Override public void writeInt(int v) throws IOException { number(v, 4); }
  @Override public void writeLong(long v) throws IOException { number(v, 8); }
  @Override public void writeFloat(float v) throws IOException { writeInt(Float.floatToIntBits(v)); }
  @Override public void writeDouble(double v) throws IOException { writeLong(Double.doubleToLongBits(v)); }
  @Override public void writeBytes(String str) throws IOException { for (int i = 0; i < str.length(); i++) write((byte) str.charAt(i)); }
  @Override public void writeChars(String str) throws IOException { for (int i = 0; i < str.length(); i++) writeChar(str.charAt(i)); }
  @Override public void writeUTF(String str) throws IOException {
    byte[] b = DataOutputStream.utf(str);
    if (b.length > 65535) throw new UTFDataFormatException();
    writeShort(b.length);
    write(b);
  }

  // ---------------------------------------------------------------- objects

  public void reset() throws IOException {
    if (depth != 0) throw new IOException("stream active");
    mode(false);
    write(TC_RESET);
    handles.clear();
    next = 0;
    mode(true);
  }
  @Override public final void writeObject(Object obj) throws IOException {
    boolean before = mode(false);
    depth++;
    try { object(obj); }
    catch (IOException e) {
      // The reader gets the exception too.
      if (depth == 1) { mode(false); handles.clear(); next = 0; write(TC_EXCEPTION); object(e); handles.clear(); next = 0; }
      throw e;
    } finally { depth--; mode(before); }
  }
  /** Writes the fields of the current object, as if its class had no writeObject. */
  public void defaultWriteObject() throws IOException {
    if (current == null) throw new NotActiveException("not in call to writeObject");
    mode(false);
    fields(current, currentClass);
    mode(true);
  }

  /** The fields of the current object by name, for classes whose form differs from their fields. */
  public abstract static class PutField {
    public abstract void put(String name, boolean v);
    public abstract void put(String name, byte v);
    public abstract void put(String name, char v);
    public abstract void put(String name, short v);
    public abstract void put(String name, int v);
    public abstract void put(String name, long v);
    public abstract void put(String name, float v);
    public abstract void put(String name, double v);
    public abstract void put(String name, Object v);
  }
  private final class Put extends PutField {
    final ObjectStreamClass d = currentClass;
    final Object[] v = new Object[d.fields.length];
    private void set(String n, char t, Object x) {
      for (int i = 0; i < v.length; i++) if (d.fields[i].name.equals(n) && (t == 'L' ? !d.fields[i].primitive() : t == d.fields[i].type)) { v[i] = x; return; }
      throw new IllegalArgumentException("no such field " + n + " with type " + (t == 'L' ? "class java.lang.Object" : t));
    }
    public void put(String n, boolean x) { set(n, 'Z', x); }
    public void put(String n, byte x) { set(n, 'B', x); }
    public void put(String n, char x) { set(n, 'C', x); }
    public void put(String n, short x) { set(n, 'S', x); }
    public void put(String n, int x) { set(n, 'I', x); }
    public void put(String n, long x) { set(n, 'J', x); }
    public void put(String n, float x) { set(n, 'F', x); }
    public void put(String n, double x) { set(n, 'D', x); }
    public void put(String n, Object x) { set(n, 'L', x); }
    void write() throws IOException {
      for (int i = 0; i < v.length; i++) switch (d.fields[i].type) {
        case 'Z': writeBoolean(v[i] != null && (Boolean) v[i]); break;
        case 'B': writeByte(v[i] == null ? 0 : (Byte) v[i]); break;
        case 'C': writeChar(v[i] == null ? 0 : (Character) v[i]); break;
        case 'S': writeShort(v[i] == null ? 0 : (Short) v[i]); break;
        case 'I': writeInt(v[i] == null ? 0 : (Integer) v[i]); break;
        case 'J': writeLong(v[i] == null ? 0 : (Long) v[i]); break;
        case 'F': writeFloat(v[i] == null ? 0 : (Float) v[i]); break;
        case 'D': writeDouble(v[i] == null ? 0 : (Double) v[i]); break;
        default: object(v[i]);
      }
    }
  }
  private Put put;
  public PutField putFields() throws IOException { if (current == null) throw new NotActiveException("not in call to writeObject"); if (put == null) put = new Put(); return put; }
  public void writeFields() throws IOException {
    if (put == null) throw new NotActiveException("no current PutField object");
    mode(false);
    put.write();
    mode(true);
  }

  // For subclasses: other data about a class, and another object in place of one.
  private boolean replaces;
  protected boolean enableReplaceObject(boolean on) { boolean b = replaces; replaces = on; return b; }
  protected Object replaceObject(Object obj) throws IOException { return obj; }
  protected void annotateClass(Class<?> cl) throws IOException {}
  protected void annotateProxyClass(Class<?> cl) throws IOException {}

  private void assign(Object o) { handles.put(o, next++); }
  /** Whether the stream has this object, or it is null. */
  private boolean seen(Object o) throws IOException {
    if (o == null) { write(TC_NULL); return true; }
    Integer h = handles.get(o);
    if (h == null) return false;
    write(TC_REFERENCE);
    writeInt(baseWireHandle + h);
    return true;
  }
  private void object(Object o) throws IOException {
    if (seen(o)) return;
    if (o instanceof Class) { write(TC_CLASS); describe(ObjectStreamClass.of((Class<?>) o)); assign(o); return; }
    if (o instanceof ObjectStreamClass) { describe((ObjectStreamClass) o); return; }
    ObjectStreamClass d = ObjectStreamClass.of(o.getClass());
    Object original = o;
    while (d.replace != -1) {
      Class<?> c = o.getClass();
      o = call(d.replace, o, null);
      if (o == null || o.getClass() == c) break;
      d = ObjectStreamClass.of(o.getClass());
    }
    if (replaces) {
      Object x = replaceObject(o);
      if (x != o && x != null) d = ObjectStreamClass.of(x.getClass());
      o = x;
    }
    if (o != original && seen(o)) return;
    if (o instanceof String) string((String) o);
    else if (o.getClass().isArray()) array(o, d);
    else if (o instanceof Enum) { write(TC_ENUM); ObjectStreamClass e = d.sup; describe(e.type == Enum.class ? d : e); assign(o); text(((Enum<?>) o).name()); }
    else if (o instanceof Serializable) {
      write(TC_OBJECT);
      describe(d);
      assign(o);
      for (ObjectStreamClass s : d.slots()) {
        if (s.write == -1) { fields(o, s); continue; }
        Object c = current;
        ObjectStreamClass k = currentClass;
        Put q = put;
        current = o;
        currentClass = s;
        put = null;
        mode(true);
        try { call(s.write, o, this); } finally { current = c; currentClass = k; put = q; }
        mode(false);
        write(TC_ENDBLOCKDATA);
      }
    } else throw new NotSerializableException(o.getClass().getName());
  }
  private static Object call(int method, Object self, Object arg) throws IOException {
    try { return Reflection.invoke(method, self, arg == null ? new Object[0] : new Object[] {arg}); }
    catch (java.lang.reflect.InvocationTargetException e) {
      Throwable t = e.getCause();
      if (t instanceof IOException) throw (IOException) t;
      throw Reflection.sneak(t);
    }
  }
  private void string(String s) throws IOException {
    assign(s);
    byte[] b = DataOutputStream.utf(s);
    if (b.length <= 0xffff) { write(TC_STRING); writeShort(b.length); } else { write(TC_LONGSTRING); writeLong(b.length); }
    write(b);
  }
  /** A string that may be in the stream already. */
  private void text(String s) throws IOException { if (!seen(s)) string(s); }

  private void describe(ObjectStreamClass d) throws IOException {
    if (seen(d)) return;
    if (java.lang.reflect.Proxy.isProxyClass(d.type)) {
      write(TC_PROXYCLASSDESC);
      assign(d);
      Class<?>[] ifs = d.type.getInterfaces();
      writeInt(ifs.length);
      for (Class<?> i : ifs) writeUTF(i.getName());
      mode(true);
      annotateProxyClass(d.type);
      mode(false);
      write(TC_ENDBLOCKDATA);
      describe(d.sup);
      return;
    }
    write(TC_CLASSDESC);
    assign(d);
    writeUTF(d.name);
    writeLong(d.suid);
    write(d.flags);
    writeShort(d.fields.length);
    for (ObjectStreamClass.Fld f : d.fields) { write(f.type); writeUTF(f.name); if (!f.primitive()) text(f.signature); }
    mode(true);
    annotateClass(d.type);
    mode(false);
    write(TC_ENDBLOCKDATA);
    describe(d.sup);
  }

  private void fields(Object o, ObjectStreamClass d) throws IOException {
    for (ObjectStreamClass.Fld f : d.fields) {
      if (f.at < 0) { if (f.primitive()) number(0, f.type == 'J' || f.type == 'D' ? 8 : f.type == 'I' || f.type == 'F' ? 4 : f.type == 'B' || f.type == 'Z' ? 1 : 2); else write(TC_NULL); continue; }
      switch (f.type) {
        case 'B': case 'Z': write(Raw.getInt(o, f.at)); break;
        case 'C': case 'S': writeShort(Raw.getInt(o, f.at)); break;
        case 'I': case 'F': writeInt(Raw.getInt(o, f.at)); break;
        case 'J': case 'D': writeLong(Raw.getLong(o, f.at)); break;
        default: object(Raw.getObject(o, f.at));
      }
    }
  }
  private void array(Object o, ObjectStreamClass d) throws IOException {
    write(TC_ARRAY);
    describe(d);
    assign(o);
    writeInt(java.lang.reflect.Array.getLength(o));
    if (o instanceof Object[]) for (Object x : (Object[]) o) object(x);
    else if (o instanceof byte[]) write((byte[]) o);
    else if (o instanceof int[]) for (int x : (int[]) o) writeInt(x);
    else if (o instanceof long[]) for (long x : (long[]) o) writeLong(x);
    else if (o instanceof char[]) for (char x : (char[]) o) writeChar(x);
    else if (o instanceof boolean[]) for (boolean x : (boolean[]) o) writeBoolean(x);
    else if (o instanceof short[]) for (short x : (short[]) o) writeShort(x);
    else if (o instanceof double[]) for (double x : (double[]) o) writeDouble(x);
    else for (float x : (float[]) o) writeFloat(x);
  }
}
