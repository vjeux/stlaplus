import java.nio.file.*; import java.util.*;

/**
 * Configured DIR SEED COUNT: writes specifications in which most of the work is said in the configuration file: constants and definitions that it replaces by others, with and without arguments, in the main module and in one that is extended or instantiated (`N <- Op`, `N <- [M]Op`, `N = [M]3`), model values with and without a type, and definitions
 * in all places that it can name: SPECIFICATION or INIT and NEXT, INVARIANT, PROPERTY, CONSTRAINT, ACTION_CONSTRAINT, VIEW, SYMMETRY, ALIAS, POSTCONDITION, CHECK_DEADLOCK.
 *
 * Nearly each model has exactly one thing that somebody can notice besides its states: something that prints, counts with TLCSet, draws with RandomElement, warns, or fails. With more than one, a mistake hides behind the others, because the program goes the slow way for all of them as soon as it finds one.
 * That thing stands in one place, and is asked for in one way: by its name, through definitions, behind a prime, in ENABLED or UNCHANGED, in an instance, or by the configuration file itself. The first line of each module says which.
 *
 * Run them with `Output.java`, which compares with TLC what is printed and all states, without code and with code from the first state, and counts how many states came from code.
 */
public class Configured {
  final Random r; Configured(final Random r) { this.r = r; } boolean p(final int n) { return r.nextInt(n) == 0; } String of(final String... l) { return l[r.nextInt(l.length)]; }
  final StringBuilder in = new StringBuilder(), cfg = new StringBuilder(), sub = new StringBuilder(); final List<String> consts = new ArrayList<>(); int names;

  /** What somebody can notice. `num`: a number between 0 and 3 that is that or does it. */
  String special(final String kind, final String a) {
    switch (kind) {
      case "prints": return "Print(<<\"at\", " + a + ">>, " + a + ")"; case "counts": return "(IF TLCSet(7, TLCGet(7) + 1) THEN " + a + " ELSE 0)"; case "draws": return wide ? "RandomElement(1..1000000)" : "RandomElement(0..3)"; case "draws one": return "(" + a + (wide ? " + RandomElement(1..1000000))" : " + RandomElement({0, 1}))");
      case "warns": return "[[f |-> " + a + "] EXCEPT !.g = 1].f"; case "fails": return "(IF " + a + " = 3 THEN Head(<<>>) ELSE " + a + ")"; case "fails late": return "(IF n > 6 /\\ " + a + " = 1 THEN CHOOSE q \\in {} : TRUE ELSE " + a + ")"; case "keeps": return wide ? "TLCEval(RandomElement(1..1000000))" : "TLCEval(RandomElement(0..3))"; case "level": return "(TLCGet(\"level\") % 4)";
      default: return a; // "nothing"
    }
  }
  /** A third of the models: something by chance, printed or counted that the configuration puts in place of another name, and that is asked for twice where the next state counts. */ boolean aimed;
  /** By chance: from so many that two draws are never the same. Then whoever asks once in place of twice gives another answer. */ boolean wide;
  static final String[] KINDS = {"prints", "prints", "prints", "counts", "counts", "draws", "draws", "draws", "draws", "draws one", "warns", "fails", "fails late", "keeps", "level", "nothing"};
  /** An ordinary number of the state. */
  String num() { return of("n", "m", "1", "2", "(n % 4)", "((n + m) % 3)", "K", "W"); }
  String cond() { return of("n >= 0", "m < 9", "n # 99", "n \\in 0..99", "TRUE", "K >= 0", "m = m"); }

