import java.nio.file.*;
import java.util.*;

/**
 * Writes models for several workers in which one of them sorts or lists an object that all of them have, while others look at it: `java ByOthers.java DIR`.
 *
 * After 24 steps with one state each there are 61 at once. Those with an even k look at the object. The one with k = 1 uses it, one level later, so in TLC with four workers there are nearly always some left that look at it afterwards. The code has another timing. So all endings that it has, with the first error
 * and the arguments in the lines above the states of a trace, have to be endings that TLC has, too: they are compared over several runs, see `Unsorted.ordered` and `Shared.never`.
 *
 * With `-Done=true` no model has an invariant that fails: with two errors close to each other, the code often reports the other one than TLC does, see `Run.others`. That still happens where both what the one state does and what the others look at can fail.
 *
 * `A`: the object is an argument of an action, which TLC only sorts later. `S`: it is a constant that TLC can't list, because a part of it has no end. `P`: the same, but another part has a name and is listed on the way. `list.txt` has a line for each model.
 */
public class ByOthers {
  static Path dir; static int count; static final StringBuilder LIST = new StringBuilder();
  /** The fields of the first ones stand in TLC's order, see `Order`; the last ones are for comparison: there TLC does everything. */
  static final String[] ARGS = {"[a |-> 2, b |-> 1]", "[a |-> 2, b |-> [x |-> 1, y |-> 2]]", "<<[a |-> 2, b |-> 1], 3>>", "[a |-> <<[x |-> 1]>>]", "[b |-> 1, a |-> 2]", "{3, 1, 2}"};
  static final String[] USES = {"@ = @", "@ \\in {@}", "Cardinality({@, <<>>}) > 0", "ToString(@) # \"\"", "TRUE"};
  static final String[] LOOKS = {"@", "<<@, k>>", "ToString(@)", "{@}", "@ = @", "@ \\in {@}", "@ = 5", "@ \\in {1}", "Cardinality({@, 1})", "1 \\in DOMAIN @", "Cardinality(DOMAIN @)", "@ + 1", "@ \\cup {1}", "Len(@)", "@[7]", "@.zz", "Head(<<@>>)", "[@ EXCEPT !.a = 3]", "@ \\in [a : {2}, b : {1}]", "@ \\in [{\"a\", \"b\"} -> 1..2]",
    "@ = (\"a\" :> 2 @@ \"b\" :> 1)", "@ @@ [c |-> 3]", "(CHOOSE y \\in {@} : TRUE)", "[i \\in 1..2 |-> @]", "(IF k > 40 THEN @ = 5 ELSE 1)", "(k = 60 /\\ 1 \\in DOMAIN @)", "(LET y == @ IN <<y, y>>)", "SubSeq(<<@, @>>, 1, 1)", "@ # {}", "{y \\in {@} : y = 1}",
    "@.a", "(@.a = 2 /\\ k > 4)", "Id(@)", "Id(@).a", "Pair(@, @)", "[c |-> @, d |-> k]", "(\\E y \\in {@, 1} : y = 1)", "(CHOOSE y \\in {<<>>, <<@>>} : y # <<>>)", "Cardinality({@, @, <<k>>})", "([i \\in {1} |-> @][1])", "(IF @ = Id(@) THEN k ELSE 0)", "UNION {{@}, {k}}"};
  static final String[] SETS = {"[a : Nat, b : {1, 2}]", "Nat \\X {1, 2}", "[a : {1}, b : Nat] \\cup [a : {2}, b : Nat]", "{0 - 1} \\cup Nat", "[a : Seq(1..2), b : {1}]"};
  static final String[] MEMBERS = {"[a |-> k, b |-> 1]", "<<k, 1>>", "[a |-> 2, b |-> k]", "k", "[a |-> <<1>>, b |-> 1]"};
  static final String[] LISTS = {"E = E", "Cardinality(E) > 1", "~IsFiniteSet(E)", "ToString(E) # \"\"", "(\\E x \\in E : x = x)", "E \\in {E}", "TRUE"};
  static final String[] SEES = {"# \\in E", "<<#>> \\in Seq(E)", "0 \\in E", "\"q\" \\in E", "{#} \\subseteq E", "{#} \\in SUBSET E", "IsFiniteSet(E)", "E = {1}", "(CHOOSE x \\in E : TRUE)", "E \\cap {#}", "{#, #} \\ E", "[i \\in 1..2 |-> #] \\in [1..2 -> E]", "(k = 60 /\\ 0 \\in E)", "(k = 60 /\\ Cardinality(E) = 1)", "ToString(E)"};

