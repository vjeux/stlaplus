import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
/**
 * Viewed DIR SEED COUNT: models whose VIEW goes through a set as TLC holds it, and where somebody lists that set after TLC has taken the fingerprint. TLC works the view out once. Who works it out again later can find something else in the same state: `FoldSet` meets a member of both sides of a \cup twice in what was written, and once in the list.
 *
 * It takes two states for that, one from before the code takes over and one from behind it. The set of the first one is a union whose sides have members in common. The view of the second one is what the view of the first one becomes once its set is listed: it has a plain set with the value that the list of that union gives, and the view counts its states modulo a number. So whoever works out the views
 * of the first states again takes the second one for known, and an invariant that only this one violates is lost. In some models both are there already when the code takes over, in some nobody lists the set, and in some there is a SYMMETRY: then TLC lists a set or not, as the variables in front of it come out.
 *
 * Every second model, those with an odd number, has a temporal property and a small graph with a set of its own at each place. TLC asks the property about all next states before it takes the fingerprints for its graph, and that can list their sets. So its graph can know a state by another fingerprint than the search does: then the run ends with "Failed to recover the next state from its
 * fingerprint", or TLC finds other behaviors than there are. Whoever keeps a graph of their own has to find the same.
 * In a third of these the view leaves the set out. Then nothing lists it for the fingerprint, and the property, the fairness condition or a constraint asks the folds: the same question about the same state can have two answers, one before something has listed the set and one behind that.
 *
 * Then `Output.java` with the CommunityModules behind TLC's jar, like `Raw.java`. Of 600 models with seed 1, 1.56.0 has about one in five wrong as most people start it, and in half of these a violated invariant is missing.
 */
public class Viewed {
  /** What the view asks about the set `t`, and what comes out of a list of its members. */
  private record Fold(String text, java.util.function.ToIntFunction<List<int[]>> of) { }
  private static final Fold[] FOLDS = {
    new Fold("FoldSet(LAMBDA x, y : x.b + y, 0, t)", l -> l.stream().mapToInt(x -> x[1]).sum()), new Fold("ReduceSet(LAMBDA x, y : y + x.a + 1, t, 0)", l -> l.stream().mapToInt(x -> x[0] + 1).sum()), new Fold("FoldSet(LAMBDA x, y : y + 1, 0, t)", List::size),
    new Fold("MapThenFoldSet(LAMBDA x, y : x + y, 0, LAMBDA x : x.a + x.b, LAMBDA z : CHOOSE x \\in z : TRUE, t)", l -> l.stream().mapToInt(x -> x[0] + x[1]).sum()), new Fold("FoldFunction(LAMBDA x, y : x + y, 0, [x \\in t |-> x.b + 1])", l -> l.stream().mapToInt(x -> x[1] + 1).sum()),
    new Fold("FoldFunctionOnSet(LAMBDA x, y : x + y, 0, [x \\in t |-> x.a + 2], t)", l -> l.stream().mapToInt(x -> x[0] + 2).sum())};
  /** What gives the same for the list as for what was written: for these the store may work. Here the second set has the same members as the first one. */
  private static final String[] SAME = {"Cardinality(t)", "t", "SetToSeq(t)", "{x.b : x \\in t}", "{x \\in t : x.b = 1}", "CHOOSE x \\in t \\cup {[a |-> 9, b |-> 9]} : TRUE", "SortSeq(SetToSeq(t), LAMBDA x, y : x.b > y.b)", "kSubset(1, t)", "Quantify(t, LAMBDA x : x.b = 1)", "\\E x \\in t : x.a = 2", "FoldSet(LAMBDA x, y : IF y = {} THEN {x} ELSE y, {}, t)", "FoldSet(LAMBDA x, y : Append(y, x), <<>>, t)", "ToString(t)"};
  /** Who lists the set, and who doesn't. */
  private static final String[] LISTS = {"t # {} \\/ n = 0", "t = t", "Cardinality(t) < 99", "t \\in {t, {}}", "ToString(t) # \"\"", "\\A x \\in t : x.a < 9", "TRUE"};

  private final Random r; private Viewed(long s) { r = new Random(s * 0x9E3779B97F4A7C15L); r.nextInt(); }
  private int of(int a, int b) { return a + r.nextInt(b - a + 1); }
  private List<Integer> few() { List<Integer> l = new ArrayList<>(List.of(0, 1, 2, 3)); Collections.shuffle(l, r); return l.subList(0, of(1, 3)); }
  private static String set(List<Integer> l) { return "{" + l.stream().map(String::valueOf).collect(Collectors.joining(", ")) + "}"; }
  private static String records(Collection<Integer> l) { return "{" + l.stream().map(k -> "[a |-> " + k / 4 + ", b |-> " + k % 4 + "]").collect(Collectors.joining(", ")) + "}"; }
  private static List<int[]> members(Collection<Integer> l) { List<int[]> r = new ArrayList<>(); for (int k : l) r.add(new int[] {k / 4, k % 4}); return r; }

