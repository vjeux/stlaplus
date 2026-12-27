import java.nio.file.*;
import java.util.*;

/**
 * Pairs DIR SEED COUNT: two conditions of an invariant with the same name in them. TLC keeps the value of the name from the first one on: a function as it was written or with a list of its values, a set with a list or without. So what the first one does with it can decide what the second one
 * finds, also in a step that changes nothing that the first one reads. In half of the states the first one leaves the name alone, and these come first. DIR/twin has the same models, but there the first condition has the value written in place. Only where TLC itself tells the two apart, a
 * model says something.
 */
public class Pairs {
  static final String U = "((SUBSET {1, 2}) \\cup (SUBSET {2, 3}))";
  /** A value, something that is an argument for it or a member of it, and `f` for a function. `$`: a number that depends on the state, or not. */
  static final String[][] VALUES = {
      {"[a1 \\in {}, b1 \\in {1} |-> 1]", "1", "f"}, {"[a1 \\in {}, b1 \\in {$} |-> 1]", "1", "f"}, {"[a1 \\in {} |-> 1]", "1", "f"}, {"[a1 \\in SUBSET {1, $} |-> 1]", "{1}", "f"}, {"[a1, b1 \\in {1, 2} |-> a1 + $]", "<<1, 2>>", "f"}, {"[a1 \\in {1, 2} |-> a1 + $]", "1", "f"},
      {"[a1 \\in {1, 2} |-> IF a1 = 2 THEN Head(<<>>) ELSE $]", "1", "f"}, {"[a1 \\in 1..2 |-> IF a1 = 2 THEN Head(<<>>) ELSE $]", "1", "f"}, {"[a1, b1 \\in {1, 2} |-> IF b1 = 2 THEN Head(<<>>) ELSE $]", "<<1, 1>>", "f"}, {"[a1 \\in " + U + " |-> $]", "{2}", "f"}, {"[<<a1, b1>> \\in {1, 2} \\X {3} |-> a1 + $]", "<<1, 3>>", "f"},
      {"[a1 \\in {1, 2} |-> [b1 \\in SUBSET {1} |-> $]]", "1", "f"}, {"[a1 \\in {1} |-> " + U + "]", "1", "f"}, {"[[a1 \\in SUBSET {1, 2} |-> $] EXCEPT ![{1}] = 7]", "{1}", "f"},
      {U, "{2}", "s"}, {"((SUBSET {1, $}) \\cup (SUBSET {2, 3}))", "{2}", "s"}, {"((SUBSET {1}) \\cup {{5}, {$}, {1}})", "{1}", "s"}, {"(UNION {SUBSET {1, 2}, SUBSET {2, $ + 3}})", "{2}", "s"}, {"{x \\in " + U + " : Cardinality(x) < 2}", "{2}", "s"}, {"{x \\in " + U + " : Cardinality(x) > 7 + $}", "{2}", "s"},
      {"(" + U + " \\ {{3}})", "{2}", "s"}, {"(({1, 2} \\X {3}) \\cup ({2, 0} \\X {3}))", "<<1, 3>>", "s"}, {"({{2}, {3}} \\cup (SUBSET {1}))", "{2}", "s"}, {"(SUBSET {1, 2})", "{2}", "s"}, {"({1, 2} \\X {$})", "<<1, $>>", "s"}, {"[{1} -> {5, $}]", "<<5>>", "s"}, {"[a : {1, 2}, b : " + U + "]", "[a |-> 1, b |-> {2}]", "s"}};
  /** `@`: the value, `%`: what belongs to it. */
  static final String[] ANY = {"@ = @", "@ # <<n>>", "<<@, 1>> # <<n, 2>>", "[a |-> @] = [a |-> @]", "Cardinality({@, <<n, n>>}) = 2", "{@} # {<<n>>}", "ToString(@) # \"\"", "PrintT(@)", "@ \\in {@}", "[zq \\in {@} |-> 1][@] = 1", "TLCFP(@) = TLCFP(@)", "[zq \\in {1} |-> @][1] = @", "(IF n > 100 THEN 1 ELSE @) # <<n>>", "(CHOOSE zq \\in {@} : TRUE) = @", "LET z7 == @ IN z7 = z7",
      "<<@>>[1] # <<n>>", "[a |-> @].a # <<n>>", "\\A zq \\in {@} : zq # <<n>>", "Append(<<>>, @)[1] # {7}"};
  static final String[] FCN = {"@[%] = @[%]", "@[%] = 1 \\/ TRUE", "@[%] = 1 \\/ TRUE", "DOMAIN @ # {7}", "Cardinality(DOMAIN @) >= 0", "(\\A zx \\in DOMAIN @ : zx = zx)", "[@ EXCEPT ![%] = 9] # <<n>>", "(@ @@ (<<9, 9>> :> 1)) # <<>>", "DOMAIN Append(<<>>, @)[1] # {7}", "(% \\in DOMAIN @) \\/ TRUE", "Cardinality({@[zx] : zx \\in {%}}) = 1", "@ \\in [DOMAIN @ -> {1, 2, 3}] \\/ TRUE", "\\A zx \\in {%} : @[zx] = @[zx]"};
  static final String[] FCNLOOK = {"(@ \\in Seq(Nat)) \\/ TRUE", "([e2 \\in {1} |-> @][1] \\in Seq(Nat)) \\/ TRUE", "Len(@) >= 0", "(@ \\o <<1>>) # <<n>>", "(\"a\" \\in DOMAIN @) \\/ TRUE", "(<<\"a\", 1>> \\in DOMAIN @) \\/ TRUE", "(@ = <<>>) \\/ TRUE", "([zx \\in {1} |-> 5] = @) \\/ TRUE", "PrintT(DOMAIN @)", "IsFiniteSet(DOMAIN @)", "SubSeq(@, 1, 0) = <<>>", "(@ \\in [{1, 2} -> {1, 2, 3}]) \\/ TRUE", "IsInjective(@) \\/ TRUE",
      "([DOMAIN @ -> {1}] # {}) \\/ TRUE", "(<<n>> = @) \\/ TRUE", "PrintT(@[%])"};
  static final String[] SET = {"Cardinality(@) >= 0", "Cardinality(SUBSET @) > 0", "Cardinality([@ -> {1, 2}]) > 0", "Cardinality(@ \\X {1, 2}) >= 0", "[zx \\in @ |-> n] # <<n>>", "(% \\in @) \\/ TRUE", "(\\A zx \\in @ : zx = zx)", "(@ \\subseteq @)", "(@ \\cup {{n}}) # {}", "(@ \\cap @) # {{n}}", "(@ \\ {{n}}) # {<<n>>}", "UNION {@, {{n}}} # {}", "@ \\in SUBSET @", "IsFiniteSet(@)", "Cardinality({zx \\in @ : TRUE}) >= 0", "Cardinality({zx : zx \\in @}) >= 0"};
  static final String[] SETLOOK = {"(\"a\" \\in @) \\/ TRUE", "(<<\"a\">> \\in @) \\/ TRUE", "([zx \\in {1} |-> \"a\"] \\in @) \\/ TRUE", "(@ \\subseteq {x \\in SUBSET {1, 2, 3} : IF x = {} THEN 1 = \"a\" ELSE x = {3}}) \\/ TRUE", "(% \\in UNION {@, {\"a\"}}) \\/ TRUE", "(\"a\" \\in UNION {@}) \\/ TRUE", "ENABLED (o' \\in @ /\\ PrintT(o'))", "ENABLED (o' \\in @ /\\ (o' = % \\/ o' = 1))", "\\E zx \\in @ : PrintT(zx)", "Cardinality({zx \\in @ : PrintT(zx)}) >= 0", "Cardinality({PrintT(zx) : zx \\in @}) >= 0",
      "PrintT(CHOOSE zx \\in @ : PrintT(zx))", "([zx \\in @ |-> PrintT(zx)] # <<n>>)", "(\\A zx \\in @ : PrintT(zx))", "(@ \\cap {\"a\"}) # {n}", "({\"a\"} \\cap @) # {n}", "({\"a\"} \\ @) # {n}", "({\"a\"} \\subseteq @) \\/ TRUE", "PrintT(@ \\ {%})", "(<<1, \"a\">> \\in @) \\/ TRUE", "([a |-> \"a\"] \\in @) \\/ TRUE"};

