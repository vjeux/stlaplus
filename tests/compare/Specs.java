import java.nio.file.*;
import java.util.*;

/**
 * Writes random specifications with their configurations, to compare what TLC and the port say about them: how many states there are and
 * in which order they come, traces of errors, liveness, symmetry, views, constraints. Uses the expressions of Exprs.java.
 *
 * <pre>
 * javac -d /tmp/specs Exprs.java Specs.java
 * java -cp /tmp/specs Specs DIR COUNT SEED
 * </pre>
 *
 * Each is in a directory of its own, DIR/s17/Sp17.tla. Its state space is small, unless something goes wrong.
 */
public final class Specs {
  static final class V { final String name, type, domain; V(String n, String t, String d) { name = n; type = t; domain = d; } }
  static Random r;
  static boolean p(int percent) { return r.nextInt(100) < percent; }
  static String pick(String... a) { return a[r.nextInt(a.length)]; }
  static List<V> state;
  static List<String> actions;
  static StringBuilder out;
  static int fresh;

  static V variable(int k) {
    String n = "x" + k;
    switch (r.nextInt(12)) {
      case 0: case 1: case 2: return new V(n, "I", "0.." + (1 + r.nextInt(4)));
      case 3: return new V(n, "B", "BOOLEAN");
      case 4: return new V(n, "S", pick("{\"a\", \"b\"}", "{\"ready\", \"busy\", \"done\"}"));
      case 5: return new V(n, "M", "MS");
      case 6: return new V(n, "{I", "SUBSET (1.." + (1 + r.nextInt(3)) + ")");
      case 7: return new V(n, "[I", "[" + pick("1..2", "0..1", "1..3") + " -> 0.." + (1 + r.nextInt(2)) + "]");
      case 8: return new V(n, "<I", "{<<>>, <<1>>, <<0, 1>>, <<2, 1, 0>>}");
      case 9: return new V(n, "R", "[a : 0.." + (1 + r.nextInt(2)) + ", b : {\"a\", \"b\"}]");
      case 10: return new V(n, "{M", "SUBSET MS");
      default: return new V(n, "T", "((0..1) \\X BOOLEAN)");
    }
  }

  /** An expression over the variables, and over those that have a new value. */
  static String e(String type, int depth, List<String> primed, List<Exprs.Var> bound) {
    List<Exprs.Var> l = new ArrayList<>(bound);
    for (V v : state) { l.add(new Exprs.Var(v.name, v.type)); if (primed.contains(v.name)) l.add(new Exprs.Var(v.name + "'", v.type)); }
    return Exprs.with(l, () -> Exprs.e(type, depth));
  }

  /** A new value for a variable that is mostly in its domain. */
  static String assign(V v, List<String> primed, List<Exprs.Var> bound) {
    String n = v.name, q = n + "'";
    int d = 1 + r.nextInt(2);
    if (p(22)) return p(50) ? "UNCHANGED " + n : q + " = " + n;
    if (p(14)) return q + " \\in " + (p(70) ? v.domain : e("{" + v.type, d, primed, bound));
    switch (v.type) {
      case "I": return q + " = " + (p(75) ? "(" + e("I", d, primed, bound) + ") % " + (2 + r.nextInt(3)) : p(60) ? "(" + n + " + 1) % 4" : e("I", d, primed, bound));
      case "[I": if (p(60)) return q + " = [" + n + " EXCEPT ![" + pick("1", "1", e("I", 1, primed, bound)) + "] = " + (p(40) ? "(@ + 1) % 3" : "(" + e("I", d, primed, bound) + ") % 3") + "]"; break;
      case "R": if (p(60)) return q + " = [" + n + " EXCEPT !." + pick("a = (@ + 1) % 3", "b = \"b\"", "a = " + e("I", 1, primed, bound) + " % 2") + "]"; break;
      case "<I": if (p(60)) return q + " = " + pick("IF Len(" + n + ") < 3 THEN Append(" + n + ", " + r.nextInt(3) + ") ELSE Tail(" + n + ")", "IF " + n + " = <<>> THEN <<1>> ELSE Tail(" + n + ")", "SubSeq(" + n + ", 1, 1)"); break;
      case "{I": if (p(60)) return q + " = " + n + pick(" \\cup ", " \\ ", " \\cap ") + "{" + e("I", 1, primed, bound) + "}"; break;
      default:
    }
    return q + " = " + e(v.type, d, primed, bound);
  }

