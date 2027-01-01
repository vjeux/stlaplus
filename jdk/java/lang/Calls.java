package java.lang;

import java.io.Raw;
import java.lang.UserClass.*;
import java.lang.reflect.*;
import java.util.*;

/** Calls that the {@link Interpreter} makes to anything but bytecode: compiled methods, lambdas, proxies, `invokedynamic`. */
final class Calls {
  private static final Object LOCK = new Object();

  // ---------------------------------------------------------------- places and objects

  /** The values at some places as objects. */
  static Object[] boxed(String types, Object[] r, long[] p, int at) {
    Object[] l = new Object[types.length()];
    for (int i = 0; i < l.length; i++) {
      char c = types.charAt(i);
      l[i] = c == 'L' ? r[at] : Interpreter.box(c, p[at]);
      at += c == 'J' || c == 'D' ? 2 : 1;
    }
    return l;
  }
  /** Puts objects back into places. */
  static void spread(String types, Object[] l, Object[] r, long[] p, int at) {
    for (int i = 0; i < types.length(); i++) {
      char c = types.charAt(i);
      if (c == 'L') r[at] = l[i]; else p[at] = Interpreter.bits(c, l[i]);
      at += c == 'J' || c == 'D' ? 2 : 1;
    }
  }
  private static void result(char ret, Object v, Object[] r, long[] p, int at) { if (ret == 'L') r[at] = v; else if (ret != 'V') p[at] = Interpreter.bits(ret, v); }

  /** Calls any method with objects for the arguments. The object comes first if the method is not static. */
  static Object call(Meth m, boolean direct, Object[] args) {
    Object[] r = new Object[m.slots + 1];
    long[] p = new long[m.slots + 1];
    spread(m.isStatic() ? m.types : "L" + m.types, args, r, p, 0);
    if (m.isStatic() && m.kind == UserClass.BYTECODE) UserClass.start(m.owner);
    Interpreter.invoke(m, direct, r, p, 0);
    return m.ret == 'V' ? null : m.ret == 'L' ? r[0] : Interpreter.box(m.ret, p[0]);
  }

  // ---------------------------------------------------------------- methods that are not bytecode

  static void other(Meth m, boolean direct, Object[] r, long[] p, int base) {
    Object self = m.isStatic() ? null : r[base];
    Object[] args = boxed(m.types, r, p, m.isStatic() ? base : base + 1);
    Object v;
    if (m.kind == UserClass.COMPILED) v = Reflection.invokeDirect(direct && m.direct >= 0 ? m.direct : m.number, self, args);
    else if (m.kind == UserClass.HANDLE) try { v = ((java.lang.invoke.MethodHandle) self).call((String) m.site, args); } catch (Throwable t) { throw Reflection.<RuntimeException>sneak(t); }
    else if (m.kind == UserClass.LAMBDA) v = ((Lambda) m.site).call((Object[]) Raw.getObject(self, 1), args);
    else {
      Method k = (Method) m.site;
      try { v = Proxy.getInvocationHandler(self).invoke(self, k, args.length == 0 ? null : args); } catch (Throwable t) { throw Reflection.<RuntimeException>sneak(t); }
      if (m.ret == 'L' && v != null && !k.getReturnType().isInstance(v)) throw badCast(v, k.getReturnType());
    }
    result(m.ret, v, r, p, base);
  }

  /** A static method. The one-argument form of Class.forName looks where the calling class came from. */
  static void byClass(Meth m, Meth caller, Object[] r, long[] p, int base) {
    if (m.owner == Class.class && m.name.equals("forName") && m.types.length() == 1) {
      try { r[base] = Class.forName((String) r[base], true, caller.owner.getClassLoader()); } catch (ClassNotFoundException e) { throw Reflection.<RuntimeException>sneak(e); }
      return;
    }
    if (m.asks) asking(m, true, caller.owner, r, p, base); else Interpreter.invoke(m, true, r, p, base);
  }
  static void asking(Meth m, boolean direct, Class<?> caller, Object[] r, long[] p, int base) {
    Thread t = Thread.currentThread();
    t.caller = caller;
    try { Interpreter.invoke(m, direct, r, p, base); } finally { t.caller = null; }
  }

