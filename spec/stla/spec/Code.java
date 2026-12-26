package stla.spec;

import java.util.*;

/**
 * Structured code on 64-bit registers. It knows nothing about a machine. Either all of it ends normally, or it asks: then nothing that
 * it did counts, and TLC's evaluator does the state again.
 */
final class Code {
  static final int CONST = 0, ADD = 1, SUB = 2, MUL = 3, AND = 4, OR = 5, XOR = 6, EQ = 7, LT = 8, SHL = 9, SHR = 10, COUNT = 11, PICK = 12, DIV = 13, REM = 14, MOVE = 15,
      IF = 20, ASK = 21, EMIT = 22, RESULT = 23, TRY = 24, LOOK = 25, LOOP = 26, CALL = 27, RETURN = 28;

  // LOOK: `to` gets the answer to question `k` about the words `a` and `b`. If nobody has worked it out yet, the code stops with a miss, and runs again from its start when the answer is there.
  // CALL runs a function with the words `in`. `to` is 1 if it has come to its end, and then its results stand in the registers from `a` on. RETURN ends a function: `in` are its results.
  // LOOP runs `yes` with `to` = 0, 1, ... up to `a` - 1.
  // TRY runs `yes`. If that asks, what it has emitted so far is dropped, a mark with the number `k` takes its place, and the code goes on.
  static final class Ins {
    final int op, to, a, b, c;
    final long k;
    List<Ins> yes, no;
    V[] state;
    /** For EMIT: the number that stands for this state where TLC compares states by a view or up to symmetry; -1 where it compares the states themselves. */
    int key = -1;
    int[] in; Function f;
    Ins(int op, int to, int a, int b, int c, long k) { this.op = op; this.to = to; this.a = a; this.b = b; this.c = c; this.k = k; }
  }

  /** The place where a formula can't be compiled. */
  static final class Ask extends RuntimeException {
    /** Whether TLC itself has to do it: nobody can work it out ahead of time or once for many states. `open`: it was about a value that TLC does not list. */ final boolean never, open;
    Ask(String why) { this(why, false); } Ask(String why, boolean never) { this(why, never, false); } Ask(String why, boolean never, boolean open) { super(why, null, false, false); this.never = never; this.open = open; }
  }

  final List<Ins> all = new ArrayList<>();
  List<Ins> cur = all;
  int regs, size;
  /** Registers below this one have the words of the state. */
  final int inputs;
  int limit;
  final Consts consts = new Consts();
  /** The registers whose value is known. */
  static final class Consts {
    private long[] v = new long[256]; private boolean[] there = new boolean[256];
    boolean containsKey(int r) { return r < there.length && there[r]; }
    Long get(int r) { return containsKey(r) ? v[r] : null; }
    void put(int r, long k) { if (r >= v.length) { int n = Math.max(r + 1, v.length * 2); v = Arrays.copyOf(v, n); there = Arrays.copyOf(there, n); } v[r] = k; there[r] = true; }
  }
  final Map<String, Integer> asks = new TreeMap<>();
  /** For the invariants: the conditions that they consist of, see `Compiler.hold`; else null. */
  List<Compiler.Piece> pieces;
  /** One for each. */
  final int number = ++codes; private static volatile int codes;
  Code(int inputs, int limit) { regs = this.inputs = inputs; this.limit = limit; }

