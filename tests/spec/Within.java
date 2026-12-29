import java.nio.file.*; import java.util.*;
/**
 * Within DIR SEED COUNT: random specifications with instances, for the second evaluator (`Quick`) and for everything that follows definitions by their names. Two modules inside of each other have constants and variables of their own, and the ones around them put something in place of these: the variable of the
 * same name, another one, an expression, one that prints or fails, or an argument, `J(p) == INSTANCE In WITH v <- p`. The definitions of all three modules call each other, also with an operator as an argument, with LET, quantifiers, functions, EXCEPT, a prime, UNCHANGED and ENABLED, and with the names of
 * theorems, whole or a part of one. Some have the same names inside and outside. They stand in values, and directly in an action, the initial predicate, a constraint and an invariant: there TLC works out what an instance puts in place of a name in ways of its own.
 *
 * In half of the models, a module stands inside of the one that has an instance of it, and uses names of that one: constants, variables, and definitions in front of it.
 *
 * What counts is the whole output: with -Dstla.compile=false, with -Dstla.quick=false, and with neither. So the prints show how often and in which order TLC works something out, and `out` has the values of all that was asked.
 */
public class Within {
  private final Random r; private final boolean loud, bad; private int names, prints; private Within(long s) { r = new Random(s * 7919 + 17); loud = p(2); bad = p(4); }
  private boolean p(int k) { return r.nextInt(k) == 0; } private String of(String... l) { return l[r.nextInt(l.length)]; }
  /** Something that can be called: its name, how many arguments it has, 'n' for a number, 'b' for a condition, whether it asks for the next state, and which argument is an operator, or -1. */
  private record Def(String name, int args, char gives, boolean next, int op, /** The instance with an argument that it's in: `J(p)!name(q)`. */ String of, /** Whether an operator that it gets may ask for the next state: nothing around it does. */ boolean free) { Def(String n, int a, char g, boolean b, int o) { this(n, a, g, b, o, null, false); } }
  private static final class Mod { final List<Def> defs = new ArrayList<>(); final List<String> values = new ArrayList<>(); }
  /** Names whose value is one of the next state already: these can't get a prime. */ private final Set<String> late = new HashSet<>();
  private static boolean later(String s, List<Def> l) { if (s.contains("'") || s.contains("UNCHANGED")) return true; for (Def f : l) if (f.next && s.contains(f.name)) return true; return false; }
  /** Names that stand for a number at this place, some more often. */
  private List<String> in = new ArrayList<>(); private List<Def> can = new ArrayList<>(); /** Whether the next state may be asked for here; `only`: through the name of a theorem, or a definition that does it like that, and in no other way. */ private boolean next, asks, only; private final Set<String> named = new HashSet<>();
  private String known() { return in.get(r.nextInt(in.size())); }
  private String with(String x, String a, int d) { List<String> had = new ArrayList<>(in); in.remove(a); in.add(a); in.add(a); String s = x.equals("n") ? n(d) : b(d); in = had; return s; }
  private String fail() { return of("(1 \\div (0 * " + known() + "))", "Head(<<>>)", "<<1>>[" + known() + " + 2]", "(CHOOSE q \\in {} : TRUE)", "\"a\"", "TRUE"); }
  private String call(Def f, int d) {
    boolean had = next, lambda = had && !only && f.free && p(2); next = had && !only && !f.next && f.op < 0;
    StringBuilder b = new StringBuilder(); int k = 0; if (f.of != null) { b.append(f.of).append('(').append(n(d - 1)).append(")!"); k = 1; } b.append(f.name); if (f.args > k) { b.append('('); for (int i = k; i < f.args; i++) { b.append(i > k ? ", " : ""); if (i == f.op) { next = lambda; b.append(op(d - 1)); next = false; } else b.append(n(d - 1)); } b.append(')'); }
    next = had; return b.toString();
  }
  private String op(int d) { List<Def> l = new ArrayList<>(); for (Def f : can) if (f.args == 1 && f.op < 0 && f.of == null && f.gives == 'n' && (next || !f.next)) l.add(f); if (!l.isEmpty() && p(2)) return l.get(r.nextInt(l.size())).name; String z = "z" + ++names; return "LAMBDA " + z + " : " + with("n", z, d); }
  private Def some(char gives) { List<Def> l = new ArrayList<>(); for (Def f : can) if (f.gives == gives && (next && (!only || !f.next || named.contains(f.name)) || !f.next)) { l.add(f); if (only && f.next) { l.add(f); l.add(f); } } return l.isEmpty() ? null : l.get(Math.max(r.nextInt(l.size()), r.nextInt(l.size()))); }
  private String n(int d) {
    if (d <= 0 || p(6)) { if (next && !only && p(5)) { String k = known(); if (!late.contains(k)) return "(" + k + ")'"; } return p(4) ? "" + r.nextInt(4) : known(); }
    if (bad && p(30)) return fail(); if (loud && prints < 9 && p(9)) return "Print(<<" + ++prints + ", " + known() + ">>, " + n(d - 1) + ")";
    if (!p(3)) { Def f = some('n'); if (f != null) return call(f, d); }
    // TLCEval keeps a constant value if there is no name around it. TLCGet("level") fails before the search, so the constant is worked out during it
    if (loud && p(9)) return p(2) ? "TLCEval(Print(" + ++names + ", 2))" : "(IF TLCGet(\"level\") > 0 THEN TLCEval(" + (p(2) ? "Print(" + ++names + ", 1)" : "RandomElement(1..1000)") + ") ELSE 0)";
    if (p(8)) { String k = known(), q = known(); return "(" + k + " + " + q + " + " + k + " * " + q + ")"; }
    String x = "y" + ++names;
    switch (r.nextInt(13)) {
      case 0: case 1: return "(" + n(d - 1) + of(" + ", " - ", " + ", " * ") + n(d - 1) + ")"; case 2: return "(IF " + b(d - 1) + " THEN " + n(d - 1) + " ELSE " + n(d - 1) + ")"; case 3: case 4: return "(LET " + x + " == " + kept(x, n(d - 1)) + " IN " + with("n", x, d - 1) + ")";
      case 5: { String z = "w" + names, o = "L" + names; Def f = new Def(o, 1, 'n', false, -1); boolean had = next; next = false; String body = with("n", z, d - 1); next = had; can.add(f); String s = n(d - 1); can.remove(f); return "(LET " + o + "(" + z + ") == " + body + " IN " + s + " + " + o + "(" + known() + "))"; }
      case 6: return "Cardinality({" + x + " \\in 0..3 : " + with("b", x, d - 1) + "})"; case 7: return "Cardinality({" + with("n", x, d - 1) + " : " + x + " \\in 0..2})"; case 8: return "[" + x + " \\in 0..2 |-> " + with("n", x, d - 1) + "][" + r.nextInt(3) + "]";
      case 9: return "[<<" + n(d - 1) + ", " + n(d - 1) + ">> EXCEPT ![" + of("1", "2") + "] = @ + " + n(d - 1) + "][" + of("1", "2") + "]"; case 10: return "(CHOOSE " + x + " \\in 0..4 : " + with("b", x, d - 1) + " \\/ " + x + " = 4)"; case 11: return "[a |-> " + n(d - 1) + ", b |-> " + n(d - 1) + "]." + of("a", "b");
      default: return "Len(<<" + n(d - 1) + ", " + n(d - 1) + ">>)";
    }
  }
  /** What an instance puts in place of a variable: a name, an expression, one that prints whenever TLC works it out, or a name of a definition. */
  private String given() { return p(3) ? known() : loud && p(2) ? "Print(<<" + (100 + ++names) + ", " + known() + ">>, " + n(p(2) ? 0 : 1) + ")" : n(1); }
  private String kept(String x, String v) { if (later(v, can)) late.add(x); return v; }
  private String b(int d) {
    if (d <= 0) return "(" + known() + of(" < ", " = ", " # ", " >= ") + r.nextInt(4) + ")"; if (bad && p(40)) return of("1", "(1 = \"a\")", "<<>>"); if (loud && prints < 9 && p(12)) return "(PrintT(<<" + ++prints + ", " + known() + ">>) /\\ " + b(d - 1) + ")";
    if (!p(3)) { Def f = some('b'); if (f != null) return call(f, d); }
    String x = "y" + ++names;
    switch (r.nextInt(12)) {
      case 0: return "(" + b(d - 1) + of(" /\\ ", " \\/ ", " => ") + b(d - 1) + ")"; case 1: return "(~" + b(d - 1) + ")"; case 2: case 3: { String z = "x" + names; return "(" + of("\\A ", "\\E ") + (p(2) ? x + " \\in 0..2" : x + of(", ", " \\in 1..2, ") + z + " \\in 0..1") + " : " + with("b", x, d - 1) + ")"; }
      case 4: return "(LET " + x + " == " + kept(x, n(d - 1)) + " IN " + with("b", x, d - 1) + ")"; case 5: return "(" + n(d - 1) + " \\in {" + n(d - 1) + ", " + n(d - 1) + "})"; case 6: if (asks) { boolean had = next; next = false; asks = false; String s = "(ENABLED (x' = " + n(d - 1) + " /\\ y' = " + n(d - 1) + "))"; next = had; asks = true; return s; } return "TRUE";
      case 8: case 9: if (next && !only) { String k = known(), q = known(); if (!late.contains(k)) return "((" + k + ")'" + of(" > ", " = ", " # ", " <= ") + q + ")"; } return "(" + n(d - 1) + " # " + n(d - 1) + ")";
      case 7: if (next && !only) { boolean had = next; next = false; String k = known(), s = late.contains(k) ? "TRUE" : "(UNCHANGED " + k + ")"; next = had; return s; }
      default: return "(" + n(d - 1) + of(" < ", " <= ", " = ", " # ", " > ") + n(d - 1) + ")";
    }
  }
  /** The definitions of a module. `own`: its constants and variables; `more`: what an instance in it has. */
  private void defs(StringBuilder b, Mod m, String prefix, List<Def> more, int count, boolean theorems) {
    List<String> had = in; in = new ArrayList<>(m.values); can = new ArrayList<>(more);
    for (int i = 0; i < count; i++) {
      boolean step = p(3), high = p(6), cond = p(3); int args = high ? 2 : r.nextInt(3); String name = prefix + (i + 1); only = step && p(2); List<String> values = new ArrayList<>(in); List<Def> before = new ArrayList<>(can); StringBuilder h = new StringBuilder(name); next = step; asks = !step && p(5);
      if (args > 0) { h.append('('); for (int k = 0; k < args; k++) { String a = "a" + (++names); h.append(k > 0 ? ", " : ""); if (high && k == 0) { h.append("F" + names + "(_)"); can.add(new Def("F" + names, 1, 'n', false, -1)); } else { h.append(a); in.add(a); in.add(a); } } h.append(')'); }
      String body = cond ? b(3) : n(3); boolean o = only; next = asks = only = false; in = values; can = before; if (o && later(body, can)) named.add(name); b.append(h).append(" == ").append(body).append('\n'); Def d = new Def(name, args, cond ? 'b' : 'n', later(body, can), high ? 0 : -1);
      if (high) { String f = h.substring(h.indexOf("(") + 1, h.indexOf("(_)")); int k = body.split(f + "(?![0-9])", -1).length - 1; d = new Def(name, args, d.gives, d.next, 0, null, k == 1 && !d.next && !body.contains("ENABLED")); } m.defs.add(d); can.add(d);
      if (theorems && p(2)) { next = !p(3); String t = "T" + prefix + (i + 1), f = b(2); next = false; boolean l = later(f, can); boolean two = p(3); b.append("THEOREM ").append(t).append(" == ").append(two ? "/\\ " + f + "\n   /\\ TRUE" : f).append('\n'); named.add(t); named.add(t + "!1"); m.defs.add(new Def(t, 0, 'b', l, -1)); if (two) m.defs.add(new Def(t + "!1", 0, 'b', l, -1)); }
    }
    in = had;
  }
  /** What an instance has, for whoever uses it. */
  private List<Def> of(Mod m, String i, int args) { List<Def> l = new ArrayList<>(); for (Def d : m.defs) { if (args == 0) { l.add(new Def(i + "!" + d.name, d.args, d.gives, d.next, d.op, null, d.free)); if (named.contains(d.name)) named.add(i + "!" + d.name); } else if (d.op < 0 && d.of == null && d.name.indexOf('!') < 0) l.add(new Def(d.name, d.args + args, d.gives, d.next, -1, i, false)); } return l; }
  private static final String HEAD = "EXTENDS Integers, Sequences, FiniteSets, TLC\n";
  /** The files of a model: the module with this name, and up to two that it has instances of. */
  private Map<String, String> model(String name) {
    boolean two = p(2); Mod inner = new Mod(), mid = new Mod(), top = new Mod(); Map<String, String> files = new LinkedHashMap<>(); String v = of("v", "x", "y"), c = of("c", "k"), w = of("w", "v", "x"); List<Def> more = new ArrayList<>();
    boolean low = two && !c.equals("k") && !w.equals(v) && p(2), high = v.equals("v") && !(low && w.equals("x")) && p(2);
    StringBuilder root = new StringBuilder("---- MODULE " + name + " ----\n" + HEAD + "VARIABLES x, y, out\n"); top.values.addAll(List.of("x", "x", "y")); if (high) { defs(root, top, "Q", List.of(), 1 + r.nextInt(2), false); mid.values.addAll(top.values); }
    StringBuilder t = new StringBuilder("---- MODULE " + name + "m ----\n" + HEAD + "CONSTANT k\nVARIABLE " + v + "\n"); mid.values.addAll(List.of("k", v, v)); if (low) { defs(t, mid, "P", top.defs, 1 + r.nextInt(2), false); inner.values.addAll(mid.values); }
    if (two) { StringBuilder i = new StringBuilder("---- MODULE " + name + "i ----\n" + HEAD + "CONSTANT " + c + "\nVARIABLE " + w + "\n"); inner.values.addAll(List.of(c, w, w)); List<Def> known = new ArrayList<>(low ? mid.defs : List.of()); if (low) known.addAll(top.defs); defs(i, inner, "I", known, 2 + r.nextInt(3), true); i.append("====\n"); if (low) t.append(i); else files.put(name + "i", i.toString()); }
    in = new ArrayList<>(mid.values); can = new ArrayList<>(); next = false;
    if (two) { boolean arg = p(2); String q = "q" + ++names; if (arg) { in.add(q); in.add(q); in.add(q); } t.append("N").append(arg ? "(" + q + ")" : "").append(" == INSTANCE ").append(name).append("i WITH ").append(c).append(" <- ").append(of("k", "2", "(k + 1)", "(1 + 1)")).append(w.equals(v) && p(2) ? "" : ", " + w + " <- " + given()).append("\n"); more.addAll(of(inner, "N", arg ? 1 : 0)); }
    more.addAll(mid.defs); if (high) more.addAll(top.defs); defs(t, mid, "M", more, 3 + r.nextInt(3), true);
    // definitions that need no name of the module, so an instance hands nothing on to them; TLCEval keeps a constant value if there is no name around it, and in an instance there is one. TLCGet("level") fails before the search, so Late has no value then. For `Two`, run it with `-Dall=-Dtlc2.tool.impl.SpecProcessor.vetoed=J!Two`
    boolean kept = p(2); if (kept) t.append("Kept == TLCEval(" + (p(2) ? "Print(" + ++names + ", 2)" : "RandomElement(1..1000)") + ")\nTwo == Kept + Kept\nLate == IF TLCGet(\"level\") > 0 THEN Kept + Kept ELSE 0\nLate2(q) == IF q > 50 THEN 0 ELSE Late + q\n"); if (high) root.append(t).append("====\n"); else files.put(name + "m", t + "====\n"); t = root; List<Def> all = new ArrayList<>(top.defs);
    for (int i = 0; i < 2; i++) { boolean arg = p(2); String q = "q" + ++names; can = new ArrayList<>(); in = new ArrayList<>(top.values); if (arg) { in.add(q); in.add(q); in.add(q); } t.append(i == 0 ? "J" : "K").append(arg ? "(" + q + ")" : "").append(" == INSTANCE ").append(name).append("m WITH k <- ").append(of("1", "2", "3", "(2 - 1)")).append(!v.equals("v") && p(3) ? "" : ", " + v + " <- " + given()).append("\n"); all.addAll(of(mid, i == 0 ? "J" : "K", arg ? 1 : 0)); }
    defs(t, top, "D", all, 5, false); String[] ways = new String[2]; List<Def> had = new ArrayList<>(can);
    for (int i = 0; i < 2; i++) {
      in = new ArrayList<>(top.values); can = new ArrayList<>(had); next = false; String a = n(2), b = n(1); next = true; StringBuilder o = new StringBuilder();
      for (int j = 0; j < 4; j++) { Def f = some(p(2) ? 'n' : 'b'); if (f == null) f = had.get(had.size() - 1); if (j > 0) o.append(", "); o.append(call(f, 2)); } String then = ""; for (int j = 0; j < 2; j++) if (p(2)) { Def f = some('b'); if (f != null) then += p(3) ? " /\\ (" + call(f, 1) + " \\/ x < 9)" : " /\\ (" + call(f, 1) + ")"; } next = false; String first = ""; if (p(3)) { Def f = some('b'); if (f != null) first = "/\\ " + call(f, 1) + " "; } if (kept) for (String l : t.toString().split("\n")) if (l.matches("[JK](\\(\\w+\\))? == INSTANCE .*") && p(2)) o.append(", " + l.charAt(0) + (l.charAt(1) == '(' ? "(" + n(0) + ")" : "") + of("!Two", "!Late", "!Late2(" + n(0) + ")")); ways[i] = first + "/\\ x' = (" + a + ") % 4 /\\ y' = (" + b + " + x + 1) % 5 /\\ out' = <<" + o + ">>" + then;
    }
    in = new ArrayList<>(top.values); can = new ArrayList<>(had); next = false; String first = ""; if (p(3)) { Def f = some('b'); if (f != null) first = " /\\ (" + call(f, 1) + " \\/ x = 0)"; } Def con = p(3) ? some('b') : null; t.append("Init == x \\in 0..1 /\\ y = 0 /\\ out = <<>>" + first + "\nCon == " + (con == null ? "TRUE" : call(con, 1) + " \\/ TRUE") + "\nNext == TLCGet(\"level\") < 4 /\\ (\\/ ").append(ways[0]).append("\n   \\/ ").append(ways[1]).append(")\nInv == (").append(b(2)).append(") \\/ TRUE\n"); files.put(name, t + "====\n"); return files;
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); for (int i = 0; i < n; i++) { String m = "W" + seed + "_" + i; for (Map.Entry<String, String> e : new Within(seed * 100003 + i).model(m).entrySet()) Files.writeString(d.resolve(e.getKey() + ".tla"), e.getValue()); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCONSTRAINT Con\nCHECK_DEADLOCK FALSE\n"); } }
}
