import java.nio.file.*;
import java.util.*;
/**
 * Random models with sets that TLC may keep as they are written: S \X T, SUBSET S, [S -> T], [a : S], what \cup, \cap, \, UNION and filters make of them, as arguments of operators, in names of a LET and in operators that use themselves: Unlisted DIRECTORY SEED COUNT [KIND].
 * KIND 1: only models with members of several kinds; 2: only others.
 * What is asked of them is in `r`, another thing in each state. In every second model a set can have members of another kind, so that TLC can fail: it depends on the order in which it looks at them, and on whether it has listed them, whether it does.
 */
public class Unlisted {
  private static final int NUM = 0, PAIR = 1, SET = 2, REC = 3, FCN = 4, STR = 5, TRI = 6, KINDS = 7;
  /** `mixed`: with members of another kind. `fixed`: the sets are made of numbers that are always the same, and only conditions depend on the state. */
  private final Random r; private final boolean mixed, fixed; private int names; private final List<String[]> in = new ArrayList<>(); private final List<String> ops = new ArrayList<>();
  private Unlisted(long seed, int kind) { r = new Random(seed * 7919 + 101); mixed = kind == 0 ? r.nextBoolean() : kind == 1; fixed = r.nextInt(3) > 0; }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private int kind() { return p(3) ? PAIR : p(5) ? TRI : r.nextInt(KINDS); }
  private String name(int kind) { List<String> l = new ArrayList<>(); for (String[] x : in) if (x[1].equals("" + kind)) l.add(x[0]); return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  private interface Text { String get(); }
  private String with(String x, int kind, Text t) { in.add(new String[] {x, "" + kind}); String s = t.get(); in.remove(in.size() - 1); return s; }
  private String fresh() { return "x" + ++names; }
  private int other(int kind) { return mixed && p(9) ? r.nextInt(KINDS) : kind; }

  /** A value of a kind. */
  private String value(int kind, int d) {
    String x = p(3) ? null : name(kind); if (x != null) return x;
    switch (kind) {
      case NUM: { String y = name(PAIR); if (y != null && p(2)) return y + "[" + (1 + r.nextInt(2)) + "]"; y = name(REC); if (y != null && p(2)) return y + of(".a", ".b"); if (fixed && !p(12)) return "" + r.nextInt(4); return of("" + r.nextInt(4), "(n % " + (2 + r.nextInt(3)) + ")", "c", "((n + c) % 3)"); }
      case PAIR: return "<<" + value(other(NUM), d - 1) + ", " + value(NUM, d - 1) + ">>";
      case SET: return d > 0 ? set(NUM, d - 1) : "{" + value(NUM, 0) + "}";
      case REC: return "[a |-> " + value(other(NUM), d - 1) + ", b |-> " + value(NUM, d - 1) + "]";
      case FCN: return p(2) ? "<<" + value(NUM, d - 1) + ", " + value(other(NUM), d - 1) + ">>" : "[i \\in 1..2 |-> " + value(NUM, d - 1) + "]";
      case STR: return fixed ? of("\"a\"", "\"b\"") : of("\"a\"", "\"b\"", "ToString(c)");
      default: return "<<" + value(other(SET), 0) + ", " + value(NUM, 0) + ", " + value(NUM, 0) + ">>";
    }
  }
  /** A condition on a value. */
  private String holds(String x, int kind, int d) {
    return with(x, kind, () -> {
      switch (r.nextInt(d > 0 ? 6 : 3)) {
        case 0: return truth(0); case 1: if (fixed && p(2)) return kind == NUM ? x + of(" # ", " < ", " > ") + of("n", "c", "n - 6") : kind == PAIR ? x + of("[1]", "[2]") + of(" # ", " < ", " > ") + of("c", "n - 6") : kind == SET ? of("n", "c") + of(" \\in ", " \\notin ") + x : "n > 5"; return x + of(" = ", " # ") + value(kind, 0); case 2: return "n > " + (4 + r.nextInt(8)); case 3: return x + of(" \\in ", " \\notin ") + set(other(kind), d - 1); case 4: return "~(" + holds(x, kind, d - 1) + ")";
        default: return "(" + holds(x, kind, d - 1) + of(" /\\ ", " \\/ ") + holds(x, kind, d - 1) + ")";
      }
    });
  }
  private String truth(int d) { if (fixed) return of("n", "c") + of(" < ", " = ", " # ", " >= ") + (p(2) ? r.nextInt(8) : value(NUM, d)); return value(NUM, d) + of(" < ", " = ", " # ", " >= ") + value(NUM, d); }
  /** A set of values of a kind. */
  private String set(int kind0, int d) {
    int kind = other(kind0); if (d <= 0 || p(9)) return p(6) ? "{}" : p(3) || kind != NUM ? "{" + value(kind, 0) + (p(2) ? "" : ", " + value(kind, 0)) + "}" : range();
    switch (r.nextInt(9)) {
      case 0: { String x = fresh(); return "{" + x + " \\in " + set(kind, d - 1) + " : " + holds(x, kind, d - 1) + "}"; }
      case 1: return "(" + set(kind, d - 1) + " \\cup " + set(kind, d - 1) + ")";
      case 2: return "(" + set(kind, d - 1) + of(" \\cap ", " \\ ") + set(kind, d - 1) + ")";
      case 3: return p(2) ? "(UNION {" + set(kind, d - 1) + ", " + set(kind, d - 1) + "})" : "(IF " + truth(0) + " THEN " + set(kind, d - 1) + " ELSE " + set(kind, d - 1) + ")";
      case 4: { int k = p(2) ? NUM : kind(); String x = fresh(), s = set(k, d - 1); return "{" + with(x, k, () -> value(kind, 1)) + " : " + x + " \\in " + s + "}"; }
      case 5: if (d > 1) { String o = "O" + (ops.size() + 1); String a = set(kind, d - 1), b = set(kind, d - 1); ops.add(one(o, kind)); return o + "(" + a + ", " + b + ")"; }
      default: switch (kind) {
        case PAIR: return "(" + set(NUM, d - 1) + " \\X " + set(NUM, d - 1) + ")";
        case SET: return "(SUBSET {" + value(NUM, 0) + ", " + value(NUM, 0) + "})";
        case REC: return "[a : " + set(NUM, d - 1) + ", b : " + set(NUM, d - 1) + "]";
        case FCN: return "[" + of("1..2", "{1, 2}", "1..2", "{2, 1}") + " -> " + set(NUM, d - 1) + "]";
        case TRI: return "({" + value(SET, 0) + "} \\X {" + value(NUM, 0) + "} \\X " + set(NUM, d - 1) + ")";
        case STR: return fixed ? "{\"a\", \"b\", \"c\"}" : "{\"a\", ToString(n % 3)}";
        default: return range();
      }
    }
  }
  // ---------------------------------------------------------------- few sets, with members of several kinds, close to each other

  private static final String[][] SOME = {{"4", "5"}, {"<<4, 4>>", "<<4, 5>>", "<<5, 4>>"}, {"{4}", "{}", "{4, 5}"}, {"<<{4}, 4, 4>>", "<<<<4, 4>>, 4, 4>>"}, {"\"a\"", "\"b\""}, {"[a |-> 4]", "[a |-> \"a\"]"}, {"<<4>>", "<<>>"}, {"TRUE", "FALSE"}};
  private static final String[][] SETS = {{"{4, 5}", "(4..5)", "{4}"}, {"({4} \\X {4, 5})", "({4, 5} \\X {4})", "({} \\X {4})", "[{1, 2} -> {4}]"}, {"(SUBSET {4})", "(SUBSET {4, 5})", "(SUBSET {})"}, {"({{4}} \\X {4} \\X {4})", "({<<4, 4>>} \\X {4} \\X {4})", "(({} \\X {4}) \\X {4} \\X {4})"}, {"{\"a\", \"b\"}", "STRING"}, {"[a : {4}]", "[a : {\"a\"}]", "[a : {}]", "[b : {4}]"}, {"[{1} -> {4}]", "{<<4>>, <<>>}"}, {"BOOLEAN", "{TRUE}"}};
  private String member(int k) { return p(6) ? k == 1 ? "<<n, 4>>" : k == 0 ? "n" : k == 2 ? "{n}" : of(SOME[k]) : of(SOME[k]); }
  private String when(int k) { return of("n > 3", "n > 3", "n < 3", "y # " + member(k), "y = " + member(k), "y \\in " + of(SETS[k]), k == 1 ? "y[2] > n - 9" : k == 2 ? "n \\notin y" : "n # 7"); }
  private String near(int k, int d) {
    String a = p(5) ? "{" + member(k) + (p(2) ? "" : ", " + member(k)) + "}" : of(SETS[k]); if (a.equals("STRING") && d < 9) a = "{\"a\"}"; if (d == 0) return a; int j = p(3) ? r.nextInt(SETS.length) : k;
    switch (r.nextInt(7)) { case 0: return a; case 1: return "(" + near(k, d - 1) + " \\cup " + near(j, d - 1) + ")"; case 2: return "(" + near(k, d - 1) + of(" \\ ", " \\cap ") + near(j, 0) + ")"; case 3: return "(UNION {" + near(k, d - 1) + ", " + near(j, d - 1) + "})"; default: return "{y \\in " + near(k, d - 1) + " : " + when(k) + "}"; }
  }
  private String close() {
    int k = r.nextInt(SETS.length), j = p(2) ? r.nextInt(SETS.length) : k; String a = near(k, 1 + r.nextInt(2)), b = near(j, 1 + r.nextInt(2)), v = member(j);
    switch (r.nextInt(16)) {
      case 0: case 1: case 2: return a + " \\subseteq " + b; case 3: return v + of(" \\in ", " \\notin ") + a; case 4: return a + of(" = ", " # ") + b; case 5: return "(" + a + of(" \\cap ", " \\ ", " \\cup ") + b + ")" + of(" = ", " \\subseteq ") + near(k, 0);
      case 6: return of("\\E", "\\A") + " z \\in " + a + " : z " + of("\\in ", "\\notin ") + b; case 7: return "{z \\in " + a + " : z " + of("\\in ", "\\notin ") + b + "} = {}"; case 8: return "[[z \\in " + a + " |-> 0] EXCEPT ![" + v + "] = 1] = 0"; case 9: return v + of(" \\in ", " \\notin ") + "DOMAIN [z \\in " + a + " |-> 0]";
      case 10: return "<<" + v + ", " + member(k) + ">> " + of("\\in", "\\notin") + " [1..2 -> " + a + "]"; case 11: return "<<" + v + ", 4>> " + of("\\in", "\\notin") + " (" + a + " \\X {4})"; case 12: return "{" + v + ", " + member(k) + "} " + of("\\in", "\\notin") + " SUBSET " + a; case 13: return "[a |-> " + v + "] " + of("\\in", "\\notin") + " [a : " + a + "]";
      case 14: return a + " \\in SUBSET " + b; default: return "Cardinality(" + a + of(" \\cap ", " \\ ", " \\cup ") + b + ")"; }
  }
  private String range() { return "(" + of("0..", "1..") + value(NUM, 0) + ")"; }
  /** An operator with two sets that gives a set; every second one uses itself. */
  private String one(String o, int kind) {
    List<String[]> was = new ArrayList<>(in); in.clear(); String x = fresh(), s; try {
      switch (r.nextInt(5)) {
        case 0: s = o + "(s, t) == s \\cup t"; break;
        case 1: s = o + "(s, t) == {" + x + " \\in s : " + x + " \\in t \\/ " + holds(x, kind, 0) + "}"; break;
        case 2: s = "RECURSIVE " + o + "(_, _)\n" + o + "(s, t) == IF t \\subseteq s THEN s ELSE " + o + "(s \\cup t, " + of("t", "s", "{}") + ")"; break;
        case 3: s = "RECURSIVE " + o + "R(_, _, _)\n" + o + "R(s, t, k) == IF k <= 0 THEN " + of("s", "s \\cup t", "s \\ t") + " ELSE " + o + "R({" + x + " \\in s : " + holds(x, kind, 0) + "}, " + of("t", "s", "t \\cup s") + ", k - 1)\n" + o + "(s, t) == " + o + "R(s, t, " + of("2", "n % 3", "Cardinality(t)") + ")"; break;
        default: s = "RECURSIVE " + o + "(_, _)\n" + o + "(s, t) == LET u == {" + x + " \\in t : " + x + " \\notin s} IN IF u = {} THEN s ELSE " + o + "(s \\cup {CHOOSE y \\in u : TRUE}, t)";
      }
    } finally { in.addAll(was); } return s;
  }
  /** Something that is asked of sets. */
  private String ask() {
    int k = kind(), d = 1 + r.nextInt(3); String s = set(k, d), x = fresh();
    switch (r.nextInt(17)) {
      case 0: return value(other(k), 1) + of(" \\in ", " \\notin ") + s; case 1: return s + " \\subseteq " + set(k, d); case 2: return s + of(" = ", " # ") + set(k, d); case 3: return "Cardinality(" + s + ")";
      case 4: return of("\\E ", "\\A ") + x + " \\in " + s + " : " + holds(x, k, 1); case 5: return "{" + with(x, k, () -> value(p(2) ? k : NUM, 1)) + " : " + x + " \\in " + s + "}";
      case 6: return "LET s == " + s + " IN " + of("<<Cardinality(s), s = " + set(k, 1) + ">>", "IF s = {} THEN 0 ELSE Cardinality(s \\ {CHOOSE y \\in s : TRUE})", "\\A y \\in s : y \\in s", "s \\cap " + set(k, 1) + " = {}");
      case 7: return "IF " + s + " = {} THEN {} ELSE {CHOOSE " + x + " \\in " + s + " : TRUE}"; case 8: return "Cardinality({" + x + " \\in " + s + " : " + holds(x, k, 1) + "})";
      case 9: return "Cardinality({" + s + ", " + set(k, 1) + "})"; case 10: return "[[" + x + " \\in " + s + " |-> 0] EXCEPT ![" + value(other(k), 1) + "] = 1]"; case 11: return value(other(k), 1) + " \\in DOMAIN [" + x + " \\in " + s + " |-> 0]";
      case 12: return "<<" + value(other(k), 1) + ", " + value(k, 0) + ">> \\in [1..2 -> " + s + "]"; case 13: return "<<" + value(other(k), 1) + ", 1>> \\in (" + s + " \\X " + set(NUM, 1) + ")"; case 14: return "{" + value(other(k), 1) + ", " + value(k, 0) + "} \\in SUBSET " + s; case 15: return s + of(" \\cap ", " \\ ", " \\cup ") + set(other(k), d) + of(" = ", " \\subseteq ") + set(k, 1);
      default: return set(other(k), 1) + " \\subseteq " + s;
    }
  }
  private String model(String m) {
    int n = mixed ? 1 : 9; StringBuilder b = new StringBuilder(), c = new StringBuilder(); for (int i = 0; i < n; i++) c.append(i == 0 ? "CASE " : "       [] ").append("n = ").append(5 + i).append(" -> (").append(mixed ? close() : ask()).append(")\n");
    int k = p(2) ? PAIR : p(2) ? NUM : SET; String x = fresh(), go = p(2) ? "q' \\in " + set(k, 2) : "\\E " + x + " \\in " + set(k, 2) + " : " + holds(x, k, 1) + " /\\ q' = " + x, q = value0(k);
    b.append("---- MODULE ").append(m).append(" ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, c, r, q\n"); for (String o : ops) b.append(o).append("\n");
    b.append("Init == n = 0 /\\ c = 0 /\\ r = 0 /\\ q = ").append(q).append("\nAsk == ").append(c).append("       [] OTHER -> n\nUp == n < ").append(5 + n).append(" /\\ n' = n + 1 /\\ c' = (c * 2 + n) % 5 /\\ r' = <<n, Ask>> /\\ UNCHANGED q\n");
    if (mixed) go = "FALSE /\\ q' = q"; b.append("Go == n > 2 /\\ n % 3 = 0 /\\ ").append(go).append(" /\\ UNCHANGED <<n, c, r>>\nNext == Up \\/ Go\n====\n"); return b.toString();
  }
  private static String value0(int k) { return k == PAIR ? "<<0, 0>>" : k == NUM ? "0" : "{}"; }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) { String m = "Un" + seed + "_" + i; Files.writeString(d.resolve(m + ".tla"), new Unlisted(seed * 100000 + i, a.length > 3 ? Integer.parseInt(a[3]) : 0).model(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); }
  }
}
