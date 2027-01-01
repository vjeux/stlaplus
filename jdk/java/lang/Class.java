package java.lang;

import java.lang.reflect.*;

public final class Class<T> implements java.io.Serializable, java.lang.reflect.Type {
  private int id;            // class number; for an array the number of the element class with its dimensions
  private boolean array;
  private String name;
  // Only for classes that are not part of the program: what the runtime needs to know, see runtime/user.blood.
  UserClass user;
  private int words, sup, kind;
  private int[] refs, supers;

  /** Only for arrays and classes of the user: the other class objects are there from the start. */
  Class(int elem) { id = elem; array = true; }
  /** For the class of an array: which elements it has, see `Native.arrayClass`. */
  int number() { return id; }
  Class(int id, String name, UserClass user, int words, int[] refs, int[] supers, int sup, int kind) { this.id = id; this.name = name; this.user = user; this.words = words; this.refs = refs; this.supers = supers; this.sup = sup; this.kind = kind; }

  @Fx("") static native Class<?> primitive(int i);
  @Fx("vm") private static native Class<?> of(int id);
  @Fx("vm") static native boolean register(Class<?> c);
  @Fx("") static native int first();
  @Fx("gc") private static native int[] interfacesOf(int id);
  @Fx("vm") private static native int wordsOf(int id);
  @Fx("gc") private static native int[] placesOf(int id);
  /** Words of an object, and which of them are references. */
  int words() { return user != null ? words : wordsOf(id); }
  int[] places() { return user != null ? refs : placesOf(id); }
  /** All interfaces, inherited ones too. */
  java.util.List<Class<?>> allInterfaces() {
    java.util.List<Class<?>> l = new java.util.ArrayList<>();
    if (!array) for (int i : user != null ? supers : interfacesOf(id)) if ((flags(i) & 1) != 0) l.add(of(i));
    return l;
  }
  public Class<?>[] getInterfaces() {
    if (array) return new Class<?>[] {Cloneable.class, java.io.Serializable.class};
    if (user != null) return user.ifs.clone();
    int[] l = interfacesOf(id);
    Class<?>[] r = new Class<?>[flags(id) >> 4 & 0xfff];
    for (int i = 0; i < r.length; i++) r[i] = of(l[i]);
    return r;
  }
  @Fx("vm") private static native int superId(int id);
  @Fx("vm") private static native int flags(int id);
  @Fx("vm") private static native boolean below(int a, int b);
  @Fx("vm") private static native boolean elemBelow(int a, int b);
  @Fx("gc") private static native int find(String name);
  int id() { return id; }
  /** What `Reflection.describe` says, once somebody has asked for it: TLC looks for a field of a module's class again for each of its methods. */
  volatile String members;

  /** Whether this class C says that it implements Comparable&lt;C&gt;. */
  public boolean comparesItself() { return user != null ? user.compares : Reflection.compares(id); }
  public String getName() {
    if (name == null) name = array ? "[" + code(getComponentType()) : isPrimitive() ? "int long byte char short boolean double float void".split(" ")[id - 16] : Native.className(id);
    return name;
  }
  private static String code(Class<?> c) {
    if (c.array) return c.getName();
    return c.isPrimitive() ? "" + "IJBCSZDFV".charAt(c.id - 16) : "L" + c.getName() + ";";
  }
  @Override public String getTypeName() { return array ? getComponentType().getTypeName() + "[]" : getName(); }
  public String getCanonicalName() { return array ? getComponentType().getCanonicalName() + "[]" : getName().replace('$', '.'); }
  public String getSimpleName() {
    if (array) return getComponentType().getSimpleName() + "[]";
    String s = getName();
    s = s.substring(s.lastIndexOf('.') + 1);
    int i = s.lastIndexOf('$') + 1;
    if (i > 0 && s.contains("$$Lambda")) return s;
    if (i > 0) while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
    return s.substring(i);
  }
  public String toString() { return (isInterface() ? "interface " : isPrimitive() ? "" : "class ") + getName(); }
  public Package getPackage() { return new Package(getPackageName()); }
  public String getPackageName() { String s = getName(); int i = s.lastIndexOf('.'); return i < 0 ? "" : s.substring(0, i); }

