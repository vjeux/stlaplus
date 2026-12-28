import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Expected DIR: for each module below DIR, the error of the parser with all lists of tokens that it says it had expected there, as numbers. SANY only prints how long the longest one is, so a parser that collects other lists is mostly not noticed. Run it with the classes of TLC and with those of `overlay/`, and compare:
 *
 * <pre>
 * java -Xss16m -cp tla2tools.jar Expected.java DIR &gt; a; java -Xss16m -cp CLASSES:tla2tools.jar Expected.java DIR &gt; b; cmp a b
 * </pre>
 */
public class Expected {
  public static void main(String[] a) throws Exception {
    List<Path> l; try (var s = Files.walk(Path.of(a[0]))) { l = s.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
    PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream()); int errors = 0; long lists = 0;
    for (Path f : l) {
      String r = "none"; System.setOut(none); util.ToolIO.out = util.ToolIO.err = none;
      try { new tla2sany.parser.TLAplusParser(new FileInputStream(f.toFile()), "UTF-8").CompilationUnit(); }
      catch (tla2sany.parser.ParseException e) { errors++; StringBuilder b = new StringBuilder("" + e.currentToken); if (e.expectedTokenSequences != null) for (int[] x : e.expectedTokenSequences) { b.append(' ').append(Arrays.toString(x)); lists++; } r = b.toString(); }
      catch (Throwable e) { r = "" + e; }
      finally { System.setOut(out); }
      out.println(l.indexOf(f) + " " + f.getFileName() + " " + r.replace('\n', ' '));
    }
    out.println(l.size() + " modules, " + errors + " with an error, " + lists + " lists");
  }
}
