package stla.spec;

import java.util.*;

/**
 * Structured code on 64-bit registers. It knows nothing about a machine. Either all of it ends normally, or it asks: then nothing that
 * it did counts, and TLC's evaluator does the state again.
 */
final class Code {
  static final int CONST = 0, ADD = 1, SUB = 2, MUL = 3, AND = 4, OR = 5, XOR = 6, EQ = 7, LT = 8, SHL = 9, SHR = 10, COUNT = 11, PICK = 12, DIV = 13, REM = 14, MOVE = 15,
      IF = 20, ASK = 21, EMIT = 22, RESULT = 23, TRY = 24;

  // TRY runs `yes`. If that asks, what it has emitted so far is dropped, a mark with the number `k` takes its place, and the code goes on.
  static final class Ins {
    final int op, to, a, b, c;
    final long k;
    List<Ins> yes, no;
    V[] state;
    Ins(int op, int to, int a, int b, int c, long k) { this.op = op; this.to = to; this.a = a; this.b = b; this.c = c; this.k = k; }
  }

  /** The place where a formula can't be compiled. */
  static final class Ask extends RuntimeException { Ask(String why) { super(why, null, false, false); } }

  final List<Ins> all = new ArrayList<>();
  List<Ins> cur = all;
  int regs, size;
  /** Registers below this one have the words of the state. */
  final int inputs;
  final int limit;
  final Map<Integer, Long> consts = new HashMap<>();
  final Map<String, Integer> asks = new TreeMap<>();
  Code(int inputs, int limit) { regs = this.inputs = inputs; this.limit = limit; }

  int put(int op, int a, int b, int c, long k) { int r = regs++; add(new Ins(op, r, a, b, c, k)); return r; }
  void add(Ins i) { if ((size += i.op == EMIT ? 10 + i.state.length : 1) > limit) throw new TooLong(); cur.add(i); }
  static final class TooLong extends RuntimeException { TooLong() { super("too long", null, false, false); } }

