import java.nio.file.*; import java.util.*;
/**
 * Again DIR SEED COUNT: operators that use themselves as conditions in actions. TLC goes through such a condition as through the action itself: it makes one next state for each way in which it is true, so `a \/ b` counts twice where both hold. What
 * the inner call passes on can have several ways where the outer one had one: a disjunction, `\E`, an operator, a LAMBDA, something from a LET or from an instance. Operators call each other, stand side by side, below IF, CASE, `=>`, `\A` and `\E`,
 * and the depth depends on the state or not. In some of them something prints, which shows the order. What counts is the number of generated states.
 */
public class Again {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  static String num() { return p("n", "m", "0", "1", "2", "n % 3", "m % 2"); }
  static String atom() { return p("TRUE", "TRUE", "FALSE", num() + p(" = ", " >= ", " < ", " # ") + num(), "n >= 0", "m < 9"); }
  /** `s`: the names of truth values that can be used here; `o`: those of operators with one argument. */
  static String cond(int d, List<String> s, List<String> o) {
    if (d <= 0 || one(4)) { if (!s.isEmpty() && !one(3)) return s.get(r.nextInt(s.size())); if (!o.isEmpty() && one(2)) return o.get(r.nextInt(o.size())) + "(" + num() + ")"; return "(" + atom() + ")"; }
    switch (r.nextInt(11)) {
      case 0: case 1: return "(" + cond(d - 1, s, o) + " \\/ " + cond(d - 1, s, o) + ")";
      case 2: case 3: return "(" + cond(d - 1, s, o) + " /\\ " + cond(d - 1, s, o) + ")";
      case 4: return "(\\E z" + d + " \\in " + p("0..1", "0..n", "{0, 2}", "{}", "{m, n}") + " : " + p("z" + d + " <= n", "z" + d + " >= m", "TRUE", cond(d - 1, s, o)) + ")";
      case 5: return "(\\A z" + d + " \\in " + p("0..1", "{0, 2}", "{m, n}") + " : " + p("z" + d + " >= 0", cond(d - 1, s, o)) + ")";
      case 6: return "(IF " + atom() + " THEN " + cond(d - 1, s, o) + " ELSE " + cond(d - 1, s, o) + ")";
      case 7: return "(" + atom() + " => " + cond(d - 1, s, o) + ")";
      case 8: return "(CASE " + atom() + " -> " + cond(d - 1, s, o) + " [] OTHER -> " + cond(d - 1, s, o) + ")";
      case 9: return "(LET l" + d + " == " + cond(d - 1, s, o) + " IN " + (one(2) ? "l" + d + " /\\ l" + d : "l" + d) + ")";
      default: return "~" + cond(d - 1, s, o);
    }
  }
  static String lambda(List<String> s, List<String> o) { return one(3) && !o.isEmpty() ? o.get(r.nextInt(o.size())) : one(3) ? p("One", "Two") : "LAMBDA x : " + p("x >= 0", "x >= 0 \\/ x < 9", "x = 0 \\/ n >= x", cond(1, s, o)); }
  /** A call of operator `f` with `kind` arguments: p, an operator, or both, and always how far. */
  static String call(int f, int[] kind, List<String> s, List<String> o, String k) { StringBuilder b = new StringBuilder("R" + f + "("); if ((kind[f] & 1) != 0) b.append(cond(1 + r.nextInt(2), s, o)).append(", "); if ((kind[f] & 2) != 0) b.append(lambda(s, o)).append(", "); return b.append(k).append(")").toString(); }
  static String body(int f, int n, int[] kind) {
    List<String> s = (kind[f] & 1) != 0 ? List.of("p") : List.of(), o = (kind[f] & 2) != 0 ? List.of("P") : List.of(); String base = cond(1 + r.nextInt(2), s, o), next = call(one(3) ? r.nextInt(n) : f, kind, s, o, "k - 1");
    if (one(3)) next = "(" + next + p(" /\\ ", " /\\ ", " \\/ ") + (one(2) ? cond(1, s, o) : call(one(2) ? r.nextInt(n) : f, kind, s, o, "k - 1")) + ")"; else if (one(4)) next = "(\\E y \\in " + p("0..1", "{k}", "{0, k}") + " : " + next + ")"; else if (one(6)) next = "(\\A y \\in 0..1 : " + next + ")"; else if (one(6)) next = "(LET q == " + cond(1, s, o) + " IN " + p("q /\\ ", "") + next + ")"; else if (one(12)) next = "~" + next;
    return one(6) ? "(k > 0 /\\ " + next + ") \\/ (k = 0 /\\ " + base + ")" : one(8) ? "CASE k = 0 -> " + base + " [] OTHER -> " + next : "IF k <= 0 THEN " + base + " ELSE " + next;
  }
  static String definitions(int n, int[] kind) {
    StringBuilder b = new StringBuilder("RECURSIVE "); for (int f = 0; f < n; f++) { List<String> q = new ArrayList<>(); if ((kind[f] & 1) != 0) q.add("_"); if ((kind[f] & 2) != 0) q.add("_"); q.add("_"); b.append(f > 0 ? ", " : "").append("R" + f + "(" + String.join(", ", q) + ")"); } b.append("\n");
    for (int f = 0; f < n; f++) { List<String> q = new ArrayList<>(); if ((kind[f] & 1) != 0) q.add("p"); if ((kind[f] & 2) != 0) q.add("P(_)"); q.add("k"); b.append("R" + f + "(" + String.join(", ", q) + ") == " + body(f, n, kind) + "\n"); } return b.toString();
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int i = 0; i < Integer.parseInt(a[2]); i++) {
      r = new Random(seed * 1000003 + i * 7919); r.nextInt(); String name = "A" + seed + "_" + i; int n = 1 + r.nextInt(2); int[] kind = new int[n]; for (int f = 0; f < n; f++) kind[f] = 1 + r.nextInt(3); boolean instance = one(4); String x = instance ? "I!" : "";
      StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, TLC\nVARIABLES n, m\nOne(x) == x >= 0\nTwo(x) == x >= 0 \\/ x < " + p("1", "9") + "\n"); String def = definitions(n, kind);
      if (instance) { Files.writeString(d.resolve("H" + name + ".tla"), "---- MODULE H" + name + " ----\nEXTENDS Integers, TLC\nVARIABLES n, m\nOne(x) == x >= 0\nTwo(x) == x >= 0 \\/ x < 9\n" + def + "====\n"); b.append("I == INSTANCE H" + name + p("", " WITH n <- n", " WITH n <- m, m <- n", " WITH m <- 1") + "\n"); } else b.append(def);
      int g = r.nextInt(2); if (g > 0) b.append("G(p) == " + (one(2) ? x + call(0, kind, List.of("p"), List.of(), p("1", "2")) + " /\\ p" : "p /\\ " + x + call(n - 1, kind, List.of("p"), List.of("Two"), "1")) + "\n"); int acts = 1 + r.nextInt(2); List<String> l = new ArrayList<>();
      for (int j = 0; j < acts; j++) { List<String> q = new ArrayList<>(); q.add(j == 0 ? "n < 6" : "m < 2"); int c = 1 + r.nextInt(2); for (int z = 0; z < c; z++) { String t = g > 0 && one(2) ? "G(" + cond(1, List.of(), List.of()) + ")" : x + call(r.nextInt(n), kind, List.of(), List.of("Two", "One"), p("0", "1", "1", "2", "2", "n % 3", "m")); if (one(4)) t = "(\\E w \\in 0..1 : " + t + ")"; else if (one(6)) t = "(" + t + " \\/ " + atom() + ")"; q.add(t); } String v = j == 0 ? "n' = n + 1 /\\ m' " + p("= m", "\\in 0..1") : "m' = m + 1 /\\ n' = n"; if (one(3)) q.add(1, v); else q.add(v); if (one(6)) q.add("PrintT(<<\"p\", n, m>>)"); b.append("A" + j + " == " + String.join(" /\\ ", q) + "\n"); l.add("A" + j); }
      b.append("Init == n = 0 /\\ m \\in 0..1\nNext == " + String.join(" \\/ ", l) + (one(2) ? " \\/ (n < 9 /\\ n' = n + 1 /\\ m' = m)" : "") + "\n====\n"); Files.writeString(d.resolve(name + ".tla"), b); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
