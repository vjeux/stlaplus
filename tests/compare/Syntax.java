import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Random modules that use the whole grammar of TLA+: every operator beside every other one, lists of conjuncts, definitions of all kinds,
 * instances, labels, parts of definitions, proofs. Some have mistakes. SANY parses them in Java and in the port, and what it prints, the
 * syntax tree, the semantic graph with all levels and the module after the formatter have to be the same.
 *
 * <pre>
 * java Syntax.java --java JAVA --jar tla2tools.jar --port stla --out DIR [--jobs N] ROUNDS SEED COUNT
 * java Syntax.java ... --show N ROUNDS SEED COUNT     prints everything about module N of the first round
 * java Syntax.java --out DIR ROUNDS SEED COUNT        only writes the modules, for `Levels.java` and `Semantic.java`
 * </pre>
 *
 * The class Worker below runs on both sides, one process for COUNT modules. Exceptions that come often lose their text in compiled Java
 * code, so that is switched off.
 */
public final class Syntax {
  // ---------------------------------------------------------------- the modules

  static final String[] INFIX = {"=>", "-+->", "<=>", "~>", "\\equiv", "/\\", "\\land", "\\/", "\\lor", "=", "#", "/=", "\\in", "\\notin", "<", ">", "<=", ">=", "=<", "\\leq", "\\geq", "\\prec", "\\succ", "\\preceq", "\\succeq", "\\ll",
    "\\gg", "\\subseteq", "\\subset", "\\supset", "\\supseteq", "\\sqsubset", "\\sqsupset", "\\sqsubseteq", "\\sqsupseteq", "|-", "-|", "|=", "=|", "\\sim", "\\simeq", "\\approx", "\\cong", "\\doteq", "\\asymp", "\\propto", ":=", "::=",
    "\\cup", "\\union", "\\cap", "\\intersect", "\\", "@@", ":>", "<:", "..", "...", "$", "$$", "+", "++", "-", "--", "%", "%%", "*", "**", "/", "//", "\\div", "\\cdot", "\\o", "\\circ", "\\bullet", "\\star", "\\bigcirc", "\\oplus", "(+)",
    "\\ominus", "(-)", "\\otimes", "(\\X)", "\\odot", "(.)", "\\oslash", "(/)", "\\uplus", "\\sqcap", "\\sqcup", "|", "||", "&", "&&", "##", "??", "!!", "^", "^^", "\\X", "\\times", "\\wr"};
  static final String[] KNOWN = {"=>", "<=>", "~>", "\\equiv", "/\\", "\\land", "\\/", "\\lor", "=", "#", "/=", "\\in", "\\notin", "\\subseteq", "\\cup", "\\union", "\\cap", "\\intersect", "\\", "\\X", "\\times", "-+->", "\\cdot"};
  static final String[] NUMBERS = {"<", ">", "<=", ">=", "=<", "\\leq", "\\geq", "..", "+", "-", "%", "*", "\\div", "^"};
  static final String[] UNICODE = {"\u2227", "\u2228", "\u21d2", "\u21d4", "\u2208", "\u2209", "\u2260", "\u2264", "\u2265", "\u222a", "\u2229", "\u2286", "\u00d7", "\u219d", "\u22c5", "\u2261", "\u2282", "\u2295", "\u2025", "\u2026"};
  static final String[] PREFIX = {"~", "\\lnot", "\\neg", "-", "[]", "<>", "ENABLED ", "UNCHANGED ", "SUBSET ", "UNION ", "DOMAIN ", "\u00ac", "\u25a1", "\u25c7"};
  static final String[] POSTFIX = {"'", "'", "'", "^+", "^*", "^#"};
  static final String[] STRINGS = {"\"\"", "\"a\"", "\"a b\"", "\"\\\"\"", "\"\\\\\"", "\"\\t\\n\"", "\"(*\"", "\"\\\\*\"", "\"\u00e9\u2208\"", "\"\ud83d\ude00\""};
  static final String[] DIGITS = {"0", "1", "2", "007", "42", "2147483647", "2147483648", "99999999999999999999", "1.5", "0.0", ".5", "3.", "\\b101", "\\B2", "\\o17", "\\O8", "\\hFf", "\\H0g"};

  static final class Name { final String s; final int args; final char kind; Name(String s, int args, char kind) { this.s = s; this.args = args; this.kind = kind; } }

  static final class Gen {
    final Random r;
    final StringBuilder b = new StringBuilder();
    List<Name> scope = new ArrayList<>();
    List<String> modules = new ArrayList<>(List.of("Lib"));
    List<String> infix = new ArrayList<>(Arrays.asList(KNOWN)), steps = new ArrayList<>();
    final boolean unicode, wild, calm;
    int fresh, budget;

