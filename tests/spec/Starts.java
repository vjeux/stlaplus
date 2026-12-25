import java.nio.file.*; import java.util.*;
/** Starts DIR SEED COUNT: random models with many initial states: sets of functions, records, tuples and subsets, filters, values that depend on other variables, conditions in between, several ways, the same state more than once, invariants and constraints that fail in some of them, and errors. */
public class Starts {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; }
  /** Sets, and a number for each of their members, which is `@` there. */
  static final String[][] SETS = {{"0..3", "@"}, {"{0, 2, 5}", "@"}, {"BOOLEAN", "(IF @ THEN 1 ELSE 0)"}, {"[1..3 -> 0..2]", "(@[1] + @[3])"}, {"[{\"a\", \"b\"} -> {1, 2, 3}]", "@.b"}, {"[a : 0..2, b : BOOLEAN]", "(IF @.b THEN @.a ELSE 0)"}, {"(0..2) \\X {\"u\", \"v\"}", "@[1]"}, {"SUBSET {1, 2, 3}", "Cardinality(@)"}, {"[1..2 -> SUBSET {0, 1}]", "Cardinality(@[2])"},
    {"{f \\in [1..3 -> 0..2] : f[1] <= f[2]}", "@[2]"}, {"{sb \\in SUBSET (0..3) : 1 \\notin sb}", "Cardinality(@)"}, {"{\"x\", \"y\", \"z\"}", "(IF @ = \"y\" THEN 2 ELSE 0)"}, {"Vals", "@[1]"}, {"Funs", "@[2]"}, {"[1..2 -> [a : 0..1, b : {\"p\", \"q\"}]]", "(@[1].a + @[2].a)"}, {"{<<>>, <<1>>, <<1, 2>>}", "Len(@)"}, {"1..2 \\cup {7}", "@"}, {"[P -> 0..1]", "@[p1]"}, {"P", "(IF @ = p1 THEN 1 ELSE 0)"}, {"[P -> SUBSET P]", "Cardinality(@[p2])"},
    {"{q \\in 0..5 : q % 2 = 1}", "@"}, {"UNION {{1, 2}, {5}}", "@"}, {"[b : 0..1, a : 0..1]", "(@.a + @.b)"}, {"{{1}, {2}, {1, 2}}", "Cardinality(@)"}, {"[1..3 -> {5, 6}]", "@[2]"}, {"{i * i : i \\in 0..3}", "@"}, {"{<<i, j>> \\in (0..2) \\X (0..2) : i < j}", "@[2]"}};
  static List<String> have, size;
  static String num() { return have.isEmpty() ? "1" : size.get(r.nextInt(have.size())); }
  static String cond(int d) {
    String x = num(), y = num();
    switch (r.nextInt(d <= 0 ? 6 : 12)) {
      case 0: return x + " <= " + r.nextInt(4); case 1: return x + " # " + y; case 2: return x + " + " + y + " < " + (2 + r.nextInt(5)); case 3: return "TRUE"; case 4: return x + " = " + y; case 5: return x + " % 2 = " + r.nextInt(2);
      case 6: return "(" + cond(d - 1) + " /\\ " + cond(d - 1) + ")"; case 7: return "(" + cond(d - 1) + " \\/ " + cond(d - 1) + ")"; case 8: return "(" + cond(d - 1) + " => " + cond(d - 1) + ")"; case 9: return "(\\E e \\in 0..2 : e = " + x + ")"; case 10: return "(\\A e \\in 1..2 : e + " + x + " > " + y + ")"; default: return "~(" + cond(d - 1) + ")";
    }
  }
  static String value(int[] k) { if (have.isEmpty() || r.nextInt(3) == 0) { String[][] c = {{"0", "@"}, {"<<1, 2>>", "@[1]"}, {"{}", "Cardinality(@)"}, {"\"s\"", "0"}, {"[a |-> 1]", "@.a"}, {"[i \\in 1..2 |-> i]", "@[1]"}}; int i = r.nextInt(c.length); m = c[i][1]; return c[i][0]; } String x = num(); String[][] c = {{x, "@"}, {"{" + x + "}", "Cardinality(@)"}, {"<<" + x + ", 0>>", "@[1]"}, {"[k |-> " + x + "]", "@.k"}, {x + " + 1", "@"}, {"IF " + x + " = 1 THEN 5 ELSE 6", "@"}, {"[i \\in 1..2 |-> " + x + "]", "@[2]"}, {"{" + x + ", " + num() + "}", "Cardinality(@)"}}; int i = r.nextInt(c.length); m = c[i][1]; return c[i][0]; }
  static String m;
  static void now(String x, String measure) { have.add(x); size.add(measure.replace("@", x)); }
  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[0]); Files.createDirectories(dir); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); r.nextInt(); String mod = "I" + seed + "_" + k; int n = 2 + r.nextInt(3); String[] v = {"x", "y", "z", "w"}; List<String> vars = new ArrayList<>(Arrays.asList(v).subList(0, n)); Collections.shuffle(vars, r); have = new ArrayList<>(); size = new ArrayList<>();
      StringBuilder b = new StringBuilder("---- MODULE " + mod + " ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANTS P, p1, p2\nVARIABLES " + String.join(", ", Arrays.asList(v).subList(0, n)) + "\nVals == {<<1, 2>>, <<3, 4>>, <<5, 6>>}\nFuns == [1..2 -> 0..3]\n");
      List<String> c = new ArrayList<>();
      for (String x : vars) {
        while (r.nextInt(5) == 0) c.add(cond(1)); String[] s = SETS[r.nextInt(SETS.length)];
        if (r.nextInt(4) == 0 && !have.isEmpty()) { String e = value(null); c.add(x + " = " + e); now(x, m); }
        else if (r.nextInt(8) == 0) { c.add("(" + x + " \\in " + s[0] + " \\/ " + x + " \\in " + s[0] + ")"); now(x, s[1]); }
        else { c.add(x + " \\in " + s[0]); now(x, s[1]); }
        while (r.nextInt(3) == 0) c.add(cond(2));
      }
      if (r.nextInt(8) == 0) c.add("(" + num() + " = 2 => <<1>>[" + num() + "] = 1)");
      String all = String.join("\n  /\\ ", c); b.append("Init ==\n").append(r.nextInt(7) == 0 ? "  \\/ (" + all.replace("\n", " ") + ")\n  \\/ (" + all.replace("\n", " ") + ")\n" : "  /\\ " + all + "\n");
      b.append("vars == <<").append(String.join(", ", Arrays.asList(v).subList(0, n))).append(">>\nNext == ").append(r.nextInt(3) == 0 ? "UNCHANGED vars\n" : "FALSE /\\ UNCHANGED vars\n");
      StringBuilder g = new StringBuilder("CONSTANTS P = {p1, p2}\np1 = p1\np2 = p2\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
      if (r.nextInt(2) == 0) { b.append("Inv == ").append(r.nextInt(3) == 0 ? cond(2) : "(" + cond(1) + ") \\/ TRUE").append("\n"); g.append("INVARIANT Inv\n"); }
      if (r.nextInt(4) == 0) { b.append("Con == ").append(cond(1)).append("\n"); g.append("CONSTRAINT Con\n"); }
      Files.writeString(dir.resolve(mod + ".tla"), b + "====\n"); Files.writeString(dir.resolve(mod + ".cfg"), g.toString());
    }
  }
}
