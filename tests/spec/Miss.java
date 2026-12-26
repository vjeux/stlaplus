import java.nio.file.*; import java.util.*;
/**
 * Miss DIR SEED COUNT: random models in which the compiler knows something at one place and not at another one, and three old mistakes come up again: one operator for several intervals and sets that have a value before it is called, of which
 * the code knows a part; the number of members of an interval, which is also the length of a part of a sequence, but only behind a test; and functions over large sets with a boolean for some members and other values for the rest. What is
 * wrong is often only a value in a state, so compare with `-Dstla.compile.sum=true`, too.
 */
public class Miss {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static int n(int a, int b) { return a + r.nextInt(b - a + 1); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); for (int k = 0; k < Integer.parseInt(a[2]); k++) { r = new Random(Long.parseLong(a[1]) * 1000003 + k); r.nextInt(); r.nextInt(); String m = "Mi" + a[1] + "_" + k; StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANT mv\n"); int w = r.nextInt(5); if (w < 2) known(b); else if (w < 4) part(b); else kinds(b); Files.writeString(d.resolve(m + ".tla"), b + "====\n"); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANT mv = mv\n"); }
  }
  static String cond(String in) { return p("(((a * b + c) % 5) # " + n(1, 3) + ")", "(((a * b + c) % 5) # 2)") + " \\/ ((a + b) " + in + " /\\ (a \\in s \\/ c \\in s)) \\/ (((b * c) % 3) = 1 /\\ (a + c) " + in + ")"; }
  /** The operator gives something else for nearly every interval, and what comes out goes into the state. */
  static void known(StringBuilder b) {
    int node = n(9, 10), form = p("a", "a", "b", "c", "d").charAt(0) - 'a', at = n(2, 4); String two = "((a = 1 /\\ b = 1) => " + at + " \\in x)"; int many = n(3, 5);
    b.append("VARIABLES n, s, v, good\nNode == 1..").append(node).append("\nBig(x) == \\A a \\in Node : \\E b \\in Node : \\A c \\in Node : (").append(cond("\\in x")).append(") /\\ ").append(two).append("\nGood(x, w) == Cardinality(x) < 90 /\\ w < 9 /\\ Big(x)\nInit == n = 0 /\\ s = {} /\\ v = [i \\in 1..6 |-> 0] /\\ good = {}\n");
    b.append("Next == /\\ n' = (n + 1) % ").append(n(15, 23)).append("\n        /\\ \\E x \\in 1..").append(n(6, 7)).append(" : s' = IF x \\in s THEN s \\ {x} ELSE s \\cup {x}\n        /\\ v' = [v EXCEPT ![(n % 6) + 1] = 1 - @]\n        /\\ good' = ");
    for (int i = 1; i <= many; i++) { String x = form == 0 ? i + "..n" : form == 1 ? "{j \\in 1..12 : j > " + i + " /\\ j < n}" : form == 2 ? (i + n(0, 1)) + "..(n + 1)" : p(i + "..n", "(s \\cup {" + i + "})", "{j \\in s : j > " + i + "}"); b.append(i > 1 ? "\n                   \\cup " : "").append("(IF Good(").append(x).append(", v[").append(i).append("]) THEN {").append(i).append("} ELSE {})"); } b.append("\n");
  }
  static void part(StringBuilder b) {
    int nn = n(8, 20), mm = n(3, 7), ql = n(3, 4); String k = p("Cardinality(m..n)", "Cardinality(m..n)", "(IF n < m THEN 0 ELSE n - m + 1)", "Cardinality(1..n)"); String from = k.contains("1..n") ? "1" : "m", other = p("Cardinality({i \\in 1..k : i # 2})", "Cardinality(1..k) * 3", "(IF \\E i \\in 1..k : i > 4 THEN 50 ELSE 60)", "Len([i \\in 1..k |-> i])");
    b.append("VARIABLES m, n, q, r\nInit == m = 1 /\\ n = 1 /\\ q = <<>> /\\ r = 0\nNext == \\/ /\\ n' = (n % ").append(nn).append(") + 1 /\\ m' = (m % ").append(mm).append(") + 1 /\\ UNCHANGED <<q, r>>\n        \\/ /\\ n' = (n % ").append(nn).append(") + 1 /\\ q' = (IF Len(q) < ").append(ql).append(" THEN Append(q, 1) ELSE <<>>) /\\ UNCHANGED <<m, r>>\n        \\/ /\\ UNCHANGED <<m, n, q>>\n           /\\ LET k == ").append(k).append(" IN r' = ");
    String x = "Len(SubSeq(q, " + from + ", n))"; b.append(r.nextInt(4) == 0 ? "IF ~(k > 0 /\\ n <= Len(q)) THEN " + other + " ELSE " + x : "IF k > 0 /\\ n <= Len(q) THEN " + x + " ELSE " + other).append("\n");
  }
  static void kinds(StringBuilder b) {
    // A body gets code only 12 times, and once TLC's evaluator walked ahead of the search: so the function comes where these walks did not get to.
    int top = n(520, 700), at = n(5, 40); String odd = p("p[2] = mv", "p[2] = mv \\/ p[2] = " + n(501, 519)), one = p("TRUE", "FALSE", "p[1] = 2"), two = p("p[1] * 1000 + p[2] + k", "<<p[1], k>>", "{p[1] + k}");
    b.append("VARIABLES n, f\nBig(k) == TLCEval([p \\in (1..3) \\X ((1..").append(top).append(") \\cup {mv}) |-> IF ").append(odd).append(" THEN ").append(one).append(" ELSE ").append(two).append("])\nInit == n = 1 /\\ f = <<>>\nNext == /\\ n' = (n % ").append(n(150, 300)).append(") + 1\n        /\\ \\E k \\in {n % ").append(n(20, 50)).append("} : f' = IF n < ").append(n(70, 110)).append(" THEN f ELSE SortSeq([i \\in 1..3 |-> Big(k)[<<i, ").append(at).append(">>]], LAMBDA x, y : FALSE)").append(p("", "[2]", "[3]")).append("\n");
    if (b.toString().contains("FALSE)[")) { String s = b.toString().replace("f = <<>>", "f = TRUE"); b.setLength(0); b.append(s); }
  }
}