  int put(int op, int a, int b, int c, long k) {
    long h = ((a * 31L + b) * 0x9e3779b97f4a7c15L ^ k + c) * 0x9e3779b97f4a7c15L + op; int m = numbersOf.length - 1, q = (int) (h ^ h >>> 32) & m, x;
    for (; (x = 7 * q) >= 0 && same[x + 4] != 0; q = q + 1 & m) if (same[x] == op && same[x + 1] == a && same[x + 2] == b && same[x + 3] == c && numbersOf[q] == k) { if (there(same[x + 5])) return same[x + 4] - 1; break; }
    int r = regs++; add(new Ins(op, r, a, b, c, k)); if (same[x + 4] == 0) many++; same[x] = op; same[x + 1] = a; same[x + 2] = b; same[x + 3] = c; same[x + 4] = r + 1; same[x + 5] = list; same[x + 6] = (int) (h ^ h >>> 32); numbersOf[q] = k; if (many * 2 > numbersOf.length) wider(); return r;
  }
  /**
   * What was computed already, and in which list: nothing is computed twice where the first result can be used. Seven numbers for each: the operation and what it is about, the register + 1, or 0 for a free place,
   * the list, and a hash. `numbersOf` has the number that belongs to it.
   */
  private int[] same = new int[7 * 256]; private long[] numbersOf = new long[256]; private int many;
  private void wider() {
    int n = numbersOf.length, m = 2 * n - 1; int[] s = new int[14 * n]; long[] k = new long[2 * n];
    for (int i = 0; i < n; i++) if (same[7 * i + 4] != 0) { int q = same[7 * i + 6] & m; while (s[7 * q + 4] != 0) q = q + 1 & m; System.arraycopy(same, 7 * i, s, 7 * q, 7); k[q] = numbersOf[i]; } same = s; numbersOf = k;
  }
  void add(Ins i) { if ((size += i.op == EMIT ? 10 + i.state.length : 1) > limit) throw new TooLong(); if (i.op >= MOVE) effects++; cur.add(i); }
  /** How many instructions were written that do more than to compute a register: those that branch, ask, or have a result. */
  int effects;
  /** The list that is being written, by number. What was computed in a list is there for all that is written into it later, and into those inside of it. */
  int list; private int lists; private final BitSet open = new BitSet();
  { open.set(0); }
  /** Whether what was computed in that list can be used now. */
  boolean there(int list) { while (into[list] != 0) list = into[list] - 1; return open.get(list); }
  /** Lists that became a part of another one. */
  private int[] into = new int[256];
  private int next() { if (++lists >= into.length) into = Arrays.copyOf(into, lists * 2); return lists; }
  private int enter(List<Ins> l) { int old = list; outer.push(branch); cur = l; branch = list = next(); open.set(list); return old; }
  private void leave(List<Ins> l, int old) { open.clear(list); cur = l; list = old; branch = outer.pop(); }
  /** The innermost list that is only run sometimes. */
  int branch; private final ArrayDeque<Integer> outer = new ArrayDeque<>();
  static final class TooLong extends RuntimeException { TooLong() { super("too long", null, false, false); } }

