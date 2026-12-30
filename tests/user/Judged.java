import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.tools.*;

/**
 * Judged OUT JAVA JAR DEPS STLA [JOBS [RELEASE...]]: whether the program takes something that the user has written in Java for something of TLC. TLC asks as often as it comes to such a thing, and that can count how often it was asked (0), print it (1), or say something else each third time (2). So nobody may leave a question out or keep
 * the answer. The last kind only answers (3), but nobody can know that.
 *
 * - `Objs`: a set that is an object of the user's own class, which extends TLC's `UserObj`.
 * - Classes with a name that the program knows, but with other methods: operators of the CommunityModules that count like the set above, or that go through a sequence in another direction, begin with another value, or ask twice; a class in TLC's package `tlc2.module`; one with the name of a module of TLC beside the specification.
 *   Here the values count: at the end an invariant doesn't hold, so TLC prints all states. The same classes as in DEPS, but in another folder, are known all the same.
 *
 * Each small specification asks in one place: an action, an invariant, a constraint, a temporal property, a fairness, ENABLED, twice in a row, in loops. It runs with Java and with the program: by default, with code from the first state, and without the compiler. The exit code and all that is printed have to be the same, and
 * the last line says how often it was asked. Temporal properties are only checked at the end (`-lncheck final`): in between, it is a matter of the clock. The same places also ask something of TLC's own (`Nat`), and there the code has to do states: else this test proves nothing about it. Only the lines in which TLC says what it has loaded can come in another order: that is the one in which Java lists the methods of a class. DEPS is CommunityModules-deps.jar.
 *
 * Each RELEASE is the jar of an older release whose classes the program has to know (`resources/known.txt`): its operators have the same values as in TLC, and there is code. Its `SequencesExt` calls `Functions`: with one of the user in front of it, it counts as the user's, too.
 */
public class Judged {
  static Path out; static String java, jar, deps, stla;
  static final String[] HOW = {"", "-Dstla.compile.first=0", "-Dstla.compile=false"};
  /** `cp`: what stands on the class path in front of DEPS. `beside`: files that lie beside the specification. `calm`: only things that the program knows, so there has to be code. */
  record Case(String name, String module, String cfg, String cp, boolean calm, List<Path> beside) {}
  static final List<Case> all = new ArrayList<>();

