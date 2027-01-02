import java.nio.file.*; import java.util.*; import java.util.function.*;
/**
 * Formulas DIR SEED COUNT: temporal formulas that are put together at random from all forms that TLC can do, on a small graph with circles in it: `[]`, `<>`, `~>`, `[]<>`, `<>[]`, `[][A]_v`, `[]<><<A>>_v`, `<>[][A]_v`, WF and SF, with /\, \/, =>, ~, \A, \E, IF and LET around them and inside of them.
 * They are properties, one to three of them, and parts of the specification (fairness, `[]<>P`, `<>[]P`, a name that stands for both). A property can be there itself, behind names, as an operator with a parameter that stands for an expression with a prime, in an instance whose variables are other ones or expressions, or put in place of another definition by the configuration file.
 *
 * About 60 % of the models have a counterexample, which has to be TLC's, state by state. In a third of them `n` goes through a random graph. DIR/list.txt says what each model has, for `Moments.java` and `Gaps.java`:
 *
 *   java tests/spec/Formulas.java /tmp/formulas 1 4000
 *   java tests/spec/Moments.java tla2tools.jar ./stla CommunityModules-deps.jar /tmp/formulas begin middle usual
 *   java tests/spec/Gaps.java /tmp/formulas by has1 has2
 *
 * What `Temporal.java` has and this doesn't: predicates that fail or print, symmetry, and larger specifications.
 */
public class Formulas {
  final Random r; final String name; final Path dir; final List<String> defs = new ArrayList<>(), cfg = new ArrayList<>(); final TreeSet<String> has = new TreeSet<>(); int fresh, top; String by = "itself";
  Formulas(final Random r, final String n, final Path d) { this.r = r; name = n; dir = d; } boolean p(final int n) { return r.nextInt(n) == 0; } String of(final String... l) { return l[r.nextInt(l.length)]; } int to(final int n) { return r.nextInt(n + 1); }

  static final String[] VARS = {"n", "m", "pc", "f", "q"};
  /** What stands for a variable of the specification, here or in the module of an instance. */ private static final UnaryOperator<String> HERE = x -> x;
  private String num(final UnaryOperator<String> v) { return of(v.apply("n"), v.apply("m"), v.apply("f") + "[1]", "Len(" + v.apply("q") + ")"); }

  // ---------------------------------------------------------------- about a state, and about a step

  String state(final UnaryOperator<String> v, final int deep) {
    if (deep > 0 && p(3)) return "(" + state(v, deep - 1) + of(" /\\ ", " \\/ ", " => ") + state(v, deep - 1) + ")"; if (p(8)) return "(~" + state(v, 0) + ")";
    switch (r.nextInt(6)) {
      case 0: return "(" + num(v) + of(" = ", " # ", " < ", " > ", " <= ") + to(top) + ")"; case 1: return "(" + v.apply("pc") + " = \"" + of("a", "b", "c") + "\")"; case 2: return "(" + num(v) + " % 2 = " + r.nextInt(2) + ")";
      case 3: return "(" + num(v) + " \\in {" + to(top) + ", " + to(top) + "})"; case 4: return "(\\E i9 \\in 1..2 : " + v.apply("f") + "[i9] = " + r.nextInt(3) + ")"; default: return "(" + v.apply("q") + " = <<>>)";
    }
  }
  String step(final UnaryOperator<String> v, final int deep) {
    if (deep > 0 && p(3)) return "(" + step(v, deep - 1) + of(" /\\ ", " \\/ ") + (p(2) ? step(v, deep - 1) : state(v, 0)) + ")"; final String x = v.apply(of("n", "m")), y = "(" + x + ")'", pc = "(" + v.apply("pc") + ")'";
    switch (r.nextInt(7)) {
      case 0: return "(" + y + " = " + x + " + 1)"; case 1: return "(" + y + " # " + x + ")"; case 2: return "(" + y + " > " + x + ")"; case 3: return "(" + pc + " = \"" + of("a", "b", "c") + "\")"; case 4: return "((" + v.apply("f") + ")' = " + v.apply("f") + ")";
      case 5: return "(" + y + " < " + to(top) + ")"; default: return "(" + state(v, 0) + " /\\ " + pc + " # " + v.apply("pc") + ")";
    }
  }
  private String all(final UnaryOperator<String> v) { final StringJoiner j = new StringJoiner(", ", "<<", ">>"); for (final String x : VARS) j.add(v.apply(x)); return j.toString(); }
  /** What stands behind `_`. */ private String subscript(final UnaryOperator<String> v) { return p(3) ? all(v) : of(all(v), v.apply("n"), v.apply("m"), v.apply("pc"), "<<" + v.apply("n") + ", " + v.apply("pc") + ">>"); }

