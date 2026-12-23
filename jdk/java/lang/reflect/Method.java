package java.lang.reflect;

import java.lang.annotation.Annotation;
import java.util.List;

public final class Method extends AccessibleObject implements Member {
  private final Class<?> owner, result;
  private final int number, modifiers;
  private final String name, notes;
  private final Class<?>[] types;
  private List<Annotation> annotations;
  public Method(Class<?> owner, int number, String name, int modifiers, Class<?>[] types, Class<?> result, String notes) { this.owner = owner; this.number = number; this.name = name; this.modifiers = modifiers; this.types = types; this.result = result; this.notes = notes; }
  public String getName() { return name; }
  public Class<?> getDeclaringClass() { return owner; }
  public Class<?> getReturnType() { return result; }
  public Class<?>[] getParameterTypes() { return types.clone(); }
  public int getParameterCount() { return types.length; }
  public int getModifiers() { return modifiers & 0xfff; }
  public boolean isSynthetic() { return (modifiers & 0x1000) != 0; }
  public boolean isBridge() { return (modifiers & 0x40) != 0; }
  public boolean isVarArgs() { return false; }
  public int number() { return number; }
  public Object invoke(Object self, Object... args) throws IllegalAccessException, InvocationTargetException {
    int n = args == null ? 0 : args.length;
    if (n != types.length) throw new IllegalArgumentException("wrong number of arguments: " + n + " expected: " + types.length);
    if (!Modifier.isStatic(modifiers) && self == null) throw new NullPointerException();
    return Reflection.invoke(number, self, args);
  }
  @SuppressWarnings("unchecked") public <A extends Annotation> A getAnnotation(Class<A> c) {
    if (annotations == null) annotations = Reflection.annotations(notes);
    for (Annotation a : annotations) if (c.isInstance(a)) return (A) a;
    return null;
  }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }
  public boolean equals(Object o) { return o instanceof Method && number == ((Method) o).number; }
  public int hashCode() { return owner.getName().hashCode() ^ name.hashCode(); }
  public String toString() {
    StringBuilder b = new StringBuilder(Modifier.toString(getModifiers()));
    if (b.length() > 0) b.append(' ');
    b.append(result.getTypeName()).append(' ').append(owner.getTypeName()).append('.').append(name).append('(');
    for (int i = 0; i < types.length; i++) b.append(i > 0 ? "," : "").append(types[i].getTypeName());
    return b.append(')').toString();
  }
}
