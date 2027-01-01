import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Writes modules with long rows of functions, `1 :> "a" @@ 2 :> "b" @@ ...`, each with a configuration: what `tlc2.tool.impl.Merge` works out in one go. The arguments are numbers, strings, both, pairs, sets, model values, or something that TLC can't compare; the same argument comes more than once, and so does one that is below 0 or very large; between them stand
 * records, sequences, empty functions, functions of a range, names, calls, LET, values that depend on the state, and what is no function at all. Some rows stand in brackets, in another row, or on the right side of one. Every module prints the functions, compares them, asks for values, has them in its states, or fails.
 *
 *   java Rows.java DIR HOW-MANY [FIRST]
 *
 * TLC and the port have to print the same, with `compare/Compare.java` or as models.
 */
public class Rows {
  static Random r; static int n(int k) { return r.nextInt(k); } static String one(String... l) { return l[n(l.length)]; }
  static int kind, odd;

  static String argument() {
    switch (n(odd) == 0 ? n(8) : kind) {
      case 0: return "" + n(40); case 1: return "\"" + one("a", "b", "c", "d", "e", "f", "") + one("", "1", "2", "x", "yz") + "\""; case 2: return one("2147483647", "-2147483647", "-1", "-2", "0", "-0", "1000000", "65536", "-65536", "" + n(2000000000), "-" + n(2000000000), "" + 1024 * n(1000));
      case 3: return "<<" + n(3) + ", " + (n(odd) < 60 && n(6) == 0 ? one("\"a\"", "{}", "TRUE") : "" + n(3)) + ">>"; case 4: return "{" + n(4) + ", " + n(4) + "}"; case 5: return n(odd) < 60 && n(6) == 0 ? one("TRUE", "FALSE") : one("M1", "M2", "N1", "" + n(9)); case 6: return one("x", "x + 1", "Two", "F(3)", "Word", "(CHOOSE q \\in 1..9 : q > 4)", "1 + 1", "[a |-> 1]"); default: return one("(1..2)", "{}", "<<>>", "\"1\"", "3");
    }
  }
  static String value() { return one("" + n(9), "\"v" + n(9) + "\"", "<<" + n(3) + ">>", "{2, 1, " + n(3) + "}", "[a |-> " + n(4) + "]", "x", "F(" + n(5) + ")", "TRUE", "M1", "(1 :> 2)", "{}", "(x = 1)", "{<<2, 1>>, <<1, 2>>}"); }
  /** One function of a row. Mostly one that TLC can put together with the others. */
  static String function(int deep) {
    if (n(odd) != 0 && n(5) == 0) return kind == 1 ? one("[a |-> " + value() + ", zz |-> " + value() + "]", "[c1 |-> " + value() + "]", "<<>>", "[q \\in {\"b\", \"a\"} |-> q]", "[b2 |-> 1, a |-> x, d |-> 2, c |-> 3]", "(\"yz\" :> 1 @@ \"b\" :> 2)", "[q \\in {" + argument() + ", " + argument() + "} |-> x]")
        : kind == 0 || kind == 2 ? one("<<" + value() + ", " + value() + ">>", "<<>>", "One", "G", "H(x)", "H(2)", "[q \\in 0..2 |-> q]", "[q \\in {5, 1, 3} |-> x]", "[q \\in {} |-> 1]", "(IF x = 0 THEN 7 :> 1 ELSE 8 :> 2)", "(LET l == 9 :> 1 IN l)", "Table[1]", "[One EXCEPT ![1] = 5]", "(3 :> 1 @@ 1 :> 2)", "(x :> 1)", "(x + 1 :> x)", "[q \\in -3..-1 |-> q]", "[q \\in {" + argument() + ", " + argument() + "} |-> q]", "(1 :> PrintT(" + n(9) + "))", "((IF PrintT(" + n(9) + ") THEN 4 ELSE 5) :> 1)")
        : one("<<>>", "[q \\in {} |-> 1]", "[q \\in {" + argument() + ", " + argument() + "} |-> x]", "(" + argument() + " :> x)");
    final int k = n(odd) == 0 ? n(20) : 0;
    switch (k) {
      case 1: return "<<" + value() + ", " + value() + ">>"; case 2: return "[" + one("a", "b", "c1", "zz") + " |-> " + value() + ", " + one("b2", "e", "d") + " |-> " + value() + "]"; case 3: return one("<<>>", "[q \\in {} |-> 1]"); case 4: return "[q \\in " + one("1..3", "0..2", "{2, 1, 5}", "{\"a\", \"b\"}", "3..1", "{" + argument() + ", " + argument() + "}") + " |-> " + one("q", "x", "1") + "]";
      case 5: return one("One", "G", "H(2)", "H(x)", "(IF x = 0 THEN 7 :> 1 ELSE 8 :> 2)", "(LET l == 9 :> 1 IN l)", "Table[1]", "[One EXCEPT ![1] = 5]", "(CASE x = 0 -> One [] OTHER -> <<4>>)"); case 6: return deep > 2 ? "One" : "(" + row(2 + n(12), deep + 1) + ")"; case 7: return n(4) == 0 ? one("5", "\"s\"", "{1}", "TRUE", "M1", "F") : "1 :> 2";
      case 8: return "(" + argument() + " :> " + value() + ")"; case 9: return "PrintT(" + argument() + ") :> " + value(); case 11: return one("[q \\in 1..3 |-> q.a]", "[q \\in Int |-> q]", "[q \\in {1, \"a\"} |-> q]", "[q \\in {1, 2} |-> IF q = 2 THEN Head(<<>>) ELSE 1]"); case 10: return "(" + argument() + " :> PrintT(" + n(9) + "))"; default: return argument() + " :> " + value();
    }
  }
  static String row(int k, int deep) { final StringBuilder b = new StringBuilder(function(deep)); for (int i = 1; i < k; i++) b.append(n(6) == 0 ? "\n  " : " ").append("@@ ").append(function(deep)); return b.toString(); }

