package tlc2.tool.impl;

import tla2sany.parser.Plain;
import tla2sany.semantic.OpApplNode;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * The value of a piece of plain data, straight from its text (`tla2sany.parser.Plain`). Most of them are tables of constants that TLC works out once, and then nobody ever needs the nodes of their parts. Whoever asks for the same piece a second time gets its parts, and the evaluator finds out what they are, as for any other expression.
 *
 * It's the value that TLC makes: the members of a set and the fields of a record in the order in which they stand there, not sorted. Working it out can't fail, and TLC's count is the same: one for each tuple, set and record, and for each TRUE and FALSE, but none for numbers and strings.
 */
final class Pieces {
  /** The strings, each with its value. Only used while the lock of this class is held. Gone as soon as the constants have their values. */
  private static Plain.Names names;
  static synchronized void done() { names = null; }

  /** Null if somebody has asked for the parts already, or if they have no values: then they have to be worked out one by one. The piece itself has been counted. */
  static Value value(final Tool t, final OpApplNode e, final tlc2.tool.coverage.CostModel cm) {
    final Plain p = e.plain(); if (p == null || !e.valued(Tool.toolId)) return null; final Pieces s = new Pieces(p, cm);
    if ((p.bits & Plain.TRUE) != 0 && s.truth("TRUE") != BoolValue.ValTrue || (p.bits & Plain.FALSE) != 0 && s.truth("FALSE") != BoolValue.ValFalse) return null;
    final Value v; synchronized (Pieces.class) { if (names == null) names = new Plain.Names(); v = s.next(); } t.ticks(s.count - 1); return v;
  }

  private final Plain of; private final char[] text; private final tlc2.tool.coverage.CostModel cm; private int p, count, many; private Value[] row = new Value[16]; private UniqueString[] fields = new UniqueString[16];
  private Pieces(final Plain p, final tlc2.tool.coverage.CostModel cm) { of = p; text = p.text; this.p = p.from; this.cm = cm; }
  private Object truth(final String s) { return of.symbols.getSymbol(UniqueString.uniqueStringOf(s)).getToolObject(Tool.toolId); }

  /** The value that begins at p. */
  private Value next() {
    final char[] t = text; while (t[p] == ' ') p++; final char c = t[p]; final int a = p;
    switch (c) {
      case '"': { p = Plain.end(t, a); final int i = names.find(t, a + 1, p - 1); Object v = names.kept(i); if (v == null) names.keep(i, v = new StringValue(names.at(i))); return (Value) v; }
      case 'T': p += 4; count++; return BoolValue.ValTrue; case 'F': p += 5; count++; return BoolValue.ValFalse;
      case '<': case '{': case '[': break;
      default: { int n = 0; char d; while ((d = t[p]) >= '0' && d <= '9') { n = n * 10 + d - '0'; p++; } return IntValue.gen(n); }
    }
    count++; p += c == '<' ? 2 : 1; final int first = many; final char last = c == '<' ? '>' : c == '{' ? '}' : ']';
    for (; ; ) {
      while (t[p] == ' ' || t[p] == ',') p++; if (t[p] == last) break; UniqueString f = null;
      if (c == '[') { final int b = Plain.end(t, p); f = names.of(t, p, b); p = b; while (t[p] == ' ') p++; p += 3; }
      final Value v = next(); if (many == row.length) { row = java.util.Arrays.copyOf(row, 2 * many); fields = java.util.Arrays.copyOf(fields, 2 * many); } fields[many] = f; row[many++] = v;
    }
    p += c == '<' ? 2 : 1; final Value[] l = java.util.Arrays.copyOfRange(row, first, many); final int n = many; many = first;
    return c == '<' ? new TupleValue(l, cm) : c == '{' ? new SetEnumValue(new ValueVec(l), false, cm) : new RecordValue(java.util.Arrays.copyOfRange(fields, first, n), l, false, cm);
  }
}
