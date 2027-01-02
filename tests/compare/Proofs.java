import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Writes modules in which theorems, proofs and INSTANCE ... WITH matter for SANY's level checking: a module with constants, variables, definitions and theorems; another one that instantiates it several times, with something put in that has a low or a high level, operators, and parameters of its own; names of theorems as facts, as formulas and
 * with `!1`; all steps of proofs, one inside the other, with what they declare and define; labels; ASSUME ... PROVE; an INSTANCE in a LET or in a proof; and temporal formulas where TLC wants none.
 * About a third of them have an error.
 *
 *   java Proofs.java DIR HOW-MANY [FIRST]
 *
 * For `Semantic.java`, `Levels.java` and the like, with `-Dstla.levels.check=true`: TLC's classes and those of `overlay/` have to print the same.
 */
public class Proofs {
  static Random r; static int n(final int k) { return r.nextInt(k); } static String one(final String... l) { return l[n(l.length)]; }
  static boolean wrong; static int fresh; static List<String> names, facts, ones, calls; static String prefix;

  /** An expression with a level of at most `top`. */
  static String e(final int deep, int top) {
    if (wrong && n(40) == 0) top = 3; if (deep <= 0 || n(5) == 0) return atom(top);
    switch (n(17)) {
      case 0: case 1: return "(" + e(deep - 1, top) + one(" + ", " = ", " \\in ", " /\\ ", " => ", " \\cup ") + e(deep - 1, top) + ")"; case 2: return "<<" + e(deep - 1, top) + ", " + e(deep - 1, top) + ">>"; case 3: return "(IF " + e(deep - 1, top) + " THEN " + e(deep - 1, top) + " ELSE " + e(deep - 1, top) + ")";
      case 4: { final String b = "b" + fresh++, set = e(deep - 1, Math.min(top, 1)); names.add(b); final String s = "(" + one("\\E ", "\\A ") + b + " \\in " + set + " : " + e(deep - 1, top) + ")"; names.remove(b); return s; } case 5: return top >= 2 ? "(" + e(deep - 1, 1) + ")'" : atom(top);
      case 6: return top >= 3 ? one("[][" + e(deep - 1, 2) + "]_x", "<>(" + e(deep - 1, 1) + ")", "[](" + e(deep - 1, 1) + ")", "WF_x(" + e(deep - 1, 2) + ")") : atom(top); case 7: return "{" + e(deep - 1, top) + "}"; case 8: case 9: case 10: return calls.isEmpty() ? atom(top) : call(deep, top);
      case 11: { final String d = "L" + fresh++, p = "p" + fresh++; names.add(p); final String b = e(deep - 1, top); names.remove(p); calls.add(d + "/1"); final String s = "(LET " + d + "(" + p + ") == " + b + " IN " + e(deep - 1, top) + ")"; calls.remove(d + "/1"); return s; }
      case 12: { if (prefix == null || n(2) == 0) return atom(top); final String d = "J" + fresh++; return "(LET " + d + " == " + instance() + " IN " + d + "!" + one("A", "B") + ")"; } case 13: return ones.isEmpty() ? atom(top) : one(ones.toArray(new String[0])); case 14: { final String b = "b" + fresh++; names.add(b); final String s = "(CHOOSE " + b + " : " + e(deep - 1, top) + ")"; names.remove(b); return s; }
      case 15: return "[" + bare(deep - 1, top) + " EXCEPT ![1] = " + one("@", bare(deep - 1, top)) + "]"; default: { if (!labels || n(3) != 0) return atom(top); final List<String> l = new ArrayList<>(); for (final String x : names) if (x.startsWith("b") || x.startsWith("p")) l.add(x); final String d = "l" + fresh++; labels = false; final String s = "(" + d + (l.isEmpty() ? "" : "(" + String.join(", ", l) + ")") + ":: " + e(deep - 1, top) + ")"; labels = true; return s; }
    }
  }
  /** Whether a label can stand here: it has to name all quantified names around it, and may not stand in an EXCEPT or a fact. */
  static boolean labels;
  static String bare(final int deep, final int top) { final boolean was = labels; labels = false; final String s = e(deep, top); labels = was; return s; }
  static String atom(final int top) { if (top >= 2 && n(4) == 0) return one("x'", "y'"); if (top >= 1 && n(3) == 0) return one("x", "y"); if (!names.isEmpty() && n(3) != 0) return names.get(n(names.size())); return one("1", "2", "C", "D", "TRUE", "{}", "\"a\"", "<<1, 2, 3, 4>>"); }
  static String call(final int deep, final int top) { final String[] c = calls.get(n(calls.size())).split("/"); final StringBuilder b = new StringBuilder(c[0]); final int k = Integer.parseInt(c[1]); for (int i = 0; i < k; i++) b.append(i == 0 ? "(" : ", ").append(n(2) == 0 ? atom(top) : e(deep - 1, top)); return k > 0 ? b + ")" : b.toString(); }

