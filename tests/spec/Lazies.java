import java.nio.file.*;
import java.util.*;
/**
 * Random models with sets that TLC keeps as they were written, for `Onoff.java`: Lazies DIRECTORY FIRST COUNT. Products, sets of records, of functions and of subsets, and what is left of them without the members of another set. TLC goes through these in an order that depends on how they
 * were written, and works out only what it needs. So the states print themselves in the order in which they are found, and every third model compares members of different kinds from some step on.
 */
public class Lazies {
  private final Random r; private final int kind; private final boolean bad; private int names; private Lazies(long s) { r = new Random(s * 7919 + 61); kind = r.nextInt(5); bad = p(3); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String small() { return of("(1..2)", "{1, 3}", "{3, 1}", "(0..2)", "S", "{2}", "({3} \\cup {1})", "{}"); }
  /** A member of the kind that all sets of this model have. */
  private String one(int d) {
    String a = of("1", "2", "3", "(n % 3)", "(n % 4)"), b = of("1", "2", "3", "(n % 3)", "Cardinality(e)");
    switch (kind) { case 0: return "<<" + a + ", " + b + ">>"; case 1: return "[a |-> " + a + ", b |-> " + b + "]"; case 2: return "[i \\in 1..2 |-> " + of(a, "i", "(i + n) % 3") + "]"; case 3: return of("{" + a + "}", "{" + a + ", " + b + "}", "{}", "1..(n % 3)"); default: return "<<" + a + ", " + b + ", 1>>"; }
  }
  /** One that TLC does not list. */
  private String base() {
    switch (kind) { case 0: return "(" + small() + " \\X " + small() + ")"; case 1: return "[a : " + small() + ", b : " + small() + "]"; case 2: return "[1..2 -> " + small() + "]"; case 3: return "(SUBSET " + small() + ")"; default: return "(" + small() + " \\X " + small() + " \\X {1})"; }
  }
  private String lazy(int d) {
    if (d <= 0) return p(4) ? "Big" : base(); int me = ++names; String x = "x" + me;
    switch (r.nextInt(9)) {
      case 0: case 1: case 2: case 3: return "(" + lazy(d - 1) + " \\ " + set(d - 1) + ")"; case 4: return "(" + lazy(d - 1) + " \\cup " + lazy(d - 1) + ")"; case 5: return "{" + x + " \\in " + lazy(d - 1) + " : " + cond(x) + "}"; case 6: return "(" + lazy(d - 1) + " \\cap " + set(d - 1) + ")";
      case 7: return "(IF " + of("n % 2 = 0", "e = {}", "n > 2") + " THEN " + lazy(d - 1) + " ELSE " + lazy(d - 1) + ")"; default: return "(LET t" + me + " == " + lazy(d - 1) + " IN t" + me + " \\ e)";
    }
  }
  private String cond(String x) {
    switch (kind) { case 0: case 4: return of(x + "[1] # " + x + "[2]", x + "[1] = n % 3", x + "[2] > 1", x + " # c"); case 1: return of(x + ".a < " + x + ".b", x + ".b = n % 3", x + " # c"); case 2: return of(x + "[1] = " + x + "[2]", x + "[2] = n % 3", x + " # c"); default: return of("Cardinality(" + x + ") = n % 3", "1 \\in " + x, x + " # c", x + " \\subseteq 1..2"); }
  }
  private String set(int d) {
    if (d <= 0 || p(3)) return of("e", "e", "{" + one(0) + "}", "{" + one(0) + ", " + one(0) + "}"); String x = "x" + ++names;
    switch (r.nextInt(5)) { case 0: return "(e \\cup {" + one(0) + "})"; case 1: return "{" + x + " \\in e : " + cond(x) + "}"; case 2: return "{" + x + " \\in " + lazy(d - 1) + " : " + cond(x) + "}"; case 3: return bad ? "(IF n < " + of("2", "4") + " THEN e ELSE {" + of("7", "\"x\"", "<<1>>", "<<1, \"x\">>") + "})" : "e"; default: return "(e \\ {" + one(0) + "})"; }
  }
  private String say() {
    int me = ++names; String x = "y" + me;
    switch (r.nextInt(9)) {
      case 0: return "(" + lazy(2) + " = " + of(lazy(1), set(1), "{}") + ")"; case 1: return "Cardinality(" + lazy(2) + ")"; case 2: return "(\\E " + x + " \\in " + lazy(2) + " : " + cond(x) + ")"; case 3: return "(LET s" + me + " == " + lazy(2) + " IN IF s" + me + " = {} THEN 0 ELSE CHOOSE " + x + " \\in s" + me + " : TRUE)";
      case 4: return "(" + one(0) + " \\in " + lazy(2) + ")"; case 5: return "{" + of(x, "<<" + x + ", n>>") + " : " + x + " \\in " + lazy(2) + "}"; case 6: return "(e \\subseteq " + lazy(1) + ")"; case 7: return "(\\A " + x + " \\in " + lazy(1) + " : " + x + " \\in " + lazy(1) + " \\/ " + cond(x) + ")"; default: return "(" + lazy(1) + " # " + lazy(1) + ")";
    }
  }
  private String model(String name) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES n, e, c\nS == 1..3\nBig == " + of(base(), "(" + base() + " \\cup " + base() + ")", "(" + base() + " \\ {" + one(0).replaceAll("n % \\d|Cardinality\\(e\\)", "2").replace("(i + n)", "i").replace("1..(2)", "1..2") + "})") + "\n");
    b.append("Init == n = 0 /\\ e = {} /\\ c = ").append(kind == 0 ? "<<1, 1>>" : kind == 1 ? "[a |-> 1, b |-> 1]" : kind == 2 ? "<<1, 2>>" : kind == 3 ? "{1}" : "<<1, 1, 1>>").append("\n"); String x = "z" + ++names;
    b.append("Next == /\\ n < 5 /\\ n' = n + 1\n        /\\ \\/ \\E ").append(x).append(" \\in ").append(lazy(2)).append(" : e' = e \\cup {").append(x).append("} /\\ c' = ").append(x).append("\n           \\/ \\E ").append(x).append(" \\in ").append(lazy(1)).append(" : ").append(cond(x)).append(" /\\ e' = {").append(x).append(", ").append(one(0)).append("} /\\ c' = c\n");
    if (p(2)) b.append("           \\/ c' \\in ").append(lazy(1)).append(" /\\ e' = {c'}\n");
    if (p(2)) b.append("           \\/ e' = e \\cup {CHOOSE ").append(x).append(" \\in ").append(base()).append(" \\cup {").append(one(0)).append("} : ").append(x).append(" # c} /\\ c' = c\n");
    b.append("Few == Cardinality(e) < 3 /\\ TLCGet(\"distinct\") < 3000\nSay == PrintT(<<n, e, c, ").append(say()).append(", ").append(say()).append(">>)\nInv == n < ").append(2 + r.nextInt(5)).append(" \\/ ").append(of("e # " + lazy(1), "Cardinality(" + lazy(1) + ") > 0", "e \\subseteq " + lazy(1))).append("\n====\n"); return b.toString().replace("TLCGet(\"distinct\") < 3000", "TRUE");
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "Lz" + i; Files.writeString(d.resolve(m + ".tla"), new Lazies(i).model(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTRAINT Few\nINVARIANTS Say Inv\n"); }
  }
}
