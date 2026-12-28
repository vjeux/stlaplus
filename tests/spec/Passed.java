import java.nio.file.*;
import java.util.*;
/**
 * Random models with operators that use themselves and pass a set on that TLC may keep as it was written, such as a filter over S \X S: Passed DIRECTORY SEED COUNT [KIND].
 * KIND 1: how deep it goes always depends on the state, so the operator is a function of code, and what TLC may not be able to compare is only asked for in late states, when the code is there.
 * TLC lists such a set only when somebody compares it, counts it or prints it, and the code has a bit for each member instead (`V.Loose`). So each step changes the set in another way, and at the end something is asked that TLC may not be able to compare with all that the set is made of. How
 * deep it goes and what is in the set depends on the state. The call stands in an action, in ENABLED, in an invariant, in a constraint or in the initial predicate, and sometimes the set itself gets into the state.
 */
public class Passed {
  private final Random r; private final int kind; private final boolean late; private Passed(long s, boolean l) { r = new Random(s * 7919 + 13); late = l; kind = l ? new int[] {0, 0, 1, 1, 4, 5}[r.nextInt(6)] : r.nextInt(6); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** For each kind of member: sets, single members, conditions about a member y, and what can't be compared with all of them. */
  private static final String[][] SETS = {
    {"P", "{y \\in P : y[1] < n}", "{y \\in P : y[1] # y[2]}", "({n, 1} \\X {2})", "(N \\X {n})", "{<<n, 1>>}", "{y \\in P : y[2] = k}", "({<<1, n>>} \\X {1})", "{}"},
    {"(SUBSET N)", "{y \\in SUBSET N : Cardinality(y) < n}", "(SUBSET {n, 1})", "{y \\in SUBSET N : k \\in y}", "{{n}, {}}", "{y \\in SUBSET {1, 2, 3} : 3 \\notin y}"},
    {"[N -> 0..1]", "{y \\in [N -> 0..1] : y[1] <= n}", "{y \\in [N -> 0..1] : y[2] = k % 2}", "{<<n, 1>>}", "{[z \\in N |-> 1]}"},
    {"N", "{y \\in N \\cup {3} : y <= n}", "({n} \\cup {1})", "{y \\in 0..3 : y # k}", "0..n", "{y \\in {n, 1} : y > 0}"},
    {"[a : N, b : N]", "{y \\in [a : N, b : N] : y.a < n}", "{y \\in [a : N, b : N] : y.a # y.b}", "[a : {n, 1}, b : {2}]", "{y \\in [a : N, b : N] : y.b = k}"},
    {"((SUBSET N) \\X N)", "{y \\in (SUBSET N) \\X N : y[2] < n}", "{y \\in (SUBSET N) \\X N : y[2] \\in y[1]}", "({{n}, {}} \\X {1})", "((SUBSET {n, 1}) \\X {2})"}};
  private static final String[][] ONE = {{"<<1, 2>>", "<<n, 1>>", "<<2, k>>", "<<2, 2>>"}, {"{1}", "{}", "{n}", "{1, 2}", "{k}"}, {"<<0, 1>>", "[z \\in N |-> 1]", "<<1, 1>>", "<<n % 2, 0>>"}, {"1", "n", "k", "3"}, {"[a |-> 1, b |-> 2]", "[a |-> n, b |-> 1]", "[a |-> 2, b |-> k]"}, {"<<{1}, 1>>", "<<{}, 2>>", "<<{n}, 1>>", "<<{1, 2}, 2>>"}};
  private static final String[][] ODD = {{"<<\"a\", 2>>", "<<m1, 2>>", "<<1, 2, 3>>", "1", "<<1, {1}>>", "m1"}, {"{\"a\"}", "{m1}", "1", "{{1}}", "m1", "1..1"}, {"<<\"a\", 1>>", "[z \\in {\"a\"} |-> 1]", "[z \\in {m1} |-> 1]", "1", "<<>>"}, {"\"a\"", "m1", "{1}", "TRUE"}, {"[a |-> \"x\", b |-> 1]", "[a |-> m1, b |-> 1]", "[z \\in {m1} |-> 1]", "m1", "<<1, 2>>", "[a |-> 1]", "[a |-> 1, c |-> {1}]"}, {"<<m1, 1>>", "<<{m1}, 1>>", "<<{\"a\"}, 1>>", "<<1, 1>>", "m1", "<<{1}, {1}>>", "<<{}, m1>>"}};
  private static final String[][] ABOUT = {{"y[1] = 1", "y[1] # y[2]", "y # <<1, k>>", "y[2] <= n"}, {"y # {}", "1 \\in y", "Cardinality(y) # k", "n \\notin y"}, {"y[1] = 1", "y[1] = y[2]", "y[(k % 2) + 1] = 0"}, {"y > 1", "y # k", "y <= n", "y % 2 = 1"}, {"y.a = 1", "y.a # y.b", "y.b <= n", "y.a # k"}, {"y[2] = 1", "y[1] # {}", "y[2] <= n", "k \\in y[1]"}};
  private String set() { return of(SETS[kind]); }
  private String one() { return !late && p(4) ? of(ODD[kind]) : of(ONE[kind]); }
  /** Something about a set that code can answer, and that TLC can fail for if what is looked for is odd. */
  private String simple(String x, String o) {
    switch (r.nextInt(12)) { case 0: case 1: case 2: return o + of(" \\in ", " \\notin ") + x; case 3: return "{" + o + "} \\subseteq " + x; case 4: return "{" + of(ONE[kind]) + ", " + o + "} \\subseteq " + x; case 5: return x + " \\subseteq {" + o + ", " + of(ONE[kind]) + "}"; case 6: return "(\\E y \\in " + x + " : y = " + o + ")"; case 7: return "(" + x + " \\cap {" + o + "}) = {}";
      case 8: return "(" + x + " \\ {" + o + "}) = {}"; case 9: return "({" + o + "} \\ " + x + ") = {}"; case 10: return o + " \\in (" + x + of(" \\cup ", " \\cap ", " \\ ") + set() + ")"; default: return "(\\A y \\in " + x + " : " + of(ABOUT[kind]) + ")"; }
  }
  private String about(String x) {
    switch (r.nextInt(7)) { case 0: return "{y \\in " + x + " : " + of(ABOUT[kind]) + (p(7) ? " /\\ " + one() + " \\in " + x : "") + "}"; case 1: return "(" + x + " \\cup " + set() + ")"; case 2: return "(" + x + " \\ " + (p(2) ? set() : "{" + one() + "}") + ")"; case 3: return "(" + x + " \\cap " + set() + ")";
      case 4: return "(" + x + " \\cup {" + of(ONE[kind]) + "})"; case 5: return "(IF k = " + r.nextInt(3) + " THEN " + x + " ELSE " + set() + ")"; default: return x; }
  }
  private String asked(String x) {
    if (late) return "(IF n > " + (3 + r.nextInt(3)) + " THEN " + simple(x, of(ODD[kind])) + " ELSE " + simple(x, of(ONE[kind])) + ")";
    switch (r.nextInt(15)) {
      case 0: case 1: case 2: return one() + of(" \\in ", " \\notin ") + x; case 3: return x + of(" = ", " # ") + of("{}", "{" + one() + "}", set()); case 4: return "Cardinality(" + x + ") = " + r.nextInt(4); case 5: return x + " \\subseteq " + of(set(), "{" + one() + ", " + one() + "}"); case 6: return "{" + one() + "} \\subseteq " + x;
      case 7: return "\\E y \\in " + x + " : y = " + one(); case 8: return "\\A y \\in " + x + " : " + of(ABOUT[kind]); case 9: return "{y \\in " + x + " : " + one() + " \\in " + x + "} = {}"; case 10: return x + " \\in {" + set() + ", {}}"; case 11: return "(" + x + " # {} /\\ (CHOOSE y \\in " + x + " : TRUE) = " + one() + ")";
      case 12: return one() + " \\in UNION {" + x + ", " + set() + "}"; case 13: return "ToString(" + x + ") = \"{}\""; default: return about(x) + " = " + x; }
  }
  private String model(String m) {
    StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2\nVARIABLES n, v\nN == 1..2\nP == N \\X N\n"); boolean value = p(late ? 9 : 6), two = p(4), when = !late && p(3); String x = two ? "X, Y" : "X", again = two ? (p(2) ? "Y, " : about("X") + ", ") + about(p(2) ? "X" : "Y") : about("X");
    // Sometimes it comes back with a condition on the set itself, as a transitive closure does.
    b.append(p(5) ? "RECURSIVE R(_, _" + (two ? ", _" : "") + ")\nR(" + x + ", k) == LET Z == " + about("X") + " IN IF k = 0 \\/ Z \\subseteq X THEN " : "RECURSIVE R(_, _" + (two ? ", _" : "") + ")\nR(" + x + ", k) == IF k = 0 THEN ").append(value ? about(two && p(2) ? "Y" : "X") : asked(two && p(2) ? "Y" : "X")).append(" ELSE ").append(!value && p(4) ? "~" : "").append("R(" + again + ", k - 1)\n");
    String s = set().replaceAll("\\bk\\b", "1"), t = set().replaceAll("\\bk\\b", "2"), c = "R(" + s + (two ? ", " + t : "") + ", " + (late ? of("n % 3", "(n + 1) % 3", "n % 2") : of("n % 3", "2", "n % 2", "IF n > 3 THEN 2 ELSE 1")) + ")", w = "n " + of("% 2 = 0", "> 2", "= 4", "# 0"); if (when) c = value ? "(IF " + w + " THEN " + c + " ELSE {})" : "(" + w + " /\\ " + c + ")"; int where = value ? 0 : r.nextInt(6);
    String g = p(3) ? "0..3" : "{0}"; b.append("Init == n \\in " + g + " /\\ v = " + (where == 5 ? "(IF " + c + " THEN 1 ELSE 2)" : value ? "{}" : "0") + "\nNext == n < 7 /\\ n' = n + 1 /\\ ").append(value ? "v' = " + of(c, "<<" + c + ", 1>>", "Cardinality(" + c + ")", "{y \\in " + c + " : TRUE}") : where == 0 ? "v' = (IF " + c + " THEN 1 ELSE 2)" : where == 1 ? c + " /\\ v' = n" : where == 2 ? "v' = (IF ENABLED (v' = 0 /\\ " + c + ") THEN 1 ELSE 2)" : "v' = v")
      .append("\nInv == ").append(where == 3 ? c + " \\/ TRUE" : "TRUE").append("\nCon == ").append(where == 4 ? c + (p(2) ? "" : " \\/ TRUE") : "TRUE").append("\n====\n"); return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); boolean late = a.length > 3 && a[3].equals("1");
    for (int i = 0; i < n; i++) { String m = (late ? "Pl" : "Ps") + seed + "_" + i; Files.writeString(d.resolve(m + ".tla"), new Passed(seed * 100000 + i, late).model(m)); Files.writeString(d.resolve(m + ".cfg"), "CONSTANTS m1 = m1 m2 = m2\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nINVARIANT Inv\nCONSTRAINT Con\n"); }
  }
}
