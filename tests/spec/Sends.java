import java.nio.file.*;
import java.util.*;
/**
 * Random models that send messages: Sends DIRECTORY FIRST COUNT. `msgs' = msgs \cup [type : {"a"}, from : {p}, to : S]`: TLC keeps such a set as it was written. Both sides can be on both sides, there are sets of records, tuples and functions, with different fields, with members that are equal and were written in two ways, and with model values
 * that TLC can't all compare. Other steps add, take out or look for single ones. Some models have a constraint, a view or a symmetry, and the invariants print, count, compare and choose. Then `Output.java`.
 */
public class Sends {
  private final Random r; private final int kind, people, rounds; private final boolean models, odd, mixed, sym, bad; private int names;
  private Sends(long s) { r = new Random(s * 0x9E3779B97F4A7C15L); r.nextInt(); kind = r.nextInt(3); models = p(4); odd = !models && p(3); mixed = p(3); sym = models && p(2); bad = p(8); people = 2 + r.nextInt(3); rounds = people == 4 ? 2 + r.nextInt(2) : 2 + r.nextInt(3); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** Whoever sends. */ private String who() { return of("p", "p", "p", sym ? "p1" : "1", sym ? "p2" : "2"); }
  /** One value of a field: numbers, sets that were written in two ways, or model values. `bad`: now and then one that TLC can't compare with the others. */
  private String one() { if (bad && p(6)) return of("{1}", "\"x\"", "A_1".replace("A_1", models ? "B_1" : "{}"), "7"); return odd ? of("{1, 2}", "1..2", "{2, 1}", "{p}", "(p..p)", "{1}", "(1..1)") : models ? of("A_1", "A_2", "A_1", "m1", sym ? "p" : "A_2") : of("1", "2", "3", "p", "p", "pc[p]"); }
  private String some() { switch (r.nextInt(7)) { case 0: return odd || models ? "{" + one() + "}" : "1..2"; case 1: case 2: return "{" + one() + ", " + one() + "}"; case 3: return odd || models ? "{" + one() + "}" : "K"; case 4: return odd || models ? "{" + one() + "}" : of("{3, 1, 2}", "1..3", "{p, 1}", "{x \\in 1..3 : x # p}", "S"); default: return "{" + one() + "}"; } }
  /** A set of messages that TLC keeps as it was written. */
  private String set() {
    int k = mixed && p(3) ? r.nextInt(3) : kind; switch (k) {
      case 0: { int f = mixed ? r.nextInt(3) : 0; return f == 0 ? "[from : {p}, to : " + some() + ", type : {" + of("\"a\"", "\"b\"", "\"c\"") + "}]" : f == 1 ? "[from : {" + who() + ", " + who() + "}, type : {\"d\"}]" : "[type : {\"a\", \"e\"}, val : " + some() + "]"; }
      case 1: return p(4) && mixed ? "({p} \\X " + some() + " \\X " + some() + ")" : "({" + who() + "} \\X " + some() + ")";
      default: return "[" + of("{1, 2}", "1..2", mixed && !sym ? "{p}" : "{2, 1}", models ? "{m1, A_1}" : "1..2") + " -> " + some() + "]";
    }
  }
  private String message() { switch (kind) { case 0: return "[from |-> " + who() + ", to |-> " + one() + ", type |-> " + of("\"a\"", "\"b\"") + "]"; case 1: return "<<" + who() + ", " + one() + ">>"; default: return "[i \\in 1..2 |-> " + one() + "]"; } }
  /** What a first set can be besides one that TLC keeps as it was written: a list, one of several, an interval, or no set at all. */
  private String odds() { switch (r.nextInt(5)) { case 0: return "{" + free(message()) + "}"; case 1: return "{" + free(message()) + ", " + free(message()) + "}"; case 2: return "(IF Cardinality(Who) > 1 THEN {" + free(message()) + "} ELSE {})"; case 3: return p(2) ? "<<" + free(message()) + ">>" : "[x |-> 1]"; default: return p(2) ? "1..3" : "{x \\in " + free(set()) + " : x # " + free(message()) + "}"; } }
  private String next(String m) { if (!p(5)) return next1(m); String c = of("pc[p] = 1", "pc[p] > 0", truth(m), truth(m)); return "(IF " + c + " THEN " + next1(m) + " ELSE " + (p(3) ? m : p(3) ? "(IF pc[p] = 2 THEN " + next1(m) + " ELSE " + next1(m) + ")" : next1(m)) + ")"; }
  /** Another set that TLC keeps as it was written: a filter, a difference, a union or the subsets of a set. */
  private String other() { String x = "z" + ++names; switch (r.nextInt(6)) { case 0: return "{" + x + " \\in " + set() + " : " + x + " # " + message() + "}"; case 1: return "(" + set() + " \\ " + set() + ")"; case 2: return "(" + set() + " \\cup " + set() + ")"; case 3: return "UNION {" + set() + ", " + set() + "}"; case 4: return "(" + set() + " \\cap " + set() + ")"; default: return "Old"; } }
  private String next1(String m) {
    switch (r.nextInt(20)) {
      case 16: case 17: return "(" + m + " \\cup " + other() + ")"; case 18: { String x = "z" + ++names; return "{" + x + " \\in " + m + " : " + x + " # " + message() + "}"; }
      case 0: return "(" + set() + " \\cup " + m + ")"; case 1: return "((" + m + " \\cup " + set() + ") \\cup " + set() + ")"; case 2: return "(" + m + " \\cup {" + message() + "})"; case 3: return "((" + m + " \\ {" + message() + "}) \\cup " + set() + ")"; case 4: return "UNION {" + m + ", " + set() + "}";
      case 5: return "(" + m + " \\cup (IF pc[p] = 1 THEN " + set() + " ELSE " + set() + "))"; case 6: return "(" + m + " \\ " + set() + ")"; case 7: return "(" + m + " \\cup Old)"; default: return "(" + m + " \\cup " + set() + ")";
    }
  }
  private String truth(String m) { String x = "y" + ++names; switch (r.nextInt(7)) { case 0: return message() + " \\in " + m; case 1: return "Cardinality(" + m + ") < " + (3 + r.nextInt(20)); case 2: return "(\\E " + x + " \\in " + m + " : " + x + " \\in Old)"; case 3: return "(\\A " + x + " \\in " + m + " : " + x + " \\in " + m + ")"; case 4: return "Old \\subseteq " + m; case 5: return m + " = Old"; default: return m + " # {}"; } }
  private String text(String m) { String x = "w" + ++names; switch (r.nextInt(5)) { case 0: return m; case 1: return "Cardinality(" + m + ")"; case 2: return "ToString(" + m + ")"; case 3: return "{<<" + x + ", 0>> : " + x + " \\in " + m + "}"; default: return "(IF " + m + " = {} THEN 0 ELSE CHOOSE " + x + " \\in " + m + " : TRUE)"; } }
  /** Without the names that only an action has. */ private String free(String t) { return t.replace("pc[p]", "1").replace("(p..p)", "(2..2)").replaceAll("\\bp\\b", sym ? "p1" : "1"); }
  private String model(String name, StringBuilder cfg) {
    String who = sym ? "{p1, p2" + (people > 2 ? ", p3" : "") + "}" : "1.." + people;
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\n"); if (models) b.append("CONSTANTS A_1, A_2, B_1, m1, p1, p2, p3\n"); b.append("VARIABLES pc, msgs, more\nWho == ").append(who).append("\nS == {3, 1}\nK == {2} \\cup {1}\n");
    b.append("Old == ").append(free(set())).append("\nInit == /\\ pc = [q \\in Who |-> 0]\n        /\\ msgs = ").append(p(12) ? "(CHOOSE k \\in {1} : TRUE) :> 1" : p(6) ? odds() : p(3) ? free(set()) : p(4) ? "Old" : "{}").append("\n        /\\ more = ").append(p(3) ? "Old" : "{}").append("\n");
    b.append("Step(p) == /\\ pc[p] < ").append(rounds).append("\n           /\\ pc' = [pc EXCEPT ![p] = @ + 1]\n           /\\ ");
    boolean late = p(5); String m2 = p(2) ? "more' = more" : "more' = " + of("msgs", next("more"), next("more"), late ? "msgs'" : "msgs"); int k = 1 + r.nextInt(3);
    b.append("\\/ /\\ pc[p] = 0").append(p(3) ? " /\\ (" + truth("msgs") + " \\/ pc[p] = 0)" : "").append("\n                 /\\ msgs' = ").append(next("msgs")).append("\n                 /\\ ").append(m2).append("\n"); for (int i = 1; i <= k; i++) b.append("              \\/ /\\ pc[p] ").append(i == k ? ">= " : "= ").append(i).append("\n                 /\\ msgs' = ").append(p(7) ? "{}" : next("msgs")).append("\n                 /\\ more' = ").append(p(2) ? "more" : of("msgs", next("more"), late ? "msgs'" : "more")).append("\n");
    b.append("Next == \\E p \\in Who : Step(p)\nSum == ").append(sym ? "Cardinality({q \\in Who : pc[q] = 1})" : "pc[1] + 2 * pc[2]").append("\n");
    b.append("Say == ").append(p(2) ? "TRUE" : "(Sum # " + r.nextInt(4) + " \\/ PrintT(<<Sum, " + free(text("msgs")) + ", " + free(text("more")) + ">>))").append("\nInv == (").append(free(truth("msgs"))).append(") \\/ Sum < ").append(p(3) ? 4 : 99).append("\nInv2 == (").append(free(truth("more"))).append(") \\/ (").append(free(truth("msgs"))).append(") \\/ Sum >= 0\n");
    if (p(7)) { b.append("Spec == Init /\\ [][Next]_<<pc, msgs, more>> /\\ WF_<<pc, msgs, more>>(Next)\nProp == ").append(of("<>(Sum >= " + (1 + r.nextInt(5)) + ")", "[]<>(" + free(truth("msgs")) + ")", "(Sum = 1) ~> (" + free(truth("msgs")) + ")")).append("\n"); cfg.append("SPECIFICATION Spec\nPROPERTY Prop\n"); } else cfg.append("INIT Init\nNEXT Next\n");
    cfg.append("CHECK_DEADLOCK FALSE\nINVARIANTS Say Inv Inv2\n"); if (models) cfg.append("CONSTANTS A_1 = A_1\n  A_2 = A_2\n  B_1 = B_1\n  m1 = m1\n  p1 = p1\n  p2 = p2\n  p3 = p3\n"); if (sym) { b.append("Sym == Permutations(Who)\n"); cfg.append("SYMMETRY Sym\n"); }
    if (p(7)) { b.append("Look == <<pc, ").append(of("msgs", "Cardinality(msgs)", "more")).append(">>\n"); cfg.append("VIEW Look\n"); } if (p(4)) { b.append("Few == Sum < 9 /\\ ((").append(free(truth("msgs"))).append(") \\/ Sum < ").append(p(3) ? 3 : 99).append(")\n"); cfg.append("CONSTRAINT Few\n"); } if (p(8)) { b.append("Act == (").append(free(truth("msgs'"))).append(") \\/ Sum < 99\n"); cfg.append("ACTION_CONSTRAINT Act\n"); }
    return b.append("====\n").toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "Se" + i; StringBuilder c = new StringBuilder(); String t = new Sends(i).model(m, c); Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), c.toString()); }
  }
}
