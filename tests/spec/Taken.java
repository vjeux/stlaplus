import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.stream.*;
/**
 * Taken TLC LIBRARY DIR JOBS [OPTIONS ...]: in how many of the models in DIR the second evaluator (`Quick`) works out each kind of expression, and how often; the same for each way through an instance, and for what it leaves to TLC. A round of a generator without a difference says nothing about a shortcut that none of its models takes, so
 * this belongs to each round: with -Dstla.compile=false the compiler takes nothing away.
 *
 * The program itself counts nothing. This makes a copy of the sources with counters in it, in a folder of its own, and compiles that. To be run in the folder of the repository.
 */
public class Taken {
  /** The ways through a part of the code that are no kinds of expressions: a name, the text in front of which it is counted, and what is counted. */
  private static final String[][] WAYS = {
    {"inside: not still", "if (!d.still || c.isMixed() || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return null; SymbolNode[] l = d.needs(t);", "if (!d.still) %s;"}, {"inside: mixed names", "if (!d.still || c.isMixed() || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return null; SymbolNode[] l = d.needs(t);", "if (d.still && c.isMixed()) %s;"},
    {"inside: ENABLED", "if (!d.still || c.isMixed() || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return null; SymbolNode[] l = d.needs(t);", "if (d.still && !c.isMixed() && EvalControl.isEnabled(control)) %s;"}, {"inside: UNCHANGED in ENABLED", "if (!d.still || c.isMixed() || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return null; SymbolNode[] l = d.needs(t);", "if (d.still && !c.isMixed() && !EvalControl.isEnabled(control) && EvalControl.isPrimed(control)) %s;"},
    {"inside: worked out again by TLC", "if (y instanceof LazyValue && ((LazyValue) y).again() && (y = known(t, (LazyValue) y, s0)) == null) return null;", "if (y instanceof LazyValue && ((LazyValue) y).again() && known(t, (LazyValue) y, s0) == null) %s;"},
    {"inside: only a name", "if (y instanceof LazyValue && ((LazyValue) y).again() && (y = known(t, (LazyValue) y, s0)) == null) return null;", "if (y instanceof LazyValue && ((LazyValue) y).again() && known(t, (LazyValue) y, s0) != null) %s;"},
    {"inside: here, with names", "d = d.with(l); Node b = d.body(t);", "if (n > 0) %s;"}, {"inside: here, without names", "d = d.with(l); Node b = d.body(t);", "if (n == 0) %s;"},
    {"instance: left to TLC", "if (!still || within >= 8) return new Other(e, s); for (Scope i = s; i != null; i = i.next) if (i.op != null) return new Other(e, s); // TLC would look", "if (!still || within >= 8) %s;"}, {"answer: there", "if (f.env.counts) f.env.count(); return m.answer(p); }", "%s;"}, {"answer: worked out and kept", "int n = parts(v, ANSWER);", "%s;"},
    {"kept filter: gone through here", "Form g = form(t, l, n); Frame f = new Frame(g.size);", "%s;"}, {"kept filter: gone through here, with names", "Form g = form(t, l, n); Frame f = new Frame(g.size);", "if (n > 0) %s;"}, {"kept filter: gone through here, in an instance", "Form g = form(t, l, n); Frame f = new Frame(g.size);", "if (c.isOpen()) %s;"}, {"kept filter: asked for one", "return test(v); }\n    @Override public int asked(Value[] l)", "%s;"}, {"kept filter: asked for a tuple", "return test(l); }\n    private int test()", "%s;"}, {"kept filter: one member", "Env e = f.env; if (e.counts) e.count(); Stack k = e.stack; int top = k.top; f.deep = k.deep();", "%s;"},
    {"instance: made", "int[] at = new int[to.size()]; for (int i = 0; i < at.length; i++) at[i] = to.get(i); within++; Node b = node(body, in);", "%s;"}};
  private static final String COUNT = "  /** For tests, see `Taken`. */ static final class Ways { private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.LongAdder> ALL = new java.util.concurrent.ConcurrentHashMap<>(); static { Runtime.getRuntime().addShutdownHook(new Thread(() -> ALL.forEach((k, v) -> System.err.println(\"TAKEN \" + v.sum() + \" \" + k)))); } static void n(String s) { ALL.computeIfAbsent(s, k -> new java.util.concurrent.atomic.LongAdder()).increment(); } }\n";
  static String counted(String s) {
    StringBuilder b = new StringBuilder(); String at = null; for (String l : s.split("\n", -1)) {
      if (l.startsWith("  static final class ") || l.startsWith("  abstract static class ")) { String[] w = l.trim().split(" "); at = l.contains(" extends Node {") ? w[3] : null; }
      if (at != null) for (String m : new String[] {"Value of(Frame f, int control) {", "int test(Frame f, int control) {", "long num(Frame f, int control) {"}) l = l.replace(m, m + " Ways.n(\"" + (at.equals("Other") ? "left to TLC" : at) + "\");"); b.append(l).append('\n'); } b.setLength(b.length() - 1); s = b.toString();
    s = s.replace("static Def whole(SemanticNode e, Tool t) { return applies(e) ?", "static Def whole(SemanticNode e, Tool t) { if (applies(e)) Ways.n(\"as a whole\"); return applies(e) ?");
    for (String[] w : WAYS) { int i = s.indexOf(w[1]); if (i < 0 || s.indexOf(w[1], i + 1) >= 0) throw new IllegalStateException("no longer there, or more than once: " + w[1]); s = s.substring(0, i) + w[2].replace("%s", "Ways.n(\"" + w[0] + "\")") + " " + s.substring(i); }
    String first = "  private static final SymbolNode[] NO_NAMES = {};\n"; if (!s.contains(first)) throw new IllegalStateException("no longer there: " + first); return s.replace(first, first + COUNT);
  }
  private static int run(Path out, String... c) throws Exception { return new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(out.toFile()).start().waitFor(); }
  public static void main(String[] a) throws Exception {
    String java = System.getProperty("java.home") + "/bin/java"; Path all = Files.createTempDirectory("taken"), classes = all.resolve("classes"), quick = all.resolve("Quick.java"), log = all.resolve("log");
    try {
      Files.createDirectories(classes); Files.writeString(quick, counted(Files.readString(Path.of("spec/tlc2/tool/impl/Quick.java")))); List<String> c = new ArrayList<>(List.of(java + "c", "-nowarn", "-d", classes.toString(), "-cp", a[0], quick.toString(), "tests/spec/InJava.java"));
      for (String r : new String[] {"spec", "overlay"}) try (var f = Files.walk(Path.of(r))) { f.map(Path::toString).filter(n -> n.endsWith(".java") && !n.endsWith("/Quick.java") && !n.startsWith("overlay/tlc2/overrides")).forEach(c::add); } if (run(log, c.toArray(new String[0])) != 0) throw new IllegalStateException(Files.readString(log));
      Path dir = Path.of(a[2]).toAbsolutePath(); List<String> l; try (var f = Files.list(dir)) { l = f.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.substring(0, n.length() - 4)).sorted().toList(); }
      Map<String, long[]> sum = new ConcurrentHashMap<>(); ExecutorService x = Executors.newFixedThreadPool(Integer.parseInt(a[3])); List<Future<?>> w = new ArrayList<>();
      for (String m : l) w.add(x.submit(() -> {
        List<String> o = new ArrayList<>(List.of("timeout", "60", java, "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xss16m")); o.addAll(Arrays.asList(a).subList(4, a.length)); o.addAll(List.of("-cp", classes + ":" + a[0], "InJava", a[1], "-workers", "1", "-fp", "1", "-seed", "1", "-noTE", "-metadir", all.resolve("m_" + m).toString(), m));
        Process p = new ProcessBuilder(o).directory(dir.toFile()).redirectErrorStream(true).start(); String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.ISO_8859_1); p.waitFor();
        for (String t : s.split("\n")) if (t.startsWith("TAKEN ")) { String[] f = t.split(" ", 3); long n = Long.parseLong(f[1]); sum.merge(f[2].trim(), new long[] {1, n}, (u, v) -> new long[] {u[0] + v[0], u[1] + v[1]}); } return null; }));
      for (Future<?> f : w) f.get(); x.shutdown(); System.out.println(l.size() + " models"); sum.entrySet().stream().sorted((u, v) -> Long.compare(v.getValue()[0], u.getValue()[0])).forEach(e -> System.out.printf("%7d models %12d times  %s%n", e.getValue()[0], e.getValue()[1], e.getKey()));
    } finally { try (var f = Files.walk(all)) { f.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
  }
}
