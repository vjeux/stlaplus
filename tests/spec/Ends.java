import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * With TLC's jar in the class path: Ends OUT JOBS JAVA JAR PROGRAM SEED COUNT [OPTION...]: how a run ends after an error. Random models with counters that violate something after 10 to 30,000 states: an invariant, a property of steps in a new or in a known state, inside or outside of
 * the constraints, a deadlock, an assertion, a state that is not complete. Some have temporal properties, a VIEW or SYMMETRY, many initial states, an ALIAS or a POSTCONDITION that shows TLC's numbers. Each one gets some options of TLC: `-dumpTrace`, `-difftrace`, `-continue`,
 * `-checkpoint 1`, `-tool`, a specification for the trace, small pages of the queue. Java's TLC runs first, then PROGRAM with the compiler, one model in three with four workers of which the first one does all states (`-Dstla.compile.alone`).
 *
 * All that is printed must be the same, apart from times and places, and so must the files of a trace. With `-checkpoint 1` TLC writes a checkpoint after the error, if there are states left: then Java's TLC goes on from both, and has to print the same again. Of the other files in the
 * directory for the states only the names count, without the pages of the queue: after an error nobody reads them any more, so the program does not write all states there. TLC checks temporal properties by the clock, too: if it finds a violation in that way before the error, it runs
 * once more with `-lncheck final`. At the end there is a list of what the models had for which TLC has only got the way to the error. OPTION goes to PROGRAM.
 */
