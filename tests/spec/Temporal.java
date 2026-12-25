import java.nio.file.*; import java.util.*;
/**
 * Temporal DIR SEED COUNT: random specifications with temporal properties. Small programs with processes, counters, queues and sets; weak and strong fairness of all steps or of some; properties
 * with [], <>, ~>, []<>, <>[] and fairness inside of each other, about half of which hold; one to three properties; predicates that fail in some states; states without a next one; constraints;
 * properties of instances with other variables; prints, registers, random numbers and the level in predicates and steps, which show how often and when something is evaluated; views and symmetry; and many initial states. In a fifth of them, `n` goes through a random graph with many next states for some states, because then the order in which TLC looks at them changes.
 * A file NAME.args beside a model has more options for TLC.
 */
public class Temporal {
  static Random r; static List<String> acts, parts; static int top;
  /** Whether many states only differ in the names of m1, m2 and m3. */
  static boolean alike;
  static String p(String... a) { return a[r.nextInt(a.length)]; }
  static boolean one(int n) { return r.nextInt(n) == 0; }

  // Predicates on a state. Those of `odd` can fail: outside of a domain, or between two kinds of values.
  static String num() { return p("n", "n", "n", "f[1]", "f[2]", "Len(q)", "Cardinality(s)", "k"); }
  static String atom() { if (alike && one(3)) return p("m = m1", "m \\in s", "m # m2", "m \\in {m1, m3}", "s = {m1}", "s # {}", "Cardinality(s) = 2", "m1 \\in s"); return p(num() + p(" = ", " < ", " > ", " # ", " >= ") + r.nextInt(top + 1), "n = " + r.nextInt(top + 1), "f[1] = f[2]", "n \\in s", "q = <<>>", "q # <<>>", "s = {}", "b", "~b", "b = (n = " + r.nextInt(top + 1) + ")", "pc = \"" + p("a", "b", "c") + "\"", "pc # \"" + p("a", "b", "c") + "\"", "f[1] + f[2] = " + r.nextInt(top + 1), "s \\subseteq {0, " + r.nextInt(top + 1) + "}", "\\A i \\in 1..2 : f[i] = n", "\\E i \\in 1..2 : f[i] > " + r.nextInt(top + 1), "Len(q) " + p("=", ">", "<") + " " + r.nextInt(3), "m \\in {m1, m2}", "m = m1"); }
  static String odd() { return p("Head(q) = " + r.nextInt(3), "f[n] = 0", "<<0, 1, 2>>[n + 1] > 0", "q[1] = n", "(CASE n = 0 -> TRUE [] n = 1 -> b)", "n = pc", "(n \\in {0, 1, 2} /\\ (f @@ (3 :> 1))[n + 1] = 1)", "s = n", "Assert(n # " + top + ", \"no\")"); }
  /** What somebody notices each time when it is evaluated, or that says something else the next time. */
  static boolean loud;
  static String loud() { return p("PrintT(<<\"p\", n, k>>)", "PrintT(<<\"p\", n, k>>)", "TLCGet(\"level\") < " + (2 + r.nextInt(6)), "(TLCSet(7, n) /\\ n # 1)", "(TLCSet(7, n) \\/ TRUE)", "TLCGet(7) = n", "RandomElement({0, 1, 2}) > 0", "PrintT(ToString(q))", "TLCGet(\"distinct\") < 9"); }
  static String pred(int d) { if (loud && one(4)) return "(" + loud() + ")"; if (one(60)) return "(" + odd() + ")"; if (d <= 0 || one(3)) return "(" + atom() + ")"; switch (r.nextInt(6)) { case 0: return "(" + pred(d - 1) + " /\\ " + pred(d - 1) + ")"; case 1: return "(" + pred(d - 1) + " \\/ " + pred(d - 1) + ")"; case 2: return "~" + pred(d - 1); case 3: return "(" + pred(d - 1) + " => " + pred(d - 1) + ")"; case 4: return "(ENABLED " + (one(3) ? held() : act()) + ")"; default: return one(8) ? p("TRUE", "FALSE") : "(" + atom() + ")"; } }
  /** What holds in no state or in few. */
  static String rare() { return one(2) ? "(" + p("n > 9", "Len(q) > 9", "f[1] > 9", "Cardinality(s) > 9") + ")" : "(n = " + r.nextInt(top + 1) + " /\\ " + atom() + ")"; }
  /** A step that the specification has, or a part of one, or a test of a step. */
  static String act() { return acts.get(r.nextInt(acts.size())); }
  /** A step after a variable that has to stay as it is; quite often the step changes just this one. */
  static String held() { String a = act(); List<String> l = turns.getOrDefault(a, List.of("f")); return "(UNCHANGED " + (one(4) ? p("n", "f", "b", "<<n, b>>", "<<f, pc>>", "<<s, m>>") : l.get(r.nextInt(l.size()))) + " /\\ " + a + ")"; }
  /** Which variables each step changes. */
  static final Map<String, List<String>> turns = new HashMap<>();
  static String some() { return p("Next", act(), act(), act(), "(" + act() + " \\/ " + act() + ")", "(" + act() + " /\\ " + "n' " + p("=", "#", ">") + " " + r.nextInt(top + 1) + ")", "(\\E i \\in 1..2 : S(i))", "S(1)", "S(2)", held()); }
  static String sub() { return p("vars", "vars", "vars", "vars", "vars", "<<n, f, pc, q, s, b, k, m>>", "n", "<<n, f>>", "f"); }
  static String fair() { switch (r.nextInt(8)) { case 0: return "WF_" + sub() + "(Next)"; case 1: case 2: return "WF_" + sub() + "(" + some() + ")"; case 3: return "SF_" + sub() + "(" + some() + ")"; case 4: return "(\\A i \\in 1..2 : " + p("WF", "WF", "SF") + "_vars(S(i)))"; case 5: return "WF_vars(" + act() + ") /\\ " + p("WF", "SF") + "_vars(" + act() + ")"; case 6: return one(3) ? "([]<>" + pred(0) + " \\/ []<>" + p(pred(0), step()) + ")" : "(" + p("[]<>", "<>[]") + pred(1) + ")"; default: return "WF_vars(Next)"; } }
  static String step() { return p("<<" + some() + ">>_" + sub(), "<<n' " + p("=", "#", ">", "<") + " n>>_vars", "<<" + pred(0) + ">>_" + sub()); }
  static String box() { return "[" + p(some(), "n' >= n", pred(0), "n' " + p("=", "#") + " " + r.nextInt(top + 1), "(" + pred(0) + " => " + pred(0) + "')") + "]_" + sub(); }
  /** A temporal formula. */
  static String prop(int d) {
    switch (r.nextInt(d <= 0 ? 7 : 23)) {
      case 0: return "[]<>" + pred(1);
      case 1: return "<>[]" + pred(1);
      case 2: case 3: return "(" + pred(1) + " ~> " + pred(1) + ")";
      case 4: return "<>" + pred(1);
      case 5: return "[]<>" + step();
      case 6: return "<>[]" + box();
      case 7: return "[](" + pred(1) + " => <>" + pred(1) + ")";
      case 8: return "[](" + pred(1) + " => [](" + pred(1) + "))";
      case 9: return "(" + pred(1) + " ~> []" + pred(1) + ")";
      case 10: return "<>(" + pred(1) + " /\\ <>" + pred(1) + ")";
      case 11: return "(\\A j \\in 1..2 : (f[j] = " + r.nextInt(top + 1) + ") ~> " + pred(1) + ")";
      case 12: return "(" + prop(d - 1) + p(" /\\ ", " /\\ ", " \\/ ", " => ") + prop(d - 1) + ")";
      case 13: return "~" + prop(d - 1);
      case 14: return p("WF", "SF") + "_vars(" + some() + ")";
      case 15: return "[](" + pred(1) + " \\/ <>[]" + pred(1) + ")";
      case 16: return "(IF " + p("TRUE", "FALSE", "Cardinality({1, 2}) = 2") + " THEN " + prop(d - 1) + " ELSE " + prop(d - 1) + ")";
      case 17: return "(\\E j \\in 1..2 : <>[](f[j] " + p("=", ">", "#") + " " + r.nextInt(top + 1) + "))";
      // Several ways to be wrong with the same <>[]: TLC has a possible error model for each. `[]<>a \/ []<>b` would be only one for it.
      case 18: { String q = pred(1); return "(([]<>" + rare() + " => []<>" + q + ") /\\ ([]<>" + pred(1) + " => []<>" + q + "))"; }
      case 19: { String q = pred(1); return "((<>[]" + pred(0) + " \\/ <>[]" + q + ") /\\ (<>[]" + pred(1) + " \\/ <>[]" + q + "))"; }
      case 20: { String q = pred(0); return "(([]<>" + p(step(), rare()) + " => []<>" + q + ") /\\ ([]<>" + p(step(), pred(1)) + " => []<>" + q + "))"; }
      // From some time on only some steps, and yet another one again and again.
      case 21: return "~(<>[][" + act() + " \\/ " + act() + "]_vars /\\ []<><<" + act() + ">>_" + p("vars", "vars", sub()) + ")";
      default: return "([]<>" + pred(0) + " => []<>" + pred(0) + ")";
    }
  }
  /** One that is true quite often: what the program comes to in the end, if it is fair. */
  static String mild() { return p("(n = 0 ~> n # 0)", "<>[](n >= 0)", "[]<>(n >= 0)", "(b ~> (~b \\/ n >= 0))", "[](q # <<>> => <>(q = <<>> \\/ n >= 0))", "<>(n \\in 0.." + top + ")", "(" + atom() + " ~> n \\in 0.." + top + ")", "[]<>(" + atom() + " \\/ n <= " + top + ")", "<>[][n' <= " + top + "]_vars", "(pc = \"a\" ~> pc # \"a\")", "[]<>(ENABLED Next \\/ n >= 0)", "<>(n > 0)", "([]<>(n = 0) \\/ <>[](n # 0))", "[](n = 1 => <>(n # 1))", "(f[1] = 1 ~> f[1] # 1)", "\\A j \\in 1..2 : f[j] = 0 ~> f[j] # 0", "<>[](ENABLED Next) \\/ <>~(ENABLED Next)"); }

