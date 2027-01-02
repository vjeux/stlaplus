package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.ToolGlobals;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * A long loop over numbers, \E i \in 1..n : p, \A i \in DOMAIN q : p and {i \in 1..n : p}, 32 members at a time, for `Answers`: each such part is a question of its own. `Reads` says what the whole loop reads; if one step changes one object of some thousand, nobody has an answer for the whole loop, but for all parts except for one.
 *
 * So for a part it isn't enough to know that it reads `s.objs`: what counts is what it reads of it. In `q[e]` for a name q from outside of the loop, where e only consists of the member and numbers, the places only depend on the member, so for a part they are always the same: `s.objs.pages[(i - 1) \div 32 + 1]` is one place for all of the numbers from 33 to 64.
 * With the same values there, and the same values for everything else that the loop reads, the part has the same value. All that the loop makes of i itself is the same in any case, because the numbers of a part are always the same.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: there, the value of an expression is remembered by all that it reads (src/recall.blood).
 *
 * Nobody can notice it, for the same reasons as in `Answers`. TLC goes from one member to the next, and here the parts come in the same order; the first member that decides an \E or an \A, or that fails, ends the loop as before.
 */
final class Parts extends Known implements ToolGlobals {
  /** The members of a part: from 32 k + 1 to 32 k + 32. */ static final int SIZE = 32;
  /** Only loops with that many members. A shorter one is a question as a whole. */ static final int LEAST = 2 * SIZE;
  /** So many parts at most: the numbers behind them are worked out as they come. */ static final int MOST = 1 << 12;
  final Expr loop; final int asked;
  /** What the loop reads as a whole: a name, and the fields behind it. And from `places` on, that of which it only reads some places, with the text for the place. */ private final Object[] names; private final UniqueString[][] fields; private final SemanticNode[] texts; private final int[][] had; final int places;
  private final SymbolNode member;
  private Parts(final Expr e, final List<Object> n, final List<UniqueString[]> f, final List<Object> n1, final List<UniqueString[]> f1, final List<SemanticNode> x) {
    loop = e; asked = numbers.computeIfAbsent(e.node, k -> Answers.number()); member = (SymbolNode) e.held; places = n.size(); final List<Object> l = new ArrayList<>(n); l.addAll(n1); final List<UniqueString[]> g = new ArrayList<>(f); g.addAll(f1); names = l.toArray(); fields = g.toArray(new UniqueString[0][]); texts = x.toArray(new SemanticNode[0]); had = new int[names.length][]; for (int i = 0; i < had.length; i++) had[i] = new int[fields[i].length];
  }
  /** The number of each loop, see `Reads`. */ private static final Map<SemanticNode, Integer> numbers = new IdentityHashMap<>();

  /** What stands in `Expr.also` of a loop as long as nobody has looked whether it has parts, and after the first long one that came by. */ static final Object LATER = new Object(), ONCE = new Object();
  /**
   * A long loop comes by, and nobody has looked at it. The first time nothing happens: to find out what the loop reads, somebody has to look at the expressions in it, and with the names of a LET that is only right once the LET has told them that they are its own (`SymbolNode.bind`), which happens when it is worked out.
   */
  static void look(final Tool t, final Expr e) {
    synchronized (SymbolNode.class) {
      if (e.also == LATER) { e.also = ONCE; return; } if (e.also != ONCE) return; int turn; do { turn = Expr.turn; early = false; found = of(t, e); } while (turn != Expr.turn);
      if (found != null || !early || ++e.far >= TRIES) e.also = found; found = null;
    }
  }
  /** If there is something in the loop that nobody has worked out yet, such as another loop behind an IF, somebody asks again when the next long one comes by, so many times at most. */ private static final int TRIES = 32;
  /** Only used while the lock of `SymbolNode` is held. */ private static boolean early; private static Parts found;
  /** Null if its parts can't be questions. Whoever asks has the lock of `SymbolNode`. */
  private static Parts of(final Tool t, final Expr e) {
    if (!t.keeps() || t.young || e.place == OPCODE_soa) return null; final Reads.Look l = new Reads.Look(t, e); if (!l.look(((OpApplNode) e.node).getArgs()[0], Collections.singleton(e.held))) { early |= l.early; return null; } if (l.names1.isEmpty()) return null; // what it reads is the same for all parts then: the loop as a whole is a question
    for (int i = l.names1.size() - 1; i >= 0; i--) for (int j = 0; j < l.names.size(); j++) if (l.names1.get(i) == l.names.get(j) && Reads.begins(l.fields.get(j), l.fields1.get(i))) { l.names1.remove(i); l.fields1.remove(i); l.texts.remove(i); break; }
    return l.names1.isEmpty() || l.names.size() + l.names1.size() > MANY ? null : new Parts(e, l.names, l.fields, l.names1, l.fields1, l.texts);
  }
  /** What one loop reads at most, each name and each place counted once. */ private static final int MANY = 6;

  /** The values of all that the loop reads, or null if one of them isn't there yet: then nothing has happened. */
  private Value[] there(final Tool t, final Context c, final Moment m) { final Value[] l = new Value[names.length]; for (int i = 0; i < l.length; i++) { final Value v = Reads.value(t, names[i], fields[i], had[i], c, m); if (v == null) return null; l[i] = v; } return l; }

