import com.sun.source.tree.*;
import com.sun.source.util.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.tools.*;

/**
 * SANY finds out the levels first, and everything else about them when somebody asks for it (`tla2sany.semantic.Quick`). The getters see to that (`whole`). But the fields behind them aren't private,
 * and who reads one of these by himself finds nothing in it. So this looks for all methods in the sources that do, and prints those that neither call `whole` or `LevelNode.settle` nor belong to SANY's
 * own check. TLC itself has one such place, where it says why an invariant isn't one:
 *
 *   java LevelFields.java OVERLAY TLC
 *
 * The last line has to begin with 0. `level` isn't among the fields: many classes have one of that name, and nobody reads that of a node without `getLevel`. `levelCorrect` is true until SANY's own check
 * finds an error. OVERLAY: `overlay` and `spec` of this repository, with a comma. TLC: the directories with TLC's own sources, with a comma; a class counts only once, and the one in OVERLAY is the one that counts.
 */
public class LevelFields {
  static final Set<String> FIELDS = Set.of("levelParams", "allParams", "nonLeibnizParams", "levelConstraints", "argLevelConstraints", "argLevelParams", "maxLevels", "weights", "minMaxLevel", "opLevelCond", "isLeibnizArg", "isLeibniz", "argMaxLevels", "argWeights");
  /** SANY's own check itself, what it calls, and what makes a node: for an operator of TLA+ that is all that there is to say. */
  static final Set<String> KNOWN = Set.of("levelCheck", "levelCheckSubnodes", "<init>", "setBuiltInLevel", "few", "few1", "own", "stays");

  public static void main(String[] a) throws Exception {
    Map<String, Path> all = new TreeMap<>();
    for (String dirs : a) for (String d : dirs.split(",")) try (Stream<Path> s = Files.walk(Path.of(d))) { s.filter(p -> p.toString().endsWith(".java")).sorted().forEach(p -> { String q = p.toString().replace('\\', '/'); int i = Math.max(q.lastIndexOf("/tla2sany/"), Math.max(q.lastIndexOf("/tlc2/"), Math.max(q.lastIndexOf("/pcal/"), q.lastIndexOf("/util/")))); all.putIfAbsent(i < 0 ? q : q.substring(i + 1), p); }); }
    JavaCompiler c = ToolProvider.getSystemJavaCompiler(); StandardJavaFileManager m = c.getStandardFileManager(null, null, null); int[] n = {0, 0, 0};
    JavacTask t = (JavacTask) c.getTask(null, m, x -> { }, List.of("-proc:none"), null, m.getJavaFileObjectsFromPaths(all.values()));
    for (CompilationUnitTree u : t.parse()) {
      if (u.getSourceFile().getName().endsWith("Quick.java")) continue;
      String file = u.getSourceFile().getName().replace('\\', '/'), name = file.substring(file.lastIndexOf('/') + 1); boolean inside = file.contains("/tla2sany/semantic/"); SourcePositions pos = Trees.instance(t).getSourcePositions();
      new TreeScanner<Void, Void>() {
        String method = "(field)"; boolean asks; final List<String> found = new ArrayList<>();
        @Override public Void visitMethod(MethodTree x, Void v) {
          String before = method; boolean b = asks; method = x.getName().toString(); asks = x.getBody() != null && (x.getBody().toString().contains("whole()") || x.getBody().toString().contains("LevelNode.settle()")); int from = found.size(); super.visitMethod(x, v); n[0]++;
          if (!(asks || inside && KNOWN.contains(method))) for (int i = from; i < found.size(); i++) { System.out.println(name + " " + method + " " + found.get(i)); n[1]++; }
          method = before; asks = b; return null;
        }
        void see(String f, Tree x) { if (FIELDS.contains(f)) { found.add("reads " + f + " in line " + u.getLineMap().getLineNumber(pos.getStartPosition(u, x)) + ": " + (x.toString().length() > 90 ? x.toString().substring(0, 90) : x)); n[2]++; } }
        @Override public Void visitMemberSelect(MemberSelectTree x, Void v) { see(x.getIdentifier().toString(), x); return super.visitMemberSelect(x, v); }
        @Override public Void visitIdentifier(IdentifierTree x, Void v) { if (inside) see(x.getName().toString(), x); return null; }
        @Override public Void visitMethodInvocation(MethodInvocationTree x, Void v) { scan(x.getArguments(), v); if (x.getMethodSelect() instanceof MemberSelectTree) scan(((MemberSelectTree) x.getMethodSelect()).getExpression(), v); return null; }
      }.scan(u, null);
    }
    System.out.println(n[1] + " places that nobody knows; " + n[2] + " uses of these fields in " + n[0] + " methods of " + all.size() + " classes");
  }
}
