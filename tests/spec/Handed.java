import java.nio.file.*;
import java.util.*;

/**
 * Handed FOLDER FROM TO: random specifications in which an instance gets an operator and hands it on in place of a constant of its module, as in K(F(_)) == INSTANCE M WITH Op <- F. M has no variables, so F may ask for its argument in the next state: K(Later)!D(n) with Later(y) == y'. Nothing in the text of M says so.
 * One instance has operators from the configuration, which can ask for the next state as well: the parser doesn't know that. In a third of them it's the only one. In a third of them, the specification also has M itself, with an operator in place of the constant that asks for nothing in the next state. Then an argument of D, a name of a LET, and the names of a loop or of a LAMBDA in M can be asked for in two states. Some of the operators print, so the number of times that something is worked out shows as well.
 */
public class Handed {
  static Random r; static int names; static String pick(final String... l) { return l[r.nextInt(l.length)]; }
  /** The definitions of M so far, with the number of their arguments; negative if the first one is an operator. */ static List<String> defs; static List<Integer> args; static boolean constants;
  /** The operator that the definition gets which is being written, or null. */ static String gets;
  static String num(final int d, final List<String> v) {
    if (d > 0 && gets != null && r.nextInt(4) == 0) return gets + "(" + num(d - 1, v) + ")";
    if (d == 0) return constants && r.nextInt(5) == 0 ? "k" : v.isEmpty() || r.nextInt(4) == 0 ? "" + r.nextInt(4) : v.get(r.nextInt(v.size()));
    switch (r.nextInt(16)) {
      case 0: return "(" + num(d - 1, v) + " + " + num(d - 1, v) + ")";
      case 1: return "(" + num(d - 1, v) + " * 3 + " + num(d - 1, v) + ")";
      case 2: case 3: return constants ? "Op(" + num(d - 1, v) + ")" : "(" + num(d - 1, v) + " + 1)";
      case 4: return constants ? "Two(" + num(d - 1, v) + ", " + num(d - 1, v) + ")" : num(d - 1, v);
      case 5: return "(IF " + bool(d - 1, v) + " THEN " + num(d - 1, v) + " ELSE " + num(d - 1, v) + ")";
      case 6: case 7: { final String x = "z" + names++; final String e = num(d - 1, v); final List<String> w = new ArrayList<>(v); w.add(x); w.add(x); return "(LET " + x + " == " + e + " IN " + num(d - 1, w) + ")"; }
      case 8: { final String x = "w" + names++, f = "L" + names++; final List<String> w = new ArrayList<>(v); w.add(x); return "(LET " + f + "(" + x + ") == " + num(d - 1, w) + " IN " + f + "(" + num(d - 1, v) + ") + " + f + "(" + num(d - 1, v) + "))"; }
      case 9: { final String i = "i" + names++; final List<String> w = new ArrayList<>(v); w.add(i); return "[" + i + " \\in 0..2 |-> " + num(d - 1, w) + "][" + r.nextInt(3) + "]"; }
      case 10: { final String i = "i" + names++; final List<String> w = new ArrayList<>(v); w.add(i); return "Cardinality({" + i + " \\in 0..3 : " + bool(d - 1, w) + "})"; }
      case 11: { final String q = "q" + names++; final List<String> w = new ArrayList<>(v); w.add(q); return "Ap(" + (r.nextInt(3) == 0 && constants ? "Op" : "LAMBDA " + q + " : " + num(d - 1, w)) + ", " + num(d - 1, v) + ")"; }
      case 12: return "<<" + num(d - 1, v) + ", " + num(d - 1, v) + ">>[" + (1 + r.nextInt(2)) + "]";
      case 13: return "[a |-> " + num(d - 1, v) + ", b |-> " + num(d - 1, v) + "]." + pick("a", "b");
      default: return call(d, v);
    }
  }
  static String call(final int d, final List<String> v) {
    if (defs.isEmpty()) return num(d - 1, v); final int k = r.nextInt(defs.size()), n = args.get(k); if (n == 0) return defs.get(k); final StringBuilder b = new StringBuilder(defs.get(k)).append('(');
    for (int i = 0; i < Math.abs(n); i++) { if (i > 0) b.append(", "); if (n < 0 && i == 0) { final String q = "q" + names++; final List<String> w = new ArrayList<>(v); w.add(q); b.append(constants && r.nextInt(2) == 0 ? "Op" : "LAMBDA " + q + " : " + num(d - 1, w)); } else b.append(num(d - 1, v)); } return b.append(')').toString();
  }
  static String bool(final int d, final List<String> v) {
    if (d <= 0) return num(0, v) + pick(" < ", " = ", " # ", " >= ") + num(0, v);
    switch (r.nextInt(6)) { case 0: return "(" + bool(d - 1, v) + " /\\ " + bool(d - 1, v) + ")"; case 1: return "(" + bool(d - 1, v) + " \\/ " + bool(d - 1, v) + ")"; case 2: return "~(" + bool(d - 1, v) + ")"; case 3: { final String i = "i" + names++; final List<String> w = new ArrayList<>(v); w.add(i); return "(" + pick("\\E ", "\\A ") + i + " \\in 0..2 : " + bool(d - 1, w) + ")"; } default: return "(" + num(d - 1, v) + pick(" < ", " = ", " # ", " >= ") + num(d - 1, v) + ")"; }
  }
  /** Definitions of a module, `from` is the first number. */
  static String write(final int n, final String name) {
    final StringBuilder b = new StringBuilder();
    for (int i = 0; i < n; i++) {
      final int k = r.nextInt(6) == 0 ? -2 : r.nextInt(4); final List<String> v = new ArrayList<>(); final StringBuilder p = new StringBuilder(); for (int j = 0; j < Math.abs(k); j++) { final String x = name.toLowerCase() + i + "x" + j; if (j > 0) p.append(", "); if (k < 0 && j == 0) p.append(x).append("(_)"); else { p.append(x); v.add(x); } }
      gets = k < 0 ? name.toLowerCase() + i + "x0" : null; String e = num(2 + r.nextInt(2), v); if (k < 0) e = gets + "(" + num(1, v) + ") + " + e; gets = null; b.append(name).append(i).append(k == 0 ? "" : "(" + p + ")").append(" == ").append(e).append('\n'); defs.add(name + i); args.add(k);
    } return b.toString();
  }
  public static void main(final String[] a) throws Exception {
    final Path dir = Paths.get(a[0]); Files.createDirectories(dir);
    for (int s = Integer.parseInt(a[1]); s < Integer.parseInt(a[2]); s++) {
      r = new Random(7919L * s + 131); names = 0; final String m = "H" + (131 + s); final boolean says = r.nextInt(3) == 0, two = r.nextInt(3) == 0, ours = r.nextInt(3) == 0;
      // M2, inside of M, gets M's own constant, or an argument of its own.
      defs = new ArrayList<>(); args = new ArrayList<>(); constants = true; final String inner = two ? "---- MODULE " + m + "b ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANT Op(_), Two(_, _), k\nAp(apF(_), apx) == apF(apx)\n" + write(2 + r.nextInt(2), "B") + "====\n" : null; final List<String> d2 = new ArrayList<>(defs); final List<Integer> a2 = new ArrayList<>(args);
      defs = new ArrayList<>(); args = new ArrayList<>(); String t = "---- MODULE " + m + "a ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANT Op(_), Two(_, _), k\nAp(apF(_), apx) == apF(apx)\n";
      if (two) { final int how = r.nextInt(3); t += how == 0 ? "I == INSTANCE " + m + "b\n" : how == 1 ? "I == INSTANCE " + m + "b WITH Op <- Op, k <- k + 1\n" : "I0(iG(_)) == INSTANCE " + m + "b WITH Op <- iG\nIu(iy) == Op(iy) + iy\n"; final String b = how == 2 ? "I0(" + pick("Op", "Iu", "LAMBDA iq : iq + 1") + ")!" : "I!"; for (int i = 0; i < d2.size(); i++) if (a2.get(i) >= 0) { defs.add(b + d2.get(i)); args.add(a2.get(i)); } }
      t += write(3 + r.nextInt(4), "D") + "====\n"; final List<String> mine = new ArrayList<>(); final List<Integer> n = new ArrayList<>(); for (int i = 0; i < defs.size(); i++) if (defs.get(i).startsWith("D")) { mine.add(defs.get(i)); n.add(args.get(i)); }
      // The specification itself: its operators, and the instances.
      final StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC" + (ours ? ", " + m + "a" : "") + "\nCONSTANT Cf(_), Cg(_, _)\nVARIABLES x, y, out\nLater(o) == o'\nMix(o) == o' * 2 + o\nSame(o) == o + 1\nSum(o, p) == o + p\nFar(o, p) == o + p' * 2\nBoth(o, p) == (o + p)'\n"); if (says) b.append("Says(o) == Print(<<\"says\", o>>, o)\n");
      final boolean implicit = !ours && r.nextInt(3) == 0, lone = r.nextInt(3) == 0; if (!lone) b.append(implicit ? "K(Op(_), Two(_, _), k) == INSTANCE " + m + "a\n" : "K(kF(_), kG(_, _), kk) == INSTANCE " + m + "a WITH Op <- " + pick("kF", "kF", "LAMBDA kx : kF(kx) + 1", "LAMBDA kx : LET kz == kF(kx) IN kz + kx") + ", Two <- " + pick("kG", "kG", "LAMBDA kx, ky : kG(ky, kx)", "LAMBDA kx, ky : kF(kx) + ky") + ", k <- kk\n"); b.append("J == INSTANCE " + m + "a WITH Op <- " + pick("Same", "Cf", "Cf", "LAMBDA jx : Cf(jx) + 1") + ", Two <- " + pick("Sum", "Cg", "LAMBDA jx, jy : Cf(jx) + jy") + ", k <- 2\n");
      constants = false; defs = new ArrayList<>(); args = new ArrayList<>(); final String[] one = says ? new String[] {"Later", "Mix", "Same", "Says", "LAMBDA lq : lq' + 1", "LAMBDA lq : lq + x"} : new String[] {"Later", "Mix", "Same", "LAMBDA lq : lq' + 1", "LAMBDA lq : lq + x'", "LAMBDA lq : LET lz == lq + x IN lz' + lz"};
      final StringBuilder o = new StringBuilder(); int count = 0; for (int i = 0; i < 4; i++) {
        final int d = r.nextInt(mine.size()), k = n.get(d); final String at = ours && r.nextInt(3) == 0 ? "" : lone || r.nextInt(3) == 0 ? "J!" : "K(" + pick(one) + ", " + pick("Sum", "Far", "Both") + ", " + pick("2", "x", "y + 1") + ")!"; final StringBuilder c = new StringBuilder(at + mine.get(d)); if (k != 0) { c.append('('); for (int j = 0; j < Math.abs(k); j++) { if (j > 0) c.append(", "); c.append(k < 0 && j == 0 ? pick(!at.startsWith("K") ? new String[] {"Same"} : new String[] {"Later", "Same", "LAMBDA lr : lr + y"}) : pick("x", "y", "1", "x + 1", "x * y", says ? "Print(<<\"arg\", x>>, y)" : "y + 2")); } c.append(')'); }
        b.append("E" + i + " == " + c + "\n"); if (count++ > 0) o.append(", "); o.append(r.nextInt(3) == 0 ? c.toString() : "E" + i); }
      b.append("Init == x = 0 /\\ y = 1 /\\ out = <<>>\nNext == TLCGet(\"level\") < 5 /\\ x' = (x + y) % 4 /\\ y' = (y + 1) % 3 /\\ out' = <<" + o + ">>\n====\n");
      Files.writeString(dir.resolve(m + ".tla"), b.toString()); Files.writeString(dir.resolve(m + "a.tla"), t); if (two) Files.writeString(dir.resolve(m + "b.tla"), inner); Files.writeString(dir.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + "CONSTANTS\nCf <- " + pick("Same", "Later", "Later", "Mix") + "\nCg <- " + pick("Sum", "Sum", "Far") + "\n" + (ours ? "Op <- Same\nTwo <- Sum\nk = 2\n" : ""));
    }
  }
}
