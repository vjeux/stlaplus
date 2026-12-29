import java.nio.file.*; import java.util.*;
/**
 * Given DIR SEED COUNT: random models whose definitions give operators to others: a LAMBDA, a name, one of a LET, or + itself. A LAMBDA uses names of the definition that it stands in, and stands inside of others; whoever gets one asks it often, never, in a
 * loop, for a function or in the middle of an EXCEPT. Some print, so it shows how often and in which order TLC works something out, and in every third model something can't be worked out. All values are small, so that there are few states.
 *
 * The definitions also call each other, with names of a LET and of a quantifier as arguments, and some ask for one in the next state, or in one that only ENABLED has. There are records whose text shows whether somebody has compared them, and parts of EXCEPT that do so while the new record is made.
 */
public class Given {
  /** Operators that get others: what they give, and what they get. "n>b" is an operator for a number that gives a boolean. */
  private static final String[][] HIGH = {
    {"Ap", "n", "n>n", "n"}, {"Twice", "n", "n>n", "n"}, {"Both", "n", "n>n", "n>n", "n"}, {"Comp", "n", "n>n", "n>n", "n"}, {"Turn", "n", "nn>n", "n", "n"}, {"MapQ", "q", "q", "n>n"}, {"MapS", "s", "s", "n>n"}, {"Only", "s", "s", "n>b"}, {"Some", "b", "s", "n>b"}, {"Every", "b", "s", "n>b"},
    {"Pick", "n", "s", "n>b"}, {"Sel", "q", "q", "n>b"}, {"Upd", "f", "f", "n", "n>n"}, {"Pass", "n", "n>n", "n"}, {"More", "n", "n>n", "n"}, {"Never", "n", "n>n", "n"}, {"Unasked", "n", "n>n", "n"}, {"Late", "n", "n>n", "n"}, {"Fold", "n", "nn>n", "n", "q"}, {"Tab", "f", "n>n"},
    {"Kept", "n", "n>n", "n"}, {"Pairs", "n", "n>b"}, {"Ways", "n", "n>n", "n>b", "n"}, {"AndOr", "b", "n>b", "n"}, {"Part", "n", "n>n", "n"}, {"LetOp", "n", "n>n", "n"}, {"LetHigh", "n", "n"}, {"Text", "n", "n>n", "n"}, {"Eval", "n", "n>n", "n"}, {"Says", "n", "n>n", "n"}, {"Grid", "f", "nn>n"}, {"MoreQ", "q", "q", "n>n"},
    {"Within", "f", "f", "n>n"}, {"SelIn", "q", "q", "n>b", "n"}, {"At", "n", "n>n", "n"}, {"Dom", "n", "n>n"}, {"Dom2", "n", "n>n", "n"}, {"Lazy", "n", "n>n"}, {"First", "n", "q", "n>b"}, {"Inner", "n", "n>n", "f"}, {"Self", "n", "n>n", "n"}, {"Union", "s", "s", "n>s"}, {"Flat", "q", "q", "n>q"}};
  private static final String LIB = """
      Inc(x) == x + 1
      Dbl(x) == 2 * x
      Odd(x) == x % 2 = 1
      Less(x) == x < 2
      Add(x, y) == x + y
      Snd(x, y) == y
      One(x) == {x}
      Rep(x) == <<x, x>>
      Ap(F(_), x) == F(x)
      Twice(F(_), x) == F(F(x))
      Both(F(_), G(_), x) == F(x) + G(x)
      Comp(F(_), G(_), x) == F(G(x))
      Turn(F(_, _), x, y) == F(y, x)
      MapQ(l, F(_)) == [i \\in DOMAIN l |-> F(l[i])]
      MapS(S, F(_)) == {F(x) : x \\in S}
      Only(S, P(_)) == {x \\in S : P(x)}
      Some(S, P(_)) == \\E x \\in S : P(x)
      Every(S, P(_)) == \\A x \\in S : P(x)
      Pick(S, P(_)) == CHOOSE x \\in S \\cup {9} : P(x) \\/ x = 9
      Sel(l, P(_)) == SelectSeq(l, P)
      SelIn(l, P(_), k) == SelectSeq(l, LAMBDA x : P(x) \\/ x = k)
      Upd(g, k, F(_)) == [g EXCEPT ![(k % 2) + 1] = F(@)]
      Within(g, F(_)) == [g EXCEPT ![1] = Ap(F, @) + 1, ![2] = @ + F(1)]
      At(F(_), x) == [<<x, 2>> EXCEPT ![1] = F(@) + @][1]
      Dom(F(_)) == Len(ToString(DOMAIN [x \\in 1..2 |-> F(x)]))
      Dom2(F(_), k) == Len(ToString([x \\in {k, 2, 1} |-> F(x)]))
      Lazy(F(_)) == Cardinality({[y \\in SUBSET {1, 2} |-> F(Cardinality(y))], [y \\in {{}} |-> F(0)]})
      First(l, P(_)) == SelectSeq(l \\o <<1, 2, 3>>, LAMBDA x : P(x) \\/ x = 3)[1]
      Inner(F(_), g) == [g EXCEPT ![2] = F(1) + @][2]
      RECURSIVE Self(_, _)
      Self(F(_), x) == IF x <= 0 \\/ x > 3 THEN F(1) ELSE Self(LAMBDA z : z + x, x - 1)
      Pass(F(_), x) == Ap(F, x)
      More(F(_), x) == Ap(LAMBDA z : F(z) + x, x)
      MoreQ(l, F(_)) == MapQ(MapQ(l, F), LAMBDA z : F(z) + Len(l))
      Never(F(_), x) == x
      Unasked(F(_), x) == F(1)
      Late(F(_), x) == LET y == F(x) IN IF x % 2 = 0 THEN 1 ELSE y + y
      RECURSIVE Fold(_, _, _)
      Fold(F(_, _), b, l) == IF l = <<>> THEN b ELSE Fold(F, F(b, Head(l)), Tail(l))
      Tab(F(_)) == [x \\in 1..2 |-> F(x)]
      Grid(F(_, _)) == [x \\in {2, 1} |-> LET g == [y \\in 1..2 |-> F(x, y)] IN g[1] + g[2]]
      Kept(F(_), x) == [y \\in SUBSET {1} |-> F(Cardinality(y))][{}] + F(x)
      Pairs(P(_)) == Cardinality({y \\in (0..2) \\X (0..1) : P(y[1])})
      Ways(F(_), P(_), x) == CASE P(x) -> F(x) [] OTHER -> x
      AndOr(P(_), x) == /\\ P(x)
                        /\\ \\/ P(x + 1)
                           \\/ x > 1
      Part(F(_), x) == [a |-> F(x), b |-> x].a
      LetOp(F(_), x) == LET G(y) == F(y) + x IN G(x) + G(1)
      LetHigh(x) == LET H(F(_), y) == F(y) + x IN H(LAMBDA z : z + x, 2)
      Text(F(_), x) == Len(ToString(F(x)))
      Eval(F(_), x) == TLCEval(F(x))
      Says(F(_), x) == Print(<<"says", F(x)>>, x)
      Union(S, F(_)) == UNION {F(x) : x \\in S}
      Flat(l, F(_)) == IF l = <<>> THEN <<>> ELSE F(Head(l)) \\o F(l[Len(l)])
      Stay(x) == (ENABLED (n' = n + 1 /\\ UNCHANGED <<q, s, f, t>> /\\ (x)' >= x))
      Ask1(x) == x = x /\\ Stay(x)
      Ask2(x) == Stay(x) /\\ (x >= 0 \\/ x < 0)
      Ask3(x) == LET y == x + 1 IN Stay(y) /\\ y >= x /\\ Stay(x)
      Ask4(x) == Ask2(x) /\\ x = x
      Ask5(x) == \\E z \\in {0, 1} : x >= z /\\ Stay(x + z) /\\ Ask2(x)
      Ask6(x) == Ask1(Ap(LAMBDA z : z + x, x)) \\/ Ask3(x)
      Ask7(x) == x = x /\\ Stay(x) /\\ x = x
      Two(r) == [r EXCEPT !.ra = @ + 1, !.rb = @ + r.ra, !["ra"] = @ * 2]
      Shown(r) == IF ToString(r) = ToString([ra |-> r.ra, rb |-> r.rb]) THEN 1 ELSE 2
      Word(x) == IF x % 3 = 0 THEN "qa" ELSE IF x % 3 = 1 THEN "qb" ELSE "qd"
      Row(x) == (((x - 1) \\div 3 + 1) * 2) % 5
      Page(l, i) == l[(i - 1) \\div 2 + 1][((i - 1) % 2) + 1]
      Kind(x) == CASE x = "qa" -> 1 [] x = "qb" -> 2 [] x = "qc" -> 3 [] OTHER -> 4
      Sort(r) == CASE r.rk = "qa" -> 1 [] r.rk = "qb" -> 2 [] r.rk = "qa" -> 3 [] OTHER -> r.rv
      Fields(r) == CASE r.rk = "qa" -> 1 [] r.rl = "qa" -> 2 [] r.rk = "qb" -> 3 [] OTHER -> 0
      Unlike(x) == CASE x = "qb" -> 1 [] x # "qa" -> 2 [] x = "qa" -> 3
      Names(x, y) == CASE x = "qa" -> 1 [] y = "qa" -> 2 [] x = "qb" -> 3 [] OTHER -> 0
      Each(l) == [i \\in DOMAIN l |-> CASE Word(l[i]) = "qa" -> i [] Word(l[i]) = "qb" -> 0 [] OTHER -> l[i]]
      Open(r) == CASE r.rk = "qb" -> r.rv [] r.rk = "qa" -> 0
      IsA(r) == r.rk = "qa"
      NotB(r) == r.rk # "qb"
      Tag(x) == [rk |-> Word(x), rv |-> x]
      Wrong(x) == IF x > 0 THEN x ELSE FALSE
      Either(x) == x > 1 \\/ Wrong(x)
      Say(k, x) == IF PrintT(<<k, x>>) THEN x ELSE 0
      Told(k, x) == IF PrintT(<<k, x>>) THEN Tag(x) ELSE Tag(0)
      Range(r, a, b) == r.rv \\in a..b
      Beyond(r, a, b) == r.rv \\notin a..b
      Whole(x) == Row(x)
      Lines(x, y) == /\\ x >= 0
                     /\\ \\/ Wrong(y) = FALSE
                        \\/ Wrong(x + 1)
                     /\\ y < 9
                     /\\ Wrong(y - 1)
      Cut(l) == [i \\in 1..(IF Len(l) > 2 THEN 2 ELSE Len(l)) |-> l[i] % 4]
      """;
  /** Names that can be used, each with its kind: a value, or an operator such as n>b. */
  private final List<String[]> in = new ArrayList<>(); private final Random r; private int names, prints; private final boolean loud, bad; private boolean step, later; /** Whether ENABLED can come up. */ private boolean asks; /** Whether something is asked for in the next state that is an argument. Such a definition can't get one that has a prime itself. */ private boolean primes;
  private Given(long s) { r = new Random(s * 7919 + 101); loud = p(3); bad = p(3); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String known(String t) { List<String> l = new ArrayList<>(); for (String[] v : in) if (v[1].equals(t)) { l.add(v[0]); if (v[0].startsWith("z") || v[0].startsWith("l") || v[0].equals("@")) { l.add(v[0]); l.add(v[0]); } } return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  /** An expression with one name more. */
  private String with(String t, int d, String... more) { int n = in.size(); for (int i = 0; i < more.length; i += 2) in.add(new String[] {more[i], more[i + 1]}); String s = e(t, d); while (in.size() > n) in.remove(in.size() - 1); return s; }
  private String prime(String k) { primes = true; return k + "'"; }
  /** Something for an operator that is asked for. */
  private String op(String t, int d) {
    String gets = t.substring(0, t.indexOf('>')), gives = t.substring(t.indexOf('>') + 1), k = known(t); if (k != null && p(3)) return k;
    if (p(5)) switch (t) { case "n>n": return of("Inc", "Dbl"); case "n>b": return of("Odd", "Less"); case "nn>n": return of("Add", "Snd", " +", " -", " *"); case "n>s": return "One"; case "n>q": return "Rep"; }
    String[] more = new String[2 * gets.length()]; StringBuilder b = new StringBuilder("LAMBDA "); for (int i = 0; i < gets.length(); i++) { more[2 * i] = "z" + ++names; more[2 * i + 1] = "" + gets.charAt(i); b.append(i > 0 ? ", " : "").append(more[2 * i]); } return b + " : " + with(gives, d - 1, more);
  }
  /** The call of a definition: a name, what it gets and gives, and a third word if it asks for its arguments in the next state. */
  private String use(String[] v, int d) {
    boolean a = step, b = later; List<String[]> all = new ArrayList<>(in); if (v.length > 2) { primes = true; step = later = false; in.removeIf(x -> x[0].startsWith("l") || x[0].startsWith("L")); }
    StringBuilder t = new StringBuilder(v[0]).append('('); for (int i = 0; i < v[1].indexOf('>'); i++) t.append(i > 0 ? ", " : "").append(e("" + v[1].charAt(i), d - 1)); step = a; later = b; in.clear(); in.addAll(all); return t + ")";
  }
  /** A condition; in some models it is none. */
  private String cond(int d) { return bad && p(12) ? of("1", "\"a\"", "<<>>", e("n", 0)) : e("b", d); }
  /** What a quantifier asks about each member: often with a LET, whose names are new ones for each of them. */
  private String inner(String t, int d, String y) { if (d < 1 || p(2)) return with(t, d, y, "n"); String x = "l" + ++names, u = of("n", "n", "q", "r"); return "(LET " + x + " == " + with(u, d - 1, y, "n") + " IN " + with(t, d, y, "n", x, u) + ")"; }
  /** The parts of an EXCEPT on a record that has this name, or none. */
  private String parts(int d, String y) { StringBuilder b = new StringBuilder(); for (int i = r.nextInt(3); i >= 0; i--) b.append(of("!.ra = ", "!.rb = ", "![\"rb\"] = ", bad && p(4) ? "!.rc = " : "!.ra = ")).append(y == null ? with("n", d, "@", "n") : p(3) ? "(IF " + (p(3) ? cond(0) + " /\\ " : "") + y + of(" = ", " # ") + e("r", 0) + " THEN " + with("n", d - 1, "@", "n") + " ELSE " + with("n", d - 1, y, "r", "@", "n") + ")" : with("n", d, y, "r", "@", "n")).append(i > 0 ? ", " : ""); return b.toString(); }
  /** A record with the number `rv`. In loud models, whoever makes it prints: then it is seen how often somebody asks for it. */
  private String record(int x) { if (!loud || prints >= 6 || p(4)) return "Tag(" + e("n", x) + ")"; int k = ++prints; return p(2) ? "Told(" + k + ", " + e("n", x) + ")" : "[rk |-> \"qa\", rv |-> Say(" + k + ", " + e("n", x) + ")]"; }
  /** Something that can be an argument of a function: mostly of the right kind. */
  private String key() { return bad || p(12) ? of("1", "2", "0", "\"a\"", "\"b\"", "\"c\"", "TRUE", "k1", "<<1>>", "2147483647", "(2147483647 + n)", "(n * 1073741824)", "-1") : of("1", "2", "3", "0", "n", "(n - 1)", "Len(q)"); }
  private String high(String t, int d) {
    for (int i = 0; i < 60; i++) { String[] h = HIGH[r.nextInt(HIGH.length)]; if (!h[1].equals(t)) continue; StringBuilder b = new StringBuilder(h[0]).append('('); for (int k = 2; k < h.length; k++) b.append(k > 2 ? ", " : "").append(h[k].indexOf('>') > 0 ? op(h[k], d) : e(h[k], d - 1)); return b + ")"; }
    return null;
  }
  private String e(String t, int d) {
    String k = known(t); if (k != null && (d <= 0 || p(5))) return step && k.equals("n") && p(3) ? "n'" : step && k.equals("q") && p(20) ? "q'" : later && t.equals("n") && !k.equals("@") && !k.startsWith("l") && p(4) ? prime(k) : k;
    if (bad && p(70)) switch (t) { case "n": return of("\"a\"", "Head(<<>>)", "<<1>>[n + 1]", "(1 \\div (n % 2))", "(CHOOSE y \\in {} : TRUE)", "[a |-> 1].b"); case "b": return of("1", "(1 = \"a\")", "Assert(n < 2, \"too many\")"); case "q": return of("1", "Tail(<<>>)"); case "s": return of("2", "{1, \"a\"}"); default: return of("[f EXCEPT ![\"a\"] = 1]", "3"); }
    if (d > 0) {
      if (!p(3)) { String h = high(t, d); if (h != null) return h; }
      for (String[] v : new ArrayList<>(in)) if (v[1].indexOf('>') > 0 && v[1].endsWith(">" + t) && p(v[0].startsWith("D") ? 5 : 2)) return use(v, d);
      switch (r.nextInt(10)) {
        case 4: return "(CASE " + cond(d - 1) + " -> " + e(t, d - 1) + " [] " + cond(d - 1) + " -> " + e(t, d - 1) + " [] OTHER -> " + e(t, d - 1) + ")";
        case 0: return "(IF " + cond(d - 1) + " THEN " + e(t, d - 1) + " ELSE " + e(t, d - 1) + ")";
        case 1: { String x = "l" + ++names, u = of("n", "q", "s", "b", "f", "r"); return "(LET " + x + " == " + e(u, d - 1) + " IN " + with(t, d - 1, x, u) + ")"; }
        case 2: { String x = "L" + ++names, y = "y" + names; return "(LET " + x + "(" + y + ") == " + with("n", d - 1, y, "n") + " IN " + with(t, d - 1, x, "n>n") + ")"; }
        case 3: if (loud && prints < 6 && t.equals("n")) { prints++; return "Print(<<" + prints + ", " + e(of("n", "q", "s", "b"), 0) + ">>, " + e("n", d - 1) + ")"; } if (loud && prints < 6 && t.equals("b")) { prints++; return "(PrintT(<<" + prints + ", " + e(of("n", "q", "s"), 0) + ">>) /\\ " + e("b", d - 1) + ")"; }
      }
    }
    int x = d - 1; if (d <= 0) switch (t) { case "n": return of("0", "1", "2", "3"); case "b": return of("TRUE", "FALSE"); case "q": return of("<<1, 2>>", "<<3>>", "<<>>"); case "s": return of("{1, 2}", "0..2", "{3}", "{}", "{2, 0}"); case "r": return of("[ra |-> 1, rb |-> 2]", "[rb |-> 2, ra |-> 1]", "[rb |-> n, ra |-> 0]"); case "t": return "ToString(<<" + e("r", 1) + ", " + e("f", 0) + ">>)"; default: return "<<1, 2>>"; }
    switch (t) {
      case "n": switch (r.nextInt(20)) { case 14: return "Row(" + (p(3) ? key() : e("n", x)) + ")"; case 15: return "Page(<<" + e("q", x) + ", <<1, 2>>, " + e("q", 0) + ">>, " + e("n", x) + ")"; case 16: return "Kind(" + (p(3) ? of("\"qa\"", "\"qd\"", "k1", "1", "<<>>") : "Word(" + e("n", x) + ")") + ")"; case 17: return of("Sort", "Sort", "Open") + "(" + (bad && p(5) ? of("[rk |-> 1, rv |-> 2]", "[rv |-> 2]", "<<1>>", "[rk |-> k1, rv |-> 3]") : "Tag(" + e("n", x) + ")") + ")"; case 18: return "((" + e("n", x) + of(" + 2147483646) - 2147483640", " * 1073741824) \\div 536870912", " - 2) * 3 + 1", " + 1) * 2 - 1", " \\div 2) \\div 2") + ")"; case 19: switch (r.nextInt(5)) { case 0: return "Whole(" + e("n", x) + ")"; case 1: return "Fields([rk |-> Word(" + e("n", x) + "), rl |-> Word(" + e("n", x) + ")])"; case 2: return "Unlike(Word(" + e("n", x) + "))"; case 3: return "Names(Word(" + e("n", x) + "), Word(" + e("n", x) + "))"; default: return "Len(ToString(Each(" + e("q", x) + ")))"; } case 10: return e("r", x) + of(".ra", ".rb", "[\"rb\"]"); case 11: return "Shown(" + e("r", x) + ")"; case 12: return "(-" + e("n", x) + ")"; case 13: return "((" + e("n", x) + of(" - 3", " - 6", "") + ")" + of(" \\div ", " % ") + of("2", "3") + ")"; case 8: return "((" + e("n", x) + " - " + of("3", "5") + ") \\div " + of("2", "3") + ")"; case 9: return "Len(ToString(" + e("s", x) + of(" \\cap ", " \\ ", " \\cup ") + "{" + key() + ", 2, " + of("1", "0") + "}))"; case 7: return "(" + e("q", x) + " \\o <<1>>)[1]"; case 0: case 1: return "(" + (bad && p(8) ? of("\"a\"", "TRUE", "<<1>>") + of(" + ", " - ", " * ") + "Print(<<" + ++prints + ", n>>, " + e("n", x) + ")" : e("n", x) + of(" + ", " - ", " * ") + e("n", x)) + ")"; case 2: return "Len(" + e("q", x) + ")"; case 3: return "Cardinality(" + e("s", x) + ")"; case 4: return e("f", x) + "[" + of("1", "2") + "]"; case 5: return "(" + e("n", x) + " % 4)"; default: { String y = "z" + ++names; return "(CHOOSE " + y + " \\in (" + e("s", x) + ") \\cup {8} : " + inner("b", x, y) + " \\/ " + y + " = 8)"; } }
      case "b": switch (loud && prints < 6 && p(5) ? 6 : r.nextInt(asks ? 34 : 22)) {
        case 18: return of("IsA", "NotB") + "(" + (bad && p(4) ? of("[rk |-> 1]", "[rk |-> k1]", "3", "[a |-> 1]") : "Tag(" + e("n", x) + ")") + ")"; case 19: return "(Tag(" + e("n", x) + ").rk" + of(" = ", " # ") + of("\"qa\"", "\"qb\"", "\"qd\"") + ")"; case 20: return p(2) ? "Either(" + e("n", x) + ")" : "Lines(" + e("n", x) + ", " + e("n", x) + ")"; case 21: return bad && p(3) ? "Wrong(" + e("n", x) + ")" : "(" + e("n", x) + of(" - 1 = ", " + 1 > ", " * 2 # ") + e("n", x) + " - 1)";
        case 28: case 29: case 30: case 31: case 32: case 33: { boolean a = step, b = later; step = later = false; primes = true; String s = e("n", x); if (prints < 6 && (loud || p(3))) s = "Print(<<" + ++prints + ", n>>, " + s + ")"; step = a; later = b; return "Ask" + (1 + r.nextInt(7)) + "(" + s + ")"; }
        case 14: case 15: return "(" + (p(4) ? e("t", x) + " = " + e("t", 0) : e("r", x) + of(" = ", " # ") + e("r", x)) + ")"; case 16: { String y = "y" + ++names, z = "z" + ++names; return "(" + of("\\E ", "\\A ") + of(y + ", " + z + " \\in " + e("s", x), y + " \\in " + e("s", x) + ", " + z + " \\in " + e("s", x)) + " : " + with("b", x, y, "n", z, "n") + ")"; } case 17: return "(IF " + cond(x) + " THEN " + e("b", x) + " ELSE " + e("b", x) + ")";
        case 22: case 23: case 24: case 25: case 26: case 27: { asks = false; boolean a = step, b = later; step = later = false; primes = true; String s = "(ENABLED (n' = n + 1 /\\ UNCHANGED <<q, s, f, t>> /\\ (" + e("n", x) + ")'" + of(" = ", " # ", " > ") + e("n", x) + "))"; step = a; later = b; asks = true; return s; }
        case 12: { String y = "l" + ++names; return "(LET " + y + " == {" + key() + ", " + e("n", x) + ", 2, " + key() + "} IN " + y + of(" = ", " # ") + "{} \\/ Len(ToString(" + y + ")) > " + (5 + r.nextInt(8)) + ")"; } case 13: return "(" + e(of("q", "f"), x) + "[" + key() + "]" + of(" = ", " # ", " > ") + e("n", x) + ")";
        case 6: { String a = "(" + e("n", x) + ")..(" + e("n", x) + ")"; switch (r.nextInt(3)) { case 0: return "(" + record(x) + ".rv" + of(" \\in ", " \\notin ") + a + ")"; case 1: return of("Range", "Beyond") + "(" + record(x) + ", " + e("n", x) + ", " + e("n", x) + ")"; default: return "(" + record(x) + of(".rv", "[\"rv\"]") + of(" = ", " # ", " < ", " >= ") + e("n", x) + ")"; } }
        case 7: return "(" + key() + of(" \\in ", " \\notin ") + "DOMAIN " + (p(3) ? "[a |-> " + e("n", x) + ", b |-> " + key() + "]" : p(2) ? "(" + key() + " :> " + e("n", x) + ")" : e(of("q", "f"), x)) + ")"; case 8: return "(" + (p(2) ? e("n", x) : key()) + of(" \\in ", " \\notin ") + (p(3) ? "{" + key() + ", " + key() + ", " + key() + "}" : e("n", x) + ".." + (bad && p(9) ? key() : e("n", x))) + ")";
        case 9: return "(" + (bad && p(6) ? key() : e(of("q", "s"), x)) + of(" = ", " # ") + of("<<>>", "{}", "<<1, 2>>", "{1}") + ")"; case 10: return "(" + (p(4) ? "[a |-> " + e("n", x) + "][" + key() + "]" : "SubSeq(" + e("q", x) + ", " + e("n", x) + ", " + (p(3) ? key() : e("n", x)) + ")") + of(" = ", " # ") + of("<<1>>", "<<>>", "<<2, 1>>") + ")"; case 11: return "(" + e("n", x) + of(" = ", " # ", " < ") + key() + ")";
        case 0: return "(" + e("n", x) + of(" < ", " <= ", " = ", " # ") + e("n", x) + ")"; case 1: return "(" + e("n", x) + of(" \\in ", " \\notin ") + e("s", x) + ")"; case 2: return "(" + e("q", x) + of(" = ", " # ") + e("q", x) + ")"; case 3: return "(" + e("b", x) + of(" /\\ ", " \\/ ", " => ") + e("b", x) + ")"; case 4: return "(~" + e("b", x) + ")"; default: { String y = "z" + ++names; return "(" + of("\\E ", "\\A ") + y + " \\in " + e("s", x) + " : " + inner("b", x, y) + ")"; } }
      case "q": switch (r.nextInt(5)) { case 0: return "<<" + e("n", x) + ", " + e("n", x) + ">>"; case 1: return "Append(" + e("q", x) + ", " + e("n", x) + ")"; case 2: return "(" + e("q", x) + " \\o " + e("q", x) + ")"; case 3: { String y = "z" + ++names; return "[" + y + " \\in 1.." + of("1", "2", "3") + " |-> " + with("n", x, y, "n") + "]"; } default: { String y = "z" + ++names; return "SelectSeq(" + e("q", x) + ", LAMBDA " + y + " : " + with("b", x, y, "n") + ")"; } }
      case "s": switch (r.nextInt(7)) { case 6: { String y = "y" + ++names, z = "z" + ++names; return "{" + with("n", x, y, "n", z, "n") + " : " + y + " \\in " + e("s", x) + ", " + z + " \\in " + e("s", x) + "}"; } case 5: return "DOMAIN " + e("f", x); case 0: return "{" + e("n", x) + ", " + e("n", x) + "}"; case 1: return "(" + e("s", x) + of(" \\cup ", " \\cap ", " \\ ") + e("s", x) + ")"; case 2: { String y = "z" + ++names; return "{" + y + " \\in " + e("s", x) + " : " + with("b", x, y, "n") + "}"; } case 3: { String y = "z" + ++names; return "{" + inner("n", x, y) + " : " + y + " \\in " + e("s", x) + "}"; } default: { String y = "z" + ++names; return "{" + with("n", x, y, "n") + " : " + y + " \\in DOMAIN " + e("q", x) + "}"; } }
      case "r": switch (r.nextInt(7)) { case 0: return "[ra |-> " + e("n", x) + ", rb |-> " + e("n", x) + "]"; case 1: case 2: return "[rb |-> " + e("n", x) + ", ra |-> " + e("n", x) + "]"; case 3: return "Two(" + e("r", x) + ")"; case 4: return "[" + e("r", x) + " EXCEPT " + parts(x, null) + "]"; default: { String y = "l" + ++names; return "(LET " + y + " == " + e("r", x) + " IN [" + y + " EXCEPT " + parts(x, y) + "])"; } }
      case "t": {
        String y = "l" + ++names, z = "l" + ++names, kind = of("r", "r", "r", "f", "s"), m = of("r", "r", "f", "n", "s", "q"); String first = e(kind, x); StringBuilder b = new StringBuilder("(LET " + y + " == " + first + " " + z + " == " + with(m, x, y, kind) + " IN ToString(<<" + z + ", " + (kind.equals("r") && p(2) ? "(" + y + of(" = ", " # ") + e("r", 0) + "), " + z + ", " : "") + y); for (String o : List.of("r", "f")) { String w = known(o); if (w != null && p(2)) b.append(", ").append(w); } return b + ">>))"; }
      default: switch (r.nextInt(7)) { case 6: return "(2 :> " + e("n", x) + " @@ 1 :> " + e("n", x) + " @@ 0 :> " + e("n", x) + ")"; case 4: { String y = "l" + ++names; return "(LET " + y + " == " + e("f", x) + " IN [" + y + " EXCEPT ![1] = " + with("n", x, "@", "n") + ", ![" + of("1", "2") + "] = " + of("@ + ", y + "[1] - ", "@ * ") + e("n", x) + "])"; } case 5: { String y = "l" + ++names, z = "l" + ++names; return "(LET " + y + " == [a |-> " + e("n", x) + ", b |-> " + e("f", x) + "] " + z + " == [" + y + " EXCEPT !.a = " + with("n", x, "@", "n") + ", !.b" + of("", "[1]", "[2]") + " = " + of("<<" + y + ".a, @>>", "[@ EXCEPT ![1] = " + y + ".a]", "@") + ", !.a = @ + " + y + ".b[1]] IN <<" + z + ".a, " + y + ".a>>)"; } case 0: return "[" + e("f", x) + " EXCEPT ![" + of("1", "2") + "] = " + (p(4) ? "Inner(LAMBDA z : z + @, " + e("f", 0) + ") + " : "") + with("n", x, "@", "n") + "]"; case 1: { String y = "z" + ++names; return "[" + y + " \\in 1..2 |-> " + with("n", x, y, "n") + "]"; } case 2: { String y = "z" + ++names; return "[" + y + " \\in {2, 1} |-> " + with("n", x, y, "n") + "]"; } default: return "<<" + e("n", x) + ", " + e("n", x) + ">>"; }
    }
  }
  private String model(String name) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANT k1\nVARIABLES n, q, s, f, t\n").append(LIB); String[][] state = {{"n", "n"}, {"q", "q"}, {"s", "s"}, {"f", "f"}};
    in.addAll(List.of(state)); List<String[]> own = new ArrayList<>(); String[] of = {"n", "b", "q", "n", "s", "f", "n", "t", "t"}; List<String[]> next = new ArrayList<>(); // those of `next` ask for a value in the next state
    for (int i = 1; i <= of.length; i++) {
      String x = "a" + i, y = "b" + i, t = of("n", "q", "s", "r"); boolean high = i == 4; later = step = i > 4 && p(3); asks = !later && i > 1 && p(3); primes = false; int before = in.size(); for (String[] o : own) in.add(o[3].isEmpty() ? new String[] {o[0], "n" + o[2] + ">" + o[1]} : new String[] {o[0], "n" + o[2] + ">" + o[1], o[3]}); if (later) for (String[] o : next) in.add(new String[] {o[0], "n" + o[2] + ">" + o[1], "primes"}); String s = high ? with(of[i - 1], 2 + r.nextInt(2), "F" + i, "n>n", x, "n") : with(of[i - 1], 2 + r.nextInt(3), x, "n", y, t); while (in.size() > before) in.remove(in.size() - 1); asks = false; b.append("D" + i + (high ? "(F" + i + "(_), " + x + ")" : "(" + x + ", " + y + ")") + " == " + s + "\n");
      if (!high) (step ? next : own).add(new String[] {"D" + i, of[i - 1], t, primes ? "primes" : ""});
    }
    b.append("E4(a) == D4(LAMBDA w : w + a, a) + D4(Inc, 1)\n"); later = step = false; String[] ways = new String[2]; List<String[]> all = new ArrayList<>(own); all.addAll(next);
    for (int i = 0; i < 2; i++) { step = p(3); ways[i] = "/\\ n' = n + 1 /\\ q' = Cut(" + call(all, "q") + ") /\\ s' = MapS(" + call(all, "s") + ", LAMBDA z : z % 4)" + " /\\ f' = Tab(LAMBDA z : (" + call(all, "n") + " + z + " + call(all, "f") + "[z]) % 3) /\\ t' = " + (p(3) ? "t" : call(all, "t")); step = false; }
    b.append("Init == n \\in 0..1 /\\ q = <<1, 2>> /\\ s = {1} /\\ f = <<0, 1>> /\\ t = \"\"\nNext == n < 4 /\\ (\\/ " + ways[0] + "\n   \\/ " + ways[1] + (p(2) ? "\n   \\/ (n' = n + 1 /\\ q' = <<E4(n) % 4>> /\\ UNCHANGED <<s, f, t>>)" : "") + ")\n");
    b.append("Inv == " + (p(3) ? call(own, "b") : "(" + call(own, "b") + " \\/ n < 3 \\/ TRUE)") + "\nCon == Len(q) < 4\n" + (p(6) ? "Can == (ENABLED (n' = " + call(own, "n") + ")) \\/ TRUE\n" : "Can == TRUE\n") + "====\n"); return b.toString();
  }
  /** The call of one of the definitions above. */
  private String call(List<String[]> own, String t) { List<String[]> l = new ArrayList<>(); for (String[] o : own) if (o[1].equals(t)) l.add(o); if (l.isEmpty()) return e(t, 2); String[] o = l.get(r.nextInt(l.size())); boolean was = step; step = false; String s = o[0] + "(" + e("n", 1) + ", " + e(o[2], 1) + ")"; step = was; return s; }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) { String m = "G" + seed + "_" + i; Files.writeString(d.resolve(m + ".tla"), new Given(seed * 100003 + i).model(m)); Files.writeString(d.resolve(m + ".cfg"), "CONSTANT k1 = k1\nINIT Init\nNEXT Next\nINVARIANT Inv\nINVARIANT Can\nCONSTRAINT Con\nCHECK_DEADLOCK FALSE\n"); }
  }
}
