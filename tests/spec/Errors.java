import java.nio.file.*; import java.util.*;
/**
 * Errors DIR SEED MODELS: models that fail late, in a value that a state shares with a constant or that TLC keeps as it was written: `b = Dom`, `f = [p \in S \X S |-> 0]`. The error comes in an action, a constraint, an invariant, a property of steps, a
 * temporal property or ENABLED. One model in ten has more states than a page of TLC's queue, one in six a SYMMETRY or a VIEW. What counts is the whole text, with the positions.
 */
public class Errors {
  static Random r; static String p(String... l) { return l[r.nextInt(l.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  /** A set that TLC may have as the object of a constant. */
  static String dom() { return one(2) ? "Dom" : p("Dom", "Dom", "Dom", "Two[1]", "Rec.a", "{n1, n2, 1}", "(Dom \\cup {})", "({} \\cup Dom)", "(LET d == Dom IN d)", "Same(Dom)", "(IF n < 3 THEN Dom ELSE Rec.a)"); }
  static String set() { return one(2) ? p("(s \\cup Dom)", "({} \\cup Dom)", "({} \\cup b)", "(s \\cup b)") : p("(s \\cup " + dom() + ")", "(" + dom() + " \\cup s)", "(b \\cup {})", "({} \\cup b)", "b", dom(), "(b \\cap Dom)", "UNION {s, b}", "({} \\cup Same(b))"); }
  static String fun() { return p("[p \\in {1, 2} \\X {1, 2} |-> 0]", "[p \\in {1, 2} \\X {1, 2} |-> Dom]", "[a |-> Dom, c |-> 1]", "<<Dom, 1>>", "[p \\in Dom |-> Dom]", "[a |-> [p \\in {1} \\X {1, 2} |-> 0], c |-> Dom]"); }
  /** The same without a function that TLC keeps as it was written: for a state with such a one there may be no code. */
  static String plain() { return p("<<Dom, 1>>", "[a |-> Dom, c |-> 1]", "<<1, 2>>", "[q \\in {1, 2} |-> Dom]", "0"); }
  static boolean kept; static String some() { return kept ? fun() : plain(); }
  /** Something that TLC can't evaluate, as a condition. In an action it stands in an IF: TLC looks at both sides of a disjunction there. */
  static String bad() { return one(4) ? p("h[n] = 1", "h[n + 40] = 1", "h + 1 = 2", "G[<<9, 9>>] = 0", "G + 1 = 2", "(IF h THEN 1 ELSE 2) = 1", "\"a\" \\in Flt", "(Flt \\cup {\"a\"}) # {}", "(G = h) # (G[<<1, 9>>] = 1)") : one(2) ? p("(b \\cup {\"a\"}) # {}", "\"a\" \\in b", "(b \\cup {<<x>>, \"a\"}) = s", "UNION {b, {\"a\"}} # {}", "{\"a\"} \\subseteq b", "({\"a\"} \\cap b) = {}", "f = 1", "{b, 1} = {}") : p("(b \\cup {\"a\"}) # {}", "(b \\cup {\"a\"}) = s", "({\"a\"} \\cup b) # b", "f + 1 = 2", "(IF f THEN 1 ELSE 2) = 1", "f \\in 3", "f[<<9, 9>>] = 0", "b + 1 = 2", "\"a\" \\in b", "b \\subseteq {\"a\"}", "Cardinality(f) = 1", "b[1] = 1", "(\\E q \\in f : TRUE)", "(\\A q \\in b : q + 1 = 2)", "(CHOOSE q \\in b : q = \"z\") = 1", "(LET z == b \\cup {\"a\"} IN z = z)", "Same(b \\cup {\"a\"}) # {}", "Len(f) = 9 /\\ Len(b) = 9", "[b EXCEPT ![1] = 2] = b", "UNION {b, {\"a\"}} # {}", "f = b", "DOMAIN b = {}", "(b \\cap {\"a\"}) = {}", "Head(b) = 1"); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); String m = "Er" + k; kept = one(4); int where = r.nextInt(8), late = 5 + r.nextInt(12); boolean many = one(10); String when = many ? "(n = 1 /\\ k = " + p("9000", "17000", "5") + ")" : "n > " + late, bad = "(" + when + " /\\ " + bad() + ")", good = "(~" + when + " \\/ " + bad() + ")", act = "(IF " + when + " THEN " + bad() + " ELSE TRUE)"; int top = late + 4;
      StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS n1, n2\nVARIABLES n, k, x, s, b, f\nDom == {n1, n2, 1}\nTwo == <<Dom, 2>>\nRec == [c |-> 1, a |-> Dom]\nSame(q) == q\nh[i \\in 0..3] == IF i = 0 THEN 1 ELSE 2 * h[i - 1]\nG == [p \\in {1, 2} \\X {1, 2} |-> Dom]\nFlt == {i \\in 1..4 : i > 2}\nvars == <<n, k, x, s, b, f>>\n");
      b.append("Init == n = 0 /\\ k = 0 /\\ x \\in " + p("Dom", "{n1}") + " /\\ s = " + p("{}", "{}", "Dom") + " /\\ b = " + dom() + " /\\ f = " + some() + "\n"); int acts = many ? 1 : 1 + r.nextInt(3), at = r.nextInt(acts);
      for (int i = 0; i < acts; i++) { boolean here = i == at, first = one(4); b.append("A" + i + " == /\\ n < " + (many ? 2 : top) + (here && where == 0 && first ? " /\\ " + act : "") + "\n      /\\ n' = n + 1 /\\ k' " + (many ? (one(2) ? "\\in (IF n = 0 THEN 1..20000 ELSE {k})" : "\\in (IF n = 0 THEN 1..9000 ELSE {k})") : "= k") + "\n      /\\ x' \\in " + (many ? "{x}" : set()) + "\n      /\\ s' = " + (here && where == 1 ? "(IF " + bad + " THEN {} ELSE s)" : p("s", "s", "{}", "{x}")) + "\n      /\\ b' = " + p("b", "b", "b", set()) + "\n      /\\ f' = " + p("f", "f", "f", some()) + (here && where == 0 && !first ? "\n      /\\ " + act : "") + "\n"); }
      b.append("Next == "); for (int i = 0; i < acts; i++) b.append(i > 0 ? " \\/ " : "").append("A" + i); String c = "INIT Init\nNEXT Next\n"; b.append("\n");
      switch (where) {
        case 2: b.append("Con == " + good + "\n"); c += "CONSTRAINT Con\n"; break; case 3: b.append("Con == " + good + "\n"); c += "ACTION_CONSTRAINT Con\n"; break; case 4: case 0: case 1: b.append("Inv == " + (where == 4 ? good : "n >= 0") + "\n"); c += "INVARIANT Inv\n"; break;
        case 5: b.append("Spec == Init /\\ [][Next]_vars\nStep == [][" + good + "]_vars\n"); c = "SPECIFICATION Spec\nPROPERTY Step\n"; break;
        case 6: b.append("Spec == Init /\\ [][Next]_vars" + p("", " /\\ WF_vars(Next)") + "\nLate == " + p("<>" + bad, "[]<>" + good, "(n = 2 ~> " + good + ")", "[](n > 3 => <>" + good + ")", "<>[]" + good) + "\n"); c = "SPECIFICATION Spec\nPROPERTY Late\n"; break;
        default: b.append("B == " + act + " /\\ n' = n + 1 /\\ UNCHANGED <<k, x, s, b, f>>\nInv == ENABLED B \\/ n > 0\n"); c += "INVARIANT Inv\n"; }
      boolean live = where == 5 || where == 6; if (!live && one(6)) { if (one(2)) { b.append("Perms == Permutations({n1, n2})\n"); c += "SYMMETRY Perms\n"; } else { b.append("Look == <<n, k, s, b, f>>\n"); c += "VIEW Look\n"; } } b.append("====\n");
      Files.writeString(d.resolve(m + ".tla"), b); Files.writeString(d.resolve(m + ".cfg"), "CONSTANTS\n  n1 = n1\n  n2 = n2\n" + c + "CHECK_DEADLOCK FALSE\n");
    }
  }
}
