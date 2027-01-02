import java.nio.file.*; import java.util.*;
/**
 * Replaced DIR FROM TO: random specifications whose definitions stand in modules with constants, and are asked for through instances that put something in their place, for `Answers.Frame`. The same module is there several times with other values, with the names in another order, as an argument (`I(x) == INSTANCE M WITH K <- x`), in a LET, and inside of another instance, with a name
 * that both have. What stands in place are numbers, sets that are listed or stay as they were written, records, values of variables and of arguments, operators, and expressions that print. The definitions call each other, have loops, and some of them read a variable, print, or ask an instance of their own.
 *
 * `java tests/spec/Replaced.java /tmp/replaced 1 600`, and then the output has to be TLC's.
 */
public class Replaced {
  static Random r; static int n(int k) { return r.nextInt(k); } static String pick(String... l) { return l[n(l.length)]; } static String pick(List<String> l) { return l.get(n(l.size())); }
  static final String H = "EXTENDS Integers, Sequences, FiniteSets, TLC\n";
  /** A value for a constant that is used as a number (kind 0), as a set (1), or for its text (2). `local`: names of arguments and the like that are numbers. `still`: the module has a variable itself, and then only something constant can stand in place of its constants. */
  static String value(int kind, List<String> local, boolean still) { String x; do { x = value(kind, local); } while (still && x.matches(".*\\bn\\b.*")); return x; }
  static String value(int kind, List<String> local) {
    if (kind == 0) return n(3) == 0 && !local.isEmpty() ? pick(local) : pick("2", "3", "5", "n", "n + 1", "Cardinality(S0)", "N0", "Print(<<\"in place\", 3>>, 3)", "2", "4");
    if (kind == 1) return pick("{3, 1}", "S0", "S1", "S2", "{n, 2}", "1..3", "UNION {{3, 0}, 1..2}", "{2, 1, 3}", "S0 \\cup {n}", "S2"); return pick("[z |-> 1, a |-> 2]", "R0", "<<3, {2, 1}>>", "n", "S2", "\"text\"", "[i \\in 1..2 |-> n]", "R0", "[z |-> {2, 1}, a |-> n]");
  }
  record Mod(String name, int[] kinds, List<String> defs, boolean op) { String k(int i) { return "K" + i; } }
  static String body(Mod m, int at, List<String> more, boolean vars) {
    List<String> l = new ArrayList<>(); for (int i = 0; i < m.kinds.length; i++) if (n(3) > 0) l.add(switch (m.kinds[i]) { case 0 -> pick("K" + i, "K" + i + " + k", "{i \\in 1..6 : i # K" + i + "}", "\\E i \\in 1..5 : i = K" + i); case 1 -> pick("ToString(K" + i + ")", "{x \\in K" + i + " : ToString(x) # \"1\"}", "Cardinality(K" + i + ")", "k \\in K" + i, "ToString({<<x, k>> : x \\in K" + i + "})"); default -> pick("ToString(K" + i + ")", "<<K" + i + ">>", "K" + i); });
    for (int i = 0; i < at; i++) if (n(2) == 0) { String d = "D" + i + "(" + pick("k", "k", "1", "j") + ")"; l.add(d.contains("j") ? "{<<" + d + ", " + d + ">> : j \\in 1..2}" : n(2) == 0 ? "<<" + d + ", " + d + ">>" : d); }
    for (String x : more) if (n(2) == 0) l.add(x.replace("#", "k")); if (m.op && n(2) == 0) l.add("Op(k)"); if (vars && n(3) == 0) l.add("v"); if (n(9) == 0) l.add("PrintT(<<\"says\", k>>)"); l.add("{i \\in 1..4 : i # k}"); Collections.shuffle(l, r); return "IF k > 0 /\\ k < 9 THEN <<" + String.join(", ", l) + ">> ELSE <<k>>";
  }
  static String with(Mod m, List<String> local, boolean vars, List<String> ops) { List<String> w = new ArrayList<>(); for (int i = 0; i < m.kinds.length; i++) w.add("K" + i + " <- " + value(m.kinds[i], local, vars)); if (m.op) w.add("Op <- " + (vars ? "Plus" : pick(ops))); if (vars) w.add("v <- " + pick("n", "n + 1", "7")); Collections.shuffle(w, r); return w.isEmpty() ? "" : " WITH " + String.join(", ", w); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d);
    for (int seed = Integer.parseInt(a[1]); seed < Integer.parseInt(a[2]); seed++) {
      r = new Random(seed * 7368787L); String base = "Wi" + seed; List<Mod> mods = new ArrayList<>(); List<Boolean> vs = new ArrayList<>(); int count = 1 + n(3);
      for (int q = 0; q < count; q++) {
        int[] k = new int[1 + n(3)]; for (int i = 0; i < k.length; i++) k[i] = n(3); boolean vars = n(3) == 0, op = n(4) == 0; Mod m = new Mod(base + (char) ('a' + q), k, new ArrayList<>(), op); StringBuilder b = new StringBuilder("---- MODULE " + m.name + " ----\n" + H + "CONSTANTS "); List<String> names = new ArrayList<>(); for (int i = 0; i < k.length; i++) names.add("K" + i); if (op) names.add("Op(_)"); b.append(String.join(", ", names)).append("\n"); if (vars) b.append("VARIABLE v\n"); List<String> more = new ArrayList<>();
        if (q > 0 && n(2) == 0) { // an instance of one of the modules before, with this one's constants in place, which can have the same names
          Mod o = mods.get(n(q)); List<String> w = new ArrayList<>(); for (int i = 0; i < o.kinds.length; i++) { String x = null; for (int j = 0; j < k.length; j++) if (k[j] == o.kinds[i] && n(2) == 0) x = k[j] == 0 && n(2) == 0 ? "K" + j + " + 1" : "K" + j; w.add("K" + i + " <- " + (x != null ? x : o.kinds[i] == 0 ? "" + (1 + n(5)) : o.kinds[i] == 1 ? "{2, 1}" : "\"in\"")); } if (o.op) { b.append("Mine(x) == x + 2\n"); w.add("Op <- Mine"); } if (vs.get(mods.indexOf(o))) w.add("v <- " + (vars ? "v" : "3"));
          b.append("In == INSTANCE ").append(o.name).append(" WITH ").append(String.join(", ", w)).append("\n"); for (String x : o.defs) more.add("In!" + x + "(#)"); }
        int defs = 1 + n(3); for (int i = 0; i < defs; i++) { b.append("D" + i + "(k) == " + body(m, i, more, vars) + "\n"); m.defs.add("D" + i); } b.append("====\n"); Files.writeString(d.resolve(m.name + ".tla"), b.toString()); mods.add(m); vs.add(vars);
      }
      StringBuilder t = new StringBuilder("---- MODULE " + base + " ----\n" + H + "CONSTANT N0\nVARIABLES n, out\nFirst == [a |-> 0, z |-> 0]\nS0 == {3, 1}\nS1 == UNION {{3, 0}, 1..2}\nS2 == {5 - i : i \\in 1..3}\nR0 == [z |-> 1, a |-> 2]\nPlus(x) == x + 1\nState(x) == x + n\n"); List<String> ops = List.of("Plus", "State", "Plus"), asks = new ArrayList<>(); int inst = 2 + n(4);
      for (int i = 0; i < inst; i++) { int q = n(count); Mod m = mods.get(q); String def = pick(m.defs);
        switch (n(5)) { case 0 -> { t.append("I" + i + "(x) == INSTANCE " + m.name + with(m, List.of("x", "x + 1"), vs.get(q), ops) + "\n"); asks.add("I" + i + "(" + pick("j", "4 - j", "2") + ")!" + def + "(#)"); }
          case 1 -> { t.append("L" + i + "(x, y) == LET J == INSTANCE " + m.name + with(m, List.of("x", "y"), vs.get(q), ops) + " IN <<J!" + def + "(x), J!" + def + "(1), J!" + def + "(1)>>\n"); asks.add("L" + i + "(#, " + pick("j", "2") + ")"); }
          case 2 -> { // two of the same module that differ in one value only, or have two values the other way round: asked for the same things, one directly behind the other
            List<String> w = new ArrayList<>(); for (int c = 0; c < m.kinds.length; c++) w.add("K" + c + " <- " + (m.kinds[c] == 0 ? pick("2", "3", "5") : m.kinds[c] == 1 ? pick("{3, 1}", "S0", "{2}") : pick("<<1, 2>>", "4", "R0"))); if (m.op) w.add("Op <- Plus"); if (vs.get(q)) w.add("v <- " + pick("n", "7")); int c = n(m.kinds.length), e = n(m.kinds.length); List<String> u = new ArrayList<>(w);
            if (c != e && m.kinds[c] == m.kinds[e] && n(2) == 0) { u.set(c, "K" + c + " <- " + w.get(e).substring(w.get(e).indexOf("<-") + 3)); u.set(e, "K" + e + " <- " + w.get(c).substring(w.get(c).indexOf("<-") + 3)); } else u.set(c, "K" + c + " <- " + (m.kinds[c] == 0 ? pick("4", "1", "-7", "TRUE").replace("TRUE", "4") : m.kinds[c] == 1 ? pick("{3, 2}", "1..3", "S2") : pick("<<2, 1>>", "TRUE", "-7", "First"))); if (n(2) == 0) Collections.shuffle(u, r);
            t.append("I" + i + " == INSTANCE " + m.name + " WITH " + String.join(", ", w) + "\nU" + i + " == INSTANCE " + m.name + " WITH " + String.join(", ", u) + "\n"); String y = m.defs.get(m.defs.size() - 1); asks.add("I" + i + "!" + y + "(#), U" + i + "!" + y + "(#)"); asks.add("U" + i + "!" + def + "(#), I" + i + "!" + def + "(#)"); asks.add("I" + i + "!" + y + "(#), U" + i + "!" + y + "(#)"); }
          default -> { t.append("I" + i + " == INSTANCE " + m.name + with(m, List.of(), vs.get(q), ops) + "\n"); asks.add("I" + i + "!" + def + "(#)"); asks.add("I" + i + "!" + pick(m.defs) + "(#)"); } } }
      List<String> out = new ArrayList<>(); int rows = 1 + n(3); for (int i = 0; i < rows; i++) { List<String> l = new ArrayList<>(); int k = 2 + n(3); for (int j = 0; j < k; j++) l.add(pick(asks).replace("#", pick("j", "j", "1", "i"))); out.add("{<<" + String.join(", ", l) + ">> : j \\in 1..3, i \\in 1..2}"); if (n(3) == 0) out.add(pick("S1 = 0..3", "S2 = {2, 3, 4}", "DOMAIN R0", "Cardinality(S1)", "n = 2 /\\ S1 = 0..3")); }
      boolean early = n(3) == 0; if (early) t.append("Early == {<<" + "ToString(S1)" + ", j>> : j \\in 1..2}\n"); String inv = pick(asks).replace("#", "j"); boolean has = n(3) == 0; if (has) t.append("Inv == {<<" + inv + ">> : j \\in 1..2} = {<<" + inv + ">> : j \\in 1..2}\n");
      t.append("Init == n = 0 /\\ out = \"\"\nNext == n < 3 /\\ n' = n + 1 /\\ out' = ToString(<<" + String.join(", ", out) + ">>) /\\ PrintT(out')\n====\n"); Files.writeString(d.resolve(base + ".tla"), t.toString()); Files.writeString(d.resolve(base + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANT N0 = 2\n" + (has ? "INVARIANT Inv\n" : ""));
    }
  }
}