  static void compile(Path to, String cp, String name, String text) throws IOException {
    Path p = out.resolve("src").resolve(to.getFileName()).resolve(name + ".java"); Files.createDirectories(p.getParent()); Files.createDirectories(to); Files.writeString(p, text);
    if (ToolProvider.getSystemJavaCompiler().run(null, null, OutputStream.nullOutputStream(), "-nowarn", "--release", "11", "-cp", cp, "-d", to.toString(), p.toString()) != 0) throw new IllegalStateException("can't compile " + name);
  }
  /** One specification for each place. `q`: what is asked, true for most states; `pre`: definitions in front of it. */
  static void places(String name, String ext, String pre, String q, String cp, boolean calm) {
    for (int top : new int[] {5, 7, 500}) for (String at : List.of("action", "invariant", "twice", "loops", "constraint", "property", "steps", "fairness", "enabled")) {
      String next = "n' = (n + 1) % " + top, fair = "", tail = "", cfg = "";
      switch (at) {
        case "action" -> next = "(" + q + " \\/ n # 2) /\\ " + next;
        case "invariant" -> { tail = "Inv == n < " + (top - 2) + " \\/ " + q + "\n"; cfg = "INVARIANT Inv\n"; }
        case "twice" -> { tail = "Inv == " + q + " \\/ " + q + "\n"; cfg = "INVARIANT Inv\n"; }
        case "loops" -> { tail = "L(u) == \\A i \\in 1..2 : \\A j \\in 1..2 : i + j > u \\/ " + q + "\nInv == L(1) \\/ L(1)\n"; cfg = "INVARIANT Inv\n"; }
        case "constraint" -> { tail = "Co == n < 2 \\/ " + q + "\n"; cfg = "CONSTRAINT Co\n"; }
        case "property" -> { fair = " /\\ WF_n(Next)"; tail = "Pr == []<>" + q + "\n"; cfg = "PROPERTY Pr\n"; }
        case "steps" -> { tail = "Pr == [][n < 2 \\/ " + q + "]_n\n"; cfg = "PROPERTY Pr\n"; }
        case "fairness" -> { fair = " /\\ WF_n(Next /\\ " + q + ")"; tail = "Pr == []<>(n = 2)\n"; cfg = "PROPERTY Pr\n"; }
        default -> { fair = " /\\ WF_n(Next)"; tail = "Pr == []<>(ENABLED (" + q + " /\\ n' = n))\n"; cfg = "PROPERTY Pr\n"; }
      }
      all.add(new Case(name + at + top, "EXTENDS Integers, TLC, " + ext + "\nVARIABLE n\n" + pre + "Init == n = 0\nNext == " + next + "\nSpec == Init /\\ [][Next]_n" + fair + "\n" + tail + "End == PrintT(<<TLCGet(\"level\"), Asked(0)>>)\n", "SPECIFICATION Spec\nCHECK_DEADLOCK FALSE\nPOSTCONDITION End\n" + cfg, cp, calm, List.of()));
    }
  }
  /** One in which `r` gets the value `v` in each state, and TLC prints all states at the end. */
  static void value(String name, String ext, String pre, String v, String cp, boolean calm, Path... beside) {
    all.add(new Case(name, "EXTENDS " + ext + "\nVARIABLES n, r\n" + pre + "Init == n = 0 /\\ r = 0\nNext == n' = n + 1 /\\ r' = " + v + "\nInv == n # 600\n", "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nINVARIANT Inv\n", cp, calm, List.of(beside)));
  }
  /** What it prints, without times and what only one of the two says; the last line is the exit code. */
  static List<String> run(Case c, List<String> start, String how) throws Exception {
    Path d = Files.createTempDirectory(out, "run"); Files.writeString(d.resolve("M.tla"), "---- MODULE M ----\n" + c.module + "====\n"); Files.writeString(d.resolve("M.cfg"), c.cfg); Files.writeString(d.resolve("Objs.tla"), "---- MODULE Objs ----\nMake(h) == {h}\nAsked(z) == 0\n====\n"); for (Path b : c.beside) Files.copy(b, d.resolve(b.getFileName()));
    List<String> l = new ArrayList<>(start); if (how != null) { l.add("-Dstla.compile.estimate=true"); if (!how.isEmpty()) l.add(how); if (c.calm) l.add("-Dstla.compile.count=" + d.resolve("count")); } l.addAll(List.of("-Xss16m", "-cp", (how == null ? jar + File.pathSeparator : "") + c.cp + File.pathSeparator + deps, "tlc2.TLC", "-noTE", "-lncheck", "final", "-workers", "1", "-fp", "1", "-seed", "1", "-metadir", d.resolve("m").toString(), "M"));
    Path o = d.resolve("o"); int e = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start().waitFor(); List<String> r = new ArrayList<>(), loads = new ArrayList<>();
    for (String s : Files.readString(o, StandardCharsets.UTF_8).split("\n")) if (s.startsWith("Loading ") || s.startsWith("Warning: Failed to match")) loads.add(s.replaceAll("file:[^ ]*/", "file:")); else if (!s.matches("(TLC2 Version|Running |Parsing |Semantic |Linting |Starting|Finished in|Progress|  calculated |Warning: Please run).*") && !s.isBlank()) r.add(s.replaceAll(" at \\(?[0-9-]+ [0-9:]+\\)?", ""));
    if (how != null && c.calm && Files.exists(d.resolve("count"))) for (String s : Files.readAllLines(d.resolve("count"), StandardCharsets.ISO_8859_1)) if (s.startsWith("total: ")) synchronized (all) { code.merge(c.name.replaceAll(", .*", ""), Long.parseLong(s.split(" ")[1]), Long::sum); }
    try (var w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } Collections.sort(loads); r.addAll(0, loads); r.add("exit " + e); return r;
  }
  /** States that the code has done where TLC's own things are asked. */
  static final Map<String, Long> code = new TreeMap<>();

