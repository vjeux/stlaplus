import java.nio.file.*;
import java.util.*;

/**
 * Counts DIR SEED COUNT: actions with conditions that TLC comes through in several ways: \/, IF, CASE, =>, \E, \A, LET, operators with arguments, and all of these inside of each other. Each way does the rest of the action once more, so the number of generated states tells how many there were. Some conditions
 * fail in some states, some stand behind a variable that has its next value already, and some look at it. Run them with `-Dstla.compile.way=1` and `=2`, too: small specifications never come to these ways to write code by themselves.
 */
public class Counts {
  final Random r; Counts(Random r) { this.r = r; } int i(int n) { return r.nextInt(n); } boolean p(int x) { return i(100) < x; } String of(String... l) { return l[i(l.length)]; }
  /** Names that are bound, and whether something may look at the next state; how likely something fails. */
  final List<String> names = new ArrayList<>(); boolean primes; int bad, ops; final StringBuilder defs = new StringBuilder(); int fresh;
  String num(int d) {
    if (!names.isEmpty() && p(35)) return of(names.toArray(new String[0])); if (p(bad)) return of("(IF n = 7 THEN Head(<<>>) ELSE 1)", "(CHOOSE z0 \\in {1, 2} : z0 > n)", "<<1, 2>>[n]", "(IF a = 2 THEN \"q\" ELSE 1)"); if (primes && p(20)) return "n'";
    return d > 0 && p(20) ? "(" + num(d - 1) + of(" + ", " - ", " * ") + num(d - 1) + ")" : of("n", "a", "b", "0", "1", "2", "(n % 3)", "((a + b) % 2)", "Cardinality(s)");
  }
  String set() { return of("{0, 1}", "{0, 1, 2}", "s", "1..2", "0..a", "{a, b}", "(s \\cup {1})", "{x9 \\in 0..2 : x9 # a}", "{}", "SUBSET {1}").replace("SUBSET {1}", p(50) ? "s" : "{a}"); }
  String atom() { return "(" + (p(8) ? of("TRUE", "FALSE") : p(70) ? num(1) + of(" = ", " # ", " > ", " < ", " >= ", " \\leq ") + num(1) : p(60) ? num(0) + of(" \\in ", " \\notin ") + set() : "(" + num(0) + " = 1) = (" + num(0) + " > 0)") + ")"; }
  String under(String name, java.util.function.Supplier<String> s) { names.add(name); try { return s.get(); } finally { names.remove(names.size() - 1); } }
  String cond(int d) {
    if (d <= 0 || p(12)) return atom(); String x;
    switch (i(13)) {
      case 0: case 1: case 2: { int k = 2 + i(2); StringBuilder b = new StringBuilder("("); for (int j = 0; j < k; j++) b.append(j > 0 ? " \\/ " : "").append(cond(d - 1)); return b.append(")").toString(); }
      case 3: case 4: return "(" + cond(d - 1) + " /\\ " + cond(d - 1) + ")";
      case 5: return "(IF " + cond(d - 1) + " THEN " + cond(d - 1) + " ELSE " + cond(d - 1) + ")";
      case 6: return "(CASE " + cond(d - 2) + " -> " + cond(d - 1) + " [] " + cond(d - 2) + " -> " + cond(d - 1) + (p(85) ? " [] OTHER -> " + cond(d - 1) : "") + ")";
      case 7: return "(" + cond(d - 1) + " => " + cond(d - 1) + ")";
      case 8: x = "x" + fresh++; return "(\\E " + x + " \\in " + set() + " : " + under(x, () -> cond(d - 1)) + ")";
      case 9: x = "x" + fresh++; return "(\\A " + x + " \\in " + set() + " : " + under(x, () -> cond(d - 1)) + ")";
      case 10: x = "y" + fresh++; { String v = num(1); return "(LET " + x + " == " + v + " IN " + under(x, () -> cond(d - 1)) + ")"; }
      case 11: { String f = "P" + ops++, q = "q" + fresh++; List<String> had = new ArrayList<>(names); boolean pr = primes; names.clear(); primes = false; names.add(q); String body = cond(d - 1); names.clear(); names.addAll(had); primes = pr; defs.append(f).append("(").append(q).append(") == ").append(body).append("\n"); return f + "(" + num(1) + ")"; }
      default: return "~" + cond(d - 1);
    }
  }
  /** Several of them, as a list or in one line. */
  String[] model(String name) {
    bad = p(30) ? 4 : 0; int acts = 1 + i(3); StringBuilder all = new StringBuilder(), next = new StringBuilder(); int end = 5 + i(7);
    for (int k = 0; k < acts; k++) {
      boolean arg = p(40); List<String> l = new ArrayList<>(), set = new ArrayList<>(List.of("n' = n + 1", of("a' = (a + 1) % 3", "a' = a", "a' \\in {0, 1}", "a' = (IF " + "n > 3" + " THEN 1 ELSE a)"), of("b' = b", "b' = a", "b' \\in {1, 2}"), of("s' = s", "s' = {a}", "s' = s \\cup {b}", "s' \\in {{0}, {1, 2}}"))); Collections.shuffle(set, r); if (arg) names.add("i");
      l.add("n < " + end); int before = i(3); for (int j = 0; j < before; j++) l.add(cond(1 + i(3)));
      for (String x : set) { l.add(x); if (x.startsWith("n'")) primes = true; if (p(35)) l.add(cond(1 + i(3))); } primes = false; if (p(25)) l.add("UNCHANGED vz"); else l.add("vz' = vz"); if (p(30)) l.add(cond(2)); if (arg) names.clear();
      boolean list = p(50); all.append("A").append(k).append(arg ? "(i)" : "").append(" ==").append(list ? "\n" : " "); for (int j = 0; j < l.size(); j++) all.append(list ? "  /\\ " : j > 0 ? " /\\ " : "").append(l.get(j)).append(list ? "\n" : ""); all.append("\n");
      next.append(k > 0 ? " \\/ " : "").append(arg ? "(\\E i \\in " + of("{0, 1}", "0..2", "s", "{a, 1}") + " : A" + k + "(i))" : "A" + k);
    }
    String inv = p(30) ? "Inv == " + cond(2).replace("n'", "n") + " \\/ n < " + (end - 1) + "\n" : "";
    return new String[] {"---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets\nVARIABLES n, a, b, s, vz\nvars == <<n, a, b, s, vz>>\n" + defs + all + "Init == n = 0 /\\ a \\in {0, 1} /\\ b = 1 /\\ s \\in {{}, {1, 2}} /\\ vz = 0\nNext == " + next + "\n" + inv + "====\n", "CHECK_DEADLOCK FALSE\nINIT Init\nNEXT Next\n" + (inv.isEmpty() ? "" : "INVARIANT Inv\n")};
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) { String n = "Count" + seed + "x" + k; String[] m = new Counts(new Random(seed * 1000003L + k * 7919L)).model(n); Files.writeString(d.resolve(n + ".tla"), m[0]); Files.writeString(d.resolve(n + ".cfg"), m[1]); }
    System.out.println(count + " models");
  }
}
