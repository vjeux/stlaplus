package java.io;

/** Access to the words of objects, for serialization and the interpreter. Static fields are words of the object null. */
public final class Raw {
  /** An object whose constructor does not run. */
  @Fx("gc") public static native Object allocate(Class<?> c);
  /** Collects, and does not count that an object is in this array. Elements that nobody else has are null afterwards. */
  @Fx("gc") public static native void collect(Object[] a);
  /** See `Lasting.more`. */
  @Fx("vm th io") public static native void part(Object[] a);
  /** See `Lasting.forget`. */
  @Fx("gc") public static native void apart();
  /** Puts the next collection off while a specification is read. */
  @Fx("vm") public static native void reading(boolean on);
  /** See `Lasting.soft`. */
  @Fx("vm") public static native boolean soft(Object[] a);
  @Fx("vm") public static native int getInt(Object o, int at);
  @Fx("vm") public static native long getLong(Object o, int at);
  @Fx("vm") public static native Object getObject(Object o, int at);
  @Fx("vm") public static native void putInt(Object o, int at, int v);
  @Fx("vm") public static native void putLong(Object o, int at, long v);
  @Fx("vm") public static native void putObject(Object o, int at, Object v);
  @Fx("vm") public static native int getIntV(Object o, int at);
  /** Compares and sets. */
  @Fx("vm spin") public static native boolean cas(Object o, int at, int a, int b);
  @Fx("vm spin") public static native boolean casObject(Object o, int at, Object a, Object b);
  @Fx("vm") public static native Object getObjectV(Object o, int at);
  @Fx("vm spin") public static native boolean casLong(Object o, int at, long a, long b);
  @Fx("vm") public static native long getLongV(Object o, int at);
  @Fx("vm") public static native void putIntV(Object o, int at, int v);
  @Fx("vm") public static native void putLongV(Object o, int at, long v);
  @Fx("vm") public static native void putObjectV(Object o, int at, Object v);
  /** Of any array. */
  @Fx("vm thr") public static native int length(Object a);
  @Fx("gc") public static native void enter(Object o);
  @Fx("gc") public static native void exit(Object o);
}
