import java.nio.file.*; import java.util.*;
/**
 * Soon DIR FROM TO: random specifications whose constants ask the same definitions for the same things again and again while they get their values, for `Stirs.early`. What a definition comes to at that time depends on which constants have their values already: one that has none is worked out from its text each time, and TLC keeps some as they were written,
 * until somebody sorts them. So each name is declared RECURSIVE or not, and the definitions that ask stand before, between and behind those that they come to. Some print, draw or fail, some stand in an instance, and some come from the configuration.
 *
 * `java tests/spec/Soon.java /tmp/soon 1 600`, and then the output has to be TLC's. With `-Dstla.answers=check`, the program says how many answers it has compared while the constants got their values.
 */
public class Soon {
  static Random r; static int n(int k) { return r.nextInt(k); } static String pick(String... l) { return l[n(l.length)]; }
  /** A constant: some are listed at once, and some stay as they were written. */
  static String set() { return pick("{3, 1, 2}", "UNION {{3, 0}, 1..2}", "{3} \\cup {1, 0}", "1..3", "{i \\in 0..4 : i # 2}", "{5 - i : i \\in 1..3}", "{2, 0}", "SUBSET {2, 1}", "[z : {2, 1}, a : {1}]", "DOMAIN <<4, 5, 6>>"); }
  static String one() { return pick("7", "[z |-> 2, a |-> {3, 1}]", "<<2, {3, 1}>>", "[i \\in {2, 1} |-> i + 1]", "IF PrintT(\"worked out\") THEN 4 ELSE 5", "RandomElement({6})", "1 \\div 0", "[z |-> [b |-> 1, a |-> 2], a |-> 3]", "\"word\"", "{[z |-> 1, a |-> 2], [z |-> 0, a |-> 5]}"); }
  /** What a definition does with a set, or with any other constant. */
  static String uses(String s) { return pick("FoldSet(Sum, k, " + s + ")", "Cardinality(" + s + ") + k", "ToString(" + s + ")", "{x \\in " + s + " : ToString(x) # \"1\"}", "ToString({<<x, k>> : x \\in " + s + "})", "(CHOOSE x \\in " + s + " : TRUE)", "[x \\in " + s + " |-> k]"); }
  static String says(String c) { return pick("ToString(" + c + ")", "<<" + c + ", k>>", "ToString(<<" + c + ", k>>)", "[z |-> " + c + ", a |-> k]", "(k :> " + c + ")"); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d);
    for (int seed = Integer.parseInt(a[1]); seed < Integer.parseInt(a[2]); seed++) {
      r = new Random(seed * 1000003L); String m = "So" + seed; int sets = 1 + n(3), ones = 1 + n(3), defs = 2 + n(4), asks = 2 + n(4); StringBuilder cfg = new StringBuilder("INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); List<String> l = new ArrayList<>(), first = new ArrayList<>(), all = new ArrayList<>(), names = new ArrayList<>(); String consts = "";
      for (int i = 0; i < sets; i++) { l.add("S" + i + " == " + set()); all.add("S" + i); } for (int i = 0; i < ones; i++) { l.add("O" + i + " == " + one()); names.add("O" + i); }
      if (n(3) == 0) { consts += ", C"; l.add(0, "Op == " + (n(2) == 0 ? set() : "S0 \\cup {9}")); cfg.append("CONSTANT C <- Op\n"); all.add("C"); if (l.get(0).contains("S0")) { String x = l.remove(0); l.add(1, x); } } if (n(4) == 0) { consts += ", K"; cfg.append("CONSTANT K = {3, 1, 2}\n"); all.add("K"); }
      boolean inst = n(3) == 0; List<String> f = new ArrayList<>();
      for (int i = 0; i < defs; i++) {
        String s = all.get(n(all.size())), o = names.get(n(names.size())), t = all.get(n(all.size())); String body = n(2) == 0 ? "<<" + uses(s) + ", Cardinality({i \\in 1..4 : i # k})>>" : n(2) == 0 ? "<<" + says(o) + ", {i \\in 1..4 : i # k}>>" : "IF k > 1 THEN <<" + uses(s) + ", " + uses(t) + ">> ELSE <<" + says(o) + ", " + uses(s) + ", {i \\in 1..3 : i # k}>>";
        if (i > 0 && n(2) == 0) body = "<<D" + n(i) + "(k), " + body + ">>"; if (i > 0 && n(4) == 0) body = "<<D" + n(i) + "(" + pick("1", "2", o) + "), " + body + ">>"; l.add("D" + i + "(k) == " + body); f.add("D" + i);
      }
      if (inst) { l.add("I == INSTANCE Soa" + seed + " WITH P <- " + pick(all.get(n(all.size())), "{3, 1}", "UNION {{2, 0}, 1..3}")); f.add("I!E"); Files.writeString(d.resolve("Soa" + seed + ".tla"), "---- MODULE Soa" + seed + " ----\nEXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC\nCONSTANT P\nSum(x, y) == 10 * y + x\nQ == " + pick("P", "P \\cup {0}", "UNION {P, {0}}") + "\nE(k) == <<" + uses("Q") + ", " + uses("P") + ", {i \\in 1..4 : i # k}>>\n====\n"); }
      // those that ask: each of them goes through many arguments, and some of them sort a constant in the middle
      StringBuilder out = new StringBuilder(); for (int i = 0; i < asks; i++) {
        String g = f.get(n(f.size())), h = f.get(n(f.size())), s = all.get(n(all.size())), b = "{" + g + "(j) : i \\in 1..300, j \\in " + pick("1..2", "{1}", "{2, 1, 3}") + "}", c = "{" + h + "(j) : i \\in 1..300, j \\in 1..2}", x = n(3) == 0 ? "<<" + b + ", " + pick("Cardinality(" + s + ")", s + " = {1, 2, 3}", "ToString(" + s + ")") + ", " + c + ">>" : n(2) == 0 ? "<<" + b + ", " + c + ">>" : b;
        if (n(5) == 0) x = "<<" + x + ", 1 \\div 0>>"; l.add("A" + i + " == " + x); out.append(i > 0 ? ", " : "").append("A" + i); if (n(2) == 0) first.add("A" + i);
      }
      for (String g : f) out.append(", ").append(g).append("(1)");
      String t = "---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC\n" + (consts.isEmpty() ? "" : "CONSTANTS " + consts.substring(2) + "\n") + (first.isEmpty() ? "" : "RECURSIVE " + String.join(", ", first) + "\n") + "First == [a |-> 0, z |-> 0]\nSum(x, y) == 10 * (IF y \\in Int THEN y ELSE 1) + (IF x \\in Int THEN x ELSE 2)\n" + String.join("\n", l)
        + "\nVARIABLES n, out\nInit == n = 0 /\\ out = <<>>\nNext == /\\ n < 3 /\\ n' = n + 1\n        /\\ PrintT(<<" + pick("n", "ToString(" + all.get(0) + ")", all.get(0) + " = {3, 2, 1}") + ">>)\n        /\\ out' = ToString(<<" + out + ">>)\n        /\\ PrintT(out')\n====\n";
      Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), cfg.toString());
    }
  }
}
