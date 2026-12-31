import java.nio.file.*;
import java.util.*;

/**
 * Specifications with operators of sets and CHOOSE: \cup, \cap, \, \subseteq, SUBSET, UNION, <=>, on sets that are written in place, intervals, filters, sets of records, functions and sequences, and on some that nobody can list (Nat, STRING, Seq(S)). What comes out is printed as it is, in the order that it has, looked at with \in, and goes
 * into the state. In some of them something fails or prints: a member that can't be compared, a condition that is no truth value, a CHOOSE without a member. The whole output has to be TLC's: java Setts.java DIR FIRST N
 */
public class Setts {
  private final Random r; private final boolean fails, prints; private int names, said; private Setts(long seed) { r = new Random(seed * 31 + 5); fails = n(100) < 40; prints = n(100) < 35; }
  private int n(int k) { return r.nextInt(k); } private String one(String... l) { return l[n(l.length)]; }
  private String num(List<String> in, int d) { String x = in.get(n(in.size())); switch (d <= 0 ? n(2) : n(6)) { case 0: return "" + n(5); case 1: case 2: return x; case 3: return "(" + x + " + " + n(3) + ")"; case 4: return "Cardinality(" + list(in, d - 1) + ")"; default: return "(CHOOSE " + pick(in, d - 1) + ")"; } }
  /** A name and its condition; now and then nothing fulfills it. */
  private String pick(List<String> in, int d) { String x = "c" + ++names; List<String> l = new ArrayList<>(in); l.add(x); return x + " \\in " + (fails && n(3) == 0 ? set(in, d) : "(" + list(in, d) + " \\cup {" + n(4) + "})") + " : " + (fails && n(3) == 0 ? cond(l, d) : one("TRUE", "TRUE", x + " >= 0", said(x + " # 77"), "\\A y \\in {1, 2} : y > 0")); }
  private String said(String p) { return prints && said < 6 ? "(PrintT(<<\"s" + ++said + "\", " + p.split(" ")[0] + ">>) /\\ " + p + ")" : p; }
  /** One that TLC can list. */
  private String list(List<String> in, int d) {
    switch (d <= 0 ? n(4) : n(12)) {
      case 0: return "{" + num(in, 0) + ", " + num(in, 0) + ", " + n(4) + "}"; case 1: return "(" + n(2) + ".." + n(5) + ")"; case 2: return "{}"; case 3: return "{3, 1, " + num(in, 0) + ", 1}";
      case 4: case 5: return "(" + list(in, d - 1) + one(" \\cup ", " \\cap ", " \\ ") + list(in, d - 1) + ")"; case 6: return "(" + list(in, d - 1) + one(" \\cap ", " \\ ") + one("Nat", "Int", "(Nat \\cup {-1})", "(Int \\ Nat)") + ")";
      case 7: { String x = "f" + ++names; List<String> l = new ArrayList<>(in); l.add(x); return "{" + x + " \\in " + list(in, d - 1) + " : " + cond(l, d - 1) + "}"; } case 8: { String x = "m" + ++names; return "{" + x + " + " + n(3) + " : " + x + " \\in " + list(in, d - 1) + "}"; }
      case 9: return "(UNION {" + list(in, d - 1) + ", " + list(in, d - 1) + "})"; case 10: return "(UNION SUBSET " + list(in, 0) + ")"; default: return "(IF " + cond(in, d - 1) + " THEN " + list(in, d - 1) + " ELSE " + list(in, d - 1) + ")";
    }
  }
  /** Any set, also one that nobody can list, or whose members can't be compared with numbers. */
  private String set(List<String> in, int d) { switch (n(fails ? 9 : 6)) { case 0: case 1: case 2: return list(in, d); case 3: return "SUBSET " + list(in, 0); case 4: return "[1..2 -> " + list(in, 0) + "]"; case 5: return "[a : " + list(in, 0) + ", b : {1}]"; case 6: return one("Nat", "STRING", "Seq({1, 2})", "BOOLEAN"); case 7: return "{\"a\", 1}"; default: return "(" + list(in, 0) + one(" \\cup ", " \\cap ", " \\ ") + one("Nat", "{\"a\"}", "Seq({1})", "{<<1>>}", "{{1}}") + ")"; } }
  private String cond(List<String> in, int d) {
    switch (d <= 0 ? n(3) : n(9)) {
      case 0: return "(" + num(in, 0) + one(" < ", " > ", " = ", " # ") + num(in, 0) + ")"; case 1: return "(" + num(in, 0) + one(" \\in ", " \\notin ") + list(in, 0) + ")"; case 2: return fails && n(4) == 0 ? one("1", "\"x\"", "{}") : one("TRUE", "FALSE");
      case 3: case 4: return "(" + list(in, d - 1) + " \\subseteq " + (n(3) == 0 ? "Nat" : list(in, d - 1)) + ")"; case 5: return "(" + cond(in, d - 1) + " <=> " + cond(in, d - 1) + ")"; case 6: return "(" + list(in, d - 1) + one(" = ", " # ") + list(in, d - 1) + ")"; case 7: return "(" + cond(in, d - 1) + one(" /\\ ", " \\/ ") + cond(in, d - 1) + ")";
      default: return "(" + list(in, d - 1) + " \\in SUBSET " + list(in, d - 1) + ")";
    }
  }
  private String shown(List<String> in) { switch (n(9)) { case 0: case 1: return "ToString(" + set(in, 2) + ")"; case 2: return list(in, 3); case 3: return "<<ToString(" + list(in, 2) + "), " + list(in, 2) + ">>"; case 4: return cond(in, 3); case 5: return "(CHOOSE " + pick(in, 2) + ")"; case 6: return "ToString(CHOOSE t" + ++names + " \\in SUBSET " + list(in, 1) + " : t" + names + " # {})"; case 7: return "ToString(UNION {" + list(in, 1) + ", " + set(in, 1) + "})"; default: return "(LET z == " + set(in, 2) + " IN <<ToString(z), " + num(in, 1) + " \\in z, ToString(z)>>)"; } }
  private String text(String m) {
    StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, out\n"); int k = 2 + n(3); for (int i = 1; i <= k; i++) b.append("D" + i + "(x, y) == " + (n(5) == 0 ? "LET w == " + list(List.of("x", "y"), 1) + " IN <<w, " + shown(List.of("x", "y")) + ">>" : shown(List.of("x", "y"))) + "\n");
    b.append("Init == n = 0 /\\ out = <<>>\nNext == n < 4 /\\ n' = n + 1 /\\ out' = <<"); for (int i = 1; i <= k; i++) b.append(i > 1 ? ", " : "").append("D" + i + "(n, " + one("n + 1", "2", "3 - n") + ")"); return b.append(">>\n====\n").toString();
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long from = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (long s = from; s < from + n; s++) { String m = "Set" + s; Files.writeString(d.resolve(m + ".tla"), new Setts(s).text(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); } }
}
