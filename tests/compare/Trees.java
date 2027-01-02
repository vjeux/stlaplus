import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import tla2sany.drivers.SANY;
import tla2sany.drivers.SanySettings;
import tla2sany.modanalyzer.ModulePointer;
import tla2sany.modanalyzer.ModuleRelatives;
import tla2sany.modanalyzer.ParseUnit;
import tla2sany.modanalyzer.SpecObj;
import tla2sany.output.LogLevel;
import tla2sany.output.SimpleSanyOutput;
import tla2sany.parser.SyntaxTreeNode;
import tla2sany.st.TreeNode;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * Prints one line for each module below some directories: SANY's exit code, how many nodes the syntax trees of all its files have, and a number made from everything that a node says: kind, image, place,
 * level, parent, comments, level of proof, and what is below it. Then what each module extends, instantiates and has inside. SANY itself prints next to nothing of this. Run it with TLC's classes and with
 * those of `overlay/`, and compare the two outputs:
 *
 *   java -Xss256m [-Dlib=DIR] [-Dpcal=true] -cp CLASSES:tla2tools.jar Trees.java DIR...
 *
 * `-Dfirst=deep|place|text|comments|some`: another question comes before, see `before`. The numbers have to be the same.
 *
 * `lib`: where modules are that are not beside the one that needs them. `pcal`: also what `pcal.Validator` finds out and prints about each file. Add `-XX:-OmitStackTraceInFastThrow` for that: without it Java
 * leaves out the text of an exception that comes often.
 */
public class Trees {
  static long nodes, sum;
  /** What is asked before everything else: some nodes only make the ones below them when somebody wants to see them, and then it mustn't matter which question comes first. */
  static final String first = System.getProperty("first");

  /** `deep`: each node for its heirs, from the last one to the first and from the bottom up. `place`, `text`, `comments`: this question for each node that is there already. `some`: some nodes for their heirs, and those for theirs once more, others for nothing. */
  static void before(SyntaxTreeNode n) {
    int k = nodes % 3 == 0 ? 1 : 0; nodes++;
    switch (first) {
      case "place": n.getLocation(); n.getLevel(); n.getParent(); break;
      case "text": n.getHumanReadableImage(); break;
      case "comments": n.getAttachedComments(); break;
      case "some": if (k == 1) { n.zero(); n.getHeirs(); } break;
      case "deep": break;
      default: throw new IllegalArgumentException(first);
    }
    TreeNode[] l = first.equals("some") && k == 0 && nodes % 2 == 0 ? new TreeNode[0] : n.heirs();
    for (int i = l.length - 1; i >= 0; i--) before((SyntaxTreeNode) l[i]);
    if (first.equals("deep")) { n.getParent(); n.one(); }
  }


  public static void main(String[] args) throws Exception {
    PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream());
    System.setOut(none);
    System.setErr(none);
    ToolIO.out = ToolIO.err = none;
    int modules = 0;
    long all = 0;
    for (String dir : args) {
      List<Path> files;
      try (var l = Files.walk(Path.of(dir))) { files = l.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
      for (Path file : files) {
        String name = file.getFileName().toString().replace(".tla", ""), here = file.getParent().toString(), end;
        nodes = 0;
        sum = 7;
        StringBuilder more = new StringBuilder();
        ToolIO.setUserDir(here);
        SpecObj spec = new SpecObj(name, new SimpleFilenameToStream(new String[] {here, System.getProperty("lib", here)}));
        try { end = "" + SANY.parse(spec, name, new SimpleSanyOutput(none, LogLevel.ERROR), SanySettings.defaultSettings()).code(); } catch (Throwable e) { end = e.getClass().getName(); }
        for (String unit : new TreeSet<>(spec.parseUnitContext.keySet())) {
          ParseUnit u = spec.parseUnitContext.get(unit);
          if (u.getParseTree() == null) continue;
          if (first != null) { long had = nodes; nodes = 0; before((SyntaxTreeNode) u.getParseTree()); nodes = had; }
          look((SyntaxTreeNode) u.getParseTree());
          add(((SyntaxTreeNode) u.getParseTree()).getHumanReadableImage().hashCode());
          ModulePointer m = (ModulePointer) of(ParseUnit.class, u, "rootModule");
          if (m != null) modules(m, more.append(' ').append(unit));
          if (Boolean.getBoolean("pcal") && u.getNis() != null) {
            ByteArrayOutputStream said = new ByteArrayOutputStream();
            ToolIO.out = ToolIO.err = new PrintStream(said, true);
            try (var in = Files.newInputStream(u.getNis().sourceFile().toPath())) { more.append(' ').append(new TreeSet<>(pcal.Validator.validate(u, in))); } catch (Throwable e) { more.append(' ').append(e); }
            ToolIO.out = ToolIO.err = none;
            if (said.size() > 0) more.append(" said ").append(said.toString().trim().replace('\n', ' '));
          }
        }
        out.println(name + " " + end + ", " + nodes + " nodes: " + Long.toHexString(sum) + more);
        modules++;
        all += nodes;
      }
    }
    out.println(modules + " modules, " + all + " nodes");
    System.exit(0);
  }

  static void add(long n) { sum = sum * 1000003 + n; }

  static void look(SyntaxTreeNode n) {
    nodes++;
    add(n.getKind());
    add(String.valueOf(n.getUS()).hashCode());
    add(String.valueOf(n.originalImage).hashCode());
    add(n.getLocation().toString().hashCode());
    add(n.getLevel());
    add(n.getProofLevel());
    add(Arrays.hashCode(n.getPreComments()));
    add(Arrays.hashCode(n.getAttachedComments()));
    add(n.local() ? 1 : 0);
    TreeNode up = n.getParent();
    if (up == null) add(1); else { add(up.getKind()); add(up.getLocation().toString().hashCode()); boolean mine = false; for (TreeNode h : up.heirs()) mine |= h == n; add(mine ? 3 : 4); }
    TreeNode[] zero = n.zero(), one = n.one(), heirs = n.heirs(), again = n.getHeirs();
    add(zero == null ? -1 : zero.length);
    add(one == null ? -1 : one.length);
    add(heirs.length);
    int k = 0;
    if (zero != null) for (TreeNode h : zero) { if (heirs[k] != h || again[k] != h) add(5); k++; }
    if (one != null) for (TreeNode h : one) { if (heirs[k] != h || again[k] != h) add(6); k++; }
    if (k != heirs.length || k != again.length) add(8);
    for (TreeNode h : heirs) look((SyntaxTreeNode) h);
  }

  static void modules(ModulePointer m, StringBuilder b) throws Exception {
    ModuleRelatives r = m.getRelatives();
    b.append('(').append(of(ModuleRelatives.class, r, "directlyExtendedModuleNames")).append(of(ModuleRelatives.class, r, "directlyInstantiatedModuleNames"));
    for (Object i : (List<?>) of(ModuleRelatives.class, r, "directInnerModules")) modules((ModulePointer) i, b);
    b.append(')');
  }

  static Object of(Class<?> c, Object o, String field) throws Exception { Field f = c.getDeclaredField(field); f.setAccessible(true); return f.get(o); }
}
