package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.code.Symbol.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import stla.Model.*;

/**
 * Java's texts for a null: what the program wanted to do, and where the value came from. The JVM makes them from the
 * bytecode; here they come from the trees that the bytecode is made of. `jdk/java/lang/NullText.java` is the other way.
 */
final class Nulls {
  private static final int DEEPEST = 5;
  private static final Map<String, String> ARRAYS = Map.of("I", "int", "J", "long", "F", "float", "D", "double", "B", "byte/boolean", "Z", "byte/boolean", "C", "char", "S", "short");
  /** A directory with sources whose class files have no names of local variables: then Java's texts have their places. */
  static Path nameless;
  private static final Map<String, Boolean> WITHOUT = new ConcurrentHashMap<>();
  private static boolean nameless(Cls c) { return nameless != null && WITHOUT.computeIfAbsent(c.flat.replaceAll("\\$.*", ""), k -> Files.exists(nameless.resolve(k.replace('.', '/') + ".java"))); }
  private final Front f;
  private final Cls c;
  private final Meth m;
  private Map<Symbol, Integer> slots;

  Nulls(Front f, Cls c, Meth m) { this.f = f; this.c = c; this.m = m; }

  String read(Symbol field, JCExpression of) { return "Cannot read field \"" + field.name + '"' + because(of); }
  String assign(Symbol field, JCExpression of) { return "Cannot assign field \"" + field.name + '"' + because(of); }
  String load(String elem, JCExpression array) { return "Cannot load from " + ARRAYS.getOrDefault(elem, "object") + " array" + because(array); }
  String store(String elem, JCExpression array) { return "Cannot store to " + ARRAYS.getOrDefault(elem, "object") + " array" + because(array); }
  String length(JCExpression array) { return "Cannot read the array length" + because(array); }
  String thrown(JCExpression e) { return "Cannot throw exception" + because(e); }
  String enter(JCExpression lock) { return "Cannot enter synchronized block" + because(lock); }
  String invoke(JCExpression meth) {
    StringBuilder s = new StringBuilder("Cannot invoke \"");
    method(s, meth);
    meth = TreeInfo.skipParens(meth);
    return s.append('"').append(meth instanceof JCFieldAccess ? because(((JCFieldAccess) meth).selected) : because("this")).toString();
  }

  private static String because(String what) { return " because \"" + what + "\" is null"; }
  /** `null` stands for `this`. */
  private String because(JCExpression e) {
    if (e == null) return because("this");
    StringBuilder s = new StringBuilder();
    if (!value(s, e, DEEPEST)) return "";
    return (origin(e) instanceof JCMethodInvocation ? " because the return value of \"" : " because \"") + s + "\" is null";
  }

  static String name(String flat) { return flat.equals("java.lang.Object") ? "Object" : flat.equals("java.lang.String") ? "String" : flat; }
  /** The class that the bytecode names for a member: the one it is used with, except for methods of Object. */
  private String owner(Symbol s, JCExpression use) {
    if (ofObject(s)) return "Object";
    if (!(use instanceof JCFieldAccess)) return name(c.flat);
    Type t = f.types.erasure(((JCFieldAccess) use).selected.type);
    return t.hasTag(TypeTag.ARRAY) ? Model.desc(f, t) : name(t.tsym.flatName().toString());
  }
  /** Methods that an interface has from Object and does not declare. Newer versions of javac say that they belong to the interface. */
  private boolean ofObject(Symbol s) {
    if (s.owner == f.syms.objectType.tsym) return true;
    if (s.kind != Kinds.Kind.MTH || (s.owner.flags() & Flags.INTERFACE) == 0) return false;
    for (Symbol k : s.owner.members().getSymbolsByName(s.name)) if (k == s) return false;
    for (Symbol k : f.syms.objectType.tsym.members().getSymbolsByName(s.name)) if (f.types.isSameTypes(f.types.erasure(k.type).getParameterTypes(), f.types.erasure(s.type).getParameterTypes())) return true;
    return false;
  }
  /** The name in the class file. apalache/tojava puts the type of the result behind the names of methods that differ in nothing else. */
  private String called(Symbol k) {
    String n = k.name.toString(); if (!Front.unchecked || n.indexOf('$', 1) < 0) return n;
    String t = Model.descs(f, com.sun.tools.javac.util.List.of(k.externalType(f.types).getReturnType())).get(0); int d = t.lastIndexOf('[') + 1; t = type(t).replace("[]", ""); StringBuilder e = new StringBuilder("$").append((t.startsWith("java.lang.") ? t.substring(10) : t).replaceFirst("^scala\\.", "").replaceFirst("^collection\\.", "").replace('.', '_')); for (int i = 0; i < d; i++) e.append("$array");
    return n.length() > e.length() && n.endsWith(e.toString()) ? n.substring(0, n.length() - e.length()) : n;
  }
  private void method(StringBuilder s, JCExpression use) {
    use = TreeInfo.skipParens(use);
    Symbol k = TreeInfo.symbol(use);
    s.append(owner(k, use)).append('.').append(called(k)).append('(');
    int i = 0;
    for (String t : Model.descs(f, k.externalType(f.types).getParameterTypes())) s.append(i++ == 0 ? "" : ", ").append(type(t));
    s.append(')');
  }
  /** Java leaves the package out wherever the type of a parameter begins with one of these two names, so in `StringBuffer`, too. The class of the method has to be one of them. */
  private static String parameter(String flat) { return flat.startsWith("java.lang.Object") || flat.startsWith("java.lang.String") ? flat.substring(10) : flat; }
  private static String type(String t) {
    switch (t.charAt(0)) {
      case '[': return type(t.substring(1)) + "[]";
      case 'L': return parameter(t.substring(1, t.length() - 1));
      case 'I': return "int";
      case 'J': return "long";
      case 'Z': return "boolean";
      case 'C': return "char";
      case 'B': return "byte";
      case 'S': return "short";
      case 'F': return "float";
      default: return "double";
    }
  }

