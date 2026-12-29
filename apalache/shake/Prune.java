import com.sun.source.tree.*; import com.sun.tools.javac.api.*; import com.sun.tools.javac.code.*; import com.sun.tools.javac.file.JavacFileManager; import com.sun.tools.javac.tree.*; import com.sun.tools.javac.tree.JCTree.*;
import java.nio.file.*; import java.util.*; import java.util.stream.*; import javax.tools.*;

/** Leaves only what `Shake` has kept in Java sources: `Prune KEEP OUT CLASSPATH DIR...`. A method that is only named gets a body that fails. */
public class Prune {
  static Types types;
  /** With the object around it, and what a local class has caught, as the class file says it. */
  static String desc(Symbol.MethodSymbol m) { return desc(m.name.toString().equals("<init>") ? m.externalType(types) : m.type); }
  static String desc(Type t) {
    t = types.erasure(t); StringBuilder s = new StringBuilder("("); for (Type a : t.getParameterTypes()) s.append(one(a)); return s.append(')').append(one(t.getReturnType())).toString();
  }
  static String one(Type t) {
    t = types.erasure(t);
    switch (t.getTag()) {
      case BYTE: return "B"; case CHAR: return "C"; case SHORT: return "S"; case INT: return "I"; case LONG: return "J"; case FLOAT: return "F"; case DOUBLE: return "D"; case BOOLEAN: return "Z"; case VOID: return "V";
      case ARRAY: return "[" + one(((Type.ArrayType) t).elemtype); default: return "L" + t.tsym.flatName().toString().replace('.', '/') + ";";
    }
  }
  static final Set<String> ours = new HashSet<>(), kept = new HashSet<>();
  /** The name of a class in the class files: the packages are written small. */
  static String flat(String q) { StringBuilder s = new StringBuilder(); boolean in = false; for (String x : q.split("\\.")) { if (s.length() > 0) s.append(in ? '$' : '/'); s.append(x); if (Character.isUpperCase(x.charAt(0))) in = true; } return s.toString(); }
  static boolean below(String n) { return kept.stream().anyMatch(x -> x.startsWith(n + "$")); }
  /** `@Fx` is for the translator: what a native method can do. */
  static boolean gone(String q) { String f = flat(q); if (f.endsWith("/Fx") || f.endsWith("$Fx")) { kept.add(f); return false; } return ours.contains(f) && !kept.contains(f); }
  public static void main(String[] a) throws Exception {
    Set<String> live = new HashSet<>(), named = new HashSet<>(), objects = new HashSet<>();
    for (String l : Files.readAllLines(Path.of(a[0]))) switch (l.charAt(0)) { case 'M': live.add(l.substring(2)); break; case 'N': named.add(l.substring(2)); break; case 'C': objects.add(l.substring(2)); default: kept.add(l.substring(2)); }
    Map<Path, Path> l = new LinkedHashMap<>(); Set<String> seen = new HashSet<>();
    for (int i = 3; i < a.length; i++) { Path r = Path.of(a[i]); try (Stream<Path> s = Files.walk(r)) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> { if (seen.add(r.relativize(p).toString())) l.put(p.toAbsolutePath(), r.relativize(p)); }); } }
    JavacTool tool = JavacTool.create(); StandardJavaFileManager m = tool.getStandardFileManager(null, null, null);
    JavacTaskImpl t = (JavacTaskImpl) tool.getTask(null, m, null, List.of("-cp", a[2], "-proc:none", "--enable-preview", "--release", "21"), null, m.getJavaFileObjectsFromPaths(l.keySet()));
    List<CompilationUnitTree> units = new ArrayList<>(); for (CompilationUnitTree u : t.parse()) units.add(u);
    t.enter(units); t.analyze(); types = Types.instance(t.getContext());
    for (CompilationUnitTree cu : units) new TreeScanner() { @Override public void visitClassDef(JCClassDecl c) { if (c.sym != null) ours.add(c.sym.flatName().toString().replace('.', '/')); super.visitClassDef(c); } }.scan((JCCompilationUnit) cu); int files = 0, gone = 0, empty = 0; Set<String> found = new TreeSet<>();
    // Constants stand as numbers in class files, and arguments of types nowhere: a class that is only named that way stays, too, with nothing in it but its fields.
    for (boolean more = true; more; ) {
      more = false;
      for (CompilationUnitTree cu : units) {
        Set<String> want = new HashSet<>();
        new TreeScanner() {
          @Override public void visitImport(JCImport i) { }
          @Override public void visitClassDef(JCClassDecl c) { String n = c.sym.flatName().toString().replace('.', '/'); if (!kept.contains(n) && !below(n)) return; scan(c.extending); scan(c.implementing); scan(c.typarams); boolean enums = (c.mods.flags & Flags.ENUM) != 0;
            for (JCTree d : c.defs) if (d instanceof JCMethodDecl) { JCMethodDecl f = (JCMethodDecl) d; String k = n + " " + f.name + desc(f.sym); boolean l = live.contains(k) || enums && f.name.toString().equals("<init>"); if (l || named.contains(k)) { scan(f.restype); scan(f.params); scan(f.typarams); if (l) scan(f.body); } } else if (d instanceof JCBlock) { if ((((JCBlock) d).flags & Flags.STATIC) == 0 || live.contains(n + " <clinit>()V")) scan(d); } else scan(d); }
          @Override public void visitIdent(JCIdent i) { use(i.sym); }
          @Override public void visitSelect(JCFieldAccess f) { use(f.sym); super.visitSelect(f); }
          void use(Symbol s) { if (s instanceof Symbol.VarSymbol && s.isStatic() && s.owner instanceof Symbol.ClassSymbol) s = s.owner; if (s instanceof Symbol.ClassSymbol) { String n = ((Symbol.ClassSymbol) s).flatName().toString().replace('.', '/'); if (ours.contains(n) && !kept.contains(n)) want.add(n); } }
        }.scan((JCCompilationUnit) cu);
        if (kept.addAll(want)) { more = true; found.addAll(want); }
      }
    }
    if (!found.isEmpty()) { Path x = Path.of(a[0]).resolveSibling("extra.txt"); Set<String> all = new TreeSet<>(found); if (Files.exists(x)) all.addAll(Files.readAllLines(x)); Files.write(x, all); System.out.println(found.size() + " more classes that only the text names: again"); return; }
    for (CompilationUnitTree cu : units) {
      JCCompilationUnit u = (JCCompilationUnit) cu; String text = u.getSourceFile().getCharContent(true).toString(); List<Object[]> cuts = new ArrayList<>(); boolean[] any = {false}; int[] n = new int[2];
      new TreeScanner() {
        /** An import of a class of ours that is gone. */
        @Override public void visitImport(JCImport i) {
          String q = TreeInfo.fullName(i.qualid).toString(); if (i.staticImport) { int d = q.lastIndexOf('.'); String c = q.substring(0, d); if (gone(c)) cut(i, ""); else if (!q.endsWith(".*") && ours.contains(flat(c)) && kept.contains(flat(c))) { String m = q.substring(d + 1), t = flat(c); for (Symbol x : ((JCFieldAccess) i.qualid).selected.type.tsym.members().getSymbolsByName(((JCFieldAccess) i.qualid).name)) if (x instanceof Symbol.VarSymbol) return; if (live.stream().noneMatch(x -> x.startsWith(t + " " + m + "(")) && named.stream().noneMatch(x -> x.startsWith(t + " " + m + "("))) cut(i, ""); } return; }
          if (q.endsWith(".*")) { String k = q.substring(0, q.length() - 2).replace('.', '/') + "/"; if (ours.stream().anyMatch(x -> x.startsWith(k)) && kept.stream().noneMatch(x -> x.startsWith(k))) cut(i, ""); return; }
          if (gone(q)) cut(i, "");
        }
        @Override public void visitClassDef(JCClassDecl c) {
          String name = c.sym.flatName().toString().replace('.', '/'); boolean k = kept.contains(name); boolean below = kept.stream().anyMatch(x -> x.startsWith(name + "$") && !Files.exists(Path.of(a[3]).resolve(x + ".java")));
          if (!k && !(below && c.defs.stream().anyMatch(d -> d instanceof JCClassDecl))) { if (c.sym.owner.kind != Kinds.Kind.PCK) cut(c, ""); return; }
          any[0] = true; c.sym.complete();
          // Marks for the compiler or for tools, whose class only the text names.
          marks(c.mods); for (JCTree d : c.defs) { if (d instanceof JCMethodDecl) marks(((JCMethodDecl) d).mods); else if (d instanceof JCVariableDecl) marks(((JCVariableDecl) d).mods); }
          boolean face = (c.mods.flags & Flags.INTERFACE) != 0, enums = (c.mods.flags & Flags.ENUM) != 0;
          for (JCTree d : c.defs) {
            if (d instanceof JCMethodDecl) {
              JCMethodDecl f = (JCMethodDecl) d; if ((f.mods.flags & Flags.GENERATEDCONSTR) != 0) continue; String key = name + " " + f.name + desc(f.sym); if (enums && f.name.toString().equals("<init>")) continue;
              if ((live.contains(key) || named.contains(key)) && f.mods.annotations.nonEmpty()) for (JCAnnotation n1 : f.mods.annotations) if (n1.annotationType.toString().endsWith("Override") && !above(f.sym, (Symbol.ClassSymbol) c.sym)) cut(n1, "");
              if (live.contains(key)) continue; if (named.contains(key)) { if (f.body != null) { cut(f.body, "{ throw (RuntimeException) null; }"); n[1]++; } } else { cut(f, ""); n[0]++; }
            } else if (d instanceof JCBlock) { if (!live.contains(name + " <clinit>()V") && (((JCBlock) d).flags & Flags.STATIC) != 0) cut(d, ""); }
            // A field whose class never starts keeps its place, but nobody works its value out.
            else if (d instanceof JCVariableDecl && !face && !enums && (((JCVariableDecl) d).mods.flags & Flags.STATIC) != 0 && ((JCVariableDecl) d).init != null && ((JCVariableDecl) d).sym.getConstValue() == null && !live.contains(name + " <clinit>()V")) {
              JCVariableDecl f = (JCVariableDecl) d; int b = text.indexOf('=', f.pos), e = u.endPositions.getEndPos(f.init); if (b > 0 && b < e) cuts.add(new Object[] {b, e, f.sym.type.getTag() == TypeTag.BOOLEAN ? "= false" : f.sym.type.isPrimitive() ? "= 0" : "= null"});
            }
            else if (d instanceof JCClassDecl) visitClassDef((JCClassDecl) d);
          }
        }
        void marks(JCModifiers m) { for (JCAnnotation n1 : m.annotations) if (n1.type != null && n1.type.tsym != null && gone(n1.type.tsym.flatName().toString().replace('$', '.'))) cut(n1, ""); }
        /** Whether a class above still has this method. */
        boolean above(Symbol.MethodSymbol m, Symbol.ClassSymbol c) {
          for (Type t : types.closure(c.type)) { if (t.tsym == c) continue; String n = t.tsym.flatName().toString().replace('.', '/'); for (Symbol x : t.tsym.members().getSymbolsByName(m.name)) if (x instanceof Symbol.MethodSymbol && m.overrides(x, c, types, true)) { if (!ours.contains(n)) return true; String k = n + " " + x.name + desc(x.type); if (live.contains(k) || named.contains(k)) return true; } }
          for (Symbol x : types.supertype(c.type) == Type.noType ? List.<Symbol>of() : List.<Symbol>of()) { }
          return false;
        }
        void cut(JCTree x, String with) { cuts.add(new Object[] {TreeInfo.getStartPos(x), TreeInfo.getEndPos(x, u.endPositions) < 0 ? u.endPositions.getEndPos(x) : u.endPositions.getEndPos(x), with}); }
      }.scan(u);
      if (!any[0]) continue; files++; gone += n[0]; empty += n[1];
      cuts.removeIf(x -> cuts.stream().anyMatch(y -> y != x && (Integer) y[0] <= (Integer) x[0] && (Integer) y[1] >= (Integer) x[1] && ((Integer) y[0] < (Integer) x[0] || (Integer) y[1] > (Integer) x[1]))); cuts.sort(Comparator.comparing((Object[] x) -> -(Integer) x[0])); StringBuilder s = new StringBuilder(text);
      for (Object[] x : cuts) { int b = (Integer) x[0], e = (Integer) x[1]; if (((String) x[2]).isEmpty()) { while (b > 0 && (s.charAt(b - 1) == ' ')) b--; if (e < s.length() && s.charAt(e) == '\n') e++; } s.replace(b, e, (String) x[2]); }
      Path p = Path.of(a[1]).resolve(l.get(Path.of(u.getSourceFile().toUri()))); Files.createDirectories(p.getParent()); Files.writeString(p, s.toString());
    }
    System.out.println(files + " of " + units.size() + " files; " + gone + " methods gone, " + empty + " only named");
  }
}
