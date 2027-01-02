import java.nio.file.*; import java.util.*;
/**
 * Constants DIR SEED COUNT: writes specifications whose work is done before the search: definitions without arguments, whose values TLC works out one after the other when it reads a specification.
 * They use each other in both directions, themselves or through definitions with arguments, through instances with and without a parameter, through constants that the configuration replaces by a definition (`C <- Op`, `C <- [M]Op`) or by a value, and through the names of theorems.
 * What they do can be noticed: they print, count with TLCSet, take random members, keep a value with TLCEval, and fail. TLC swallows an error there and works the definition out again for each use. So how often and in which order everything is worked out shows in the output, and the values are in the states.
 */
public class Constants {
  final Random r; Constants(Random r) { this.r = r; } int names; boolean p(int n) { return r.nextInt(n) == 0; } String of(String... l) { return l[r.nextInt(l.length)]; }
  /** What a definition gives: a number, a set of numbers, a function, a boolean. */
  record Def(String name, int args, char kind) {}
  List<Def> all = new ArrayList<>(); String prefix = "";
  Def some(char k, int from) { List<Def> l = new ArrayList<>(); for (Def d : all) if (d.kind == k) l.add(d); return l.isEmpty() ? null : l.get(Math.max(0, l.size() - 1 - r.nextInt(Math.min(l.size(), from)))); }
  String call(Def d, int deep, List<String> in) { if (d.args == 0) return d.name; StringBuilder b = new StringBuilder(d.name + "("); for (int i = 0; i < d.args; i++) b.append(i > 0 ? ", " : "").append(n(deep - 1, in)); return b.append(")").toString(); }
  /** A number. `in`: the names that can be used here. */
  String n(int d, List<String> in) {
    if (d <= 0) return in.isEmpty() || p(3) ? "" + r.nextInt(4) : in.get(r.nextInt(in.size())); Def f = p(3) ? null : some('n', 8); if (f != null) return call(f, d, in); String x = "x" + ++names; List<String> more = new ArrayList<>(in); more.add(x);
    switch (r.nextInt(17)) {
      case 0: return "Print(<<" + ++names + ", " + n(0, in) + ">>, " + n(d - 1, in) + ")";
      case 1: return "(" + n(d - 1, in) + " + " + n(d - 1, in) + ")";
      case 2: return "(IF " + b(d - 1, in) + " THEN " + n(d - 1, in) + " ELSE " + n(d - 1, in) + ")";
      case 3: return "(LET " + x + " == " + n(d - 1, in) + " IN " + n(d - 1, more) + " + " + x + ")";
      case 4: return "Cardinality(" + s(d - 1, in) + ")";
      case 5: return "(CHOOSE " + x + " \\in 0..5 : " + b(d - 1, more) + " \\/ " + x + " = 5)";
      case 6: return f(d - 1, in) + "[" + n(0, in) + " % 3]";
      case 7: return "Count(" + n(0, in) + ")";
      case 8: return "RandomElement({7, 8, 9} \\cup " + s(d - 1, in) + ")";
      case 9: return "(" + n(d - 1, in) + " \\div " + of("1", "1", n(0, in)) + ")"; // can fail
      case 10: return "Up(" + n(0, in) + " % 5)";
      case 11: return "(CASE " + b(d - 1, in) + " -> " + n(d - 1, in) + " [] OTHER -> " + n(d - 1, in) + ")";
      case 12: return "Twice(LAMBDA " + x + " : " + n(d - 1, more) + ", " + n(0, in) + ")";
      case 13: return "TLCEval(" + n(d - 1, in) + ")"; // keeps its value if there is no name around it
      case 14: return "TLCEval(RandomElement(1..50))";
      default: return n(0, in);
    }
  }
  String s(int d, List<String> in) {
    if (d <= 0) return of("{1, 2}", "(0..2)", "{3}"); Def f = p(3) ? null : some('s', 6); if (f != null) return call(f, d, in); String x = "x" + ++names; List<String> more = new ArrayList<>(in); more.add(x);
    switch (r.nextInt(6)) {
      case 0: return "{" + x + " \\in 0..3 : " + b(d - 1, more) + "}"; case 1: return "{" + n(d - 1, more) + " : " + x + " \\in 0..2}"; case 2: return "(" + s(d - 1, in) + " \\cup " + s(d - 1, in) + ")";
      case 3: return "{" + n(d - 1, in) + ", " + n(d - 1, in) + "}"; case 4: return "(UNION {{" + x + ", " + n(d - 1, more) + "} : " + x + " \\in 0..1})"; default: return "(" + s(d - 1, in) + " \\ {" + n(0, in) + "})";
    }
  }
  String f(int d, List<String> in) { if (d <= 0) return "[z \\in 0..2 |-> z]"; Def f = p(3) ? null : some('f', 6); if (f != null) return call(f, d, in); String x = "x" + ++names; List<String> more = new ArrayList<>(in); more.add(x); return p(3) ? "[" + f(d - 1, in) + " EXCEPT ![1] = @ + " + n(d - 1, in) + "]" : "[" + x + " \\in 0..2 |-> " + n(d - 1, more) + "]"; }
  String b(int d, List<String> in) {
    if (d <= 0) return "(" + n(0, in) + " " + of("<", ">", "=", "#") + " " + n(0, in) + ")"; Def f = p(3) ? null : some('b', 6); if (f != null) return call(f, d, in); String x = "x" + ++names; List<String> more = new ArrayList<>(in); more.add(x);
    switch (r.nextInt(7)) {
      case 0: return "(PrintT(<<" + ++names + ", " + n(0, in) + ">>) /\\ " + b(d - 1, in) + ")"; case 1: return "(\\A " + x + " \\in " + s(d - 1, in) + " : " + b(d - 1, more) + ")"; case 2: return "(\\E " + x + " \\in " + s(d - 1, in) + " : " + b(d - 1, more) + ")";
      case 3: return "(" + n(d - 1, in) + " \\in " + s(d - 1, in) + ")"; case 4: return "(" + b(d - 1, in) + " " + of("/\\", "\\/", "=>") + " " + b(d - 1, in) + ")"; case 5: return "~" + b(d - 1, in); default: return b(0, in);
    }
  }
  String body(char k, List<String> in) { int d = 2 + r.nextInt(3); return k == 'n' ? n(d, in) : k == 's' ? s(d, in) : k == 'f' ? f(d, in) : b(d, in); }
  /** Definitions of a module, most of them without arguments. */
  String defs(int n, String mark) {
    StringBuilder t = new StringBuilder(); List<Def> made = new ArrayList<>();
    for (int i = 0; i < n; i++) { char k = "nnnnsfbb".charAt(r.nextInt(8)); int a = p(3) ? 1 + r.nextInt(2) : 0; Def d = new Def(mark + i, a, k); List<String> in = new ArrayList<>(); for (int j = 0; j < a; j++) in.add("a" + ++names); t.append(d.name + (a > 0 ? "(" + String.join(", ", in) + ")" : "") + " == " + body(k, in) + "\n"); all.add(d); made.add(d); if (k == 'b' && a == 0 && p(3)) { t.append("THEOREM T" + d.name + " == " + body('b', in) + "\n"); all.add(new Def("T" + d.name, 0, 'b')); } }
    last = made; return t.toString();
  }
  /**
   * What the evaluator has to forget (`Forms.young`): definitions with arguments that TLC uses while a definition that they need has no value yet, and again when it has one. The names of definitions that come before a value: those in place of constants (`C <- Op`) are first of all, in the order of the
   * constants, and after them the definitions as they stand; RECURSIVE puts one in front of others that it needs. The arguments aren't constants for the evaluator, so each use goes through the definition.
   */
  String early(StringBuilder cfg) {
    StringBuilder t = new StringBuilder(); int k = ++names; String base = "Base" + k, late = "Late" + k, use = "Use" + k, far = "Far" + k; List<String> a = List.of("q");
    String value = of("Print(\"" + base + "\", 3)", "RandomElement(1..1000)", "Cardinality({RandomElement(0..99), 200})", "(IF TLCSet(1, TLCGet(1) + 1) THEN TLCGet(1) ELSE 0)", "Print(\"" + base + "\", 2) + Up(2)"); boolean ahead = p(2);
    if (ahead) t.append("RECURSIVE " + late + "\nRECURSIVE " + use + "(_)\n"); t.append(base + " == " + value + "\n");
    t.append(use + "(q) == IF q > 90 THEN 0 ELSE " + of("q + " + base, base + " - " + base + " + q", "(LET y == q + " + base + " IN y + " + base + ")", "Cardinality({i \\in 0..q : i # " + base + "})") + "\n");
    t.append(late + " == " + use + "(1) + " + use + "(2)\n"); t.append(far + "(q) == IF q > 90 THEN 0 ELSE " + use + "(q) + " + use + "(q + 1)\n"); t.append("Then" + k + " == " + far + "(1) + " + use + "(3)\n");
    for (String c : List.of("K", "L", "M")) if (p(2)) { t.append("At" + k + c + " == " + of(use, far) + "(" + r.nextInt(3) + ")\n"); String now = cfg.toString().replaceAll("CONSTANT " + c + " (=|<-) \\w+\n", "CONSTANT " + c + " <- At" + k + c + "\n"); cfg.setLength(0); cfg.append(now); }
    // the definition in place of L, which the ones in place of K and M use: it has no value for the first one, and one for the second
    if (p(2)) { String at = "In" + k, by = "By" + k; t.append(at + " == " + value.replace(base, at) + "\n" + by + "(q) == IF q > 90 THEN 0 ELSE q + " + at + " - " + at + "\n" + at + "K == " + by + "(1)\n" + at + "M == " + by + "(2) + " + by + "(3)\n"); String now = cfg.toString().replaceAll("CONSTANT K (=|<-) \\w+\n", "CONSTANT K <- " + at + "K\n").replaceAll("CONSTANT L (=|<-) \\w+\n", "CONSTANT L <- " + at + "\n").replaceAll("CONSTANT M (=|<-) \\w+\n", "CONSTANT M <- " + at + "M\n"); cfg.setLength(0); cfg.append(now); }
    more += ", " + late + ", Then" + k + ", " + use + "(v) - " + use + "(0), " + far + "(v)"; return t.toString();
  }
  /**
   * A constant whose value is kept while the definitions still get theirs (`SpecProcessor.early`). It asks for a set that TLC keeps as it was written: once that one has its value, whoever asks for the constant lists it, and it comes in order from then on. So somebody goes through the set before and after the constant is asked for, while the definitions get their values and later.
   */
  String lists(StringBuilder cfg) {
    StringBuilder t = new StringBuilder(); int k = ++names; String set = "Un" + k, op = "Li" + k, use = "Ul" + k, go = "Go" + k, c = of("K", "L", "M");
    String u = of("UNION {{3, 0}, 1..2}", "{3, 0} \\cup UNION {{2, 1}}", "UNION {{2, 9}, {4, 2}}", "UNION {{q, 7 - q} : q \\in 0..2}"), ask = of("(IF " + set + " = {0, 1, 2, 3} THEN 1 ELSE 2)", "Cardinality(" + set + ")", "(CHOOSE q \\in " + set + " : q > 0)", "(IF 3 \\in " + set + " THEN 1 ELSE 2)", "(IF " + set + " \\subseteq 0..9 THEN 3 ELSE 4)");
    t.append(set + " == " + u + "\n" + op + " == " + ask + "\n" + use + "(q) == IF q > 90 THEN 0 ELSE " + c + " + q\n" + go + "(q, s) == IF q > 90 THEN {} ELSE " + of("{i \\in s : PrintT(<<" + k + ", q, i>>)}", "{Print(<<" + k + ", q, i>>, i) : i \\in s}", "{i \\in s : i > q /\\ PrintT(<<" + k + ", q, i>>)}") + "\n");
    t.append("Fst" + k + " == " + go + "(1, " + set + ") # {}\nAsk" + k + " == " + use + "(1)\nSnd" + k + " == " + go + "(2, " + set + ") # {}\n"); String now = cfg.toString().replaceAll("CONSTANT " + c + " (=|<-) \\w+\n", "CONSTANT " + c + " <- " + op + "\n"); cfg.setLength(0); cfg.append(now);
    more += ", Fst" + k + ", Ask" + k + ", Snd" + k + ", " + use + "(v), " + go + "(v, " + set + ")"; return t.toString();
  }
  String more = "";
  List<Def> last; static final String HEAD = "EXTENDS Integers, Sequences, FiniteSets, TLC\n";
  static final String TOOLS = "Count(n) == IF TLCSet(1, TLCGet(1) + 1) THEN TLCGet(1) + n ELSE 0\nTwice(F(_), a) == F(a) + F(a + 1)\nRECURSIVE Up(_)\nUp(n) == IF n <= 0 THEN 0 ELSE n + Up(n - 1)\n";
  void model(Path dir, String m) throws Exception {
    // the inner module: its constants are replaced by the instance
    all.add(new Def("c", 0, 'n')); all.add(new Def("e", 0, 'n')); String inner = defs(3 + r.nextInt(5), "I"); List<Def> in = new ArrayList<>(all); in.removeIf(d -> d.name.equals("c") || d.name.equals("e"));
    Files.writeString(dir.resolve(m + "i.tla"), "---- MODULE " + m + "i ----\n" + HEAD + "CONSTANTS c, e\n" + TOOLS + inner + "====\n");
    // a second one without constants, which TLC does as well
    all = new ArrayList<>(); String free = defs(2 + r.nextInt(3), "F"); List<Def> second = new ArrayList<>(all); Files.writeString(dir.resolve(m + "f.tla"), "---- MODULE " + m + "f ----\n" + HEAD + TOOLS.replace("Count", "Count") + free + "Late == " + n(2, List.of()) + "\n====\n");
    all = new ArrayList<>(second); StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS " + m + "f\nCONSTANTS K, L, M\nVARIABLES v, out\n"), cfg = new StringBuilder("INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
    for (String k : List.of("K", "L", "M")) all.add(new Def(k, 0, 'n')); t.append(defs(2 + r.nextInt(4), "A"));
    t.append("J == INSTANCE " + m + "i WITH c <- " + n(p(2) ? 0 : 2, List.of()) + ", e <- " + n(1, List.of()) + "\nP(q) == INSTANCE " + m + "i WITH c <- q, e <- " + n(1, List.of("q")) + "\n");
    for (Def d : in) { all.add(new Def("J!" + d.name, d.args, d.kind)); if (p(2)) all.add(new Def("P(" + r.nextInt(3) + ")!" + d.name, d.args, d.kind)); }
    t.append(defs(4 + r.nextInt(6), "D")); List<Def> n = new ArrayList<>(); for (Def d : last) if (d.args == 0 && d.kind == 'n') n.add(d); if (n.isEmpty()) { t.append("Num == 3\n"); n.add(new Def("Num", 0, 'n')); }
    // the constants: a value, a definition of the module, or one only for the instance's module
    for (String k : List.of("K", "L", "M")) { int w = r.nextInt(3); if (w == 0) cfg.append("CONSTANT " + k + " = " + r.nextInt(4) + "\n"); else { String o = "New" + k; t.append(o + " == " + (w == 1 ? "Print(\"" + o + "\", " + r.nextInt(4) + ")" : k.equals("K") ? of("RandomElement(0..3)", "Print(\"K\", 1) + 1", "Up(3)") : n(1, List.of()).replaceAll("\\b[KLM]\\b", "1").replaceAll("\\b(P\\(\\d\\)|J)!\\w+(\\([^()]*\\))?", "2").replaceAll("\\b[AD]\\d+(\\([^()]*\\))?", "1")) + "\n"); cfg.append("CONSTANT " + k + " <- " + o + "\n"); } }
    if (p(3)) { Def d = second.get(0); t.append("Other" + (d.args > 0 ? "(" + (d.args > 1 ? "u, w" : "u") + ")" : "") + " == " + (d.kind == 'n' ? "Print(\"other\", 1)" : d.kind == 's' ? "{1, 3}" : d.kind == 'f' ? "[z \\in 0..2 |-> 2]" : "PrintT(\"other\")") + "\n"); cfg.append("CONSTANT " + d.name + " <- " + (p(2) ? "[" + m + "f]" : "") + "Other\n"); }
    if (p(12)) { t.append("Near(q) == IF q > 50 THEN 0 ELSE " + n(1, List.of("q")) + " + v\nBad == " + n(1, List.of()) + " + Near(1)\n"); String c = cfg.toString().replaceAll("CONSTANT M (=|<-) \\w+\n", "CONSTANT M <- Bad\n"); cfg.setLength(0); cfg.append(c); }
    int first = r.nextInt(3); if (first > 0) t.append(lists(cfg)); if (first < 2) t.append(early(cfg)); if (p(3)) t.append(early(cfg));
    if (p(2)) t.append("ASSUME " + b(2, List.of()) + " \\/ TRUE\n"); if (p(4)) t.append("ASSUME Say == " + b(2, List.of()) + "\n");
    t.append("Safe(q) == q\nInit == v = 0 /\\ out = <<>>\nNext == v < 3 /\\ v' = v + 1 /\\ out' = <<" + call(n.get(0), 1, List.of("v")) + ", " + n(2, List.of("v")) + ", " + s(2, List.of("v")) + ", " + b(2, List.of("v")) + more + ">>\n====\n");
    Files.writeString(dir.resolve(m + ".tla"), t); Files.writeString(dir.resolve(m + ".cfg"), cfg);
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) new Constants(new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L)).model(d, "C" + seed + "_" + i); }
}
