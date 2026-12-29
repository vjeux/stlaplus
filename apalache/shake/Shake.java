import java.io.*; import java.nio.file.*; import java.util.*; import java.util.stream.*;
import jdk.internal.org.objectweb.asm.*;

/**
 * What a program can reach, from its class files: `Shake CLASSES ROOT.method:desc... -- OUT`. A method counts if somebody who counts calls it and an object of its class can be there (rapid type analysis).
 * Code from elsewhere (Java's library, jars) can call whatever overrides one of its own methods. OUT/keep.txt gets a line for each method (`M class name desc`), for each one that is only named (`N`), and for each class (`C` with objects, `D` without); OUT/outside.txt what is used from elsewhere.
 */
public class Shake {
  static final int API = Opcodes.ASM8;
  static final class Cls { String name, sup; String[] faces; int access; final Map<String, Meth> meths = new HashMap<>(); boolean made, started; final Set<String> uses = new LinkedHashSet<>(); }
  static final class Meth { Cls cls; String key; int access; List<Runnable> body = new ArrayList<>(); boolean live, named; String bridge; }
  static final Map<String, Cls> all = new HashMap<>(); static final Map<String, Class<?>> outside = new HashMap<>();
  static final Deque<Meth> work = new ArrayDeque<>(); static final Set<String> used = new TreeSet<>(), refs = new TreeSet<>();
  /** The virtual calls: name and types to the classes that they were made on. */
  static final Map<String, Set<String>> calls = new HashMap<>();
  static final List<Cls> made = new ArrayList<>();
  static final Map<String, Set<String>> above = new HashMap<>();

