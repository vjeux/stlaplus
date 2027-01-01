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
 * All of them are there before `form` says so, and `way` comes last; both are volatile: with several workers, one of them can find out about an expression while another one uses it, and whoever sees `way` also sees the form and the parts that belong to it. From then on nothing of it changes any more, but for `place` and `far`, which only help. Another worker can be in the middle of this very expression, and has seen its form already:
 * from 1.45.0 to 1.50.0 a worker could set `form` back to 0 in the middle of the search, and P \/ Q was taken for P \in Q (`found/BodyLookedAtAnew`). So if something about a name changes, each node gets a new one of these (`again`), and the old ones stay as they are for whoever has them.
 */
public final class Expr extends Known {
  /** For `place`, and those in `Forms.Path`: no record has so many fields, so nobody finds one there, and nobody writes down another place. */ public static final int NOWHERE = Integer.MAX_VALUE;
  /** This is r.f, for the field `f`. Whoever finds that out says so here: the place comes first, because `field` tells the other workers that it is there. */
  void selects(final util.UniqueString f) { if (this.field == null) { if (tlc2.value.impl.Claims.brings) this.place = NOWHERE; this.field = f; } }
  public volatile byte form, way; public byte sort, far; public int place, count; public Object held, also; public Known known; public tlc2.value.impl.Value value; public Expr one, two, three; public util.UniqueString field; public Expr[] all; public SemanticNode node;
  private Expr() { }
  /** No parts. */ static final Expr[] NONE = new Expr[0];
  private static Expr[] row = NONE; private static int next; /** All rows, for `again`. */ private static final java.util.List<Expr[]> rows = new java.util.ArrayList<>();
  /** All expressions have to be looked at once more: each node gets a new one of these as soon as somebody comes to it. Nobody writes into the old ones. What they say still holds for whoever is in the middle of one of them: his context was there before. Whoever asks holds the lock of `SymbolNode`. */
  public static void again() { turn++; for (final Expr[] l : rows) for (final Expr e : l) if (e.node != null && e.node.expr == e) e.node.expr = null; rows.clear(); row = NONE; next = 0; }
  /** How often that has happened. Who is just finding out about an expression begins once more then: it can have old ones as its parts, and these can count on the name that is no longer free. */ static int turn;
  /**
   * For tests, `-Dstla.nodes=check`: nobody but the thread in which everything begins asks for `renew`. Else the program ends at once with the exit code 99, whoever would catch an exception. Without it, a mistake there showed once in thousands of runs. With `-Dstla.nodes=shake` a thread says `again` all the time besides: whoever is in the middle of something
   * must not notice that.
   */
  private static final String TEST = System.getProperty("stla.nodes", ""); private static final boolean CHECK = TEST.equals("check") || TEST.equals("shake"); private static final Thread FIRST = Thread.currentThread();
  static { if (TEST.equals("shake")) { final Thread t = new Thread(() -> { for (;;) { synchronized (tla2sany.semantic.SymbolNode.class) { again(); } for (final long t0 = System.nanoTime(); System.nanoTime() - t0 < 50000; ) Thread.yield(); } }, "stla.nodes=shake"); t.setDaemon(true); t.start(); } }
  /**
   * This one has to be looked at once more: its node has got a value of TLC's, or other parts, or a name in it has got a value. All of that happens while the tool is made, in one thread, and before anybody else has it. Then those around it see it, too, because they have this very object. If another thread asks, somebody can be in the middle of it: then
   * all nodes get new ones.
   */
  public void renew() {
    if (this.form == 0) return; if (Thread.currentThread() == FIRST) { this.form = 0; return; }
    if (CHECK) { System.out.println("A NODE IS MADE NEW WHILE OTHERS CAN USE IT: " + this.node.getLocation() + ", by " + Thread.currentThread().getName()); System.out.flush(); Runtime.getRuntime().halt(99); } synchronized (tla2sany.semantic.SymbolNode.class) { again(); }
  }
  /**
   * A tool has written something down at the node (`SemanticNode.setToolObject`). A number and a string have their value there, and `Once` has its mark, so this one has to be looked at once more. TLCEval and TLCCache also keep there what they have worked out, and that in the middle of the search. But only they ask for it, and their argument is the
   * same expression as before.
   */
  public void written(final int tool) { if (tool == Once.ID || this.node instanceof tla2sany.semantic.NumeralNode || this.node instanceof tla2sany.semantic.StringNode) this.renew(); }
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
