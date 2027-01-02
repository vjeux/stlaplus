import java.nio.file.*; import java.util.*;
/**
 * Statements DIR SEED COUNT: configuration files that are put together at random from all statements that they can have, in any order, with a comment or without: INIT and NEXT or SPECIFICATION; INVARIANT(S), PROPERTY/PROPERTIES, CONSTRAINT(S) and ACTION_CONSTRAINT(S), all names in one or a statement for each; VIEW, ALIAS, SYMMETRY, POSTCONDITION(S), CHECK_DEADLOCK, `_POSSIBLE`, `_PERIODIC`.
 *
 * And all forms of CONSTANT, a few of them in each model, in one statement or in several: `C = 2`, `C = {{2, 1}, {3}}`, `C = m`, `C = C`, `C = A_1`, a table `C(0) = 2 C(1) = "a"` with one argument or two, `C <- D` for a constant, a definition, an operator or the name of an instance (`I!Op <- D`), and for one module only (`C = [M]2`, `C <- [M]D`). Two modules and the main one can have the same name for
 * different things, and the file can say something else for each of them, or for all. Everything that the file says is in the value of `out` at each step, so a wrong one changes all states.
 *
 *   java tests/spec/Statements.java /tmp/statements 1 3000
 *   java tests/spec/Moments.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/statements begin middle usual
 *   java tests/spec/Gaps.java /tmp/statements constant1 constant2 statement
 *
 * `Configured.java` has less in the file, and something in each model that prints, counts or fails.
 */
public class Statements {
  final Random r; final String n; Statements(final Random r, final String n) { this.r = r; this.n = n; } boolean p(final int n) { return r.nextInt(n) == 0; } String of(final String... l) { return l[r.nextInt(l.length)]; } int to(final int n) { return r.nextInt(n + 1); }

  /** A value as the file can write it. Members of a set are of one kind, or TLC can't compare them. */
  String value(final int deep) {
    switch (r.nextInt(deep < 2 ? 9 : 6)) { case 0: return "" + to(3); case 1: return of("\"a\"", "\"b\""); case 2: return of("TRUE", "FALSE"); case 3: return of("m1", "m2"); case 4: return of("A_1", "A_2"); case 5: return of("B_1", "m1"); case 6: return "{}"; default: break; }
    final int kind = r.nextInt(5); final StringJoiner j = new StringJoiner(", ", "{", "}");
    for (int i = to(2); i >= 0; i--) j.add(kind == 0 ? "" + to(4) : kind == 1 ? of("\"a\"", "\"b\"", "\"c\"") : kind == 2 ? of("m1", "m2", "m3") : kind == 3 ? of("A_1", "A_2", "A_3") : p(2) ? "{" + to(3) + "}" : "{" + to(3) + ", " + to(3) + "}"); return j.toString();
  }