  public boolean isArray() { return array; }
  public boolean isPrimitive() { return !array && id < 32; }
  public boolean isInterface() { return !array && (flags(id) & 1) != 0; }
  public boolean isEnum() { return !array && (flags(id) & 4) != 0; }
  public boolean isRecord() { return getSuperclass() == Record.class; }
  public int getModifiers() { return array ? getComponentType().getModifiers() & 7 | 0x410 : user != null ? user.modifiers : isPrimitive() ? 0x411 : flags(id) >> 16; }
  public Class<?> getComponentType() {
    if (!array) return null;
    if (id > 0xffff) return Native.arrayClass(id - 0x10000);
    return id <= 9 ? Native.arrayClass(id + 15) : of(id);
  }
  /** Without the arguments of its type: nobody knows them here. */
  public java.lang.reflect.Type getGenericSuperclass() { return getSuperclass(); }
  public Class<? super T> getSuperclass() {
    if (array) { Class<?> o = Object.class; @SuppressWarnings("unchecked") Class<? super T> r = (Class<? super T>) o; return r; }
    int s = superId(id);
    @SuppressWarnings("unchecked") Class<? super T> r = s == 0 || isInterface() ? null : (Class<? super T>) of(s);
    return r;
  }
  public boolean isAssignableFrom(Class<?> o) {
    if (this == o) return true;
    if (o.array) return array ? elemBelow(o.id, id) : below(9, id);
    return !array && !isPrimitive() && !o.isPrimitive() && below(o.id, id);
  }
  @Fx("vm") private static native boolean holds(Object o, int id);
  public boolean isInstance(Object o) { return !array && user == null && o != null ? !isPrimitive() && holds(o, id) : o != null && isAssignableFrom(o.getClass()); }
  @SuppressWarnings("unchecked") public T cast(Object obj) {
    if (obj != null && !isInstance(obj)) throw new ClassCastException("Cannot cast " + obj.getClass().getName() + " to " + getName());
    return (T) obj;
  }
  @SuppressWarnings("unchecked") public <U> Class<? extends U> asSubclass(Class<U> clazz) {
    if (clazz.isAssignableFrom(this)) return (Class<? extends U>) this;
    throw new ClassCastException(toString());
  }
  @SuppressWarnings("unchecked") public T[] getEnumConstants() { return !isEnum() ? null : (T[]) (user != null ? Calls.enumConstants(user) : Reflection.enumConstants(id)); }
  public boolean desiredAssertionStatus() { Boolean b = getClassLoader() == null ? null : getClassLoader().switched(getName()); return b != null ? b : Sys.asserted(getName().getBytes(java.nio.charset.StandardCharsets.UTF_8)); }

  public static Class<?> forName(String className) throws ClassNotFoundException {
    if (className == null) throw new NullPointerException();
    return forName(className, true, ClassLoader.getSystemClassLoader());
  }
  /** Whether HotSpot takes this for the name of a class: no part of it is empty, except for the last one, and it has no `;` and no `[`. */
  private static boolean legal(String s) { return !s.isEmpty() && s.charAt(0) != '.' && s.indexOf("..") < 0 && s.indexOf(';') < 0 && s.indexOf('[') < 0; }
  public static Class<?> forName(String name, boolean start, ClassLoader loader) throws ClassNotFoundException {
    if (name == null) throw new NullPointerException();
    if (name.length() > 65535) throw new ClassNotFoundException(("Class name exceeds maximum length of 65535: " + name).substring(0, 1023));
    if (name.indexOf('/') >= 0) throw new ClassNotFoundException(name);
    if (loader == null) loader = ClassLoader.getSystemClassLoader();
    int k = 0, n = name.length();
    while (k < n && name.charAt(k) == '[') k++;
    Class<?> c;
    if (k == 0) {
      if (!legal(name)) throw new ClassNotFoundException(name.replace('.', '/'));
      c = loader.loadClass(name);
    } else {
      boolean one = k + 1 == n && "IJBCSZDF".indexOf(name.charAt(k)) >= 0;
      if (!one && !(k + 2 < n && name.charAt(k) == 'L' && name.charAt(n - 1) == ';' && legal(name.substring(k + 1, n - 1)))) throw new ClassNotFoundException(name.replace('.', '/'));
      c = one ? primitive("IJBCSZDF".indexOf(name.charAt(k))) : loader.loadClass(name.substring(k + 1, n - 1));
      while (k-- > 0) c = java.lang.reflect.Array.newInstance(c, 0).getClass();
    }
    if (start) UserClass.start(c);
    return c;
  }
  /** A class of the program, or null. Those that only stand for one on the class path are none: see `StandIns`. */
  static Class<?> program(String name) { int id = find(name); return id == 0 || StandIns.has(name) ? null : of(id); }
  /** One of those. */
  static Class<?> standIn(String name) { return of(find(name)); }
  public ClassLoader getClassLoader() { return user != null ? user.loader : isPrimitive() || getName().startsWith("java.") ? null : ClassLoader.getSystemClassLoader(); }
  /** Where it comes from: the folder or the jar. Nobody knows that of a class of Java's own library, as in Java. */
  public java.security.ProtectionDomain getProtectionDomain() {
    java.net.URL u = isArray() || getClassLoader() == null ? null : user != null ? user.loader.place(getName().replace('.', '/') + ".class") : Resources.home();
    return new java.security.ProtectionDomain(u == null ? null : new java.security.CodeSource(u));
  }
  private String path(String name) { return name.startsWith("/") ? name.substring(1) : getPackageName().isEmpty() ? name : getPackageName().replace('.', '/') + "/" + name; }
  public java.net.URL getResource(String name) { return user != null ? user.loader.getResource(path(name)) : Resources.url(path(name)); }
  public java.io.InputStream getResourceAsStream(String name) { return user != null ? user.loader.getResourceAsStream(path(name)) : Resources.open(path(name)); }

