import java.nio.file.*;
import java.util.*;
/**
 * Random models with sets that are written out, for `Onoff.java`: Members DIRECTORY FIRST COUNT. In the code such a set has a bit for each value that one of its members can have, up to 256, or it is the number of a value. So what the members can have is around these limits here,
 * and around 63, where a set needs a second word: numbers from 0 to 300, also below 0, strings, booleans, records and tuples, and several kinds in one IF. Every third model compares things of different kinds from some step on.
 */
public class Members {
  private final Random r; private final int most; private final boolean bad; private int names; private final List<String> is = new ArrayList<>(), ss = new ArrayList<>(List.of("s", "t"));
  private Members(long s) { r = new Random(s * 7919 + 47); most = new int[] {7, 25, 40, 62, 63, 64, 100, 126, 127, 200, 255, 256, 257, 300}[r.nextInt(14)]; bad = p(3); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** A number whose range is known, or not. */
  private String num(int d) {
    if (d <= 0 || p(3)) return !is.isEmpty() && p(2) ? is.get(r.nextInt(is.size())) : of("(m % " + most + ")", "((n * 7) % " + most + ")", "(m % " + (1 + r.nextInt(most)) + ")", "" + r.nextInt(most), "n", "((m % " + most + ") - " + r.nextInt(most) + ")", "m");
    switch (r.nextInt(5)) { case 0: return "((" + num(d - 1) + " + 1) % " + most + ")"; case 1: return "(Cardinality(" + set(d - 1) + ") % " + most + ")"; case 2: return "(IF " + yes(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")"; case 3: return "(" + num(d - 1) + " \\div 2)"; default: return num(0); }
  }
  /** A member of any kind; all of a set should be of one. */
  private String one(int d, int k) {
    switch (k) {
      case 0: return num(d); case 1: return "(IF " + yes(d - 1) + " THEN \"a\" ELSE " + of("\"b\"", "\"c\"", "\"a\"") + ")"; case 2: return "[a |-> " + num(d - 1) + ", b |-> " + of(yes(0), "TRUE") + "]"; case 3: return "<<" + of(num(0), "n % 5") + ", " + of("n % 3", "\"x\"", num(0)) + ">>";
      default: return "(IF n % 3 = 0 THEN " + of("<<n % 4>>", "\"none\"", "NoOne") + " ELSE " + num(0) + ")"; // what stands in one list only if TLC can compare it
    }
  }
  private String set(int d) {
    if (d <= 0 || p(5)) return p(3) ? "{" + num(0) + "}" : ss.get(r.nextInt(ss.size())); String x = "x" + ++names;
    switch (r.nextInt(13)) {
      case 0: case 1: case 2: return "(" + set(d - 1) + " \\cup {" + num(d - 1) + "})"; case 3: return "(" + set(d - 1) + " \\ {" + num(d - 1) + "})"; case 4: return "(" + set(d - 1) + " \\cap {" + num(d - 1) + ", " + num(d - 1) + "})"; case 5: return "{" + num(d - 1) + ", " + num(d - 1) + (p(2) ? ", " + num(0) : "") + "}";
      case 6: { String s = set(d - 1); is.add(x); String y = yes(d - 1); is.remove(x); return "{" + x + " \\in " + s + " : " + y + "}"; } case 7: { String s = set(d - 1); is.add(x); String y = num(d - 1); is.remove(x); return "{" + y + " : " + x + " \\in " + s + "}"; }
      case 8: return "(IF " + yes(d - 1) + " THEN " + set(d - 1) + " ELSE " + set(d - 1) + ")"; case 9: return "(UNION {" + set(d - 1) + ", {" + num(0) + "}})"; case 10: return "({" + num(d - 1) + "} \\cup " + set(d - 1) + ")"; case 11: return "{" + num(d - 1) + "}"; default: return "(" + set(d - 1) + " \\cup " + set(d - 1) + ")";
    }
  }
  private String yes(int d) {
    if (d <= 0) return num(0) + " < " + num(0); String x = "x" + ++names; if (bad && p(6)) return "(IF n < " + of("9", "28", "44") + " THEN " + yes(d - 1) + " ELSE " + of("{" + num(0) + "} = 3", "\"a\" \\in {" + num(0) + "}", "<<1>> \\in " + set(d - 1), "{" + num(0) + "} \\subseteq {\"a\"}") + ")";
    switch (r.nextInt(10)) {
      case 0: case 1: return "(" + num(d - 1) + " \\in " + set(d - 1) + ")"; case 2: return "(" + set(d - 1) + " \\subseteq " + set(d - 1) + ")"; case 3: return "(" + set(d - 1) + " = " + set(d - 1) + ")"; case 4: { String s = set(d - 1); is.add(x); String y = yes(d - 1); is.remove(x); return "(" + of("\\E ", "\\A ") + x + " \\in " + s + " : " + y + ")"; }
      case 5: { int k = r.nextInt(5); return "(" + one(d - 1, k) + " \\in {" + one(d - 1, k) + ", " + one(d - 1, k) + "})"; } case 6: { int k = r.nextInt(5); return "({" + one(d - 1, k) + "} = {" + one(d - 1, k) + ", " + one(d - 1, k) + "})"; } case 7: return "(" + num(d - 1) + " \\notin {" + num(d - 1) + "})"; case 8: return "~" + yes(d - 1); default: return "(" + num(d - 1) + " > " + num(d - 1) + ")";
    }
  }
  private String model(String name) {
    int k = r.nextInt(5); String x = "z" + ++names; StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANT NoOne\nVARIABLES n, m, s, t, w\n");
    b.append("Init == n = 0 /\\ m = 1 /\\ s = {} /\\ t = {").append(r.nextInt(most)).append("} /\\ w = 0\n"); String keep = "\n        /\\ t' = {" + x + " \\in ";
    b.append("Next == /\\ n < 60 /\\ n' = n + 1 /\\ m' = (m * 7 + 1) % 1000\n        /\\ s' = (IF Cardinality(s) > ").append(of("3", "20", "70")).append(" THEN {} ELSE ").append(set(2)).append(")").append(keep).append(set(3)).append(" : ").append(x).append(" % ").append(of("5 # n % 5", "3 # 1", "7 < 6")).append("}\n        /\\ w' = <<");
    b.append(yes(2)).append(", ").append(num(2)).append(", ").append("Cardinality(").append(set(2)).append("), {").append(one(1, k)).append(p(2) ? ", " + one(1, k) : "").append("}, ").append("LET c == ").append(set(2)).append(" IN IF c = {} THEN 0 ELSE CHOOSE y \\in c : ").append(p(2) ? "TRUE" : "\\A z \\in c : y <= z").append(">>\n");
    b.append("Say == n % 10 # 9 \\/ PrintT(<<n, s, t, w>>)\nInv == n < ").append(20 + r.nextInt(45)).append(" \\/ ").append(yes(2)).append("\n").append(p(2) ? "Small == s \\subseteq " + of("0", "-300") + ".." + most + "\n" : "Small == TRUE\n").append("====\n"); return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "Mb" + i; Files.writeString(d.resolve(m + ".tla"), new Members(i).model(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANT NoOne = NoOne\nINVARIANTS Say Inv Small\n"); }
  }
}
