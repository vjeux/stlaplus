import java.nio.file.*;
import java.util.*;

/**
 * Partly FOLDER FROM TO: random specifications whose loops only read a part of what stands around them, for `Reads`, which keeps the value of a loop by what it reads. So a mistake there shows as soon as something changes that a loop reads, and nobody has said that it does.
 *
 * The state has a record `s` with a sequence, a set, a number, and a record with a number and a set in it. Each step changes one of these, or two, or gives one of them back as it was. Definitions get `s`, parts of it and numbers, and have loops in them: \E, \A, CHOOSE, filters, functions and {e : x \in S}, also inside of each other. What a loop reads stands in all places that there are:
 * in its bounds, in its body, in the place that an EXCEPT changes, in the condition of an IF, in a LET inside of it or around it, behind or in front of an EXCEPT whose @ belongs to it or to something around it, in an argument of another definition or of an operator of a LET, in a LAMBDA, and in a definition that gets an operator. Some read `s.r.m`, some `s.r`, and some both. Some come to a constant
 * that TLC keeps as it was written until somebody lists it, and some stand in a module with an instance that puts something in place of a constant. What they give goes into a variable, so each value shows in each state.
 */
public class Partly {
  static Random r; static int names; static String pick(final String... l) { return l[r.nextInt(l.length)]; } static boolean p(final int k) { return r.nextInt(k) == 0; }
  /** What there is at a place: names of numbers, of sets, of sequences, of records such as `s` and such as `s.r`; whether there is an @, and what kind it is. */
  static final class At {
    final List<String> n = new ArrayList<>(), t = new ArrayList<>(), q = new ArrayList<>(), w = new ArrayList<>(), v = new ArrayList<>(); char at = ' '; final List<String> f = new ArrayList<>(), g = new ArrayList<>(); boolean inside;
    At copy() { final At a = new At(); a.n.addAll(n); a.t.addAll(t); a.q.addAll(q); a.w.addAll(w); a.v.addAll(v); a.at = at; a.f.addAll(f); a.g.addAll(g); a.inside = inside; return a; }
    At with(final char k, final String x) { final At a = copy(); (k == 'n' ? a.n : k == 't' ? a.t : k == 'q' ? a.q : k == 'w' ? a.w : a.v).add(x); return a; }
    At at(final char k) { final At a = copy(); a.at = k; return a; }
  }
  static String one(final List<String> l) { return l.get(l.size() - 1 - Math.min(l.size() - 1, r.nextInt(l.size() + 2) % l.size())); }
  /** Definitions so far: the kinds of their arguments, and behind them that of their value. */ static List<String> defs;
  static String call(final int d, final At a, final char k) {
    final List<Integer> l = new ArrayList<>(); for (int i = 0; i < defs.size(); i++) if (defs.get(i).endsWith("" + k)) l.add(i); if (l.isEmpty()) return null; final int i = l.get(r.nextInt(l.size())); final String s = defs.get(i); final StringJoiner j = new StringJoiner(", ", "(", ")"); for (int x = 0; x < s.length() - 1; x++) j.add(e(d - 1, a, s.charAt(x))); return "D" + i + j;
  }
  static String name(final String s) { return s + names++; }
  /** An expression: n a number, b a truth value, t a set of numbers, q a sequence of numbers, v a record like `s.r`, w one like `s`. */
  static String e(final int d, final At a, final char k) {
    if (a.at == k && p(3)) return "@"; final int m = d - 1;
    if (d > 0) {
      if (p(7)) { final String c = call(d, a, k); if (c != null) return c; }
      if (p(12)) return "(IF " + e(m, a, 'b') + " THEN " + e(m, a, k) + " ELSE " + e(m, a, k) + ")";
      if (p(9)) { final char c = "ntqvn".charAt(r.nextInt(5)); final String x = name("l"); return "(LET " + x + " == " + e(m, a, c) + " IN " + e(m, a.with(c, x), k) + ")"; }
      if (p(14) && k != 'w') { final String o = name("L"), x = name("x"); final At in = a.with('n', x); final String body = e(m, in, k); final At b = a.copy(); (k == 'n' ? b.f : b.g).add(o); return "(LET " + o + "(" + x + ") == " + body + " IN " + (k == 'n' ? "(" + e(m, b, 'n') + ") + " : "") + o + "(" + e(m, a, 'n') + "))"; }
    }
    switch (k) {
      case 'n': {
        if (!a.f.isEmpty() && p(3)) return one(a.f) + "(" + e(0, a, 'n') + ")";
        if (d <= 0) return p(4) ? "" + r.nextInt(4) : p(9) ? pick("K", "Cardinality(Set)", "Kept[2]") : p(2) ? one(a.n) : pick(one(a.w) + ".n", one(a.w) + ".r.m", one(a.v) + ".m");
        switch (r.nextInt(12)) {
          case 0: return "((" + e(m, a, 'n') + " + " + e(m, a, 'n') + ") % 5)"; case 1: return "Len(" + e(m, a, 'q') + ")"; case 2: return "Cardinality(" + e(m, a, 't') + ")"; case 3: case 4: { final String x = name("c"); final String s = e(m, a, 't'); return "Least({" + x + " \\in " + s + " : " + e(m, a.with('n', x), 'b') + "})"; }
          case 5: { final String x = name("c"), y = e(m, a, 't'); return "(IF " + y + " = {} THEN 0 ELSE CHOOSE " + x + " \\in " + y + " \\cup {" + e(0, a, 'n') + "} : \\A z" + names + " \\in " + y + " : " + x + pick(" <= ", " >= ") + "z" + names++ + " \\/ " + e(m, a.with('n', x), 'b') + " \\/ " + x + " \\in " + y + ")"; }
          case 6: { final String x = name("i"); return "[" + x + " \\in 0..4 |-> " + e(m, a.with('n', x), 'n') + "][" + e(m, a, 'n') + " % 5]"; } case 7: return "Twice(LAMBDA y" + names + " : (y" + names + " + " + e(m, a.with('n', "y" + names++), 'n') + ") % 5, " + e(m, a, 'n') + ")"; case 8: return "[" + e(m, a, 'v') + " EXCEPT !.m = " + e(m, a.at('n'), 'n') + "].m";
          case 9: { final String x = name("i"); return "[[" + x + " \\in 0..4 |-> " + e(0, a.with('n', x), 'n') + "] EXCEPT ![" + e(m, a, 'n') + " % 5] = " + e(m, a.at('n'), 'n') + "][" + e(m, a, 'n') + " % 5]"; } default: return e(0, a, 'n');
        }
      }
      case 'b': {
        if (d <= 0) return "(" + e(0, a, 'n') + pick(" < ", " # ", " = ", " <= ") + e(0, a, 'n') + ")";
        switch (r.nextInt(10)) {
          case 0: case 1: case 2: { final String x = name("i"); return "(\\E " + x + " \\in " + e(m, a, 't') + " : " + e(m, a.with('n', x), 'b') + ")"; } case 3: case 4: { final String x = name("i"); return "(\\A " + x + " \\in " + e(m, a, 't') + " : " + e(m, a.with('n', x), 'b') + ")"; }
          case 5: { final String q = e(m, a, 'q'), x = name("i"); return "(\\E " + x + " \\in DOMAIN " + q + " : " + q + "[" + x + "] = " + e(m, a.with('n', x), 'n') + ")"; } case 6: return "(" + e(m, a, 'b') + pick(" /\\ ", " \\/ ", " => ") + e(m, a, 'b') + ")"; case 7: return "(" + e(m, a, 'n') + " \\in " + e(m, a, 't') + ")"; case 8: return "(" + e(m, a, 'v') + " = " + e(m, a, 'v') + ")"; default: return "(" + e(m, a, 'n') + pick(" < ", " # ", " = ") + e(m, a, 'n') + ")";
        }
      }
      case 't': {
        if (d <= 0) return p(5) ? pick("{1, 2}", "0..2", "Set", "{}") : p(3) && !a.t.isEmpty() ? one(a.t) : pick(one(a.w) + ".t", one(a.w) + ".r.u", one(a.v) + ".u");
        switch (r.nextInt(8)) {
          case 0: case 1: case 2: { final String x = name("j"); return "{" + x + " \\in " + e(m, a, 't') + " : " + e(m, a.with('n', x), 'b') + "}"; } case 3: { final String x = name("j"); return "{" + e(m, a.with('n', x), 'n') + " : " + x + " \\in " + e(m, a, 't') + "}"; } case 4: return "(" + e(m, a, 't') + pick(" \\cup ", " \\cap ", " \\ ") + e(m, a, 't') + ")"; case 5: return "[" + e(m, a, 'v') + " EXCEPT !.u = " + e(m, a.at('t'), 't') + "].u"; case 6: return "{" + e(m, a, 'n') + ", " + e(m, a, 'n') + "}"; default: return e(0, a, 't');
        }
      }
      case 'q': {
        if (d <= 0) return p(4) ? pick("<<1, 2>>", "<<>>", "Kept") : p(3) && !a.q.isEmpty() ? one(a.q) : one(a.w) + ".q";
        switch (r.nextInt(5)) { case 0: case 1: { final String x = name("j"); return "[" + x + " \\in 1..Len(" + e(m, a, 'q') + ") |-> " + e(m, a.with('n', x), 'n') + "]"; } case 2: return "Append(" + e(m, a, 'q') + ", " + e(m, a, 'n') + ")"; case 3: return "SelectSeq(" + e(m, a, 'q') + ", LAMBDA y" + names + " : " + e(m, a.with('n', "y" + names++), 'b') + ")"; default: return e(0, a, 'q'); }
      }
      case 'v': {
        if (d <= 0) return p(2) ? one(a.v) : one(a.w) + ".r"; switch (r.nextInt(4)) { case 0: return "[" + e(m, a, 'v') + " EXCEPT !.m = " + e(m, a.at('n'), 'n') + "]"; case 1: return "[" + e(m, a, 'v') + " EXCEPT !.u = " + e(m, a.at('t'), 't') + "]"; case 2: return "[m |-> " + e(m, a, 'n') + ", u |-> " + e(m, a, 't') + "]"; default: return e(0, a, 'v'); }
      }
      default: {
        if (d <= 0 || p(2)) return one(a.w); final String w = e(m, a, 'w'); switch (r.nextInt(4)) { case 0: return "[" + w + " EXCEPT !.n = " + e(m, a.at('n'), 'n') + "]"; case 1: return "[" + w + " EXCEPT !.r.m = " + e(m, a.at('n'), 'n') + "]"; case 2: return "[" + w + " EXCEPT !.t = " + e(m, a.at('t'), 't') + "]"; default: return "[" + w + " EXCEPT !.q = " + e(m, a.at('q'), 'q') + "]"; }
      }
    }
  }
  static String model(final String m) {
    defs = new ArrayList<>(); names = 0; final boolean inst = p(4); final StringBuilder s = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANT K\n");
    final StringBuilder b = new StringBuilder("Least(S) == IF S = {} THEN 0 ELSE CHOOSE x \\in S : \\A y \\in S : x <= y\nTwice(F(_), x) == F(F(x))\nSet == " + pick("{1, 3}", "{x \\in 0..3 : x # 2}", "0..2", "{1} \\cup {2}", "{2, 1}") + "\nKept == " + pick("[i \\in 1..3 |-> i % 2]", "<<1, 0, 2>>", "[i \\in 1..3 |-> K]") + "\n");
    final int k = 2 + r.nextInt(4); for (int i = 0; i < k; i++) {
      final At a = new At(); final StringBuilder t = new StringBuilder(); final StringJoiner j = new StringJoiner(", ", "(", ")"); a.w.add("s"); j.add("s"); t.append('w'); a.n.add("2"); a.v.add("s.r"); if (p(2)) { a.n.add("k"); j.add("k"); t.append('n'); } if (p(4)) { a.v.add("v"); j.add("v"); t.append('v'); } if (p(6)) { a.t.add("t"); j.add("t"); t.append('t'); } if (p(9)) { a.q.add("q"); j.add("q"); t.append('q'); }
      final char of = "nnbtqtv".charAt(r.nextInt(7)); final String body = e(3 + r.nextInt(2), a, of); b.append("D" + i + j + " == " + body + "\n"); defs.add(t.toString() + of);
    }
    final At a = new At(); a.w.add("s"); a.v.add("s.r"); a.n.add("2"); a.n.add("s.n"); final StringJoiner o = new StringJoiner(", ", "<<", ">>"); for (int i = 0; i < k; i++) { final String d = defs.get(i); final int n = 1 + r.nextInt(2); for (int z = 0; z < n; z++) { final StringJoiner j = new StringJoiner(", ", "(", ")"); for (int x = 0; x < d.length() - 1; x++) j.add(x == 0 ? "s" : e(r.nextInt(2), a, d.charAt(x))); o.add((inst && i % 2 == 0 ? "J!" : "") + "D" + i + j); } }
    String f = s.toString(); if (inst) { files.put(m + "a", "---- MODULE " + m + "a ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANT K\n" + b + "====\n"); f += b + "VARIABLES s, out\nJ == INSTANCE " + m + "a WITH K <- " + pick("K + 1", "s.n", "3", "s.r.m") + "\n"; } else f += b + "VARIABLES s, out\n";
    f += "All == " + o + "\nFirst == [n |-> 1, q |-> <<1, 2>>, t |-> {1, 3}, r |-> [m |-> 2, u |-> {0, 2}]]\nInit == s = First /\\ out = All\n";
    final String[] steps = {"s' = [s EXCEPT !.n = (@ + 1) % 3]", "s' = [s EXCEPT !.q = IF Len(@) > 2 THEN Tail(@) ELSE Append(@, s.n)]", "s' = [s EXCEPT !.t = IF 2 \\in @ THEN @ \\ {2} ELSE @ \\cup {2}]", "s' = [s EXCEPT !.r.m = (@ + 1) % 4]", "s' = [s EXCEPT !.r.u = IF 1 \\in @ THEN @ \\ {1} ELSE @ \\cup {1}]", "s' = [s EXCEPT !.r.m = s.n, !.n = s.r.m % 3]", "s' = [s EXCEPT !.t = s.r.u, !.r.u = s.t]", "s' = [n |-> s.n, q |-> s.q, t |-> s.t, r |-> [m |-> (s.r.m + 1) % 4, u |-> s.r.u]]"};
    final List<String> l = new ArrayList<>(Arrays.asList(steps)); Collections.shuffle(l, r); final int n = 2 + r.nextInt(3); f += "Next == /\\ " + String.join("\n        /\\ ", "\\/ " + String.join("\n           \\/ ", l.subList(0, n)), "out' = All'") + "\n"; return f + "Small == Len(s.q) < 4\n====\n";
  }
  static final Map<String, String> files = new LinkedHashMap<>();
  public static void main(final String[] a) throws Exception {
    final Path d = Files.createDirectories(Path.of(a[0])); for (int i = Integer.parseInt(a[1]); i < Integer.parseInt(a[2]); i++) {
      r = new Random(i * 0x9E3779B97F4A7C15L + 77); files.clear(); final String m = "Pa" + i; final String t = model(m); Files.writeString(d.resolve(m + ".tla"), t); for (final Map.Entry<String, String> f : files.entrySet()) Files.writeString(d.resolve(f.getKey() + ".tla"), f.getValue()); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCONSTRAINT Small\nCONSTANT K = " + (1 + i % 3) + "\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
