import java.nio.file.*; import java.util.*;
/**
 * ByValue DIR SEED COUNT: models in which an operator gets sets and functions that are made from the state, mostly filters over sets that TLC keeps as they were written (`{p \in S \X S : p[1] < x}`), and asks many things of them: how many members they have, whether something holds for all or for one of them, what they are together with others, all subsets, functions over them,
 * whether something is in them that TLC can't compare with their members, whether they are finite. The names are used once, several times, never or only for some states, inside of other names of a LET, in the next state and inside of ENABLED. A condition can fail for some states. Some sets have members in another order than TLC's, equal members that are written in two ways,
 * or so many that they don't fit into bits. The result stands in the next state, sometimes with one of the sets in it, or an invariant looks at it.
 * Every second model has one of the situations in which it makes a difference whether somebody has a filter or only its members (`special`): something that TLC can't compare is looked for in an empty filter, the filter gets into the answer and is asked behind it, a list and a filter with the same members stand in the same place, ENABLED or the next state is in it, a function is applied before
 * somebody asks whether it is finite.
 * With `-Djar=true` they also use folds of the CommunityModules, which go through a set in the order that it has; the jar has to be there then.
 *
 * Run them with `-Dstla.compile.values=2`: then the compiler asks TLC's evaluator about the values of these names wherever that is possible, see `Compiler.valued`. And with `-Dstla.compile.way=2`, so that it asks about whole operators.
 */
