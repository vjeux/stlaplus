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
      new Var("ss", "{}", "Cardinality(ss) < 3 /\\ ss' = ss \\cup {{i, j}}", "Cardinality(ss) < 3 /\\ ss' = ss \\cup {{i}}", "\\E x \\in ss : ss' = ss \\ {x}")));
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (int k = 0; k < n; k++) {
      r = new Random(seed * 1000003 + k); String odd = one(3) ? p("\"s\"", "i", "{1}", "<<1>>", "none") : ""; List<Var> l = all(odd); Collections.shuffle(l, r); int m = 2 + r.nextInt(4); List<Var> use = new ArrayList<>(l.subList(0, m)); if (!odd.equals("") && use.stream().noneMatch(v -> v.name.equals("odd"))) for (Var v : l) if (v.name.equals("odd")) use.add(v); Var at = null; for (Var v : all(odd)) if (v.name.equals("at")) at = v;
      boolean needs = false; for (Var v : use) for (String s : v.steps) needs |= s.contains("at[") && !v.name.equals("at"); boolean has = false; for (Var v : use) has |= v.name.equals("at"); if (needs && !has) use.add(at); boolean up = false; for (Var v : use) up |= v.name.equals("up"); if (!up) for (int i = 0; i < use.size(); i++) if (use.get(i).name.equals("msgs")) for (Var v : l) if (v.name.equals("up")) { use.add(v); break; }
      int nodes = 2 + r.nextInt(3), vals = 1 + r.nextInt(3), far = one(4) ? 0 : (nodes > 3 ? 4 : 5) + r.nextInt(3); if (use.size() > 4) nodes = Math.min(nodes, 3); boolean count = far > 0; String N = "M" + k; StringBuilder b = new StringBuilder("---- MODULE " + N + " ----\nEXTENDS Naturals, Sequences, FiniteSets, TLC\nCONSTANTS Node, Val, none, n1, Top\nVARIABLES " + String.join(", ", use.stream().map(v -> v.name).toList()) + (count ? ", n" : "") + "\n"), c = new StringBuilder();
      String vars = "<<" + String.join(", ", use.stream().map(v -> v.name).toList()) + ">>"; b.append("vars == " + vars + "\nat0 == Cardinality(Val)\nran0 == {CHOOSE x \\in Val : TRUE}\nn1x == " + (one(2) ? "none" : "CHOOSE x \\in Node : TRUE") + "\n");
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
