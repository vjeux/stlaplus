import java.nio.file.*; import java.util.*;
/**
 * Random small specifications for the compiler: Gen DIR SEED COUNT [checks]. Each one has numbers, booleans, strings, model values, sets, sequences,
 * records and functions. With `checks`, most of them also have invariants, constraints, action constraints or a property of steps, which hold in
 * many states but not in all.
 */
public class Gen {
  static Random r; static List<String[]> names; static boolean wild;
  static String num() { int n = r.nextInt(6) - 1; return n < 0 ? "(-1)" : "" + n; }
  static String pick(String... a) { return a[r.nextInt(a.length)]; }
  // Types: n number, b boolean, s string, m model value, N set of numbers, S set of strings, M set of model values, q sequence of numbers, c record, f function on numbers, g function on model values, B set of bits
  static String TYPES = "nbsmNSMqcfg";
  static String name(char t) { List<String> l = new ArrayList<>(); for (String[] v : names) if (v[1].charAt(0) == t) l.add(v[0]); return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  static String bound(char t, String dom, java.util.function.Supplier<String> body, String form) { String v = "z" + names.size(); String d = dom; names.add(new String[] {v, "" + t}); String b = body.get(); names.remove(names.size() - 1); return form.replace("#v", v).replace("#d", d).replace("#b", b); }
  static String set(char t, int d) { return t == 'n' ? e('N', d) : t == 's' ? e('S', d) : e('M', d); }
  static String e(char t, int d) {
    if (r.nextInt(4) == 0 || d <= 0) { String v = name(t); if (v != null && r.nextInt(5) > 0) return v; }
    if (wild && r.nextInt(60) == 0) t = TYPES.charAt(r.nextInt(TYPES.length())); // now and then a value of another kind
    int k = r.nextInt(12), x = d - 1;
    if (d > 0 && r.nextInt(8) == 0) { char u = t; return "(IF " + e('b', x) + " THEN " + e(u, x) + " ELSE " + e(u, x) + ")"; }
    if (d > 0 && r.nextInt(16) == 0) { char u = t; return "(CASE " + e('b', x) + " -> " + e(u, x) + " [] " + e('b', x) + " -> " + e(u, x) + (r.nextInt(4) > 0 ? " [] OTHER -> " + e(u, x) : wild ? "" : " [] OTHER -> " + e(u, x)) + ")"; }
    if (d > 0 && r.nextInt(14) == 0) { String v = "l" + names.size(); char w = TYPES.charAt(r.nextInt(TYPES.length())), u = t; String a = e(w, x); names.add(new String[] {v, "" + w}); String b = e(u, x); names.remove(names.size() - 1); return "(LET " + v + " == " + a + " IN " + b + ")"; }
    if (d > 0 && "nsm".indexOf(t) >= 0 && r.nextInt(16) == 0) { String w = t == 'n' ? "1" : t == 's' ? "\"a\"" : "m1"; return wild ? bound(t, set(t, x), () -> e('b', x), "(CHOOSE #v \\in #d : #b)") : bound(t, set(t, x), () -> e('b', x), "(CHOOSE #v \\in (#d \\cup {" + w + "}) : (#v = " + w + " \\/ #b))"); }
    switch (t) {
      case 'n': if (d <= 0) return num(); switch (k) { case 0: case 1: return "(" + e('n', x) + pick(" + ", " - ", " * ") + e('n', x) + ")"; case 2: return "(" + e('n', x) + pick(" % ", " \\div ") + (!wild || r.nextInt(3) > 0 ? "" + (1 + r.nextInt(5)) : e('n', x)) + ")"; case 3: return "Cardinality(" + e(pick("N", "S", "M").charAt(0), x) + ")"; case 4: return "Len(" + e('q', x) + ")"; case 5: { String q = e('q', x), n = e('n', x); return wild ? q + "[" + n + "]" : "(LET q == " + q + " IN IF Len(q) = 0 THEN 0 ELSE q[1 + (" + n + " % Len(q))])"; } case 6: { String f = e('f', x), n = e('n', x); return wild ? f + "[" + n + "]" : f + "[" + n + " % 3]"; } case 7: return e('g', x) + "[" + e('m', x) + "]"; case 8: return e('c', x) + ".a"; case 9: { String q = e('q', x); return wild ? "Head(" + q + ")" : "Head(Append(" + q + ", 3))"; } case 10: return "(0 - " + e('n', x) + ")"; default: return num(); }
      case 'b': if (d <= 0) return pick("TRUE", "FALSE"); switch (k) { case 0: return "(" + e('n', x) + pick(" < ", " <= ", " > ", " >= ") + e('n', x) + ")"; case 1: { char u = TYPES.charAt(r.nextInt(TYPES.length())); return "(" + e(u, x) + pick(" = ", " # ") + e(u, x) + ")"; } case 2: { char u = "nsm".charAt(r.nextInt(3)); return "(" + e(u, x) + pick(" \\in ", " \\notin ") + set(u, x) + ")"; } case 3: { char u = "NSM".charAt(r.nextInt(3)); return "(" + e(u, x) + " \\subseteq " + e(u, x) + ")"; } case 4: case 5: return "(" + e('b', x) + pick(" /\\ ", " \\/ ", " => ", " <=> ") + e('b', x) + ")"; case 6: return "~" + e('b', x); case 7: { char u = "nsm".charAt(r.nextInt(3)); return bound(u, set(u, x), () -> e('b', x), pick("(\\E #v \\in #d : #b)", "(\\A #v \\in #d : #b)")); } case 8: return e('c', x) + ".b"; case 9: return "(" + e('q', x) + " = " + e('q', x) + ")"; case 10: return "(" + e('n', x) + " \\in " + e('n', x) + ".." + e('n', x) + ")"; default: return pick("TRUE", "FALSE"); }
      case 's': if (k < 2 && d > 0) return e('c', x) + ".s"; return pick("\"a\"", "\"b\"", "\"c\"");
      case 'm': return pick("m1", "m2", "m3");
      case 'N': if (d <= 0 || k < 2) return pick("{}", "{1}", "{0, 2}", "{1, 2, 3}", "0..3", "1..2"); if (k < 5) return "(" + e('N', x) + pick(" \\cup ", " \\cap ", " \\ ") + e('N', x) + ")"; if (k == 5) return "{" + e('n', x) + "}"; if (k == 6) return "{" + e('n', x) + ", " + e('n', x) + "}"; if (k == 7) return bound('n', e('N', x), () -> e('b', x), "{#v \\in #d : #b}"); if (k == 8) { char u = "nsm".charAt(r.nextInt(3)); return bound(u, set(u, x), () -> e('n', x), "{#b : #v \\in #d}"); } if (k == 9) return "DOMAIN " + e(pick("q", "f").charAt(0), x); return "(" + e('n', x) + ".." + e('n', x) + ")";
      case 'S': if (d <= 0 || k < 3) return pick("{}", "{\"a\"}", "{\"a\", \"b\", \"c\"}"); if (k < 7) return "(" + e('S', x) + pick(" \\cup ", " \\cap ", " \\ ") + e('S', x) + ")"; if (k == 7) return "{" + e('s', x) + "}"; if (k == 8) return "DOMAIN " + e('c', x); return bound('s', e('S', x), () -> e('b', x), "{#v \\in #d : #b}");
      case 'M': if (d <= 0 || k < 3) return pick("{}", "{m1}", "P", "{m1, m3}"); if (k < 7) return "(" + e('M', x) + pick(" \\cup ", " \\cap ", " \\ ") + e('M', x) + ")"; if (k == 7) return "{" + e('m', x) + "}"; if (k == 8) return "DOMAIN " + e('g', x); return bound('m', e('M', x), () -> e('b', x), "{#v \\in #d : #b}");
      case 'q': if (d <= 0 || k < 3) return pick("<<>>", "<<1>>", "<<2, 1>>", "<<0, 1, 2>>"); if (k == 3 || k == 4) return "Append(" + e('q', x) + ", " + e('n', x) + ")"; if (k == 5) { String q = e('q', x); return wild ? "Tail(" + q + ")" : "(IF Len(" + q + ") > 1 THEN Tail(" + q + ") ELSE <<0>>)"; } if (k == 6) return "(" + e('q', x) + " \\o " + e('q', x) + ")"; if (k == 7) { String q = e('q', x); return wild ? "SubSeq(" + q + ", " + e('n', x) + ", " + e('n', x) + ")" : "SubSeq(" + q + ", 1, Len(" + q + ") \\div 2)"; } if (k == 8) return "[" + e('q', x) + " EXCEPT ![" + e('n', x) + "] = " + pick("@", "@ + 1", e('n', x)) + "]"; if (k == 9) return "<<" + e('n', x) + ", " + e('n', x) + ">>"; return "<<" + e('n', x) + ">>";
      case 'c': if (d <= 0) return "[a |-> 1, b |-> TRUE, s |-> \"a\"]"; if (k < 6) return "[" + e('c', x) + " EXCEPT !." + pick("a = " + pick("@", "@ + 1", e('n', x)), "b = " + pick("~@", e('b', x)), "s = " + e('s', x), "a = " + e('n', x) + ", !.b = " + e('b', x)) + "]"; return pick("[a |-> " + e('n', x) + ", b |-> " + e('b', x) + ", s |-> " + e('s', x) + "]", "[s |-> " + e('s', x) + ", a |-> " + e('n', x) + ", b |-> " + e('b', x) + "]");
      case 'f': if (d <= 0) return "[i \\in 0..2 |-> i]"; if (k < 6) return "[" + e('f', x) + " EXCEPT ![" + e('n', x) + "] = " + pick("@", "@ + 1", e('n', x)) + (r.nextInt(3) == 0 ? ", ![" + e('n', x) + "] = @ - 1" : "") + "]"; if (wild && k == 6) return bound('n', e('N', x), () -> e('n', x), "[#v \\in #d |-> #b]"); return bound('n', "0..2", () -> e('n', x), "[#v \\in #d |-> #b]");
      default: if (d <= 0) return "[p \\in P |-> 0]"; if (k < 6) return "[" + e('g', x) + " EXCEPT ![" + e('m', x) + "] = " + pick("@", "@ + 1", e('n', x)) + "]"; return bound('m', "P", () -> e('n', x), "[#v \\in #d |-> #b]");
    }
  }
  static String action(List<String[]> vars, int d) {
    int k = r.nextInt(10);
    if (d > 0 && k == 0) return "(" + action(vars, d - 1) + " \\/ " + action(vars, d - 1) + ")";
    if (d > 0 && k == 1) return "(IF " + e('b', 2) + " THEN " + action(vars, d - 1) + " ELSE " + action(vars, d - 1) + ")";
    if (d > 0 && k < 5) { char u = "nsm".charAt(r.nextInt(3)); return bound(u, set(u, 1), () -> action(vars, d - 1), "(\\E #v \\in #d : #b)"); }
    StringBuilder b = new StringBuilder("("); List<String> parts = new ArrayList<>(); if (r.nextInt(2) == 0) parts.add(e('b', 2));
    List<String[]> done = new ArrayList<>();
    for (String[] v : vars) { char t = v[1].charAt(0); int q = r.nextInt(8); if (q == 0 && "nsm".indexOf(t) >= 0) parts.add(v[0] + "' \\in " + set(t, 2)); else if (q == 1) parts.add("UNCHANGED " + v[0]); else if (q == 2 && !done.isEmpty() && done.get(done.size() - 1)[1].charAt(0) == t) parts.add(v[0] + "' = " + done.get(done.size() - 1)[0] + "'"); else parts.add(v[0] + "' = " + (r.nextInt(3) == 0 ? v[0] : t == 'n' && !wild ? "(" + e(t, 3) + ") % 7" : e(t, 3))); done.add(v); if (r.nextInt(9) == 0) parts.add(e('b', 2)); }
    if (wild && r.nextInt(12) == 0) parts.remove(r.nextInt(parts.size()));
    for (int i = 0; i < parts.size(); i++) b.append(i > 0 ? " /\\ " : "").append(parts.get(i));
    return b.append(")").toString();
  }
  /** True more often than not. */
  static String often(int d) { int n = 1 + r.nextInt(4); StringBuilder b = new StringBuilder("("); for (int i = 0; i < n; i++) b.append(i > 0 ? " \\/ " : "").append(e('b', d)); return b.append(")").toString(); }
  /** What a variable mostly is. */
  static String type(String v, char t) {
    switch (t) {
      case 'n': return v + " \\in " + pick("-1..6", "0..6", "-20..20", "Nat", "Int");
      case 'b': return v + " \\in BOOLEAN";
      case 's': return v + " \\in {\"a\", \"b\", \"c\"}";
      case 'm': return v + " \\in " + pick("P", "{m1, m2}");
      case 'N': return pick(v + " \\subseteq " + pick("0..3", "-9..9", "Int"), v + " \\in SUBSET (0..6)", "Cardinality(" + v + ") < 4");
      case 'S': return v + " \\in SUBSET {\"a\", \"b\", \"c\"}";
      case 'M': return v + pick(" \\subseteq P", " \\in SUBSET P", " # P");
      case 'q': return pick(v + " \\in Seq(" + pick("Int", "Nat", "0..3", "-1..6") + ")", "Len(" + v + ") < " + (2 + r.nextInt(5)), "\\A i \\in DOMAIN " + v + " : " + v + "[i] < " + (3 + r.nextInt(5)));
      case 'c': return v + " \\in [a : " + pick("Int", "-1..6") + ", b : BOOLEAN, s : {\"a\", \"b\", \"c\"}]";
      case 'f': return v + " \\in [0..2 -> " + pick("Int", "-3..9", "0..4") + "]";
      default: return v + " \\in [P -> " + pick("Int", "-3..9", "0..4") + "]";
    }
  }
  /** Definitions for the module, and lines for the configuration. */
  static void checks(List<String[]> vars, StringBuilder s, StringBuilder c) {
    StringBuilder t = new StringBuilder("T == TRUE"), l = new StringBuilder("L == TRUE"), all = new StringBuilder();
    for (String[] v : vars) { char k = v[1].charAt(0); t.append(" /\\ (").append(type(v[0], k)).append(")"); if (k == 'n') l.append(" /\\ " + v[0] + " < 9"); if (k == 'q') l.append(" /\\ Len(" + v[0] + ") < " + (3 + r.nextInt(3))); if (k == 'c') l.append(" /\\ " + v[0] + ".a < 9"); all.append(all.length() > 0 ? ", " : "").append(v[0]); }
    s.append(t).append("\n").append(l).append("\nJ0 == " + often(3) + "\nJ1 == " + often(2) + "\nC0 == " + often(2) + "\n");
    for (String[] v : vars) names.add(new String[] {v[0] + "'", v[1]});
    s.append("D0 == " + often(2) + "\nQ0 == [][" + often(2) + "]_<<" + all + ">>\n");
    int k = r.nextInt(64); if ((k & 1) != 0) c.append("INVARIANT J0\n"); if ((k & 6) == 6) c.append("INVARIANT J1\n"); if ((k & 8) != 0) c.append("INVARIANT T\n"); if ((k & 16) != 0) c.append("CONSTRAINT L\n"); if ((k & 32) != 0) c.append("CONSTRAINT C0\n");
    k = r.nextInt(16); if ((k & 3) == 3) c.append("ACTION_CONSTRAINT D0\n"); if ((k & 12) == 12) c.append("PROPERTY Q0\n"); if (r.nextInt(12) == 0) c.append("CONSTRAINT Bound\n");
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) { r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L); wild = i % 4 == 0; names = new ArrayList<>(); List<String[]> vars = new ArrayList<>(); int m = 1 + r.nextInt(4); for (int j = 0; j < m; j++) vars.add(new String[] {"v" + j, "" + TYPES.charAt(r.nextInt(TYPES.length()))}); String name = "R" + i; StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS m1, m2, m3\nP == {m1, m2, m3}\nVARIABLES "); for (int j = 0; j < m; j++) s.append(j > 0 ? ", " : "").append("v" + j); s.append("\nInit == "); for (String[] v : vars) s.append("/\\ ").append(v[0]).append(" = ").append(e(v[1].charAt(0), 0)).append(" "); s.append("\n"); names.addAll(vars); int k = 1 + r.nextInt(3); StringBuilder nx = new StringBuilder("Next == "); for (int j = 0; j < k; j++) { s.append("A" + j + " == " + action(vars, 2) + "\n"); nx.append(j > 0 ? " \\/ " : "").append("A" + j); } for (int j = 0; j < 2; j++) s.append("I" + j + " == " + e('b', 3) + "\n"); s.append(nx).append("\nBound == TLCGet(\"level\") < 6\n"); StringBuilder c = new StringBuilder(); if (a.length > 3) checks(vars, s, c); s.append("====\n"); Files.writeString(d.resolve(name + ".tla"), s); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCONSTANTS m1 = m1 m2 = m2 m3 = m3\n" + c); } } }
