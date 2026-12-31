import java.nio.file.*;
import java.util.*;

/**
 * Named FOLDER FROM TO: random specifications in which the name of a theorem, or a definition of an instance with parameters, goes along as an operator: Ask(J!Grows, a) with J(p) == INSTANCE M WITH v <- p and THEOREM Grows == v' > v in M. Whoever gets it asks for its own argument in the next state then,
 * and its text doesn't say so. The operators are handed on once or twice, through a LET, a LAMBDA, a definition that uses itself, a quantifier and a filter, and through a second instance that stands around the first one. The definitions that hand them on get arguments themselves, a name, an expression, or one that prints.
 * Everything comes out in a variable, so each value in each state shows, and with an invariant the verdict, too.
 */
public class Named {
  static Random r; static int names; static String pick(final String... l) { return l[r.nextInt(l.length)]; } static boolean p(final int k) { return r.nextInt(k) == 0; }
  /** Names in the module with the variable, which are formulas without arguments, and those with one more. */ static List<String> plain, more; static boolean says; /** Only names of theorems and definitions go along: one operator that asks for the next state in another way hides a mistake with these, because then nobody goes the short way. */ static boolean alone;
  /** A formula of the inner module over `v`, which may use the names in front of it. */
  static String inside(final int d) {
    if (d <= 0) return pick("v' > v", "v' = v", "v >= 1", "v' >= 2", "v' # v + 1", "v < 2", "UNCHANGED v");
    switch (r.nextInt(9)) {
      case 0: return "(" + inside(d - 1) + " /\\ " + inside(d - 1) + ")"; case 1: return "(" + inside(d - 1) + " \\/ " + inside(d - 1) + ")"; case 2: return "~(" + inside(d - 1) + ")";
      case 3: { final String i = "i" + names++; return "(\\E " + i + " \\in 0..2 : v' = v + " + i + ")"; } case 4: { final String z = "z" + names++; return "(LET " + z + " == v + 1 IN " + z + "' > " + z + ")"; }
      case 5: case 6: return plain.isEmpty() ? inside(d - 1) : plain.get(r.nextInt(plain.size())); case 7: return more.isEmpty() ? inside(d - 1) : more.get(r.nextInt(more.size())) + "(" + pick("1", "v", "v + 1") + ")"; default: return "(IF v > 1 THEN " + inside(d - 1) + " ELSE " + inside(d - 1) + ")";
    }
  }
  /** A number at a place where the names `v` can be used. */
  static String num(final int d, final List<String> v) {
    if (d <= 0 || p(3)) return p(5) ? "" + r.nextInt(4) : v.get(r.nextInt(v.size())); switch (r.nextInt(says ? 5 : 4)) { case 0: return "(" + num(d - 1, v) + " + " + num(d - 1, v) + ")"; case 1: return "((" + num(d - 1, v) + " * 3) % 4)"; case 2: return "(IF " + num(d - 1, v) + " > 1 THEN " + num(d - 1, v) + " ELSE " + num(d - 1, v) + ")"; case 3: { final String z = "z" + names++; final List<String> w = new ArrayList<>(v); w.add(z); return "(LET " + z + " == " + num(d - 1, v) + " IN " + num(d - 1, w) + ")"; } default: return "Print(<<\"arg\", x>>, " + num(d - 1, v) + ")"; }
  }
  /** Something that takes one argument and gives a truth value. `gets`: the operators that the definition around it gets. */
  static String operator(final List<String> v, final List<String> gets) {
    if (!gets.isEmpty() && p(2)) return gets.get(r.nextInt(gets.size())); final String n = plain.get(r.nextInt(plain.size()));
    switch (alone ? 0 : r.nextInt(7)) { case 0: case 1: case 2: return "J!" + n; case 3: { final String q = "q" + names++; final List<String> w = new ArrayList<>(v); w.add(q); return "LAMBDA " + q + " : J(" + num(1, w) + ")!" + n; } case 4: { final String q = "q" + names++; return "LAMBDA " + q + " : " + q + "' " + pick(">", "=", "#") + " " + q; } case 5: return pick("Later", "Same"); default: { final String q = "q" + names++; final List<String> w = new ArrayList<>(v); w.add(q); return "LAMBDA " + q + " : K(" + num(1, w) + ")!M(" + num(0, w) + ")!" + n; } }
  }
  static String bool(final int d, final List<String> v, final List<String> gets) {
    if (d <= 0) return p(3) ? num(1, v) + pick(" < ", " = ", " >= ") + num(1, v) : "J(" + num(1, v) + ")!" + plain.get(r.nextInt(plain.size()));
    switch (r.nextInt(15)) {
      case 0: return "(" + bool(d - 1, v, gets) + " /\\ " + bool(d - 1, v, gets) + ")"; case 1: return "(" + bool(d - 1, v, gets) + " \\/ " + bool(d - 1, v, gets) + ")"; case 2: return "~(" + bool(d - 1, v, gets) + ")";
      case 3: case 4: return pick("Ask", "And", "Twice", "Inner", "Most") + "(" + operator(v, gets) + ", " + num(2, v) + ")"; case 5: return "Both(" + operator(v, gets) + ", " + operator(v, gets) + ", " + num(2, v) + ")"; case 6: return "Down(" + operator(v, gets) + ", " + r.nextInt(3) + ", " + num(1, v) + ")";
      case 7: { final String z = "y" + names++; return "(LET " + z + " == " + bool(d - 1, v, gets) + " IN " + z + pick("", " /\\ " + z, " \\/ " + bool(0, v, gets)) + ")"; } case 8: { final String i = "i" + names++; final List<String> w = new ArrayList<>(v); w.add(i); return "(" + pick("\\E ", "\\A ") + i + " \\in 0..1 : " + bool(d - 1, w, gets) + ")"; }
      case 9: { final String i = "i" + names++; final List<String> w = new ArrayList<>(v); w.add(i); return "({" + i + " \\in 0..2 : " + bool(d - 1, w, gets) + "} = {" + pick("", "0", "0, 1", "1, 2") + "})"; } case 10: return "(IF " + bool(d - 1, v, gets) + " THEN " + bool(d - 1, v, gets) + " ELSE " + bool(d - 1, v, gets) + ")";
      case 11: return more.isEmpty() ? bool(d - 1, v, gets) : pick("Two(J!", "Swap(J!") + more.get(r.nextInt(more.size())) + ", " + num(1, v) + ", " + num(1, v) + ")"; case 12: return "Two(K!M!" + plain.get(r.nextInt(plain.size())) + ", " + num(1, v) + ", " + num(1, v) + ")"; // K!M!T with two arguments: those of both instances
      case 13: if (alone) return bool(d - 1, v, gets); else { final String f = "L" + names++, q = "q" + names++; final List<String> w = new ArrayList<>(v); w.add(q); return "(LET " + f + "(" + q + ") == " + bool(d - 1, w, gets) + " IN " + pick("Ask", "Twice", "Inner") + "(" + f + ", " + num(1, v) + "))"; } default: return calls.isEmpty() ? bool(d - 1, v, gets) : call(v, gets);
    }
  }
  /** The specification's own definitions so far: how many operators and how many numbers each one gets. */ static List<int[]> calls;
  static String call(final List<String> v, final List<String> gets) { final int k = r.nextInt(calls.size()); final int[] c = calls.get(k); final StringJoiner j = new StringJoiner(", ", "(", ")"); for (int i = 0; i < c[0]; i++) j.add(operator(v, gets)); for (int i = 0; i < c[1]; i++) j.add(num(2, v)); return "E" + k + (c[0] + c[1] == 0 ? "" : j.toString()); }
  public static void main(final String[] a) throws Exception {
    final Path dir = Paths.get(a[0]); Files.createDirectories(dir);
    for (int s = Integer.parseInt(a[1]); s < Integer.parseInt(a[2]); s++) {
      r = new Random(104729L * s + 17); names = 0; final String m = "N" + s; says = p(3); alone = p(3); plain = new ArrayList<>(); more = new ArrayList<>(); calls = new ArrayList<>();
      final StringBuilder t = new StringBuilder("---- MODULE " + m + "a ----\nEXTENDS Integers\nVARIABLE v\n"); final int n = 3 + r.nextInt(4);
      for (int i = 0; i < n; i++) { final int k = r.nextInt(4); if (k == 3) { t.append("D" + i + "(g" + i + ") == " + inside(1) + pick(" /\\ v' > g" + i, " \\/ v = g" + i) + "\n"); more.add("D" + i); } else { t.append((k == 0 ? "" : pick("THEOREM ", "LEMMA ", "THEOREM ", "COROLLARY ")) + "T" + i + " == " + inside(1 + r.nextInt(2)) + "\n"); plain.add("T" + i); } } if (plain.isEmpty()) { t.append("THEOREM T9 == v' > v\n"); plain.add("T9"); } t.append("====\n");
      final String around = "---- MODULE " + m + "b ----\nEXTENDS Integers\nVARIABLE w\nM(m0) == INSTANCE " + m + "a WITH v <- " + pick("m0", "m0 + w", "w") + "\n====\n";
      final StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, TLC\nVARIABLES x, y, out\nJ(p) == INSTANCE " + m + "a WITH v <- " + pick("p", "p", "p + 1", "p + y") + "\nK(k0) == INSTANCE " + m + "b WITH w <- k0\nLater(o) == o' > o\nSame(o) == o > 1\n"
          + "Ask(F(_), q) == F(q)\nAnd(F(_), q) == q >= 0 /\\ F(q)\nTwice(F(_), q) == And(F, q + 1)\nInner(F(_), q) == LET z == q + 1 IN F(z)\nMost(F(_), q) == \\A i \\in 0..1 : F(q + i)\nBoth(F(_), G(_), q) == F(q) \\/ G(q + 1)\nTwo(F(_, _), p, q) == F(p, q)\nSwap(F(_, _), p, q) == F(q, p + 1)\nRECURSIVE Down(_, _, _)\nDown(F(_), i, q) == IF i = 0 THEN F(q) ELSE Down(F, i - 1, q + 1)\n");
      final int e = 2 + r.nextInt(4); for (int i = 0; i < e; i++) { final int f = p(3) ? 1 : 0, g = r.nextInt(3); final StringJoiner j = new StringJoiner(", ", "(", ")"); final List<String> v = new ArrayList<>(List.of("x", "y")), gets = new ArrayList<>(); if (f > 0) { j.add("F" + i + "(_)"); gets.add("F" + i); } for (int k = 0; k < g; k++) { j.add("a" + i + k); v.add("a" + i + k); v.add("a" + i + k); } b.append("E" + i + (f + g == 0 ? "" : j.toString()) + " == " + bool(1 + r.nextInt(3), v, gets) + "\n"); calls.add(new int[] {f, g}); }
      final StringJoiner o = new StringJoiner(", ", "<<", ">>"); for (int i = 0; i < 3; i++) o.add(call(List.of("x", "y"), List.of()));
      b.append("Init == x = 0 /\\ y = 1 /\\ out = <<>>\nNext == TLCGet(\"level\") < 6 /\\ " + pick("x' = (x + y) % 4 /\\ y' = (y + 1) % 3", "x' \\in 0..2 /\\ y' = (y + x) % 3") + " /\\ out' = " + o + "\nInv == " + pick("TRUE", "TRUE", "out = <<>> \\/ out[1] \\/ out[2] \\/ out[3]") + "\n====\n");
      Files.writeString(dir.resolve(m + ".tla"), b.toString()); Files.writeString(dir.resolve(m + "a.tla"), t.toString()); Files.writeString(dir.resolve(m + "b.tla"), around); Files.writeString(dir.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