  static String module(String name) {
    final StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC" + one("", "", ", Bags") + "\nCONSTANTS M1, M2, N1\nVARIABLE x\nTwo == 2\nWord == \"a1\"\nF(p) == p * 2 - 1\nOne == 1 :> \"one\" @@ 2 :> \"two\"\nG == [q \\in 1..2 |-> q]\nH(p) == p :> p\nTable == <<One, G>>\n");
    final int m = 2 + n(4), all = n(3) > 0 ? n(3) : 3 + n(3), few = n(5) == 0 ? 3 + n(9) : n(3) == 0 ? 60 : 1000000; final String[] l = new String[m];
    for (int i = 0; i < m; i++) { kind = n(12) == 0 ? n(6) : all; odd = few; final boolean p = n(3) == 0; l[i] = "T" + i + (p ? "(" + (kind == 1 ? one("\"a\"", "\"zz\"", "Word") : one("3", "x", "x + 1")) + ")" : ""); b.append("T" + i + (p ? "(p)" : "") + " == " + (p && n(2) == 0 ? "p :> p @@ " : "") + row(n(5) == 0 ? 2 + n(6) : 7 + n(n(20) == 0 ? 400 : n(4) == 0 ? 120 : 24), 0) + (n(9) == 0 && kind != 1 ? "\n  @@ x :> 1" : "") + "\n"); }
    b.append("Init == x = 0\nNext == /\\ x < 3\n        /\\ x' = x + 1\n");
    for (int i = 0; i < m; i++) { final String t = l[i]; b.append("        /\\ " + one("PrintT(" + t + ")", "PrintT(DOMAIN " + t + ")", "PrintT(" + t + " = " + t + ")", "PrintT(DOMAIN " + t + " = DOMAIN " + l[n(m)] + ")", "PrintT(Cardinality({" + t + ", " + t + "}))", "PrintT({ToString(" + t + "[q]) : q \\in DOMAIN " + t + "})", "PrintT(" + t + "[CHOOSE q \\in DOMAIN " + t + " : TRUE])", n(few) == 0 ? "PrintT(" + t + "[" + argument() + "])" : "PrintT(DOMAIN " + t + " = {})", "LET t == " + t + " IN PrintT(<<t, DOMAIN t, t>>)", "PrintT({t \\in DOMAIN " + t + " : ToString(" + t + "[t]) = \"1\"})", "PrintT(" + t + " @@ " + l[n(m)] + ")", "PrintT([" + t + " EXCEPT ![" + argument() + "] = 0])", "PrintT(ToString(" + t + "))") + "\n"); }
    return b + "====\n";
  }

  public static void main(String[] a) throws Exception {
    final Path d = Path.of(a[0]); Files.createDirectories(d); final int first = a.length > 2 ? Integer.parseInt(a[2]) : 1;
    for (int i = first; i < first + Integer.parseInt(a[1]); i++) { r = new Random(i * 7919L + 17); final String m = "Rw" + i; Files.writeString(d.resolve(m + ".tla"), module(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCONSTANTS M1 = M1 M2 = M2 N1 = 7\nCHECK_DEADLOCK FALSE\n"); }
  }
}
