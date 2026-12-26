import java.nio.file.*; import java.util.*;
/**
 * Mix DIR SEED MODELS: functions over domains with model values and one other kind (numbers, strings, tuples, sets), or a third kind that TLC can't compare: applied, changed, compared, as sets of functions, with DOMAIN, @@, in actions, invariants and constraints.
 */
public class Mix {
  static Random r; static String[] dom; static int names;
  static String pick(String... l) { return l[r.nextInt(l.length)]; }
  static String arg(boolean wild) { if (wild && r.nextInt(14) == 0) return pick("m3", "\"zz\"", "7", "<<1, 1>>", "{9}", "TRUE"); return r.nextInt(4) == 0 ? "p" : dom[r.nextInt(dom.length)]; }
  static String val() { return switch (r.nextInt(6)) { case 0 -> "f[" + arg(true) + "]"; case 1 -> "(f[" + arg(false) + "] + 1) % 3"; case 2 -> "n % 3"; case 3 -> "Cardinality(s)"; case 4 -> "(IF p \\in s THEN 1 ELSE 2)"; default -> "" + r.nextInt(3); }; }
  static String fun(int d) {
    if (d == 0) return pick("f", "f", "g"); switch (r.nextInt(9)) {
      case 0: case 1: return "[" + fun(d - 1) + " EXCEPT ![" + arg(true) + "] = " + pick(val(), "@", "(@ + 1) % 3") + "]"; case 2: return "[x \\in Dom |-> " + pick("(f[x] + 1) % 3", "IF x = p THEN 1 ELSE g[x]", "IF x \\in s THEN 0 ELSE f[x]", val()) + "]";
      case 3: return "[f EXCEPT ![" + arg(false) + "] = " + val() + ", ![" + arg(false) + "] = @]"; case 4: return "[x \\in " + pick("s", "Dom \\ s", "Dom \\cup s", "{p}") + " |-> 1] @@ " + fun(d - 1); case 5: return "(" + arg(false) + " :> " + r.nextInt(3) + " @@ " + fun(d - 1) + ")";
      case 6: return "(IF p \\in s THEN " + fun(d - 1) + " ELSE " + fun(d - 1) + ")"; case 7: return "Kept[1 + (n % 2)]"; default: return "g"; } }
  static String cond(int d) {
    switch (r.nextInt(14)) { case 0: return fun(1) + pick(" = ", " # ") + fun(1); case 1: return "f[" + arg(true) + "]" + pick(" < ", " = ", " # ") + "g[" + arg(true) + "]"; case 2: return "f \\in [Dom -> 0..2]"; case 3: return "DOMAIN " + fun(1) + pick(" = ", " # ") + pick("Dom", "s", "DOMAIN g"); case 4: return "\\A x \\in Dom : " + pick("f[x] < 3", "x \\in s \\/ f[x] = g[x]", "f[x] + g[x] < 5");
      case 5: return "\\E x \\in s : f[x] = " + val(); case 6: return arg(true) + pick(" \\in ", " \\notin ") + "DOMAIN f"; case 7: return "{f[x] : x \\in Dom} = {0, 1}"; case 8: return "{x \\in Dom : f[x] = 1} \\subseteq s"; case 9: return "f \\in fs"; case 10: return arg(true) + pick(" = ", " # ") + arg(true); case 11: return "Cardinality({x \\in Dom : f[x] # g[x]}) < 3"; case 12: return "Some \\in Dom"; default: return "(CHOOSE x \\in Dom : f[x] = f[p]) = p"; } }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); names = 0; List<String> l = new ArrayList<>(); int m = 1 + r.nextInt(3); for (int i = 0; i < m; i++) l.add("m" + (i == 2 ? 4 : i + 1)); int kind = r.nextInt(6);
      String[][] other = {{"1", "2", "5"}, {"\"a\"", "\"b\"", "\"client\""}, {"<<1, 2>>", "<<2, 1>>", "<<1, m1>>"}, {"{1}", "{1, 2}", "{}"}, {"[a |-> 1]", "[a |-> 2]", "[b |-> 1]"}, {"1", "\"a\"", "2"}}; int n = r.nextInt(4) == 0 ? 1 : 2 + r.nextInt(2); for (int i = 0; i < n; i++) l.add(other[kind][i]); Collections.shuffle(l, r); dom = l.toArray(new String[0]);
      StringBuilder b = new StringBuilder("---- MODULE Mx" + k + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2, m3, m4\nVARIABLES n, f, g, s, p, fs\nDom == " + (r.nextInt(3) == 0 ? "{" + String.join(", ", l.subList(0, 1)) + "} \\cup {" + String.join(", ", l.subList(1, l.size())) + "}" : "{" + String.join(", ", l) + "}") + "\n");
      b.append("Kept == <<[x \\in Dom |-> 1], [x \\in Dom |-> IF x = m1 THEN 2 ELSE 0]>>\nSome == CHOOSE x \\in Dom : x # m1\nInit == /\\ n = 0 /\\ f \\in {[x \\in Dom |-> 0], Kept[2]} /\\ g = [x \\in Dom |-> 1] /\\ s \\in {{}, {m1}} /\\ p \\in Dom /\\ fs = {Kept[1]}\n");
      int acts = 2 + r.nextInt(3); for (int i = 0; i < acts; i++) { b.append("A" + i + " == /\\ n < 4 /\\ n' = n + 1").append(r.nextInt(3) == 0 ? "" : "\n      /\\ " + cond(1)); b.append("\n      /\\ f' = " + fun(1 + r.nextInt(2)) + "\n      /\\ g' = " + (r.nextBoolean() ? "g" : fun(1)) + "\n      /\\ s' = " + pick("s", "s \\cup {p}", "s \\ {p}", "{x \\in Dom : f[x] = 1}", "{" + arg(false) + "}") + "\n      /\\ " + pick("p' \\in Dom", "p' = p", "p' = " + arg(false), "p' \\in s \\cup {p}") + "\n      /\\ fs' = " + pick("fs", "fs", "{f}", "{f, g}") + "\n"); }
      b.append("Next == "); for (int i = 0; i < acts; i++) b.append(i > 0 ? " \\/ " : "").append("A" + i); b.append("\nInv0 == " + (r.nextInt(3) > 0 ? "n < 3 \\/ " : "") + cond(1) + "\nInv1 == n >= 0 \\/ " + cond(1) + "\nCon == " + (r.nextInt(3) == 0 ? "n < 3 \\/ " + cond(1) : "TRUE") + "\n====\n");
      Files.writeString(d.resolve("Mx" + k + ".tla"), b); Files.writeString(d.resolve("Mx" + k + ".cfg"), "CONSTANTS m1 = m1 m2 = m2 m3 = m3 m4 = m4\nINIT Init\nNEXT Next\nINVARIANT Inv0 Inv1\nCONSTRAINT Con\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
