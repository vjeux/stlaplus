import java.nio.file.*; import java.util.*;
/**
 * Texts DIR SEED COUNT: random models whose fairness and temporal properties have an Assert with a text that is made by `ToString`. TLC has strings in the order in which they were made, and an invariant, an ALIAS or a POSTCONDITION prints sets of the same strings: so it shows if the predicates are
 * evaluated in another order than in TLC, more often or less often. The invariant prints those of the state before: it comes before the temporal properties, and would make those of its own state first. Some of the Asserts always fail where TLC comes to them, some never, some are caught by `AssertError`.
 */
public class Texts {
  static Random r; static int p(int n) { return r.nextInt(n); } static String of(String... l) { return l[p(l.length)]; }
  static int kinds; /** Whether the Asserts of this model can fail: with that, most models end after a few states. */ static boolean fails;
  /** The text for one of four families of strings: `v` is what it is about. */
  static String text(String v) { return "ToString(" + 100 * (1 + p(kinds)) + " + " + v + ")"; }
  /** Something that holds, or fails. `prime`: about the next state as well. */
  static String part(boolean prime) {
    String v = prime && p(2) == 0 ? "n'" : "n"; int c = fails ? 1 + p(24) : 40 + p(9);
    switch (p(12)) {
      case 0: case 1: case 2: case 3: return "(IF " + v + " = " + c + " THEN Assert(FALSE, " + text(v) + ") ELSE TRUE)";
      case 4: return "Stop(" + v + ", " + c + ", " + 100 * (1 + p(kinds)) + ")";
      case 5: return "Assert(" + v + " < 99, " + text(v) + ")";
      case 6: return "(AssertError(\"no\", Assert(FALSE, " + text(v) + ")) \\/ TRUE)";
      case 7: return "(" + v + " < 90 \\/ Assert(FALSE, " + text(v) + "))";
      case 8: return "(ToString(" + v + ") # \"77\")";
      default: return v + of(" > " + p(9), " % 2 = " + p(2), " # " + (1 + p(24)), " < " + (9 + p(15)));
    }
  }
  static String some(boolean prime) { int k = 1 + p(3); List<String> l = new ArrayList<>(); for (int i = 0; i < k; i++) l.add(part(prime)); return "(" + String.join(p(4) == 0 ? " \\/ " : " /\\ ", l) + ")"; }
  static String step() { return of("n' = n + 1", "n' = n + 2", "n' \\in {n + 1, n + 3}", "n' = (n + 5) % 23"); }
  static String strings(String v) { int k = 2 + p(3); Set<String> l = new LinkedHashSet<>(); for (int i = 0; i < k; i++) l.add("ToString(" + 100 * (1 + p(kinds)) + " + " + v + ")"); return "{" + String.join(", ", l) + "}"; }
  static String property() { switch (p(5)) { case 0: return "[]<>" + some(false); case 1: return "<>[]" + some(false); case 2: return some(false) + " ~> " + some(false); case 3: return "<>" + some(false); default: return "[](" + some(false) + " => <>" + some(false) + ")"; } }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003L + k * 7919L); kinds = 2 + p(3); fails = p(3) == 0; String n = "Txt" + seed + "x" + k; int end = 12 + p(12); String act = "n < " + end + " /\\ " + step(), act2 = p(2) == 0 ? "n < " + end + " /\\ " + step() : null;
      StringBuilder m = new StringBuilder("---- MODULE " + n + " ----\nEXTENDS Integers, TLC, TLCExt\nVARIABLE n\nStop(v, c, k) == IF v = c THEN Assert(FALSE, ToString(k + v)) ELSE TRUE\n"), c = new StringBuilder("SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\n");
      m.append("Init == n ").append(of("= 0", "= 0", "\\in {0, 1, 2}", "\\in {4, 2, 7}")).append("\nOne == ").append(act).append("\n"); if (act2 != null) m.append("Two == ").append(act2).append("\n"); m.append("Next == One").append(act2 != null ? " \\/ Two" : "").append("\nSpec == Init /\\ [][Next]_n");
      int f = p(3); for (int i = 0; i < f; i++) m.append(" /\\ ").append(of("WF", "WF", "SF")).append("_n(").append(of("One", act2 != null ? "Two" : "One")).append(p(4) > 0 ? " /\\ " + some(true) : "").append(")"); m.append("\n");
      int q = 1 + p(2); for (int i = 0; i < q; i++) { m.append("Prop" + i + " == ").append(property()).append("\n"); c.append("PROPERTY Prop" + i + "\n"); }
      if (p(2) == 0) { m.append("Look == n ").append(of("< 2", "< 5", "% 3 = 0")).append(" \\/ PrintT(").append(strings(of("(n - 1)", "(n - 1)", "(n - 2)", "n"))).append(")\n"); c.append("INVARIANT Look\n"); } if (p(5) == 0) { m.append("Small == n < " + (5 + p(15)) + "\n"); c.append("INVARIANT Small\n"); }
      if (p(2) == 0) { m.append("Shown == [n |-> n, s |-> ").append(strings("n")).append("]\n"); c.append("ALIAS Shown\n"); } if (p(3) == 0) { m.append("Post == TLCGet(\"distinct\") > 0 /\\ PrintT(").append(strings("" + p(24))).append(")\n"); c.append("POSTCONDITION Post\n"); }
      if (p(4) == 0) { m.append("Few == n < " + (8 + p(12)) + "\n"); c.append("CONSTRAINT Few\n"); }
      Files.writeString(d.resolve(n + ".tla"), m.append("====\n")); Files.writeString(d.resolve(n + ".cfg"), c);
    }
    System.out.println(count + " models"); } }
