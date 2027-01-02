package tlc2.tool.impl;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import tla2sany.semantic.*;

/**
 * UsualT DIR [NAME...]: whether the evaluator finds out the same about each specification in the usual start of TLC as with `-noTE`. Without `-noTE`, TLC brings `_TLCTrace` along, which prints, counts and asks for the level. If that counted for the specification, no definition would keep an answer and calls would go the long way: that only costs time,
 * so no output shows it, and the other way round, a module of the specification that doesn't count could give a wrong value.
 *
 * For each model the tool is made twice, each time in a process of its own, and both have to say the same: for the whole specification (`Tool.hushed` and so on), at the moment when the constants begin and when the tool is ready; and for each definition and each name of a LET in all modules that a run with `-noTE` has (`still`, `closed`, `solid`).
 * With `_POSSIBLE`, TLC makes a module of its own later, and in the usual start that one finds `TLCExt` there already. So these models can be different, and are only counted.
 *
 *   java -cp CLASSES:tests-classes:tla2tools.jar:... tlc2.tool.impl.UsualT tests/spec/found
 *
 * It ends with 1 if something is different, or if in no model anything was left out: then the test says nothing.
 */
public class UsualT {
  private static String whole(final Tool t, final String when) { final StringBuilder b = new StringBuilder(when); for (final String n : new String[] {"hushed", "loud", "hands", "calm", "bare", "settled", "guests"}) try { final var f = Tool.class.getDeclaredField(n); f.setAccessible(true); b.append(' ').append(n).append(' ').append(f.get(t)); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } return b.toString(); }
  /** One tool, in this process: writes what is known to OUT. */
  private static void one(final Path out, final String name, final boolean usual) throws Exception {
    final Map<String, Object> params = new HashMap<>(); if (usual) params.put(ParameterizedSpecObj.POST_CONDITIONS, new ArrayList<>(List.of(new ParameterizedSpecObj.PostCondition("_TLCTrace", "_TLCTraceSilent", "_TLCTraceFile", "none"))));
    tlc2.util.FP64.Init(1); util.ToolIO.out = new PrintStream(OutputStream.nullOutputStream()); final PrintStream o = System.out; System.setOut(util.ToolIO.out); final List<String> l = new ArrayList<>(); final FastTool t; try { t = new FastTool(name, name, new util.SimpleFilenameToStream(), params); } catch (Throwable e) { Files.writeString(out, "no tool: " + e.getClass().getName()); return; }
    final var spec = t.getSpecProcessor().getSpecObj(); final ModuleNode[] files = spec.getExternalModuleTable().getModuleNodes(), all = Tool.modules(files); l.add("left out " + (all.length - Tool.modules(Stirs.own(files, spec)).length)); l.add(whole(t, "ready:"));
    for (final ModuleNode m : all) {
      final String n = m.getName() + "!"; for (final OpDefNode d : m.getOpDefs()) if (d.getBody() != null) { l.add(n + mark(d)); lets(d.getBody(), n, l, Collections.newSetFromMap(new IdentityHashMap<>())); } for (final ThmOrAssumpDefNode d : m.getThmOrAssDefs()) l.add(n + mark(d));
    }
    // With `-noTE` every module belongs to the specification, also one inside of another one. So if any definition has its mark, all have one, but for those that get an operator. This sees a mistake that is the same in both starts.
    if (!usual) { boolean any = false; for (final ModuleNode m : all) for (final OpDefNode d : m.getOpDefs()) any |= d.closed != 0; if (any) for (final ModuleNode m : all) for (final OpDefNode d : m.getOpDefs()) if (d.getBody() != null && d.closed == 0 && Arrays.stream(d.getParams()).allMatch(p -> p.getArity() == 0)) l.add("no mark: " + m.getName() + "!" + d.getName()); }
    t.constants(files, spec); l.add(whole(t, "constants:")); // as `SpecProcessor` does before it works them out
    Files.write(out, l); System.setOut(o);
  }
  private static String mark(final SymbolNode d) { return d.getName() + " at " + d.getLocation() + ": still " + d.still + ", closed " + d.closed + ", solid " + d.solid; }
  private static void lets(final SemanticNode e, final String n, final List<String> l, final Set<Object> had) {
    if (e == null || !had.add(e)) return; if (e instanceof LetInNode) for (final OpDefNode d : ((LetInNode) e).getLets()) { l.add(n + "LET " + d.getName() + " at " + d.getLocation() + ": still " + d.still); lets(d.getBody(), n, l, had); }
    final SemanticNode[] c = e.getChildren(); if (c != null) for (final SemanticNode x : c) lets(x, n, l, had);
  }