  private final List<String> decl = new ArrayList<>(), main = new ArrayList<>(), con = new ArrayList<>(), uses = new ArrayList<>(), st = new ArrayList<>(), had = new ArrayList<>(), kinds = new ArrayList<>(); /** What the two other modules have. */ private final List<List<String>> mod = List.of(new ArrayList<>(), new ArrayList<>());
  static final String[] KINDS = {"value", "replaced", "table", "tabletwo", "definitionvalue", "operator", "samename", "samename", "model", "twice", "ofmodule", "instance", "set"};
  /** One thing with a name of its own, and what the file says about it. */
  private void name(final int i) {
    final String c = "K" + i, kind = KINDS[r.nextInt(KINDS.length)], e = n + "E", f = n + "F"; if (!kinds.contains(kind)) kinds.add(kind);
    switch (kind) {
      case "value": decl.add("CONSTANT " + c); con.add(c + " = " + value(0)); uses.add(c); return;
      case "replaced": decl.add("CONSTANT " + c); main.add("New" + c + " == " + of("{n9 \\in 0..4 : n9 > 1}", "[a |-> 1, b |-> {2, 1}]", "1 + 2", "<<2, {1}>>", "CHOOSE x9 : x9 \\notin {1}", "[q9 \\in {2, 1} |-> q9]")); con.add(c + " <- New" + c); uses.add(c); return;
      case "table": { decl.add("CONSTANT " + c + "(_)"); final List<String> l = new ArrayList<>(); for (int x = 0; x < 3; x++) l.add(c + "(" + x + ") = " + value(0)); Collections.shuffle(l, r); con.addAll(l); uses.add(c + "(n % 3)"); return; }
      case "tabletwo": decl.add("CONSTANT " + c + "(_, _)"); for (int x = 0; x < 4; x++) con.add(c + "(" + x / 2 + ", " + x % 2 + ") = " + value(0)); uses.add(c + "(n % 2, m % 2)"); return;
      case "definitionvalue": main.add(c + " == " + of("7", "{1}", "\"z\"", "n + 1", "n")); con.add(c + " = " + value(0)); uses.add(c); return;
      case "operator": main.add(c + "(x9) == " + of("7", "x9") + "\nNew" + c + "(x9) == " + of("x9 + 1", "<<x9, n>>", "{x9, m}", "x9")); con.add(c + " <- New" + c); uses.add(c + "(" + of("n", "m", "2") + ")"); return;
      // The same name in three modules: something for one of them, for both others, or for all.
      case "samename": {
        for (int k = 0; k < 2; k++) { mod.get(k).add("LOCAL " + c + " == " + of("7", "{1}", "\"z\"", "1 + 1") + "\nAsk" + c + "EF".charAt(k) + " == " + c); uses.add("Ask" + c + "EF".charAt(k)); } main.add("LOCAL " + c + " == " + of("70", "<<1>>", "n") + "\nNew" + c + " == " + of("n", "{m, n}", "5", "<<n>>")); uses.add(c);
        final int which = 1 + r.nextInt(3); for (int k = 0; k < 2; k++) if ((which >> k & 1) != 0) con.add(p(2) ? c + " = [" + n + "EF".charAt(k) + "]" + value(0) : c + " <- [" + n + "EF".charAt(k) + "]New" + c); if (p(3)) con.add(p(2) ? c + " = " + value(0) : c + " <- New" + c); return;
      }
      case "model": decl.add("CONSTANT " + c + "\nCONSTANT " + c + "x"); con.add(c + " = " + c); con.add(c + "x = " + value(0)); uses.add(c); uses.add(c + "x"); return;
      // Twice in the file: one of the two counts.
      case "twice": decl.add("CONSTANT " + c); con.add(c + " = " + of("1", "2")); if (p(2)) con.add(c + " = " + of("3", "4")); uses.add(c); return;
      case "ofmodule": mod.get(0).add(0, "CONSTANT " + c); mod.get(0).add("Ask" + c + " == <<" + c + ">>"); uses.add("Ask" + c); uses.add(c); con.add(p(2) ? c + " = " + value(0) : c + " <- New" + c); main.add("New" + c + " == " + of("{2, 1}", "3 + 1")); return;
      case "instance": main.add("I" + c + " == INSTANCE " + f); mod.get(1).add("Op" + c + "(x9) == " + of("x9", "<<x9>>")); main.add("New" + c + "(x9) == " + of("x9 + 2", "{x9, n}")); con.add(of("", "I" + c + "!") + "Op" + c + " <- New" + c); uses.add("I" + c + "!Op" + c + "(n)"); uses.add("Op" + c + "(m)"); return;
      default: main.add(c + " == {2, 1}\nNew" + c + " == {n9 \\in {4, 3, n} : n9 > 0}"); con.add(c + " <- New" + c); uses.add("(\\E i9 \\in " + c + " : i9 = n)");
    }
  }
  /** A statement for some of these names: with all of them, or one for each. */
  private void names(final String many, final String one, final String... l) {
    if (p(4)) return; final List<String> x = new ArrayList<>(List.of(l)); Collections.shuffle(x, r); final List<String> some = x.subList(0, 1 + r.nextInt(x.size())); if (p(2)) { st.add(of(one, many) + " " + String.join("\n  ", some)); had.add(many); } else { for (final String s : some) st.add(of(one, many) + "\n  " + s); had.add(one + "each"); }
  }
  private void one(final int chance, final String s) { if (p(chance)) { st.add(s); had.add(s.replaceFirst(" .*", "")); } }

