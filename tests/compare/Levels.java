import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Hashtable;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import tla2sany.drivers.SANY;
import tla2sany.drivers.SanySettings;
import tla2sany.explorer.ExploreNode;
import tla2sany.explorer.ExplorerVisitor;
import tla2sany.modanalyzer.SpecObj;
import tla2sany.output.LogLevel;
import tla2sany.output.SimpleSanyOutput;
import tla2sany.semantic.AnyDefNode;
import tla2sany.semantic.Errors;
import tla2sany.semantic.FormalParamNode;
import tla2sany.semantic.LevelNode;
import tla2sany.semantic.ModuleNode;
import tla2sany.semantic.OpDefNode;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * Prints one line for each module below some directories: SANY's exit code, how many nodes it has, and a number made from all that SANY has found out about their levels: the level, the parameters, the
 * constraints, the Leibniz parameters. SANY itself only prints the errors that follow from that, so `Compare.java` does not notice if something is missing. Run it with TLC's classes and with those of
 * `overlay/`, and compare the two outputs:
 *
 *   java -Xss64m [-Dlib=DIR] -cp CLASSES:tla2tools.jar Levels.java DIR...
 *
 * `lib`: where modules are that are not beside the one that needs them.
 *
 * sTLA+ finds out the levels without the rest, and the rest only if somebody asks for it (`Quick`). With `-Dask=level`, only the levels are asked for. With `-Dask=again`, the module is checked once more first: that is the second round for its RECURSIVE definitions. With `-Dask=NUMBER`, one of the other questions comes first, a random one to a random node, then all levels, then everything: whoever asks for
 * something that isn't there yet has to get it. `-Dthreads=N`: so many threads ask at the same time before that, if there was no error: else TLC itself has nodes that nobody has checked, and says something else from run to run.
 */
public class Levels {
  public static void main(String[] args) throws Exception {
    PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream());
    System.setOut(none);
    System.setErr(none);
    ToolIO.out = ToolIO.err = none;
    int modules = 0;
    long nodes = 0;
    for (String dir : args) {
      List<Path> files;
      try (var all = Files.walk(Path.of(dir))) { files = all.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
      for (Path file : files) {
        String name = file.getFileName().toString().replace(".tla", ""), here = file.getParent().toString(), end;
        long sum = 7;
        int n = 0;
        ToolIO.setUserDir(here);
        try {
          SpecObj spec = new SpecObj(name, new SimpleFilenameToStream(new String[] {here, System.getProperty("lib", here)}));
          end = "" + SANY.parse(spec, name, new SimpleSanyOutput(none, LogLevel.ERROR), SanySettings.defaultSettings()).code();
          ModuleNode root = spec.getExternalModuleTable() == null ? null : spec.getExternalModuleTable().getRootModule();
          if (root != null) {
            if (THREADS > 0 && end.equals("0")) sum = sum * 31 + together(root, name.hashCode());
            Hashtable<Integer, ExploreNode> graph = new Hashtable<>();
            root.walkGraph(graph, ExplorerVisitor.NoopVisitor);
            List<Integer> ids = List.copyOf(new TreeSet<>(graph.keySet()));
            if ("again".equals(ASK)) { Errors x = new Errors(); sum = sum * 31 + (root.levelCheck(x) + "" + x).hashCode(); }
            else if (ASK != null && !ASK.equals("level")) sum = sum * 31 + first(graph, ids, Integer.parseInt(ASK) % 17).hashCode();
            if (ASK != null && !ASK.equals("level") && !ASK.equals("again")) { Random r = new Random(Integer.parseInt(ASK) * 1000003L + name.hashCode()); for (int k = 0; k < 40; k++) sum = sum * 31 + question(graph.get(ids.get(r.nextInt(ids.size()))), r.nextInt(17), r).hashCode(); }
            // Names last: nobody has looked at a parameter that isn't used, so a question to it makes SANY's own check run, and everybody behind it would be asked too late.
            if (ASK != null) for (int k = 0; k < 2; k++) for (int id : ids) if ((graph.get(id) instanceof FormalParamNode || graph.get(id) instanceof tla2sany.semantic.OpDeclNode) == (k == 1)) sum = sum * 1000003 + level(graph.get(id)).hashCode();
            if (!"level".equals(ASK)) for (int id : ids) sum = sum * 1000003 + levels(graph.get(id)).hashCode();
            n = ids.size();
          }
        } catch (Throwable e) {
          end = e.getClass().getName();
        }
        out.println(name + " " + end + ", " + n + " nodes: " + Long.toHexString(sum));
        modules++;
        nodes += n;
      }
    }
    out.println(modules + " modules, " + nodes + " nodes");
    System.exit(0);
  }

