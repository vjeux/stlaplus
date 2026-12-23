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
    if (a instanceof float[]) return ((float[]) a)[i];
    if (a instanceof short[]) return ((short[]) a)[i];
    throw new IllegalArgumentException("Argument is not an array");
  }
  public static void set(Object a, int i, Object v) {
    if (a instanceof Object[]) { if (v != null && !a.getClass().getComponentType().isInstance(v)) throw new IllegalArgumentException("array element type mismatch"); ((Object[]) a)[i] = v; return; }
    if (a instanceof boolean[]) { ((boolean[]) a)[i] = (Boolean) v; return; }
    if (a instanceof char[]) { ((char[]) a)[i] = (Character) v; return; }
    if (v instanceof Character) v = (int) (Character) v;
    if (a instanceof int[]) ((int[]) a)[i] = ((Number) v).intValue();
    else if (a instanceof long[]) ((long[]) a)[i] = ((Number) v).longValue();
    else if (a instanceof byte[]) ((byte[]) a)[i] = ((Number) v).byteValue();
    else if (a instanceof double[]) ((double[]) a)[i] = ((Number) v).doubleValue();
    else if (a instanceof float[]) ((float[]) a)[i] = ((Number) v).floatValue();
    else if (a instanceof short[]) ((short[]) a)[i] = ((Number) v).shortValue();
    else throw new IllegalArgumentException("Argument is not an array");
  }
  public static Object newInstance(Class<?> c, int... d) {
    if (d.length == 0) throw new IllegalArgumentException("Empty dimensions array");
    Class<?> e = c;
    for (int i = 1; i < d.length; i++) e = newInstance(e, 0).getClass();
    Object a = newInstance(e, d[0]);
    if (d.length > 1) for (int i = 0; i < d[0]; i++) ((Object[]) a)[i] = newInstance(c, java.util.Arrays.copyOfRange(d, 1, d.length));
    return a;
  }
}
