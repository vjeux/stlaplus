package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import com.sun.tools.javac.util.Name;
import java.util.*;
import java.util.stream.*;
import stla.Model.*;

/** The functions behind java.lang.Reflection: calls by number, and a description of the classes that can be asked. */
final class Reflect {
  final Build b;
  final Model w;
  final List<String> prefixes;
  final StringBuilder s = new StringBuilder("namespace stla\n\n// What the native methods of java.lang.Reflection need to know about the program.\n");
  final List<String> members = new ArrayList<>(); // code of member i
  final List<String> notes = new ArrayList<>();
  int most = 1; // arguments of annotations that are arrays

  Reflect(Build b, List<String> prefixes) { this.b = b; this.w = b.w; this.prefixes = prefixes; }

  static String args(int fx) { return ((fx & Model.VM) != 0 ? ", vm" : "") + ((fx & Model.TH) != 0 ? ", mut th" : ""); }
  static String call(String fn, String as, int fx) { String a = (as + args(fx)).replaceFirst("^, ", ""); return fn + "(" + a + ")" + ((fx & Model.THR) != 0 ? "?" : ""); }

  String write() {
    List<Cls> l = new ArrayList<>(w.classes.values());
    l.sort(Comparator.comparingInt(c -> c.id));
    s.append("\npub fn Reflection.start_(id: i32, vm: VM, mut th: Th) needs { Os } fails { Ex } {\n    match id.to_u32() {\n");
    for (Cls c : l) if (c.starter != null) s.append("        C_").append(c.name).append(" => { let _ = ").append(c.starter.name).append(".on(vm, mut th)? }\n");
    s.append("        _ => {}\n    }\n}\n");
    s.append("\npub fn Reflection.main_(id: i32, args: Arr, vm: VM, mut th: Th) -> bool needs { Os } fails { Ex } {\n    match id.to_u32() {\n");
    for (Cls c : l) { Meth m = c.meths.get("main([Ljava.lang.String;)V"); if (m != null && m.isStatic && m.body != null) s.append("        C_").append(c.name).append(" => { ").append(call(c.name + "." + m.name, "args", m.fx)).append("; true }\n"); }
    s.append("        _ => false,\n    }\n}\n");
    s.append("\npub fn Reflection.runs(id: i32) -> bool {\n    match id.to_u32() {\n");
    for (Cls c : l) { Meth m = c.meths.get("main([Ljava.lang.String;)V"); if (m != null && m.isStatic && m.body != null) s.append("        C_").append(c.name).append(" => true,\n"); }
    s.append("        _ => false,\n    }\n}\n");
    s.append("\npub fn Reflection.compares(id: i32) -> bool {\n    match id.to_u32() {\n");
    // Java's own paths and character sets are of other classes.
    for (Cls c : l) if (c.decl != null && !c.flat.equals("java.nio.file.Path") && !c.flat.equals("java.nio.charset.Charset") && c.decl.implementing.stream().anyMatch(t -> t.type.tsym.flatName().contentEquals("java.lang.Comparable") && t.type.getTypeArguments().size() == 1 && t.type.getTypeArguments().head.tsym == c.decl.sym && t.type.getTypeArguments().head.getTypeArguments().isEmpty()))
      s.append("        C_").append(c.name).append(" => true,\n");
    s.append("        _ => false,\n    }\n}\n");
    s.append("\npub fn Reflection.enumConstants(id: i32, vm: VM, mut th: Th) -> Arr needs { Os } fails { Ex } {\n    Reflection.start_(id, vm, mut th)?\n    match id.to_u32() {\n");
    for (Cls c : l) { Meth m = c.meths.get("values()[L" + c.flat + ";"); if (c.isEnum && m != null && m.body != null) s.append("        C_").append(c.name).append(" => ").append(call(c.name + "." + m.name, "", m.fx)).append(",\n"); }
    s.append("        _ => Arr.null,\n    }\n}\n");

    StringBuilder d = new StringBuilder();
    for (Cls c : l) {
      if (c.decl == null) continue;
      List<String> ps = prefixes.stream().filter(p -> c.flat.startsWith(p.replaceAll("[!~]", ""))).collect(Collectors.toList());
      if (ps.isEmpty()) continue;
      boolean priv = ps.stream().anyMatch(p -> p.endsWith("!")), only = ps.stream().allMatch(p -> p.startsWith("~"));
      StringBuilder t = new StringBuilder();
      String own = annotations(c.decl.mods);
      if (!own.equals("-")) t.append("A ").append(own).append('\n');
      for (Fld v : c.fields) {
        if (!priv && (v.decl.sym.flags() & Flags.PRIVATE) != 0 || Build.isAssertFlag(v)) continue;
        String as = annotations(v.decl.mods);
        t.append("F ").append(field(c, v)).append(' ').append(v.jname).append(' ').append(v.decl.sym.flags() & 0x5fff).append(" - ").append(v.ty).append(' ').append(as).append(' ').append(v.constant != null && v.isStatic ? -1 : v.off).append('\n');
      }
      for (Meth m : c.meths.values()) {
        if (only || m.absent || m.body == null && (m.flags & Flags.ABSTRACT) == 0 && !m.nat || m.decl == null || !priv && (m.flags & Flags.PRIVATE) != 0) continue;
        int n = m.ctor && c.abs ? -1 : method(c, m);
        // The same without choosing by class, for `super` in classes that the user brings; a constructor runs on an object that is there.
        int direct = m.ctor || Build.open(m) && !m.isAbstract() ? direct(c, m) : -1;
        t.append(m.ctor ? "C " : "M ").append(n).append(' ').append(m.ctor ? "-" : m.jname).append(' ').append(m.flags & (m.isAbstract() ? 0xfff : 0xbff) | ((m.flags & Flags.VARARGS) != 0 ? 0x80 : 0) | ((m.flags & Flags.SYNTHETIC) != 0 ? 0x1000 : 0) | ((m.flags & Flags.BRIDGE) != 0 ? 0x40 : 0)).append(' ')
            .append(m.params.isEmpty() ? "-" : String.join(",", m.params)).append(' ').append(m.ret).append(' ').append(annotations(m.decl.mods)).append(' ').append(direct).append(' ').append(thrown(c, m)).append('\n');
      }
      if ((c.flags & Flags.ANNOTATION) != 0) defaults(c, t);
      d.append("        C_").append(c.name).append(" => \"").append(t.toString().replace("$", "$$").replace("\n", "\\n")).append("\",\n");
    }
    s.append("\n// For serialization: number, flags, the methods writeObject, readObject, writeReplace and readResolve, then the fields.\nfn serialData(id: u32) -> str {\n    match id {\n");
    for (Cls c : l) {
      if (c.iface || c.isEnum || !c.isSubOf(w.classes.get("java.io.Serializable")) || c.missing || c.lambda != null) continue;
      s.append("        C_").append(c.name).append(" => \"").append(serial(c).replace("$", "$$").replace("\n", "\\n")).append("\",\n");
    }
    s.append("        _ => \"\",\n    }\n}\npub fn Reflection.serial_int(id: i32, vm: VM, mut th: Th) -> Str needs { Os } fails { Ex } { newString(serialData(id.to_u32()), vm, mut th)? }\n");
    s.append("\nfn description(id: u32) -> str {\n    match id {\n").append(d).append("        _ => \"\",\n    }\n}\n");
    s.append("pub fn Reflection.describe(id: i32, vm: VM, mut th: Th) -> Str needs { Os } fails { Ex } { newString(description(id.to_u32()), vm, mut th)? }\n");
    // In groups: one function for all would take the compiler very long.
    int size = 128, groups = (members.size() + size - 1) / size;
    s.append("\npub fn Reflection.call(member: i32, self_: Object, args: Arr, vm: VM, mut th: Th) -> Object needs { Os } fails { Ex } {\n    match member / " + size + " {\n");
    for (int g = 0; g < groups; g++) s.append("        ").append(g).append(" => group").append(g).append("(member, self_, args, vm, mut th)?,\n");
    s.append("        _ => fail noMethod(args.r, vm),\n    }\n}\n");
    for (int g = 0; g < groups; g++) {
      s.append("fn group").append(g).append("(member: i32, self_: Object, args: Arr, vm: VM, mut th: Th) -> Object needs { Os } fails { Ex } {\n    match member {\n");
      for (int i = g * size; i < Math.min(members.size(), (g + 1) * size); i++) s.append("        ").append(i).append(" => member").append(i).append("(self_, args, vm, mut th)?,\n");
      s.append("        _ => fail noMethod(args.r, vm),\n    }\n}\n");
    }
    s.append("\npub fn Reflection.annotation(number: i32, vm: VM, mut th: Th) -> Annotation needs { Os } fails { Ex } {\n    let sf = th.enter(" + most + ", " + most + ", vm)?\n    let r: Annotation = match number {\n");
    for (int i = 0; i < notes.size(); i++) s.append("        ").append(i).append(" => ").append(notes.get(i)).append(",\n");
    return s.append("        _ => Annotation.null,\n    }\n    leave(r, sf, mut th)\n}\n").toString();
  }

