package java.lang.reflect;

import java.lang.annotation.Annotation;

public final class Field extends AccessibleObject implements Member {
  private final Class<?> owner, type;
  private final int number, modifiers;
  private final String name, notes;
  public Field(Class<?> owner, int number, String name, int modifiers, Class<?> type, String notes) { this.owner = owner; this.number = number; this.name = name; this.modifiers = modifiers; this.type = type; this.notes = notes; }
  public Class<?> getDeclaringClass() { return owner; }
  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public boolean isSynthetic() { return name.startsWith("this$") || name.startsWith("val$"); }
  public int getModifiers() { return modifiers & 0xfff; }
  /** The runtime reads a field through a member number, like a method without parameters. */
  public Object get(Object self) throws IllegalArgumentException, IllegalAccessException { return Reflection.invokeDirect(number, self, null); }
  public void set(Object self, Object v) throws IllegalArgumentException, IllegalAccessException {
    Reflection.invokeDirect(number, self, new Object[] {v});
  }
  public void setInt(Object self, int v) throws IllegalArgumentException, IllegalAccessException { set(self, v); }
  @SuppressWarnings("unchecked") public <A extends Annotation> A getAnnotation(Class<A> c) { for (Annotation a : Reflection.annotations(notes)) if (c.isInstance(a)) return (A) a; return null; }
  public Annotation[] getDeclaredAnnotations() { return Reflection.annotations(notes).toArray(new Annotation[0]); }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }
  public int getInt(Object self) throws IllegalArgumentException, IllegalAccessException { return ((Number) get(self)).intValue(); }
  public long getLong(Object self) throws IllegalArgumentException, IllegalAccessException { Object o = get(self); return o instanceof Character ? (Character) o : ((Number) o).longValue(); }
  public double getDouble(Object self) throws IllegalArgumentException, IllegalAccessException { return ((Number) get(self)).doubleValue(); }
  public boolean getBoolean(Object self) throws IllegalArgumentException, IllegalAccessException { return (Boolean) get(self); }
}
