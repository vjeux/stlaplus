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
  /** Null if somebody has asked for the parts already, or if they have no values: then they have to be worked out one by one. The piece itself has been counted. */
  static Value value(final Tool t, final OpApplNode e, final tlc2.tool.coverage.CostModel cm) {
    final Plain p = e.plain(); if (p == null || !e.valued(Tool.toolId)) return null; final Pieces s = new Pieces(p, cm);
    if (!truths(p)) return null; final Value v = s.next(); t.ticks(s.count - 1); return v;
  }
  /** The value of a piece in which all parts have their values, and TRUE and FALSE are `truths`, without the count. */
  static Value value(final Plain p) { return new Pieces(p, tlc2.tool.coverage.CostModel.DO_NOT_RECORD).next(); }
  /**
   * Whether TRUE and FALSE are what they are everywhere, if they stand in it. That isn't certain if one program reads several specifications: a name keeps its place in TLC's table (`Defns`) from one to the next, so a new name of the second one can come to the place of TRUE, and then its value is what TLC finds there. `tests/spec/tlc2/tool/impl/LaterT.java` is such a program.
   */
  static boolean truths(final Plain p) { return ((p.bits & Plain.TRUE) == 0 || truth(p, "TRUE") == BoolValue.ValTrue) && ((p.bits & Plain.FALSE) == 0 || truth(p, "FALSE") == BoolValue.ValFalse); }
  private static Object truth(final Plain p, final String s) { return p.symbols.getSymbol(UniqueString.uniqueStringOf(s)).getToolObject(Tool.toolId); }

  private final Plain of; private final char[] text; private final tlc2.tool.coverage.CostModel cm; private int p, k, count, many; private Value[] row = new Value[16]; private UniqueString[] fields = new UniqueString[16];
  private Pieces(final Plain p, final tlc2.tool.coverage.CostModel cm) { of = p; text = p.words.text; this.p = p.from; k = p.first; this.cm = cm; }

  /** The next string or name. All pieces of a file have the same words, so a string has one value in all of them. If several workers make it at once, any of them will do. */
  private Plain.Word word() { Plain.Word w; do w = of.words.at(k++); while (w.kind > Plain.Word.NAME); return w; }

  /** The value that begins at p. */
  private Value next() {
    final char[] t = text; while (t[p] == ' ') p++; final char c = t[p]; final int a = p;
    switch (c) {
      case '"': { final Plain.Word w = word(); p = a + w.size; Object v = w.value; if (v == null) w.value = v = new StringValue(of.inside(w)); return (Value) v; }
      case 'T': p += 4; count++; return BoolValue.ValTrue; case 'F': p += 5; count++; return BoolValue.ValFalse;
      case '<': case '{': case '[': break;
      default: { int n = 0; char d; while ((d = t[p]) >= '0' && d <= '9') { n = n * 10 + d - '0'; p++; } return IntValue.gen(n); }
    }
    count++; p += c == '<' ? 2 : 1; final int first = many; final char last = c == '<' ? '>' : c == '{' ? '}' : ']';
    for (; ; ) {
      while (t[p] == ' ' || t[p] == ',') p++; if (t[p] == last) break; UniqueString f = null;
      if (c == '[') { final Plain.Word w = word(); f = w.name(); p += w.size; while (t[p] == ' ') p++; p += 3; }
      final Value v = next(); if (many == row.length) { row = java.util.Arrays.copyOf(row, 2 * many); fields = java.util.Arrays.copyOf(fields, 2 * many); } fields[many] = f; row[many++] = v;
    }
    p += c == '<' ? 2 : 1; final Value[] l = java.util.Arrays.copyOfRange(row, first, many); final int n = many; many = first;
    return c == '<' ? new TupleValue(l, cm) : c == '{' ? new SetEnumValue(new ValueVec(l), false, cm) : new RecordValue(java.util.Arrays.copyOfRange(fields, first, n), l, false, cm);
  }
}
