import java.io.*; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*; import java.util.stream.*;
import tla2sany.semantic.*; import tlc2.tool.*; import tlc2.tool.impl.*;
/**
 * Tried PROGRAM DEPS FOLDER...: which operators and kinds of values stand at which place in the models of these folders, and in how many of them code did the states. What nobody has ever tried is where old mistakes are: `FoldSet` in a constraint was wrong from the first version of the compiler on, and no list had a model with both.
 *
 * For each model TLC makes its tool, in a process of its own, and all that leads from a place (the initial predicate, the next-state relation, an invariant, a constraint, a VIEW, ...) counts: definitions, names of a LET, instances, and what the configuration puts in place of a constant. Then PROGRAM runs the model with code from the first state on and says how many states
 * code did (`-Dstla.compile.count`). A pair of an operator and a place only counts as tried if code did most states of a model that has it.
 *
 * It prints the pairs without such a model, and with `-Dtable=FILE` it writes the whole table: with code / all. The operators are those that TLC knows, those of its modules, and all of the CommunityModules in DEPS (`CommunityModules-deps.jar`, or that without the dependencies), whether a model has them or not. So a new one shows up as missing.
 * It ends with 1 if there is an operator that no model has at any place with code: so a new one needs a model. With `-Dmost=N` also if there are more than N pairs without one: for a list that may only get shorter.
 *
 *   java -cp OUT:tla2tools.jar:DEPS Tried ./stla DEPS tests/spec/found tests/spec/answers /tmp/crossed
 */
public class Tried {
  static final String[] PLACES = {"initial", "next", "invariant", "constraint", "action constraint", "property", "temporal", "VIEW", "ALIAS", "postcondition"};
  /** Names of TLC's own operators in its tree of a specification, as people write them. Those without one here are written as they are called. */
  static final Map<String, String> WRITTEN = new LinkedHashMap<>();
  static { String[] w = {"$SetEnumerate", "{a, b}", "$SubsetOf", "{x \\in S : P}", "$SetOfAll", "{e : x \\in S}", "$SetOfFcns", "[S -> T]", "$SetOfRcds", "[a : S]", "$CartesianProd", "S \\X T", "$FcnConstructor", "[x \\in S |-> e]", "$RcdConstructor", "[a |-> e]", "$FcnApply", "f[x]", "$RcdSelect", "r.a", "$Except", "EXCEPT", "@", "@", "$IfThenElse", "IF", "$Case", "CASE", "$BoundedExists", "\\E", "$BoundedForall", "\\A", "$BoundedChoose", "CHOOSE x \\in S", "$UnboundedChoose", "CHOOSE x", "$RecursiveFcnSpec", "f[x \\in S], that uses itself", "$NonRecursiveFcnSpec", "f[x \\in S]", "$Tuple", "<<a, b>>",
      "\\union", "\\cup", "\\intersect", "\\cap", "\\", "\\", "/=", "#", "=", "=", "\\in", "\\in", "\\notin", "\\notin", "\\subseteq", "\\subseteq", "SUBSET", "SUBSET", "UNION", "UNION", "DOMAIN", "DOMAIN", "\\land", "/\\", "\\lor", "\\/", "\\lnot", "~", "=>", "=>", "\\equiv", "<=>", "BOOLEAN", "BOOLEAN", "STRING", "STRING", "LET", "LET", "LAMBDA", "LAMBDA", "RECURSIVE", "RECURSIVE", "INSTANCE", "INSTANCE", "<-", "<-", "operator", "an operator as an argument", "ENABLED", "ENABLED", "'", "'", "UNCHANGED", "UNCHANGED"}; for (int i = 0; i < w.length; i += 2) WRITTEN.put(w[i], w[i + 1]); }
  /** Modules of TLC whose operators count. */ static final String[] MODULES = {"Naturals", "Integers", "Sequences", "FiniteSets", "Bags", "TLC", "TLCExt", "Randomization"};
  /** What depends on chance, the time or files, or only makes sense for somebody who looks at a run: nobody would compare it here. */ static final Pattern NOT = Pattern.compile("\\$UnboundedChoose|TLC!(JavaTime|RandomElement|TLCSet)|TLCExt!.*(GetAndSet|EvalDefinition|Trace|PickSuccessor|CounterExample|AssertError|TLCCache|TLCNoOp|TLCDefer).*|Randomization!.*|(IOUtils|CSV|CBOR|Json|ShiViz|HTML|SVG|GraphViz|DifferentialEquations|Statistics|VectorClocks)!.*|.*Theorems.*|TLC!Any|Bitwise!(And|Or|Xor|NotR)");
  /** Whether an operator can stand at a place at all. */ static boolean can(String f, int place) { return !f.equals("'") && !f.equals("UNCHANGED") || place == 1 || place == 4 || place == 5; }

