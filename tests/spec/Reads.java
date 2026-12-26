import java.nio.file.*; import java.util.*;
/**
 * Reads DIR SEED MODELS: models for `ReadsT`: many states at once, with variables of all forms, and invariants of conditions that read a variable in one place only: in a loop, on one side of a choice, in the set of a quantifier, behind an operator, in
 * something that the code leaves to TLC for some values.
 */
public class Reads {
  static Random r; static int names; /** Without operators of the module: these are defined one after the other. */ static boolean plain;
  static String pick(String... l) { return l[r.nextInt(l.length)]; }
  /** A number: `v` are the names that stand for numbers here. */
  static String num(List<String> v, int d) {
    if (d <= 0) return r.nextInt(3) == 0 ? "" + r.nextInt(4) : v.get(r.nextInt(v.size()));
    int k = r.nextInt(15); if (plain && (k == 11 || k == 14)) k = 6; switch (k) {
      case 0: case 1: return v.get(r.nextInt(v.size()));
      case 2: return "f[" + arg(v, d - 1) + "]"; case 3: return "Len(q)"; case 4: return "Cardinality(" + set(v, d - 1) + ")"; case 5: return "Cardinality(DOMAIN h)";
      case 6: return "(IF " + bool(v, d - 1) + " THEN " + num(v, d - 1) + " ELSE " + num(v, d - 1) + ")";
      case 7: return "(" + num(v, d - 1) + " + " + num(v, d - 1) + ")"; case 8: return "(" + num(v, d - 1) + " * " + num(v, d - 1) + ")"; case 9: return "((" + num(v, d - 1) + ") % " + (2 + r.nextInt(3)) + ")";
      case 10: { String n = name(); List<String> w = with(v, n); return "(LET " + n + " == " + num(v, d - 1) + " IN " + num(w, d - 1) + ")"; }
      case 11: return "Twice(" + num(v, d - 1) + ", " + num(v, d - 1) + ")"; case 12: return "g.a"; case 13: return "(IF q = <<>> THEN " + num(v, d - 1) + " ELSE Head(q))";
      default: { String n = name(); return "Least({" + num(with(v, n), d - 1) + " : " + n + " \\in " + set(v, d - 1) + "})"; }
    }
  }
  static String arg(List<String> v, int d) { return "(1 + ((" + num(v, d) + ") % 3))"; }
  static String each(String f, String s) { String n = name(); return "{" + f + "[" + n + "] : " + n + " \\in " + s + "}"; }
  static String name() { return "z" + names++; }
  static List<String> with(List<String> v, String... n) { List<String> l = new ArrayList<>(v); for (String s : n) { l.add(s); l.add(s); } return l; }
  /** A set of numbers. */
  static String set(List<String> v, int d) {
    if (d <= 0) return pick("s", "s", "0..2", "{1, 3}", "g.b");
    switch (r.nextInt(12)) {
      case 0: case 1: return "s"; case 2: return "(0..(" + num(v, d - 1) + "))"; case 3: return "DOMAIN h"; case 4: return each("f", "1..3"); case 5: { String n = name(); return "{" + n + " \\in " + set(v, d - 1) + " : " + bool(with(v, n), d - 1) + "}"; }
      case 6: return "(" + set(v, d - 1) + " \\cup " + set(v, d - 1) + ")"; case 7: return "(" + set(v, d - 1) + " \\ " + set(v, d - 1) + ")"; case 8: return "(" + set(v, d - 1) + " \\cap " + set(v, d - 1) + ")"; case 9: return "{" + num(v, d - 1) + ", " + num(v, d - 1) + "}"; case 10: return each("q", "1..Len(q)"); default: return "g.b";
    }
  }
  static String bool(List<String> v, int d) {
    if (d <= 0) return pick("b", "y = \"a\"", num(v, 0) + pick(" < ", " = ", " # ", " >= ") + num(v, 0), num(v, 0) + " \\in s", "h[1] = " + num(v, 0));
    int k = r.nextInt(19); if (plain && (k == 14 || k == 16)) k = 7; switch (k) {
      case 0: return num(v, d - 1) + pick(" < ", " = ", " # ", " >= ", " <= ") + num(v, d - 1); case 1: return num(v, d - 1) + pick(" \\in ", " \\notin ") + set(v, d - 1); case 2: return set(v, d - 1) + pick(" = ", " \\subseteq ") + set(v, d - 1);
      case 3: return "(" + bool(v, d - 1) + " /\\ " + bool(v, d - 1) + ")"; case 4: return "(" + bool(v, d - 1) + " \\/ " + bool(v, d - 1) + ")"; case 5: return "(" + bool(v, d - 1) + " => " + bool(v, d - 1) + ")"; case 6: return "~(" + bool(v, d - 1) + ")";
      case 7: return "(IF " + bool(v, d - 1) + " THEN " + bool(v, d - 1) + " ELSE " + bool(v, d - 1) + ")";
      case 8: case 9: { String n = name(); return "(" + pick("\\A ", "\\E ") + n + " \\in " + set(v, d - 1) + " : " + bool(with(v, n), d - 1) + ")"; }
      case 10: { String n = name(); return "(" + pick("\\A ", "\\E ") + n + " \\in DOMAIN h : h[" + n + "]" + pick(" < ", " = ", " # ") + num(with(v, n), d - 1) + ")"; }
      case 17: { String n = name(), e = name(); return "(" + pick("\\A ", "\\E ") + n + " \\in " + pick("m", "m", "k") + " : " + (r.nextInt(3) == 0 ? "" : n + pick("[1] # ", "[1] = ") + num(v, 0) + " \\/ ") + "(LET " + e + " == Cardinality(" + n + "[2]) IN " + bool(with(v, e), d - 1) + "))"; }
      case 11: { String n = name(); return "(" + pick("\\A ", "\\E ") + n + " \\in DOMAIN q : q[" + n + "]" + pick(" < ", " = ", " # ") + num(with(v, n), d - 1) + ")"; }
      case 12: { String n = name(); return "(LET " + n + " == " + num(v, d - 1) + " IN " + bool(with(v, n), d - 1) + ")"; }
      case 13: return "(CASE " + bool(v, d - 1) + " -> " + bool(v, d - 1) + " [] " + bool(v, d - 1) + " -> " + bool(v, d - 1) + " [] OTHER -> " + bool(v, d - 1) + ")";
      case 14: return "Near(" + num(v, d - 1) + ", " + num(v, d - 1) + ")"; case 15: { String n = name(); return "h = [" + n + " \\in DOMAIN h |-> " + num(with(v, n), d - 1) + "]"; } case 16: return "Sum(q) " + pick("< ", "= ") + num(v, d - 1);
      default: return "y " + pick("= ", "# ") + pick("\"a\"", "\"b\"", "(IF " + bool(v, d - 1) + " THEN \"a\" ELSE \"c\")");
    }
  }
  /** A condition that never fails, over pairs of members of a large set: too many to write them all out, so there is a loop, and what is in it is read nowhere else. */
  static String large(List<String> v) {
    String a = name(), c = name(), one = pick("x", "w", "Len(q)", "Cardinality(s)", "g.a", "f[2]"); int m = 5 + r.nextInt(9);
    // Without a sum nothing can fail, so TLC never has to look: then only what the code itself reads is named.
    if (r.nextInt(2) == 0) return "(" + pick("\\A ", "\\E ") + a + " \\in u : " + pick("\\A ", "\\E ") + c + " \\in u : " + a + pick(" # ", " < ", " = ") + c + pick(" \\/ ", " /\\ ") + a + pick(" # ", " < ", " = ") + one + ")";
    return "(" + pick("\\A ", "\\E ") + a + " \\in u : " + pick("\\A ", "\\E ") + c + " \\in u : ((" + a + " * " + c + ") + " + one + ") % " + m + pick(" # ", " < ", " = ") + (1 + r.nextInt(m - 1)) + ")";
  }
  /** Operators that use themselves and end where the state says: functions of machine code. */
  static String deep(List<String> v) {
    // One side is a word of the state as it is, the other one takes a call: then that word is only moved.
    if (r.nextInt(3) == 0) { String one = pick("x", "w", "f[2]", "g.a", "h[1]"), k = "Up((" + num(v, 0) + ") % 3, 1)"; boolean first = r.nextInt(2) == 0; return "(IF " + pick("b", "y = \"a\"", "t % 2 = 0", "1 \\in s") + " THEN " + (first ? one : k) + " ELSE " + (first ? k : one) + ")" + pick(" < ", " = ", " # ") + r.nextInt(4); }
    String a = "(" + num(v, 1) + ") % 4", o = pick(" < ", " = ", " # ", " >= ") + num(v, 1);
    switch (r.nextInt(5)) { case 0: return "Up(" + a + ", " + num(v, 0) + ")" + o; case 1: return "Even(" + a + ")"; case 2: return "Tree(" + a + ", " + pick("s", "g.b") + ")" + o; case 3: return "Down(" + a + ", " + a + ")" + o; default: return "(" + bool(v, 1) + " \\/ Up(" + a + ", w)" + o + ")"; }
  }
  static String sides(List<String> v) { if (r.nextInt(3) == 0) return "(IF " + pick("y = \"a\"", "x < 2", "t % 2 = 0") + " THEN b ELSE " + large(v) + ")"; return r.nextInt(3) == 0 ? large(v) : "(IF " + pick("b", "y = \"a\"", "x < 2", "2 \\in s", "t % 2 = 0") + " THEN " + large(v) + " ELSE " + large(v) + ")"; }
  static String first(List<String> v, int d) { String n = name(); return "(CHOOSE " + n + " \\in " + set(v, d - 1) + " : " + bool(with(v, n), d - 1) + ") < " + num(v, d - 1); }
  /** What the code can't answer for some values: TLC fails there, or nobody has a form for it. What is behind it is only read by TLC. */
  static String left(List<String> v, int d) {
    String c = bool(v, d - 1), e = switch (r.nextInt(7)) { case 0 -> "h[" + num(v, d - 1) + "] = " + num(v, d - 1); case 1 -> "[h EXCEPT ![1] = " + num(v, d - 1) + "] # h"; case 2 -> first(v, d);
      case 3 -> "SUBSET " + set(v, d - 1) + " # SUBSET (0..(" + num(v, d - 1) + "))"; case 4 -> "[" + set(v, d - 1) + " -> {" + num(v, d - 1) + "}] # {}"; case 5 -> "IsFiniteSet({zz \\in Nat : zz < " + num(v, d - 1) + "})"; default -> "f \\in [1..3 -> 0..(" + num(v, d - 1) + ")]"; };
    return "(" + c + pick(" => ", " \\/ ", " /\\ ") + e + ")";
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); names = 0; plain = true; List<String> v = List.of("x", "x", "w", "f[1]", "f[2]", "Len(q)", "h[1]"); StringBuilder b = new StringBuilder("---- MODULE Rd" + k + " ----\nEXTENDS Integers, Sequences, FiniteSets\nVARIABLES x, w, y, b, s, f, q, g, h, t, m, k, u\n");
      b.append("Twice(p1, p2) == IF p1 < p2 THEN p1 + ").append(num(List.of("p1", "p2", "x"), 1)).append(" ELSE p2\nNear(p1, p2) == p1 = p2 \\/ ").append(bool(List.of("p1", "p2", "w"), 1)).append("\nLeast(S) == IF S = {} THEN w ELSE CHOOSE i \\in S : \\A j \\in S : i <= j\n");
      b.append("RECURSIVE Up(_, _)\nUp(p1, p2) == IF p1 <= 0 THEN p2 ELSE ").append(pick("1", "p2", "x", "f[2]")).append(" + Up(p1 - 1, ").append(pick("p2", "p2 + 1", "w")).append(")\n");
      b.append("RECURSIVE Even(_), Odd(_)\nEven(p1) == IF p1 = 0 THEN ").append(pick("TRUE", "b", "x < 2")).append(" ELSE Odd(p1 - 1)\nOdd(p1) == IF p1 = 0 THEN ").append(pick("FALSE", "b", "w = 1")).append(" ELSE Even(p1 - 1)\n");
      b.append("RECURSIVE Tree(_, _)\nTree(p1, p2) == IF p1 <= 0 THEN Cardinality(p2) ELSE Tree(p1 - 1, p2 \\ {p1}) + Tree(p1 - 2, p2 \\cup {").append(pick("p1", "w", "x")).append("})\n");
      b.append("RECURSIVE Down(_, _)\nDown(p1, p2) == IF p1 <= 0 \\/ p2 <= 0 THEN ").append(pick("p1", "p2", "w", "h[1]")).append(" ELSE Down(p1 - 1, p2) + Down(p1, p2 - 1)\n");
      b.append("RECURSIVE Sum(_)\nSum(l) == IF l = <<>> THEN ").append(pick("0", "w")).append(" ELSE Head(l) + Sum(Tail(l))\n");
      plain = false; b.append("Init == /\\ t \\in 0..299\n        /\\ x = t % 4 /\\ w = (t \\div 3) % 3 /\\ y = <<\"a\", \"b\", \"c\">>[1 + ((t \\div 5) % 3)] /\\ b = ((t \\div 2) % 2 = 0)\n        /\\ s = {i \\in 1..4 : (t \\div (2 ^ i)) % 2 = 1} /\\ f = [i \\in 1..3 |-> ((t * i) + (t \\div 7)) % 3]\n");
      b.append("        /\\ q = SubSeq(<<t % 3, (t \\div 11) % 3>>, 1, (t \\div 13) % 3) /\\ g = [a |-> (t \\div 17) % 3, b |-> {i \\in 0..2 : (t \\div (3 ^ i)) % 2 = 0}]\n        /\\ h = [i \\in 1..(1 + ((t \\div 19) % 3)) |-> (t \\div (i + 1)) % 3]\n        /\\ m = {<<i, {j \\in 0..5 : (t \\div (j + i + 1)) % 2 = 0}>> : i \\in 0..(t % 4)}\n        /\\ k = (IF t % 5 = 0 THEN {} ELSE IF t % 5 < 3 THEN {<<t % 3, {t % 2}>>} ELSE {<<i, {{i}, {t % 4}}>> : i \\in 0..(t % 2)})\n        /\\ u = {i \\in 0..79 : ((t + 3) * i) % 11 < 3}\nNext == UNCHANGED <<x, w, y, b, s, f, q, g, h, t, m, k, u>>\n");
      int n = 3 + r.nextInt(6); for (int i = 0; i < n; i++) b.append("C").append(i).append(" == ").append(switch (r.nextInt(6)) { case 0, 1 -> left(v, 1 + r.nextInt(3)); case 2 -> sides(v); case 3 -> deep(v); case 4 -> r.nextInt(2) == 0 ? deep(v) : bool(v, 2); default -> bool(v, 1 + r.nextInt(3)); }).append("\n"); b.append("Inv ==");
      for (int i = 0; i < n; i++) b.append(" (t >= 60 \\/ C").append(i).append(")").append(i < n - 1 ? " /\\" : "\n"); b.append("====\n");
      Files.writeString(d.resolve("Rd" + k + ".tla"), b); Files.writeString(d.resolve("Rd" + k + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\n");
    }
  }
}
