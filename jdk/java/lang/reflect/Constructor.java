package java.lang.reflect;

public final class Constructor<T> extends Executable {
  public Constructor(Class<T> owner, int number, int modifiers, Class<?>[] types, String notes, String thrown) { super(owner, number, modifiers, types, notes, thrown); }
  @SuppressWarnings("unchecked") public Class<T> getDeclaringClass() { return (Class<T>) owner; }
  public String getName() { return owner.getName(); }
  public int getModifiers() { return modifiers; }
  public Class<?>[] getParameterTypes() { return types.clone(); }
  @SuppressWarnings("unchecked") public T newInstance(Object... initargs) throws InstantiationException, IllegalAccessException, IllegalArgumentException, InvocationTargetException {
    Class<?> by = Reflection.caller();
    if (!isAccessible()) check(by, owner);
    if (Modifier.isAbstract(owner.getModifiers())) throw new InstantiationException();
    if ((owner.getModifiers() & 0x4000) != 0) throw new IllegalArgumentException("Cannot reflectively create enum objects");
    Reflection.begin(owner);
    return (T) Reflection.invoke(number, null, Reflection.arguments(types, initargs, true));
  }
  @Override public boolean equals(Object obj) { return obj instanceof Constructor && owner == ((Constructor<?>) obj).owner && java.util.Arrays.equals(types, ((Constructor<?>) obj).types); }
  @Override public int hashCode() { return owner.getName().hashCode(); }
  @Override public String toString() { return text(7, false, owner.getTypeName()); }
}
