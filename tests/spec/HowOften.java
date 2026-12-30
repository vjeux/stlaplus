import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.function.*; import java.util.regex.*; import java.util.stream.*;
/**
 * HowOften JAR PROGRAM[,PROGRAM...] DIR TIMES [OPTION...]: how often each model in DIR ends in which way, with Java's TLC and with each PROGRAM: the path of sTLA+, or a directory with the classes of the compiler and `libmachine.so` (see `InJava`). With several workers it depends on the timing which error TLC reports first, whether another one comes behind it, and with which exit code it ends (see `Turns`). So one run says nothing, and the
 * shares are compared instead. An end is the exit code and the first line of each error, in order. OPTION goes to all programs. One can have options of its own, with a `+` in front of each: `stla,stla+-Dstla.turns=2`.
 *
 * A model runs with the numbers of workers that it has in a line `\* workers: 2 4`, else with 4 and 8. For each of them the output has some lines if the most common end of a program is another one than TLC's, or if the shares are more than half apart: that is half the sum of all differences, so 0 for equal shares and 1 if no end comes in both. `-Dall=true` shows all of
 * them. "new" stands behind a program that had an end which TLC never had.
 * Behind that stand the sums, one line for each program, and then what all models say together, see below. The exit code is 1 if a model ends in one way in at least nine of ten runs of TLC, and in at most half of those of PROGRAM.
 *
 * All models together: a small shift doesn't show in one model with twenty runs, but it does in the sum of many. So each run is taken apart: the exit code, how many errors there are, the first one and those behind it, whether there is a trace behind the first one and how it ends (back to a state, stuttering), whether the last lines are there, and at
 * exit code 0 whether the numbers of states are the most common ones of TLC. For each of these there is a line with its share in TLC and in the program, as a mean over all models, with the difference, the standard error of that, and the three models with the largest differences. The same for the logarithms of some numbers: the distinct states at the
 * end, the states on the queue, the length of the first trace, the warnings. A line gets a `!` if the difference is more than four standard errors: with some thirty lines that hardly ever comes by chance. The others are left out, but for `-Dall=true`. The runs of a model must not depend on each other, and TLC has to run at the same time, on the same machine.
 * With `-Dbase=1` all others, and TLC, are compared with the first program there, and not with TLC: for two versions, or for one with another option.
 * Then come the ends that TLC has so often that it can't be chance (less than one in a thousand) if the program never has them.
 *
 * With `-Dstates=true` the numbers of generated and of distinct states are a part of an end. Without an error they are the only thing that a run can have in another way.
 *
 * With `-Dtraces=true` TLC also goes through each trace again, both its own and those of the programs: the first state has to be an initial one, each other one a next state of the one before, also the one to which it goes back at the end. If an invariant is violated, that has to be so in the last state and in no other (with `-continue`, where TLC goes on behind such states, only in the last one), and if there is a deadlock, the last
 * state has to be the only one without a next one. With several workers a trace is put together from what all of them have written, and nobody can compare its text. That needs `Init` and `Next` as names of the two, or INIT and NEXT in the configuration, and no ALIAS. What can't be checked, for example because a value depends on chance, is counted, and no more.
 *
 * `-Dtlc="-continue -difftrace"` gives options to TLC and to all programs, behind the class. OPTION only goes to the programs, in front of it.
 *
 * The command lines of the first runs stand at the top, as they are: an option that somebody has added on the way changes what a round says.
 *
 * With `-Djobs=N` there are N runs at a time, 8 without it. Other work on the machine changes the shares, of TLC as well.
 */
