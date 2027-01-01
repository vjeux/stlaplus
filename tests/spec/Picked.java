import java.nio.file.*; import java.util.*;
/**
 * Picked DIR SEED COUNT: writes specifications with filters over sets that TLC doesn't list, such as `{f \in [0..1 -> 0..2] : p}`. TLC keeps such a filter as it was written, and works p out for each member when somebody goes through it, with the names and in the states of the place where it was made.
 * The sets below are sets of functions, of subsets, of records and of tuples, unions of such, and filters once more. The conditions ask for names around them: arguments that print, names of quantifiers and of LETs, operators of a LET, `@` in an EXCEPT, a LAMBDA that somebody has passed on, constants and variables that an instance puts something in place
 * of; and for the next state, in one model in three. Some print, some fail or are no conditions. In one model in three there are numbers by chance and a counter in the conditions and in the sets below: then each question too many or too few changes all that comes after it. Somebody goes through the filter at once, asks whether something is a member of it, or gets it from a definition and does that later, twice, only halfway, or with another filter around it. With `-Dwide=true` there are many states at once and no prints, for several workers.
 */
public class Picked {
  private static final boolean WIDE = Boolean.getBoolean("wide");
  final Random r; Picked(Random r) { this.r = r; } int names; boolean loud, bad, next, inner, chance; final List<Def> all = new ArrayList<>();
  /** What a definition gives: b, n or s, or a filter whose members are functions (0), sets (1), records (2) or tuples (3). */
  record Def(String name, char gives, int numbers, int sets, boolean stirs) {}
  boolean p(int n) { return r.nextInt(n) == 0; } String of(String... l) { return l[r.nextInt(l.length)]; } <T> T of(List<T> l) { return l.get(r.nextInt(l.size())); } String fresh(String s) { return s + ++names; }
  static List<String> more(List<String> l, String... x) { List<String> m = new ArrayList<>(l); m.addAll(List.of(x)); return m; }
  /** The names at a place: numbers, sets, and operators with one number. */
  record In(List<String> n, List<String> s, List<String> ops) { In n(String... x) { return new In(more(n, x), s, ops); } In s(String x) { return new In(n, more(s, x), ops); } In op(String x) { return new In(n, s, more(ops, x)); } }

