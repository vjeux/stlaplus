import java.nio.file.*; import java.util.*;
/**
 * Looked DIR SEED COUNT: a set that TLC keeps as it was written gets into a state inside of another value, and something looks at this state: an invariant, a constraint, a property, a VIEW, the next action, or nothing. Whether the constant has a list of its members afterwards depends on that, and later states show
 * whether it has one. For each place (row) and each look (column) COUNT models. DIR/twin has the same models, but there the value in the state has the set written in place, so nobody touches the constant: where TLC says the same for both, a model says nothing. DIR/list.txt names the row and the column of each model.
 */
public class Looked {
  static final String U = "((SUBSET {1, 2}) \\cup (SUBSET {2, 3}))";
  static final String[] SETS = {U, U, U, "((SUBSET {1}) \\cup {{5}, {1}})", "(UNION {SUBSET {1, 2}, SUBSET {2, 3}})", "{x \\in " + U + " : Cardinality(x) < 2}", "(" + U + " \\ {{3}})", "(({1, 2} \\X {3}) \\cup ({2, 0} \\X {3}))", "([{1} -> {5}] \\cup [{1} -> {3}])", "(({5} \\X {1}) \\cup ({3} \\X {1}))"};
  /** `@`: the set. The last word says whether it is a set. */
  static final String[][] PLACES = {{"itself", "@", "set"}, {"record", "[a : @]", "set"}, {"record2", "[a : {1}, b : @]", "set"}, {"product", "@ \\X {1}", "set"}, {"product2", "{1} \\X @", "set"}, {"subset", "SUBSET @", "set"}, {"domain", "[@ -> {1}]", "set"}, {"range", "[{1} -> @]", "set"},
      {"tuple", "<<@, 1>>", ""}, {"field", "[a |-> @]", ""}, {"member", "{@}", "set"}, {"values", "[x \\in {1, 2} |-> @]", ""}, {"function", "[x \\in @ |-> 1]", ""}, {"function2", "[x, y \\in @ |-> 1]", ""}, {"union", "UNION {@}", "set"}, {"cup", "@ \\cup {}", "set"}, {"cap", "@ \\cap @", "set"}, {"diff", "@ \\ {{77}}", "set"}, {"filter", "{x \\in @ : x # {77}}", "set"},
      {"record-in-tuple", "<<[a : @], 1>>", ""}, {"record-in-set", "{[a : @]}", "set"}, {"subset-in-record", "[a : SUBSET @]", "set"}, {"record-of-record", "[a : [b : @]]", "set"}, {"argument", "[x \\in {[a : @]} |-> 1]", ""}};
  /** Where the look stands, and what it does with `o`; `set`: only for a set. */
  static final String[][] LOOKS = {{"nothing", "none", "TRUE"}, {"inv-PrintT", "inv", "PrintT(<<n, o>>)"}, {"inv-only", "inv", "PrintT(o)"}, {"inv-ToString", "inv", "ToString(o) # \"\""}, {"inv-equal", "inv", "o = o"}, {"inv-count", "inv", "Cardinality(o) >= 0", "set"}, {"inv-in", "inv", "o \\in {o}"}, {"inv-n", "inv", "n < 99"}, {"con-PrintT", "con", "PrintT(o)"}, {"con-equal", "con", "o = o"},
      {"acon-PrintT", "acon", "PrintT(o')"}, {"acon-equal", "acon", "o' = o'"}, {"acon-before", "acon", "PrintT(o)"}, {"next-PrintT", "next", "PrintT(o)"}, {"next-equal", "next", "o = o"}, {"next-count", "next", "Cardinality(o) >= 0", "set"}, {"prop-PrintT", "prop", "PrintT(o)"}, {"prop-equal", "prop", "o = o"}, {"live-equal", "live", "o = o"}, {"view-n", "view", "n"}, {"view-both", "view", "<<n, o>>"}, {"view-text", "view", "<<n, ToString(o)>>"}, {"view-n-inv", "viewinv", "PrintT(o)"}};
  static final String[] SHOWS = {"o' \\in K", "o' \\in K", "o' \\in K", "o' \\in K", "o' \\in (K \\ {{77}})", "\\E x \\in K : o' = 1", "o' \\in K /\\ PrintT(o')", "o' = 1 /\\ PrintT(K)", "o' = (CHOOSE x \\in K : PrintT(x))", "o' = (\"a\" \\in K)"};
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]), w = d.resolve("twin"); Files.createDirectories(w); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]), k = 0; StringBuilder l = new StringBuilder();
    for (String[] at : PLACES) for (String[] look : LOOKS) {
      if (look.length > 3 && at[2].isEmpty()) continue;
      for (int c = 0; c < count; c++) {
        Random r = new Random(seed * 1000003L + k * 7919L); String n = "Look" + seed + "x" + k++, set = SETS[r.nextInt(SETS.length)], show = SHOWS[r.nextInt(SHOWS.length)], when = new String[] {"25", "25", "31", "12"}[r.nextInt(4)], next = "" + (Integer.parseInt(when) + 1); boolean name = r.nextInt(2) == 0, only = r.nextInt(2) == 0; String kind = look[1], t = kind.startsWith("view") && !kind.equals("viewinv") ? look[2] : only ? "(n = " + (kind.equals("acon") && look[2].contains("o'") ? when : next) + " => " + look[2] + ")" : look[2];
        for (boolean twin : new boolean[] {false, true}) {
          String v = at[1].replace("@", twin ? set : "K"); StringBuilder m = new StringBuilder("---- MODULE " + n + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, o\nvars == <<n, o>>\nK == " + set + "\n" + (name ? "V == " + v + "\n" : "") + "Init == n = 0 /\\ o = 0\n"), g = new StringBuilder("CHECK_DEADLOCK FALSE\n");
          m.append("A == n < 60 /\\ n % 10 # 9 /\\ n' = n + 1 /\\ (IF n = " + when + " THEN o' = " + (name ? "V" : v) + " ELSE o' = 0)" + (kind.equals("next") ? " /\\ " + (only ? t : "(" + t + " \\/ TRUE)") : "") + "\n"); m.append("B == n < 60 /\\ n % 10 = 9 /\\ n' = n + 1 /\\ (IF n > 32 THEN " + show + " ELSE o' = 0)\nNext == A \\/ B\n");
          switch (kind) { case "inv": m.append("Look == " + t + "\n"); g.append("INVARIANT Look\n"); break; case "con": m.append("Look == " + t + "\n"); g.append("CONSTRAINT Look\n"); break; case "acon": m.append("Look == " + t + "\n"); g.append("ACTION_CONSTRAINT Look\n"); break; case "view": m.append("Vw == " + t + "\n"); g.append("VIEW Vw\n"); break; case "viewinv": m.append("Vw == n\nLook == " + t + "\n"); g.append("VIEW Vw\nINVARIANT Look\n"); break; case "prop": m.append("Look == [][" + t + "]_vars\n"); g.append("PROPERTY Look\n"); break; case "live": m.append("Look == []<>(" + t + ")\n"); g.append("PROPERTY Look\n"); break; default: }
          if (kind.equals("prop") || kind.equals("live")) { m.append("Spec == Init /\\ [][Next]_vars\n"); g.append("SPECIFICATION Spec\n"); } else g.append("INIT Init\nNEXT Next\n"); m.append("====\n"); Path to = twin ? w : d; Files.writeString(to.resolve(n + ".tla"), m); Files.writeString(to.resolve(n + ".cfg"), g);
        }
        l.append(n + " " + at[0] + " " + look[0] + " " + kind + "\n");
      }
    }
    Files.writeString(d.resolve("list.txt"), l); System.out.println(k + " models"); } }
