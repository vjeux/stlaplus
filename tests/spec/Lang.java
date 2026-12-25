import java.nio.file.*;
import java.util.*;

/**
 * Random specifications for parts of the language, each used in many places: Lang DIR SEED COUNT PART. The parts are
 * `apply`: operators and functions that use themselves, functions that TLC never lists, names in tuples.
 * The values stay small, so that there are some hundred states, but many expressions can fail for some of them.
 */
public class Lang {
  static Random r; static String part; static List<String[]> names; static boolean wild; static int fresh;
  static String pick(String... a) { return a[r.nextInt(a.length)]; }
  static boolean one(int n) { return r.nextInt(n) == 0; }
  /** Types: n number, b boolean, N set of numbers, m model value, M set of those, p pair of numbers, T set of pairs, f function on 1..3, g function on model values, q sequence, c record. */
  static String name(char t) { List<String> l = new ArrayList<>(); for (String[] v : names) if (v[1].charAt(0) == t) l.add(v[0]); return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  static String with(String v, char t, java.util.function.Supplier<String> body) { names.add(new String[] {v, "" + t}); String s = body.get(); names.remove(names.size() - 1); return s; }
  static String fresh() { return "z" + fresh++; }
  static String set(char t, int d) { return t == 'n' ? e('N', d) : t == 'm' ? e('M', d) : e('T', d); }
  /** A bound with one or more names, in all of the forms that TLA+ has. */
  static String bound(int d, char t, java.util.function.Function<String, String> form, java.util.function.Supplier<String> body) {
    if (one(3)) { String a = fresh(), b = fresh(), s = e('T', d); return form.apply("<<" + a + ", " + b + ">> \\in " + s + "#" + with(a, 'n', () -> with(b, 'n', body))); }
    if (one(4)) { String a = fresh(), b = fresh(), s = set(t, d); return form.apply(a + ", " + b + " \\in " + s + "#" + with(a, t, () -> with(b, t, body))); }
    String a = fresh(), s = set(t, d); return form.apply(a + " \\in " + s + "#" + with(a, t, body));
  }
  static String num() { return "" + r.nextInt(5); }
  static String small(int d) { return pick("1", "2", "3", "(1 + (" + e('n', d) + " % 3))", "(1 + (" + e('n', d) + " % 3))"); }
  static String e(char t, int d) {
    if (d <= 0 || one(4)) { String v = name(t); if (v != null && !one(4)) return v; }
    if (d > 0 && one(10)) return "(IF " + e('b', d - 1) + " THEN " + e(t, d - 1) + " ELSE " + e(t, d - 1) + ")";
    if (d > 0 && one(12)) { char u = "nNfqpT".charAt(r.nextInt(6)); String v = fresh(), a = e(u, d - 1); return "(LET " + v + " == " + a + " IN " + with(v, u, () -> e(t, d - 1)) + ")"; }
    int x = d - 1;
    switch (t) {
      case 'n': {
        if (d <= 0) return num();
        switch (r.nextInt(18)) {
          case 0: return "(" + e('n', x) + pick(" + ", " - ", " * ") + e('n', x) + ")";
          case 1: return "Sum(" + e('N', x) + ")";
          case 2: return "SumOf(" + fun(x) + ", " + pick("{1, 2}", "1..3", "{}", e('N', x)) + ")";
          case 3: return "Total(" + e('q', x) + ")";
          case 4: return "Down(" + pick("v0", num(), "(" + e('n', x) + " % 4)") + ")";
          case 5: return apply(x);
          case 6: return "fac[" + pick("v0", num(), "(" + e('n', x) + " % 6)", e('n', x)) + "]";
          case 7: return "size[" + pick("{" + num() + "}", "(" + e('N', x) + " \\cap (0..3))", e('N', x)) + "]";
          case 8: return "way[" + pick("<<" + e('n', x) + ", " + e('n', x) + ">>", "<<v0 % 3, " + num() + " % 3>>", e('p', x)) + "]";
          case 9: return "tab[" + e('n', x) + ", " + pick("0", "1", e('n', x)) + "]";
          case 10: return "Cardinality(" + e(pick("N", "T", "M").charAt(0), x) + ")";
          case 11: return "Len(" + e('q', x) + ")";
          case 12: return e('f', x) + "[" + small(x) + "]";
          case 13: return e('p', x) + "[" + pick("1", "2", small(0)) + "]";
          case 14: { String a = fresh(); return "(CHOOSE " + a + " \\in " + e('N', x) + " \\cup {1} : " + pick(a + " = 1 \\/ ", "") + with(a, 'n', () -> e('b', x)) + ")"; }
          case 15: { String a = fresh(), b = fresh(); return "(CHOOSE <<" + a + ", " + b + ">> \\in " + e('T', x) + " \\cup {<<1, 2>>} : " + pick(a + " = 1 \\/ ", "") + with(a, 'n', () -> with(b, 'n', () -> e('b', x))) + ")[" + pick("1", "2") + "]"; }
          case 16: return "Most(" + e('N', x) + ", " + num() + ")";
          default: return num();
        }
      }
      case 'b': {
        if (d <= 0) return pick("TRUE", "FALSE", "v0 = 1", "v0 > 2");
        switch (r.nextInt(15)) {
          case 0: case 1: return "(" + e('n', x) + pick(" < ", " <= ", " = ", " # ", " >= ") + e('n', x) + ")";
          case 2: case 3: return "(" + e('b', x) + pick(" /\\ ", " \\/ ", " => ", " <=> ") + e('b', x) + ")";
          case 4: return "~" + e('b', x);
          case 5: return "(" + e('n', x) + pick(" \\in ", " \\notin ") + e('N', x) + ")";
          case 6: return "(" + e('p', x) + pick(" \\in ", " \\notin ") + pick(e('T', x), "(" + e('N', x) + " \\X " + e('N', x) + ")", "DOMAIN way") + ")";
          case 7: case 8: return bound(x, 'n', s -> "(" + pick("\\E ", "\\A ") + s.replace("#", " : ") + ")", () -> e('b', x));
          case 9: { char u = "NTfgqpc".charAt(r.nextInt(7)); return "(" + e(u, x) + pick(" = ", " # ") + e(u, x) + ")"; }
          case 10: return "All(" + e('N', x) + ")";
          case 11: return pick("Even", "Odd") + "(" + pick("v0", num(), "(" + e('n', x) + " % 5)") + ")";
          case 12: return "(" + e('N', x) + " \\subseteq " + e('N', x) + ")";
          case 13: return "ok[" + pick(num(), e('n', x)) + "]";
          default: return pick("TRUE", "FALSE", "v0 = 1", "v0 > 2");
        }
      }
      case 'N': {
        if (d <= 0) return pick("{}", "{1}", "{0, 2}", "1..3", "0..2");
        switch (r.nextInt(12)) {
          case 0: case 1: return "(" + e('N', x) + pick(" \\cup ", " \\cap ", " \\ ") + e('N', x) + ")";
          case 2: return "{" + e('n', x) + "}";
          case 3: { String a = fresh(); return "{" + a + " \\in " + e('N', x) + " : " + with(a, 'n', () -> e('b', x)) + "}"; }
          case 4: return bound(x, 'n', s -> { int i = s.indexOf('#'); return "{" + s.substring(i + 1) + " : " + s.substring(0, i) + "}"; }, () -> e('n', x));
          case 5: return "DOMAIN " + pick(e('f', x), e('q', x), "hh", "fac");
          case 6: return "Without(" + e('N', x) + ", " + num() + ")";
          case 7: return "Seen(" + e('q', x) + ")";
          case 8: return "(" + num() + ".." + num() + ")";
          default: return pick("{}", "{1}", "{0, 2}", "1..3", "0..2");
        }
      }
      case 'm': return pick("a1", "a2", "a3");
      case 'M': if (d <= 0 || one(3)) return pick("{}", "{a1}", "Proc", "{a1, a3}"); if (one(3)) { String a = fresh(); return "{" + a + " \\in " + e('M', x) + " : " + with(a, 'm', () -> e('b', x)) + "}"; } return "(" + e('M', x) + pick(" \\cup ", " \\cap ", " \\ ") + e('M', x) + ")";
      case 'p': if (d <= 0) return pick("<<0, 1>>", "<<1, 2>>", "<<2, 2>>"); return "<<" + e('n', x) + ", " + e('n', x) + ">>";
      case 'T': {
        if (d <= 0) return pick("{<<0, 1>>}", "{<<0, 1>>, <<1, 2>>}", "((0..1) \\X (1..2))", "{}");
        switch (r.nextInt(7)) {
          case 0: { String a = fresh(), b = fresh(); return "{<<" + a + ", " + b + ">> \\in " + e('T', x) + " : " + with(a, 'n', () -> with(b, 'n', () -> e('b', x))) + "}"; }
          case 1: { String a = fresh(); return "{" + a + " \\in " + e('T', x) + " : " + with(a, 'p', () -> e('b', x)) + "}"; }
          case 2: return "(" + e('T', x) + pick(" \\cup ", " \\ ", " \\cap ") + e('T', x) + ")";
          case 3: { String a = fresh(), b = fresh(); return "{<<" + b + ", " + a + ">> : <<" + a + ", " + b + ">> \\in " + e('T', x) + "}"; }
          case 4: return "{" + e('p', x) + "}";
          case 5: return "(" + e('N', x) + " \\X " + e('N', x) + ")";
          default: return pick("{<<0, 1>>}", "{<<0, 1>>, <<1, 2>>}", "((0..1) \\X (1..2))", "{}");
        }
      }
      case 'f': {
        if (d <= 0) return pick("[i \\in 1..3 |-> i]", "[i \\in 1..3 |-> 0]");
        String a = fresh();
        switch (r.nextInt(5)) { case 0: return "[" + e('f', x) + " EXCEPT ![" + small(x) + "] = " + pick("@", "@ + 1", e('n', x)) + "]"; case 1: return "[" + a + " \\in 1..3 |-> hh[" + a + "]]"; case 2: return "Shift(" + e('f', x) + ")"; default: return "[" + a + " \\in 1..3 |-> " + with(a, 'n', () -> e('n', x)) + "]"; }
      }
      case 'g': { String a = fresh(); if (d > 0 && one(2)) return "[" + e('g', x) + " EXCEPT ![" + e('m', x) + "] = " + pick("@ + 1", e('n', x)) + "]"; return "[" + a + " \\in Proc |-> " + (d <= 0 ? num() : with(a, 'm', () -> e('n', x))) + "]"; }
      case 'q': {
        if (d <= 0) return pick("<<>>", "<<1>>", "<<2, 1>>", "<<0, 1, 2>>");
        switch (r.nextInt(6)) { case 0: return "Append(" + e('q', x) + ", " + e('n', x) + ")"; case 1: return "Back(" + e('q', x) + ")"; case 2: return "Tail(" + e('q', x) + ")"; case 3: return "(" + e('q', x) + " \\o " + e('q', x) + ")"; case 4: return "Order(" + e('N', x) + ")"; default: return "<<" + e('n', x) + ">>"; }
      }
      default: if (d <= 0) return "[a |-> 1, b |-> TRUE]"; return pick("[a |-> " + e('n', x) + ", b |-> " + e('b', x) + "]", "[" + e('c', x) + " EXCEPT !.a = " + e('n', x) + "]", "(CHOOSE k \\in {[a |-> 1, b |-> TRUE], [a |-> 2, b |-> FALSE]} : k.a = " + pick("1", "2") + ")");
    }
  }
  /** A function that somebody applies: with a name or in place, listed by TLC or not. */
  static String fun(int d) {
    String a = fresh(), b = fresh();
    switch (r.nextInt(9)) {
      case 0: return "hh";
      case 1: return "fac";
      case 2: return "[" + a + " \\in " + pick("Nat", "Int", "0..9", "1..4", "{0, 1, 2, 3, 4}") + " |-> " + with(a, 'n', () -> e('n', d - 1)) + "]";
      case 3: return "(IF " + e('b', d - 1) + " THEN " + fun(d - 1) + " ELSE " + fun(d - 1) + ")";
      case 4: return "[" + e('f', d - 1) + " EXCEPT ![" + small(d - 1) + "] = " + pick("@ + 1", e('n', d - 1)) + "]";
      case 5: return "[[" + a + " \\in 1..3 |-> " + with(a, 'n', () -> e('n', d - 1)) + "] EXCEPT ![" + small(d - 1) + "] = " + pick("@ + 1", e('n', d - 1)) + "]";
      case 6: return "(LET " + b + " == [" + a + " \\in 1..4 |-> " + with(a, 'n', () -> e('n', d - 1)) + "] IN " + b + ")";
      default: return e('f', d);
    }
  }
  static String apply(int d) {
    String a = fresh(), b = fresh(), c = fresh();
    switch (r.nextInt(9)) {
      case 0: return "hh[" + e('n', d) + "]";
      case 1: return fun(d) + "[" + small(d) + "]";
      case 2: return "At(" + fun(d) + ", " + small(d) + ")";
      case 3: return "[<<" + a + ", " + b + ">> \\in " + pick("(0..3) \\X (0..3)", "Nat \\X Nat", e('T', d)) + " |-> " + with(a, 'n', () -> with(b, 'n', () -> e('n', d - 1))) + "][" + pick("<<" + e('n', d) + ", 1>>", e('p', d), e('n', d) + ", 1") + "]";
      case 4: return "[" + a + " \\in " + pick("0..3", "Nat", "{0, 1, 2}") + ", " + b + " \\in " + pick("1..2", "Nat") + " |-> " + with(a, 'n', () -> with(b, 'n', () -> e('n', d - 1))) + "][" + e('n', d) + ", " + pick("1", "2", e('n', d)) + "]";
      case 5: return "(LET " + c + " == [" + a + " \\in 0..4 |-> " + with(a, 'n', () -> e('n', d - 1)) + "] IN " + c + "[" + e('n', d) + "] + " + c + "[" + num() + "]" + (one(3) ? " + SumOf(" + c + ", {0, 1})" : one(4) ? " + (IF " + c + " = " + c + " THEN 1 ELSE 0)" : "") + ")";
      case 6: return "(LET " + c + "[" + a + " \\in " + pick("Nat", "0..5", "0..5") + "] == IF " + a + " " + pick("= 0", "< 1") + " THEN " + e('n', d - 1) + " ELSE " + with(a, 'n', () -> e('n', d - 1)) + " + " + c + "[" + a + " - 1] IN " + c + "[" + pick("v0", num(), e('n', d)) + "])";
      case 7: return "Grid(" + num() + ", " + e('n', d) + ")";
      default: return "[" + a + " \\in SUBSET (0..2) |-> " + pick("Cardinality(" + a + ")", "IF 1 \\in " + a + " THEN v0 ELSE 0") + "][" + pick("{1}", "(" + e('N', d) + " \\cap (0..2))", e('N', d)) + "]";
    }
  }
  static String keep(String[] v, String x) {
    switch (v[1].charAt(0)) {
      case 'n': return "(" + x + ") % 5";
      case 'N': return one(3) ? "{k \\in " + x + " : k \\in 0..3}" : "(" + x + ") \\cap (0..3)";
      case 'q': return "(LET k == " + x + " IN IF Len(k) < 4 /\\ (\\A i \\in 1..Len(k) : k[i] \\in 0..4) THEN k ELSE <<>>)";
      case 'f': return "[i \\in 1..3 |-> (" + x + ")[i] % 4]";
      case 'g': return "[i \\in Proc |-> (" + x + ")[i] % 3]";
      case 'T': return "{k \\in " + x + " : k[1] < 3 /\\ k[2] < 3 /\\ k[1] >= 0 /\\ k[2] >= 0}";
      default: return x;
    }
  }
  static String step(String[] v, int d) { return v[0] + "' = " + (one(5) && !v[1].equals("n") ? e(v[1].charAt(0), d) : keep(v, e(v[1].charAt(0), d))); }
  static String action(List<String[]> vars, int d) {
    StringBuilder b = new StringBuilder(); String z = null; int k = r.nextInt(5);
    if (k == 0) { z = fresh(); b.append("\\E " + z + " \\in " + pick("0..2", "{1, 3}", e('N', 1)) + " : "); names.add(new String[] {z, "n"}); }
    if (k == 1) { String y = fresh(); z = fresh(); b.append("\\E <<" + y + ", " + z + ">> \\in " + pick("{<<0, 1>>, <<2, 1>>}", e('T', 1)) + " : "); names.add(new String[] {y, "n"}); names.add(new String[] {z, "n"}); }
    b.append("/\\ ").append(one(3) ? "TRUE" : e('b', 2)); int most = 1 + r.nextInt(2); List<String[]> l = new ArrayList<>(vars); Collections.shuffle(l, r);
    for (int i = 0; i < l.size(); i++) b.append(" /\\ ").append(i < most ? step(l.get(i), d) : "UNCHANGED " + l.get(i)[0]);
    if (one(6)) b.append(" /\\ ").append(e('b', 2));
    if (k == 0) names.remove(names.size() - 1); if (k == 1) { names.remove(names.size() - 1); names.remove(names.size() - 1); }
    return b.toString();
  }
  static String often(int d) { return "(" + e('b', d) + " \\/ " + e('b', d) + (one(2) ? " \\/ " + e('b', d) : "") + ")"; }

  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[0]); Files.createDirectories(dir); long seed = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]); part = a[3];
    for (int i = 0; i < n; i++) {
      r = new Random(seed * 1000003 + i); r.nextInt(); names = new ArrayList<>(); fresh = 0; String m = "L" + part.charAt(0) + seed + "_" + i; List<String[]> vars = new ArrayList<>(); vars.add(new String[] {"v0", "n"});
      int k = 1 + r.nextInt(3); for (int j = 1; j <= k; j++) vars.add(new String[] {"v" + j, pick("n", "N", "N", "q", "f", "g", "T")}); String all = ""; for (String[] v : vars) all += (all.isEmpty() ? "" : ", ") + v[0];
      StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nCONSTANTS a1, a2, a3\nProc == {a1, a2, a3}\nVARIABLES " + all + "\nvars == <<" + all + ">>\n"), c = new StringBuilder("SPECIFICATION Spec\nCONSTANTS a1 = a1 a2 = a2 a3 = a3\nCHECK_DEADLOCK " + (one(4) ? "TRUE" : "FALSE") + "\n");
      names.addAll(vars);
      b.append("RECURSIVE Sum(_), SumOf(_, _), Total(_), Down(_), Most(_, _), All(_), Even(_), Odd(_), Without(_, _), Seen(_), Back(_), Order(_), Shifted(_, _)\n");
      b.append("Sum(S) == IF S = {} THEN 0 ELSE LET x == CHOOSE x \\in S : " + pick("TRUE", "\\A y \\in S : y >= x", "x \\in S") + " IN x + Sum(S \\ {x})\n");
      b.append("SumOf(f, S) == IF S = {} THEN 0 ELSE LET x == CHOOSE x \\in S : TRUE IN f[x] + SumOf(f, S \\ {x})\n");
      b.append("Total(q) == IF q = <<>> THEN 0 ELSE Head(q) + Total(Tail(q))\n");
      b.append("Down(n) == IF n <= 0 THEN " + e('n', 1) + " ELSE " + pick("1 + Down(n - 1)", "Down(n - 1) + n", "(Down(n - 1) * 2) % 7") + "\n");
      b.append("Most(S, n) == IF S = {} THEN n ELSE LET x == CHOOSE x \\in S : TRUE IN Most(S \\ {x}, IF x > n THEN x ELSE n)\n");
      b.append("All(S) == S = {} \\/ \\E x \\in S : " + pick("x < 3", "x # v0") + " /\\ All(S \\ {x})\n");
      b.append("Even(n) == n = 0 \\/ (n > 0 /\\ Odd(n - 1))\nOdd(n) == n # 0 /\\ Even(n - 1)\n");
      b.append("Without(S, n) == IF n = 0 THEN S ELSE Without(S \\ {n}, n - 1)\n");
      b.append("Seen(q) == IF q = <<>> THEN {} ELSE {Head(q)} \\cup Seen(Tail(q))\n");
      b.append("Back(q) == IF q = <<>> THEN <<>> ELSE Append(Back(Tail(q)), Head(q))\n");
      b.append("Order(S) == IF S = {} THEN <<>> ELSE LET x == CHOOSE x \\in S : \\A y \\in S : y >= x IN <<x>> \\o Order(S \\ {x})\n");
      b.append("Shifted(f, n) == IF n = 0 THEN f ELSE Shifted([f EXCEPT ![n] = @ + n], n - 1)\nShift(f) == Shifted(f, 2)\n");
      b.append("At(f, x) == f[x]\n");
      b.append("fac[n \\in " + pick("0..5", "Nat") + "] == IF n = 0 THEN 1 ELSE n * fac[n - 1]\n");
      b.append("size[S \\in SUBSET (0..3)] == IF S = {} THEN 0 ELSE LET x == CHOOSE x \\in S : TRUE IN " + pick("1", "x", "v0") + " + size[S \\ {x}]\n");
      b.append("way[<<x, y>> \\in (0..2) \\X (0..2)] == " + pick("x + y", "IF x = v0 THEN y ELSE 0", "CASE x = 0 -> y [] y = 0 -> x [] OTHER -> way[<<x - 1, y>>] + way[<<x, y - 1>>]") + "\n");
      b.append("tab[x \\in 0..4, y \\in 0..1] == " + pick("x * y", "IF x > v0 THEN y ELSE x", "IF x = 0 THEN y ELSE tab[x - 1, y] + 1") + "\n");
      b.append("hh[i \\in " + pick("0..4", "Nat", "{1, 2, 3}") + "] == " + pick("i + v0", "IF i > v0 THEN i ELSE v0", "IF i = 0 THEN 0 ELSE hh[i - 1] + v0") + "\n");
      b.append("ok[i \\in 0..4] == " + pick("i < v0", "IF i = 0 THEN TRUE ELSE ~ok[i - 1]") + "\n");
      b.append("Grid(x, y) == LET near == {<<i, j>> \\in {-1, 0, 1} \\X {-1, 0, 1} : <<i, j>> # <<0, 0>>} pts == {<<x + i, y + j>> : <<i, j>> \\in near} in[<<i, j>> \\in (-1..6) \\X (-9..40)] == IF i < 0 \\/ j < 0 \\/ i + j = v0 THEN 0 ELSE 1 IN SumOf(in, pts)\n");
      b.append("Init == ");
      for (int j = 0; j < vars.size(); j++) b.append(j > 0 ? " /\\ " : "").append(vars.get(j)[0]).append(j == 0 ? " = 0" : " = " + (vars.get(j)[1].equals("n") ? num() : vars.get(j)[1].equals("T") ? "{<<0, 1>>}" : e2(vars.get(j)[1].charAt(0)))); b.append("\n");
      int acts = 2 + r.nextInt(3); b.append("A0 == v0' = (v0 + 1) % 5"); for (int j = 1; j < vars.size(); j++) b.append(" /\\ ").append(one(2) ? "UNCHANGED " + vars.get(j)[0] : step(vars.get(j), 2)); b.append("\n"); for (int j = 1; j < acts; j++) b.append("A" + j + " == ").append(action(vars, 3)).append("\n");
      b.append("Next == A0"); for (int j = 1; j < acts; j++) b.append(" \\/ A" + j); b.append("\nSpec == Init /\\ [][Next]_vars\n");
      if (one(2)) { b.append("Inv == " + often(3) + "\n"); c.append("INVARIANT Inv\n"); } if (one(3)) { b.append("Inw == " + often(2) + "\n"); c.append("INVARIANT Inw\n"); }
      if (one(4)) { b.append("Con == " + often(2) + "\n"); c.append("CONSTRAINT Con\n"); }
      for (String[] v : vars) names.add(new String[] {v[0] + "'", v[1]});
      if (one(5)) { b.append("Act == " + often(2) + "\n"); c.append("ACTION_CONSTRAINT Act\n"); } if (one(4)) { b.append("Step == [][" + often(2) + "]_vars\n"); c.append("PROPERTY Step\n"); }
      b.append("====\n"); Files.writeString(dir.resolve(m + ".tla"), b); Files.writeString(dir.resolve(m + ".cfg"), c);
    }
  }
  /** A value to begin with. */
  static String e2(char t) { switch (t) { case 'N': return pick("{}", "{1}", "{0, 2}"); case 'q': return pick("<<>>", "<<1>>"); case 'f': return "[i \\in 1..3 |-> " + pick("0", "i") + "]"; default: return "[i \\in Proc |-> 0]"; } }
}
