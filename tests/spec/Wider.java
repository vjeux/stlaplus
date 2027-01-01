import java.nio.file.*;
import java.util.*;

/**
 * Wider DIR SEED COUNT: models in which values outgrow the forms that their variables have, one after the other, when there are many states already: a sequence gets longer, a number larger, a record gets another field, a set another member, a function other values, and all that inside of each other. Each time the rows of all states are written again with other
 * forms. The analysis before the search can't know any of it, because all of these values come from a sequence of constants, by the number of the step. At the end comes a state in which each variable has its first value again, so that all of its words are 0, as an empty row is.
 *
 * From seed 4 on, a third of the models has a constraint and an action that leads outside of it from an early step on, with values that are larger than any inside, and nothing says how large: TLC never asks for such a state (`Store.outside`). With an even seed this action comes first, so there is always something left to do when the forms change. `-Dstla.compile.outside=0` changes them at the second such state.
 *
 * `java tests/spec/Wider.java /tmp/wider 1 600`, and then `Output.java`, or a comparison of one thread with several ones in the order of one worker. With `-Dstla.compile.parts=N` the rows are written in parts of N rows, each by a thread of its own, and `-Dstla.compile.count` says how many threads that were.
 */
public class Wider {
  static Random r;
  static int in(int a, int b) { return a + r.nextInt(b - a + 1); }
  @SafeVarargs static <T> T one(T... l) { return l[r.nextInt(l.length)]; }
  /** Values of one kind, each of them larger than the one before in its own way. */
  static List<String> values(int kind) {
    List<String> l = new ArrayList<>(); int n = in(3, 6);
    switch (kind) {
      case 0: { long x = in(0, 3); for (int i = 0; i < n; i++) { l.add("" + x); x = x * in(2, 40) + in(1, 9); } return l; } // numbers
      case 1: { StringBuilder b = new StringBuilder(); int k = 0, m = in(1, 3); for (int i = 0; i < n; i++) { l.add("<<" + b + ">>"); for (int j = in(1, 5); j > 0; j--) b.append(k++ > 0 ? ", " : "").append(in(0, m)); } return l; } // sequences
      case 2: { StringBuilder b = new StringBuilder("0"); for (int i = 1; i <= n; i++) { l.add("{" + b + "}"); b.append(", ").append(in(i, i * 7)); } return l; } // sets
      case 3: { for (int i = 0; i < n; i++) l.add(i % 2 == 0 ? "[a |-> " + i + ", b |-> \"s" + i / 2 + "\"]" : "[a |-> " + i * 9 + ", b |-> \"t\", c |-> TRUE]"); return l; } // records
      case 4: { for (int i = 0; i < n; i++) l.add("[x \\in 0..2 |-> x * " + (i * i * 11) + " - " + i + "]"); return l; } // functions
      case 9: { for (int i = 0; i < n; i++) l.add(in(0, 2) + ".." + one(in(0, 3), in(100, 400), in(1000, 90000))); return l; } // intervals: their form does not say how large the ends are
      case 10: { for (int i = 0; i < n; i++) { int k = i / 2 + 1; StringBuilder b = new StringBuilder("0"); for (int j = 1; j <= k; j++) b.append(", ").append(j); l.add(i % 2 == 0 ? "{" + b + "}" : "0.." + k); } l.add("\"x\""); return l; } // the same set, written in two ways
      case 5: { for (int i = 0; i < n; i++) l.add(one("\"a\"", "\"b" + i + "\"", i + "", "<<" + i + ">>", "{" + i + ", 7}")); return l; } // of all kinds
      default: { List<String> a = values(one(0, 1, 2, 3, 4, 9, 10)), b = values(one(0, 1, 2, 3, 4, 9, 10)); for (int i = 0; i < n; i++) { String x = a.get(Math.min(i, a.size() - 1)), y = b.get(Math.min(i / 2, b.size() - 1)); l.add(kind == 6 ? "<<" + x + ", " + y + ">>" : kind == 7 ? "[p |-> " + x + ", q |-> <<" + y + ">>]" : "[y \\in {1, 2} |-> IF y = 1 THEN " + x + " ELSE " + a.get(0) + "]"); } return l; }
    }
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 100003L + k) * 0x9E3779B97F4A7C15L); String m = "Wd" + seed + "x" + k; int vars = in(1, 3), steps = in(12, seed > 3 ? 16 : 22), wide = in(5, seed > 3 ? 15 : 40); boolean out = seed > 3 && r.nextInt(3) == 0; String more = out ? ", g, h" : "", still = out ? " /\\ UNCHANGED <<g, h>>" : ""; StringBuilder s = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANTS m1, m2\nVARIABLES n, i, j"); for (int v = 0; v < vars; v++) s.append(", v").append(v); s.append(more).append("\n");
      StringBuilder all = new StringBuilder("n, i, j" + more);
      for (int v = 0; v < vars; v++) { List<String> l = values(in(0, 10)); if (r.nextInt(3) == 0) Collections.shuffle(l, r); s.append("L").append(v).append(" == <<").append(String.join(", ", l)).append(">>\n").append("At").append(v).append("(k) == L").append(v).append("[IF k >= ").append(l.size() * 2).append(" THEN ").append(l.size()).append(" ELSE k \\div 2 + 1]\n"); all.append(", v").append(v); }
      s.append("Init == n = 0 /\\ i \\in 1..").append(wide).append(" /\\ j \\in {m1, m2}"); for (int v = 0; v < vars; v++) s.append(" /\\ v").append(v).append(" = At").append(v).append("(0)"); s.append(out ? " /\\ g = 0 /\\ h = <<>>\n" : "\n");
      s.append("Step == n < ").append(steps).append(" /\\ n' = n + 1 /\\ i' = i /\\ j' = (IF n % 3 = 0 THEN m1 ELSE j)"); for (int v = 0; v < vars; v++) s.append(" /\\ v").append(v).append("' = ").append(one("At" + v + "(n)", "At" + v + "(n)", "(IF (n + i) % 3 = 0 THEN v" + v + " ELSE At" + v + "(n))")); s.append(out ? " /\\ g' = (IF g > 5 THEN 0 ELSE g + 1) /\\ h' = (IF Len(h) > 3 THEN <<>> ELSE Append(h, g))\n" : "\n");
      s.append("Turn == i > 0 /\\ i' = (i % ").append(wide).append(") + 1 /\\ UNCHANGED <<n, j"); for (int v = 0; v < vars; v++) s.append(", v").append(v); s.append(more).append(">>\nBack == n > 3 /\\ n % 4 = 1 /\\ n' = n - 3 /\\ j' = m2 /\\ UNCHANGED <<i"); for (int v = 0; v < vars; v++) s.append(", v").append(v); s.append(more).append(">>\n");
      boolean constraint = r.nextInt(4) == 0, wrong = r.nextInt(6) == 0; s.append("Last == n = ").append(steps).append(" /\\ n' = 0 /\\ i' = 0 /\\ j' = m1"); for (int v = 0; v < vars; v++) s.append(" /\\ v").append(v).append("' = At").append(v).append("(0)"); s.append(still).append("\n");
      // From some step on, many states lead to one outside of the constraint that has larger values than any state inside, and the specification does not say how large.
      if (out) { constraint = true; s.append("Out == n >= ").append(in(0, 3)).append(" /\\ i % ").append(in(1, 3)).append(" = 0 /\\ n' = 100 + n /\\ UNCHANGED <<i, j>>"); for (int v = 0; v < vars; v++) s.append(" /\\ v").append(v).append("' = ").append(one("L" + v + "[Len(L" + v + ")]", "L" + v + "[Len(L" + v + ")]", "L" + v + "[(n % Len(L" + v + ")) + 1]", "At" + v + "(n)")); s.append(" /\\ g' = ").append(one("g * 1000 + i", "g + 1", "g - 300 * i")).append(" /\\ h' = ").append(one("h \\o h \\o <<i>>", "Append(h, g)", "h \\o <<i, 1000 * g, i, g, i, i>>")).append("\n"); }
      s.append("Next == ").append(out && seed % 2 == 0 ? "Out \\/ " : "").append("Step \\/ Turn \\/ Back \\/ Last").append(out && seed % 2 != 0 ? " \\/ Out" : "").append("\nSpec == Init /\\ [][Next]_<<").append(all).append(">>\nFine == n \\in 0..").append(wrong ? steps - 1 : steps).append(out ? " \\cup 100..200" : "").append(" /\\ v0 = v0\nInside == n < ").append(out ? 100 : steps - 2).append("\n====\n");
      Files.writeString(d.resolve(m + ".tla"), s); Files.writeString(d.resolve(m + ".cfg"), "SPECIFICATION Spec\nINVARIANT Fine\nCHECK_DEADLOCK FALSE\n" + (constraint ? "CONSTRAINT Inside\n" : "") + "CONSTANTS\n  m1 = m1\n  m2 = m2\n");
    }
  }
}
