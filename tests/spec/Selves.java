import java.nio.file.*;
import java.util.*;
/**
 * Random models with operators that use themselves, for `Onoff.java`: Selves DIRECTORY FIRST COUNT. The code has a function for each of them, and finds in rounds what they can get and give. So numbers grow in both directions here, stay inside of a range, come from a table or change their
 * kind, and what is compared are often numbers near the ends of these ranges. Every few models have a number that leaves 32 bits, a value of another kind or a call that goes very deep at some late step.
 */
public class Selves {
  private final Random r; private Selves(long s) { r = new Random(s * 7919 + 31); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private int k(int from, int to) { return from + r.nextInt(to - from + 1); }
  /** The step from one call to the next for a number. */
  private String step(String x) {
    switch (r.nextInt(9)) {
      case 0: return x + " + " + k(1, 9); case 1: return x + " - " + k(1, 9); case 2: return "(" + x + " * " + of("2", "3", "(0 - 2)") + ")"; case 3: return "((" + x + " + " + k(1, 9) + ") % " + k(2, 40) + ")"; case 4: return "(0 - " + x + ")"; case 5: return "(" + x + " \\div 2)";
      case 6: return "(IF " + x + " > " + k(-20, 40) + " THEN " + x + " - " + k(1, 30) + " ELSE " + x + " + " + k(1, 12) + ")"; case 7: return "(IF " + x + " % 2 = 0 THEN " + x + " ELSE (0 - " + x + ") - 1)"; default: return x;
    }
  }
  private String cond(String x) { return of(x + " < " + k(-30, 60), x + " > " + k(-30, 60), x + " = " + k(-9, 20), x + " \\in " + k(-20, 0) + ".." + k(1, 50), x + " % 2 = 0", x + " \\in {" + k(-5, 5) + ", " + k(6, 90) + "}"); }
  /** What comes out at the end, or on the way back. */
  private String end(String x) { return of(x, x, x + " + 1", "(IF " + cond(x) + " THEN 1 ELSE 0)", "(IF " + cond(x) + " THEN " + x + " ELSE 0 - " + x + ")"); }
  private String back(String call) { return of(call, call, call + " + " + k(1, 5), call + " - " + k(1, 5), "0 - " + call, "(LET u == " + call + " IN IF " + cond("u") + " THEN u ELSE u + " + k(1, 9) + ")"); }
  /** One operator with what it is called with; `f`: its name. */
  private String[] self(String f) {
    switch (r.nextInt(10)) {
      case 0: case 1: return new String[] {f + "(_, _)", f + "(i, x) == IF i = 0 THEN " + end("x") + " ELSE " + back(f + "(i - 1, " + step("x") + ")"), "NUM, ANY", "number"};
      case 2: return new String[] {f + "(_, _, _)", f + "(i, x, y) == IF i = 0 THEN " + end(of("x", "y", "(x + y)")) + " ELSE " + back(f + "(i - 1, " + step(of("x", "y")) + ", " + step(of("x", "y")) + ")"), "NUM, ANY, ANY", "number"};
      case 3: return new String[] {f + "(_, _)", f + "(i, v) == IF i = 0 THEN " + of("v", "<<v[2], v[1]>>", "<<v[1], IF " + cond("v[2]") + " THEN 1 ELSE v[2]>>") + " ELSE " + f + "(i - 1, <<" + step(of("v[1]", "v[2]")) + ", " + step("v[1]") + ">>)", "NUM, <<ANY, ANY>>", "pair"};
      case 4: return new String[] {f + "(_, _)", f + "(i, v) == IF i = 0 THEN v ELSE " + f + "(i - 1, [v EXCEPT !." + of("a", "b") + " = " + step("@") + of("", ", !.a = " + step("@")) + "])", "NUM, [a |-> ANY, b |-> ANY]", "record"};
      case 5: return new String[] {f + "(_, _)", f + "(z, x) == IF z = {} THEN " + end("x") + " ELSE LET m == CHOOSE m \\in z : \\A o \\in z : m " + of("<=", ">=") + " o IN " + back(f + "(z \\ {m}, " + of("x + m", "x - m", "(x * 2) - m", "((x + m) % 17)", step("x")) + ")"), "SET, ANY", "number"};
      case 6: return new String[] {f + "(_, _)", f + "(z, x) == IF x > " + k(6, 12) + " THEN z ELSE " + f + "(IF x \\in z THEN z \\ {x} ELSE z \\cup {x, " + of("x + 1", "0", "x * 2") + "}, x + " + k(1, 3) + ")", "SET, SMALL", "set"};
      case 7: return new String[] {f + "(_, _)", f + "(q, x) == IF q = <<>> THEN " + end("x") + " ELSE " + back(f + "(Tail(q), " + of("x + Head(q)", "x - Head(q)", "Head(q) - x", step("x")) + ")"), "SEQ, ANY", "number"};
      case 8: return new String[] {f + "(_, _)", f + "(i, x) == IF i <= 0 THEN x ELSE " + f + "(i - 1, " + of("x + 1", step("x")) + ") " + of("+", "-") + " " + f + "(i - 2, " + of("x", step("x")) + ")", "FEW, SMALL", "number"};
      // The kind changes from one call to the next.
      default: return new String[] {f + "(_, _)", f + "(i, x) == IF i = 0 THEN x ELSE " + f + "(i - 1, IF i % " + k(2, 3) + " = 0 THEN " + of("<<i, 0>>", "\"" + of("a", "b") + "\"", "{i}", "[a |-> i]") + " ELSE i " + of("+", "-") + " " + k(0, 9) + ")", "NUM, ANY", "any"};
    }
  }
  private String given(String how) {
    return how.replace("[a |-> ANY, b |-> ANY]", "[a |-> " + number() + ", b |-> " + number() + "]").replace("<<ANY, ANY>>", "<<" + number() + ", " + number() + ">>").replace("ANY, ANY", number() + ", " + number()).replace("ANY", number()).replace("NUM", of("n % " + k(2, 12), "n \\div " + k(2, 7), "n % " + k(20, 60), "(IF n = " + k(10, 58) + " THEN " + k(190, 230) + " ELSE n % 9)"))
        .replace("FEW", "n % " + k(2, 8)).replace("SMALL", of("n % 5", "0", "s % 4")).replace("SET", of("{(n * 3) % 7, n % 5}", "(n % 3)..(n % 6)", "{j \\in 0..6 : (n + j) % 3 = 0}", "t")).replace("SEQ", of("<<n, n + 1>>", "SubSeq(<<4, 0 - 7, n, 2, 90>>, 1, n % 6)", "<<s % 8, n % 3, 0 - n>>"));
  }
  private String number() { return of("n", "n % 7", "0 - n", "s % 50", "0", "n - 30", "n % 2", "" + k(-60, 300), "(s % 7) - 3", "n * n"); }
  private String model(String name) {
    int count = k(1, 4); StringBuilder rec = new StringBuilder("RECURSIVE "), def = new StringBuilder(); List<String> x = new ArrayList<>(), kind = new ArrayList<>();
    for (int j = 0; j < count; j++) { String[] a = self("F" + j); rec.append(j > 0 ? ", " : "").append(a[0]); def.append(a[1]).append("\n"); for (int m = 0, e = k(1, 2); m < e; m++) { x.add("F" + j + "(" + given(a[2]) + ")"); kind.add(a[3]); } }
    if (p(3)) { rec.append(", E(_, _), O(_, _)"); def.append("E(i, x) == IF i = 0 THEN ").append(end("x")).append(" ELSE O(i - 1, ").append(step("x")).append(")\nO(i, x) == IF i = 0 THEN ").append(end("x")).append(" ELSE ").append(back("E(i - 1, " + step("x") + ")")).append("\n"); x.add("E(n % 9, " + number() + ")"); kind.add("number"); }
    String num = null; for (int j = 0; j < x.size(); j++) if (kind.get(j).equals("number")) num = num == null || p(2) ? x.get(j) : num; String set = null; for (int j = 0; j < x.size(); j++) if (kind.get(j).equals("set")) set = x.get(j);
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, s, t, w\n").append(rec).append("\n").append(def);
    b.append("Late(x, i) == IF n < ").append(of("20", "45", "57")).append(" THEN x ELSE ").append(p(4) ? of("x * 100000", "<<x>>", "i", "x + 2147483000") : "x").append("\n");
    b.append("Init == n = 0 /\\ s = 0 /\\ t = {} /\\ w = 0\nNext == /\\ n < 60 /\\ n' = n + 1\n        /\\ s' = ").append(num == null ? "n % 9" : of("(" + num + ") % 1000", "((" + num + ") % 200) - 60", "Late(" + num + ", {n}) % 5000")).append("\n        /\\ t' = ").append(set == null ? "{n % 4, s % 5}" : set).append("\n        /\\ w' = <<");
    for (int j = 0; j < x.size(); j++) b.append(j > 0 ? ", " : "").append(x.get(j)); b.append(">>\n");
    b.append("Inv == ").append(num == null ? "n >= 0" : of("n < " + k(30, 59) + " \\/ ", "n < " + k(30, 59) + " \\/ ", "TRUE \\/ ") + num + " " + of("<", ">", "#") + " " + k(-90, 400)).append("\n");
    b.append("Say == n % 10 # 9 \\/ PrintT(<<n, s, t, w>>)\n====\n"); return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int from = Integer.parseInt(a[1]);
    for (int i = from; i < from + Integer.parseInt(a[2]); i++) { String m = "Sv" + i; Files.writeString(d.resolve(m + ".tla"), new Selves(i).model(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nINVARIANTS Say Inv\n"); }
  }
}