  static Object allocate(Class<?> c) {
    if (Modifier.isAbstract(c.getModifiers()) || c.isInterface()) throw new InstantiationError(c.getName().replace('.', '/'));
    UserClass.start(c);
    return Raw.allocate(c);
  }
  /** Runs a constructor on the object at `base`. */
  static void construct(Meth m, Object[] r, long[] p, int base) {
    if (m.kind == UserClass.COMPILED) Reflection.invokeDirect(m.direct, r[base], boxed(m.types, r, p, base + 1)); else Interpreter.invoke(m, true, r, p, base);
  }
  /** See {@link Reflection#fresh}. */
  static Object fresh(Class<?> c) {
    Class<?> k = c;
    while (java.io.Serializable.class.isAssignableFrom(k)) k = k.getSuperclass();
    Object o = allocate(c);
    if (k == Object.class) return o;
    Meth m = UserClass.declared(k, "<init>()V");
    if (m == null || m.isPrivate() || (m.flags & 5) == 0 && !k.getPackageName().equals(c.getPackageName())) return null;
    Object[] r = new Object[m.slots + 1];
    r[0] = o;
    construct(m, r, new long[m.slots + 1], 0);
    return o;
  }
  static Object create(Meth m, Object[] args) {
    Object[] r = new Object[m.slots + 1];
    long[] p = new long[m.slots + 1];
    Object o = r[0] = allocate(m.owner);
    spread(m.types, args, r, p, 1);
    construct(m, r, p, 0);
    return o;
  }

  static Object arrays(Class<?> c, long[] p, int at, int n) {
    int[] d = new int[n];
    for (int i = 0; i < n; i++) d[i] = (int) p[at + i];
    return arrays(c, d, 0);
  }
  private static Object arrays(Class<?> c, int[] d, int i) {
    // Java takes the memory for one dimension before it looks at the next one, but behind a zero it looks at all of them.
    Object a = java.lang.reflect.Array.newInstance(c.getComponentType(), d[i]);
    if (d[i] == 0) for (int k = i + 1; k < d.length; k++) if (d[k] < 0) throw new NegativeArraySizeException(String.valueOf(d[k]));
    if (i + 1 < d.length) for (int k = 0; k < d[i]; k++) ((Object[]) a)[k] = arrays(c.getComponentType(), d, i + 1);
    return a;
  }
  static ClassCastException badCast(Object o, Class<?> c) {
    String a = o.getClass().getName(), b = c.getName();
    return new ClassCastException("class " + a + " cannot be cast to class " + b + Native.where(a, b));
  }

  // ---------------------------------------------------------------- reflection

