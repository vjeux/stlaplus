import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.tools.*;

/**
 * Judged OUT JAVA JAR DEPS STLA [JOBS]: whether the program takes something that the user has written in Java for something of TLC. TLC asks as often as it comes to such a thing, and that can count how often it was asked (0), print it (1), or say something else each third time (2). So nobody may leave a question out or keep
 * the answer. The last kind only answers (3), but nobody can know that.
 *
 * - `Objs`: a set that is an object of the user's own class, which extends TLC's `UserObj`.
 *
 * Each small specification asks in one place: an action, an invariant, a constraint, a temporal property, a fairness, ENABLED, twice in a row, in loops. It runs with Java and with the program: by default, with code from the first state, and without the compiler. The exit code and all that is printed have to be the same, and
 * the last line says how often it was asked. Temporal properties are only checked at the end (`-lncheck final`): in between, it is a matter of the clock. The same places also ask something of TLC's own (`Nat`), and there the code has to do states: else this test proves nothing about it. Only the lines in which TLC says what it has loaded can come in another order: that is the one in which Java lists the methods of a class. DEPS is CommunityModules-deps.jar.
 */
public class Judged {
  static Path out; static String java, jar, deps, stla;
  static final String[] HOW = {"", "-Dstla.compile.first=0", "-Dstla.compile=false"};
  record Case(String name, String module, String cfg, String cp, boolean calm) {}
  static final List<Case> all = new ArrayList<>();

  static void compile(Path to, String cp, String name, String text) throws IOException {
    Path p = out.resolve("src").resolve(to.getFileName()).resolve(name + ".java"); Files.createDirectories(p.getParent()); Files.createDirectories(to); Files.writeString(p, text);
    if (ToolProvider.getSystemJavaCompiler().run(null, null, OutputStream.nullOutputStream(), "-nowarn", "--release", "11", "-cp", cp, "-d", to.toString(), p.toString()) != 0) throw new IllegalStateException("can't compile " + name);
  }
  /** One specification for each place. `q`: what is asked, true for most states; `pre`: definitions in front of it. */
  static void places(String name, String ext, String pre, String q, String cp, boolean calm) {
    for (int top : new int[] {5, 7, 500}) for (String at : List.of("action", "invariant", "twice", "loops", "constraint", "property", "steps", "fairness", "enabled")) {
      String next = "n' = (n + 1) % " + top, fair = "", tail = "", cfg = "";
      switch (at) {
        case "action" -> next = "(" + q + " \\/ n # 2) /\\ " + next;
        case "invariant" -> { tail = "Inv == n < " + (top - 2) + " \\/ " + q + "\n"; cfg = "INVARIANT Inv\n"; }
        case "twice" -> { tail = "Inv == " + q + " \\/ " + q + "\n"; cfg = "INVARIANT Inv\n"; }
        case "loops" -> { tail = "L(u) == \\A i \\in 1..2 : \\A j \\in 1..2 : i + j > u \\/ " + q + "\nInv == L(1) \\/ L(1)\n"; cfg = "INVARIANT Inv\n"; }
        case "constraint" -> { tail = "Co == n < 2 \\/ " + q + "\n"; cfg = "CONSTRAINT Co\n"; }
        case "property" -> { fair = " /\\ WF_n(Next)"; tail = "Pr == []<>" + q + "\n"; cfg = "PROPERTY Pr\n"; }
        case "steps" -> { tail = "Pr == [][n < 2 \\/ " + q + "]_n\n"; cfg = "PROPERTY Pr\n"; }
        case "fairness" -> { fair = " /\\ WF_n(Next /\\ " + q + ")"; tail = "Pr == []<>(n = 2)\n"; cfg = "PROPERTY Pr\n"; }
        default -> { fair = " /\\ WF_n(Next)"; tail = "Pr == []<>(ENABLED (" + q + " /\\ n' = n))\n"; cfg = "PROPERTY Pr\n"; }
      }
      all.add(new Case(name + at + top, "EXTENDS Integers, TLC, " + ext + "\nVARIABLE n\n" + pre + "Init == n = 0\nNext == " + next + "\nSpec == Init /\\ [][Next]_n" + fair + "\n" + tail + "End == PrintT(<<TLCGet(\"level\"), Asked(0)>>)\n", "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\nPOSTCONDITION End\n" + cfg, cp, calm));
    }
  }
  /** What it prints, without times and what only one of the two says; the last line is the exit code. */
  static List<String> run(Case c, List<String> start, String how) throws Exception {
    Path d = Files.createTempDirectory(out, "run"); Files.writeString(d.resolve("M.tla"), "---- MODULE M ----\n" + c.module + "====\n"); Files.writeString(d.resolve("M.cfg"), c.cfg); Files.writeString(d.resolve("Objs.tla"), "---- MODULE Objs ----\nMake(h) == {h}\nAsked(z) == 0\n====\n");
    List<String> l = new ArrayList<>(start); if (how != null) { l.add("-Dstla.compile.estimate=true"); if (!how.isEmpty()) l.add(how); if (c.calm) l.add("-Dstla.compile.count=" + d.resolve("count")); } l.addAll(List.of("-Xss16m", "-cp", (how == null ? jar + ":" : "") + c.cp + ":" + deps, "tlc2.TLC", "-noTE", "-lncheck", "final", "-workers", "1", "-fp", "1", "-seed", "1", "-metadir", d.resolve("m").toString(), "M"));
    Path o = d.resolve("o"); int e = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start().waitFor(); List<String> r = new ArrayList<>(), loads = new ArrayList<>();
    for (String s : Files.readString(o, StandardCharsets.UTF_8).split("\n")) if (s.startsWith("Loading ") || s.startsWith("Warning: Failed to match")) loads.add(s); else if (!s.matches("(TLC2 Version|Running |Parsing |Semantic |Linting |Starting|Finished in|Progress|  calculated |Warning: Please run).*") && !s.isBlank()) r.add(s.replaceAll(" at \\(?[0-9-]+ [0-9:]+\\)?", ""));
    if (how != null && c.calm && Files.exists(d.resolve("count"))) for (String s : Files.readAllLines(d.resolve("count"), StandardCharsets.ISO_8859_1)) if (s.startsWith("total: ")) synchronized (all) { code += Long.parseLong(s.split(" ")[1]); }
    try (var w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } Collections.sort(loads); r.addAll(0, loads); r.add("exit " + e); return r;
  }
  /** States that the code has done where TLC's own things are asked. */
  static long code;

