import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Models that grow, to see that writing code never takes longer than its limits allow: more names in a quantifier, more of them inside of each other, more branches, definitions that use the one before twice, larger sets, functions, records and sequences, more variables and actions. TLC is through with each of them
 * in a moment, because it hardly ever comes to what grows: that stands behind a condition that holds in all states but the last one, and there the first member decides. The compiler doesn't know that and writes code for all of it. So whatever it does without counting it shows here as a run that takes much longer than TLC.
 *
 * `java tests/spec/Grows.java DIR tla2tools.jar PROGRAM [NAME...]`. PROGRAM is the path of sTLA+, or `java:` and a class path with `InJava`, followed by `:LIBRARY`. NAME: only the families with that name. `-Dlimit=N`: seconds that one run may take, 20 without it. `-Djobs=N`: so many at a time, 8 without it. Both programs get the same memory and have to end in the same
 * way, with the same states. A model that takes TLC more than a quarter of that time says nothing. No try to write code may take longer than `-Dtry=N` milliseconds, 5000 without it: when the work is counted, the limit for one is reached after one or two seconds. The last lines have the tries that took longest, and how long they took for each expression that was looked at. `-Doptions="..."` are options for PROGRAM; without them there is code from the first state on.
 */
public class Grows {
  record Model(String name, int n, String text, String cfg) {}
  private static final String[] SETS = {"0..3", "SUBSET s", "[1..2 -> 0..1]", "s", "(s \\X s)", "t", "{y \\in 0..9 : y % 2 = v % 2}", "1..(v + 2)", "[a : 0..1, b : s]"};
  /** A number for a member of each of them. */
  private static final String[] NUMBER = {"%s", "Cardinality(%s)", "%s[1]", "%s", "%s[2]", "Cardinality(%s)", "%s", "%s", "%s.b"};
  private static String names(int n) { return IntStream.rangeClosed(1, n).mapToObj(i -> "x" + i).collect(Collectors.joining(", ")); }
  private static String sum(int n, int set) { return IntStream.rangeClosed(1, n).mapToObj(i -> String.format(NUMBER[set], "x" + i)).collect(Collectors.joining(" + ")); }
  private static String join(int n, String with, IntFunction<String> one) { return IntStream.rangeClosed(1, n).mapToObj(one).collect(Collectors.joining(with)); }
  /** Definitions D0 to Dn, each made from the one before. */
  private static String chain(int n, String args, String first, IntFunction<String> next) { StringBuilder b = new StringBuilder("D0" + args + " == " + first + "\n"); for (int i = 1; i <= n; i++) b.append("D" + i + args + " == " + next.apply(i) + "\n"); return b.toString(); }
  /** `defs`: what stands in front. `e`: a formula. */
  private static Model model(String name, int n, String defs, String e, boolean action) {
    String m = "G" + name + n, guard = "(v < 7 \\/ (" + e + ") \\/ v > 6)";
    String t = "---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES v, a, s, f, t, q, r\nvars == <<v, a, s, f, t, q, r>>\n" + defs
        + "Init == v = 0 /\\ a = 0 /\\ s = {1, 3} /\\ f = <<2, 0, 1>> /\\ t = {{1}, {2, 3}} /\\ q = <<>> /\\ r = [k |-> 1, l |-> {}]\n"
        + "Next == v < 7 /\\ v' = v + 1 /\\ a' = " + (action ? "(IF " + guard + " THEN v ELSE 0)" : "v") + " /\\ s' = s \\cup {v % 5} /\\ f' = [f EXCEPT ![1 + (v % 3)] = (@ + v) % 5] /\\ t' = {{v % 3}, {1, v % 4}, s} /\\ q' = Append(q, v % 3) /\\ r' = [r EXCEPT !.k = v, !.l = s]\n"
        + "Inv == " + (action ? "v < 9" : guard) + "\n====\n";
    return new Model(m, n, t, "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n");
  }
  private static List<Model> all() {
    List<Model> l = new ArrayList<>(); int[] few = {1, 2, 3, 4, 6, 8, 12, 16}, many = {4, 16, 64, 256}, deep = {4, 8, 12, 16, 24, 32};
    for (boolean x : new boolean[] {false, true}) {
      String w = x ? "A" : "I";
      for (int k = 0; k < SETS.length; k++) { int set = k; for (int n : few) {
        String b = names(n) + " \\in " + SETS[k];
        l.add(model("Known" + w + k + "x", n, "", "\\E " + b + " : " + String.format(NUMBER[k], "x" + n) + " >= 0", x));
        l.add(model("Never" + w + k + "x", n, "", "\\A " + b + " : " + String.format(NUMBER[k], "x1") + " >= 0 - v", x));
        l.add(model("Open" + w + k + "x", n, "", "\\E " + b + " : " + sum(n, k) + " + v > 0", x));
        l.add(model("Fails" + w + k + "x", n, "", "\\A " + b + " : 12 \\div (" + sum(n, k) + " + v) >= 0", x));
        if (n <= 12) l.add(model("Inside" + w + k + "x", n, "", join(n, "", i -> (i % 2 == 0 ? "\\A x" : "\\E x") + i + " \\in " + SETS[set] + " : (") + sum(n, k) + " + v > 0" + ")".repeat(n), x));
        if (n <= 12) l.add(model("Both" + w + k + "x", n, "", "(\\A " + b + " : (\\E " + names(n).replace('x', 'y') + " \\in " + SETS[k] + " : " + sum(n, k) + " + " + String.format(NUMBER[k], "y" + n) + " + v > 0))", x));
        if (n <= 6) l.add(model("Chosen" + w + k + "x", n, "", join(n, "", i -> "(CHOOSE x" + i + " \\in " + SETS[set] + " : ") + sum(n, k) + " + v > 0" + IntStream.range(0, n).mapToObj(i -> i == n - 1 ? ") \\in " + SETS[set] : ") \\in " + SETS[set]).collect(Collectors.joining()), x));
        if (n <= 8) l.add(model("Filter" + w + k + "x", n, "", "Cardinality({<<" + names(n) + ">> : " + b + "}) > v", x));
        if (n <= 12) l.add(model("Sieve" + w + k + "x", n, "", join(n, "", i -> "Cardinality({x" + i + " \\in " + SETS[set] + " : ") + sum(n, k) + " + v > 0" + "}) > 0".repeat(n), x));
      } }
      for (int n : deep) {
        l.add(model("Twice" + w + "x", n, chain(n, "", "v", i -> "D" + (i - 1) + " + D" + (i - 1)), "D" + n + " >= 0", x));
        l.add(model("TwiceArg" + w + "x", n, chain(n, "(x)", "x", i -> "D" + (i - 1) + "(x + 1) + D" + (i - 1) + "(x)"), "D" + n + "(v) >= 0", x));
        l.add(model("If" + w + "x", n, chain(n, "", "v", i -> "IF v % " + (i + 1) + " = 1 THEN D" + (i - 1) + " + 1 ELSE D" + (i - 1) + " - 1"), "D" + n + " < 1000", x));
        l.add(model("IfArg" + w + "x", n, chain(n, "(x)", "x", i -> "IF x % " + (i + 1) + " = 1 THEN D" + (i - 1) + "(x + 1) ELSE D" + (i - 1) + "(x - 1)"), "D" + n + "(v) < 1000", x));
        l.add(model("Cond" + w + "x", n, chain(n, "", "v > 3", i -> "(D" + (i - 1) + " /\\ v # " + i + ") \\/ (v = " + i + " /\\ ~D" + (i - 1) + ")"), "D" + n, x));
        l.add(model("Set" + w + "x", n, chain(n, "", "s", i -> "D" + (i - 1) + " \\cup {y + " + i + " : y \\in D" + (i - 1) + "}"), "Cardinality(D" + n + ") > 1", x));
        l.add(model("Sum" + w + "x", n, chain(n, "", "s", i -> "{x + y : x \\in D" + (i - 1) + ", y \\in D" + (i - 1) + "}"), "D" + n + " # {}", x));
        l.add(model("Pair" + w + "x", n, chain(n, "", "v", i -> "<<D" + (i - 1) + ", D" + (i - 1) + ">>"), "D" + n + " # <<>>", x));
        l.add(model("Record" + w + "x", n, chain(n, "", "[k |-> v, l |-> s]", i -> "[k |-> D" + (i - 1) + ", l |-> [k |-> D" + (i - 1) + ", l |-> v]]"), "D" + n + ".k = D" + n + ".l.k", x));
        l.add(model("Merge" + w + "x", n, chain(n, "", "<<v, s, f>>", i -> "IF v % " + (i + 1) + " = 0 THEN <<D" + (i - 1) + ", v, " + i + ">> ELSE <<D" + (i - 1) + ", " + i + ", v>>"), "D" + n + "[2] >= 0", x));
        l.add(model("Let" + w + "x", n, "", "LET D0 == v " + join(n, "", i -> "D" + i + " == D" + (i - 1) + " + D" + (i - 1) + " ") + " IN D" + n + " >= 0", x));
        l.add(model("LetIn" + w + "x", n, "", join(n, "", i -> "(LET z" + i + " == {" + (i == 1 ? "v" : "Cardinality(z" + (i - 1) + ")") + ", " + i + "} IN ") + "z" + n + " # {}" + ")".repeat(n), x));
        l.add(model("Lambda" + w + "x", n, "Twice(F(_), x) == F(F(x))\n" + chain(n, "(x)", "x + 1", i -> "Twice(LAMBDA y : D" + (i - 1) + "(y), x)"), "D" + n + "(v) > 0", x));
        l.add(model("Except" + w + "x", n, "", "[f EXCEPT " + join(n, ", ", i -> "![1 + ((v + " + i + ") % 3)] = @ + f[1 + (" + i + " % 3)]") + "][1] >= 0", x));
        l.add(model("Self" + w + "x", n, "RECURSIVE R(_, _)\nR(x, d) == IF d = 0 THEN x ELSE R(x + 1, d - 1) + R(x, d - 1)\n", "R(v, " + Math.min(n, 16) + ") >= 0", x));
        l.add(model("SelfSet" + w + "x", n, "RECURSIVE R(_)\nR(x) == IF x = {} THEN 0 ELSE LET m == CHOOSE m \\in x : TRUE IN 1 + R(x \\ {m})\n", "R(1.." + n + ") + R(s) > 0", x));
        l.add(model("SelfFcn" + w + "x", n, "", "LET g[x \\in 0.." + n + "] == IF x = 0 THEN v ELSE g[x - 1] + 1 IN g[" + n + "] > 0", x));
      }
      // A value that has the one before twice in it, and what can be done with it: the compiler may not go through all of its parts each time.
      String[] made = {"<<%1$s, %1$s>>", "[k |-> %1$s, l |-> %1$s]", "[y \\in 1..2 |-> %1$s]", "{<<1, %1$s>>, <<2, %1$s>>}", "IF v > 3 THEN <<%1$s, 1>> ELSE <<%1$s, 2>>", "<<%1$s>> \\o <<%1$s>>", "<<IF v > 3 THEN %1$s ELSE 0, %1$s>>"},
          used = {"%1$s = %2$s", "%1$s \\in {%2$s, %1$s}", "Cardinality({%1$s, %2$s}) > 0", "{%1$s} \\cup t # {}", "[f EXCEPT ![1] = %1$s][1] = %2$s", "Len(<<%1$s>> \\o q) > 0", "[y \\in {%1$s} |-> v][%1$s] = v", "\\E y \\in {%1$s, %2$s} : y = %1$s", "(CHOOSE y \\in {%1$s} : TRUE) = %1$s", "<<v, %1$s>> \\in ({v} \\X {%2$s})", "%1$s \\in SUBSET {%2$s}", "UNION {{%1$s}, {%2$s}} # {}", "(IF v = 9 THEN %1$s ELSE %2$s) = %1$s", "(LET z == %1$s IN <<z, z>>) = <<%1$s, %2$s>>", "ToString(%1$s) # \"\""};
      for (int i = 0; i < made.length; i++) for (int j = 0; j < used.length; j++) for (int n : new int[] {4, 10, 16, 24}) { int m = i; l.add(model("Doubled" + w + i + "u" + (char) ('a' + j) + "x", n, chain(n, "", "v", q -> String.format(made[m], "D" + (q - 1))), String.format(used[j], "D" + n, "D" + (n - 1)), x)); }
      for (int n : many) {
        l.add(model("Or" + w + "x", n, "", join(n, " \\/ ", i -> "v = " + (i + 6)), x));
        l.add(model("Plus" + w + "x", n, "", join(n, " + ", i -> "f[1 + ((v + " + i + ") % 3)]") + " >= 0", x));
        l.add(model("Case" + w + "x", n, "", "(CASE " + join(n, " [] ", i -> "v = " + i + " -> f[1 + (" + i + " % 3)]") + " [] OTHER -> v) >= 0", x));
        l.add(model("Tuple" + w + "x", n, "", "<<" + join(n, ", ", i -> "v + " + i) + ">> # <<" + join(n, ", ", i -> "f[1 + (" + i + " % 3)]") + ">>", x));
        l.add(model("Listed" + w + "x", n, "", "Cardinality({" + join(n, ", ", i -> "v + " + i) + "}) > 0", x));
        l.add(model("Lists" + w + "x", n, "", "{{" + join(n, "}, {", i -> "v + " + i + ", " + i) + "}} # {}", x));
        l.add(model("Function" + w + "x", n, "", "[x \\in 1.." + n + " |-> [y \\in 1.." + Math.min(n, 64) + " |-> x + y + v]][1][2] > 0", x));
        l.add(model("Functions" + w + "x", n, "", "(\\E g \\in [1.." + n + " -> 0..1] : g[1] + v > 0)", x));
        l.add(model("Subsets" + w + "x", n, "", "(\\E g \\in SUBSET (1.." + n + ") : Cardinality(g) + v > 0)", x));
        l.add(model("Union" + w + "x", n, "", "UNION {{v, x, x + 1} : x \\in 1.." + n + "} # {}", x));
        l.add(model("Product" + w + "x", n, "", "Cardinality((1.." + n + ") \\X s) > 0", x));
        l.add(model("Seq" + w + "x", n, "", "Len(" + join(n, " \\o ", i -> "<<v, " + i + ">>") + ") > 0", x));
        l.add(model("Range" + w + "x", n, "", "(\\A x \\in 0.." + n + " * 100 : x + v >= 0 /\\ (x # v \\/ x < 10))", x));
      }
    }
    // Many variables and actions, and many names in an action.
    for (int n : new int[] {4, 16, 64, 128}) {
      String v = join(n, ", ", i -> "w" + i), m = "GVarsx" + n;
      l.add(new Model(m, n, "---- MODULE " + m + " ----\nEXTENDS Integers\nVARIABLES " + v + "\nInit == " + join(n, " /\\ ", i -> "w" + i + " = 0") + "\nNext == " + join(n, "\n  \\/ ", i -> "w" + i + " = 0 /\\ " + (i == 1 ? "TRUE" : "w" + (i - 1) + " = 1") + " /\\ w" + i + "' = 1 /\\ UNCHANGED <<" + IntStream.rangeClosed(1, n).filter(j -> j != i).mapToObj(j -> "w" + j).collect(Collectors.joining(", ")) + ">>") + "\nInv == w1 < 2\n====\n", "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"));
    }
    for (int n : new int[] {4, 10, 16, 24}) for (int k = 0; k < 3; k++) {
      String m = "GPut" + k + "x" + n, d = new String[] {"<<%1$s, %1$s>>", "[k |-> %1$s, l |-> %1$s]", "IF v > 3 THEN <<%1$s, 1>> ELSE <<%1$s, 2>>"}[k];
      l.add(new Model(m, n, "---- MODULE " + m + " ----\nEXTENDS Integers\nVARIABLES v, w\n" + chain(n, "", "v", q -> String.format(d, "D" + (q - 1))) + "Init == v = 0 /\\ w = 0\nNext == \\/ v < 5 /\\ v' = v + 1 /\\ w' = w\n        \\/ v = 9 /\\ v' = v + 1 /\\ w' = D" + n + "\nInv == v < 9\n====\n", "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"));
    }
    for (int n : few) for (int k = 0; k < 4; k++) {
      String m = "GStep" + k + "x" + n, set = SETS[new int[] {0, 1, 2, 4}[k]].replace("s", "{1, 3}").replace("SUBSET", "SUBSET");
      l.add(new Model(m, n, "---- MODULE " + m + " ----\nEXTENDS Integers, FiniteSets\nVARIABLES v, w\nInit == v = 0 /\\ w = 0\nNext == \\/ v < 5 /\\ v' = v + 1 /\\ w' = w\n        \\/ v = 9 /\\ \\E " + names(n) + " \\in " + set + " : v' = v + 1 /\\ w' = IF x1 = x" + n + " THEN 1 ELSE 2\nInv == v < 9\n====\n", "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"));
    }
    return l;
  }
  private record Run(int code, long ms, String states, List<String> ways, String tail) {}
  private static final Pattern STATES = Pattern.compile("(\\d+) states generated, (\\d+) distinct"), WAY = Pattern.compile("way (\\d): (too long, )?(\\d+) instructions, (-?\\d+) looks, (\\d+) us.*");
  private static Run run(Path d, Model m, List<String> cmd, boolean ours, int limit) throws Exception {
    Path t = Files.createTempDirectory("grows"), out = t.resolve("out"), count = t.resolve("count"); List<String> c = new ArrayList<>(cmd); int at = c.indexOf("COUNT"); if (at >= 0) c.set(at, "-Dstla.compile.count=" + count);
    c.addAll(List.of("-metadir", t.resolve("m").toString(), "-workers", "1", "-noTE", "-nowarning", "-fp", "1", "-seed", "1", "-config", m.name + ".cfg", m.name)); long b = System.nanoTime();
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(out.toFile()).start(); boolean end = p.waitFor(limit, TimeUnit.SECONDS); if (!end) p.destroyForcibly().waitFor(); long ms = (System.nanoTime() - b) / 1000000;
    String s = Files.readString(out, StandardCharsets.ISO_8859_1); Matcher x = STATES.matcher(s); String st = ""; while (x.find()) st = x.group(1) + " " + x.group(2); List<String> w = new ArrayList<>(); if (Files.exists(count)) for (String l : Files.readAllLines(count, StandardCharsets.ISO_8859_1)) if (l.startsWith("way ")) w.add(l);
    try (Stream<Path> f = Files.walk(t)) { f.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); } return new Run(end ? p.exitValue() : -1, ms, st, w, s.substring(Math.max(0, s.length() - 300)));
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int limit = Integer.getInteger("limit", 20); Set<String> only = Set.of(Arrays.copyOfRange(a, 3, a.length)); String java = ProcessHandle.current().info().command().get(), opt = System.getProperty("options", "-Dstla.compile.first=0");
    List<Model> l = all().stream().filter(m -> only.isEmpty() || only.contains(m.name.substring(1).replaceAll("([IA]\\d*(u[a-z])?|\\d*)x\\d+$", ""))).toList(); for (Model m : l) { Files.writeString(d.resolve(m.name + ".tla"), m.text); Files.writeString(d.resolve(m.name + ".cfg"), m.cfg); }
    List<String> tlc = List.of(java, "-XX:+UseSerialGC", "-Xmx2g", "-Xss64m", "-cp", a[1], "tlc2.TLC"), ours = new ArrayList<>();
    if (a[2].startsWith("java:")) { String p = a[2].substring(5); int cut = p.lastIndexOf(':'); ours.addAll(List.of(java, "-XX:+UseSerialGC", "-Xmx2g", "-Xss64m", "-Dstla.compile=true")); ours.addAll(List.of(opt.split(" "))); ours.addAll(List.of("COUNT", "-cp", p.substring(0, cut) + ":" + a[1], "InJava", p.substring(cut + 1))); }
    else { ours.addAll(List.of(a[2], "-Xmx2g", "-Xss64m")); ours.addAll(List.of(opt.split(" "))); ours.addAll(List.of("COUNT", "tlc2.TLC")); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<Run[]>> f = new ArrayList<>(); for (Model m : l) f.add(x.submit(() -> new Run[] {run(d, m, tlc, false, Math.max(1, limit / 4)), run(d, m, ours, true, limit)}));
    int bad = 0, late = 0, skipped = 0; List<Object[]> tries = new ArrayList<>(); long slow = 0;
    for (int i = 0; i < l.size(); i++) {
      Run[] r = f.get(i).get(); Model m = l.get(i); if (r[0].code == -1 || r[0].code >= 150) { skipped++; if (Boolean.getBoolean("tell")) System.out.println("no model for this: " + m.name + " TLC " + r[0].code + " " + r[0].tail.replace('\n', ' ')); continue; }
      if (r[1].code == -1) { late++; System.out.println("TOO LONG " + m.name + ": over " + limit + " s, TLC " + r[0].ms + " ms; tries so far: " + r[1].ways); }
      else if (r[0].code != r[1].code || !r[0].states.equals(r[1].states)) { bad++; System.out.println("DIFFERENT " + m.name + ": TLC " + r[0].code + " " + r[0].states + ", here " + r[1].code + " " + r[1].states); }
      slow = Math.max(slow, r[1].ms); for (String w : r[1].ways) { Matcher y = WAY.matcher(w); if (y.matches() && Long.parseLong(y.group(5)) > 1000 * Long.getLong("try", 5000)) { late++; System.out.println("LONG TRY " + m.name + ": " + w); } if (y.matches()) tries.add(new Object[] {Long.parseLong(y.group(5)), m.name, w, Math.max(1, Long.parseLong(y.group(4)))}); }
    }
    x.shutdown(); System.out.println("the longest tries:"); tries.stream().sorted((p, q) -> Long.compare((Long) q[0], (Long) p[0])).limit(Integer.getInteger("lines", 12)).forEach(t -> System.out.println("  " + t[1] + " " + t[2]));
    System.out.println("the longest for each expression:"); tries.stream().filter(t -> (Long) t[0] > 20000).sorted((p, q) -> Double.compare((Long) q[0] / (double) (Long) q[3], (Long) p[0] / (double) (Long) p[3])).limit(Integer.getInteger("lines", 12)).forEach(t -> System.out.println("  " + t[1] + " " + t[2]));
    System.out.println(l.size() + " models, " + bad + " different, " + late + " too long, " + skipped + " that TLC can't run or takes long for; the longest run took " + slow + " ms"); System.exit(bad + late == 0 ? 0 : 1);
  }
}