  /** INSTANCE of the other module. Mostly nothing with a level that is too high. */
  static String instance() {
    final List<String> was = names; final boolean had = labels; labels = false; if (n(5) != 0) names = new ArrayList<>(); final StringBuilder b = new StringBuilder("INSTANCE " + prefix); final List<String> l = new ArrayList<>(); final List<String> cs = calls; if (n(12) != 0) calls = new ArrayList<>(); if (n(3) != 0) l.add("C <- " + e(1, n(25) == 0 ? 1 : 0)); if (n(2) == 0) l.add("D <- " + e(1, n(30) == 0 ? 2 : 0)); calls = cs; if (n(2) == 0) l.add("x <- " + e(2, n(25) == 0 ? 2 : 1)); if (n(3) == 0) l.add("y <- " + one("x", "y", "1", "<<x, y>>", wrong ? "x'" : "x")); if (Op) l.add("Op <- " + one("Op", "LAMBDA z : z", "LAMBDA z : x", "LAMBDA z : z'", "LAMBDA z : (LET d == z' IN 1)", "LAMBDA z : (LET d == ENABLED z IN z)", "G1"));
    names = was; labels = had; if (!l.isEmpty()) b.append(" WITH ").append(String.join(", ", l)); return b.toString();
  }
  static boolean Op, /** The module that was written last has R. */ recursive; /** How often a step of this proof isn't constant: every second time in some proofs of temporal formulas, where SANY has a message for it. */ static int low = 4;

  static String assumeProve(final int top) { final StringBuilder b = new StringBuilder("ASSUME "); final int k = 1 + n(3); for (int i = 0; i < k; i++) { if (i > 0) b.append(", "); if (n(2) == 0) { final String s = "N" + fresh++; final String kind = one("NEW ", "NEW CONSTANT ", "NEW ", "NEW STATE ", "NEW ACTION ", "NEW VARIABLE ", "CONSTANT "); b.append(kind).append(s); if (kind.equals("NEW ") || kind.endsWith("CONSTANT ")) b.append(" \\in ").append("(" + bare(1, n(9) == 0 ? top : 1) + ")"); names.add(s); } else b.append("(" + e(2, top) + ")"); } return b.append("\n  PROVE ").append(e(2, top)).toString(); }