  static final String OBJS = "import tlc2.value.impl.*;\npublic class Objs {\n  private static int n; static synchronized int next() { return ++n; }\n  public static synchronized Value Asked(final Value z) { return IntValue.gen(n); }\n  public static Value Make(final Value h) { return new UserValue(new Own(((IntValue) h).val)); }\n"
      + "  static final class Own extends UserObj {\n    private final int how; Own(final int h) { how = h; }\n    @Override public int compareTo(final Value v) { return v instanceof UserValue && ((UserValue) v).userObj instanceof Own ? how - ((Own) ((UserValue) v).userObj).how : -1; }\n"
      + "    @Override public boolean member(final Value v) { final int k = how == 3 ? 0 : next(); if (how == 1) { System.out.println(\"asked \" + k); } return how == 2 ? k % 3 != 0 : v instanceof IntValue && ((IntValue) v).val >= 0; }\n"
      + "    @Override public boolean isFinite() { return false; }\n    @Override public StringBuffer toString(final StringBuffer b, final int offset, final boolean swallow) { return b.append(\"Own\").append(how); }\n  }\n}\n";

  public static void main(String[] a) throws Exception {
    out = Path.of(a[0]).toAbsolutePath(); java = a[1]; jar = Path.of(a[2]).toAbsolutePath().toString(); deps = Path.of(a[3]).toAbsolutePath().toString(); stla = Path.of(a[4]).toAbsolutePath().toString(); Files.createDirectories(out);
    Path objs = out.resolve("objs"); compile(objs, jar, "Objs", OBJS);
    for (int h = 0; h < 4; h++) { String[] q = {"(n \\in O)", "([a |-> n] \\in [a : O])", "([i \\in 1..2 |-> n] \\in [1..2 -> O])", "(\\E k \\in {j \\in 0..n : j \\in O} : k = n)"}; for (int i = 0; i < q.length; i++) places("a set, " + h + ", way " + i + ", ", "Objs", "O == Make(" + h + ")\n", q[i], objs.toString(), false); }
    places("TLC's own, Nat, ", "Objs", "", "(n \\in Nat)", objs.toString(), true);
    ExecutorService x = Executors.newFixedThreadPool(a.length > 5 ? Integer.parseInt(a[5]) : 8); List<Future<String>> f = new ArrayList<>();
    for (Case c : all) f.add(x.submit(() -> { List<String> want = run(c, List.of(java, "-XX:+UseParallelGC", "-XX:TieredStopAtLevel=1"), null); StringBuilder b = new StringBuilder(); for (String how : HOW) { List<String> got = run(c, List.of(stla), how); if (got.equals(want)) continue; int i = 0; while (i < want.size() && i < got.size() && want.get(i).equals(got.get(i))) i++; b.append("  ").append(how.isEmpty() ? "by default" : how).append(": ").append(want.get(want.size() - 1)).append(" / ").append(got.get(got.size() - 1)).append(", ").append(i < want.size() ? want.get(i) : "-").append(" / ").append(i < got.size() ? got.get(i) : "-").append('\n'); } return b.toString(); }));
    int bad = 0; Map<String, Integer> kinds = new TreeMap<>(); for (int i = 0; i < f.size(); i++) { String s = f.get(i).get(); if (s.isEmpty()) continue; if (bad++ < 10) System.out.print("OTHER " + all.get(i).name + "\n" + s); kinds.merge(all.get(i).name.replaceAll(", way .*", ""), 1, Integer::sum); } x.shutdown();
    System.out.println(all.size() + " specifications, " + bad + " others " + (bad == 0 ? "" : kinds + " ") + "| the code did " + code + " states where TLC's own things are asked" + (code == 0 ? ": this proves nothing about it" : "")); if (bad > 0 || code == 0) System.exit(1);
  }
}
