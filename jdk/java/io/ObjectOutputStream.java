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
  @Override public void write(byte[] b) throws IOException { write(b, 0, b.length); }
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
  @Override public void writeBytes(String s) throws IOException { for (int i = 0; i < s.length(); i++) write((byte) s.charAt(i)); }
  @Override public void writeChars(String s) throws IOException { for (int i = 0; i < s.length(); i++) writeChar(s.charAt(i)); }
  @Override public void writeUTF(String s) throws IOException {
    byte[] b = DataOutputStream.utf(s);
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
  @Override public final void writeObject(Object o) throws IOException {
    boolean before = mode(false);
    depth++;
    try { object(o); } finally { depth--; mode(before); }
  }
  /** Writes the fields of the current object, as if its class had no writeObject. */
  public void defaultWriteObject() throws IOException {
    if (current == null) throw new NotActiveException("not in call to writeObject");
    mode(false);
    fields(current, currentClass);
    mode(true);
  }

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
    while (d.replace >= 0) {
      Class<?> c = o.getClass();
      o = call(d.replace, o, null);
      if (o == null || o.getClass() == c) break;
      d = ObjectStreamClass.of(o.getClass());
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
        if (s.write < 0) { fields(o, s); continue; }
        Object c = current;
        ObjectStreamClass k = currentClass;
        current = o;
        currentClass = s;
        mode(true);
        try { call(s.write, o, this); } finally { current = c; currentClass = k; }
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
    write(TC_CLASSDESC);
    assign(d);
    writeUTF(d.name);
    writeLong(d.suid);
    write(d.flags);
    writeShort(d.fields.length);
    for (ObjectStreamClass.Fld f : d.fields) { write(f.type); writeUTF(f.name); if (!f.primitive()) text(f.signature); }
    write(TC_ENDBLOCKDATA);
    describe(d.sup);
  }

  private void fields(Object o, ObjectStreamClass d) throws IOException {
    for (ObjectStreamClass.Fld f : d.fields) {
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