  /** The functions for the members, in files of a size that Blood reads. */
  List<String> calls() {
    List<String> r = new ArrayList<>();
    StringBuilder t = new StringBuilder();
    for (String m : members) {
      if (t.length() == 0) t.append("namespace stla\n\n// One function for each member of a class that programs can call or use by its name.\n");
      t.append('\n').append(m);
      if (t.length() > 4000000) { r.add(t.toString()); t.setLength(0); }
    }
    r.add(t.toString());
    return r;
  }

  private String serial(Cls c) {
    Object suid = null;
    List<Fld> fs = new ArrayList<>();
    for (Fld v : c.fields) {
      if (v.isStatic) { if (v.jname.equals("serialVersionUID")) suid = v.constant; continue; }
      if ((v.decl.sym.flags() & Flags.TRANSIENT) == 0 && !v.jname.startsWith("this$")) fs.add(v);
    }
    // Numbers first, then references, each by name.
    fs.sort(Comparator.comparing((Fld v) -> Model.isRef(v.ty)).thenComparing(v -> v.jname));
    if (suid == null) suid = SUIDS.getOrDefault(c.flat, "0");
    StringBuilder t = new StringBuilder(suid + " ");
    int write = hook(c, "writeObject(Ljava.io.ObjectOutputStream;)V"), read = hook(c, "readObject(Ljava.io.ObjectInputStream;)V");
    t.append(write >= 0 ? 3 : 2).append(' ').append(write).append(' ').append(read).append(' ').append(hook(c, "writeReplace()Ljava.lang.Object;")).append(' ').append(hook(c, "readResolve()Ljava.lang.Object;"));
    Fld own = c.fieldByName.get("serialPersistentFields");
    t.append(' ').append(own != null && own.isStatic ? field(c, own) : -1);
    Cls up = c.sup;
    while (up != null && up.isSubOf(w.classes.get("java.io.Serializable"))) up = up.sup;
    Meth start = up == null ? null : up.meths.get("<init>()V");
    t.append(' ').append(start == null || start.body == null || (start.flags & Flags.PRIVATE) != 0 ? -1 : direct(up, start));
    String form = FORMS.get(c.flat);
    if (form != null) {
      // Fields as in Java. Those that the class here does not have are at -1: it has methods that write and read them.
      if (!form.equals("-")) for (String x : form.split(" ")) {
        String n = x.substring(0, x.indexOf(':')), ty = x.substring(x.indexOf(':') + 1);
        Fld v = c.fieldByName.get(n);
        t.append('\n').append(ty.charAt(0)).append(' ').append(n).append(' ').append(ty.length() > 1 ? ty : "-").append(' ').append(v != null && !v.isStatic && v.ty.replace('.', '/').equals(ty) ? v.off : -1);
      }
      return t.toString();
    }
    for (Fld v : fs) t.append('\n').append(v.ty.charAt(0)).append(' ').append(v.jname).append(' ').append(Model.isRef(v.ty) ? v.ty.replace('.', '/') : "-").append(' ').append(v.off);
    return t.toString();
  }
  private int hook(Cls c, String id) { Meth m = c.meths.get(id); return m == null || m.body == null ? -1 : method(c, m); }
  /** What Java computes for classes without a serialVersionUID: `suids.txt` has the numbers of the original classes. */
  static final Map<String, String> SUIDS = new HashMap<>();
  /** Fields of classes of the Java library in their serialized form, from the same file: Forms.java writes them. */
  static final Map<String, String> FORMS = new HashMap<>();