public class ByValue {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  /** What the members of a set are. */ static final int NUM = 0, PAIR = 1, SUB = 2, FCN = 3, REC = 4; static boolean fails, jar, large, orders; static int names; static List<String> defs;
  static String low() { return p("0", "1", "2", "x", "x", "y", "(x - y)", "Len(q)"); }
  static String small() { return p("S", "S", "0..x", "{0, y}", "{1, 2}", "{x, y}", "0..2", "1..y", fails && one(3) ? "Tail(q)" : "S"); }
  /** A set that TLC keeps as it was written, but for numbers. */
  static String base(int k) {
    if (large && k == PAIR && one(2)) return "((0..(x + 20)) \\X (0..(y + 16)))"; if (large && k == REC && one(2)) return "[a : 0..(x + 18), b : 0..18]";
    if (orders && one(2)) switch (k) { case PAIR: return p("(({2} \\X S) \\cup (S \\X {0, y}))", "((S \\X {2}) \\cup (S \\X S))", "(({1} \\X {1..2}) \\cup ({1} \\X {{1, 2}, 0..1}))"); case REC: return "([a : {2}, b : {0, 1}] \\cup [a : S, b : {0}])"; case SUB: return "((SUBSET {2}) \\cup (SUBSET S))"; case FCN: return "([1..2 -> {2, 1}] \\cup [1..2 -> S])"; default: }
    switch (k) { case NUM: return small(); case PAIR: return p("(" + small() + " \\X " + small() + ")", "(S \\X S)", "Pairs", "Half", "(IF y = 0 THEN S \\X S ELSE {})"); case SUB: return p("SUBSET S", "SUBSET " + (one(2) ? "S" : "(0..x)"), "Subs"); case FCN: return p("[1..2 -> S]", "[1..2 -> " + small() + "]", "Fcns", "[S -> {0, 1}]"); default: return p("[a : S, b : {0, 1}]", "[a : " + small() + ", b : {0}]", "Recs"); }
  }
  /** A number that a member has. */
  static String of(int k, String v) { switch (k) { case NUM: return v; case PAIR: return v + p("[1]", "[2]", "[1]"); case SUB: return "Cardinality(" + v + ")"; case FCN: return v + p("[1]", "[2]", "[1]"); default: return v + p(".a", ".b"); } }
  static String lit(int k) { switch (k) { case NUM: return low(); case PAIR: return p("<<1, 0>>", "<<x, y>>", "<<0, 0>>"); case SUB: return p("{}", "{1}", "{0, x}", "0..1"); case FCN: return p("<<1, 0>>", "[i \\in 1..2 |-> x]", "[i \\in S |-> 0]"); default: return p("[a |-> 1, b |-> 0]", "[a |-> x, b |-> 0]"); } }
  /** Something that can't be a member, and that TLC can compare with some members, with none, or only with the set below. */
  static String other(int k) { switch (k) { case NUM: return p("7", "\"a\""); case PAIR: return p("<<{}, 1>>", "<<{}, 1>>", "<<1, {}>>", "<<0, 1, 2>>", "<<>>", "[a |-> 1]"); case SUB: return p("{7}", "{\"a\"}", "7"); case FCN: return p("<<{}, 1>>", "<<1, {}>>", "<<1>>", "7"); default: return p("[a |-> {}, b |-> 0]", "[a |-> 1]", "[b |-> 0, c |-> 1]"); } }
  static String cond(int k, String v, int d) {
    if (d > 0 && one(3)) return "(" + cond(k, v, d - 1) + p(" /\\ ", " \\/ ") + cond(k, v, d - 1) + ")";
    switch (r.nextInt(9)) { case 0: return p("TRUE", "x > 1", "y = 0", "q # <<>>"); case 1: return v + p(" # ", " = ") + lit(k); case 2: if (fails) return p("q[" + of(k, v) + "] = 1", "q[y] = " + of(k, v), "Head(q) # " + of(k, v)); return of(k, v) + " # 1"; case 3: return "~(" + of(k, v) + " = " + low() + ")"; case 4: return "\\E i \\in S : i " + p(">", "=") + " " + of(k, v); default: return of(k, v) + p(" < ", " # ", " = ", " > ", " <= ") + low(); }
  }
  /** A set of members of a kind. */
  static String set(int k, int d) {
    String n = "z" + names++;
    switch (r.nextInt(d <= 0 ? 6 : 13)) {
      case 0: return base(k);
      case 6: return "(" + set(k, d - 1) + " \\cup " + set(k, d - 1) + ")";
      case 7: return "(" + set(k, d - 1) + p(" \\cap ", " \\ ") + set(k, d - 1) + ")";
      case 8: return "{" + n + " \\in " + set(k, d - 1) + " : " + cond(k, n, 1) + "}";
      case 9: return "(IF " + p("x > 1", "y = 0", "q = <<>>") + " THEN " + set(k, d - 1) + " ELSE " + set(k, d - 1) + ")";
      case 10: return "{" + lit(k) + ", " + lit(k) + "}";
      case 11: return "UNION {" + set(k, d - 1) + ", " + set(k, d - 1) + "}";
      case 12: return "(LET " + n + " == " + set(k, d - 1) + " IN {t \\in " + n + " : " + cond(k, "t", 0) + "})";
      default: if (k == PAIR && one(4)) return "{<<i, j>> \\in " + base(k) + " : i" + p(" < ", " # ", " + 1 = ") + p("j", "x", "y") + "}"; return "{" + n + " \\in " + base(k) + " : " + cond(k, n, 1) + "}";
    }
  }
  /** How many functions from 1..j to a set there are, for a small set: so many that TLC goes through all of them, and there is no code for it. */
  static String many(String e, String j) { return "(IF Cardinality(" + e + ") < 7 THEN " + "UNION {[1..j -> " + e + "] : j \\in " + j + "} ELSE {})"; }
  /** Something that is asked of a set with a name; `f`: another set of the same kind, `n`: a number, `g`: a function of 1 and 2. */
  static String use(String e, int k, String f, String n, String g, int d) {
    String v = "w" + names++;
    switch (r.nextInt(d > 0 ? 36 : 29)) {
      case 0: return "Cardinality(" + e + ")"; case 1: return "(\\A " + v + " \\in " + e + " : " + cond(k, v, 1) + ")"; case 2: return "(\\E " + v + " \\in " + e + " : " + cond(k, v, 1) + ")"; case 3: return "{" + of(k, v) + " : " + v + " \\in " + e + "}"; case 4: return "{" + v + " \\in " + e + " : " + cond(k, v, 1) + "}";
      case 5: return "(CHOOSE " + v + " \\in " + e + " : " + (one(2) ? "TRUE" : cond(k, v, 0)) + ")"; case 6: return "(" + e + p(" = {}", " = " + f, " # " + f, " \\subseteq " + f) + ")"; case 7: return "(" + lit(k) + p(" \\in ", " \\notin ") + e + ")"; case 8: return "(" + e + p(" \\cup ", " \\cap ", " \\ ") + f + ")"; case 9: return "UNION {{" + v + "} : " + v + " \\in " + e + "}";
      case 10: return "Cardinality(" + many(e, "0..1") + " \\cup " + many(f, "0..2") + ")"; case 11: return many(e, "0.." + p("1", "2")); case 12: return "{" + v + " \\in " + many(e, "0..2") + " : Len(" + v + ") > " + n + "}"; case 13: return "(IF Cardinality(" + e + ") < 9 THEN Cardinality(SUBSET " + e + ") ELSE 0)"; case 14: return "(IF Cardinality(" + e + ") < 20 THEN " + e + " \\X {n, 1} ELSE 0)".replace("n,", n + ","); case 15: return "[" + v + " \\in " + e + " |-> " + of(k, v) + " + " + n + "]";
      case 16: return "Sum" + k + "(" + e + ")"; case 17: return "IsFiniteSet(" + e + ")"; case 18: return e; case 19: return "{" + v + " \\in SUBSET " + e + " : Cardinality(" + v + ") = " + n + "}"; case 20: return "{<<" + v + ", u>> \\in " + e + " \\X " + f + " : " + of(k, v) + " = " + of(k, "u") + "}";
      case 21: case 22: return "(" + other(k) + p(" \\in ", " \\notin ") + e + ")"; case 23: return p("IsFiniteSet(" + g + ")", "<<" + g + "[1], IsFiniteSet(" + g + ")>>", g + "[" + n + "]", "DOMAIN " + g, "{" + g + "[i] : i \\in DOMAIN " + g + "}", "[" + g + " EXCEPT ![1] = " + n + "]"); case 24: return "<<" + g + "[1], " + g + ">>"; case 25: return "Cardinality([{1, 2} -> " + e + "])";
      case 26: return "Cardinality(" + p("{0}", "S") + " \\X " + e + ")"; case 27: case 28: return !jar ? "<<" + e + ", " + n + ">>" : p("FoldSet(LAMBDA a, b : <<a, b>>, 0, " + e + ")", "FoldSet(LAMBDA a, b : <<a, b>>, 0, " + e + ")", "FoldFunction(LAMBDA a, b : <<a, b>>, 0, [i \\in " + e + " |-> i])", "FoldFunctionOnSet(LAMBDA a, b : <<a, b>>, 0, [i \\in " + e + " |-> i], " + e + ")", "MapThenFoldSet(LAMBDA a, b : <<a, b>>, 0, LAMBDA a : a, LAMBDA t : CHOOSE a \\in t : TRUE, " + e + ")");
      case 29: return "(IF " + n + " > 1 THEN " + use(e, k, f, n, g, d - 1) + " ELSE " + p("0", "{}", "FALSE") + ")"; case 30: return "<<" + use(e, k, f, n, g, d - 1) + ", " + use(p(e, f), k, e, n, g, d - 1) + ">>"; case 31: return "(LET " + v + " == {t \\in " + p(e, f, "(" + e + " \\cap " + f + ")") + " : " + cond(k, "t", 1) + "} IN " + use(v, k, e, n, g, d - 1) + ")";
      case 32: return "<<" + use(e, k, f, n, g, d - 1) + ", " + use(f, k, e, n, g, d - 1) + ">>";
      default: { String o = "Op" + defs.size(); defs.add(""); String b = use("A", k, "B", "c", "h", d - 1); defs.set(Integer.parseInt(o.substring(2)), o + "(A, B, c, h) == " + b); return o + "(" + e + ", " + f + ", " + n + ", " + g + ")"; }
    }
  }
  /** A set of pairs, a condition for one, something that TLC can't compare with one or that is none, and a test in front of a body: with that one the compiler asks about the whole operator in its last way. */
  static String pairs() { return p("(S \\X S)", "(S \\X S)", "(S \\X {0, 1})", "({2, 1} \\X S)", "Pairs", "((S \\X S) \\ (S \\X {1}))", "((S \\X S) \\cap (S \\X {0, 2}))"); }
  static String less(String v) { return p(v + "[1] < x % 4", v + "[1] < x % 4", v + "[1] + " + v + "[2] < x % 5", v + "[2] < y", v + "[1] < y /\\ " + v + "[2] # x % 3", v + "[1] = x % 3 /\\ " + v + "[2] < y"); }
  static String odd() { return p("<<{}, 1>>", "<<{}, 1>>", "<<1, {}>>", "<<\"a\", 1>>", "<<0, 1, 2>>", "<<1, 1>>"); } static String filter(String v) { return "{" + v + " \\in " + pairs() + " : " + less(v) + "}"; }
  static String test(String n, String other) { return "IF {i \\in {" + n + "} : i > 90} # {} THEN " + other + " ELSE "; }
  /** Definitions, and what `o` gets; and what x and y get if that isn't what they had. */
  static String[] special() {
    String n = p("1", "1", "2"), sum = p("Sum(E, 1)", "Sum(E, 1)", "Cardinality(E \\X {1, 2})", "Cardinality(SUBSET E)"), t = test("n", "0"), in = odd() + p(" \\in ", " \\notin ") + "E";
    switch (r.nextInt(jar ? 18 : 15)) {
      case 0: return new String[] {"Top(E, n) == " + t + (one(2) ? "<<" + in + ", " + sum + ">>" : "<<" + sum + ", " + in + ">>"), "Top(" + filter("p") + ", " + n + ")"};
      case 1: return new String[] {"Top(E, n) == " + t + "<<" + in + ", " + sum + ">>", "<<Top({p \\in {<<y, 0>>, <<y, 1>>} \\cup {<<i, 2>> : i \\in S} : p[1] < x % 4}, 1), Top({p \\in S \\X S : p[1] < x % 4}, 1)>>"};
      case 2: return new String[] {"AllP == {<<i, j>> : i \\in S, j \\in S}\nTop(E, n) == " + t + "<<" + in + ", " + sum + ">>", "<<Top({p \\in {r \\in AllP : y < 9} : p[1] < x % 4}, 1), Top({p \\in S \\X S : p[1] < x % 4}, 1)>>"};
      case 3: { boolean l = one(2); return new String[] {"Give(E, n) == " + test("n", l ? "<<>>" : "{}") + "IF Sum(E, n) > 90 THEN " + (l ? "<<{}>>" : "{}") + " ELSE " + (l ? "<<E, n>>" : "E"), "<<" + odd() + " \\in Give(" + filter("p") + ", 1)" + (l ? "[1]" : "") + ">>"}; }
      case 4: return new String[] {"No == (SUBSET (Nat \\cap Int)) \\X {}\nTop(E, n) == " + t + "<<IsFiniteSet(E), Sum(E, 1)>>", "Top(" + (one(2) ? "{f \\in No : x > y}" : filter("p")) + ", 1)"};
      case 5: return new String[] {"Fns(E, n) == UNION {[1..j -> E] : j \\in 0..n}\nTop(E, n) == " + t + p("Cardinality(Fns(E, 1) \\cup Fns(E', 1))", "<<Sum(E, 1), Sum(E', 1)>>", "Cardinality(E \\X E')", "(E = E')"), "<<Top(" + filter("p") + ", 1)>>", "x' = (x + 1) % 8 /\\ y' = (y + x) % 3"};
      case 6: { String f = "ENABLED (x' = " + r.nextInt(3) + " /\\ y' = 0 /\\ UNCHANGED <<q, w, o>> /\\ Sum(E, 1) > " + (1 + r.nextInt(6)) + ")"; return new String[] {"Top(E, n) == " + t + (one(2) ? "<<Sum(E, 1), " + f + ">>" : "(LET F == " + f + " IN <<Sum(E, 1), F>>)"), "Top({p \\in S \\X S : p[1] < x' % 4}, 1)", "x' = (x + 1) % 8 /\\ y' = y"}; }
      case 7: return new String[] {"Cond(E, n) == " + test("n", "FALSE") + "Sum(E, 1) > " + r.nextInt(4) + " /\\ IsFiniteSet(" + p("[j \\in 1..2 |-> n]", "E", "<<n>>") + ")", "<<(IF Cond(" + filter("p") + ", 1) THEN <<5, 6>> ELSE <<7>>)[1]>>"};
      case 8: return new String[] {"Top(E, n) == " + t + "<<" + sum + ", " + p("n", "E", "Cardinality(E)") + ">>", "<<Top({q2 \\in " + filter("p") + " : " + less("q2") + "}, 1)>>"};
      case 9: return new String[] {"Top(E, F, n) == " + t + "<<Sum(E, 1), " + p("Sum(F, 1)", "Cardinality(E \\ F)", "E \\subseteq F", "E = F", "Sum(F, 1)") + ">>", "Top(" + filter("p") + ", " + filter("p") + ", 1)"};
      case 10: return new String[] {"Top(E, n) == " + t + "<<Cardinality(UNION {[1..j -> E] : j \\in 0..1}), \\E p \\in E : p[1] > p[2] + n>>", "Top({p \\in ((0..(x + 20)) \\X (0..16)) : p[1] > y + " + (13 + r.nextInt(5)) + "}, 1)"};
      case 11: return new String[] {"Top(E, n) == LET F == {p \\in E : p[1] < n} IN " + p("{Sum(F, i) : i \\in 0..1}", "<<Sum(F, 1), Sum(E, 1)>>", "{" + odd() + " \\in F : i \\in 0..Sum(E, 1)}"), "<<Top(" + filter("p") + ", x % 3)>>"};
      case 12: case 13: return new String[] {"Top(E, F, n, g) == " + t + p("<<<<E, n>>, <<g[1], IsFiniteSet(g)>>>>", "<<g[1], Sum(E, 1), IsFiniteSet(g)>>", "<<IsFiniteSet(g), Sum(E, 1), g[1]>>", "<<g[n], Sum(F, 1), DOMAIN g>>", "<<Sum(E, 1), g>>"), "<<Top({z3 \\in S : z3 = y}, UNION {{z5 \\in S : z5 <= (x - y)}, {z6 \\in 0..2 : z6 > y}}, 1, " + p("[i \\in {1, 2} |-> IF i = 2 THEN \"a\" ELSE x]", "[i \\in 1..2 |-> x]", "[i, j \\in 1..2 |-> x]", "<<x, y>>") + ")>>"};
      case 14: return new String[] {"RECURSIVE R(_, _)\nR(E, k) == IF k = 0 THEN 0 ELSE LET F == {p \\in E : p[1] < k} IN Sum(F, 1) + (10 * R(F, k - 1))", "<<R(" + filter("p") + ", 3)>>"};
      default: return new String[] {"Top(E, n) == " + t + p("FoldSet(LAMBDA a, b : <<a, b>>, 0, E)", "FoldSet(LAMBDA a, b : <<a, b>>, 0, E)", "FoldFunction(LAMBDA a, b : <<a, b>>, 0, [i \\in E |-> i])"), "<<Top({p \\in " + p("(({2} \\X S) \\cup (S \\X {0, 1}))", "((S \\X {2, 1}) \\cup (S \\X S))", "UNION {{2} \\X S, S \\X {0, 1}}", pairs()) + " : p[1] + p[2] + " + p("(x % 3)", "x") + " >= y}, 1)>>"};
    }
  }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]); jar = Boolean.getBoolean("jar");
    for (int i = 0; i < count; i++) {
      r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L); names = 0; defs = new ArrayList<>(); fails = one(4); large = one(6); orders = one(3); boolean prints = one(20); String name = "Val" + seed + "x" + i; int k = one(6) ? NUM : 1 + r.nextInt(4);
      if (i % 2 == 1) {
        String[] m = special(); Files.writeString(d.resolve(name + ".tla"), "---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC" + (jar ? ", FiniteSetsExt" : "") + "\nVARIABLES x, y, q, o, w\nS == 0..2\nPairs == S \\X S\nSum(E, n) == Cardinality(UNION {[1..j -> E] : j \\in 0..n})\n" + m[0] + "\nInit == x \\in " + p("0..7", "0..7", "{0, 4, 8, 12}") + " /\\ y \\in 0..2 /\\ q \\in {<<>>, <<1>>} /\\ o = <<>> /\\ w = " + p("0", "{p \\in S \\X S : p[1] < y}") + "\nNext == o = <<>> /\\ " + (m.length > 2 ? m[2] : "UNCHANGED <<x, y>>") + " /\\ UNCHANGED <<q, w>> /\\ o' = " + m[1] + "\n====\n");
        Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); continue;
      }
      boolean both = one(6), can = !both && one(8); // the sets in the present state and in the next one; ENABLED around it
      String body = use("E", k, "F", "n", "g", 2), e = set(k, 2), f = set(k, 1), fcn = p("[i \\in 1..2 |-> x + i]", "[i \\in {1, 2} |-> IF i = 2 THEN \"a\" ELSE x]", "<<x, y>>", "[i, j \\in 1..2 |-> x]", "[i \\in {2, 1} |-> y]", "q"), more = ", " + low() + ", " + fcn + ")", call = "Top(" + e + ", " + f + more;
      if (prints) call = "Top({z \\in " + base(k) + " : PrintT(<<\"p\", x>>)}, " + f + more; if (one(4)) call = "(LET G == " + e + " H == " + (one(2) ? "G" : f) + " IN Top(G, H" + more + ")"; if (one(6)) call = "(LET R == " + call + " IN <<R, " + other(k) + " \\in {R}, R>>)"; if (one(8) && !call.startsWith("(")) call = "(LET R == " + call + " IN IF R = {} THEN 0 ELSE <<" + other(k) + " \\in R, R>>)";
      StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC" + (jar ? ", FiniteSetsExt" : "") + "\nVARIABLES x, y, q, o, w\nS == 0..2\nPairs == S \\X S\nHalf == {p \\in S \\X S : p[1] # 1}\nSubs == SUBSET {1, 2}\nFcns == [1..2 -> S]\nRecs == [a : S, b : {0, 1}]\n");
      for (int j = 0; j < 5; j++) s.append("RECURSIVE Sum" + j + "(_)\nSum" + j + "(T) == IF T = {} THEN 0 ELSE LET t == CHOOSE t \\in T : TRUE IN " + (j == 0 ? "t" : j == 2 ? "Cardinality(t)" : j == 4 ? "t.a" : "t[1]") + " + Sum" + j + "(T \\ {t})\n");
      for (int j = defs.size() - 1; j >= 0; j--) s.append(defs.get(j)).append("\n");
      // It goes through a set at its start, so the compiler takes it as one question in its last way.
      boolean whole = !one(4); s.append("Top(E, F, n, g) == ").append(whole ? "IF {i \\in {n} : i > 90} # {} THEN 0 ELSE " : "").append(body).append("\n"); if (both) s.append("Both(E, F, n, g) == ").append(one(2) ? "<<Top(E, F, n, g), Top(E', F, n, g)>>\n" : "Cardinality(" + many("E", "0..2") + " \\cup " + many("E'", "0..2") + ")\n"); if (can) s.append("Act(E, F, n, g) == {i \\in {n} : i > 90} = {} /\\ Top(E, F, n, g) # Top(F, E, n, g) /\\ o' = <<Top(E, F, n, g)>> /\\ UNCHANGED <<x, y, q, w>>\n");
      s.append("Init == x \\in 0..3 /\\ y \\in 0..2 /\\ q \\in {<<>>, <<1>>, <<1, 2>>, <<2, 0, 1>>} /\\ o = <<>> /\\ w = ").append(p("0", "0", "S \\X {y}", "{p \\in S \\X S : p[1] < y}")).append("\n"); boolean look = !both && !can && one(4);
      if (both) s.append("Next == o = <<>> /\\ x' = (x + 1) % 4 /\\ y' = (y + x) % 3 /\\ UNCHANGED <<q, w>> /\\ o' = <<").append(call.replace("Top(", "Both(")).append(">>\n"); else if (can) s.append("Next == ").append(call.replace("Top(", "Act(").startsWith("(LET R") ? "FALSE" : "o = <<>> /\\ (" + call.replace("Top(", "Act(") + " \\/ (~ENABLED " + call.replace("Top(", "Act(") + " /\\ o' = <<0>> /\\ UNCHANGED <<x, y, q, w>>))").append("\n"); else s.append("Next == o = <<>> /\\ o' = <<").append(look ? "1" : call).append(">> /\\ UNCHANGED <<x, y, q, w>>\n");
      s.append("Look == ").append(look ? "o = <<>> \\/ PrintT(<<x, y, q, " + call + ">>)" : "TRUE").append("\n====\n");
      Files.writeString(d.resolve(name + ".tla"), s.toString()); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Look\nCHECK_DEADLOCK FALSE\n");
    }
    System.out.println(count + " models in " + d);
  }
}
