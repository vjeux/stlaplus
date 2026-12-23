package java.io;

/** Access to the words of objects, for serialization. */
final class Raw {
  /** An object whose constructor does not run. */
  @Fx("gc") static native Object allocate(Class<?> c);
  @Fx("vm") static native int getInt(Object o, int at);
  @Fx("vm") static native long getLong(Object o, int at);
  @Fx("vm") static native Object getObject(Object o, int at);
  @Fx("vm") static native void putInt(Object o, int at, int v);
  @Fx("vm") static native void putLong(Object o, int at, long v);
  @Fx("vm") static native void putObject(Object o, int at, Object v);
}
