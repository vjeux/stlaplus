import java.nio.file.*;
import java.util.*;

/**
 * FramesOf DIR SEED COUNT: specifications for `Frames.java`, in which a value of the state changes in place while the search is in the middle of an expression, and the frames of the debugger still have to show it as it was. Functions with a domain that is written in the wrong order, `:>` and `@@`, records with their fields in the wrong order, functions that TLC keeps as they were written until
 * somebody wants all their values (over SUBSET, products, sets of functions, and recursive ones), with bodies that print; in tuples, records and sets. In the same step they are compared, counted, printed, made a member of a set, changed with EXCEPT, and given to operators and LETs. Some have an invariant, a constraint, a view, or an error. With `-Dwait=true` the search waits in the
 * middle of an expression until there is a file `go_NAME`, so that a client can connect there (`CSV.tla` of the CommunityModules has to be beside them).
 */
public final class FramesOf {
  static final boolean WAIT = Boolean.getBoolean("wait");
  private static final String DEFS = """
      Same(x) == x = x /\\ Cardinality({x, x}) = 1
      RECURSIVE Deep(_, _)
      Deep(x, d) == IF d = 0 THEN {x} # {} ELSE LET y == <<x, d>> IN Same(y) /\\ Deep(x, d - 1)
      Say(x) == IF PrintT(<<"say", x>>) THEN x ELSE x
      Rf[d \\in {w \\in 0..3 : TRUE}] == IF d = 0 THEN [q \\in {w \\in {3, 1, 2} : w > 0} |-> q] ELSE [q \\in {w \\in {2, 3, 1} : w > 0} |-> Rf[d - 1][q] + 1]
      Rg[d \\in 0..3] == IF d = 0 THEN 1 ELSE Say(d) * Rg[d - 1]
      RECURSIVE Sum(_, _)
      Sum(x, d) == IF d = 0 THEN 0 ELSE x[d] + Sum(x, d - 1)
      """;
  private final Random r;
  private int names;
  private FramesOf(Random r) { this.r = r; }
  private int i(int n) { return r.nextInt(n); }
  private boolean p(int percent) { return i(100) < percent; }
  private String of(String... s) { return s[i(s.length)]; }

