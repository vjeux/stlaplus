import java.nio.file.*; import java.util.*;
/**
 * Symmetric DIR SEED COUNT [VALUES [GROUPS [VIEWS]]]: every kind of SYMMETRY with every kind of VIEW and every kind of value that has model values in it. `Keyed.java` does that by chance, with `Permutations` and with views that are made of variables. There are three ways to compare two states up to symmetry (`Keys`), and no list of models ever came to the third one: a SYMMETRY and a VIEW that works something out.
 *
 * COUNT models for each pair of a value and a group, others with each SEED; 0: one for each of the three together. Each model has one thing of each kind; DIR/list.txt says which:
 * - `value`: what the variable v has: a model value, a set of them, a function of them or to them, records, sequences of different lengths, messages, sets that TLC keeps as they were written, and some with a number or a string beside it.
 * - `group`: `Permutations(S)`, two of them together, one permutation that changes two values or all three in turn, two that give all others, one with typed model values, one of a single value (TLC has no permutation then), a function that puts one value in place of another and so is none.
 * - `view`: none, variables in tuples, and everything that has to be worked out: `%`, IF, LET, a set, a record, a definition with an argument, CHOOSE, a comparison with one of the values, which makes it different for two states that are the same up to symmetry.
 * - `place`: nothing more, an invariant that fails late, a constraint and an invariant that know one of the values, a property of steps, one of the whole run.
 *
 * What comes out is the number of states, and which ones TLC keeps: the first of all that are the same. So a wrong key shows in the numbers, in the trace and in the fingerprints.
 *
 *   java tests/spec/Symmetric.java /tmp/symmetric 1 0 && java tests/spec/Moments.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/symmetric; java tests/spec/Gaps.java /tmp/symmetric value group view
 */
