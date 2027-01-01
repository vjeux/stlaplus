import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Hashtable;
import java.util.List;
import java.util.TreeSet;
import tla2sany.drivers.SANY;
import tla2sany.drivers.SanySettings;
import tla2sany.explorer.ExploreNode;
import tla2sany.explorer.ExplorerVisitor;
import tla2sany.modanalyzer.SpecObj;
import tla2sany.output.LogLevel;
import tla2sany.output.SimpleSanyOutput;
import tla2sany.semantic.*;
import util.InternTable;
import util.SimpleFilenameToStream;
import util.ToolIO;
import util.UniqueString;

/**
 * Prints one line for each module below some directories, or for one module: SANY's exit code and what it prints, how many strings and how many nodes there are right after it, and numbers made from all strings in the order in which they came, from the records of each module, and from everything that each node of the semantic graph says: its class, number, kind, place, level,
 * operator, value, and which nodes are its parts, in which order. Run it with TLC's classes and with those of `overlay/`, and compare the two outputs:
 *
 *   java -Xss256m [-Dlib=DIR] [-Dthreads=N] [-Dfirst=children] -cp CLASSES:tla2tools.jar Semantic.java DIR...
 *
 * `first=children`: all questions for the parts of a node come through `getChildren`, as from the debugger and from `walkChildren`, before anybody else has asked. Else `walkGraph` is the first one, and nobody sees what `getChildren` would have said.
 *
 * Some strings get their number the first time that SANY does something at all, so a few modules should have a process of their own. `lib`: where modules are that are not beside the one that needs them. `threads`: so many threads go through the graph at the same time before it is compared, each from another side: some nodes only make their parts when somebody asks.
 */
public class Semantic {
  public static void main(String[] args) throws Exception {
    PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream());
    System.setOut(none);
    System.setErr(none);
    int modules = 0, threads = Integer.getInteger("threads", 0);
    long nodes = 0;
    Field last = field(SemanticNode.class, "uid"), table = field(InternTable.class, "table");
    for (String dir : args) {
      List<Path> files;
      try (var all = Files.walk(Path.of(dir))) { files = all.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
      for (Path file : files) {
        String name = file.getFileName().toString().replace(".tla", ""), here = file.getParent().toString(), end;
        java.io.ByteArrayOutputStream said = new java.io.ByteArrayOutputStream();
        PrintStream to = new PrintStream(said, true);
        ToolIO.out = ToolIO.err = to;
        ToolIO.setUserDir(here);
        // All modules have one table of strings, so only those count that are new in this one.
        int first = ((java.util.concurrent.atomic.AtomicInteger) last.get(null)).get(), had = names(table).length, strings = 0, all = 0, n = 0;
        long words = 7, sum = 7, records = 7;
        try {
          SpecObj spec = new SpecObj(name, new SimpleFilenameToStream(new String[] {here, System.getProperty("lib", here)}));
          end = "" + SANY.parse(spec, name, new SimpleSanyOutput(to, LogLevel.INFO), SanySettings.defaultSettings()).code();
          all = ((java.util.concurrent.atomic.AtomicInteger) last.get(null)).get() - first;
          UniqueString[] l = names(table);
          for (int i = had; i < l.length; i++) { words = words * 1000003 + l[i].toString().hashCode(); strings++; }
          ExternalModuleTable t = spec.getExternalModuleTable();
          ModuleNode root = t == null ? null : t.getRootModule();
          if (root != null) {
            if (threads > 0) at(root, threads);
            if ("children".equals(System.getProperty("first"))) for (ModuleNode m : t.getModuleNodes()) for (OpDefNode d : m.getOpDefs()) sum = sum * 1000003 + children(d.getBody(), first);
            for (ModuleNode m : t.getModuleNodes()) for (OpApplNode r : m.getRecords()) records = records * 1000003 + r.getUid() - first;
            Hashtable<Integer, ExploreNode> graph = new Hashtable<>();
            root.walkGraph(graph, ExplorerVisitor.NoopVisitor);
            for (ModuleNode m : t.getModuleNodes()) m.walkGraph(graph, ExplorerVisitor.NoopVisitor);
            for (int id : new TreeSet<>(graph.keySet())) { sum = sum * 1000003 + text(graph.get(id), first).hashCode(); n++; }
          }
        } catch (Throwable e) {
          end = e.getClass().getName();
        }
        out.println(name + " " + end + ", " + strings + " strings " + Long.toHexString(words) + ", " + all + " nodes, " + n + " in the graph " + Long.toHexString(sum) + ", records " + Long.toHexString(records) + ", said " + Integer.toHexString(said.toString().replaceAll("Parsing file \\S*/", "").replaceAll("\\(jar:\\S*\\)|/tmp/\\S*", "").hashCode()));
        modules++;
        nodes += n;
      }
    }
    out.println(modules + " modules, " + nodes + " nodes");
    System.exit(0);
  }

