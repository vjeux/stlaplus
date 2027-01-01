import java.nio.file.*; import java.util.*;
/**
 * Clashes DIR SEED COUNT [more]: random specifications of three modules that extend each other, full of records whose fields have the names of definitions, constants and variables. SANY's linter warns about some of these: whether it does depends on all other records with the same fields, in any
 * order, in this module and in those that it extends, and on whether one of them is built from a declaration.
 * With `more`, some names only stand where an expression has other parts than arguments: bounds, LETs, EXCEPTs.
 */
public class Clashes {
  static Random r; static int p(int n) { return r.nextInt(n); } static String of(String... l) { return l[p(l.length)]; }
  static final String[] NAMES = {"a", "b", "c", "d", "e", "f"}; static List<String> defs, decls; static int most; static boolean extra;
  static String value(int d, String param) {
    int k = p(param == null ? 8 : 10);
    if (k < 3) return "" + p(9);
    if (k == 3) return of("\"x\"", "TRUE", "{1, 2}", "<<1, 2>>");
    if (k == 4 && !defs.isEmpty()) return defs.get(p(defs.size()));
    if (k == 5 && !decls.isEmpty() && p(3) == 0) return decls.get(p(decls.size()));
    if (k == 6 && p(4) == 0) return of("Int", "BOOLEAN", "Nat");
    if (k == 7 && d > 0) return record(d - 1, param);
    if (k >= 8 && p(3) == 0) return param;
    // A name that only stands in the bound of a quantifier, in a LET, in front of its IN, or in an operator that is an argument.
    if (extra && p(3) == 0) {
      String x = !decls.isEmpty() && p(2) == 0 ? decls.get(p(decls.size())) : !defs.isEmpty() && p(3) == 0 ? defs.get(p(defs.size())) : param != null && p(2) == 0 ? param : of("3", "Nat", "{1}");
      switch (p(5)) {
        case 0: return "(CHOOSE q \\in {" + x + "} : TRUE)";
        case 1: return "(\\E q \\in {" + x + "}, t \\in {1, 2} : 1 = 2)";
        case 2: return "(LET u == " + x + " IN " + of("1", "u", "{u}") + ")";
        case 3: return "(LET u(v) == {" + x + "} w == 2 IN " + of("u(1)", "w") + ")";
        default: return "[1 EXCEPT ![" + x + "] = " + of("@", "2") + "]";
      }
    }
    return "(" + p(9) + " + " + p(9) + ")";
  }
  static String record(int d, String param) { int n = 1 + p(most); List<String> l = new ArrayList<>(List.of(NAMES)); Collections.shuffle(l, r); boolean set = p(5) == 0; StringBuilder b = new StringBuilder("["); for (int i = 0; i < n; i++) b.append(i > 0 ? ", " : "").append(l.get(i)).append(set ? " : " : " |-> ").append(set ? of("{1}", "Int", "{2, 3}", "BOOLEAN") : value(d, param)); return b.append("]").toString(); }
  public static void main(String[] a) throws Exception {
    Path dir = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003L + k * 7919L); most = 1 + p(4); extra = a.length > 3; defs = new ArrayList<>(); decls = new ArrayList<>(); String n = "Cl" + seed + "x" + k; List<String> free = new ArrayList<>(List.of(NAMES)); Collections.shuffle(free, r);
      for (int m = 0; m < 3; m++) {
        String name = m == 2 ? n : n + "m" + m; StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers" + (m > 0 ? ", " + n + "m" + (m - 1) : "") + "\n");
        for (int i = p(3); i > 0 && !free.isEmpty(); i--) { String x = free.remove(0); if (p(3) == 0) { s.append(of("CONSTANT ", "VARIABLE ")).append(x).append("\n"); decls.add(x); } else { s.append(x).append(" == ").append(p(4) == 0 && !decls.isEmpty() ? decls.get(p(decls.size())) : "" + p(9)).append("\n"); defs.add(x); } }
        for (int i = 2 + p(12); i > 0; i--) { String x = "R" + m + "_" + i; boolean q = p(3) == 0; s.append(x).append(q ? "(z)" : "").append(" == ").append(p(4) == 0 ? "LET y == " + record(1, q ? "z" : null) + " IN " : "").append(record(2, q ? "z" : null)).append("\n"); }
        Files.writeString(dir.resolve(name + ".tla"), s.append("====\n")); } }
    System.out.println(count + " specifications"); } }
