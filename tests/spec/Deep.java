import java.nio.file.*;
import java.util.*;
/**
 * Random models in which a set grows: Deep DIRECTORY FIRST COUNT. Each step makes the set of the next state from the one before, `f' = f \cup [a : {n}, b : S]`, so TLC keeps a set with one level more each time, up to 60 of them. Some steps go back to an older set, take one from a constant that nobody has sorted, or make many levels at once.
 * Other steps and the invariants look at it: they print it, go through it, count and compare it, and ask whether something is in it. The order in which TLC goes through a constant shows when that is listed, and the states that are written with `-dump` show the rest. Then `Output.java`.
 */
public class Deep {
  private final Random r; private final int kind, steps; private int names; private final boolean odd;
  private Deep(long s) { r = new Random(s * 0x9E3779B97F4A7C15L); r.nextInt(); kind = r.nextInt(5); steps = 4 + r.nextInt(p(3) ? 56 : 14); odd = p(3); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String num() { return of("1", "2", "3", "n", "(n % 3)", "(n % 5)"); }
  private String small() { return of("{2, 1}", "1..2", "{n}", "{n, 1}", "({3} \\cup {1})", "{1, 2, 1}", "S"); }
  private String one() { switch (kind) { case 0: return "<<" + num() + ", " + num() + ">>"; case 1: return "[a |-> " + num() + ", b |-> " + num() + "]"; case 2: return "[i \\in 1..2 |-> " + num() + "]"; case 3: return of("{" + num() + "}", "{" + num() + ", " + num() + "}", "{}"); default: return num(); } }
  private String base() { switch (kind) { case 0: return "(" + small() + " \\X " + small() + ")"; case 1: return "[a : " + small() + ", b : " + small() + "]"; case 2: return "[1..2 -> " + small() + "]"; case 3: return "(SUBSET " + small() + ")"; default: return small(); } }
  /** A set that is new in this step. */ private String fresh() { switch (r.nextInt(6)) { case 0: return "{" + one() + ", " + one() + "}"; case 1: return "C"; case 2: return "{z \\in " + base() + " : z # " + one() + "}"; default: return base(); } }
  /** The next set from the ones that the state has. */
  private String next(String f) {
    switch (r.nextInt(odd ? 11 : 7)) {
      case 0: return "(" + fresh() + " \\cup " + f + ")"; case 1: return "(" + f + " \\ {" + one() + "})"; case 2: return "UNION {" + f + ", " + fresh() + "}"; case 3: return "((" + f + " \\cup " + fresh() + ") \\ " + fresh() + ")"; case 7: return "(" + f + " \\cup g)"; case 8: return "(" + f + " \\cap (" + f + " \\cup g))"; case 9: return "(" + f + " \\cup F(" + (2 + r.nextInt(25)) + ", n))"; case 10: return "{z \\in " + f + " : z # " + one() + "}";
      default: return "(" + f + " \\cup " + fresh() + ")";
    }
  }
  private String some() { return of("f", "f", "f", "g", "h[1]", "k.s"); }
  private String truth() {
    String x = "y" + ++names; switch (r.nextInt(8)) { case 0: return some() + " = " + some(); case 1: return one() + " \\in " + some(); case 2: return "(\\E " + x + " \\in " + some() + " : " + x + " \\in " + some() + ")"; case 3: return "(\\A " + x + " \\in " + some() + " : " + x + " \\in " + some() + ")"; case 4: return "Cardinality(" + some() + ") > " + r.nextInt(9); case 5: return some() + " \\subseteq " + some(); case 6: return "(" + some() + " \\cup " + fresh() + ") = " + some(); default: return some() + " # {}"; }
  }
  private String text() { String x = "w" + ++names; switch (r.nextInt(6)) { case 0: return some(); case 1: return "Cardinality(" + some() + ")"; case 2: return "ToString(" + some() + ")"; case 3: return "(IF " + some() + " = {} THEN 0 ELSE CHOOSE " + x + " \\in " + some() + " : TRUE)".replace("IN", ""); case 4: return "{<<" + x + ", n>> : " + x + " \\in " + some() + "}"; default: return "(" + truth() + ")"; } }
  private String model(String name, StringBuilder cfg) {
    int kinds = 2 + r.nextInt(4); StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES n, f, g, h, k, c\nS == {3, 1}\n"); String in = r.nextBoolean() ? "{2, 1}" : "{3} \\cup {1}"; String low = switch (kind) { case 0 -> "(D \\X {2, 1})"; case 1 -> "[a : D, b : {1}]"; case 2 -> "[1..2 -> D]"; case 3 -> "(SUBSET D)"; default -> "(D \\cup {7})"; };
    b.append("D == ").append(in).append("\nC == ").append(low).append("\nRECURSIVE F(_, _)\nF(i, j) == IF i = 0 THEN {} ELSE F(i - 1, j) \\cup ").append(switch (kind) { case 0 -> "({(100 * j) + i} \\X {1})"; case 1 -> "[a : {(100 * j) + i}, b : {1}]"; case 2 -> "[1..2 -> {(100 * j) + i}]"; case 3 -> "{{(100 * j) + i}}"; default -> "{(100 * j) + i}"; }).append("\n");
    String first = of("{}", "C", base().replace("n", "0").replace("SUBSET", "SUBSET")); if (first.contains("UNIO")) first = "{}"; b.append("Init == /\\ n = 0 /\\ c = 0 /\\ f = ").append(first).append("\n        /\\ g = C /\\ h = <<{}, 0>> /\\ k = [s |-> {}, t |-> 0]\n");
    b.append("Grow == n < ").append(steps).append(" /\\ c' = 0 /\\ n' = n + 1 /\\ (\n");
    for (int i = 0; i < kinds; i++) {
      boolean grows = i == 0 || !p(3); b.append("             \\/ n % ").append(kinds).append(" = ").append(i).append(p(3) ? " /\\ (" + truth() + " \\/ n >= 0)" : "").append("\n                /\\ f' = ").append(grows ? next("f") : of("f", "g", "h[1]", "C")).append("\n                /\\ g' = ").append(p(2) ? "g" : of("f", "C", next("g"))).append("\n                /\\ h' = ").append(p(2) ? "h" : of("<<f, n>>", "[h EXCEPT ![1] = " + next("h[1]") + "]", "<<" + next("f") + ", 0>>")).append("\n                /\\ k' = ").append(p(2) ? "k" : of("[s |-> f, t |-> n]", "[k EXCEPT !.s = " + next("k.s") + "]")).append("\n");
    }
    b.append("  )\nOther == c < ").append(1 + r.nextInt(30)).append(" /\\ n % ").append(1 + r.nextInt(5)).append(" = 0 /\\ (c' = c + 1 \\/ (\\E x \\in D : c' = ((10 * x) + c) % 41)) /\\ UNCHANGED <<n, f, g, h, k>>\nNext == Grow \\/ Other\n");
    b.append("Say == ").append(p(2) ? "TRUE" : "(n % " + (2 + r.nextInt(4)) + " # 1 \\/ PrintT(<<n, c, " + text() + ", " + text() + ">>))").append("\nInv == ").append(p(3) ? "n < " + (steps / 2) + " \\/ " + truth() : "(" + truth() + ") \\/ n >= 0").append("\nInv2 == (").append(truth()).append(") \\/ (").append(truth()).append(") \\/ n >= 0\n");
    cfg.append("INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nINVARIANTS Say Inv Inv2\n"); if (p(6)) { b.append("Look == <<n, c, ").append(of("f", "g", "Cardinality(f)")).append(">>\n"); cfg.append("VIEW Look\n"); } if (p(5)) { b.append("Few == c < 100 \\/ ").append(truth()).append("\n"); cfg.append("CONSTRAINT Few\n"); }
    return b.append("====\n").toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "De" + i; StringBuilder c = new StringBuilder(); String t = new Deep(i).model(m, c); Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), c.toString()); }
  }
}
