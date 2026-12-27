import java.nio.file.*; import java.util.*;
/**
 * Typed DIR SEED MODELS: model values of up to three types (`A_1`), some without a type, and beside them numbers, strings, tuples and sets: compared, in sets, as arguments and values of functions, in records, with EXCEPT, CHOOSE, quantifiers, filters,
 * UNION, SUBSET, sets of functions and SYMMETRY. Most of them stay among values that TLC can compare; some mix two types somewhere, so that TLC fails, late in the search or only in one way.
 */
public class Typed {
  static Random r; static List<String> good, bad, all = List.of("n1", "n2", "A_1", "A_2"); static int names;
  static String p(String... l) { return l[r.nextInt(l.length)]; }
  static String any(List<String> l) { return l.get(r.nextInt(l.size())); }
  static boolean one(int n) { return r.nextInt(n) == 0; }
  /** A value: mostly one that fits. */
  static String val(int wild) { return wild > 0 && one(wild) && !bad.isEmpty() ? any(bad) : switch (r.nextInt(7)) { case 0 -> "x"; case 1 -> "y"; case 2 -> "f[" + arg(0) + "]"; case 3 -> "g.a"; default -> any(good); }; }
  static String arg(int wild) { return wild > 0 && one(wild) && !bad.isEmpty() ? any(bad) : one(3) ? "x" : any(good); }
  static String set(int d, int wild) {
    if (d == 0 && one(9)) return "{" + val(0) + ", " + any(good) + ", " + val(wild) + ", " + any(all) + "}"; if (d == 0) return p("s", "s", "g.b", "Dom", "{" + val(wild) + "}", "{" + val(0) + ", " + val(wild) + "}", "{}"); String a = set(d - 1, 0), b = set(d - 1, wild), v = "v" + names++;
    return switch (r.nextInt(8)) { case 0, 1 -> "(" + a + " \\cup " + b + ")"; case 2 -> "(" + a + " \\ " + b + ")"; case 3 -> "(" + a + " \\cap " + b + ")"; case 4 -> "{" + v + " \\in " + a + " : " + v + p(" # ", " = ") + val(wild) + "}"; case 5 -> "{f[" + v + "] : " + v + " \\in Dom}"; case 6 -> "(UNION {" + a + ", " + b + "})"; default -> "(IF n % 2 = 0 THEN " + a + " ELSE " + b + ")"; };
  }
  static String fun(int d) {
    if (d == 0) return "f"; String v = "w" + names++;
    return switch (r.nextInt(6)) { case 0, 1 -> "[" + fun(d - 1) + " EXCEPT ![" + arg(12) + "] = " + p(val(9), "@") + "]"; case 2 -> "[" + v + " \\in Dom |-> " + p(val(9), "f[" + v + "]", "IF " + v + " = x THEN " + val(0) + " ELSE f[" + v + "]") + "]"; case 3 -> "(" + arg(12) + " :> " + val(0) + " @@ f)"; case 4 -> "[" + v + " \\in " + set(0, 15) + " \\cap Dom |-> x] @@ f"; default -> "f"; };
  }
  static String cond(int d, int wild) {
    String v = "q" + names++, a = set(1, 0), b = set(0, wild);
    return switch (r.nextInt(d == 0 ? 13 : 17)) {
      case 12 -> p("Nat", "STRING", "s", "{" + val(0) + "}", "f", "<<" + val(0) + ">>") + p(" \\in ", " = ", " # ") + p("{" + val(0) + ", " + val(wild) + "}", val(wild), "g.b");
      case 0 -> val(0) + p(" = ", " # ") + val(wild); case 1, 2 -> val(wild) + p(" \\in ", " \\notin ") + set(1, wild); case 3 -> a + p(" = ", " # ", " \\subseteq ") + b; case 4 -> "(\\E " + v + " \\in " + a + " : " + v + " = " + val(wild) + ")"; case 5 -> "(\\A " + v + " \\in " + a + " : " + v + " # " + val(wild) + " \\/ n > 1)";
      case 6 -> "Cardinality(" + set(1, wild) + ")" + p(" < ", " > ") + r.nextInt(4); case 7 -> "f" + p(" = ", " # ") + fun(1); case 8 -> "g" + p(" = ", " # ") + "[a |-> " + val(wild) + ", b |-> " + set(0, 0) + "]"; case 9 -> "f \\in [Dom -> " + set(0, wild) + "]"; case 10 -> "<<" + val(0) + ", n>>" + p(" = ", " # ") + "<<" + val(wild) + ", 1>>"; case 11 -> val(wild) + p(" \\in ", " \\notin ") + p("DOMAIN f", "{" + any(good) + "} \\cup s", "SUBSET s", "0..2", "Nat", "STRING", "[a : s, b : {s}]");
      case 13 -> "(" + cond(0, wild) + " /\\ " + cond(0, wild) + ")"; case 14 -> "(" + cond(0, 0) + " \\/ " + cond(0, wild) + ")"; case 15 -> "(n = 1 => " + cond(0, wild) + ")"; default -> "~" + cond(0, wild); };
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int k = 0; k < Integer.parseInt(a[2]); k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); names = 0; int types = r.nextInt(4); List<String> all = new ArrayList<>(List.of("n1", "n2")); for (int t = 0; t < 3; t++) for (int i = 1; i <= 2; i++) all.add((char) ('A' + t) + "_" + i);
      good = new ArrayList<>(); bad = new ArrayList<>(); if (types > 0) { good.add("A_1"); good.add("A_2"); } if (types == 0 || one(2)) good.add("n1"); if (types == 0 || one(4)) good.add("n2"); boolean mixed = types == 0 && one(2); if (mixed) good.add(p("1", "\"a\"", "<<1, 2>>", "{1}"));
      if (types > 1) bad.add("B_1"); if (types > 2) { bad.add("C_1"); bad.add("B_2"); } if (types > 0 && one(2)) bad.add(p("1", "\"a\"", "<<A_1, 1>>", "{A_1}")); if (types == 0 && one(3)) bad.add("A_1"); if (types > 0 && one(3)) bad.clear(); int wild = bad.isEmpty() ? 0 : p("", "", "x").isEmpty() ? 6 : 3; boolean sym = types > 0 && one(3) && !good.contains("n1");
      StringBuilder b = new StringBuilder("---- MODULE Ty" + k + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS " + String.join(", ", all) + "\nVARIABLES n, x, y, s, f, g\nDom == {" + String.join(", ", good) + "}\n");
      b.append("Init == /\\ n = 0 /\\ x \\in Dom /\\ y = " + any(good) + " /\\ s \\in {{}, {" + any(good) + "}} /\\ f = [i \\in Dom |-> " + p("i", any(good)) + "] /\\ g = [a |-> " + any(good) + ", b |-> Dom]\n"); int acts = 2 + r.nextInt(3);
      for (int i = 0; i < acts; i++) { boolean late = i == acts - 1; int w = late ? wild : 0; b.append("A" + i + " == /\\ " + (late ? p("n = 3", "n \\in 3..4", "n > 2 /\\ n < 6") : "n < 6") + " /\\ n' = n + 1").append(one(3) ? "" : "\n      /\\ " + cond(1, w)); b.append("\n      /\\ x' " + (one(3) ? "\\in " + set(1, w) : "= " + p(val(w), "x", "CHOOSE z \\in Dom : z # " + val(w))) + "\n      /\\ y' = " + p("y", val(0), "x") + "\n      /\\ s' = " + p("s", set(1, w), set(2, w)) + "\n      /\\ f' = " + p("f", fun(1), fun(2)) + "\n      /\\ g' = " + p("g", "[g EXCEPT !.a = " + val(w) + "]", "[g EXCEPT !.b = " + set(1, w) + "]", "[a |-> " + val(0) + ", b |-> " + set(0, w) + "]") + "\n"); }
      b.append("Next == "); for (int i = 0; i < acts; i++) b.append(i > 0 ? " \\/ " : "").append("A" + i); b.append("\nInv0 == " + "n < " + (3 + r.nextInt(3)) + " \\/ " + cond(1, wild) + "\nInv1 == n >= 0 \\/ " + cond(1, wild) + "\nCon == " + (one(3) ? "n < 4 \\/ " + cond(1, wild) : "TRUE") + "\nPerms == Permutations({A_1, A_2})\nLook == <<n, x, s, f>>\n====\n");
      StringBuilder c = new StringBuilder("CONSTANTS\n"); for (String v : all) c.append(" " + v + " = " + v + "\n"); c.append("INIT Init\nNEXT Next\nINVARIANT Inv0 Inv1\nCONSTRAINT Con\nCHECK_DEADLOCK FALSE\n" + (sym ? "SYMMETRY Perms\n" : one(8) ? "VIEW Look\n" : "")); Files.writeString(d.resolve("Ty" + k + ".tla"), b); Files.writeString(d.resolve("Ty" + k + ".cfg"), c);
    }
  }
}