  static String indent(String s, int n) { return s.replace("\n", "\n" + " ".repeat(n)); }
  static String junction(String op, List<String> l) { StringBuilder b = new StringBuilder(); for (String s : l) b.append(b.length() > 0 ? "\n" : "").append(op).append(' ').append(indent(s, 3)); return b.toString(); }

  /** An action that gives each of these variables a value, in some order. */
  static String action(List<V> todo, List<String> primed, List<Exprs.Var> bound, int depth) {
    List<String> l = new ArrayList<>();
    if (p(70)) l.add(e("B", 1 + r.nextInt(2), primed, bound));
    if (p(4)) l.add(pick("PrintT(<<\"at\", " + state.get(0).name + ">>)", "Print(\"p\", TRUE)", "TLCSet(1, 2)", "TLCGet(\"level\") < 9", "Assert(" + e("B", 1, primed, bound) + ", \"m\")", "TLCGet(\"distinct\") >= 0", "PrintT(TLCGet(\"level\"))"));
    if (p(5) && !actions.isEmpty()) l.add(pick("ENABLED ", "~ENABLED ") + actions.get(r.nextInt(actions.size())));
    if (depth > 0 && p(30)) {
      // The rest in a formula that has branches.
      List<V> rest = new ArrayList<>(todo);
      switch (r.nextInt(6)) {
        case 0: case 1: l.add("\\/ " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 3) + "\n\\/ " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 3)); break;
        case 2: l.add("IF " + e("B", 1, primed, bound) + "\nTHEN " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 5) + "\nELSE " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 5)); break;
        case 3: { String x = "i" + fresh++, t = pick("I", "I", "M", "S"); List<Exprs.Var> b = new ArrayList<>(bound); b.add(new Exprs.Var(x, t)); l.add("\\E " + x + " \\in " + (t.equals("I") ? pick("0..1", "1..2", "{0, 2}", e("{I", 1, primed, bound)) : t.equals("M") ? "MS" : "{\"a\", \"b\"}") + " :\n  " + indent(action(rest, primed, b, depth - 1), 2)); break; }
        case 4: { String x = "l" + fresh++, t = Exprs.type(); List<Exprs.Var> b = new ArrayList<>(bound); String v = e(t, 1, primed, bound); b.add(new Exprs.Var(x, t)); l.add("LET " + x + " == " + v + " IN\n  " + indent(action(rest, primed, b, depth - 1), 2)); break; }
        default: l.add("CASE " + e("B", 1, primed, bound) + " ->\n       " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 7) + "\n  [] OTHER ->\n       " + indent(action(rest, new ArrayList<>(primed), bound, depth - 1), 7)); break;
      }
      return junction("/\\", l);
    }
    List<V> order = new ArrayList<>(todo);
    if (p(60)) Collections.shuffle(order, r);
    if (p(3)) order.remove(order.size() - 1); // not all variables get a value
    primed = new ArrayList<>(primed);
    for (int i = 0; i < order.size(); i++) {
      if (order.size() - i > 1 && p(20)) { StringBuilder b = new StringBuilder("UNCHANGED <<"); for (int k = i; k < order.size(); k++) b.append(k > i ? ", " : "").append(order.get(k).name); l.add(b + ">>"); break; }
      V v = order.get(i);
      l.add(assign(v, primed, bound));
      primed.add(v.name);
      if (p(8)) l.add(e("B", 1, primed, bound));
    }
    return junction("/\\", l);
  }

  static String vars() { StringBuilder b = new StringBuilder("<<"); for (V v : state) b.append(b.length() > 2 ? ", " : "").append(v.name); return b + ">>"; }
  static String predicate(int d) { return "(" + e("B", d, List.of(), List.of()) + ")"; }
  static String temporal(int d) {
    if (d <= 0) return predicate(1);
    switch (r.nextInt(12)) {
      case 0: return "<>" + predicate(1);
      case 1: return "[]" + predicate(1);
      case 2: case 3: return "[]<>" + predicate(1);
      case 4: return "<>[]" + predicate(1);
      case 5: case 6: return "(" + predicate(1) + " ~> " + predicate(1) + ")";
      case 7: return "[][" + (p(50) && !actions.isEmpty() ? actions.get(r.nextInt(actions.size())) : e("B", 1, List.of(state.get(0).name), List.of())) + "]_" + pick("vars", state.get(0).name);
      case 8: return "(" + temporal(d - 1) + pick(" /\\ ", " \\/ ", " => ") + temporal(d - 1) + ")";
      case 9: return "~" + temporal(d - 1);
      case 10: return actions.isEmpty() ? "TRUE" : pick("WF_vars(", "SF_vars(") + actions.get(r.nextInt(actions.size())) + ")";
      default: return "(\\A i \\in 0..1 : <>(" + Exprs.with(List.of(new Exprs.Var("i", "I")), () -> predicate(1)) + "))";
    }
  }

  static void spec(Path dir, String name) throws Exception {
    state = new ArrayList<>();
    actions = new ArrayList<>();
    out = new StringBuilder();
    fresh = 0;
    Exprs.fresh = 0;
    Exprs.ops.clear();
    Exprs.vars = new ArrayList<>();
    Exprs.wrong = p(75) ? 0 : 2;
    for (int n = 1 + r.nextInt(4), i = 0; i < n; i++) state.add(variable(i));
    out.append("---- MODULE ").append(name).append(" ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, Bags\nCONSTANTS m1, m2, k1, k2, MS\nVARIABLES ");
    for (int i = 0; i < state.size(); i++) out.append(i > 0 ? ", " : "").append(state.get(i).name);
    out.append("\nvars == ").append(vars()).append("\nApply(F(_), x) == F(x)\nRange(f) == {f[i] : i \\in DOMAIN f}\n");
    for (int i = r.nextInt(3); i > 0; i--) { String t = Exprs.type(); out.append("Def").append(i).append(" == ").append(e(t, 2, List.of(), List.of())).append("\n"); Exprs.ops.add(new Exprs.Op("Def" + i, t)); }
    if (p(30)) { out.append("Op1(p, q) == ").append(e("I", 2, List.of(), List.of(new Exprs.Var("p", "I"), new Exprs.Var("q", "I")))).append("\n"); Exprs.ops.add(new Exprs.Op("Op1", "I", "I", "I")); }
    List<String> l = new ArrayList<>(), type = new ArrayList<>(), small = new ArrayList<>();
    for (V v : state) {
      l.add(p(65) ? v.name + " \\in " + v.domain : p(80) ? v.name + " = CHOOSE c \\in " + v.domain + " : TRUE" : v.name + " = " + e(v.type, 1, List.of(), List.of()).replaceAll("\\bx\\d\\b", "0"));
      type.add(v.name + " \\in " + v.domain);
      small.add(v.type.equals("I") ? v.name + " \\in -3..6" : v.type.startsWith("<") ? "Len(" + v.name + ") <= 3" : v.type.startsWith("{") ? "Cardinality(" + v.name + ") <= 3" : v.type.equals("[I") ? "Cardinality(DOMAIN " + v.name + ") <= 3" : "TRUE");
    }
    if (p(20)) l.add(e("B", 1, List.of(), List.of()));
    out.append("TypeOK ==\n  ").append(indent(junction("/\\", type), 2)).append("\nBounded ==\n  ").append(indent(junction("/\\", small), 2)).append("\nInit ==\n  ").append(indent(junction("/\\", l), 2)).append("\n");
    List<String> next = new ArrayList<>();
    for (int n = 1 + r.nextInt(4), i = 0; i < n; i++) {
      String a = "A" + i;
      if (p(25)) {
        out.append(a).append("(p) ==\n  ").append(indent(action(state, new ArrayList<>(), List.of(new Exprs.Var("p", "I")), 2), 2)).append("\n");
        next.add("\\E p \\in " + pick("0..1", "{1, 2}", "0..2") + " : " + a + "(p)");
        actions.add(a + "(" + r.nextInt(3) + ")");
      } else {
        out.append(a).append(" ==\n  ").append(indent(action(state, new ArrayList<>(), List.of(), 2), 2)).append("\n");
        next.add(a);
        actions.add(a);
      }
    }
    if (p(10)) next.add("UNCHANGED vars");
    if (p(5)) next.add("[" + actions.get(0) + "]_vars");
    if (p(5)) next.add("<<" + actions.get(0) + ">>_vars");
    out.append("Next ==\n  ").append(indent(junction("\\/", next), 2)).append("\n");
    boolean live = p(40);
    StringBuilder fair = new StringBuilder();
    if (live) for (int n = r.nextInt(3); n > 0; n--) fair.append(" /\\ ").append(pick("WF_vars(", "WF_vars(", "SF_vars(")).append(p(50) ? "Next" : actions.get(r.nextInt(actions.size()))).append(")");
    out.append("Spec == Init /\\ [][Next]_vars").append(fair).append("\n");
    StringBuilder c = new StringBuilder("CONSTANTS\n  m1 = m1\n  m2 = m2\n  k1 = k1\n  k2 = k2\n  MS = {m1, m2}\n");
    if (live || p(50)) c.append("SPECIFICATION Spec\n"); else c.append("INIT Init\nNEXT Next\n");
    if (p(92)) c.append("CONSTRAINT Bounded\n");
    if (p(70)) c.append("INVARIANT TypeOK\n");
    for (int n = r.nextInt(3); n > 0; n--) { out.append("Inv").append(n).append(" == ").append(predicate(2)).append("\n"); c.append("INVARIANT Inv").append(n).append("\n"); }
    if (live) for (int n = 1 + r.nextInt(2); n > 0; n--) { out.append("Prop").append(n).append(" == ").append(temporal(2)).append("\n"); c.append("PROPERTY Prop").append(n).append("\n"); }
    if (p(50)) c.append("CHECK_DEADLOCK FALSE\n");
    if (p(12)) { out.append("Sym == Permutations(MS)\n"); c.append("SYMMETRY Sym\n"); }
    if (p(8)) { out.append("View == ").append(pick("vars", "<<" + state.get(0).name + ">>", state.get(0).name, e("I", 1, List.of(), List.of()))).append("\n"); c.append("VIEW View\n"); }
    if (p(8)) { out.append("AC == ").append(e("B", 1, List.of(state.get(0).name), List.of())).append("\n"); c.append("ACTION_CONSTRAINT AC\n"); }
    if (p(8)) { out.append("Alias == [v |-> ").append(state.get(0).name).append(", w |-> ").append(e("X", 1, List.of(), List.of())).append("]\n"); c.append("ALIAS Alias\n"); }
    if (p(6)) { out.append("Post == ").append(pick("TLCGet(\"stats\").distinct > 3", "PrintT(TLCGet(\"distinct\"))", "TRUE", "FALSE", "TLCGet(\"level\") > 2")).append("\n"); c.append("POSTCONDITION Post\n"); }
    out.append("====\n");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve(name + ".tla"), out.toString());
    Files.writeString(dir.resolve(name + ".cfg"), c.toString());
  }

  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[2]);
    for (int i = 0; i < Integer.parseInt(a[1]); i++) {
      Exprs.r = r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L);
      spec(Paths.get(a[0], "s" + i), "Sp" + i);
    }
  }
}
