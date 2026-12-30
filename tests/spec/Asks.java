import java.nio.file.*; import java.util.*;
/**
 * Asks DIR SEED COUNT: models in which every state needs TLC's evaluator. With several workers that search together, each of them asks it all the time, for values that nobody has seen before, and only one of them may use it at a moment.
 *
 * A state has a sequence of records that only grows, and a set of pairs, so nearly every question is new. What is worked out for them stands in the next state: then a wrong answer is another state, and `Output.java` finds it. An invariant asks something, too.
 * The questions are what the compiler has no code or no short way for: sets of functions and of subsets, SortSeq, ToString, bags, permutations, operators that use themselves, functions that use themselves, a CHOOSE among functions. The values that they need are used again by other states, and TLC sorts or lists some of them in place.
 * Some constants are in an order that TLC changes the first time that it looks at them. In one model in five, something fails for a few late states, always with the same kind of error; then the exit code counts.
 *
 * Run it with `java -Dworkers=8 tests/spec/Output.java`, with `-Dstla.compile.after=5,-Dstla.compile.crew.while=0,-Dstla.compile.crew.least=2,-Dstla.compile.crew.piece=2` and without these. `-Dstla.compile.count=FILE` says how often TLC's evaluator was asked (`evaluator`) and whether there was a crew.
 */