    Gen(long seed) { r = new Random(seed); for (int i = 0; i < 3; i++) r.nextInt(); unicode = p(6); wild = p(25); calm = !wild && p(65); }
    boolean p(int percent) { return r.nextInt(100) < percent; }
    String pick(String... a) { return a[r.nextInt(a.length)]; }
    <T> T pick(List<T> l) { return l.get(r.nextInt(l.size())); }
    int col() { return b.length() - (b.lastIndexOf("\n") + 1); }
    void nl(int col) { if (p(3)) b.append(pick(" \\* a line", " (* some (* more *) text *)", " \\*")); b.append('\n').append(" ".repeat(Math.max(0, col))); }
    Gen a(String s) { b.append(s); return this; }
    /** Now and then something else than what belongs here. */
    boolean odd() { return wild && p(2); }
    String fresh() {
      if (!calm && !scope.isEmpty() && p(3)) return pick(scope).s;
      if (!calm && p(3)) return pick("x_1", "_y", "a1b", "é", "WF", "SF_", "in", "x", "C", "1a", "Lib", "TLC", "STRING", "Nat");
      return pick("a", "b", "x", "foo", "Op", "Z") + fresh++;
    }

    void module(String name, int units) {
      a("---- MODULE ").a(name).a(p(90) ? " ----\n" : " --------------\n");
      if (p(70)) {
        String m = pick("Naturals", "Integers", "Reals", "Naturals, Sequences", "TLC", "FiniteSets, Integers", "Bags, TLC", "Lib");
        a("EXTENDS ").a(m).a("\n");
        boolean ints = m.matches(".*(Integers|Reals).*");
        if (ints || m.contains("Naturals") || !calm) { infix.addAll(Arrays.asList(NUMBERS)); scope.add(new Name("Nat", 0, 'c')); }
        if (ints || !calm) scope.add(new Name("Int", 0, 'c'));
      }
      if (p(80)) { a("VARIABLES vx, vy").a(p(20) ? ", vz" : "").a("\n"); scope.add(new Name("vx", 0, 'v')); scope.add(new Name("vy", 0, 'v')); }
      if (p(70)) { a("CONSTANTS cc, cd").a(p(50) ? ", co(_)" : "").a("\n"); scope.add(new Name("cc", 0, 'c')); scope.add(new Name("cd", 0, 'c')); if (b.indexOf("co(_)") >= 0) scope.add(new Name("co", 1, 'c')); }
      for (int i = 0; i < units; i++) { budget = 40; unit(); if (p(97)) a("\n"); }
      a("====").a(p(80) ? "\n" : "");
    }

    void unit() {
      if (p(8)) a("LOCAL ");
      int k = r.nextInt(30);
      if (k < 12 || calm && (k == 13 || k >= 20 && k <= 26)) { definition(0); return; }
      switch (k) {
        case 12: { a(pick("VARIABLE ", "VARIABLES ", "CONSTANT ", "CONSTANTS ")); names(); break; }
        case 13: {
          a(pick("CONSTANT ", "CONSTANTS "));
          int n = r.nextInt(4);
          if (n == 0) { String s = fresh(); a(s).a("(_, _)"); scope.add(new Name(s, 2, 'c')); } else if (n == 1) { String s = pick(INFIX); a("_ ").a(s).a(" _"); infix.add(s); } else if (n == 2) a("-. _"); else a("_ ").a(pick("^+", "^*", "^#"));
          break;
        }
        case 14: case 15: { a(pick("ASSUME ", "ASSUMPTION ", "AXIOM ", "\u2253 ").replace("\u2253", "ASSUME")); if (p(50)) { String s = fresh(); a(s).a(" == "); body(2); scope.add(new Name(s, 0, 't')); } else body(2); break; }
        case 16: case 17: case 18: case 19: theorem(); break;
        case 20: case 21: instance(true); break;
        case 22: a(pick("----", "--------", "-----------------")); break;
        case 23: { String s = fresh(); a("RECURSIVE ").a(s).a("(_)"); scope.add(new Name(s, 1, 'o')); a("\n"); define(s, 1, 2); break; }
        case 24: { // a module inside
          String s = "In" + fresh++;
          List<Name> old = scope;
          List<String> of = infix;
          scope = new ArrayList<>(scope);
          infix = new ArrayList<>(infix);
          a("---- MODULE ").a(s).a(" ----\n");
          if (p(50)) { a("CONSTANT ic\n"); scope.add(new Name("ic", 0, 'c')); }
          int n = 1 + r.nextInt(3);
          for (int i = 0; i < n; i++) { definition(0); a("\n"); }
          a("====");
          scope = old;
          infix = of;
          modules.add(s);
          break;
        }
        case 25: a("USE ").facts(0); break;
        case 26: a("HIDE ").facts(0); break;
        default: definition(0);
      }
    }
    void names() { int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) { String s = fresh(); a(i > 0 ? ", " : "").a(s); scope.add(new Name(s, 0, p(50) ? 'v' : 'c')); } }

