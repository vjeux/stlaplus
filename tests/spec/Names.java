import java.nio.file.*; import java.util.*;
/**
 * Names DIR SEED COUNT: writes specifications with quantifiers over several names: `\A i, j \in S, <<k, l>> \in T : p`, `\E`, `{e : ...}` and `{<<i, j>> \in S : p}`, also inside of each other, in definitions with arguments, in instances and with names that have been used outside.
 * The sets are small, some of them empty, lists that nobody has sorted, products, sets of functions, sets that depend on the state or on names from outside. Each set and each body can print, so the order shows in which TLC works out the sets, takes the members and looks at the body. Some things fail: a set that can't be listed, a member that is
 * no tuple or one of another length, a condition that is no boolean, a division by zero at one member. What comes before the error shows how far TLC got.
 */
public class Names {
  final Random r; Names(Random r) { this.r = r; } int names; boolean p(int n) { return r.nextInt(n) == 0; } String of(String... l) { return l[r.nextInt(l.length)]; } boolean loud, bad;
  String n(int d, List<String> in) {
    if (d <= 0 || p(3)) return in.isEmpty() || p(4) ? "" + r.nextInt(4) : in.get(r.nextInt(in.size()));
    switch (r.nextInt(8)) { case 0: return "(" + n(d - 1, in) + " + " + n(d - 1, in) + ")"; case 1: return loud ? "Say(" + ++names + ", " + n(d - 1, in) + ")" : n(0, in); case 2: return "Cardinality(" + all(d - 1, in) + ")"; case 3: return "(IF " + b(d - 1, in) + " THEN " + n(d - 1, in) + " ELSE " + n(d - 1, in) + ")";
      case 4: { String x = "z" + ++names; List<String> more = new ArrayList<>(in); more.add(x); return "(LET " + x + " == " + n(d - 1, in) + " IN " + n(d - 1, more) + " + " + x + ")"; } case 5: return bad && p(3) ? "(6 \\div (" + n(0, in) + " - 1))" : n(d - 1, in); case 6: return "Fun(" + n(d - 1, in) + ", " + n(0, in) + ")"; default: return "(" + n(0, in) + " * 2)"; }
  }
  /** A set of numbers. */
  String s(int d, List<String> in) {
    String x; switch (r.nextInt(d > 0 ? 9 : 5)) { case 0: x = "{" + n(0, in) + ", " + n(0, in) + "}"; break; case 1: x = "(0.." + of("1", "2", n(0, in)) + ")"; break; case 2: x = "{3, 1, 2}"; break; case 3: x = p(3) ? "{}" : "{" + n(0, in) + "}"; break; case 4: x = "(UNION {{2, 0}, {" + n(0, in) + "}})"; break; case 5: x = "{q \\in 0..3 : q # " + n(0, in) + "}"; break; case 6: x = "(" + s(0, in) + " \\cup " + s(0, in) + ")"; break; case 7: x = "(DOMAIN [q \\in {2, 1} |-> q])"; break; default: x = "Set(" + n(0, in) + ")"; }
    if (bad && p(25)) x = of("7", "Nat", "\"text\"", "<<1>>"); return loud && p(2) ? "Print(\"set " + ++names + "\", " + x + ")" : x;
  }
  /** A set of tuples with `k` places. */
  String t(int k, int d, List<String> in) {
    String x; StringBuilder b = new StringBuilder(); switch (r.nextInt(5)) {
      case 0: for (int i = 0; i < k; i++) b.append(i > 0 ? " \\X " : "").append(s(0, in)); x = b.toString(); break;
      case 1: x = "[1.." + k + " -> {0, " + of("1", "2") + "}]"; break;
      case 2: { String q = "q" + ++names; for (int i = 0; i < k; i++) b.append(i > 0 ? ", " : "").append(i == 0 ? q : n(0, in)); x = "{<<" + b + ">> : " + q + " \\in " + s(0, in) + "}"; break; }
      default: { x = "{"; int m = 1 + r.nextInt(3); for (int j = 0; j < m; j++) { b = new StringBuilder(); int l = bad && p(12) ? k + 1 : k; for (int i = 0; i < l; i++) b.append(i > 0 ? ", " : "").append(n(0, in)); x += (j > 0 ? ", " : "") + (bad && p(20) ? n(0, in) : "<<" + b + ">>"); } x += "}"; } }
    return loud && p(2) ? "Print(\"set " + ++names + "\", " + x + ")" : x;
  }
  /** The names and their sets; `more` gets the names. */
  String bounds(int d, List<String> in, List<String> more) {
    int k = 1 + r.nextInt(3); StringBuilder b = new StringBuilder(); for (int i = 0; i < k; i++) {
      if (i > 0) b.append(", "); boolean tuple = p(3); int m = tuple ? 2 + r.nextInt(2) : k == 1 ? 2 + r.nextInt(2) : 1 + r.nextInt(3); List<String> l = new ArrayList<>(); for (int j = 0; j < m; j++) l.add("i" + ++names);
      b.append(tuple ? "<<" + String.join(", ", l) + ">>" : String.join(", ", l)).append(" \\in ").append(tuple ? t(m, d, in) : s(d, in)); more.addAll(l); } return b.toString();
  }
  String b(int d, List<String> in) {
    if (d <= 0) return "(" + n(0, in) + " " + of("<", ">", "=", "#", "<=") + " " + n(0, in) + ")"; List<String> more = new ArrayList<>(in);
    switch (r.nextInt(8)) { case 0: case 1: case 2: { String q = bounds(d - 1, in, more); return "(" + of("\\A ", "\\E ") + q + " : " + (loud && p(2) ? "PrintT(<<" + ++names + ", " + String.join(", ", more.subList(Math.max(0, more.size() - 4), more.size())) + ">>) " + of("/\\", "\\/") + " " : "") + (bad && p(12) ? "(IF " + b(0, more) + " THEN 5 ELSE TRUE)" : b(d - 1, more)) + ")"; }
      case 3: return "(" + b(d - 1, in) + " " + of("/\\", "\\/", "=>") + " " + b(d - 1, in) + ")"; case 4: return "~" + b(d - 1, in); case 5: return "(" + n(d - 1, in) + " \\in " + all(d - 1, in) + ")"; case 6: return "Ask(" + n(d - 1, in) + ", " + n(0, in) + ")"; default: return b(0, in); }
  }
  /** A set that is made with several names. */
  String all(int d, List<String> in) {
    if (d <= 0) return s(0, in); List<String> more = new ArrayList<>(in); if (p(3)) { int m = 2 + r.nextInt(2); List<String> l = new ArrayList<>(); for (int j = 0; j < m; j++) l.add("i" + ++names); String q = t(m, d - 1, in); more.addAll(l); return "{" + "w[1] : w \\in {<<" + String.join(", ", l) + ">> \\in " + q + " : " + (bad && p(12) ? "(IF " + b(0, more) + " THEN 5 ELSE TRUE)" : b(d - 1, more)) + "}}"; }
    String q = bounds(d - 1, in, more); return "{" + n(d - 1, more) + " : " + q + "}";
  }
  void model(Path dir, String m) throws Exception {
    loud = !p(3); bad = p(3); String inner = "---- MODULE " + m + "i ----\n" + HEAD + "CONSTANT k\nVARIABLE v\nIn(a, c) == " + b(3, List.of("a", "c", "k", "v")) + "\nMany(a) == " + all(2, List.of("a", "k", "v")) + "\n====\n".replaceAll("$", ""); Files.writeString(dir.resolve(m + "i.tla"), inner.replace("Fun(", "Fun(").replaceFirst("In\\(a, c\\)", "Fun(a, c) == a + c\nAsk(a, c) == a > c\nSet(a) == {a, k}\nIn(a, c)"));
    StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\n" + HEAD + "VARIABLES x, y, out\nSet(a) == {a, 1}\nFun(a, c) == a + c\nAsk(a, c) == a > c\nJ(p) == INSTANCE " + m + "i WITH k <- 1, v <- p\n"); for (int i = 0; i < 4; i++) t.append("D" + i + "(a, c) == " + (p(3) ? all(3, List.of("a", "c", "x")) : b(3, List.of("a", "c", "x", "y"))) + "\n");
    StringBuilder o = new StringBuilder(); for (int i = 0; i < 4; i++) o.append(i > 0 ? ", " : "").append("D" + i + "(" + of("x", "y", "1", "x'") + ", " + of("x", "2", "y") + ")"); o.append(", J(" + of("x", "y") + ")!In(x, 1), J(y)!Many(" + of("x", "2") + "), " + b(2, List.of("x", "y")));
    t.append("Con == " + b(2, List.of("x", "y")) + " \\/ TRUE\nInit == x = 0 /\\ y \\in 0..1 /\\ out = <<>>\nNext == x < 3 /\\ x' = x + 1 /\\ y' = (x + y) % 3 /\\ out' = <<" + o + ">>\n====\n"); Files.writeString(dir.resolve(m + ".tla"), t); Files.writeString(dir.resolve(m + ".cfg"), "INIT Init\nNEXT Next\n" + (p(3) ? "INVARIANT Con\n" : "") + "CHECK_DEADLOCK FALSE\n");
  }
  static final String HEAD = "EXTENDS Integers, Sequences, FiniteSets, TLC\nSay(n, e) == Print(<<n, e>>, e)\n";
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) new Names(new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L)).model(d, "N" + seed + "_" + i); }
}
