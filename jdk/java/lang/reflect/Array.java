package java.lang.reflect;

import java.io.Raw;

/** What is wrong is said in the order in which Java looks: at the array, at the place, at the value. */
public final class Array {
  private Array() {}
  @Fx("gc") private static native Object create(Class<?> c, int n);
  public static Object newInstance(Class<?> componentType, int length) throws NegativeArraySizeException {
    if (componentType == null) throw new NullPointerException();
    if (length < 0) throw new NegativeArraySizeException(String.valueOf(length));
    if (componentType == void.class || componentType.isArray() && componentType.getName().lastIndexOf('[') == 254) throw new IllegalArgumentException();
    return create(componentType, length);
  }
  public static Object newInstance(Class<?> componentType, int... dimensions) throws IllegalArgumentException, NegativeArraySizeException {
    if (componentType == null || dimensions == null) throw new NullPointerException();
    int n = dimensions.length;
    if (n == 0 || n + componentType.getName().lastIndexOf('[') + 1 > 255) throw new IllegalArgumentException();
    for (int k : dimensions) if (k < 0) throw new NegativeArraySizeException(String.valueOf(k));
    return build(componentType, dimensions, 0);
  }
  private static Object build(Class<?> t, int[] d, int i) {
    Class<?> e = t;
    for (int k = i + 1; k < d.length; k++) e = newInstance(e, 0).getClass();
    Object a = newInstance(e, d[i]);
    if (i + 1 < d.length) for (int k = 0; k < d[i]; k++) ((Object[]) a)[k] = build(t, d, i + 1);
    return a;
  }

  public static int getLength(Object array) throws IllegalArgumentException { array(array); return Raw.length(array); }
  private static void array(Object a) {
    if (a == null) throw new NullPointerException();
    if (!a.getClass().isArray()) throw new IllegalArgumentException("Argument is not an array");
  }
  private static void place(Object a, int i) { if (i < 0 || i >= Raw.length(a)) throw new ArrayIndexOutOfBoundsException(); }
  public static Object get(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException {
    array(array);
    place(array, index);
    // The object for a number is always a new one here.
    if (array instanceof Object[]) return ((Object[]) array)[index];
    if (array instanceof int[]) return new Integer(((int[]) array)[index]);
    if (array instanceof long[]) return new Long(((long[]) array)[index]);
    if (array instanceof byte[]) return new Byte(((byte[]) array)[index]);
    if (array instanceof char[]) return new Character(((char[]) array)[index]);
    if (array instanceof boolean[]) return new Boolean(((boolean[]) array)[index]);
    if (array instanceof double[]) return new Double(((double[]) array)[index]);
    if (array instanceof float[]) return new Float(((float[]) array)[index]);
    return new Short(((short[]) array)[index]);
  }
  private static void primitive(Object a) { array(a); if (a instanceof Object[]) throw new IllegalArgumentException("Argument is not an array of primitive type"); }
  private static Object get(Object a, int i, char to) {
    primitive(a);
    Object v = Reflection.as(get(a, i), to);
    if (v == null) throw new IllegalArgumentException("argument type mismatch");
    return v;
  }
  public static boolean getBoolean(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Boolean) get(array, index, 'Z'); }
  public static byte getByte(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Byte) get(array, index, 'B'); }
  public static char getChar(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Character) get(array, index, 'C'); }
  public static short getShort(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Short) get(array, index, 'S'); }
  public static int getInt(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Integer) get(array, index, 'I'); }
  public static long getLong(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Long) get(array, index, 'J'); }
  public static float getFloat(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Float) get(array, index, 'F'); }
  public static double getDouble(Object array, int index) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { return (Double) get(array, index, 'D'); }

  public static void set(Object array, int index, Object value) throws IllegalArgumentException, ArrayIndexOutOfBoundsException {
    array(array);
    if (array instanceof Object[]) {
      place(array, index);
      if (value != null && !array.getClass().getComponentType().isInstance(value)) throw new IllegalArgumentException("array element type mismatch");
      ((Object[]) array)[index] = value;
      return;
    }
    if (value == null) throw new IllegalArgumentException();
    place(array, index);
    Object v = Reflection.as(value, Reflection.letter(array.getClass().getComponentType()));
    if (v == null) throw new IllegalArgumentException("argument type mismatch");
    if (array instanceof int[]) ((int[]) array)[index] = (Integer) v;
    else if (array instanceof long[]) ((long[]) array)[index] = (Long) v;
    else if (array instanceof byte[]) ((byte[]) array)[index] = (Byte) v;
    else if (array instanceof char[]) ((char[]) array)[index] = (Character) v;
    else if (array instanceof boolean[]) ((boolean[]) array)[index] = (Boolean) v;
    else if (array instanceof double[]) ((double[]) array)[index] = (Double) v;
    else if (array instanceof float[]) ((float[]) array)[index] = (Float) v;
    else ((short[]) array)[index] = (Short) v;
  }
  public static void setBoolean(Object array, int index, boolean z) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, z); }
  public static void setByte(Object array, int index, byte b) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, b); }
  public static void setChar(Object array, int index, char c) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, c); }
  public static void setShort(Object array, int index, short s) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, s); }
  public static void setInt(Object array, int index, int i) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, i); }
  public static void setLong(Object array, int index, long l) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, l); }
  public static void setFloat(Object array, int index, float f) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, f); }
  public static void setDouble(Object array, int index, double d) throws IllegalArgumentException, ArrayIndexOutOfBoundsException { primitive(array); set(array, index, d); }
}
