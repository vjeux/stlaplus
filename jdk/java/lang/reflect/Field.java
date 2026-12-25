package java.lang.reflect;

import java.lang.annotation.Annotation;

/** Whatever is wrong with an object or a value is found here: below, a field is only a place in memory. */
public final class Field extends AccessibleObject implements Member {
  private final Class<?> owner, type;
  private final int number, modifiers;
  private final String name, notes;
  private final char kind; // the letter of its type, L for all references
  public Field(Class<?> owner, int number, String name, int modifiers, Class<?> type, String notes) { this.owner = owner; this.number = number; this.name = name; this.modifiers = modifiers; this.type = type; this.notes = notes; kind = Reflection.letter(type); }
  public Class<?> getDeclaringClass() { return owner; }
  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public boolean isSynthetic() { return (modifiers & 0x1000) != 0 || name.startsWith("this$") || name.startsWith("val$"); }
  public boolean isEnumConstant() { return (modifiers & 0x4000) != 0; }
  public int getModifiers() { return modifiers; }

  private boolean single() { return Modifier.isStatic(modifiers); }
  private String words() { return (single() ? "static " : "") + (Modifier.isFinal(modifiers) ? "final " : "") + type.getName() + " field " + owner.getName() + "." + name; }
  /** A final field can be written after setAccessible(true), but never one of a class or of a record. */
  private boolean locked() { return Modifier.isFinal(modifiers) && (single() || !isAccessible() || owner.isRecord()); }
  /** Whether the caller may use this field comes before everything else, and the class of the object counts there. */
  private void look(Object obj) throws IllegalAccessException { Class<?> by = Reflection.caller(); if (!isAccessible()) check(by, single() ? null : obj.getClass()); }
  private void instance(Object o) { if (!owner.isInstance(o)) throw new IllegalArgumentException("Can not set " + words() + " to " + o.getClass().getName()); }

  private Object read(Object obj) {
    if (single()) obj = null;
    else if (obj == null) throw new NullPointerException();
    else if (!owner.isInstance(obj)) throw new IllegalArgumentException("Can not get " + words() + " on " + obj.getClass().getName());
    return Reflection.invokeDirect(number, obj, null);
  }
  private Object read(Object obj, char to, String what) throws IllegalAccessException {
    look(obj);
    if (!Reflection.widens(kind, to)) throw new IllegalArgumentException("Attempt to get " + type.getName() + " field \"" + owner.getName() + "." + name + "\" with illegal data type conversion to " + what);
    return Reflection.as(read(obj), to);
  }
  public Object get(Object obj) throws IllegalArgumentException, IllegalAccessException { look(obj); return read(obj); }
  public boolean getBoolean(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Boolean) read(obj, 'Z', "boolean"); }
  public byte getByte(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Byte) read(obj, 'B', "byte"); }
  public char getChar(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Character) read(obj, 'C', "char"); }
  public short getShort(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Short) read(obj, 'S', "short"); }
  public int getInt(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Integer) read(obj, 'I', "int"); }
  public long getLong(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Long) read(obj, 'J', "long"); }
  public float getFloat(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Float) read(obj, 'F', "float"); }
  public double getDouble(Object obj) throws IllegalArgumentException, IllegalAccessException { return (Double) read(obj, 'D', "double"); }

  private void write(Object obj, Object value) { Reflection.invokeDirect(number, single() ? null : obj, new Object[] {value}); }
  public void set(Object obj, Object value) throws IllegalArgumentException, IllegalAccessException {
    look(obj);
    if (!single()) instance(obj);
    boolean ok = kind == 'L' ? value == null || type.isInstance(value) : value != null && Reflection.widens(Reflection.letter(value), kind);
    if (!ok || locked()) {
      String s = "Can not set " + words() + " to " + (value == null ? "null value" : value.getClass().getName());
      if (locked()) throw new IllegalAccessException(s);
      throw new IllegalArgumentException(s);
    }
    write(obj, kind == 'L' ? value : Reflection.as(value, kind));
  }
  private void write(Object obj, Object value, char from, String what) throws IllegalAccessException {
    look(obj);
    if (!Reflection.widens(from, kind)) throw new IllegalArgumentException("Can not set " + words() + " to (" + what + ")" + value);
    Object v = Reflection.as(value, kind);
    if (locked()) { if (!single()) instance(obj); throw new IllegalAccessException("Can not set " + words() + " to (" + type.getName() + ")" + v); }
    if (!single() && !owner.isInstance(obj)) { if (obj == null) throw new NullPointerException(); throw new IllegalArgumentException("Can not set " + words() + " on " + obj.getClass().getName()); }
    write(obj, v);
  }
  public void setBoolean(Object obj, boolean z) throws IllegalArgumentException, IllegalAccessException { write(obj, z, 'Z', "boolean"); }
  public void setByte(Object obj, byte b) throws IllegalArgumentException, IllegalAccessException { write(obj, b, 'B', "byte"); }
  public void setChar(Object obj, char c) throws IllegalArgumentException, IllegalAccessException { write(obj, c, 'C', "char"); }
  public void setShort(Object obj, short s) throws IllegalArgumentException, IllegalAccessException { write(obj, s, 'S', "short"); }
  public void setInt(Object obj, int i) throws IllegalArgumentException, IllegalAccessException { write(obj, i, 'I', "int"); }
  public void setLong(Object obj, long l) throws IllegalArgumentException, IllegalAccessException { write(obj, l, 'J', "long"); }
  public void setFloat(Object obj, float f) throws IllegalArgumentException, IllegalAccessException { write(obj, f, 'F', "float"); }
  public void setDouble(Object obj, double d) throws IllegalArgumentException, IllegalAccessException { write(obj, d, 'D', "double"); }

  @SuppressWarnings("unchecked") public <A extends Annotation> A getAnnotation(Class<A> annotationClass) { for (Annotation a : Reflection.annotations(notes)) if (annotationClass.isInstance(a)) return (A) a; return null; }
  public Annotation[] getDeclaredAnnotations() { return Reflection.annotations(notes).toArray(new Annotation[0]); }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }
  @Override public boolean equals(Object obj) { return obj instanceof Field && owner == ((Field) obj).owner && name.equals(((Field) obj).name) && type == ((Field) obj).type; }
  @Override public int hashCode() { return owner.getName().hashCode() ^ name.hashCode(); }
  @Override public String toString() { String m = Modifier.toString(modifiers & 0xdf); return m + (m.isEmpty() ? "" : " ") + type.getTypeName() + " " + owner.getTypeName() + "." + name; }
}
