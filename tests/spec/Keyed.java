import java.nio.file.*; import java.util.*;
/**
 * Keyed DIR SEED COUNT: random specifications with SYMMETRY or VIEW. Variables of all forms that can hold model values: functions with them as arguments and as values, sets of them, sets of messages, sequences, tuples as
 * arguments, intervals, sets that grow, values that are only numbers for the compiler; numbers and strings beside model values, which TLC can't always compare, as in the test `sym_mixed` of blood-tla (https://github.com/BeLazy167/blood-tla); one or two sets of model values, all permutations or some, a
 * group or not; views that are some variables, expressions, or both together with symmetry; invariants that fail at some depth, and constraints.
 */
public class Keyed {
  static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; } static boolean one(int n) { return r.nextInt(n) == 0; }
  /** The variables, with an initial value and some steps for each. `i` and `j` are nodes, `v` is a value of the second set. */
  static final class Var { final String name, init; final String[] steps; Var(String n, String i, String... s) { name = n; init = i; steps = s; } }
  static List<Var> all(String odd) {
    return new ArrayList<>(List.of(
      new Var("own", "n1x", "own' = i", "own' = none", "own = i /\\ own' = j"),
      new Var("at", "[x \\in Node |-> 0]", "at[i] < Top /\\ at' = [at EXCEPT ![i] = @ + 1]", "at[i] > 0 /\\ at' = [at EXCEPT ![i] = @ - 1, ![j] = 1]", "at' = [x \\in Node |-> at[i]]"),
      new Var("to", "[x \\in Node |-> none]", "to' = [to EXCEPT ![i] = j]", "to[i] # none /\\ to' = [to EXCEPT ![i] = none]", "to' = [x \\in Node |-> IF to[x] = i THEN j ELSE to[x]]"),
      new Var("up", "{}", "up' = up \\cup {i}", "i \\in up /\\ up' = up \\ {i}", "up' = Node \\ up"),
      new Var("msgs", "{}", "Cardinality(msgs) < Top /\\ msgs' = msgs \\cup {[from |-> i, to |-> j]}", "Cardinality(msgs) < Top /\\ msgs' = msgs \\cup {[from |-> i, n |-> " + p("at[j]", "1", "Cardinality(up)") + "]}", "\\E m \\in msgs : msgs' = msgs \\ {m}", "msgs' = {m \\in msgs : m.from # i}"),
      new Var("q", "<<>>", "Len(q) < Top /\\ q' = Append(q, i)", "Len(q) > 0 /\\ q' = Tail(q)", "Len(q) > 0 /\\ q' = <<i>> \\o Tail(q)"),
      new Var("ps", "<<>>", "Len(ps) < Top /\\ ps' = Append(ps, <<i, v>>)", "Len(ps) > 1 /\\ ps' = <<ps[2], ps[1]>>", "ps # <<>> /\\ ps' = Tail(ps)"),
      new Var("net", "[e \\in Node \\X Node |-> FALSE]", "net' = [net EXCEPT ![<<i, j>>] = ~@]", "net' = [net EXCEPT ![<<i, j>>] = TRUE, ![<<j, i>>] = FALSE]"),
      new Var("sees", "[x \\in Node |-> {}]", "sees' = [sees EXCEPT ![i] = @ \\cup {j}]", "sees' = [sees EXCEPT ![i] = sees[j]]", "sees' = [sees EXCEPT ![i] = {}]"),
      new Var("any", "none", "any' = i", "any' = {i, j}", "any' = <<i, 1>>", "any' = [a |-> i, b |-> {j}]", "any' = none", "any' = [x \\in Node |-> v]"),
      new Var("st", "[x \\in Node |-> \"idle\"]", "st[i] = \"idle\" /\\ st' = [st EXCEPT ![i] = \"busy\"]", "st' = [st EXCEPT ![i] = " + p("\"idle\"", "\"done\"") + "]", "st' = [st EXCEPT ![i] = st[j]]"),
      new Var("lg", "[x \\in Node |-> <<>>]", "Len(lg[i]) < 2 /\\ lg' = [lg EXCEPT ![i] = Append(@, v)]", "lg' = [lg EXCEPT ![i] = lg[j]]", "Len(lg[i]) > 0 /\\ lg' = [lg EXCEPT ![i] = Tail(@)]"),
      new Var("ran", "1..0", "ran' = 1..at0", "ran' = 0..1", "ran' = at0..2"),
      new Var("no", p("{}", "1..0"), "no' = {}", "no' = 1..0", "no' = {Cardinality(ran0)}", "no' = 1..Cardinality(ran0)", "no' = no \\cup {Cardinality(ran0)}"),
      new Var("nos", "[x \\in Node |-> {}]", "nos' = [nos EXCEPT ![i] = 1..0]", "nos' = [nos EXCEPT ![i] = {}]", "nos' = [nos EXCEPT ![i] = {{}}]", "nos' = [nos EXCEPT ![i] = {2..1}]", "nos' = [nos EXCEPT ![i] = nos[j]]"),
      new Var("vs", "{}", "vs' = vs \\cup {v}", "vs' = {v}", "vs' = Val"),
      new Var("odd", odd.equals("") ? "[x \\in Node |-> 1]" : "[x \\in Node |-> 0]", odd.equals("") ? "odd' = [odd EXCEPT ![i] = " + p("2", "odd[j]") + "]" : "odd' = [odd EXCEPT ![i] = " + odd + "]", "odd' = [odd EXCEPT ![i] = odd[j]]"),
      new Var("fs", "<<>>", "Len(fs) < Top /\\ fs' = Append(fs, [x \\in Node |-> IF x = i THEN 1 ELSE 0])", "Len(fs) > 0 /\\ fs' = <<[fs[1] EXCEPT ![j] = 2]>> \\o Tail(fs)", "Len(fs) > 0 /\\ fs' = Tail(fs)"),
      new Var("ff", "[x \\in Node |-> [y \\in Node |-> 0]]", "ff' = [ff EXCEPT ![i][j] = 1 - @]", "ff' = [ff EXCEPT ![i] = ff[j]]", "ff' = [x \\in Node |-> [y \\in Node |-> ff[y][x]]]"),
      new Var("big", "{}", "Cardinality(big) < Top /\\ big' = big \\cup {<<i, j, v, k>> : k \\in {Cardinality(big) % 3, 3}}", "big' = {x \\in big : x[1] # i}", "\\E x \\in big : big' = big \\ {x}"),
      new Var("rec", "[own |-> none, all |-> {}, num |-> [x \\in Node |-> 0]]", "rec' = [rec EXCEPT !.own = i, !.all = @ \\cup {j}]", "rec' = [rec EXCEPT !.num[i] = (@ + 1) % 3]", "rec' = [rec EXCEPT !.all = Node \\ @]"),
      new Var("par", "[s \\in SUBSET Node |-> 0]", "par' = [par EXCEPT ![{i}] = 1 - @]", "par' = [par EXCEPT ![{i, j}] = 1]"),
      new Var("nm", "[x \\in Node |-> <<>>]", "Len(nm[i]) < 2 /\\ \\E s \\in {\"zz\", \"b\", \"a\"} : nm' = [nm EXCEPT ![i] = Append(@, s)]", "Len(nm[i]) > 1 /\\ nm' = [nm EXCEPT ![i] = Tail(@)]", "nm' = [nm EXCEPT ![i] = nm[j]]"),
      new Var("tag", "{}", "Cardinality(tag) < Top /\\ \\E s \\in {\"y\", \"x\"} : tag' = tag \\cup {<<s, i>>}", "tag' = {x \\in tag : x[2] # i}", "tag' = {<<\"x\", x[2]>> : x \\in tag}"),
      // A function whose domain grows, as a bag of messages does: for the compiler that is a value with a number, and a permutation gives its arguments another order. With an odd value TLC can fail to compare two images, but only if these have the same arguments.
      new Var("bag", "[x \\in {} |-> 0]", "Cardinality(DOMAIN bag) < Top /\\ bag' = bag @@ ([from |-> i, to |-> j] :> 1)", "Cardinality(DOMAIN bag) < Top /\\ bag' = bag @@ (<<i, v>> :> 2)", "\\E m \\in DOMAIN bag : bag' = [bag EXCEPT ![m] = 3 - @]", "\\E m \\in DOMAIN bag : bag' = [x \\in DOMAIN bag \\ {m} |-> bag[x]]", "bag' = [x \\in Node \\X up0 |-> 1]"),
      new Var("mix", "[x \\in {} |-> 0]", "mix' = mix @@ (i :> 1)", "mix' = mix @@ (i :> " + (odd.equals("") ? "2" : odd) + ")", "\\E m \\in DOMAIN mix : mix' = [x \\in DOMAIN mix \\ {m} |-> mix[x]]", "mix' = [x \\in {i, j} |-> x]", "mix' = mix @@ (<<i, j>> :> i)"),
      new Var("ss", "{}", "Cardinality(ss) < 3 /\\ ss' = ss \\cup {{i, j}}", "Cardinality(ss) < 3 /\\ ss' = ss \\cup {{i}}", "\\E x \\in ss : ss' = ss \\ {x}")));
  }
  /**
   * `-Dmixed=true`: each node has a pair with a number and a second value, and in many states TLC can't compare these second values, for example 0 and "s". It compares the numbers first, and they are different for each node, so it never gets to the others and never fails. But the code can't know that, and somebody has to look at such a
   * state on its own, wherever it stands among others. They only come from states in which another node has a 1, so not from all states of a level, and only after some steps: with one of them among the first states no store would begin. In one model in six all nodes get the same number late in the search, and then TLC does fail. The number stands in the same value because TLC doesn't compare the variables in the order in which they are declared.
   */
  private static void mixed(Path d, long seed, int count) throws Exception {
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); String odd = p("\"s\"", "{1}", "<<1>>", "{}", "[a |-> 1]"); int nodes = 2 + r.nextInt(2), far = 5 + r.nextInt(nodes > 2 ? 2 : 4); boolean bad = one(6), view = one(3), wide = one(2); int from = 2 + r.nextInt(2); List<Var> l = all(""), use = new ArrayList<>(); Collections.shuffle(l, r);
      for (Var v : l) if (use.size() < 1 + k % 3 && List.of("own", "to", "up", "at", "q", "net", "sees", "st", "rec", "ff").contains(v.name)) use.add(v);
      String N = "X" + k, vars = String.join(", ", use.stream().map(v -> v.name).toList()); StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, Val, none, n1, n2, Top\nVARIABLES odd, " + vars + ", n\nat0 == Cardinality(Val)\nran0 == {CHOOSE x \\in Val : TRUE}\nn1x == none\n");
      b.append("Init == odd = [x \\in Node |-> <<IF x = n1 THEN 0 ELSE IF x = n2 THEN 1 ELSE 2, 0>>] /\\ n = 0 /\\ " + String.join(" /\\ ", use.stream().map(v -> v.name + " = " + v.init).toList()) + "\n");
      List<String> acts = new ArrayList<>(List.of("n > " + from + " /\\ i # j /\\ odd[j][2] = 1 /\\ odd' = [odd EXCEPT ![i][2] = " + odd + "]", "odd' = [odd EXCEPT ![i][2] = " + p("1", "1", "1 - odd[j][2]") + "]", "odd' = [odd EXCEPT ![i] = odd[j], ![j] = odd[i]]")); if (wide) acts.add("odd' = odd"); if (bad) acts.add("n > " + (far - 2) + " /\\ odd' = [x \\in Node |-> <<0, odd[x][2]>>]");
      StringJoiner next = new StringJoiner(" \\/ "); int m = 0; for (String x : acts) { Var w = one(3) ? null : use.get(r.nextInt(use.size())); b.append("A" + m + "(i, j, v) == n < " + far + " /\\ n' = n + 1 /\\ " + x + (w == null ? "" : " /\\ " + w.steps[r.nextInt(w.steps.length)])); for (Var v : use) if (v != w) b.append(" /\\ UNCHANGED " + v.name); b.append("\n"); next.add("(\\E i, j \\in Node, v \\in Val : A" + m++ + "(i, j, v))"); }
      b.append("Next == " + next + "\nSym == Permutations(Node)\nView == <<odd, " + use.get(0).name + ", n>>\n" + (one(3) ? "Inv == ~(n > " + (far - 2) + " /\\ odd[n1][2] = odd[n2][2] /\\ odd[n1][2] = " + p("0", "1") + ")\n" : "Inv == TRUE\n") + "====\n");
      StringBuilder c = new StringBuilder("SYMMETRY Sym\nINVARIANT Inv\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (view ? "VIEW View\n" : "") + "CONSTANTS\n  Top = 2\n  none = none\n  v1 = v1\n  Val = {v1}\n"); StringJoiner j = new StringJoiner(", ", "  Node = {", "}\n"); for (int i = 1; i <= nodes; i++) { c.append("  n" + i + " = n" + i + "\n"); j.add("n" + i); } Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), c.append(j));
    }
  }
  /**
   * `-Dwritten=true`: values that are equal are written in another way for each node: `<<n1, 1..2>>`, but `<<n2, {1, 2}>>`. For TLC the specification is symmetric, because it compares values and not how they are written. The code has a number for each way to write one, and what a permutation makes of a value can be written in a way that is not the
   * first one of its kind. Whoever takes that number for the one of the value finds more states than there are.
   */
  private static void written(Path d, long seed, int count) throws Exception {
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); int nodes = 2 + r.nextInt(2), far = nodes > 2 ? 4 : 5 + r.nextInt(2); String own = p("i = n1", "j = n1", "i # n1"); List<String> two = new ArrayList<>(List.of("<<i, IF " + own + " THEN 1..2 ELSE {1, 2}>>", "<<j, IF " + own + " THEN {2, 1} ELSE 1..2>>", "[a |-> i, b |-> IF " + own + " THEN <<0, 1>> ELSE [y \\in 1..2 |-> y - 1]]", "{i, IF " + own + " THEN {0} ELSE 0..0}",
          "<<i, IF " + own + " THEN {} ELSE 1..0>>", "{<<i, IF " + own + " THEN 0..1 ELSE {0, 1}>>, <<j, 0..1>>}", "[y \\in {i} |-> IF " + own + " THEN 1..1 ELSE {1}]")); Collections.shuffle(two, r);
      List<Var> l = all(""), use = new ArrayList<>(); Collections.shuffle(l, r); for (Var v : l) if (use.size() < 1 + k % 2 && List.of("own", "to", "up", "at", "q", "net", "sees", "st").contains(v.name)) use.add(v);
      String N = "W" + k; StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, Val, none, n1, Top\nVARIABLES two, " + String.join(", ", use.stream().map(v -> v.name).toList()) + ", n\nat0 == Cardinality(Val)\nran0 == {CHOOSE x \\in Val : TRUE}\nn1x == none\nInit == two = none /\\ n = 0 /\\ " + String.join(" /\\ ", use.stream().map(v -> v.name + " = " + v.init).toList()) + "\n");
      StringJoiner next = new StringJoiner(" \\/ "); int m = 0; for (int q = 0; q < 2 + r.nextInt(3); q++) { Var w = one(3) ? null : use.get(r.nextInt(use.size())); b.append("A" + m + "(i, j, v) == n < " + far + " /\\ n' = n + 1 /\\ two' = " + two.get(q) + (w == null ? "" : " /\\ " + w.steps[r.nextInt(w.steps.length)])); for (Var v : use) if (v != w) b.append(" /\\ UNCHANGED " + v.name); b.append("\n"); next.add("(\\E i, j \\in Node, v \\in Val : A" + m++ + "(i, j, v))"); }
      for (Var w : use) { b.append("A" + m + "(i, j, v) == n < " + far + " /\\ n' = n + 1 /\\ " + w.steps[r.nextInt(w.steps.length)] + " /\\ UNCHANGED two"); for (Var v : use) if (v != w) b.append(" /\\ UNCHANGED " + v.name); b.append("\n"); next.add("(\\E i, j \\in Node, v \\in Val : A" + m++ + "(i, j, v))"); }
      b.append("Next == " + next + "\nSym == Permutations(Node)\nView == <<two, " + use.get(0).name + ", n>>\n====\n"); StringBuilder c = new StringBuilder("SYMMETRY Sym\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n" + (use.size() == 1 && one(3) ? "VIEW View\n" : "") + "CONSTANTS\n  Top = 2\n  none = none\n  v1 = v1\n  Val = {v1}\n"); StringJoiner j = new StringJoiner(", ", "  Node = {", "}\n"); for (int i = 1; i <= nodes; i++) { c.append("  n" + i + " = n" + i + "\n"); j.add("n" + i); }
      Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), c.append(j));
    }
  }
  /**
   * `-Dapart=true`: functions whose domain grows, with two values that TLC can compare or not, in many shapes: as values or arguments of functions, and inside of sets, tuples and records. To find the smallest state TLC compares two functions with the same arguments value by value. So it fails where a permutation brings a 1 to the place
   * where an "s" was, but not where both stay at theirs. The code has to know that without making all of these functions, see `Mould`.
   */
  private static void apart(Path d, long seed, int count) throws Exception {
    String[] atoms = {"1", "2", "\"s\"", "\"t\"", "TRUE", "{}", "1..0", "{1}", "{\"s\"}", "0..1", "<<1>>", "<<\"s\">>", "[x \\in {1} |-> 1]", "[x \\in {1} |-> \"s\"]", "[x \\in 1..1 |-> 2]", "[a |-> 1]", "[a |-> \"s\"]", "n1", "{n1}", "<<n1>>", "(n1 :> 1)", "(n1 :> \"s\")", "(1 :> 1)", "(1 :> \"s\")", "(\"a\" :> 1)", "(\"a\" :> 1 @@ \"b\" :> \"s\")", "(n1 :> 1 @@ n2 :> \"s\")", "[x \\in Node |-> 1]", "[x \\in {n1, n2} |-> IF x = n1 THEN 1 ELSE \"s\"]"};
    String[] around = {"V", "V", "V", "{V}", "<<V>>", "<<0, V>>", "[a |-> V]", "(V :> 0)", "(1 :> V)", "(\"a\" :> V)", "(i :> V)", "[x \\in Node |-> V]", "{<<V, i>>}"};
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); String N = "A" + k, v = p(atoms), w = one(4) ? v : p(atoms), f = p(around), g = one(3) ? p(around) : f; int nodes = 2 + r.nextInt(2), far = 3 + r.nextInt(3); boolean named = one(4), late = one(2);
      StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, n1, n2\nVARIABLES mix, up, n\nInit == mix = [x \\in {} |-> 0] /\\ up = {} /\\ n = 0\n"); List<String> acts = new ArrayList<>();
      // Arguments that no permutation moves, or nodes.
      if (named) { acts.add("mix' = mix @@ (\"x\" :> " + f.replace("V", v) + ")"); acts.add("mix' = mix @@ (\"y\" :> " + g.replace("V", w) + ")"); acts.add("mix' = mix @@ (\"z\" :> i)"); } else { acts.add("mix' = mix @@ (i :> " + f.replace("V", v) + ")"); acts.add((late ? "n > 1 /\\ " : "") + "mix' = mix @@ (i :> " + g.replace("V", w) + ")"); }
      if (one(2)) acts.add("\\E m \\in DOMAIN mix : mix' = [x \\in DOMAIN mix \\ {m} |-> mix[x]]"); if (one(3)) acts.add("mix' = [x \\in {" + f.replace("V", v) + "} |-> i]"); acts.add("up' = up \\cup {i} /\\ mix' = mix"); acts.add("i \\in up /\\ up' = up \\ {i} /\\ mix' = [x \\in {} |-> 0]");
      StringJoiner next = new StringJoiner(" \\/ "); int m = 0; for (String x : acts) { b.append("A" + m + "(i) == n < " + far + " /\\ n' = n + 1 /\\ " + x + (x.contains("up'") ? "" : " /\\ up' = up") + "\n"); next.add("(\\E i \\in Node : A" + m++ + "(i))"); }
      b.append("Next == " + next + "\nSym == Permutations(Node)\n====\n"); StringBuilder c = new StringBuilder("SYMMETRY Sym\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANTS\n"); StringJoiner j = new StringJoiner(", ", "  Node = {", "}\n"); for (int i = 1; i <= nodes; i++) { c.append("  n" + i + " = n" + i + "\n"); j.add("n" + i); } Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), c.append(j));
    }
  }
  /**
   * `-Dlimits=true`: constraints, action constraints, invariants and implied actions that hold for some states and not for others, with or without a SYMMETRY or VIEW. Some ask for the level, print, or can't be worked out in some states. Most of them say something about one node only, so with a symmetry it depends on the order which of
   * two states stands for both, and what comes of it. Several workers that look at next states beforehand have to come to the same end as one, with the same lines in the same order.
   */
  private static void limits(Path d, long seed, int count) throws Exception {
    Map<String, String[]> about = Map.ofEntries(Map.entry("own", new String[] {"own # n1", "own \\in {none, n1}"}), Map.entry("to", new String[] {"to[n1] = none", "\\E x \\in Node : to[x] = none"}), Map.entry("up", new String[] {"Cardinality(up) < 2", "n1 \\notin up"}), Map.entry("at", new String[] {"at[n1] < 2", "\\A x \\in Node : at[x] < 2"}),
      Map.entry("q", new String[] {"Len(q) < 2", "q = <<>> \\/ q[1] # n1"}), Map.entry("net", new String[] {"\\E e \\in Node \\X Node : ~net[e]", "~net[<<n1, n1>>]"}), Map.entry("sees", new String[] {"sees[n1] # Node", "n1 \\notin sees[n1]"}), Map.entry("st", new String[] {"st[n1] # \"busy\"", "\\E x \\in Node : st[x] = \"idle\""}),
      Map.entry("rec", new String[] {"rec.own # n1", "rec.num[n1] < 2"}), Map.entry("ff", new String[] {"ff[n1][n1] = 0", "\\E x \\in Node : ff[x][x] = 0"}), Map.entry("lg", new String[] {"Len(lg[n1]) < 2", "\\A x \\in Node : Len(lg[x]) < 2"}), Map.entry("vs", new String[] {"vs # Val", "Cardinality(vs) < 2"}));
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); int nodes = 2 + r.nextInt(2), far = (nodes > 2 ? 4 : 5) + r.nextInt(3), kind = r.nextInt(6); List<Var> l = all(""), use = new ArrayList<>(); Collections.shuffle(l, r); for (Var v : l) if (use.size() < 1 + k % 3 && about.containsKey(v.name)) use.add(v);
      String N = "L" + k; boolean sym = kind < 3, view = kind == 2 || kind == 3, bound = one(3); StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, Val, none, n1, Top\nVARIABLES " + String.join(", ", use.stream().map(v -> v.name).toList()) + ", n\n");
      String vars = "<<" + String.join(", ", use.stream().map(v -> v.name).toList()) + ", n>>"; b.append("vars == " + vars + "\nat0 == Cardinality(Val)\nran0 == {CHOOSE x \\in Val : TRUE}\nn1x == none\nBad == [x \\in Node |-> 0]\nInit == " + String.join(" /\\ ", use.stream().map(v -> v.name + " = " + v.init).toList()) + " /\\ n = 0\n");
      StringJoiner next = new StringJoiner(" \\/ "); int m = 0;
      for (int q = 0; q < 2 + r.nextInt(3); q++) { Var w = use.get(q % use.size()); b.append("A" + m + "(i, j, v) == " + (bound ? "" : "n < " + far + " /\\ ") + (one(4) ? "n' = n" : "n' = n + 1") + " /\\ " + w.steps[r.nextInt(w.steps.length)]); for (Var v : use) if (v != w) b.append(" /\\ UNCHANGED " + v.name); b.append("\n"); next.add("(\\E i, j \\in Node, v \\in Val : A" + m++ + "(i, j, v))"); }
      b.append("Next == " + next + "\n"); StringBuilder c = new StringBuilder(); if (sym) { b.append("Sym == Permutations(Node)\n"); c.append("SYMMETRY Sym\n"); } if (view) { b.append("View == <<" + use.get(0).name + (one(2) ? ", n" : "") + ">>\n"); c.append("VIEW View\n"); }
      if (bound) { b.append("Far == n < " + far + "\n"); c.append("CONSTRAINT Far\n"); }
      if (one(2)) { b.append("Small == " + limit(about, use, far, false) + "\n"); c.append("CONSTRAINT Small\n"); }
      if (one(2)) { b.append("Step == " + limit(about, use, far, true) + "\n"); c.append("ACTION_CONSTRAINT Step\n"); }
      if (one(2)) { b.append("Inv == " + limit(about, use, far + 2, false) + "\n"); c.append("INVARIANT Inv\n"); }
      if (one(3)) { b.append("Never == [][" + limit(about, use, far + 2, true) + "]_vars\n"); c.append("PROPERTY Never\n"); }
      b.append("====\n"); c.append("INIT Init\nNEXT Next\n" + (one(3) ? "" : "CHECK_DEADLOCK FALSE\n") + "CONSTANTS\n  Top = 2\n  none = none\n  v1 = v1\n  v2 = v2\n  Val = {v1, v2}\n"); StringJoiner j = new StringJoiner(", ", "  Node = {", "}\n"); for (int i = 1; i <= nodes; i++) { c.append("  n" + i + " = n" + i + "\n"); j.add("n" + i); }
      Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), c.append(j));
    }
  }
  /** One such predicate, about a state or about a step: then it says something about the next state, and in one of three about both. */
  private static String limit(Map<String, String[]> about, List<Var> use, int far, boolean step) {
    Var v = use.get(r.nextInt(use.size())); String x = p(about.get(v.name)), n = "n"; if (step) { x = x.replaceAll("\\b" + v.name + "\\b", v.name + "'"); if (one(3)) x = "(" + v.name + "' # " + v.name + " \\/ " + x + ")"; n = one(2) ? "n" : "n'"; } int at = 1 + r.nextInt(Math.max(1, far - 1));
    return switch (r.nextInt(11)) { case 0, 1 -> x; case 2, 3 -> n + " < " + at + " \\/ " + x; case 4 -> n + " # " + at + " \\/ " + x; case 5 -> "TLCGet(\"level\") < " + (at + 1) + " \\/ " + x; case 6 -> "TLCGet(\"level\") < " + (far - 1);
      case 7 -> "(" + n + " # " + at + " \\/ PrintT(<<\"" + (step ? "step" : "state") + "\", " + n + ">>)) /\\ " + x; case 8 -> n + " < " + at + " \\/ (" + x + ") \\/ Bad[none] = 0"; case 9 -> "\\A s \\in SUBSET Node : Cardinality(s) < 2 \\/ " + n + " < " + at + " \\/ " + x; default -> n + " < " + (far - 1) + " /\\ (" + x + " \\/ " + n + " < " + at + ")"; };
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); if (Boolean.getBoolean("mixed")) { mixed(d, seed, n); return; } if (Boolean.getBoolean("written")) { written(d, seed, n); return; } if (Boolean.getBoolean("apart")) { apart(d, seed, n); return; } if (Boolean.getBoolean("limits")) { limits(d, seed, n); return; }
    for (int k = 0; k < n; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); String odd = one(3) ? p("\"s\"", "i", "{1}", "<<1>>", "none") : ""; List<Var> l = all(odd); Collections.shuffle(l, r); int m = 2 + r.nextInt(4); List<Var> use = new ArrayList<>(l.subList(0, m)); if (!odd.equals("") && use.stream().noneMatch(v -> v.name.equals("odd"))) for (Var v : l) if (v.name.equals("odd")) use.add(v); Var at = null; for (Var v : all(odd)) if (v.name.equals("at")) at = v;
      boolean needs = false; for (Var v : use) for (String s : v.steps) needs |= s.contains("at[") && !v.name.equals("at"); boolean has = false; for (Var v : use) has |= v.name.equals("at"); if (needs && !has) use.add(at); boolean up = false; for (Var v : use) up |= v.name.equals("up"); if (!up) for (int i = 0; i < use.size(); i++) if (use.get(i).name.equals("msgs")) for (Var v : l) if (v.name.equals("up")) { use.add(v); break; }
      int nodes = 2 + r.nextInt(3), vals = 1 + r.nextInt(3), far = one(4) ? 0 : (nodes > 3 ? 4 : 5) + r.nextInt(3); if (use.size() > 4) nodes = Math.min(nodes, 3); boolean count = far > 0; String N = "M" + k; StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, Val, none, n1, Top\nVARIABLES " + String.join(", ", use.stream().map(v -> v.name).toList()) + (count ? ", n" : "") + "\n"), c = new StringBuilder();
      String vars = "<<" + String.join(", ", use.stream().map(v -> v.name).toList()) + ">>"; b.append("vars == " + vars + "\nat0 == Cardinality(Val)\nran0 == {CHOOSE x \\in Val : TRUE}\nup0 == {n1}\nn1x == " + (one(2) ? "none" : "CHOOSE x \\in Node : TRUE") + "\n");
      b.append("Init == " + String.join(" /\\ ", use.stream().map(v -> v.name + " = " + v.init).toList()) + (count ? " /\\ n = 0" : "") + "\n"); int acts = 0; StringBuilder next = new StringBuilder();
      for (int q = 0; q < 2 + r.nextInt(4) || acts == 0; q++) {
        Var v = use.get(r.nextInt(use.size())), w = one(3) ? use.get(r.nextInt(use.size())) : v; StringBuilder s = new StringBuilder("A" + acts + "(i, j, v) == " + v.steps[r.nextInt(v.steps.length)]); Set<String> did = new HashSet<>(List.of(v.name)); if (w != v) { s.append(" /\\ " + w.steps[r.nextInt(w.steps.length)]); did.add(w.name); }
        if (count && !odd.equals("") && did.contains("odd")) s.append(" /\\ n > " + (far - 2 - r.nextInt(2)));
        if (one(4)) s.append(" /\\ i # j"); if (count) s.append(" /\\ n < " + far + " /\\ n' = n + 1"); for (Var x : use) if (!did.contains(x.name)) s.append(" /\\ UNCHANGED " + x.name); b.append(s + "\n"); next.append(next.length() > 0 ? " \\/ " : "").append("(\\E i, j \\in Node, v \\in Val : A" + acts + "(i, j, v))"); acts++;
      }
      b.append("Next == " + next + "\n"); int kind = r.nextInt(12); boolean two = one(3), sym = kind < 9, view = kind < 5 || kind >= 9;
      String names[] = new String[nodes]; for (int i = 0; i < nodes; i++) names[i] = "n" + (i + 1); String[] vn = new String[vals]; for (int i = 0; i < vals; i++) vn[i] = "v" + (i + 1); if (two) vn = names.clone();
      if (sym) {
        String s = "Permutations(Node)"; int q = r.nextInt(14);
        if (q == 0 && nodes > 2) s = "{[x \\in Node |-> IF x = n1 THEN CHOOSE y \\in Node : y # n1 ELSE IF x = (CHOOSE y \\in Node : y # n1) THEN n1 ELSE x]}"; // one map that swaps two
        else if (q == 1) s = "{[x \\in Node |-> n1], [x \\in {n1} |-> n1]}"; // no permutation
        else if (q == 2 && !two) s = "Permutations(Node \\cup Val)"; else if (q == 3) s = "Permutations(Node) \\cup Permutations(Node \\ {n1})"; else if (q < 9 && !two && vals > 1) s = "Permutations(Node) \\cup Permutations(Val)";
        b.append("Sym == " + s + "\n"); c.append("SYMMETRY Sym\n");
      }
      if (view) { List<String> x = new ArrayList<>(use.stream().map(v -> v.name).toList()); Collections.shuffle(x, r); x = x.subList(0, 1 + r.nextInt(x.size())); if (one(5)) x.add(r.nextInt(x.size() + 1), p("1", "\"part\"", "Top", "{}", "<<>>", "n1", "{n1}", "Node", "at0")); String tup = "<<" + String.join(", ", x) + ">>"; b.append("Part == " + x.get(0) + "\nView == " + p(tup, tup, tup, "<<Part, " + tup + ">>", x.get(0), "[a |-> " + x.get(0) + "]", "<<" + tup + ", 1>>", "<<" + x.get(0) + ", " + x.get(0) + ">>", "{" + x.get(0) + "}") + "\n"); c.append("VIEW View\n"); }
      if (one(3)) { Var v = use.get(r.nextInt(use.size())); Var w = use.get(r.nextInt(use.size())); b.append("Inv == ~(" + v.name + " # " + v.init + " /\\ " + w.name + " # " + w.init + (count ? " /\\ n > " + (2 + r.nextInt(4)) : "") + ")\n"); c.append("INVARIANT Inv\n"); }
      if (one(6)) { b.append("Small == " + use.get(0).name + " = " + use.get(0).name + "\nAc == " + use.get(0).name + "' # " + use.get(0).name + " \\/ TRUE\n"); c.append("CONSTRAINT Small\nACTION_CONSTRAINT Ac\n"); }
      b.append("====\n"); c.append("INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANTS\n  Top = " + (2 + r.nextInt(2)) + "\n"); List<String> own = new ArrayList<>(List.of(names)); own.add("none"); if (!two) own.addAll(List.of(vn)); if (one(2)) Collections.shuffle(own, r); for (String s : own) c.append("  " + s + " = " + s + "\n");
      c.append("  Node = {" + String.join(", ", names) + "}\n  Val = {" + String.join(", ", vn) + "}\n"); Files.writeString(d.resolve(N + ".tla"), b); Files.writeString(d.resolve(N + ".cfg"), c);
    }
  }
}
