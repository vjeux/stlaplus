package stla;

import com.sun.tools.javac.api.*;
import com.sun.tools.javac.code.*;
import com.sun.tools.javac.comp.*;
import com.sun.tools.javac.main.JavaCompiler;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import com.sun.tools.javac.util.Context;
import com.sun.tools.javac.util.Pair;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.tools.*;

/** Runs javac up to its lowered trees: generics erased, inner classes, lambdas and enums flattened. */
final class Front {
  /** Whether the program comes from a language without checked exceptions, such as Scala: then javac's errors about them don't count. */
  static boolean unchecked;
  private static final Set<String> CHECKED = Set.of("compiler.err.unreported.exception.need.to.catch.or.throw", "compiler.err.except.never.thrown.in.try", "compiler.err.unreported.exception.implicit.close");
  /** Files that are left out. */
  static String skip = "";
  /** One run of javac. */
  final Context ctx;
  final Types types;
  final Symtab syms;
  final com.sun.tools.javac.util.Names names;
  final List<Unit> units = new ArrayList<>();
  int errors;

  /** One Java source file with its lowered classes, in source order. */
  static final class Unit {
    Front front;
    Path file;
    String rel; // path below its source root, without ".java"
    String text;
    boolean library; // part of the Java library subset
    final List<JCClassDecl> classes = new ArrayList<>();
    com.sun.tools.javac.tree.EndPosTable ends;
    /** Where the source uses a constant by name. Lowering replaces these with the value. */
    final Map<Integer, Symbol.VarSymbol> constants = new HashMap<>();
    final List<Comment> comments = new ArrayList<>();

    static final class Comment { int start, end, next; boolean doc; List<String> lines = new ArrayList<>(); }

    /** Text of the comments between two places of the source, as Blood comments. */
    List<String> comments(int from, int to) {
      List<String> r = new ArrayList<>();
      int i = Collections.binarySearch(starts, from);
      for (i = i < 0 ? -i - 1 : i; i < comments.size() && comments.get(i).end <= to; i++) r.addAll(comments.get(i).lines);
      return r;
    }
    final List<Integer> starts = new ArrayList<>();

    void scanComments() {
      int n = text.length();
      List<Comment> open = new ArrayList<>();
      for (int i = 0; i < n; ) {
        char c = text.charAt(i);
        if (Character.isWhitespace(c)) { i++; continue; }
        if (c == '/' && i + 1 < n && (text.charAt(i + 1) == '/' || text.charAt(i + 1) == '*')) {
          Comment k = new Comment();
          k.start = i;
          boolean line = text.charAt(i + 1) == '/';
          int e = line ? text.indexOf('\n', i) : text.indexOf("*/", i + 2) + 2;
          if (line && e < 0) e = n;
          k.end = e;
          k.doc = !line && text.startsWith("/**", i) && e - i > 4;
          String body = text.substring(i + 2, line ? e : e - 2);
          for (String l : body.split("\n", -1)) {
            l = l.replace("\r", "").replace("\t", "    ").stripTrailing();
            if (!line) { String x = l.stripLeading(); if (x.startsWith("*")) { x = x.replaceFirst("^\\*+", ""); l = x; } }
            if (l.startsWith(" ")) l = l.substring(1);
            while (l.startsWith("/")) l = l.substring(1);
            k.lines.add(l.isEmpty() ? "//" : "// " + l);
          }
          while (!line && k.lines.size() > 1 && k.lines.get(0).equals("//")) k.lines.remove(0);
          while (k.lines.size() > 1 && k.lines.get(k.lines.size() - 1).equals("//")) k.lines.remove(k.lines.size() - 1);
          comments.add(k);
          starts.add(i);
          open.add(k);
          i = e;
          continue;
        }
        for (Comment k : open) k.next = i;
        open.clear();
        if (c == '"' || c == '\'') {
          i++;
          while (i < n && text.charAt(i) != c) i += text.charAt(i) == '\\' ? 2 : 1;
          i++;
        } else i++;
      }
      for (Comment k : open) k.next = n;
    }
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  Front(List<Path> roots, boolean library, List<String> options) throws IOException {
    Map<Path, String> rels = new LinkedHashMap<>();
    for (Path root : roots) {
      try (Stream<Path> s = Files.walk(root)) {
        s.filter(p -> p.toString().endsWith(".java") && !p.toString().matches(skip)).sorted().forEach(p -> {
          String rel = root.relativize(p).toString();
          rel = rel.substring(0, rel.length() - 5);
          // An earlier root wins: that is how an overlay replaces a file.
          if (!rels.containsValue(rel)) rels.put(p.toAbsolutePath().normalize(), rel);
        });
      }
    }
    JavacTool tool = JavacTool.create();
    StandardJavaFileManager fm = tool.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8);
    Iterable<? extends JavaFileObject> files = fm.getJavaFileObjectsFromPaths(rels.keySet());
    JavacTaskImpl t = (JavacTaskImpl) tool.getTask(null, fm, d -> {
      if (d.getKind() == Diagnostic.Kind.ERROR && !(unchecked && CHECKED.contains(d.getCode()))) { errors++; if (errors <= 200) System.err.println(d); }
    }, options, null, files, new Context());
    ctx = t.getContext();
    JavaCompiler c = JavaCompiler.instance(ctx);
    c.keepComments = true;
    c.genEndPos = true;
    c.enterTrees(c.initModules(c.parseFiles((Iterable<JavaFileObject>) (Iterable) files)));
    Queue<Env<AttrContext>> q = c.flow(c.attribute(Todo.instance(ctx)));
    if (unchecked && errors == 0) com.sun.tools.javac.util.Log.instance(ctx).nerrors = 0;
    types = Types.instance(ctx);
    syms = Symtab.instance(ctx);
    names = com.sun.tools.javac.util.Names.instance(ctx);
    if (errors > 0) return;
    Map<JavaFileObject, Unit> byFile = new LinkedHashMap<>();
    for (Env<AttrContext> e : q) {
      Unit u = unit(e.toplevel, byFile, rels, library);
      new TreeScanner() {
        void use(Symbol s, JCTree t) { if (s instanceof Symbol.VarSymbol && s.isStatic() && ((Symbol.VarSymbol) s).getConstValue() != null) u.constants.put(t.pos, (Symbol.VarSymbol) s); }
        @Override public void visitIdent(JCIdent t) { use(t.sym, t); }
        @Override public void visitSelect(JCFieldAccess t) { use(t.sym, t); super.visitSelect(t); }
      }.scan(e.tree);
    }
    for (Pair<Env<AttrContext>, JCClassDecl> p : c.desugar(q)) {
      Unit u = unit(p.fst.toplevel, byFile, rels, library);
      u.classes.add(p.snd);
    }
    for (Unit u : units) u.classes.sort(Comparator.comparingInt((JCClassDecl d) -> d.pos).thenComparing(d -> d.sym.flatname.toString()));
    units.sort(Comparator.comparing(u -> u.rel));
  }

  Unit unit(JCCompilationUnit top, Map<JavaFileObject, Unit> byFile, Map<Path, String> rels, boolean library) throws IOException {
    Unit u = byFile.get(top.sourcefile);
    if (u != null) return u;
    u = new Unit();
    u.front = this;
    u.file = Paths.get(top.sourcefile.toUri()).toAbsolutePath().normalize();
    u.rel = rels.get(u.file);
    u.text = Files.readString(u.file);
    u.library = library;
    u.ends = top.endPositions;
    u.scanComments();
    byFile.put(top.sourcefile, u);
    units.add(u);
    return u;
  }
}
