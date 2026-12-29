import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Quantifiers, filters and CHOOSE over many members beside Java's TLC, where the code has a loop and not a copy for each member. TLC takes the members in their order, the last name slowest, and stops at the first one that decides. So these specifications have an error or a print behind a member that decides, in front of it, or at that member:
 * whoever looks at the members in another order prints something else or fails where TLC doesn't. Whoever only goes on for too long doesn't show here: at an error or a print the code asks, and TLC gives the right answer. In actions each member makes a next state of its own. The sets are lists, intervals with ends from the state, functions, tuples, subsets, filters, or parts of a variable, some of them empty at times.
 *
 * `java tests/spec/Loops.java DIR SEED COUNT tla2tools.jar PROGRAM...`. A PROGRAM is the path of sTLA+, or `java:` and a class path with `InJava`, followed by `:LIBRARY`. With `-Doptions="-Dstla.compile.way=3 -Dstla.compile.first=0"` there are loops wherever there can be one, also for small sets, from the first state on. Compared are what TLC
 * prints and all states in their order (`-dump`). The last line says how many specifications failed, printed, or had an invariant that doesn't hold: if one of these is 0, the test says nothing about it.
 */
public class Loops {
  static Random r;
  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }
  static int names;

  /** A set, and what a member of it is: a number, a function 1..2 -> numbers, a set of numbers, or a record. */
  static String[] set(boolean large) {
    int m = large ? 20 + n(50) : 1 + n(9);
    switch (n(large ? 7 : 17)) {
      case 0: return new String[] {"1.." + m, "n"};
      case 1: return new String[] {"0..(" + (m / 2) + " + (v % " + (1 + n(m)) + "))", "n"};
      case 2: return new String[] {"(1.." + m + ") \\ {" + (1 + n(m)) + "}", "n"};
      case 3: return new String[] {"{" + (3 + n(5)) + ", 1, " + (8 + n(9)) + ", 2, " + (20 + n(9)) + "}", "n"};
      case 4: return new String[] {"[1..2 -> 0.." + (large ? 3 + n(4) : 1 + n(2)) + "]", "f"};
      case 5: return new String[] {"(1.." + (1 + n(large ? 8 : 3)) + ") \\X (0.." + n(5) + ")", "f"};
      case 6: return new String[] {"{e \\in 1.." + m + " : e % " + (2 + n(3)) + " # " + n(2) + "}", "n"};
      case 7: return new String[] {"SUBSET (1.." + (1 + n(4)) + ")", "s"};
      case 8: return new String[] {"s", "n"};
      case 9: return new String[] {"DOMAIN f", "n"};
      case 10: return new String[] {"[a : 0..2, b : 1.." + (1 + n(3)) + "]", "r"};
      case 11: return new String[] {"s \\cup {" + n(9) + "}", "n"};
      case 12: return new String[] {"{x \\in s : x # " + n(4) + "}", "n"};
      case 13: return new String[] {"SUBSET s", "s"};
      case 14: case 15: return new String[] {"t", "s"};
      case 16: return new String[] {"s", "n"};
      default: return new String[] {"(v - 2)..(v + " + n(3) + ")", "n"};
    }
  }
  /** A number from a member. */
  static String num(String x, String kind) {
    switch (kind) {
      case "f": return one(x + "[1]", x + "[2]", "(" + x + "[1] + " + x + "[2])");
      case "s": return one("Cardinality(" + x + ")", "(IF 1 \\in " + x + " THEN 1 ELSE 0)", "(IF 2 \\in " + x + " THEN 3 ELSE v)");
      case "r": return one(x + ".a", "(" + x + ".a * " + x + ".b)", x + ".b");
      default: return one(x, x, "(" + x + " % 3)", "(" + x + " + v)", "f[1 + (" + x + " % 3)]");
    }
  }
  /** A condition on some members. Some of them fail, print or divide by 0 for a few members. */
  static String test(List<String[]> m) {
    List<String> l = new ArrayList<>();
    for (String[] x : m) l.add(num(x[0], x[1]));
    Collections.shuffle(l, r);
    String a = l.get(0), b = l.get(l.size() - 1), s = String.join(" + ", l), t = one(s + " # " + n(30), s + " < " + (2 + n(60)), "(" + s + ") % " + (2 + n(9)) + " # " + n(2), s + " # v + " + n(20), a + " # " + b + " \\/ v > " + n(4), a + " * " + b + " # " + (1 + n(40)) + " + v", s + " > " + n(6));
    if (n(3) == 0) t = "~(" + t + ")";
    switch (n(12)) {
      case 0: return "(" + t + " /\\ 12 \\div (" + a + " - " + n(9) + ") # 99)";
      case 1: return "(" + t + " \\/ 12 \\div (" + b + " - " + n(9) + ") # 99)";
      case 2: return "((" + s + " = " + n(12) + " => PrintT(<<" + a + ", " + b + ", v>>)) /\\ " + t + ")";
      case 3: return "((" + s + " = " + n(12) + " => Assert(FALSE, <<" + a + ", v>>)) /\\ " + t + ")";
      case 4: return "(IF " + a + " = " + n(9) + " THEN f[" + b + "] = 1 ELSE " + t + ")";
      case 5: return "(" + a + " \\in s \\/ " + t + ")";
      default: return "(" + t + ")";
    }
  }
  /** A quantifier over one to three names, with another one in it at times. `m`: names from outside. */
  static String quantifier(int deep, List<String[]> m, boolean large) {
    StringBuilder b = new StringBuilder(one("\\A ", "\\E "));
    List<String[]> in = new ArrayList<>(m);
    int k = 1 + n(3), sets = 0; // one large set and small ones, or TLC takes minutes
    for (int i = 0; i < k; i++) {
      String[] s = set(large && sets++ < 1);
      int same = n(3) == 0 && !large ? 2 : 1;
      StringBuilder x = new StringBuilder();
      for (int j = 0; j < same; j++) { String y = "x" + names++; x.append(j > 0 ? ", " : "").append(y); in.add(new String[] {y, s[1]}); }
      b.append(i > 0 ? ", " : "").append(x).append(" \\in ").append(s[0].replace("x \\in", "z \\in").replace("x #", "z #"));
    }
    String body = deep > 0 && n(2) == 0 ? (n(2) == 0 ? test(in) + one(" /\\ ", " \\/ ") : "") + quantifier(deep - 1, in, false) : test(in);
    return "(" + b + " : " + body + ")";
  }
  static String filter(String set) { return "{y \\in " + set + " : " + test(List.<String[]>of(new String[] {"y", "n"})) + "}"; }
  /** A number that comes from a loop. */
  static String value(boolean large) {
    String[] s = set(large);
    String x = "x" + names++, set = s[0].replace("x \\in", "z \\in").replace("x #", "z #"), t = test(List.<String[]>of(new String[] {x, s[1]}));
    switch (n(6)) {
      case 0: return "Cardinality({" + x + " \\in " + set + " : " + t + "})";
      case 1: return "(IF \\E " + x + " \\in " + set + " : " + t + " THEN " + num("(CHOOSE " + x + " \\in " + set + " : " + t + ")", s[1]) + " ELSE 0)";
      case 2: return "Cardinality({" + num(x, s[1]) + " : " + x + " \\in {" + x + "a \\in " + set + " : " + t.replace(x, x + "a") + "}})";
      case 3: return "Cardinality({" + x + " \\in " + set + " : " + quantifier(0, List.<String[]>of(new String[] {x, s[1]}), false) + "})";
      case 4: return "(CHOOSE " + x + "b \\in 0..60 : " + x + "b = 60 \\/ " + quantifier(0, List.<String[]>of(new String[] {x + "b", "n"}), false) + ")";
      default: return "(IF " + quantifier(1, List.of(), large) + " THEN 1 ELSE 0)";
    }
  }

  static void write(Path d, int no) throws Exception {
    names = 0;
    boolean large = n(3) == 0;
    StringBuilder s = new StringBuilder("---- MODULE L" + no + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES v, a, s, f, t\n");
    s.append("Init == v = 0 /\\ a = 0 /\\ s = {1, 3} /\\ f = <<2, 0, 1>> /\\ t = {{1}, {2, 3}}\n");
    int upto = 3 + n(8);
    s.append("Next ==\n  /\\ v < " + upto + "\n  /\\ v' = v + 1\n");
    switch (n(6)) {
      case 0: s.append("  /\\ a' = IF " + quantifier(1, List.of(), large) + " THEN 1 ELSE 0\n"); break;
      case 1: s.append("  /\\ " + quantifier(1, List.of(), large) + "\n  /\\ a' = v\n"); break;
      case 2: { String[] m = set(false); s.append("  /\\ \\E y \\in " + m[0].replace("x \\in", "z \\in").replace("x #", "z #") + " : " + test(List.<String[]>of(new String[] {"y", m[1]})) + " /\\ " + quantifier(0, List.<String[]>of(new String[] {"y", m[1]}), large) + " /\\ a' = " + num("y", m[1]) + "\n"); break; }
      case 3: s.append("  /\\ (\\/ " + quantifier(0, List.of(), large) + " /\\ a' = 1\n      \\/ ~" + quantifier(0, List.of(), false) + " /\\ a' = 2)\n"); break;
      default: s.append("  /\\ a' = " + value(large) + "\n");
    }
    s.append("  /\\ s' = " + one("s", "{(x + v) % 6 : x \\in s}", "s \\cup {v % 7}", "IF v % 3 = 0 THEN {} ELSE {v % 5, 2}", "{x \\in 0..6 : (x + v) % 3 = 0}", "{y \\in 0..6 : (y + v) % 5 < 3}", filter("s \\cup {v % 7, (v * 3) % 7}"), filter("s \\cup {v % 7, 5}")) + "\n");
    s.append("  /\\ t' = " + one("t", "{{v % 3}, {1, v % 4}, s}", "t \\cup {{v % 5}}", "{y \\in t : v % 3 \\notin y} \\cup {{v % 4}}") + "\n");
    s.append("  /\\ f' = " + one("f", "[f EXCEPT ![1 + (v % 3)] = (@ + v) % 5]", "[i \\in 1..3 |-> (i + v) % 4]") + "\n");
    boolean inv = n(2) == 0;
    if (inv) s.append("Inv == " + (n(3) == 0 ? value(large) + " < 50" : quantifier(1, List.of(), large) + (n(2) == 0 ? " \\/ v < " + upto : "")) + "\n");
    Files.writeString(d.resolve("L" + no + ".tla"), s + "====\n");
    Files.writeString(d.resolve("L" + no + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (inv ? "INVARIANT Inv\n" : ""));
  }

  static String run(List<String> c, Path d) throws Exception {
    Path o = Files.createTempFile("loops", ".txt");
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start();
    boolean end = p.waitFor(20, TimeUnit.SECONDS);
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
      String m = "L" + i;
      f.add(x.submit(() -> {
        String[] out = new String[a.length - 3];
        for (int j = 0; j < out.length; j++) {
          Path md = Files.createTempDirectory("loops"), all = md.resolve("states.dump");
          List<String> c = new ArrayList<>(), more = System.getProperty("options") == null ? List.of() : List.of(System.getProperty("options").split(" "));
          if (j == 0) c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss64m", "-cp", a[3], "tlc2.TLC"));
          else if (a[3 + j].startsWith("java:")) {
            String p = a[3 + j].substring(5);
            int cut = p.lastIndexOf(':');
            c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss64m", "-cp", p.substring(0, cut)));
            c.addAll(more);
            c.addAll(List.of("InJava", p.substring(cut + 1)));
          } else {
            c.addAll(List.of(a[3 + j], "-Xmx1g", "-Xss64m")); // the same stack for both, or one of them fails where the other one gets through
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
    int bad = 0, late = 0, slow = 0, deep = 0, through = 0, prints = 0, fails = 0, not = 0, wrong = 0;
    for (int i = 0; i < count; i++) {
      String[] o = f.get(i).get();
      if (o[0].startsWith("LATE")) { late++; continue; }
      // A \A in an action takes a piece of Java's stack for each binding, and sTLA+ has more room. So TLC says nothing about these.
      if (o[0].contains("StackOverflowError")) { deep++; continue; }
      if (o[0].startsWith("exit 0")) through++; else if (o[0].startsWith("exit 150")) not++; else if (o[0].startsWith("exit 12")) wrong++; else fails++;
      if (o[0].contains("\n<<")) prints++;
      for (int j = 1; j < o.length; j++) if (o[j].startsWith("LATE")) { slow++; System.out.println("SLOW: L" + i + ", " + a[3 + j].replaceAll(".*/", "")); } else if (!o[j].equals(o[0])) {
        bad++;
        String[] p = o[0].split("\n"), q = o[j].split("\n");
        int k = 0;
        while (k < p.length && k < q.length && p[k].equals(q[k])) k++;
        System.out.println("DIFFERENT: L" + i + ", " + a[3 + j].replaceAll(".*/", "") + ", line " + k + "\n    " + (k < q.length ? q[k] : "(end)") + "\n  and not\n    " + (k < p.length ? p[k] : "(end)"));
        break;
      }
    }
    x.shutdown();
    System.out.println(count + " specifications, " + bad + " different, " + late + " late in TLC, " + slow + " only here, " + deep + " with Java's stack full; " + through + " came to the end, " + fails + " failed, " + wrong + " had an invariant that doesn't hold, " + prints + " printed something, " + not + " can't be read");
    if (bad > 0) System.exit(1);
  }
}
