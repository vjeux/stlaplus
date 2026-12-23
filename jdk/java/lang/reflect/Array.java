package java.lang.reflect;

public final class Array {
  @Fx("gc") private static native Object create(Class<?> c, int n);
  public static Object newInstance(Class<?> c, int n) { if (n < 0) throw new NegativeArraySizeException(String.valueOf(n)); return create(java.util.Objects.requireNonNull(c), n); }
  @Fx("vm thr") public static native int getLength(Object a);
  public static Object get(Object a, int i) {
    if (a instanceof Object[]) return ((Object[]) a)[i];
    if (a instanceof int[]) return ((int[]) a)[i];
    if (a instanceof long[]) return ((long[]) a)[i];
    if (a instanceof byte[]) return ((byte[]) a)[i];
    if (a instanceof char[]) return ((char[]) a)[i];
    if (a instanceof boolean[]) return ((boolean[]) a)[i];
    if (a instanceof double[]) return ((double[]) a)[i];
    throw new IllegalArgumentException("Argument is not an array");
  }
}