  /** Emits one function `memberN` with the same conversions that a reflective call makes. */
  private Body fake(int n) {
    Meth f = new Meth();
    f.cls = w.classes.get("java.lang.Object");
    f.jname = "member";
    f.name = "member" + n;
    f.params = List.of("Ljava.lang.Object;", "[Ljava.lang.Object;");
    f.ret = "Ljava.lang.Object;";
    f.isStatic = true;
    f.fx = Model.VM | Model.TH | Model.THR | Model.GC | Model.IO;
    // Nobody sees which methods call others in this way.
    f.framed = true;
    return new Body(b, f.cls, f);
  }
  private int add(java.util.function.Function<Body, Emit.X> code) {
    int n = members.size();
    Body e = fake(n);
    String t = e.function(() -> {
      Emit.X r = code.apply(e);
      if (r.ty.equals("V")) { e.line(r.s); e.line("return " + Body.LEAVE + "Object.null" + Body.LEFT); }
      else e.line("return " + Body.LEAVE + e.adapt(r, "Ljava.lang.Object;").s + Body.LEFT);
    });
    members.add(t.replace("pub fn Object.member", "pub fn member").replace("(a0: Object, a1: Arr", "(self_: Object, args: Arr"));
    return n;
  }
  private Emit.X self(Body e, Cls c) { Emit.X x = new Emit.X("self_", "Ljava.lang.Object;"); x.root = x.pure = true; return e.checkCast(x, "L" + c.flat + ";"); }

