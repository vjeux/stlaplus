import java.nio.file.*;
import java.util.*;
/**
 * Raw DIR SEED COUNT: models in which somebody looks at a state before TLC has taken its fingerprint. Until then a set such as `s \cup [a : {1}, b : S]` is what was written: whoever goes through it meets the members in that order, and one that is in both sides twice. Only then TLC lists it. An operator in Java shows that: `FoldSet` counts such a member twice, `Cardinality` once.
 *
 * Each set is written with something twice or in another order, in one of these ways: \cup, \cap, \, UNION, a filter, [a : A, b : B], A \X B, [A -> B], SUBSET A, and these in each other. It stands in a variable by itself, in a record, in a sequence, as the domain of a function, or as one of its values. Who looks at it is a constraint, an action constraint, the rest of the action behind the prime,
 * a view, the step behind a state of which the view doesn't name the set, an invariant or a property for a state outside of a constraint, an ALIAS, a POSTCONDITION, a second variable that takes its value from the set (`q' \\in s'`, and the same for the initial states), and all of them for the initial states. What they ask goes through the set (`FoldSet`, `FoldFunction`, `SetToSeq`, a quantifier that prints, and so on) or through another one that is made of it, and stands there by itself, in a definition, in a LET, or behind an operator that uses itself.
 *
 * In one model in six the variable has a bag, made with @@, (+) and SetToBag: `FoldBag` goes through its arguments in the order in which these stand in the list, and TLC sorts that for the fingerprint.
 *
 * Two of three models are plain: the sets have few ways to be written, and one place asks one question. The code can do nearly all states of these. In the others everything comes together, and TLC does most of them.
 *
 * All of it ends without an error in nearly all models, and the states depend on what came out. Then `Output.java`, with the CommunityModules behind TLC's jar: `java tests/spec/Raw.java /tmp/raw 1 1000`, `java tests/spec/Output.java tla2tools.jar:CommunityModules-deps.jar LIBRARY /tmp/raw 16 bin:./stla -Dstla.compile.first=0,bin:./stla`. Of 1,000 with seed 21 it has 23 wrong in 1.56.0.
 * `-Down=true`: operators of the user's go through the sets, too. They stand in `Goes.java`, which has to be compiled in that folder first, and the folder has to be on the class path.
 */
public class Raw {
  private static final boolean OWN = Boolean.getBoolean("own");
  private final Random r; private final int kind, wrap; private final boolean loud, view, plain; /** In a plain model: who looks. */ private final int who; private final StringBuilder defs = new StringBuilder(); private int names;
  private Raw(long s) { r = new Random(s * 0x9E3779B97F4A7C15L); r.nextInt(); kind = r.nextInt(6); wrap = r.nextInt(3) > 0 ? 0 : kind == 5 ? 1 + r.nextInt(2) : 1 + r.nextInt(4); plain = !p(3); who = r.nextInt(15); loud = !plain && p(12); view = plain ? who == 5 || who == 9 : p(6); }
  private boolean p(int k) { return r.nextInt(k) == 0; } /** Whether it is about bags. */ private boolean bag() { return kind == 5; } private String nothing() { return bag() ? "<<>>" : "{}"; }
  /** One of them, and more with `old` in it. */
  private String bagOf(String old) { String i = name("i"), a = of("((" + (4 + r.nextInt(4)) + " - (n % 4)) :> " + of("1", "2", "p + 1") + ")", "SetToBag({" + (3 + r.nextInt(5)) + " - (n % 3), p})", "((3 :> 1) @@ (" + r.nextInt(6) + " :> 2))", "[" + i + " \\in {2, " + r.nextInt(5) + "} |-> p + 1]"); return old == null ? a : of("(" + a + " @@ " + old + ")", "(" + old + " @@ " + a + ")", "(" + old + " (+) " + a + ")", "(" + a + " (+) " + old + ")"); }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String name(String s) { return s + ++names; }

