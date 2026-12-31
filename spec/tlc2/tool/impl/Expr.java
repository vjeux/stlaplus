package tlc2.tool.impl;

import tla2sany.semantic.SemanticNode;

/**
 * What TLC's evaluator has to do for an expression, see `Forms`: one of these belongs to a node of the syntax tree as soon as somebody works that out (`SemanticNode.expr`), and stays as long as the node.
 *
 * A node has much that only the parser needs, and those of one expression lie far from each other. The evaluator comes to thousands of them again and again, more than the processor has room for, so it would wait for the memory each time. This has room in 64 bytes, and those of one expression stand beside each other: they are made in rows, and each one is taken when
 * somebody comes to its node for the first time, the parts directly behind the whole.
 *
 * `form` is 0 as long as nobody has looked. `sort`: which operator in Java, and the like. `way`: whether all of it can be there already, so that it only has to be looked up, see `Forms.straight`, and `count`: how many expressions TLC counts for it then. `far`: how often that was tried for x = y although both are records or the like, see `Tool.sure`. `place`: for r.f, where the field was in the record that came here last; for x = 1, the number.
 * `value`: that of a number, a string or a constant, also if it is the second part of x = "a". `held`: the symbol of a name; for all others, that of the first part if it is a name. `also`: that of the second part. So nobody has to look at the name itself if its value is there. `field`: for r.f, the field, as soon as it was there once in a record.
 * `one`, `two`, `three`, `all`: the parts. `known`: what belongs to a call, a LET, a row of numbers and the like.
 *
 * All of them are there before `form` says so, and `form` is volatile: with several workers, one of them can find out about an expression while another one uses it. If an expression has to be looked at once more, nobody takes away what the form before needs: see `SymbolNode.bind`.
 */
public final class Expr extends Known {
  /** For `place`, and those in `Forms.Path`: no record has so many fields, so nobody finds one there, and nobody writes down another place. */ public static final int NOWHERE = Integer.MAX_VALUE;
  /** This is r.f, for the field `f`. Whoever finds that out says so here: the place comes first, because `field` tells the other workers that it is there. */
  void selects(final util.UniqueString f) { if (this.field == null) { if (tlc2.value.impl.Claims.brings) this.place = NOWHERE; this.field = f; } }
  public volatile byte form; public byte sort, way, far; public int place, count; public Object held, also; public Known known; public tlc2.value.impl.Value value; public Expr one, two, three; public util.UniqueString field; public Expr[] all; public SemanticNode node;
  private Expr() { }
  /** No parts. */ static final Expr[] NONE = new Expr[0];
  private static Expr[] row = new Expr[0]; private static int next; /** All rows, for `again`. */ private static final java.util.List<Expr[]> rows = new java.util.ArrayList<>();
  /** All expressions have to be looked at once more. Whoever asks holds the lock of `SymbolNode`. */
  public static void again() { for (final Expr[] l : rows) for (final Expr e : l) e.form = 0; }
  /** What belongs to this node. */
  @Here public static Expr of(final SemanticNode n) { final Expr e = n.expr; return e != null ? e : made(n); }
  @Apart private static Expr made(final SemanticNode n) {
    synchronized (tla2sany.semantic.SymbolNode.class) {
      if (n.expr != null) return n.expr; if (next == row.length) { final Expr[] l = new Expr[64]; for (int i = 0; i < l.length; i++) l[i] = new Expr(); row = l; next = 0; rows.add(l); }
      final Expr e = row[next++]; e.node = n; n.expr = e; return e;
    }
  }
  /** The same for a list. */
  static Expr[] of(final SemanticNode[] l) { final Expr[] r = new Expr[l.length]; for (int i = 0; i < l.length; i++) r[i] = of(l[i]); return r; }
  /** As it is written: for TLC's texts. */
  @Override public String toString() { return this.node.toString(); }
}
