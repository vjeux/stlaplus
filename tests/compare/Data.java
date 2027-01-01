import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * Writes modules full of plain data, each with a configuration: tuples, sets and records with numbers, strings, TRUE, FALSE and more of these in them, as `tla2sany.parser.Plain` takes them in one go, and next to them what it must not take: other kinds of numbers and strings, names, operators, comments, tabs and line breaks inside, a field twice, a bracket or a comma too few.
 * Every module prints values, compares them, sorts them, goes through them, and has them in its states.
 *
 *   java Data.java DIR HOW-MANY [FIRST [typed]]
 *
 * `typed`: all values that meet are of one kind, there is nothing else, and no error. So the search goes through many states, and code is made for them.
 * For `Semantic.java`, `Trees.java` and the like, and as models: TLC and the port have to print the same.
 */
public class Data {
  static Random r;
  static boolean odd;

  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }
  static String gap() { return n(4) == 0 ? "  ".substring(n(3)) : ""; }

  static String number() { return n(6) == 0 ? "" + n(1000000000) : n(8) == 0 ? "00" + n(10) : "" + n(12); }
  static String string() { return "\"" + one("a", "b", "c", "", "ab", "A", "TRUE", "1", "a b", "<<1>>", "{", "]", "|->", ",", "x", "é", "->", "(*", "\\\\*".substring(0, n(20) == 0 ? 2 : 0)) + "\""; }
  static String field() { return one("a", "b", "c", "x", "Aa", "a1", "f_", "_g", "zeta", "Def", "b2", "u") + (n(40) == 0 ? "9" : ""); }

  /** Something that isn't plain, or isn't even right. */
  static String strange() {
    return one("\\b101", "\\hFF", "\\o17", "2147483648", "1234567890", "99999999999", "1.5", "-1", "\"a\\\"b\"", "\"a\\\\b\"", "\"a\\nb\"", "\"a\tb\"", "x", "One", "1 + 1", "1..3", "(1)", "{} \\cup {1}", "~TRUE", "TRUE /\\ FALSE", "<<1, 2>>_x", "[a |-> 1]_x", "<<1, 2, 3>>_x", "[a |-> 1, b |-> 2]_x", "<<x = 1, <<1, 2, 3>>>>_x", "[a |-> 1, b |-> <<1, 2, 3>>]_x", "{<<1, 2, 3>>_x, 1, 2}", "BOOLEAN", "Def", "[A |-> 1, B |-> 2]", "[WF_a |-> 1, SF_ |-> 2]", "[WF_a |-> 1, b |-> 2]", "[b |-> 1, SF_x |-> 2]", "[WFa |-> 1, SFb |-> 2]",
      "[IN |-> 1, THEN |-> 2]", "[a |-> 1, b |-> 2, a |-> 3]", "[a : {1, 2}]", "[a \\in {1, 2} |-> 3]", "[a |-> 1, b |-> [c |-> 1, c |-> 2]]", "{<<1, 2>> \\in {}, TRUE}", "{<<1, 2, 3>> \\in {}}", "{<<1, 2, 3>> \\in {<<1, 2, 3>>}, FALSE}", "[<<1, 2, 3>> \\in {<<1, 2, 3>>} |-> 1]", "{[a |-> 1, b |-> 2] \\in {}}", "{{1, 2, 3} \\in {}}", "{<<1, 2>> \\in {<<1, 2>>}}", "{e \\in {1, 2, 3} : TRUE}", "{<<1, e>> : e \\in {1, 2, 3}}", "1a", "T", "TRUEx", "FALSE1", "@", "<<1, 2>>[1]", "[a |-> 5, b |-> 6].b", "\"a\" \\o \"b\"",
      "<<\n1, 2, 3>>", "<<1,\t2, 3>>", "<<1, (* c *) 2, 3>>", "{1, 2, \\* c\n 3}", "<<1, , 2, 3>>", "<<1, 2, 3", "{1, 2, 3]", "[a |-> 1, b |-> ]", "[a -> 1]", "{1 2 3 4}", "\"open", "<1, 2, 3>", "[a|->1,b|->2]", "<<1,2,3>>'", "ENABLED <<1, 2, 3>>", "[{1, 2, 3} -> {1, 2}]", "{1, 2, 3} \\X {1, 2, 3}", "SUBSET {1, 2, 3}", "<<é, 1, 2>>", "{1, 2, 3}!1", "<<<<1>>, <<2>>>>", "{{}, {{}}, {{{}}}}");
  }

  static String value(int deep) {
    if (odd && n(12) == 0) return strange();
    int k = n(deep > 3 ? 5 : 11);
    if (k < 2) return number();
    if (k < 4) return string();
    if (k < 5) return one("TRUE", "FALSE");
    int m = one("0", "1", "2", "2", "3", "3", "4", "5", "8").charAt(0) - '0';
    // Mostly all members are of one kind: else sets can't be sorted.
    int kind = n(5) == 0 ? -1 : n(4);
    StringBuilder b = new StringBuilder();
    char c = k < 7 ? '<' : k < 9 ? '{' : '[';
    if (c == '[' && m == 0) m = 1;
    b.append(c == '<' ? "<<" : "" + c);
    int first = n(12);
    for (int i = 0; i < m; i++) {
      if (i > 0) b.append(gap()).append(',').append(n(3) == 0 ? "" : " ");
      b.append(gap());
      if (c == '[') b.append(m > 12 || n(60) == 0 ? field() : new String[] {"a", "b", "c", "x", "Aa", "a1", "f_", "_g", "zeta", "Def", "b2", "u"}[(first + i * 5) % 12]).append(gap()).append(n(4) == 0 ? "" : " ").append("|->").append(n(4) == 0 ? "" : " ").append(gap());
      b.append(kind == 0 ? number() : kind == 1 ? string() : kind == 2 && c == '{' ? "<<" + number() + ", " + string() + ">>" : value(deep + 1));
    }
    return b.append(gap()).append(c == '<' ? ">>" : c == '{' ? "}" : "]").toString();
  }
  /** One with some more in it. */
  static String piece() { String v = value(0); for (int i = 0; i < 20 && v.length() < 9; i++) v = value(0); return v; }

  /** What somebody does with it. */
  static String use(String p) {
    String q = n(3) == 0 ? piece() : p;
    return one("%s", "%s", "<<%s, x>>", "%s = %q", "%s # %q", "%s \\in {%q}", "1 \\in %s", "\"a\" \\in %s", "Len(%s)", "Cardinality(%s)", "%s[1]", "%s.a", "%s[\"a\"]", "DOMAIN %s", "%s \\cup %q", "%s \\ {1}", "%s \\subseteq %q", "{<<e, 1>> : e \\in %s}", "{e \\in %s : e = 1}", "\\E e \\in %s : e = 2", "\\A e \\in %s : e # 2", "CHOOSE e \\in %s : TRUE",
      "[%s EXCEPT ![1] = 7]", "[%s EXCEPT !.a = %q]", "[e \\in %s |-> 1]", "Append(%s, %q)", "%s \\o %q", "SubSeq(%s, 1, 2)", "Head(%s)", "Tail(%s)", "ToString(%s)", "UNION {%s, %q}", "SUBSET %s", "IF %s = %q THEN 1 ELSE 2", "LET y == %s IN <<y, y>>", "LET F(y) == <<y, %q>> IN F(%s)", "CASE %s = %q -> 1 [] OTHER -> %q", "[a |-> %s, b |-> x]", "Op(%s)", "Op(Op(%s))", "%s <=> TRUE", "IF %s THEN 1 ELSE 2", "%s + 1", "TLCEval(%s)", "%s @@ %q", "Print(%s, 1)", "Assert(FALSE, %s)")
      .replace("%s", p).replace("%q", q);
  }

  // ---------------------------------------------------------------- with kinds

  /** 0 number, 1 string, 2 TRUE or FALSE, 3 sequence, 4 tuple, 5 set, 6 record. */
  record Kind(int k, Kind[] of, String[] names) { }
  static Kind kind(int deep) {
    int k = n(deep > 2 ? 3 : 7);
    if (k < 3) return new Kind(k, null, null);
    Kind[] l = new Kind[k == 3 || k == 5 ? 1 : 1 + n(3)];
    String[] f = new String[l.length];
    int first = n(12);
    for (int i = 0; i < l.length; i++) { l[i] = kind(deep + 1); f[i] = new String[] {"a", "b", "c", "x1", "Aa", "a1", "f_", "_g", "zeta", "T0f", "b2", "u"}[(first + i * 5) % 12]; }
    return new Kind(k, l, f);
  }
  static String of(Kind k) {
    switch (k.k) {
      case 0: return "" + n(7);
      case 1: return "\"" + one("a", "b", "c", "dd", "", "A") + "\"";
      case 2: return one("TRUE", "FALSE");
      default:
    }
    int m = k.k == 3 || k.k == 5 ? n(5) : k.of.length;
    StringBuilder b = new StringBuilder(k.k < 5 ? "<<" : k.k == 5 ? "{" : "[");
    // Records can have their fields in any order.
    int turn = k.k == 6 ? n(m) : 0;
    for (int i = 0; i < m; i++) { int j = k.k == 6 ? (i + turn) % m : k.k == 4 ? i : 0; b.append(i > 0 ? "," + gap() : gap()); if (k.k == 6) b.append(k.names[j]).append(gap()).append("|->").append(gap()); b.append(of(k.of[j])); }
    return b.append(gap()).append(k.k < 5 ? ">>" : k.k == 5 ? "}" : "]").toString();
  }
  static String many(Kind k, int m, String open, String close) { StringBuilder b = new StringBuilder(open); for (int i = 0; i < m; i++) b.append(i > 0 ? ", " : "").append(of(k)); return b.append(close).toString(); }

  static void typed(StringBuilder b, StringBuilder c) {
    Kind k = kind(0), h = kind(0);
    while (k.k < 3) k = kind(0);
    int m = 2 + n(9);
    b.append("T0 == ").append(many(k, m, "<<", ">>")).append("\nS0 == ").append(many(k, 1 + n(6), "{", "}")).append("\nT1 == ").append(many(h, m, "<<", ">>")).append("\nS1 == ").append(many(h, 2 + n(4), "{", "}")).append("\nW == ").append(of(k)).append('\n');
    if (n(2) == 0) b.append("At(y) == ").append(many(k, m, "<<", ">>")).append("[y]\n"); else b.append("At(y) == T0[y]\n");
    b.append("VARIABLES i, x, y, z\nInit == i = 1 /\\ x ").append(n(2) == 0 ? "= " + of(k) : "\\in S0").append(" /\\ y = ").append(of(h)).append(" /\\ z = {}\n");
    String[] parts = {
      "/\\ i < " + m + " /\\ i' = i + 1 /\\ x' = T0[i'] /\\ y' = T1[i] /\\ z' = z", "/\\ x' \\in S0 /\\ y' = y /\\ i' = i /\\ z' = z", "/\\ x = " + of(k) + " /\\ x' = " + of(k) + " /\\ UNCHANGED <<i, y, z>>",
      "/\\ x' = " + of(k) + " /\\ y' = " + of(h) + " /\\ i' = i /\\ z' = z", "/\\ x \\in " + many(k, 3, "{", "}") + " /\\ x' = At(i) /\\ UNCHANGED <<i, y, z>>", "/\\ \\E e \\in S1 : y' = e /\\ e # y\n     /\\ UNCHANGED <<i, x, z>>",
      "/\\ Cardinality(z) < 3 /\\ z' = z \\cup {" + of(h) + "} /\\ UNCHANGED <<i, x, y>>", "/\\ z' = {e \\in S1 : e # y} /\\ UNCHANGED <<i, x, y>>", "/\\ x # W /\\ x' = W /\\ UNCHANGED <<i, y, z>>", "/\\ IF x = " + of(k) + " THEN x' = " + of(k) + " ELSE x' = x\n     /\\ y' \\in " + many(h, 2, "{", "}") + " /\\ i' = i /\\ z' = z",
      k.k == 6 ? "/\\ x' = [x EXCEPT !." + k.names[0] + " = " + of(k.of[0]) + "] /\\ UNCHANGED <<i, y, z>>" : k.k == 5 ? "/\\ x' = x \\cup {" + of(k.of[0]) + "} /\\ UNCHANGED <<i, y, z>>" : k.k == 3 ? "/\\ Len(x) < 4 /\\ x' = Append(x, " + of(k.of[0]) + ") /\\ UNCHANGED <<i, y, z>>" : "/\\ x' = [x EXCEPT ![1] = " + of(k.of[0]) + "] /\\ UNCHANGED <<i, y, z>>"};
    int p = 2 + n(5);
    b.append("Next ==\n");
    for (int j = 0; j < p; j++) b.append("  \\/ ").append(parts[n(parts.length)]).append('\n');
    b.append("Inv == ").append(one("x # " + of(k), "x \\notin " + many(k, 2, "{", "}") + " \\/ i > 1", "y \\in S1 \\/ y = T1[1] \\/ i # 3", "<<x, i>> # <<" + of(k) + ", 2>>", "TRUE", "T0[i] = At(i) \\/ x # W", "Cardinality(z) < 3", "\\A e \\in z : e # " + of(h))).append("\nSmall == TLCGet(\"level\") < 6\n====\n");
    c.append("INIT Init\nNEXT Next\n").append(n(5) > 0 ? "INVARIANT Inv\n" : "").append("CONSTRAINT Small\nCHECK_DEADLOCK FALSE\n");
  }

  public static void main(String[] args) throws Exception {
    Path dir = Path.of(args[0]);
    Files.createDirectories(dir);
    int first = args.length > 2 ? Integer.parseInt(args[2]) : 0;
    for (int i = first; i < first + Integer.parseInt(args[1]); i++) {
      r = new Random(i * 7919L + 3);
      odd = i % 3 == 0;
      if (args.length > 3) {
        StringBuilder t = new StringBuilder("---- MODULE Pt" + i + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\n"), c = new StringBuilder();
        typed(t, c);
        Files.writeString(dir.resolve("Pt" + i + ".tla"), t);
        Files.writeString(dir.resolve("Pt" + i + ".cfg"), c);
        continue;
      }
      String name = "Pd" + i;
      StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANT K\nVARIABLE x\n");
      // Names that are fields, too: the Linter has something to say about these.
      if (n(3) > 0) b.append(one("a", "b", "zeta", "Aa")).append(" == ").append(n(2) == 0 ? "1" : piece()).append('\n');
      b.append("Def == ").append(piece()).append("\nOne == 1\nOp(y) == <<y, ").append(piece()).append(">>\n");
      if (n(4) == 0) b.append("(* a comment in front *) ").append("C0 == (* and here *) ").append(piece()).append(" \\* and behind\n");
      if (n(4) == 0) b.append("C1 ==\n  /\\ ").append(piece()).append(" = ").append(piece()).append("\n  /\\ ").append(piece()).append(" # Def\n");
      if (n(4) == 0) b.append("C2 == LET l == ").append(piece()).append(" m == ").append(piece()).append(" IN {l, m}\n");
      if (n(5) == 0) b.append("G[y \\in ").append(piece()).append("] == ").append(piece()).append('\n');
      int k = 1 + n(3);
      for (int j = 0; j < k; j++) b.append(n(3) == 0 ? "D" + j + " == " + use(piece()) + "\nASSUME PrintT(D" + j + ")\n" : "ASSUME PrintT(" + use(piece()) + ")\n");
      String s = piece();
      b.append("Init == ").append(n(2) == 0 ? "x = " + s : "x \\in {" + s + ", " + piece() + ", " + piece() + "}").append('\n');
      b.append("Next == ").append(one("x' = x", "x' = " + piece(), "x = " + s + " /\\ x' = " + use(s), "x' \\in {x, " + piece() + "}", "\\E e \\in {1, 2, 3} : x' = <<e, " + piece() + ">>")).append('\n');
      b.append("Inv == ").append(one("TRUE", "x # " + s, "x # " + piece(), "K = K", "x \\in {" + s + ", " + piece() + "}")).append("\nSmall == TLCGet(\"level\") < 4\n====\n");
      Files.writeString(dir.resolve(name + ".tla"), b);
      Files.writeString(dir.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCONSTRAINT Small\nCHECK_DEADLOCK FALSE\nCONSTANT K = " + one("1", "{1, 2, 3}", "\"a\"", "{\"b\", \"a\"}", "TRUE", "k") + "\n");
    }
  }
}
