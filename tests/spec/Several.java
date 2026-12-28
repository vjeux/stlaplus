import java.nio.file.*; import java.util.*;
/**
 * Several DIR SEED COUNT: random actions inside of ENABLED, with conditions that have several ways through them: \/, IF, CASE, =>, \E, \A, names of a LET, operators, and all of these inside of each other. Some of them fail for some states, some print. For each of 384 states the next state says whether the
 * action is enabled there, and an invariant prints it: without that, a wrong answer gives as many states as a right one, and nobody notices. TLC takes the ways one after the other, and does what is left of the action behind each of them until one leads to a next state. Run them with `-Dstla.compile.way=1` and `=2` as well: only then what is left is written once.
 */
public class Several {
  /** Whether the model may have parts that fail, and whether it may print. */ static boolean fails, prints; static Random r; static int p(int n) { return r.nextInt(n); } static String of(String... l) { return l[p(l.length)]; } static int names;
  static final String[] SAFE = {"x = 1", "x # 2", "x > 1", "y = 0", "y < 2", "q = <<>>", "Len(q) > 1", "1 \\in s", "s = {}", "x \\in s", "x = y", "TRUE", "FALSE", "x + y = 3", "s \\subseteq {1}", "b[x]", "~b[y]"},
      RISK = {"f[x] = 1", "f[x + 1] > 1", "f[y] = x", "Head(q) = 1", "q[2] = y", "q[x] = 1", "(CHOOSE i \\in s : i > 1) = 2", "b[x + 2]", "(x = 3 /\\ x = \"a\")", "g[of1] = 1"}, NAMES = {"i > 0", "i = x", "i # y", "i < 2", "f[i + 1] = 2", "i \\in s", "f[i] = 1"};
  static String atom(List<String> in) { if (!in.isEmpty() && p(3) == 0) return in.get(p(in.size())).startsWith("e") ? NAMES[p(NAMES.length)].replaceAll("\\bi\\b", pick(in, "e")) : "v".equals("" + in.get(in.size() - 1).charAt(0)) ? of("(@ = 1)", "(@ > x)", "(@ \\in s)", "(@ + @ = 2)").replace("@", pick(in, "v")) : SAFE[p(SAFE.length)]; int k = p(40); return k < 2 && prints ? "PrintT(<<\"p\", x, y>>)" : k > 1 && k < 8 && fails ? RISK[p(RISK.length)].replace("of1", of("\"a\"", "\"b\"", "\"c\"")) : SAFE[p(SAFE.length)]; }
  static String pick(List<String> in, String c) { List<String> l = new ArrayList<>(); for (String s : in) if (s.startsWith(c)) l.add(s); return l.isEmpty() ? "x" : l.get(p(l.size())); }
  static List<String> with(List<String> in, String n) { List<String> l = new ArrayList<>(in); l.add(n); return l; }
  /** A condition without primes. */
  static String cond(int d, List<String> in) {
    if (d <= 0) return atom(in);
    switch (p(13)) {
      case 0: case 1: case 2: { int k = 2 + p(2); List<String> l = new ArrayList<>(); for (int i = 0; i < k; i++) l.add(cond(d - 1, in)); return "(" + String.join(" \\/ ", l) + ")"; }
      case 3: case 4: return "(" + cond(d - 1, in) + " /\\ " + cond(d - 1, in) + ")";
      case 5: return "(IF " + cond(d - 2, in) + " THEN " + cond(d - 1, in) + " ELSE " + cond(d - 1, in) + ")";
      case 6: return "(CASE " + cond(d - 2, in) + " -> " + cond(d - 1, in) + " [] " + cond(d - 2, in) + " -> " + cond(d - 1, in) + (!fails || p(3) > 0 ? " [] OTHER -> " + cond(d - 1, in) : "") + ")";
      case 7: return "(" + cond(d - 2, in) + " => " + cond(d - 1, in) + ")";
      case 8: { String e = "e" + names++; return "(\\E " + e + " \\in " + of("0..x", "s", "{x, y}", "1..Len(q)", "0..2") + " : " + cond(d - 1, with(in, e)) + ")"; }
      case 9: { String e = "e" + names++; return "(\\A " + e + " \\in " + of("0..x", "s", "{x, y}", "1..Len(q)", "0..2") + " : " + cond(d - 1, with(in, e)) + ")"; }
      case 10: { String v = "v" + names++; return "(LET " + v + " == " + (prints && p(2) == 0 ? of("(IF PrintT(<<\"v\", x>>) THEN x ELSE 0)", "(IF PrintT(<<\"w\", y>>) THEN y ELSE 1)") : fails ? of("f[x]", "x + 1", "Head(q)", "Cardinality(s)", "f[y]", "(IF y = 1 THEN f[x] ELSE 0)") : of("x + 1", "Cardinality(s)", "f[y]", "(IF x < 3 THEN f[x] ELSE 0)", "Len(q)")) + " IN " + cond(d - 1, with(in, v)) + ")"; }
      case 11: return of("Some", "Both", "Down") + "(" + of("x", "y", fails ? "x + 1" : "(IF x < 3 THEN x ELSE 2)", "f[y]", "Len(q)") + ")";
      default: return "Way(" + cond(d - 1, in) + ", " + cond(d - 2, in) + ")";
    }
  }
  /** Something that gives a variable a value, or asks for it. */
  static String step(int d) {
    switch (p(d > 0 ? 9 : 5)) { case 0: return "x' = " + of("x", "1", "y", fails ? "f[x]" : "2", "x + 1"); case 1: return "y' = " + of("0", "x", "y", fails ? "Head(q)" : "1"); case 2: return "s' = s"; case 3: return "y' \\in " + of("s", "{0, 1}", "{x}", "{}"); case 4: return "UNCHANGED " + of("x", "<<x, y>>", "q");
      case 5: return "(" + action(d - 1) + " \\/ " + action(d - 1) + ")"; case 6: return "(IF " + cond(1, List.of()) + " THEN " + step(d - 1) + " ELSE " + step(d - 1) + ")"; case 7: { String e = "e" + names++; return "(\\E " + e + " \\in " + of("s", "0..1", "{x}") + " : x' = " + e + " /\\ " + cond(1, List.of(e)) + ")"; } default: return "(x' = 1 /\\ x' = y)"; }
  }
  static String action(int d) { int k = 1 + p(3); List<String> l = new ArrayList<>(); for (int i = 0; i < k; i++) l.add(p(5) < 3 ? cond(1 + p(3), List.of()) : step(d)); return "(" + String.join(" /\\ ", l) + ")"; }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003L + k * 7919L); names = 0; fails = p(3) == 0; prints = p(4) == 0; String n = "Sev" + seed + "x" + k, e = cond(2 + p(2), List.of()) + " /\\ " + (p(3) == 0 ? cond(1 + p(2), List.of()) + " /\\ " : "") + action(2) + (p(3) == 0 ? " /\\ " + cond(1 + p(2), List.of()) : ""), w = p(3) == 0 ? "ENABLED <<" + e + ">>_" + of("x", "<<x, y>>", "vars") : "ENABLED (" + e + ")"; boolean fair = p(3) == 0;
      StringBuilder m = new StringBuilder("---- MODULE " + n + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES x, y, s, q, o\nvars == <<x, y, s, q, o>>\nf == [i \\in 0..2 |-> i]\nb == [i \\in 0..4 |-> i % 2 = 0]\ng == [i \\in {\"a\", \"b\"} |-> 1]\nSome(n) == n = 1 \\/ n = 2 \\/ n > 0\nBoth(n) == (n = 1 \\/ n > 0) /\\ (n < 3 \\/ n % 2 = 1)\nWay(c, d) == c \\/ d\nRECURSIVE Down(_)\nDown(n) == n = 0 \\/ n = 2 \\/ (n > 0 /\\ Down(n - 1))\n");
      m.append("Init == x \\in 0..3 /\\ y \\in 0..2 /\\ s \\in SUBSET {0, 1, 2} /\\ q \\in {<<>>, <<1>>, <<1, 2>>, <<2, 0>>} /\\ o = 0\n"); if (fair) m.append("Act == ").append(e).append("\nNext == o = 0 /\\ o' = 1 /\\ UNCHANGED <<x, y, s, q>>\nSpec == Init /\\ [][Next]_vars /\\ WF_vars(Act)\nProp == <>(o = 1 /\\ x < 3)\n"); else m.append("Next == o = 0 /\\ o' = (IF ").append(w).append(" THEN 1 ELSE 2) /\\ UNCHANGED <<x, y, s, q>>\nSpec == Init /\\ [][Next]_vars\nLook == o = 0 \\/ PrintT(<<x, y, s, q, o>>)\n");
      Files.writeString(d.resolve(n + ".tla"), m.append("====\n")); Files.writeString(d.resolve(n + ".cfg"), "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\n" + (fair ? "PROPERTY Prop\n" : "INVARIANT Look\n"));
    }
    System.out.println(count + " models"); } }