  // ---------------------------------------------------------------- about a behavior

  String formula(final UnaryOperator<String> v, final int deep) {
    switch (r.nextInt(deep > 0 ? 17 : 9)) {
      case 0: has.add("always"); return "[]" + state(v, 1); case 1: has.add("eventually"); return "<>" + state(v, 1); case 2: has.add("infinitely"); return "[]<>" + state(v, 1); case 3: has.add("stays"); return "<>[]" + state(v, 1);
      case 4: has.add("leads"); return "(" + state(v, 1) + " ~> " + state(v, 1) + ")"; case 5: has.add("step"); return "[][" + step(v, 1) + "]_" + subscript(v); case 6: has.add("steps"); return "[]<><<" + step(v, 1) + ">>_" + subscript(v); case 7: has.add("laststeps"); return "<>[][" + step(v, 1) + "]_" + subscript(v);
      // Fairness only of steps that say what becomes of all variables: TLC wants that.
      case 8: if (v != HERE) { has.add("eventually"); return "<>" + state(v, 1); } has.add("fairness"); { final String a = of("Next", "A1", "A2", "A3", "A4"); return of("WF", "SF") + "_" + of("vars", all(v)) + "(" + (p(2) ? a : a + " /\\ " + state(v, 0)) + ")"; }
      case 9: has.add("and"); return "(" + formula(v, deep - 1) + " /\\ " + formula(v, deep - 1) + ")"; case 10: has.add("or"); return "(" + formula(v, deep - 1) + " \\/ " + formula(v, deep - 1) + ")"; case 11: has.add("implies"); return "(" + formula(v, 0) + " => " + formula(v, 0) + ")"; case 12: has.add("not"); return "~(" + of("[]", "<>", "[]<>", "<>[]") + state(v, 1) + ")";
      case 13: { has.add("nested"); final String a = state(v, 1), b = state(v, 1); return of("[](" + a + " => <>" + b + ")", "[](" + a + " \\/ []" + b + ")", "<>(" + a + " /\\ []" + b + ")", "[]<>(" + a + " /\\ <>" + b + ")", "<>[](" + a + " => <>" + b + ")", "[](" + a + " => []" + b + ")"); }
      case 14: {
        has.add("forall"); final String i = "i" + ++fresh; final String[][] l = {{v.apply("pc"), "{\"a\", \"c\"}"}, {v.apply("pc"), "{\"b\", \"c\"}"}, {v.apply("n"), "1..2"}, {v.apply("m"), "{0, 2}"}, {"Len(" + v.apply("q") + ")", "0..1"}}; final String[] x = l[r.nextInt(l.length)]; final String a = x[0], b = state(v, 0);
        return "(\\A " + i + " \\in " + x[1] + " : " + of("[]<>(" + a + " # " + i + ")", "((" + a + " = " + i + ") ~> " + b + ")", "[](" + a + " # " + i + " \\/ <>" + b + ")", "<>[](" + a + " # " + i + ")", "((" + a + " = " + i + ") ~> (" + a + " # " + i + "))", "[]<><<" + step(v, 0) + " /\\ " + a + " # " + i + ">>_" + subscript(v)) + ")";
      }
      case 15: { has.add("exists"); final String i = "i" + ++fresh, f = v.apply("f") + "[" + i + "]"; return "(\\E " + i + " \\in 1..2 : " + of("<>(" + f + " = 1)", "[]<>(" + f + " = 0)", "<>[](" + f + " = 0)") + ")"; }
      default: has.add("other"); return of("(IF " + state(v, 0) + " THEN TRUE ELSE <>" + state(v, 1) + ")", "(LET w9 == " + state(v, 1) + " IN []<>w9)", v == HERE ? "[](ENABLED A" + (1 + r.nextInt(4)) + " \\/ " + state(v, 1) + ")" : "[]" + state(v, 1));
    }
  }
  /** One property, and how it's reached. */
  String property(final int i, final boolean first) throws Exception {
    final int deep = new int[] {0, 1, 1, 2, 3}[r.nextInt(5)]; final String way; final String pro = "Pro" + i;
    switch (r.nextInt(7)) {
      case 0: {
        way = "instance"; final String m = name + "M" + i; final String[] with = {"vn <- " + of("m", "n + 1", "n"), "vm <- " + of("n", "m", "n + m"), "vpc <- " + of("pc", "IF n = 1 THEN \"a\" ELSE pc"), "vf <- f", "vq <- q"};
        Files.writeString(dir.resolve(m + ".tla"), "---- MODULE " + m + " ----\nEXTENDS Naturals, Sequences\nVARIABLES vn, vm, vpc, vf, vq\nF1 == " + formula(x -> "v" + x, deep) + "\n====\n"); defs.add("I" + i + " == INSTANCE " + m + " WITH " + String.join(", ", with) + "\n" + pro + " == I" + i + "!F1"); break;
      }
      case 1: way = "name"; defs.add("Fo" + i + " == " + formula(HERE, deep) + "\nFu" + i + " == Fo" + i + "\n" + pro + " == Fu" + i); break;
      case 2: way = "argument"; has.add("step"); defs.add("Fo" + i + "(x8) == " + of("[]<>(x8 # 1)", "<>(x8 = 1)", "((x8 = 1) ~> (x8 # 1))", "[](x8 < " + top + ")", "<>[](x8 = 0)", "[][x8' >= x8]_x8") + "\n" + pro + " == Fo" + i + "(" + of("n", "m", "n + m", "Len(q)", "f[1]") + ")"); break;
      case 3: way = "configuration"; defs.add(pro + " == TRUE\nReal" + i + " == " + formula(HERE, deep)); cfg.add("CONSTANT " + pro + " <- Real" + i); break; default: way = "itself"; defs.add(pro + " == " + formula(HERE, deep));
    }
    if (first) by = way; return pro;
  }

