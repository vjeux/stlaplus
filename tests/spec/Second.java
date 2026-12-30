import java.nio.file.*; import java.util.*;
/**
 * Second DIR SEED COUNT: models that fail twice: first an invariant or a property of steps, and then a temporal property, because TLC still puts the last state into its graph. Some of the next states of the last one are there already, but their
 * values are written in a way that didn't occur before: `{1, 2}` in place of `1..2`, `(1 :> 1 @@ 2 :> 2)` in place of `<<1, 2>>`, the fields of a record in another order, a filter that TLC keeps as it was written. Whoever takes such a state for a
 * new one doesn't see what comes behind it, and the second error is missing. The exit code and the numbers of states are the same then, so what counts is all that is printed, with one worker.
 * With `-Dpairs=true` there is a model for each two ways of writing one value, first one and in the last step the other one: alone, and inside of a tuple, a record, a set, a function, and all of these. SEED and COUNT don't count then.
 * The states are numbers: a way from below zero up to 0, on which the code is made, and from there up to the last one, with some steps back. In one model in four a step before the end is written in another way, too: then there is a place for it, and nothing can go wrong.
 */
public class Second {
  static Random r; static boolean one(int n) { return r.nextInt(n) == 0; } static String pick(String... l) { return l[r.nextInt(l.length)]; }
  /** One value in several ways. */
  static final String[][] SAME = {
    {"1..2", "{1, 2}", "{2, 1}", "{y \\in 0..3 : y \\in {1, 2}}", "({1} \\cup {2})", "{y + 1 : y \\in 0..1}", "UNION {{1}, {2}}", "((0..3) \\cap (1..2))"},
    {"{}", "1..0", "{y \\in 1..3 : y > 5}", "({1} \\ {1})", "UNION {{}}", "{y \\in 1..3 : FALSE}", "({1} \\cap {2})"},
    {"{{1}, {2, 3}}", "{1..1, 2..3}", "{{3, 2}, 1..1}", "{y \\in SUBSET (1..3) : y \\in {{1}, 2..3}}"},
    {"SUBSET {1, 2}", "SUBSET (1..2)", "{{}, {1}, {2}, {1, 2}}", "{{}, 1..1, 2..2, 1..2}"},
    {"({1, 2} \\X {3})", "{<<1, 3>>, <<2, 3>>}", "((1..2) \\X (3..3))", "{<<y, 3>> : y \\in 1..2}"},
    {"<<1, 2>>", "[y \\in 1..2 |-> y]", "(1 :> 1 @@ 2 :> 2)", "Append(<<1>>, 2)", "[y \\in {1, 2} |-> y]"},
    {"<<>>", "[y \\in {} |-> 1]", "SubSeq(<<1, 2>>, 2, 1)", "[y \\in 1..0 |-> 7]", "[y \\in {{}} \\ {{}} |-> 1]"},
    {"[a |-> 1, b |-> {1, 2}]", "[b |-> 1..2, a |-> 1]", "(\"b\" :> 1..2 @@ \"a\" :> 1)", "[[a |-> 1, b |-> {}] EXCEPT !.b = {2, 1}]"},
    {"<<{1, 2}, 3>>", "<<1..2, 3>>", "[y \\in 1..2 |-> IF y = 1 THEN 1..2 ELSE 3]", "(1 :> {2, 1} @@ 2 :> 3)"},
    {"[y \\in {5, 7} |-> 1..2]", "(5 :> {1, 2} @@ 7 :> 1..2)", "[y \\in {7, 5} |-> {1, 2}]", "((7 :> 1..2) @@ (5 :> 1..2))"},
    {"[y \\in SUBSET {1} |-> {1}]", "({} :> 1..1 @@ {1} :> {1})", "[y \\in {{}, 1..1} |-> 1..1]"},
    {"<<[a |-> 0..0, b |-> 2], <<>>>>", "<<[b |-> 2, a |-> {0}], <<>>>>", "[y \\in 1..2 |-> IF y = 1 THEN [a |-> {0}, b |-> 2] ELSE <<>>]"}};
  private static final String[] INSIDE = {"%s", "<<%s, 7>>", "[k |-> %s, l |-> 7]", "{%s}", "[k \\in {3, 5} |-> %s]", "<<[k |-> {%s}], [k \\in {3} |-> <<%s>>]>>"};
  private static void pairs(Path d) throws Exception {
    int n = 0; for (String[] l : SAME) for (String in : INSIDE) for (String x : l) for (String y : l) if (!x.equals(y)) {
      String N = "Pa" + n++; Files.writeString(d.resolve(N + ".tla"), "---- MODULE " + N + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES x, s\nGo(z) == x' = z /\\ s' = " + in.replace("%s", x) + "\nInit == x = -40 /\\ s = " + in.replace("%s", x) + "\nNext ==\n  \\/ x < 4 /\\ Go(x + 1)\n  \\/ x = 4 /\\ Go(99)\n  \\/ x = 4 /\\ x' = 1 /\\ s' = " + in.replace("%s", y) + "\nInv == x # 99\nProp == [](x = 4 => [](x < 3 \\/ x > 3))\n====\n");
      Files.writeString(d.resolve(N + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nPROPERTY Prop\nCHECK_DEADLOCK FALSE\n");
    }
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); if (Boolean.getBoolean("pairs")) { pairs(d); return; } long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); int n = 1 + r.nextInt(2), last = 4 + r.nextInt(5), from = 10 + r.nextInt(60), bad = 99, by = 1 + r.nextInt(2); boolean fair = !one(3), early = one(4), view = one(8); String N = "Se" + k; StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES x" + (n > 1 ? ", s, f" : ", s") + "\nvars == <<x, s" + (n > 1 ? ", f" : "") + ">>\n");
      // For each variable one or two values, by the number of the state; each value has one usual way, and the other ones only come in some steps.
      int[][] kind = new int[n][by], way = new int[n][by]; for (int i = 0; i < n; i++) for (int j = 0; j < by; j++) { kind[i][j] = r.nextInt(SAME.length); way[i][j] = r.nextInt(SAME[kind[i][j]].length); }
      String[] v = {"s", "f"}; StringBuilder go = new StringBuilder("Go(z) == x' = z"), init = new StringBuilder("Init == x = -" + from); int first = Math.floorMod(-from, by);
      for (int i = 0; i < n; i++) { String[] u = new String[by]; for (int j = 0; j < by; j++) u[j] = SAME[kind[i][j]][way[i][j]]; go.append(" /\\ " + v[i] + "' = " + (by == 1 ? u[0] : "(IF z % 2 = 0 THEN " + u[0] + " ELSE " + u[1] + ")")); init.append(" /\\ " + v[i] + " = " + u[first]); }
      b.append(go + "\n" + init + "\n"); List<String> next = new ArrayList<>(List.of("x < " + last + " /\\ Go(x + 1)")); for (int i = r.nextInt(3); i > 0; i--) { int p = 1 + r.nextInt(last - 1); next.add("x = " + p + " /\\ Go(" + r.nextInt(p + 1) + ")"); } if (early) { int p = 1 + r.nextInt(last - 1); next.add("x = " + p + " /\\ " + other(r.nextInt(p + 1), n, by, kind, way, v)); }
      List<String> end = new ArrayList<>(List.of("x = " + last + " /\\ Go(" + bad + ")")); int back = r.nextInt(last - 1), t = one(6) ? back : back + 1 + r.nextInt(last - back - 1); end.add("x = " + last + " /\\ " + other(back, n, by, kind, way, v)); if (one(3)) end.add("x = " + last + " /\\ " + other(r.nextInt(last), n, by, kind, way, v)); if (one(3)) end.add("x = " + last + " /\\ Go(" + r.nextInt(last) + ")"); Collections.shuffle(end, r); next.addAll(end); if (one(4)) Collections.shuffle(next, r);
      b.append("Next ==\n"); for (String q : next) b.append("  \\/ " + q + "\n"); b.append("Spec == Init /\\ [][Next]_vars" + (fair ? " /\\ WF_vars(Next)" : "") + "\n"); int how = r.nextInt(4); b.append("Inv == " + (how == 0 ? "x # " + bad + " \\/ x + \"a\" = 1" : "x # " + bad) + "\nSteps == [][x' # " + bad + "]_vars\nLook == <<" + (n > 1 ? "f, " : "") + "x, s>>\n");
      // TLC only reports a second error if some first steps are enough to violate the property, whatever comes behind them. In one model in six that's not so.
      String no = "[](x # " + t + ")", late = pick("<>[](x # " + last + ")", "[](x = " + last + " => [](x = " + t + " => <>(x < 0)))", "(x = " + last + ") ~> (x < 0)", "[]<>(x < 0 \\/ x = " + bad + ")"), soon = pick("[](x = " + last + " => " + no + ")", "[](x = " + last + " => " + no + ")", "[](x = " + last + " => [](x = " + back + " => " + no + "))", "[](x = " + last + " => [](x = " + back + " => [](x = " + last + " => " + no + ")))", "[](x = " + last + " => [](x < " + t + " \\/ x > " + t + "))");
      b.append("Prop == " + (one(6) ? late : soon) + "\n====\n");
      Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), "SPECIFICATION Spec\n" + (how == 1 ? "PROPERTY Steps\n" : "INVARIANT Inv\n") + "PROPERTY Prop\n" + (view ? "VIEW Look\n" : "") + "CHECK_DEADLOCK FALSE\n");
    }
  }
  /** A step to the state `z`, with at least one value in another way than usual. */
  private static String other(int z, int n, int by, int[][] kind, int[][] way, String[] v) {
    int must = r.nextInt(n); StringBuilder b = new StringBuilder("x' = " + z); for (int i = 0; i < n; i++) { int j = z % by, w = way[i][j], all = SAME[kind[i][j]].length; if (i == must || one(2)) w = (w + 1 + r.nextInt(all - 1)) % all; b.append(" /\\ " + v[i] + "' = " + SAME[kind[i][j]][w]); } return b.toString();
  }
}
