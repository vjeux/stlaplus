package java.lang.reflect;

public final class Constructor<T> extends AccessibleObject {
  private final Class<T> owner;
  private final int number, modifiers;
  private final Class<?>[] types;
  public Constructor(Class<T> owner, int number, int modifiers, Class<?>[] types) { this.owner = owner; this.number = number; this.modifiers = modifiers; this.types = types; }
  public Class<T> getDeclaringClass() { return owner; }
  public String getName() { return owner.getName(); }
  public int getModifiers() { return modifiers & 0xfff; }
  public Class<?>[] getParameterTypes() { return types.clone(); }
  @SuppressWarnings("unchecked") public T newInstance(Object... initargs) throws InstantiationException, IllegalAccessException, InvocationTargetException {
    if (Modifier.isAbstract(owner.getModifiers())) throw new InstantiationException();
    if ((initargs == null ? 0 : initargs.length) != types.length) throw new IllegalArgumentException("wrong number of arguments");
    return (T) Reflection.invoke(number, null, initargs);
  }
}
