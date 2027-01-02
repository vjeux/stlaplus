import java.nio.file.*; import java.util.*;
/**
 * Settled DIR: constants that somebody sorts or lists, and who can tell. TLC has one object for each constant definition. It sorts that one when the definition gets its value, and lists a set in it when somebody compares it. An expression that goes through the constant finds something else before and behind that. Several answers are kept here, and each has to be one from the right side: of a constant that the
 * configuration replaces (`Steady`), of a filter (`Again`), of calls and loops (`Answers`), and of `TLCEval`.
 *
 * Each model has a constant that is written out of order or with a member twice, somebody who looks at it, a way in which he comes to it, and somebody else who compares it: nobody, a definition in front of it or behind it, an ASSUME, the same expression, or the fourth state. The order in the module counts as well, because TLC works the definitions out in it. What comes out stands in a variable, and
 * the last state violates an invariant: so the whole trace is compared. In 1.58.0, the models for replaced constants and filters were different from TLC.
 *
 * DIR/list.txt has the axes, for `Checked.java` with `-Dleast=5` and for `Gaps.java`:
 *
 *   java tests/spec/Settled.java /tmp/settled && java -Dleast=5 tests/spec/Checked.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/settled
 */
public class Settled {
  /** Name, the constant B, who compares it with himself. */
  static final String[][] VALUES = {{"bag", "(5 :> 1) @@ (3 :> 1)"}, {"bag3", "(5 :> 2) @@ (3 :> 1) @@ (4 :> 1)"}, {"cupbag", "SetToBag({5}) (+) SetToBag({3, 4})"}, {"cup", "[a : {2, 0}, b : {1}] \\cup [a : {0}, b : {0, 1}]"}, {"cap", "([a : {2, 0}, b : {1}] \\cup [a : {0}, b : {0, 1}]) \\cap [a : 0..2, b : 0..1]"}, {"cupinside", "<<[a : {2, 0}, b : {1}] \\cup [a : {0}, b : {0, 1}], 1>>"}, {"unionfield", "[s |-> UNION {[a : {2, 0}, b : {1}], [a : {0}, b : {0, 1}]}]"},
    {"record", "([b |-> 2, a |-> 1] :> 7)"}, {"setofrecords", "({[b |-> 2, a |-> 1]} :> 7)"}, {"tuple", "(<<[b |-> 2, a |-> 1], 5>> :> 7)"}, {"setvalues", "(5 :> {1, 2}) @@ (3 :> {1})"}};
  private static final String APPEND = "LAMBDA p, q : Append(q, p), <<>>", PAIR = "LAMBDA p, q : <<p, q>>, <<>>", FIRST = "LAMBDA p, q : IF q = 0 THEN p ELSE q, 0";
  /** For which values (a pattern), name, the expression over B. */
  static final String[][] LOOKS = {
    {"bag.*|cupbag", "foldbagfirst", "FoldBag(" + FIRST + ", B)"}, {"bag.*|cupbag", "foldbag", "FoldBag(" + PAIR + ", B)"}, {"bag.*|cupbag", "mapthenfoldbag", "MapThenFoldBag(" + FIRST + ", LAMBDA z : z, LAMBDA s : CHOOSE z \\in s : TRUE, B)"}, {"bag.*|cupbag", "foldfunction", "FoldFunction(LAMBDA p, q : 2 * q + p, 0, B)"}, {"bag.*|cupbag", "bagofall", "BagOfAll(LAMBDA p : IF p = 3 THEN {1, 2} ELSE {2, 1}, B)"}, {"bag.*|cupbag", "sumbag", "SumBag(B)"}, {"bag.*|cupbag", "bagcup", "B (+) B"},
    {"cup|cap", "foldset", "FoldSet(" + APPEND + ", B)"}, {"cup|cap", "foldcount", "FoldSet(LAMBDA p, q : q + 1, 0, B)"}, {"cup|cap", "reduceset", "ReduceSet(LAMBDA p, q : Append(q, p), B, <<>>)"}, {"cup|cap", "settoseq", "SetToSeq(B)"}, {"cup|cap", "cardinality", "Cardinality(B)"}, {"cup|cap", "map", "{z.a : z \\in B}"}, {"cupinside", "foldset", "FoldSet(" + APPEND + ", B[1])"}, {"unionfield", "foldset", "FoldSet(" + APPEND + ", B.s)"},
    {"setvalues", "foldfunction", "FoldFunction(" + APPEND + ", B)"}, {"setvalues", "foldonset", "FoldFunctionOnSet(" + APPEND + ", B, DOMAIN B)"}, {"bag.*|cupbag|setvalues", "isinjective", "IsInjective(B)"}, {"record|setofrecords|tuple", "domain", "DOMAIN B"}, {"record|setofrecords|tuple", "domaintext", "ToString(DOMAIN B)"}, {".*", "text", "ToString(B)"}, {".*", "textinside", "ToString(<<B, {B}>>)"}};
  /** Name, whether it needs the CONSTANT First and what the configuration says, definitions (§ is the look, B the constant), what the state gets. */
  static final String[][] WAYS = {
    {"direct", "", "", "§"}, {"declared", "CONSTANT First\n", "Folded == §\n", "First", "CONSTANT First <- Folded"}, {"defined", "First == 0\n", "Folded == §\n", "First", "CONSTANT First <- Folded"}, {"two", "CONSTANTS First, Second\n", "Folded == §\n", "<<First, Second, First>>", "CONSTANTS First <- Folded\n  Second <- Folded"}, {"chain", "CONSTANTS First, Second\n", "Folded == §\nOver == <<First, 1>>\n", "Second", "CONSTANTS First <- Folded\n  Second <- Over"}, {"chainback", "CONSTANTS First, Second\n", "Folded == §\nOver == <<First, 1>>\n", "Second", "CONSTANTS Second <- Over\n  First <- Folded"},
    {"operator", "CONSTANT Op(_)\n", "OpIs(k) == <<k, §>>\n", "Op(1)", "CONSTANT Op <- OpIs"}, {"instance", "", "Folded == §\n---- MODULE Inner ----\nCONSTANT First\nText == First\n====\nI == INSTANCE Inner WITH First <- Folded\n", "I!Text"}, {"let", "CONSTANT First\n", "Folded == §\n", "LET t == First IN <<t, t>>", "CONSTANT First <- Folded"}, {"both", "CONSTANT First\n", "Folded == <<§, B = B, §>>\n", "First", "CONSTANT First <- Folded"},
    {"argument", "", "F(k) == <<k, k + 1, k + 2, §>>\n", "F(1)"}, {"argumentboth", "", "F(k) == <<k, k + 1, §, B = B, §>>\n", "F(1)"}, {"recursive", "", "RECURSIVE R(_)\nR(k) == IF k = 0 THEN § ELSE R(k - 1)\n", "R(3)"}, {"function", "", "G == [x \\in SUBSET (1..3) |-> §]\n", "G[{1}]"}, {"loop", "", "", "{<<x, §>> : x \\in 1..40}"}, {"loopboth", "", "", "[x \\in 1..40 |-> <<§, B = B>>]"}, {"evaluated", "", "T == TLCEval(§)\n", "T"}, {"evaluatedhere", "", "", "TLCEval(§)"}, {"choose", "", "", "CHOOSE x \\in {<<y, §>> : y \\in {3, 2, 1}} : B = B"},
    {"filter", "", "Was == TLCEval(§)\nK == {x \\in SUBSET {1, 2, 3} : <<§, 1>> = Was \\/ Cardinality(x) < 2}\n", "{Cardinality(x) : x \\in K}"}, {"filterboth", "", "K == {x \\in SUBSET {1, 2, 3} : IF 1 \\in x THEN B = B ELSE § = @}\n", "{Cardinality(x) : x \\in K}"}, {"filterand", "", "K == {x \\in SUBSET {1, 2, 3} : § = @ /\\ B = B}\n", "{Cardinality(x) : x \\in K}"}};
  /** Who else compares B. */ static final String[] WHO = {"nobody", "front", "behind", "assume", "late"};
  /** What the look finds first, as far as it is known: for the filters whose condition asks for that. */
  private static String first(String value, String look) { return switch (value + " " + look) { case "record text" -> "\"([b |-> 2, a |-> 1] :> 7)\""; case "setofrecords text" -> "\"({[b |-> 2, a |-> 1]} :> 7)\""; case "tuple text" -> "\"(<<[b |-> 2, a |-> 1], 5>> :> 7)\""; case "cup foldcount" -> "4"; case "bag foldbagfirst" -> "5"; case "bag foldbag" -> "<<3, <<5, <<>>>>>>"; default -> null; }; }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); StringBuilder list = new StringBuilder(); int i = 0;
    for (String[] v : VALUES) for (String[] l : LOOKS) if (v[0].matches(l[0])) for (String[] w : WAYS) for (String who : WHO) {
      String one = first(v[0], l[1]); if (w[2].contains("@") && one == null) continue; String n = "Settled" + i++, b = "B == " + v[1] + "\n", look = l[2], lists = "E == B = B\n", defs = w[2].replace("@", String.valueOf(one)).replace("§", look), use = w[3].replace("§", look);
      String t = "---- MODULE " + n + " ----\nEXTENDS Integers, Sequences, FiniteSets, Bags, TLC, FiniteSetsExt, SequencesExt, Functions, BagsExt\nNames == [a |-> 0, b |-> 0]\n" + w[1] + b + (who.equals("front") ? lists : "") + defs + (who.equals("behind") ? lists : who.equals("assume") ? "ASSUME B = B\n" : "")
        + "VARIABLES n, out\nInit == n = 0 /\\ out = (" + use + ")\nNext == n < 6 /\\ n' = n + 1 /\\ out' = (" + (who.equals("late") ? "IF n = 3 THEN B = B ELSE " : "") + use + ")\nInv == n # 6\n====\n";
      Files.writeString(d.resolve(n + ".tla"), t); Files.writeString(d.resolve(n + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n" + (w.length > 4 ? w[4] + "\n" : "")); list.append(n).append(" value=").append(v[0]).append(" look=").append(l[1]).append(" way=").append(w[0]).append(" who=").append(who).append('\n');
    }
    Files.writeString(d.resolve("list.txt"), list.toString()); System.out.println(i + " models: " + VALUES.length + " constants, " + LOOKS.length + " who look, " + WAYS.length + " ways, " + WHO.length + " who compare");
  }
}