  private String num(int deep) { return deep > 1 ? of("1", "2", "n", "0") : of("n", "0", "1", "2", "3", "(n + 1)", "Cardinality(g)", "f[1]"); }
  /** A function with the domain {1, 2, 3}. */
  private String function(int deep) {
    if (p(38)) return filtered(deep);
    return switch (i(9)) {
      case 0 -> "[q \\in {3, 1, 2} |-> " + num(deep) + "]";
      case 1 -> "[q \\in {2, 3, 1} |-> q + n]";
      case 2 -> "(3 :> " + num(deep) + " @@ 1 :> " + num(deep) + " @@ 2 :> 0)";
      case 3 -> "[q \\in {3, 2, 1} |-> IF q = 2 THEN n ELSE q]";
      case 4 -> "[q \\in 1..3 |-> 3 - q]";
      case 5 -> "(2 :> 1 @@ 3 :> n @@ 1 :> 2)";
      case 6 -> "[f EXCEPT ![2] = " + num(deep) + "]";
      case 7 -> "[q \\in UNION {{3}, {1, 2}} |-> n]";
      default -> "[f EXCEPT ![1] = @ + 1, ![3] = n]";
    };
  }
  /** The same, and the domain is a filter or a union. */
  private String filtered(int deep) {
    String b = of("q", "n", "q + n", "Say(q)", "Say(q + n)", "IF q = 2 THEN n ELSE q", "<<q, n>>[1]");
    return switch (i(6)) {
      case 0, 1 -> "[q \\in {w \\in {3, 1, 2, 7} : w < 5} |-> " + b + "]";
      case 2 -> "[q \\in {w \\in {3, 1, 2} : TRUE} |-> " + b + "]";
      case 3 -> "[q \\in ({3, 1} \\cup {w \\in 1..2 : w > 0}) |-> " + b + "]";
      case 4 -> "Rf[3]";
      default -> "[[q \\in {w \\in {3, 1, 2} : w > 0} |-> " + b + "] EXCEPT ![2] = " + num(deep) + "]";
    };
  }
  /** One that TLC keeps as it was written. */
  private String written() {
    String b = of("q", "n", "Say(q)", "Say(<<q, n>>)", "IF q = {1} THEN n ELSE q", "{q, <<n>>}");
    String f = "[q \\in " + of("SUBSET {2, 1}", "({2, 1} \\X {n, 0})", "[{2, 1} -> {1, 0}]", "[c : {2, 1}, a : {n}]", "{w \\in SUBSET {2, 1} : w # {}}") + " |-> " + b + "]";
    return switch (i(7)) {
      case 0 -> "Rg";
      case 1 -> "<<" + f + ", n>>";
      case 2 -> "[c |-> " + f + ", a |-> n]";
      case 3 -> "[" + f + " EXCEPT ![{1}] = n]";
      default -> f;
    };
  }
  private String record(int deep) {
    return switch (i(6)) {
      case 0 -> "[c |-> " + num(deep) + ", a |-> " + num(deep) + ", b |-> " + (deep < 2 ? any(deep + 1) : "0") + "]";
      case 1 -> "[b |-> {3, 1}, c |-> 2, a |-> n]";
      case 2 -> "[h EXCEPT !.a = " + num(deep) + "]";
      case 3 -> "(\"c\" :> 1 @@ \"a\" :> n @@ \"b\" :> 0)";
      case 4 -> "[q \\in {\"c\", \"a\", \"b\"} |-> n]";
      default -> "[c |-> [z |-> 1, y |-> n], b |-> <<" + num(deep) + ">>, a |-> 0]";
    };
  }
  private String set(int deep) {
    return switch (i(6)) {
      case 0 -> "{" + num(deep) + ", 3, 1}";
      case 1 -> deep < 2 ? "{" + function(deep + 1) + ", " + function(deep + 1) + "}" : "{2, 1}";
      case 2 -> deep < 2 ? "{" + record(deep + 1) + "}" : "{}";
      case 3 -> "UNION {{2, n}, {1}}";
      case 4 -> "{<<2, 1>>, <<1, n>>}";
      default -> "(g \\cup {n + 4, 0})";
    };
  }
  private String any(int deep) {
    return switch (i(5)) {
      case 0 -> function(deep);
      case 1 -> record(deep);
      case 2 -> set(deep);
      case 3 -> deep < 2 ? "<<" + function(deep + 1) + ", " + record(deep + 1) + ">>" : "<<n>>";
      default -> num(deep);
    };
  }
  /** A condition that sorts, lists, prints or compares the value `v`. */
  private String use(String v) {
    String q = "q" + names++;
    return switch (i(16)) {
      case 0 -> "Cardinality({" + v + ", " + v + "}) = 1";
      case 1 -> v + " = " + v;
      case 2 -> "ToString(" + v + ") # \"x\"";
      case 3 -> v + " \\in {" + any(1) + ", " + v + "}";
      case 4 -> "(LET " + q + " == " + v + " IN " + q + " = " + q + " /\\ Cardinality({" + q + "}) = 1)";
      case 5 -> "Same(" + v + ")";
      case 6 -> "Same({" + v + "})";
      case 7 -> "(\\E " + q + " \\in {" + v + "} : " + q + " = " + v + ")";
      case 8 -> "<<" + v + ", 1>> \\in {<<" + v + ", 1>>, <<" + v + ", 2>>}";
      case 9 -> "Sum(f, 3) >= 0";
      case 10 -> "DOMAIN f = {2, 1, 3}";
      case 11 -> "DOMAIN h # {}";
      case 12 -> "PrintT(" + v + ")";
      case 13 -> "Deep(" + v + ", 2)";
      case 14 -> "(CHOOSE " + q + " \\in {" + v + ", " + v + "} : TRUE) = " + v;
      default -> "TLCEval(" + v + ") = " + v;
    };
  }