  static final String OBJS = "import tlc2.value.impl.*;\npublic class Objs {\n  private static int n; static synchronized int next() { return ++n; }\n  public static synchronized Value Asked(final Value z) { return IntValue.gen(n); }\n  public static Value Make(final Value h) { return new UserValue(new Own(((IntValue) h).val)); }\n"
      + "  static final class Own extends UserObj {\n    private final int how; Own(final int h) { how = h; }\n    @Override public int compareTo(final Value v) { return v instanceof UserValue && ((UserValue) v).userObj instanceof Own ? how - ((Own) ((UserValue) v).userObj).how : -1; }\n"
      + "    @Override public boolean member(final Value v) { final int k = how == 3 ? 0 : next(); if (how == 1) { System.out.println(\"asked \" + k); } return how == 2 ? k % 3 != 0 : v instanceof IntValue && ((IntValue) v).val >= 0; }\n"
      + "    @Override public boolean isFinite() { return false; }\n    @Override public StringBuffer toString(final StringBuffer b, final int offset, final boolean swallow) { return b.append(\"Own\").append(how); }\n  }\n}\n";

  /** A class of the CommunityModules with other methods. `how`: what happens with the members of `l`. */
  static String fold(String name, String how, String methods) {
    return "package tlc2.overrides; import tlc2.tool.EvalControl; import tlc2.value.impl.*;\npublic class " + name + " {\n  static Value call(final OpValue op, final Value x, final Value y) { return op.eval(new Value[] {x, y}, EvalControl.Clear); }\n"
        + "  static Value go(final OpValue op, final Value base, final Value[] l) { Value r = base; " + how + " return r; }\n  static Value[] members(final Value s, final Value f) { final java.util.ArrayList<Value> l = new java.util.ArrayList<>(); final ValueEnumeration e = ((Enumerable) s).elements(); Value x; while ((x = e.nextElement()) != null) { l.add(f == null ? x : ((FunctionValue) f).apply(x, EvalControl.Clear)); } return l.toArray(new Value[0]); }\n" + methods + "}\n";
  }
  static String operator(String module, String name, String method) { return "  @TLAPlusOperator(identifier = \"" + name + "\", module = \"" + module + "\", warn = false) public static Value " + method + "\n"; }