  private String[] model(String name) {
    String one, two; TreeSet<Integer> x, y;
    do { List<Integer> a = few(), b = few(), c = few(), d = few(); one = "[a : " + set(a) + ", b : " + set(b) + "]"; two = "[a : " + set(c) + ", b : " + set(d) + "]"; x = new TreeSet<>(); y = new TreeSet<>(); for (int i : a) for (int j : b) x.add(4 * i + j); for (int i : c) for (int j : d) y.add(4 * i + j); } while (Collections.disjoint(x, y));
    x.addAll(y); boolean equal = r.nextInt(4) == 0; Fold f = FOLDS[r.nextInt(FOLDS.length)]; String view = equal ? SAME[r.nextInt(SAME.length)] : f.text; int value = f.of.applyAsInt(members(x)); Collection<Integer> plain = x;
    // Mostly another set with the same value.
    for (int i = 0; i < 200 && !equal; i++) { TreeSet<Integer> c = new TreeSet<>(); for (int k = of(1, 7); k > 0; k--) c.add(r.nextInt(16)); if (f.of.applyAsInt(members(c)) == value) { plain = c; break; } }
    boolean all = r.nextInt(5) == 0, same = r.nextInt(5) == 0; int first = of(3, 40), few = all ? of(20, 60) : of(340, 385), n = few + of(first, first + 30), bad = few + of(1, Math.min(first, n - few)); if (all) first = Math.min(first, few);
    String t = "---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, FiniteSetsExt, SequencesExt, Functions, Folds, TLC\n" + (same ? "CONSTANTS a, b\nSym == Permutations({a, b})\n" : "") + "VARIABLES n, i, t" + (same ? ", m" : "") + "\n"
      + "Look == <<n, IF n = 0 \\/ i <= " + few + " THEN i ELSE i - " + few + ", " + view + ">>\n"
      + "Init == n = 0 /\\ i \\in 1.." + n + " /\\ t = {}" + (same ? " /\\ m \\in {a, b}" : "") + "\nNext == n < " + (all ? of(1, 12) : 1) + " /\\ n' = n + 1 /\\ i' = i /\\ t' = (IF i <= " + first + " THEN " + one + " \\cup " + two + " ELSE " + records(plain) + ")" + (same ? " /\\ m' \\in {a, b}" : "") + "\n"
      + "Lists == " + LISTS[r.nextInt(LISTS.length)] + "\nInv == ~(n = 1 /\\ i = " + bad + ")\n====\n";
    return new String[] {t, "INIT Init\nNEXT Next\nVIEW Look\nINVARIANT Lists\n" + (r.nextInt(2) == 0 ? "INVARIANT Inv\n" : "") + (same ? "SYMMETRY Sym\nCONSTANTS a = a\nb = b\n" : "") + "CHECK_DEADLOCK FALSE\n"};
  }

