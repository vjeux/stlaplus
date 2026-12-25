package java.lang.reflect;

import java.lang.annotation.Annotation;

/** Whether the caller may use a member is only asked if a class of the user calls, see Reflection.caller. */
public class AccessibleObject {
  private boolean free;
  protected AccessibleObject() {}
  private Class<?> owner() { return ((Member) this).getDeclaringClass(); }
  private int mods() { return ((Member) this).getModifiers(); }
  /** What keeps it closed, or null. */
  private String closed(Class<?> by) { return by == null || !(this instanceof Member) ? null : Reflection.closed(by, owner(), mods()); }
  private void open(Class<?> by) {
    String why = closed(by);
    if (why != null) throw new InaccessibleObjectException("Unable to make " + (this instanceof Field ? "field " : "") + this + " accessible: " + why);
  }
  public void setAccessible(boolean flag) { Class<?> by = Reflection.caller(); if (flag) open(by); free = flag; }
  public static void setAccessible(AccessibleObject[] array, boolean flag) {
    Class<?> by = Reflection.caller();
    if (flag) for (AccessibleObject o : array) o.open(by);
    for (AccessibleObject o : array) o.free = flag;
  }
  public final boolean trySetAccessible() { Class<?> by = Reflection.caller(); if (free) return true; return free = closed(by) == null; }
  @Deprecated public boolean isAccessible() { return free; }
  public final boolean canAccess(Object obj) {
    Class<?> by = Reflection.caller();
    if (!(this instanceof Member)) return free;
    boolean alone = this instanceof Constructor || Modifier.isStatic(mods());
    if (alone && obj != null) throw new IllegalArgumentException("non-null object for " + this);
    if (!alone && obj == null) throw new IllegalArgumentException("null object for " + this);
    if (!alone && !owner().isInstance(obj)) throw new IllegalArgumentException("object is not an instance of " + owner().getName());
    return free || by == null || Reflection.allowed(by, owner(), mods(), this instanceof Constructor ? owner() : alone ? null : obj.getClass());
  }
  /** `on`: the class of the object that it is used on, or null. */
  final void check(Class<?> by, Class<?> on) throws IllegalAccessException { if (by != null && !Reflection.allowed(by, owner(), mods(), on)) throw Reflection.denied(by, owner(), mods()); }

  public <T extends Annotation> T getAnnotation(Class<T> annotationClass) { throw new UnsupportedOperationException("All subclasses should override this method"); }
  public boolean isAnnotationPresent(Class<? extends Annotation> annotationClass) { return getAnnotation(annotationClass) != null; }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public Annotation[] getDeclaredAnnotations() { throw new UnsupportedOperationException("All subclasses should override this method"); }
}