  static final String ASK = System.getProperty("ask"), OF = System.getProperty("of");
  static String level(ExploreNode n) { try { return n instanceof LevelNode ? "" + ((LevelNode) n).getLevel() : ""; } catch (RuntimeException e) { return e.getClass().getName(); } }
  static final int THREADS = Integer.getInteger("threads", 0);
  /** So many threads go through the definitions at the same time, each in another order, and ask each node for its level and some for more. What one of them hears doesn't depend on the others. */
  static long together(ModuleNode root, int seed) throws InterruptedException {
    OpDefNode[] l = root.getOpDefs(); long[] sum = new long[THREADS]; Thread[] t = new Thread[THREADS]; java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
    for (int i = 0; i < THREADS; i++) { int me = i; t[i] = new Thread(null, () -> { Random r = new Random(seed + me); try { go.await(); } catch (InterruptedException e) { return; } for (int k = 0; k < l.length; k++) sum[me] = sum[me] * 31 + through(l[(k * (me % 2 == 0 ? 1 : l.length - 1) + me * 7) % l.length].getBody(), r); }, "asks-" + i, 1L << 28); t[i].start(); }
    go.countDown(); long all = 0; for (int i = 0; i < THREADS; i++) { t[i].join(); all = all * 31 + sum[i]; } return all;
  }
  /** One thread at a time asks for the names of a LET: TLC makes that list with the first question and gives it out before it is full. */
  static long through(tla2sany.semantic.SemanticNode n, Random r) {
    if (!(n instanceof LevelNode)) return 1; long s = level(n).hashCode(); if (r.nextInt(50) == 0) s = s * 31 + question(n, r.nextInt(17), r).hashCode();
    if (n instanceof tla2sany.semantic.OpApplNode) { for (var x : ((tla2sany.semantic.OpApplNode) n).getArgs()) s = s * 31 + through(x, r); for (var x : ((tla2sany.semantic.OpApplNode) n).getBdedQuantBounds()) s = s * 31 + through(x, r); } else if (n instanceof tla2sany.semantic.LetInNode) { s = s * 31 + through(((tla2sany.semantic.LetInNode) n).getBody(), r); OpDefNode[] l; synchronized (n) { l = ((tla2sany.semantic.LetInNode) n).getLets(); } for (OpDefNode d : l) s = s * 31 + through(d.getBody(), r); }
    return s;
  }
  /** The first question of all: to the last definition that has parameters, and for 13 and 14 to the last one that has an operator as a parameter. Each kind of question has to work if nobody has asked anything before. */
  static String first(Hashtable<Integer, ExploreNode> graph, List<Integer> ids, int k) {
    if (OF != null) { for (int i = ids.size() - 1; i >= 0; i--) if (graph.get(ids.get(i)).getClass().getSimpleName().equals(OF)) return question(graph.get(ids.get(i)), k, new Random(k)); return ""; }
    for (int i = ids.size() - 1; i >= 0; i--) {
      ExploreNode e = graph.get(ids.get(i)); if (!(e instanceof OpDefNode) || ((OpDefNode) e).getParams() == null) continue; OpDefNode d = (OpDefNode) e; FormalParamNode[] p = d.getParams();
      if (k != 13 && k != 14) { if (p.length > 0) return question(e, k, new Random(k)); continue; }
      for (int m = 0; m < p.length; m++) if (p[m].getArity() > 0) { StringBuilder b = new StringBuilder(); try { for (int j = 0; j < p.length; j++) b.append(k == 13 ? "" + d.getMinMaxLevel(m, 0) : "" + d.getOpLevelCond(m, j, 0)).append(' '); } catch (RuntimeException x) { b.append(x.getClass().getName()); } return b.toString(); }
    }
    return "";
  }
  /** One of the questions that anybody can ask. Two of them give what is inside, so their elements are printed in an order of their own. */
  static String question(ExploreNode e, int k, Random r) {
    try {
      if (!(e instanceof LevelNode)) return ""; LevelNode n = (LevelNode) e; AnyDefNode d = e instanceof AnyDefNode ? (AnyDefNode) e : null; FormalParamNode[] p = d == null ? null : d.getParams(); int i = p == null || p.length == 0 ? -1 : r.nextInt(p.length);
      switch (k) {
        case 0: return "" + n.getLevelParams(); case 1: return "" + n.getAllParams(); case 2: return "" + n.getNonLeibnizParams(); case 3: return "" + n.getLevelConstraints(); case 4: return "" + n.getArgLevelConstraints(); case 5: return "" + n.getArgLevelParams(); case 6: return n.defaultLevelDataToString();
        case 7: return i < 0 ? "" : "" + d.getMaxLevel(i); case 8: return i < 0 ? "" : "" + d.getWeight(i); case 9: return d == null ? "" : java.util.Arrays.toString(d.getIsLeibnizArg()); case 10: return d == null ? "" : "" + d.getIsLeibniz();
        case 11: return e instanceof OpDefNode ? java.util.Arrays.toString(((OpDefNode) e).getArgMaxLevels()) : ""; case 12: return e instanceof OpDefNode ? java.util.Arrays.toString(((OpDefNode) e).getArgWeights()) : "";
        case 13: return i < 0 || p[i].getArity() == 0 ? "" : "" + d.getMinMaxLevel(i, 0); case 14: return i < 0 || p[i].getArity() == 0 ? "" : "" + d.getOpLevelCond(i, r.nextInt(p.length), 0);
        case 15: return n.levelDataToString(); default: { Errors x = new Errors(); return n instanceof ModuleNode ? "" + ((ModuleNode) n).isConstant(x) + x : ""; }
      }
    } catch (RuntimeException x) { return x.getClass().getName(); }
  }
  static String levels(ExploreNode n) {
    try { return n.levelDataToString(); } catch (RuntimeException e) { return e.getClass().getName(); }
  }
}
