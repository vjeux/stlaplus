import java.nio.file.*;
import java.util.*;

/**
 * Writes models with something that TLC only sorts later: `java Sorted.java DIR`.
 *
 * `Arg`: an argument of an action. TLC works it out once, before the search, and keeps it as it was written until somebody compares it.
 * `Seq`: a `Seq(S)`. TLC keeps the S as it was written until somebody compares or prints the `Seq(S)`, or has to compare with one of its members.
 *
 * TLC has the fields of a record in the order in which their names came first in the text. `Order` makes that a, b, c, x, y, so that `[b |-> 1, a |-> 2]` is written in another way as soon as it is sorted.
 * Each model has a twin in DIR/twin, where the argument is written in place (TLC makes a new one each time), or where nobody uses the constant. If TLC says the same for both, the model proves nothing. `list.txt` has a line for each: name, what it is, how it is used, how somebody looks.
 */
public class Sorted {
  static Path dir; static final StringBuilder LIST = new StringBuilder(); static int count;
  static final String ORDER = "Order == [a |-> 0, b |-> 0, c |-> 0, q |-> 0, w |-> 0, x |-> 0, y |-> 0]\n", CFG = "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n";

  static void put(String what, String use, String look, String mods, String body, String twin) throws Exception {
    String n = "So" + count++, head = "---- MODULE " + n + " ----\nEXTENDS " + mods + "\n" + ORDER;
    Files.writeString(dir.resolve(n + ".tla"), head + body + "====\n"); Files.writeString(dir.resolve(n + ".cfg"), CFG); Files.writeString(dir.resolve("twin/" + n + ".tla"), head + twin + "====\n"); Files.writeString(dir.resolve("twin/" + n + ".cfg"), CFG);
    LIST.append(n + " " + what + " " + use.replace(" ", "") + " " + look.replace(" ", "") + "\n");
  }

  // ---------------------------------------------------------------- arguments of actions

  static final String[] ARGS = {"[b |-> 1, a |-> 2]", "[c |-> 3, b |-> [y |-> 1, x |-> 2]]", "{3, 1, 2}", "{[b |-> 1, a |-> 2], [b |-> 0, a |-> 5]}", "([b |-> 1, a |-> 2] :> 1)", "<<{3, 1}, [b |-> 1, a |-> 2]>>"};
  /** `@` is the argument. The first ones are done by code, the others are questions to TLC's evaluator, which has a copy: something that uses itself to a depth that only the state knows, a fold, a long search. */
  static final String[] USES = {"TRUE", "@ = @", "@ # @", "@ \\in {@}", "<<@, 1>> = <<@, 1>>", "Cardinality({@}) = 1", "[z \\in {@} |-> 1] # <<>>", "o' = @", "o' = <<@, n>>", "PrintT(@)", "TLCFP(@) # 0",
    "Down(@, n % 7)", "FoldSet(LAMBDA y, z : IF @ = @ THEN z + y ELSE z, 0, 1..(n % 9)) >= 0", "(LET f[i \\in 0..60] == IF i = 0 THEN @ = @ ELSE f[i - 1] IN f[n])", "(\\E y \\in SUBSET {<<n, @>>, <<n + 1, @>>, <<n + 2, @>>} : y = {<<n, @>>})"};
  /** `#` is the same, but written in place. */
  static final String[] LOOKS = {"PrintT(ToString(@)) /\\ p' = 1", "PrintT(<<@, n>>) /\\ p' = 1", "p' \\in (IF ToString(@) = ToString(#) THEN {1} ELSE {1, 2})", "p' = (IF n = 49 THEN @ = n ELSE FALSE)"};

  static String action(String next, String use, String look, String arg, String q) {
    boolean state = use.startsWith("o'"); String u = use.replace("@", q);
    return "RECURSIVE Down(_, _)\nDown(r, i) == IF i = 0 THEN r = r ELSE Down(r, i - 1)\nVARIABLES n, o, p\nInit == n = 0 /\\ o = 0 /\\ p = 0\n"
      + "Act(q) == n < 60 /\\ n % 5 # 4 /\\ n' = n + 1 /\\ p' = 0 /\\ " + (state ? "(IF n = 25 THEN " + u + " ELSE o' = 0)" : "o' = 0 /\\ (n = 25 => ((" + u + ") \\/ TRUE))") + "\n"
      + "Look(q) == n < 60 /\\ n % 5 = 4 /\\ n' = n + 1 /\\ o' = 0 /\\ " + look.replace("@", q).replace("#", arg) + "\n" + next.replace("@", arg);
  }
  static void arguments() throws Exception {
    String[] next = {"Next == \\E z0 \\in {@} : Act(z0) \\/ Look(z0)\n", "Both(z0) == Act(z0) \\/ Look(z0)\nNext == Both(@)\n", "Both(z0) == LET w0 == z0 IN Act(w0) \\/ Look(w0)\nNext == Both(@)\n"};
    for (int i = 0; i < ARGS.length; i++) for (String u : USES) for (String l : LOOKS) for (String n : next) put("Arg" + i, u, l, "Integers, FiniteSets, Sequences, TLC, TLCExt, FiniteSetsExt", action(n, u, l, ARGS[i], "q"), action(n, u, l, ARGS[i], "(" + ARGS[i] + ")"));
  }