  private String[] model(String name) {
    List<String> step = new ArrayList<>(List.of("n < " + (2 + i(2)), "n' = n + 1", "f' = " + (p(30) ? "f" : function(0)), "g' = " + (p(30) ? "g" : set(0)), "h' = " + (p(30) ? "h" : record(0)), "k' = " + (p(50) ? written() : any(0))));
    for (int uses = 1 + i(4); uses > 0; uses--) {
      boolean next = p(35);
      String v = of("f", "g", "h", "k");
      step.add(next ? step.size() : 1 + i(step.size()), "(" + use(next ? v + "'" : v) + ")");
    }
    if (p(60)) {
      String q = "q" + names++;
      step.add(p(50) ? "(\\E " + q + " \\in {1, 2} : " + q + " + n > 0 /\\ " + use("k'") + " /\\ n + " + q + " < 9)" : "(LET " + q + " == k' IN n >= 0 /\\ " + use(q) + " /\\ " + use(q) + " /\\ n < 7)");
    }
    if (WAIT) step.add(1 + i(step.size()), "(n # " + i(3) + " \\/ Wait)");
    String more = "", cfg = "";
    switch (i(9)) {
      case 0, 1 -> { more = "Inv == " + use(of("f", "h", "k", "g")) + (p(20) ? " /\\ n < 2" : "") + "\n"; cfg = "INVARIANT Inv\n"; }
      case 2 -> { more = "Con == " + use(of("f", "h", "k")) + "\n"; cfg = "CONSTRAINT Con\n"; }
      case 3 -> { more = "Vw == <<n, " + of("f", "h", "k", "{h, f}") + ">>\n"; cfg = "VIEW Vw\n"; }
      case 4 -> { more = "Act == " + use(of("f'", "h'", "k'")) + "\n"; cfg = "ACTION_CONSTRAINT Act\n"; }
      case 5 -> step.add("(n < 1 \\/ " + of("f[7] = 1", "h.zz = 1", "Assert(FALSE, <<f, h>>)", "k' = 1 \\/ {f, 3} # {}") + ")");
      default -> { }
    }
    String t = "---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC" + (WAIT ? ", CSV" : "") + "\nVARIABLES n, f, g, h, k\n" + DEFS;
    if (WAIT) t += "Wait == n >= 0 /\\ PrintT(\"waiting\") /\\ ~(\\A a \\in 1..1000 : \\A b \\in 1..1000 : \\A c \\in 1..1000 : CSVRecords(\"go_" + name + "\") + 0 * n = 0)\n";
    t += "Init == n = 0 /\\ f = [q \\in {3, 1, 2} |-> q] /\\ g = {3, 1} /\\ h = " + of("[c |-> 1, a |-> 2, b |-> {2, 1}]", "[b |-> 0, a |-> <<1>>, c |-> n]") + " /\\ k = " + of("f", "<<h, f>>", "{h}", "[q \\in {2, 1} |-> f]", "h") + "\n" + more;
    boolean second = p(35);
    if (second) t += "Other == n > 0 /\\ n < 3 /\\ " + use("h") + " /\\ n' = n + 1 /\\ f' = f /\\ h' = " + record(0) + " /\\ g' = {} /\\ k' = f\n";
    t += "Step == /\\ " + String.join("\n        /\\ ", step) + "\nNext == Step" + (second ? " \\/ Other" : "") + "\n====\n";
    return new String[] {t, "INIT Init\nNEXT Next\n" + cfg + "CHECK_DEADLOCK FALSE\n"};
  }

  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]);
    int count = Integer.parseInt(a[2]);
    Files.createDirectories(d);
    for (int n = 0; n < count; n++) {
      String m = "F" + n;
      String[] w = new FramesOf(new Random(Long.parseLong(a[1]) * 1000003L + n * 7919L)).model(m);
      Files.writeString(d.resolve(m + ".tla"), w[0]);
      Files.writeString(d.resolve(m + ".cfg"), w[1]);
    }
    System.out.println(count + " specifications");
  }
}
