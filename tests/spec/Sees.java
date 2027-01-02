import java.nio.file.*; import java.util.*;
/**
 * Sees DIR SEED COUNT: random models in which a function that TLC may have kept as it was written gets to IsFiniteSet or IsInjective, or one that TLC has listed does. IsFiniteSet fails for the first kind and says TRUE for the second; IsInjective sorts the values of the first kind, and so it compares more of them.
 * On its way the function is a member of a set, a field, a value of another function, an argument, the result of an operator in Java, or it goes through a state; up to four of these, one in the other. So each rule of `Written` about what can be in a value has models that need it.
 * With `-Djar=true` IsInjective is the one of the CommunityModules, which have to be there then.
 */
public class Sees {
  static Random r; static int p(int n) { return r.nextInt(n); } static String of(String... l) { return l[p(l.length)]; } static int names; static boolean jar;
  /** The function gets into something and comes out of it again. `@` is the function, `~` a name of its own for each. */
  static final String[] WAYS = {
    "(CHOOSE ~ \\in {@} : TRUE)", "(CHOOSE ~ \\in {@, @} : TRUE)", "<<@, 1>>[1]", "Head(<<@>>)", "[a |-> @, b |-> n].a", "[~ \\in {1, 2} |-> @][1]", "[~ \\in 1..2 |-> @][2]", "(CHOOSE ~ \\in UNION {{@}} : TRUE)", "(CHOOSE ~ \\in {@} \\cup {@} : TRUE)", "(CHOOSE ~ \\in {@} \\cap {@} : TRUE)", "(CHOOSE ~ \\in {@} \\ {} : TRUE)",
    "(CHOOSE ~ \\in {@ : z~ \\in 1..2} : TRUE)", "(CHOOSE ~ \\in {z~ \\in {@} : TRUE} : TRUE)", "(CHOOSE ~ \\in (CHOOSE z~ \\in SUBSET {@} : z~ # {}) : TRUE)", "(CHOOSE ~ \\in [{1} -> {@}] : TRUE)[1]", "(CHOOSE ~ \\in [a : {@}, b : {n}] : TRUE).a", "(CHOOSE ~ \\in {@} \\X {1} : TRUE)[1]", "(CHOOSE <<~, z~>> \\in {<<@, 1>>} : TRUE)[1]", "(CHOOSE ~ \\in {z~ \\in {@} \\X {1} : TRUE} : TRUE)[1]",
    "[<<1, 2>> EXCEPT ![1] = @][1]", "[[a |-> <<0>>] EXCEPT !.a[1] = @].a[1]", "[[a |-> <<@>>] EXCEPT !.a[1] = @].a[1]", "[<<@, 1>> EXCEPT ![2] = 5][1]", "[[a |-> 1, b |-> 2] EXCEPT !.b = @].b", "[<<@>> EXCEPT ![1] = <<@>>[1]][1]", "(IF n > 100 THEN <<1>> ELSE @)", "(CASE n < 100 -> @ [] n > 100 -> 1)", "(LET ~  == @ IN ~)", "(LET ~(z) == @ IN ~(1))", "Id(@)", "Ap(Id, @)", "Ap(LAMBDA ~ : ~, @)", "Ap(LAMBDA ~ : <<~>>, @)[1]",
    "Append(<<>>, @)[1]", "(<<@>> \\o <<1>>)[1]", "SubSeq(<<1, @>>, 2, 2)[1]", "Tail(<<1, @>>)[1]", "SelectSeq(<<@>>, LAMBDA ~ : TRUE)[1]", "(1 :> @)[1]", "((1 :> @) @@ (2 :> n))[1]", "TLCEval(@)", "TLCEval(<<@>>)[1]", "(CHOOSE ~ \\in {<<@, 2>>, <<@, 1>>} : ~[2] = 1)[1]", "(CHOOSE ~ \\in {[a |-> @]} : TRUE).a", "<<<<@>>>>[1][1]", "[a |-> [b |-> @]].a.b", "(CHOOSE ~ \\in UNION {{<<@>>}} : TRUE)[1]", "Fst(<<@, n>>)", "Rec[1, @]", "(CHOOSE ~ \\in DOMAIN (@ :> 1) : TRUE)", "(CHOOSE ~ \\in DOMAIN [z~ \\in {@} |-> 1] : TRUE)" };
  /** Operators in Java that give back what they have got, or a part of it. The first ones are TLC's own. */
  static final String[] JAVA = {"SortSeq(<<@, @>>, LAMBDA ~, z~ : FALSE)[1]", "SortSeq(<<<<@, 1>>>>, LAMBDA ~, z~ : ~[2] < z~[2])[1][1]", "RandomElement({@})", "(CHOOSE ~ \\in BagToSet(SetToBag({@})) : TRUE)", "(CHOOSE ~ \\in BagToSet(SetToBag({@}) (+) EmptyBag) : TRUE)" };
  static final String[] JAR = {"SetToSeq({@})[1]", "FoldFunction(LAMBDA ~, z~ : ~, 0, <<@>>)", "FoldFunction(LAMBDA ~, z~ : ~[1], 0, <<<<@>>>>)", "FoldFunctionOnSet(LAMBDA ~, z~ : ~, 0, <<@>>, {1})", "FoldSet(LAMBDA ~, z~ : ~, 0, {@})", "FoldSet(LAMBDA ~, z~ : <<~, z~>>, 0, {@})[1]", "FoldSeq(LAMBDA ~, z~ : ~, 0, <<@>>)", "FoldLeft(LAMBDA ~, z~ : z~, 0, <<@>>)",
    "RemoveFirst(<<1, @>>, 1)[1]", "(CHOOSE ~ \\in Range(<<@>>) : TRUE)", "(CHOOSE ~ \\in (CHOOSE z~ \\in kSubset(1, {@}) : TRUE) : TRUE)", "FoldFunction(LAMBDA ~, z~ : @, 0, <<1>>)", "FoldFunction(LAMBDA ~, z~ : <<@>>, 0, <<1>>)[1]", "FoldFunctionOnSet(LAMBDA ~, z~ : ~, 0, [a |-> @], {\"a\"})", "FoldFunction(LAMBDA ~, z~ : IF ~ = 1 THEN @ ELSE z~, 0, <<2, 1>>)"};
  /** How the function is made. TLC keeps it if somebody has applied it before, if it uses itself, or if its domain has no list. */
  static String made() { return of("[x \\in 1..2 |-> x + n]", "[x \\in 1..2 |-> x + n]", "[x \\in {1, 2} |-> 1]", "[x \\in 1..3 |-> IF x < 3 THEN 1 ELSE \"a\"]", "[x \\in {1, 3, 2} |-> IF x < 3 THEN 1 ELSE \"a\"]", "[x \\in SUBSET {1} |-> 1]", "[x, y \\in 1..2 |-> x]", "[x \\in {1, 2} \\X {1} |-> n]", "<<1, 2>>", "[a |-> 1]"); }
  static String way(String x) { int n = 1 + p(4); if (p(6) == 0) n = 0; for (int i = 0; i < n; i++) x = (jar && p(3) == 0 ? JAR[p(JAR.length)] : p(12) == 0 ? JAVA[p(JAVA.length)] : WAYS[p(WAYS.length)]).replace("@@", "\0").replace("@", x).replace("\0", "@@").replace("~", "k" + names++); return x; }
  static String test(String x) { return p(3) == 0 ? "Inj(" + x + ")" : p(6) == 0 ? "Ap(IsFiniteSet, " + x + ")" : "IsFiniteSet(" + x + ")"; }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); r = new Random(Long.parseLong(a[1])); int n = Integer.parseInt(a[2]); jar = Boolean.getBoolean("jar");
    for (int m = 0; m < n; m++) {
      names = 0; String name = "Se" + a[1] + "x" + m, x = made(), use = of("f[1] = f[1]", "f = f", "TRUE", "DOMAIN f = DOMAIN f", "(f[CHOOSE z \\in DOMAIN f : TRUE] = 1 \\/ TRUE)", "(f[CHOOSE z \\in DOMAIN f : TRUE] = 1 \\/ TRUE)"), w = way("f"), e;
      switch (p(6)) {
        case 0: e = "(LET f[x \\in 0..2] == IF x = 0 THEN n ELSE f[x - 1] + 1 IN " + (p(2) == 0 ? "(f[1] > 0) /\\ " : "") + test(w) + ")"; break;
        case 1: e = "Arg(" + x + ")"; break;
        case 2: e = "(\\E f \\in {" + x + "} : (" + use + ") /\\ " + test(w) + ")"; break;
        case 3: e = "(\\A f \\in " + of("[1..2 -> {1, n}]", "[1..2 -> {1, n}]", "{v}", "[{1} -> {n}]") + " : (" + use + ") /\\ (" + test(w) + " \\/ TRUE))"; break;
        case 4: e = "(LET g == " + of("[x \\in 1..2 |-> x]", "[a |-> " + x + "]", "{" + x + "}", x) + " f == " + of("g", "g", "[g EXCEPT ![1] = 7]", "(IF n > 5 THEN g ELSE " + x + ")") + " IN (" + use + ") /\\ " + test(w) + ")"; break;
        default: e = "(LET f == " + x + " IN (" + use + ") /\\ " + test(w) + ")";
      }
      String next = p(3) == 0 ? "(LET f == " + made() + " IN " + (p(2) == 0 ? "IF f[CHOOSE z \\in DOMAIN f : TRUE] = 1 THEN " + way("f") + " ELSE f" : way("f")) + ")" : p(4) == 0 ? "[x \\in SUBSET {n} |-> x]" : of("n", "<<n>>", "{n}");
      StringBuilder t = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, Bags" + (jar ? ", Functions, FiniteSetsExt, SequencesExt" : "") + "\nVARIABLES n, v\nId(z) == z\nAp(F(_), z) == F(z)\nFst(z) == z[1]\nRec[i \\in 0..1, z \\in Nat] == IF i = 0 THEN z ELSE Rec[i - 1, z]\n" + (jar ? "Inj(z) == IsInjective(z)\n" : "Inj(z) == IsFiniteSet(z) /\\ \\A i, j \\in DOMAIN z : z[i] = z[j] => i = j\n"));
      if (w.contains("Rec[")) t = new StringBuilder(t.toString().replace("z \\in Nat", "z \\in {<<1, 2>>, <<1, 1>>}")); if (e.startsWith("Arg")) t.append("Arg(f) == (" + use + ") /\\ " + test(w) + "\n"); if (p(3) == 0 && !e.contains("\\in {v}")) e = "(" + test(way("v")) + " \\/ v = v) /\\ " + e; int from = p(4); boolean act = p(3) == 0;
      t.append("Init == n = 0 /\\ v = " + of("0", "<<1>>", "<<1>>") + "\nNext == n < 6 /\\ n' = n + 1 /\\ v' = " + next + (act ? " /\\ (n < " + from + " \\/ (" + of(e, e, "~(" + e + ")") + "))" : "") + "\nInv == " + (act ? "n < 40" : "n < " + from + " \\/ (" + e + ")") + "\n====\n");
      Files.writeString(d.resolve(name + ".tla"), t); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
