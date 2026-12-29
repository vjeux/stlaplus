import java.nio.file.*;
import java.util.*;

/**
 * Packets DIR SEED COUNT: specifications in which somebody looks for a record in a set that a variable has, by its fields, as in models of protocols: `CHOOSE m \in msgs : m.to = p.from /\ m.n > p.n`, with \A, \E, filters, or one of these in the other. What it is compared with is a record of the present step, a member of
 * the state, or something with a kind that depends on the state. The compiler has a copy of such a condition for each member that can be there, or a loop if that gets long.
 *
 * Some conditions fail for one member, print, ask for a field that some records don't have, or compare two things that can't be compared; in front of the member that decides, at it, or behind it. Some sets are empty at times. For `Onoff.java`, with `-Dstla.compile.spread=N`: 0 for a loop wherever there can be one, and small numbers for
 * copies that are given up in the middle.
 */
public class Packets {
  static Random r; static int n(int k) { return r.nextInt(k); } static String one(String... l) { return l[n(l.length)]; }
  /** Fields of all records here, and what stands in them: numbers, or strings. Some records have one more, or one less. */
  static final String[] NUMBERS = {"n", "to", "from"}, WORDS = {"type", "who"}; static boolean mixed; static int names; static String name(String x) { return x + names++; }
  static String number(String m) { return one(m + "." + one(NUMBERS), m + "." + one(NUMBERS), "(" + m + "." + one(NUMBERS) + " + 1)", "v", "" + n(4)); }
  static String record(String x, String y) {
    List<String> f = new ArrayList<>(List.of("n |-> " + x, "to |-> " + y, "from |-> " + one(x, y, "v % 3"), "type |-> " + one("\"a\"", "\"b\"", "IF " + x + " > 1 THEN \"a\" ELSE \"c\""), "who |-> " + one("\"a\"", "\"b\"")));
    if (mixed && n(4) == 0) f.add("more |-> " + one("TRUE", "v")); if (mixed && n(6) == 0) f.remove(n(f.size())); Collections.shuffle(f, r); return "[" + String.join(", ", f) + "]";
  }
  /** A condition on the record `m`, with one or two others. */
  static String test(String m, List<String> o, int deep) {
    String p = o.isEmpty() ? "last" : one(o.toArray(new String[0])); List<String> l = new ArrayList<>(); int k = 1 + n(4);
    for (int i = 0; i < k; i++) switch (n(4) > 0 ? n(6) : 6 + n(deep > 0 ? 8 : 6)) {
      case 0: case 1: l.add(m + "." + one(NUMBERS) + one(" = ", " # ", " < ", " >= ") + number(p)); break;
      case 2: case 3: l.add(p + "." + one(NUMBERS) + " = " + m + "." + one(NUMBERS)); break;
      case 4: l.add(m + ".type = " + one("\"a\"", "\"b\"", p + ".type", p + ".who")); break;
      case 5: l.add(m + ".who # " + one("\"a\"", p + ".who")); break;
      case 6: l.add("(" + m + ".n = " + n(4) + " => " + one("PrintT(<<\"p\", " + m + ".to, v>>)", "12 \\div (" + m + ".to - " + n(4) + ") # 99", "Assert(" + m + ".to # " + n(4) + ", \"no\")", m + ".more = v") + ")"); break;
      case 7: l.add(n(4) > 0 ? m + ".n # v" : "odd " + one("= ", "# ") + one(m + ".type", m + ".n", "\"a\"")); break;
      case 8: l.add(m + " # " + p); break;
      case 9: l.add(m + ".to \\in " + one("s", "{" + p + ".n, 1}", "0.." + p + ".n")); break;
      case 10: l.add("w[" + one("1", "2", "1 + (" + m + ".n % 2)") + "]." + one(NUMBERS) + " = " + m + "." + one(NUMBERS)); break;
      case 11: l.add("(IF " + m + ".n > " + p + ".n THEN " + m + ".to # v ELSE " + p + ".to = " + n(3) + ")"); break;
      default: { List<String> in = new ArrayList<>(o); in.add(m); String x = name("x"); l.add("(" + one("\\A ", "\\E ") + x + " \\in " + one("msgs", "msgs \\ {" + m + "}", "{" + m + ", last}") + " : " + test(x, in, deep - 1) + ")"); }
    }
    String b = l.get(0); for (int i = 1; i < k; i++) b = "(" + b + one(" /\\ ", " /\\ ", " \\/ ") + l.get(i) + ")"; return "(" + b + ")";
  }
  /** A set with records in it. */
  static String set() { return one("msgs", "msgs", "msgs", "(msgs \\cup {last})", "(msgs \\ {last})", "{q \\in msgs : q.n # v % 3}").replace("q", name("q")); }
  static String value() {
    String m = name("m"), y = name("y"), t = test(m, List.of("last"), 1), s = set();
    switch (n(6)) {
      case 0: return "(IF \\E " + y + " \\in " + s + " : " + t.replace(m, y) + " THEN (CHOOSE " + m + " \\in " + s + " : " + t + ").to ELSE 0)";
      case 1: return "Cardinality({" + m + " \\in " + s + " : " + t + "})";
      case 2: return "(LET " + y + " == CHOOSE " + m + " \\in " + s + " \\cup {First} : " + t + (n(4) > 0 ? " \\/ " + m + " = First" : "") + " IN " + y + ".n + " + y + ".to)";
      case 3: return "(IF \\A " + m + " \\in " + s + " : " + t + " THEN 1 ELSE 2)";
      case 4: return "Cardinality({" + y + ".to : " + y + " \\in {" + m + " \\in " + s + " : " + t + "}})";
      default: return "(IF \\E " + m + " \\in " + s + " : " + t + " THEN 3 ELSE 4)";
    }
  }
  static void write(Path d, String name) throws Exception {
    names = 0; mixed = n(3) == 0; int most = 2 + n(3); boolean inv = n(2) == 0, fair = n(5) == 0; StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES v, a, msgs, last, odd, s, w, k\nvars == <<v, a, msgs, last, odd, s, w, k>>\n");
    s.append("First == " + record("0", "1") + "\nInit == v = 0 /\\ a = 0 /\\ msgs = " + one("{}", "{First}") + " /\\ last = First /\\ odd = " + one("\"a\"", "1") + " /\\ s = {1} /\\ w = <<First, First>> /\\ k = 0\n");
    s.append("Send == \\E x \\in 0.." + most + ", y \\in 0.." + (1 + n(2)) + " : LET mm == " + record("x", "y") + " IN " + (n(3) == 0 ? test("mm", List.of("last"), 0) : one("x # y", "TRUE", "mm \\notin msgs")) + " /\\ Cardinality(msgs) < 3 /\\ msgs' = msgs \\cup {mm} /\\ last' = mm /\\ v' = v /\\ a' = a /\\ w' = " + one("w", "<<mm, w[1]>>", "[w EXCEPT ![2] = mm]") + " /\\ s' = s /\\ odd' = odd /\\ k' = k + 1\n");
    s.append("Take == v < 3 /\\ msgs # {} /\\ " + (n(3) == 0 ? "\\E mt \\in msgs : " + test("mt", List.of("last"), 1) + " /\\ msgs' = msgs \\ {mt}" : "msgs' = {mt \\in msgs : " + test("mt", List.of("last"), 1) + "}") + " /\\ v' = v + 1 /\\ a' = " + value() + " /\\ last' = " + one("last", "w[1]", "First") + " /\\ w' = w /\\ s' = " + one("s", "s \\cup {v}", "{}") + " /\\ odd' = " + one("odd", "odd", "IF v = 1 THEN 1 ELSE \"b\"") + " /\\ k' = k + 1\n");
    s.append("Next == Send \\/ Take\nSpec == Init /\\ [][Next]_vars" + (fair ? " /\\ WF_vars(Take)" : "") + "\nInv == " + (n(3) == 0 ? value() + " < 50" : one("\\A ", "\\E ") + "mi \\in " + one("msgs", "msgs \\cup {last}") + " : " + test("mi", List.of("last"), 1) + " \\/ v < 3") + "\nLive == <>[](" + one("v < 4", "msgs = {} \\/ a # 9") + ")\nBound == Cardinality(msgs) < 3 /\\ k < " + (3 + n(3)) + "\n====\n");
    Files.writeString(d.resolve(name + ".tla"), s); Files.writeString(d.resolve(name + ".cfg"), "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\nCONSTRAINT Bound\n" + (inv ? "INVARIANT Inv\n" : "") + (fair ? "PROPERTY Live\n" : ""));
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]); for (int i = 0; i < count; i++) { r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L); write(d, "Pk" + seed + "_" + i); } System.out.println(count + " specifications in " + d); }
}
