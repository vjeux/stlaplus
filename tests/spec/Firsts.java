import java.nio.file.*; import java.util.*;
/**
 * Firsts DIR SEED COUNT: models with 300 to 1,500 initial states, for the point at which code takes over from TLC's evaluator (`Few`). At a few of the states something can be noticed: a warning, a print, an error, a constraint or an invariant that does not hold, a long evaluation, `TLCGet`, `TLCSet` or `RandomElement`.
 * Run them with a collector for which TLC has no warning of its own, and with `-Dstla.compile.first=N` for several N, so that the point comes in front of such a state, at it, and behind it. All that is printed has to be the same.
 */
public class Firsts {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  static int all;
  /** Some of the states, mostly early ones. */
  static String some() { Set<Integer> s = new TreeSet<>(); int k = 1 + r.nextInt(4); while (s.size() < k) s.add(r.nextInt(one(3) ? all : one(2) ? 12 : 460)); return "n \\in {" + s.toString().replaceAll("[\\[\\]]", "") + "}"; }
  /** Something that is true, but for errors, and that somebody can notice. */
  static String loud() {
    return switch (r.nextInt(12)) {
      case 0, 1, 2, 3 -> "[[z \\in {1} |-> n] EXCEPT ![7] = 1][1] = n"; case 4 -> "[g EXCEPT ![n + 5] = 0] = g"; case 5 -> "[[b |-> 1, a |-> n] EXCEPT !.c = 2].a = n";
      case 6, 7 -> "PrintT(<<\"at\", n>>)"; case 8 -> "1 \\div (n - n) = 1"; case 9 -> "Assert(FALSE, <<\"no\", n>>)"; case 10 -> "Cardinality({f \\in [1..5 -> 1..4] : f[1] = f[2]}) = 256"; default -> "TLCSet(1, n)"; };
  }
  static String quiet() { return p("n >= 0", "g[1] + g[2] > 0", "Cardinality({n, 1}) < 3", "\\A i \\in 1..3 : i + n > 0"); }
  static String at() { return "(" + some() + " => " + loud() + ")"; }
  public static void main(String[] v) throws Exception {
    Path d = Path.of(v[0]); Files.createDirectories(d); long seed = Long.parseLong(v[1]);
    for (int i = 0; i < Integer.parseInt(v[2]); i++) {
      r = new Random(seed * 1000003 + i * 7919); r.nextInt(); String m = "Fi" + i; all = 300 + r.nextInt(1200); boolean live = one(4); StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, FiniteSets, TLC\nVARIABLES n, g, k\n"), c = new StringBuilder("CHECK_DEADLOCK FALSE\n");
      List<String> l = new ArrayList<>(List.of("n \\in 0.." + (all - 1), "g = " + p("[j \\in 1..2 |-> 1]", "[j \\in 1..2 |-> n % 3 + 1]"), "k " + (one(3) ? "\\in 0..1" : one(8) ? "= RandomElement(0..9)" : one(8) ? "= TLCGet(\"distinct\")" : "= 0"))); if (!one(4)) l.add(1 + r.nextInt(3), "(" + some() + " => " + loud() + ")"); if (one(3)) l.add(at()); if (one(3)) l.add(quiet());
      t.append("Init == ").append(String.join(" /\\ ", l)).append("\nNext == n < ").append(p("0", "5", "" + (all + 20), "" + (all + 200))).append(" /\\ n' = n + 1 /\\ UNCHANGED <<g, k>>").append(one(4) ? " /\\ " + at() : "").append("\nInv == ").append(one(3) ? at() : one(8) ? "~(" + some() + ")" : "n >= 0").append("\n");
      c.append("INVARIANT Inv\n"); if (one(5)) { t.append("C == ").append(one(2) ? at() : "~(" + some() + ")").append("\n"); c.append("CONSTRAINT C\n"); }
      if (live) { t.append("Spec == Init /\\ [][Next]_<<n, g, k>> /\\ WF_<<n, g, k>>(Next)\nP == ").append(one(3) ? at() + " ~> (n > 2)" : "<>(n > 2)").append("\n"); c.append("SPECIFICATION Spec\nPROPERTY P\n"); } else c.append("INIT Init\nNEXT Next\n");
      Files.writeString(d.resolve(m + ".tla"), t + "====\n"); Files.writeString(d.resolve(m + ".cfg"), c.toString());
    }
  }
}