  String below(char k, int d, In i) {
    if (d > 0 && p(4)) return pick(k, d - 1, i); String t = chance && p(3) ? of("0..RandomElement({1, 2})", "{RandomElement(0..2), " + n(0, i) + "}", "0..(TLCGet(7) % 3)") : of("0..2", "{2, 0}", "{1, 3, 1}", "0.." + n(0, i), p(2) ? s(0, i) : "0..1");
    switch (k) { case '0': return p(4) ? "(UNION {[0..1 -> {" + of("0", "2") + ", z}] : z \\in " + t + "})" : "[0..1 -> " + t + "]"; case '1': return p(4) ? "((SUBSET {1, 2}) \\cup (SUBSET {2, 3}))" : "(SUBSET " + (t.startsWith("{") ? t : "(" + t + ")") + ")"; case '2': return "[a : " + t + ", b : " + of("{1, 3}", "0..1") + "]"; default: return "((" + t + ") \\X " + of("{3, 1}", "(0..1)") + ")"; }
  }
  /** Something to ask for in such a filter: of the same kind as its members, or in some models of another one. */
  String one(char k, In i) { if (bad && p(3)) return of(n(0, i), "<<" + n(0, i) + ", 1, 2>>", "{" + n(0, i) + "}", "TRUE"); String a = n(0, i), b = n(0, i); switch (k) { case '0': return "[" + fresh("e") + " \\in 0..1 |-> " + a + "]"; case '1': return "{" + a + ", " + b + "}"; case '2': return "[a |-> " + a + ", b |-> " + b + "]"; default: return "<<" + a + ", " + b + ">>"; } }
  /** Numbers that a member has in it. */
  String[] parts(char k, String f) { switch (k) { case '0': return new String[] {f + "[0]", f + "[1]"}; case '1': return new String[] {"Cardinality(" + f + ")", "(IF 1 \\in " + f + " THEN 1 ELSE 0)"}; case '2': return new String[] {f + ".a", f + ".b"}; default: return new String[] {f + "[1]", f + "[2]"}; } }
  /** A filter, or a definition that gives one. */
  String pick(char k, int d, In i) {
    if (p(3)) { String c = call(k, d, i); if (c != null) return c; } String f = fresh("f"), g = fresh("g"); if (k == '3' && p(2)) return "{<<" + f + ", " + g + ">> \\in " + below(k, d, i) + " : " + b(d, i.n(f, g)) + "}"; return "{" + f + " \\in " + below(k, d, i) + " : " + b(d, i.n(parts(k, f))) + "}";
  }
  char kind() { return (char) ('0' + r.nextInt(4)); }
  String b(int d, In i) {
    if (chance && p(6)) return of("TLCSet(7, (TLCGet(7) + 1) % 5)", "(TLCGet(7) < " + n(0, i) + ")", "(RandomElement(0..2) " + of("<", ">", "#") + " " + n(0, i) + ")");
    if (d <= 0) return "(" + n(0, i) + of(" < ", " >= ", " = ", " # ") + n(0, i) + ")"; String c = p(4) ? call('b', d, i) : null; if (c != null) return c; String x = fresh("x");
    switch (r.nextInt(15)) {
      case 0: return "(" + b(d - 1, i) + of(" /\\ ", " \\/ ", " => ") + b(d - 1, i) + ")"; case 1: return "(" + of("\\A ", "\\E ") + x + " \\in " + s(d - 1, i) + " : " + b(d - 1, i.n(x)) + ")"; case 2: case 3: { char k = kind(); return "(" + of("\\A ", "\\E ") + x + " \\in " + pick(k, d - 1, i) + " : " + b(d - 1, i.n(parts(k, x))) + ")"; }
      case 4: return loud ? "PrintT(<<" + ++names + ", " + n(0, i) + ">>)" : b(0, i); case 5: return "(LET " + x + " == " + n(d - 1, i) + " IN " + b(d - 1, i.n(x)) + ")"; case 6: return bad && p(2) ? of(n(0, i), "(6 \\div " + n(0, i) + " > 1)") : "~" + b(d - 1, i); case 7: return next ? of("(x' > " + n(0, i) + ")", "(UNCHANGED y)", "(" + n(0, i) + " = y')", "ENABLED (x' = " + n(0, i) + ")") : b(0, i);
      case 8: { char k = kind(); return "(" + pick(k, d - 1, i) + of(" = ", " \\subseteq ") + pick(k, d - 1, i) + ")"; } case 9: { String o = fresh("O"), q = fresh("q"); return "(LET " + o + "(" + q + ") == " + n(d - 1, i.n(q)) + " IN " + b(d - 1, i.op(o)) + ")"; }
      case 10: { char k = kind(); String y = fresh("y"), z = fresh("z"); return "(\\E " + y + " \\in " + pick(k, d - 1, i) + ", " + z + " \\in " + s(0, i) + " : " + b(0, i.n(parts(k, y)).n(z)) + ")"; } case 11: case 12: { char k = kind(); return "(" + one(k, i) + of(" \\in ", " \\in ", " \\notin ") + pick(k, d - 1, i) + ")"; }
      case 13: { String y = fresh("y"); return p(3) ? "(<<" + n(0, i) + ", " + n(0, i) + (bad && p(2) ? ", 1" : "") + ">> \\in {<<" + x + ", " + y + ">> \\in " + of("(Nat \\X Int)", "Seq(Nat)") + " : " + b(d - 1, i.n(x, y)) + "})" : "(" + (bad && p(4) ? "<<1>>" : n(d - 1, i)) + " \\in {" + x + " \\in " + of("Nat", "Int", "{" + y + " \\in Nat : " + b(0, i.n(y)) + "}") + " : " + b(d - 1, i.n(x)) + "})"; } default: return "(" + n(d - 1, i) + of(" < ", " = ") + n(d - 1, i) + ")"; }
  }
  String n(int d, In i) {
    if (d <= 0) return p(4) ? "" + r.nextInt(3) : !i.ops.isEmpty() && p(4) ? of(i.ops) + "(" + of(i.n) + ")" : of(i.n); if (chance && p(5)) return of("RandomElement(0..2)", "RandomElement({" + n(0, i) + ", 1})", "(TLCGet(7) % 3)", "Fun[" + n(0, i) + "]"); String c = p(4) ? call('n', d, i) : null; if (c != null) return c; String x = fresh("x");
    switch (r.nextInt(9)) {
      case 0: return "(" + n(d - 1, i) + " + " + n(d - 1, i) + ")"; case 1: case 2: return "Cardinality(" + pick(kind(), d - 1, i) + ")"; case 3: return "(IF " + b(d - 1, i) + " THEN " + n(d - 1, i) + " ELSE " + n(d - 1, i) + ")"; case 4: return loud ? "Print(<<" + ++names + ", " + n(0, i) + ">>, " + n(d - 1, i) + ")" : n(0, i);
      case 5: { char k = kind(); String l = fresh("c"); return "(LET " + l + " == " + pick(k, d - 1, i) + " IN IF " + l + " = {} THEN 7 ELSE Cardinality(" + l + ") + " + parts(k, "(CHOOSE " + x + " \\in " + l + " : " + b(0, i.n(parts(k, x))) + " \\/ TRUE)")[0] + ")"; }
      case 6: return "[<<" + n(0, i) + ", 2>> EXCEPT ![1] = Cardinality({" + x + " \\in " + below('0', 0, i) + " : " + x + "[0] " + of("=", "<", "#") + " @})][1]"; case 7: return "Len(SelectSeq(<<2, " + n(0, i) + ", 1>>, LAMBDA " + x + " : " + b(d - 1, i.n(x)) + "))"; default: return n(0, i); }
  }
  String s(int d, In i) {
    if (d <= 0) return !i.s.isEmpty() && !p(3) ? of(i.s) : of("{1, 2}", "{2, 0}", "0..1", "{}"); String c = p(4) ? call('s', d, i) : null; if (c != null) return c; String x = fresh("x");
    switch (r.nextInt(5)) { case 0: { char k = kind(); return "{" + n(d - 1, i.n(parts(k, x))) + " : " + x + " \\in " + pick(k, d - 1, i) + "}"; } case 1: return "(UNION " + pick('1', d - 1, i) + ")"; case 2: return "(" + s(d - 1, i) + of(" \\cup ", " \\ ") + s(d - 1, i) + ")"; case 3: return "{" + x + " \\in " + s(d - 1, i) + " : " + b(d - 1, i.n(x)) + "}"; default: return s(0, i); }
  }
  boolean calm; /** The names of the module that is being written begin with this. */ private char here = 'D';
  String call(char k, int d, In i) {
    List<Def> l = new ArrayList<>(); for (Def f : all) if (f.gives == k && !(calm && f.stirs)) l.add(f); if (l.isEmpty()) return null; Def f = of(l); List<String> a = new ArrayList<>(); for (int j = 0; j < f.numbers; j++) a.add(n(p(3) ? 1 : 0, i)); for (int j = 0; j < f.sets; j++) a.add(s(p(3) ? 1 : 0, i)); String t = a.isEmpty() ? "" : "(" + String.join(", ", a) + ")";
    return f.name.charAt(0) == here ? f.name + t : f.name.startsWith("M") ? "J(" + (loud && p(3) ? "Print(<<" + ++names + ">>, 1)" : n(0, new In(i.n, i.s, List.of()))) + ")!" + f.name + t : f.name.startsWith("V") ? "L!" + f.name + t : f.name + t;
  }
  void def(StringBuilder t, String name, char k, In out) {
    int a = r.nextInt(3), c = r.nextInt(2); In i = out; List<String> l = new ArrayList<>(); for (int j = 0; j < a; j++) { i = i.n("n" + j, "n" + j); l.add("n" + j); } for (int j = 0; j < c; j++) { i = i.s("s" + j); l.add("s" + j); } if (i.n.isEmpty()) i = i.n("1"); int at = t.length(); String b = k == 'b' ? b(3, i) : k == 'n' ? n(3, i) : k == 's' ? s(3, i) : null; if (b == null) { String f = "f"; b = "{" + f + " \\in " + below(k, 1, i) + " : " + b(2, i.n(parts(k, f))) + "}"; }
    t.append(name + (l.isEmpty() ? "" : "(" + String.join(", ", l) + ")") + " == " + b + "\n"); boolean stirs = b.contains("'") || b.contains("UNCHANGED") || b.contains("ENABLED"); for (Def f : all) stirs |= f.stirs && b.contains(f.name); all.add(new Def(name, k, a, c, stirs));
  }
  static final String FIRST = "EXTENDS Integers, Sequences, FiniteSets, TLC\n"; /** A function that TLC keeps as it was written, and works out again for each use. */ private String fun() { return chance ? "Fun == [i \\in Int |-> " + of("RandomElement(0..2)", "((i + RandomElement(0..1)) % 3)", "(TLCGet(7) % 3)") + "]\n" : ""; } private static final char[] KINDS = {'0', '1', '2', '3', 'b', 'n', 's'};
  void model(Path dir, String m) throws Exception {
    loud = !WIDE && p(2); bad = !WIDE && p(4); chance = !WIDE && p(3); In none = new In(List.of(), List.of(), List.of()); StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\n" + FIRST + "CONSTANT C\nVARIABLES x, y, out\n" + (chance ? "ASSUME TLCSet(7, 1)\n" : "") + fun());
    if (p(2)) { StringBuilder i = new StringBuilder("---- MODULE " + m + "i ----\n" + FIRST + "CONSTANTS k, h\n" + fun().replace("Int |-> ", "Int |-> k * 0 + ")); here = 'M'; In own = none.n("k", "h", "k"); for (int j = 0; j < 3; j++) def(i, "M" + j, j == 0 ? kind() : KINDS[r.nextInt(7)], own); Files.writeString(dir.resolve(m + "i.tla"), i + "====\n"); t.append("J(p) == INSTANCE " + m + "i WITH k <- p, h <- " + of("p + 1", "2", loud ? "Print(<<\"h\", p>>, p)" : "p", "C") + "\n"); }
    if (p(2)) { List<Def> before = new ArrayList<>(all); all.clear(); next = p(3); StringBuilder i = new StringBuilder("---- MODULE " + m + "v ----\n" + FIRST + "CONSTANT k\nVARIABLE v\n" + fun()); here = 'V'; In own = none.n("k", "v", "v"); boolean was = next; next = false; for (int j = 0; j < 3; j++) def(i, "V" + j, j == 0 ? kind() : KINDS[r.nextInt(7)], own); next = was; Files.writeString(dir.resolve(m + "v.tla"), i + "====\n"); all.addAll(before); t.append("L == INSTANCE " + m + "v WITH k <- " + of("1", "2", "C") + ", v <- " + of("x", "x + 1", loud ? "Print(<<\"v\", x>>, x)" : "x", "y") + "\n"); }
    here = 'D'; next = false; t.append("Fix == " + pickOwn(kind(), none.n("1", "2", "C")) + "\n"); next = p(3); int c = 4 + r.nextInt(3); for (int j = 0; j < c; j++) def(t, "D" + j, j < 2 ? kind() : KINDS[r.nextInt(7)], none.n("x", "C")); boolean deep = p(2); if (deep) t.append("Ap(G(_), n1) == {f \\in [0..1 -> 0..2] : G(f[0]) = n1 /\\ " + b(1, none.n("f[1]", "n1")) + "}\nInc(q) == q + " + of("1", "x", "C") + "\n");
    In i = none.n("u", "w", "u", "C").s("{u, w}").s("0..u"); StringBuilder o = new StringBuilder(); for (int j = 0; j < 4; j++) o.append(j > 0 ? ", " : "").append(j == 0 ? n(3, i) : j == 1 ? b(3, i) : j == 2 ? s(3, i) : "Cardinality(Fix) + " + n(2, i)); if (deep) o.append(", Cardinality(Ap(Inc, u)), Cardinality(Ap(LAMBDA q : q + w, 2))");
    if (p(3)) { char k = kind(); o.append(", LET zz == " + pick(k, 2, i) + " IN <<zz = zz, Cardinality(zz), \\E f \\in zz : " + b(1, i.n(parts(k, "f"))) + ", zz>>"); } t.append("Row(u, w) == <<" + o + ">>\n"); calm = true; t.append("Inv == (" + b(2, none.n("x", "y")) + ") \\/ TRUE\n"); if (p(2)) t.append("ASSUME LET a == Cardinality(Fix) IN PrintT(<<a, Fix>>)\n");
    t.append("Init == x = 0 /\\ y \\in 0..1 /\\ out = <<>>" + (chance ? " /\\ TLCSet(7, y)" : "") + "\nNext == " + (WIDE ? "x < 30 /\\ x' \\in {x + 1, x + 2} /\\ y' \\in 0..2 /\\ out' = Row(x % 3, y)" : "x < 3 /\\ x' = x + 1 /\\ y' = (y + 1) % 3 /\\ out' = Row(x, y)") + "\n====\n"); Files.writeString(dir.resolve(m + ".tla"), t); Files.writeString(dir.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANT C = " + r.nextInt(3) + "\n" + (p(2) ? "INVARIANT Inv\n" : ""));
  }
  String pickOwn(char k, In i) { List<Def> l = new ArrayList<>(all); all.clear(); String s = pick(k, 2, i); all.addAll(l); return s; }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) new Picked(new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L)).model(d, "K" + seed + "_" + i); }
}