  @SuppressWarnings("unchecked") public T newInstance() throws InstantiationException, IllegalAccessException {
    Class<?> by = Reflection.caller();
    try { Constructor<T> c = getDeclaredConstructor(); Thread.currentThread().caller = by; return c.newInstance(); }
    catch (NoSuchMethodException e) { throw (InstantiationException) new InstantiationException(getName()).initCause(e); }
    catch (InvocationTargetException e) { throw Reflection.<RuntimeException>sneak(e.getCause()); }
  }
  public Constructor<T> getDeclaredConstructor(Class<?>... parameterTypes) throws NoSuchMethodException { return Reflection.constructor(this, parameterTypes, false); }
  public Constructor<T> getConstructor(Class<?>... parameterTypes) throws NoSuchMethodException { return Reflection.constructor(this, parameterTypes, true); }
  public Constructor<?>[] getConstructors() { java.util.List<Constructor<?>> l = new java.util.ArrayList<>(); for (Constructor<?> k : Reflection.constructors(this)) if (Modifier.isPublic(k.getModifiers())) l.add(k); return l.toArray(new Constructor<?>[0]); }
  public Method[] getDeclaredMethods() { return Reflection.methods(this); }
  public Method[] getMethods() { return Reflection.publicMethods(this); }
  public Method getDeclaredMethod(String name, Class<?>... parameterTypes) throws NoSuchMethodException { return Reflection.method(this, Reflection.methods(this, name), name, parameterTypes); }
  public Method getMethod(String name, Class<?>... parameterTypes) throws NoSuchMethodException { return Reflection.method(this, Reflection.publicMethods(this, name), name, parameterTypes); }
  public Field[] getDeclaredFields() { return Reflection.fields(this); }
  public Field[] getFields() { return Reflection.publicFields(this).toArray(new Field[0]); }
  private static Field field(java.util.List<Field> l, String name) throws NoSuchFieldException {
    if (name == null) throw new NullPointerException();
    for (Field f : l) if (f.getName().equals(name)) return f;
    throw new NoSuchFieldException(name);
  }
  public Field getDeclaredField(String name) throws NoSuchFieldException { return field(java.util.Arrays.asList(Reflection.fields(this)), name); }
  public Field getField(String name) throws NoSuchFieldException {
    if (name == null) throw new NullPointerException();
    Field f = Reflection.publicField(this, name);
    if (f == null) throw new NoSuchFieldException(name);
    return f;
  }
  @SuppressWarnings("unchecked") public <A extends java.lang.annotation.Annotation> A getAnnotation(Class<A> annotationClass) { for (java.lang.annotation.Annotation a : Reflection.annotationsOf(this)) if (annotationClass.isInstance(a)) return (A) a; return null; }
  public java.lang.annotation.Annotation[] getDeclaredAnnotations() { return Reflection.annotationsOf(this).toArray(new java.lang.annotation.Annotation[0]); }
  public boolean isAnnotationPresent(Class<? extends java.lang.annotation.Annotation> annotationClass) { return getAnnotation(annotationClass) != null; }
  public java.lang.reflect.Constructor<?>[] getDeclaredConstructors() { return Reflection.constructors(this); }
}