public class Symmetric {
  /** p and q are values of S, n is a number from 0 to 2. */
  static final String[][] VALUES = {{"model", "p"}, {"pair", "<<p, q>>"}, {"set", "{p, q}"}, {"setset", "{{p}, {q}}"}, {"from", "[z \\in S |-> IF z = p THEN n ELSE 0]"}, {"to", "[z \\in 1..2 |-> IF z = 1 THEN p ELSE q]"}, {"both", "[z \\in S |-> IF z = p THEN q ELSE z]"}, {"some", "[z \\in {p, q} |-> n]"}, {"record", "[a |-> p, b |-> n]"}, {"turned", "[b |-> q, a |-> p]"}, {"records", "{[a |-> p, b |-> n], [a |-> q, b |-> 0]}"}, {"lengths", "(IF n = 0 THEN <<>> ELSE IF n = 1 THEN <<p>> ELSE <<p, q>>)"}, {"string", "(IF n = 0 THEN \"a\" ELSE p)"}, {"number", "(IF n = 0 THEN 0 ELSE p)"}, {"sets", "[z \\in S |-> {p, z}]"}, {"messages", "{<<p, q, n>>, <<q, p, 0>>}"}, {"deep", "[a |-> <<{p}, [z \\in S |-> z = q]>>]"}, {"subset", "(SUBSET {p, q})"}, {"functions", "[{p} -> {q, p}]"}, {"filter", "{z \\in SUBSET S : p \\in z}"}, {"minus", "(S \\ {p})"}, {"union", "({<<p, n>>} \\cup ({q} \\X {0, n}))"}, {"pairs", "[z \\in S \\X S |-> IF z = <<p, q>> THEN n ELSE 0]"}, {"typed", "<<p, IF n = 0 THEN A_1 ELSE A_2>>"}, {"plain", "n"}};
  static final String SWAP = "[z \\in S |-> IF z = p1 THEN p2 ELSE IF z = p2 THEN p1 ELSE z]", TURN = "[z \\in S |-> IF z = p1 THEN p2 ELSE IF z = p2 THEN p3 ELSE p1]";
  static final String[][] GROUPS = {{"all", "Permutations(S)"}, {"two", "Permutations(S) \\cup Permutations({A_1, A_2})"}, {"swap", "{" + SWAP + "}"}, {"turn", "{" + TURN + "}"}, {"gives", "{" + SWAP + ", " + TURN + "}"}, {"part", "Permutations({p1, p2})"}, {"typed", "Permutations({A_1, A_2})"}, {"single", "Permutations({p1})"}, {"none", "{[z \\in S |-> p1]}"}, {"other", "{[z \\in {p1, q1} |-> IF z = p1 THEN q1 ELSE p1]}"}, {"copies", "{[z \\in {p1} |-> p2]}"}};
  static final String[][] VIEWS = {{"no", ""}, {"vars", "<<x, v>>"}, {"nested", "<<x, <<w, v>>, 1>>"}, {"both", "<<v, w, x>>"}, {"number", "<<x % 90, v, w>>"}, {"if", "<<x, IF x % 2 = 0 THEN v ELSE w>>"}, {"let", "LET u == v IN <<x, u, w>>"}, {"set", "<<x, {w, v}>>"}, {"equal", "<<x, v = Val(w, w, 1), w>>"}, {"record", "[a |-> x, b |-> v]"}, {"operator", "Seen(v)"}, {"known", "<<x, w = p1, v>>"}, {"choose", "<<x, CHOOSE z \\in S : z # w>>"}, {"function", "<<x, [z \\in S |-> z = w]>>"}, {"text", "<<x, ToString(w)>>"}};
  static final String[] PLACES = {"plain", "violated", "constraint", "invariant", "implied", "temporal", "initial"};

  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int seed = Integer.parseInt(a[1]), count = Integer.parseInt(a[2]), n = 0; if (count == 0 || count > VIEWS.length) count = VIEWS.length; StringBuilder list = new StringBuilder();
    for (int i = 0; i < VALUES.length; i++) for (int j = 0; j < GROUPS.length; j++) for (int c = 0; c < count; c++) {
      int k = (3 * i + 7 * j + seed * count + c) % VIEWS.length; String[] v = VALUES[i], g = GROUPS[j], w = VIEWS[k]; if (a.length > 3 && !v[0].matches(a[3]) || a.length > 4 && !g[0].matches(a[4]) || a.length > 5 && !w[0].matches(a[5])) continue;
      String place = PLACES[(i + 2 * j + 3 * k + seed) % PLACES.length], name = "Sy" + seed + "x" + n++; Files.writeString(d.resolve(name + ".tla"), module(name, v[1], g[1], w[1], place)); Files.writeString(d.resolve(name + ".cfg"), config(w[1], place)); list.append(name + " value=" + v[0] + " group=" + g[0] + " view=" + w[0] + " place=" + place + "\n");
    }
    Files.writeString(d.resolve("list.txt"), list.toString()); System.out.println(n + " models, " + VALUES.length + " values, " + GROUPS.length + " groups, " + VIEWS.length + " views, " + PLACES.length + " places");
  }
  private static String module(String name, String v, String g, String view, String place) {
    boolean many = place.equals("initial"); return "---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS p1, p2, p3, q1, A_1, A_2\nVARIABLES x, v, w\nS == {p1, p2, p3}\nVal(p, q, n) == " + v + "\nPerms == " + g + "\n"
      + "Init == " + (many ? "x \\in 0..90 /\\ \\E p, q \\in S : v = Val(p, q, x % 3) /\\ w \\in {p, p3}" : "x = 0 /\\ v = Val(p1, p2, 0) /\\ w \\in S") + "\nNext == /\\ x < " + (many ? "93" : "120") + "\n        /\\ x' = x + " + (many ? "40" : "1") + "\n        /\\ \\E p, q \\in S : v' = Val(p, q, x' % 3) /\\ w' \\in {w, q}\nvars == <<x, v, w>>\nSpec == Init /\\ [][Next]_vars" + (place.equals("temporal") ? " /\\ WF_vars(Next)" : "") + "\nSeen(u) == <<x, u, w>>\n" + (view.isEmpty() ? "" : "View == " + view + "\n")
      + "Late == ~(x = 117 /\\ w = p2 /\\ v = Val(p3, p2, 0))\nFew == x % 11 # 5 \\/ w # p1\nKnows == x % 7 # 3 \\/ w \\in {p1, p2, p3}\nImplied == [][x' = x + 1 \\/ x' = x + 40]_vars\nEver == <>(x = 118 /\\ w # p3)\n====\n";
  }
  private static String config(String view, String place) { return "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\nCONSTANTS p1 = p1 p2 = p2 p3 = p3 q1 = q1 A_1 = A_1 A_2 = A_2\nSYMMETRY Perms\n" + (view.isEmpty() ? "" : "VIEW View\n") + (switch (place) { case "violated" -> "INVARIANT Late\n"; case "constraint" -> "CONSTRAINT Few\n"; case "invariant" -> "INVARIANT Knows\n"; case "implied" -> "PROPERTY Implied\n"; case "temporal" -> "PROPERTY Ever\n"; default -> ""; }); }
}