public class Asks {
  final Random r; Asks(long seed) { r = new Random(seed); } boolean p(int n) { return r.nextInt(n) == 0; } String of(String... l) { return l[r.nextInt(l.length)]; } String k(int from, int to) { return "" + (from + r.nextInt(to - from + 1)); }
  static final String DEFS = """
      Seqs(S, n) == UNION {[1..i -> S] : i \\in 0..n}
      Edges(h) == {<<h[i].k, h[j].k, h[j].w>> : i, j \\in DOMAIN h}
      Paths(E, n) == {p \\in Seqs(E, n) : p # <<>> /\\ \\A i \\in 1..(Len(p) - 1) : p[i][2] = p[i + 1][1]}
      Cycles(E, n) == {{p[i] : i \\in DOMAIN p} : p \\in {p \\in Paths(E, n) : p[1][1] = p[Len(p)][2]}}
      RECURSIVE Sum(_)
      Sum(S) == IF S = {} THEN 0 ELSE LET z == CHOOSE z \\in S : TRUE IN z[1] + z[2] + Sum(S \\ {z})
      RECURSIVE Reach(_, _, _)
      Reach(n, E, seen) == IF n \\in seen THEN {n} ELSE {n} \\cup UNION {Reach(m, E, seen \\cup {n}) : m \\in {e[2] : e \\in {e \\in E : e[1] = n}}}
      Map(F(_), S) == {F(e) : e \\in S}
      Total(h) == LET g[i \\in 0..Len(h)] == IF i = 0 THEN 0 ELSE g[i - 1] + h[i].v IN g[Len(h)]
      Less(a, b) == a.v < b.v \\/ (a.v = b.v /\\ a.k < b.k)
      Mixed == {<<3, 1>>, <<1, 2>>, <<2, 2>>, <<1, 2>>, <<0, 3>>} \\cup UNION {{<<2, 1>>, <<0, 0>>}, {<<1, 1>>}}
      Tables == [{2, 0, 1} -> {TRUE, FALSE}]
      """;
  /** Something about the sequence `h` and the set of pairs `s`. */
  String ask() {
    switch (r.nextInt(24)) {
      case 0: return "Cardinality(Paths(Edges(h), 2))";
      case 1: return "Cycles(Edges(h), " + of("1", "2") + ")";
      case 2: return "SortSeq(h, Less)";
      case 3: return "SortSeq(h, LAMBDA a, b : a." + of("k", "v") + " > b." + of("k", "v") + ")";
      case 4: return "ToString(" + of("h", "s", "<<h, s>>", "{h[i] : i \\in DOMAIN h}") + ")";
      case 5: return "{t \\in SUBSET s : Cardinality(t) = " + k(1, 2) + "}";
      case 6: return "Cardinality({t \\in SUBSET (s \\cup {<<0, 9>>}) : Sum(t) > " + k(1, 6) + "})";
      case 7: return "Sum(s)" + of("", " + Sum(Mixed)", " + Sum(s \\cup Mixed)");
      case 8: return "(CHOOSE g \\in [DOMAIN h -> 0..2] : \\A i \\in DOMAIN h : g[i] " + of("= h[i].k", ">= h[i].k", "# h[i].k") + ")";
      case 9: return "UNION {Reach(e[1], Edges(h), {}) : e \\in Edges(h)}";
      case 10: return "Map(LAMBDA e : <<e[2], e[1], Len(h)>>, s" + of("", " \\cup Mixed", " \\cap Mixed") + ")";
      case 11: return "Total(h)" + of("", " + Total(SortSeq(h, Less))");
      case 12: return "[t \\in SUBSET {" + k(0, 2) + ", Len(h)} |-> Cardinality(t) + Cardinality(s)]";
      case 13: return "Cardinality({g \\in Tables : \\A i \\in DOMAIN h : g[h[i].k] \\/ h[i].v > " + k(0, 2) + "})";
      case 14: { String f = of("k", "w"); return "[i \\in DOMAIN h |-> {j \\in DOMAIN h : h[j]." + f + " = h[i]." + f + "}]"; }
      case 15: return "SelectSeq(h, LAMBDA e : " + of("e.v > 1", "e.w = \"a\"", "\\E i \\in DOMAIN h : h[i].k > e.k") + ")";
      case 16: return "BagToSet(SetToBag({e[1] : e \\in s}) (+) SetToBag({h[i].k : i \\in DOMAIN h}))";
      case 17: return "BagCardinality(SetToBag(s) (+) SetToBag(s \\cap Mixed))";
      case 18: return "Cardinality({g \\in Permutations(0..2) : \\A i \\in DOMAIN h : g[h[i].k] # h[i].v})";
      case 19: return "{[a |-> e, b |-> t] : e \\in s, t \\in SUBSET {" + k(1, 3) + ", Len(h)}}";
      case 20: return "((Len(h) :> " + of("s", "h", "{s}") + ") @@ (" + k(0, 2) + " :> " + of("s", "h", "{}") + "))[Len(h)]";
      case 21: return "DOMAIN [e \\in s \\X {0, Len(h)} |-> e[2]]";
      case 22: return "Cardinality({a \\in [k : 0..2, v : {e[2] : e \\in s}] : \\E i \\in DOMAIN h : h[i].k = a.k /\\ h[i].v = a.v})";
      default: return "TLCEval([e \\in s |-> {i \\in DOMAIN h : h[i].k = e[1]}])";
    }
  }
  /** A condition that holds for all states, but for whoever gets a wrong answer. */
  String holds() {
    return of("Cardinality(Paths(Edges(h), 1)) = Cardinality(Edges(h))", "\\A c \\in Cycles(Edges(h), 2) : c \\subseteq Edges(h)", "\\A i \\in 1..(Len(h) - 1) : ~Less(SortSeq(h, Less)[i + 1], SortSeq(h, Less)[i])", "Cardinality(SUBSET s) = 2 ^ Cardinality(s)", "Total(h) = Total(SortSeq(h, Less))",
        "\\A t \\in SUBSET s : Sum(t) + Sum(s \\ t) = Sum(s)", "\\E g \\in [DOMAIN h -> 0..2] : \\A i \\in DOMAIN h : g[i] = h[i].k", "ToString(h) = ToString(SelectSeq(h, LAMBDA e : TRUE))", "Sum(Mixed) = Sum({<<0, 0>>} \\cup Mixed)", "BagToSet(SetToBag(s)) = s");
  }
  void model(Path d, String m, boolean fails) throws Exception {
    int n = 2 + r.nextInt(3), most = 3 + r.nextInt(2); StringBuilder t = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, Bags, TLC\n" + DEFS + "VARIABLES hist, pairs, out\n"); StringJoiner row = new StringJoiner(",\n  ", "Row(h, s) == <<", ">>\n"); for (int i = 0; i < n; i++) row.add(ask()); t.append(row);
    String w = of("{\"a\", \"b\"}", "{\"b\", \"a\", \"c\"}"), new_ = "{<<e.k, e.v>>" + of("", ", <<Len(hist), e.k>>", ", <<e.v, Len(hist)>>") + "}";
    t.append("Init == hist = <<>> /\\ pairs = " + of("{}", "{<<1, 0>>}") + " /\\ out = <<>>\n");
    t.append("Next == /\\ Len(hist) < " + most + "\n        /\\ \\E e \\in [k : 0.." + (most == 3 ? 2 : 1) + ", v : 0.." + (most == 3 ? 2 : 1) + ", w : " + w + "] : hist' = Append(hist, e) /\\ pairs' = " + of("pairs \\cup ", "{q \\in pairs : q[1] # e.k} \\cup ") + new_ + "\n        /\\ out' = Row(hist', pairs')\n");
    // Which state fails first depends on the workers, so all of them fail in the same way.
    if (fails) t.append("Bad(h) == Len(h) = " + most + " /\\ Total(h) = " + k(1, 3) + "\nHolds(h, s) == " + holds() + " /\\ (Bad(h) => " + of("h[9].k = 1", "(CHOOSE i \\in DOMAIN h : i > 9) = 1", "Head(SelectSeq(h, LAMBDA e : e.v > 9)).k = 1") + ")\n"); else t.append("Holds(h, s) == " + holds() + "\n");
    t.append("Also(h, s) == " + holds() + "\nInv == Holds(hist, pairs)\nInv2 == Also(hist, pairs)\n====\n"); Files.writeString(d.resolve(m + ".tla"), t); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nINVARIANT Inv2\nCHECK_DEADLOCK FALSE\n");
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) new Asks(seed * 1000003 + i).model(d, "A" + seed + "x" + i, i % 5 == 4); }
}
