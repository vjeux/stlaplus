import java.nio.file.*;
import java.util.*;
/**
 * Random models that show which parts of a condition TLC looks at, in which order and how often, for `Onoff.java`: Orders DIRECTORY FIRST COUNT. Most parts have a mark, and each mark prints its number in one of the states. So the output for that
 * state says how often TLC has come to this part. Code that leaves a part out or ends too early does not print there. In every third model one mark has an error of TLC in one state instead.
 *
 * The conditions stand in actions, before, between and after the values of the next state, in Init, in invariants, constraints and properties, in operators that use themselves, in witnesses, filters, functions and names of a LET.
 */
public class Orders {
  private static final int NUM = 0, MOD = 1, SET = 2, AT = 3; private record Name(String name, int type) {}
  private final Random r; private final boolean fail; private final int bad; private int marks, names; private final List<Name> in = new ArrayList<>(); private final Set<String> next = new TreeSet<>(); private final List<String> ops = new ArrayList<>(), selves = new ArrayList<>(); private boolean inline;
  private Orders(long seed) { r = new Random(seed * 6151 + 29); fail = p(3); bad = 1 + r.nextInt(12); inline = p(2); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String fresh() { return "x" + ++names; }
  private String name(int type) { List<String> l = new ArrayList<>(); for (Name x : in) if (x.type == type) l.add(x.name); return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  private interface Text { String get(); }
  private String with(String x, int type, Text t) { in.add(new Name(x, type)); String s = t.get(); in.remove(in.size() - 1); return s; }
  /** The variable, or what it is in the next state, if it has a value there. */
  private String var(String v) { return next.contains(v) && p(2) ? v + "'" : v; }

  /** TRUE, and in one state something that can be seen. */
  private String mark() {
    int i = ++marks, at = 9 + i; if (fail) return i != bad ? of("TRUE", "n # " + at) + "" : of("(n = 41 => t[9] = 1)", "(IF n = 41 THEN t[9] = 1 ELSE TRUE)", "(n # 41 \\/ 1 \\in 5)");
    if (!inline) return "K(" + i + ")"; String w = "PrintT(<<" + i + ", n>>)"; return of("(n = " + at + " => " + w + ")", "(IF n = " + at + " THEN " + w + " ELSE TRUE)", "(n # " + at + " \\/ " + w + ")");
  }
  private String num(int d) {
    String x = name(NUM); if (x != null && !p(3)) return x;
    switch (r.nextInt(d > 0 ? 8 : 4)) {
      case 0: return "" + r.nextInt(5); case 1: return "(" + var("n") + " % " + (2 + r.nextInt(4)) + ")"; case 2: return "Len(" + var("t") + ")"; case 3: return x != null ? "((" + x + " + " + (1 + r.nextInt(3)) + ") % 5)" : "" + (1 + r.nextInt(3));
      case 4: return "Cardinality(" + set(d - 1) + ")"; case 5: return var("f") + "[" + mod() + "]"; case 6: return "(IF " + cond(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")"; default: return fail ? num(d - 1) : "W(" + ++marks + ", " + num(d - 1) + ")";
    }
  }
  private String mod() { String x = name(MOD); return x != null && !p(3) ? x : of("a", "b", "c"); }
  private String set(int d) {
    String x = name(SET), at = name(AT); if (x != null && !p(3)) return x; if (at != null && !p(3)) return at.replace("@", var("w").equals("w") ? "w" : "w");
    switch (r.nextInt(d > 0 ? 12 : 6)) {
      case 0: return var("s"); case 1: return of("1..3", "{3, 1, 2}", "1..3"); case 2: return "1.." + (3 + r.nextInt(2)); case 3: return "{1, 2, 3}"; case 4: return "1..(n % 4)"; case 5: return "DOMAIN " + var("t");
      case 6: return "(" + set(d - 1) + " \\cup {" + num(d - 1) + "})"; case 7: return "(" + set(d - 1) + " \\ {" + num(d - 1) + "})"; case 8: return "{" + num(d - 1) + ", " + num(d - 1) + ", " + num(d - 1) + "}";
      case 9: { String y = fresh(), s = set(d - 1); return "{" + y + " \\in " + s + " : " + with(y, NUM, () -> cond(d - 1)) + "}"; }
      case 10: { String y = fresh(), s = set(d - 1); return "{" + with(y, NUM, () -> num(d - 1)) + " : " + y + " \\in " + s + "}"; }
      default: return "DOMAIN w";
    }
  }
  private String mods(int d) { if (d > 0 && p(3)) { String y = fresh(); return "{" + y + " \\in {a, b, c} : " + with(y, MOD, () -> cond(d - 1)) + "}"; } return of("{a, b, c}", "{a, b, c}", "{a, b}", "DOMAIN f"); }
  private String sets(int d) { return of("{s, {1, 2}}", "SUBSET {1, 2}", "{{1, 2, 3}, {4, 5}}", "u", "u", "{{k, 2} : k \\in 1..3}", "{1..2, " + set(d - 1) + "}"); }
  /** What a member decides: one has a mark, another one ends it or not, and the others go on. `x`: its name. */
  private String member(String x, int type, int d) {
    if (type != NUM && type != MOD || p(3)) return with(x, type, () -> cond(d)); List<String> l = new ArrayList<>(type == MOD ? List.of("a", "b", "c") : List.of("1", "2", "3")); Collections.shuffle(l, r); String go = of("TRUE", "FALSE");
    return "(IF " + x + " = " + l.get(0) + " THEN " + (p(2) ? mark() : "(" + mark() + " /\\ " + with(x, type, () -> cond(d - 1)) + ")") + " ELSE " + (p(3) ? "IF " + x + " = " + l.get(1) + " THEN " + with(x, type, () -> cond(d - 1)) + " ELSE " + go : x + of(" # ", " = ") + l.get(1)) + ")";
  }
  /** A quantifier with one or two names around a condition. */
  private String all(int d, String q) {
    String x = fresh(); int type = p(5) ? MOD : p(5) ? SET : p(6) ? AT : NUM;
    if (type == AT) return "(" + q + " " + x + " \\in DOMAIN w : " + with("w[" + x + "]", AT, () -> cond(d - 1)) + ")"; String s = type == MOD ? mods(d - 1) : type == SET ? sets(d) : set(d - 1);
    if (p(5)) { String y = fresh(); int[] t = {type}; String how = p(3) && type != AT ? null : set(d - 1); return "(" + q + " " + (how == null ? x + ", " + y + " \\in " + s : p(3) ? "<<" + x + ", " + y + ">> \\in (" + s + ") \\X (" + how + ")" : x + " \\in " + s + ", " + y + " \\in " + how) + " : " + with(x, type, () -> p(2) ? member(y, how == null ? t[0] : NUM, d - 1) : with(y, how == null ? t[0] : NUM, () -> member(x, type, d - 1))) + ")"; }
    return "(" + q + " " + x + " \\in " + s + " : " + member(x, type, d - 1) + ")";
  }
  /**
   * Only what decides which members are looked at: quantifiers around each other, conditions around them, names and operators for them. At the end stands a quantifier in which one member has a mark, and another one is what it is not for the others.
   */
  private String chain(int d) {
    if (d <= 0) { String y = fresh(); List<String> l = new ArrayList<>(List.of("1", "2", "3")); Collections.shuffle(l, r); boolean all = !p(4); String s = of("1..3", "{1, 2, 3}", "{3, 1, 2}", "1..4", "1..(n % 4)", "s \\cup 1..3", "DOMAIN t \\cup {3}"), go = p(4) ? "(" + atom(0) + ")" : all ? y + " # " + l.get(1) : y + " = " + l.get(1);
      return "(" + (all ? "\\A " : "\\E ") + y + " \\in " + s + " : " + (p(3) ? "(" + y + " = " + l.get(0) + " => " + mark() + ") /\\ " + go : "IF " + y + " = " + l.get(0) + " THEN " + mark() + " ELSE " + go) + ")"; }
    String y = fresh(), z = "" + r.nextInt(3);
    switch (r.nextInt(17)) {
      case 0: case 1: case 2: return "(\\E " + y + " \\in " + of("1..2", "{1, 2, 3}", "s", "1..(n % 3)") + " : " + (p(3) ? y + " # " + z + " /\\ " : "") + with(y, NUM, () -> chain(d - 1)) + ")"; case 3: case 4: return "(\\A " + y + " \\in " + of("1..2", "{1, 2, 3}", "s", "1..(n % 3)") + " : " + (p(3) ? y + " = " + z + of(" => ", " \\/ ") : "") + with(y, NUM, () -> chain(d - 1)) + ")";
      case 5: return "(\\E " + y + " \\in {a, b, c} : " + (p(2) ? "IF " + y + " = " + of("a", "b", "c") + " THEN " + with(y, MOD, () -> chain(d - 1)) + " ELSE " + of("FALSE", "TRUE") : with(y, MOD, () -> chain(d - 1))) + ")"; case 6: return "(" + chain(d - 1) + " /\\ " + chain(d - 1) + ")"; case 7: return "(" + chain(d - 1) + " \\/ " + chain(d - 1) + ")";
      case 8: return "(IF " + atom(0) + " THEN " + chain(d - 1) + " ELSE " + chain(d - 1) + ")"; case 9: return "(" + atom(0) + " => " + chain(d - 1) + ")"; case 10: return "(CASE " + atom(0) + " -> " + chain(d - 1) + " [] OTHER -> " + chain(d - 1) + ")"; case 11: return "(LET " + y + " == " + chain(d - 1) + " IN " + y + ")";
      case 12: case 13: if (!selves.isEmpty()) return of(selves.toArray(new String[0])) + "(" + (1 + r.nextInt(2)) + ")"; return chain(d - 1); case 14: if (!ops.isEmpty()) return of(ops.toArray(new String[0])) + "(" + num(0) + ")"; return chain(d - 1); case 15: return "(" + chain(d - 1) + of(" = TRUE)", " # FALSE)"); default: return "(" + mark() + " /\\ " + chain(d - 1) + ")";
    }
  }
  /** Always true, and made of parts that can be looked at one by one: the compiler takes such invariants apart and leaves out those parts that a step has not changed. */
  private String holds(int d) {
    String y = fresh(); if (d <= 0) { String e = p(2) ? chain(0) : cond(1); return of("(" + e + " \\/ TRUE)", "(" + e + " => TRUE)", "(" + e + " \\in BOOLEAN)", "(" + mark() + " \\/ n = 5)", "(" + mark() + " /\\ n \\in 0..70)"); }
    switch (r.nextInt(6)) {
      case 0: case 1: return "(" + holds(d - 1) + " /\\ " + holds(d - 1) + ")"; case 2: return "(\\A " + y + " \\in " + of("1..3", "{3, 1, 2}", "s", "DOMAIN t", "1..2") + " : " + with(y, NUM, () -> holds(d - 1)) + ")"; case 3: return "(\\A " + y + " \\in {a, b, c} : " + with(y, MOD, () -> holds(d - 1)) + ")";
      case 4: return "(IF " + atom(0) + " THEN " + holds(d - 1) + " ELSE " + holds(d - 1) + ")"; default: return "(" + atom(0) + " => " + holds(d - 1) + ")";
    }
  }
  private String atom(int d) {
    switch (r.nextInt(9)) {
      case 0: case 1: return num(d - 1) + " # " + num(d - 1); case 2: return num(d - 1) + " < " + num(d - 1); case 3: return num(d - 1) + " \\in " + set(d - 1); case 4: return var("f") + "[" + mod() + "] > " + r.nextInt(3); case 5: return mod() + " = " + mod();
      case 6: return set(d - 1) + " \\subseteq " + set(d - 1); case 7: return "Cardinality(" + set(d - 1) + ") > " + r.nextInt(3); default: return of("TRUE", "FALSE", "n % 2 = " + r.nextInt(2), num(0) + " = " + num(0));
    }
  }
  private String cond(int d) {
    if (d <= 0) return p(2) ? "(" + atom(0) + ")" : p(2) ? "(" + mark() + " /\\ " + atom(0) + ")" : "(" + atom(0) + " /\\ " + mark() + ")";
    switch (r.nextInt(22)) {
      case 0: case 1: return "(" + mark() + " /\\ " + cond(d - 1) + ")"; case 2: return "(" + cond(d - 1) + " /\\ " + mark() + ")"; case 3: case 4: return "(" + cond(d - 1) + " /\\ " + cond(d - 1) + ")"; case 5: case 6: return "(" + cond(d - 1) + " \\/ " + cond(d - 1) + ")";
      case 7: return "(" + cond(d - 1) + " => " + cond(d - 1) + ")"; case 8: return "~" + cond(d - 1); case 9: return "(IF " + cond(d - 1) + " THEN " + cond(d - 1) + " ELSE " + cond(d - 1) + ")"; case 10: return "(CASE " + cond(d - 1) + " -> " + cond(d - 1) + " [] " + cond(d - 1) + " -> " + cond(d - 1) + " [] OTHER -> " + cond(d - 1) + ")";
      case 11: case 12: case 13: return all(d, "\\A"); case 14: case 15: case 16: return all(d, "\\E"); case 17: return "(" + cond(d - 1) + of(" = TRUE)", " # FALSE)", " <=> " + cond(d - 1) + ")", " \\in {TRUE})");
      case 18: { String y = fresh(), v = cond(d - 1); return "(LET " + y + " == " + v + " IN " + of(y + " /\\ " + cond(d - 1), y + " \\/ " + y, "\\A z" + y + " \\in 1..2 : " + y, cond(d - 1) + " => " + y) + ")"; }
      case 19: { if (!ops.isEmpty()) return of(ops.toArray(new String[0])) + "(" + num(d - 1) + ")"; return all(d, "\\A"); }
      case 20: { if (!selves.isEmpty()) return of(selves.toArray(new String[0])) + "(" + r.nextInt(3) + ")"; return all(d, "\\E"); }
      default: { String y = fresh(), z = fresh(), s = of("0..2", "1..2", "{0, 1, 2}"), b = with(y, NUM, () -> cond(d - 1)); return p(2) ? "[" + y + " \\in 0..2 |-> " + b + "][" + r.nextInt(3) + "]" : "(LET " + z + " == [" + y + " \\in " + s + " |-> " + b + "] IN " + of("\\E", "\\A") + " " + y + "k \\in " + s + " : " + z + "[" + y + "k])"; }
    }
  }
  private static final String[] VARS = {"n", "s", "t", "f", "u", "w"};
  private String step(String v) {
    switch (v) {
      case "n": return "n + 1"; case "s": return of("{x \\in 1..5 : (x * n) % 3 # 1}", "{n % 5, (n + 2) % 5}", "{x \\in s : x > n % 4} \\cup {3}"); case "t": return of("[x \\in 1..(n % 4) |-> (n * x) % 5]", "<<n % 3, 1>>"); case "f": return of("[x \\in {a, b, c} |-> IF x = a THEN n % 3 ELSE 1]", "[f EXCEPT ![b] = n % 4]");
      case "u": return of("{{n % 4, 3}, {2}}", "{{x, n % 3} : x \\in 1..2}"); default: return of("[x \\in 1..(n % 3) |-> {n * x, x}]", "<<{n}, 1..2>>");
    }
  }
  /** Conditions and the values of the next state, in any order. */
  private String action(int d) {
    next.clear(); List<String> v = new ArrayList<>(Arrays.asList(VARS)); if (p(2)) Collections.shuffle(v, r); int had = in.size(); StringBuilder b = new StringBuilder(); String x = null;
    if (p(3)) { x = fresh(); int t = p(4) ? MOD : NUM; b.append("\\E ").append(x).append(" \\in ").append(t == MOD ? mods(d - 1) : set(d - 1)).append(" : "); in.add(new Name(x, t)); }
    for (int i = 0; i < v.size(); i++) { if (p(4)) b.append(b.length() > 0 && !b.toString().endsWith(" : ") ? " /\\ " : "").append(p(3) ? cond(d) : p(3) ? all(d, of("\\A", "\\E")) : chain(1 + r.nextInt(2))); String y = v.get(i); b.append(b.length() > 0 && !b.toString().endsWith(" : ") ? " /\\ " : "").append(p(8) && !y.equals("n") ? "UNCHANGED " + y : p(6) && !y.equals("n") ? y + "' \\in {" + step(y) + ", " + step(y) + "}" : y + "' = " + step(y)); next.add(y); }
    if (p(2)) b.append(" /\\ ").append(cond(d)); while (in.size() > had) in.remove(in.size() - 1); return b.toString();
  }
  private String model(String name, int kind) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS a, b, c\nVARIABLES n, s, t, f, u, w\nvars == <<n, s, t, f, u, w>>\n");
    b.append("K(i) == n = 9 + i => PrintT(<<i, n>>)\nW(i, e) == IF n = 9 + i THEN IF PrintT(<<i, n>>) THEN e ELSE 0 ELSE e\n"); int d = 2 + r.nextInt(2);
    for (int i = 1; i <= 2; i++) { String o = "P" + i, c = with("p", NUM, () -> p(2) ? chain(1) : cond(1 + r.nextInt(2))); b.append(o).append("(p) == ").append(c).append("\n"); ops.add(o); }
    if (p(2)) { String o = "R1", c = with("p", NUM, () -> p(2) ? chain(r.nextInt(2)) : cond(1 + r.nextInt(2))), e = with("p", NUM, () -> cond(1)); b.append("RECURSIVE R1(_)\nR1(p) == IF p = 0 THEN ").append(e).append(" ELSE ").append(p(3) ? "R1(p - 1) /\\ " + c : c + of(" /\\ ", " /\\ ", " \\/ ") + "R1(p - 1)").append("\n"); selves.add(o); }
    b.append("I == s = {1, 2} /\\ t = <<>> /\\ f = [x \\in {a, b, c} |-> 0] /\\ u = {{1}} /\\ w = <<>>\nStep ==");
    for (String v : VARS) b.append(" /\\ ").append(v).append("' = ").append(step(v)); b.append("\n");
    if (kind == 1) b.append("Init == n \\in 0..60 /\\ ").append(p(2) ? chain(1) : cond(d)).append(" /\\ s \\in {{1, 2}, {n % 5}} /\\ ").append(p(2) ? chain(1) : cond(d)).append(" /\\ t = <<n % 3>> /\\ f = [x \\in {a, b, c} |-> 0] /\\ u = {{1}} /\\ ").append(cond(d)).append(" /\\ w = <<>> /\\ ").append(cond(d)).append("\nNext == n = 0 /\\ Step\n");
    else { b.append("Init == n = 0 /\\ I\n"); int k = kind == 0 ? 2 + r.nextInt(2) : 1; for (int i = 0; i < k; i++) b.append("A").append(i).append(" == ").append(action(d)).append("\n"); next.clear(); b.append("Next == n < 60 /\\ (").append("Step"); for (int i = 0; i < k; i++) b.append(" \\/ A").append(i); b.append(")\n"); }
    next.clear(); StringBuilder c = new StringBuilder("CHECK_DEADLOCK FALSE\nCONSTANTS a = a b = b c = c\n"); String[] no = {" \\/ TRUE", " => TRUE", " \\in BOOLEAN"};
    if (kind == 2) { b.append("Inv == ").append(p(2) ? chain(1) : cond(d)).append(of(no)).append("\nInv2 == \\A x \\in s : ").append(with("x", NUM, () -> cond(d - 1))).append(of(no)).append("\nCon == ").append(p(2) ? chain(1) : cond(d)).append(of(no)).append("\n"); b.append("Inv3 == ").append(holds(2)).append("\nInv4 == ").append(holds(1)).append("\nCon2 == ").append(holds(1)).append("\n"); c.append("INVARIANTS Inv Inv2 Inv3 Inv4\nCONSTRAINTS Con Con2\n"); b.append("Always == []").append(holds(1)).append("\nOften == []<>").append(holds(1)).append("\n"); if (p(3)) c.append("PROPERTIES Always Often\n"); next.addAll(Arrays.asList(VARS)); b.append("ACon == ").append(cond(d)).append(of(no)).append("\nProp == [][").append(cond(d)).append(of(no)).append("]_vars\n"); c.append("ACTION_CONSTRAINT ACon\nPROPERTY Prop\n"); next.clear(); }
    if (kind == 3) { b.append("En == (ENABLED (").append(action(d)).append("))").append(of(no)).append("\n"); next.clear(); b.append("En2 == (ENABLED (").append(action(d - 1)).append("))").append(of(no)).append("\n"); next.clear(); c.append("INVARIANTS En En2\n"); }
    Path q = null; b.append("Spec == Init /\\ [][Next]_vars\n====\n"); return b + "\0" + c + "SPECIFICATION Spec\n";
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long from = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (long i = from; i < from + n; i++) { String m = "O" + i; int k = (int) (i % 8); String[] t = new Orders(i).model(m, k < 4 ? 0 : k < 5 ? 1 : k < 7 ? 2 : 3).split("\0"); Files.writeString(d.resolve(m + ".tla"), t[0]); Files.writeString(d.resolve(m + ".cfg"), t[1]); }
  }
}
