import java.nio.file.*;
import java.util.*;

/**
 * Circles DIR SEED COUNT: random specifications whose definitions use each other in circles, for `LevelsT`: which level each one has at most. Each has four modules: the first one extends the second, both get an instance of the third with something in place of its names, and one of the fourth without. In each module
 * some definitions are declared RECURSIVE, all together, and use any of the others, also through a LET, a LAMBDA, a label, a bound, an argument or a name of an operator. The variables, primes, ENABLED, and the operators in Java stand in few of them, so most get their level from far away.
 */
public class Circles {
  final Random r; final boolean loud; final List<String> all = new ArrayList<>(); String[] vars; int lets; Circles(long s) { r = new Random(s); loud = p(10); }
  int i(int n) { return r.nextInt(n); } boolean p(int x) { return i(100) < x; } String of(String... l) { return l[i(l.length)]; }
  /** Definitions have a name and a kind: 0 no argument, 1 one, 2 two, 3 one operator. */
  record Def(String name, int kind) { }
  String call(Def d, List<Def> l, List<String> names, int deep) {
    return d.name + switch (d.kind) { case 0 -> ""; case 1 -> "(" + e(l, names, deep - 1) + ")"; case 2 -> "(" + e(l, names, deep - 1) + ", " + e(l, names, deep - 1) + ")"; default -> "(" + op(l, names, deep) + ")"; };
  }
  String op(List<Def> l, List<String> names, int deep) { List<Def> o = l.stream().filter(d -> d.kind == 1).toList(); if (!o.isEmpty() && p(60)) return o.get(i(o.size())).name; String n = "o" + lets++; List<String> m = new ArrayList<>(names); m.add(n); return "LAMBDA " + n + " : " + e(l, m, deep - 1); }
  String e(List<Def> l, List<String> names, int deep) {
    if (deep <= 0 || p(25)) return p(3) ? leaf() : p(50) && !names.isEmpty() ? names.get(i(names.size())) : "" + i(3);
    if (!l.isEmpty() && p(45)) return call(l.get(i(l.size())), l, names, deep);
    switch (i(12)) {
      case 0: return "(" + e(l, names, deep - 1) + " + " + e(l, names, deep - 1) + ")"; case 1: return "(IF " + b(l, names, deep - 1) + " THEN " + e(l, names, deep - 1) + " ELSE " + e(l, names, deep - 1) + ")";
      case 2: { String n = "z" + lets++; List<String> m = new ArrayList<>(names); m.add(n); return "Cardinality({" + n + " \\in {" + e(l, names, deep - 1) + "} : " + b(l, m, deep - 1) + "})"; }
      case 3: return "[a |-> " + e(l, names, deep - 1) + "].a"; case 4: { String n = "z" + lets++; List<String> m = new ArrayList<>(names); m.add(n); return "(CHOOSE " + n + " \\in {" + e(l, names, deep - 1) + "} : " + b(l, m, deep - 1) + ")"; }
      case 5: case 6: case 7: return let(l, names, deep); case 8: return "<<" + e(l, names, deep - 1) + ">>[1]"; case 9: { String n = "z" + lets++; List<String> m = new ArrayList<>(names); m.add(n); return "[" + n + " \\in {1} |-> " + e(l, m, deep - 1) + "][1]"; }
      case 10: return names.stream().anyMatch(n -> n.startsWith("z")) ? "" + i(3) : "(L" + lets++ + " :: " + e(l, names, deep - 1) + ")"; default: return names.isEmpty() ? "1" : names.get(i(names.size()));
    }
  }
  String b(List<Def> l, List<String> names, int deep) { return p(3) ? "ENABLED (" + e(l, names, deep) + " = 1)" : "(" + e(l, names, deep) + of(" = ", " < ", " # ") + e(l, names, deep) + ")"; }
  String leaf() { int k = i(10); return k < 4 ? vars[i(vars.length)] : k < 7 ? vars[i(vars.length)] + "'" : k == 7 ? "RandomElement({1})" : k == 8 ? "TLCGet(\"level\")" : "(IF ENABLED (" + vars[0] + "' = 1) THEN 1 ELSE 2)"; }
  /** One to three definitions, some of them RECURSIVE, that see those before them. */
  String let(List<Def> l, List<String> names, int deep) {
    int n = 1 + i(3); List<Def> mine = new ArrayList<>(); boolean round = p(50); StringBuilder s = new StringBuilder("(LET "); for (int k = 0; k < n; k++) mine.add(new Def("q" + lets++, p(40) && !round ? 0 : 1));
    if (round) for (Def d : mine) s.append("RECURSIVE ").append(d.name).append("(_) "); List<Def> sees = new ArrayList<>(l); if (round) sees.addAll(mine);
    for (Def d : mine) { s.append(d.name).append(d.kind == 0 ? "" : "(u" + d.name + ")").append(" == ").append(e(sees, d.kind == 0 ? names : with(names, "u" + d.name), deep - 1)).append(' '); if (!round) sees.add(d); }
    return s.append("IN ").append(e(sees, names, deep - 1)).append(')').toString();
  }
  static List<String> with(List<String> l, String... n) { List<String> m = new ArrayList<>(l); m.addAll(List.of(n)); return m; }
  /** The definitions of a module. `sees`: what it can use from others. */
  List<Def> defs(StringBuilder s, String as, List<Def> sees, int n) {
    List<Def> mine = new ArrayList<>(), can = new ArrayList<>(sees); boolean[] round = new boolean[n]; for (int k = 0; k < n; k++) { mine.add(new Def(as + k, p(30) ? 0 : p(75) ? 1 : p(70) ? 2 : 3)); round[k] = mine.get(k).kind < 3 && p(70); }
    for (int k = 0; k < n; k++) if (round[k]) { s.append("RECURSIVE ").append(mine.get(k).name).append(new String[] {"", "(_)", "(_, _)"}[mine.get(k).kind]).append('\n'); can.add(mine.get(k)); }
    for (int k = 0; k < n; k++) {
      Def d = mine.get(k); s.append(d.name).append(new String[] {"", "(a)", "(a, b)", "(F(_))"}[d.kind]).append(" == ");
      List<Def> l = new ArrayList<>(can); if (d.kind == 3) l.add(new Def("F", 1)); s.append(e(l, d.kind == 1 ? List.of("a") : d.kind == 2 ? List.of("a", "b") : List.of(), 3)).append('\n'); if (!round[k]) can.add(d);
    }
    return mine;
  }
  void model(Path d, String n) throws Exception {
    vars = new String[] {"v", "w"}; StringBuilder in = new StringBuilder("---- MODULE " + n + "I ----\nEXTENDS Integers, FiniteSets, TLC\nCONSTANT k\nVARIABLES v, w\n"); String odd = p(50) ? "x" : "I"; List<Def> i1 = defs(in, "I", List.of(), 5);
    if (odd.equals("x")) { in.append("x(a) == a\nUsesX(a) == x(").append(p(50) ? "v'" : "a").append(")\n"); i1.add(new Def("UsesX", 1)); } Files.writeString(d.resolve(n + "I.tla"), in + "====\n");
    vars = new String[] {"0", "1"}; StringBuilder pl = new StringBuilder("---- MODULE " + n + "P ----\nEXTENDS Integers, FiniteSets, TLC\n"); List<Def> p1 = defs(pl, "P", List.of(), 4); Files.writeString(d.resolve(n + "P.tla"), pl.toString().replace("0'", "0").replace("1'", "1") + "====\n");
    vars = new String[] {"x", "y"}; StringBuilder ex = new StringBuilder("---- MODULE " + n + "E ----\nEXTENDS Integers, FiniteSets, TLC\nVARIABLES x, y\n"); List<Def> e1 = defs(ex, "E", List.of(), 7); Files.writeString(d.resolve(n + "E.tla"), ex + "====\n");
    StringBuilder s = new StringBuilder("---- MODULE " + n + " ----\nEXTENDS " + n + "E\n"); List<Def> l = new ArrayList<>(e1);
    s.append("J == INSTANCE ").append(n).append("I WITH v <- ").append(of("x", "y", "x + 1", "E0" + (e1.get(0).kind == 0 ? "" : ""), "3").replace("E0", e1.get(0).kind == 0 ? "E0" : "x")).append(", w <- ").append(of("y", "x", "2")).append(", k <- ").append(of("1", "2")).append('\n');
    s.append("H == INSTANCE ").append(n).append("P\n"); for (Def q : i1) if (q.kind != 3) l.add(new Def("J!" + q.name, q.kind)); for (Def q : p1) if (q.kind != 3) l.add(new Def("H!" + q.name, q.kind));
    List<Def> m = defs(s, "D", l, 12); l.addAll(m); for (int k = 0; k < 3; k++) s.append("T").append(k).append(" == ").append(p(50) ? of("[]", "<>") + "(x = 1)" : p(50) ? "[][" + e(l, List.of(), 2) + " = 1]_x" : b(l, List.of(), 2)).append('\n');
    s.append("THEOREM Th == ").append(b(l, List.of(), 3)).append("\nInit == x = 0 /\\ y = 0\nNext == x' = 1 - x /\\ y' = y\n====\n"); Files.writeString(d.resolve(n + ".tla"), s.toString()); Files.writeString(d.resolve(n + ".cfg"), "INIT Init\nNEXT Next\n");
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long s = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int k = 0; k < n; k++) new Circles(s * 1000003 + k * 7919L).model(d, "C" + s + "x" + k); }
}
