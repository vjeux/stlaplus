import java.nio.file.*;
import java.util.*;

/**
 * Writes a module with random expressions, each one a definition: E0, E1 and so on. Most have the right types, some do not, since the
 * errors of the evaluator have to be the same too. `Eval.java` evaluates them.
 *
 *   java Exprs.java DIR NAME COUNT SEED
 */
public final class Exprs {
  static Random r;
  static boolean p(int percent) { return r.nextInt(100) < percent; }
  static String pick(String... a) { return a[r.nextInt(a.length)]; }

  /** I integer, B boolean, S string, M model value, X anything; {t set, <t sequence, [t function from integers, R record with a : I and b : t, T pair of I and B. */
  static final String[] TYPES = {"I", "I", "I", "B", "S", "M", "{I", "{I", "{S", "{{I", "{B", "{M", "<I", "<I", "<S", "<<I", "[I", "[B", "R", "T", "{T", "{R", "<{I", "[{I", "{<I"};
  static String type() { return pick(TYPES); }

  static final class Var { final String name, type; Var(String n, String t) { name = n; type = t; } }
  static final class Op { final String name, result; final String[] args; Op(String n, String t, String... a) { name = n; result = t; args = a; } }
  static List<Var> vars = new ArrayList<>();
  static final List<Op> ops = new ArrayList<>();
  static int fresh, wrong = 4;
  static String name() { return pick("a", "y", "z", "u", "v", "w") + fresh++; }

  static String integer() { return p(75) ? String.valueOf(r.nextInt(5)) : pick("7", "10", "100", "2147483647", "1000000", "65536", "0", "(-1)", "(-3)", "(-2147483647)"); }
  static String string() { return pick("\"a\"", "\"b\"", "\"abc\"", "\"\"", "\"x y\"", "\"a\\nb\"", "\"q\\\"r\"", "\"1\""); }

  /** An expression of a type, or now and then of another one. */
  static String e(String t, int d) {
    if (p(wrong)) t = type();
    if (t.equals("X")) t = type();
    if (!vars.isEmpty() && p(35)) { List<String> l = new ArrayList<>(); for (Var v : vars) if (v.type.equals(t)) l.add(v.name); if (!l.isEmpty()) return l.get(r.nextInt(l.size())); }
    if (d <= 0) return leaf(t);
    if (p(12)) return general(t, d);
    String in = t.length() > 1 ? t.substring(1) : "";
    switch (t.charAt(0)) {
      case 'I': return number(d);
      case 'B': return truth(d);
      case 'S': return p(70) ? string() : pick("ToString(" + e("X", d - 1) + ")", "(" + e("S", d - 1) + " \\o " + e("S", d - 1) + ")", "SubSeq(" + e("S", d - 1) + ", " + e("I", d - 1) + ", " + e("I", d - 1) + ")", "Tail(" + e("S", d - 1) + ")");
      case 'M': return pick("m1", "m2", "k1", "k2");
      case '{': return set(in, d);
      case '<': return sequence(in, d);
      case '[': return function(in, d);
      case 'R': return record(d);
      default: return p(80) ? "<<" + e("I", d - 1) + ", " + e("B", d - 1) + ">>" : "[" + e("T", d - 1) + " EXCEPT ![" + pick("1", "2", "3") + "] = " + e("X", d - 1) + "]";
    }
  }

  static String leaf(String t) {
    String in = t.length() > 1 ? t.substring(1) : "";
    switch (t.charAt(0)) {
      case 'I': return integer();
      case 'B': return pick("TRUE", "FALSE");
      case 'S': return string();
      case 'M': return pick("m1", "m2", "k1", "k2");
      case '{': return p(20) ? "{}" : in.equals("I") && p(40) ? "(" + r.nextInt(3) + ".." + (r.nextInt(5)) + ")" : "{" + leaf(in) + (p(50) ? ", " + leaf(in) : "") + "}";
      case '<': return p(20) ? "<<>>" : "<<" + leaf(in) + (p(50) ? ", " + leaf(in) : "") + ">>";
      case '[': return "[" + name() + " \\in " + pick("1..2", "0..1", "{1, 3}", "1..3", "{}") + " |-> " + leaf(in) + "]";
      case 'R': return "[a |-> " + leaf("I") + ", b |-> " + leaf(p(80) ? "S" : "I") + "]";
      default: return "<<" + leaf("I") + ", " + leaf("B") + ">>";
    }
  }

