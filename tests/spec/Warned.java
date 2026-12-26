import java.nio.file.*; import java.util.*;
/**
 * Warned DIR SEED COUNT: random specifications in which TLC warns: `EXCEPT` outside of the domain and `UNCHANGED` of a variable that has another value. TLC prints its very first warning twice, so what counts is how often something is evaluated until
 * the same warning comes again, and when. The warnings stand in one place each or in several: in a step, a constraint, a constraint of steps, an invariant whose variables few steps change, a property of steps, the subscript or the step of a
 * fairness condition, `ENABLED`, a predicate behind [], <> or ~>, a view. Each is true or false without it, and comes in a few states only, early or late. An invariant prints most states, so the output says when a warning comes. Several invariants
 * can use the same operator that prints or warns.
 */
public class Warned {
  static Random r; static int top, marks; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  static String when() { return p("n = " + r.nextInt(top + 1), "n = " + r.nextInt(top + 1), "n = " + r.nextInt(top + 1), "n > " + r.nextInt(top + 1), "n % 7 = " + r.nextInt(7), "a = " + r.nextInt(3) + " /\\ n > " + r.nextInt(top + 1), "g[1] = " + r.nextInt(3)); }
  /** What warns, as something that is true: the text is the same each time, wherever the state. */
  static String except() { return p("[g EXCEPT ![7] = 0] = g", "[g EXCEPT ![" + p("3", "0", "n + 9", "a + 5") + "] = 1][1] < 99", "[g EXCEPT ![1] = @, ![5] = 2] = g", "[[x \\in 1..2 |-> 0] EXCEPT ![3] = 0][1] = 0", "[[k |-> <<1, 2>>] EXCEPT !.k[4] = 0].k[1] = 1", "[[k |-> 1] EXCEPT !.z = 0].k = 1"); }
  static String unchanged() { return "(UNCHANGED " + p("a", "b", "g", "n", "<<a, b>>", "<<n, g>>") + " \\/ " + p("TRUE", "TRUE", "n' >= 0", "n # " + r.nextInt(top + 1)) + ")"; }
  static String loud(boolean step) { String s = step && one(2) ? unchanged() : one(4) ? "Op" : "(" + except() + ")"; return one(5) ? s : one(2) ? "(" + when() + " => " + s + ")" : "(~(" + when() + ") \\/ " + s + ")"; }
  static String plain() { return p("n >= 0", "a < 9", "b \\in 0..1", "g[1] < 9", "n = " + r.nextInt(top + 1), "a = " + r.nextInt(3), "n > " + r.nextInt(top + 1), "b = 1", "g[2] = 0"); }
  static String pred(int warn) { String s = "(" + plain() + ")"; if (one(warn)) s = "(" + (one(2) ? loud(false) + " /\\ " + s : s + " /\\ " + loud(false)) + ")"; return one(5) ? "(~" + s + ")" : s; }
  static String prop(int w) { return switch (r.nextInt(9)) { case 0 -> "<>" + pred(w); case 1 -> "[]<>" + pred(w); case 2 -> "<>[]" + pred(w); case 3, 4 -> "(" + pred(w) + " ~> " + pred(w) + ")"; case 5 -> "[](" + pred(w) + " => <>" + pred(w) + ")"; case 6 -> "(<>[]" + pred(w) + " \\/ []<>" + pred(w) + ")"; case 7 -> "([]<><<" + p("Next", "A0") + ">>_vars \\/ <>" + pred(w) + ")"; default -> "([](" + pred(w) + " \\/ <>" + pred(w) + ") \\/ <>[]" + pred(w) + ")"; }; }
  static String sub() { return p("vars", "vars", "<<n, a>>", "n", "a"); }
  static String fair(int w) { String s = switch (r.nextInt(5)) { case 0, 1 -> "Next"; case 2 -> "A0"; case 3 -> "(n' = n /\\ b' = 1 - b /\\ UNCHANGED <<a, g>>)"; default -> "(\\E x \\in 0..1 : b' = x /\\ UNCHANGED <<n, a, g>>)"; }; if (one(w)) s = "(" + s + " /\\ " + loud(true) + ")"; return p("WF_", "WF_", "SF_") + sub() + "(" + s + ")"; }
  public static void main(String[] v) throws Exception {
    Path d = Path.of(v[0]); Files.createDirectories(d); long seed = Long.parseLong(v[1]);
    for (int i = 0; i < Integer.parseInt(v[2]); i++) {
      r = new Random(seed * 1000003 + i * 7919); r.nextInt(); String name = "V" + seed + "_" + i; top = p("6", "9", "14", "30").equals("6") ? 6 : 6 + r.nextInt(30); boolean live = one(2), loop = one(2); marks = 0;
      // where a warning can come: mostly in one or two places
      Set<Integer> at = new HashSet<>(); int many = one(3) ? 2 : one(5) ? 3 : 1; while (at.size() < many) at.add(r.nextInt(live ? 9 : 5)); int[] w = new int[9]; for (int j = 0; j < 9; j++) w[j] = at.contains(j) ? 1 + r.nextInt(2) : 1000;
      StringBuilder t = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, TLC\nVARIABLES n, a, b, g\nvars == <<n, a, b, g>>\nOp == " + (one(3) ? "PrintT(<<\"op\", n>>)" : "(" + except() + ")") + "\n"), c = new StringBuilder("SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\n");
      int k = 1 + r.nextInt(3); List<String> l = new ArrayList<>();
      for (int j = 0; j < k; j++) { List<String> q = new ArrayList<>(); if (j > 0) q.add(p("n % 2 = 0", "a > 0", "n > 2")); q.add(loop ? "n' = (n + 1) % " + (top + 1) : "n < " + top + " /\\ n' = n + 1"); q.add("a' = " + (one(2) ? "a" : p("(a + 1) % 3", "0", "n % 3"))); q.add(one(4) ? "b' \\in 0..1" : "b' = " + p("b", "b", "1 - b")); q.add("g' = " + p("g", "g", "[g EXCEPT ![1] = a]", "[g EXCEPT ![1] = (@ + 1) % 3]")); if (one(w[0])) q.add(1 + r.nextInt(q.size()), loud(true)); if (one(w[0])) q.add(1 + r.nextInt(q.size()), loud(false)); int f = 0; for (int z = 0; z < q.size(); z++) if (q.get(z).contains("' ")) f = z; List<String> e = new ArrayList<>(q); for (String z : q) if (z.contains("UNCHANGED")) { e.remove(z); e.add(z); } t.append("A" + j + " == " + String.join(" /\\ ", e) + "\n"); l.add("A" + j); }
      t.append("Next == " + String.join(" \\/ ", l) + (one(4) ? " \\/ (n = " + r.nextInt(top + 1) + " /\\ n' = " + r.nextInt(3) + " /\\ UNCHANGED <<a, b, g>>)" : "") + "\nInit == n " + (one(4) ? "\\in 0.." + top : "= 0") + " /\\ a " + (one(3) ? "\\in 0..1" : "= " + r.nextInt(3)) + " /\\ b = 0 /\\ g = <<0, 0>>" + (one(w[0]) && one(3) ? " /\\ " + loud(false) : "") + "\n");
      StringBuilder s = new StringBuilder("Spec == Init /\\ [][Next]_vars"); if (live) { if (!one(8)) s.append(" /\\ ").append(fair(w[5])); if (one(3)) s.append(" /\\ ").append(fair(w[5])); } t.append(s).append("\n");
      if (!one(6)) { t.append("Say == PrintT(<<\"s\", n, a, b>>)\n"); }
      List<String> inv = new ArrayList<>(); if (t.indexOf("Say ==") >= 0) inv.add("Say"); int ni = at.contains(1) ? 1 + r.nextInt(3) : r.nextInt(2);
      for (int j = 0; j < ni; j++) { t.append("I" + j + " == " + (one(w[1]) ? "(" + p("n >= 0", "a >= 0", "g[1] >= 0", "TRUE") + ") /\\ " + loud(false) + (one(3) ? " /\\ " + loud(false) : "") : p("n >= 0", "a < 9 /\\ g[1] < 9", "b < 2")) + "\n"); inv.add("I" + j); } Collections.shuffle(inv, r); for (String x : inv) c.append("INVARIANT " + x + "\n");
      if (one(w[2])) { t.append("C0 == " + p("n < 99", "TRUE", "n # " + (top - 1)) + " /\\ " + loud(false) + "\n"); c.append("CONSTRAINT C0\n"); }
      if (one(w[3])) { t.append("C1 == " + p("n' < 99", "TRUE") + " /\\ " + loud(true) + "\n"); c.append("ACTION_CONSTRAINT C1\n"); }
      if (one(w[4])) { t.append("Q0 == [][" + p("n' < 99", "TRUE") + " /\\ " + loud(true) + "]_vars\n"); c.append("PROPERTY Q0\n"); }
      if (live) { int np = 1 + r.nextInt(2); for (int j = 0; j < np; j++) { t.append("P" + j + " == " + prop(w[6]) + (one(3) ? " \\/ " + prop(w[6]) : "") + "\n"); c.append("PROPERTY P" + j + "\n"); } if (one(w[7])) { t.append("P9 == []<>(ENABLED (" + p("Next", "A0", "(n' = n /\\ b' = 1 - b /\\ UNCHANGED <<a, g>>)") + " /\\ " + loud(true) + ") \\/ n >= 0)\n"); c.append("PROPERTY P9\n"); } }
      if (one(w[8]) || one(30)) { t.append("V0 == <<n, a, " + p("b", "0") + ", g, " + (one(w[8]) ? "IF " + when() + " THEN " + p("[g EXCEPT ![7] = 0]", "[g EXCEPT ![n + 5] = 0]") + " ELSE g" : "n") + ">>\n"); c.append("VIEW V0\n"); }
      Files.writeString(d.resolve(name + ".tla"), t + "====\n"); Files.writeString(d.resolve(name + ".cfg"), c.toString()); if (one(14)) Files.writeString(d.resolve(name + ".args"), p("-nowarning", "-lncheck final", "-continue", "-deadlock"));
    }
  }
}
