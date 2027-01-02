import java.nio.file.*; import java.util.*;
/**
 * Steps DIR SEED COUNT: writes specifications whose definitions ask for the next state, `x'` and `UNCHANGED <<x, y>>`, and for sets that TLC keeps as they were written, `[S -> T]`, `S \X T`, `[a : S, b : T]`, `SUBSET S`, with `\subseteq`, `\in`, quantifiers and CHOOSE over them.
 * The definitions have arguments and call each other. They stand in values, in conditions in front of the assignments, between them and behind them, in ENABLED, in invariants, in action constraints and in `[][A]_v`. In one model in three, a condition comes before a variable has its next value, which is an error, or a variable gets a value of another
 * kind, which TLC can't compare. In two of three, sets and numbers print when TLC works them out.
 */
public class Steps {
  final Random r; Steps(Random r) { this.r = r; } int names; boolean p(int n) { return r.nextInt(n) == 0; } String of(String... l) { return l[r.nextInt(l.length)]; } boolean loud, bad; /** Whether definitions may ask for the next state here. */ boolean step;
  record Def(String name, char kind, boolean step) {} final List<Def> all = new ArrayList<>();
  String call(char k, int d, List<String> in) { List<Def> l = new ArrayList<>(); for (Def f : all) if (f.kind == k && (step || !f.step)) l.add(f); if (l.isEmpty()) return null; Def f = l.get(r.nextInt(l.size())); return f.name + "(" + n(d - 1, in) + ", " + n(0, in) + ")"; }
  String n(int d, List<String> in) {
    if (d <= 0) return step && p(3) ? of("x'", "y'") : p(4) ? "" + r.nextInt(4) : in.get(r.nextInt(in.size())); String c = p(2) ? call('n', d, in) : null; if (c != null) return c;
    switch (r.nextInt(8)) { case 0: return "(" + n(d - 1, in) + " + " + n(d - 1, in) + ")"; case 1: return loud ? "Say(" + ++names + ", " + n(d - 1, in) + ")" : n(0, in); case 2: return "Cardinality(" + w(d - 1, in) + ")"; case 3: return "(IF " + b(d - 1, in) + " THEN " + n(d - 1, in) + " ELSE " + n(d - 1, in) + ")";
      case 4: { String z = "z" + ++names; List<String> more = new ArrayList<>(in); more.add(z); return "(LET " + z + " == " + n(d - 1, in) + " IN " + n(d - 1, more) + " + " + z + ")"; } case 5: return "(CHOOSE f \\in " + fcns(d - 1, in) + " : TRUE)[1]"; case 6: return "(CHOOSE q \\in " + rcds(d - 1, in) + " : TRUE).a"; default: return n(0, in); }
  }
  /** A set of numbers. */
  String s(int d, List<String> in) { String c = d > 0 && p(3) ? call('s', d, in) : null; if (c != null) return c; String v = of("{" + n(0, in) + ", " + n(0, in) + "}", "{3, 1, " + n(0, in) + "}", "(0..2)", "{" + n(0, in) + "}", "(UNION {{2, 0}, {" + n(0, in) + "}})", "{q \\in 0..3 : q # " + n(0, in) + "}"); if (bad && p(20)) v = of("5", "\"text\""); return loud && p(2) ? "Print(\"set " + ++names + "\", " + v + ")" : v; }
  String fcns(int d, List<String> in) { return "[" + (bad && p(9) ? s(0, in) : "{1, " + of("2", "3") + "}") + " -> " + s(d, in) + "]"; }
  String rcds(int d, List<String> in) { return p(2) ? "[a : " + s(d, in) + ", b : " + s(0, in) + "]" : "[b : " + s(d, in) + ", a : " + s(0, in) + "]"; }
  /** A set of any kind. */
  String w(int d, List<String> in) { String c = d > 0 && p(3) ? call('w', d, in) : null; if (c != null) return c; switch (r.nextInt(6)) { case 0: return fcns(d, in); case 1: return rcds(d, in); case 2: return "(" + s(d, in) + " \\X " + s(0, in) + ")"; case 3: return "(" + s(0, in) + " \\X " + s(d, in) + " \\X {1})"; case 4: return "SUBSET " + s(0, in); default: return "{" + s(0, in) + ", " + s(0, in) + "}"; } }
  String unchanged() { return "UNCHANGED " + of("x", "y", "<<x, y>>", "<<y, x>>", "vars", "<<vars, <<y>>>>", "<<x, <<y>>>>", "<<>>", "(x + y)", "<<x, x + y>>"); }
  String b(int d, List<String> in) {
    if (step && p(4)) return unchanged(); if (d <= 0) return "(" + n(0, in) + " " + of("<", ">", "=", "#", "<=") + " " + n(0, in) + ")"; String c = p(3) ? call('b', d, in) : null; if (c != null) return c;
    switch (r.nextInt(11)) { case 0: return "(" + s(d - 1, in) + " \\subseteq " + s(d - 1, in) + ")"; case 1: return p(2) ? "(" + fcns(0, in) + " \\subseteq " + fcns(d - 1, in) + ")" : "((" + s(0, in) + " \\X {1}) \\subseteq (0..5 \\X " + s(d - 1, in) + "))"; case 2: return "([i \\in {1, 2} |-> " + n(d - 1, in) + "] \\in " + fcns(d - 1, in) + ")"; case 3: return "([a |-> " + n(0, in) + ", b |-> " + n(d - 1, in) + "] \\in " + rcds(d - 1, in) + ")";
      case 4: return "(<<" + n(d - 1, in) + ", " + n(0, in) + ">> \\in (" + s(d - 1, in) + " \\X " + s(0, in) + "))"; case 5: { String f = "f" + ++names; return "(" + of("\\A ", "\\E ") + f + " \\in " + fcns(0, in) + " : " + (loud ? "PrintT(" + f + ") " + of("/\\ ", "\\/ ") : "") + f + "[1] " + of("<", ">=", "=") + " " + n(d - 1, in) + ")"; }
      case 6: { String q = "q" + ++names; return "(" + of("\\A ", "\\E ") + q + " \\in " + rcds(0, in) + " : " + q + ".a + " + q + ".b " + of("<", ">=") + " " + n(d - 1, in) + ")"; } case 7: return "(" + b(d - 1, in) + " " + of("/\\", "\\/", "=>") + " " + b(d - 1, in) + ")"; case 8: return "~" + b(d - 1, in); case 9: return "(" + w(0, in) + " = " + w(0, in) + ")"; default: return b(0, in); }
  }
  void model(Path dir, String m) throws Exception {
    loud = !p(3); bad = p(3); StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES x, y, out\nvars == <<x, y>>\nSay(n, e) == Print(<<n, e>>, e)\n"); int k = 5 + r.nextInt(4); List<String> two = List.of("a", "c", "a", "c", "x", "y");
    for (int i = 0; i < k; i++) { char c = "nnbbbsw".charAt(r.nextInt(7)); step = !p(3); int d = 2 + r.nextInt(2); String e = c == 'n' ? n(d, two) : c == 's' ? s(d, two) : c == 'w' ? w(d, two) : b(d, two); t.append("D" + i + "(a, c) == " + e + "\n"); all.add(new Def("D" + i, c, step)); }
    List<String> here = List.of("x", "y", "x", "y", "1"); StringBuilder a = new StringBuilder(), v = new StringBuilder(); step = true; for (int i = 0; i < 5; i++) { char c = "nbbsw".charAt(i); v.append(i > 0 ? ", " : ""); String e = call(c, 1, here); v.append(e != null ? e : c == 'n' ? n(2, here) : c == 's' ? s(1, here) : c == 'w' ? w(1, here) : b(2, here)); }
    List<String> parts = new ArrayList<>(List.of("x' = " + (bad && p(4) ? "(IF x = 1 THEN \"a\" ELSE x + 1)" : "x + 1"), "y' = " + of("y", "(x + y) % 3", "(IF x = 1 THEN y + 1 ELSE y)", "x'").replace("x'", bad ? "x'" : "x + 1"))); if (p(2)) Collections.reverse(parts); if (!bad) { parts.add(b(1, here)); parts.set(2, parts.get(2) + " \\/ TRUE"); } else parts.add(r.nextInt(3), "(" + b(1, here) + " \\/ x < 9)");
    if (bad && p(3)) parts.add(r.nextInt(parts.size()), "out' = <<" + v + ">>"); else parts.add("out' = <<" + v + ">>"); for (int i = 0; i < parts.size(); i++) a.append(" /\\ (" + parts.get(i) + ")");
    String en = "ENABLED (x' = 1 /\\ y' \\in 0..1 /\\ out' = 0 /\\ " + b(2, here) + ")"; step = false; t.append("Inv == (" + b(2, here) + ") \\/ TRUE\n"); step = true; t.append("Con == (" + b(1, here) + ") \\/ TRUE\nStep == [][(" + b(1, here) + ") \\/ TRUE]_" + of("vars", "x") + "\n");
    t.append("Init == x = 0 /\\ y \\in 0..1 /\\ out = <<>>\nNext == x < 3" + a + (p(2) ? " /\\ (" + en + " \\/ TRUE)" : "") + "\n====\n"); String cfg = "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"; if (p(2)) cfg += "INVARIANT Inv\n"; if (p(3)) cfg += "ACTION_CONSTRAINT Con\n"; if (p(3)) cfg += "PROPERTY Step\n"; Files.writeString(dir.resolve(m + ".tla"), t); Files.writeString(dir.resolve(m + ".cfg"), cfg);
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) new Steps(new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L)).model(d, "S" + seed + "_" + i); }
}
