package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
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

  Reflect(Build b, List<String> prefixes) { this.b = b; this.w = b.w; this.prefixes = prefixes; }

  static String args(int fx) { return ((fx & Model.VM) != 0 ? ", vm" : "") + ((fx & Model.TH) != 0 ? ", mut th" : ""); }
  static String call(String fn, String as, int fx) { String a = (as + args(fx)).replaceFirst("^, ", ""); return fn + "(" + a + ")" + ((fx & Model.THR) != 0 ? "?" : ""); }

  String write() {
    List<Cls> l = new ArrayList<>(w.classes.values());
    l.sort(Comparator.comparingInt(c -> c.id));
    s.append("\npub fn Reflection.start_(id: i32, vm: VM, mut th: Th) needs { Os } fails { Ex } {\n    match id.to_u32() {\n");
    for (Cls c : l) if (c.starter != null) s.append("        C_").append(c.name).append(" => { let _ = ").append(c.starter.name).append(".on(vm, mut th)? }\n");
    s.append("        _ => {}\n    }\n}\n");
    s.append("\npub fn Reflection.main_(id: i32, args: Arr, vm: VM, mut th: Th) needs { Os } fails { Ex } {\n    match id.to_u32() {\n");
    for (Cls c : l) { Meth m = c.meths.get("main([Ljava.lang.String;)V"); if (m != null && m.isStatic && m.body != null) s.append("        C_").append(c.name).append(" => ").append(call(c.name + "." + m.name, "args", m.fx)).append(",\n"); }
    s.append("        _ => fail noMethod(args.r, vm),\n    }\n}\n");
    s.append("\npub fn Reflection.enumConstants(id: i32, vm: VM, mut th: Th) -> Arr needs { Os } fails { Ex } {\n    Reflection.start_(id, vm, mut th)?\n    match id.to_u32() {\n");
    for (Cls c : l) { Meth m = c.meths.get("values()[L" + c.flat + ";"); if (c.isEnum && m != null && m.body != null) s.append("        C_").append(c.name).append(" => ").append(call(c.name + "." + m.name, "", m.fx)).append(",\n"); }
    s.append("        _ => Arr.null,\n    }\n}\n");

    StringBuilder d = new StringBuilder();
    for (Cls c : l) {
      if (c.decl == null || prefixes.stream().noneMatch(p -> c.flat.startsWith(p.replace("!", "")))) continue;
      boolean priv = prefixes.contains(c.flat + "!"); // private members too
      StringBuilder t = new StringBuilder();
      for (Fld v : c.fields) {
        if (!priv && (v.decl.sym.flags() & Flags.PRIVATE) != 0 || Build.isAssertFlag(v)) continue;
        t.append("F ").append(field(c, v)).append(' ').append(v.jname).append(' ').append(v.decl.sym.flags() & 0xfff).append(" - ").append(v.ty).append(" -\n");
      }
      for (Meth m : c.meths.values()) {
        if (m.body == null || m.decl == null || !priv && (m.flags & Flags.PRIVATE) != 0 || m.ctor && c.abs) continue;
        int n = method(c, m);
        t.append(m.ctor ? "C " : "M ").append(n).append(' ').append(m.ctor ? "-" : m.jname).append(' ').append(m.flags & 0xfff | ((m.flags & Flags.SYNTHETIC) != 0 ? 0x1000 : 0)).append(' ')
            .append(m.params.isEmpty() ? "-" : String.join(",", m.params)).append(' ').append(m.ret).append(' ').append(annotations(m)).append('\n');
      }
      d.append("        C_").append(c.name).append(" => \"").append(t.toString().replace("$", "$$").replace("\n", "\\n")).append("\",\n");
    }
    s.append("\nfn description(id: u32) -> str {\n    match id {\n").append(d).append("        _ => \"\",\n    }\n}\n");
    s.append("pub fn Reflection.describe(id: i32, vm: VM, mut th: Th) -> Str needs { Os } fails { Ex } { newString(description(id.to_u32()), vm, mut th)? }\n");
    s.append("\npub fn Reflection.call(member: i32, self_: Object, args: Arr, vm: VM, mut th: Th) -> Object needs { Os } fails { Ex } {\n    match member {\n");
    for (int i = 0; i < members.size(); i++) s.append("        ").append(i).append(" => member").append(i).append("(self_, args, vm, mut th)?,\n");
    s.append("        _ => fail noMethod(args.r, vm),\n    }\n}\n");
    for (String m : members) s.append('\n').append(m);
    s.append("\npub fn Reflection.annotation(number: i32, vm: VM, mut th: Th) -> Annotation needs { Os } fails { Ex } {\n    match number {\n");
    for (int i = 0; i < notes.size(); i++) s.append("        ").append(i).append(" => ").append(notes.get(i)).append(",\n");
    return s.append("        _ => Annotation.null,\n    }\n}\n").toString();
  }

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
    members.add(t.replace("pub fn Object.member", "fn member").replace("(a0: Object, a1: Arr", "(self_: Object, args: Arr"));
    return n;
  }
  private Emit.X self(Body e, Cls c) { Emit.X x = new Emit.X("self_", "Ljava.lang.Object;"); x.root = x.pure = true; return e.checkCast(x, "L" + c.flat + ";"); }

  private int method(Cls c, Meth m) {
    return add(e -> {
      List<Emit.X> as = new ArrayList<>();
      for (int i = 0; i < m.params.size(); i++) {
        Emit.X a = new Emit.X("Object { r: args.at(" + i + ", vm)? }", "Ljava.lang.Object;");
        e.thrPoint();
        as.add(e.adapt(a, m.params.get(i)));
      }
      if (m.ctor) return e.construct(c, m, as);
      return m.isStatic ? e.call(m, null, as) : e.invoke(m, self(e, c), as);
    });
  }
  private int field(Cls c, Fld v) {
    return add(e -> {
      if (v.constant != null && v.isStatic) return new Emit.X(c.name + "." + v.name, v.ty);
      if (v.isStatic) { Emit.X r = new Emit.X("", v.ty); r.s = c.name + "." + v.name + "(" + e.init(c, r) + ")"; return r; }
      return new Emit.X(e.checked(self(e, c)).p() + "." + v.name + "(vm)", v.ty);
    });
  }

  /** Annotations with values that programs read are written as calls of a class `X_Values` next to the annotation `X`. */
  private String annotations(Meth m) {
    List<String> r = new ArrayList<>();
    for (JCAnnotation a : m.decl.mods.annotations) {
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
        Object val = es.get(i).defaultValue == null ? null : ((Attribute.Constant) es.get(i).defaultValue).value;
        for (JCExpression x : a.args) if (x instanceof JCAssign && TreeInfo.name(((JCAssign) x).lhs) == es.get(i).name) val = value(((JCAssign) x).rhs);
        String p = k.params.get(i);
        s.append(val instanceof String ? b.litName((String) val) : Emit.constText(Build.coerceConst(val, p), p)).append(", ");
      }
      notes.add("Annotation { r: " + s + "vm, mut th)?.r }");
      r.add(String.valueOf(notes.size() - 1));
    }
    return r.isEmpty() ? "-" : String.join(",", r);
  }
  static Object value(JCExpression e) { e = TreeInfo.skipParens(e); return e.type.constValue() != null ? e.type.constValue() : ((JCLiteral) e).value; }
}