  /** The definition or constant that the configuration replaces, and what it is replaced by: in how many arguments, in which module. */
  String write(final int no) {
    final String kind = aimed ? of("draws", "draws", "draws one", "keeps", "prints", "prints", "counts") : KINDS[r.nextInt(KINDS.length)]; final boolean state = !kind.equals("draws") && !kind.equals("keeps"); final int args = p(aimed ? 6 : 3) ? 1 + r.nextInt(2) : 0; final String how = aimed ? of("constant", "constant", "definition", "definition", "module", "instance") : of("constant", "constant", "constant", "constant", "definition", "definition", "definition", "module", "module", "value", "instance", "plain");
    // a constant can only be replaced by something that asks for no variable, if it has no arguments
    final String a = args > 0 ? "a" : how.equals("constant") || how.equals("module") && p(2) || how.equals("instance") ? of("1", "2", "K") : of("n % 4", "m", "1", "K"), body = special(kind, a), params = args == 0 ? "" : args == 1 ? "(a)" : "(a, b)", call = args == 0 ? "" : args == 1 ? "(" + num() + ")" : "(" + num() + ", " + num() + ")"; String name = "L";
    switch (how) {
      case "constant": consts.add(args == 0 ? "L" : args == 1 ? "L(_)" : "L(_, _)"); in.append("OpL").append(params).append(" == ").append(body).append('\n'); cfg.append("CONSTANT L <- OpL\n"); break;
      case "definition": in.append("L").append(params).append(" == 1\nOpL").append(params).append(" == ").append(body).append('\n'); cfg.append("CONSTANT L <- OpL\n"); break;
      case "module": sub.append("L").append(params).append(" == 1\nLL").append(params).append(" == L").append(args == 0 ? "" : args == 1 ? "(a)" : "(a, b)").append('\n'); in.append("OpL").append(params).append(" == ").append(body).append('\n'); cfg.append("CONSTANT L <- [Sub").append(no).append("]OpL\n"); name = of("LL", "L", "C"); if (name.equals("C")) { consts.add(args == 0 ? "C" : args == 1 ? "C(_)" : "C(_, _)"); cfg.append("CONSTANT C <- LL\n"); } break;
      case "value": sub.append("Lv == 1\nL").append(params).append(" == ").append(p(2) ? "Lv" : "Lv + 0").append('\n'); in.append("Lx").append(params).append(" == ").append(body).append('\n'); cfg.append(p(2) ? "CONSTANT Lv = 3\n" : "CONSTANT Lv = [Sub" + no + "]3\n"); name = p(2) ? "Lx" : "L"; break;
      case "instance": in.append("I == INSTANCE Inn").append(no).append(" WITH v <- ").append(of("n", "m", "n + m")).append(", C <- ").append(state && p(2) ? body.replace("a", "K") : special(kind, "K")).append('\n'); name = "I!L"; break;
      default: in.append("L").append(params).append(" == ").append(body).append('\n');
    }
    if (how.equals("instance")) return ask(name, "", kind, how); return ask(name, call, kind, how);
  }
  /** A condition that asks for `x` twice or more, through an argument, a name of a LET, or a definition: TLC works it out again each time if it isn't known by then, so with something by chance the two are different, and what prints prints twice. */
  String twice(final String x) {
    switch (r.nextInt(8)) {
      case 0: in.append("Same(e) == e = e + 0 * n\n"); return "Same(" + x + ")"; case 1: in.append("Same(e) == e ").append(of("=", "<=", ">=")).append(" e\n"); return "Same(" + x + ")"; case 2: return "(LET z == " + x + " IN z = z" + of("", " + 0 * m") + ")";
      case 3: in.append("One(e) == e + 0 * n\nTwo2(e) == One(e) = One(e)\n"); return "Two2(" + x + ")"; case 4: in.append("Same(e) == \\A w \\in 1..2 : e + w = e + w\n"); return "Same(" + x + ")"; case 5: in.append("Op(F(_), e) == F(e)\n"); return "Op(LAMBDA q : q = q, " + x + ")";
      case 6: in.append("Same(e) == IF n > 2 THEN e = e ELSE TRUE\n"); return "Same(" + x + ")"; default: in.append("Tw == ").append(x).append("\nTe == Tw = Tw\n"); return "Te";
    }
  }
  /** In which way it is asked for. */
  String ask(final String name, final String call, final String kind, final String how) {
    String x = name + call; final String way = aimed && !p(4) ? "itself" : of("itself", "itself", "itself", "itself", "itself", "itself", "definition", "two", "let", "operator", "argument", "loop", "set", "if");
    switch (way) {
      case "definition": in.append("D1 == ").append(x).append('\n'); x = "D1"; break; case "two": in.append("D1 == ").append(x).append(" + ").append(num()).append("\nD2 == D1 % 5\n"); x = "D2"; break; case "let": x = "(LET z == " + x + " IN z" + of("", " + z") + ")"; break;
      case "operator": in.append("Ap(F(_), e) == F(e)\n"); x = "Ap(LAMBDA q : q + " + x + ", " + num() + ")"; break; case "argument": in.append("Two(e) == ").append(of("e + e", "0", "IF n > 3 THEN e ELSE 1", "e")).append('\n'); x = "Two(" + x + ")"; break;
      case "loop": x = "(IF \\E w \\in 1..2 : " + x + " = w THEN 1 ELSE 0)"; break; case "set": x = "Cardinality({" + x + ", 1})"; break; case "if": x = "(IF " + cond() + " THEN " + x + " ELSE 1)"; break; default:
    }
    said = kind + ", " + how + ", " + way; return x;
  }
  String said; /** `-Dlarge=N`: a third of the models has between N and 2 N states in a row, so that there is code without an option for that. */ static final int LARGE = Integer.getInteger("large", 0);

