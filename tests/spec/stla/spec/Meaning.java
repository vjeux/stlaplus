package stla.spec;

import java.util.*;

/**
 * What a piece of code stands for, as a number: the same for two pieces that differ only in the numbers that their registers, constants, functions and questions have. Questions and values get their numbers in the order in which the compiler
 * comes to them, so a change that only saves work in the compiler leaves everything here as it was, but not the machine code itself. See `Same.java`.
 *
 * A question counts as the text that it is found by, without the numbers in it, a number that stands for a value as that value, and a register as the place where it is written first. If a constant has the size of a number for a value but is another thing, it counts
 * as the value for both sides, too: this is only a comparison.
 */
final class Meaning {
  private final Terms terms; private long h = 1125899906842597L; private int count; private final Map<Integer, Integer> regs = new HashMap<>(); private final Map<Function, Integer> functions = new IdentityHashMap<>(); private final List<Function> open = new ArrayList<>();
  private final Map<Long, String> asked = new HashMap<>();
  private Meaning(Code c) { terms = c.terms; }
  /** The number, and how many instructions there are, also in the functions that it calls. */
  static String of(Code c) { Meaning m = new Meaning(c); m.enter(c); m.list(c.all); for (int i = 0; i < m.open.size(); i++) { Function f = m.open.get(i); m.add(-2); m.enter(f.code); m.list(f.code.all); } return m.count + " " + Long.toHexString(m.h) + (m.text == null ? "" : m.text); }
  private Code.Consts consts; private int inputs; private void enter(Code c) { consts = c.consts; inputs = c.inputs; regs.clear(); }
  /** `-Dtext=true`: all that counts, to see where two pieces differ. */
  private final StringBuilder text = Boolean.getBoolean("text") ? new StringBuilder() : null;
  private void add(long x) { if (text != null) text.append(' ').append(x); h = (h ^ x) * 0x9e3779b97f4a7c15L; h ^= h >>> 32; }
  private void add(String s) { if (text != null) text.append(" '").append(s).append('\''); add(s.hashCode() * 31L + s.length()); }
  /** The words of the state have fixed places. */
  private int place(int r) { if (r < inputs) return r; Integer n = regs.get(r); if (n == null) regs.put(r, n = inputs + regs.size()); return n; }
  private void reg(int r) { Long k = consts.get(r); if (k != null) constant(k); else add(place(r)); }
  /** Two registers whose order does not matter for the result. The compiler puts the one with the lower number first, and that says nothing: here a number that is known comes last. */
  private void both(int a, int b) { boolean x = consts.get(a) != null, y = consts.get(b) != null; if (x && !y || !x && !y && place(a) > place(b) || x && y && consts.get(a) > consts.get(b)) { int z = a; a = b; b = z; } reg(a); reg(b); }
  /** Small numbers are themselves. */
  private void constant(long k) { add(-1); if (terms == null || k >= 0 && k < 1L << 32 || k < 0) { add(k); return; } String s; try { s = "" + terms.value(k); } catch (RuntimeException | StackOverflowError e) { add(k); return; } add(s); }
  private void question(long k) { String s = asked.get(k); if (s == null) { s = (terms.about == null ? "question" : terms.about.key(k)).replaceAll("\\d+", "#"); asked.put(k, s); } add(s); }
  private void list(Code.Text l) {
    if (l == null) { add(-3); return; }
    for (Code.Ins i = l.first; i != null; i = i.next) {
      if (i.op == Code.CONST) continue; // each number stands at its place below, and in which order they are written at the start does not matter
      if (text != null) text.append(" |"); count++; add(i.op);
      switch (i.op) {
        case Code.ASK: break;
        case Code.EMIT: for (int r : i.words()) reg(r); break;
        case Code.RESULT: reg(i.a); break;
        case Code.RETURN: for (int r : i.in) reg(r); break;
        case Code.CALL: { Integer n = functions.get(i.f); if (n == null) { functions.put(i.f, n = functions.size()); open.add(i.f); } add(n); for (int r : i.in) reg(r); reg(i.to); for (int k = 0; k < i.f.results; k++) reg(i.a + k); break; }
        case Code.LOOK: reg(i.a); reg(i.b); question(i.k); reg(i.to); break;
        case Code.READ: reg(i.a); reg(i.b); constant(i.k); reg(i.to); break;
        case Code.FIELD: reg(i.a); constant(i.k); reg(i.to); break;
        case Code.AT: reg(i.a); for (long x : Code.table(i.k)) constant(x); reg(i.to); break;
        case Code.MOVE: reg(i.a); reg((int) i.k); break;
        case Code.TRY: list(i.yes); break;
        case Code.LOOP: reg(i.a); if (i.b > 0) reg(i.b); reg(i.to); list(i.yes); break;
        case Code.IF: reg(i.a); list(i.yes); add(-4); list(i.no); break;
        case Code.ADD: case Code.MUL: case Code.AND: case Code.OR: case Code.XOR: case Code.EQ: both(i.a, i.b); reg(i.to); break;
        case Code.PICK: reg(i.a); reg(i.b); reg(i.c); reg(i.to); break;
        default: reg(i.a); reg(i.b); reg(i.to);
      }
    }
    add(-5);
  }
}
