import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Constants that somebody goes through several times (`tlc2.value.impl.Again`) beside Java's TLC. Each random specification has filters over sets that TLC doesn't list, some over each other, in a union or with a name from outside, and uses them again and again: in assumptions, in the initial predicate, in actions and in invariants.
 * Some uses make TLC list the constant, others don't, and that shows in the number of states. Some conditions print, fail, warn or draw by chance, for some of the members or for all. Everything that TLC prints has to be the same, and all states in their order (`-dump`).
 *
 * `java tests/spec/Uses.java DIR SEED COUNT tla2tools.jar PROGRAM...`. A PROGRAM is the path of sTLA+, or `java:` and a class path with `InJava`, followed by `:LIBRARY`. The last line says how many of the specifications printed something, failed, and warned: if one of these is 0, the test says nothing about it.
 */
public class Uses {
  static Random r;
  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }

  /** A set that TLC keeps as it was written, and what its members are. */
  static String[] below(List<String[]> had) {
    int k = n(12);
    if ((k == 0 || k > 8) && !had.isEmpty()) return had.get(n(had.size()));
    if (k == 1) return new String[] {"SUBSET {" + one("1, 2, 3", "3, 1, 2", "2, 1") + "}", "set"};
    if (k == 2) return new String[] {"{" + one("2, 1", "1, 2") + "} \\X (1.." + (1 + n(3)) + ")", "pair"};
    if (k == 3) return new String[] {"[b : {2, 1}, a : 1..2]", "rec"};
    if (k == 4) return new String[] {"((SUBSET {1, 2}) \\cup (SUBSET {2, 3}))", "set"};
    if (k == 5) return new String[] {"((SUBSET {2, 1, 3}) \\ {{1}, {3, 2}})", "set"};
    if (k == 6) return new String[] {"[{\"b\", \"a\"} -> {3, 1}]", "strings"};
    if (k == 7) return new String[] {"[1..2 -> SUBSET {2, 1}]", "sets"};
    return new String[] {"[1..2 -> 1.." + (1 + n(3)) + "]", "pair"};
  }
  /** Something about a member. */
  static String about(String x, String kind) {
    switch (kind) {
      case "set": return one("Cardinality(" + x + ") < " + (1 + n(4)), "1 \\in " + x, "2 \\notin " + x, x + " # {}", x + " \\subseteq {1, 2}");
      case "rec": return one(x + ".a = 1", x + ".b > 1", x + ".a + " + x + ".b = 3");
      case "strings": return one(x + "[\"a\"] = 3", x + "[\"b\"] > 1", x + "[\"a\"] # " + x + "[\"b\"]");
      case "sets": return one("1 \\in " + x + "[1]", x + "[1] = " + x + "[2]", "Cardinality(" + x + "[2]) = 1");
      default: return one(x + "[1] = 1", x + "[1] + " + x + "[2] = 3", x + "[2] > 1", x + "[1] =< " + x + "[2]");
    }
  }
  /** A condition; now and then one that somebody notices. */
  static String test(String x, String kind) {
    String p = about(x, kind);
    switch (n(18)) {
      case 0: return "PrintT(" + x + ") /\\ " + p;
      case 1: return p + " /\\ PrintT(<<\"in\", " + x + ">>)";
      case 2: return "(" + p + " => 1 \\div N0 = 1)";
      case 3: return "(IF " + p + " THEN Assert(FALSE, \"no\") ELSE TRUE)";
      case 4: return "[a |-> 1] = [[a |-> 1] EXCEPT !.c = 2] /\\ " + p;
      case 5: return "ToString(" + x + ") # \"x\" /\\ " + p;
      case 6: return "RandomElement({1}) = 1 /\\ " + p;
      case 7: return "TLCGet(\"level\") >= 0 /\\ " + p;
      case 8: return "TLCSet(1, 1) /\\ " + p;
      case 9: return p + " /\\ TRUE \\in {" + about(x, kind) + ", TRUE}";
      case 10: return p + " /\\ U = {3, 1}";
      case 11: return "(\\E q \\in SUBSET {1, 2} : " + p + " /\\ q # {1})";
      default: return n(2) == 0 ? p : p + " \\/ " + about(x, kind);
    }
  }
  static String filter(List<String[]> had, String x) { String[] b = below(had); kind = b[1]; return "{" + x + " \\in " + b[0] + " : " + test(x, kind) + "}"; }
  static String kind;

  /** Something that goes through the constant k, or lists it. */
  static String use(String k, String kind) {
    switch (n(16)) {
      case 13: return "{h \\in [1..2 -> " + k + "] : h[1] = h[2]} # {99}";
      case 14: return "\\A h \\in " + k + " \\X " + k + " : h[1] = h[2] \\/ TRUE";
      case 15: return "Cardinality([a : " + k + ", b : " + k + "]) # 99";
      case 0: return k + " # {}";
      case 1: return "Cardinality(" + k + ") < 99";
      case 2: return "\\A m \\in " + k + " : " + about("m", kind) + " \\/ TRUE";
      case 3: return "\\E m \\in " + k + " : " + about("m", kind) + " \\/ TRUE";
      case 4: return "\\A m \\in " + k + " : PrintT(m)";
      case 5: return "(" + k + " = {} \\/ (CHOOSE m \\in " + k + " : TRUE) \\in " + k + ")";
      case 6: return "{m \\in " + k + " : " + about("m", kind) + "} # {99}";
      case 7: return "{<<m, m>> : m \\in " + k + "} # {}";
      case 8: return "PrintT(" + k + ")";
      case 9: return k + " \\subseteq " + k;
      case 10: return "PrintT({<<m, 1>> : m \\in " + k + "})";
      case 11: return "\\E m \\in " + k + " : PrintT(m) /\\ " + about("m", kind);
      default: return "\\A m, o \\in " + k + " : m = o \\/ m # o";
    }
  }

  static void write(Path d, int no) throws Exception {
    List<String[]> had = new ArrayList<>();
    StringBuilder s = new StringBuilder("---- MODULE U" + no + " ----\nEXTENDS Integers, FiniteSets, TLC\nVARIABLES x, y\nN0 == 0\nU == " + one("{1, 3}", "{3, 1}", "{3, 1, 3}") + "\n");
    int k = 1 + n(3);
    for (int i = 0; i < k; i++) {
      String c = "K" + i, x = "f" + i, f = filter(had, x), t = kind;
      if (n(6) == 0) s.append("G" + i + "(z) == {" + x + " \\in " + below(had)[0] + " : z > 0}\n");
      if (n(7) == 0) s.append(c + " == LET z == {2, 1} IN " + f.substring(0, f.length() - 1) + " /\\ 1 \\in z}\n");
      else if (n(8) == 0) s.append(c + " == " + f + " \\cup " + f + "\n");
      else if (n(8) == 0) s.append(c + " == " + f + " \\ {{1}}\n");
      else s.append(c + " == " + f + "\n");
      had.add(new String[] {c, t});
    }
    for (int i = 2 + n(4); i > 0; i--) { String[] c = had.get(n(had.size())); s.append("ASSUME " + use(c[0], c[1]) + "\n"); }
    String[] a = had.get(n(had.size())), b = had.get(n(had.size())), c = had.get(n(had.size()));
    s.append("Init == " + (n(3) > 0 ? "x \\in " + a[0] : "x = 0") + " /\\ y = 0" + (n(3) == 0 ? " /\\ " + use(b[0], b[1]) : "") + "\n");
    s.append("Next == y < 2 /\\ y' = y + 1 /\\ " + one("UNCHANGED x", "x' \\in " + b[0], "\\E m \\in " + b[0] + " : x' = m", "x' = {m \\in " + b[0] + " : " + about("m", b[1]) + "}") + (n(3) == 0 ? " /\\ " + use(c[0], c[1]) : "") + "\n");
    s.append("Inv == " + use(c[0], c[1]) + "\n====\n");
    Files.writeString(d.resolve("U" + no + ".tla"), s);
    Files.writeString(d.resolve("U" + no + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (n(2) == 0 ? "INVARIANT Inv\n" : ""));
  }

  static String run(List<String> c, Path d) throws Exception {
    Path o = Files.createTempFile("uses", ".txt");
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start();
    boolean end = p.waitFor(60, TimeUnit.SECONDS);
    if (!end) p.destroyForcibly().waitFor();
    String s = Files.readString(o, StandardCharsets.ISO_8859_1);
    Files.delete(o);
    StringBuilder b = new StringBuilder(end ? "exit " + p.exitValue() + "\n" : "LATE\n");
    for (String l : s.split("\n")) if (!l.matches("(TLC2 Version|Running |Parsing file|Semantic|Linting|Starting|Finished in|Progress|sTLA|Warning: Please run the Java|\\(Use the -nowarning|  calculated|  Estimates|  because two).*")) b.append(l.replaceAll("20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d", "TIME").replaceAll("Checking temporal.*|Finished checking.*", "")).append('\n');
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
      String m = "U" + i;
      f.add(x.submit(() -> {
        List<String> rest = List.of("-workers", "1", "-noTE", "-fp", "1", "-seed", "1", m);
        String[] out = new String[a.length - 3];
        for (int j = 0; j < out.length; j++) {
          Path md = Files.createTempDirectory("uses");
          List<String> c = new ArrayList<>();
          if (j == 0) c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-cp", a[3], "tlc2.TLC"));
          else if (a[3 + j].startsWith("java:")) {
            String p = a[3 + j].substring(5);
            int cut = p.lastIndexOf(':');
            c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-cp", p.substring(0, cut)));
            if (System.getProperty("options") != null) c.addAll(List.of(System.getProperty("options").split(" ")));
            c.addAll(List.of("InJava", p.substring(cut + 1)));
          } else {
            c.addAll(List.of(a[3 + j], "-XX:+UseSerialGC", "-Xmx1g")); // TLC warns about this collector, and prints its first warning twice
            if (System.getProperty("options") != null) c.addAll(List.of(System.getProperty("options").split(" ")));
            c.add("tlc2.TLC");
          }
          c.addAll(List.of("-metadir", md.toString(), "-dump", md.resolve("states").toString()));
          c.addAll(rest);
          out[j] = run(c, d);
          Path all = md.resolve("states.dump");
          out[j] += Files.exists(all) ? Files.readString(all, StandardCharsets.ISO_8859_1) : "no file with the states\n";
          try (var w = Files.walk(md)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
        return out;
      }));
    }
    int bad = 0, late = 0, prints = 0, fails = 0, warns = 0, states = 0;
    for (int i = 0; i < count; i++) {
      String[] o = f.get(i).get();
      if (o[0].startsWith("LATE")) { late++; continue; }
      if (o[0].contains("\n\"") || o[0].contains("\n<<") || o[0].contains("\n{") || o[0].contains("\n[")) prints++;
      if (o[0].contains("Error:")) fails++;
      if (o[0].contains("Warning:")) warns++;
      if (o[0].contains("states generated")) states++;
      for (int j = 1; j < o.length; j++) if (!o[j].equals(o[0])) {
        bad++;
        String[] p = o[0].split("\n"), q = o[j].split("\n");
        int k = 0;
        while (k < p.length && k < q.length && p[k].equals(q[k])) k++;
        System.out.println("DIFFERENT: U" + i + ", " + a[3 + j].replaceAll(".*/", "") + ", line " + k + "\n    " + (k < p.length ? p[k] : "(end)") + "\n  and not\n    " + (k < q.length ? q[k] : "(end)"));
        break;
      }
    }
    x.shutdown();
    System.out.println(count + " specifications, " + bad + " different, " + late + " late; " + prints + " printed something, " + fails + " failed, " + warns + " warned, " + states + " had states");
    if (bad > 0) System.exit(1);
  }
}
