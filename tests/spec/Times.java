import java.nio.file.*; import java.util.*; import java.util.regex.*;
/**
 * Times PROGRAM KINDS FILE...: where a program built with `--symbols` spends its time, by kind of work, from the samples of `times.c`: `java tests/spec/Times.java ./stla tests/spec/times.txt /tmp/a /tmp/b`. It prints the seconds of all files together, and for each kind the functions that were at work most often.
 *
 * KINDS says which functions belong to which kind: a line has a name, a tab and a regular expression, and the first line that fits a function counts. Of all callers of a sample, the innermost one with a kind decides. A line `>`, KIND, EXPRESSION, OTHER, with tabs in between: if a caller further out fits, a sample of KIND belongs to OTHER.
 * Code that the program has made belongs to the kind of whoever has made it (`maker`).
 */
public class Times {
  static long[] at; static String[] name; static final List<String> kinds = new ArrayList<>(), rules = new ArrayList<>(); static final List<Pattern> fits = new ArrayList<>(); static final List<String[]> further = new ArrayList<>(); static final Map<String, String> known = new HashMap<>();
  static String function(long z) { int i = Arrays.binarySearch(at, z); if (i < 0) i = -i - 2; return i < 0 || z > at[at.length - 1] + 4096 ? null : name[i]; }
  static String kind(String f) { return known.computeIfAbsent(f, x -> { for (int i = 0; i < fits.size(); i++) if (fits.get(i).matcher(x).find()) return kinds.get(i); return ""; }); }
  static final String NEXT = "search in code: next states", TESTS = "search in code: constraints, invariants", LOOP = "search in code: loop, table, rows";
  /** Who has made a piece of code, from the inside out. `Store.make` makes that for the next states first and then those for constraints and invariants; `Store.make1` ends with the loop. */
  static String maker(List<String> by, int[] state) {
    String a = by.size() > 1 ? by.get(1) : "", b = by.size() > 2 ? by.get(2) : "", c = by.size() > 3 ? by.get(3) : "";
    if (a.startsWith("Tests")) return "liveness in code"; if (a.startsWith("Images") || a.startsWith("Keys")) return "search in code: SYMMETRY"; if (a.matches("(Hot|Questions|Alone).*")) return "search in code: questions"; if (a.startsWith("Start")) return "initial states in code";
    if (a.startsWith("Grow")) return (b + c).contains("Start") ? "initial states in code" : LOOP; if (a.equals("Store.make1") || a.equals("Store.make") && b.equals("Store.make1")) { state[0] = 0; return LOOP; } if (a.equals("Store.make")) return state[0]++ == 0 ? NEXT : TESTS; return a.startsWith("Store.") ? TESTS : "search in code";
  }
  record Piece(long before, long from, long to, String kind) {}
  public static void main(String[] a) throws Exception {
    TreeMap<Long, String> t = new TreeMap<>(); for (String l : (Iterable<String>) new ProcessBuilder("nm", "-n", "--defined-only", a[0]).start().inputReader().lines()::iterator) { String[] w = l.split(" ", 3); if (w.length == 3 && "tTwW".contains(w[1])) t.put(Long.parseLong(w[0], 16), w[2].replaceAll("\\$[0-9a-f]{32}.*", "").replaceAll("^blood\\$", "").replace("stla_stla.", "")); }
    if (t.size() < 1000) throw new IllegalArgumentException("the program has no names of functions: build it with --symbols"); at = t.keySet().stream().mapToLong(x -> x).toArray(); name = t.values().toArray(new String[0]);
    for (String l : Files.readAllLines(Path.of(a[1]))) { String[] w = l.split("\t"); if (l.isBlank() || l.startsWith("#")) continue; if (w[0].equals(">")) further.add(w); else { kinds.add(w[0]); fits.add(Pattern.compile(w[1])); } }
    Map<String, Double> all = new HashMap<>(); Map<String, Map<String, Double>> first = new HashMap<>(); double cpu = 0;
    for (int f = 2; f < a.length; f++) {
      List<Piece> pieces = new ArrayList<>(); int[] state = {0}; long n = 0; double each = 0;
      try (var in = Files.newBufferedReader(Path.of(a[f]))) { for (String s; (s = in.readLine()) != null; ) {
        String[] w = s.trim().split(" "); if (w[0].equals("T")) { cpu += Double.parseDouble(w[1]); each = Double.parseDouble(w[1]) / Math.max(1, Math.min(3000000, Long.parseLong(w[2]))); continue; }
        if (w[0].equals("C")) { List<String> by = new ArrayList<>(); for (int i = 4; i < w.length; i++) by.add(String.valueOf(function(Long.parseUnsignedLong(w[i], 16) - 1))); pieces.add(new Piece(Long.parseLong(w[1]), Long.parseUnsignedLong(w[2], 16), Long.parseUnsignedLong(w[3], 16), maker(by, state))); continue; }
        n++; if (w[0].isEmpty()) continue; long ip = Long.parseUnsignedLong(w[0], 16); String who = function(ip), k = ""; if (who == null) { who = "C library, kernel"; for (int i = pieces.size() - 1; i >= 0; i--) { Piece p = pieces.get(i); if (p.before <= n && ip >= p.from && ip < p.to) { who = "code that was made"; k = p.kind; break; } } } else k = kind(who);
        for (int i = 1; i < w.length; i++) { String g = function(Long.parseUnsignedLong(w[i], 16) - 1); if (g == null) continue; if (k.isEmpty()) { k = kind(g); continue; } String now = k; boolean end = false; for (String[] r : further) if (r[1].equals(now) && Pattern.compile(r[2]).matcher(g).find()) { k = r[3]; end = true; break; } if (end) break; }
        if (k.isEmpty()) k = "not known"; all.merge(k, each, Double::sum); first.computeIfAbsent(k, x -> new HashMap<>()).merge(who, each, Double::sum);
      } }
    }
    System.out.printf("%d files, %.1f s of processor time%n", a.length - 2, cpu); double sum = all.values().stream().mapToDouble(x -> x).sum();
    all.entrySet().stream().sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).forEach(e -> { StringJoiner l = new StringJoiner(", "); first.get(e.getKey()).entrySet().stream().sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).limit(5).forEach(x -> l.add(String.format("%s %.1f", x.getKey(), x.getValue()))); System.out.printf("%9.1f s %5.1f %%  %-42s %s%n", e.getValue(), 100 * e.getValue() / sum, e.getKey(), l); });
  }
}
