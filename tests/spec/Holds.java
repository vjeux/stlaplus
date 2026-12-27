import java.nio.file.*;
import java.util.*;
/**
 * Random models whose states have sets that TLC keeps as they were written: Holds DIRECTORY FIRST COUNT. Products, sets of records, of functions and of subsets, unions, filters and what is left of a set, alone and as parts of tuples, records, functions and sets. The states print them,
 * the actions go through them, compare them, ask whether something is in them, and make new ones of them. Some models have SYMMETRY, a VIEW, or a temporal property.
 */
public class Holds {
  private final Random r; private final int kind; private final boolean model; private int names; private Holds(long s) { r = new Random(s * 6151 + 17); r.nextInt(); kind = r.nextInt(5); model = p(4); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String small() { return model ? of("P", "{p1}", "{p2, p1}", "(P \\ {p1})", "P") : of("(1..2)", "{1, 3}", "{3, 1}", "(0..2)", "S", "{2}", "{3, 2, 1}", "({3} \\cup {1})", "{}", "{x \\in S : x # 2}"); }
  private String num() { return model ? of("p1", "p2", "p3") : of("1", "2", "3", "(n % 3)", "(n % 4)", "k"); }
  private String one() { switch (kind) { case 0: return "<<" + num() + ", " + num() + ">>"; case 1: return "[a |-> " + num() + ", b |-> " + num() + "]"; case 2: return "[i \\in 1..2 |-> " + num() + "]"; case 3: return of("{" + num() + "}", "{" + num() + ", " + num() + "}", "{}"); default: return "<<" + num() + ", " + num() + ", 1>>"; } }
  private String base() { switch (kind) { case 0: return "(" + small() + " \\X " + small() + ")"; case 1: return p(2) ? "[a : " + small() + ", b : " + small() + "]" : "[b : " + small() + ", a : " + small() + "]"; case 2: return "[1..2 -> " + small() + "]"; case 3: return "(SUBSET " + small() + ")"; default: return "(" + small() + " \\X " + small() + " \\X {1})"; } }
  private String cond(String x) { switch (kind) { case 0: case 4: return of(x + "[1] # " + x + "[2]", x + "[1] = " + num(), x + " # c"); case 1: return of(x + ".a # " + x + ".b", x + ".b = " + num(), x + " # c"); case 2: return of(x + "[1] = " + x + "[2]", x + "[2] = " + num(), x + " # c"); default: return of("Cardinality(" + x + ") = n % 3", num() + " \\in " + x, x + " # c"); } }
  /** A set for a variable; `now`: it may use what the state has. */
  private String set(int d, boolean now) {
    String[] v = {"f", "f", "g[1]", "h.s"}; if (d <= 0) return now && p(2) ? of(v) : p(5) ? "Big" : base(); String x = "x" + ++names;
    switch (r.nextInt(8)) { case 0: return "(" + set(d - 1, now) + " \\cup " + set(d - 1, now) + ")"; case 1: return "(" + set(d - 1, now) + " \\ " + of("{" + one() + "}", set(d - 1, now)) + ")"; case 2: return "{" + x + " \\in " + set(d - 1, now) + " : " + cond(x) + "}"; case 3: return "UNION {" + set(d - 1, now) + ", " + set(d - 1, now) + "}"; case 4: return "(" + set(d - 1, now) + " \\cap " + set(d - 1, now) + ")"; case 5: return "{" + one() + ", " + one() + "}"; default: return now && p(2) ? of(v) : base(); }
  }
  private String some() { return of("f", "f", "g[1]", "h.s", "g[2]"); }
  private String truth() {
    String x = "y" + ++names; switch (r.nextInt(9)) { case 0: return some() + " = " + some(); case 1: return some() + " = " + set(1, true); case 2: return one() + " \\in " + some(); case 3: return "(\\E " + x + " \\in " + some() + " : " + cond(x) + ")"; case 4: return "(\\A " + x + " \\in " + some() + " : " + cond(x) + " \\/ " + x + " \\in " + some() + ")"; case 5: return "Cardinality(" + some() + ") > " + r.nextInt(4); case 6: return some() + " \\subseteq " + some(); case 7: return "c \\in " + some(); default: return some() + " # {}"; }
  }
  private String text() { String x = "w" + ++names; switch (r.nextInt(7)) { case 0: return some(); case 1: return "Cardinality(" + some() + ")"; case 2: return "{<<" + x + ", n>> : " + x + " \\in " + some() + "}"; case 3: return "(LET s" + x + " == " + some() + " IN IF s" + x + " = {} THEN 0 ELSE CHOOSE " + x + " \\in s" + x + " : TRUE)"; case 4: return "ToString(" + some() + ")"; case 5: return "[" + x + " \\in " + some() + " |-> n]"; default: return "(" + truth() + ")"; } }
  private String model(String name, StringBuilder cfg) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\n"); if (model) b.append("CONSTANTS p1, p2, p3\nP == {p1, p2, p3}\n"); b.append("VARIABLES n, f, g, h, c, m\nS == 1..3\n");
    boolean large = p(12); String late = model ? "p1" : "2"; b.append("Big == ").append(large ? model || kind == 0 || kind == 4 ? base() : kind == 1 ? "[a : 1..50, b : 1..50]" : kind == 2 ? "[1..2 -> 1..50]" : "SUBSET (1..8)" : base()).append("\n"); String o = one().replaceAll("n % \\d", "2").replaceAll("\\bk\\b", late), q = one().replaceAll("n % \\d", "1").replaceAll("\\bk\\b", late);
    java.util.function.UnaryOperator<String> init = s -> s.replaceAll("n % \\d", "2").replaceAll("\\bk\\b", late).replace(" # c", " # " + o);
    b.append("Init == /\\ n = 0 /\\ m \\in 0..").append(p(3) ? 40 : 3).append(" /\\ c = ").append(q).append("\n        /\\ f ").append(p(3) ? "\\in {" + init.apply(set(1, false)) + "}" : "= " + init.apply(set(1, false))).append("\n        /\\ g = <<").append(init.apply(set(1, false))).append(", ").append(init.apply(set(0, false))).append(">>\n        /\\ h = [s |-> ").append(init.apply(set(1, false))).append(", t |-> 0]\n");
    String e = model ? "P" : "1..2"; b.append("Next == /\\ n < ").append(4 + r.nextInt(3)).append(" /\\ n' = n + 1 /\\ m' \\in {m, (m * 3 + 1) % ").append(5 + r.nextInt(40)).append("}\n        /\\ \\E k \\in ").append(e).append(" :\n"); int ways = 2 + r.nextInt(3); int each = r.nextInt(3); // some models never change the sets
    for (int i = 0; i < ways; i++) {
      String x = "z" + ++names; b.append("           \\/ ").append(p(2) ? truth() + " /\\ " : ""); if (p(2)) b.append("(\\E ").append(x).append(" \\in ").append(some()).append(" : c' = ").append(x).append(")"); else if (p(3)) b.append("c' \\in ").append(some()); else b.append("c' = ").append(p(3) ? one() : "c");
      b.append("\n              /\\ f' = ").append(each == 0 || p(2) ? "f" : set(1, true)).append("\n              /\\ g' = ").append(each == 0 || p(2) ? "g" : p(2) ? "[g EXCEPT ![" + of("1", "2") + "] = " + set(1, true) + "]" : "<<" + set(0, true) + ", " + set(1, true) + ">>").append("\n              /\\ h' = ").append(each == 0 || p(2) ? "h" : p(2) ? "[h EXCEPT !.s = " + set(1, true) + "]" : "[s |-> " + set(1, true) + ", t |-> " + of("n", "Cardinality(f)", "h.t") + "]").append("\n");
    }
    b.append("Few == ").append(p(3) ? truth().replaceAll("\\bk\\b", late) + " \\/ n < 3" : "TRUE").append("\nSay == ").append(p(4) ? "TRUE" : "PrintT(<<n, c, " + text().replaceAll("\\bk\\b", late) + ", " + text().replaceAll("\\bk\\b", late) + ">>)").append("\nInv == n < ").append(1 + r.nextInt(5)).append(" \\/ ").append(truth().replaceAll("\\bk\\b", late)).append("\n");
    cfg.append(p(4) ? "SPECIFICATION Spec\n" : "INIT Init\nNEXT Next\n").append("CHECK_DEADLOCK FALSE\nCONSTRAINT Few\nINVARIANTS Say Inv\n"); if (model) { cfg.append("CONSTANTS p1 = p1\np2 = p2\np3 = p3\n"); b.append("Perms == Permutations(P)\n"); if (p(2)) cfg.append("SYMMETRY Perms\n"); }
    b.append("Spec == Init /\\ [][Next]_<<n, f, g, h, c, m>>\nLate == []").append(p(2) ? "<>" : "").append("(n > ").append(1 + r.nextInt(3)).append(" => ").append(truth().replaceAll("\\bk\\b", late)).append(")\nLook == <<n, m, f, ").append(of("h", "g", "c")).append(">>\n"); if (cfg.indexOf("SPEC") == 0) cfg.append("PROPERTY Late\n"); else if (p(6)) cfg.append("VIEW Look\n");
    return b.append("====\n").toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "Ho" + i; StringBuilder c = new StringBuilder(); String t = new Holds(i).model(m, c); Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), c.toString()); }
  }
}