  static Class<?> out(String n) { return outside.computeIfAbsent(n, k -> { try { return Class.forName(k.replace('/', '.'), false, Shake.class.getClassLoader()); } catch (Throwable t) { System.err.println("not found: " + k); return Object.class; } }); }
  static Set<String> above(String n) {
    Set<String> r = above.get(n); if (r != null) return r; r = new LinkedHashSet<>(); r.add(n); Cls c = all.get(n);
    if (c != null) { if (c.sup != null) r.addAll(above(c.sup)); for (String f : c.faces) r.addAll(above(f)); }
    else { Class<?> k = out(n); if (k.getSuperclass() != null) r.addAll(above(k.getSuperclass().getName().replace('.', '/'))); for (Class<?> f : k.getInterfaces()) r.addAll(above(f.getName().replace('.', '/'))); r.add("java/lang/Object"); }
    above.put(n, r); return r;
  }
  /** With -Dwhy=BEGINNING: how the program gets to the first methods of classes with such names. */
  static final String why = System.getProperty("why"); static Meth now; static final Map<Meth, Meth> from = new HashMap<>(); static int shown;
  static void live(Meth m) { if (m != null && !m.live) { m.live = true; work.add(m); if (why != null) { from.put(m, now); if (m.cls.name.startsWith(why) && (now == null || !now.cls.name.startsWith(why)) && shown++ < 12) { StringBuilder s = new StringBuilder("why"); int n = 0; for (Meth x = m; x != null && n++ < 14; x = from.get(x)) s.append("\n    ").append(x.cls.name).append('.').append(x.key); System.out.println(s); } } } }
  static void start(String n) { Cls c = all.get(n); if (c == null || c.started) return; c.started = true; if (c.sup != null) start(c.sup); for (String f : c.faces) start(f); live(c.meths.get("<clinit>()V")); }
  static void ref(String d) { if (d == null) return; Type t = d.startsWith("(") ? null : Type.getObjectType(d); if (t != null && t.getSort() == Type.ARRAY) { t = t.getElementType(); if (t.getSort() != Type.OBJECT) return; d = t.getInternalName(); } if (all.containsKey(d)) refs.add(d); }
  static void refType(Type t) { if (t.getSort() == Type.METHOD) { for (Type a : t.getArgumentTypes()) refType(a); refType(t.getReturnType()); return; } if (t.getSort() == Type.ARRAY) t = t.getElementType(); if (t.getSort() == Type.OBJECT) ref(t.getInternalName()); }
  /** The method that a call on an object of class c runs. */
  static Meth find(String c, String key) {
    for (String x = c; x != null; ) { Cls k = all.get(x); if (k == null) { for (Class<?> o = out(x); o != null; o = o.getSuperclass()) for (java.lang.reflect.Method m : declared(o)) if (!java.lang.reflect.Modifier.isAbstract(m.getModifiers()) && key.equals(m.getName() + Type.getMethodDescriptor(m))) return null; break; } Meth m = k.meths.get(key); if (m != null && (m.access & Opcodes.ACC_STATIC) == 0) { if ((m.access & Opcodes.ACC_ABSTRACT) == 0) return m; break; } x = k.sup; }
    Meth best = null; for (String x : above(c)) { Cls k = all.get(x); if (k == null) continue; Meth m = k.meths.get(key); if (m != null && (m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0 && (best == null || above(x).contains(best.cls.name))) best = m; }
    return best;
  }
  static void made(String n) {
    Cls c = all.get(n); if (c == null || c.made) return; c.made = true; made.add(c); start(n);
    // The text of a class without a name stays as it is, with `@Override`: what it overrides has to be there.
    if (!n.contains("$anon$") && n.matches(".*\\$[0-9]+[^$/]*")) for (Meth m : c.meths.values()) if ((m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0 && !m.key.startsWith("<")) { live(m); for (String x : above(n)) { Cls k = all.get(x); Meth o = k == null ? null : k.meths.get(m.key); if (o != null) o.named = true; } }
    Set<String> up = above(n);
    for (Map.Entry<String, Set<String>> e : calls.entrySet()) if (e.getValue().stream().anyMatch(up::contains)) live(find(n, e.getKey()));
    for (String x : up) if (!all.containsKey(x)) for (java.lang.reflect.Method m : declared(out(x))) if (!java.lang.reflect.Modifier.isStatic(m.getModifiers()) && !java.lang.reflect.Modifier.isPrivate(m.getModifiers())) live(find(n, m.getName() + Type.getMethodDescriptor(m)));
    // The options of a command line are set by their names.
    if (up.contains("org/backuity/clist/Command")) for (String x : up) if (all.containsKey(x)) for (Meth m : all.get(x).meths.values()) if (m.key.contains("_$eq(")) live(m);
  }
  static final Map<Class<?>, java.lang.reflect.Method[]> decl = new HashMap<>();
  static java.lang.reflect.Method[] declared(Class<?> c) { return decl.computeIfAbsent(c, k -> { try { return k.getDeclaredMethods(); } catch (Throwable t) { return new java.lang.reflect.Method[0]; } }); }
  static void virtual(String owner, String key) {
    if (!calls.computeIfAbsent(key, k -> new HashSet<>()).add(owner)) return;
    name(owner, key);
    for (int i = 0; i < made.size(); i++) if (above(made.get(i).name).contains(owner)) live(find(made.get(i).name, key));
  }
  /** A call needs a declaration of the method where Java looks for it. */
  static void name(String owner, String key) { for (String x : above(owner)) { Cls k = all.get(x); if (k == null) { used.add(x + "." + key); continue; } Meth m = k.meths.get(key); if (m != null) { m.named = true; ref(x); } } }
  static void direct(String owner, String key) {
    if (!all.containsKey(owner)) { used.add(owner + "." + key); if (owner.startsWith("[")) return; }
    for (String x : above(owner)) { Cls k = all.get(x); if (k == null) { continue; } Meth m = k.meths.get(key); if (m != null) { ref(x); live(m); return; } }
  }
  static void handle(Handle h) { String k = h.getName() + h.getDesc(); ref(h.getOwner()); switch (h.getTag()) { case Opcodes.H_INVOKESTATIC: start(h.getOwner()); direct(h.getOwner(), k); break; case Opcodes.H_INVOKESPECIAL: direct(h.getOwner(), k); break; case Opcodes.H_NEWINVOKESPECIAL: made(h.getOwner()); direct(h.getOwner(), k); break; default: virtual(h.getOwner(), k); Cls c = all.get(h.getOwner()); if (c != null) { Meth m = c.meths.get(k); if (m != null && (m.access & Opcodes.ACC_PRIVATE) != 0) live(m); } } }
  /** The class that a lambda has: only the interface, with its default methods. */
  static final Set<String> lambdas = new HashSet<>();
  static void lambda(String face, String key) {
    if (!lambdas.add(face + " " + key)) return; String n = "lambda " + face + " " + key; Cls c = new Cls(); c.name = n; c.sup = "java/lang/Object"; c.faces = new String[] {face}; all.put(n, c); made(n); ref(face);
    for (String x : above(face)) { Cls k = all.get(x); if (k != null) for (Meth m : k.meths.values()) if ((m.access & Opcodes.ACC_ABSTRACT) != 0) m.named = true; }
  }

  static void read(byte[] b) {
    Cls c = new Cls();
    new ClassReader(b).accept(new ClassVisitor(API) {
      public void visit(int v, int access, String n, String sig, String sup, String[] faces) { c.name = n; c.sup = sup; c.faces = faces; c.access = access; }
      public MethodVisitor visitMethod(int access, String n, String d, String sig, String[] ex) {
        Meth m = new Meth(); m.cls = c; m.key = n + d; m.access = access; c.meths.put(m.key, m); List<Runnable> l = m.body; l.add(() -> refType(Type.getMethodType(d)));
        return new MethodVisitor(API) {
          public void visitTypeInsn(int op, String t) { l.add(() -> { ref(t); if (op == Opcodes.NEW) { if (!all.containsKey(t)) used.add(t); made(t); } }); }
          public void visitFieldInsn(int op, String o, String f, String fd) { l.add(() -> { ref(o); refType(Type.getType(fd)); if (op == Opcodes.GETSTATIC || op == Opcodes.PUTSTATIC) { start(o); if (!all.containsKey(o)) used.add(o + "." + f); } }); }
          public void visitMethodInsn(int op, String o, String mn, String md, boolean itf) { String k = mn + md; if ((access & Opcodes.ACC_BRIDGE) != 0 && o.equals(c.name) && mn.equals(n)) m.bridge = k; l.add(() -> { ref(o); refType(Type.getMethodType(md)); if (op == Opcodes.INVOKESTATIC) { start(o); direct(o, k); } else if (op == Opcodes.INVOKESPECIAL) direct(o, k); else { virtual(o, k); Cls q = all.get(o); if (q != null) { Meth p = q.meths.get(k); if (p != null && (p.access & Opcodes.ACC_PRIVATE) != 0) live(p); } } }); }
          public void visitInvokeDynamicInsn(String in, String id, Handle bsm, Object... as) { l.add(() -> { refType(Type.getMethodType(id)); for (Object a : as) if (a instanceof Handle) handle((Handle) a); else if (a instanceof Type) refType((Type) a);
            if (bsm.getOwner().endsWith("LambdaMetafactory")) { lambda(Type.getReturnType(id).getInternalName(), in); if (bsm.getName().equals("altMetafactory")) { int fl = (Integer) as[3], i = 4; if ((fl & 2) != 0) { int n2 = (Integer) as[i++]; for (int j = 0; j < n2; j++) lambda(((Type) as[i++]).getInternalName(), in); } } } }); }
          public void visitLdcInsn(Object v) { if (v instanceof Type) l.add(() -> refType((Type) v)); }
          public void visitMultiANewArrayInsn(String d2, int n2) { l.add(() -> refType(Type.getType(d2))); }
          public void visitTryCatchBlock(Label a, Label z, Label h, String t) { if (t != null) l.add(() -> ref(t)); }
        };
      }
      public FieldVisitor visitField(int access, String n, String d, String sig, Object v) { c.uses.add(d); return null; }
    }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    all.put(c.name, c);
  }

  public static void main(String[] a) throws Exception {
    int k = Arrays.asList(a).indexOf("--");
    try (Stream<Path> s = Files.walk(Path.of(a[0]))) { for (Path p : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) read(Files.readAllBytes(p)); }
    System.out.println(all.size() + " classes"); int n0 = all.size();
    for (int i = 1; i < k; i++) { int d = a[i].indexOf('.'); String o = a[i].substring(0, d); start(o); direct(o, a[i].substring(d + 1)); ref(o); }
    // Classes that only the text of the sources names, from an earlier run of `Prune`.
    for (String x : List.copyOf(all.keySet())) if (x.endsWith("$Fx")) { ref(x); for (Meth m : all.get(x).meths.values()) m.named = true; }
    Path extra = Path.of(a[k + 1]).resolve("extra.txt"); if (Files.exists(extra)) for (String x : Files.readAllLines(extra)) ref(x);
    // What the kept classes need themselves: the classes above them and the types of their fields and methods; and whoever has an abstract method needs one with a body below it.
    Set<String> kept = new TreeSet<>();
    for (boolean more = true; more; ) {
      while (!work.isEmpty()) { Meth m = work.poll(); now = m; if ((m.access & Opcodes.ACC_STATIC) != 0) start(m.cls.name); ref(m.cls.name); for (Runnable r : m.body) r.run(); }
      Deque<String> q = new ArrayDeque<>(refs); for (Cls c : made) if (!c.name.startsWith("lambda ")) q.add(c.name); for (Cls c : all.values()) if (c.started) q.add(c.name); kept.clear();
      while (!q.isEmpty()) { String n = q.poll(); Cls c = all.get(n); if (c == null || n.startsWith("lambda ") || !kept.add(n)) continue; if (c.sup != null) q.add(c.sup); q.addAll(Arrays.asList(c.faces)); for (String d : c.uses) { Type t = Type.getType(d); if (t.getSort() == Type.ARRAY) t = t.getElementType(); if (t.getSort() == Type.OBJECT) q.add(t.getInternalName()); }
        for (Meth m : c.meths.values()) if (m.live || m.named) { Type t = Type.getMethodType(m.key.substring(m.key.indexOf('('))); for (Type x : Stream.concat(Stream.of(t.getArgumentTypes()), Stream.of(t.getReturnType())).toList()) { if (x.getSort() == Type.ARRAY) x = x.getElementType(); if (x.getSort() == Type.OBJECT) q.add(x.getInternalName()); } } }
      more = false;
      for (String n : kept) { Cls c = all.get(n);
        for (Meth m : c.meths.values()) if (m.bridge != null && (m.live || m.named)) { Meth y = c.meths.get(m.bridge); if (y != null && !y.live && !y.named) { y.named = true; more = true; } }
        List<Meth> made = c.meths.values().stream().filter(m -> m.key.startsWith("<init>")).toList(); if (!made.isEmpty() && made.stream().noneMatch(m -> m.live)) { live(made.get(0)); more = true; }
        for (String x : above(n)) { Cls u = all.get(x); if (u == null) { for (java.lang.reflect.Method m : declared(out(x))) if (java.lang.reflect.Modifier.isAbstract(m.getModifiers())) { Meth y = find(n, m.getName() + Type.getMethodDescriptor(m)); if (y != null && !y.live && !y.named) { y.named = true; more = true; } } continue; }
          for (Meth m : u.meths.values()) if ((m.live || m.named) && (m.access & Opcodes.ACC_ABSTRACT) != 0) { Meth own = c.meths.get(m.key); if (own != null && !own.live && !own.named) { own.named = true; more = true; } if ((c.access & Opcodes.ACC_ABSTRACT) == 0) { Meth y = find(n, m.key); if (y != null && !y.live && !y.named) { y.named = true; more = true; } } } } }
    }
    Path o = Path.of(a[k + 1]); Files.createDirectories(o); int live = 0, named = 0, total = 0; Map<String, int[]> by = new TreeMap<>();
    try (PrintWriter w = new PrintWriter(o.resolve("keep.txt").toFile())) {
      for (String n : kept) { Cls c = all.get(n); w.println((c.made ? "C " : "D ") + n); int[] z = by.computeIfAbsent(n.replaceAll("^((?:[a-z0-9]+/){1,2}).*", "$1"), x -> new int[3]); z[0]++; for (Meth m : c.meths.values()) { total++; if (m.live) { live++; z[1]++; w.println("M " + n + " " + m.key); } else if (m.named) { named++; z[2]++; w.println("N " + n + " " + m.key); } } }
    }
    used.removeIf(x -> all.containsKey(x.split("\\.")[0])); Files.write(o.resolve("outside.txt"), used);
    System.out.println(kept.size() + " of " + n0 + " classes, " + made.stream().filter(c -> !c.name.startsWith("lambda ")).count() + " with objects; " + live + " methods with a body, " + named + " only named, of " + total + "; " + used.size() + " used from elsewhere"); by.forEach((x, z) -> System.out.println("  " + x + " " + Arrays.toString(z)));
  }
}