  /** An argument for a parameter of type long may be an Integer, and so on. */
  private static Emit.X wide(Body e, int i, String ty) {
    Emit.X x = new Emit.X("Object { r: args.at(" + i + ", 0, vm)? }", "Ljava.lang.Object;");
    if (!"JIFDS".contains(ty)) return x;
    // The array need not hold it any more when the number is made.
    Emit.X y = new Emit.X("Reflection.widen(" + e.keep(x).s + ", " + "BSCIJFD".indexOf(ty) + ", vm, mut th)?", "Ljava.lang.Object;");
    y.gc = true;
    return y;
  }
  private int method(Cls c, Meth m) {
    return add(e -> {
      List<Emit.X> as = new ArrayList<>();
      for (int i = 0; i < m.params.size(); i++) {
        Emit.X a = wide(e, i, m.params.get(i));
        e.thrPoint();
        as.add(e.adapt(a, m.params.get(i)));
      }
      if (m.ctor) return e.construct(c, m, as);
      return m.isStatic ? e.call(m, null, as, null) : e.invoke(m, self(e, c), as, null);
    });
  }
  private static String thrown(Cls c, Meth m) {
    StringJoiner j = new StringJoiner(",");
    for (Type t : m.decl.sym.type.getThrownTypes()) j.add(c.unit.front.types.erasure(t).tsym.flatName());
    return j.length() == 0 ? "-" : j.toString();
  }
  private int direct(Cls c, Meth m) {
    return add(e -> {
      List<Emit.X> as = new ArrayList<>();
      for (int i = 0; i < m.params.size(); i++) {
        Emit.X a = wide(e, i, m.params.get(i));
        e.thrPoint();
        as.add(e.adapt(a, m.params.get(i)));
      }
      if (m.ctor) e.again = "self_";
      return e.call(m, self(e, c), as, null);
    });
  }
  /** What the elements of an annotation are if it does not say: `E name type value`. */
  private void defaults(Cls c, StringBuilder t) {
    for (Meth m : c.meths.values()) {
      Attribute d = m.decl.sym.defaultValue;
      StringBuilder v = new StringBuilder();
      if (d instanceof Attribute.Constant) {
        Object k = ((Attribute.Constant) d).value;
        v.append(k instanceof String ? "s" : "n" + k);
        if (k instanceof String) for (char ch : ((String) k).toCharArray()) v.append(String.format("%04x", (int) ch));
      } else if (d instanceof Attribute.Class) v.append('c').append(((Attribute.Class) d).classType.tsym.flatName());
      else v.append('-');
      t.append("E ").append(m.jname).append(' ').append(m.ret).append(' ').append(v).append('\n');
    }
  }
  /** Reads a field, or writes it if there is an argument. That the object and the value are right was looked at before, see java.lang.reflect.Field. */
  private int field(Cls c, Fld v) {
    return add(e -> {
      if (v.constant == null && !(v.isStatic && v.fin)) {
        e.fx |= Model.THR;
        Emit.X was = new Emit.X("", "Ljava.lang.Object;");
        String first = v.isStatic ? e.init(c, was) : "vm", at = v.isStatic ? c.name : "o", keep = "";
        if (Model.isRef(v.ty) && (v.fin || v.neverReassigned || b.lasts(v))) {
          // The code of the program takes it that nothing else is ever written there, and does not hold what it reads.
          was.s = "Object { r: " + at + "." + v.name + "(vm).r }";
          keep = e.call(w.classes.get("java.lang.Reflection").meths.get("keep(Ljava.lang.Object;)V"), null, List.of(was), null).s + "; ";
        }
        e.line("if args.r != 0 { let " + (v.isStatic ? "_ = " + first : "o = " + self(e, c).s) + "; " + keep + at + "." + v.name + "set(" + e.adapt(wide(e, 0, v.ty), v.ty).s + ", vm); return " + Body.LEAVE + "Object.null" + Body.LEFT + " }");
      }
      if (v.constant != null && v.isStatic) return new Emit.X(c.name + "." + v.name, v.ty);
      if (v.isStatic) { Emit.X r = new Emit.X("", v.ty); r.s = c.name + "." + v.name + "(" + e.init(c, r) + ")"; return r; }
      return new Emit.X(e.checked(self(e, c), null).p() + "." + v.name + "(vm)", v.ty);
    });
  }