    void definition(int col) {
      int k = r.nextInt(20);
      if (k < 10) { int n = r.nextInt(3); define(fresh(), n, col + 2); }
      else if (k < 13) { // a function
        String f = fresh();
        List<Name> old = scope;
        scope = new ArrayList<>(scope);
        a(f).a("[");
        bounds(1);
        a("]").a(eq());
        scope.add(new Name(f, 0, 'f'));
        body(col + 2);
        scope = old;
        scope.add(new Name(f, 0, 'f'));
      } else if (k < 16 && !calm) { // an operator
        String o = pick(INFIX);
        List<Name> old = scope;
        scope = new ArrayList<>(scope);
        scope.add(new Name("l", 0, 'b'));
        if (p(70)) { scope.add(new Name("r", 0, 'b')); a("l ").a(o).a(" r"); if (p(90)) infix.add(o); } else if (p(50)) a("-. l"); else a("l").a(pick("^+", "^*", "^#"));
        a(eq());
        body(col + 2);
        scope = old;
      } else if (k < 18 || calm) { // takes an operator
        String o = fresh(), q = "op" + fresh++, l = calm ? "p" + fresh++ : "l";
        a(o).a("(").a(q).a("(_), ").a(l).a(")").a(eq());
        List<Name> old = scope;
        scope = new ArrayList<>(scope);
        scope.add(new Name(q, 1, 'b'));
        scope.add(new Name(l, 0, 'b'));
        body(col + 2);
        scope = old;
        scope.add(new Name(o, 9, 'o'));
      } else instance(false);
    }
    String eq() { return unicode ? " \u225c " : odd() ? pick(" = ", " := ", " ", " == == ") : " == "; }
    void define(String s, int args, int col) {
      List<Name> old = scope;
      scope = new ArrayList<>(scope);
      a(s);
      if (args > 0) { a("("); for (int i = 0; i < args; i++) { String q = calm ? "p" + fresh++ : p(3) ? "l" : pick("l", "m", "n", "k") + (i == 0 ? "" : i); a(i > 0 ? ", " : "").a(q); scope.add(new Name(q, 0, 'b')); } a(")"); }
      a(eq());
      if (p(25)) nl(col);
      body(col);
      scope = old;
      scope.add(new Name(s, args, 'o'));
    }

    void instance(boolean plain) {
      List<Name> old = scope;
      String s = null;
      int args = 0;
      if (!plain) {
        s = fresh();
        a(s);
        if (p(30)) { args = 1; a("(l)"); scope = new ArrayList<>(scope); scope.add(new Name("l", 0, 'b')); }
        a(eq());
      }
      String m = p(95) || calm ? pick(modules) : pick("Naturals", "Nowhere", "Sequences", "TLC");
      a("INSTANCE ").a(m);
      if (p(60)) {
        a(" WITH ");
        int n = 1 + r.nextInt(3);
        for (int i = 0; i < n; i++) { a(i > 0 ? ", " : "").a(m.equals("Lib") ? pick("lc", "lv", "lo", "ld", "lc") : pick("ic", "vx", "cc", "zz")).a(" <- "); if (p(20)) a(pick("+", "\\cup", "-", "~", "co", "LAMBDA q : q")); else e(1); }
      }
      scope = old;
      if (s != null) { scope.add(new Name(s, args, 'i')); }
    }

    // ---------------------------------------------------------------- expressions

    /** With lists of conjuncts, where the column matters. */
    void body(int col) {
      if (p(35)) list(1 + r.nextInt(3), p(50) ? "/\\" : "\\/"); else e(1 + r.nextInt(4));
    }
    void list(int depth, String op) {
      int c = col(), n = 1 + r.nextInt(3);
      String u = !unicode ? op : op.equals("/\\") ? "\u2227" : "\u2228";
      for (int i = 0; i < n; i++) {
        if (i > 0) { if (p(3)) a("\n"); nl(wild && p(6) ? c + r.nextInt(5) - 2 : c); }
        a(wild && p(2) ? (op.equals("/\\") ? "\\/" : "/\\") : u).a(" ");
        if (p(10) && !calm) { String s = "lab" + fresh++; a(s); if (p(20)) a("(l)"); a(":: "); }
        if (depth > 0 && p(25)) list(depth - 1, op.equals("/\\") ? "\\/" : "/\\"); else e(depth);
      }
    }

    String name(int args, String kinds) {
      List<Name> l = new ArrayList<>();
      for (Name n : scope) if (n.args == args && kinds.indexOf(n.kind) >= 0) l.add(n);
      if (calm && l.isEmpty()) return args == 0 ? "TRUE" : "TRUE = ";
      return l.isEmpty() || !calm && p(2) ? pick("nope", "cc", "vx", "x", "TRUE") : pick(l).s;
    }

    void atom() {
      int k = r.nextInt(20);
      if (k < 12) a(name(0, calm ? "cob" : "cvobft")); else if (k < 15) a(p(80) || !wild ? pick("0", "1", "2", "42", "007") : pick(DIGITS)); else if (k < 17) a(p(70) ? pick("\"a\"", "\"b c\"") : pick(STRINGS)); else if (k < 19) a(pick("TRUE", "FALSE", "BOOLEAN", "STRING", "{}", "<<>>")); else a(wild && p(50) ? pick("@", "<1>1", "_", "''", "[]", "()", "\\E", "!", "x!y", "Nat") : "TRUE");
    }

