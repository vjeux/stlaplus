package java.lang;

public abstract class Enum<E extends Enum<E>> implements Comparable<E>, java.io.Serializable {
  private final String name;
  private final int ordinal;

  protected Enum(String name, int ordinal) { this.name = name; this.ordinal = ordinal; }
  public final String name() { return name; }
  public final int ordinal() { return ordinal; }
  public String toString() { return name; }
  public final boolean equals(Object other) { return this == other; }
  public final int hashCode() { return super.hashCode(); }
  protected final Object clone() throws CloneNotSupportedException { throw new CloneNotSupportedException(); }
  public final int compareTo(E o) { return ordinal - ((Enum<?>) o).ordinal; }
  /** An enum constant with a body has its own class below the enum's. */
  @SuppressWarnings("unchecked") public final Class<E> getDeclaringClass() {
    Class<?> c = getClass(), up = c.getSuperclass();
    return up == Enum.class ? (Class<E>) c : (Class<E>) up;
  }
  @SuppressWarnings("unchecked") public static <T extends Enum<T>> T valueOf(Class<T> enumClass, String name) {
    if (enumClass == null) throw new NullPointerException("Cannot invoke \"java.lang.Class.enumConstantDirectory()\" because \"enumClass\" is null");
    Object[] l = enumClass.getEnumConstants();
    if (l == null) throw new IllegalArgumentException(enumClass.getName() + " is not an enum class");
    for (Object e : l) if (((Enum<?>) e).name.equals(name)) return (T) e;
    if (name == null) throw new NullPointerException("Name is null");
    throw new IllegalArgumentException("No enum constant " + enumClass.getCanonicalName() + "." + name);
  }
}