  /** One part. `at`: for each text, the places that its members come to, each one once; null if one of them can't be worked out without TLC, as for (i - 5) \div 4 and the first four numbers. */
  static final class Part extends Work {
    final Parts of; final int low, key; final int[][] at; final int size; private Part(final Parts p, final int k, final int[][] at) { of = p; low = k * SIZE + 1; key = (p.asked ^ k * 0x2545F491) * 0x9E3779B1; this.at = at; int n = p.places; if (at != null) for (final int[] l : at) n += l.length; size = n; }
    @Override Value work(final Tool t, final Context c, final Moment m) { return of.work(t, low, c, m); }
    /** What it reads, of the values that `there` has found. Null if one of the places isn't there. */
    Value[] reads(final Value[] l) { if (at == null) return null; final Value[] r = new Value[size]; int n = of.places; System.arraycopy(l, 0, r, 0, n); for (int i = 0; i < at.length; i++) { final Value f = l[of.places + i]; for (final int k : at[i]) if ((r[n++] = Operators.entry(f, k)) == null) return null; } return r; }
  }
  /** Works a part out. `low`: its first number. */
  Value work(final Tool t, final int low, final Context c, final Moment m) { return Loops.numbers(t, loop, loop.place, member, loop.two, low, low + SIZE - 1, c, m); }
  /** All threads have the same ones: what is in them never changes, and only answers are for a single thread. */ private Part[] parts = new Part[16];
  Part part(final int k) { final Part[] l = parts; final Part q = k < l.length ? l[k] : null; return q != null ? q : made(k); }
  @Apart private Part made(final int k) { synchronized (this) { if (k >= parts.length) parts = Arrays.copyOf(parts, Math.max(2 * parts.length, k + 1)); if (parts[k] == null) parts[k] = make(k); return parts[k]; } }
  private Part make(final int k) {
    final int[][] at = new int[texts.length][]; final int[] l = new int[SIZE];
    for (int i = 0; i < at.length; i++) { int n = 0; next: for (int x = 0; x < SIZE; x++) { final long y = number(texts[i], member, k * SIZE + 1 + x); if (y == Operators.NONE) return new Part(this, k, null); for (int j = 0; j < n; j++) if (l[j] == (int) y) continue next; l[n++] = (int) y; } at[i] = Arrays.copyOf(l, n); } return new Part(this, k, at);
  }

  /** Whether an expression only consists of numbers, the member, and + - * \div %. `e` hears of it if a context gets the name of a constant in it. */
  static boolean counts(final Tool t, final Expr e, final SemanticNode n, final Object member, int left) {
    if (n instanceof NumeralNode) return n.getToolObject(Tool.toolId) instanceof IntValue; if (!(n instanceof OpApplNode) || left == 0) return false; final OpApplNode a = (OpApplNode) n; final SymbolNode o = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); if (o == member) return l.length == 0; if (Calls.code(o) != 0) return false;
    if (l.length == 0) { final Expr x = n.expr; return x != null && x.form == Forms.CONSTANT && x.value instanceof IntValue && o.unbound(e); } if (o.java < Operators.PLUS || o.java > Operators.MOD || l.length != 2 || !o.unbound(e)) return false; return counts(t, e, l[0], member, left - 1) && counts(t, e, l[1], member, left - 1);
  }
  /** Whether both are written in the same way: then they come to the same places. */
  static boolean alike(final SemanticNode a, final SemanticNode b) {
    if (a instanceof NumeralNode) return b instanceof NumeralNode && a.getToolObject(Tool.toolId).equals(b.getToolObject(Tool.toolId)); if (!(b instanceof OpApplNode)) return false; final OpApplNode x = (OpApplNode) a, y = (OpApplNode) b; final ExprOrOpArgNode[] l = x.getArgs(), r = y.getArgs();
    if (x.getOperator() != y.getOperator() || l.length != r.length) return false; for (int i = 0; i < l.length; i++) if (!alike(l[i], r[i])) return false; return true;
  }
  /** Its value for the member `i`, or `NONE` if Java's method could fail or do something else for it. */
  private static long number(final SemanticNode n, final Object member, final int i) {
    if (n instanceof NumeralNode) return ((IntValue) n.getToolObject(Tool.toolId)).val; final OpApplNode a = (OpApplNode) n; if (a.getOperator() == member) return i; final ExprOrOpArgNode[] l = a.getArgs(); if (l.length == 0) return ((IntValue) Expr.of(n).value).val;
    final long x = number(l[0], member, i), y = number(l[1], member, i); return x == Operators.NONE || y == Operators.NONE || !Operators.fits(a.getOperator().java, (int) x, (int) y) ? Operators.NONE : Operators.made(a.getOperator().java, (int) x, (int) y);
  }

  /** The whole loop, as `Loops.numbers` does it. */
  Value all(final Tool t, final int op, final int low, final int high, final Context c, final Moment m) {
    final Expr e = loop, body = e.two; final Value[] l = c.isOpen() ? null : there(t, c, m); if (l == null) return Loops.numbers(t, e, op, member, body, low, high, c, m);
    final boolean set = op == OPCODE_sso, end = op == OPCODE_be; final ValueVec r = set ? new ValueVec() : null;
    for (long i = low; i <= high; ) {
      final int k = (int) (i - 1 >> 5); final long last = Math.min(high, (long) k * SIZE + SIZE); final Value v = i > 0 && last - i == SIZE - 1 && k < MOST ? Answers.of(t, this, k, l, c, m) : Loops.numbers(t, e, op, member, body, (int) i, (int) last, c, m); i = last + 1;
      if (set) { final ValueVec s = ((SetEnumValue) v).elems; for (int j = 0, n = s.size(); j < n; j++) r.addElement(s.elementAt(j)); } else if (((BoolValue) v).val == end) return end ? BoolValue.ValTrue : BoolValue.ValFalse;
    }
    return set ? new SetEnumValue(r, true, m.cm) : end ? BoolValue.ValFalse : BoolValue.ValTrue;
  }
}
