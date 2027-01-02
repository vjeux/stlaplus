import java.nio.file.*; import java.util.*;
/**
 * Shifts DIR SEED COUNT [BEFORE [AFTER [LOOK]]]: a variable whose value is of one kind for a long time, and then of another one. Code has a form for the kinds that it knows, in its rows and in its registers. A value of another kind has no place there, so the forms get wider, all states are written once more, and all code is made once more.
 * `Wider.java` and `Longer.java` do that with random models. This one goes through all pairs of two kinds, with everything that looks at the value behind that: the first time at state 1,400, when there has been code for long in the usual start, too, then ten values of the new kind, and then the old ones again.
 *
 * COUNT looks for each pair of kinds, others with each SEED; 0: all of them. BEFORE, AFTER and LOOK can be regular expressions: then only those. Each model has one thing of each kind; DIR/list.txt says which:
 * - `before`, `after`: numbers of different sizes, truth values, strings that are there from the beginning and ones that are made on the way, model values, sequences and tuples, records, functions and sets of different sizes, and some inside of each other.
 * - `look`: what somebody does with the value. Some of them do it with every kind (`=`, `\in`, in a set, a record, a name, an operator); the others are different ones for each kind, `+` for a number and `Len` for a sequence.
 * - `holder`: where the value is: the variable itself, a field, an element, the last element of a sequence, a value of a function, the only member of a set, or deep inside.
 * - `place`: a step, the next state, a guard, a member that is chosen, an invariant, a constraint, a property of steps or of the whole run, a fairness condition, ENABLED, a VIEW.
 *
 * In a step, what comes out is the next value of `out`, so that the states are other ones if it is wrong. In all other places it is compared with what the same look gives for the same value, written out at that place. TLC can't compare some kinds with each other, and some looks fail for some values: then both have to end in the same way.
 *
 *   java tests/spec/Shifts.java /tmp/shifts 1 4 && java tests/spec/Moments.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/shifts; java tests/spec/Gaps.java /tmp/shifts before after look
 */