public class HowOften {
  static String end(int code, String text) {
    List<String> l = new ArrayList<>(); for (String s : text.split("\n")) if (s.startsWith("Error: ") && !s.startsWith("Error: The behavior") && !s.startsWith("Error: The following behavior") && !s.startsWith("Error: TLC threw")) { s = s.substring(7).replaceAll("\\d+", "#"); l.add(s.length() > 48 ? s.substring(0, 48) : s); } return code + " " + String.join("; ", l);
  }
  /** What a run has: 1 for each thing that it has, by its name, the logarithms of some numbers, and its traces with the line of the error in front of each. */
  static final class Run {
    final String end; final Map<String, Double> has = new HashMap<>(), logs = new HashMap<>(); String numbers = ""; final List<String> traces = new ArrayList<>();
    Run(String e) { end = e; has.put(e.equals("too late") ? e : "exit code " + e.split(" ")[0], 1.); }
  }
  private static final String FIRST = "first error: ", BEHIND = "behind another error: "; private static final Pattern NUMBERS = Pattern.compile("(\\d+) states generated, (\\d+) distinct states found, (\\d+) states left on queue\\.");
  static Run taken(int code, String text) {
    String found = ""; if (Boolean.getBoolean("states")) { Matcher m = NUMBERS.matcher(text.replace(",", "").replace("generated ", "generated, ")); while (m.find()) found = ", " + m.group(1) + " states generated, " + m.group(2) + " distinct"; } Run r = new Run(end(code, text) + found); String[] all = end(code, text).substring(end(code, text).indexOf(' ') + 1).split("; "); int n = all[0].isEmpty() ? 0 : all.length; r.has.put(n + (n == 1 ? " error" : " errors"), 1.); for (int i = 0; i < n; i++) r.has.put((i == 0 ? FIRST : BEHIND) + all[i], 1.);
    if (!text.contains("\nFinished in ")) r.has.put("the last line isn't there", 1.); long w = text.lines().filter(l -> l.startsWith("Warning: ")).count(); r.logs.put("warnings", Math.log1p(w)); if (text.contains("for the current state space")) r.has.put("temporal properties are checked in between", 1.);
    Matcher m = NUMBERS.matcher(text.replace(",", "").replace("generated ", "generated, ")); String last = null; while (m.find()) last = m.group(); if (last != null) { m = NUMBERS.matcher(last); m.find(); if (code == 0) r.numbers = m.group(1) + " " + m.group(2); r.logs.put("distinct states at the end", Math.log1p(Long.parseLong(m.group(2)))); if (code != 0) r.logs.put("states left on the queue", Math.log1p(Long.parseLong(m.group(3)))); }
    // A trace is what stands between its first state and an empty line behind the last one. The error is the last one in front of it.
    String error = ""; StringBuilder b = null; int states = 0; List<Integer> lengths = new ArrayList<>(); List<String> ends = new ArrayList<>(); String how = "";
    for (String l : (text + "\nError: ").split("\n")) {
      if (l.startsWith("State 1: ") || b != null && l.matches("(Error|Finished|Progress|Checking|Warning|\\d+ states generated)\\b.*")) { if (b != null) { r.traces.add(error + "\n" + b); lengths.add(states); ends.add(how); } b = null; states = 0; how = "the first trace ends with its last state"; }
      if (l.startsWith("State 1: ")) b = new StringBuilder(); if (l.startsWith("Error: ") && !l.startsWith("Error: The behavior") && !l.startsWith("Error: The following behavior")) error = l.substring(7); if (b == null) continue;
      if (l.matches("State \\d+: Stuttering")) how = "the first trace ends with stuttering"; else if (l.startsWith("State ")) states++; if (l.startsWith("Back to state")) how = "the first trace goes back to a state"; b.append(l).append('\n');
    }
    if (n > 0) r.has.put(lengths.isEmpty() ? "an error without a trace" : ends.get(0), 1.); if (!lengths.isEmpty()) r.logs.put("length of the first trace", Math.log1p(lengths.get(0))); if (lengths.size() > 1) r.has.put("more than one trace", 1.); return r;
  }

  // ---------------------------------------------------------------- traces

