import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Drawn OUT FROM N: random specifications in which a variable takes its value from a set that another variable has, in the initial predicate and in steps, with few and with many states. TLC keeps such a set as it was written until somebody lists it, and then the order of its members is another one.
 *
 * All of them are right as they stand: none ends with TLC's exit code 150 or 75. If some do, the generator has a mistake, and they check nothing.
 */
public class Drawn {
  static Random r;
  static String pick(String... l) { return l[r.nextInt(l.length)]; }
  static String num() { return "" + r.nextInt(4); }
  static String some() { String a = pick("{0, 1}", "{1, 0, 2}", "{2, 1, 1}", "(0..2)", "(1..3)", "{3}", "{}", "{x % 3 : x \\in 0..4}", "{x \\in 0..4 : x % 2 = 0}"); return a; }
  /** Sets that TLC keeps as they were written, or lists in an order of their own. kind: 0 numbers, 1 records, 2 pairs, 3 functions, 4 sets. */
  static String set(int kind, int d) {
    if (d > 0) switch (r.nextInt(7)) { case 0: case 1: return "(" + set(kind, d - 1) + " \\cup " + set(kind, d - 1) + ")"; case 2: return "(" + set(kind, d - 1) + " \\ " + set(kind, d - 1) + ")"; case 3: return "(UNION {" + set(kind, d - 1) + ", " + set(kind, d - 1) + "})"; case 4: return "{y \\in " + set(kind, d - 1) + " : " + cond(kind, "y") + "}"; case 5: return "(" + set(kind, d - 1) + " \\cap " + set(kind, d) + ")"; default: }
    switch (kind) {
      case 0: return some(); case 1: return "[" + pick("a : " + some() + ", b : " + some(), "b : " + some() + ", a : " + some()) + "]"; case 2: return "(" + some() + " \\X " + some() + ")"; case 3: return "[1..2 -> " + some() + "]"; default: return "(SUBSET " + some() + ")";
    }
  }
  static String cond(int kind, String x) { switch (kind) { case 0: return pick(x + " > " + num(), x + " # " + num(), "TRUE", x + " % 2 = n % 2"); case 1: return pick(x + ".a > " + x + ".b", x + ".a # " + num(), x + ".b = n % 3", "TRUE"); case 2: return pick(x + "[1] > " + x + "[2]", x + "[1] # " + num(), x + "[2] = n % 3"); case 3: return pick(x + "[1] # " + x + "[2]", x + "[2] = n % 3"); default: return pick("Cardinality(" + x + ") < 2", num() + " \\in " + x, x + " # {}"); } }
  static String one(int kind) { switch (kind) { case 0: return num(); case 1: return pick("[a |-> " + num() + ", b |-> " + num() + "]", "[b |-> " + num() + ", a |-> n % 3]"); case 2: return "<<" + num() + ", " + num() + ">>"; case 3: return pick("<<" + num() + ", " + num() + ">>", "[i \\in 1..2 |-> " + num() + "]"); default: return some(); } }
  static String draw(String v, String from, int kind, int d) {
    String a = v + " \\in " + from, b = v + " = " + one(kind);
    switch (r.nextInt(9)) { case 0: return a; case 1: return "(" + a + " \\/ " + b + ")"; case 2: return "(" + b + " \\/ " + a + ")"; case 3: return "(IF n % 2 = 0 THEN " + a + " ELSE " + b + ")"; case 4: return "(\\E y \\in " + from + " : " + v + " = y /\\ " + cond(kind, "y") + ")"; case 5: return "(LET u == " + from + " IN " + v + " \\in u \\/ " + b + ")"; case 6: return "(" + b + " \\/ \\E y \\in " + from + " : " + v + " = y)"; case 7: return "(CASE n % 3 = 0 -> " + a + " [] n % 3 = 1 -> " + b + " [] OTHER -> " + v + " \\in {y \\in " + from + " : " + cond(kind, "y") + "})"; default: return "(" + b + " \\/ " + v + " \\in {" + one(kind) + "} \\cup " + from + ")"; }
  }
  public static void main(String[] a) throws IOException {
    Path o = Path.of(a[0]); Files.createDirectories(o); int from = Integer.parseInt(a[1]), n = Integer.parseInt(a[2]);
    for (int i = from; i < from + n; i++) {
      r = new Random(i * 7919L + 13); int k = r.nextInt(5), many = new int[] {3, 40, 130, 250, 420, 700}[r.nextInt(6)], steps = r.nextInt(3) == 0 ? 0 : 1 + r.nextInt(3); String m = "Dr" + i; StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, s, q, t\n");
      boolean third = r.nextInt(3) == 0; b.append("Init == /\\ n \\in 0..").append(many).append("\n        /\\ s = ").append(set(k, r.nextInt(3))).append("\n        /\\ ").append(draw("q", "s", k, 1)).append("\n        /\\ ").append(third ? draw("t", r.nextBoolean() ? "s" : "{q} \\cup s", k, 1) : "t = " + one(k)).append("\n");
      if (steps == 0) b.append("Next == FALSE /\\ UNCHANGED <<n, s, q, t>>\n"); else b.append("Next == /\\ n < ").append(many + steps).append(" /\\ n' = n + 1\n        /\\ ").append(r.nextInt(3) == 0 ? "UNCHANGED s" : "s' = " + pick("s \\cup ", "s \\ ", "") + set(k, 1)).append("\n        /\\ ").append(draw("q'", pick("s'", "s"), k, 1)).append("\n        /\\ ").append(r.nextBoolean() ? "t' = q" : "UNCHANGED t").append("\n");
      boolean small = r.nextInt(4) == 0, view = r.nextInt(8) == 0; if (small) b.append("Small == ").append(pick("n # 7", "q \\in s", "t \\in s \\/ n % 2 = 0", "n < " + many)).append("\n"); if (view) b.append("View == ").append(pick("<<n, q>>", "<<n, q, t>>", "<<s, q>>")).append("\n");
      int inv = r.nextInt(5); b.append("Inv == ").append(inv == 0 ? "~(n = " + r.nextInt(many) + " /\\ q = " + one(k) + ")" : inv == 1 ? "q \\in s \\/ n >= 0" : inv == 2 ? "Cardinality(s \\cup {q}) >= 0" : "TRUE").append("\n====\n");
      Files.writeString(o.resolve(m + ".tla"), b.toString()); Files.writeString(o.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n" + (small ? "CONSTRAINT Small\n" : "") + (view ? "VIEW View\n" : ""));
    }
  }
}
