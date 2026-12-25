package java.lang.reflect;

import java.lang.annotation.Annotation;
import java.util.List;

/** What methods and constructors have in common. */
public abstract class Executable extends AccessibleObject implements Member {
  final Class<?> owner;
  final int number, modifiers;
  final Class<?>[] types;
  private final String notes, thrown;
  private List<Annotation> annotations;
  Executable(Class<?> owner, int number, int modifiers, Class<?>[] types, String notes, String thrown) { this.owner = owner; this.number = number; this.modifiers = modifiers; this.types = types; this.notes = notes; this.thrown = thrown; }
  public abstract Class<?> getDeclaringClass();
  public abstract String getName();
  public abstract int getModifiers();
  public abstract Class<?>[] getParameterTypes();
  public int getParameterCount() { return types.length; }
  public Class<?>[] getExceptionTypes() {
    String[] l = thrown.equals("-") ? new String[0] : thrown.split(",");
    Class<?>[] r = new Class<?>[l.length];
    for (int i = 0; i < r.length; i++) try { r[i] = Class.forName(l[i], false, owner.getClassLoader()); } catch (ClassNotFoundException e) { throw new TypeNotPresentException(l[i], e); }
    return r;
  }
  public boolean isSynthetic() { return (modifiers & 0x1000) != 0; }
  public boolean isVarArgs() { return (modifiers & 0x80) != 0; }
  public int number() { return number; }

  private synchronized List<Annotation> annotations() { if (annotations == null) annotations = Reflection.annotations(notes); return annotations; }
  @SuppressWarnings("unchecked") public <A extends Annotation> A getAnnotation(Class<A> annotationClass) {
    for (Annotation a : annotations()) if (annotationClass.isInstance(a)) return (A) a;
    return null;
  }
  public Annotation[] getDeclaredAnnotations() { return annotations().toArray(new Annotation[0]); }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }

  /** `mask`: the modifiers that can stand before it, `what`: result and name. */
  String text(int mask, boolean dflt, String what) {
    StringBuilder b = new StringBuilder(Modifier.toString(modifiers & mask));
    if (b.length() > 0) b.append(' ');
    if (dflt) b.append("default ");
    b.append(what).append('(');
    for (int i = 0; i < types.length; i++) b.append(i > 0 ? "," : "").append(types[i].getTypeName());
    b.append(')');
    return thrown.equals("-") ? b.toString() : b.append(" throws ").append(thrown).toString();
  }
}
