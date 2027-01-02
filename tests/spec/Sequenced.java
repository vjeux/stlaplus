import java.nio.file.*;
import java.util.*;

/**
 * Sequenced DIR SEED COUNT: writes models with sequences in the state and with sets of sequences that are constants: `Seq(S)`, alone or as a part of [a : Seq(S)], [D -> Seq(S)], Seq(S) \X T, SUBSET Seq(S), unions and `Seq(Seq(S))`. S can be made of sets that TLC does not list, and some of its
 * members can be of another kind than those that a sequence has, so that TLC fails for some states and not for others: it looks at one element after the other, and ends at the first one that is not in S. What is asked stands in `h`, and in most models the last state violates the
 * invariant, so that TLC prints all states. Compare them with `Onoff.java`.
 */
public class Sequenced {
  private final Random r; private final boolean mixed; private Sequenced(long seed) { r = new Random(seed * 6271 + 17); mixed = r.nextInt(3) == 0; }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** Values of an element: numbers, strings, records, pairs, sets. */
  private static final String[][] VALUES = {{"1", "2", "(n % 4)", "(n * n) % 5", "7"}, {"\"a\"", "\"b\"", "(IF n % 3 = 0 THEN \"a\" ELSE \"c\")"}, {"[t |-> \"req\", c |-> n % 3]", "[t |-> \"ack\", c |-> 0]", "[t |-> \"rel\", c |-> 1]"}, {"<<1, n % 3>>", "<<n % 4, \"a\">>", "<<2, 2>>"}, {"{1}", "{n % 3, 2}", "{}", "{1, 2}"}};
  private static final String[][] SETS = {{"0..3", "{1, 2, 7}", "Nat", "Int", "({1, 2} \\cup 3..4)", "(Nat \\ {2})", "{x \\in 0..9 : x # 2}"}, {"{\"a\", \"b\"}", "STRING", "{\"a\", \"b\", \"c\"}"}, {"[t : {\"req\", \"ack\", \"rel\"}, c : 0..1]", "([t : {\"req\"}, c : Nat] \\cup {[t |-> \"ack\", c |-> 0]})", "{[t |-> \"ack\", c |-> 0], [t |-> \"rel\", c |-> 1]}", "({[t |-> \"ack\", c |-> 0]} \\cup {[t |-> \"req\", c |-> k] : k \\in 0..1})", "[t : STRING, c : 0..2]", "[t : {\"req\"}, d : Nat]"},
    {"((0..3) \\X (0..2))", "(Nat \\X (0..2 \\cup {9}))", "{<<1, 0>>, <<1, 1>>}", "(Nat \\X STRING)", "[1..2 -> 0..2]"}, {"SUBSET (0..2)", "SUBSET Nat", "{{1}, {}, {1, 2}}", "SUBSET {1, 2}"}};
  private String set(int k) { return mixed && p(3) ? of(SETS[r.nextInt(SETS.length)]) : of(SETS[k]); }
  private String value(int k) { return mixed && p(9) ? of(VALUES[r.nextInt(VALUES.length)]) : of(VALUES[k]); }
  /** Another value in each step, a rare one among them. */
  private String values(int k) { StringBuilder b = new StringBuilder("(CASE n % 7 = ").append(r.nextInt(7)).append(" -> ").append(value(k)); for (int i = r.nextInt(3); i > 0; i--) b.append(" [] n % ").append(5 + i).append(" = ").append(r.nextInt(5)).append(" -> ").append(of(VALUES[k])); return b.append(" [] OTHER -> ").append(of(VALUES[k])).append(")").toString(); }
  private String model(String m) {
    int k = r.nextInt(SETS.length), most = 1 + r.nextInt(4), last = 20 + r.nextInt(30); StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, q, w, h\n"); String s = set(k);
    b.append("S == ").append(s).append("\nT == Seq(S)\nU == Seq(").append(set(k)).append(")\nR == [a : T, b : 0..2]\nF == [1..2 -> T]\nP == T \\X (0..2)\nV == Seq(T)\nC == T \\cup U\nZ == SUBSET T\nA(x) == Seq(x)\n");
    b.append("Init == n = 0 /\\ q = <<>> /\\ w = <<<<>>, <<>>>> /\\ h = 0\n");
    b.append("Step(x, y) == IF Len(x) >= ").append(most).append(" THEN ").append(of("Tail(x)", "<<>>", "SubSeq(x, 2, Len(x))")).append(" ELSE ").append(of("Append(x, y)", "Append(x, y)", "<<y>> \\o x")).append("\n");
    b.append("Next == n < ").append(last).append(" /\\ n' = n + 1 /\\ q' = Step(q, ").append(values(k)).append(") /\\ w' = [w EXCEPT ![(n % 2) + 1] = Step(@, ").append(values(k)).append(")] /\\ h' = ").append(ask(k)).append("\n");
    b.append("Inv == ").append(p(4) ? condition(k) : p(4) ? "(" + condition(k) + ") \\in BOOLEAN" : "n < " + last).append("\n====\n"); return b.toString();
  }
  private String sequence() { if (mixed && p(12)) return of("n", "h", "[x \\in {n} |-> 1]", "\"ab\"", "{}"); return of("q", "q", "w[1]", "w[2]", "Tail(Append(q, 1))", "w[(n % 2) + 1]"); }
  private String constant() { return of("T", "T", "T", "U", "C", "A(S)", "Seq(S)"); }
  /** Every third one only counts late in the run: what fails there fails in the code and not before there is any. */
  private String condition(int k) { return p(3) ? "(n < " + (10 + r.nextInt(12)) + " \\/ " + condition0(k) + ")" : condition0(k); }
  private String condition0(int k) {
    switch (r.nextInt(12)) {
      case 0: case 1: case 2: return sequence() + of(" \\in ", " \\in ", " \\notin ") + constant(); case 3: return "[a |-> " + sequence() + ", b |-> n % 4] \\in R"; case 4: return "w \\in F"; case 5: return "<<" + sequence() + ", n % 4>> \\in P";
      case 6: return of("w \\in V", "<<q>> \\in V", "<<>> \\in V"); case 7: return "{" + sequence() + "} " + of("\\in Z", "\\subseteq T"); case 8: return "\\A x \\in {q, w[1]} : x \\in " + constant(); case 9: return "Cardinality({x \\in {q, w[1], w[2]} : x \\in " + constant() + "}) < 3";
      case 10: return "[z \\in 1..(n % 4) |-> " + value(k) + "] \\in T"; default: return "((n % 3 = 0 \\/ " + sequence() + " \\in T) /\\ " + sequence() + " \\in U)";
    }
  }
  private String ask(int k) { return p(9) ? "0" : "<<" + condition(k) + ", " + condition(k) + (p(2) ? "" : ", " + condition(k)) + ">>"; }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) { String m = "Sq" + seed + "_" + i; Files.writeString(d.resolve(m + ".tla"), new Sequenced(seed * 100000 + i).model(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"); }
  }
}
