import java.nio.file.*; import java.util.*;
/**
 * AsMade DIR SEED COUNT: models in which the same state is made again and again, each time written in another way: `{0}` and `0..0`, `<<1, 2>>` and `[i \in 1..2 |-> i]`, a filter or a function that TLC keeps as it was written. Predicates of
 * temporal properties print the values, about states, steps and nodes of a tableau. What they print shows which of the equal states TLC has at hand.
 */
public class AsMade {
  static Random r; static String pick(String... l) { return l[r.nextInt(l.length)]; }
  /** One value in several ways, by its number. */
  static String set(int k) {
    return switch (k) { case 0 -> pick("{}", "1..0", "{x \\in 1..3 : x > n + 5}", "{x \\in {1, 2} : x > 5}"); case 1 -> pick("{0}", "0..0", "{x \\in 0..3 : x < 1}", "{x - x : x \\in 1..3}", "0..(n - n)");
      case 2 -> pick("{1, 2}", "1..2", "{2, 1, 2}", "{x \\in 0..4 : x \\in 1..2}", "({1} \\cup {2})", "((1..2) \\cup {1})", "UNION {{1}, 2..2}"); case 3 -> pick("SUBSET {1, 2}", "SUBSET (1..2)", "{{}, {1}, 2..2, {1, 2}}", "((SUBSET {1}) \\cup {{2}, 1..2})", "{{x \\in 1..2 : x < y} : y \\in 1..3} \\cup {{2}}"); default -> pick("{{1}, {2, 3}}", "{1..1, 2..3}", "{{1}, 2..3}", "{{x} : x \\in 1..1} \\cup {{3, 2}}", "{x \\in SUBSET (1..3) : x \\in {1..1, {2, 3}}}"); };
  }
  static String fun(int k) {
    return switch (k) { case 0 -> pick("<<>>", "[i \\in {} |-> i]", "[i \\in 1..0 |-> 7]", "SubSeq(<<1, 2>>, 2, 1)"); case 1 -> pick("<<1, 2>>", "[i \\in 1..2 |-> i]", "(1 :> 1 @@ 2 :> 2)", "[i \\in {1, 2} |-> i]", "Append(<<1>>, 2)", "[i \\in {1} |-> 1] @@ (2 :> 2)");
      case 2 -> pick("<<0..0, {3}>>", "<<{0}, 3..3>>", "[i \\in 1..2 |-> {3 * (i - 1)}]", "[i \\in 1..2 |-> 3 * (i - 1)..3 * (i - 1)]"); case 3 -> pick("[p \\in {1} \\X {1, 2} |-> p[2]]", "[p \\in {<<1, 1>>, <<1, 2>>} |-> p[2]]", "(<<1, 1>> :> 1 @@ <<1, 2>> :> 2)", "[<<i, j>> \\in (1..1) \\X (1..2) |-> j]", "[i \\in {1}, j \\in 1..2 |-> j]");
      case 4 -> pick("[q \\in SUBSET {1} |-> {1}]", "[q \\in {{}, {1}} |-> 1..1]", "({} :> {1} @@ {1} :> {1})", "[q \\in SUBSET (1..1) |-> {1} \\cup q]"); default -> pick("[a |-> {1}, b |-> 0..1]", "(\"a\" :> 1..1 @@ \"b\" :> {0, 1})", "[x \\in {\"a\", \"b\"} |-> IF x = \"a\" THEN {1} ELSE {1, 0}]"); };
  }
  static String shows() { return pick("s", "f", "<<s, f>>", "<<n, s, f>>", "<<f, {s}>>", "[k |-> s, l |-> f]", "{<<s, 1>>, <<s, 2>>}"); }
  static String test() { return pick("n = 0", "n < 2", "n # 1", "n = n", "s = s", "Cardinality(s) < 2"); }
  static String print(String t) { return "PrintT(<<\"" + t + "\", " + shows() + ">>)"; }
  static String state(int i) { return pick(test() + " /\\ " + print("p" + i), "(" + test() + " \\/ " + print("p" + i) + ")", print("p" + i) + " /\\ " + test()); }
  static String step(int i) { String p = print("a" + i), q = p.replaceAll("\\bs\\b", "s'").replaceAll("\\bf\\b", "f'").replaceAll("\\bn\\b", "n'"); return pick(p, q, q) + pick(" /\\ n' = 0", " /\\ n' # n", " /\\ TRUE", " \\/ n' = 1"); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); int most = 2 + r.nextInt(3), acts = 2 + r.nextInt(4); boolean both = r.nextInt(3) == 0; StringBuilder b = new StringBuilder("---- MODULE Am" + k + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, s, f\nvars == <<n, s, f>>\n");
      int[][] v = new int[most][2]; int one = r.nextInt(5), two = r.nextInt(6); for (int i = 0; i < most; i++) { v[i][0] = both ? r.nextInt(3) : one; v[i][1] = both ? r.nextInt(3) : two; }
      b.append("Init == n = 0 /\\ s = " + set(v[0][0]) + " /\\ f = " + fun(v[0][1]) + "\n");
      for (int i = 0; i < acts; i++) { int from = r.nextInt(most), to = r.nextInt(most); b.append("A" + i + " == " + (r.nextInt(4) == 0 ? "TRUE" : "n = " + from) + " /\\ n' = " + to + " /\\ s' = " + set(v[to][0]) + " /\\ f' = " + fun(v[to][1]) + (r.nextInt(8) == 0 ? " /\\ PrintT(<<\"act\", " + i + ", s'>>)" : "") + "\n"); }
      b.append("Up == n < " + (most - 1) + " /\\ n' = n + 1 /\\ ((n = 0 /\\ s' = " + set(v[1][0]) + " /\\ f' = " + fun(v[1][1]) + ")"); for (int i = 1; i + 1 < most; i++) b.append(" \\/ (n = " + i + " /\\ s' = " + set(v[i + 1][0]) + " /\\ f' = " + fun(v[i + 1][1]) + ")"); b.append(")\n");
      b.append("Next == Up"); for (int i = 0; i < acts; i++) b.append(" \\/ A" + i); b.append("\nP0 == " + state(0) + "\nP1 == " + state(1) + "\nB0 == " + step(0) + "\nB1 == " + step(1) + "\n");
      b.append("Spec == Init /\\ [][Next]_vars" + pick("", " /\\ WF_vars(Up)", " /\\ WF_vars(Up /\\ B0)", " /\\ SF_vars(Up /\\ B0)", " /\\ WF_vars(Up) /\\ SF_vars(A0 /\\ B1)") + "\n");
      b.append("Prop == " + pick("P0 ~> P1", "P0 ~> P1", "<>P0", "[]<>P0", "<>[]P1", "[](P0 => <>P1)", "[]<><<B0>>_vars", "(<>[]P0) \\/ ([]<>P1)", "[]P0 \\/ <>P1", "<>(P0 /\\ []P1)", "[]<>(P0) => (P1 ~> P0)", "[](P0 => [](<>P1))") + "\nInv == " + (r.nextInt(4) == 0 ? print("inv") : "n \\in 0..4") + "\nCon == " + (r.nextInt(6) == 0 ? print("con") : "n < " + (most + r.nextInt(2) - (r.nextInt(4) == 0 ? 1 : 0))) + "\n====\n");
      Files.writeString(d.resolve("Am" + k + ".tla"), b); Files.writeString(d.resolve("Am" + k + ".cfg"), "SPECIFICATION Spec\nPROPERTY Prop\nINVARIANT Inv\n" + (r.nextInt(3) == 0 ? "CONSTRAINT Con\n" : "") + "CHECK_DEADLOCK FALSE\n");
    }
  }
}