  /** Each number is written once, in front of everything else, see `verify`. It is no work for a machine, so it does not count. */
  int constant(long k) { Integer o = numbers.get(k); if (o != null) return o; int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); consts.put(r, k); numbers.put(k, r); return r; }
  /** Numbers that stand in the registers behind the inputs. */
  void fix(List<Long> l) { for (long k : l) { int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); consts.put(r, k); numbers.putIfAbsent(k, r); } }
  private final Map<Long, Integer> numbers = new HashMap<>(); private final List<Ins> first = new ArrayList<>();
  /** A number that nobody uses as long as the code is written. */
  int later(long k) { int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); return r; }
  Long known(int r) { return consts.get(r); }
  boolean is(int r, long k) { return consts.containsKey(r) && consts.v[r] == k; }
  int op(int op, int a, int b) {
    Long x = known(a), y = known(b);
    if (x != null && y != null) return constant(work(op, x, y));
    if (op == AND) { if (is(a, 0)) return a; if (is(b, 0)) return b; if (is(a, -1)) return b; if (is(b, -1)) return a; }
    if (op == OR) { if (is(a, 0)) return b; if (is(b, 0)) return a; }
    if (op == ADD && is(b, 0) || op == SUB && is(b, 0) || op == XOR && is(b, 0)) return a;
    if (op == MUL) { if (is(a, 1)) return b; if (is(b, 1)) return a; if (is(a, 0)) return a; if (is(b, 0)) return b; }
    if (op == EQ && a == b) return constant(1); if (op == LT && a == b) return constant(0); if ((op == AND || op == OR) && a == b) return a;
    if ((op == ADD || op == OR || op == XOR) && is(a, 0)) return b; if ((op == SHL || op == SHR) && is(b, 0)) return a;
    if (a > b && (op == ADD || op == MUL || op == AND || op == OR || op == XOR || op == EQ)) { int z = a; a = b; b = z; y = x; }
    long[] s = span(a), t = span(b);
    if (s != null && t != null) {
      if (op == EQ && (s[1] < t[0] || t[1] < s[0])) return constant(0);
      if (op == LT) { if (s[1] < t[0]) return constant(1); if (s[0] >= t[1]) return constant(0); }
    }
    long[] z = span(op, s, t, y); if (z != null && z[0] == z[1]) return constant(z[0]);
    int r = put(op, a, b, 0, 0); if (z != null) span(r, z); return r;
  }
  /** The least and the largest value that a register can have, where that is known. */
  private long[][] spans = new long[256][];
  long[] span(int r) { return consts.containsKey(r) ? new long[] {consts.v[r], consts.v[r]} : r < spans.length ? spans[r] : null; }
  void span(int r, long low, long high) { span(r, new long[] {low, high}); }
  private void span(int r, long[] s) { if (r >= spans.length) spans = Arrays.copyOf(spans, Math.max(r + 1, spans.length * 2)); spans[r] = s; }
  /** A register that gets one value of two. */
  void either(int r, int a, int b) { long[] s = span(a), t = span(b); if (s != null && t != null) span(r, Math.min(s[0], t[0]), Math.max(s[1], t[1])); }
  private static final long FAR = 1L << 61;
  private static boolean near(long[] s) { return s != null && s[0] >= -FAR && s[1] <= FAR; }
  private static boolean small(long[] s) { return s != null && s[0] >= -(1L << 31) && s[1] <= 1L << 31; }
  /** The next number that has only ones. */
  private static long ones(long x) { return x == 0 ? 0 : -1L >>> Long.numberOfLeadingZeros(x); }
  private static long[] from(long low, long high) { return new long[] {low, high}; }
  /** The same for the result of an operation, from those of its operands; `y`: the second one if it is known. */
  private static long[] span(int op, long[] s, long[] t, Long y) {
    boolean left = s != null && s[0] >= 0, right = t != null && t[0] >= 0;
    switch (op) {
      case EQ: case LT: return from(0, 1);
      case COUNT: return from(0, 64);
      case ADD: return near(s) && near(t) ? from(s[0] + t[0], s[1] + t[1]) : null;
      case SUB: return near(s) && near(t) ? from(s[0] - t[1], s[1] - t[0]) : null;
      case MUL: if (small(s) && small(t)) { long a = s[0] * t[0], b = s[0] * t[1], c = s[1] * t[0], d = s[1] * t[1]; return from(Math.min(Math.min(a, b), Math.min(c, d)), Math.max(Math.max(a, b), Math.max(c, d))); } return null;
      case AND: return left && right ? from(0, Math.min(s[1], t[1])) : left ? from(0, s[1]) : right ? from(0, t[1]) : null;
      case OR: case XOR: return left && right ? from(0, ones(s[1] | t[1])) : null;
      case SHR: return y == null || y <= 0 || y > 63 ? null : left ? from(s[0] >>> y, s[1] >>> y) : from(0, -1L >>> y);
      case SHL: return y != null && y >= 0 && y < 62 && left && s[1] <= Long.MAX_VALUE >> y ? from(s[0] << y, s[1] << y) : null;
      case DIV: return y != null && y > 0 && s != null ? from(s[0] / y, s[1] / y) : null;
      case REM: return y == null || y <= 0 ? null : left ? from(0, Math.min(s[1], y - 1)) : from(1 - y, s != null && s[1] <= 0 ? 0 : y - 1);
      default: return null;
    }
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
  int pick(int c, int a, int b) { if (a == b || is(c, 1)) return a; if (is(c, 0)) return b; Long x = known(a), y = known(b); if (x != null && x.equals(y)) return a; int r = put(PICK, c, a, b, 0); either(r, a, b); return r; }
  void ask(Ask why) { asks.merge(String.valueOf(why.getMessage()), 1, Integer::sum); add(new Ins(ASK, 0, 0, 0, 0, reasons.size())); reasons.add(String.valueOf(why.getMessage())); }
  /** The largest value that a register can have, where that is known. It has to hold wherever the register can be read, and not only behind some test: the same register can stand for something else in another place. */
  final Map<Integer, Integer> most = new HashMap<>();
  final List<String> reasons = new ArrayList<>();
  /** The number of the question that ended the last run. */
  static int asked;
  /** Goes on only if `c` is 1. */
  void need(int c, String why) { if (is(c, 1)) return; if (is(c, 0)) throw new Ask(why); List<Ins> l = block(() -> { throw new Ask(why); }); branch(c, null, l); }
  /** Writes the code of `r` into a list of its own. */
  List<Ins> block(Runnable r) { List<Ins> old = cur, l = new ArrayList<>(); int n = enter(l); try { r.run(); } catch (Ask e) { ask(e); } finally { leave(old, n); } return l; }
  /** Why the last attempt was given up; `LONG`: there was no room for it. */
  Ask why; static final Ask LONG = new Ask("code that gets too long");
  /** How many questions in it are about so many words that they will hardly come again. */
  int heavy;
  /** Writes the code of `r`, up to `most` instructions. If it asks or gets too long, nothing of it is left, and the answer is false. */
  boolean attempt(int most, Runnable r) {
    List<Ins> l = cur; int at = l.size(), had = size, did = effects, old = list, mine, end = limit, many = heavy; boolean less = most < limit - size, good = false; if (less) limit = size + most; list = mine = next(); open.set(mine);
    try { r.run(); good = true; into[mine] = old + 1; return true; }
    catch (Ask e) { why = e; return false; } catch (TooLong e) { if (!less || wasted > WASTE) throw e; why = LONG; return false; }
    finally { open.clear(mine); list = old; limit = end; cur = l; if (!good) { l.subList(at, l.size()).clear(); wasted += size - had; size = had; effects = did; heavy = many; } }
  }
  boolean attempt(Runnable r) { return attempt(Integer.MAX_VALUE, r); }
  /** Instructions that were written and thrown away again. */
  int wasted;
  /** When so many were thrown away, there is no other try: then all of it has to become shorter. */
  private static final int WASTE = 100000;
  /** For something that is written once for each of `all` cases: gives up as soon as it is clear that there is no room for all of them. */
  void room(int from, int done, int all) { if (done > 0 && (long) (size - from) * all / done > 2L * (limit - from)) throw new TooLong(); }
  /** Goes on with a list that was written before. */
  void more(List<Ins> l, Runnable r) { List<Ins> old = cur; int n = enter(l); try { r.run(); } finally { leave(old, n); } }
  // ---------------------------------------------------------------- questions and loops

  /** Set by `Mach`: how many words the first array needs, and which of them says where the code goes on; 0 if it asks nothing. */
  int slots, hold;
  /** Whether anything in it asks a question. */
  boolean looks;
  /** The answer to a question about two words. Asks where the answer is that TLC has to do it. */
  int look(Terms.Question q, int a, int b) {
    if (q.number == 0) throw new IllegalStateException("a question without a number");
    Long x = known(a), y = known(b);
    if (x != null && y != null && q != terms.pair) { long v = terms.ask(q.number, x, y); if (v == Terms.NO) throw new Ask("something that TLC has to do"); return constant(v); }
    looks = true; int r = put(LOOK, a, b, 0, q.number); if (!q.sure) need(not(op(EQ, r, constant(Terms.NO))), "something that TLC has to do"); return r;
  }
  /** The first of the registers with the results of a function. Asks where the function does. */
  int call(Function f, int[] in) {
    for (Ins i : calls) if (i.f == f && Arrays.equals(i.in, in) && there(i.b)) return i.a;
    int ok = regs++, first = regs; regs += f.results; Ins i = new Ins(CALL, ok, first, list, 0, 0); i.in = in; i.f = f; if (f.code != null && functions.add(f)) { if ((size += f.code.size) > limit) throw new TooLong(); } add(i); span(ok, 0, 1); calls.add(i);
    need(ok, "a function asks"); return first;
  }
  /** The calls so far, each with the list that it stands in; and the functions. */
  private final List<Ins> calls = new ArrayList<>(); private final Set<Function> functions = new HashSet<>();
  /** The end of a function. */
  void results(Function f, int[] in) { Ins i = new Ins(RETURN, 0, Function.HEAD + f.args, 0, 0, 0); i.in = in; add(i); }
  /** One word for two. */
  int pair(int a, int b) { return look(terms.pair, a, b); }
  /** Who has the answers. */
  Terms terms;
  /** Runs `body` with 0, 1, ... below `count`. What it writes into registers of its own is not there afterwards. */
  void loop(int count, java.util.function.IntConsumer body) {
    if (is(count, 0)) return;
    int i = regs++; long[] s = span(count); span(i, 0, s != null && s[1] > 0 ? s[1] - 1 : Integer.MAX_VALUE);
    List<Ins> l = block(() -> body.accept(i)); if (l.isEmpty()) return;
    Ins x = new Ins(LOOP, i, count, 0, 0, 0); x.yes = l; add(x);
  }
  /** Something that changes: `set` writes it, `get` gives its present value a register of its own, which stays as it is. */
  int cell(int first) { int r = regs++; add(new Ins(MOVE, 0, first, 0, 0, r)); return r; }
  int get(int cell) { int r = regs++; add(new Ins(MOVE, 0, cell, 0, 0, r)); return r; }
  void set(int cell, int v) { add(new Ins(MOVE, 0, v, 0, 0, cell)); }

  void branch(int c, List<Ins> yes, List<Ins> no) { Ins i = new Ins(IF, 0, c, 0, 0, 0); i.yes = yes; i.no = no; add(i); }
  void when(int c, Runnable r) { if (is(c, 0)) return; if (is(c, 1)) { r.run(); return; } List<Ins> l = block(r); if (!l.isEmpty()) branch(c, l, null); }
  /** Makes sure that on every way each register is written before something reads it. */
  void verify(int inputs) { all.addAll(0, first); first.clear(); BitSet b = new BitSet(); b.set(0, inputs); verify(all, b); keeps(all, inputs); }
  /** Makes sure that no instruction writes into the registers of the state. So these are filled once for all the code that runs on a state. */
  private static void keeps(List<Ins> l, int inputs) {
    for (Ins i : l) switch (i.op) {
      case ASK: case EMIT: case RESULT: case RETURN: break;
      case TRY: case LOOP: if (i.to < inputs) throw new IllegalStateException("a register of the state is written"); keeps(i.yes, inputs); break;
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
      case EMIT: for (V v : i.state) read(b, v); if (i.key >= 0) read(b, i.key); break;
      case RESULT: read(b, i.a); break;
      case RETURN: for (int r : i.in) read(b, r); break;
      case CALL: for (int r : i.in) read(b, r); b.set(i.to); b.set(i.a, i.a + i.f.results); break;
      case TRY: verify(i.yes, (BitSet) b.clone()); break; // it may have ended anywhere
      case LOOP: { read(b, i.a); BitSet x = (BitSet) b.clone(); x.set(i.to); verify(i.yes, x); break; } // it may not run at all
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
  /** Whether TLC has to do it, whatever the state is; and whether that can happen, also because there is no room for an answer. */
  static boolean always(List<Ins> l) { for (Ins i : l) if (i.op == ASK || i.op == IF && i.yes != null && i.no != null && always(i.yes) && always(i.no)) return true; return false; }
  static boolean asks(List<Ins> l) { for (Ins i : l) if (i.op == ASK || i.op == LOOK || i.op == CALL || i.op == LOOP && asks(i.yes) || i.op == IF && (i.yes != null && asks(i.yes) || i.no != null && asks(i.no))) return true; return false; }
  static boolean simple(List<Ins> l) { for (Ins i : l) if (i.op >= MOVE) return false; return true; }
  String reason(List<Ins> l) { return reasons.get((int) l.get(l.size() - 1).k); }
  static boolean ends(List<Ins> l) { return !l.isEmpty() && l.get(l.size() - 1).op == ASK; }

  /** The reference for all machines: does what the code says. Answers false if it asks. Questions get their answers at once. */
  static boolean run(List<Ins> l, long[] r, List<V[]> out, List<long[]> regs, Terms terms) {
    if (terms == null) return go(l, r, out, regs, null, 1);
    long[] first = r.clone(); int n = out == null ? 0 : out.size();
    for (int k = 0; ; k++) try { return go(l, r, out, regs, terms, 1); } catch (Again e) {
      if (k > 2) throw new Terms.Full();
      System.arraycopy(first, 0, r, 0, r.length); while (out != null && out.size() > n) { out.remove(out.size() - 1); regs.remove(regs.size() - 1); }
    }
  }
  /** All answers were dropped, and with them the numbers for pairs: the code runs again from its start. */
  private static final class Again extends RuntimeException { Again() { super("again", null, false, false); } }
  private static boolean go(List<Ins> l, long[] r, List<V[]> out, List<long[]> regs, Terms terms, int deep) {
    for (Ins i : l) switch (i.op) {
      case CALL: { Function f = i.f; r[i.to] = 0; if (deep >= Function.DEEP) break; long[] q = new long[f.code.regs]; for (int k = 0; k < f.args; k++) q[Function.HEAD + k] = r[i.in[k]]; if (!go(f.code.all, q, null, null, terms, deep + 1)) break; r[i.to] = 1; System.arraycopy(q, Function.HEAD + f.args, r, i.a, f.results); break; }
      case RETURN: for (int k = 0; k < i.in.length; k++) r[i.a + k] = r[i.in[k]]; break;
      case LOOK: { int d = terms.dropped; r[i.to] = terms.ask(i.k, r[i.a], r[i.b]); if (terms.dropped != d) throw new Again(); break; }
      case LOOP: for (long k = 0, n = r[i.a]; k < n; k++) { r[i.to] = k; if (!go(i.yes, r, out, regs, terms, deep)) return false; } break;
      case CONST: r[i.to] = i.k; break;
      case PICK: r[i.to] = r[i.a] != 0 ? r[i.b] : r[i.c]; break;
      case MOVE: r[(int) i.k] = r[i.a]; break;
      case IF: { List<Ins> n = r[i.a] != 0 ? i.yes : i.no; if (n != null && !go(n, r, out, regs, terms, deep)) return false; break; }
      case ASK: asked = (int) i.k; return false;
      case EMIT: if (out != null) { out.add(i.state); regs.add(r.clone()); } break;
      case RESULT: r[0] = r[i.a]; break;
      case TRY: { int n = out == null ? 0 : out.size(); if (!go(i.yes, r, out, regs, terms, deep) && out != null) { while (out.size() > n) { out.remove(out.size() - 1); regs.remove(regs.size() - 1); } out.add(null); regs.add(new long[] {i.k, asked}); } break; }
      default: r[i.to] = work(i.op, r[i.a], r[i.b]);
    }
    return true;
  }
}