  public static void main(String[] a) throws Exception {
    out = Path.of(a[0]).toAbsolutePath(); java = a[1]; jar = Path.of(a[2]).toAbsolutePath().toString(); deps = Path.of(a[3]).toAbsolutePath().toString(); stla = Path.of(a[4]).toAbsolutePath().toString(); Files.createDirectories(out);
    Path objs = out.resolve("objs"); compile(objs, jar, "Objs", OBJS);
    for (int h = 0; h < 4; h++) { String[] q = {"(n \\in O)", "([a |-> n] \\in [a : O])", "([i \\in 1..2 |-> n] \\in [1..2 -> O])", "(\\E k \\in {j \\in 0..n : j \\in O} : k = n)"}; for (int i = 0; i < q.length; i++) places("a set, " + h + ", way " + i + ", ", "Objs", "O == Make(" + h + ")\n", q[i], objs.toString(), false); }
    places("TLC's own, Nat, ", "Objs", "", "(n \\in Nat)", objs.toString(), true);
    // The CommunityModules' own names: counting, and with other values.
    Path odd = out.resolve("odd"); compile(odd, jar, "tlc2/overrides/SequencesExt", "package tlc2.overrides; import tlc2.value.impl.*;\npublic class SequencesExt {\n  private static int n;\n" + operator("SequencesExt", "Contains", "Contains(final Value s, final Value e) { n++; boolean r = false; for (final Value x : ((TupleValue) s.toTuple()).elems) { r |= x.equals(e); } return r && n % 3 != 0 ? BoolValue.ValTrue : BoolValue.ValFalse; }") + operator("SequencesExt", "IsPrefix", "isPrefix(final Value s, final Value t) { System.out.println(\"asked \" + ++n); return BoolValue.ValTrue; }") + operator("SequencesExt", "RemoveFirst", "RemoveFirst(final Value s, final Value e) { return IntValue.gen(n); }") + "}\n");
    places("known name, counts, ", "SequencesExt", "Asked(z) == RemoveFirst(<<>>, z)\n", "Contains(<<n, 1>>, n)", odd.toString(), false); places("known name, prints, ", "SequencesExt", "Asked(z) == RemoveFirst(<<>>, z)\n", "IsPrefix(<<n>>, <<n, 2>>)", odd.toString(), false);
    String[][] ways = {{"like ours", "for (final Value x : l) { r = call(op, x, r); }"}, {"from the left", "for (final Value x : l) { r = call(op, r, x); }"}, {"from the end", "for (int i = l.length - 1; i >= 0; i--) { r = call(op, l[i], r); }"}, {"from the end, left", "for (int i = l.length - 1; i >= 0; i--) { r = call(op, r, l[i]); }"}, {"another base", "r = IntValue.gen(((IntValue) base).val + 1); for (final Value x : l) { r = call(op, x, r); }"}, {"twice", "for (final Value x : l) { r = call(op, x, call(op, x, r)); }"}, {"without the last one", "for (int i = 0; i < l.length - 1; i++) { r = call(op, l[i], r); }"}};
    String[][] folds = {{"FoldSeq", "FoldSeq(Op, 1, <<n, 3, n % 7>>)"}, {"FoldSet", "FoldSet(Op, 1, {n, n + 3, 2 * n})"}, {"FoldFunction", "FoldFunction(Op, 1, [i \\in 1..3 |-> n + i * i])"}, {"FoldFunctionOnSet", "FoldFunctionOnSet(Op, 1, [i \\in 1..4 |-> n + i * i], {1, 3, 4})"}, {"FoldBag", "FoldBag(Op, 1, n :> 2 @@ (n + 5) :> 1)"}};
    String mods = "Integers, Sequences, TLC, SequencesExt, FiniteSetsExt, Functions, BagsExt", op = "Op(x, y) == (x - 2 * y) % 1009\n";
    for (String[] w : ways) {
      Path d = out.resolve("fold-" + w[0].replaceAll("\\W+", "-")); compile(d, jar, "tlc2/overrides/SequencesExt", fold("SequencesExt", w[1], operator("SequencesExt", "FoldSeq", "foldSeq(final OpValue op, final Value base, final Value s) { return go(op, base, ((TupleValue) s.toTuple()).elems); }"))); compile(d, jar, "tlc2/overrides/FiniteSetsExt", fold("FiniteSetsExt", w[1], operator("FiniteSetsExt", "FoldSet", "foldSet(final OpValue op, final Value base, final Value s) { return go(op, base, members(s, null)); }")));
      compile(d, jar, "tlc2/overrides/Functions", fold("Functions", w[1], operator("Functions", "FoldFunction", "foldFunction(final OpValue op, final Value base, final Value f) { return go(op, base, members(((FunctionValue) f).getDomain(), f)); }") + operator("Functions", "FoldFunctionOnSet", "foldFunctionOnSet(final OpValue op, final Value base, final Value f, final Value s) { return go(op, base, members(s, f)); }")));
      compile(d, jar, "tlc2/overrides/BagsExt", fold("BagsExt", w[1], operator("BagsExt", "FoldBag", "foldBag(final OpValue op, final Value base, final Value b) { final Value[] k = members(((FunctionValue) b).getDomain(), null), v = members(((FunctionValue) b).getDomain(), b); final java.util.ArrayList<Value> l = new java.util.ArrayList<>(); for (int i = 0; i < k.length; i++) { for (int j = 0; j < ((IntValue) v[i]).val; j++) { l.add(k[i]); } } return go(op, base, l.toArray(new Value[0])); }")));
      for (String[] f : folds) { value("known name with other values, " + f[0] + " " + w[0], mods, op, f[1], d.toString(), false); value("known name with other values, " + f[0] + " " + w[0] + ", as a condition", mods, op, "IF " + f[1] + " % 2 = 0 THEN n ELSE 0 - n", d.toString(), false); }
    }
    // The others that the compiler does itself: from one end or the other, with the places instead of the members, the first one, the last one, how many. Here each of them does what another one does.
    Path turned = out.resolve("turned"); String take = "((TupleValue) s.toTuple()).elems", test = "((BoolValue) op.eval(new Value[] {l[i]}, EvalControl.Clear)).val";
    compile(turned, jar, "tlc2/overrides/SequencesExt", fold("SequencesExt", "", operator("SequencesExt", "FoldLeft", "foldLeft(final OpValue op, final Value base, final Value s) { Value r = base; for (final Value x : " + take + ") { r = call(op, x, r); } return r; }") + operator("SequencesExt", "FoldRight", "foldRight(final OpValue op, final Value s, final Value base) { Value r = base; for (final Value x : " + take + ") { r = call(op, x, r); } return r; }")
      + operator("SequencesExt", "FoldLeftDomain", "foldLeftDomain(final OpValue op, final Value base, final Value s) { Value r = base; for (final Value x : " + take + ") { r = call(op, r, x); } return r; }") + operator("SequencesExt", "FoldRightDomain", "foldRightDomain(final OpValue op, final Value s, final Value base) { Value r = base; for (int i = 0; i < " + take + ".length; i++) { r = call(op, IntValue.gen(i), r); } return r; }")
      + operator("SequencesExt", "SelectInSeq", "selectInSeq(final Value s, final OpValue op) { final Value[] l = " + take + "; int r = 0; for (int i = 0; i < l.length; i++) { if (" + test + ") { r = i + 1; } } return IntValue.gen(r); }") + operator("SequencesExt", "SelectLastInSeq", "selectLastInSeq(final Value s, final OpValue op) { final Value[] l = " + take + "; for (int i = 0; i < l.length; i++) { if (" + test + ") { return IntValue.gen(i + 1); } } return IntValue.gen(-1); }")));
    compile(turned, jar, "tlc2/overrides/FiniteSetsExt", fold("FiniteSetsExt", "", operator("FiniteSetsExt", "Quantify", "quantify(final Value s, final OpValue op) { final Value[] l = members(s, null); int r = 0; for (int i = 0; i < l.length; i++) { if (!" + test + ") { r++; } } return IntValue.gen(r); }")));
    String[][] others = {{"FoldLeft", "FoldLeft(Op, 1, <<n, 3, n % 7>>)"}, {"FoldRight", "FoldRight(Op, <<n, 3, n % 7>>, 1)"}, {"FoldLeftDomain", "FoldLeftDomain(Op, 1, <<n, 3, n % 7>>)"}, {"FoldRightDomain", "FoldRightDomain(Op, <<n, 3, n % 7>>, n % 5)"}, {"SelectInSeq", "SelectInSeq(<<n, n + 1, n + 2, n + 3>>, LAMBDA x : x % 2 = 0)"}, {"SelectLastInSeq", "SelectLastInSeq(<<n, n + 1, n + 2, n + 3>>, LAMBDA x : x % 2 = 0)"}, {"Quantify", "Quantify({n, n + 1, n + 2, n + 4}, LAMBDA x : x % 3 = 0)"}};
    for (String[] f : others) { value("known name that does what another one does, " + f[0], mods, op, f[1], turned.toString(), false); value("known name that does what another one does, " + f[0] + ", as a condition", mods, op, "IF " + f[1] + " % 2 = 0 THEN n ELSE 0 - n", turned.toString(), false); value("the CommunityModules, " + f[0], mods, op, f[1], objs.toString(), true); }
    // Byte by byte the same as in DEPS, in a folder and in a jar that come first; and DEPS alone.
    Path same = out.resolve("same"); try (java.util.zip.ZipFile j = new java.util.zip.ZipFile(deps)) { for (String c : List.of("SequencesExt", "FiniteSetsExt", "Functions", "BagsExt")) { Path t = same.resolve("tlc2/overrides/" + c + ".class"); Files.createDirectories(t.getParent()); Files.write(t, j.getInputStream(j.getEntry("tlc2/overrides/" + c + ".class")).readAllBytes()); } }
    Path pack = out.resolve("same.jar"); try (java.util.zip.ZipOutputStream w = new java.util.zip.ZipOutputStream(Files.newOutputStream(pack)); var l = Files.walk(same)) { for (Path t : l.filter(Files::isRegularFile).toList()) { w.putNextEntry(new java.util.zip.ZipEntry(same.relativize(t).toString())); w.write(Files.readAllBytes(t)); } }
    for (String[][] g : new String[][][] {folds, others}) for (String[] f : g) { value("the same classes in a folder, " + f[0], mods, op, f[1], same.toString(), true); value("the same classes in a jar, " + f[0], mods, op, f[1], pack.toString(), true); }
    for (String[] f : folds) { value("the CommunityModules, " + f[0], mods, op, f[1], objs.toString(), true); }
    // A class of the user in TLC's package, whose methods have names of TLC's, and classes with the name of a module of TLC beside the specification.
    Path calc = out.resolve("calc"), near = out.resolve("near"); compile(calc, jar, "tlc2/module/Calc", "package tlc2.module; import tlc2.value.impl.*;\npublic class Calc {\n  static int i(final Value v) { return ((IntValue) v).val; }\n  public static Value Print(final Value a, final Value b) { return new TupleValue(a, IntValue.gen(i(b) + 1)); }\n  public static Value Len(final Value a) { return IntValue.gen(-i(a)); }\n  public static Value Cardinality(final Value a) { return IntValue.gen(i(a) + 7); }\n  public static Value IsFiniteSet(final Value a) { return IntValue.gen(i(a) % 5); }\n  public static Value PrintT(final Value a) { return new TupleValue(a); }\n  public static Value Assert(final Value a, final Value b) { return IntValue.gen(i(a) - 3 * i(b)); }\n  public static Value Head(final Value a) { return IntValue.gen(i(a) * 2); }\n}\n");
    Path tla = Files.writeString(out.resolve("Calc.tla"), "---- MODULE Calc ----\nPrint(a, b) == a\nLen(a) == 0\nCardinality(a) == 0\nIsFiniteSet(a) == TRUE\nPrintT(a) == TRUE\nAssert(a, b) == TRUE\nHead(a) == a\n====\n");
    for (String v : List.of("Print(n, n % 3)", "Len(n)", "Cardinality(n)", "IsFiniteSet(n)", "PrintT(n % 4)", "Assert(n, 2)", "Head(n)", "Len(Head(n)) + Cardinality(Assert(n, 1))")) value("in TLC's package, " + v, "Integers, Calc", "", v, calc.toString(), false, tla);
    compile(near, jar, "Sequences", "import tlc2.value.impl.*;\npublic class Sequences { public static Value Len(final Value s) { return IntValue.gen(3 - 2 * ((TupleValue) s.toTuple()).elems.length); } }\n"); compile(near, jar, "FiniteSets", "import tlc2.value.impl.*;\npublic class FiniteSets { public static Value Cardinality(final Value s) { return IntValue.gen(-1 - s.size()); } }\n");
    Path dots = out.resolve("dots"); compile(dots, jar, "tlc2/overrides/Dots", "package tlc2.overrides; import tlc2.value.impl.*;\npublic class Dots { @TLAPlusOperator(identifier = \"..\", module = \"Mine\", warn = false) public static Value DotDot(final Value a, final Value b) { return new SetCupValue(new SetEnumValue(new Value[] {a}, true), new SetEnumValue(new Value[] {b}, true)); } }\n"); compile(dots, jar + ":" + dots, "tlc2/overrides/TLCOverrides", "package tlc2.overrides;\npublic class TLCOverrides implements ITLCOverrides { public Class[] get() { return new Class[] {Dots.class}; } }\n"); Path mine = Files.writeString(out.resolve("Mine.tla"), "---- MODULE Mine ----\na .. b == {0, a, b}\n====\n");
    for (String v : List.of("Len(<<n, 1>>)", "IF Len(<<n, 1>>) < 0 THEN n ELSE 0", "Len(<<1, n, n>>) * n")) value("beside the specification, " + v, "Integers, Sequences", "", v, objs.toString(), false, near.resolve("Sequences.class"));
    for (String v : List.of("Cardinality({n, 1})", "IF Cardinality({n, n + 1}) < 0 THEN n ELSE 0", "Cardinality(0..(n % 5)) * n")) value("beside the specification, " + v, "Integers, FiniteSets", "", v, objs.toString(), false, near.resolve("FiniteSets.class"));
    for (String v : List.of("[x \\in 1 .. n |-> x]", "IF IsInjective([x \\in 1 .. (n + 2) |-> x]) THEN I!+(n, 1) ELSE 0", "[[x \\in 1 .. n |-> <<x, n>>] EXCEPT ![1] = 7]", "DOMAIN [x \\in 1 .. n |-> n]", "[1 .. n -> {n}]", "IF IsFiniteSet(DOMAIN [x \\in 1 .. n |-> n]) THEN n ELSE 0")) all.add(new Case("the user's .., " + v, "EXTENDS Mine, FiniteSets, Functions\nI == INSTANCE Integers\nVARIABLES n, r\nInit == n = 1 /\\ r = 0\nNext == n' = I!+(n, 1) /\\ r' = " + v.replace("(n + 2)", "I!+(n, 2)") + "\nInv == n # 600\n", "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nINVARIANT Inv\n", dots.toString(), false, List.of(mine)));
    Path twice = out.resolve("twice"); compile(twice, jar, "tlc2/overrides/Functions", fold("Functions", "for (final Value x : l) { r = call(op, x, call(op, x, r)); }", operator("Functions", "FoldFunction", "foldFunction(final OpValue op, final Value base, final Value f) { return go(op, base, members(((FunctionValue) f).getDomain(), f)); }")));
    for (int i = 6; i < a.length; i++) {
      String r = Path.of(a[i]).toAbsolutePath().toString(), n = "release " + Path.of(a[i]).getFileName(); if (!Files.exists(Path.of(r))) throw new IllegalStateException("no such file, and then DEPS would count: " + r); for (String[][] g : new String[][][] {folds, others}) for (String[] f : g) value(n + ", " + f[0], mods, op, f[1], r, true);
      value("the user's Functions in front of a release, " + n, mods, op, folds[0][1], twice + File.pathSeparator + r, false); value("the user's Functions in front of a release, as a condition, " + n, mods, op, "IF " + folds[0][1] + " % 2 = 0 THEN n ELSE 0 - n", twice + File.pathSeparator + r, false);
    }
    value("the user's Functions in front, FoldSeq", mods, op, folds[0][1], twice.toString(), false);
    ExecutorService x = Executors.newFixedThreadPool(a.length > 5 ? Integer.parseInt(a[5]) : 8); List<Future<String>> f = new ArrayList<>();
    for (Case c : all) f.add(x.submit(() -> { List<String> want = run(c, List.of(java, "-XX:+UseParallelGC", "-XX:TieredStopAtLevel=1"), null); StringBuilder b = new StringBuilder(); for (String how : HOW) { List<String> got = run(c, List.of(stla), how); if (got.equals(want)) continue; int i = 0; while (i < want.size() && i < got.size() && want.get(i).equals(got.get(i))) i++; b.append("  ").append(how.isEmpty() ? "by default" : how).append(": ").append(want.get(want.size() - 1)).append(" / ").append(got.get(got.size() - 1)).append(", ").append(i < want.size() ? want.get(i) : "-").append(" / ").append(i < got.size() ? got.get(i) : "-").append('\n'); } return b.toString(); }));
    int bad = 0; Map<String, Integer> kinds = new TreeMap<>(); for (int i = 0; i < f.size(); i++) { String s = f.get(i).get(); if (s.isEmpty()) continue; if (bad++ < 10) System.out.print("OTHER " + all.get(i).name + "\n" + s); kinds.merge(all.get(i).name.replaceAll(", way .*", ""), 1, Integer::sum); } x.shutdown();
    System.out.println(all.size() + " specifications, " + bad + " others " + (bad == 0 ? "" : kinds + " ") + "| states that the code did where all is known: " + code); boolean none = code.isEmpty(); for (long n : code.values()) none |= n == 0; if (none) System.out.println("where that is 0, this proves nothing about it"); if (bad > 0 || none) System.exit(1);
  }
}
