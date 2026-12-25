package java.io;

/** A field of the serialized form of a class. */
public class ObjectStreamField implements Comparable<Object> {
  private final String name;
  private final Class<?> type;
  public ObjectStreamField(String name, Class<?> type) { this.name = java.util.Objects.requireNonNull(name); this.type = type; }
  public ObjectStreamField(String name, Class<?> type, boolean unshared) { this(name, type); }
  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public boolean isPrimitive() { return type.isPrimitive(); }
  String signature() { return java.lang.reflect.Array.newInstance(type, 0).getClass().getName().substring(1).replace('.', '/'); }
  public char getTypeCode() { return signature().charAt(0); }
  public String getTypeString() { return isPrimitive() ? null : signature(); }
  /** Numbers come before references. */
  @Override public int compareTo(Object obj) { ObjectStreamField f = (ObjectStreamField) obj; return isPrimitive() != f.isPrimitive() ? isPrimitive() ? -1 : 1 : name.compareTo(f.name); }
  @Override public String toString() { return signature() + ' ' + name; }
}