  final Random r; Pairs(Random r) { this.r = r; } int i(int n) { return r.nextInt(n); } boolean p(int x) { return i(100) < x; } String of(String... l) { return l[i(l.length)]; }
  String put(String t, String v, String m) { return "(" + t.replace("@@", "\u0007").replace("%", m).replace("@", v).replace("\u0007", "@@") + ")"; }
  String use(boolean f) { return p(35) ? of(ANY) : f ? of(FCN) : of(SET); } String look(boolean f) { return p(12) ? of(ANY) : p(15) ? f ? of(FCN) : of(SET) : f ? of(FCNLOOK) : of(SETLOOK); }
  /** The model, its twin, the configuration, and its form. */
  String[] model(String name) {
    String[] v = VALUES[i(VALUES.length)]; boolean f = v[2].equals("f"); String dep = of("1", "1", "v", "w"), value = v[0].replace("$", dep), member = v[1].replace("$", dep);
    String form = of("let", "let", "let", "two", "two", "part", "inner", "arg", "arg", "args", "bound", "split", "nested"), a = "q", b = "q", head, tail = "";
    switch (form) {
      case "two": head = "LET q == " + value + " g == q IN "; if (p(50)) b = "g"; else a = "g"; break;
      case "part": head = "LET q == " + value + " g == <<q, 1>> IN "; if (p(50)) b = "g[1]"; else a = "g[1]"; break;
      case "inner": head = "LET q == " + value + " g == [a |-> q] IN "; if (p(50)) b = "g.a"; else a = "g.a"; break;
      case "arg": head = "P(q)"; break; case "args": head = "P(q, g)"; b = "g"; break; case "bound": head = "\\A q \\in {" + value + "} : "; break; default: head = "LET q == " + value + " IN ";
    }
    boolean first = p(85); String use = use(f), look = look(f), late = "n > " + of("8", "8", "20"), more = p(25) ? " /\\ (" + late + " => " + put(look(f), b, member) + ")" : "";
    String on = "(v = 0 => " + put(use, a, member) + ")", off = "(v = 0 => " + put(use, value, member) + ")", then = "(" + late + " => " + put(look, b, member) + ")" + more; if (form.equals("nested")) then = "(" + late + " => LET g == q IN " + put(look, "g", member) + ")" + more;
    if (form.equals("split")) { on = "(IF v = 0 THEN " + put(use, a, member) + " ELSE TRUE)"; off = "(IF v = 0 THEN " + put(use, value, member) + " ELSE TRUE)"; }
    String where = of("inv", "inv", "inv", "inv", "inv", "inv", "con", "acon", "prop"); StringBuilder m = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt, Functions\nVARIABLES n, v, w, o\nvars == <<n, v, w, o>>\n");
    m.append("Init == n = 0 /\\ v \\in {0, 1} /\\ w = 0 /\\ o = 0\nNext == n < ").append(of("14", "40", "90")).append(" /\\ n' = n + (IF v = 1 THEN 3 ELSE 1) /\\ v' = v /\\ w' = ").append(of("w", "w", "(IF n % 4 = 3 THEN 1 - w ELSE w)")).append(" /\\ o' = 0\n");
    String[] all = new String[2]; for (int k = 0; k < 2; k++) {
      String one = k == 0 ? on : off, body = first ? one + " /\\ " + then : then + " /\\ " + one, text = m.toString(), e;
      if (form.equals("arg")) { text += "P(q) == " + body + "\n"; e = "P(" + value + ")"; } else if (form.equals("args")) { text += "P(q, g) == " + body + "\n"; e = "LET z1 == " + value + " IN P(z1, z1)"; } else e = head + "(" + body + ")";
      all[k] = text + (where.equals("prop") ? "Inv == [][" + e + "]_vars\n" : "Inv == " + e + "\n") + "====\n";
    }
    return new String[] {all[0], all[1], "CHECK_DEADLOCK FALSE\nINIT Init\nNEXT Next\n" + (where.equals("inv") ? "INVARIANT" : where.equals("con") ? "CONSTRAINT" : where.equals("acon") ? "ACTION_CONSTRAINT" : "PROPERTY") + " Inv\n", form + " " + (f ? "function" : "set") + " " + where};
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]), w = d.resolve("twin"); Files.createDirectories(w); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]); StringBuilder l = new StringBuilder();
    for (int k = 0; k < count; k++) { String n = "Pair" + seed + "x" + k; String[] m = new Pairs(new Random(seed * 1000003L + k * 7919L)).model(n); Files.writeString(d.resolve(n + ".tla"), m[0]); Files.writeString(w.resolve(n + ".tla"), m[1]); Files.writeString(d.resolve(n + ".cfg"), m[2]); Files.writeString(w.resolve(n + ".cfg"), m[2]); l.append(n + " " + m[3] + "\n"); }
    Files.writeString(d.resolve("list.txt"), l.toString()); System.out.println(count + " models");
  }
}