  static String fact() { return facts.isEmpty() || n(4) == 0 ? "(" + bare(1, n(9) == 0 ? 3 : 2) + ")" : n(12) == 0 ? "MODULE Naturals" : one(facts.toArray(new String[0])); }
  static String by() { final StringBuilder b = new StringBuilder(one("BY ", "BY ONLY ", "PROOF BY ")); final int k = 1 + n(3); for (int i = 0; i < k; i++) b.append(i > 0 ? ", " : "").append(fact()); if (n(3) == 0) b.append(" DEF ").append(one("F0", "F1")); return n(5) == 0 ? "OBVIOUS" : n(7) == 0 ? "OMITTED" : b.toString(); }
  /** A proof, whose steps see the names and facts in front of them. */
  static String proof(final int deep, final int top) {
    if (deep <= 0 || n(3) == 0) return "  " + by() + "\n"; final int level = 4 - deep, k = 1 + n(5), had = names.size(), known = facts.size(), def = calls.size(); final StringBuilder b = new StringBuilder();
    for (int i = 1; i <= k; i++) {
      final String s = "<" + level + ">" + i; final int mine = names.size(); boolean own = true; b.append(s).append(n(2) == 0 ? ". " : " ");
      switch (n(13)) {
        case 0: { final String t = "t" + fresh++; b.append("TAKE ").append(t).append(" \\in ").append(e(1, n(low) == 0 ? 1 : 0)).append("\n"); names.add(t); } own = false; break; case 1: b.append("WITNESS ").append(e(1, n(low) == 0 ? 1 : 0)).append("\n"); own = false; break; case 2: b.append("HAVE ").append(e(1, n(low) == 0 ? 1 : 0)).append("\n"); own = false; break;
        case 3: { final String p = "k" + fresh++, set = e(1, n(low) == 0 ? 1 : 0); names.add(p); final String f = bare(2, top); names.remove(p); b.append("PICK ").append(p).append(n(4) == 0 ? "" : " \\in " + set).append(" : ").append(f).append("\n").append(proof(deep - 1, top)); names.add(p); break; }
        case 4: { final String d = "Q" + fresh++; final boolean arg = n(4) == 0; if (arg) names.add("a" + d); b.append(one("DEFINE ", "")).append(d).append(arg ? "(a" + d + ")" : "").append(" == ").append(e(2, n(2) == 0 ? top : 1)).append("\n"); if (arg) names.remove("a" + d); calls.add(d + (arg ? "/1" : "/0")); own = false; break; }
        case 5: if (facts.isEmpty() || n(2) == 0) b.append("USE ").append(fact()).append("\n"); else b.append("HIDE ").append(one(facts.toArray(new String[0]))).append("\n"); own = false; break; case 6: b.append("CASE ").append(e(1, n(low) == 0 ? 1 : 0)).append("\n").append(proof(deep - 1, top)); break; case 7: { final int m = names.size(); b.append("SUFFICES ").append(n(2) == 0 ? e(2, top) : assumeProve(top)).append("\n"); final List<String> mine1 = new ArrayList<>(names.subList(m, names.size())); while (names.size() > m) names.remove(names.size() - 1); b.append(proof(deep - 1, top)); names.addAll(mine1); break; }
        case 8: if (prefix != null) { final String d = "K" + fresh++; b.append(d + " == ").append(instance()).append("\n"); calls.add(d + "!A/0"); own = false; break; } b.append(e(2, top)).append("\n").append(proof(deep - 1, top)); break;
        case 9: { final int m = names.size(); b.append(assumeProve(top)).append("\n").append(proof(deep - 1, top)); while (names.size() > m) names.remove(names.size() - 1); break; } default: b.append(e(2, top)).append("\n").append(proof(deep - 1, top));
      }
      if (own) facts.add(s);
    }
    b.append("<" + level + "> QED\n").append(proof(deep - 1, top)); while (names.size() > had) names.remove(names.size() - 1); while (facts.size() > known) facts.remove(facts.size() - 1); while (calls.size() > def) calls.remove(calls.size() - 1); return b.toString();
  }

