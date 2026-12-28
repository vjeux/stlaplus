import java.io.OutputStream;
import java.io.PrintStream;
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
import tla2sany.semantic.ModuleNode;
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
            Hashtable<Integer, ExploreNode> graph = new Hashtable<>();
            root.walkGraph(graph, ExplorerVisitor.NoopVisitor);
            for (int id : new TreeSet<>(graph.keySet())) { sum = sum * 1000003 + levels(graph.get(id)).hashCode(); n++; }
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

  static String levels(ExploreNode n) {
    try { return n.levelDataToString(); } catch (RuntimeException e) { return e.getClass().getName(); }
  }
}
