package java.lang;

public final class Byte extends Number implements Comparable<Byte> {
  public static final byte MIN_VALUE = -128, MAX_VALUE = 127;
  public static final int SIZE = 8, BYTES = 1;
  private final byte value;
  private static final Byte[] CACHE = new Byte[256];
  static { for (int i = 0; i < 256; i++) CACHE[i] = new Byte((byte) (i - 128)); }

  public Byte(byte v) { value = v; }
  public static Byte valueOf(byte v) { return CACHE[v + 128]; }
  public static byte parseByte(String s) { return (byte) Long.parse(s, 10, MIN_VALUE, MAX_VALUE); }
  public byte byteValue() { return value; }
  public int intValue() { return value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return Integer.toString(value); }
  public static String toString(byte v) { return Integer.toString(v); }
  public int hashCode() { return value; }
  public boolean equals(Object obj) { return obj instanceof Byte && ((Byte) obj).value == value; }
  public int compareTo(Byte anotherByte) { return value - anotherByte.value; }
  public static int compare(byte a, byte b) { return a - b; }
  public static int toUnsignedInt(byte v) { return v & 0xff; }
  public static long toUnsignedLong(byte v) { return v & 0xffL; }
  @SuppressWarnings("unchecked") public static final Class<Byte> TYPE = (Class<Byte>) Class.primitive(2);
}
