package java.lang;

public final class Boolean implements java.io.Serializable, Comparable<Boolean> {
  public static final Boolean TRUE = new Boolean(true), FALSE = new Boolean(false);
  private final boolean value;

  public Boolean(boolean v) { value = v; }
  public static Boolean valueOf(boolean v) { return v ? TRUE : FALSE; }
  public static Boolean valueOf(String s) { return parseBoolean(s) ? TRUE : FALSE; }
  public static boolean parseBoolean(String s) { return "true".equalsIgnoreCase(s); }
  public static boolean getBoolean(String name) { return name != null && !name.isEmpty() && parseBoolean(System.getProperty(name)); }
  public boolean booleanValue() { return value; }
  public String toString() { return value ? "true" : "false"; }
  public static String toString(boolean v) { return v ? "true" : "false"; }
  public int hashCode() { return hashCode(value); }
  public static int hashCode(boolean v) { return v ? 1231 : 1237; }
  public boolean equals(Object obj) { return obj instanceof Boolean && ((Boolean) obj).value == value; }
  public int compareTo(Boolean b) { return compare(value, b.value); }
  public static int compare(boolean a, boolean b) { return a == b ? 0 : a ? 1 : -1; }
  public static boolean logicalAnd(boolean a, boolean b) { return a & b; }
  public static boolean logicalOr(boolean a, boolean b) { return a | b; }
  @SuppressWarnings("unchecked") public static final Class<Boolean> TYPE = (Class<Boolean>) Class.primitive(5);
}
