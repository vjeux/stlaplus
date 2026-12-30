import java.nio.file.*; import java.util.*;
/**
 * Races DIR SEED COUNT: models with two ends, for several workers. Something is wrong with one state (`a`), and with another one behind it in the queue (`b`): an error, a violated invariant, or no next state. TLC reports what comes first, and to fail takes Java some milliseconds, in which the others go on. So it depends on the distance,
 * on what a state costs, on how many were done before, and on the kind of error, which of the two it is: see `Turns`. `list.txt` has a line for each model, with tabs: its name, the group, the numbers of `a` and `b` in the queue, what is wrong with them, what a state costs (0 to 3), how many states wait when `a` is taken, how many
 * next states `a` has, what every third state costs (0 to 3), and whether something was printed before.
 *
 * Groups: `first`, `a` is one of the first eight states, in a graph with one to four ways or a tree. `narrow`, two to twelve ways side by side, and `a` comes later. `tree`, each state has two next ones. `wide`, all states of one level, and `a` is one of the later ones. `many`, the same, but `a` is one of the first three, and hundreds
 * wait. `fan`, `a` has up to some hundred next states, and the last one is wrong.
 */
public class Races {
  static Random r; static int p(int n) { return r.nextInt(n); }
  /** Errors, by the name that `list.txt` has for them. */
  static final String[][] ERRORS = {{"type", "1 + \"x\" = 2"}, {"head", "Head(<<>>) = x"}, {"assert", "Assert(FALSE, \"wrong\")"}, {"choose", "(CHOOSE z \\in 1..3 : z > 5) = 1"}, {"domain", "[z \\in 1..3 |-> z][x + y + 9] = 1"}, {"compare", "{x} = x"}, {"field", "[a |-> x].b = 1"}, {"set", "x \\in x"}, {"if", "IF x THEN TRUE ELSE FALSE"}, {"mod", "x % 0 = 1"}};
  static final String[] COST = {"TRUE", "Cardinality({z \\in 1..12 : z % 3 = x % 3}) >= 0", "Cardinality({z \\in SUBSET (1..6) : x % 7 \\in z}) >= 0", "Cardinality({z \\in SUBSET (1..9) : x % 7 \\in z}) >= 0"};
  /** A number between 1 and `n`, small ones as often as large ones. */ static int log(int n) { return (int) Math.min(n, Math.exp(r.nextDouble() * Math.log(n + 1))); }
  /** What is wrong with a state: a name, and the expression if it is an error; and whether the invariant finds it in the next state. */ record Wrong(String name, String text, boolean inv) { boolean error() { return text != null; } String says() { return error() && inv ? name + "-inv" : name; } }
  static Wrong wrong(int errors, boolean stuck) { if (p(100) < errors) { String[] e = ERRORS[p(ERRORS.length)]; return new Wrong(e[0], e[1], p(3) == 0); } return p(2) == 0 && stuck ? new Wrong("deadlock", null, false) : new Wrong("violated", null, true); }
  public static void main(String[] args) throws Exception {
    Path d = Path.of(args[0]); Files.createDirectories(d); r = new Random(Long.parseLong(args[1])); int n = Integer.parseInt(args[2]); StringBuilder list = new StringBuilder(); String[] groups = {"first", "narrow", "tree", "wide", "many", "fan"};
    for (int m = 0; m < n; m++) {
      String g = groups[m % groups.length], name = "Rc" + args[1] + "x" + m; int c = p(4), c3 = p(3) == 0 ? p(4) : c, a, w, fan = 1; boolean tree = g.equals("tree") || g.equals("first") && p(2) == 0, printed = p(8) == 0;
      switch (g) { case "first": a = 1 + p(8); w = 1 + p(4); break; case "narrow": w = 2 + p(11); a = 8 + log(1200); break; case "tree": a = 8 + log(900); w = 0; break; case "wide": w = 600 + p(2500); a = 20 + p(w - 100); break; case "fan": w = 2 + log(600); a = 1 + log(600); fan = 1 + log(600); break; default: w = 300 + log(2500); a = 1 + p(3); }
      if (tree) w = 0; int b = a + log(g.equals("first") ? 60 : g.equals("wide") || g.equals("many") ? 500 : g.equals("fan") ? 1500 : 200), last = b + 500, top = tree ? 1 + (int) Math.ceil(Math.log(last) / Math.log(2)) : 2 + last / w, waits = tree ? a : Math.max(0, w - 1);
      Wrong e = wrong(75, fan == 1), f = wrong(25, true); while (f.name.equals(e.name) && !e.name.equals("violated")) f = wrong(25, true);
      // The state number k of the queue, as x and y; its next state has the same x and the next y, or in a tree one of two.
      String at = tree ? "x = " + a : "x = " + ((a - 1) % w + 1) + " /\\ y = " + (a - 1) / w, bt = tree ? "x = " + b : "x = " + ((b - 1) % w + 1) + " /\\ y = " + (b - 1) / w, an = tree ? "x = " + 2 * a : "x = " + ((a - 1) % w + 1 + (fan > 1 ? fan * 100000 : 0)) + " /\\ y = " + ((a - 1) / w + 1), bn = tree ? "x = " + 2 * b : "x = " + ((b - 1) % w + 1) + " /\\ y = " + ((b - 1) / w + 1);
      StringBuilder t = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES x, y\nInit == " + (tree ? "x = 1" : "x \\in 1.." + w) + " /\\ y = 0" + (printed ? " /\\ (x = 1 => PrintT(<<x, \"begins\">>))" : "") + "\nWork == " + (c == c3 ? COST[c] : "IF x % 3 = 0 THEN " + COST[c3] + " ELSE " + COST[c]) + "\n");
      String to = tree ? "x' \\in {2 * x, 2 * x + 1}" : "x' = x";
      if (fan > 1) to = "(IF " + at + " THEN \\E u \\in 1.." + fan + " : x' = (IF u = 1 THEN x ELSE u * 100000 + x)" + (e.error() && !e.inv ? " /\\ (IF u = " + fan + " THEN " + e.text + " ELSE TRUE)" : "") + " ELSE x' = x)";
      t.append("Go == y < " + top + " /\\ y' = y + 1 /\\ " + to + " /\\ Work"); for (Wrong q : new Wrong[] {e, f}) { String s = q == e ? at : bt; if (q.name.equals("deadlock")) t.append("\n  /\\ ~(").append(s).append(")"); else if (q.error() && !q.inv && (q == f || fan == 1)) t.append("\n  /\\ (IF ").append(s).append(" THEN ").append(q.text).append(" ELSE TRUE)"); }
      t.append("\nNext == Go \\/ (y = " + top + " /\\ UNCHANGED <<x, y>>)\n"); for (Wrong q : new Wrong[] {e, f}) { String s = q == e ? an : bn; t.append(q == e ? "Inv == y >= 0" : "Also == y >= 0"); if (q.name.equals("violated")) t.append(" /\\ ~(").append(s).append(")"); else if (q.error() && q.inv) t.append(" /\\ (IF ").append(s).append(" THEN ").append(q.text).append(" ELSE TRUE)"); t.append("\n"); }
      Files.writeString(d.resolve(name + ".tla"), t.append("====\n")); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nINVARIANTS Inv Also\n"); list.append(String.join("\t", name, g, "" + a, "" + b, e.says(), f.says(), "" + c, "" + waits, "" + fan, "" + c3, printed ? "printed" : "quiet", tree ? "tree" : "ways")).append("\n");
    }
    Files.writeString(d.resolve("list.txt"), list); System.out.println(n + " models");
  }
}
