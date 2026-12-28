import java.nio.file.*;
import java.util.*;
/**
 * Random models with sets in which equal members are written in two ways, such as {0} and 0..0, or <<1, 1>> and [z \in {1, 2} |-> 1]: Twins DIRECTORY SEED COUNT.
 * TLC keeps both until it sorts the set, and it does that for the fingerprint of a state. Constraints look at a state before that, and so does the rest of an action behind v' = ...; invariants, properties and the next action look later. What is asked for can often be compared with one of the two
 * members and not with the other one, so that TLC fails only if it still meets that one.
 */
public class Twins {
  private static final String[][] ALIKE = {
    {"<<1, 1>>", "[z \\in {1, 2} |-> 1]", "[z \\in 1..2 |-> 1]", "[z \\in {2, 1} |-> 1]"}, {"{0}", "0..0", "{x \\in 0..1 : x < 1}"}, {"{1, 2}", "1..2", "{2, 1}"}, {"[a |-> 1]", "[z \\in {\"a\"} |-> 1]"},
    {"<<1>>", "[z \\in {1} |-> 1]", "[z \\in 1..1 |-> 1]"}, {"<<{0}, 1>>", "<<0..0, 1>>", "[z \\in {1, 2} |-> IF z = 1 THEN 0..0 ELSE 1]"}, {"{<<1, 2>>}", "({1} \\X {2})", "{[z \\in 1..2 |-> z]}"}, {"{{}, {1}}", "(SUBSET {1})", "(SUBSET (1..1))"}, {"[a |-> 0..0]", "[a |-> {0}]"}, {"{1..1}", "{{1}}"}};
  /** What can be compared with some ways of writing the same value and not with others, and what always can. */
  private static final String[][] ASKED = {
    {"[z \\in {m1, m2} |-> 1]", "[z \\in {\"p\", \"q\"} |-> 1]", "<<1, 2>>", "[z \\in {1, 2} |-> 1]", "<<1, 1>>", "[z \\in {1, m1} |-> 1]"}, {"{0}", "0..0", "{\"a\"}", "{}", "{m1}", "1..0"}, {"1..2", "{1, 2}", "{1}", "{m1, m2}"}, {"[a |-> 1]", "[b |-> 1]", "[z \\in {m1} |-> 1]", "[z \\in {1} |-> 1]", "[a |-> m1]"},
    {"[z \\in {m1} |-> 1]", "<<1>>", "[z \\in {\"p\"} |-> 1]"}, {"<<{0}, 1>>", "[z \\in {m1, m2} |-> 1]", "<<{}, 1>>", "<<m1, 1>>"}, {"{<<1, 2>>}", "{<<m1, 2>>}", "{}", "{[z \\in {m1, m2} |-> 1]}"}, {"{{}}", "{{m1}}", "(SUBSET {1})"}, {"[a |-> {0}]", "[a |-> {m1}]", "[a |-> 0..0]"}, {"{{1}}", "{1..1}", "{{m1}}"}};
  private final Random r; private final int kind; Twins(long seed) { r = new Random(seed * 104729 + 7); kind = r.nextInt(ALIKE.length); }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  /** A set with some ways to write a value; now and then another value too, or a choice that depends on the state. */
  private String set(String n) {
    List<String> l = new ArrayList<>(); for (int i = 1 + r.nextInt(3); i > 0; i--) l.add(p(6) ? "(IF " + n + " % 2 = 0 THEN " + of(ALIKE[kind]) + " ELSE " + of(ALIKE[kind]) + ")" : of(ALIKE[kind])); if (p(3)) l.add(r.nextInt(l.size() + 1), of(kind == 0 ? new String[] {"<<2, 2>>", "[z \\in {1, 2} |-> 2]"} : kind == 1 || kind == 2 ? new String[] {"{3}", "3..3"} : ALIKE[kind]));
    String s = "{" + String.join(", ", l) + "}"; return p(5) ? "{y : y \\in " + s + "}" : p(7) ? "({y \\in " + s + " : " + n + " >= 0} \\cup {" + of(ALIKE[kind]) + "})" : p(9) ? "{IF u = 0 THEN " + of(ALIKE[kind]) + " ELSE " + of(ALIKE[kind]) + " : u \\in 0..1}" : s;
  }
  /** One value with such a set in it. */
  private String value(String n) { String s = set(n); return wrap == 0 ? s : wrap == 1 ? "<<" + s + ", " + n + ">>" : wrap == 2 ? "[k |-> " + s + "]" : "{" + s + ", " + set(n) + "}"; }
  /** A way to give a variable such a value. TLC takes the members of a set on its right side as they were written, too. */
  private String gives(String n, String v) {
    String k = p(6) ? "K" : p(6) && !v.equals("v") ? "v" : value(n);
    switch (r.nextInt(8)) { case 0: return v + " \\in {" + k + "}"; case 1: return v + " \\in {" + k + ", " + value(n) + "}"; case 2: return "(\\E x \\in {" + k + "} : " + v + " = x)"; case 3: return "(\\E i \\in 0..1 : " + v + " = IF i = 0 THEN " + k + " ELSE " + value(n) + ")"; default: return v + " = " + k; }
  }
  private int wrap; private String inside(String v) { return wrap == 0 ? v : wrap == 1 ? v + "[1]" : wrap == 2 ? v + ".k" : "(CHOOSE t \\in " + v + " : TRUE)"; }
  /** Something about it that is true, false, or fails. */
  private String asks(String v) {
    String s = inside(v), a = of(ASKED[kind]);
    switch (r.nextInt(12)) { case 9: return "Cardinality(" + s + " \\cup {" + a + "}) = " + (1 + r.nextInt(2)); case 10: return s + " \\ {" + a + "} = {}"; case 11: return s + " \\subseteq {" + a + ", " + of(ALIKE[kind]) + "}"; case 0: case 1: case 2: case 3: return a + of(" \\in ", " \\notin ") + s; case 4: return "Cardinality(" + s + ") = " + (1 + r.nextInt(2)); case 5: return "\\E y \\in " + s + " : y = " + a; case 6: return s + " = {" + a + "}"; case 7: return "{" + a + "} \\subseteq " + s; default: return "(CHOOSE y \\in " + s + " : TRUE) = " + a; }
  }
  private String when(String n, String c) { String w = n + of(" % 2 = 1", " > 2", " = 3", " # 0", " % 4 = 0"); return p(2) ? "(" + w + " => (" + c + " \\/ TRUE))" : "(" + w + " => " + c + ")"; }
  private String model(String m) {
    wrap = p(2) ? 0 : 1 + r.nextInt(3); StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2\nVARIABLES n, a, v\nK == " + value("0") + "\n"); int k = r.nextInt(4), ways = 1 + r.nextInt(2);
    b.append("Init == n = 0 /\\ a = 0 /\\ ").append(gives("n", "v")).append("\nNext == ");
    for (int i = 0; i < ways; i++) { b.append(i == 0 ? "" : " \\/ ").append("(n < 7 /\\ n' = n + 1 /\\ ").append(gives("n", "v'")).append(" /\\ a' = ").append(k == 0 && i == 0 ? "(IF " + when("n", asks("v'")) + " THEN 1 ELSE 0)" : p(3) ? "(IF " + when("n", asks("v")) + " THEN 1 ELSE 0)" : "" + i).append(k == 1 && i == 0 ? " /\\ " + when("n", asks("v'")) : "").append(")"); }
    b.append("\nCon == ").append(when("n", asks("v"))).append("\nAct == ").append(when("n", asks("v'"))).append("\nInv == ").append(when("n", asks("v"))).append(" \\/ TRUE\nStep == [][").append(when("n", asks("v'"))).append(" \\/ TRUE]_n\n====\n"); return b.toString();
  }
  private String config() { return "CONSTANTS m1 = m1 m2 = m2\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (p(3) ? "" : "CONSTRAINT Con\n") + (p(3) ? "ACTION_CONSTRAINT Act\n" : "") + (p(3) ? "INVARIANT Inv\n" : "") + (p(4) ? "PROPERTY Step\n" : ""); }
  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) { String m = "Tw" + seed + "_" + i; Twins t = new Twins(seed * 100000 + i); Files.writeString(d.resolve(m + ".tla"), t.model(m)); Files.writeString(d.resolve(m + ".cfg"), t.config()); }
  }
}