  /** Sets with the members (0, 0), (0, 1), (2, 1) or some of them, plain and as unions in which a member stands on both sides. */
  private static final String[] SETS = {"{}", "{[a |-> 0, b |-> 1]}", "{[a |-> 0, b |-> 0], [a |-> 0, b |-> 1]}", "{[a |-> 0, b |-> 0], [a |-> 0, b |-> 1], [a |-> 2, b |-> 1]}", "{[a |-> 0, b |-> 0], [a |-> 0, b |-> 1], [a |-> 2, b |-> 1], [a |-> 3, b |-> 3]}", "[a : {2, 0}, b : {1}] \\cup [a : {0}, b : {0, 1}]", "[a : {0}, b : {0, 1}] \\cup [a : {0, 2}, b : {1}]", "[a : {0}, b : {0, 1}] \\cup [a : {0}, b : {1}]",
    "[a : {0}, b : {1}] \\cup [a : {0}, b : {1}]", "UNION {[a : {0}, b : {1, 0}], [a : {0, 2}, b : {0}]}", "([a : {0, 2}, b : {0}] \\cup [a : {0}, b : {0, 1}]) \\cup [a : {2}, b : {0}]"};
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** What a property asks, where nobody has listed the set before: twice the same, with something in between that lists it, or only once. */
  private String asks(int p) { String a = one(p), b = one(p); return of(a, "(" + a + " /\\ " + b + ")", "(" + a + " \\/ " + b + ")", "(" + a + " => " + b + ")", "(" + a + " /\\ " + b + " /\\ " + one(p) + ")"); }
  private String one(int p) { return r.nextInt(6) == 0 ? "n = " + r.nextInt(p) : r.nextInt(3) == 0 ? of("Cardinality(t) < " + of(1, 9), "t = t", "t # {}", "t \\in {t, {}}") : r.nextInt(2) == 0 ? FOLDS[2].text + of(" = 3", " = 4", " = 2", " < 4", " > 2", " > 3") : FOLDS[0].text + of(" = 2", " = 3", " = 1", " > 2"); }
  private boolean hidden; private String test(int p) { return hidden ? asks(p) : of("n = " + r.nextInt(p), "n # " + r.nextInt(p), "n < " + of(1, p - 1), "Cardinality(t) = " + of(0, 4), "Cardinality(t) < " + of(1, 4), FOLDS[2].text + of(" = 3", " = 4", " < 4", " > 2"), "r = 1", "[a |-> 2, b |-> 1] \\in t", "t = {}"); }
  /** A graph with a temporal property. */
  private String[] graph(String name) {
    int p = of(3, 7); String[] sets = new String[p]; for (int i = 0; i < p; i++) sets[i] = of(SETS); TreeSet<Integer> steps = new TreeSet<>(); for (int i = 0; i < p; i++) steps.add(10 * i + (i + 1) % p); for (int i = of(0, 4); i > 0; i--) steps.add(10 * r.nextInt(p) + r.nextInt(p)); boolean same = r.nextInt(8) == 0; hidden = r.nextInt(3) == 0;
    String fold = of(FOLDS[0].text, FOLDS[2].text, "FoldSet(LAMBDA x, y : Append(y, x.a), <<>>, t)", "FoldFunction(LAMBDA x, y : x + y, 0, [x \\in t |-> x.b + 1])", "Cardinality(t)"), view = of("n, ", "n, ", "n % 2, ", "n % 3, ", "IF n < 2 THEN 0 ELSE n, ", hidden ? "r, " : "", "n, r, "); if (hidden) fold = "0";
    String goal = switch (r.nextInt(8)) { case 0 -> "<>(" + test(p) + ")"; case 1 -> "[]<>(" + test(p) + ")"; case 2 -> "<>[](" + test(p) + ")"; case 3 -> "(" + test(p) + ") ~> (" + test(p) + ")"; case 4 -> "[]((" + test(p) + ") => <>(" + test(p) + "))"; case 5 -> "<>[](" + test(p) + ") \\/ []<>(" + test(p) + ")"; case 6 -> "[]<><<" + test(p) + ">>_vars"; default -> "<>[][" + test(p) + "]_vars"; };
    String fair = of("WF_vars(Next)", "WF_vars(Next)", "SF_vars(Next)", "WF_vars(Next) /\\ SF_vars(Next /\\ " + test(p) + ")", "TRUE"), con = hidden && r.nextInt(3) == 0 ? of("Cardinality(t) < 9", FOLDS[2].text + " < 99", FOLDS[2].text + " # 3 \\/ n # 2") : ""; if (hidden && r.nextBoolean()) fair = of("WF", "SF") + "_vars(Next /\\ " + asks(p) + ")"; String lists = of("TRUE", "TRUE", "Cardinality(t) < 9", "t = t", "t \\in {t, {}}"), at = of("At(x[2])", "At(x[2])", "At(n')", "At(x[2]) \\cup {}"); StringJoiner c = new StringJoiner(" [] "), e = new StringJoiner(", "); for (int i = 0; i < p; i++) c.add("k = " + i + " -> " + sets[i]); for (int x : steps) e.add("<<" + x / 10 + ", " + x % 10 + ">>");
    return new String[] {"---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, Sequences, FiniteSetsExt, Functions, TLC\n" + (same ? "CONSTANTS a, b\nSym == Permutations({a, b})\n" : "") + "VARIABLES n, r, t" + (same ? ", m" : "") + "\nvars == <<n, r, t" + (same ? ", m" : "") + ">>\nLook == <<" + view + fold + ">>\nAt(k) == CASE " + c + "\nSteps == {" + e + "}\n"
      + "Init == n = 0 /\\ r = 0 /\\ t = " + sets[0] + (same ? " /\\ m \\in {a, b}" : "") + "\nNext == \\E x \\in Steps : x[1] = n /\\ n' = x[2] /\\ r' " + of("= 0", "= 0", "\\in 0..1") + " /\\ t' = " + at + (same ? " /\\ m' \\in {a, b}" : "") + "\nLists == " + lists + (con.isEmpty() ? "" : "\nCon == " + con) + "\nSpec == Init /\\ [][Next]_vars /\\ " + fair + "\nGoal == " + goal + "\n====\n",
      "SPECIFICATION Spec\nVIEW Look\nPROPERTY Goal\nINVARIANT Lists\n" + (con.isEmpty() ? "" : "CONSTRAINT Con\n") + (same ? "SYMMETRY Sym\nCONSTANTS a = a\nb = b\n" : "") + "CHECK_DEADLOCK FALSE\n"};
  }

  public static void main(String[] a) throws Exception {
    Path d = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int i = 0; i < count; i++) { String n = "Viewed" + seed + "x" + i; Viewed v = new Viewed(seed * 1000003 + i); String[] m = i % 2 == 0 ? v.model(n) : v.graph(n); Files.writeString(d.resolve(n + ".tla"), m[0]); Files.writeString(d.resolve(n + ".cfg"), m[1]); }
  }
}