  /** For each value of `n` a set of the next ones, as a sequence. */
  static String graph() { StringBuilder b = new StringBuilder("<<"); for (int i = 0; i <= top; i++) { int c = one(3) ? r.nextInt(3) : one(2) ? r.nextInt(12) : r.nextInt(top + 2); TreeSet<Integer> l = new TreeSet<>(); while (c-- > 0) l.add(r.nextInt(top + 1)); b.append(i > 0 ? ", " : "").append("{" + l.toString().replaceAll("[\\[\\]]", "") + "}"); } return b + ">>"; }

  public static void main(String[] a) throws Exception { Path dir = Path.of(a[0]); Files.createDirectories(dir); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int x = 0; x < count; x++) { r = new Random(seed * 1000003 + x); r.nextInt(); r.nextInt(); String name = "T" + seed + "_" + x; top = 2 + r.nextInt(3); int len = 1 + r.nextInt(2); boolean wide = one(5); if (wide) top = 6 + r.nextInt(one(3) ? 60 : 20); loud = one(8); alike = one(6);
      StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2, m3\nY0 == Permutations({m1, m2, m3})\nVARIABLES n, f, pc, q, s, b, k, m\nvars == <<n, f, pc, q, s, b, k, m>>\n");
      boolean many = one(7);
      b.append("Init == n " + p("= 0", "= 0", "\\in 0..1", "\\in 0.." + top) + " /\\ f " + (many ? "\\in [1..2 -> 0.." + (1 + r.nextInt(3)) + "]" : "= [i \\in 1..2 |-> 0]") + " /\\ pc " + (many && one(2) ? "\\in {\"a\", \"b\", \"c\"}" : "= \"a\"") + " /\\ q = <<>> /\\ s = {} /\\ " + (loud ? "TLCSet(7, 0) /\\ " : "") + "b " + p("= FALSE", "= FALSE", "\\in BOOLEAN") + " /\\ k " + (many ? "\\in 0..2" : "= 0") + " /\\ m " + (many && one(2) ? "\\in {m1, m2, m3}" : "= m1") + (many && one(3) ? " /\\ (n # 1 \\/ b)" : "") + "\n");
      if (wide) b.append("G1 == " + graph() + "\nG2 == " + graph() + "\n");
      // Each step says for some variables what they become; the others stay.
      String[][] all = {{"n < " + top, "n' = n + 1", "n"}, {"n > 0", "n' = n - 1", "n"}, {"n = " + top, "n' = 0", "n"}, {"n > 0 /\\ b", "n' \\in 0..(n - 1)", "n"}, {"pc = \"a\"", "pc' = \"b\"", "pc"}, {"pc = \"b\"", "pc' = " + p("\"c\"", "\"a\"", "IF b THEN \"a\" ELSE \"c\""), "pc"}, {"pc = \"c\"", "pc' = \"a\" /\\ b' = ~b", "pc,b"}, {"pc = \"b\"", "pc' = \"a\" /\\ n' = (n + 1) % " + (top + 1), "pc,n"},
        {"Len(q) < " + len, "q' = Append(q, n)", "q"}, {"q # <<>>", "q' = Tail(q) /\\ n' = Head(q)", "q,n"}, {"q # <<>>", "q' = Tail(q)", "q"}, {"n \\notin s", "s' = s \\cup {n}", "s"}, {"s # {}", "s' = {}", "s"}, {"TRUE", "\\E e \\in s : s' = s \\ {e}", "s"}, {"TRUE", "b' = ~b", "b"}, {"b", "b' = FALSE", "b"}, {"~b", "b' \\in BOOLEAN", "b"}, {"m = m1", "m' = m2", "m"}, {"m = m2", "m' \\in {m1, m3}", "m"}, {"TRUE", "n' = n", "n"}, {"k < 2", "k' = k + 1", "k"}, {"k = 2 /\\ pc # \"c\"", "k' = 0 /\\ f' = [f EXCEPT ![1] = 0]", "k,f"}};
      String vs[] = {"n", "f", "pc", "q", "s", "b", "k", "m"}; List<String[]> l = new ArrayList<>(Arrays.asList(all)); Collections.shuffle(l, r); if (alike) { l.add(0, new String[] {p("TRUE", "n < " + top, "b"), p("m' \\in {m1, m2, m3} \\ {m}", "m' \\in {m1, m2, m3}", "\\E e \\in {m1, m2, m3} : m # e /\\ m' = e"), "m"}); l.add(r.nextInt(3), new String[] {"m \\notin s", "s' = s \\cup {m} /\\ n' = (n + 1) % " + (top + 1), "s,n"}); l.add(r.nextInt(4), new String[] {"s # {}", "\\E e \\in s : s' = s \\ {e} /\\ m' = e", "s,m"}); if (one(2)) l.add(r.nextInt(3), new String[] {"m = " + p("m1", "m2", "m3"), "b' = ~b", "b"}); } if (wide) { l.add(0, new String[] {p("TRUE", "TRUE", "b", "k # 1"), "n' \\in G1[n + 1]", "n"}); l.add(r.nextInt(3), new String[] {p("TRUE", "~b", "pc = \"a\""), "n' \\in G2[n + 1]" + p(" /\\ b' = ~b", " /\\ b' = b", " /\\ b' = b", " /\\ b' \\in BOOLEAN", one(8) ? "" : " /\\ b' = b"), "n,b"}); if (one(2)) l.add(1, new String[] {"TRUE", "n' \\in {(n * 3 + 1) % " + (top + 1) + ", (n + 7) % " + (top + 1) + "} /\\ b' \\in BOOLEAN", "n,b"}); } acts = new ArrayList<>(); int na = 2 + r.nextInt(4); StringBuilder nx = new StringBuilder();
      for (int i = 0; i < na; i++) { String[] t = l.get(i); Set<String> ch = new HashSet<>(Arrays.asList(t[2].split(","))); StringBuilder u = new StringBuilder(); for (String v : vs) if (!ch.contains(v)) u.append(u.length() > 0 ? ", " : "").append(v); b.append("A" + i + " == " + t[0] + " /\\ " + t[1] + (one(5) ? " /\\ " + p("n < " + (top + 1), "TRUE", "(b \\/ ~b)") : loud && one(3) ? " /\\ " + loud() : "") + " /\\ UNCHANGED <<" + u + ">>\n"); acts.add("A" + i); turns.put("A" + i, List.of(t[2].split(","))); nx.append(i > 0 ? " \\/ " : "").append("A" + i); }
      b.append("S(i) == f[i] < " + (1 + r.nextInt(2)) + (one(3) ? " /\\ f[i] <= f[3 - i]" : "") + " /\\ f' = [f EXCEPT ![i] = @ + 1] /\\ UNCHANGED <<n, pc, q, s, b, k, m>>\nZ(i) == f[i] > 0 /\\ f' = [f EXCEPT ![i] = " + p("0", "@ - 1") + "] /\\ UNCHANGED <<n, pc, q, s, b, k, m>>\n");
      if (one(2)) { nx.append(" \\/ (\\E i \\in 1..2 : S(i))"); if (one(2)) { nx.append(" \\/ (\\E i \\in 1..2 : Z(i))"); acts.add("Z(1)"); acts.add("(\\E i \\in 1..2 : Z(i))"); } }
      b.append("Next == " + nx + "\n"); StringBuilder c = new StringBuilder("SPECIFICATION Spec\nCONSTANTS m1 = m1 m2 = m2 m3 = m3\n"); if (!one(8)) c.append("CHECK_DEADLOCK FALSE\n");
      int fs = r.nextInt(4); StringBuilder g = new StringBuilder(); for (int i = 0; i < fs; i++) g.append(" /\\ ").append(fair()); if (one(3)) g.append(" /\\ WF_vars(Next)"); b.append("Spec == Init /\\ [][Next]_vars" + g + "\n");
      int ps = one(3) ? 2 + r.nextInt(2) : 1; for (int i = 0; i < ps; i++) { b.append("P" + i + " == " + (one(2) ? mild() : one(6) ? prop(1) + " \\/ " + mild() : prop(1)) + "\n"); c.append("PROPERTY P" + i + "\n"); }
      if (one(6)) { b.append("I0 == " + p("n >= 0", "Len(q) <= " + len, "n <= " + top, "(" + pred(0) + " \\/ n # 1)", pred(1)) + "\n"); c.append("INVARIANT I0\n"); }
      if (one(8)) { b.append("C0 == " + p("Cardinality(s) < 2", "n < " + top, "f[1] + f[2] < 3", pred(1)) + "\n"); c.append("CONSTRAINT C0\n"); }
      if (alike ? one(3) : one(20)) { b.append("V0 == " + p("<<n, f, pc, q, s, b, k>>", "<<n, f, pc, q, b, k, m>>", "<<m, n, f, b, pc, k, q, Cardinality(s)>>") + "\n"); c.append("VIEW V0\n"); }
      if (alike ? !one(4) : one(20)) c.append("SYMMETRY Y0\n");
      if (one(16)) { b.append("C1 == " + p("n' # 1 \\/ n = 0", "b' \\/ n' <= n", "k' <= 1") + "\n"); c.append("ACTION_CONSTRAINT C1\n"); }
      if (one(14)) { b.append("Q0 == [][" + p("n' <= " + top, "n' >= n \\/ b", "Len(q') <= " + len) + "]_vars\n"); c.append("PROPERTY Q0\n"); }
      if (one(6)) { // the program as an instance of a simpler one, with its fairness
        String y = p("n", "f[1]", "f[1] + f[2]", "Len(q)", "Cardinality(s)", "k"), z = p("b", "pc = \"a\"", "n = 0", "~b"); String zz = p("y", "n", "b");
        // Both variables of the instance can stand for the same one.
        boolean twice = one(3); if (twice) z = p(y, y, "n", "k"); String dom = twice ? "0..1" : "BOOLEAN", turn = twice ? "1 - w" : "~w", yes = twice ? "(w = 1)" : "w";
        Files.writeString(dir.resolve("H" + name + ".tla"), "---- MODULE H" + name + " ----\nEXTENDS Integers\nVARIABLES " + zz + ", w\nv == <<" + zz + ", w>>\nInit == " + zz + " \\in 0..9 /\\ w \\in " + (twice ? "0..9" : "BOOLEAN") + "\nUp == " + zz + "' = " + zz + " + 1 /\\ w' \\in " + dom + "\nDown == " + zz + " > 0 /\\ " + zz + "' \\in 0.." + zz + " /\\ w' = w\nOther == UNCHANGED " + zz + " /\\ w' = " + turn + "\nNext == Up \\/ Down \\/ Other\nSpec == Init /\\ [][Next]_v" + p("", " /\\ WF_v(Next)", " /\\ WF_v(Up)", " /\\ SF_v(Down)", " /\\ WF_v(Up \\/ Down)", " /\\ WF_v(Other)") + "\nLive == " + p("[]<>(" + zz + " = 0)", "(" + zz + " = 1 ~> " + zz + " # 1)", "<>[]" + yes, "WF_v(Down)", "[]<><<Up>>_v", "[](" + yes + " => <>~" + yes + ")", "[]<>(ENABLED Up)", "SF_v(Up)") + "\n====\n");
        b.append("H == INSTANCE H" + name + " WITH " + zz + " <- " + y + ", w <- (" + z + ")\nR == " + p("H!Spec", "H!Live", "H!Spec /\\ H!Live") + "\n"); c.append("PROPERTY R\n"); }
      Files.writeString(dir.resolve(name + ".tla"), b + "====\n"); Files.writeString(dir.resolve(name + ".cfg"), c.toString()); if (one(12)) Files.writeString(dir.resolve(name + ".args"), p("-continue", "-lncheck seqfinal", "-lncheck final", "-nowarning", "-deadlock")); } } }
