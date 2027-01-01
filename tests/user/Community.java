import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * Community OUT JAVA JAR DEPS STLA ROUNDS SEED [OPTION...]: calls all operators of the CommunityModules that are written in Java with random values, right and wrong ones, and compares what TLC prints with Java and with our program: values, their order, and the texts of errors.
 *
 * Every second round has only values of the right kind. DotDiGraph names nodes by fingerprints that are other ones in each run of TLC, and CausalOrder goes through a set of Java objects in the order of their places in memory: their numbers and orders are left out.
 * DEPS is CommunityModules-deps.jar. An OPTION goes to our program, for example `-Dstla.standins=false`: then the interpreter runs the user's classes. Each round is a module with one ASSUME for each expression; `TLCEval` and `PrintT` come first in it, and an error ends only
 * its own run, so each expression that fails gets a run of its own. Writes OUT/diff.txt.
 */
public class Community {
  static Random r; static boolean right; static final List<String> OPS = List.of(
    "SetToSeq(S)", "SetToSeqs(s)", "Contains(Q, V)", "LongestCommonPrefix({Q, Q, Q})", "LongestCommonPrefix({T, T})", "FoldSeq(F, V, Q)", "FoldLeft(F, V, Q)", "FoldRight(F, Q, V)", "FoldLeftDomain(F, V, Q)", "FoldRightDomain(F, Q, V)", "ReplaceFirstSubSeq(Q, Q, Q)", "ReplaceAllSubSeqs(Q, Q, Q)", "ReplaceFirstSubSeq(T, T, T)", "ReplaceAllSubSeqs(T, T, T)",
    "IsPrefix(Q, Q)", "IsPrefix(T, T)", "SelectInSeq(Q, P)", "SelectInSubSeq(Q, I, I, P)", "SelectLastInSeq(Q, P)", "SelectLastInSubSeq(Q, I, I, P)", "RemoveFirst(Q, V)", "RemoveFirstMatch(Q, P)", "Suffixes(Q)", "AllSubSeqs(q)", "Quantify(S, P)", "kSubset(I, S)", "FoldSet(F, V, S)", "IsInjective(G)", "AntiFunction(G)", "FoldFunction(F, V, G)", "FoldFunctionOnSet(F, V, G, S)", "FoldBag(F, V, B)",
    "(I & I)", "(I | I)", "(I ^^ I)", "Not(I)", "shiftR(I, I)", "factorial[I]", "choose(I, I)", "DG!SimplePath(D)", "DG!AreConnectedIn(V, V, D)", "DG!IsStronglyConnected(D)", "DG!HasCycle(D)", "UG!SimplePath(U)", "UG!AreConnectedIn(V, V, U)", "UG!ConnectedComponents(U)", "ToJson(V)", "ToJsonArray(V)", "ToJsonObject(V)", "ToCBOR(V)", "FromCBOR(ToCBOR(V))", "FromCBOR(Q)", "atoi(T)", "DotDiGraph(D, LAMBDA v: ToString(v), LAMBDA e: ToString(e))",
    "Reverse(Q)", "Range(Q)", "ToSet(Q)", "Remove(Q, V)", "ReplaceAll(Q, V, V)", "Interleave(Q, Q)", "Last(Q)", "Front(Q)", "IsSuffix(Q, Q)", "FlattenSeq(<<Q, Q>>)", "Zip(Q, Q)", "SumSet(N)", "ProductSet(N)", "ReduceSet(F, S, V)", "Max(N)", "Min(N)", "Restrict(G, S)", "SumFunction(G)", "SumBag(B)", "Inverse(G, S, S)", "ExistsInjection(S, S)", "zeroPadN(I, I)",
    "Len(CausalOrder(L, LAMBDA l: l.c, LAMBDA l: l.n, LAMBDA c: DOMAIN c))", "ToSet(CausalOrder(L, LAMBDA l: l.c, LAMBDA l: l.n, LAMBDA c: DOMAIN c))", "IOEnv.LANG", "SetToSortSeq(N, <)", "SetToSortSeq(S, F)", "MapThenFoldSet(F, V, LAMBDA x: x, LAMBDA t: CHOOSE x \\in t : TRUE, S)", "Suffixes(T)", "SelectInSeq(T, P)", "Contains(T, T)", "SetToSeqs(SUBSET {1, 2})", "AntiFunction(AntiFunction(G))", "ToJson(G)", "ToJson(S)", "ToJson(<<Q, V, T>>)", "FromCBOR(ToCBOR(<<G, S, T>>))",
    "IOExec(<<\"echo\", T, \"b  c\">>)", "IOExec(<<\"sh\", \"-c\", \"echo out; echo err >&2; exit 3\">>)", "IOExec(<<\"no-such-program\">>)", "IOExec(Q)", "IOEnvExec([A |-> T, B |-> I], <<\"sh\", \"-c\", \"echo $A-$B\">>)", "IOEnvExec(V, <<\"echo\", T>>)", "IOExecTemplate(<<\"echo\", \"%2$s-%1$s\", \"%s\">>, <<V, T>>)", "IOExecTemplate(<<\"echo\", \"%3$s\">>, <<T>>)", "IOEnvExecTemplate([A |-> T], <<\"sh\", \"-c\", \"echo $A %1$s\">>, <<I>>)", "<<CSVWriteRecord([a |-> V, b |-> T], \";\", TRUE, \"d.csv\"), CSVWriteRecord([b |-> V, a |-> T], \";\", FALSE, \"d.csv\"), CSVRecords(\"d.csv\")>>", "CSVWriteRecord(V, \",\", FALSE, \"e.csv\")",
    "ndJsonDeserialize(\"no.json\")", "JsonDeserialize(\"no.json\")", "CSVRecords(\"no.csv\")", "CSVRead(<<\"a\">>, \",\", \"no.csv\")", "CBORDeserialize(\"no.cbor\")", "IODeserialize(\"no.vos\", FALSE)", "Deserialize(\"no.txt\", [format |-> \"TXT\", charset |-> \"UTF-8\"])",
    "<<JsonSerialize(\"a.json\", <<V, V>>), JsonDeserialize(\"a.json\")>>", "<<ndJsonSerialize(\"b.json\", <<G, G>>), ndJsonDeserialize(\"b.json\")>>", "<<CBORSerialize(\"a.cbor\", <<V, S>>), CBORDeserialize(\"a.cbor\")>>", "<<CSVWrite(\"%1$s,%2$s\", <<V, V>>, \"a.csv\"), CSVRecords(\"a.csv\")>>", "<<Serialize(\"x y\", \"a.txt\", [format |-> \"TXT\", charset |-> \"UTF-8\", openOptions |-> <<\"WRITE\", \"CREATE\">>]), Deserialize(\"a.txt\", [format |-> \"TXT\", charset |-> \"UTF-8\"])>>", "<<IOSerialize(<<V, S>>, \"a.vos\", TRUE), IODeserialize(\"a.vos\", TRUE)>>",
    "SV!SVGElemToString(X)", "SV!SVGElemToString(X)", "SV!SVGElemToString(SV!Group(<<X, X>>, W))", "SV!SVGElemToString(SV!Svg([i \\in 1..2 |-> X], W))", "SV!SVGElemToString(SV!SVGDoc(X, I, I, I, I, W))", "SV!SVGElemToString(SV!Image(I, I, I, I, T, W))", "SV!SVGElemToString(V)", "SV!NodeOfRingNetwork(I, I, M, I, M)", "SV!NodeOfRingNetwork(M, M, M, M, I)", "SV!PointOnLine([x |-> M, y |-> M], [x |-> M, y |-> M], I)", "SV!PointOnLine(G, G, I)",
    "SV!NodesOfDirectedMultiGraph(O, H, [view_width |-> 400, view_height |-> 300, node_width |-> 20, node_height |-> 10, layering |-> \"LONGEST_PATH\", algo |-> \"Sugiyama\"])", "SV!NodesOfDirectedMultiGraph(O, H, [view_width |-> 400, view_height |-> 300, node_width |-> 20, node_height |-> 10, algo |-> \"Tree\"])", "SV!NodesOfDirectedMultiGraph(V, H, G)", "SV!NodesOfDirectedMultiGraph(S, V, G)",
    "DR!Add([num |-> I, den |-> C], [num |-> I, den |-> C])", "DR!Half([num |-> M, den |-> C])", "DR!Half([num |-> I, den |-> I])", "DR!Half(G)", "DR!PrettyPrint(DR!Add(DR!Half(DR!One), [num |-> I, den |-> C]))", "DR!IsDyadicRational([num |-> I, den |-> C])",
    "Serialize(Deep[60000], \"o.txt\", [format |-> \"TXT\", charset |-> \"UTF-8\", openOptions |-> <<\"WRITE\", \"CREATE\">>])", "Deserialize(\"a.txt\", Deep[60000])", "Deserialize(Deep[60000], [format |-> \"TXT\", charset |-> \"UTF-8\"])");
  static String one(String... s) { return s[r.nextInt(s.length)]; }
  static String many(int n, java.util.function.Supplier<String> s) { StringJoiner j = new StringJoiner(", "); for (int i = r.nextInt(n + 1); i > 0; i--) j.add(s.get()); return j.toString(); }
  static String num() { return right ? one("0", "1", "2", "3", "5", "7", "-1", "12") : one("0", "1", "2", "3", "5", "7", "-1", "12", "2147483647"); }
  static String text() { return one("\"\"", "\"a\"", "\"b\"", "\"ab\"", "\"aba\"", "\"abab\"", "\"12\"", "\"-7\"", "\"x y\""); }
  static String value(int d) {
    int k = r.nextInt(d > 0 ? 15 : 7); switch (k) { case 0: case 1: case 2: return num(); case 3: return text(); case 4: return one("TRUE", "FALSE"); case 5: return one("m1", "m2"); case 6: return "{}"; case 7: case 8: return "<<" + many(3, () -> value(d - 1)) + ">>"; case 9: return "{" + many(3, () -> num()) + "}"; case 10: return "[a |-> " + value(d - 1) + ", b |-> " + value(d - 1) + "]";
      case 11: return "[x \\in " + set(d - 1) + " |-> " + one("x", "<<x>>", "1") + "]"; case 12: return one("1..3", "0..1", "SUBSET {1, 2}", "[{1} -> {1, 2}]", "{x \\in 1..4 : x > 2}", "BOOLEAN"); case 13: return "(" + num() + " :> " + value(d - 1) + ")"; default: return set(d - 1); }
  }
  static String set(int d) { switch (r.nextInt(8)) { case 0: return one("1..3", "0..4", "3..1", "2..2"); case 1: return "{x \\in 0..5 : x % 2 = 0}"; case 2: return "SUBSET {1, 2}"; case 3: return "{" + many(4, () -> text()) + "}"; case 4: return "{" + many(3, () -> "<<" + num() + ", " + num() + ">>") + "}"; case 5: return "({1, 2} \\cup {" + num() + "})"; default: return "{" + many(5, () -> num()) + "}"; } }
  static String seq() { switch (r.nextInt(7)) { case 0: return one("<<>>", "[i \\in 1..3 |-> i * i]", "Tail(<<1, 2, 3>>)"); case 1: return "<<" + many(4, () -> text()) + ">>"; case 2: return "<<" + many(3, () -> value(1)) + ">>"; default: return "<<" + many(5, () -> num()) + ">>"; } }
  static String nodes() { return "{" + many(4, () -> one("1", "2", "3", "4")) + "}"; }
  static String arg(char c) {
    if (!right && r.nextInt(25) == 0) return value(1); // of a wrong kind, most of the time
    switch (c) {
      case 'S': return right ? one("{" + many(5, () -> one("1", "2", "3", "5")) + "}", "1..3", "0..4", "{x \\in 0..5 : x % 2 = 0}", "({1, 2} \\cup {" + one("0", "3") + "})") : set(2); case 's': return "{" + many(3, () -> num()) + "}"; case 'V': return right ? one("1", "2", "3", "0") : value(2); case 'Q': return right ? one("<<>>", "[i \\in 1..3 |-> i * i]", "<<" + many(5, () -> one("1", "2", "3")) + ">>", "<<" + many(4, () -> one("1", "2")) + ">>") : seq(); case 'q': return "<<" + many(3, () -> num()) + ">>"; case 'T': return text(); case 'I': return one("0", "1", "2", "3", "4", "9", "-1"); case 'N': return "{" + many(4, () -> num()) + "}";
      case 'F': return right ? one("LAMBDA a, b: a", "LAMBDA a, b: b", "LAMBDA a, b: a + b", "LAMBDA a, b: 2 * a - b", "+") : one("LAMBDA a, b: <<a, b>>", "LAMBDA a, b: a", "LAMBDA a, b: b", "LAMBDA a, b: a + b", "LAMBDA a, b: a = b", "+"); case 'P': return right ? one("LAMBDA v: v = 1", "LAMBDA v: v > 1", "LAMBDA v: TRUE", "LAMBDA v: v \\in {1, 2}", "LAMBDA v: v % 2 = 0") : one("LAMBDA v: v = 1", "LAMBDA v: v > 1", "LAMBDA v: TRUE", "LAMBDA v: v \\in {1, 2, \"a\"}", "LAMBDA v: 5");
      case 'G': if (right) return one("[x \\in 1..3 |-> " + one("x", "1", "4 - x", "x % 2") + "]", "<<" + many(4, () -> one("1", "2", "3")) + ">>", "(1 :> " + one("1", "2") + " @@ 2 :> " + one("1", "2") + " @@ 3 :> 3)"); switch (r.nextInt(5)) { case 0: return "[x \\in " + set(1) + " |-> " + one("x", "1", "{x}") + "]"; case 1: return "[a |-> " + value(1) + ", b |-> " + value(1) + "]"; case 2: return seq(); case 3: return "(" + num() + " :> " + value(1) + " @@ " + num() + " :> " + value(1) + ")"; default: return "[x \\in BOOLEAN |-> " + one("x", "1") + "]"; }
      case 'B': return right ? one("EmptyBag", "SetToBag({1, 2, 3})", "(1 :> 2 @@ 3 :> 1)", "(2 :> 3)") : one("EmptyBag", "SetToBag(" + set(1) + ")", "(1 :> 2 @@ 3 :> 1)", "(\"a\" :> 3)");
      case 'D': return "[node |-> 1..4, edge |-> {" + many(5, () -> "<<" + one("1", "2", "3", "4", "4", right ? "3" : "5") + ", " + one("1", "2", "3", "4") + ">>") + "}]"; case 'U': return "[node |-> 1..4, edge |-> {" + many(5, () -> "{" + one("1", "2", "3", "4", "4", right ? "3" : "5") + ", " + one("1", "2", "3", "4") + "}") + "}]";
      case 'L': return "<<" + many(3, () -> "[n |-> " + one("\"a\"", "\"b\"") + ", c |-> [a |-> " + one("0", "1", "2") + ", b |-> " + one("0", "1", "2") + "]]") + ">>";
      // An element of SVG, its attributes, a number that can be large, the denominator of a dyadic rational, and the nodes and edges of a graph.
      case 'X': { if (!right && r.nextInt(6) == 0) return one("[name |-> " + value(0) + ", attrs |-> " + arg('W') + ", children |-> " + value(1) + ", innerText |-> " + text() + "]", "[name |-> \"g\", attrs |-> [a |-> 1], children |-> <<>>, innerText |-> \"\"]", "[name |-> \"g\", children |-> <<>>, innerText |-> \"\"]", "[name |-> \"g\", attrs |-> <<>>, children |-> {}, innerText |-> \"\"]");
        String x = one("SV!Line(I, I, I, I, W)", "SV!Circle(I, I, M, W)", "SV!Rect(I, I, M, M, W)", "SV!Text(I, I, " + one("T", "\"a<<1>>\"", "ToString(<<1, 2>>)", "\"$1 \\\\ %s\"") + ", W)", "SV!SVGElem(T, W, <<>>, T)", "SV!SVGElem(\"g\", W, " + one("[a |-> SV!Circle(1, 2, 3, W)]", "(1 :> SV!Circle(1, 2, 3, W))", "[i \\in {2, 3} |-> SV!Circle(i, 2, 3, W)]") + ", \"\")"); return expression(x); }
      case 'W': return one("<<>>", "[a |-> \"b\"]", "[stroke_width |-> \"2\", fill |-> \"red\"]", "(\"a_b_c\" :> " + text() + ")", "(\"xlink:href\" :> \"x\" @@ \"id\" :> \"'q'\")"); case 'M': return one("0", "1", "7", "50", "-30", "1000", "2147483647", "-2147483647"); case 'C': return one("1", "2", "4", "8", "1024", right ? "2" : "3", right ? "4" : "0", "1073741824");
      case 'O': return "{" + many(5, () -> one("\"a\"", "\"b\"", "\"c\"", "\"d\"", "\"e\"")) + "}"; case 'H': return "{" + many(5, () -> one("<<\"a\", \"b\">>", "<<\"b\", \"c\">>", "<<\"a\", \"c\">>", "<<\"c\", \"d\">>", "<<\"d\", \"e\">>", "<<\"b\", \"a\">>", right ? "<<\"a\", \"d\">>" : "<<\"a\">>")) + "}";
      default: throw new IllegalStateException("" + c);
    }
  }
  /** Puts a value for each letter that stands alone. */
  static String expression(String s) {
    StringBuilder b = new StringBuilder(); boolean in = false; for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == '"') in = !in; boolean alone = !in && "SsVQqTINFPGBDULXWMCOH".indexOf(c) >= 0 && (i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1))) && (i + 1 == s.length() || !Character.isLetterOrDigit(s.charAt(i + 1)) && s.charAt(i + 1) != '!'); if (alone) b.append(arg(c)); else b.append(c); }
    return b.toString();
  }
  static String module(String name, List<String> e, int from) {
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, Bags, TLC, SequencesExt, FiniteSetsExt, Functions, BagsExt, Bitwise, Combinatorics, Folds, Json, CBOR, CSV, IOUtils, VectorClocks, GraphViz\nCONSTANTS m1, m2\nDG == INSTANCE Graphs\nUG == INSTANCE UndirectedGraphs\nSV == INSTANCE SVG\nDR == INSTANCE DyadicRationals\nDeep[n \\in Nat] == IF n = 0 THEN 0 ELSE 1 + Deep[n - 1]\n");
    for (int i = from; i < e.size(); i++) b.append("ASSUME PrintT(<<\"E\", ").append(i).append(", ").append(e.get(i)).append(">>)\n"); return b.append("====\n").toString();
  }
  /** So many seconds for each run of TLC: a few calls take it minutes, such as `ReplaceAllSubSeqs` where an empty sequence comes in. The test leaves them out, and says how many. Our program gets four times as long. */
  private static final int LIMIT = 30;
  static String run(Path d, List<String> c, int limit) throws Exception { Path o = d.resolve("o" + Thread.currentThread().threadId()); ProcessBuilder b = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()); b.environment().put("LANG", "C.UTF-8"); Process p = b.start(); boolean late = !p.waitFor(limit, TimeUnit.SECONDS); if (late) p.destroyForcibly().waitFor(); return Files.readString(o, StandardCharsets.UTF_8) + "\nexit " + (late ? "LATE" : "" + p.exitValue()); }
  /** Where a value begins. TLC writes a long one in several lines, and its number stands in the second one then. */
  private static final Pattern VALUE = Pattern.compile("(?m)^<<\\s*\"E\",\\s+(\\d+),");
  /** The number of the last value, or -1. */
  private static int last(List<String> l) { int k = -1; Matcher q = VALUE.matcher(String.join("\n", l)); while (q.find()) k = Integer.parseInt(q.group(1)); return k; }
  static List<String> plain(String s, Path d) { List<String> l = new ArrayList<>(); for (String x : s.split("\n")) if (!x.matches("(TLC2 Version|Running |Parsing file|Semantic processing|Starting|Finished in|Warning: Please run the Java VM|\\(Use the -nowarning option|Linting of|Finished computing initial|  Estimates|  because two|  calculated|  based on).*")) l.add(x.replace(d + "/", "").replaceAll("-?\\d{12,}(?=\\[label|->|\\[)", "N")); return l; }

  public static void main(String[] a) throws Exception {
    Path out = Path.of(a[0]).toAbsolutePath(); Files.createDirectories(out); String cp = Path.of(a[2]).toAbsolutePath() + ":" + Path.of(a[3]).toAbsolutePath(); int rounds = Integer.parseInt(a[5]), seed = Integer.parseInt(a[6]); List<String> java = List.of(a[1], "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xss16m", "-cp", cp, "tlc2.TLC"), port = new ArrayList<>(List.of(a[4], "-Xss16m")); port.addAll(Arrays.asList(a).subList(7, a.length)); port.addAll(List.of("-cp", cp, "tlc2.TLC"));
    int[] n = new int[6]; StringBuilder diff = new StringBuilder(); Map<String, Integer> bad = new TreeMap<>(); ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<?>> f = new ArrayList<>();
    for (int k = 0; k < rounds; k++) {
      r = new Random((seed + k) * 0x9E3779B97F4A7C15L); right = k % 2 == 0; List<String> e = new ArrayList<>(), op = new ArrayList<>(); for (int i = 0; i < 100; i++) { String o = OPS.get((k / 2 * 100 + i) % OPS.size()); if (right && o.contains("\"no.")) continue; op.add(o); e.add(expression(o)); }
      Path d = out.resolve("r" + (seed + k)); Files.createDirectories(d); Files.writeString(d.resolve("M.cfg"), "CONSTANTS\n m1 = m1\n m2 = m2\n"); int round = seed + k;
      f.add(x.submit(() -> {
        for (boolean again = true; again; ) { // the parser refuses a few: an operator where a value has to stand
          again = false; Path q = d.resolve("q"); Files.createDirectories(q); Files.writeString(q.resolve("M.tla"), module("M", e, 0)); List<String> c = new ArrayList<>(java); c.set(c.size() - 1, "tla2sany.SANY"); c.add("M.tla"); String said = run(q, c, 300); if (!said.contains("*** Errors") && !said.contains("Parse Error")) break;
          List<String> lines = Files.readAllLines(q.resolve("M.tla")); int head = lines.size() - 1 - e.size(); TreeSet<Integer> bad1 = new TreeSet<>(Comparator.reverseOrder()); Matcher z = Pattern.compile("(?m)(?:^line |at line |on line )(\\d+)").matcher(said); while (z.find()) { int at = Integer.parseInt(z.group(1)) - 1 - head; if (at >= 0 && at < e.size()) bad1.add(at); }
          if (bad1.isEmpty()) throw new IllegalStateException("the test itself has a mistake: " + q + " " + said); for (int b : bad1) { e.remove(b); op.remove(b); } again = true;
        }
        // An error ends the run: the next one begins behind it.
        for (int from = 0, w = 0; from < e.size(); w++) {
          String m = module("M", e, from); Path dj = d.resolve("j" + w), dp = d.resolve("p" + w); for (Path p : List.of(dj, dp)) { Files.createDirectories(p); Files.writeString(p.resolve("M.tla"), m); Files.copy(d.resolve("M.cfg"), p.resolve("M.cfg"), StandardCopyOption.REPLACE_EXISTING); }
          List<String> tail = List.of("-noTE", "-metadir", "s", "-config", "M.cfg", "M"), c1 = new ArrayList<>(java), c2 = new ArrayList<>(port); c1.addAll(tail); c2.addAll(tail); List<String> j = plain(run(dj, c1, LIMIT), dj); boolean late = j.contains("exit LATE"); List<String> p = late ? j : plain(run(dp, c2, 4 * LIMIT), dp); int last = Math.max(from - 1, last(j));
          boolean end = !late && j.stream().noneMatch(s -> s.startsWith("Error")); int to = end ? e.size() : last + 2;
          if (j.stream().anyMatch(v -> v.startsWith("*** Errors") || v.startsWith("Unknown operator") || v.contains("Parsing or semantic analysis failed"))) throw new IllegalStateException("the test itself has a mistake: " + dj + " " + String.join("\n", j)); int done = (int) VALUE.matcher(String.join("\n", j)).results().count();
          synchronized (n) { n[0] += to - from; n[1]++; n[4] += done; if (late) n[5]++; else if (!end) n[2]++; if (!j.equals(p)) { n[3]++; int i = 0; while (i < j.size() && i < p.size() && j.get(i).equals(p.get(i))) i++; int at = Math.max(from, last(j.subList(0, i)) + 1);
            String o = at < op.size() ? op.get(at) : "?"; bad.merge(o, 1, Integer::sum); diff.append("round ").append(round).append(" run ").append(w).append(" E").append(at).append(' ').append(at < e.size() ? e.get(at) : "").append("\n  Java: ").append(String.join("\n        ", j.subList(i, Math.min(j.size(), i + 6)))).append("\n  ours: ").append(String.join("\n        ", p.subList(i, Math.min(p.size(), i + 6)))).append('\n'); } }
          from = to;
        }
        return null;
      }));
    }
    for (Future<?> q : f) q.get(); x.shutdown(); Files.writeString(out.resolve("diff.txt"), diff); System.out.println(n[0] + " expressions in " + n[1] + " runs: " + n[4] + " have a value, " + n[2] + " end their run with an error, " + n[5] + " took TLC too long; other than Java: " + n[3] + " " + bad);
  }
}
