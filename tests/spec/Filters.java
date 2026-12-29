import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * Initial states from filters over filters beside Java's TLC, and next states from the same sets. TLC tests the innermost condition first, and what lies further out only sees the members that are left: so an outer condition can fail for a member that isn't there any more, or print something. The filters are constants, written in place, in a
 * definition with an argument, or in a LET, and some of them have been listed by TLC before. The sets below come in order or in the order in which they were written.
 *
 * `java tests/spec/Filters.java DIR SEED COUNT tla2tools.jar PROGRAM...`. A PROGRAM is the path of sTLA+, or `java:` and a class path with `InJava`, followed by `:LIBRARY`; `-Doptions="..."` are more options for it: `-Dstla.compile.first=0` for code from the first initial state on. Compared are what TLC prints and all states in their order (`-dump`). The last line says how many specifications had many
 * initial states, and how many failed: if one of these is 0, the test says nothing about it.
 */
public class Filters {
  static Random r;
  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }
  static String kind;

  /** A set that TLC doesn't list, and what a member is. */
  static String below() {
    switch (n(12)) {
      case 0: kind = "rec"; return "[a : 1.." + (4 + n(6)) + ", b : " + one("0..5", "{3, 1, 2, 5}") + ", c : 1..3]";
      case 1: kind = "tuple"; return "(" + one("1..6", "{2, 5, 1}") + " \\X (0..5) \\X (1.." + (2 + n(6)) + "))";
      case 2: kind = "set"; return "(SUBSET (1.." + (4 + n(4)) + "))";
      case 3: kind = "set"; return "(SUBSET {4, 1, 3, 2, 6})";
      case 4: kind = "set"; return "((SUBSET {1, 2, 3}) \\cup (SUBSET {2, 3, 4}))";
      case 5: kind = "fcn"; return "[1..3 -> {3, 1, 0, 2}]";
      case 6: kind = "fcn"; return "[{2, 3, 1} -> 0..4]";
      case 7: kind = "fcn"; return "(UNION {[1..3 -> 0..k] : k \\in {1, 3}})";
      case 8: kind = "int"; return "(0.." + (100 + n(400)) + ")";
      default: kind = "fcn"; return "[1.." + (3 + n(2)) + " -> 0.." + (2 + n(3)) + "]";
    }
  }
  /** Something about a member. */
  static String about(String x) { return "(" + plain(x) + ")"; }
  static String plain(String x) {
    if (kind.equals("rec")) return one(x + ".a > " + n(4), x + ".b # " + n(5), x + ".a + " + x + ".b < " + (4 + n(6)), x + ".c = 1 \\/ " + x + ".b > 1", x + ".a = v \\/ " + x + ".b < 4");
    if (kind.equals("set")) return one("1 \\in " + x, x + " # {}", "Cardinality(" + x + ") < " + (2 + n(4)), "3 \\notin " + x, "v \\in " + x, x + " \\cap {1, 2} # {}");
    if (kind.equals("int")) return one(x + " % " + (2 + n(4)) + " # 0", x + " > " + n(50), x + " # " + n(99), x + " < " + (60 + n(300)) + " + v");
    String i = one("1", "2", "3"), j = one("1", "2", "3");
    return one(x + "[" + i + "] > 0", x + "[" + i + "] # " + x + "[" + j + "]", x + "[1] + " + x + "[2] < " + (2 + n(5)), x + "[" + i + "] < 3", "\\A i \\in 1..3 : " + x + "[i] < 4 \\/ i = 2", x + "[" + i + "] = v \\/ " + x + "[" + j + "] > 0");
  }
  /** A condition that only holds or doesn't fail behind another one. */
  static String[] pair(String x, String y) {
    if (kind.equals("rec")) return new String[] {x + ".b > 0", "12 \\div " + y + ".b > 2"};
    if (kind.equals("set")) return new String[] {x + " # {}", "(CHOOSE m \\in " + y + " : TRUE) < 4"};
    if (kind.equals("int")) return new String[] {x + " > 0", "1000 \\div " + y + " > 4"};
    return new String[] {x + "[2] > 0", "12 \\div " + y + "[2] > 3"};
  }
  static String constant(String e) { return e.replace("+ v", "+ 1").replace("= v ", "= 1 ").replace("v \\in", "1 \\in"); }

  static void write(Path d, int no) throws Exception {
    StringBuilder s = new StringBuilder("---- MODULE F" + no + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES v, x, y\n");
    String b = below();
    int deep = 1 + n(4);
    String[] test = new String[deep];
    for (int i = 0; i < deep; i++) test[i] = about("f" + i) + (n(4) == 0 ? one(" /\\ ", " \\/ ") + about("f" + i) : "");
    if (deep > 1 && n(2) == 0) { int i = n(deep - 1), j = i + 1 + n(deep - 1 - i); String[] p = pair("f" + i, "f" + j); boolean turn = n(6) == 0; test[turn ? j : i] = p[0].replace("f" + i, "f" + (turn ? j : i)); test[turn ? i : j] = p[1].replace("f" + j, "f" + (turn ? i : j)); }
    if (n(8) == 0) { int i = n(deep); test[i] += " /\\ PrintT(<<" + i + ", f" + i + ">>)"; }
    if (n(8) == 0) { int i = n(deep); test[i] += " /\\ Assert(" + about("f" + i) + ", \"no\")"; }
    String set = b, names = "";
    int written = n(3) == 0 ? n(deep + 1) : 0; // how many of the outer ones stand in place
    for (int i = 0; i < deep; i++) {
      String t = i < deep - written ? constant(test[i]) : test[i], f = "{f" + i + " \\in " + set + " : " + t + "}";
      if (i >= deep - written) set = f;
      else if (n(6) == 0) { s.append("K" + i + "(k) == {f" + i + " \\in " + set + " : k \\/ (" + t + ")}\n"); set = "K" + i + "(FALSE)"; }
      else if (n(6) == 0) { s.append("K" + i + " == LET k == 1 IN {f" + i + " \\in " + set + " : (" + t + ") /\\ k = 1}\n"); set = "K" + i; }
      else { s.append("K" + i + " == " + f + "\n"); set = "K" + i; names += set + " "; }
    }
    String[] k = names.isEmpty() ? new String[0] : names.trim().split(" ");
    if (k.length > 0 && n(4) == 0) s.append("ASSUME " + one("Cardinality(" + k[n(k.length)] + ") < 99999", k[n(k.length)] + " # {{{}}}", "\\A m \\in " + k[n(k.length)] + " : m = m") + "\n");
    String first = one("v = 1", "v \\in 0..2", "v \\in {2, 1}");
    if (k.length > 0 && n(5) == 0) first += " /\\ " + one("Cardinality(" + k[n(k.length)] + ") < 99999", "(v = 1 => " + k[n(k.length)] + " # {{{}}})");
    s.append("Init == " + first + " /\\ x \\in " + set + " /\\ y " + (n(4) == 0 && deep < 3 ? "\\in " + set : n(3) == 0 ? "\\in 1..2" : "= 0") + (n(4) == 0 ? " /\\ " + about("x") : "") + "\n");
    s.append("Next == v < 2 /\\ v' = v + 1 /\\ " + (n(3) == 0 ? "x' \\in " + set : "x' = x") + " /\\ y' = 0\n====\n");
    Files.writeString(d.resolve("F" + no + ".tla"), s);
    Files.writeString(d.resolve("F" + no + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
  }

  static String run(List<String> c, Path d) throws Exception {
    Path o = Files.createTempFile("filters", ".txt");
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start();
    boolean end = p.waitFor(60, TimeUnit.SECONDS);
    if (!end) p.destroyForcibly().waitFor();
    String s = Files.readString(o, StandardCharsets.ISO_8859_1);
    Files.delete(o);
    StringBuilder b = new StringBuilder(end ? "exit " + p.exitValue() + "\n" : "LATE\n");
    for (String l : s.split("\n")) if (!l.matches("(TLC2 Version|Running |Parsing file|Semantic|Linting|Starting|Finished in|Progress|sTLA|  calculated|  Estimates|  because two).*")) b.append(l.replaceAll("20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d", "TIME")).append('\n');
    return b.toString();
  }

  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]);
    Files.createDirectories(d);
    int seed = Integer.parseInt(a[1]), count = Integer.parseInt(a[2]);
    for (int i = 0; i < count; i++) { r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L); write(d, i); }
    String java = ProcessHandle.current().info().command().get();
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8));
    List<Future<String[]>> f = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      String m = "F" + i;
      f.add(x.submit(() -> {
        String[] out = new String[a.length - 3];
        for (int j = 0; j < out.length; j++) {
          Path md = Files.createTempDirectory("filters"), all = md.resolve("states.dump");
          List<String> c = new ArrayList<>(), more = System.getProperty("options") == null ? List.of() : List.of(System.getProperty("options").split(" "));
          if (j == 0) c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss64m", "-cp", a[3], "tlc2.TLC"));
          else if (a[3 + j].startsWith("java:")) {
            String p = a[3 + j].substring(5);
            int cut = p.lastIndexOf(':');
            c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss64m", "-cp", p.substring(0, cut)));
            c.addAll(more);
            c.addAll(List.of("InJava", p.substring(cut + 1)));
          } else {
            c.addAll(List.of(a[3 + j], "-Xmx1g"));
            c.addAll(more);
            c.add("tlc2.TLC");
          }
          c.addAll(List.of("-metadir", md.toString(), "-workers", "1", "-noTE", "-nowarning", "-fp", "1", "-seed", "1", "-dump", md.resolve("states").toString(), m));
          out[j] = run(c, d) + (Files.exists(all) ? Files.readString(all, StandardCharsets.ISO_8859_1) : "no file with the states\n");
          try (var w = Files.walk(md)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
        return out;
      }));
    }
    int bad = 0, late = 0, many = 0, fails = 0, not = 0;
    for (int i = 0; i < count; i++) {
      String[] o = f.get(i).get();
      if (o[0].startsWith("LATE")) { late++; continue; }
      if (o[0].startsWith("exit 150")) not++; else if (!o[0].startsWith("exit 0")) fails++;
      Matcher m = Pattern.compile("computing initial states: ([\\d,]+)").matcher(o[0]);
      if (m.find() && Integer.parseInt(m.group(1).replace(",", "")) > 30) many++;
      for (int j = 1; j < o.length; j++) if (!o[j].equals(o[0])) {
        bad++;
        String[] p = o[0].split("\n"), q = o[j].split("\n");
        int k = 0;
        while (k < p.length && k < q.length && p[k].equals(q[k])) k++;
        System.out.println("DIFFERENT: F" + i + ", " + a[3 + j].replaceAll(".*/", "") + ", line " + k + "\n    " + (k < q.length ? q[k] : "(end)") + "\n  and not\n    " + (k < p.length ? p[k] : "(end)"));
        break;
      }
    }
    x.shutdown();
    System.out.println(count + " specifications, " + bad + " different, " + late + " late; " + many + " had more than 30 initial states, " + fails + " failed, " + not + " can't be read");
    if (bad > 0) System.exit(1);
  }
}