  // ---------------------------------------------------------------- one model, in a process of its own

  static Set<String> out; static int at; static Tool tool; static IdentityHashMap<Object, Boolean> had; static Set<String> library = new HashSet<>();
  static void put(String f) { out.add(at + ":" + f); }
  static boolean known(ModuleNode m) { return m != null && (m.isStandard() || library.contains(m.getName().toString())); }
  /** What the configuration puts in place of a name. */ static void replaced(SymbolNode o) { Object v = tool.getSpecProcessor().getDefns().get(o.getName()); if (v instanceof OpDefNode && v != o) { put("<-"); go(((OpDefNode) v).getBody()); } }
  static void go(SemanticNode e) {
    if (e == null || had.put(e, true) != null) return;
    if (e instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) e; SymbolNode o = a.getOperator(); String n = o.getName().toString();
      if (o instanceof OpDefNode) { OpDefNode d = (OpDefNode) o; if (d.getKind() == ASTConstants.BuiltInKind) put(n); else if (known(d.getOriginallyDefinedInModuleNode())) put(d.getOriginallyDefinedInModuleNode().getName() + "!" + n); else { if (d.getInRecursive()) put("RECURSIVE"); go(d.getBody()); replaced(o); } } else if (o instanceof OpDeclNode && ((OpDeclNode) o).getKind() == ASTConstants.ConstantDeclKind) replaced(o);
      for (SemanticNode x : a.getArgs()) go(x); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) go(x); return;
    }
    if (e instanceof LetInNode) { put("LET"); go(((LetInNode) e).getBody()); return; } // its definitions count where somebody asks for them
    if (e instanceof SubstInNode) { put("INSTANCE"); for (Subst s : ((SubstInNode) e).getSubsts()) go(s.getExpr()); go(((SubstInNode) e).getBody()); return; }
    if (e instanceof OpArgNode) { SymbolNode o = ((OpArgNode) e).getOp(); if (o instanceof OpDefNode) { OpDefNode d = (OpDefNode) o; put(d.getName().toString().equals("LAMBDA") ? "LAMBDA" : "operator"); if (known(d.getOriginallyDefinedInModuleNode())) put(d.getOriginallyDefinedInModuleNode().getName() + "!" + d.getName()); else go(d.getBody()); } return; }
    if (e instanceof AtNode) { put("@"); return; } SemanticNode[] c = e.getChildren(); if (c != null) for (SemanticNode x : c) go(x);
  }
  static void place(int p, SemanticNode... l) { at = p; had = new IdentityHashMap<>(); for (SemanticNode e : l) go(e); }
  static ExprNode[] of(Action[] l) { ExprNode[] r = new ExprNode[l == null ? 0 : l.length]; for (int i = 0; i < r.length; i++) r[i] = l[i].pred instanceof ExprNode ? (ExprNode) l[i].pred : null; return r; }
  private static void one(String to, String name, String modules) throws Exception {
    library.addAll(List.of(modules.split(","))); tlc2.TLCGlobals.setNumWorkers(1); tlc2.util.FP64.Init(1); util.ToolIO.out = new PrintStream(OutputStream.nullOutputStream()); out = new TreeSet<>();
    try {
      tool = new FastTool(name, name, new util.SimpleFilenameToStream()); List<ExprNode> in = new ArrayList<>(); var v = tool.getInitStateSpec(); for (int i = 0; i < v.size(); i++) in.add((ExprNode) v.elementAt(i).pred); place(0, in.toArray(new ExprNode[0])); place(1, tool.getNextStateSpec() == null ? null : tool.getNextStateSpec().pred); place(2, of(tool.getInvariants())); place(3, tool.getModelConstraints());
      place(4, tool.getActionConstraints()); place(5, of(tool.getImpliedActions())); place(6, Stream.concat(Stream.of(of(tool.getTemporals())), Stream.of(of(tool.getImpliedTemporals()))).toArray(ExprNode[]::new)); place(7, tool.getViewSpec()); if (tool.hasAlias()) place(8, tool.getAliasSpec()); place(9, of(tool.getPostConditionSpecs()));
    } catch (Throwable t) { out.clear(); out.add("no tool: " + t.getClass().getSimpleName()); }
    Files.write(Path.of(to), out); System.exit(0);
  }

  // ---------------------------------------------------------------- all of them

  static String deps, program, modules;
  private static int run(List<String> c, Path in, Path to) throws Exception { Process p = new ProcessBuilder(c).directory(in.toFile()).redirectErrorStream(true).redirectOutput(to == null ? ProcessBuilder.Redirect.DISCARD : ProcessBuilder.Redirect.to(to.toFile())).start(); if (p.waitFor(60, TimeUnit.SECONDS)) return p.exitValue(); p.destroyForcibly().waitFor(); return -1; }
  /** What stands where in a model, and behind it "code" if code did most of its states. */
  private static List<String> model(Path d, String n) throws Exception {
    Path t = Files.createTempDirectory("tried"), o = t.resolve("out"), k = t.resolve("count"); try {
      run(List.of(System.getProperty("java.home") + "/bin/java", "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xss16m", "-Xmx1g", "-Djava.io.tmpdir=" + t, "-cp", d + File.pathSeparator + PATH, "Tried", "-one", o.toString(), n, modules), d, null); List<String> r = Files.exists(o) ? new ArrayList<>(Files.readAllLines(o)) : new ArrayList<>(List.of("no tool: late"));
      String own = Files.readString(d.resolve(n + ".tla"), java.nio.charset.StandardCharsets.ISO_8859_1).lines().filter(l -> l.startsWith("\\* options: ")).map(l -> l.substring(12)).findFirst().orElse(""); List<String> c = new ArrayList<>(List.of(program, "-Xss16m", "-Xmx2g", "-Djava.io.tmpdir=" + t, "-Dstla.compile.first=0", "-Dstla.compile.start=1", "-Dstla.compile.count=" + k, "-cp", d + File.pathSeparator + deps, "tlc2.TLC", "-workers", "1", "-noTE")); if (!own.isEmpty()) c.addAll(List.of(own.split(" "))); c.addAll(List.of("-metadir", t.resolve("m").toString(), n)); run(c, d, null);
      if (Files.exists(k)) for (String l : Files.readAllLines(k, java.nio.charset.StandardCharsets.ISO_8859_1)) { Matcher m = Pattern.compile("total: (\\d+) by code, (\\d+) with TLC, .* (\\d+) initial states by code").matcher(l); if (m.find() && Long.parseLong(m.group(1)) + Long.parseLong(m.group(3)) >= Math.max(1, Long.parseLong(m.group(2)))) r.add("code"); } return r;
    } finally { try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
  }
  private static final String PATH = String.join(File.pathSeparator, Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(x -> Path.of(x).toAbsolutePath().toString()).toList());
  private static String written(String f) { return WRITTEN.getOrDefault(f, f.substring(f.indexOf('!') + 1)); }
  public static void main(String[] a) throws Exception {
    if (a[0].equals("-one")) { one(a[1], a[2], a[3]); return; } program = Path.of(a[0]).toAbsolutePath().toString(); deps = Path.of(a[1]).toAbsolutePath().toString(); Map<String, int[][]> all = new LinkedHashMap<>(); for (String f : WRITTEN.keySet()) all.put(f, new int[PLACES.length][2]);
    // All operators of the modules, whether somebody has them or not.
    List<String> mine = new ArrayList<>(); try (FileSystem z = FileSystems.newFileSystem(Path.of(deps)); Stream<Path> w = Files.walk(z.getPath("/"))) { for (Path p : w.filter(q -> q.toString().endsWith(".tla")).sorted().toList()) mine.add(p.getFileName().toString().replace(".tla", "")); } modules = String.join(",", mine); Path t = Files.createTempDirectory("tried"); Files.writeString(t.resolve("Every.tla"), "---- MODULE Every ----\n====\n");
    List<String> bases = new ArrayList<>(List.of(MODULES)); bases.addAll(mine); util.ToolIO.out = new PrintStream(OutputStream.nullOutputStream()); String dir = System.getProperty("java.io.tmpdir"); for (String b : bases) { if (NOT.matcher(b + "!x").matches()) continue; Path f = t.resolve("Has" + b + ".tla"); Files.writeString(f, "---- MODULE Has" + b + " ----\nEXTENDS " + b + "\n====\n"); var spec = new tla2sany.modanalyzer.SpecObj(f.toString(), new util.SimpleFilenameToStream(t.toString())); try { tla2sany.drivers.SANY.frontEndMain(spec, f.toString(), util.ToolIO.out); } catch (Throwable x) { continue; } ModuleNode m = spec.getExternalModuleTable().getModuleNode(util.UniqueString.of(b)); if (m == null) continue; for (OpDefNode o : m.getOpDefs()) if (o.getKind() == ASTConstants.UserDefinedOpKind && !o.isLocal() && o.getOriginallyDefinedInModuleNode() == m && !NOT.matcher(b + "!" + o.getName()).matches()) all.put(b + "!" + o.getName(), new int[PLACES.length][2]); }
    try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", Math.max(1, Runtime.getRuntime().availableProcessors() / 2))); List<Future<List<String>>> l = new ArrayList<>(); for (int i = 2; i < a.length; i++) { Path d = Path.of(a[i]).toAbsolutePath(); try (Stream<Path> w = Files.list(d)) { for (Path p : w.filter(q -> q.toString().endsWith(".cfg")).sorted().toList()) { String n = p.getFileName().toString().replace(".cfg", ""); if (Files.exists(d.resolve(n + ".tla"))) l.add(x.submit(() -> model(d, n))); } } }
    int models = 0, code = 0, none = 0; for (Future<List<String>> f : l) { List<String> r = f.get(); models++; if (!r.isEmpty() && r.get(0).startsWith("no tool")) { none++; continue; } boolean did = r.remove("code"); if (did) code++; for (String s : r) { int[][] q = all.get(s.substring(s.indexOf(':') + 1)); if (q == null) continue; int p = Integer.parseInt(s.substring(0, s.indexOf(':'))); q[p][1]++; if (did) q[p][0]++; } } x.shutdown();
    List<String> nowhere = new ArrayList<>(); for (var e : all.entrySet()) if (!NOT.matcher(e.getKey()).matches() && Arrays.stream(e.getValue()).allMatch(q -> q[0] == 0)) nowhere.add(e.getKey().contains("!") ? e.getKey() : written(e.getKey())); int pairs = 0, never = 0, without = 0; for (int p = 0; p < PLACES.length; p++) { List<String> no = new ArrayList<>(); for (var e : all.entrySet()) { if (!can(e.getKey(), p)) continue; pairs++; if (e.getValue()[p][0] > 0) continue; never++; if (e.getValue()[p][1] > 0) without++; no.add(written(e.getKey()) + (e.getValue()[p][1] > 0 ? " (only without code)" : "")); } System.out.println(PLACES[p] + ": " + (no.isEmpty() ? "everything" : no.size() + " never with code: " + String.join(", ", no))); }
    if (System.getProperty("table") != null) { StringBuilder b = new StringBuilder("operator\tmodule\t" + String.join("\t", PLACES) + "\n"); for (var e : all.entrySet()) { b.append(written(e.getKey())).append('\t').append(e.getKey().contains("!") ? e.getKey().substring(0, e.getKey().indexOf('!')) : ""); for (int[] q : e.getValue()) b.append('\t').append(q[0]).append('/').append(q[1]); b.append('\n'); } Files.writeString(Path.of(System.getProperty("table")), b); }
    System.out.println(models + " models, " + code + " of them with code for most states, " + none + " without a tool. " + pairs + " pairs of " + all.size() + " operators and " + PLACES.length + " places: " + never + " never with code, in " + without + " of these there are models"); System.out.println(nowhere.isEmpty() ? "Every operator has a model." : "OPERATORS WITHOUT A MODEL: " + String.join(", ", nowhere)); System.exit(!nowhere.isEmpty() || never > Integer.getInteger("most", Integer.MAX_VALUE) || code == 0 ? 1 : 0);
  }
}