  /** The class path of this process. The others run in the folder of the models, so nothing in it may depend on where this one was started. */
  private static final String PATH = String.join(File.pathSeparator, Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(x -> Path.of(x).toAbsolutePath().toString()).toList());
  private static List<String> run(final Path d, final String name, final boolean usual) throws Exception {
    final Path o = Files.createTempFile("usual", ".txt"); final List<String> c = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx1g", "-Xss16m", "-cp", d + File.pathSeparator + PATH, "tlc2.tool.impl.UsualT", "-one", o.toString(), name, "" + usual));
    try { final Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly(); return List.of("late"); } return Files.readAllLines(o); } finally { Files.delete(o); }
  }
  /** What is different, or null. `a`: with `-noTE`. */
  private static String different(final List<String> a, final List<String> b) {
    final Set<String> modules = new HashSet<>(); for (final String s : a) if (s.indexOf('!') > 0) modules.add(s.substring(0, s.indexOf('!') + 1)); final Set<String> x = new TreeSet<>(a), y = new TreeSet<>(); for (final String s : b) if (s.indexOf('!') < 0 || modules.contains(s.substring(0, s.indexOf('!') + 1))) y.add(s);
    x.removeIf(s -> s.startsWith("left out")); y.removeIf(s -> s.startsWith("left out")); if (x.equals(y)) return null; for (final String s : a) if (s.startsWith("no mark: ")) return s; final List<String> p = new ArrayList<>(x), q = new ArrayList<>(y); p.removeAll(y); q.removeAll(x); return "with -noTE " + (p.isEmpty() ? "nothing more" : p.get(0)) + ", in the usual start " + (q.isEmpty() ? "nothing more" : q.get(0));
  }
  public static void main(final String[] a) throws Exception {
    if (a[0].equals("-one")) { one(Path.of(a[1]), a[2], Boolean.parseBoolean(a[3])); System.exit(0); }
    final Path d = Path.of(a[0]).toAbsolutePath(); List<String> names = List.of(a).subList(1, a.length); if (names.isEmpty()) try (var f = Files.list(d)) { names = f.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.substring(0, n.length() - 4)).filter(n -> Files.exists(d.resolve(n + ".tla"))).sorted().toList(); }
    final ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", Math.max(1, Runtime.getRuntime().availableProcessors() / 4))); final Map<String, Future<List<List<String>>>> r = new LinkedHashMap<>(); for (final String n : names) r.put(n, x.submit(() -> List.of(run(d, n, false), run(d, n, true))));
    int same = 0, bad = 0, none = 0, possible = 0, left = 0; long lines = 0;
    for (final var e : r.entrySet()) {
      final List<String> p = e.getValue().get().get(0), q = e.getValue().get().get(1); if (p.size() < 2 || q.size() < 2) { if (p.equals(q)) { none++; System.out.println(e.getKey() + ": " + p.stream().findFirst().orElse("nothing")); } else { bad++; System.out.println(e.getKey() + ": DIFFERENT: " + p.stream().findFirst().orElse("nothing") + " and " + q.stream().findFirst().orElse("nothing")); } continue; }
      if (!q.get(0).equals("left out 0")) left++; lines += p.size(); final String s = different(p, q); if (s == null) same++; else if (Files.readString(d.resolve(e.getKey() + ".cfg")).contains("_POSSIBLE")) possible++; else { bad++; System.out.println(e.getKey() + ": DIFFERENT: " + s); }
    }
    x.shutdown(); System.out.println(names.size() + " models: " + same + " the same, " + bad + " different, " + possible + " others with _POSSIBLE, " + none + " without a tool; " + lines + " marks compared; in " + left + " models something was left out"); if (bad > 0 || left == 0) System.exit(1); System.exit(0);
  }
}
