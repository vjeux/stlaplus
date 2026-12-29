import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * `%` and `\div` with divisors that only the state knows, beside Java's TLC. A division by 0 ends the program if the code does it, so many divisors here are 0 or below 0 at times, and often a condition stands in front: the value of a function that has no such argument, the head of an empty sequence, a field that only some
 * records have. Numbers are small, so that the code makes a table of all results, or large, up to the ends of what TLC can hold, and both modules round in their own way. All states with their values (`-dump`), the errors and their places have to be the same.
 *
 * `java tests/spec/Divides.java DIR SEED COUNT tla2tools.jar PROGRAM...`. A PROGRAM is the path of sTLA+, or `java:` and a class path with `InJava`, followed by `:LIBRARY`; `-Doptions="..."` are more options for it. The last line says how many specifications divided by 0 or less, how many came to the end, and how many ended in another
 * way: if one of the first two is 0, the test says nothing about it.
 */
public class Divides {
  static Random r;
  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }

  static final String[] FAR = {"2147483647", "(0 - 2147483647)", "1000000007", "65536", "46341", "(0 - 46341)"};
  /** A number, from the state or not. */
  static String num(int d) {
    if (d == 0) return one("n", "m", "k", "n", "m", "" + n(9), n(9) == 0 ? one(FAR) : n(4) == 0 ? "(0 - 3)" : "7");
    switch (n(9)) {
      case 0: return "(" + num(d - 1) + " + " + num(d - 1) + ")";
      case 1: return "(" + num(d - 1) + " - " + num(d - 1) + ")";
      case 2: return "((" + num(d - 1) + " % 50) * " + n(300) + ")";
      case 3: return "(0 - " + num(d - 1) + ")";
      case 4: return "(IF " + cond(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")";
      case 5: return "f[" + arg() + "]";
      case 6: return divide(d - 1);
      case 7: return n(4) == 0 ? "Gcd(" + num(0) + ", " + num(0) + ")" : "Gcd(1 + (n % 700), 1 + (m % 90))";
      default: return num(0);
    }
  }
  static String arg() { return one("1", "2", "3", "1 + (n % 3)", "1 + (m % 3)"); }
  /** A divisor, and what has to stand in front so that it is one, or null. */
  static String[] by(int d) {
    switch (n(12)) {
      case 0: return new String[] {"n", "n > 0"};
      case 1: return new String[] {"m", one("m # 0", "m > 0", "~(m < 1)")};
      case 2: return new String[] {"q[1]", one("Len(q) > 0", "q # <<>>")};
      case 3: return new String[] {"Head(q)", "Len(q) > 0"};
      case 4: return new String[] {"s.d", "s.k = 1"};
      case 5: return new String[] {"g[2]", "2 \\in DOMAIN g"};
      case 6: return new String[] {"f[" + arg() + "]", null};
      case 7: return new String[] {"(n + " + (1 + n(900)) + ")", null};
      case 8: return new String[] {"(1 + (m % " + (2 + n(700)) + "))", null};
      case 9: return new String[] {"(k * k + 1)", null};
      case 10: { String e = num(0); return new String[] {e, e + " > 0"}; }
      default: return new String[] {num(d), null};
    }
  }
  static String divide(int d) {
    String[] b = by(d);
    String e = "(" + num(d) + one(" % ", " \\div ", " % ") + b[0] + ")";
    if (b[1] == null || n(14) == 0) return e;
    switch (n(4)) {
      case 0: return "(IF " + b[1] + " THEN " + e + " ELSE " + n(3) + ")";
      case 1: return "(CASE " + b[1] + " -> " + e + " [] OTHER -> " + n(3) + ")";
      case 2: return "(IF " + b[1] + " /\\ " + e + " > 2 THEN 1 ELSE 0)";
      default: return "Cardinality({z \\in 1.." + one("3", "9", "300") + " : " + b[1] + " /\\ (z + " + num(0) + ") % " + b[0] + " = 0})";
    }
  }
  static String cond(int d) {
    String[] b = by(0);
    String t = "(" + num(0) + " % " + b[0] + " = " + n(3) + ")";
    switch (n(6)) {
      case 0: return b[1] == null ? t : "(" + b[1] + " /\\ " + t + ")";
      case 1: return b[1] == null ? t : "(" + b[1] + " => " + t + ")";
      case 2: return b[1] == null ? t : "(~(" + b[1] + ") \\/ " + t + ")";
      case 3: return "(\\A z \\in 2.." + one("5", "n", "(m + 2)") + " : k % z # " + n(2) + ")";
      case 4: return b[1] == null ? "(\\E z \\in 1..4 : (z + n) % " + b[0] + " = 1)" : "(\\E z \\in 1..4 : " + b[1] + " /\\ (z + n) % " + b[0] + " = 1)";
      default: return "(" + num(d) + one(" < ", " = ", " # ", " >= ") + num(0) + ")";
    }
  }
  /** What is not a number of 32 bits is an error in TLC, and most runs would end with it. */
  static String near(String e) { return n(12) == 0 ? e : "((" + e + ") % " + (1 + n(3) * 500 + n(40)) + ")"; }

  static void write(Path d, int no) throws Exception {
    StringBuilder s = new StringBuilder("---- MODULE V" + no + " ----\nEXTENDS " + (n(4) == 0 ? "Naturals" : "Integers") + ", FiniteSets, Sequences\nVARIABLES i, n, m, k, f, q, s, g\nRECURSIVE Gcd(_, _)\nGcd(x, y) == IF y = 0 THEN x ELSE Gcd(y, x % y)\n");
    int upto = 40 + n(260), wide = one("5", "40", "3000").equals("5") ? 5 : n(2) == 0 ? 40 : 3000;
    s.append("Init == i = 0 /\\ n = " + n(9) + " /\\ m = " + n(5) + " /\\ k = " + n(3) + " /\\ f = [x \\in 1..3 |-> x + " + n(40) + "] /\\ q = <<>> /\\ s = [k |-> 0] /\\ g = <<4>>\n");
    s.append("Next ==\n  /\\ i < " + upto + "\n  /\\ i' = i + 1\n");
    s.append("  /\\ n' = " + one("n + 1", "(n * 7 + 3) % " + wide, "(n * 31 + i) % " + wide, "((i * 13) % " + wide + ") - 2", near(num(1))) + "\n");
    s.append("  /\\ m' = " + one("(m + 5) % " + wide, "(i * 17) % " + wide, near(num(2)), near(divide(1))) + "\n");
    s.append("  /\\ k' = " + near(n(3) == 0 ? num(2) : divide(2)) + "\n");
    s.append("  /\\ f' = " + one("f", "[f EXCEPT ![1 + (i % 3)] = " + near(num(1)) + "]", "[x \\in 1..3 |-> 1 + ((x + i) % " + wide + ")]", "[f EXCEPT ![2] = 1 + ((@ + i) % 90)]") + "\n");
    s.append("  /\\ q' = " + one("IF Len(q) = 3 THEN <<>> ELSE Append(q, 1 + ((i * 7) % " + wide + "))", "IF i % 4 = 0 THEN <<>> ELSE <<1 + (i % " + wide + ")>>", "q") + "\n");
    s.append("  /\\ s' = " + one("IF i % 3 = 0 THEN [k |-> 0] ELSE [k |-> 1, d |-> 1 + ((i * 11) % " + wide + ")]", "s") + "\n");
    s.append("  /\\ g' = " + one("IF i % 5 = 0 THEN <<4>> ELSE <<4, 1 + (i % " + wide + ")>>", "g") + "\n");
    if (n(3) == 0) s.append("  /\\ " + cond(1) + "\n");
    boolean inv = n(3) == 0;
    if (inv) s.append("Inv == " + cond(1) + " \\/ i < " + upto + "\n");
    Files.writeString(d.resolve("V" + no + ".tla"), s + "====\n");
    Files.writeString(d.resolve("V" + no + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (inv ? "INVARIANT Inv\n" : ""));
  }

  static String run(List<String> c, Path d) throws Exception {
    Path o = Files.createTempFile("divides", ".txt");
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
      String m = "V" + i;
      f.add(x.submit(() -> {
        String[] out = new String[a.length - 3];
        for (int j = 0; j < out.length; j++) {
          Path md = Files.createTempDirectory("divides");
          List<String> c = new ArrayList<>(), more = System.getProperty("options") == null ? List.of() : List.of(System.getProperty("options").split(" "));
          if (j == 0) c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss64m", "-cp", a[3], "tlc2.TLC")); // a quantifier over a long interval can fill the stack that Java has by default
          else if (a[3 + j].startsWith("java:")) {
            String p = a[3 + j].substring(5);
            int cut = p.lastIndexOf(':');
            c.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-XX:ErrorFile=" + md + "/crash", "-cp", p.substring(0, cut)));
            c.addAll(more);
            c.addAll(List.of("InJava", p.substring(cut + 1)));
          } else {
            c.addAll(List.of(a[3 + j], "-Xmx1g"));
            c.addAll(more);
            c.add("tlc2.TLC");
          }
          c.addAll(List.of("-metadir", md.toString(), "-workers", "1", "-noTE", "-nowarning", "-fp", "1", "-seed", "1", "-dump", md.resolve("states").toString(), m));
          out[j] = run(c, d);
          Path all = md.resolve("states.dump");
          out[j] += Files.exists(all) ? Files.readString(all, StandardCharsets.ISO_8859_1) : "no file with the states\n";
          try (var w = Files.walk(md)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
        return out;
      }));
    }
    int bad = 0, late = 0, zero = 0, through = 0, others = 0;
    for (int i = 0; i < count; i++) {
      String[] o = f.get(i).get();
      if (o[0].startsWith("LATE")) { late++; continue; }
      if (o[0].contains("should be a positive number") || o[0].contains("division by zero") || o[0].contains("Division by zero")) zero++;
      else if (o[0].startsWith("exit 0")) through++;
      else others++;
      for (int j = 1; j < o.length; j++) if (!o[j].equals(o[0])) {
        bad++;
        String[] p = o[0].split("\n"), q = o[j].split("\n");
        int k = 0;
        while (k < p.length && k < q.length && p[k].equals(q[k])) k++;
        System.out.println("DIFFERENT: V" + i + ", " + a[3 + j].replaceAll(".*/", "") + ", line " + k + "\n    " + (k < q.length ? q[k] : "(end)") + "\n  and not\n    " + (k < p.length ? p[k] : "(end)"));
        break;
      }
    }
    x.shutdown();
    System.out.println(count + " specifications, " + bad + " different, " + late + " late; " + zero + " divided by 0 or less, " + through + " came to the end, " + others + " ended in another way");
    if (bad > 0) System.exit(1);
  }
}
