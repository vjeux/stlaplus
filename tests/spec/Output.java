import java.io.File; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*;
/**
 * Output TLC LIBRARY DIR JOBS [WHAT ...]: runs all models in DIR with TLC's own classes in the jar TLC and with each WHAT, and compares the exit code, all that is printed, and all states with their values. WHAT is `java:CLASSES` or `bin:PROGRAM`, with options in front of it: `-Dstla.compile=false,java:CLASSES`. TLC can have the CommunityModules behind it, with a colon: then a PROGRAM gets both on its class path.
 *
 * Each model runs in three ways (`-Dways=dump,plain,values`):
 * - `dump`: with TLC's `-dump`, which writes down all states. The compiler has no store of its own then, so this way alone doesn't check what most people use.
 * - `plain`: without it. What is printed has the numbers of states, but no values.
 * - `values`: without it, and with one more invariant, which says that a state is one of those that TLC has written with `-dump`. If it holds, and there are as many states as in TLC, all of them are the same. TLC runs this model, too: where it doesn't end as before, the values can't be compared like this, for example because TLC can't sort its own states.
 *
 * For each WHAT it says how many models are different, and in what: the exit code, a value, the states, their number, or only the text. Behind that stands how many states the code did in the two ways without `-dump`, and in how many models the values were compared. If the code did none, the round proves nothing about it.
 *
 * If something is different, TLC runs once more. If that run is like ours, it isn't counted as a difference, but named.
 * Both outputs of each difference are kept in a folder, which it prints (`-Dkeep=FOLDER`: this one).
 *
 * `-Dall=OPTIONS`: options for TLC and for all versions. `-Dworkers=4`: only the numbers and the states count, in any order; after an error, and with a view or a symmetry, only the numbers. A model with numbers by chance, a counter (`TLCSet`) or the time is left out: with several workers TLC doesn't come to the same states each time. `-Dnames=N`: so many names of models are printed. Times, numbers of processes and seeds are left out, and the chance of a collision, which the store leaves out where there is none.
 * With `-Derrors=true` and several workers it also counts which errors there are.
 * With another collector TLC's first warning is about that, and then no other one comes twice, see `Hush`: so all runs have the parallel one.
 * Java writes a file for each process with numbers about it, and warns if another process has that file. So it doesn't write any here.
 * An overflow of the stack, or a run that takes longer than 60 seconds, says nothing about the values, and counts apart.
 */
public class Output {
  /** What a run prints, how it ends, the states that `-dump` has written, in any order if there are several workers, how many states the code did, the file of `-dump` itself, and all that was printed. */
  record R(String text, int exit, String states, long code, String file, String raw) { boolean none() { return text.equals("late") || text.equals("deep"); } }
  static final String INVARIANT = "IsStateOfTLC"; static final int WORKERS = Integer.getInteger("workers", 1), MOST = 5000;
  private static final Pattern DROPPED = Pattern.compile("(TLC2 Version|Warning: Please run the Java VM, which|\\(Use the -nowarning|Running |Parsing |Semantic |Linting |Starting\\.\\.\\.|Finished in |  Estimates of the prob|  calculated |  based on|  because two|\\tat |\\t\\.\\.\\. \\d+ more|Progress\\().*");

