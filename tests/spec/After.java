import java.nio.file.*; import java.util.*;
/**
 * After DIR SEED COUNT: models with several workers in which something is wrong with one state (`a`), and another state (`b`) violates a temporal property that a worker of TLC can find itself, while it puts its state into the behavior graph. TLC then often reports both: the others go on until the trace of the first error is out. Which
 * errors come, in which order, and with which exit code TLC ends depends on how far they get: see `Turns`. `list.txt` has a line for each model, with tabs: its name, how many ways there are side by side, the steps at which `a` and `b` lie, what is wrong with `a`, the form of the property, what a state costs (0 to 2), and whether there
 * are other temporal properties beside it.
 *
 * Every fourth model has no `a`, and every fourth one a property that needs a cycle instead: TLC checks these only at the end, and not after an error.
 */
public class After {
  static Random r; static int p(int n) { return r.nextInt(n); }
  static final String[][] ERRORS = {{"type", "1 + \"x\" = 2"}, {"head", "Head(<<>>) = x"}, {"assert", "Assert(FALSE, \"wrong\")"}, {"choose", "(CHOOSE z \\in 1..3 : z > 5) = 1"}, {"domain", "[z \\in 1..3 |-> z][x + y + 9] = 1"}, {"compare", "{x} = x"}, {"field", "[a |-> x].b = 1"}, {"stack", "F(1) = 2"}};
  static final String[] COST = {"TRUE", "Cardinality({z \\in 1..12 : z % 3 = x % 3}) >= 0", "Cardinality({z \\in SUBSET (1..6) : x % 7 \\in z}) >= 0"};
  /** A number between 1 and `n`, small ones as often as large ones. */ static int log(int n) { return (int) Math.min(n, Math.exp(r.nextDouble() * Math.log(n + 1))); }
  public static void main(String[] args) throws Exception {
    Path d = Path.of(args[0]); Files.createDirectories(d); r = new Random(Long.parseLong(args[1])); int n = Integer.parseInt(args[2]); StringBuilder list = new StringBuilder();
    for (int m = 0; m < n; m++) {
      String name = "Af" + args[1] + "x" + m; int w = 2 + log(30), a = 1 + log(150), b = Math.max(2, a - 3 + log(200)), c = p(3), wa = 1 + p(w), wb = 1 + p(w); if (wa == wb) wb = wa % w + 1; int kind = p(3 * ERRORS.length), form = p(4); boolean more = p(3) == 0, none = m % 4 == 3, cycle = m % 8 == 2;
      String e = none ? "none" : kind < ERRORS.length ? ERRORS[kind][0] : kind < 2 * ERRORS.length ? ERRORS[kind - ERRORS.length][0] + "-inv" : new String[] {"violated", "deadlock", "action", "unfinished"}[p(4)], text = kind < 2 * ERRORS.length ? ERRORS[kind % ERRORS.length][1] : null, at = "x = " + wa + " /\\ y = " + a, next = "x = " + wa + " /\\ y = " + (a + 1);
      int end = Math.max(a, b) + 3 + 300 / w; String[] forms = {"[](x = " + wb + " /\\ y = 1 => [](y # " + b + "))", "[](x = " + wb + " => [](y = " + (b - 1) + " => [](y # " + b + ")))", "[](x = " + wb + " /\\ y = 1 => [](y = " + (b - 1) + " => [](y = " + (b - 1) + " \\/ y < " + b + ")))", "[](x = " + wb + " /\\ y >= 1 => [](x = " + wb + " /\\ y < " + b + "))"};
      StringBuilder t = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES x, y\nRECURSIVE F(_)\nF(i) == 1 + F(i + 1)\nInit == x \\in 1.." + w + " /\\ y = 0\nGo == y < " + end + " /\\ y' = y + 1 /\\ " + (e.equals("unfinished") ? "(IF " + at + " THEN TRUE ELSE x' = x)" : "x' = x") + " /\\ " + COST[c]);
      if (e.equals("deadlock")) t.append("\n  /\\ ~(").append(at).append(")"); else if (!none && text != null && !e.endsWith("-inv")) t.append("\n  /\\ (IF ").append(at).append(" THEN ").append(text).append(" ELSE TRUE)");
      t.append("\nNext == Go \\/ (y = " + end + " /\\ " + (cycle ? "y' = y - 2 /\\ x' = x" : "UNCHANGED <<x, y>>") + ")\nInv == y >= 0"); if (e.equals("violated")) t.append(" /\\ ~(").append(next).append(")"); else if (e.endsWith("-inv")) t.append(" /\\ (IF ").append(next).append(" THEN ").append(text).append(" ELSE TRUE)");
      t.append("\nAct == [][").append(e.equals("action") ? "~(" + at + " /\\ y' = " + (a + 1) + ")" : "TRUE").append("]_<<x, y>>\nProp == ").append(cycle ? "<>[](y # " + (end - 1) + ")" : forms[form]).append("\nOther == ").append(p(2) == 0 ? "[]<>(y >= 0)" : "[](y >= 0)").append("\n====\n");
      Files.writeString(d.resolve(name + ".tla"), t); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nPROPERTIES " + (e.equals("action") ? "Act " : "") + "Prop" + (more ? " Other" : "") + "\n"); list.append(String.join("\t", name, "" + w, "" + a, "" + b, e, cycle ? "cycle" : "" + form, "" + c, more ? "more" : "one")).append("\n");
    }
    Files.writeString(d.resolve("list.txt"), list); System.out.println(n + " models");
  }
}