public class Shifts {
  /** Name, class, and the value: § is a number from 0 to 4. */
  static final String[][] KINDS = {
    {"small", "n", "§"}, {"byte", "n", "(250 + §)"}, {"wide", "n", "(70000 + §)"}, {"negative", "n", "(§ - 3)"}, {"low", "n", "(§ - 70000)"}, {"most", "n", "(2147483643 + §)"}, {"least", "n", "(§ - 2147483647)"},
    {"truth", "b", "(§ % 2 = 0)"}, {"word", "s", "<<\"a\", \"b\", \"c\", \"d\", \"e\">>[§ + 1]"}, {"made", "s", "(\"n\" \\o ToString(§))"}, {"long", "s", "(\"something that is longer than eight letters \" \\o ToString(§))"}, {"model", "m", "<<m1, m2, m1, m2, m1>>[§ + 1]"}, {"typed", "m", "<<A_1, A_2, A_1, A_2, A_1>>[§ + 1]"},
    {"empty", "q", "<<>>"}, {"one", "q", "<<§>>"}, {"two", "q", "<<§, 7>>"}, {"mixed", "q", "<<§, \"a\">>"}, {"ten", "q", "[z \\in 1..10 |-> z + §]"}, {"hundred", "q", "[z \\in 1..100 |-> z * §]"}, {"grows", "q", "[z \\in 1..§ |-> z]"}, {"texts", "q", "<<\"a\", \"n\" \\o ToString(§)>>"}, {"inner", "q", "<<<<§>>, <<>>>>"},
    {"record", "r", "[a |-> §]"}, {"more", "r", "[a |-> §, b |-> 1]"}, {"other", "r", "[c |-> §]"}, {"turned", "r", "[b |-> §, a |-> \"z\"]"}, {"holds", "r", "[a |-> [a |-> §], b |-> {§}]"}, {"optional", "r", "(IF § % 2 = 0 THEN [a |-> §] ELSE [a |-> §, d |-> 2])"},
    {"from0", "f", "[z \\in 0..2 |-> z + §]"}, {"models", "f", "[z \\in {m1, m2} |-> §]"}, {"pairs", "f", "[z \\in (0..1) \\X {\"a\", \"b\"} |-> §]"}, {"sets", "f", "[z \\in {{}, {1}} |-> {§}]"}, {"at", "f", "(§ :> 1 @@ 9 :> 2)"},
    {"none", "S", "{}"}, {"single", "S", "{§}"}, {"interval", "S", "(0..§)"}, {"seventy", "S", "{z \\in 0..70 : z # §}"}, {"many", "S", "{z \\in 0..300 : z # §}"}, {"strings", "S", "{\"a\", \"n\" \\o ToString(§)}"}, {"tuples", "S", "{<<§, 1>>, <<2, 1>>}"}, {"records", "S", "{[a |-> §], [a |-> 9]}"}, {"both", "S", "{[b |-> §, a |-> 1]} \\cup [a : {1}, b : {7, 8}]"}, {"nested", "S", "{{§}, {}}"}, {"subset", "S", "(SUBSET {§, 7})"}, {"modelset", "S", "{m1}"}
  };
  /** Name and expression for all kinds: $ is the value, § its number, and V(n) the same value, written out. */
  static final String[][] LOOKS = {
    {"itself", "$"}, {"equal", "($ = V(n))"}, {"first", "($ = B(0))"}, {"in", "($ \\in {B(0), B(1)})"}, {"notin", "($ \\notin {V(n)})"}, {"pair", "<<$, §>>"}, {"field", "[q |-> $, z |-> 0]"}, {"text", "ToString($)"}, {"only", "{$}"}, {"count", "Cardinality({$, V(n)})"}, {"key", "[z \\in {$} |-> 1][$]"}, {"operator", "Twice($)"}, {"let", "(LET w == $ IN <<w, w>>)"}, {"exists", "(\\E z \\in {$} : z = V(n))"}, {"forall", "(\\A z \\in {$, V(n)} : z = $)"}, {"choose", "(CHOOSE z \\in {$} : TRUE)"},
    {"case", "(CASE § = 0 -> $ [] OTHER -> <<$>>)"}, {"if", "(IF $ = V(n) THEN 1 ELSE 2)"}, {"function", "[z \\in 1..3 |-> IF z = 2 THEN $ ELSE 0]"}, {"append", "Append(<<1>>, $)"}, {"merge", "(1 :> $ @@ 2 :> 5)"}, {"filter", "{z \\in {$} : z = V(n)}"}, {"map", "{<<z, 1>> : z \\in {$}}"}, {"recursive", "Again($, 2)"}, {"lambda", "Use(LAMBDA w : <<w, §>>, $)"}, {"except", "[[a |-> 0, b |-> 0] EXCEPT !.a = $]"}, {"exceptat", "[<<0, 0>> EXCEPT ![2] = $]"}, {"union", "UNION {{$}, {V(n)}}"}, {"product", "({$} \\X {1})"}, {"recordset", "[a : {$}]"}
  };
  /** The same for one class: as many as the longest of them has, so the shorter ones begin again. */
  static final Map<String, String[]> OWN = Map.of("n", new String[] {"($ + 1)", "($ * 2)", "(-$)", "($ % 3)", "($ > 2)", "($ \\in 0..3)", "($..$)", "($ - 1)", "($ \\div 2)", "($ \\in Int)", "($ \\in Nat)", "{z \\in 0..5 : z < $}", "($ = §)"},
    "b", new String[] {"(~$)", "($ => FALSE)", "($ \\in BOOLEAN)", "(IF $ THEN 1 ELSE 2)", "($ <=> TRUE)", "($ /\\ TRUE)", "($ \\/ FALSE)", "($ = TRUE)"}, "s", new String[] {"($ \\o \"x\")", "Len($)", "($ \\in STRING)", "($ = \"a\")", "SubSeq($, 1, 1)", "($ \\in {\"a\", \"b\"})", "($ # \"n1\")", "<<$, \"a\">>"}, "m", new String[] {"($ = m1)", "($ \\in {m1, m2})", "($ # m2)", "[z \\in {m1, m2} |-> z = $]", "{$, m1}", "($ \\in {m1})"},
    "q", new String[] {"Len($)", "Append($, 1)", "($ \\o <<7>>)", "DOMAIN $", "Tail($)", "Head($)", "SubSeq($, 1, 2)", "(\\E z \\in DOMAIN $ : $[z] = §)", "{$[z] : z \\in DOMAIN $}", "SelectSeq($, LAMBDA w : w = §)", "($ = <<>>)", "[$ EXCEPT ![1] = 9]", "[z \\in DOMAIN $ |-> $[z]]"},
    "r", new String[] {"DOMAIN $", "[$ EXCEPT !.a = 9]", "$.a", "{$[z] : z \\in DOMAIN $}", "(\"a\" \\in DOMAIN $)", "($ \\in [a : 0..9])", "[z \\in DOMAIN $ |-> $[z]]", "($ @@ [c |-> 3])", "($[\"a\"] = §)", "($ \\in [a : 0..9, b : 0..9])", "(IF \"b\" \\in DOMAIN $ THEN $.b ELSE 0)", "($ = [a |-> §])"},
    "f", new String[] {"DOMAIN $", "{$[z] : z \\in DOMAIN $}", "[z \\in DOMAIN $ |-> <<$[z]>>]", "Cardinality(DOMAIN $)", "(CHOOSE z \\in DOMAIN $ : TRUE)", "(\\E z \\in DOMAIN $ : $[z] = §)", "{z \\in DOMAIN $ : $[z] = §}", "[$ EXCEPT ![CHOOSE z \\in DOMAIN $ : TRUE] = 5]", "($ = V(n))"},
    "S", new String[] {"Cardinality($)", "($ \\cup V(n))", "($ \\cap V(n))", "($ \\ V(n))", "($ \\subseteq V(n))", "{<<z>> : z \\in $}", "(CHOOSE z \\in $ : TRUE)", "(\\A z \\in $ : z \\in V(n))", "({} \\in SUBSET $)", "[z \\in $ |-> 1]", "IsFiniteSet($)", "($ = {})", "(\\E z \\in $ : z \\notin V(n))"});
  static final int OWNS = 13;
  /** Name, how the state has the value, and how somebody gets it from there. */
  static final String[][] HOLDERS = {{"itself", "$", "$"}, {"field", "[v |-> $, w |-> 1]", "$.v"}, {"element", "<<0, $>>", "$[2]"}, {"last", "[z \\in 1..3 |-> V(n)]", "$[Len($)]"}, {"value", "[z \\in {m1, m2} |-> IF z = m2 THEN $ ELSE B(0)]", "$[m2]"}, {"member", "{$}", "(CHOOSE z \\in $ : TRUE)"}, {"deep", "[a |-> <<[b |-> $]>>]", "$.a[1].b"}, {"set", "{<<1, $>>}", "(CHOOSE z \\in $ : z[1] = 1)[2]"}};
  static final String[] PLACES = {"step", "next", "guard", "pick", "invariant", "constraint", "actionconstraint", "implied", "temporal", "fairness", "enabled", "view"};

  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int seed = Integer.parseInt(a[1]), count = Integer.parseInt(a[2]), n = 0, looks = LOOKS.length + OWNS; StringBuilder list = new StringBuilder(); if (count == 0 || count > looks) count = looks;
    for (int i = 0; i < KINDS.length; i++) for (int j = 0; j < KINDS.length; j++) for (int c = 0; c < count; c++) {
      // each pair begins at another look, and the steps between two of them have nothing in common with the number of looks: so after enough seeds all of them were there
      int k = (i * 7 + j * 11 + (seed * count + c) * 5) % looks; String[] b = KINDS[i], e = KINDS[j]; String look = k < LOOKS.length ? LOOKS[k][0] : "own" + (k - LOOKS.length); if (a.length > 3 && !b[0].matches(a[3]) || a.length > 4 && !e[0].matches(a[4]) || a.length > 5 && !look.matches(a[5])) continue;
      String[] h = HOLDERS[(i + 3 * j + 5 * c + seed) % HOLDERS.length]; String place = PLACES[(5 * i + j + 7 * c + seed * 11) % PLACES.length], name = "Sh" + seed + "x" + n++; Files.writeString(d.resolve(name + ".tla"), module(name, b, e, k, h, place)); Files.writeString(d.resolve(name + ".cfg"), config(place));
      list.append(name).append(" before=").append(b[0]).append(" after=").append(e[0]).append(" look=").append(look).append(" holder=").append(h[0]).append(" place=").append(place).append('\n');
    }
    Files.writeString(d.resolve("list.txt"), list.toString()); System.out.println(n + " models, " + KINDS.length + " kinds, " + looks + " looks, " + HOLDERS.length + " holders, " + PLACES.length + " places");
  }
  /** A look at the value `v` with the number `n` of its state. */
  private static String look(String[] b, String[] e, int k) { if (k < LOOKS.length) return LOOKS[k][1].replace("$", "v").replace("§", "(n % 5)"); k -= LOOKS.length; String x = own(b[1], k), y = own(e[1], k); return x.equals(y) ? x : "IF Late(n) THEN " + y + " ELSE " + x; }
  private static String own(String c, int k) { String[] l = OWN.get(c); return l[k % l.length].replace("$", "v").replace("§", "(n % 5)"); }
  private static String module(String name, String[] b, String[] e, int k, String[] h, String place) {
    String at = h[2].replace("$", "f"), next = h[2].replace("$", "f'"), ok = "Look(" + at + ", x) = Look(V(x), x)", then = "Look(" + next + ", x') = Look(V(x'), x')", vars = "<<x, y, f, out>>"; StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2, A_1, A_2\nVARIABLES x, y, f, out\n");
    s.append("B(i) == ").append(b[2].replace("§", "i")).append("\nA(i) == ").append(e[2].replace("§", "i")).append("\nLate(n) == n \\in 700..709\nV(n) == IF Late(n) THEN A(n % 5) ELSE B(n % 5)\nHolds(n) == ").append(h[1].replace("$", "V(n)")).append("\nTwice(w) == <<w, w>>\nUse(Op(_), w) == Op(w)\nRECURSIVE Again(_, _)\nAgain(w, i) == IF i = 0 THEN <<w>> ELSE Again(w, i - 1)\nLook(v, n) == ").append(look(b, e, k));
    s.append("\nInit == x \\in 0..5 /\\ y \\in 0..1 /\\ f = Holds(x) /\\ out = <<>>\nNext == /\\ x < 720\n        /\\ x' = x + 1\n        /\\ y' \\in 0..1\n        /\\ f' = Holds(x')\n        /\\ "); switch (place) { case "step": s.append("out' = <<Look(" + at + ", x)>>"); break; case "next": s.append("out' = <<Look(" + next + ", x')>>"); break; case "guard": s.append(ok + "\n        /\\ out' = <<>>"); break; case "pick": s.append("\\E z \\in {" + at + "} : out' = <<Look(z, x)>>"); break; case "enabled": s.append("out' = ENABLED (f' = Holds(x) /\\ Look(" + next + ", x) = Look(V(x), x))"); break; default: s.append("out' = <<>>"); }
    s.append("\nSpec == Init /\\ [][Next]_" + vars + (place.equals("temporal") ? " /\\ WF_" + vars + "(Next)" : place.equals("fairness") ? " /\\ WF_" + vars + "(Next /\\ " + ok + ")" : "")).append("\nOk == " + ok + "\nOkNext == " + then + "\nImplied == [][" + then + "]_" + vars + "\nEver == <>(x = 705 /\\ " + ok + ")\nReached == <>(x = 720)\nView == <<x, y, Look(" + at + ", x)>>\n====\n"); return s.toString();
  }
  private static String config(String place) {
    return "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\nCONSTANTS m1 = m1 m2 = m2 A_1 = A_1 A_2 = A_2\n" + (switch (place) { case "invariant" -> "INVARIANT Ok\n"; case "constraint" -> "CONSTRAINT Ok\n"; case "actionconstraint" -> "ACTION_CONSTRAINT OkNext\n"; case "implied" -> "PROPERTY Implied\n"; case "temporal" -> "PROPERTY Ever\n"; case "fairness" -> "PROPERTY Reached\n"; case "view" -> "VIEW View\n"; default -> ""; });
  }
}