  // ---------------------------------------------------------------- a model

  /** What belongs to the specification beside the steps, by its number. */ static final String[] PARTS = {"none", "weak", "weaks", "strong", "quantified", "infinitely", "named"};
  private List<String> parts(final int c) {
    switch (c) {
      case 1: return List.of("WF_vars(Next)"); case 2: return List.of("WF_vars(A1)", "WF_vars(A2)"); case 3: return List.of("SF_vars(A" + (1 + r.nextInt(4)) + ")", "WF_vars(Next)"); case 4: return List.of("\\A i8 \\in 1..2 : WF_vars(" + of("IF i8 = 1 THEN A1 ELSE A3", "A4 /\\ pc # \"c\" /\\ i8 > 0") + ")");
      case 5: return p(2) ? List.of("[]<>" + state(HERE, 0), "WF_vars(Next)") : List.of("[]<>" + state(HERE, 0)); case 6: defs.add("Fair == " + of("WF_vars(Next) /\\ SF_vars(A3)", "\\A i7 \\in {1, 2} : SF_vars(A2 /\\ n # i7)", "<>[]" + state(HERE, 0))); return List.of("Fair"); default: return List.of();
    }
  }
  /** Writes one, and says what it has. */
  String write() throws Exception {
    top = new int[] {3, 5, 9, 22}[r.nextInt(4)]; final int c = r.nextInt(PARTS.length); final List<String> fair = parts(c), pro = new ArrayList<>(); final boolean graph = p(3), view = p(5), limit = p(6), many = p(4); final StringBuilder go = new StringBuilder();
    for (int i = 0; graph && i <= top; i++) { go.append(i == 0 ? "" : " [] ").append("n = ").append(i).append(" -> {"); for (int j = new int[] {1, 1, 2, 3}[r.nextInt(4)]; j > 0; j--) go.append(to(top)).append(j > 1 ? ", " : "}"); }
    final String steps = "A1 == " + (graph ? "n' \\in (CASE " + go + ")" : "n' = (n + 1) % " + (top + 1)) + " /\\ UNCHANGED <<m, pc, f, q>>\nA2 == pc = \"" + of("a", "b") + "\" /\\ m' = (m + 1) % " + (2 + r.nextInt(2)) + " /\\ pc' = \"" + of("b", "c") + "\" /\\ UNCHANGED <<n, f, q>>\nA3 == pc # \"a\" /\\ pc' = \"" + of("a", "c", "a") + "\" /\\ f' = [f EXCEPT ![" + of("1", "2", "1 + (n % 2)") + "] = 1 - @] /\\ UNCHANGED <<n, m, q>>\n"
      + "A4 == /\\ " + state(HERE, 0) + "\n      /\\ q' = IF q = <<>> THEN <<n % 2>> ELSE Tail(q)\n      /\\ UNCHANGED <<n, m, f>> /\\ pc' = \"" + of("a", "b", "c") + "\"\nNext == A1 \\/ A2 \\/ A3 \\/ A4\n";
    for (int i = 1, k = new int[] {1, 1, 2, 3}[r.nextInt(4)]; i <= k; i++) pro.add(property(i, i == 1));
    Files.writeString(dir.resolve(name + ".tla"), "---- MODULE " + name + " ----\nEXTENDS Naturals, Sequences, TLC\nVARIABLES n, m, pc, f, q\nvars == <<n, m, pc, f, q>>\nInit == " + (many ? "n \\in 0.." + top + " /\\ m \\in 0..1" : "n = 0 /\\ m = 0") + " /\\ pc = \"a\" /\\ f = [i9 \\in 1..2 |-> 0] /\\ q = <<>>\n" + steps + String.join("\n", defs) + "\nSpec == Init /\\ [][Next]_vars" + (fair.isEmpty() ? "" : " /\\ " + String.join(" /\\ ", fair)) + "\nSee == <<n, m, pc, f>>\nCon == n + m < " + (top + 1) + "\nInv == n < 99\n====\n");
    Files.writeString(dir.resolve(name + ".cfg"), "SPECIFICATION Spec\nPROPERTY " + String.join(" ", pro) + "\nCHECK_DEADLOCK FALSE\n" + String.join("\n", cfg) + "\n" + (view ? "VIEW See\n" : "") + (limit ? "CONSTRAINT Con\n" : "") + (p(3) ? "INVARIANT Inv\n" : ""));
    // Two of the things that it has, for the list of gaps.
    final List<String> l = new ArrayList<>(has); Collections.shuffle(l, r); final String a = l.get(0), b = l.size() > 1 ? l.get(1) : "-"; return name + " by=" + by + " has1=" + (a.compareTo(b) < 0 || b.equals("-") ? a : b) + " has2=" + (a.compareTo(b) < 0 || b.equals("-") ? b : a) + " part=" + PARTS[c] + " view=" + (view ? "hides" : "-") + " constraint=" + (limit ? "some" : "-") + " start=" + (many ? "many" : "one") + " graph=" + (graph ? "random" : "circle") + "\n";
  }
  public static void main(final String[] a) throws Exception {
    final Path dir = Path.of(a[0]); Files.createDirectories(dir); final long seed = Long.parseLong(a[1]); final int count = Integer.parseInt(a[2]); final StringBuilder list = new StringBuilder();
    for (int k = 0; k < count; k++) { final String n = "Fo" + seed + "x" + k; list.append(new Formulas(new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L), n, dir).write()); } Files.writeString(dir.resolve("list.txt"), list); System.out.println(count + " models");
  }
}