  private static boolean inRegister(JCExpression e) { Symbol s = TreeInfo.symbol(TreeInfo.skipParens(e)); return TreeInfo.skipParens(e) instanceof JCIdent && s.kind == Kinds.Kind.VAR && s.owner.kind != Kinds.Kind.TYP; }
  /** How the computer keeps a type on its stack. */
  private static char wide(Type t) { switch (t.getTag()) { case LONG: return 'J'; case FLOAT: return 'F'; case DOUBLE: return 'D'; case INT: case CHAR: case SHORT: case BYTE: case BOOLEAN: return 'I'; default: return 'L'; } }
  /** Whether a value of the first type becomes one of the second without an instruction. */
  private static boolean same(Type from, Type to) { return wide(from) == wide(to) && (wide(to) != 'I' || to.hasTag(TypeTag.INT) || from.getTag() == to.getTag()); }

  /** The expression whose instruction puts the value on the stack, or null if there is none that is always the one. */
  private static JCExpression origin(JCExpression e) {
    e = TreeInfo.skipParens(e);
    if (e.type != null && e.type.constValue() != null) return e;
    if (e instanceof JCTypeCast) { JCTypeCast k = (JCTypeCast) e; return same(k.expr.type, k.type) ? origin(k.expr) : null; }
    if (e instanceof JCAssign) { JCAssign k = (JCAssign) e; return same(k.rhs.type, k.lhs.type) ? origin(k.rhs) : null; }
    if (e instanceof JCAssignOp) {
      JCAssignOp k = (JCAssignOp) e;
      boolean step = (k.hasTag(JCTree.Tag.PLUS_ASG) || k.hasTag(JCTree.Tag.MINUS_ASG)) && inRegister(k.lhs) && k.lhs.type.hasTag(TypeTag.INT) && k.rhs.type.constValue() != null && wide(k.rhs.type) == 'I';
      return step ? origin(k.lhs) : null;
    }
    if (e instanceof JCUnary) {
      JCUnary k = (JCUnary) e;
      if (k.hasTag(JCTree.Tag.POSTINC) || k.hasTag(JCTree.Tag.POSTDEC)) return origin(k.arg);
      return (k.hasTag(JCTree.Tag.PREINC) || k.hasTag(JCTree.Tag.PREDEC)) && inRegister(k.arg) && k.arg.type.hasTag(TypeTag.INT) ? origin(k.arg) : null;
    }
    if (e instanceof LetExpr) return origin((JCExpression) ((LetExpr) e).expr);
    return e;
  }

