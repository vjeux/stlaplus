import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import tla2sany.xml.XMLExporter;
import util.ToolIO;

/**
 * Prints one line for each module below some directories: the exit code of SANY's XML exporter and a number made from the XML. It asks for the levels and for the arguments of operators that are
 * Leibniz, after SANY is done. Run it with TLC's classes and with those of `overlay/`, and compare the two outputs:
 *
 *   java -Xss64m [-Dlib=DIR] [-Dmany=N] -cp CLASSES:tla2tools.jar Xml.java DIR...
 *
 * `lib`: where modules are that are not beside the one that needs them. `many`: only every Nth module.
 */
public class Xml {
  public static void main(String[] args) throws Exception {
    PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream());
    System.setErr(none);
    int modules = 0, many = Integer.getInteger("many", 1);
    long size = 0;
    for (String dir : args) {
      List<Path> files;
      try (var all = Files.walk(Path.of(dir))) { files = all.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
      for (int i = 0; i < files.size(); i += many) {
        Path file = files.get(i);
        ByteArrayOutputStream xml = new ByteArrayOutputStream();
        PrintStream to = new PrintStream(xml, false, StandardCharsets.UTF_8);
        System.setOut(to);
        ToolIO.out = to;
        ToolIO.err = none;
        file = file.toAbsolutePath();
        ToolIO.setUserDir(file.getParent().toString());
        String end;
        try { end = "" + XMLExporter.run("-I", file.getParent().toString(), "-I", System.getProperty("lib", file.getParent().toString()), file.toString()); } catch (Throwable e) { end = e.getClass().getName(); }
        to.flush();
        String text = xml.toString(StandardCharsets.UTF_8);
        long sum = 7;
        int leibniz = 0;
        for (String line : text.split("\n")) { if (line.contains("<filename>") && line.contains("/")) continue; if (line.contains("<leibniz")) leibniz++; sum = sum * 1000003 + line.hashCode(); }
        out.println(file.getFileName() + " " + end + ", " + text.length() / 1000 + " thousand characters, " + leibniz + " times Leibniz: " + Long.toHexString(sum));
        modules++;
        size += text.length();
      }
    }
    out.println(modules + " modules, " + size / 1000000 + " million characters");
    System.exit(0);
  }
}
