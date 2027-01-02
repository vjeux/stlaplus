import java.nio.file.*; import java.util.*;
/**
 * Clauses DIR SEED COUNT: x' \in S or x \in S for a set of functions, records or tuples, and conditions on x behind it. Most of them are about one part of x, some about two or about x as a whole. The compiler tests each condition as soon as the parts that it reads are known, see `Compiler.pruned`,
 * and nobody may see that: the same next states in the same order, and the same first error. So in many models some condition fails for some of the members, often for one that another condition leaves out, and Assert or PrintT say which ones TLC came to. Invariants fail in some of them, so the order of the states
 * shows in the trace.
 * With a fourth argument, each condition is said once more through something that SANY has a node of its own for: a label, a LET with a value or an operator in it, a definition, one of an instance, IF, CASE, /\\ and \\/ as lists, or that the configuration puts in place. TLC looks through most of them for values of variables, and so does `Compiler.clause`.
 * With that, x' can also have its value already, or get it in one of the conditions, and another variable gets its value behind them.
 */
public class Clauses {
  static Random r; static String of(String... l) { return l[r.nextInt(l.length)]; }
  /** What one part can be, and a number for each member, which is `@` there. */
  static final String[][] PARTS = {{"0..2", "@"}, {"0..3", "@"}, {"{0, 2, 5}", "@"}, {"BOOLEAN", "(IF @ THEN 1 ELSE 0)"}, {"SUBSET {1, 2}", "Cardinality(@)"}, {"{\"u\", \"v\", \"w\"}", "(IF @ = \"v\" THEN 1 ELSE 0)"}, {"{<<>>, <<1>>, <<1, 2>>}", "Len(@)"}, {"UNION {[1..k -> {1, 2}] : k \\in 0..2}", "Len(@)"},
    {"UNION {[1..k -> {1, 2}] : k \\in 1..2}", "@[1]"}, {"[1..2 -> 0..1]", "@[2]"}, {"[a : 0..1, b : BOOLEAN]", "@.a"}, {"(0..1) \\X {3, 4}", "@[2]"}, {"((0..1) \\cup {4})", "@"}, {"{e \\in 0..5 : e % 2 = 1}", "@"}, {"{p1, p2}", "(IF @ = p1 THEN 1 ELSE 0)"}, {"Vals", "@"}, {"{n, n + 1}", "@"}};
  static String[] keys; static String[][] kinds; static String name; static boolean loud;
  /** A number that some part of the new value has. */
  static String part(int i) { return kinds[i][1].replace("@", keys[i].startsWith(".") ? name + keys[i] : name + "[" + keys[i] + "]"); }
  static String old(int i) { return kinds[i][1].replace("@", keys[i].startsWith(".") ? "x" + keys[i] : "x[" + keys[i] + "]"); }
  static String one(int i, int d) {
    String a = part(i);
    switch (r.nextInt(d > 0 ? 13 : 9)) {
      case 0: return a + " <= " + r.nextInt(3); case 1: return a + " # " + r.nextInt(3); case 2: return a + " % 2 = " + r.nextInt(2); case 3: return a + " >= " + old(i); case 4: return a + " = " + old(i); case 5: return a + " \\in {0, 1, " + r.nextInt(6) + "}"; case 6: return a + " + n > " + r.nextInt(4); case 7: return a + " < 3";
      case 8: return "(" + a + " # " + r.nextInt(4) + " \\/ n # " + r.nextInt(3) + ")"; case 9: return "~(" + one(i, d - 1) + ")"; case 10: return "(" + one(i, d - 1) + " \\/ " + one(i, d - 1) + ")"; case 11: return "(" + one(i, d - 1) + " => " + one(i, d - 1) + ")"; default: return "(" + one(i, d - 1) + " /\\ " + one(i, d - 1) + ")";
    }
  }
  /** One that fails for some members: TLC ends there, if it gets that far. */
  static String fails(int i) { return fails(part(i)); }
  static String fails(String a) { return of("<<1, 1, 1>>[" + a + "] = 1", "Assert(" + a + " # " + r.nextInt(3) + ", \"no \" \\o ToString(" + a + "))", "(" + a + " = " + r.nextInt(3) + " => \"a\" = " + a + ")", "(CHOOSE q \\in {1, 2} : q = " + a + ") = " + a, "10 \\div " + a + " > 1", "Head(<<" + a + ">>) = " + a + " /\\ Tail(SubSeq(<<1, 2>>, 1, " + a + ")) # <<9>>"); }
  static boolean wrapped; static int number; static final List<String> DEFS = new ArrayList<>(), TEXTS = new ArrayList<>(), CFG = new ArrayList<>();
  /** The same condition through something in between. `bound`: names of the place where it stands. */
  static String wrap(String c, String... bound) {
    if (!wrapped) return c; int k = ++number; String ps = bound.length == 0 ? "" : "(" + String.join(", ", bound) + ")"; 
    switch (r.nextInt(17)) {
      case 0: return "(lab" + k + ps + ":: (" + c + "))"; case 1: return "(LET t" + k + " == (" + c + ") IN t" + k + ")"; case 2: return "(LET t" + k + "(a_) == (" + c + ") IN t" + k + "(0))"; case 3: return "(LET t" + k + " == 0 IN (" + c + "))";
      case 4: DEFS.add("D" + k + ps + " == " + c); return "D" + k + ps; case 5: DEFS.add("D" + k + ps + " == TRUE /\\ (" + c + ")"); return "D" + k + ps; case 6: DEFS.add("D" + k + "(a_" + (bound.length == 0 ? "" : ", " + String.join(", ", bound)) + ") == a_ = 0 /\\ (" + c + ")"); return "D" + k + "(0" + (bound.length == 0 ? "" : ", " + String.join(", ", bound)) + ")";
      case 7: return "(IF n >= 0 THEN " + c + " ELSE FALSE)"; case 8: return "(IF n < 0 THEN FALSE ELSE " + c + ")"; case 9: return "(CASE n < 0 -> FALSE [] OTHER -> " + c + ")"; case 10: return "(/\\ n >= 0 /\\ (" + c + "))"; case 11: return "(n >= 0 => " + c + ")"; case 12: return "(n >= 0 /\\ (" + c + ") /\\ TRUE)";
      case 13: if (bound.length > 0) return c; DEFS.add("D" + k + " == FALSE"); DEFS.add("E" + k + " == " + c); CFG.add("CONSTANT D" + k + " <- E" + k + "\n"); return "D" + k;
      case 14: case 15: TEXTS.add("D" + k + ps + " == " + c); return (r.nextBoolean() ? "I!" : "W(n)!") + "D" + k + ps; default: return c;
    }
  }
  static String cond(int bad, int n) { return wrap(cond1(bad, n)); }
  static String cond1(int bad, int n) {
    int i = r.nextInt(n), j = r.nextInt(n); if (r.nextInt(100) < bad) return fails(i); if (loud && r.nextInt(5) == 0) return "PrintT(<<\"p\", " + part(i) + ">>)";
    switch (r.nextInt(19)) {
      case 16: return part(i) + " > 9"; case 17: return "(" + part(i) + " <= " + (1 + r.nextInt(3)) + " \\/ " + part(j) + " # " + r.nextInt(3) + ")"; case 18: return "(" + one(i, 1) + " \\/ n >= 0)";
      case 0: return part(i) + " <= " + part(j); case 1: return part(i) + " + " + part(j) + " < " + (2 + r.nextInt(4)); case 2: return name + " # x"; case 3: return "Ok(" + name + ", x)"; case 4: return "n < " + (1 + r.nextInt(4)); case 5: return "(LET q == " + part(i) + " IN q # " + r.nextInt(3) + ")"; case 6: return "(\\E e \\in 0..2 : e = " + part(i) + ")"; case 7: return "Two(" + part(i) + ", " + part(j) + ")";
      default: return one(i, 2);
    }
  }
  static String model(String m, long seed) {
    r = new Random(seed * 7919 + 5); r.nextInt(); loud = r.nextInt(6) == 0; DEFS.clear(); TEXTS.clear(); CFG.clear(); number = 0; int n = 2 + r.nextInt(3), shape = r.nextInt(5); boolean init = r.nextInt(3) == 0; name = init ? "x" : "x'"; String[] one = PARTS[r.nextInt(PARTS.length)]; kinds = new String[n][]; keys = new String[n]; String set, first, dom = null;
    if (init) while (one[0].contains("n")) one = PARTS[r.nextInt(PARTS.length)];
    if (shape == 0) { StringBuilder b = new StringBuilder("["); for (int i = 0; i < n; i++) { do kinds[i] = PARTS[r.nextInt(PARTS.length)]; while (init && kinds[i][0].contains("n")); keys[i] = "." + "dbca".charAt(i); b.append(i > 0 ? ", " : "").append("dbca".charAt(i)).append(" : ").append(kinds[i][0]); } set = b + "]"; }
    else if (shape == 1) { StringBuilder b = new StringBuilder("("); for (int i = 0; i < n; i++) { do kinds[i] = PARTS[r.nextInt(PARTS.length)]; while (init && kinds[i][0].contains("n")); keys[i] = "" + (i + 1); b.append(i > 0 ? " \\X " : "").append(kinds[i][0]); } set = b + ")"; }
    else { Arrays.fill(kinds, one); dom = shape == 2 ? "1.." + n : shape == 3 ? "0.." + (n - 1) : n == 2 ? "{\"k\", \"l\"}" : n == 3 ? "{\"k\", \"l\", \"m\"}" : "{\"k\", \"l\", \"m\", \"o\"}"; for (int i = 0; i < n; i++) keys[i] = shape == 2 ? "" + (i + 1) : shape == 3 ? "" + i : "\"" + "klmo".charAt(i) + "\""; set = "[" + dom + " -> " + one[0] + "]"; }
    int bad = r.nextInt(2) == 0 ? 25 : 0, k = 1 + r.nextInt(5); List<String> c = new ArrayList<>(); for (int i = 0; i < k; i++) c.add(cond(bad, n));
    if (dom != null && r.nextInt(2) == 0) { int i = r.nextInt(n); c.add(r.nextInt(c.size() + 1), "\\A j \\in " + dom + (r.nextInt(3) > 0 ? " \\ {" + keys[i] + "}" : "") + " : " + (bad > 0 && r.nextInt(4) > 0 ? "(" + kinds[0][1].replace("@", name + "[j]") + of(" # ", " < ") + (1 + r.nextInt(3)) + of(" /\\ ", " \\/ ", " => ") + fails(kinds[0][1].replace("@", name + "[j]")) + ")" : r.nextInt(3) == 0 ? kinds[0][1].replace("@", name + "[j]") + " <= " + (1 + r.nextInt(3)) : init ? name + "[j] = " + name + "[" + keys[i] + "]" : "x'[j] = x[j]")); if (wrapped) { int at = -1; for (int z = 0; z < c.size(); z++) if (c.get(z).startsWith("\\A j ")) at = z; String q = c.get(at); int v = q.indexOf(" : "); c.set(at, r.nextBoolean() ? q.substring(0, v + 3) + wrap(q.substring(v + 3), "j") : wrap(q)); } }
    if (bad > 0 && r.nextInt(4) == 0) { int i = r.nextInt(n); for (int j = r.nextInt(3); j >= 0; j--) c.add(0, r.nextInt(3) == 0 ? fails(i) : "(" + one(i, 0) + " => " + fails(i) + ")"); c.add(0, one(i, 0)); }
    if (r.nextInt(4) == 0) c.set(0, "\\E z \\in 0..1 : /\\ z <= n /\\ " + c.get(0).replaceAll("^\\(lab(\\d+)::", "(lab$1(z)::") + " /\\ z + " + part(r.nextInt(n)) + " < 4");
    first = c.isEmpty() ? "TRUE" : String.join("\n  /\\ ", c); String all = "Cardinality({" + part(0).replace("x'", "x") + "})"; if (wrapped && !init && r.nextInt(4) == 0) c.add(r.nextInt(c.size() + 1), of("x' = x'", "x' \\in {x, x'}", "x' \\in S", "{x'} \\subseteq S", "x' = [x' EXCEPT ![" + (keys[0].startsWith(".") ? "\"" + keys[0].substring(1) + "\"" : keys[0]) + "] = @]")); first = c.isEmpty() ? "TRUE" : String.join("\n  /\\ ", c); StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS p1, p2\nVARIABLES x, n\nVals == {1, 2, 4}\n");
    b.append("S == ").append(set.contains("n") ? set.replace("{n, n + 1}", "{1, 2}") : set).append("\nTwo(a, b) == a <= b /\\ a + b < 5\nOk(a, b) == ").append(shape == 0 ? "a" + keys[0] + " = a" + keys[0] : "a[" + keys[0] + "] = a[" + keys[0] + "]").append("\n");
    if (!TEXTS.isEmpty()) b.append("I == INSTANCE " + m + "a\nW(k_) == INSTANCE " + m + "a WITH n <- k_\n"); for (String q : DEFS) b.append(q).append("\n"); String by = !set.contains("n, n") && r.nextInt(3) == 0 ? "S" : set, more = r.nextInt(3) == 0 ? "Pick == " + (init ? "x \\in " + by : "x' \\in " + by) + "\n" : null; b.append(more == null ? "" : more); String in = more == null ? name + " \\in " + by : "Pick"; boolean late = r.nextInt(3) == 0;
    if (init) b.append("Init == /\\ ").append(late ? in + "\n  /\\ " + first.replaceAll("\\bn\\b", "1") + "\n  /\\ n = 0" : "n = 0\n  /\\ " + in + "\n  /\\ " + first).append("\nNext == n < 2 /\\ n' = n + 1 /\\ x' = x\n");
    else b.append("Init == n = 0 /\\ x = CHOOSE y \\in S : ").append(r.nextBoolean() ? "TRUE" : "y = y").append("\nNext == /\\ n < ").append(1 + r.nextInt(3)).append("\n  /\\ ").append(late ? in + "\n  /\\ " + first + "\n  /\\ n' = n + 1" : "n' = n + 1\n  /\\ " + in + "\n  /\\ " + first).append("\n");
    String w = of("x = x", "x = x", "n < 2 \\/ " + part(r.nextInt(n)).replace("x'", "x") + " # " + r.nextInt(3), "n = 0 \\/ " + part(r.nextInt(n)).replace("x'", "x") + " < " + (1 + r.nextInt(2)), all + " = 1"); b.append("Inv == ").append(w).append("\n====\n"); return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); wrapped = a.length > 3;
    for (int i = 0; i < n; i++) { String m = (wrapped ? "Cw" : "Cl") + seed + "_" + i, text = model(m, seed * 1000003 + i); Files.writeString(d.resolve(m + ".tla"), text); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\nCONSTANTS p1 = p1 p2 = p2\n" + String.join("", CFG));
      if (!TEXTS.isEmpty()) { String base = text.substring(text.indexOf("EXTENDS"), text.indexOf("\nI == INSTANCE") + 1); Files.writeString(d.resolve(m + "a.tla"), "---- MODULE " + m + "a ----\n" + base + String.join("\n", TEXTS) + "\n====\n"); } }
  }
}