  /** Runs with some more variables in scope. */
  static String with(List<Var> l, java.util.function.Supplier<String> f) { List<Var> old = vars; vars = new ArrayList<>(old); vars.addAll(l); String s = f.get(); vars = old; return s; }

  static final class Bound { String text; final List<Var> vars = new ArrayList<>(); }
  /** `x \in S`, `x, y \in S`, `<<x, y>> \in S`, and several of them. */
  static Bound bound(int d) {
    Bound b = new Bound();
    StringBuilder s = new StringBuilder();
    for (int n = p(75) ? 1 : 2; n > 0; n--) {
      if (s.length() > 0) s.append(", ");
      if (p(15)) { String x = name(), y = name(); s.append("<<").append(x).append(", ").append(y).append(">> \\in ").append(p(70) ? "((" + e("{I", d - 2) + ") \\X {TRUE, FALSE})" : e("{T", d - 1)); b.vars.add(new Var(x, "I")); b.vars.add(new Var(y, "B")); continue; }
      String t = pick("I", "I", "S", "B", "M", "{I", "<I", "T", "R");
      String x = name();
      s.append(x);
      b.vars.add(new Var(x, t));
      if (p(15)) { String y = name(); s.append(", ").append(y); b.vars.add(new Var(y, t)); }
      s.append(" \\in ").append(e("{" + t, d - 1));
    }
    b.text = s.toString();
    return b;
  }