public class Ends {
  static Random r; static String p(String... l) { return l[r.nextInt(l.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  record Model(String tla, String cfg, List<String> before, List<String> options) { }
  static Model model(String m) {
    int top = p("a", "b", "c", "d").equals("a") ? 100 + r.nextInt(120) : 3 + r.nextInt(25), at = top / 2 + r.nextInt(top); boolean sets = one(3), sym = sets && one(3), view = !sym && one(5), live = one(3), pair = one(4); String init = p("x = 0", "x = 0", "x \\in 0..2", "x \\in 0..40", "x \\in 0..40");
    StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt\nCONSTANTS m1, m2\nVARIABLES x, y, s, q\nvars == <<x, y, s, q>>\nInit == " + init + " /\\ y = 0 /\\ s = {} /\\ q = " + (pair ? "[a |-> 0, b |-> <<>>]" : "0") + "\n");
    String keep = "/\\ UNCHANGED <<s, q>>", late = "(x + y = " + at + ")", err = p("inv", "inv", "inv", "step", "step", "back", "dead", "assert", "part", "fails", "two");
    b.append("Up == x < " + top + " /\\ x' = x + 1 /\\ y' = y " + (one(3) ? "/\\ s' = s /\\ q' = " + (pair ? "[q EXCEPT !.a = 1 - @, !.b = IF Len(@) < 2 THEN Append(@, x) ELSE <<>>]" : "1 - q") : keep) + "\n");
    b.append("Side == y < " + top + " /\\ y' = y + 1 /\\ x' = x " + (sets ? "/\\ q' = q /\\ \\E m \\in {m1, m2} : s' = (IF m \\in s THEN s \\ {m} ELSE s \\cup {m})" : keep) + "\n"); String next = "Up \\/ Side";
    if (err.equals("assert")) { b.append("Bad == " + late + " /\\ Assert(x < 0, <<\"no\", x>>) /\\ UNCHANGED vars\n"); next += " \\/ Bad"; } if (err.equals("part")) { b.append("Bad == " + late + " /\\ x' = x /\\ y' = y /\\ s' = s\n"); next += " \\/ Bad"; }
    if (err.equals("back")) { b.append("Back == x > 2 /\\ y = " + (at / 2) + " /\\ x' = x - 1 /\\ y' = y " + keep + "\n"); next += " \\/ Back"; } if (err.equals("dead") || one(8)) next += p("", " \\/ (x = 0 /\\ UNCHANGED vars)"); boolean stay = !err.equals("dead"); if (stay && one(2)) next += " \\/ (x = " + top + " /\\ y = " + top + " /\\ UNCHANGED vars)";
    b.append("Next == " + next + "\nSpec == Init /\\ [][Next]_vars" + (live ? p("", " /\\ WF_vars(Next)", " /\\ WF_vars(Up) /\\ SF_vars(Side)") : "") + "\n"); String c = "CONSTANTS\n  m1 = m1\n  m2 = m2\nSPECIFICATION Spec\n";
    switch (err) {
      case "inv": b.append("Inv == ~" + late + "\n"); c += "INVARIANT Inv\n"; break; case "two": b.append("Small == x + y <= " + 3 * top + "\nInv == x + 2 * y # " + at + "\n"); c += "INVARIANTS Small Inv\n"; break;
      case "fails": b.append("Inv == ~" + late + " \\/ Head(<<>>) = 1\n"); c += "INVARIANT Inv\n"; break; case "step": b.append("Step == [][x' + y' # " + at + "]_vars\n"); c += "PROPERTY Step\n"; break; case "back": b.append("Step == [][x' >= x]_vars\n"); c += "PROPERTY Step\n"; break; default: b.append("Inv == x >= 0\n"); c += "INVARIANT Inv\n"; }
    if (live) { b.append("Live == " + p("<>(x > " + 2 * top + ")", "[]<>(x = 0)", "(x = 1 ~> y = 3)", "<>[](x >= 0)", "[](x = 2 => <>(y = " + top + "))", "[]<>(ENABLED Up) \\/ <>[](x = " + top + ")") + "\n"); c += "PROPERTY Live\n"; }
    if (one(5)) { b.append("Con == " + p("x < " + (top - 1), "x + y # " + (at + 1), "x + y < " + at, "x - y < " + (top / 2)) + "\n"); c += "CONSTRAINT Con\n"; } if (one(8)) { b.append("Act == " + p("x' + y' > 0", "y' # " + (at / 3)) + "\n"); c += "ACTION_CONSTRAINT Act\n"; }
    if (sym) { b.append("Perms == Permutations({m1, m2})\n"); c += "SYMMETRY Perms\n"; } if (view) { b.append("Look == " + p("<<x, y>>", "<<x, y, s>>", "<<x + y, x, q>>") + "\n"); c += "VIEW Look\n"; }
    if (one(3)) { b.append("Short == [sum |-> x + y, x |-> x, level |-> TLCGet(\"level\"), next |-> x' + y'" + p("", ", s |-> s", ", found |-> TLCGet(\"distinct\"), left |-> TLCGet(\"queue\")") + "]\n"); c += "ALIAS Short\n"; }
    if (one(3)) { b.append("Post == PrintT(<<\"numbers\", TLCGet(\"distinct\"), TLCGet(\"queue\"), TLCGet(\"generated\"), TLCGet(\"diameter\"), TLCGet(\"stats\").distinct, Cardinality(CounterExample.state)>>)" + p("", " /\\ TLCGet(\"distinct\") < 0") + "\n"); c += "POSTCONDITION Post\n"; }
    b.append("====\n"); if (one(4)) c += "CHECK_DEADLOCK FALSE\n"; List<String> l = new ArrayList<>(), v = new ArrayList<>();
    if (one(5)) l.add("-difftrace"); if (one(10)) l.add("-continue"); if (one(10)) l.addAll(List.of("-checkpoint", "1")); if (one(8)) l.add("-tool"); if (one(10)) l.add("-deadlock"); if (one(4)) l.addAll(List.of("-dumpTrace", p("json", "tlc", "tlcplain", "tla", "dot", "tlcTESpec", "tlcaction"), "FILE")); if (one(4)) l.addAll(List.of("-teSpecOutDir", "OUT")); else l.add("-noTE");
    if (one(4)) v.add("-Dtlc2.tool.queue.DiskStateQueue.BufSize=" + p("1", "7", "100")); return new Model(b.toString(), c, v, l);
  }
  /** A report comes by the clock, too, but with `-tool` the last one has the numbers of the end. */
  static final java.util.regex.Pattern REPORT = java.util.regex.Pattern.compile("@!@!@STARTMSG 2200:0 @!@!@\\nProgress[^\\n]*\\n@!@!@ENDMSG 2200 @!@!@\\n(?=.*STARTMSG 2200)", java.util.regex.Pattern.DOTALL);
  /** A check of temporal properties in between comes by the clock. */
  static final java.util.regex.Pattern CLOCK = java.util.regex.Pattern.compile("(@!@!@STARTMSG 2192:0 @!@!@\n)?Checking [^\n]*current state space[^\n]*\n(@!@!@ENDMSG 2192 @!@!@\n)?((@!@!@STARTMSG 2267:0 @!@!@\n)?Finished checking temporal properties[^\n]*\n(@!@!@ENDMSG 2267 @!@!@\n)?)?");
  static String clean(String s, Path d) {
    return Arrays.stream(CLOCK.matcher(REPORT.matcher(s).replaceAll("")).replaceAll("").split("\n")).filter(x -> !x.contains("Progress(") && !x.startsWith("Finished in") && !x.startsWith("Starting...") && !x.startsWith("Running ") && !x.startsWith("TLC2 Version") && !x.contains("Checkpointing") && !x.startsWith("Warning: Please run the Java VM") && !x.startsWith("(Use the -nowarning") && !x.startsWith("Parsing file") && !x.startsWith("\\* Generated on "))
      .map(x -> x.replace(d.toString(), "DIR").replaceAll("20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d(\\.\\d+)?", "TIME").replaceAll("\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d(\\.\\d+)?", "TIME").replaceAll("_TTrace_\\d+", "_TTrace_N").replaceAll("/tmp/[^ )\"]*", "TMP").replaceAll("\\d+h \\d+min|\\d+min \\d+s|\\d+ms|\\d+s at", "T").replaceAll("ds/min|s/min", "").replaceAll("out of bounds for length \\d+", "out of bounds")).collect(Collectors.joining("\n"));
  }
  static String run(List<String> c, Path from, Path d, String name, List<String> on) throws Exception {
    Path w = d.resolve("w"), out = d.resolve("out"), o = d.resolve("text"); for (Path x : List.of(w, out)) { clear(x); Files.createDirectories(x); } clear(d.resolve("m")); for (String e : List.of(".tla", ".cfg")) Files.copy(from.resolve(name + e), w.resolve(name + e));
    Process q = new ProcessBuilder(c).directory(w.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!q.waitFor(100, TimeUnit.SECONDS)) { q.destroyForcibly().waitFor(); return "LATE"; } StringBuilder b = new StringBuilder("exit " + q.exitValue() + "\n" + clean(Files.readString(o, StandardCharsets.ISO_8859_1), d));
    try (Stream<Path> l = Files.walk(out)) { for (Path f : l.filter(Files::isRegularFile).sorted().toList()) b.append("\n== ").append(f.getFileName().toString().replaceAll("_TTrace_\\d+", "_TTrace_N")).append("\n").append(packed(f) ? value(f) : clean(Files.readString(f, StandardCharsets.ISO_8859_1), d)); }
    if (Files.exists(d.resolve("m"))) try (Stream<Path> l = Files.walk(d.resolve("m"))) { for (Path f : l.filter(Files::isRegularFile).filter(f -> !f.getFileName().toString().matches("\\d+") && !f.toString().matches(".*-[1-9]\\.(st|chkpt)")).sorted().toList()) b.append("\n== left: ").append(f.getFileName()); }
    if (on != null) try (Stream<Path> l = Files.exists(d.resolve("m")) ? Files.list(d.resolve("m")) : Stream.empty()) {
      for (Path f : l.filter(f -> Files.exists(f.resolve("queue.chkpt"))).toList()) { List<String> g = new ArrayList<>(on); g.addAll(List.of("-recover", f.toString(), "-metadir", d.resolve("m2").toString(), name)); Process z = new ProcessBuilder(g).directory(w.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!z.waitFor(100, TimeUnit.SECONDS)) { z.destroyForcibly().waitFor(); return "LATE"; } b.append("\n== from the checkpoint: exit ").append(z.exitValue()).append("\n").append(clean(Files.readString(o, StandardCharsets.ISO_8859_1), d)); clear(d.resolve("m2")); } }
    return b.toString();
  }
  static boolean packed(Path f) throws Exception { byte[] b = Files.readAllBytes(f); return b.length > 2 && b[0] == 31 && b[1] == -117; }
  /** What stands in a file with values. A value that is the same object as another one is written once there, so the bytes also say how TLC has shared them. */
  static synchronized String value(Path f) throws Exception { if (tlc2.value.impl.ModelValue.mvs == null) { if (util.UniqueString.internTbl == null) util.UniqueString.initialize(); for (String m : List.of("m1", "m2")) tlc2.value.impl.ModelValue.make(m); tlc2.value.impl.ModelValue.setValues(); } tlc2.value.ValueInputStream v = new tlc2.value.ValueInputStream(f.toFile(), true); try { return v.read(util.UniqueString.internTbl.toMap()).toString(); } finally { v.close(); } }
  static void clear(Path d) throws Exception { if (Files.exists(d)) try (Stream<Path> l = Files.walk(d)) { for (Path f : l.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); } }
  public static void main(String[] a) throws Exception {
    Path to = Path.of(a[0]).toAbsolutePath(), models = to.resolve("models"), keep = to.resolve("differ"); clear(to); Files.createDirectories(models); Files.createDirectories(keep); long seed = Long.parseLong(a[5]); int n = Integer.parseInt(a[6]); ExecutorService x = Executors.newFixedThreadPool(Integer.parseInt(a[1])); List<Future<String>> f = new ArrayList<>(); List<String> more = List.of(a).subList(7, a.length);
    for (int k = 0; k < n; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); String m = "En" + k; Model t = model(m); Files.writeString(models.resolve(m + ".tla"), t.tla); Files.writeString(models.resolve(m + ".cfg"), t.cfg); boolean four = k % 3 == 0; Files.writeString(models.resolve(m + ".args"), String.join(" ", t.before) + " | " + String.join(" ", t.options) + (four ? " | four workers" : ""));
      f.add(x.submit(() -> {
        Path d = Files.createTempDirectory("ends"), did = d.resolve("did"); try {
          List<String> o = new ArrayList<>(); for (String s : t.options) o.add(s.replace("FILE", d.resolve("out/file").toString()).replace("OUT", d.resolve("out").toString())); o.addAll(List.of("-fp", "1", "-seed", "1", "-metadir", d.resolve("m").toString(), "-workers"));
          List<String> j = new ArrayList<>(List.of(a[2], "-XX:+UseParallelGC", "-XX:ParallelGCThreads=2", "-Xmx2g", "-Xss16m")), c = new ArrayList<>(List.of(a[4], "-Xmx2g", "-Xss16m", "-Dstla.compile=true", "-Dstla.compile.estimate=true", "-Dstla.compile.count=" + did)); if (four) c.add("-Dstla.compile.alone=1000000000"); c.addAll(more);
          for (List<String> l : List.of(j, c)) { l.addAll(t.before); l.addAll(List.of("-cp", a[3], "tlc2.TLC")); l.addAll(o); } j.add("1"); c.add(four ? "4" : "1"); j.add(m); c.add(m); List<String> on = !t.options.contains("-checkpoint") ? null : List.of(a[2], "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m", "-cp", a[3], "tlc2.TLC", "-fp", "1", "-seed", "1", "-workers", four ? "4" : "1", "-noTE");
          String want = run(j, models, d, m, four ? null : on), got = run(c, models, d, m, four ? null : on), clock = ""; if (!want.equals(got) && t.cfg.contains("PROPERTY Live")) { List<String> z = new ArrayList<>(j); z.addAll(z.size() - 1, List.of("-lncheck", "final")); String w2 = run(z, models, d, m, four ? null : on); if (w2.equals(got)) { want = w2; clock = ", by the clock"; } } String said = Files.exists(did) ? Files.readString(did) : ""; String how = said.contains("the end: only the way") ? "short" : "all states";
          if (want.equals(got)) return "same " + want.substring(0, want.indexOf('\n')) + ", " + how + clock + (said.contains("MISTAKE") ? " MISTAKE" : ""); Files.writeString(keep.resolve(m + ".java"), want); Files.writeString(keep.resolve(m + ".ours"), got); return "DIFFERENT " + m + ": " + Files.readString(models.resolve(m + ".args"));
        } finally { clear(d); } }));
    }
    Map<String, Integer> c = new TreeMap<>(); List<String> bad = new ArrayList<>(); for (int k = 0; k < n; k++) { String s; try { s = f.get(k).get(); } catch (ExecutionException e) { s = "DIFFERENT En" + k + ": " + e.getCause(); } if (s.startsWith("same")) c.merge(s, 1, Integer::sum); else bad.add(s); } x.shutdown();
    Map<String, Integer> had = new TreeMap<>(); for (int k = 0; k < n; k++) try { if (!f.get(k).get().matches("same .*, short.*")) continue; String y = Files.readString(models.resolve("En" + k + ".cfg")) + " " + Files.readString(models.resolve("En" + k + ".args")); for (String z : List.of("PROPERTY Live", "VIEW", "SYMMETRY", "CONSTRAINT", "ALIAS", "POSTCONDITION", "four workers", "-dumpTrace", "-difftrace", "-teSpecOutDir", "-tool", "BufSize")) if (y.contains(z)) had.merge(z, 1, Integer::sum); } catch (ExecutionException e) { }
    c.forEach((k, v) -> System.out.println(v + " " + k)); System.out.println("only the way to the error, with: " + had); System.out.println(n - bad.size() + " the same, " + bad.size() + " different"); bad.stream().limit(20).forEach(System.out::println);
  }
}