  String write(final Path dir) throws Exception {
    for (int i = 0, k = 2 + r.nextInt(5); i < k; i++) name(i); final boolean spec = p(2);
    main.add("Inv1 == n < " + of("9", "30", "30") + "\nInv2 == m < " + of("9", "30", "30") + "\nCon1 == n + m < " + of("15", "40") + "\nCon2 == n < 12\nAct1 == n' + m' < 21\nAct2 == n' >= n\nPro1 == [](n < " + of("11", "30") + ")\nPro2 == [][n' >= n]_n\nPro3 == <>(n = 5)\nAls == [n |-> n, out |-> out, k |-> " + uses.get(0) + "]\nSym == Permutations({m1, m2})\nSee == <<n, m, out>>\nPost1 == TLCGet(\"distinct\") > 2\nPost2 == TLCGet(\"level\") > 0\nPos1 == n = 3\nPer == n >= 0");
    st.add(spec ? "SPECIFICATION Spec" : of("INIT Init\nNEXT Next", "NEXT Next\nINIT Init")); names("INVARIANTS", "INVARIANT", "Inv1", "Inv2"); names("CONSTRAINTS", "CONSTRAINT", "Con1", "Con2"); names("ACTION_CONSTRAINTS", "ACTION_CONSTRAINT", "Act1", "Act2"); if (spec) names("PROPERTIES", "PROPERTY", "Pro1", "Pro2", "Pro3");
    one(3, "VIEW See"); one(3, "ALIAS Als"); one(5, of("POSTCONDITION Post1", "POSTCONDITIONS Post2 Post1")); one(6, "_POSSIBLE Pos1"); one(6, "_PERIODIC Per"); if (!spec) one(4, "SYMMETRY Sym"); st.add("CHECK_DEADLOCK " + of("TRUE", "FALSE", "FALSE", "FALSE"));
    con.add("m1 = m1"); con.add("m2 = m2"); decl.add("CONSTANTS m1, m2"); while (!con.isEmpty()) { final int k = 1 + r.nextInt(con.size()); st.add(of("CONSTANT", "CONSTANTS") + of(" ", "\n  ") + String.join(of("\n  ", " "), con.subList(0, k))); con.subList(0, k).clear(); }
    Collections.shuffle(st, r); Files.writeString(dir.resolve(n + ".cfg"), (p(4) ? "\\* a comment\n" : "") + String.join("\n", st) + "\n"); for (int k = 0; k < 2; k++) Files.writeString(dir.resolve(n + "EF".charAt(k) + ".tla"), "---- MODULE " + n + "EF".charAt(k) + " ----\nEXTENDS Naturals\n" + String.join("\n", mod.get(k)) + "\n====\n");
    final String u = "<<" + String.join(", ", uses) + ">>"; Files.writeString(dir.resolve(n + ".tla"), "---- MODULE " + n + " ----\nEXTENDS Naturals, TLC, " + n + "E, " + n + "F\n" + String.join("\n", decl) + "\nVARIABLES n, m, out\n" + String.join("\n", main) + "\nInit == n = 0 /\\ m = 0 /\\ out = <<>>\nNext == \\/ n < 21 /\\ n' = n + 1 /\\ m' = m /\\ out' = " + u + "\n        \\/ m < 21 /\\ m' = m + 1 /\\ n' = n /\\ out' = " + u + "\nSpec == Init /\\ [][Next]_<<n, m, out>> /\\ WF_<<n, m, out>>(Next)\n====\n");
    Collections.shuffle(kinds, r); final String a = kinds.get(0), b = kinds.size() > 1 ? kinds.get(1) : "-"; final boolean turn = !b.equals("-") && a.compareTo(b) > 0; return n + " constant1=" + (turn ? b : a) + " constant2=" + (turn ? a : b) + " statement=" + (had.isEmpty() ? "-" : had.get(r.nextInt(had.size()))) + " by=" + (spec ? "specification" : "init") + "\n";
  }
  public static void main(final String[] a) throws Exception {
    final Path dir = Path.of(a[0]); Files.createDirectories(dir); final long seed = Long.parseLong(a[1]); final int count = Integer.parseInt(a[2]); final StringBuilder list = new StringBuilder();
    for (int k = 0; k < count; k++) list.append(new Statements(new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L), "Cf" + seed + "x" + k).write(dir)); Files.writeString(dir.resolve("list.txt"), list); System.out.println(count + " models");
  }
}