  /** Describes a value, so many steps back at most. False if there is nothing to say. */
  private boolean value(StringBuilder s, JCExpression e, int deep) {
    if (deep <= 0 || (e = origin(e)) == null) return false;
    Object k = e.type == null ? null : e.type.constValue();
    if (k != null) {
      if (wide(e.type) != 'I') return false;
      int v = k instanceof Boolean ? ((Boolean) k ? 1 : 0) : k instanceof Character ? (Character) k : ((Number) k).intValue();
      if (v != (short) v) return false;
      s.append(v);
      return true;
    }
    if (e instanceof JCLiteral) { if (((JCLiteral) e).typetag != TypeTag.BOT) return false; s.append("null"); return true; }
    if (e instanceof JCIdent) {
      Symbol v = ((JCIdent) e).sym;
      if (((JCIdent) e).name == f.names._this || ((JCIdent) e).name == f.names._super) { s.append("this"); return true; }
      if (v.kind != Kinds.Kind.VAR) return false;
      if (v.owner.kind != Kinds.Kind.TYP) { variable(s, v); return true; }
      if (v.isStatic()) s.append(owner(v, e)).append('.'); else if (deep > 1) s.append("this.");
      s.append(v.name);
      return true;
    }
    if (e instanceof JCFieldAccess) {
      JCFieldAccess a = (JCFieldAccess) e;
      if (a.name == f.names._this || a.name == f.names._super) { s.append("this"); return true; }
      if (a.name == f.names._class || a.sym == f.syms.lengthVar || a.sym.kind != Kinds.Kind.VAR) return false;
      if (a.sym.isStatic()) s.append(owner(a.sym, a)).append('.'); else if (value(s, a.selected, deep - 1)) s.append('.');
      s.append(a.name);
      return true;
    }
    if (e instanceof JCArrayAccess) {
      JCArrayAccess a = (JCArrayAccess) e;
      String t = Model.desc(f, a.type);
      if (!t.equals("I") && !Model.isRef(t)) return false;
      if (!value(s, a.indexed, deep - 1)) s.append("<array>");
      s.append('[');
      if (!same(a.index.type, f.syms.intType) || !value(s, a.index, deep)) s.append("...");
      s.append(']');
      return true;
    }
    if (e instanceof JCMethodInvocation) {
      if (TreeInfo.symbol(((JCMethodInvocation) e).meth) instanceof DynamicMethodSymbol) return false;
      method(s, ((JCMethodInvocation) e).meth);
      return true;
    }
    return false;
  }

  /** Class files do not name the variables that the compiler adds, only their places. */
  private void variable(StringBuilder s, Symbol v) {
    boolean bare = nameless(c);
    if (!bare && ((v.flags() & Flags.SYNTHETIC) == 0 || (v.flags() & Flags.PARAMETER) != 0 && m.decl != null && (m.decl.sym.flags() & Flags.LAMBDA_METHOD) != 0)) { s.append(v.name); return; }
    if (slots == null) slots = new Slots(c, m).at;
    Integer k = slots.get(v);
    if (k == null) { s.append(v.name); return; }
    // A parameter that got another value is one of the others for Java.
    s.append((v.flags() & Flags.PARAMETER) != 0 && !(bare && written(v)) ? "<parameter" + (new ArrayList<>(m.decl.params).stream().map(p -> p.sym).collect(java.util.stream.Collectors.toList()).indexOf(v) + 1) : "<local" + k).append('>');
  }
  private boolean written(Symbol v) {
    boolean[] r = {false};
    new TreeScanner() {
      private void to(JCExpression e) { r[0] |= TreeInfo.symbol(e) == v; }
      @Override public void visitAssign(JCAssign t) { to(t.lhs); super.visitAssign(t); }
      @Override public void visitAssignop(JCAssignOp t) { to(t.lhs); super.visitAssignop(t); }
      @Override public void visitUnary(JCUnary t) { if (t.getTag().isIncOrDecUnaryOp()) to(t.arg); super.visitUnary(t); }
    }.scan(m.decl.body);
    return r[0];
  }

  /** Gives variables their places the way javac does. */
  private static final class Slots extends TreeScanner {
    final Map<Symbol, Integer> at = new HashMap<>();
    private int next;
    Slots(Cls c, Meth m) {
      boolean start = m == c.clinit;
      if (m.decl == null && !start) return;
      next = start || (m.decl.sym.flags() & Flags.STATIC) != 0 ? 0 : 1;
      if (!start) for (JCVariableDecl p : m.decl.params) add(p.sym);
      // The code of a class before that of its constructors.
      if (start || m.ctor) for (JCTree t : c.decl.defs) {
        if (t instanceof JCBlock && ((((JCBlock) t).flags & Flags.STATIC) != 0) == start) scan(t);
        else if (t instanceof JCVariableDecl && ((JCVariableDecl) t).sym.isStatic() == start) scoped(() -> scan(((JCVariableDecl) t).init));
      }
      if (!start) scan(m.decl.body);
    }
    private void add(Symbol v) { at.put(v, next); next += v.type.hasTag(TypeTag.LONG) || v.type.hasTag(TypeTag.DOUBLE) ? 2 : 1; }
    private void scoped(Runnable r) { int k = next; r.run(); next = k; }
    @Override public void visitVarDef(JCVariableDecl d) { add(d.sym); scan(d.init); }
    @Override public void visitBlock(JCBlock b) { scoped(() -> super.visitBlock(b)); }
    @Override public void visitForLoop(JCForLoop l) { scoped(() -> { scan(l.init); scan(l.cond); scan(l.body); scan(l.step); }); }
    @Override public void visitSwitch(JCSwitch t) { scoped(() -> super.visitSwitch(t)); }
    @Override public void visitCatch(JCCatch t) { scoped(() -> super.visitCatch(t)); }
    @Override public void visitLetExpr(LetExpr t) { scoped(() -> super.visitLetExpr(t)); }
    @Override public void visitSynchronized(JCSynchronized t) { scoped(() -> { scan(t.lock); next++; scan(t.body); }); }
  }
}
