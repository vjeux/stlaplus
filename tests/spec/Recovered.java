import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*; import java.util.stream.*;
/**
 * Recovered JAR LIBRARY CLASSES SEED COUNT: checkpoints from which a run goes on with other settings than the one that wrote them. The models are random graphs, most of them with one error behind the checkpoint: a violated invariant, a deadlock, a step that fails, a property of steps. `Points` writes a checkpoint at a random
 * moment with `-fp 1` and one worker or four; then TLC and the classes go on from it, with the same `-fp` and with another one, with as many workers and with one. The exit code has to be TLC's, and for a model without an error the numbers of generated and distinct states, too.
 *
 * With another `-fp`, or with fewer workers, TLC does not know some of the states that wait. It does them twice then, and counts them twice. Here such a run ended with "a state that is there twice", or counted less than TLC.
 * Some models have a SYMMETRY, a VIEW, or a temporal property, and the property holds or not. After `-recover` TLC can miss the violation of a temporal property (https://github.com/tlaplus/tlaplus/issues/1527), or end with an exception with another `-fp`: then so has it to be here. With several workers
 * it can depend on the timing how such a run ends. So where the two are different, TLC goes on three times more, and one of these ends is good, too.
 * Some ask definitions that keep their answers (`Quick.Kept`) for strings and records. They go on with a specification whose constants make other strings first, and an invariant works the same out in another way. That is for TLC's evaluator, so they go on without the compiler, whose code would not ask for a kept answer.
 * `java -Djobs=16 -cp CLASSES tests/spec/Recovered.java ...`; `Points` has to be among the classes. `-Dkinds=symmetry,view` leaves only the kinds that begin with one of these. `-Dwriter=CLASSES`: these write the checkpoints, for a version with a mistake that would not get that far.
 */