  /**
   * `-Dagain=N`: one of N models is of this kind. A definition reads no variable, but what the configuration puts in place of a constant, and is asked for the same thing several times in each state, with arguments whose values are there already. Whoever keeps what it gave for its last arguments has to see that this can print, count, draw, warn or fail,
   * or be a set that TLC keeps as it was written until somebody lists or sorts it: that shows in the text of an error, so in one state near the end somebody asks whether "a" is in there.
   */
  static final int AGAIN = Integer.getInteger("again", 0);
  static void again(final Path dir, final int no, final Random r) throws Exception {
    final Configured c = new Configured(r); c.wide = true; final String k = "Configured" + no, how = c.of("constant", "constant", "constant", "definition", "definition", "module", "instance", "plain"), kind = c.of("nothing", "nothing", "draws", "draws one", "prints", "prints", "counts", "warns", "fails", "keeps", "set", "set", "set", "record"); final int top = 6 + r.nextInt(LARGE > 0 && r.nextInt(3) == 0 ? LARGE : 20), args = kind.equals("set") || kind.equals("record") || c.p(2) ? 0 : 1;
    final String value = kind.equals("set") ? c.of("{3, 1, 2}", "{x \\in {5, 1, 3} : x < 9}", "{3, 1} \\cup {2}", "{x + 1 : x \\in {4, 0, 2}}", "SUBSET {2, 1}", "[{2, 1} -> {3, 0}]", "UNION {{4, 1}, {2}}", "1..3") : kind.equals("record") ? c.of("[z |-> 1, b |-> 2]", "[b |-> {2, 1}, a |-> 1]", "[i \\in {3, 1, 2} |-> i]") : c.special(kind.equals("fails") ? "fails" : kind, args == 1 ? "a" : c.of("1", "2", "3"));
    final String params = args == 1 ? "(a)" : "", call = args == 1 ? "(p)" : ""; final StringBuilder m = new StringBuilder(), f = new StringBuilder("CONSTANT K = 2\n"), sub = new StringBuilder(); String name = "L", consts = "K";
    switch (how) {
      case "constant": consts += args == 1 ? ", L(_)" : ", L"; m.append("OpL").append(params).append(" == ").append(value).append('\n'); f.append("CONSTANT L <- OpL\n"); break; case "definition": m.append("L").append(params).append(" == 1\nOpL").append(params).append(" == ").append(value).append('\n'); f.append("CONSTANT L <- OpL\n"); break;
      case "module": sub.append("L").append(params).append(" == 1\nLL").append(params).append(" == L").append(args == 1 ? "(a)" : "").append('\n'); m.append("OpL").append(params).append(" == ").append(value).append('\n'); f.append("CONSTANT L <- [Sub").append(no).append("]OpL\n"); name = c.of("L", "LL", "C"); if (name.equals("C")) { consts += args == 1 ? ", C(_)" : ", C"; f.append("CONSTANT C <- LL\n"); } break;
      case "instance": m.append("I == INSTANCE Inn").append(no).append(" WITH C <- ").append(args == 1 ? value.replaceAll("\\ba\\b", "K") : value).append('\n'); name = "I!L"; break; default: m.append("L").append(params).append(" == ").append(value).append('\n');
    }
    final String x = name + (how.equals("instance") ? "" : call), z = kind.equals("set") ? c.of("(IF p \\in " + x + " THEN 1 ELSE 0)", "Cardinality(" + x + ")", "(IF " + x + " = {} THEN 1 ELSE 2)", "Cardinality({y \\in " + x + " : y = y})", "(IF {p} \\subseteq " + x + " THEN 1 ELSE 0)") : kind.equals("record") ? c.of("(IF " + x + " = " + x + " THEN 1 ELSE 0)", "Cardinality(DOMAIN " + x + ")", "(IF " + x + " = [b |-> 2] THEN 1 ELSE 0)") : x;
    // at least six expressions: below that nobody keeps an answer
    m.append("Ag(p, q) == ").append(c.of("(p + q) * 2 + " + z + " + 0 * q", "IF p > q THEN " + z + " + p * 2 ELSE " + z + " + q + p", "LET u == p + q IN u + " + z + " + u * 2", "Cardinality({p, q, p + 1, 7}) + " + z + " + p", "[a |-> p + " + z + ", b |-> q * 2 + p].a")).append('\n'); if (c.p(3)) m.append("Ag2(p) == Ag(p, 1) + Ag(p, 1) + p\n");
    final String ask = m.indexOf("Ag2(") >= 0 ? "Ag2(v)" : c.of("Ag(v, 1)", "Ag(v, v)", "Ag(v, w)"), v = c.of("n % 2", "n % 3", "1", "m % 2"), front = "\\E v \\in {" + v + "} : \\E w \\in {1} : "; final String place = c.of("next", "next", "invariant", "property", "constraint", "action constraint", "view", "init"); String next = "n' = (n + 1) % " + top + " /\\ m' = (m + n) % 3", init = "n = 0 /\\ m = 0", t = c.of(ask + " = " + ask, ask + " + 0 * m = " + ask, ask + " >= 0 /\\ " + ask + " # 99", "\\A y \\in 1..2 : " + ask + " + y = " + ask + " + y"); final StringBuilder d = new StringBuilder(); final int late = top - 2;
    switch (place) { case "next": next = "n' = (n + 1) % " + top + " /\\ " + front + "m' = (" + ask + " + " + ask + ") % " + c.of("5", "1000003"); break; case "invariant": d.append("Iv == ").append(front).append(t).append('\n'); f.append("INVARIANT Iv\n"); break; case "property": d.append("Py == [][").append(front).append(c.of(t, "(" + t + ")'")).append("]_n\n"); f.append("PROPERTY Py\n"); break; case "constraint": d.append("Cn == ").append(front).append(t).append('\n'); f.append("CONSTRAINT Cn\n"); break; case "action constraint": d.append("Ac == ").append(front).append(c.of(t, "(" + t + ")'")).append('\n'); f.append("ACTION_CONSTRAINT Ac\n"); break; case "view": d.append("Vi == <<n, m, ").append(front).append(t).append(">>\n"); f.append("VIEW Vi\n"); break; default: init = "n = 0 /\\ " + front + "m = (" + ask + " + " + ask + ") % 5"; }
    if (kind.equals("set") || kind.equals("record")) { d.append("Late == n < ").append(late).append(" \\/ ").append(kind.equals("set") ? c.of("\"a\" \\in " + x, "<<1>> \\in " + x) : c.of("3 \\in DOMAIN " + x, x + "[7] = 1", "PrintT(" + x + ")")).append('\n'); f.append("INVARIANT Late\n"); }
    final StringBuilder all = new StringBuilder("---- MODULE " + k + " ----\n\\* " + kind + ", " + how + ", again, " + place + "\nEXTENDS Integers, Sequences, FiniteSets, TLC" + (sub.length() > 0 ? ", Sub" + no : "") + "\nCONSTANT " + consts + "\nVARIABLES n, m\n" + (kind.equals("counts") ? "ASSUME TLCSet(7, 0)\n" : "")).append(m).append(d).append("Init == ").append(init).append("\nNext == ").append(next).append("\n====\n"); f.append("INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
    Files.writeString(dir.resolve(k + ".tla"), all.toString()); Files.writeString(dir.resolve(k + ".cfg"), f.toString()); if (sub.length() > 0) Files.writeString(dir.resolve("Sub" + no + ".tla"), "---- MODULE Sub" + no + " ----\nEXTENDS Integers\n" + sub + "====\n"); if (how.equals("instance")) Files.writeString(dir.resolve("Inn" + no + ".tla"), "---- MODULE Inn" + no + " ----\nEXTENDS Integers\nCONSTANT C\nL == C\n====\n");
  }

  /** One specification: where the thing stands, and what else the configuration names. */
  static void one(final Path dir, final int no, final Random r) throws Exception {
    final Configured c = new Configured(r); c.aimed = r.nextInt(3) == 0; c.wide = c.aimed || r.nextInt(3) > 0; final String x = c.write(no), k = "Configured" + no; final boolean large = LARGE > 0 && r.nextInt(3) == 0; final int top = large ? LARGE + r.nextInt(LARGE) : 5 + r.nextInt(25);
    final String place = c.aimed ? c.of("prime", "prime", "prime", "property", "property", "property", "action constraint", "invariant prime", "enabled", "spec", "constraint", "invariant", "named") : c.of("next", "next", "prime", "prime", "prime", "prime", "prime", "init", "invariant", "invariant", "invariant prime", "constraint", "action constraint", "action constraint", "view", "alias", "postcondition", "property", "property", "property", "property", "enabled", "unchanged", "spec", "named", "named", "assume"); final boolean spec = place.equals("spec") || place.equals("property") || c.p(3);
    String next = "n' = (n + 1) % " + top + " /\\ m' = " + c.of("(m + n) % 3", "m", "(m + 1) % 2", "n % 2"), init = "n = 0 /\\ m = 0"; final StringBuilder d = new StringBuilder(); final List<String> inv = new ArrayList<>(), prop = new ArrayList<>(), con = new ArrayList<>(), act = new ArrayList<>(), post = new ArrayList<>(); String view = null, alias = null, sym = null;
    final String t = !c.aimed && r.nextInt(5) < 2 ? c.of(x + " >= 0", x + " < 3", x + " # 2", x + " \\in 0..4", x + " = " + x) : c.twice(x), u = r.nextInt(3) == 0 ? "(" + t + ")'" : "(" + t + ")";
    switch (place) {
      case "next": next = c.of("n' = (n + 1) % " + top + " /\\ m' = " + x, "n' = (n + " + x + ") % " + top + " /\\ m' = 0", next + " /\\ " + t, "\\E e \\in 0..1 : n' = (n + 1) % " + top + " /\\ m' = (e + " + x + ") % 4", t + " /\\ " + next); break;
      case "prime": next = c.of(next + " /\\ (" + x + ")' >= 0", next + " /\\ (" + x + " + n)' > 0", next + " /\\ (" + x + " < 3)'", next + " /\\ (IF (" + x + ")' > 1 THEN n < " + (top - 2) + " ELSE TRUE)", next + " /\\ (" + x + ")' # 2", next + " /\\ (" + x + " = m)' = (" + x + " = m)'", next + " /\\ (" + t + ")'", next + " /\\ (" + t + ")'", next + " /\\ ((" + t + ")' \\/ n > 3)"); break;
      case "init": init = c.of("n = 0 /\\ m = " + x, "n \\in 0..1 /\\ m = " + x + " % 3", "m = 0 /\\ n = " + x, "n \\in {" + x + ", 1} /\\ m = 0", "n = 0 /\\ m = 0 /\\ " + t); break;
      case "invariant": inv.add(t); break; case "invariant prime": act.add("(" + t + ")'"); break; case "constraint": con.add(t); break; case "action constraint": act.add(c.of(t, "n' # n \\/ " + t, "(" + x + ")' >= " + x, "[" + t + "]_n", "(" + t + ")'", "(" + t + ")'")); break; case "view": view = "<<n, " + c.of(x, "m, " + x) + ">>"; break;
      case "alias": alias = "[n |-> n, x |-> " + x + "]"; inv.add("n < " + (top - 2)); break; case "postcondition": post.add(t); break; case "property": prop.add(c.of("[](" + t + ")", "[][" + t + "]_n", "[][(" + t + ")']_n", "[][(" + t + ")']_n", "[][(" + t + ")']_n", "[][(" + t + ")']_<<n, m>>", "[][" + u + " \\/ n > 4]_n", "[]<>(" + t + ")", "<>(" + t + ")", "[][(" + x + ")' >= 0]_<<n, m>>", "(n = 1) ~> (" + t + ")", "WF_n(" + t + " /\\ n' = n + 1)")); break;
      case "enabled": inv.add("ENABLED (n' = n + 1 /\\ " + t + ")"); break; case "unchanged": next = next + " /\\ (UNCHANGED (" + x + ") \\/ TRUE)"; break; case "spec": break; case "assume": d.append("ASSUME ").append(t.contains(" n") || t.contains("m") ? "K >= 0" : "K >= 0 /\\ TRUE").append('\n'); break; default: // "named": the configuration names it itself
        in(c, d, inv, prop, con, act, post, t, x); if (c.p(3)) view = x; break;
    }
    if (c.p(4)) inv.add("n < " + (top + 1)); if (c.p(6)) inv.add("n # " + (top - 1)); if (c.p(6)) con.add("n < " + (top + 5)); if (c.p(8)) act.add("n' >= 0"); if (c.p(8) && view == null) view = "<<n, m>>"; if (c.p(9) && alias == null) alias = "[n |-> n, k |-> n + m]"; if (c.p(8)) post.add("K = 2"); if (c.p(8) && spec) prop.add("[](n >= 0)");
    // model values, and a symmetry that changes nothing unless the states have one of them
    final boolean many = c.p(5); if (many) { c.consts.add("Ps"); c.cfg.append("CONSTANTS a1 = a1\n  a2 = a2\n  Ps = {a1, a2}\n"); c.consts.add("a1"); c.consts.add("a2"); if (prop.isEmpty() && c.p(2)) { d.append("Sym == Permutations(Ps)\n"); sym = "Sym"; } next = next + " /\\ s' \\in Ps \\cup {s}"; init = init + " /\\ s \\in Ps"; }
    final boolean typed = c.p(6); if (typed) { c.consts.add("T_x"); c.cfg.append("CONSTANT T_x = ").append(c.of("T_x", "T_x", "1")).append('\n'); inv.add("T_x = T_x"); }
    final String ex = c.sub.length() > 0 ? ", Sub" + no : "", vars = "<<n, m" + (many ? ", s" : "") + ">>"; final StringBuilder m = new StringBuilder("---- MODULE " + k + " ----\n\\* " + c.said + ", " + place + "\nEXTENDS Integers, Sequences, FiniteSets, TLC" + ex + "\nCONSTANT K" + (c.consts.isEmpty() ? "" : ", " + String.join(", ", c.consts)) + "\nVARIABLES n, m" + (many ? ", s" : "") + "\nW == " + c.of("K + 1", "n % 3", "2") + "\n" + (c.said.startsWith("counts") ? "ASSUME TLCSet(7, 0)\n" : ""));
    m.append(c.in).append(d).append("Init == ").append(init).append("\nNext == ").append(next).append('\n'); final StringBuilder f = new StringBuilder("CONSTANT K = 2\n").append(c.cfg);
    if (spec) { m.append("Spec == Init /\\ [][Next]_").append(vars).append(place.equals("spec") ? c.of(" /\\ WF_" + vars + "(Next /\\ " + t + ")", " /\\ [][" + t + "]_n", " /\\ SF_n(n' = n + 1 /\\ " + t + ")") : c.p(2) ? " /\\ WF_" + vars + "(Next)" : "").append('\n'); f.append("SPECIFICATION Spec\n"); } else f.append("INIT Init\nNEXT Next\n");
    names(m, f, "INVARIANT", "Inv", inv, r); names(m, f, "PROPERTY", "Pr", prop, r); names(m, f, "CONSTRAINT", "Con", con, r); names(m, f, "ACTION_CONSTRAINT", "Act", act, r); names(m, f, "POSTCONDITION", "Post", post, r);
    if (view != null) { m.append("Vw == ").append(view).append('\n'); f.append("VIEW Vw\n"); } if (alias != null) { m.append("Al == ").append(alias).append('\n'); f.append("ALIAS Al\n"); } if (sym != null) f.append("SYMMETRY Sym\n"); if (r.nextInt(12) == 0) { m.append("Per == ").append(r.nextBoolean() ? t : "K = 2").append('\n'); f.append("_PERIODIC Per\n"); } f.append("CHECK_DEADLOCK ").append(r.nextBoolean() ? "FALSE" : "TRUE").append('\n');
    Files.writeString(dir.resolve(k + ".tla"), m.append("====\n").toString()); Files.writeString(dir.resolve(k + ".cfg"), f.toString()); if (c.sub.length() > 0) Files.writeString(dir.resolve("Sub" + no + ".tla"), "---- MODULE Sub" + no + " ----\nEXTENDS Integers\n" + c.sub + "====\n");
    if (c.said.contains(", instance")) Files.writeString(dir.resolve("Inn" + no + ".tla"), "---- MODULE Inn" + no + " ----\nEXTENDS Integers\nCONSTANT C\nVARIABLE v\nL == " + c.of("C", "C + v", "IF v > 2 THEN C ELSE 1", "(C + v) % 4") + "\n====\n");
  }
  /** The definition that the configuration names is the one that it replaces, or does the thing itself. */
  private static void in(final Configured c, final StringBuilder d, final List<String> inv, final List<String> prop, final List<String> con, final List<String> act, final List<String> post, final String t, final String x) {
    d.append("Pl == TRUE\nOpP == ").append(t).append('\n'); c.cfg.append("CONSTANT Pl <- OpP\n"); switch (c.r.nextInt(5)) { case 0: inv.add("Pl"); break; case 1: con.add("Pl"); break; case 2: act.add("Pl"); break; case 3: post.add("Pl"); break; default: inv.add("Pl"); con.add("Pl"); }
  }
  /** Some are named in one line, some in two, and some by a definition that only names another one. */
  private static void names(final StringBuilder m, final StringBuilder f, final String word, final String name, final List<String> l, final Random r) {
    if (l.isEmpty()) return; final StringBuilder b = new StringBuilder(); for (int i = 0; i < l.size(); i++) { m.append(name).append(i).append(" == ").append(l.get(i)).append('\n'); String n = name + i; if (l.get(i).matches("\\w+")) n = r.nextBoolean() ? l.get(i) : n; else if (r.nextInt(5) == 0) { m.append(name).append(i).append("x == ").append(n).append('\n'); n = n + "x"; } b.append(i > 0 && r.nextBoolean() ? "\n" + word + " " : " ").append(n); } f.append(word).append(b).append('\n');
  }
  public static void main(final String[] a) throws Exception { final Path dir = Path.of(a[0]); Files.createDirectories(dir); final long seed = Long.parseLong(a[1]); for (int i = 0; i < Integer.parseInt(a[2]); i++) { /* Neighbours have the same first draw if their seeds are neighbours, too, and the bound is a power of two. */ final Random r = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L); if (AGAIN > 0 && r.nextInt(AGAIN) == 0) again(dir, i, r); else one(dir, i, r); } }
}