  int constant(long k) { int r = put(CONST, 0, 0, 0, k); consts.put(r, k); return r; }
  Long known(int r) { return consts.get(r); }
  boolean is(int r, long k) { Long v = consts.get(r); return v != null && v == k; }
  int op(int op, int a, int b) {
    Long x = known(a), y = known(b);
    if (x != null && y != null) return constant(work(op, x, y));
    if (op == AND) { if (is(a, 0)) return a; if (is(b, 0)) return b; if (is(a, -1)) return b; if (is(b, -1)) return a; }
    if (op == OR) { if (is(a, 0)) return b; if (is(b, 0)) return a; }
    if (op == ADD && is(b, 0) || op == SUB && is(b, 0) || op == XOR && is(b, 0)) return a;
    if (op == EQ && a == b) return constant(1);
    return put(op, a, b, 0, 0);
  }
  static long work(int op, long x, long y) {
    switch (op) {
      case ADD: return x + y;
      case SUB: return x - y;
      case MUL: return x * y;
      case AND: return x & y;
      case OR: return x | y;
      case XOR: return x ^ y;
      case EQ: return x == y ? 1 : 0;
      case LT: return x < y ? 1 : 0;
      case SHL: return x << y;
      case SHR: return x >>> y;
      case COUNT: return Long.bitCount(x);
      case DIV: return x / y;
      case REM: return x % y;
      default: throw new IllegalStateException();
    }
  }
  int not(int a) { return op(XOR, a, constant(1)); }
  int and(int a, int b) { return is(a, 1) ? b : is(b, 1) ? a : op(AND, a, b); }
  int or(int a, int b) { return is(a, 1) ? a : is(b, 1) ? b : op(OR, a, b); }
  int pick(int c, int a, int b) { if (a == b || is(c, 1)) return a; if (is(c, 0)) return b; Long x = known(a), y = known(b); if (x != null && x.equals(y)) return a; return put(PICK, c, a, b, 0); }
  void ask(Ask why) { asks.merge(String.valueOf(why.getMessage()), 1, Integer::sum); add(new Ins(ASK, 0, 0, 0, 0, reasons.size())); reasons.add(String.valueOf(why.getMessage())); }
  /** The largest value that a register can have, where that is known. */
  final Map<Integer, Integer> most = new HashMap<>();
  final List<String> reasons = new ArrayList<>();
  /** The number of the question that ended the last run. */
  static int asked;
  /** Goes on only if `c` is 1. */
  void need(int c, String why) { if (is(c, 1)) return; if (is(c, 0)) throw new Ask(why); List<Ins> l = block(() -> { throw new Ask(why); }); branch(c, null, l); }
  /** Writes the code of `r` into a list of its own. */
  List<Ins> block(Runnable r) { List<Ins> old = cur, l = new ArrayList<>(); cur = l; try { r.run(); } catch (Ask e) { ask(e); } finally { cur = old; } return l; }
  void branch(int c, List<Ins> yes, List<Ins> no) { Ins i = new Ins(IF, 0, c, 0, 0, 0); i.yes = yes; i.no = no; add(i); }
  void when(int c, Runnable r) { if (is(c, 0)) return; if (is(c, 1)) { r.run(); return; } List<Ins> l = block(r); if (!l.isEmpty()) branch(c, l, null); }
  /** Makes sure that on every way each register is written before something reads it. */
  void verify(int inputs) { BitSet b = new BitSet(); b.set(0, inputs); verify(all, b); keeps(all, inputs); }
  /** Makes sure that no instruction writes into the registers of the state. So these are filled once for all the code that runs on a state. */
  private static void keeps(List<Ins> l, int inputs) {
    for (Ins i : l) switch (i.op) {
      case ASK: case EMIT: case RESULT: break;
      case TRY: if (i.to < inputs) throw new IllegalStateException("a register of the state is written"); keeps(i.yes, inputs); break;
      case IF: if (i.yes != null) keeps(i.yes, inputs); if (i.no != null) keeps(i.no, inputs); break;
      default: if ((i.op == MOVE ? i.k : i.to) < inputs) throw new IllegalStateException("a register of the state is written");
    }
  }
  private static void read(BitSet b, int r) { if (!b.get(r)) throw new IllegalStateException("register " + r + " is read before it is written"); }
  private static void read(BitSet b, V v) { for (int r : V2.registers(v, new ArrayList<>())) read(b, r); }
  /** False if nothing comes after this list. */
  private static boolean verify(List<Ins> l, BitSet b) {
    for (Ins i : l) switch (i.op) {
      case CONST: b.set(i.to); break;
      case ASK: return false;
      case EMIT: for (V v : i.state) read(b, v); break;
      case RESULT: read(b, i.a); break;
      case TRY: verify(i.yes, (BitSet) b.clone()); break; // it may have ended anywhere
      case MOVE: read(b, i.a); b.set((int) i.k); break;
      case IF: {
        read(b, i.a);
        BitSet x = (BitSet) b.clone(), y = (BitSet) b.clone();
        boolean p = i.yes == null || verify(i.yes, x), q = i.no == null || verify(i.no, y);
        if (!p && !q) return false;
        if (p && q) x.and(y); else if (q) x = y;
        b.or(x); break;
      }
      case PICK: read(b, i.a); read(b, i.b); read(b, i.c); b.set(i.to); break;
      default: read(b, i.a); read(b, i.b); b.set(i.to);
    }
    return true;
  }
  /** Whether every way through it ends with a question. */
  static boolean always(List<Ins> l) { for (Ins i : l) if (i.op == ASK || i.op == IF && i.yes != null && i.no != null && always(i.yes) && always(i.no)) return true; return false; }
  static boolean asks(List<Ins> l) { for (Ins i : l) if (i.op == ASK || i.op == IF && (i.yes != null && asks(i.yes) || i.no != null && asks(i.no))) return true; return false; }
  static boolean simple(List<Ins> l) { for (Ins i : l) if (i.op >= MOVE) return false; return true; }
  String reason(List<Ins> l) { return reasons.get((int) l.get(l.size() - 1).k); }
  static boolean ends(List<Ins> l) { return !l.isEmpty() && l.get(l.size() - 1).op == ASK; }

  /** The reference for all machines: does what the code says. Answers false if it asks. */
  static boolean run(List<Ins> l, long[] r, List<V[]> out, List<long[]> regs) {
    for (Ins i : l) switch (i.op) {
      case CONST: r[i.to] = i.k; break;
      case PICK: r[i.to] = r[i.a] != 0 ? r[i.b] : r[i.c]; break;
      case MOVE: r[(int) i.k] = r[i.a]; break;
      case IF: { List<Ins> n = r[i.a] != 0 ? i.yes : i.no; if (n != null && !run(n, r, out, regs)) return false; break; }
      case ASK: asked = (int) i.k; return false;
      case EMIT: out.add(i.state); regs.add(r.clone()); break;
      case RESULT: r[0] = r[i.a]; break;
      case TRY: { int n = out.size(); if (!run(i.yes, r, out, regs)) { while (out.size() > n) { out.remove(out.size() - 1); regs.remove(regs.size() - 1); } out.add(null); regs.add(new long[] {i.k, asked}); } break; }
      default: r[i.to] = work(i.op, r[i.a], r[i.b]);
    }
    return true;
  }
}
