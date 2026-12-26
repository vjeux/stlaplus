import java.nio.file.*;
import java.util.*;
/**
 * Random models with strings that have a character above U+00FF, for `Onoff.java`: Letters DIRECTORY FIRST COUNT. TLC's fingerprint only takes the low eight bits of each character, so strings such as U+03A9 and U+00A9 make one state for TLC although they
 * are not equal. Such strings come from some step on, when the code has begun: as the value of a variable, in tuples, records, sequences, sets, sets of sets, and functions, there also as arguments; out of IF, CASE, CHOOSE, LET, quantifiers, folds,
 * filters, constants, and operators that use themselves; or only on the way to another value. Some models have a VIEW, SYMMETRY, temporal properties, constraints, or these strings in some of many initial states.
 */
public class Letters {
  private static final String[][] PAIRS = {{"\u03a9", "\u00a9"}, {"\u03a9b", "\u00a9b"}, {"\u0161", "a"}, {"a\u0141", "aA"}, {"\u0141", "A"}, {"\u03a9", "\u04a9"}, {"\u016d", "m"}};
  private final Random r; private int names; /** Two strings that are one for the fingerprint: all that is written in a model, apart from some short names. */ private final String[] pair; private Letters(long s) { r = new Random(s * 4099 + 17); pair = PAIRS[r.nextInt(PAIRS.length)]; }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String text() { return "\"" + (p(8) ? of("m", "k", "a", "A") : pair[r.nextInt(2)]) + "\""; }
  private String plain() { return "\"" + of("m", "k", "a", "ab") + "\""; }
  private String str(int d) {
    if (d <= 0) return p(3) ? "k(n)" : p(3) ? plain() : text(); String y = "y" + ++names;
    switch (r.nextInt(18)) {
      case 0: case 1: return "(IF " + yes(d - 1) + " THEN " + str(d - 1) + " ELSE " + str(d - 1) + ")"; case 2: return "(CASE " + yes(d - 1) + " -> " + str(d - 1) + " [] " + yes(d - 1) + " -> " + str(d - 1) + " [] OTHER -> " + str(d - 1) + ")"; case 3: return "(LET " + y + " == " + str(d - 1) + " IN IF " + yes(d - 1) + " THEN " + y + " ELSE " + plain() + ")";
      case 4: return "<<" + str(d - 1) + ", " + str(d - 1) + ", " + str(d - 1) + ">>[(n % 3) + 1]"; case 5: return "[a |-> " + str(d - 1) + ", b |-> " + str(d - 1) + "]." + of("a", "b"); case 6: return "[" + y + " \\in 1..3 |-> IF " + y + " = x THEN " + str(d - 1) + " ELSE " + str(d - 1) + "][(n % 3) + 1]"; case 7: return "(CHOOSE " + y + " \\in {" + str(d - 1) + ", " + str(d - 1) + "} : TRUE)";
      case 8: return "F(" + str(d - 1) + ")"; case 9: return "k(n)"; case 10: return "R(" + str(d - 1) + ", n % 3)"; case 11: return "Head(<<" + str(d - 1) + ">> \\o t)"; case 12: return of("m", "m", "s.a", "s.b"); case 13: return "Fold(<<" + str(d - 1) + ", " + str(d - 1) + ">> \\o t, " + str(d - 1) + ")"; case 14: return "Names[(n % 4) + 1]"; case 15: return "[" + y + " \\in 1..2 |-> " + str(d - 1) + "][IF n % 2 = 0 THEN 1 ELSE 2]";
      case 16: return "([t EXCEPT ![1] = " + str(d - 1) + "] \\o <<" + plain() + ">>)[1]"; default: return text();
    }
  }
  private String yes(int d) { return of("x = 1", "x = 2", "n % 2 = 0", "n % 3 = x", "n > 12", str(d) + " = " + str(d), str(d) + " # " + str(d), str(d) + " \\in {" + str(d) + ", " + str(d) + "}", "m = " + text()); }
  private String set(int d) { String y = "z" + ++names; return of("{" + str(d) + "}", "{" + str(d) + ", " + str(d) + "}", "{" + y + " \\in {" + str(d) + ", " + str(d) + ", " + plain() + "} : " + y + " # " + str(d) + "}", "({" + str(d) + "} \\cup u)", "{IF " + y + " = x THEN " + str(d) + " ELSE " + plain() + " : " + y + " \\in 1..2}", "(u \\ {" + str(d) + "})", "{Names[" + y + "] : " + y + " \\in 1..(n % 4)}"); }
  private String model(String name, int kind) {
    int from = 10 + r.nextInt(12), d = 1 + r.nextInt(2); String when = "n < " + from; boolean nodes = kind == 5; StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\n" + (nodes ? "CONSTANTS a1, a2\n" : "") + "VARIABLES n, m, s, t, u, w, g\nvars == <<n, m, s, t, u, w, g>>\n");
    b.append("Names == <<").append(text()).append(", ").append(text()).append(", ").append(plain()).append(", ").append(text()).append(">>\nF(p) == ").append(of("p", "IF p = \"m\" THEN " + text() + " ELSE p", "<<p, " + text() + ">>[1]")).append("\nk(i) == ").append(of("IF i % 2 = 0 THEN " + text() + " ELSE " + text(), "<<" + text() + ", " + text() + ", " + plain() + ">>[(i % 3) + 1]", text())).append("\n");
    b.append("RECURSIVE R(_, _), Fold(_, _)\nR(p, i) == IF i = 0 THEN p ELSE R(").append(of("p", "F(p)", "IF p = " + text() + " THEN " + text() + " ELSE p")).append(", i - 1)\nFold(q, e) == IF q = <<>> THEN e ELSE Fold(Tail(q), IF Head(q) = ").append(text()).append(" THEN ").append(of("e", text())).append(" ELSE Head(q))\n");
    String own = nodes ? "a1" : "\"k\""; b.append("I == s = [a |-> \"m\", b |-> ").append(own).append("] /\\ t = <<\"m\">> /\\ u = {\"m\"} /\\ w = {{\"m\"}} /\\ g = (\"m\" :> 1)\n");
    if (kind == 6) b.append("Init == n \\in 0..90 /\\ m = (LET x == n % 3 IN IF n < 70 THEN \"m\" ELSE ").append(k(d)).append(") /\\ I\n"); else b.append("Init == n = 0 /\\ m = \"m\" /\\ I\n");
    b.append("Next == n < 30 /\\ n' = n + 1 /\\ \\E x \\in ").append(nodes ? "{a1, a2}" : "1..3").append(" :\n"); String q = when;
    String[] one = {"IF " + q + " THEN " + of("\"m\"", "m", nodes ? "m" : "IF x = 1 THEN \"m\" ELSE \"k\"") + " ELSE ", ""};
    b.append("  /\\ ").append(p(4) && kind != 3 ? "m' \\in (IF " + q + " THEN {\"m\"} ELSE {" + str(d) + ", " + str(d) + "})" : p(5) ? "\\E y \\in {" + str(d) + ", " + plain() + "} : m' = (IF " + q + " THEN \"m\" ELSE y)" : "m' = (" + one[0] + (p(4) ? "\"m\"" : str(d)) + ")");
    b.append("\n  /\\ s' = (IF ").append(q).append(" THEN s ELSE ").append(p(2) ? "s" : of("[s EXCEPT !.a = " + str(d) + "]", "[a |-> " + str(d) + ", b |-> " + str(d) + "]", "[s EXCEPT !.b = " + str(d) + ", !.a = @]")).append(")\n");
    b.append("  /\\ t' = (IF ").append(q).append(" THEN ").append(of("t", "<<\"m\", \"k\">>")).append(" ELSE ").append(p(2) ? "t" : of("Append(SubSeq(t, 1, n % 3), " + str(d) + ")", "<<" + str(d) + ", " + str(d) + ">>", "[i \\in 1..(n % 3) |-> IF i = 1 THEN " + str(d) + " ELSE " + str(d - 1) + "]", "Tail(t \\o <<" + str(d) + ">>)")).append(")\n");
    b.append("  /\\ u' = ").append(p(2) ? "u" : "(IF " + q + " THEN u ELSE " + set(d) + ")").append("\n  /\\ w' = ").append(p(2) ? "w" : "(IF " + q + " THEN w ELSE " + of("{" + set(d - 1) + "}", "{" + set(d - 1) + ", " + set(d - 1) + "}", "w \\cup {" + set(d - 1) + "}", "SUBSET {" + str(d - 1) + "}") + ")");
    b.append("\n  /\\ g' = ").append(p(2) ? "g" : "(IF " + q + " THEN g ELSE " + of("(" + str(d) + " :> n % 2)", "[y \\in " + set(d - 1) + " |-> 1]", "[g EXCEPT ![" + str(d) + "] = 2]", "[y \\in {\"m\"} |-> " + str(d) + "]", "(" + str(d - 1) + " :> 1 @@ " + str(d - 1) + " :> 2)") + ")");
    b.append("\nInv == n < ").append(20 + r.nextInt(12)).append(" \\/ ").append(of("m # " + text(), "s.a # " + text(), "\"m\" \\in u", "Len(t) < 3", "TRUE", "TRUE")).append("\nCon == ").append(of("m # " + text(), "Len(t) < 4", "n < 28")).append("\nView == ").append(of("<<n, m, t>>", "<<m, s, u>>", "<<n, IF m = \"m\" THEN " + text() + " ELSE m>>", "<<n % 5, k(n)>>", "[a |-> m, b |-> t]"));
    b.append("\nSpec == Init /\\ [][Next]_vars /\\ WF_vars(Next)\nLive == <>(n > ").append(5 + r.nextInt(30)).append(") /\\ [](m = ").append(text()).append(" => <>(n = 30))\n"); if (nodes) b.append("Sym == Permutations({a1, a2})\n"); return b.append("====\n").toString();
  }
  private String k(int d) { return p(2) ? "k(n)" : str(d).replace("Head(<<", "Head(<<").replace("m = ", "\"m\" = "); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long from = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (long i = from; i < from + n; i++) {
      String m = "L" + i; int k = (int) (i % 8); String t; do t = new Letters(i).model(m, k); while (false); if (k == 5) t = t.replaceAll("x = [12]", "x = a1").replace("n % 3 = x", "x = a2").replaceAll("(y\\d+|z\\d+) = x", "$1 = 1"); if (k == 6) { int p = t.indexOf("Init =="), q = t.indexOf("\n", p); String s = t.substring(p, q); for (String v : new String[] {"s.a", "s.b"}) s = s.replace(v, "\"m\""); s = s.replaceAll("\\bt\\b", "<<\"m\">>"); s = s.replaceAll("ELSE m\\b", "ELSE \"m\"").replaceAll("THEN m\\b", "THEN \"m\"").replaceAll("([(,\\[{<] ?|== |-> )m\\b(?! =)", "$1\"m\""); t = t.substring(0, p) + s + t.substring(q); }
      Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), (k == 4 ? "SPECIFICATION Spec\nPROPERTY Live\n" : "INIT Init\nNEXT Next\n") + "CHECK_DEADLOCK FALSE\nINVARIANT Inv\n" + (k == 3 ? "VIEW View\n" : k == 5 ? "CONSTANTS a1 = a1 a2 = a2\nSYMMETRY Sym\n" : k == 7 ? "CONSTRAINT Con\n" : ""));
    }
  }
}