  /** A few small numbers. */
  private String few() { String i = name("i"); return of("{n % 3}", "{p}", "{0, 1}", "{1, 0}", "{n % 2, p, 1}", "(0..(n % 3))", "(1..1)", "{1}", "{2, 0}", "{(n + p) % 3, 2}", "{" + i + " \\in 0..2 : " + i + " # p}", "{" + i + " % 2 : " + i + " \\in 0..3}", "(0..1)"); }
  /** What TLC makes the members of: it keeps such a set as it was written. */
  private String base() {
    if (bag()) return bagOf(null);
    switch (kind) {
      case 0: return "[a : " + few() + ", b : " + few() + "]"; case 1: return "(" + few() + " \\X " + few() + ")"; case 2: return "[" + of("{1, 2}", "1..2", "{2, 1}") + " -> " + few() + "]";
      case 3: return "(SUBSET " + few() + ")"; default: return of("[a : " + few() + ", b : " + few() + "]", "[b : " + few() + ", a : {1}]");
    }
  }
  /** One member, and a list of some. */
  private String one() { String i = name("i"), x = of("p", "n % 3", "0", "1"), y = of("p", "1", "2"); return kind == 1 ? "<<" + x + ", " + y + ">>" : kind == 2 ? of("<<" + x + ", " + y + ">>", "[" + i + " \\in 1..2 |-> " + y + "]", "[" + i + " \\in {2, 1} |-> " + x + "]") : kind == 3 ? of("{" + x + ", " + y + "}", "{" + x + "}", nothing(), "(" + x + ".." + x + ")") : of("[a |-> " + x + ", b |-> " + y + "]", "[b |-> " + y + ", a |-> " + x + "]"); }
  /** A number that a member has. */
  private String of(String m, boolean any) { return kind == 1 || kind == 2 ? any && p(3) ? "(" + m + "[1] + " + m + "[2])" : m + "[" + of("1", "2") + "]" : kind == 3 ? "Cardinality(" + m + ")" : any && p(3) ? "(" + m + ".a + " + m + ".b)" : m + of(".a", ".b"); }
  private String test(String m) { return of(m, true) + of(" > 0", " # 1", " = 1", " < 2"); }
  /** A set of such members, mostly one that TLC keeps, with `old` in it if that is one of the state's. */
  private String set(int d, String old) {
    if (bag()) return bagOf(old);
    if (plain) { String x = base(); return old == null ? p(3) ? "(" + x + " \\cup " + base() + ")" : x : p(6) ? "(" + x + " \\cup " + old + ")" : p(8) ? "(" + old + " \\ " + x + ")" : p(8) ? "(UNION {" + old + ", " + x + "})" : "(" + old + " \\cup " + x + ")"; }
    String a = d > 0 && p(2) ? set(d - 1, old) : old != null && p(2) ? old : base(), b = d > 0 && p(3) ? set(d - 1, p(2) ? old : null) : p(6) ? "{" + one() + ", " + one() + "}" : base(), m = name("m");
    switch (r.nextInt(9)) {
      case 0: case 1: case 2: case 3: return "(" + a + " \\cup " + b + ")"; case 4: return "(" + b + " \\cup " + a + ")"; case 5: return of("(UNION {" + a + ", " + b + "})", "(UNION {" + b + ", " + a + ", " + b + "})"); case 6: return "(" + a + " \\ " + b + ")"; case 7: return "{" + m + " \\in " + a + " : " + test(m) + "}"; default: return p(3) ? "(" + a + " \\cap " + b + ")" : "(" + a + " \\cup " + b + ")";
    }
  }

