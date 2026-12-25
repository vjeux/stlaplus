package java.lang.reflect;

import java.lang.annotation.Annotation;
import java.util.List;

public final class Method extends AccessibleObject implements Member {
  private final Class<?> owner, result;
  private final int number, modifiers;
  private final String name, notes, thrown;
  private final Class<?>[] types;
  private List<Annotation> annotations;
  public Method(Class<?> owner, int number, String name, int modifiers, Class<?>[] types, Class<?> result, String notes, String thrown) { this.owner = owner; this.number = number; this.name = name; this.modifiers = modifiers; this.types = types; this.result = result; this.notes = notes; this.thrown = thrown; }
  public Class<?>[] getExceptionTypes() {
    String[] l = thrown.equals("-") ? new String[0] : thrown.split(",");
    Class<?>[] r = new Class<?>[l.length];
    for (int i = 0; i < r.length; i++) try { r[i] = Class.forName(l[i], false, owner.getClassLoader()); } catch (ClassNotFoundException e) { throw new TypeNotPresentException(l[i], e); }
    return r;
  }
  public String getName() { return name; }
  public Class<?> getDeclaringClass() { return owner; }
  public Class<?> getReturnType() { return result; }
  public Class<?>[] getParameterTypes() { return types.clone(); }
  public int getParameterCount() { return types.length; }
  public int getModifiers() { return modifiers & 0xfff; }
  public boolean isSynthetic() { return (modifiers & 0x1000) != 0; }
  public boolean isBridge() { return (modifiers & 0x40) != 0; }
  public boolean isVarArgs() { return (modifiers & 0x80) != 0; }
  public boolean isDefault() { return owner.isInterface() && (modifiers & (Modifier.ABSTRACT | Modifier.STATIC | Modifier.PRIVATE)) == 0; }
  public int number() { return number; }
  public Object invoke(Object obj, Object... args) throws IllegalAccessException, InvocationTargetException {
    int n = args == null ? 0 : args.length;
    if (n != types.length) throw new IllegalArgumentException("wrong number of arguments: " + n + " expected: " + types.length);
    if (!Modifier.isStatic(modifiers) && obj == null) throw new NullPointerException("Cannot invoke \"Object.getClass()\" because \"obj\" is null");
    return Reflection.invoke(number, obj, args);
  }
  @SuppressWarnings("unchecked") public <A extends Annotation> A getAnnotation(Class<A> annotationClass) {
    for (Annotation a : annotations()) if (annotationClass.isInstance(a)) return (A) a;
    return null;
  }
  private synchronized List<Annotation> annotations() { if (annotations == null) annotations = Reflection.annotations(notes); return annotations; }
  public Annotation[] getDeclaredAnnotations() { return annotations().toArray(new Annotation[0]); }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }
  public boolean equals(Object obj) { return obj instanceof Method && number == ((Method) obj).number; }
  public int hashCode() { return owner.getName().hashCode() ^ name.hashCode(); }
  public String toString() {
    StringBuilder b = new StringBuilder(Modifier.toString(modifiers & 0xd3f));
    if (b.length() > 0) b.append(' ');
    b.append(result.getTypeName()).append(' ').append(owner.getTypeName()).append('.').append(name).append('(');
    for (int i = 0; i < types.length; i++) b.append(i > 0 ? "," : "").append(types[i].getTypeName());
    b.append(')');
    return thrown.equals("-") ? b.toString() : b.append(" throws ").append(thrown).toString();
  }
}
