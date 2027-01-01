import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Writes modules that are hard for SANY's level checking: sections of RECURSIVE definitions with others in between, LETs in them, operators as arguments, names of
 * parameters that only count in some places, primes and temporal operators, quantifiers, instances, assumptions, and the same expression again and again.
 * About half of them have no level error; the others have one that shows in the first round, in the second, or only where the module is instantiated.
 *
 *   java LevelSpecs.java DIR HOW-MANY [FIRST]
 *
 * For `Semantic.java` and `Levels.java`: TLC's classes and those of `overlay/` have to print the same.
 */
public class LevelSpecs {
  static Random r;
  static boolean wrong; // whether something with a too high level may come
  static List<Def> defs;
  static int fresh;

  /** An operator: its name and how many arguments it has. `higher`: its first argument is an operator with one argument. */
  record Def(String name, int arity, boolean higher) {}

  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }

  /** An expression with the names that are around. `top`: the highest level that it should have: 0 constant, 1 state, 2 action, 3 temporal. */
  static String expr(int deep, int top, List<String> names, List<String> ops) {
    if (wrong && n(60) == 0) top = 3;
    if (deep <= 0 || n(6) == 0) return atom(top, names);
    switch (n(18)) {
      case 0: case 1: return "(" + expr(deep - 1, top, names, ops) + one(" + ", " = ", " \\in ", " /\\ ", " \\/ ", " \\cup ", " => ") + expr(deep - 1, top, names, ops) + ")";
      case 2: return "<<" + expr(deep - 1, top, names, ops) + ", " + expr(deep - 1, top, names, ops) + ">>";
      case 3: return "IF " + expr(deep - 1, top, names, ops) + " THEN " + expr(deep - 1, top, names, ops) + " ELSE " + expr(deep - 1, top, names, ops);
      case 4: { String b = "b" + fresh++; List<String> l = with(names, b); return "(" + one("\\E ", "\\A ") + b + " \\in " + expr(deep - 1, Math.min(top, 2), names, ops) + " : " + expr(deep - 1, top, l, ops) + ")"; }
      case 5: { String b = "b" + fresh++; List<String> l = with(names, b); return one("{" + b + " \\in " + expr(deep - 1, Math.min(top, 1), names, ops) + " : " + expr(deep - 1, top, l, ops) + "}", "[" + b + " \\in " + expr(deep - 1, Math.min(top, 1), names, ops) + " |-> " + expr(deep - 1, top, l, ops) + "]"); }
      case 6: if (top >= 2) return "(" + expr(deep - 1, 1, names, ops) + ")'"; return atom(top, names);
      case 7: if (top >= 2 && wrong && n(4) == 0) return one("[]", "<>") + "(" + expr(deep - 1, 2, names, ops) + ")"; if (top >= 3) return one("[]", "<>") + "(" + expr(deep - 1, one("1", "1", "3").charAt(0) - '0', names, ops) + ")"; return atom(top, names);
      case 8: if (top >= 3) return one("[][", "<><<") .startsWith("[]") ? "[][" + expr(deep - 1, 2, names, ops) + "]_x" : "<><<" + expr(deep - 1, 2, names, ops) + ">>_x"; if (top >= 1) return "ENABLED (" + expr(deep - 1, 2, names, ops) + ")"; return atom(top, names);
      case 9: return let(deep, top, names, ops);
      case 10: if (!ops.isEmpty()) return ops.get(n(ops.size())) + "(" + expr(deep - 1, Math.min(top, 1), names, ops) + ")"; return atom(top, names);
      case 11: return "[f \\in " + expr(deep - 1, Math.min(top, 1), names, ops) + " |-> f][" + expr(deep - 1, top, names, ops) + "]";
      case 12: return "[" + expr(deep - 1, top, names, ops) + " EXCEPT ![1] = " + one("@", "@ + 1", expr(deep - 1, top, names, ops)) + "]";
      case 13: if (top >= 3 && n(3) == 0) { String e = "(" + expr(deep - 1, 2, names, ops) + ")"; return "(" + (n(2) == 0 ? "[][" + e + "]_x" : "<><<" + e + ">>_x") + one(" /\\ ", " => ", " ~> ") + (wrong && n(2) == 0 ? one("[]", "<>") + e : n(2) == 0 ? "[][" + e + "]_y" : "<><<" + e + ">>_y") + ")"; } if (n(3) == 0) { String b = "b" + fresh++; return "(CHOOSE " + b + " \\in " + expr(deep - 1, Math.min(top, 1), names, ops) + " : " + expr(deep - 1, Math.min(top, 1), with(names, b), ops) + ")"; } return top >= 2 ? "(UNCHANGED " + expr(deep - 1, 1, names, ops) + ")" : atom(top, names);
      default: return call(deep, top, names, ops);
    }
  }

  static List<String> with(List<String> l, String s) { List<String> k = new ArrayList<>(l); k.add(s); return k; }

  static String atom(int top, List<String> names) {
    if (top >= 2 && n(4) == 0) return one("x'", "y'");
    if (top >= 1 && n(3) == 0) return one("x", "y");
    if (!names.isEmpty() && n(3) != 0) return names.get(n(names.size()));
    return one("1", "2", "\"a\"", "TRUE", "{}", "{1, 2}", "C", "D", "<<1, 2, 3, 4>>");
  }

  /** A definition, called with arguments. The same few calls come again and again, as in specifications that a program has written. */
  static String call(int deep, int top, List<String> names, List<String> ops) {
    List<Def> l = new ArrayList<>(); for (Def d : defs) if (d.name.length() > 0) l.add(d);
    if (l.isEmpty()) return atom(top, names);
    Def d = n(3) == 0 ? l.get(l.size() - 1 - n(Math.min(3, l.size()))) : l.get(n(l.size()));
    if (d.arity == 0) return d.name;
    StringBuilder b = new StringBuilder(d.name).append('(');
    for (int i = 0; i < d.arity; i++) {
      if (i > 0) b.append(", ");
      if (i == 0 && d.higher) b.append(operator(deep, top, names, ops)); else b.append(n(3) == 0 ? atom(top, names) : expr(deep - 1, top, names, ops));
    }
    return b.append(')').toString();
  }

  /** Something with one argument: a definition, a parameter that is an operator itself, or a LAMBDA. */
  static String operator(int deep, int top, List<String> names, List<String> ops) {
    List<String> l = new ArrayList<>(ops); for (Def d : defs) if (d.arity == 1 && !d.higher) l.add(d.name);
    if (l.isEmpty() || n(4) == 0) { String b = "b" + fresh++; return "LAMBDA " + b + " : " + expr(deep - 1, top, with(names, b), ops); }
    return l.get(n(l.size()));
  }

  static String let(int deep, int top, List<String> names, List<String> ops) {
    int k = 1 + n(3), before = defs.size(); StringBuilder b = new StringBuilder("(LET "); boolean rec = n(3) == 0; List<Def> mine = new ArrayList<>();
    for (int i = 0; i < k; i++) mine.add(new Def("L" + fresh++, n(3), false));
    if (rec) for (Def d : mine) if (n(2) == 0) { b.append("RECURSIVE ").append(d.name).append(d.arity == 0 ? "" : d.arity == 1 ? "(_)" : "(_, _)").append(" "); defs.add(d); }
    for (Def d : mine) { b.append(define(d, deep - 1, top, names, ops)).append(" "); if (!defs.contains(d)) defs.add(d); }
    b.append("IN ").append(expr(deep - 1, top, names, ops)).append(")"); while (defs.size() > before) defs.remove(defs.size() - 1);
    return b.toString();
  }

  static String define(Def d, int deep, int top, List<String> names, List<String> ops) {
    List<String> l = new ArrayList<>(names), o = new ArrayList<>(ops); StringBuilder b = new StringBuilder(d.name);
    for (int i = 0; i < d.arity; i++) {
      String p = "p" + fresh++; b.append(i == 0 ? "(" : ", ").append(p);
      if (i == 0 && d.higher) { b.append("(_)"); o.add(p); } else l.add(p);
    }
    if (d.arity > 0) b.append(")");
    return b.append(" == ").append(expr(deep, top, l, o)).toString();
  }

  static int top() { return n(8) == 0 ? 3 : n(3); }

  /** A module with nothing but declarations, for an INSTANCE. */
  static String bare;
  static String module(String name, String other) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Naturals, Sequences\nCONSTANTS C, D" + (n(3) == 0 ? ", Op(_)" : "") + "\nVARIABLES x, y\n"); defs = new ArrayList<>(); fresh = 0; if (b.indexOf("Op(_)") > 0 && n(5) != 0) defs.add(new Def("Op", 1, false)); int k = 4 + n(12), a = 0;
    for (int i = 0; i < k; ) {
      if (n(3) != 0) { Def d = new Def("F" + i++, n(4), false); d = new Def(d.name, d.arity, d.arity > 0 && n(5) == 0); b.append(define(d, 1 + n(4), top(), List.of(), List.of())).append("\n"); defs.add(d); continue; }
      // A section: some are declared, others stand in between, and a name can come before its definition.
      int m = 2 + n(5); List<Def> l = new ArrayList<>(); for (int j = 0; j < m; j++) { int q = n(4); l.add(new Def("F" + i++, q, q > 0 && n(6) == 0)); }
      for (Def d : l) if (n(2) == 0 && !d.higher) { b.append("RECURSIVE ").append(d.name).append(d.arity == 0 ? "" : d.arity == 1 ? "(_)" : d.arity == 2 ? "(_, _)" : "(_, _, _)").append("\n"); defs.add(d); }
      int t = top(); for (Def d : l) { b.append(define(d, 1 + n(4), n(4) == 0 ? top() : t, List.of(), List.of())).append("\n"); if (!defs.contains(d)) defs.add(d); }
    }
    if (other != null) b.append(n(2) == 0 ? "I == INSTANCE " + other + " WITH C <- " + expr(2, n(2), List.of(), List.of()) + ", D <- " + expr(1, n(2), List.of(), List.of()) + "\n" : "I(q) == INSTANCE " + other + " WITH x <- " + expr(2, 1, List.of("q"), List.of()) + "\n");
    if (other != null && n(3) == 0) b.append(one("J == LET K == INSTANCE " + other + " WITH C <- " + expr(1, n(3), List.of(), List.of()) + ", D <- 2 IN x\n", "INSTANCE " + other + "\n", "J == INSTANCE " + other + "\n"));
    if (bare != null) b.append(one("B == ", "", "B(q) == ")).append("INSTANCE " + bare + " WITH C <- " + expr(2, n(4), List.of(), List.of()) + (n(2) == 0 ? "" : ", x <- " + expr(1, n(3), List.of(), List.of())) + "\n");
    while (n(3) == 0 && a++ < 3) b.append("ASSUME ").append(expr(3, 0, List.of(), List.of())).append("\n");
    if (n(4) == 0) b.append("THEOREM ").append(expr(3, 3, List.of(), List.of())).append("\n");
    return b.append("====\n").toString();
  }

  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); int many = Integer.parseInt(a[1]), first = a.length > 2 ? Integer.parseInt(a[2]) : 1;
    for (int i = first; i < first + many; i++) {
      r = new Random(i * 7919L + 13); wrong = n(3) == 0; String m = "V" + i; boolean two = n(4) == 0; bare = null;
      if (two) Files.writeString(d.resolve(m + "i.tla"), module(m + "i", null)); if (n(6) == 0) { bare = m + "b"; Files.writeString(d.resolve(bare + ".tla"), "---- MODULE " + bare + " ----\nCONSTANT C\n" + (n(2) == 0 ? "VARIABLE x\n" : "CONSTANT x\n") + "====\n"); }
      Files.writeString(d.resolve(m + ".tla"), module(m, two ? m + "i" : null));
    }
    System.out.println(many + " modules in " + d);
  }
}