  /** The configuration's lines with constants; null if it has something that changes what a trace shows. */
  private static String constants(String cfg) {
    StringBuilder b = new StringBuilder(); boolean in = false; for (String l : cfg.replaceAll("(?s)\\(\\*.*?\\*\\)", " ").replaceAll("\\\\\\*[^\n]*", "").replaceAll("\\b(CONSTANTS?|INIT|NEXT|SPECIFICATION|INVARIANTS?|PROPERT(?:Y|IES)|CONSTRAINTS?|ACTION_CONSTRAINTS?|VIEW|SYMMETRY|ALIAS|POSTCONDITION|CHECK_DEADLOCK)\\b", "\n$1").split("\n")) {
      if (l.startsWith("ALIAS")) return null; if (l.matches("(CONSTANTS?|INIT|NEXT|SPECIFICATION|INVARIANTS?|PROPERT(Y|IES)|CONSTRAINTS?|ACTION_CONSTRAINTS?|VIEW|SYMMETRY|POSTCONDITION|CHECK_DEADLOCK)\\b.*")) in = l.startsWith("CONSTANT"); if (in) b.append(l).append('\n');
    } return b.toString();
  }
  private static String named(String cfg, String key, String other) { Matcher m = Pattern.compile("(?m)^\\s*" + key + "\\s+(\\w+)").matcher(cfg); return m.find() ? m.group(1) : other; }
  /** Whether TLC comes from each state of a trace to the next one: "right", what is wrong, or why nobody knows. */
  static String follows(String jvm, String jar, Path dir, String name, String trace) throws Exception {
    String cfg = Files.readString(dir.resolve(name + ".cfg")), con = constants(cfg), error = trace.substring(0, trace.indexOf('\n')), init = named(cfg, "INIT", "Init"), next = named(cfg, "NEXT", "Next"), tla = Files.readString(dir.resolve(name + ".tla")); if (con == null) return "unknown: an alias";
    for (String x : new String[] {init, next}) if (!Pattern.compile("(?m)^\\s*" + x + "\\s*==").matcher(tla).find()) return "unknown: no " + x;
    List<Map<String, String>> all = new ArrayList<>(); int back = 0; boolean still = false; Pattern one = Pattern.compile("(?m)^(?:/\\\\ )?(\\w+) = ");
    for (String s : trace.substring(trace.indexOf('\n') + 1).split("(?m)^(?=State \\d+: |Back to state \\d+)")) {
      if (s.isBlank()) continue; if (s.startsWith("Back to state ")) { back = Integer.parseInt(s.substring(14).replaceAll("(?s)\\D.*", "")); continue; } if (s.matches("(?s)State \\d+: Stuttering.*")) { still = true; continue; }
      Map<String, String> v = new LinkedHashMap<>(); String q = s.substring(s.indexOf('\n') + 1); int gap = q.indexOf("\n\n"); if (gap >= 0) q = q.substring(0, gap); /* a postcondition can print behind it */ Matcher m = one.matcher(q); int from = -1; String n = null; while (m.find()) { if (n != null) v.put(n, q.substring(from, m.start()).strip()); n = m.group(1); from = m.end(); } if (n == null) return "unknown: a state without values"; v.put(n, q.substring(from).strip()); if (v.containsValue("null")) return "unknown: a state that is not complete"; all.add(v);
    }
    // With a view or a symmetry TLC goes back to a state that only counts as the same. `[]P` as a PROPERTY is called an invariant, too, but nobody can ask for that by its name.
    if (all.isEmpty()) return "unknown: no states"; int n = all.size(); if (back > n) return "goes back to state " + back + " of " + n; boolean alike = Pattern.compile("(?m)^\\s*(VIEW|SYMMETRY)\\b").matcher(cfg).find(); if (back > 0 && !alike) all.add(all.get(back - 1)); List<String> vars = new ArrayList<>(all.get(0).keySet()); for (Map<String, String> v : all) if (!v.keySet().equals(all.get(0).keySet())) return "other variables in one of the states";
    String inv = error.matches("Invariant \\w+ is violated.*") ? error.split(" ")[1] : null; if (inv != null && !Pattern.compile("(?m)^\\s*INVARIANTS?\\b[^A-Z]*(?:\\w+\\s+)*?" + inv + "\\b").matcher(cfg).find()) inv = null;
    boolean dead = error.startsWith("Deadlock reached"), on = TLC.contains("-continue"); int k = all.size(); StringBuilder b = new StringBuilder("---- MODULE HowOftenTrace ----\nEXTENDS " + name + ", TLC\nVARIABLE howOften\nHowOftenStates == <<"); StringJoiner j = new StringJoiner(",\n"); for (Map<String, String> v : all) { StringJoiner t = new StringJoiner(", ", "<<", ">>"); for (String x : vars) t.add(v.get(x)); j.add(t.toString()); }
    b.append(j).append(">>\nHowOftenInit == howOften = 1"); for (int i = 0; i < vars.size(); i++) b.append(" /\\ ").append(vars.get(i)).append(" = HowOftenStates[1][").append(i + 1).append("]"); b.append(" /\\ ").append(init).append("\nHowOftenNext == howOften < ").append(k).append(" /\\ howOften' = howOften + 1"); for (int i = 0; i < vars.size(); i++) b.append(" /\\ ").append(vars.get(i)).append("' = HowOftenStates[howOften + 1][").append(i + 1).append("]");
    b.append(" /\\ ").append(next).append("\nHowOftenEnd == howOften < ").append(n).append(" \\/ ~ENABLED ").append(next).append("\nHowOftenOpen == howOften = ").append(n).append(" \\/ ENABLED ").append(next).append(inv == null ? "" : "\nHowOftenLast == howOften < " + n + " \\/ " + inv).append("\n====\n"); Path d = Files.createTempDirectory("howtrace");
    try {
      Files.writeString(d.resolve("HowOftenTrace.tla"), b); Files.writeString(d.resolve("HowOftenTrace.cfg"), con + "\nINIT HowOftenInit\nNEXT HowOftenNext\nCHECK_DEADLOCK FALSE\n" + (inv != null ? "INVARIANT " + (on ? "HowOftenLast" : inv) + "\n" : dead ? "INVARIANTS HowOftenEnd HowOftenOpen\n" : "")); Path o = d.resolve("out");
      Process p = new ProcessBuilder(jvm, "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xss16m", "-DTLA-Library=" + dir, "-cp", jar, "tlc2.TLC", "-noTE", "-workers", "1", "-metadir", d.resolve("states").toString(), "HowOftenTrace").directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return "unknown: it takes too long"; }
      String out = Files.readString(o, StandardCharsets.ISO_8859_1); int code = p.exitValue(); Matcher m = NUMBERS.matcher(out); long found = 0; while (m.find()) found = Long.parseLong(m.group(2)); boolean broken = code == 12 || code == 10;
      if (code != 0 && !broken) return "unknown: " + out.lines().filter(l -> l.startsWith("Error: ") || l.startsWith("***") || l.startsWith("Unknown")).findFirst().orElse("exit code " + code); if (inv != null && !broken && found == k) return on ? "the invariant holds in the last state" : "the invariant holds in all of its states"; if (dead && broken) return "the last state has a next one, or another one has none";
      if (inv != null && broken) return found == n ? "right" : "the invariant doesn't hold in state " + found + " of " + n; return found == k ? "right" : found == 0 ? "the first state is no initial one" : "state " + (found + 1) + " of " + k + " is no next state";
    } finally { try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } }
  }

  /** `-Dtlc="-continue -difftrace"`: options of TLC for all of them. */ private static final List<String> TLC = Arrays.stream(System.getProperty("tlc", "").split(" ")).filter(o -> !o.isEmpty()).toList();
  private static final Set<String> SHOWN = ConcurrentHashMap.newKeySet();
  static Run run(List<String> c, Path dir, String name, int workers) throws Exception {
    Path t = Files.createTempDirectory("howoften"); try {
      List<String> a = new ArrayList<>(c); a.addAll(TLC); a.addAll(List.of("-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-metadir", t.resolve("states").toString(), name)); Path o = t.resolve("out"); if (SHOWN.add(String.join(" ", c))) synchronized (SHOWN) { System.out.println("started: " + String.join(" ", a)); }
      Process p = new ProcessBuilder(a).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return new Run("too late"); } return taken(p.exitValue(), Files.readString(o, StandardCharsets.ISO_8859_1));
    } finally { try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } }
  }
  static String most(Map<String, Integer> m) { return m.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey(); }
  static String show(Map<String, Integer> m) { return m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(e -> e.getValue() + " times " + e.getKey()).collect(Collectors.joining(", ")); }
  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[2]).toAbsolutePath(); int times = Integer.parseInt(a[3]); String jvm = System.getProperty("java.home") + "/bin/java"; List<String> who = new ArrayList<>(List.of("TLC")), options = Arrays.asList(a).subList(4, a.length); List<List<String>> runs = new ArrayList<>(List.of(List.of(jvm, "-XX:+UseParallelGC", "-cp", a[0], "tlc2.TLC")));
    for (String w : a[1].split(",")) { List<String> c = new ArrayList<>(), own = new ArrayList<>(List.of(w.split("\\+"))); String p = own.remove(0); if (Files.isDirectory(Path.of(p))) { c.addAll(List.of(jvm, "-XX:+UseParallelGC", "-Dstla.compile=true")); c.addAll(options); c.addAll(own); c.addAll(List.of("-cp", p + java.io.File.pathSeparator + a[0], "InJava", p + "/libmachine.so")); } else { c.add(p); c.addAll(options); c.addAll(own); c.add("tlc2.TLC"); } runs.add(c); who.add(Path.of(p).getFileName() + (own.isEmpty() ? "" : " " + String.join(" ", own))); }
    List<String> names; try (Stream<Path> s = Files.list(dir)) { names = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.substring(0, n.length() - 4)).sorted().toList(); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); Map<String, List<List<Future<Run>>>> all = new LinkedHashMap<>();
    for (String n : names) { String w = Files.readAllLines(dir.resolve(n + ".tla")).stream().filter(l -> l.startsWith("\\* workers: ")).map(l -> l.substring(12).trim()).findFirst().orElse("4 8"); for (String k : System.getProperty("workers", w).split(" ")) { List<List<Future<Run>>> l = new ArrayList<>(); for (List<String> r : runs) l.add(new ArrayList<>()); all.put(n + ", " + k + " workers", l); } }
    // In turns, so that other work on the machine meets all of them.
    for (int i = 0; i < times; i++) for (var e : all.entrySet()) { String[] k = e.getKey().split("[ ,]+"); for (int j = 0; j < runs.size(); j++) { List<String> c = runs.get(j); e.getValue().get(j).add(x.submit(() -> run(c, dir, k[0], Integer.parseInt(k[1])))); } }
    int n = runs.size(), wrong = 0; int[] same = new int[n], bad = new int[n], fresh = new int[n]; double[] far = new double[n];
    for (var e : all.entrySet()) {
      List<Map<String, Integer>> m = new ArrayList<>(); for (List<Future<Run>> l : e.getValue()) { Map<String, Integer> c = new TreeMap<>(); for (Future<Run> f : l) c.merge(f.get().end, 1, Integer::sum); m.add(c); }
      Map<String, Integer> p = m.get(0); String top = most(p); boolean show = Boolean.getBoolean("all"); StringBuilder b = new StringBuilder(e.getKey() + ":\n  TLC: " + show(p));
      for (int j = 1; j < n; j++) {
        Map<String, Integer> q = m.get(j); Set<String> ends = new TreeSet<>(p.keySet()); ends.addAll(q.keySet()); double d = 0; for (String s : ends) d += Math.abs(p.getOrDefault(s, 0) - q.getOrDefault(s, 0)) / 2. / times; far[j] += d; boolean eq = p.getOrDefault(most(q), 0).equals(p.get(top)), no = p.get(top) >= .9 * times && q.getOrDefault(top, 0) <= .5 * times, more = !p.keySet().containsAll(q.keySet());
        if (eq) same[j]++; if (no) bad[j]++; if (more) fresh[j]++; show |= !eq || d > .5; b.append(String.format("%n  %s: %s; %.2f apart%s%s", who.get(j), show(q), d, more ? ", new" : "", no ? ", WRONG" : ""));
      }
      if (show) System.out.println(b);
    }
    System.out.println(all.size() + " models and numbers of workers, " + times + " times each"); for (int j = 1; j < n; j++) { wrong += bad[j]; System.out.printf("%s: %d have TLC's most common end, the shares are %.3f apart, %d have an end that TLC never had, %d are wrong%n", who.get(j), same[j], far[j] / Math.max(1, all.size()), fresh[j], bad[j]); }
    Map<String, List<List<Run>>> got = new LinkedHashMap<>(); for (var e : all.entrySet()) { List<List<Run>> l = new ArrayList<>(); for (List<Future<Run>> f : e.getValue()) { List<Run> r = new ArrayList<>(); for (Future<Run> g : f) r.add(g.get()); l.add(r); } got.put(e.getKey(), l); }
    // At exit code 0 the numbers that TLC has most often are something that a run has or not.
    for (List<List<Run>> l : got.values()) { Map<String, Integer> c = new TreeMap<>(); for (Run r : l.get(0)) if (!r.numbers.isEmpty()) c.merge(r.numbers, 1, Integer::sum); if (!c.isEmpty()) { String top = most(c); for (List<Run> q : l) for (Run r : q) if (!r.numbers.isEmpty()) r.has.put(r.numbers.equals(top) ? "exit code 0 with TLC's numbers of states" : "exit code 0 with other numbers of states", 1.); } }
    int base = Integer.getInteger("base", 0); for (int j = 0; j < n; j++) if (j != base && (j > 0 || base > 0)) { System.out.println("\nAll models together, " + who.get(base) + " and " + who.get(j) + ":"); together(got, base, j, r -> r.has, true); together(got, base, j, r -> r.logs, false); missing(got, base, j, times, who.get(base)); }
    if (Boolean.getBoolean("traces")) {
      Map<String, Future<String>> known = new LinkedHashMap<>(); for (var e : got.entrySet()) { String m = e.getKey().split(",")[0]; for (List<Run> q : e.getValue()) for (Run r : q) for (String t : r.traces) known.computeIfAbsent(m + "\n" + t, k -> x.submit(() -> follows(jvm, a[0], dir, m, t))); }
      System.out.println("\nTraces, " + known.size() + " different ones:"); for (int j = 0; j < n; j++) { int good = 0, open = 0, no = 0; Map<String, Integer> why = new TreeMap<>(), kinds = new TreeMap<>(); Set<String> odd = new LinkedHashSet<>(); for (var e : got.entrySet()) { String m = e.getKey().split(",")[0]; for (Run r : e.getValue().get(j)) for (String t : r.traces) { String w = known.get(m + "\n" + t).get(); if (w.equals("right")) good++; else if (w.startsWith("unknown")) { open++; why.merge(w, 1, Integer::sum); } else { no++; kinds.merge(w.replaceAll("\\d+", "#"), 1, Integer::sum); odd.add(m + ": " + w); } } }
        System.out.println("  " + who.get(j) + ": " + good + " are right, " + no + " are wrong" + (kinds.isEmpty() ? "" : " " + kinds) + ", " + open + " can't be checked" + (why.isEmpty() ? "" : " " + why)); odd.stream().limit(10).forEach(s -> System.out.println("    " + s)); if (j > 0) wrong += no; }
    }
    x.shutdown(); System.exit(wrong > 0 ? 1 : 0);
  }
  private static double mean(List<Double> l) { double s = 0; for (double v : l) s += v; return s / l.size(); }
  /** The square of the standard error of the mean. */ private static double error(List<Double> l) { double m = mean(l), s = 0; for (double v : l) s += (v - m) * (v - m); return l.size() < 2 ? 0 : s / (l.size() - 1) / l.size(); }
  /** The shares, or the logarithms, as a mean over all models. A model without a number in some runs of one side has these left out, and counts only if both sides have it. */
  static void together(Map<String, List<List<Run>>> got, int base, int j, Function<Run, Map<String, Double>> of, boolean share) {
    Set<String> names = new TreeSet<>(); for (List<List<Run>> l : got.values()) for (int i : new int[] {base, j}) for (Run r : l.get(i)) names.addAll(of.apply(r).keySet()); boolean show = Boolean.getBoolean("all"); int quiet = 0;
    for (String s : names) {
      double p = 0, q = 0, v = 0; int n = 0; List<Map.Entry<Double, String>> by = new ArrayList<>();
      for (var e : got.entrySet()) { List<List<Double>> c = new ArrayList<>(); for (int i : new int[] {base, j}) { List<Double> l = new ArrayList<>(); for (Run r : e.getValue().get(i)) { Double d = of.apply(r).get(s); if (d != null) l.add(d); else if (share) l.add(0.); } c.add(l); } if (c.get(0).isEmpty() || c.get(1).isEmpty()) continue; double f = mean(c.get(0)), g = mean(c.get(1)); n++; p += f; q += g; v += error(c.get(0)) + error(c.get(1)); by.add(Map.entry(g - f, e.getKey().replace(" workers", ""))); }
      if (n == 0) continue; double d = (q - p) / n, e = Math.sqrt(v) / n; boolean far = Math.abs(d) > 4 * e && Math.abs(d) > 1e-9; if (!far && !show) { quiet++; continue; } by.sort(Comparator.comparingDouble(k -> -Math.abs(k.getKey()))); String most = by.stream().limit(3).filter(k -> Math.abs(k.getKey()) > 1e-9).map(k -> String.format(share ? "%s %+.0f %%" : "%s %+.0f %%", k.getValue(), share ? 100 * k.getKey() : 100 * Math.expm1(k.getKey()))).collect(Collectors.joining(", "));
      System.out.printf(share ? "%s %s: %.1f %% and %.1f %%, %+.1f with an error of %.1f; %s%n" : "%s %s: %.1f and %.1f, %+.1f %% with an error of %.1f; %s%n", far ? "!" : " ", s, share ? 100 * p / n : Math.expm1(p / n), share ? 100 * q / n : Math.expm1(q / n), share ? 100 * d : 100 * Math.expm1(d), share ? 100 * e : 100 * Math.expm1(e), most);
    }
    if (quiet > 0) System.out.println("  " + quiet + (share ? " shares" : " numbers") + " with no more than four times the error");
  }
  /** Ends that TLC has, and the program should have had by now. */
  static void missing(Map<String, List<List<Run>>> got, int base, int j, int times, String who) {
    for (var e : got.entrySet()) { Map<String, Integer> c = new TreeMap<>(); for (Run r : e.getValue().get(base)) c.merge(r.end, 1, Integer::sum); Set<String> ours = new HashSet<>(); for (Run r : e.getValue().get(j)) ours.add(r.end); for (var k : c.entrySet()) if (!ours.contains(k.getKey()) && Math.pow(1 - (double) k.getValue() / times, times) < .001) System.out.println("  never in " + e.getKey() + ", in " + who + " " + k.getValue() + " times: " + k.getKey()); }
  }
}
