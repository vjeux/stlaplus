package java.lang.reflect;

public final class Field extends AccessibleObject implements Member {
  private final Class<?> owner, type;
  private final int number, modifiers;
  private final String name;
  public Field(Class<?> owner, int number, String name, int modifiers, Class<?> type) { this.owner = owner; this.number = number; this.name = name; this.modifiers = modifiers; this.type = type; }
  public Class<?> getDeclaringClass() { return owner; }
  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public int getModifiers() { return modifiers & 0xfff; }
  /** The runtime reads a field through a member number, like a method without parameters. */
  public Object get(Object self) throws IllegalArgumentException, IllegalAccessException { return Reflection.invokeDirect(number, self, null); }
  public int getInt(Object self) throws IllegalArgumentException, IllegalAccessException { return ((Number) get(self)).intValue(); }
  public long getLong(Object self) throws IllegalArgumentException, IllegalAccessException { Object o = get(self); return o instanceof Character ? (Character) o : ((Number) o).longValue(); }
  public double getDouble(Object self) throws IllegalArgumentException, IllegalAccessException { return ((Number) get(self)).doubleValue(); }
  public boolean getBoolean(Object self) throws IllegalArgumentException, IllegalAccessException { return (Boolean) get(self); }
}