  static String module(final String name, final String other) {
    names = new ArrayList<>(); facts = new ArrayList<>(); ones = new ArrayList<>(); calls = new ArrayList<>(); fresh = 0; prefix = other; labels = true; final StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Naturals" + one("", ", Sequences") + "\nCONSTANTS C, D" + (Op ? ", Op(_)" : "") + "\nVARIABLES x, y\n"); if (Op) calls.add("Op/1");
    for (int i = 0; i < 2; i++) { final int k = n(3); for (int j = 0; j < k; j++) names.add("q" + j); b.append("F" + i + (k == 0 ? "" : k == 1 ? "(q0)" : "(q0, q1)") + " == " + e(3, n(4) == 0 ? 2 : 1) + "\n"); names.clear(); calls.add("F" + i + "/" + k); } b.append("A == " + e(2, 1) + "\nB == " + (Op && n(4) != 0 ? "Op(" + one("x", "x'", "C") + ")" : e(2, n(4))) + "\nG1(z) == " + one("z", "x", "<<z, C>>") + "\n"); calls.add("A/0"); calls.add("B/0"); calls.add("G1/1");
    if (n(3) == 0) { final boolean two = n(2) == 0, in = other != null && n(3) != 0; b.append("RECURSIVE R(_)" + (two ? ", S(_)" : "") + "\n"); if (in) b.append("IR == INSTANCE " + other + " WITH C <- " + one("1", "R(1)") + ", x <- " + one("x", "R(1)", "1", "R(x)") + "\n"); b.append("R(r0) == " + one("1", "IF r0 = 0 THEN " + e(1, 1) + " ELSE R(r0 - 1)", in ? "IR!A" : "r0", "<<r0, x>>") + "\n"); if (two) b.append("S(s0) == " + one("IF s0 = 0 THEN " + e(1, 2) + " ELSE S(s0 - 1)", "R(s0)", "x") + "\n"); calls.add("R/1"); if (in) calls.add("IR!A/0"); recursive = true; } else recursive = false; final int top = n(3) == 0 ? 3 : n(3);
    if (other != null) for (int i = 0; i < 1 + n(2); i++) { final String s = "I" + i; final boolean q = n(5) == 0; b.append(s + (q ? "(q)" : "") + " == " + instance() + "\n"); if (!q) { calls.add(s + "!A/0"); calls.add(s + "!B/0"); calls.add(s + "!G1/1"); if (recursive) calls.add(s + "!R/1"); facts.add(s + "!T0"); facts.add(s + "!T1"); ones.add(s + "!T0"); } } if (other != null && n(4) == 0) b.append("J == " + "LET K == " + instance() + " IN K!A\n"); if (other != null && n(3) == 0) { names.add("q0"); b.append("W1(q0) == LET K == INSTANCE " + other + " WITH " + one("x", "y", "C") + " <- " + one("q0", "<<q0, 1>>", e(1, 1)) + (Op ? ", Op <- LAMBDA z : " + one("z", "q0") : "") + " IN " + one("K!A", "K!B", "<<K!A, x>>") + "\n"); names.clear(); calls.add("W1/1"); if (n(2) == 0) b.append("V1 == " + one("W1(x')", "W1(x)", "W1(C)", "W1(W1(y))") + "\n"); } if (other != null && n(4) == 0) b.append("W2 == LET K == " + instance() + " IN 1\n");
    final int k = 2 + n(4); if (n(3) == 0) { b.append("ASSUME " + one("", "AS == ") + e(2, 0) + "\n"); if (b.indexOf("AS == ") > 0) facts.add("AS"); }
    for (int i = 0; i < k; i++) { final int t = i < 2 ? n(3) : top; b.append(one("THEOREM ", "LEMMA ", "PROPOSITION ") + (i < 2 || n(3) != 0 ? "T" + i + " == " : "") + (t == 3 && n(2) == 0 ? one("[](", "<>(", "TRUE /\\ [](") + e(2, 1) + ")" : n(4) == 0 ? assumeProve(t) : e(3, t)) + "\n"); low = t == 3 && n(3) == 0 ? 2 : t == 3 ? 1000 : 4; if (n(3) != 0) b.append(proof(1 + n(3), t)); low = 4; names.clear(); if (b.indexOf("T" + i + " == ") > 0) { facts.add("T" + i); if (b.indexOf("T" + i + " == ASSUME") < 0) ones.add("T" + i); } if (n(3) == 0) { b.append("H" + i + " == " + e(2, 2) + "\n"); calls.add("H" + i + "/0"); } if (n(8) == 0) b.append("USE " + fact() + "\n"); }
    return b + "====\n";
  }

  public static void main(final String[] a) throws Exception {
    final Path d = Files.createDirectories(Path.of(a[0])); final int first = a.length > 2 ? Integer.parseInt(a[2]) : 1;
    for (int i = first; i < first + Integer.parseInt(a[1]); i++) { r = new Random(i * 7919L + 31); wrong = n(4) == 0; Op = n(4) == 0; final String m = "Pf" + i; Files.writeString(d.resolve(m + "i.tla"), module(m + "i", null)); Files.writeString(d.resolve(m + ".tla"), module(m, n(6) == 0 ? null : m + "i")); }
  }
}