  /** `@` stands for the object, `@@` is the operator of TLC. */
  static String with(String s, String q) { return s.replace("@@", "\0").replace("@", q).replace("\0", "@@"); }
  /** E can't have a list, but TLC lists its part R on the way there, and R has a name: whoever goes through it can notice. */
  static final String[] AROUND = {"[a : R, b : Nat]", "[b : Nat, a : R]", "R \\X Nat", "[a : R, b : Nat] \\cup [c : Nat]", "[a : Seq(R), b : Nat]", "[c : [a : R], b : Nat]", "[a : SUBSET R, b : Nat]"};
  static final String[] MEETS = {"E = E", "E \\in {E}", "<<E, 1>> = <<E, 1>>"};
  static final String[] THROUGH = {"(IF ENABLED (o' \\in R /\\ (o'[1] = 5 \\/ o'[2] = n)) THEN 1 ELSE 2)", "(\\E x \\in R : (x[1] = 5 \\/ x[2] = n))", "(CHOOSE x \\in R : x[1] = 5 \\/ x[2] = n)", "(k = 60 /\\ \\E x \\in R : (x[1] = 5 \\/ x[2] = n))"};
  static void put(String what, String defs, String look, String use, String next, String inv) throws Exception {
    String m = "By" + count++; Files.writeString(dir.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"); LIST.append(m + " " + what + "\n");
    Files.writeString(dir.resolve(m + ".tla"), "---- MODULE " + m + " ----\n\\* workers: 4\nEXTENDS Integers, FiniteSets, Sequences, TLC\nOrder == [a |-> 0, b |-> 0, x |-> 0, y |-> 0]\nId(z) == z\nPair(z, w) == <<z, [t |-> w]>>\n" + defs + "VARIABLES n, k, o\nInit == n = 0 /\\ k = 0 /\\ o = 0\nUp == n < 24 /\\ n' = n + 1 /\\ k' = 0 /\\ o' = 0\nSpread == n = 24 /\\ n' = 25 /\\ k' \\in 0..60 /\\ o' = 0\n"
      + "Go == n = 25 /\\ k % 2 = 1 /\\ n' = 26 /\\ k' = k /\\ o' = 0\nUse(q) == n = 26 /\\ k % 2 = 1 /\\ n' = 27 /\\ k' = k /\\ o' = 0 /\\ (k = 1 => (" + use + "))\nLook(q) == n = 25 /\\ k % 2 = 0 /\\ n' = 99 /\\ k' = k /\\ o' = (" + look + ")\n" + next + "Inv == " + inv + "\n====\n");
  }
  public static void main(String[] a) throws Exception {
    dir = Path.of(a[0]); Files.createDirectories(dir); String[] invs = Boolean.getBoolean("one") ? new String[] {"TRUE"} : new String[] {"TRUE", "n # 99 \\/ k # 60", "n # 99 \\/ k # 0", "n # 27 \\/ k # 59"}; int i = 0;
    for (String g : ARGS) for (String u : USES) for (String l : LOOKS) { String v = invs[i++ % invs.length]; put("A " + g + " | " + u + " | " + l + " | " + v, "", with(l, "q"), with(u, "q"), "Next == Up \\/ Spread \\/ Go \\/ \\E r \\in {" + g + "} : Use(r) \\/ Look(r)\n", v); }
    for (int s = 0; s < SETS.length; s++) for (String u : LISTS) for (String l : SEES) { String v = invs[i++ % invs.length]; put("S " + SETS[s] + " | " + u + " | " + l + " | " + v, "E == " + SETS[s] + "\n", l.replace("#", MEMBERS[s]), u, "Next == Up \\/ Spread \\/ Go \\/ Use(0) \\/ Look(0)\n", v); }
    for (String e : AROUND) for (String u : MEETS) for (String l : THROUGH) put("P " + e + " | " + u + " | " + l + " | TRUE", "R == [{1} -> {5}] \\cup [{1} -> {3}]\nE == " + e + "\n", l, u, "Next == Up \\/ Spread \\/ Go \\/ Use(0) \\/ Look(0)\n", "TRUE");
    Files.writeString(dir.resolve("list.txt"), LIST); System.out.println(count + " models");
  }
}