  // Members of classes that the user brings have numbers below -1. Whoever calls one looks here without a lock, as Java does without one: see `member`.
  private static volatile Object[] members = new Object[64];
  private static int count;
  static int number(Object member) {
    Meth m = member instanceof Meth ? (Meth) member : null;
    Fld v = m == null ? (Fld) member : null;
    synchronized (LOCK) {
      int n = m != null ? m.number : v.number;
      if (n != -1) return n;
      if (count == members.length) members = Arrays.copyOf(members, 2 * count);
      ClassReader.put(members, count++, member);
      n = -1 - count;
      if (m != null) m.number = n; else v.number = n;
      return n;
    }
  }
  /** Another thread can have put it there just now: then this one may still see the table from before, or nothing at this place. */
  private static Object member(int i) {
    Object[] l = members;
    Object x = i < l.length ? l[i] : null;
    if (x == null) synchronized (LOCK) { x = members[i]; }
    return x;
  }
  static Object reflect(int number, Object self, Object[] args) {
    Object x = member(-2 - number);
    if (x instanceof Fld) {
      Fld v = (Fld) x;
      Object[] r = {args == null ? null : args[0], null};
      long[] p = {args == null || v.kind == 'L' ? 0 : Interpreter.bits(v.kind, args[0]), 0};
      if (!v.isStatic() && self == null) throw new NullPointerException("Cannot invoke \"Object.getClass()\" because \"obj\" is null");
      if (args != null) { Interpreter.put(v, v.isStatic() ? null : self, r, p, 0); return null; }
      Interpreter.get(v, v.isStatic() ? null : self, r, p, 0);
      return v.kind == 'L' ? r[0] : Interpreter.box(v.kind, p[0]);
    }
    Meth m = (Meth) x;
    Object[] a = args == null ? new Object[0] : args;
    if (m.name.equals("<init>")) return create(m, a);
    if (m.isStatic()) return call(m, true, a);
    if (!m.owner.isInstance(self)) throw new IllegalArgumentException("object is not an instance of declaring class");
    Object[] all = new Object[a.length + 1];
    all[0] = self;
    System.arraycopy(a, 0, all, 1, a.length);
    return call(m, false, all);
  }

  static Method[] methods(UserClass c) {
    List<Method> l = new ArrayList<>();
    for (Meth m : c.meths) if (!m.name.startsWith("<")) l.add(new Method(c.self, number(m), m.name, m.flags & 0x1fff, c.parameters(m.desc), c.type(UserClass.result(m.desc)), c.file == null ? "-" : c.file.notes(m.notes), m.thrown));
    return l.toArray(new Method[0]);
  }
  static List<Constructor<?>> constructors(UserClass c) {
    List<Constructor<?>> l = new ArrayList<>();
    for (Meth m : c.meths) if (m.name.equals("<init>")) l.add(new Constructor<>(c.self, number(m), m.flags & 0x1fff, c.parameters(m.desc), c.file == null ? "-" : c.file.notes(m.notes), m.thrown));
    return l;
  }
  static Field[] fields(UserClass c) {
    List<Field> l = new ArrayList<>();
    for (Fld v : c.fields) l.add(new Field(c.self, number(v), v.name, v.flags, c.type(v.type), c.file == null ? "-" : c.file.notes(v.notes)));
    return l.toArray(new Field[0]);
  }
  static Object[] enumConstants(UserClass c) { return (Object[]) call(c.own.get("values()[L" + c.name + ";"), true, new Object[0]); }

