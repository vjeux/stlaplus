package java.lang;

public final class Short extends Number implements Comparable<Short> {
  public static final short MIN_VALUE = -32768, MAX_VALUE = 32767;
  public static final int SIZE = 16, BYTES = 2;
  private final short value;
  private static final Short[] CACHE = new Short[256];
  static { for (int i = 0; i < 256; i++) CACHE[i] = new Short((short) (i - 128)); }

  public Short(short v) { value = v; }
  public static Short valueOf(short v) { return v >= -128 && v <= 127 ? CACHE[v + 128] : new Short(v); }
  public static short parseShort(String s) { return (short) Long.parse(s, 10, MIN_VALUE, MAX_VALUE); }
  public short shortValue() { return value; }
  public int intValue() { return value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return Integer.toString(value); }
  public static String toString(short v) { return Integer.toString(v); }
  public int hashCode() { return value; }
  public boolean equals(Object obj) { return obj instanceof Short && ((Short) obj).value == value; }
  public int compareTo(Short anotherShort) { return value - anotherShort.value; }
  public static int compare(short a, short b) { return a - b; }
  public static int toUnsignedInt(short v) { return v & 0xffff; }
  @SuppressWarnings("unchecked") public static final Class<Short> TYPE = (Class<Short>) Class.primitive(4);
}
