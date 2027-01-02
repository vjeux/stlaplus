import java.nio.file.*; import java.util.*; import java.util.stream.*;
/**
 * Gaps FOLDER AXIS AXIS [AXIS]: what code has never done together. A generator writes FOLDER/list.txt, with the name of a model and `axis=value` for each axis, and `Moments.java` writes FOLDER/went.txt, with the ways in which code did states of a model. A model counts if TLC could read it and code did some of its states. So one that ends with an error before there is any code is a gap, and not checked: three models with the right construct said "the same" because TLC stopped in front of state 400.
 *
 * First the values of each axis that code never did at all, whatever they stand with: there the compiler leaves the whole model to TLC, and the reason is in the report of `-Dstla.compile.deopt`. Then the pairs, and with three axes the triples, without those that have such a value. How many pairs there are is known from the values of both axes, whether a model was written for them or not.
 * `-Dhides=view`: only models with this value, and the same for each other axis of the list. `-Dwent=store`: only the store counts, and not code that makes the next states of one state after the other for TLC.
 */
public class Gaps {
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Map<String, Map<String, String>> all = new LinkedHashMap<>(); for (String l : Files.readAllLines(d.resolve("list.txt"))) { String[] w = l.split(" "); Map<String, String> m = new LinkedHashMap<>(); for (int i = 1; i < w.length; i++) m.put(w[i].substring(0, w[i].indexOf('=')), w[i].substring(w[i].indexOf('=') + 1)); all.put(w[0], m); }
    Set<String> code = new HashSet<>(), read = new HashSet<>(); for (String l : Files.readAllLines(d.resolve("went.txt"))) { String[] w = l.split(" "); if (w[1].equals("150") || w[1].equals("-1")) continue; read.add(w[0]); for (int i = 2; i < w.length; i++) if (!Set.of("usual", "off", "usual+store").contains(w[i]) && w[i].contains(System.getProperty("went", ""))) code.add(w[0]); }
    for (String k : all.values().iterator().next().keySet()) if (System.getProperty(k) != null) { String v = System.getProperty(k); all.values().removeIf(m -> !m.get(k).equals(v)); System.out.println("only " + k + "=" + v); }
    String[] x = Arrays.copyOfRange(a, 1, a.length); System.out.println(all.size() + " models, " + all.keySet().stream().filter(read::contains).count() + " of them read by TLC and through in time, code did states in " + all.keySet().stream().filter(code::contains).count());
    Map<String, Set<String>> can = new LinkedHashMap<>(); for (String k : x) { Map<String, int[]> n = new TreeMap<>(); all.forEach((m, v) -> { int[] c = n.computeIfAbsent(v.get(k), q -> new int[2]); c[0]++; if (code.contains(m)) c[1]++; }); List<String> no = n.entrySet().stream().filter(e -> e.getValue()[1] == 0).map(e -> e.getKey() + " (" + e.getValue()[0] + ")").toList(); can.put(k, n.entrySet().stream().filter(e -> e.getValue()[1] > 0).map(Map.Entry::getKey).collect(Collectors.toCollection(TreeSet::new))); System.out.println(k + ": " + n.size() + ", never by code " + no.size() + (no.isEmpty() ? "" : ": " + String.join(", ", no))); }
    for (int i = 0; i < x.length; i++) for (int j = i + 1; j < x.length; j++) together(all, code, can, x[i], x[j]); if (x.length > 2) together(all, code, can, x[0], x[1], x[2]);
  }
  /** Which of these never stood together in a model with states by code: those that a generator never wrote, and those that it wrote, but TLC did all of it. */
  private static void together(Map<String, Map<String, String>> all, Set<String> code, Map<String, Set<String>> can, String... x) {
    Set<List<String>> had = new HashSet<>(), did = new HashSet<>(); all.forEach((m, v) -> { List<String> t = Arrays.stream(x).map(v::get).toList(); had.add(t); if (code.contains(m)) did.add(t); });
    List<List<String>> want = List.of(List.of()); for (String k : x) { List<List<String>> w = new ArrayList<>(); for (List<String> t : want) for (String v : can.get(k)) { List<String> u = new ArrayList<>(t); u.add(v); w.add(u); } want = w; }
    List<List<String>> tlc = want.stream().filter(t -> had.contains(t) && !did.contains(t)).toList(), none = want.stream().filter(t -> !had.contains(t)).toList(); int most = Integer.getInteger("names", 12);
    System.out.println(String.join(" x ", x) + ": " + want.size() + " together, by code " + want.stream().filter(did::contains).count() + ", TLC did all of it " + tlc.size() + ", never written " + none.size()); for (List<List<String>> l : List.of(tlc, none)) if (!l.isEmpty()) System.out.println((l == tlc ? "   only TLC: " : "   never written: ") + l.stream().limit(most).map(t -> String.join("+", t)).collect(Collectors.joining(" ")) + (l.size() > most ? " ..." : ""));
  }
}
