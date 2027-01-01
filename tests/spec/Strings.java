import java.nio.file.*;
import java.util.*;

/**
 * Strings DIR SEED COUNT: models that make strings on the way, by `ToString`, `\o`, `Tail` and `SubSeq`, and keep them in variables, sequences, sequences of sequences and sets. TLC has strings in the order in which they were made, and that shows in what CHOOSE takes, in what \E begins with, and in how
 * a set is written. So it shows if the code makes a string that TLC has not made yet, or takes the text of a set or a record, which says how it was written. Some \E, \A, CHOOSE and maps go through an IF or a CASE whose ways are sets that TLC keeps as they were written: unions, filters of products, subsets and sets of functions.
 *
 * `java tests/spec/Strings.java /tmp/strings 1 600`, and then `Found.java` on that directory, which also compares all states.
 */
public class Strings {
  static Random r; static int names;
  static boolean p(int k) { return r.nextInt(k) == 0; }
  static String of(String... l) { return l[r.nextInt(l.length)]; }
  static String num(int d) { return d > 0 && p(4) ? "(IF " + yes(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")" : of("n", "i", "n + i", "n * 10 + i", "50 - n", "n % 4", "(n % 3) - 1", "Len(q)", "Cardinality(w)", "Len(o) * 100", "7", "n \\div 2"); }
  static String yes(int d) { return of("n % 2 = 0", "n % 3 = i % 3", "i = 1", "n > 4", "Len(q) > 2", "s \\in w", "s = " + str(d), str(d) + " \\in w", str(d) + " # " + str(d), "w = {}", "ToString(n) \\in w"); }
  static String str(int d) {
    if (d <= 0) return of("s", "\"a\"", "\"7\"", "ToString(" + of("n", "i", "n + i") + ")", "Name(i)"); String x = "x" + ++names;
    switch (r.nextInt(20)) {
      case 0: case 1: case 2: case 3: return "ToString(" + num(d - 1) + ")";
      case 4: return "ToString(" + yes(d - 1) + ")";
      case 5: return "ToString(" + of("m1", "m2", "IF i = 1 THEN m1 ELSE m2", "(CHOOSE x \\in {m1, m2} : TRUE)", "T_a", "IF n % 2 = 0 THEN T_a ELSE T_b") + ")";
      case 6: return "ToString(" + of("s", "\"a\"", "ToString(" + num(d - 1) + ")", "(<<n, s, TRUE, m1>>)[(n % 4) + 1]", "(IF i = 1 THEN n ELSE s)", "(CHOOSE x \\in {n, i} : TRUE)") + ")";
      case 7: case 8: return "(\"p\" \\o ToString(" + num(d - 1) + "))";
      case 9: return "(ToString(" + num(d - 1) + ") \\o ToString(" + num(d - 1) + "))";
      case 10: return "Name(" + num(d - 1) + ")";
      case 11: return "(IF " + yes(d - 1) + " THEN " + str(d - 1) + " ELSE " + str(d - 1) + ")";
      case 12: return "(CHOOSE " + x + " \\in " + set(d - 1) + " \\cup {" + str(d - 1) + "} : TRUE)";
      case 13: return "(IF q = <<>> THEN " + str(d - 1) + " ELSE q[Len(q)])";
      case 14: return "Head(q \\o <<" + str(d - 1) + ">>)";
      case 15: return "ToString(" + of("<<n, i>>", "{n, i, 3}", "[b |-> n, a |-> i]", "w", "q", "{" + str(d - 1) + "}") + ")";
      case 16: return "SubSeq(" + str(d - 1) + ", 1, 1)";
      case 17: return "(LET " + x + " == ToString(" + num(d - 1) + ") IN IF " + x + " \\in w THEN " + str(d - 1) + " ELSE " + x + ")";
      case 18: return "[a |-> " + str(d - 1) + ", b |-> ToString(" + num(d - 1) + ")]." + of("a", "b");
      default: return "s";
    }
  }
  static String seq(int d) {
    if (d <= 0) return of("q", "<<>>", "<<" + str(0) + ">>");
    switch (r.nextInt(9)) {
      case 0: return "Append(q, " + str(d - 1) + ")"; case 1: return "(q \\o <<" + str(d - 1) + ">>)"; case 2: return "(<<" + str(d - 1) + ">> \\o q)"; case 3: return "((IF " + yes(d - 1) + " THEN <<>> ELSE <<" + str(d - 1) + ">>) \\o " + seq(d - 1) + ")"; case 4: return "SubSeq(q, 1, IF Len(q) > 1 THEN 2 ELSE Len(q))";
      case 5: return "(IF " + yes(d - 1) + " THEN " + seq(d - 1) + " ELSE " + seq(d - 1) + ")"; case 6: return "SelectSeq(q, LAMBDA e : e # " + str(d - 1) + ")"; case 7: return "(" + seq(d - 1) + " \\o " + seq(d - 1) + ")"; default: return "<<" + str(d - 1) + ", " + str(d - 1) + ">>";
    }
  }
  static String set(int d) {
    String x = "y" + ++names; if (d <= 0) return of("w", "{\"a\", s}", "{ToString(n)}", "{}");
    switch (r.nextInt(8)) {
      case 0: return "(w \\cup {" + str(d - 1) + "})"; case 1: return "{" + str(d - 1) + ", " + str(d - 1) + "}"; case 2: return "{ToString(" + x + ") : " + x + " \\in " + of("1..(n % 4)", "{n, i}", "{i, n + i, 3}") + "}"; case 3: return "{q[" + x + "] : " + x + " \\in DOMAIN q}"; case 4: return "{" + x + " \\in w : " + x + " # " + str(d - 1) + "}";
      case 5: return "(w \\ {" + str(d - 1) + "})"; case 6: return "(IF " + yes(d - 1) + " THEN " + set(d - 1) + " ELSE " + set(d - 1) + ")"; default: return "{" + str(d - 1) + "}";
    }
  }
  /** A set of sequences of strings that TLC keeps as it was written, or a list of them. */
  static String batch(int d) {
    String x = "z" + ++names, c = of("Few", "Few", "Some(n)", "{\"a\", ToString(i)}");
    switch (r.nextInt(d > 0 ? 9 : 7)) {
      case 0: return "{<<>>}"; case 1: return "({<<>>} \\cup {<<" + x + ">> : " + x + " \\in " + c + "})"; case 2: return "({<<>>} \\cup {" + x + " \\in " + c + " \\X " + c + " : " + x + "[1] # " + x + "[2]})"; case 3: return "{<<" + str(1) + ">>}"; case 4: return "(" + c + " \\X {\"a\", s})"; case 5: return "Batches"; case 6: return "({<<" + str(1) + ">>, <<s>>} \\ {<<\"a\">>})";
      default: return pick(d - 1);
    }
  }
  static String pick(int d) { return p(3) ? "(CASE " + yes(0) + " -> " + batch(d) + " [] n % 5 = 1 -> " + batch(d) + " [] OTHER -> " + batch(d) + ")" : "(IF " + yes(0) + " THEN " + batch(d) + " ELSE " + batch(d) + ")"; }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 100003L + k) * 0x9E3779B97F4A7C15L); names = 0; String m = "St" + seed + "x" + k; int steps = 7 + r.nextInt(8), deep = 1 + r.nextInt(3); boolean strict = p(5); StringBuilder s = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2, T_a, T_b\nVARIABLES n, i, s, q, w, o\n");
      s.append("Name(k) == \"n-\" \\o ToString(k)\nFew == {x \\in {\"a\", \"b\", \"c\"} : \\A j \\in DOMAIN q : q[j] # x}\nSome(k) == {ToString(x) : x \\in {k, i}}\nBatches == {<<>>} \\cup {<<x>> : x \\in Few} \\cup {x \\in Few \\X Few : x[1] # x[2]}\n");
      s.append("Init == n = 0 /\\ i \\in 1..").append(1 + r.nextInt(3)).append(" /\\ s = ").append(of("\"a\"", "\"none\"", "ToString(i)", "ToString(9 - i)")).append(" /\\ q = ").append(of("<<>>", "<<\"b\">>")).append(" /\\ w = ").append(of("{}", "{\"z\", \"a\"}")).append(" /\\ o = <<>>\n");
      String bt = "(IF Len(q) > 4 THEN <<>> ELSE q)", at = "bt"; int way = r.nextInt(5);
      s.append("Step == n < ").append(steps).append(" /\\ n' = n + 1 /\\ i' = i /\\ s' = ").append(str(deep)).append("\n  /\\ ").append(way == 0 ? "\\E bt \\in " + pick(1) + " : (\\A k \\in 1..Len(bt) : bt[k] # " + str(0) + " \\/ k = 1) /\\ q' = " + bt + " \\o bt" : way == 1 ? "LET bt == CHOOSE x \\in " + pick(1) + " \\cup {<<>>} : TRUE IN q' = " + bt + " \\o bt" : "q' = (IF Len(q) > 5 THEN <<>> ELSE " + seq(deep) + ")");
      s.append("\n  /\\ w' = (IF Cardinality(w) > 4 THEN {} ELSE ").append(set(deep)).append(")\n  /\\ o' = ").append(of("(IF Len(o) > 2 THEN <<>> ELSE Append(o, " + seq(1) + "))", "(IF n % 3 = 0 THEN <<>> ELSE <<q>>) \\o (IF i = 1 THEN <<<<s>>>> ELSE <<>>)", "<<q, <<" + str(1) + ">>>>", "o", "SelectSeq(<<q, " + seq(1) + ">>, LAMBDA e : e # <<>>)")).append("\n");
      s.append("Jump == n > 2 /\\ n < ").append(steps).append(" /\\ n % 3 = i % 3 /\\ n' = n + 1 /\\ i' = i /\\ UNCHANGED <<q, o>> /\\ s' \\in ").append(set(1)).append(" /\\ w' = ").append(of("{s}", "{x \\in {" + str(1) + ", s, \"a\"} : \\A y \\in " + pick(0) + " : Len(y) < 9}", "w")).append("\n");
      s.append("Next == Step \\/ Jump\nFine == ").append(strict ? "Len(s) < " + (4 + r.nextInt(5)) + " /\\ " : "").append(of("TRUE", "Cardinality(w) < 9", "\\A x \\in " + pick(0) + " : Len(x) < 9", "(s = ToString(n) => s # \"\")")).append("\nInside == ").append(of("Len(q) < 7", "ToString(n) # \"x\"", "n < " + (steps - 1))).append("\n====\n");
      Files.writeString(d.resolve(m + ".tla"), s); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Fine\nCHECK_DEADLOCK FALSE\n" + (p(4) ? "CONSTRAINT Inside\n" : "") + "CONSTANTS\n  m1 = m1\n  m2 = m2\n  T_a = T_a\n  T_b = T_b\n");
    }
  }
}
