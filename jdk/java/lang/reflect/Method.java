package java.lang.reflect;

public final class Method extends Executable {
  private final Class<?> result;
  private final String name;
  public Method(Class<?> owner, int number, String name, int modifiers, Class<?>[] types, Class<?> result, String notes, String thrown) { super(owner, number, modifiers, types, notes, thrown); this.name = name; this.result = result; }
  public String getName() { return name; }
  public Class<?> getDeclaringClass() { return owner; }
  public Class<?> getReturnType() { return result; }
  public Class<?>[] getParameterTypes() { return types.clone(); }
  public int getModifiers() { return modifiers; }
  public boolean isBridge() { return (modifiers & 0x40) != 0; }
  public boolean isDefault() { return owner.isInterface() && (modifiers & (Modifier.PUBLIC | Modifier.ABSTRACT | Modifier.STATIC)) == Modifier.PUBLIC; }
  public Object invoke(Object obj, Object... args) throws IllegalAccessException, InvocationTargetException {
    Class<?> by = Reflection.caller();
    boolean alone = Modifier.isStatic(modifiers);
    if (!isAccessible()) check(by, alone ? null : obj.getClass());
    if (alone) Reflection.begin(owner); else receiver(obj);
    return Reflection.invoke(number, obj, Reflection.arguments(types, args, false));
  }
  private void receiver(Object o) { o.getClass(); if (!owner.isInstance(o)) throw new IllegalArgumentException("object is not an instance of declaring class"); }
  @Override public boolean equals(Object obj) { return obj instanceof Method && owner == ((Method) obj).owner && name.equals(((Method) obj).name) && result == ((Method) obj).result && java.util.Arrays.equals(types, ((Method) obj).types); }
  @Override public int hashCode() { return owner.getName().hashCode() ^ name.hashCode(); }
  @Override public String toString() { return text(0xd3f, isDefault(), result.getTypeName() + " " + owner.getTypeName() + "." + name); }
}