  static String general(String t, int d) {
    switch (r.nextInt(11)) {
      case 0: case 1: return "(IF " + e("B", d - 1) + " THEN " + e(t, d - 1) + " ELSE " + e(t, d - 1) + ")";
      case 2: { StringBuilder b = new StringBuilder("(CASE "); int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) b.append(i > 0 ? " [] " : "").append(e("B", d - 1)).append(" -> ").append(e(t, d - 1)); if (p(60)) b.append(" [] OTHER -> ").append(e(t, d - 1)); return b.append(")").toString(); }
      case 3: case 4: { String x = name(), u = type(); String v = e(u, d - 1); return "(LET " + x + " == " + v + " IN " + with(List.of(new Var(x, u)), () -> e(t, d - 1)) + ")"; }
      case 5: { String f = name(), x = name(), u = type(); String b = with(List.of(new Var(x, u)), () -> e(t, d - 1)); return "(LET " + f + "(" + x + ") == " + b + " IN " + (p(50) ? f + "(" + e(u, d - 1) + ")" : "Apply(" + f + ", " + e(u, d - 1) + ")") + ")"; }
      case 6: { String x = name(); return "(CHOOSE " + x + " \\in " + e("{" + t, d - 1) + " : " + with(List.of(new Var(x, t)), () -> e("B", d - 1)) + ")"; }
      case 7: { String x = name(); return "Apply(LAMBDA " + x + " : " + with(List.of(new Var(x, "I")), () -> e(t, d - 1)) + ", " + e("I", d - 1) + ")"; }
      case 8: return "TLCEval(" + e(t, d - 1) + ")";
      case 9: if (t.length() == 1) return p(50) ? "(" + e("<" + t, d - 1) + ")[" + e("I", d - 1) + "]" : "Head(" + e("<" + t, d - 1) + ")"; return "(" + e("[" + t, d - 1) + ")[" + e("I", d - 1) + "]";
      default: { List<Op> l = new ArrayList<>(); for (Op o : ops) if (o.result.equals(t)) l.add(o); if (l.isEmpty()) return e(t, d - 1); Op o = l.get(r.nextInt(l.size())); if (o.args.length == 0) return o.name; StringBuilder b = new StringBuilder(o.name).append('('); for (int i = 0; i < o.args.length; i++) b.append(i > 0 ? ", " : "").append(e(o.args[i], d - 1)); return b.append(")").toString(); }
    }
  }

  static String number(int d) {
    switch (r.nextInt(16)) {
      case 0: case 1: return "(" + e("I", d - 1) + " + " + e("I", d - 1) + ")";
      case 2: return "(" + e("I", d - 1) + " - " + e("I", d - 1) + ")";
      case 3: return "(" + e("I", d - 1) + " * " + e("I", d - 1) + ")";
      case 4: return "(" + e("I", d - 1) + pick(" \\div ", " % ") + e("I", d - 1) + ")";
      case 5: return "(" + pick("2", "3", "0", "1", "(-2)", e("I", d - 1)) + " ^ " + pick("0", "1", "2", "5", "30", "31", "(-1)") + ")";
      case 6: return "(-" + e("I", d - 1) + ")";
      case 7: return "Len(" + e(pick("<I", "<S", "S", "[I", "T"), d - 1) + ")";
      case 8: return "Cardinality(" + e(pick("{I", "{S", "{{I", "{T", "{M"), d - 1) + ")";
      case 9: return "(" + e("R", d - 1) + ")." + pick("a", "a", "a", "c");
      case 10: return "(" + e(pick("[I", "<I"), d - 1) + ")[" + e("I", d - 1) + "]";
      case 11: return "(" + e("T", d - 1) + ")[" + pick("1", "1", "3", "0") + "]";
      case 12: { String x = name(); return "(CHOOSE " + x + " \\in " + e("{I", d - 1) + " : " + with(List.of(new Var(x, "I")), () -> e("B", d - 1)) + ")"; }
      default: return integer();
    }
  }

  static String truth(int d) {
    switch (r.nextInt(26)) {
      case 0: case 1: return "(" + e("B", d - 1) + pick(" /\\ ", " \\/ ") + e("B", d - 1) + ")";
      case 2: return "(~" + e("B", d - 1) + ")";
      case 3: return "(" + e("B", d - 1) + pick(" => ", " <=> ", " \\equiv ") + e("B", d - 1) + ")";
      case 4: case 5: case 6: { String t = type(); return "(" + e(t, d - 1) + pick(" = ", " = ", " /= ", " # ") + e(t, d - 1) + ")"; }
      case 7: case 8: return "(" + e("I", d - 1) + pick(" < ", " > ", " <= ", " >= ") + e("I", d - 1) + ")";
      case 9: case 10: case 11: { String t = type(); return "(" + e(t, d - 1) + pick(" \\in ", " \\in ", " \\notin ") + e("{" + t, d - 1) + ")"; }
      case 12: { String t = pick("I", "S", "{I", "T"); return "(" + e("{" + t, d - 1) + " \\subseteq " + e("{" + t, d - 1) + ")"; }
      case 13: case 14: case 15: { Bound b = bound(d); return "(" + pick("\\A ", "\\E ") + b.text + " : " + with(b.vars, () -> e("B", d - 1)) + ")"; }
      case 16: return "(" + e(pick("I", "S", "X"), d - 1) + " \\in " + pick("Nat", "Int", "STRING", "BOOLEAN", "Seq({1, 2})") + ")";
      case 17: return "(" + e("[I", d - 1) + " \\in [" + e("{I", d - 1) + " -> " + pick("Nat", e("{I", d - 1)) + "])";
      case 18: return "(" + e("R", d - 1) + " \\in [a : " + pick("Nat", e("{I", d - 1)) + ", b : " + pick("STRING", e("{S", d - 1)) + "])";
      case 19: return "(" + e("{I", d - 1) + " \\in SUBSET " + pick("Nat", e("{I", d - 1)) + ")";
      case 20: return "(" + e("<I", d - 1) + " \\in Seq(" + pick("Nat", e("{I", d - 1)) + "))";
      case 21: return "(" + e("T", d - 1) + " \\in (" + pick("Nat", e("{I", d - 1)) + " \\X BOOLEAN))";
      case 22: return "IsFiniteSet(" + e(pick("{I", "{S"), d - 1) + ")";
      case 23: return "(" + e("I", d - 1) + " \\in " + e("I", d - 1) + ".." + e("I", d - 1) + ")";
      case 24: { StringBuilder b = new StringBuilder("("); int n = 2 + r.nextInt(3); String op = pick(" /\\ ", " \\/ "); for (int i = 0; i < n; i++) b.append(i > 0 ? op : "").append(e("B", d - 1)); return b.append(")").toString(); }
      default: return pick("TRUE", "FALSE", "IsABag(" + e("[I", d - 1) + ")", "BagIn(" + e("I", d - 1) + ", " + bag(d) + ")", "(" + bag(d) + " \\sqsubseteq " + bag(d) + ")");
    }
  }
  static String bag(int d) { return p(60) ? "SetToBag(" + e("{I", d - 1) + ")" : p(50) ? "(" + e("I", d - 1) + " :> " + e("I", d - 1) + ")" : e("[I", d - 1); }

  static String set(String t, int d) {
    switch (r.nextInt(16)) {
      case 0: case 1: case 2: { StringBuilder b = new StringBuilder("{"); int n = r.nextInt(5); for (int i = 0; i < n; i++) b.append(i > 0 ? ", " : "").append(e(t, d - 1)); return b.append("}").toString(); }
      case 3: case 4: return "(" + e("{" + t, d - 1) + pick(" \\cup ", " \\cap ", " \\ ") + e("{" + t, d - 1) + ")";
      case 5: case 6: { String x = name(); if (p(20) && t.equals("T")) { String y = name(); return "{<<" + x + ", " + y + ">> \\in " + e("{T", d - 1) + " : " + with(List.of(new Var(x, "I"), new Var(y, "B")), () -> e("B", d - 1)) + "}"; } return "{" + x + " \\in " + e("{" + t, d - 1) + " : " + with(List.of(new Var(x, t)), () -> e("B", d - 1)) + "}"; }
      case 7: case 8: { Bound b = bound(d); return "{" + with(b.vars, () -> e(t, d - 1)) + " : " + b.text + "}"; }
      case 9: return "(UNION " + e("{{" + t, d - 1) + ")";
      case 10: if (t.length() < 3) return p(50) ? "(DOMAIN " + e(pick("[I", "<I", "R", "T"), d - 1) + ")" : "Range(" + e("<" + t, d - 1) + ")"; return leaf("{" + t);
      default:
    }
    switch (t) {
      case "I": return pick("(" + e("I", d - 1) + ".." + r.nextInt(6) + ")", "(" + r.nextInt(3) + ".." + r.nextInt(6) + ")", "(DOMAIN " + e(pick("[I", "<S"), d - 1) + ")", "BagToSet(" + bag(d) + ")");
      case "B": return pick("BOOLEAN", "{TRUE}", "{FALSE, TRUE}");
      case "M": return pick("{m1, m2}", "MS", "{k1}", "{m1, k1, k2}");
      case "T": return "(" + e("{I", d - 1) + " \\X " + e("{B", d - 1) + ")";
      case "R": return "[a : " + e("{I", d - 1) + ", b : " + e("{S", d - 1) + "]";
      case "{I": return pick("(SUBSET " + e("{I", d - 1) + ")", "(SUBSET (1.." + r.nextInt(5) + "))");
      case "<I": return pick("[1.." + r.nextInt(4) + " -> " + e("{I", d - 1) + "]", "Permutations(" + e("{I", d - 2) + ")", "{<<1>>, " + e("<I", d - 1) + "}");
      default: return "{" + e(t, d - 1) + ", " + e(t, d - 1) + "}";
    }
  }

  static String sequence(String t, int d) {
    switch (r.nextInt(13)) {
      case 0: case 1: case 2: { StringBuilder b = new StringBuilder("<<"); int n = r.nextInt(5); for (int i = 0; i < n; i++) b.append(i > 0 ? ", " : "").append(e(t, d - 1)); return b.append(">>").toString(); }
      case 3: return "Append(" + e("<" + t, d - 1) + ", " + e(t, d - 1) + ")";
      case 4: return "Tail(" + e("<" + t, d - 1) + ")";
      case 5: return "(" + e("<" + t, d - 1) + " \\o " + e("<" + t, d - 1) + ")";
      case 6: return "SubSeq(" + e("<" + t, d - 1) + ", " + e("I", d - 1) + ", " + e("I", d - 1) + ")";
      case 7: { String x = name(); return "SelectSeq(" + e("<" + t, d - 1) + ", LAMBDA " + x + " : " + with(List.of(new Var(x, t)), () -> e("B", d - 1)) + ")"; }
      case 8: return "[" + e("<" + t, d - 1) + " EXCEPT ![" + e("I", d - 1) + "] = " + (p(40) && t.equals("I") ? "@ + 1" : e(t, d - 1)) + "]";
      case 9: { String x = name(); return "[" + x + " \\in 1.." + pick("0", "1", "2", "3", e("I", d - 1) + " % 4") + " |-> " + with(List.of(new Var(x, "I")), () -> e(t, d - 1)) + "]"; }
      case 10: if (t.equals("I")) { String x = name(), y = name(); return "SortSeq(" + e("<I", d - 1) + ", LAMBDA " + x + ", " + y + " : " + (p(80) ? x + pick(" < ", " > ", " <= ") + y : with(List.of(new Var(x, "I"), new Var(y, "I")), () -> e("B", d - 1))) + ")"; }
      default: return leaf("<" + t);
    }
  }

  static String function(String t, int d) {
    switch (r.nextInt(12)) {
      case 0: case 1: case 2: case 3: { String x = name(); return "[" + x + " \\in " + (p(50) ? e("{I", d - 1) : pick("1..3", "0..2", "{1, 5}", "1..1")) + " |-> " + with(List.of(new Var(x, "I")), () -> e(t, d - 1)) + "]"; }
      case 4: case 5: return "[" + e("[" + t, d - 1) + " EXCEPT ![" + e("I", d - 1) + "] = " + e(t, d - 1) + (p(30) ? ", ![" + e("I", d - 1) + "] = " + (t.equals("I") ? "@ * 2" : "@") : "") + "]";
      case 6: return "(" + e("I", d - 1) + " :> " + e(t, d - 1) + ")";
      case 7: case 8: return "(" + e("[" + t, d - 1) + " @@ " + e("[" + t, d - 1) + ")";
      case 9: if (t.equals("I")) return "(" + bag(d) + pick(" (+) ", " (-) ") + bag(d) + ")"; return leaf("[" + t);
      case 10: { String x = name(); return "(CHOOSE " + x + " \\in [" + e("{I", d - 2) + " -> " + (t.length() == 1 ? e("{" + t, d - 2) : leaf("{" + t)) + "] : " + with(List.of(new Var(x, "[" + t)), () -> e("B", d - 1)) + ")"; }
      default: return leaf("[" + t);
    }
  }

  static String record(int d) {
    switch (r.nextInt(6)) {
      case 0: return "[" + e("R", d - 1) + " EXCEPT !." + pick("a", "a", "b", "c") + " = " + pick("@", "@ + 1", e("I", d - 1)) + "]";
      case 1: return "[" + e("R", d - 1) + " EXCEPT !.a = " + e("I", d - 1) + ", !.b = " + e("S", d - 1) + "]";
      case 2: return "[b |-> " + e("S", d - 1) + ", a |-> " + e("I", d - 1) + "]";
      case 3: return "(\"a\" :> " + e("I", d - 1) + " @@ \"b\" :> " + e("S", d - 1) + ")";
      default: return "[a |-> " + e("I", d - 1) + ", b |-> " + e("S", d - 1) + "]";
    }
  }

  public static void main(String[] a) throws Exception {
    Path dir = Paths.get(a[0]);
    int count = Integer.parseInt(a[2]);
    r = new Random(Long.parseLong(a[3]) * 7919 + 1);
    StringBuilder b = new StringBuilder("---- MODULE " + a[1] + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, Bags\nCONSTANTS m1, m2, k1, k2, MS\nVARIABLE s\nApply(F(_), x) == F(x)\nRange(f) == {f[i] : i \\in DOMAIN f}\n");
    // Operators for the expressions to use, some of them recursive.
    b.append("RECURSIVE Fact(_)\nFact(n) == IF n <= 0 THEN 1 ELSE n * Fact(n - 1)\nRECURSIVE Sum(_)\nSum(S) == IF S = {} THEN 0 ELSE LET x == CHOOSE y \\in S : TRUE IN x + Sum(S \\ {x})\nfib[n \\in 0..12] == IF n < 2 THEN n ELSE fib[n - 1] + fib[n - 2]\n");
    ops.add(new Op("Fact", "I", "I")); ops.add(new Op("Sum", "I", "{I"));
    for (int i = 0; i < 12; i++) {
      int n = r.nextInt(3);
      String[] t = new String[n];
      List<Var> l = new ArrayList<>();
      StringBuilder h = new StringBuilder("D" + i);
      for (int k = 0; k < n; k++) { t[k] = type(); l.add(new Var("p" + i + "q" + k, t[k])); h.append(k == 0 ? "(" : ", ").append("p" + i + "q" + k); }
      if (n > 0) h.append(")");
      String res = type();
      b.append(h).append(" == ").append(with(l, () -> e(res, 3))).append("\n");
      ops.add(new Op("D" + i, res, t));
    }
    for (int i = 0; i < count; i++) b.append("E").append(i).append("(q) == ").append(e(type(), 1 + r.nextInt(5))).append("\n");
    b.append("Init == s = 0\nNext == s' = s\n====\n");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve(a[1] + ".tla"), b.toString());
    Files.writeString(dir.resolve(a[1] + ".cfg"), "INIT Init\nNEXT Next\nCONSTANTS\n  m1 = m1\n  m2 = m2\n  k1 = k1\n  k2 = k2\n  MS = {m1, m2}\n");
  }
}
