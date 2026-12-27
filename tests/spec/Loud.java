import java.nio.file.*; import java.util.*;
/** Loud DIR SEED COUNT: models of `Temporal.java` in which predicates, actions, invariants and constraints print. Nothing else in them can be noticed: no registers, no random numbers, no view and no symmetry. */
public class Loud {
  public static void main(String[] a) throws Exception {
    Path to = Path.of(a[0]), from = Files.createTempDirectory("loud"); Files.createDirectories(to); long seed = Long.parseLong(a[1]); Random r = new Random(seed); int count = Integer.parseInt(a[2]), k = 0;
    Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), Path.of(System.getProperty("temporal", "tests/spec/Temporal.java")).toString(), from.toString(), "" + seed, "" + 3 * count).inheritIO().start(); if (p.waitFor() != 0) throw new IllegalStateException("no models");
    List<Path> l; try (var z = Files.list(from)) { l = z.filter(q -> q.toString().endsWith(".cfg")).sorted().toList(); }
    for (Path c : l) {
      if (k == count) break; String m = c.getFileName().toString().replace(".cfg", ""), s = Files.readString(from.resolve(m + ".tla")), g = Files.readString(c); if (g.contains("SYMMETRY") || g.contains("VIEW") || s.contains("TLCSet") || s.contains("TLCGet") || s.contains("RandomElement") || s.contains("Print") || Files.exists(from.resolve("H" + m + ".tla"))) continue;
      StringBuilder b = new StringBuilder(); for (String x : s.split("\n")) b.append(print(x, r)).append('\n'); if (b.toString().equals(s)) continue; k++;
      Files.writeString(to.resolve(m + ".tla"), b.toString()); Files.writeString(to.resolve(m + ".cfg"), g); Path o = from.resolve(m + ".args"); if (Files.exists(o)) Files.copy(o, to.resolve(m + ".args"), StandardCopyOption.REPLACE_EXISTING);
    }
    try (var z = Files.list(from)) { for (Path q : z.toList()) Files.delete(q); } Files.delete(from); System.out.println(k + " models");
  }
  private static String print(String x, Random r) {
    if (x.matches("A\\d+ == .*") && r.nextInt(3) == 0) return x + " /\\ PrintT(<<\"act\", n, k>>)";
    if (x.matches("Z\\(i\\) == .*") && r.nextInt(3) == 0) return x + " /\\ PrintT(<<\"z\", i, f>>)";
    if (x.matches("P\\d+ == .*") && r.nextInt(2) == 0) return x.replaceFirst("\\(n (=|<|>|#|>=) (\\d+)\\)", "(n $1 $2 /\\\\ PrintT(<<\"prop\", n>>))");
    if (x.matches("I0 == .*") && r.nextInt(3) == 0) return x.replaceFirst("== ", "== PrintT(<<\"inv\", n>>) /\\\\ ");
    if (x.matches("C0 == .*") && r.nextInt(3) == 0) return x.replaceFirst("== ", "== PrintT(<<\"con\", n>>) /\\\\ ");
    return x;
  }
}