public class Recovered {
  record Model(String kind, String text, String config, int at, int workers, boolean code) { }
  static final List<String> KINDS = Stream.of("fine", "fine", "invariant", "deadlock", "fails", "step", "symmetry", "symmetry, invariant", "view", "view, invariant", "eventually", "eventually, violated", "again and again", "again and again, violated", "strings").filter(k -> Arrays.stream(System.getProperty("kinds", "").split(",")).anyMatch(k::startsWith)).toList();
  /** A counter that goes up in steps of 1 and of another number, and so always gets to its end; or it can go back before that, again and again. */
  static Model temporal(String kind, Random r) {
    int n = 3000 + r.nextInt(12000), a = 2 + r.nextInt(30), bad = n / 3 + r.nextInt(n / 2), back = r.nextInt(bad); boolean violated = kind.endsWith("violated"), again = kind.startsWith("again");
    String next = "(x + 1 < " + n + " /\\ x' = x + 1) \\/ (x + " + a + " < " + n + " /\\ x' = x + " + a + ")" + (violated ? " \\/ (x = " + bad + " /\\ x' = " + back + ")" : "") + (again ? " \\/ (x = " + (n - 1) + " /\\ x' = " + r.nextInt(n - 60) + ")" : "");
    return new Model(kind, "---- MODULE Rec ----\nEXTENDS Integers\nVARIABLE x\nInit == x = 0\nNext == " + next + "\nSpec == Init /\\ [][Next]_x /\\ WF_x(Next)\nInv == x < " + n + "\nProp == " + (again ? "[]<>" : "<>") + "(x = " + (n - 1) + ")\n====\n",
      "SPECIFICATION Spec\nINVARIANT Inv\nPROPERTY Prop\nCHECK_DEADLOCK FALSE\n", Math.max(20, (int) (n * (0.05 + 0.9 * r.nextDouble()))), r.nextInt(3) == 0 ? 4 : 1, r.nextBoolean());
  }
  /** The run that goes on has more strings, and in another order. */
  private static final String EARLY = "Early == <<>>\nASSUME Len(Early) = 0\n", LATE = "Early == <<\"new1\", \"e7\", F(\"new2\", 1), F(\"d\", 1), G([n |-> 1, of |-> \"new3\"]), \"b1\", F(\"a5\", 2)>>\nASSUME Len(Early) = 7\n";
  static Model model(long seed) {
    Random r = new Random(seed * 7919 + 3); String kind = KINDS.get((int) (seed % KINDS.size())); if (kind.startsWith("eventually") || kind.startsWith("again")) return temporal(kind, r);
    boolean symmetry = kind.startsWith("symmetry"), view = kind.startsWith("view"), strings = kind.equals("strings"); int workers = r.nextInt(3) == 0 ? 4 : 1; List<Integer> order; int n; long[][] m;
    // With a VIEW of x, only the first state with this x is there. With one worker it is always the same one, and then y can say where it leads to.
    int more = view && workers == 1 ? 1 : 0;
    do {
      n = symmetry || strings ? 1500 + r.nextInt(3000) : 3000 + r.nextInt(23000); m = new long[2 + r.nextInt(2)][]; for (int i = 0; i < m.length; i++) m[i] = new long[] {1 + r.nextInt(8), 1 + r.nextInt(199)};
      order = new ArrayList<>(List.of(0)); List<Integer> ys = new ArrayList<>(List.of(0)); BitSet seen = new BitSet(n); seen.set(0);
      for (int i = 0; i < order.size(); i++) for (long[] k : m) { int y = (int) ((order.get(i) * k[0] + k[1] + (ys.get(i) == 0 ? more : 0)) % n); if (!seen.get(y)) { seen.set(y); order.add(y); ys.add((ys.get(i) + 1) % 5); } }
    } while (order.size() < (symmetry ? 1000 : 2000));
    int at = order.size() / 2 + r.nextInt(order.size() / 2), bad = order.get(at), size = n; String next = Arrays.stream(m).map(k -> "x' = (x * " + k[0] + " + " + k[1] + (more > 0 ? " + (IF y = 0 THEN 1 ELSE 0)" : "") + ") % " + size).collect(Collectors.joining(" \\/ ")), inv = "x < " + n, step = "TRUE", config = "SPECIFICATION Spec\nINVARIANT Inv\n";
    switch (kind.replaceAll(".*, ", "")) { case "invariant": inv = "x # " + bad; break; case "deadlock": next = "x # " + bad + " /\\ (" + next + ")"; break; case "fails": next = "(x = " + bad + " => 1 + \"x\" = 2) /\\ (" + next + ")"; break; case "step": step = "[][x' # " + bad + "]_x"; config += "PROPERTY Step\n"; break; default: }
    if (!kind.equals("deadlock")) config += "CHECK_DEADLOCK FALSE\n";
    String names = "x", init = "x = 0", define = "", extend = ""; next = "(" + next + ")";
    if (symmetry) { define = "CONSTANTS a, b, c\nW == {a, b, c}\nPerms == Permutations(W)\n"; names = "x, w, s"; init += " /\\ w \\in W /\\ s = {}"; next += " /\\ w' \\in W /\\ s' = IF x % 5 = 0 THEN {w} ELSE s \\cup {w}"; config += "SYMMETRY Perms\nCONSTANTS\n  a = a\n  b = b\n  c = c\n"; }
    if (strings) {
      define = "At == <<\"a5\", \"b1\", \"c9\", \"d\", \"e7\">>\nW == {At[i] : i \\in 1..5}\nF(e, k) == {z \\in W : \\E i \\in 1..5 : At[i] = z /\\ (i + k) % 3 # 0 /\\ z # e}\nG(q) == [i \\in 0..1 |-> IF \\E j \\in 0..2 : At[1 + ((i + j + q.n) % 5)] = q.of THEN q.of ELSE \"none\"]\nBoth(e, k) == <<e, k, F(e, k), G([of |-> e, n |-> k]), G([n |-> k + 1, of |-> e])>>\n" + EARLY
        + "Right == (\\A i \\in 1..5 : (At[i] \\in out[3]) = ((i + out[2]) % 3 # 0 /\\ At[i] # out[1])) /\\ out[4][0] = (IF out[1] \\in {At[1 + ((j + out[2]) % 5)] : j \\in 0..2} THEN out[1] ELSE \"none\") /\\ out[5][0] = out[4][1]\n";
      names = "x, s, out"; extend = ", Sequences"; init += " /\\ s = At[1] /\\ out = Both(At[1], 0)"; next += " /\\ s' = At[1 + (x % 5)] /\\ out' = Both(s, x % 4)"; config += "INVARIANT Right\n";
    }
    if (view) { define = "View == x\n"; names = "x, y"; init += " /\\ y = 0"; next += " /\\ y' = (y + 1) % 5"; config += "VIEW View\n"; }
    return new Model(kind, "---- MODULE Rec ----\nEXTENDS Integers, TLC" + extend + "\nVARIABLES " + names + "\n" + define + "Init == " + init + "\nNext == " + next + "\nSpec == Init /\\ [][Next]_<<" + names + ">>\nInv == " + inv + "\nStep == " + step + "\n====\n", config, Math.max(20, (int) (at * (0.15 + 0.8 * r.nextDouble()))), workers, r.nextBoolean());
  }
  static String JAR, LIBRARY, CLASSES;
  static int run(Path d, List<String> how, List<String> more) throws Exception {
    List<String> c = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-XX:TieredStopAtLevel=1", "-Xmx2g", "-Xss16m")); c.addAll(how); c.addAll(List.of("-noTE", "-seed", "1")); c.addAll(more); c.add("Rec");
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(d.resolve("out").toFile()).start(); if (p.waitFor(300, TimeUnit.SECONDS)) return p.exitValue(); p.destroyForcibly().waitFor(); return -1;
  }
  static void files(Path d, Model m) throws Exception { Files.writeString(d.resolve("Rec.tla"), m.text); Files.writeString(d.resolve("Rec.cfg"), m.config); }
  static void copy(Path a, Path b) throws Exception { try (Stream<Path> s = Files.walk(a)) { for (Path p : s.toList()) Files.copy(p, b.resolve(a.relativize(p).toString())); } }
  static void delete(Path d) throws Exception { try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); } }
  /** The end: exit code, and the numbers of states if there is no error. */
  static String end(Path from, Model m, boolean tlc, int workers, int fp) throws Exception {
    Path d = Files.createTempDirectory("recovered"); files(d, m); Files.writeString(d.resolve("Rec.tla"), m.text.replace(EARLY, LATE)); copy(from.resolve("m"), d.resolve("c")); String name; try (Stream<Path> s = Files.list(d.resolve("c"))) { name = s.findFirst().get().getFileName().toString(); }
    int x = run(d, tlc ? List.of("-cp", JAR, "tlc2.TLC") : List.of("-Dstla.compile=" + !m.kind.equals("strings"), "-cp", CLASSES + ":" + JAR, "InJava", LIBRARY), List.of("-fp", "" + fp, "-workers", "" + workers, "-metadir", "x", "-recover", "c/" + name)); String s = Files.readString(d.resolve("out"), StandardCharsets.ISO_8859_1); delete(d);
    Matcher n = Pattern.compile("(?m)^(\\d+ states generated, \\d+ distinct states found), 0 states left").matcher(s); return x + (x == 0 ? n.find() ? ", " + n.group(1) : ", no numbers" : s.contains("there twice") ? ", a state that is there twice" : "");
  }
  public static void main(String[] a) throws Exception {
    JAR = Path.of(a[0]).toAbsolutePath().toString(); LIBRARY = Path.of(a[1]).toAbsolutePath().toString(); CLASSES = Path.of(a[2]).toAbsolutePath().toString(); long seed = Long.parseLong(a[3]); int count = Integer.parseInt(a[4]);
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 16)); List<Future<List<String>>> f = new ArrayList<>(); Map<String, Integer> many = new TreeMap<>(); int bad = 0;
    for (int i = 0; i < count; i++) { long k = seed * 100000 + i; f.add(x.submit(() -> {
      Model m = model(k); Path d = Files.createTempDirectory("recovered"); files(d, m); List<String> r = new ArrayList<>();
      int w = run(d, List.of("-Dpoints.at=" + m.at, "-Dstla.compile=" + m.code, "-cp", Path.of(System.getProperty("writer", CLASSES)).toAbsolutePath() + ":" + JAR, "Points", "write", LIBRARY), List.of("-fp", "1", "-workers", "" + m.workers, "-metadir", "m"));
      if (w != 77) r.add("without a checkpoint"); else for (int v : m.workers == 1 ? new int[] {1} : new int[] {1, 4}) for (int fp = 1; fp < 3; fp++) {
        String how = (fp == 1 ? "the same -fp" : "another -fp") + (v < m.workers ? ", fewer workers" : ""), t = end(d, m, true, v, fp), s = end(d, m, false, v, fp); boolean other = false; for (int k1 = 0; k1 < 3 && v > 1 && !t.equals(s) && !other; k1++) other = end(d, m, true, v, fp).equals(s);
        if (other) { r.add("as TLC, which can end in several ways: " + m.kind + ", " + how); continue; } if (t.startsWith("150")) { r.add("DIFFERENT: a model that TLC can't read"); continue; } r.add((t.equals(s) ? "as TLC: " : "DIFFERENT: ") + m.kind + ", " + how + (t.startsWith("0") ? ", no error" : ", exit " + t.replaceAll(",.*", ""))); if (!t.equals(s)) System.out.println("model " + k + " (" + m.kind + ", written by " + m.workers + "), " + how + ": TLC " + t + "; here " + s);
      }
      delete(d); return r;
    })); }
    for (Future<List<String>> q : f) for (String s : q.get()) { many.merge(s, 1, Integer::sum); if (s.startsWith("DIFFERENT")) bad++; } x.shutdown(); many.forEach((s, n) -> System.out.printf("%6d %s%n", n, s)); if (bad > 0 || many.getOrDefault("without a checkpoint", 0) * 2 > count) System.exit(1);
  }
}
