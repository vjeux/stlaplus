import java.nio.file.*; import java.util.*;
/**
 * Edges DIR SEED COUNT [OPERATOR [LEFT [RIGHT]]]: numbers at the edges of what TLC can count, -2147483648 and 2147483647, and at those that matter for the compiler (bytes, 16 bits, 0, powers of 2), in each operator that takes numbers. TLC ends with an error where a result doesn't fit; the code works with 64 bits and knows ranges, so it has to end
 * at exactly the same ones, and where a range says that nothing can go wrong it must be right.
 *
 * Each model has one operator and one pair of numbers, which come when there has been code for a while for other pairs. COUNT models for each, others with each SEED: where the numbers come from and who asks. DIR/list.txt: `operator`, `left`, `right`, `from`, `place`, `before` (which numbers the states have had until then).
 *
 *   java tests/spec/Edges.java /tmp/edges 1 1 && java tests/spec/Moments.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/edges begin middle usual off
 */
public class Edges {
  /** L and R are the two numbers. */
  static final String[][] OPERATORS = {{"plus", "L + R"}, {"minus", "L - R"}, {"times", "L * R"}, {"div", "L \\div R"}, {"mod", "L % R"}, {"power", "L ^ R"}, {"neg", "-L"}, {"negneg", "-(-L)"}, {"plusplus", "L + R + 1"}, {"minusplus", "L - R + R"}, {"plusminus", "(L + R) - R"}, {"timesplus", "L * R + L"}, {"divtimes", "(L \\div R) * R"}, {"divmod", "(L \\div R) * R + L % R"}, {"double", "2 * L"}, {"half", "L \\div 2"}, {"even", "L % 2"}, {"square", "L * L"}, {"next", "L + 1"}, {"previous", "L - 1"}, {"abs", "IF L < 0 THEN -L ELSE L"}, {"max", "IF L > R THEN L ELSE R"},
    {"less", "L < R"}, {"atmost", "L <= R"}, {"more", "L > R"}, {"atleast", "L >= R"}, {"equal", "L = R"}, {"lessnext", "L < R + 1"}, {"between", "L - R < 10"}, {"in", "L \\in R..2147483647"}, {"inleft", "L \\in -5..R"}, {"range", "(L..R) = {}"}, {"rangecard", "Cardinality(L..(L + 2))"}, {"rangeequal", "(L..R) = (L..L)"}, {"rangein", "5 \\in L..R"}, {"rangesub", "(L..L) \\subseteq (L..R)"}, {"nat", "L \\in Nat"}, {"int", "L - R \\in Int"}, {"set", "{L, R}"}, {"setmin", "CHOOSE z \\in {L, R} : \\A w \\in {L, R} : z <= w"}, {"function", "[z \\in {L, R} |-> z][L]"}, {"sequence", "<<4, 5, 6>>[L]"}, {"subseq", "SubSeq(<<4, 5, 6>>, L, R)"}, {"text", "ToString(L)"}, {"exists", "\\E z \\in 0..3 : z + L = R"}, {"all", "\\A z \\in 1..3 : L + z > R"}, {"filter", "{z \\in 0..3 : z * L = R}"}, {"map", "{z + L : z \\in {0, 1}}"}, {"sum", "FoldSet(LAMBDA c, d : c + d, L, {1, R})"}, {"and", "L & R"}, {"or", "L | R"}, {"xor", "L ^^ R"}, {"shift", "shiftR(L, R)"}, {"case", "CASE L > 0 -> L - 1 [] L < 0 -> L + 1 [] OTHER -> R"}};
  static final String[] NUMBERS = {"(-2147483647 - 1)", "(-2147483647)", "(-1073741824)", "(-65536)", "(-46341)", "(-32769)", "(-256)", "(-129)", "(-3)", "(-1)", "0", "1", "2", "3", "31", "32", "127", "256", "46340", "46341", "65535", "1073741823", "1073741824", "2147483646", "2147483647"};
  static final String[] FROMS = {"variable", "field", "element", "argument", "bound", "let", "literal", "next", "function", "chosen", "constant"}, PLACES = {"step", "invariant", "guard", "constraint", "implied"}, BEFORES = {"bytes", "small", "wide", "negative", "same"};

  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int seed = Integer.parseInt(a[1]), count = Integer.parseInt(a[2]), n = 0; StringBuilder list = new StringBuilder();
    for (int o = 0; o < OPERATORS.length; o++) for (int i = 0; i < NUMBERS.length; i++) for (int j = 0; j < NUMBERS.length; j++) {
      if (!OPERATORS[o][1].contains("R") && j > 0 || a.length > 3 && !OPERATORS[o][0].matches(a[3]) || a.length > 4 && !NUMBERS[i].matches(a[4]) || a.length > 5 && !NUMBERS[j].matches(a[5])) continue;
      for (int c = 0; c < count; c++) {
        int q = seed * count + c; Random r = new Random(q * 1000003L + o * 7919L + i * 131L + j * 31L); r.nextInt(); String from = FROMS[r.nextInt(FROMS.length)], right = FROMS[r.nextInt(FROMS.length)], place = PLACES[r.nextInt(PLACES.length)], before = BEFORES[r.nextInt(BEFORES.length)], name = "Ed" + seed + "x" + n++; boolean step = place.equals("step") || place.equals("guard") || place.equals("implied"); if (!step) { if (from.equals("next")) from = "variable"; if (right.equals("next")) right = "variable"; }
        Files.writeString(d.resolve(name + ".tla"), module(name, OPERATORS[o][1], NUMBERS[i], NUMBERS[j], from, right, place, before)); Files.writeString(d.resolve(name + ".cfg"), "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\n" + switch (place) { case "invariant" -> "INVARIANT Ok\n"; case "constraint" -> "CONSTRAINT Ok\n"; case "implied" -> "PROPERTY Implied\n"; default -> ""; });
        list.append(name + " operator=" + OPERATORS[o][0] + " left=" + NUMBERS[i].replace(" ", "") + " right=" + NUMBERS[j].replace(" ", "") + " from=" + from + " other=" + right + " place=" + place + " before=" + before + "\n");
      }
    }
    Files.writeString(d.resolve("list.txt"), list.toString()); System.out.println(n + " models, " + OPERATORS.length + " operators, " + NUMBERS.length + " numbers");
  }
  /** Numbers that the operators can take until the two come: none of them goes beyond the edge in any operator. */
  private static String before(String s, boolean left) { return switch (s) { case "small" -> left ? "(x % 3) + 1" : "(x % 2) + 1"; case "wide" -> left ? "1000 + (x % 9)" : "(x % 2) + 1"; case "negative" -> left ? "(x % 3) - 3" : "(x % 2) + 1"; case "same" -> left ? "2" : "1"; default -> left ? "x % 200" : "(x % 2) + 1"; }; }
  private static String take(String from, String v) { return switch (from) { case "field" -> "r." + v; case "element" -> "q[" + (v.equals("a") ? 1 : 2) + "]"; case "argument" -> "p" + v; case "bound" -> "e" + v; case "let" -> "t" + v; case "next" -> v + "'"; case "function" -> "f[\"" + v + "\"]"; case "chosen" -> "(CHOOSE y \\in {" + v + "} : TRUE)"; case "constant", "literal" -> "@" + v; default -> v; }; }
  private static String module(String name, String op, String left, String right, String from, String other, String place, String before) {
    // A number that stands in the text can't be another one before, so the whole expression only counts when it's time.
    String l = take(from, "a"), r = take(other, "b"), e = op.replaceAll("\\bL\\b", "\u0001").replaceAll("\\bR\\b", "\u0002"); boolean fixed = l.startsWith("@") || r.startsWith("@");
    l = l.equals("@a") ? from.equals("constant") ? "KA" : left : l; r = r.equals("@b") ? other.equals("constant") ? "KB" : right : r; e = e.replace("\u0001", l).replace("\u0002", r);
    StringBuilder s = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, FiniteSetsExt, Bitwise\nVARIABLES x, a, b, r, q, f, out\nKA == " + left + "\nKB == " + right + "\n"); String in = e, args = ""; if (from.equals("argument")) args = "pa"; if (other.equals("argument")) args += args.isEmpty() ? "pb" : ", pb";
    if (from.equals("bound")) in = "{<<" + in + ">> : ea \\in {a}}"; if (other.equals("bound")) in = "{<<" + in + ">> : eb \\in {b}}"; if (from.equals("let")) in = "LET ta == a IN " + in; if (other.equals("let")) in = "LET tb == b IN " + in;
    if (!args.isEmpty()) { s.append("Ask(" + args + ") == " + in + "\n"); in = "Ask(" + args.replace("p", "") + ")"; }
    String late = fixed ? "(IF x < 450 THEN 0 ELSE <<" + in + ">>)" : "<<" + in + ">>", cond = fixed ? "(x < 450 \\/ <<" + in + ">> # <<>>)" : "(<<" + in + ">> # <<>>)", na = "(IF x < 449 THEN " + before(before, true) + " ELSE " + left + ")", nb = "(IF x < 449 THEN " + before(before, false) + " ELSE " + right + ")", a0 = before(before, true).replace("x", "0"), b0 = before(before, false).replace("x", "0");
    s.append("Init == x = 0 /\\ a = " + a0 + " /\\ b = " + b0 + " /\\ r = [a |-> " + a0 + ", b |-> " + b0 + "] /\\ q = <<" + a0 + ", " + b0 + ">> /\\ f = [z \\in {\"a\", \"b\"} |-> IF z = \"a\" THEN " + a0 + " ELSE " + b0 + "] /\\ out = 0\nNext == /\\ x < 453\n        /\\ x' = x + 1\n        /\\ a' = " + na + "\n        /\\ b' = " + nb + "\n        /\\ r' = [a |-> a', b |-> b']\n        /\\ q' = <<a', b'>>\n        /\\ f' = [f EXCEPT ![\"a\"] = a', ![\"b\"] = b']\n        /\\ " + switch (place) { case "step" -> "out' = " + late; case "guard" -> cond + " /\\ out' = 0"; default -> "out' = 0"; } + "\n");
    return s.append("vars == <<x, a, b, r, q, f, out>>\nSpec == Init /\\ [][Next]_vars\nOk == " + cond + "\nImplied == [][" + cond + "]_vars\n====\n").toString();
  }
}