  private static void delete(Path t) throws Exception { try (var w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }

  /** `ours`: a program that can count what its code does. */
  private static R run(List<String> command, String model, Path dir, boolean dump, boolean ours) throws Exception {
    Path t = Files.createTempDirectory("output"), o = t.resolve("out"), d = t.resolve("d.dump"), n = t.resolve("deopt"); List<String> l = new ArrayList<>(command); if (ours && !dump) l.add(1, "-Dstla.compile.deopt=" + n);
    if (dump) l.addAll(List.of("-dump", t.resolve("d").toString())); l.addAll(List.of("-workers", "" + WORKERS, "-fp", "1", "-seed", "1", "-noTE", "-metadir", t.resolve("m").toString(), model));
    try {
      Process p = new ProcessBuilder(l).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!p.waitFor(60, TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return new R("late", -1, null, 0, null, ""); }
      StringBuilder b = new StringBuilder(); boolean deep = false; List<String> lines = Files.readAllLines(o, StandardCharsets.ISO_8859_1);
      for (String s : lines) { deep |= s.contains("StackOverflowError") || s.contains("stack overflow"); if (!s.isBlank() && !DROPPED.matcher(s).matches()) b.append(s.replaceAll(" at \\([0-9-]+ [0-9:]+\\)| at [0-9-]+ [0-9:]+", "").replaceAll("/tmp/[^ ]*/", "")).append('\n'); }
      long code = 0; if (Files.exists(n)) for (String s : Files.readAllLines(n, StandardCharsets.ISO_8859_1)) if (s.startsWith("deopts: ")) code = Long.parseLong(s.split(" ")[1]); // all that code did, in the store and one by one; `total` of `-Dstla.compile.count` has only the first
      String states = Files.exists(d) ? Files.readString(d, StandardCharsets.ISO_8859_1) : null; return new R(deep ? "deep" : WORKERS > 1 ? several(b.toString()) : b.toString(), p.exitValue(), states == null || WORKERS == 1 ? states : chance(b, dir, model) ? null : sorted(states), code, states, String.join("\n", lines));
    } finally { delete(t); }
  }
  /** `-Derrors=true`: with several workers it counts, too, which errors there are, by the first line of each one and in any order. Only for models in which the workers can't come to other ones. */ private static final boolean ERRORS = Boolean.getBoolean("errors");
  private static String errors(String t) { return new TreeSet<>(t.lines().filter(l -> l.startsWith("Error: ") && !l.contains("behavior") && !l.contains("The error ")).toList()).toString(); }
  /** With several workers only what doesn't depend on who comes first: how many states there are. If a run ends with an error, only that. */
  private static String several(String t) { if (t.contains("Parsing or semantic analysis failed")) return t; if (t.contains("Error:")) return ERRORS ? errors(t) : "an error"; StringBuilder b = new StringBuilder(); t.lines().filter(l -> l.contains("states generated")).forEach(b::append); return b.toString(); }
  /** Something whose value depends on what others have done before, or on the time. */ private static final Pattern MOMENT = Pattern.compile("\\b(RandomElement|RandomSubset\\w*|TLCSet|TLCGet|TLCEval|JavaTime)\\b");
  private static boolean moment(Path dir, String model) throws Exception { try (var f = Files.list(dir)) { for (Path p : f.filter(q -> q.getFileName().toString().startsWith(model) && q.toString().endsWith(".tla")).toList()) if (MOMENT.matcher(Files.readString(p, StandardCharsets.ISO_8859_1)).find()) return true; } return false; }
  /** With several workers: whether it depends on the moment which states they find. After an error it does, and with a view or a symmetry the first state that somebody finds stands for all others of its kind. */
  private static boolean chance(CharSequence text, Path dir, String model) throws Exception { return WORKERS > 1 && (text.toString().contains("Error:") || Files.readString(dir.resolve(model + ".cfg"), StandardCharsets.ISO_8859_1).matches("(?s).*\\b(VIEW|SYMMETRY)\\b.*")); }
  private static String sorted(String states) { String[] l = states.split("State \\d+:"); Arrays.sort(l); return String.join("\n", l); }

  /** The model with the invariant, in a folder of its own; null if the states can't be written like this. */
  private static Path values(String model, Path dir, String states) throws Exception {
    if (states == null) return null; List<Map<String, String>> all = new ArrayList<>(); Pattern one = Pattern.compile("(?m)^(?:/\\\\ )?(\\w+) = ");
    for (String s : states.split("(?m)^State \\d+:.*$")) { if (s.isBlank()) continue; Map<String, String> v = new LinkedHashMap<>(); Matcher m = one.matcher(s); int from = -1; String name = null; while (m.find()) { if (name != null) v.put(name, s.substring(from, m.start()).strip()); name = m.group(1); from = m.end(); } if (name == null) return null; v.put(name, s.substring(from).strip()); all.add(v); }
    if (all.isEmpty() || all.size() > MOST) return null; List<String> names = new ArrayList<>(), rest = new ArrayList<>(); for (Map<String, String> v : all) if (!v.keySet().equals(all.get(0).keySet())) return null;
    // TLC sorts the set, and can't compare a number with a tuple. So the numbers come first: mostly they are different then, and nobody looks at the others.
    for (String n : all.get(0).keySet()) (all.stream().allMatch(v -> v.get(n).matches("-?\\d+")) ? names : rest).add(n); names.addAll(rest);
    Path t = Files.createTempDirectory("values"); StringJoiner j = new StringJoiner(",\n"); for (Map<String, String> v : all) { StringJoiner k = new StringJoiner(", ", "<<", ">>"); for (String n : names) k.add(v.get(n)); j.add(k.toString()); }
    Files.writeString(t.resolve(model + "Values.tla"), "---- MODULE " + model + "Values ----\nEXTENDS " + model + ", TLC\nStatesOfTLC == {\n" + j + "}\n" + INVARIANT + " == <<" + String.join(", ", names) + ">> \\in StatesOfTLC\n====\n", StandardCharsets.ISO_8859_1);
    Files.writeString(t.resolve(model + "Values.cfg"), "INVARIANT " + INVARIANT + "\n" + Files.readString(dir.resolve(model + ".cfg"))); return t;
  }
  private static String numbers(String t) { StringBuilder b = new StringBuilder(); t.lines().filter(l -> l.contains("distinct states found")).forEach(b::append); return b.toString(); }
  /** In what two runs are different; null if in nothing. */
  private static String difference(R tlc, R ours) {
    if (!ours.text.equals(tlc.text) && ours.text.contains("Invariant " + INVARIANT + " is violated")) return "a value"; if (ours.exit != tlc.exit) return "the exit code"; if (!Objects.equals(ours.states, tlc.states)) return "the states"; if (!numbers(ours.text).equals(numbers(tlc.text))) return "the number of states"; return ours.text.equals(tlc.text) ? null : "the text";
  }

  /** Both outputs of each difference are kept here, as they were printed: with another load the next run can be like TLC's again. `NAME.2.plain.tlc` and `NAME.2.plain.ours`: the second WHAT, without `-dump`. */ private static final Path KEPT = Path.of(System.getProperty("keep", System.getProperty("java.io.tmpdir") + "/output-" + ProcessHandle.current().pid()));
  private static void keep(String model, int what, String way, R tlc, R ours) throws Exception { Files.createDirectories(KEPT); for (R r : new R[] {tlc, ours}) Files.writeString(KEPT.resolve(model + "." + what + "." + way + (r == tlc ? ".tlc" : ".ours")), r.raw + "\nexit " + r.exit + "\n", StandardCharsets.ISO_8859_1); }
  /** For one model and one WHAT: what is different, whether TLC printed something else in its second run and then the same as ours, how many states the code did, whether the values were compared, and how many runs say nothing. */
  static final class Found { final Map<String, String> bad = new TreeMap<>(); boolean own; long code; boolean values; int none; }
  record Model(String end, Found[] of) {}
  /** All runs are in the folder of the models, and the paths here are those of whoever has started this. A class path can have several. */
  private static String here(String paths) { return Arrays.stream(paths.split(File.pathSeparator)).map(x -> Path.of(x).toAbsolutePath().normalize().toString()).collect(java.util.stream.Collectors.joining(File.pathSeparator)); }
  public static void main(String[] b) throws Exception {
    String[] a = b.clone(); a[0] = here(a[0]); a[1] = here(a[1]); for (int i = 4; i < a.length; i++) { int k = a[i].lastIndexOf(',') + 1, n = k + (a[i].startsWith("bin:", k) ? 4 : 5); a[i] = a[i].substring(0, n) + here(a[i].substring(n)); }
    String java = System.getProperty("java.home") + "/bin/java"; Path dir = Path.of(a[2]).toAbsolutePath(); List<String> all = new ArrayList<>(); try (var s = Files.list(dir)) { s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).sorted().forEach(n -> all.add(n.substring(0, n.length() - 4))); }
    if (WORKERS > 1) { int n = all.size(); List<String> l = new ArrayList<>(all); for (String m : l) if (moment(dir, m)) all.remove(m); if (all.size() < n) System.out.println((n - all.size()) + " of " + n + " models left out: numbers by chance, counters or the time"); }
    Set<String> ways = new HashSet<>(List.of(System.getProperty("ways", "dump,plain,values").split(","))); List<String> set = System.getProperty("all", "").isEmpty() ? List.of() : List.of(System.getProperty("all").split(",")), jvm = List.of("-XX:-UsePerfData", "-XX:+UseParallelGC", "-XX:ParallelGCThreads=1", "-XX:TieredStopAtLevel=1", "-Xss16m", "-DTLA-Library=" + dir);
    List<String> tlc = new ArrayList<>(List.of(java)); tlc.addAll(jvm); tlc.addAll(set); tlc.addAll(List.of("-cp", a[0], "tlc2.TLC")); List<List<String>> what = new ArrayList<>();
    for (int i = 4; i < a.length; i++) { List<String> c = new ArrayList<>(), o = new ArrayList<>(List.of(a[i].split(","))); String w = o.remove(o.size() - 1); if (w.startsWith("java:")) { c.add(java); c.addAll(jvm); c.addAll(set); c.addAll(o); c.addAll(List.of("-cp", w.substring(5) + ":" + a[0], "InJava", a[1])); } else { c.addAll(List.of(w.substring(4), "-Xss16m", "-XX:+UseParallelGC", "-DTLA-Library=" + dir)); c.addAll(set); c.addAll(o); if (a[0].contains(File.pathSeparator)) c.addAll(List.of("-cp", a[0])); c.add("tlc2.TLC"); } what.add(c); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.parseInt(a[3])); List<Future<Model>> f = new ArrayList<>();
    for (String m : all) f.add(x.submit(() -> {
      Found[] r = new Found[what.size()]; for (int i = 0; i < r.length; i++) r[i] = new Found(); boolean dumps = ways.contains("dump") || ways.contains("values"); R t = run(tlc, m, dir, dumps, false);
      if (t.none()) return new Model(t.text, r); if (t.text.contains("Parsing or semantic analysis failed")) return new Model("not parsed", r); R plain = new R(t.text, t.exit, null, 0, null, t.raw);
      Path v = ways.contains("values") && !chance(t.raw, dir, m) ? values(m, dir, t.file) : null; R w = v == null ? null : run(tlc, m + "Values", v, false, false); if (w != null && (w.none() || w.exit != t.exit || w.text.contains(INVARIANT) || !numbers(w.text).equals(numbers(t.text)))) w = null;
      try {
        for (int i = 0; i < r.length; i++) for (String way : new String[] {"dump", "plain", "values"}) {
          if (!ways.contains(way) || way.equals("values") && w == null) continue; R q = way.equals("values") ? run(what.get(i), m + "Values", v, false, true) : run(what.get(i), m, dir, way.equals("dump"), true); if (q.none()) { r[i].none++; continue; }
          R o = way.equals("dump") ? t : way.equals("plain") ? plain : w; String d = difference(o, q); if (d != null) {
            // Perhaps it is TLC that doesn't print the same each time: then it is no difference, but it gets a line of its own.
            R n = way.equals("values") ? run(tlc, m + "Values", v, false, false) : run(tlc, m, dir, way.equals("dump"), false); keep(m, i + 1, way, o, q); if (difference(n, q) == null) r[i].own = true; else r[i].bad.put(way, d); } r[i].code += q.code; r[i].values |= way.equals("values"); }
      } finally { if (v != null) delete(v); }
      return new Model("" + t.exit, r); }));
    Map<String, Integer> ends = new TreeMap<>(); for (Future<Model> g : f) ends.merge(g.get().end, 1, Integer::sum); x.shutdown(); System.out.println(all.size() + " models, how TLC ended: " + ends);
    if (Files.exists(KEPT)) System.out.println("both outputs of each difference: " + KEPT);
    for (int i = 0; i < what.size(); i++) {
      Map<String, Integer> kinds = new TreeMap<>(); List<String> names = new ArrayList<>(); int bad = 0, none = 0, values = 0; long code = 0; List<String> own = new ArrayList<>();
      for (int k = 0; k < all.size(); k++) { Found q = f.get(k).get().of[i]; code += q.code; none += q.none; if (q.values) values++; if (q.own) own.add(all.get(k)); if (q.bad.isEmpty()) continue; bad++; for (Map.Entry<String, String> e : q.bad.entrySet()) kinds.merge(e.getKey() + ": " + e.getValue(), 1, Integer::sum); if (names.size() < Integer.getInteger("names", 8)) names.add(all.get(k)); }
      System.out.println(a[i + 4].replaceAll("[^,:]*/", "") + ": " + bad + " different " + (bad == 0 ? "" : kinds + " " + names + " ") + "| the code did " + code + " states" + (code == 0 && (ways.contains("plain") || ways.contains("values")) ? ", so this proves nothing about it" : "") + ", values compared without -dump in " + values + " models" + (none > 0 ? ", " + none + " runs too deep or too late" : "") + (own.isEmpty() ? "" : "; TLC itself is different from one run to the next in " + own));
    }
  }
}
