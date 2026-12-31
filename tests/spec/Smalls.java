import java.nio.file.*;
import java.util.*;

/**
 * Specifications with small definitions that call each other, without anything that prints: these are the ones whose bodies are worked out where the call stands (`tlc2.tool.impl.Small`). The arguments are names, numbers, fields, sums, other calls, and expressions that fail; a body asks for them once, twice, only behind a condition, or never. What comes
 * out goes into the state, so each value counts, and where something fails, the text, the place and the trace have to be the same: java Smalls.java DIR FIRST N. `-Dfails=P`: in so many of 100 models something can fail. `-Dlarge=P`: so many of 100 definitions have a LET, so they stay calls, and what they ask for is an
 * argument or a name of the LET with its value: that goes the short ways of the evaluator (`Forms.straight`). `-Dsets=P`: in so many of 100 truth values something is looked for in a set of words, in DOMAIN of something, or compared with an empty sequence; and an EXCEPT uses its @ in all of these. `-Dchains=P`: so many of 100 truth values are connected ones of up to four parts that only have to be looked up, some with a part of another kind (a number, a value that isn't there, a call), and CASE has more conditions.
 */
public class Smalls {
  private final Random r; private final StringBuilder b = new StringBuilder(); private final List<String[]> defs = new ArrayList<>(); private final boolean fails; private final int large = Integer.getInteger("large", 0), sets = Integer.getInteger("sets", 0), chains = Integer.getInteger("chains", 0);
  private Smalls(long seed) { r = new Random(seed); fails = r.nextInt(100) < Integer.getInteger("fails", 45); }
  private static final char INT = 'i', BOOL = 'b', SEQ = 's', REC = 'r', SET = 't';
  /** Something that only has to be looked up if there are names of these kinds; else any expression. */
  private String near(char k, List<String> in) { List<String> l = new ArrayList<>(); for (String x : in) { char c = x.charAt(0); String n = x.substring(1); if (c == k) l.add(n); if (c == REC && k == INT) { l.add(n + ".a"); l.add(n + ".b"); l.add("Len(" + n + ".s)"); } if (c == REC && k == SEQ) l.add(n + ".s"); if (c == INT && k == INT) l.add("(" + n + one(" + ", " - ", " * ") + n(3) + ")"); if (c == SEQ && k == INT) l.add("Len(" + n + ")"); } return l.isEmpty() ? of(k, in, 1) : l.get(n(l.size())); }
  private int n(int k) { return r.nextInt(k); }
  /** Truth values with /\\, \\/, => and ~ in between, in lists, too; the parts only have to be looked up, but for a few. */
  private String chain(List<String> in, int d) {
    if (d == 0 || n(4) == 0) switch (n(14)) {
      case 0: case 1: return "(" + near(INT, in) + one(" < ", " <= ", " > ", " = ", " # ") + near(INT, in) + ")"; case 2: case 3: return "(" + word(in) + one(" = ", " # ") + "\"" + one("x", "y", "z") + "\")"; case 4: return "(" + word(in) + one(" \\in ", " \\notin ") + "{\"x\", \"y\"})";
      case 5: return "(" + near(INT, in) + " \\in DOMAIN " + near(SEQ, in) + ")"; case 6: return "(" + near(SEQ, in) + one(" = ", " # ") + "<<>>)"; case 7: return one("TRUE", "FALSE"); case 8: return "(" + near(SEQ, in) + " = " + near(SEQ, in) + ")"; case 9: return "(" + near(REC, in) + one(" = ", " # ") + near(REC, in) + ")";
      case 10: return "(Len(" + near(SEQ, in) + ") = " + n(3) + ")"; case 11: return fails ? one("1", "\"x\"", "<<>>", "(1 = \"x\")", "(" + near(REC, in) + ".d = 1)", "(" + near(SEQ, in) + "[5] = 1)") : one("TRUE", "FALSE"); case 12: return of(BOOL, in, 0); default: return "(" + near(SET, in) + " = " + near(SET, in) + ")";
    }
    switch (n(7)) { case 0: case 1: return "(" + chain(in, d - 1) + " /\\ " + chain(in, d - 1) + ")"; case 2: case 3: return "(" + chain(in, d - 1) + " \\/ " + chain(in, d - 1) + ")"; case 4: return "(" + chain(in, d - 1) + " => " + chain(in, d - 1) + ")"; case 5: return "~" + chain(in, d - 1); default: return "(" + chain(in, d - 1) + one(" /\\ ", " \\/ ", " <=> ") + "(IF " + chain(in, d - 1) + " THEN " + chain(in, d - 1) + " ELSE " + chain(in, d - 1) + "))"; }
  }
  /** A word: the field c of a record, or one that stands there. */
  private String word(List<String> in) { List<String> l = new ArrayList<>(); for (String x : in) if (x.charAt(0) == REC) l.add(x.substring(1) + ".c"); return l.isEmpty() || n(5) == 0 ? "\"" + one("x", "y", "z", "a", "s") + "\"" : l.get(n(l.size())); }
  private String one(String... l) { return l[n(l.length)]; }