  // ---------------------------------------------------------------- Seq(S)

  /** The S, a value that TLC has to compare with its members, or has to look for in another way, and one that fails. */
  static final String[][] SETS = {{"{3, 1, 2}", "3", "\"zz\""}, {"{[b |-> 1, a |-> 2], [b |-> 0, a |-> 2]}", "[b |-> 5, a |-> 2]", "\"zz\""}, {"{{3, 1}, {2, 1}}", "{7}", "\"zz\""}, {"{([b |-> 1, a |-> 2] :> 1)}", "([b |-> 9, a |-> 2] :> 1)", "\"zz\""}, {"UNION {{3, 1}, {2, 1}}", "7", "\"zz\""},
    {"{[b |-> 1, a |-> 2]} \\cup {[b |-> 0, a |-> 2]}", "[b |-> 5, a |-> 2]", "\"zz\""}, {"[{3, 1} -> {1}]", "[x \\in {3, 1} |-> 1]", "\"zz\""}, {"[{[b |-> 1, a |-> 2]} -> {1}]", "[x \\in {[b |-> 1, a |-> 2]} |-> 1]", "\"zz\""}, {"[c : {[b |-> 1, a |-> 2]}]", "[c |-> [b |-> 1, a |-> 2]]", "[c |-> \"q\"]"},
    {"SUBSET {[b |-> 1, a |-> 2], [b |-> 0, a |-> 2]}", "{[b |-> 5, a |-> 2]}", "{\"zz\"}"}, {"{y \\in " + "(SUBSET {1, 2}) \\cup (SUBSET {2, 3})" + " : IF y = {1} THEN Inner = {} ELSE (\"a\" \\in Inner) \\/ TRUE}", "{1}", "{2}"}, {"(SUBSET {1, 2}) \\cup (SUBSET {2, 3})", "{1}", "\"zz\""}};
  /** `@` is the S, `#` something with a member of S in it. */
  static final String[][] OF = {{"Seq(@)", "<<#>>"}, {"[q : Seq(@)]", "[q |-> <<#>>]"}, {"[{1} -> Seq(@)]", "<<<<#>>>>"}, {"[w : {1}] \\cup [q : Seq(@)]", "[q |-> <<#>>]"}, {"Seq(Seq(@))", "<<<<#>>>>"}};
  static final String[] TIMES = {"init", "act", "guard", "next"};

  static String sequences(String[] s, String[] of, String use, String when, String look, boolean let) {
    String set = "(" + s[0] + ")", u = "((" + use + ") \\/ TRUE)", def = s[0].contains("Inner") ? "Inner == {y \\in (SUBSET {1, 2}) \\cup (SUBSET {2, 3}) : Cardinality(y) > 7} " : ""; if (let) { def += "q0 == " + set + " "; set = "q0"; }
    String r = of[0].replace("@", set); if (!def.isEmpty()) r = "LET " + def + "IN " + r;
    return "VARIABLES n, o, v\nR == " + r + "\nInit == n = 0 /\\ o = TRUE /\\ v = " + of[1].replace("#", s[1]) + (when.equals("init") ? " /\\ " + u : "") + "\n"
      + "Act == n < 60 /\\ n # 49 /\\ v' = v /\\ n' = n + 1 /\\ o' = " + (when.equals("next") ? "(n # 25 \\/ " + u + ")" : "TRUE") + (when.equals("act") ? " /\\ (n = 25 => " + u + ")" : when.equals("guard") ? " /\\ (IF n = 25 THEN " + u + " ELSE TRUE)" : "") + "\n"
      + "Look == n = 49 /\\ v' = v /\\ n' = n + 1 /\\ " + (look.equals("print") ? "o' = TRUE /\\ PrintT(R)" : "o' = (" + of[1].replace("#", s[2]) + " \\in R)") + "\nNext == Act \\/ Look\n";
  }
  static void sequences() throws Exception {
    int k = 0;
    for (int i = 0; i < SETS.length; i++) for (int j = 0; j < OF.length; j++) for (String u : new String[] {"@ \\in R", "v \\in R", "R = R", "R # {n}", "PrintT(R)", "R \\in {R}"}) for (String w : TIMES) for (String l : new String[] {"fail", "print"}) for (int let = 0; let < 2; let++) {
      if (u.startsWith("v") && w.equals("init") || (k++ % 3 != 0 && !u.contains("\\in R"))) continue; String use = u.replace("@", OF[j][1].replace("#", SETS[i][1]));
      put("Seq" + i + (let == 0 ? "" : "let") + "of" + j, w + ":" + u, l, "Integers, FiniteSets, Sequences, TLC", sequences(SETS[i], OF[j], use, w, l, let == 1), sequences(SETS[i], OF[j], "TRUE", w, l, let == 1));
    }
  }

  public static void main(String[] a) throws Exception { dir = Path.of(a[0]); Files.createDirectories(dir.resolve("twin")); arguments(); sequences(); Files.writeString(dir.resolve("list.txt"), LIST); System.out.println(count + " models"); }
}