  /** Annotations with values that programs read are written as calls of a class `X_Values` next to the annotation `X`. */
  private String annotations(JCModifiers mods) {
    List<String> r = new ArrayList<>();
    for (JCAnnotation a : mods.annotations) {
      Symbol.ClassSymbol t = (Symbol.ClassSymbol) a.annotationType.type.tsym;
      Cls v = w.classes.get(t.flatName() + "_Values");
      if (v == null) continue;
      Meth k = null;
      for (Meth x : v.meths.values()) if (x.ctor) k = x;
      StringBuilder s = new StringBuilder(v.name).append('.').append(k.name.replaceFirst("^init", "new")).append('(');
      int i = 0;
      for (Symbol e : t.members().getSymbols(x -> x.kind == Kinds.Kind.MTH, com.sun.tools.javac.code.Scope.LookupKind.NON_RECURSIVE)) i++;
      List<Symbol.MethodSymbol> es = new ArrayList<>();
      for (Symbol e : t.members().getSymbols(x -> x.kind == Kinds.Kind.MTH, com.sun.tools.javac.code.Scope.LookupKind.NON_RECURSIVE)) es.add(0, (Symbol.MethodSymbol) e);
      for (i = 0; i < es.size(); i++) {
        Attribute dflt = es.get(i).defaultValue;
        Name n = es.get(i).name;
        if (dflt instanceof Attribute.Array && ((Attribute.Array) dflt).values.length == 0 && a.args.stream().noneMatch(x -> x instanceof JCAssign && TreeInfo.name(((JCAssign) x).lhs) == n)) { s.append("Arr.new(0, C_Object, vm, mut th)?.keep(sf, " + i + ", vm), "); most = Math.max(most, i + 1); continue; }
        Object val = dflt == null ? null : dflt instanceof Attribute.Class ? ((Attribute.Class) dflt).classType : ((Attribute.Constant) dflt).value;
        for (JCExpression x : a.args) if (x instanceof JCAssign && TreeInfo.name(((JCAssign) x).lhs) == es.get(i).name) val = value(((JCAssign) x).rhs);
        String p = k.params.get(i);
        s.append(val instanceof Type ? "classOf(C_" + w.classes.get(((Symbol.ClassSymbol) ((Type) val).tsym).flatName().toString()).name + ")" : val instanceof String ? b.litName((String) val) : Emit.constText(Build.coerceConst(val, p), p)).append(", ");
      }
      notes.add("Annotation { r: " + s + "vm, mut th)?.r }");
      r.add(String.valueOf(notes.size() - 1));
    }
    return r.isEmpty() ? "-" : String.join(",", r);
  }
  static Object value(JCExpression e) {
    e = TreeInfo.skipParens(e);
    if (e instanceof JCFieldAccess && ((JCFieldAccess) e).name.toString().equals("class")) return ((JCFieldAccess) e).selected.type;
    return e.type.constValue() != null ? e.type.constValue() : ((JCLiteral) e).value;
  }
}