  /** An expression of a kind, with these names: each is a kind and a name. */
  private String of(char k, List<String> in, int d) {
    List<String> l = new ArrayList<>(); for (String x : in) if (x.charAt(0) == k) l.add(x.substring(1)); if (!l.isEmpty() && n(d <= 0 ? 1 : 3) == 0) return l.get(n(l.size()));
    if (d > 0 && n(3) == 0) { String c = call(k, in, d - 1); if (c != null) return c; }
    if (fails && d > 0 && n(26) == 0) return wrong(k, in, d - 1);
    switch (k) {
      case INT: switch (d <= 0 ? n(2) : n(11)) {
        case 0: case 1: return "" + n(6); case 2: return "(" + of(INT, in, d - 1) + " + " + of(INT, in, d - 1) + ")"; case 3: return "(" + of(INT, in, d - 1) + one(" - ", " * ") + n(4) + ")"; case 4: return "((" + of(INT, in, d - 1) + one(" \\div ", " % ") + (1 + n(4)) + ") + " + n(3) + ")";
        case 5: return "Len(" + of(SEQ, in, d - 1) + ")"; case 6: return of(REC, in, d - 1) + one(".a", ".b"); case 7: return "(IF " + of(BOOL, in, d - 1) + " THEN " + of(INT, in, d - 1) + " ELSE " + of(INT, in, d - 1) + ")";
        case 8: return "Cardinality(" + of(SET, in, d - 1) + ")"; case 9: return "(CASE " + of(BOOL, in, d - 1) + " -> " + of(INT, in, d - 1) + " [] OTHER -> " + of(INT, in, d - 1) + ")"; default: { String s = of(SEQ, in, d - 1); return fails && n(3) == 0 ? s + "[" + of(INT, in, d - 1) + "]" : "(IF Len(" + s + ") > 1 THEN " + s + "[2] ELSE 9)"; }
      }
      case BOOL: if (chains > 0 && d > 0 && n(100) < chains) return chain(in, 3);
        if (sets > 0 && n(100) < sets) { final String is = one(" \\in ", " \\notin "), w = word(in); switch (n(9)) {
        case 0: case 1: return "(" + w + is + one("{\"x\", \"y\"}", "{\"x\"}", "{\"y\", \"z\", \"x\"}", "{}", "{\"z\"}") + ")"; case 2: return "(" + w + is + "DOMAIN " + near(REC, in) + ")"; case 3: return "(" + one("\"a\"", "\"c\"", "\"d\"", "\"s\"") + is + "DOMAIN " + near(REC, in) + ")";
        case 4: case 5: return "(" + near(INT, in) + is + "DOMAIN " + near(SEQ, in) + ")"; case 6: return "(" + near(SEQ, in) + one(" = ", " # ") + "<<>>)"; case 7: return "(" + w + one(" = ", " # ") + word(in) + ")"; default: return "(" + near(INT, in) + is + near(SET, in) + ")";
      } }
      if (large > 0 && n(2) == 0) switch (n(8)) {
        case 0: case 1: return "(" + near(INT, in) + one(" = ", " # ", " < ", " >= ", " =< ", " > ") + near(INT, in) + ")"; case 2: return "(" + near(BOOL, in) + one(" = ", " # ") + one("TRUE", "FALSE", near(BOOL, in)) + ")"; case 3: return "~" + of(BOOL, in, d - 1);
        case 4: case 5: return "((" + near(INT, in) + one(" = ", " # ", " < ") + near(INT, in) + ")" + one(" /\\ ", " \\/ ", " => ") + of(BOOL, in, d - 1) + ")"; case 6: return "(" + near(BOOL, in) + one(" /\\ ", " \\/ ", " => ") + of(BOOL, in, d - 1) + ")"; default: return "~(" + near(INT, in) + one(" = ", " # ") + near(INT, in) + ")";
      }
      switch (d <= 0 ? n(2) : n(12)) {
        case 0: return "TRUE"; case 1: return "FALSE"; case 2: case 3: return "(" + of(INT, in, d - 1) + one(" = ", " # ", " < ", " >= ") + of(INT, in, d - 1) + ")"; case 4: return "(" + of(BOOL, in, d - 1) + one(" /\\ ", " \\/ ", " => ") + of(BOOL, in, d - 1) + ")"; case 5: return "~" + of(BOOL, in, d - 1);
        case 6: return "(" + of(INT, in, d - 1) + one(" \\in ", " \\notin ") + of(SET, in, d - 1) + ")"; case 7: return "(" + of(REC, in, d - 1) + ".c = \"" + one("x", "y") + "\")"; case 8: return "(" + of(SEQ, in, d - 1) + one(" = ", " # ") + of(SEQ, in, d - 1) + ")"; case 9: return "(" + n(4) + " \\in DOMAIN " + of(SEQ, in, d - 1) + ")";
        case 10: return "(\\E q \\in " + of(SET, in, d - 1) + " : " + of(BOOL, with(in, "iq"), d - 1) + ")"; default: return "(" + of(REC, in, d - 1) + " = " + of(REC, in, d - 1) + ")";
      }
      case SEQ: switch (d <= 0 ? n(2) : n(6)) { case 0: return "<<>>"; case 1: return "<<" + n(3) + ", " + n(5) + ">>"; case 2: return "<<" + of(INT, in, d - 1) + ", " + of(INT, in, d - 1) + ">>"; case 3: return "Append(" + of(SEQ, in, d - 1) + ", " + of(INT, in, d - 1) + ")"; case 4: return of(REC, in, d - 1) + ".s"; default: return "SubSeq(" + of(SEQ, in, d - 1) + " \\o <<1, 2>>, 1, 2)"; }
      case REC: if (sets > 0 && d > 0 && n(100) < sets) { String q = near(REC, in); List<String> at = with(in, "i@"), se = with(in, "s@"); switch (n(4)) {
        case 0: return "[" + q + " EXCEPT !.a = " + of(INT, at, d - 1) + ", !.b = " + near(INT, at) + "]"; case 1: return "[" + q + " EXCEPT !.s = IF " + of(BOOL, se, d - 1) + " THEN " + near(SEQ, se) + " ELSE " + of(SEQ, se, d - 1) + "]";
        case 2: return "[" + q + " EXCEPT !.c = IF @" + one(" \\in ", " \\notin ") + "{\"x\", \"z\"} THEN \"" + one("x", "y", "z") + "\" ELSE @, !.a = @ + 1, !.a = " + near(INT, at) + "]"; default: return "[" + q + " EXCEPT !.s[1] = IF Len(" + q + ".s) > 0 THEN " + of(INT, at, d - 1) + " ELSE 0]";
      } }
      switch (d <= 0 ? 0 : n(5)) { case 0: case 1: return "[a |-> " + of(INT, in, d - 1) + ", c |-> \"" + one("x", "y") + "\", b |-> " + of(INT, in, d - 1) + ", s |-> " + of(SEQ, in, d - 1) + "]"; case 2: return "[" + of(REC, in, d - 1) + " EXCEPT !.a = @ + " + of(INT, in, d - 1) + "]"; case 3: return "[" + of(REC, in, d - 1) + " EXCEPT !.s = Append(@, " + of(INT, in, d - 1) + "), !.b = " + of(INT, in, d - 1) + "]"; default: return "(IF " + of(BOOL, in, d - 1) + " THEN " + of(REC, in, d - 1) + " ELSE " + of(REC, in, d - 1) + ")"; }
      default: switch (d <= 0 ? n(2) : n(5)) { case 0: return "{1, 2}"; case 1: return "{}"; case 2: return "{" + of(INT, in, d - 1) + ", " + of(INT, in, d - 1) + "}"; case 3: return "(" + of(SET, in, d - 1) + one(" \\cup ", " \\cap ", " \\ ") + of(SET, in, d - 1) + ")"; default: return "{q \\in 0..3 : " + of(BOOL, with(in, "iq"), d - 1) + "}"; }
    }
  }
  private static List<String> with(List<String> l, String x) { List<String> m = new ArrayList<>(l); m.add(x); return m; }
  /** Something that fails, or has another kind than somebody expects. */
  private String wrong(char k, List<String> in, int d) { switch (n(5)) { case 0: return "(1 \\div " + of(INT, in, d) + ")"; case 1: return of(REC, in, d) + ".none"; case 2: return of(SEQ, in, d) + "[" + of(INT, in, d) + "]"; case 3: return "Head(" + of(SEQ, in, d) + ")"; default: return of(one("i", "b", "s", "r", "t").charAt(0), in, d); } }
  private String call(char k, List<String> in, int d) {
    List<String[]> l = new ArrayList<>(); for (String[] f : defs) if (f[0].charAt(0) == k) l.add(f); if (l.isEmpty()) return null; String[] f = l.get(n(l.size())); StringJoiner j = new StringJoiner(", ", f[1] + "(", ")"); for (char c : f[2].toCharArray()) j.add(of(c, in, n(4) == 0 ? d : 0)); return f[2].isEmpty() ? f[1] : j.toString();
  }
  /** A small body for these arguments. Some of them come twice, behind a condition, or not at all. */
  private void define(String name, boolean first) {
    String kinds = one("i", "i", "r", "s", "ii", "ri", "si", "rr", "bi", "iii", "rsi", ""); char to = one("i", "b", "i", "r", "s", "t", "b").charAt(0); List<String> in = new ArrayList<>(); StringJoiner p = new StringJoiner(", ", "(", ")"); String l = "uvw"; for (int i = 0; i < kinds.length(); i++) { in.add(kinds.charAt(i) + "" + l.charAt(i)); p.add("" + l.charAt(i)); }
    b.append(name).append(kinds.isEmpty() ? "" : p.toString()).append(" == ");
    if (large > 0 && n(100) < large) { int m = 1 + n(3); b.append("LET "); for (int i = 0; i < m; i++) { char k = one("i", "b", "r", "s", "i").charAt(0); b.append("k" + i + " == ").append(n(2) == 0 ? near(k, in) : of(k, in, 1 + n(2))).append(i < m - 1 ? "\n        " : " IN "); in.add(k + "k" + i); } }
    b.append(of(to, in, 1 + n(3))).append('\n'); defs.add(new String[] {"" + to, name, kinds});
  }
  private String spec(String m) {
    b.append("---- MODULE ").append(m).append(" ----\nEXTENDS Integers, Sequences, FiniteSets\nVARIABLES n, r, s, t\n"); int k = 3 + n(7); for (int i = 0; i < k; i++) define("F" + i, i == 0);
    if (n(3) == 0) b.append("RECURSIVE Down(_, _)\nDown(u, v) == IF u <= 0 THEN v ELSE Down(u - 1, ").append(of(INT, List.of("iu", "iv"), 1)).append(")\n"); if (b.indexOf("Down(u") > 0) defs.add(new String[] {"i", "Down", "ii"});
    List<String> v = List.of("in", "rr", "ss", "tt");
    b.append("Init == n = 0 /\\ r = [a |-> 1, c |-> \"x\", b |-> 2, s |-> <<3>>] /\\ s = <<1, 2>> /\\ t = {1}\n");
    b.append("Step == /\\ r' = ").append(of(REC, v, 3)).append("\n        /\\ s' = SubSeq(").append(of(SEQ, v, 3)).append(" \\o <<0, 0, 0>>, 1, 3)\n        /\\ t' = {x \\in 0..4 : ").append(of(BOOL, with(v, "ix"), 3)).append("}\n");
    b.append("Next == n < 7 /\\ n' = n + 1 /\\ ").append(n(3) == 0 ? "(\\E e \\in 0..1 : n >= e /\\ Step)" : "Step").append('\n');
    b.append("Inv == ").append(of(BOOL, v, 3)).append(" \\/ n < 3\nAlso == r.a < 1000 \\/ ").append(of(BOOL, v, 2)).append("\n====\n"); return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long first = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (long i = first; i < first + n; i++) { String m = (Integer.getInteger("chains", 0) > 0 ? "Ch" : Integer.getInteger("sets", 0) > 0 ? "Se" : Integer.getInteger("large", 0) > 0 ? "La" : "Sm") + i; Smalls s = new Smalls(i); Files.writeString(d.resolve(m + ".tla"), s.spec(m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\n" + (i % 3 == 0 ? "" : "INVARIANT Inv\n") + "INVARIANT Also\nCHECK_DEADLOCK FALSE\n"); }
  }
}