    void e(int d) {
      if (budget-- < 0 || d <= 0) { atom(); return; }
      if (p(12)) { int i = b.length(); a("("); e(d - 1); a(")"); return; }
      int k = r.nextInt(46);
      // Constants everywhere: what depends on the level of an expression is left to the others.
      if (calm && (k >= 9 && k <= 13 || k == 16 || k >= 31 && k <= 33 || k >= 37 && k <= 42)) k = pick(List.of(14, 17, 18, 19, 20, 22, 23, 24, 25, 26, 27, 28, 29, 30, 34, 35));
      switch (k) {
        case 0: case 1: case 2: case 3: case 4: case 5: case 6: case 7: case 8: {
          String o = p(wild ? 60 : calm ? 100 : 96) ? pick(infix) : pick(INFIX);
          if (unicode && p(50)) o = pick(UNICODE);
          boolean q = p(wild ? 45 : calm ? 100 : 75), s = p(wild ? 45 : calm ? 100 : 75);
          if (q) a("("); e(d - 1); if (q) a(")");
          a(p(92) ? " " : ""); a(o); a(p(92) ? " " : "");
          if (s) a("("); e(d - 1); if (s) a(")");
          break;
        }
        case 9: case 10: case 11: { String o = pick(PREFIX); a(o); boolean q = p(80); if (q) a("("); e(d - 1); if (q) a(")"); break; }
        case 12: case 13: { boolean q = p(75); if (q) a("("); e(d - 1); if (q) a(")"); a(pick(POSTFIX)); break; }
        case 14: case 15: { List<Name> old = scope; scope = new ArrayList<>(scope); a(pick("\\A ", "\\E ", "\\forall ", "\\exists ", unicode ? "\u2200 " : "\\A ")); if (p(8)) free(); else bounds(d); a(" : "); e(d - 1); scope = old; break; }
        case 16: { List<Name> old = scope; scope = new ArrayList<>(scope); a(pick("\\AA ", "\\EE ")); free(); a(" : "); e(d - 1); scope = old; break; }
        case 17: { List<Name> old = scope; scope = new ArrayList<>(scope); a("CHOOSE "); one(d, p(30)); a(" : "); e(d - 1); scope = old; break; }
        case 18: a("IF "); e(d - 1); a(" THEN "); e(d - 1); a(odd() ? "" : " ELSE "); e(d - 1); break;
        case 19: { a("CASE "); int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) { a(i > 0 ? " [] " : ""); e(d - 1); a(" -> "); e(d - 1); } if (p(40)) { a(" [] OTHER -> "); e(d - 1); } break; }
        case 20: case 21: {
          List<Name> old = scope;
          scope = new ArrayList<>(scope);
          a("LET ");
          int c = col(), n = 1 + r.nextInt(2);
          for (int i = 0; i < n; i++) { if (i > 0) nl(c); if (p(5)) { String s = fresh(); a("RECURSIVE ").a(s).a("(_)"); scope.add(new Name(s, 1, 'o')); nl(c); define(s, 1, c + 2); } else definition(c); }
          if (p(50)) nl(c - 1); else a(" ");
          a("IN ");
          if (p(30)) list(d - 1, "/\\"); else e(d - 1);
          scope = old;
          break;
        }
        case 22: { a("{"); int n = r.nextInt(4); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : ""); e(d - 1); } a("}"); break; }
        case 23: { List<Name> old = scope; scope = new ArrayList<>(scope); a("{"); one(d, false); a(" : "); e(d - 1); a("}"); scope = old; break; }
        case 24: { List<Name> old = scope; scope = new ArrayList<>(scope); String x = "q" + fresh++; scope.add(new Name(x, 0, 'b')); a("{"); e(d - 1); a(" : ").a(x).a(" \\in "); scope = old; e(d - 1); a("}"); break; }
        case 25: { List<Name> old = scope; scope = new ArrayList<>(scope); a("["); bounds(d); a(" |-> "); e(d - 1); a("]"); scope = old; break; }
        case 26: a("["); e(d - 1); a(" -> "); e(d - 1); a("]"); break;
        case 27: { a("["); int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : "").a(field(i)).a(" |-> "); e(d - 1); } a("]"); break; }
        case 28: { a("["); int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : "").a(field(i)).a(" : "); e(d - 1); } a("]"); break; }
        case 29: { a("["); e(d - 1); a(" EXCEPT "); int n = 1 + r.nextInt(2); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : "").a("!"); int m = 1 + r.nextInt(2); for (int j = 0; j < m; j++) if (p(50)) a(".").a(field(j)); else { a("["); e(d - 2); if (p(10)) { a(", "); e(d - 2); } a("]"); } a(" = "); if (p(30)) a("@ ").a(pick("+", "\\cup", "=")).a(" "); e(d - 1); } a("]"); break; }
        case 30: { a("<<"); int n = r.nextInt(4); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : ""); e(d - 1); } a(">>"); break; }
        case 31: a("["); e(d - 1); a("]_"); sub(); break;
        case 32: a("<<"); e(d - 1); a(">>_"); sub(); break;
        case 33: a(pick("WF_", "SF_")); sub(); a("("); e(d - 1); a(")"); break;
        case 34: a(name(0, "cvob")).a("."); a(field(0)); if (p(20)) a(".").a(field(1)); break;
        case 35: case 36: { a(name(0, "fvcb")).a("["); e(d - 1); if (p(15)) { a(", "); e(d - 1); } a("]"); break; }
        case 37: case 38: call(d); break;
        case 39: { a(name(9, "o")).a("("); if (p(60)) { List<Name> old = scope; scope = new ArrayList<>(scope); scope.add(new Name("q", 0, 'b')); a("LAMBDA q : "); e(d - 1); scope = old; } else a(p(80) ? name(1, "cob") : pick("+", "-", "~", "\\cup", "DOMAIN")); a(", "); e(d - 1); a(")"); break; }
        case 40: a(name(0, "i")).a("!").a(pick("LOp", "LOp2(1)", "lv", "LF[1]", "\\cup", "LT", "+")); break;
        case 41: { int n = 1 + r.nextInt(3); a(name(0, "ot")); for (int i = 0; i < n; i++) a("!").a(pick("1", "2", "3", "<<", ">>", ":", "@", "lab1", "(1)", "lab2(1)")); break; }
        case 42: { Name n = scope.isEmpty() ? new Name("x", 0, 'o') : pick(scope); a(n.s); if (n.args > 0 && n.args < 9) { a("("); for (int i = 0; i < n.args; i++) { a(i > 0 ? ", " : ""); e(d - 1); } a(")"); } break; }
        case 43: if (wild) { int c = col(); list(d - 1, p(50) ? "/\\" : "\\/"); } else atom(); break;
        case 44: if (calm) { atom(); break; } else { boolean q = p(80); if (q) a("("); String s = "lab" + fresh++; a(s).a(":: "); e(d - 1); if (q) a(")"); break; }
        default: atom();
      }
    }
    void sub() { if (p(50)) a(name(0, "vo")); else if (p(60)) a("<<vx, vy>>"); else { a("("); e(1); a(")"); } }
    String field(int i) { return p(wild ? 96 : 100) ? new String[] {"fa", "fb", "fc"}[i] : pick("TRUE", "@", "fa", "1"); }
    void call(int d) {
      int n = 1 + r.nextInt(2);
      a(name(n, "cob")).a("(");
      int m = odd() ? r.nextInt(4) : n;
      for (int i = 0; i < m; i++) { a(i > 0 ? ", " : ""); e(d - 1); }
      a(")");
    }
    void free() { int n = 1 + r.nextInt(2); for (int i = 0; i < n; i++) { String s = "q" + fresh++; a(i > 0 ? ", " : "").a(s); scope.add(new Name(s, 0, 'b')); } }
    /** CHOOSE and {x \\in S : P} have only one variable, or one tuple. */
    void one(int d, boolean free) {
      if (wild && p(20)) { bounds(d); return; }
      List<Name> now = new ArrayList<>();
      int m = p(20) ? 1 + r.nextInt(3) : 0;
      if (m > 0) a("<<");
      for (int j = 0; j < Math.max(m, 1); j++) { String s = "q" + fresh++; a(j > 0 ? ", " : "").a(s); now.add(new Name(s, 0, 'b')); }
      if (m > 0) a(">>");
      if (!free) { a(unicode ? " \u2208 " : " \\in "); e(d - 1); }
      scope.addAll(now);
    }
    void bounds(int d) {
      int n = p(75) ? 1 : 2;
      List<Name> now = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        a(i > 0 ? ", " : "");
        if (p(20)) { a("<<"); int m = 1 + r.nextInt(3); for (int j = 0; j < m; j++) { String s = "q" + fresh++; a(j > 0 ? ", " : "").a(s); now.add(new Name(s, 0, 'b')); } a(">>"); }
        else { int m = p(80) ? 1 : 2; for (int j = 0; j < m; j++) { String s = p(4) ? pick("l", "vx", "cc") : "q" + fresh++; a(j > 0 ? ", " : "").a(s); now.add(new Name(s, 0, 'b')); } }
        a(unicode ? " \u2208 " : " \\in ");
        e(d - 1);
      }
      scope.addAll(now);
    }

    // ---------------------------------------------------------------- theorems and proofs

    void theorem() {
      a(pick("THEOREM ", "THEOREM ", "LEMMA ", "PROPOSITION ", "COROLLARY "));
      String s = null;
      if (p(60)) { s = fresh(); a(s).a(" == "); }
      List<Name> old = scope;
      scope = new ArrayList<>(scope);
      if (p(35)) assume(1); else body(2);
      if (p(75)) { a("\n"); steps = new ArrayList<>(); proof(1, 0, 2); }
      scope = old;
      if (s != null) scope.add(new Name(s, 0, 't'));
    }
    void assume(int d) {
      boolean box = p(5);
      a(box ? "[]ASSUME " : "ASSUME ");
      int n = 1 + r.nextInt(3);
      for (int i = 0; i < n; i++) {
        if (i > 0) a(", ");
        int k = r.nextInt(8);
        if (k < 4) { String s = fresh(), w = pick("NEW ", "NEW ", "CONSTANT ", "NEW CONSTANT ", "NEW VARIABLE ", "NEW STATE ", "NEW ACTION ", "NEW TEMPORAL ", "STATE "); boolean set = w.equals("NEW ") || w.contains("CONSTANT"); a(w).a(s); if (p(20) && !w.contains("VARIABLE")) { a("(_)"); scope.add(new Name(s, 1, 'b')); } else { if (p(40) && (set || wild)) { a(" \\in "); e(1); } scope.add(new Name(s, 0, 'b')); } }
        else if (k == 4 && d > 0) { if (p(50)) a("lab").a("" + fresh++).a(":: "); assume(d - 1); }
        else e(1);
      }
      a(box && p(90) ? " []PROVE " : " PROVE ");
      e(1);
    }
    void facts(int level) {
      if (p(6)) { a("DEF "); defs(); return; }
      if (p(5)) a("ONLY ");
      int n = 1 + r.nextInt(3);
      for (int i = 0; i < n; i++) {
        a(i > 0 ? ", " : "");
        int k = r.nextInt(8);
        if (k < 3 && !steps.isEmpty()) a(pick(steps)); else if (k == 3) a("MODULE ").a(pick(modules)); else if (k == 4) a(name(0, "t")); else if (k == 5 && wild) a("<").a("" + (level + r.nextInt(2))).a(">").a(pick("1", "2", "a", "", "*")); else e(1);
      }
      if (p(40)) { a(pick(" DEF ", " DEFS ")); defs(); }
    }
    void defs() { int n = 1 + r.nextInt(3); for (int i = 0; i < n; i++) a(i > 0 ? ", " : "").a(p(wild ? 90 : 100) ? name(calm ? 0 : r.nextInt(3), "ofi") : pick("MODULE Lib", "+", "Lib!LOp", "1", "<1>1")); }

    void proof(int level, int col, int depth) {
      int k = r.nextInt(12);
      if (k == 0) { a(" ".repeat(col)).a(pick("OBVIOUS", "PROOF OBVIOUS", "OMITTED", "PROOF OMITTED")); return; }
      if (k < 4 || depth == 0) { a(" ".repeat(col)).a(p(15) ? "PROOF " : "").a("BY "); facts(level); return; }
      if (p(10)) a(" ".repeat(col)).a("PROOF\n");
      List<Name> old = scope;
      List<String> known = new ArrayList<>(steps);
      scope = new ArrayList<>(scope);
      int n = r.nextInt(4), real = odd() ? level + pick2() : level, first = 1 + r.nextInt(3);
      boolean star = p(12);
      for (int i = 0; i <= n; i++) {
        int l = wild && p(2) ? Math.max(0, real + pick2()) : real;
        String num = star ? (i == 0 && p(50) ? "+" : "*") : p(1) ? "0" + l : "" + l, label = p(30) ? "" : p(80) ? "" + (first + i) : pick("a", "b1", "1a", "_x", "1");
        a(" ".repeat(col)).a("<").a(num).a(">").a(label).a(pick("", ".", "", "", "..")).a(" ");
        if (!label.isEmpty()) steps.add("<" + l + ">" + label);
        boolean takes = true;
        if (i == n) a(odd() ? "TRUE" : "QED");
        else takes = step(level, col);
        a("\n");
        if (takes ? p(60) : wild && p(2)) { proof(level + 1, col + 2, depth - 1); a("\n"); }
      }
      if (b.charAt(b.length() - 1) == '\n') b.setLength(b.length() - 1);
      scope = old;
      steps = known;
    }
    int pick2() { return p(50) ? 1 : -1; }
    /** Whether the step can have a proof. */
    boolean step(int level, int col) {
      switch (r.nextInt(15)) {
        case 0: a("HAVE "); e(1); return false;
        case 1: a("TAKE "); if (p(30)) free(); else bounds(1); return false;
        case 2: { a("WITNESS "); int n = 1 + r.nextInt(2); for (int i = 0; i < n; i++) { a(i > 0 ? ", " : ""); e(1); if (p(50)) { a(" \\in "); e(1); } } return false; }
        case 3: a("PICK "); if (p(30)) free(); else bounds(1); a(" : "); e(2); return true;
        case 4: a("CASE "); e(2); return true;
        case 5: a(pick("USE ", "HIDE ")); facts(level); return false;
        case 6: case 7: { if (p(60)) a("DEFINE "); int c = col(), n = 1 + r.nextInt(2); for (int i = 0; i < n; i++) { if (i > 0) nl(c); definition(c); } return false; }
        case 8: instance(true); return false;
        case 9: a("SUFFICES "); if (p(50)) assume(0); else e(2); return true;
        case 10: assume(0); return true;
        case 11: list(1, "/\\"); return true;
        default: e(2); return true;
      }
    }
  }

  static final String LIB = "---- MODULE Lib ----\nCONSTANTS lc, ld, lo(_)\nVARIABLE lv\nLOp == lv + lc\n  a + b == {a, b}\nLOp2(a) == [lv EXCEPT ![a] = lo(@)]\nLF[a \\in lc] == <<a, lv'>>\nLT == TRUE\nTHEOREM LThm == LOp = LOp\nLOCAL LHid == 1\nLB(op(_), a) == op(a)\n====\n";

  static String text(long seed, String name) {
    Gen g = new Gen(seed);
    g.module(name, 1 + g.r.nextInt(6));
    String s = g.b.toString();
    if (g.wild && g.p(30)) { // a character too much or too few
      int i = g.r.nextInt(s.length());
      s = g.p(50) ? s.substring(0, i) + s.substring(i + 1) : s.substring(0, i) + g.pick("(", ")", " ", "\n", "'", "=", "[", "]", "\"", "\\", "*)", "(*", "@", ".", "!", "\t", "\u00a0", "\u0001", "\ufeff", "{", "<<") + s.substring(i);
    }
    return s;
  }

  // ---------------------------------------------------------------- both sides

  static String java, jar, port;
  static Path out;
  static int jobs = 8, show = -1;

  public static void main(String[] a) throws Exception {
    int i = 0;
    for (; a[i].startsWith("--"); i++) switch (a[i]) {
      case "--java": java = a[++i]; break;
      case "--jar": jar = a[++i]; break;
      case "--port": port = a[++i]; break;
      case "--out": out = Paths.get(a[++i]).toAbsolutePath(); break;
      case "--jobs": jobs = Integer.parseInt(a[++i]); break;
      case "--show": show = Integer.parseInt(a[++i]); break;
      default: throw new IllegalArgumentException(a[i]);
    }
    int rounds = Integer.parseInt(a[i++]), seed = Integer.parseInt(a[i++]), count = Integer.parseInt(a[i++]);
    Files.createDirectories(out.resolve("classes"));
    Path src = out.resolve("Worker.java");
    if (java != null) {
      Files.writeString(src, WORKER);
      Process c = new ProcessBuilder(java.replaceAll("java$", "javac"), "-nowarn", "-source", "11", "-target", "11", "-cp", jar, "-d", out.resolve("classes").toString(), src.toString()).inheritIO().start();
      if (c.waitFor() != 0) return;
    }
    ExecutorService x = Executors.newFixedThreadPool(jobs);
    List<Future<int[]>> all = new ArrayList<>();
    for (int k = 0; k < rounds; k++) {
      int n = seed + k;
      all.add(x.submit(() -> {
        Path d = out.resolve("s" + n);
        Files.createDirectories(d);
        Files.writeString(d.resolve("Lib.tla"), LIB);
        for (int m = 0; m < count; m++) Files.write(d.resolve("M" + m + ".tla"), text(n * 1000003L + m, "M" + m).getBytes(StandardCharsets.UTF_8));
        if (java == null) return new int[4];
        String cp = jar + ":" + out.resolve("classes");
        Map<Integer, String> j = run(new ArrayList<>(List.of(java, "-XX:+UseSerialGC", "-XX:-OmitStackTraceInFastThrow", "-Xmx1g", "-Xss64m", "-cp", cp, "Worker", d.toString(), show >= 0 ? "" + show : "", "" + count))), p = run(new ArrayList<>(List.of(port, "-Xmx1g", "-Xss64m", "-cp", cp, "Worker", d.toString(), show >= 0 ? "" + show : "", "" + count)));
        if (show >= 0) { Files.writeString(out.resolve("java.txt"), j.getOrDefault(show, "nothing").replace("\\n", "\n")); Files.writeString(out.resolve("port.txt"), p.getOrDefault(show, "nothing").replace("\\n", "\n")); return new int[4]; }
        int same = 0, other = 0, late = 0, good = 0;
        StringBuilder b = new StringBuilder();
        for (int m = 0; m < count; m++) {
          String s = j.get(m), t = p.get(m);
          if (s == null) { late++; continue; }
          if (s.startsWith("0 ")) good++;
          if (s.equals(t)) { same++; Files.deleteIfExists(d.resolve("M" + m + ".tla")); } else { other++; b.append("M").append(m).append(" java ").append(s).append("\nM").append(m).append(" port ").append(t).append('\n'); }
        }
        Files.writeString(d.resolve("diff.txt"), b.toString());
        return new int[] {same, other, late, good};
      }));
    }
    int[] sum = new int[4];
    for (int k = 0; k < rounds; k++) { int[] r; try { r = all.get(k).get(); } catch (ExecutionException e) { System.out.println("FAILED s" + (seed + k) + ": " + e.getCause()); e.getCause().printStackTrace(); continue; } for (int q = 0; q < 4; q++) sum[q] += r[q]; if (r[1] > 0) System.out.println("DIFFERENT s" + (seed + k) + ": " + r[1]); }
    x.shutdown();
    if (java == null) System.out.println(rounds * count + " modules in " + out); else System.out.println(sum[0] + " modules the same, " + sum[1] + " different, " + sum[2] + " without an answer from Java; " + sum[3] + " are correct");
  }

  /** What the worker says about each module. If it dies, another one goes on behind the module that did it. */
  static Map<Integer, String> run(List<String> l) throws Exception {
    Map<Integer, String> r = new HashMap<>();
    int count = Integer.parseInt(l.get(l.size() - 1)), at = 0;
    if (l.get(l.size() - 2).isEmpty()) l.set(l.size() - 2, "0"); else { count = Integer.parseInt(l.get(l.size() - 2)) + 1; l.set(l.size() - 1, "" + count); l.add("show"); }
    while (at < count) {
      if (l.size() > 0 && l.get(l.size() - 1).equals("show")) l.set(l.size() - 3, "" + at); else l.set(l.size() - 2, "" + at);
      Process p = new ProcessBuilder(l).redirectErrorStream(true).start();
      p.getOutputStream().close();
      BlockingQueue<String> q = new LinkedBlockingQueue<>();
      Thread t = new Thread(() -> { try (BufferedReader b = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) { for (String s; (s = b.readLine()) != null; ) q.add(s); } catch (IOException e) { } q.add("END"); });
      t.setDaemon(true);
      t.start();
      int from = at;
      while (true) {
        String s = q.poll(60, TimeUnit.SECONDS);
        if (s == null || s.equals("END")) break;
        if (!s.startsWith("#")) { if (at == from) System.err.println(s); continue; }
        int k = s.indexOf(' ');
        at = Integer.parseInt(s.substring(1, k));
        r.put(at++, s.substring(k + 1));
      }
      p.destroyForcibly();
      p.waitFor();
      if (at >= count) break;
      at++;
    }
    return r;
  }

  static final String WORKER = String.join("\n",
      "import tla2sany.drivers.*;",
      "import tla2sany.explorer.*;",
      "import tla2sany.modanalyzer.*;",
      "import tla2sany.output.*;",
      "import tla2sany.parser.SyntaxTreeNode;",
      "import tla2sany.semantic.*;",
      "import tla2sany.st.TreeNode;",
      "import util.*;",
      "import java.io.*;",
      "import java.nio.file.*;",
      "import java.util.*;",
      "public class Worker {",
      "  static String esc(String s) { return s.replace(\"\\\\\", \"\\\\\\\\\").replace(\"\\n\", \"\\\\n\").replace(\"\\r\", \"\\\\r\"); }",
      "  static String fail(Throwable e) { return \"!\" + e.getClass().getName() + \" \" + e.getMessage(); }",
      "  static void tree(TreeNode n, StringBuilder b, int depth) {",
      "    if (n == null || depth > 400) return;",
      "    b.append(n.getKind()).append(' ').append(n.getImage()).append(' ').append(n.getLocation()).append('(');",
      "    if (n.getPreComments() != null) for (String s : n.getPreComments()) b.append(s);",
      "    if (n.heirs() != null) for (TreeNode h : n.heirs()) tree(h, b, depth + 1);",
      "    b.append(')');",
      "  }",
      "  static String part(String s, boolean all) { return all ? s : s.length() + \" \" + s.hashCode(); }",
      "  public static void main(String[] a) throws Exception {",
      "    PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, \"UTF-8\");",
      "    int from = Integer.parseInt(a[1]), to = Integer.parseInt(a[2]);",
      "    for (int i = from; i < to; i++) {",
      "      boolean all = a.length > 3 && i == to - 1;",
      "      ByteArrayOutputStream o = new ByteArrayOutputStream();",
      "      PrintStream p = new PrintStream(o, true, \"UTF-8\");",
      "      ToolIO.out = p; ToolIO.err = p; System.setOut(p); System.setErr(p);",
      "      ToolIO.setUserDir(a[0]);",
      "      String m = \"M\" + i, code;",
      "      SpecObj spec = new SpecObj(m, new SimpleFilenameToStream(a[0]));",
      "      SanySettings set = new SanySettings(i % 11 != 0, i % 7 != 0, i % 3 != 0, true, Collections.emptySet(), Collections.emptySet());",
      "      try { code = \"\" + SANY.parse(spec, m, new SimpleSanyOutput(p, LogLevel.INFO), set).code(); } catch (Throwable e) { code = fail(e); }",
      "      StringBuilder t = new StringBuilder(), g = new StringBuilder();",
      "      try { for (Object k : new TreeSet<Object>(spec.parseUnitContext.keySet())) { ParseUnit u = spec.parseUnitContext.get(k); if (((String) k).startsWith(\"M\") && u.getParseTree() != null) tree(u.getParseTree(), t, 0); } } catch (Throwable e) { t.append(fail(e)); }",
      "      ModuleNode root = null;",
      "      try {",
      "        root = spec.getExternalModuleTable() == null ? null : spec.getExternalModuleTable().getRootModule();",
      "        if (root != null) {",
      "          Hashtable<Integer, ExploreNode> h = new Hashtable<>();",
      "          root.walkGraph(h, ExplorerVisitor.NoopVisitor);",
      "          int least = Integer.MAX_VALUE;",
      "          for (int k : h.keySet()) if (k >= root.getUid()) least = Math.min(least, k);",
      "          for (int k : new TreeSet<>(h.keySet())) {",
      "            if (k < least) continue;",
      "            ExploreNode n = h.get(k);",
      "            try { g.append(n.toString(2, spec.semanticErrors)); } catch (Throwable e) { g.append(fail(e)); }",
      "            try { g.append(n.levelDataToString()); } catch (Throwable e) { g.append(fail(e)); }",
      "          }",
      "        }",
      "      } catch (Throwable e) { g.append(fail(e)); }",
      "      p.flush();",
      "      String s = o.toString(\"UTF-8\").replace(a[0], \"D\").replaceAll(\"/[^ :()]*/(tlc-)?[0-9]{9,}/\", \"TMP/\").replaceAll(\"jar:file:[^ !]*!\", \"JAR!\");",
      "      out.println(\"#\" + i + \" \" + (code.equals(\"0\") && spec.getErrorLevel() != 0 ? \"0-\" + spec.getErrorLevel() : code) + \" \" + esc((s.length() > 6000 && !all ? s.length() + \" \" + s.hashCode() : s) + \" tree \" + part(t.toString(), all) + \" graph \" + part(g.toString(), all)));",
      "    }",
      "    System.exit(0);",
      "  }",
      "}");
}
