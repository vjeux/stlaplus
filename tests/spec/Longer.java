import java.nio.file.*; import java.util.*;
/**
 * Longer DIR SEED COUNT: models in which a value comes up late that is written in another way than the first one equal to it, `{1, 2}` and `1..2`, `<<1, 2>>` and `[i \in {1, 2} |-> i]`: then all rows of the store need a place for how such a value is written, see `Rows.longer`. There are one to four such variables, each has its own time for that, and it stands in the variable, in a
 * function or in a sequence. A VIEW or a SYMMETRY, or both, say that only a part of the row is compared; for some models all of it is. Another variable has numbers without a limit, so some rows also need more bits. An invariant prints the values, so that it shows how the states are written that TLC has.
 * A tenth of the models ends with an error whose trace goes through states from before and after that. Three of four are small, so that `Output.java` can compare all of their states.
 */
public class Longer {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  /** Values in two ways: how they are written at first, and later. */
  static final String[][] BOTH = {{"{1, 2}", "1..2"}, {"{}", "2..1"}, {"{3}", "3..3"}, {"<<1, 2>>", "[i \\in {1, 2} |-> i]"}, {"<<n, 1>>", "[i \\in {1, 2} |-> IF i = 1 THEN n ELSE 1]"}, {"[a |-> 1, b |-> 2]", "[i \\in {\"a\", \"b\"} |-> IF i = \"a\" THEN 1 ELSE 2]"}, {"{n, n + 1}", "n..(n + 1)"}, {"<<{1, 2}, n>>", "<<1..2, n>>"}, {"[i \\in 1..2 |-> {n}]", "<<n..n, n..n>>"}, {"{{1}, {2}}", "{1..1, 2..2}"}, {"<<>>", "[i \\in {} |-> 0]"}};
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); String name = "Lgr" + seed + "x" + k; int vars = 1 + r.nextInt(4), top = 4 + r.nextInt(vars > 2 ? 3 : vars > 1 ? 5 : 8); boolean few = r.nextInt(4) > 0; if (few) top = 2 + r.nextInt(3); boolean sym = r.nextInt(3) > 0, view = one(3) || !sym && one(2), wide = one(4); List<String> v = new ArrayList<>(List.of("n", "m", "last")), next = new ArrayList<>(), init = new ArrayList<>(List.of("n = 0", "m \\in Node", "last = 0")), shown = new ArrayList<>();
      for (int i = 0; i < vars; i++) {
        String x = "v" + i; String[] w = BOTH[r.nextInt(BOTH.length)]; int from = 1 + r.nextInt(top); String at = "(IF n >= " + from + (one(3) ? " /\\ m = CHOOSE q \\in Node : TRUE" : "") + " THEN " + w[1] + " ELSE " + w[0] + ")"; v.add(x);
        switch (r.nextInt(3)) {
          case 0: init.add(x + " = " + w[0]); next.add(x + "' = " + at); break;
          case 1: init.add(x + " = [q \\in Node |-> " + w[0] + "]"); next.add(x + "' = [" + x + " EXCEPT ![m] = " + at + "]"); break;
          default: if (i > 1) { init.add(x + " = " + w[0]); next.add(x + "' = " + at); break; } init.add(x + " = <<>>"); next.add(x + "' = (IF Len(" + x + ") > 1 THEN Tail(" + x + ") ELSE Append(" + x + ", " + at + "))"); break;
        }
        shown.add(x);
      }
      if (one(2)) Collections.shuffle(v, r); String all = "<<" + String.join(", ", v) + ">>"; List<String> seen = new ArrayList<>(v); if (seen.size() > 2) seen.remove("last"); if (one(2) && seen.size() > 2) seen.remove(shown.get(0));
      StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, a, b, c\nVARIABLES " + String.join(", ", v) + "\nPerms == Permutations(Node)\nView == <<" + String.join(", ", seen) + ">>\n");
      s.append("Init == ").append(String.join(" /\\ ", init)).append("\n");
      s.append("Next == n < ").append(top).append(" /\\ n' \\in {n, n + 1} /\\ m' \\in Node /\\ last' = ").append(wide ? "(IF n = " + (top - 1) + " THEN 70000 * n ELSE last + 1) % 100000" : "(last + " + (few ? 1 : 1 + r.nextInt(3)) + ") % " + (few ? 2 : 2 + r.nextInt(5))).append(" /\\ ").append(String.join(" /\\ ", next)).append("\n");
      s.append("Look == (last # 1 \\/ n # ").append(top).append(") \\/ PrintT(").append(all).append(")\n"); boolean bad = one(10); s.append("Fine == ").append(bad ? "~(n = " + top + " /\\ last = 1)" : "n <= " + top).append("\n====\n");
      Files.writeString(d.resolve(name + ".tla"), s.toString());
      Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCONSTANTS\n  a = a\n  b = b\n  c = c\n  Node = {" + (few ? "a, b" : "a, b, c") + "}\n" + (sym ? "SYMMETRY Perms\n" : "") + (view ? "VIEW View\n" : "") + "INVARIANTS Look Fine\nCHECK_DEADLOCK FALSE\n");
    }
    System.out.println(count + " models in " + d);
  }
}