  /** What is asked about a set: a number. */
  private String asks(String x, int d) {
    if (bag()) { String b = name("m"), c = name("a"); switch (r.nextInt(9)) { case 0: case 1: case 2: case 3: return "FoldBag(LAMBDA " + c + ", " + b + " : (3 * " + c + " + " + b + ") % 101, 1, " + x + ")"; case 4: return "FoldBag(LAMBDA " + c + ", " + b + " : " + c + " + " + b + ", 0, " + x + " (+) SetToBag({7 - (n % 3)}))"; case 5: return "BagCardinality(" + x + ")"; case 6: return "FoldFunction(LAMBDA " + b + ", " + c + " : (3 * " + c + " + " + b + ") % 101, 1, " + x + ")"; case 7: return "Len(ToString(" + x + "))"; default: return "CopiesIn(1, " + x + ")"; } }
    String m = name("m"), a = name("a"), w = of(m, true);
    if (d > 0 && p(plain ? 8 : 3)) switch (r.nextInt(7)) { case 0: return asks("{" + m + " \\in " + x + " : " + test(m) + "}", d - 1); case 1: return asks("(" + x + " \\cup " + base() + ")", d - 1); case 2: return asks("(" + base() + " \\cup " + x + ")", d - 1); case 3: return asks("(" + x + " \\ " + base() + ")", d - 1); case 4: return asks("(UNION {" + x + ", " + base() + "})", d - 1); case 5: return asks("(" + x + " \\cap " + base() + ")", d - 1); default: return asks("TLCEval(" + x + ")", d - 1); }
    if (OWN && p(2)) return of("Count(" + x + ")", "Mix(" + x + ")", "Count([" + m + " \\in " + x + " |-> 1])");
    switch (r.nextInt(24)) {
      case 0: case 1: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + 1, 0, " + x + ")"; case 2: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + " + w + ", 0, " + x + ")"; case 3: case 4: return "FoldSet(LAMBDA " + m + ", " + a + " : (3 * " + a + " + " + w + ") % 101, 1, " + x + ")";
      case 5: return "ReduceSet(LAMBDA " + m + ", " + a + " : " + a + " + " + w + ", " + x + ", 0)"; case 6: return "MapThenFoldSet(LAMBDA " + a + "1, " + a + "2 : " + a + "1 + " + a + "2, 0, LAMBDA " + m + " : " + w + " + 1, LAMBDA " + a + " : CHOOSE " + m + " \\in " + a + " : TRUE, " + x + ")"; case 7: return "SumSet({" + w + " : " + m + " \\in " + x + "})"; case 8: return "MapThenSumSet(LAMBDA " + m + " : " + w + ", " + x + ")";
      case 9: return "FoldFunction(LAMBDA " + m + ", " + a + " : (3 * " + a + " + " + m + ") % 101, 1, [" + m + " \\in " + x + " |-> " + w + "])"; case 10: return "FoldFunctionOnSet(LAMBDA " + m + ", " + a + " : " + a + " + " + m + ", 0, [" + m + " \\in " + x + " |-> " + w + " + 1], " + x + ")"; case 11: return "FoldFunction(LAMBDA " + m + ", " + a + " : " + a + " + 1, 0, [" + m + " \\in " + x + " |-> 0])";
      case 12: return "Len(SetToSeq(" + x + "))"; case 13: return "FoldSeq(LAMBDA " + m + ", " + a + " : (3 * " + a + " + " + w + ") % 101, 1, SetToSeq(" + x + "))"; case 14: return "Quantify(" + x + ", LAMBDA " + m + " : " + test(m) + ")"; case 15: return "Cardinality(kSubset(1, " + x + "))"; case 16: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + Cardinality(" + m + "), 0, kSubset(1, " + x + "))";
      case 17: return "Cardinality(" + x + ")"; case 18: return "Len(ToString(" + x + "))"; case 19: return "(IF " + x + " = {} THEN 0 ELSE " + of("(CHOOSE " + m + " \\in " + x + " : " + of("TRUE", "TRUE", test(m) + " \\/ TRUE") + ")", false) + ")"; case 20: return "Cardinality({" + w + " : " + m + " \\in " + x + "})"; case 21: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + " + m + ", 0, {" + w + " : " + m + " \\in " + x + "})";
      case 22: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + " + of(m + "[1]", false) + ", 0, " + x + " \\X {0, 1})"; default: return "FoldSet(LAMBDA " + m + ", " + a + " : " + a + " + 1, 0, [u : " + x + ", v : {0}] \\cup [u : " + base() + ", v : {0}])";
    }
  }
  /** The same by itself, in a definition, in a LET, or behind an operator that uses itself. */
  private String ask(String x) {
    String d = name("F"), q = name("z"); switch (r.nextInt(6)) {
      case 0: defs.append(d).append("(").append(q).append(") == ").append(asks(q, 1)).append("\n"); return d + "(" + x + ")"; case 1: return "(LET " + q + " == " + x + " IN " + asks(q, 1) + ")"; case 2: defs.append("RECURSIVE ").append(d).append("(_, _)\n").append(d).append("(").append(q).append(", k) == IF k = 0 THEN ").append(asks(q, 1)).append(" ELSE ").append(d).append("(").append(q).append(", k - 1)\n"); return d + "(" + x + ", 2)";
      default: return asks(x, 1);
    }
  }
  /** Where the set stands in the variable `v`, and a value with the set `x` in it. */
  private String in(String v) { return wrap == 0 ? v : wrap == 1 ? v + ".set" : wrap == 2 ? v + "[1]" : wrap == 3 ? "(DOMAIN " + v + ")" : v + "[2]"; }
  private String put(String x) { String m = name("m"); return wrap == 0 ? x : wrap == 1 ? of("[set |-> " + x + ", k |-> p]", "[k |-> 0, set |-> " + x + "]") : wrap == 2 ? "<<" + x + ", p>>" : wrap == 3 ? "[" + m + " \\in " + x + " |-> 0]" : "[" + m + " \\in {1, 2} |-> IF " + m + " = 2 THEN " + x + " ELSE {}]"; }
  /** The set itself, a filter of it, or a union with it; for a bag its domain. */
  private String from(String x) { String m = name("m"); return bag() ? "DOMAIN " + x : of(x, x, "{" + m + " \\in " + x + " : " + test(m) + "}", "(" + x + " \\cup " + base() + ")", "(" + base() + " \\cup " + x + ")"); }
  /** Whether something holds: mostly yes, and it depends on what was asked. */
  private String holds(String x) { String a = ask(x); return "(" + of(a + " % " + of("2", "3") + " = " + of("0", "1"), a + " < " + (2 + r.nextInt(5)), a + " # " + r.nextInt(5)) + " \\/ " + of("p = 1", "n % 3 = 0", "p = 0", "n % 4 # 1") + ")"; }

  private String[] model(String name) {
    if (plain) return plain(name);
    int last = loud ? 6 : p(3) ? 25 : p(2) ? 60 : 300, every = 3 + r.nextInt(3), cut = last - 2; String s = in("s"), t = "s'", next = set(1, s), init = set(1, null).replace("n % 3", "n"); StringBuilder c = new StringBuilder(), m = new StringBuilder(); boolean far = false, lim = false;
    String q = p(2) ? "q' = " + ask(p(3) ? s : in(t)) : "q' = 0", rest = p(4) ? " /\\ " + holds(in(t)) : "", first = p(3) ? ask(s) : "0", some = p(3) ? " /\\ " + holds(s) : "";
    if (!p(3)) { m.append("Con == ").append(loud && p(2) ? "(\\A m \\in " + s + " : PrintT(<<\"c\", n, m>>)) /\\ " + holds(s) : holds(s)).append("\n"); c.append("CONSTRAINT Con\n"); far = true; }
    if (p(3)) { m.append("Act == ").append(holds(in(t))).append("\n"); c.append("ACTION_CONSTRAINT Act\n"); far = true; }
    if (p(3)) { m.append("Small == n < ").append(cut).append("\n"); c.append("CONSTRAINT Small\n"); far = lim = true; }
    // It holds for all states but for some of those outside, or is never false and prints what came out.
    if (p(2)) { m.append("Inv == ").append(loud ? "PrintT(<<\"i\", n, p, " + ask(s) + ">>)" : lim && p(2) ? "n < " + cut + " \\/ " + holds(s) : ask(s) + " > -1").append("\n"); c.append("INVARIANT Inv\n"); }
    if (p(4)) { m.append("Prop == [][").append(loud ? "PrintT(<<\"a\", n, " + ask(in(t)) + ">>)" : lim && p(2) ? "n < " + (cut - 1) + " \\/ " + holds(in(t)) : ask(in(t)) + " > -1").append("]_<<n, p, s, q>>\n"); c.append("PROPERTY Prop\n"); }
    if (view) { m.append("View == <<n, p").append(p(2) ? "" : ", q").append(", ").append(ask(s)).append(">>\n"); c.append("VIEW View\n"); }
    String b = "---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt, FiniteSetsExt, SequencesExt, Functions" + (bag() ? ", Bags, BagsExt" : "") + (OWN ? ", Goes" : "") + "\nVARIABLES n, p, s, q\n" + defs + "Init == n " + (p(2) ? "= 0" : "\\in 0.." + of("2", "5")) + " /\\ p \\in 0..1 /\\ s = " + put(p(3) && wrap != 3 ? nothing() : init) + some + " /\\ q = " + first + "\n"
      + "Next == n < " + last + " /\\ \\E r \\in 0.." + of("1", "2") + " : /\\ n' = n + 1\n  /\\ p' = (p + r) % " + of("2", "3") + "\n  /\\ s' = (IF n % " + every + " = 2 THEN " + put(p(2) ? base() : wrap == 3 ? base() : nothing()) + " ELSE " + put(next) + ")\n  /\\ " + q + rest + "\n" + m + "====\n";
    return new String[] {b, (m.indexOf("Prop ==") >= 0 ? "SPECIFICATION Spec\n" : "INIT Init\nNEXT Next\n") + c + "CHECK_DEADLOCK FALSE\n"};
  }
  /** One place, one question, and many states. */
  private String[] plain(String name) {
    int last = 200 + r.nextInt(400), every = 3 + r.nextInt(5), cut = last - 3; String s = in("s"), t = in("s'"), next = set(0, s), init = wrap == 3 || p(3) ? set(0, null).replace("n % 3", "n") : nothing(), q = "q' = 0", first = "0", rest = "", some = "", m = "", c = ""; boolean many = who == 4;
    switch (who) {
      case 0: case 1: m = "Con == " + holds(s) + "\n"; c = "CONSTRAINT Con\n"; break; case 2: m = "Act == " + holds(t) + "\n"; c = "ACTION_CONSTRAINT Act\n"; break; case 3: m = "Small == n < " + cut + "\nInv == n < " + cut + " \\/ " + holds(s) + "\n"; c = "CONSTRAINT Small\nINVARIANT Inv\n"; break;
      case 4: many = true; init = set(0, null).replace("n % 3", "(n % 5)"); m = "Con == " + holds(s) + "\n"; c = "CONSTRAINT Con\n"; break; case 5: m = "View == <<n, p, " + ask(s) + ">>\n"; c = "VIEW View\n"; break; case 6: q = "q' = " + ask(t); break; case 7: rest = " /\\ " + holds(t); break;
      // With a view that doesn't name the set, TLC never lists it: the next step finds it as it was written.
      case 9: m = "View == <<n, p>>\nCon == " + holds(s) + "\n"; c = "VIEW View\nCONSTRAINT Con\n"; q = "q' = " + ask(p(2) ? s : t); break;
      // A second variable takes its value from the set: each member gives a state, and one that is in both sides gives two.
      case 10: case 11: q = "(q' = 0 \\/ " + (p(3) ? "\\E x \\in " + from(p(2) ? s : t) + " : q' = x" : "q' \\in " + from(p(2) ? s : t)) + ")"; if (p(3)) { m = "Con == " + holds(s) + "\n"; c = "CONSTRAINT Con\n"; } break;
      case 12: many = true; init = set(0, null).replace("n % 3", "(n % 5)"); first = null; if (p(2)) { m = "Con == " + holds(s) + "\n"; c = "CONSTRAINT Con\n"; } break;
      // What TLC shows of the states on the way to an error, and the states themselves in an operator.
      case 13: m = "Con == " + holds(s) + "\nInv == n < " + (cut - 150) + "\nAlias == [n |-> n, p |-> p, a |-> " + ask(s) + ", b |-> " + ask(t) + ", c |-> s]\n"; c = "CONSTRAINT Con\nINVARIANT Inv\nALIAS Alias\n"; break;
      case 14: m = "Small == n < " + cut + "\nInv == n < " + cut + " \\/ " + holds(s) + "\nPost == TLCGet(\"stats\").distinct > 0\n"; c = "CONSTRAINT Small\nINVARIANT Inv\nPOSTCONDITION Post\n"; break;
      default: m = "Small == n < " + cut + "\nProp == [][n < " + (cut - 1) + " \\/ " + holds(t) + "]_<<n, p, s, q>>\n"; c = "CONSTRAINT Small\nPROPERTY Prop\n";
    }
    return new String[] {"---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt, FiniteSetsExt, SequencesExt, Functions" + (bag() ? ", Bags, BagsExt" : "") + (OWN ? ", Goes" : "") + "\nVARIABLES n, p, s, q\n" + defs + "Init == n " + (many ? "\\in 0.." + last : "= 0") + " /\\ p \\in 0..1 /\\ s = " + put(init) + some + " /\\ " + (first == null ? "(q = 0 \\/ " + (p(3) ? "\\E x \\in " + from(s) + " : q = x" : "q \\in " + from(s)) + ")" : "q = " + first) + "\n"
      + (many ? "Next == UNCHANGED <<n, p, s, q>>\n" : "Next == n < " + last + " /\\ \\E r \\in 0..1 : /\\ n' = n + 1\n  /\\ p' = (p + r) % " + of("2", "3") + "\n  /\\ s' = (IF n % " + every + " = 2 THEN " + put(p(2) || wrap == 3 ? base() : nothing()) + " ELSE " + put(next) + ")\n  /\\ " + q + rest + "\n") + m + "====\n", (who == 8 ? "SPECIFICATION Spec\n" : "INIT Init\nNEXT Next\n") + c + "CHECK_DEADLOCK FALSE\n"};
  }
  private static final String GOES = "import tlc2.value.impl.*;\n/** Goes through a set as TLC holds it. */\npublic class Goes {\n  private static Enumerable set(final Value v) { return (Enumerable) (v instanceof FunctionValue ? ((FunctionValue) v).getDomain() : v); }\n"
    + "  public static Value Count(final Value v) { int n = 0; final ValueEnumeration e = set(v).elements(); while (e.nextElement() != null) n++; return IntValue.gen(n); }\n  public static Value Mix(final Value v) { int n = 1; final ValueEnumeration e = set(v).elements(); Value x; while ((x = e.nextElement()) != null) n = (3 * n + x.toString().hashCode() % 7 + 7) % 101; return IntValue.gen(n); }\n}\n";
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]); if (OWN) { Files.writeString(d.resolve("Goes.java"), GOES); Files.writeString(d.resolve("Goes.tla"), "---- MODULE Goes ----\nCount(x) == 0\nMix(x) == 0\n====\n"); }
    for (int i = 0; i < count; i++) { String n = (OWN ? "Rown" : "Raw") + seed + "x" + i; String[] m = new Raw(seed * 1000003 + i).model(n); if (m[1].startsWith("SPEC")) m[0] = m[0].replace("Prop == ", "Spec == Init /\\ [][Next]_<<n, p, s, q>>\nProp == "); Files.writeString(d.resolve(n + ".tla"), m[0]); Files.writeString(d.resolve(n + ".cfg"), m[1]); }
  }
}