  /** What serialization needs to know, in the form in which the translator writes it. */
  static String serial(UserClass c) {
    boolean proxy = c.sup == Proxy.class;
    String suid = "0";
    List<Fld> l = new ArrayList<>();
    for (Fld v : c.fields) if (!v.isStatic() && (v.flags & 0x80) == 0) l.add(v); else if (v.isStatic() && v.name.equals("serialVersionUID") && v.kind == 'J') { UserClass.start(c.self); suid = String.valueOf(c.prims[v.at]); }
    if (suid.equals("0") && !proxy) suid = String.valueOf(serialNumber(c));
    l.sort(Comparator.comparing((Fld v) -> v.kind == 'L').thenComparing(v -> v.name));
    int write = hook(c, "writeObject(Ljava.io.ObjectOutputStream;)V");
    StringBuilder b = new StringBuilder(suid).append(write != -1 ? " 3 " : " 2 ").append(write).append(' ').append(hook(c, "readObject(Ljava.io.ObjectInputStream;)V")).append(' ').append(hook(c, "writeReplace()Ljava.lang.Object;")).append(' ').append(hook(c, "readResolve()Ljava.lang.Object;"));
    int own = -1;
    for (Fld v : c.fields) if (v.isStatic() && v.name.equals("serialPersistentFields") && v.type.equals("[Ljava.io.ObjectStreamField;")) own = number(v);
    b.append(' ').append(own);
    for (Fld v : l) b.append('\n').append(v.type.charAt(0)).append(' ').append(v.name).append(' ').append(v.kind == 'L' ? v.type.replace('.', '/') : "-").append(' ').append(v.at);
    return b.toString();
  }
  private static int hook(UserClass c, String key) { Meth m = c.own.get(key); return m == null || m.isStatic() ? -1 : number(m); }
  /** The number of a class without a serialVersionUID: a hash of its name, modifiers, interfaces and members. */
  private static long serialNumber(UserClass c) {
    try {
      java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
      java.io.DataOutputStream o = new java.io.DataOutputStream(bytes);
      o.writeUTF(c.name);
      int f = c.modifiers & (1 | 0x10 | 0x200 | 0x400);
      boolean methods = false;
      for (Meth m : c.meths) methods |= !m.name.startsWith("<");
      if ((f & 0x200) != 0) f = methods ? f | 0x400 : f & ~0x400;
      o.writeInt(f);
      TreeSet<String> ifs = new TreeSet<>();
      for (Class<?> i : c.ifs) ifs.add(i.getName());
      for (String i : ifs) o.writeUTF(i);
      List<Fld> fs = new ArrayList<>(c.fields);
      fs.sort(Comparator.comparing(v -> v.name));
      for (Fld v : fs) { int k = v.flags & 0xdf; if ((k & 2) == 0 || (k & (8 | 0x80)) == 0) { o.writeUTF(v.name); o.writeInt(k); o.writeUTF(v.type.replace('.', '/')); } }
      if (c.own.containsKey("<clinit>()V")) { o.writeUTF("<clinit>"); o.writeInt(8); o.writeUTF("()V"); }
      List<Meth> ms = new ArrayList<>(c.meths);
      ms.sort(Comparator.comparing((Meth m) -> !m.name.equals("<init>")).thenComparing(m -> m.name).thenComparing(m -> m.desc));
      for (Meth m : ms) { int k = m.flags & 0xd3f; if ((k & 2) == 0 && !m.name.equals("<clinit>")) { o.writeUTF(m.name); o.writeInt(k); o.writeUTF(m.desc); } }
      byte[] h = java.security.MessageDigest.getInstance("SHA").digest(bytes.toByteArray());
      long r = 0;
      for (int i = 7; i >= 0; i--) r = r << 8 | h[i] & 255;
      return r;
    } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) { throw new InternalError(e); }
  }

  // ---------------------------------------------------------------- proxies

  private static int proxies;
  static Class<?> proxy(ClassLoader loader, Class<?>[] ifs) {
    int n;
    synchronized (LOCK) { n = proxies++; }
    UserClass c = new UserClass(loader == null ? ClassLoader.getSystemClassLoader() : loader, "jdk.proxy1.$Proxy" + n);
    c.sup = Proxy.class;
    c.ifs = ifs;
    c.access = 0x11;
    for (Method m : Object.class.getDeclaredMethods()) if (m.getName().equals("hashCode") || m.getName().equals("equals") || m.getName().equals("toString")) answer(c, m);
    Set<Class<?>> all = new LinkedHashSet<>();
    for (Class<?> i : ifs) { all.add(i); all.addAll(i.allInterfaces()); }
    for (Class<?> i : all) for (Method m : i.getDeclaredMethods()) if (!Modifier.isStatic(m.getModifiers()) && !Modifier.isPrivate(m.getModifiers())) answer(c, m);
    c.link();
    c.ready();
    return c.self;
  }
  private static void answer(UserClass c, Method m) {
    Meth k = new Meth();
    k.kind = UserClass.PROXY; k.name = m.getName(); k.flags = 0x11; k.site = m;
    StringBuilder d = new StringBuilder("(");
    for (Class<?> t : m.getParameterTypes()) d.append(UserClass.code(t));
    k.desc = d.append(')').append(UserClass.code(m.getReturnType())).toString();
    if (!c.own.containsKey(k.name + k.desc)) c.add(k);
  }

  // ---------------------------------------------------------------- invokedynamic

  /** One place in the code that makes lambdas. */
  static final class Lambda {
    Class<?> made;
    volatile Object single; // the object if nothing is captured
    String captured;       // kinds of the captured values
    ClassReader.Handle to;
    Class<?>[] casts;      // what the parameters have to be, null for anything
    char ret;

    Object call(Object[] first, Object[] rest) {
      Meth m = (Meth) to.target;
      Object[] all = new Object[first.length + rest.length];
      System.arraycopy(first, 0, all, 0, first.length);
      for (int i = 0; i < rest.length; i++) {
        if (casts[i] != null && rest[i] != null && !casts[i].isInstance(rest[i])) throw badCast(rest[i], casts[i]);
        all[first.length + i] = rest[i];
      }
      Object v;
      if (to.kind == 8) v = create(m, all);
      else {
        if (!m.isStatic() && all[0] == null) throw new NullPointerException();
        v = Calls.call(m, to.kind == 6 || to.kind == 7, all);
      }
      return v;
    }
  }

  /** What `invokedynamic` does at one place. Answers how many places of the stack its arguments took; the result replaces them. */
  static int dynamic(ClassReader k, int i, Object[] r, long[] p, int sp) {
    int nt = k.at[k.u2(k.at[i] + 3)];
    String name = k.utf(k.u2(nt + 1)), desc = k.utf(k.u2(nt + 3)).replace('/', '.');
    ClassReader.Bootstrap b = k.bootstraps[k.u2(k.at[i] + 1)];
    int ref = k.at[k.u2(k.at[b.handle] + 2)];
    String factory = k.className(k.u2(ref + 1)), how = k.utf(k.u2(k.at[k.u2(ref + 3)] + 1));
    Meth shape = new Meth();
    shape.flags = 8;
    shape.desc = desc;
    shape.shape();
    int n = shape.slots;
    Object[] args = boxed(shape.types, r, p, sp - n);
    if (factory.equals("java.lang.invoke.LambdaMetafactory")) r[sp - n] = lambda(k, i, b, name, desc, shape.types, how.equals("altMetafactory"), args);
    else if (factory.equals("java.lang.invoke.StringConcatFactory")) r[sp - n] = concat(k, b, how.equals("makeConcat"), args);
    else if (factory.equals("java.lang.runtime.ObjectMethods")) result(shape.ret, record(k, b, name, args), r, p, sp - n);
    else if (factory.equals("java.lang.runtime.SwitchBootstraps")) p[sp - n] = choose(k, b, args[0], (Integer) args[1]);
    else throw new UnsupportedOperationException("invokedynamic by " + factory + "." + how + " in " + k.cls.name);
    return n;
  }

  private static Object lambda(ClassReader k, int at, ClassReader.Bootstrap b, String name, String desc, String captured, boolean alt, Object[] args) {
    Lambda l = (Lambda) k.pool[at];
    if (l == null) synchronized (k) {
      l = (Lambda) k.pool[at];
      if (l == null) {
        l = new Lambda();
        l.captured = captured;
        l.to = (ClassReader.Handle) k.constant(b.args[1]);
        List<Class<?>> ifs = new ArrayList<>();
        ifs.add(k.cls.type(UserClass.result(desc)));
        if (alt) {
          int flags = (Integer) k.constant(b.args[3]), n = 4;
          if ((flags & 2) != 0) { int more = (Integer) k.constant(b.args[n++]); while (more-- > 0) ifs.add((Class<?>) k.constant(b.args[n++])); }
          if ((flags & 1) != 0) ifs.add(java.io.Serializable.class);
        }
        Meth m = new Meth();
        m.kind = UserClass.LAMBDA; m.name = name; m.flags = 1; m.site = l;
        m.desc = ((ClassReader.Type) k.constant(b.args[0])).desc;
        List<String> now = UserClass.types(((ClassReader.Type) k.constant(b.args[2])).desc);
        l.casts = new Class<?>[now.size()];
        for (int i = 0; i < l.casts.length; i++) if (now.get(i).length() > 1 && !now.get(i).equals("Ljava.lang.Object;")) l.casts[i] = k.cls.type(now.get(i));
        UserClass c = new UserClass(k.cls.loader, k.cls.name + "$$Lambda");
        c.sup = Object.class;
        c.ifs = ifs.toArray(new Class<?>[0]);
        c.access = 0x1010;
        Fld v = new Fld();
        v.name = "captured"; v.type = "[Ljava.lang.Object;"; v.flags = 0x12;
        c.fields.add(v);
        c.add(m);
        c.link();
        c.ready();
        l.ret = m.ret;
        l.made = c.self;
        if (args.length == 0) l.single = make(l, args);
        ClassReader.put(k.pool, at, l);
      }
    }
    Object o = l.single;
    return o != null ? o : make(l, args);
  }
  private static Object make(Lambda l, Object[] args) { Object o = Raw.allocate(l.made); Raw.putObject(o, 1, args); return o; }

  private static String text(Object o) { String s = o == null ? null : o.toString(); return s == null ? "null" : s; }
  /** The recipe has \1 for each argument, \2 for each constant, and text. */
  private static String concat(ClassReader k, ClassReader.Bootstrap b, boolean plain, Object[] args) {
    StringBuilder s = new StringBuilder();
    if (plain) { for (Object o : args) s.append(text(o)); return s.toString(); }
    String recipe = (String) k.constant(b.args[0]);
    int a = 0, c = 1;
    for (int i = 0; i < recipe.length(); i++) {
      char ch = recipe.charAt(i);
      if (ch == 1) s.append(text(args[a++])); else if (ch == 2) s.append(text(k.constant(b.args[c++]))); else s.append(ch);
    }
    return s.toString();
  }

  /** equals, hashCode and toString of records. */
  private static Object record(ClassReader k, ClassReader.Bootstrap b, String name, Object[] args) {
    Class<?> c = (Class<?>) k.constant(b.args[0]);
    String[] names = ((String) k.constant(b.args[1])).split(";");
    int n = b.args.length - 2, hash = 0;
    if (name.equals("equals") && (args[1] == null || args[1].getClass() != c)) return false;
    StringBuilder s = new StringBuilder(c.getSimpleName()).append('[');
    for (int i = 0; i < n; i++) {
      Fld v = (Fld) ((ClassReader.Handle) k.constant(b.args[i + 2])).target;
      Object x = value(v, args[0]);
      if (name.equals("equals")) { if (!Objects.equals(x, value(v, args[1]))) return false; } else hash = hash * 31 + Objects.hashCode(x);
      if (name.equals("toString")) s.append(i > 0 ? ", " : "").append(names[i]).append('=').append(x);
    }
    return name.equals("equals") ? (Object) true : name.equals("hashCode") ? (Object) hash : s.append(']').toString();
  }
  private static Object value(Fld v, Object o) { Object[] r = new Object[2]; long[] p = new long[2]; Interpreter.get(v, o, r, p, 0); return v.kind == 'L' ? r[0] : Interpreter.box(v.kind, p[0]); }

  /** Which label of a `switch` with patterns fits, from `from` on. */
  private static int choose(ClassReader k, ClassReader.Bootstrap b, Object o, int from) {
    if (o == null) return -1;
    for (int i = from; i < b.args.length; i++) {
      Object l = k.constant(b.args[i]);
      if (l instanceof Class ? ((Class<?>) l).isInstance(o) : l instanceof String ? o instanceof Enum ? ((Enum<?>) o).name().equals(l) : l.equals(o) : l instanceof Integer && (o instanceof Integer ? l.equals(o) : o instanceof Character && ((Character) o).charValue() == (Integer) l)) return i;
    }
    return b.args.length;
  }
}