  /** All strings, in the order in which they came. */
  static UniqueString[] names(Field table) throws Exception {
    UniqueString[] l = (UniqueString[]) table.get(UniqueString.internTbl), order = new UniqueString[l.length + 1];
    int n = 0;
    for (UniqueString u : l) if (u != null) { order[u.getTok() - 1] = u; n++; }
    return java.util.Arrays.copyOf(order, n);
  }

  static Field field(Class<?> c, String name) throws Exception { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; }

  /** Several threads go through all bodies at once, one from the front, the next one from behind. */
  static void at(ModuleNode root, int threads) throws Exception {
    OpDefNode[] l = root.getOpDefs();
    Thread[] t = new Thread[threads];
    for (int k = 0; k < threads; k++) { int me = k; t[k] = new Thread(null, () -> { for (int i = 0; i < l.length; i++) walk(l[me % 2 == 0 ? i : l.length - 1 - i].getBody(), me % 3); }, "t" + k, 256L << 20); t[k].start(); }
    for (Thread x : t) x.join();
  }
  /** A number made from the parts of a node, their parts and so on, as `getChildren` says them. */
  static long children(SemanticNode n, int first) {
    if (n == null) return 1;
    long sum = 3 + n.getKind() + (n.getUid() < first ? 0 : n.getUid() - first);
    SemanticNode[] c = n.getChildren();
    if (c != null) for (SemanticNode x : c) sum = sum * 1000003 + children(x, first);
    return sum;
  }
  static void walk(SemanticNode n, int from) {
    if (!(n instanceof OpApplNode)) return;
    ExprOrOpArgNode[] l = ((OpApplNode) n).getArgs();
    for (int i = 0; i < l.length; i++) walk(l[from == 0 ? i : l.length - 1 - i], from);
  }

  static String text(ExploreNode e, int first) {
    StringBuilder b = new StringBuilder(e.getClass().getName());
    SemanticNode n = (SemanticNode) e;
    b.append(' ').append(n.getUid() < first ? "before" : n.getUid() - first).append(' ').append(n.getKind()).append(' ').append(n.getLocation()).append(' ').append(n.getTreeNode() == null ? "" : n.getTreeNode().getKind() + " " + n.getTreeNode().getImage() + " " + n.getTreeNode().heirs().length);
    // Some of SANY's own operators have no syntax tree.
    try { b.append(n.getPreCommentsAsString()); } catch (NullPointerException x) { b.append(" no comments"); }
    if (n instanceof LevelNode) try { b.append(' ').append(n.levelDataToString()); } catch (RuntimeException x) { b.append(x.getClass().getName()); }
    if (n instanceof NumeralNode) b.append(' ').append(((NumeralNode) n).val()).append(' ').append(((NumeralNode) n).bigVal()).append(' ').append(n);
    if (n instanceof StringNode) b.append(' ').append(((StringNode) n).getRep());
    if (n instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) n;
      b.append(' ').append(a.getOperator().getName()).append(' ').append(a.getOperator().getUid() < first ? "before" : a.getOperator().getUid() - first);
      for (ExprOrOpArgNode x : a.getArgs()) b.append(' ').append(x == null ? "null" : x.getUid() - first);
      b.append(" ranges"); for (ExprNode x : a.getBdedQuantBounds()) b.append(' ').append(x == null ? "null" : x.getUid() - first);
      b.append(' ').append(a.getUnbdedQuantSymbols() == null).append(a.getBdedQuantSymbolLists() == null).append(a.isBdedQuantATuple() == null).append(a.subExpressionOf == null);
    }
    // SANY doesn't come as far as that for a module with an error in it.
    SemanticNode[] c = null;
    try { c = n.getChildren(); } catch (NullPointerException x) { b.append(" no children"); }
    if (c != null) for (SemanticNode x : c) b.append(' ').append(x == null ? "null" : x.getUid() < first ? "before" : x.getUid() - first);
    return b.toString();
  }
}
