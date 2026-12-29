package stla.spec;

import java.util.*;

/**
 * Structured code on 64-bit registers. It knows nothing about a machine. Either all of it ends normally, or it asks: then nothing that
 * it did counts, and TLC's evaluator does the state again.
 */
final class Code {
  static final int CONST = 0, ADD = 1, SUB = 2, MUL = 3, AND = 4, OR = 5, XOR = 6, EQ = 7, LT = 8, SHL = 9, SHR = 10, COUNT = 11, PICK = 12, DIV = 13, REM = 14, AT = 15, READ = 16, MOVE = 17, FIELD = 18,
      IF = 20, ASK = 21, EMIT = 22, RESULT = 23, TRY = 24, LOOK = 25, LOOP = 26, CALL = 27, RETURN = 28;

  // AT: `to` gets the number at the place `a` of the table `k`, see `table`.
  // READ: `to` gets the cell number `b` + `k` of the value with the word `a`, see `Terms.cells`. The code has to know that there is one, see `read`.
  // FIELD: `to` gets the word of what the record with the word `a` has in the field whose name has the class `k`, or 0 if it has no such field. The code has to know that it is a record.
  // LOOK: `to` gets the answer to question `k` about the words `a` and `b`. If nobody has worked it out yet, the code stops with a miss, and runs again from its start when the answer is there.
  // CALL runs a function with the words `in`. `to` is 1 if it has come to its end, and then its results stand in the registers from `a` on. RETURN ends a function: `in` are its results.
  // LOOP runs `yes` with `to` = 0, 1, ... up to `a` - 1. If `b` is not 0, it is a cell, and the loop ends as soon as something else than 0 stands there after a round.
  // TRY runs `yes`. If that asks, what it has emitted so far is dropped, a mark with the number `k` takes its place, and the code goes on. In a loop over the members of a group of actions the number is `k` + `each` * `member`.
  static final class Ins {
    final int op, to, a, b, c;
    final long k;
    Text yes, no;
    /** The one behind it in its list. */
    Ins next;
    V[] state;
    /** For EMIT: the number that stands for this state where TLC compares states by a view or up to symmetry; -1 where it compares the states themselves. */
    int key = -1;
    int[] in; Function f;
    /** For EMIT and TRY: the register that says which member of a group of actions is in work, 0 if there is none, see `Engine.Group`; and how many actions one member has. */
    int member, each;
    /** For EMIT: the registers of the state, and that of its key. */
    /** For tests: the same state for `Small`. */ private V[] small;
    private int[] words; int[] words() { if (words == null) { words = V2.registers(state); if (key >= 0) { words = Arrays.copyOf(words, words.length + 1); words[words.length - 1] = key; } } return words; }
    Ins(int op, int to, int a, int b, int c, long k) { this.op = op; this.to = to; this.a = a; this.b = b; this.c = c; this.k = k; }
  }

  /** Instructions one after the other. Each of them stands in one list only, so it knows the next one itself. */
  static final class Text {
    Ins first, last;
    boolean isEmpty() { return first == null; }
    int size() { int n = 0; for (Ins i = first; i != null; i = i.next) n++; return n; }
    void add(Ins i) { if (first == null) first = i; else last.next = i; last = i; }
    /** Takes over all of a list that nobody needs any more: at the end, or in front. */
    void take(Text l) { if (l.first == null) return; if (first == null) first = l.first; else last.next = l.first; last = l.last; }
    void front(Text l) { if (l.first == null) return; if (first == null) last = l.last; else l.last.next = first; first = l.first; }
    /** Drops all behind an instruction, or everything if that is null. */
    void cut(Ins i) { last = i; if (i == null) first = null; else i.next = null; }
    /** What stands behind an instruction now, or everything if that is null. The list goes on behind the last one of these. */
    Text behind(Ins i) { Text t = new Text(); t.first = i == null ? first : i.next; if (t.first != null) t.last = last; return t; }
  }

  /** The place where a formula can't be compiled. */
  static final class Ask extends RuntimeException {
    /** Whether TLC itself has to do it: nobody can work it out ahead of time or once for many states. `open`: it was about a value that TLC does not list. */ final boolean never, open;
    Ask(String why) { this(why, false); } Ask(String why, boolean never) { this(why, never, false); } Ask(String why, boolean never, boolean open) { super(why, null, false, false); this.never = never; this.open = open; }
  }

  final Text all = new Text();
  Text cur = all;
  int regs, size;
  /** Registers below this one have the words of the state. */
  final int inputs;
  /** The input that has the level of the state that the code is about, see `Compiler.level`; 0 if there is none. */
  int level; /** Whether the code needs it. */ boolean leveled;
  int limit;
  final Consts consts = new Consts();
  /** The registers whose value is known. */
  static final class Consts {
    private long[] v = new long[256]; private boolean[] there = new boolean[256];
    boolean containsKey(int r) { return r < there.length && there[r]; }
    Long get(int r) { return containsKey(r) ? v[r] : null; }
    /** The value of a register that is known. */
    long value(int r) { return v[r]; }
    void put(int r, long k) { if (r >= v.length) { int n = Math.max(r + 1, v.length * 2); v = Arrays.copyOf(v, n); there = Arrays.copyOf(there, n); } v[r] = k; there[r] = true; }
  }
  final Map<String, Integer> asks = new TreeMap<>();
  /** For the invariants: the conditions that they consist of, see `Compiler.hold`; else null. */
  List<Compiler.Piece> pieces;
  /** One for each. */
  final int number = ++codes; private static volatile int codes;
  /** `-Dstla.compile.apart=true`, for tests: each piece of code numbers its registers from somewhere else on. So a register that comes from another piece of code is not written here, and `verify` finds it. */
  private static final boolean APART = Boolean.getBoolean("stla.compile.apart");
  Code(int inputs, int limit) { regs = this.inputs = inputs; this.limit = room = limit; if (APART) regs += number * 337 % 4096; }

  /** How much the compiler may still do for one way to write something. The code of functions that belong to it has the same one. */
  static final class Effort {
    /** Expressions that may still be looked at; and how many are left when an operator that uses itself has got as much as it may take. */
    int left = Integer.MAX_VALUE, stop = 0; /** Whether a place that finds no more room asks there. Else nothing of the code is left. */ private boolean gives;
    /** What was looked at for something that is given up, and may be given back altogether: so all tries together never look at more than twice as much. */ private int spare;
    /**
     * Copies were given up, and something shorter takes their place: it doesn't pay for them. `had`: what was left before.
     *
     * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `LOOKS = looks` in `step_bounds`, from src/code.blood.
     */
    void back(int had) { int n = Math.min(spare, had - left); if (n > 0) { spare -= n; left += n; } }
    void begin(int n) { left = n; spare = n; stop = 0; small = STEPS; } void begin(boolean gives, Terms t) { this.gives = gives; stop = 0; terms = t; had = t.looked; }
    /** One more expression. */
    void look() { if (terms != null) { long n = terms.looked - had; if (n > 0) { small -= (int) Math.min(n, 1 << 28); had += n; } } left--; if (spent(stop)) throw over(); }
    private RuntimeException over() { return left >= 0 && small >= 0 || !gives ? new TooLong(true) : LARGE; }
    /** Whether there is less left than `stop` says, or nothing at all. */
    boolean spent(int stop) { return left < stop || small < 0; }
    /**
     * Something smaller than an expression: an instruction, whether it has to be written or not, an attempt, a list of instructions, the next member of a set, a part of a value. Nearly all expressions need three to five of them, so they come to an end by the number of expressions, and this limit is far away. But some need any
     * number: a quantifier over four names that its first member decides has a million bindings, and nobody looks at an expression for the others.
     *
     * Where a place that finds no more room asks, what is written already still has to be brought to its end, so that may take `REST` more.
     */
    void steps(int n) { small -= n; step(); }
    void step() { if (--small < 0 && (!gives || small < -REST)) throw over(); }
    /** 16 for each expression. The most that any of 1,493 specifications which people have written needs for one piece of code is a third of that. */ static final int STEPS = 16 * Compiler.WORK; private static final int REST = STEPS / 20; private int small = Integer.MAX_VALUE;
    /** Where the parts of values are counted, and how many of them this knows of. */ private Terms terms; private long had;
  }
  Effort effort = new Effort();

  int put(int op, int a, int b, int c, long k) {
    long h = ((a * 31L + b) * 0x9e3779b97f4a7c15L ^ k + c) * 0x9e3779b97f4a7c15L + op; int m = numbersOf.length - 1, q = (int) (h ^ h >>> 32) & m, x;
    // What was taken back leaves its place behind. The first one of these is taken, unless the same thing stands behind it.
    int left = -1; for (; (x = 7 * q) >= 0 && same[x + 4] != 0; q = q + 1 & m) { boolean here = there(same[x + 5]); if (here && same[x] == op && same[x + 1] == a && same[x + 2] == b && same[x + 3] == c && numbersOf[q] == k) return same[x + 4] - 1; if (!here && left < 0) left = q; }
    if (left >= 0) { q = left; x = 7 * q; }
    int r = regs++; add(new Ins(op, r, a, b, c, k)); if (same[x + 4] == 0) many++; same[x] = op; same[x + 1] = a; same[x + 2] = b; same[x + 3] = c; same[x + 4] = r + 1; same[x + 5] = list; same[x + 6] = (int) (h ^ h >>> 32); numbersOf[q] = k; if (many * 2 > numbersOf.length) wider(); return r;
  }
  /**
   * What was computed already, and in which list: nothing is computed twice where the first result can be used. Seven numbers for each: the operation and what it is about, the register + 1, or 0 for a free place,
   * the list, and a hash. `numbersOf` has the number that belongs to it.
   */
  private int[] same = new int[7 * 256]; private long[] numbersOf = new long[256]; private int many;
  private void wider() {
    int n = numbersOf.length, some = 0; for (int i = 0; i < n; i++) if (same[7 * i + 4] != 0 && there(same[7 * i + 5])) some++; int w = some * 4 > n ? 2 * n : n, m = w - 1; int[] s = new int[7 * w]; long[] k = new long[w]; many = some;
    for (int i = 0; i < n; i++) if (same[7 * i + 4] != 0 && there(same[7 * i + 5])) { int q = same[7 * i + 6] & m; while (s[7 * q + 4] != 0) q = q + 1 & m; System.arraycopy(same, 7 * i, s, 7 * q, 7); k[q] = numbersOf[i]; } same = s; numbersOf = k;
  }
  /**
   * There is no more room at this place, and nothing of it is a question: TLC does what comes here.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `too_large` and `Q_LARGE`, from src/code.blood.
   */
  static final Ask LARGE = new Ask("too many operations", true); private final int room;
  /** One more expression. When there is no room for another instruction, nothing that comes can have a result: TLC does it, whatever it is, and nobody has to look at it. An attempt that is given up can make room again. */
  void look() { if (size > room && effort.gives) throw LARGE; effort.look(); }
  /** Whoever goes from one member of a set to the next one asks here. If nothing can be written for it any more, that ends here for all of them: else each one would only be found to be too much at its first expression. */
  /** Whoever goes through the parts of two values together, and writes nothing. */ void step() { effort.step(); }
  void member() { if (size > room && effort.gives || effort.spent(effort.stop)) look(); else effort.step(); }
  /** What an instruction counts: most become one or two of the processor, a FIELD so many. */ private static final int LONG_ONE = 16;
  void add(Ins i) { if ((size += i.op == EMIT ? 10 + i.state.length : i.op == FIELD ? LONG_ONE : 1) > limit) { if (limit < room || !effort.gives) throw new TooLong(); if (plain(i)) throw LARGE; } if (!plain(i)) { effects++; if (flat) throw new Branch(); } cur.add(i); }
  /**
   * Whether it can also be done where nobody needs its result, so that no branch is necessary around it. The first two cells of a value are always there. Any other one only behind the test that says so: what stands there instead would be taken
   * for a value, or for a place in memory. And a division only where TLC divides, too: it takes longer than a branch, and by 0 it would end the program.
   */
  private static boolean plain(Ins i) { return i.op < READ && i.op != DIV && i.op != REM || i.op == READ && i.k < 2; }
  /** A next state. It has its number from here, and whoever wants to know something about it finds that by this number. So it does not matter which of them are left out later, as those behind an ASK: nobody counts them once more. */
  Ins emit(V[] state, int key) { Ins i = new Ins(EMIT, 0, 0, 0, 0, emits++); i.state = state; i.key = key; return i; }
  int emits;
  /** How many instructions were written that do more than to compute a register: those that branch, ask, or have a result. */
  int effects;
  /** The list that is being written, by number. What was computed in a list is there for all that is written into it later, and into those inside of it. */
  int list; private int lists; private boolean[] open = new boolean[256];
  { open[0] = true; }
  /** Whether what was computed in that list can be used now. */
  boolean there(int list) { while (into[list] != 0) list = into[list] - 1; return open[list]; }
  /** Lists that became a part of another one. */
  private int[] into = new int[256];
  private int next() { if (++lists >= into.length) { into = Arrays.copyOf(into, lists * 2); open = Arrays.copyOf(open, lists * 2); } return lists; }
  private int enter(Text l) { int old = list; if (deep == outer.length) outer = Arrays.copyOf(outer, deep * 2); outer[deep++] = branch; cur = l; branch = list = next(); open[list] = true; return old; }
  private void leave(Text l, int old) { open[list] = false; cur = l; list = old; branch = outer[--deep]; }
  /** The innermost list that is only run sometimes. */
  int branch; /** Those around it. */ private int[] outer = new int[64]; private int deep;
  static final class TooLong extends RuntimeException { /** Whether too many expressions were looked at, and not too many instructions written. */ final boolean looks; TooLong() { this(false); } TooLong(boolean l) { super("too long", null, false, false); looks = l; } }

  /** Each number is written once, in front of everything else, see `verify`. It is no work for a machine, so it does not count. */
  int constant(long k) { int o = numbers.get(k); if (o >= 0) return o; int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); consts.put(r, k); span(r, k, k); numbers.put(k, r); return r; }
  /** Numbers that stand in the registers behind the inputs. */
  void fix(List<Long> l) { regs = inputs; for (long k : l) { int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); consts.put(r, k); span(r, k, k); if (numbers.get(k) < 0) numbers.put(k, r); } if (APART) regs += number * 337 % 4096; }
  private final Constants numbers = new Constants(); private final Text first = new Text();
  /** A number that nobody uses as long as the code is written. */
  int later(long k) { int r = regs++; first.add(new Ins(CONST, r, 0, 0, 0, k)); return r; }
  Long known(int r) { return consts.get(r); }
  /** An input that always has this number. Whoever needs the number itself still writes it: what stands there has a register or none at all, and an input has a word of the state, so code that took it from there would be longer and slower. */
  void known(int r, long k) { if (r < 1 || r >= inputs) throw new IllegalStateException("not an input"); consts.put(r, k); span(r, k, k); }
  boolean is(int r, long k) { return consts.containsKey(r) && consts.v[r] == k; }
  int op(int op, int a, int b) {
    effort.step();
    boolean x = consts.containsKey(a), y = consts.containsKey(b);
    if (x && y) return constant(work(op, consts.v[a], consts.v[b]));
    if (op == AND) { if (is(a, 0)) return a; if (is(b, 0)) return b; if (is(a, -1)) return b; if (is(b, -1)) return a; }
    if (op == OR) { if (is(a, 0)) return b; if (is(b, 0)) return a; }
    if (op == ADD && is(b, 0) || op == SUB && is(b, 0) || op == XOR && is(b, 0)) return a;
    if (op == MUL) { if (is(a, 1)) return b; if (is(b, 1)) return a; if (is(a, 0)) return a; if (is(b, 0)) return b; }
    if (op == EQ && a == b) return constant(1); if (op == LT && a == b) return constant(0); if ((op == AND || op == OR) && a == b) return a;
    if ((op == ADD || op == OR || op == XOR) && is(a, 0)) return b; if ((op == SHL || op == SHR) && is(b, 0)) return a;
    if (a > b && (op == ADD || op == MUL || op == AND || op == OR || op == XOR || op == EQ)) { int z = a; a = b; b = z; boolean w = x; x = y; y = w; }
    if (x || y) {
      int v = x ? b : a; long k = consts.v[x ? a : b], m = may(v);
      if (op == AND && (m & ~k) == 0) return v;
      if (op == EQ && (k & ~m) != 0) return constant(0);
      if (op == EQ && m == 1) return k == 1 ? v : not(v);
      if (op == XOR && k == 1 && not0(v) > 0) return not0(v) - 1;
    }
    long can = may(op, a, b, y ? known(b) : null); if (can == 0) return constant(0);
    long[] s = span(a), t = span(b);
    if (s != null && t != null) {
      if (op == EQ && (s[1] < t[0] || t[1] < s[0])) return constant(0);
      if (op == LT) { if (s[1] < t[0]) return constant(1); if (s[0] >= t[1]) return constant(0); }
    }
    long[] z = span(op, s, t, y && (op == SHL || op == SHR || op == DIV || op == REM) ? known(b) : null); if (z != null && z[0] == z[1]) return constant(z[0]);
    int r = put(op, a, b, 0, 0); if (z != null) span(r, z); may(r, can);
    if (op == XOR && (x || y) && consts.v[x ? a : b] == 1 && may(x ? b : a) == 1) { if (r >= nots.length) nots = Arrays.copyOf(nots, Math.max(r + 1, nots.length * 2)); nots[r] = (x ? b : a) + 1; } return r;
  }
  /** The least and the largest value that a register can have, where that is known. */
  private long[][] spans = new long[256][];
  long[] span(int r) { return r < spans.length ? spans[r] : null; }
  void span(int r, long low, long high) { span(r, new long[] {low, high}); }
  /** The code goes on behind the place where this register is written only if it is a number of 32 bits. */
  void tested(int r) { long[] s = span(r); span(r, s == null ? Integer.MIN_VALUE : Math.max(s[0], Integer.MIN_VALUE), s == null ? Integer.MAX_VALUE : Math.min(s[1], Integer.MAX_VALUE)); tested.set(r); } private final BitSet tested = new BitSet();
  private void span(int r, long[] s) { if (consts.containsKey(r) && s[0] != s[1]) return; if (r >= spans.length) spans = Arrays.copyOf(spans, Math.max(r + 1, spans.length * 2)); spans[r] = s; }
  /** The bits of a register that can be 1. In the array they stand the other way round, so that 0 says nothing. */
  private long[] mays = new long[256];
  long may(int r) { Long k = known(r); if (k != null) return k; long m = r < mays.length ? ~mays[r] : -1; long[] s = span(r); return s != null && s[0] >= 0 ? m & ones(s[1]) : m; }
  private void may(int r, long m) { if (m == -1) return; if (r >= mays.length) mays = Arrays.copyOf(mays, Math.max(r + 1, mays.length * 2)); mays[r] = ~m; }
  /** The same for the result of an operation; `k`: its second operand if that is known. */
  private long may(int op, int a, int b, Long k) {
    switch (op) {
      case EQ: case LT: return 1;
      case COUNT: return 127;
      case AND: return may(a) & may(b);
      case OR: case XOR: return may(a) | may(b);
      case SHL: return k != null && k >= 0 && k < 64 ? may(a) << k : -1;
      case SHR: return k != null && k >= 0 && k < 64 ? may(a) >>> k : -1;
      default: return -1;
    }
  }
  /** For the opposite of something that is 0 or 1: what it is the opposite of, + 1. */
  private int[] nots = new int[256];
  private int not0(int r) { return r < nots.length ? nots[r] : 0; }
  /** A register that gets one value of two. */
  void either(int r, int a, int b) { may(r, may(a) | may(b));  long[] s = span(a), t = span(b); if (s != null && t != null) span(r, Math.min(s[0], t[0]), Math.max(s[1], t[1])); }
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
  int pick(int c, int a, int b) { if (a == b) return a; if (known(c) != null) return known(c) != 0 ? a : b; Long x = known(a), y = known(b); if (x != null && x.equals(y)) return a; if (not0(c) > 0) return pick(not0(c) - 1, b, a);
    if (may(c) == 1) { if (y != null && y == 0 && (may(a) & ~1) == 0) return op(AND, c, a); if (x != null && x == 1 && (may(b) & ~1) == 0) return op(OR, c, b); if (x != null && x == 0 && y != null && y == 1) return not(c); }
    int r = put(PICK, c, a, b, 0); either(r, a, b); return r; }
  void ask(Ask why) { asks.merge(String.valueOf(why.getMessage()), 1, Integer::sum); add(new Ins(ASK, 0, 0, 0, 0, reasons.size())); reasons.add(Deopt.ON ? Deopt.reason(String.valueOf(why.getMessage())) : String.valueOf(why.getMessage())); }
  /** The largest value that a register can have, where that is known. It has to hold wherever the register can be read, and not only behind some test: the same register can stand for something else in another place. */
  final Map<Integer, Integer> most = new HashMap<>();
  final List<String> reasons = new ArrayList<>();
  /** The number of the question that ended the last run. */
  static int asked;
  /** The same number in a register that nobody else gets. What a test in front of this place says about it is not true for the number itself, which can stand in other places, too. */
  int own(int r) { if (known(r) != null) return r; int n = regs++; add(new Ins(ADD, n, r, constant(0), 0, 0)); return n; }
  /** Goes on only if `c` is 1. */
  void need(int c, String why) { Long k = known(c); if (k != null) { if (k == 0) throw new Ask(why); return; } Text l = block(() -> { throw new Ask(why); }); branch(c, null, l); }
  /** Writes the code of `r` into a list of its own. */
  Text block(Runnable r) { effort.step(); Text old = cur, l = new Text(); int n = enter(l); try { r.run(); } catch (Ask e) { ask(e); } finally { leave(old, n); } return l; }
  /** Why the last attempt was given up; `LONG`: there was no room for it. */
  Ask why; static final Ask LONG = new Ask("code that gets too long");
  /** Places that ask in every case, although what stands there was to be remembered. */
  int hopeless;
  /** One more of them. */
  void lost() { hopeless++; firm(); }
  /** How many attempts are open now; for the innermost one that must not have such a place, its number, and how many there were before it. */
  private int tries, only = -1, before;
  /** Such a place that no attempt inside of that one can take back any more. */
  private void firm() { if (tries == only && hopeless > before) throw new Hopeless(); } private static final class Hopeless extends RuntimeException { Hopeless() { super("a place that always asks", null, false, false); } }
  static final Ask HOPELESS = new Ask("a member that has to be known");
  /** The same as `attempt` for something that is of no use if there is such a place in it. It ends right there: nobody looks at what stands behind it. */
  boolean hopeful(Runnable r) { int o = only, h = before; try { return attempt(() -> { only = tries; before = hopeless; r.run(); }); } catch (Hopeless e) { why = HOPELESS; return false; } finally { only = o; before = h; } }
  /** Writes the code of `r`, up to `most` instructions. If it asks or gets too long, nothing of it is left, and the answer is false. */
  boolean attempt(int most, Runnable r) { effort.step(); tries++; boolean good; try { good = attempt1(most, r); } finally { tries--; } if (good) firm(); return good; }
  private boolean attempt1(int most, Runnable r) {
    Text l = cur; Ins at = l.last; int had = size, did = effects, old = list, mine, end = limit, vague = hopeless, next = regs; boolean less = most < limit - size, good = false; if (less) limit = size + most; list = mine = next(); open[mine] = true;
    try { r.run(); good = true; into[mine] = old + 1; return true; }
    catch (Ask e) { why = e; return false; } catch (TooLong e) { if (!less || size > end || e.looks) throw e; why = LONG; return false; }
    finally { open[mine] = false; list = old; limit = end; cur = l; if (!good) { l.cut(at); wasted += size - had; size = had; effects = did; hopeless = vague; gone(next); } }
  }
  boolean attempt(Runnable r) { return attempt(Integer.MAX_VALUE, r); }
  /** What was known of registers that are gone takes no more memory; constants stay, and with them what is known of them. The numbers of the others are not used again: so `verify` finds a register that somebody has kept, because nothing writes it. */
  private void gone(int r) { for (int i = Math.min(regs, spans.length) - 1; i >= r; i--) if (!consts.containsKey(i)) spans[i] = null; if (!most.isEmpty()) most.keySet().removeIf(x -> x >= r); }
  /** Whether nothing may be written now that does more than to compute a register. */
  private boolean flat; boolean flat() { return flat; } private static final class Branch extends RuntimeException { Branch() { super("a branch", null, false, false); } }
  /**
   * Writes the code of `r` if it only computes registers. Else nothing of it is left, and the answer is false. The first branch, question or loop ends it: whatever is tried around that instead has one, too. To go on until the end would
   * take twice the work, and for something inside of others that are tried like this, twice as much for each of them.
   */
  boolean flat(Runnable r) { boolean o = flat; flat = true; try { return attempt(r); } catch (Branch e) { return false; } finally { flat = o; } }
  /** Writes the code of `r` as always, but what is worked out in it does not count as there afterwards. */
  void perhaps(Runnable r) { int old = list, mine = list = next(); open[mine] = true; try { r.run(); } finally { open[mine] = false; list = old; } }
  /** Instructions that were written and thrown away again. */
  int wasted;
  /** Goes on with a list that was written before. */
  void more(Text l, Runnable r) { Text old = cur; int n = enter(l); try { r.run(); } finally { leave(old, n); } }
  // ---------------------------------------------------------------- questions and loops

  /** Set by `Mach`: how many words the first array needs; which of them says where the code goes on, 0 if it asks nothing; and the first of three where it leaves a question that has no answer yet: its two values, and its number. */
  int slots, hold, ask;
  private static final List<long[]> tables = new ArrayList<>(); private static final Map<List<Long>, Integer> tabled = new HashMap<>();
  static long[] table(long k) { synchronized (tables) { return tables.get((int) k); } }
  /**
   * The number at a place of a table that never changes. The place is always inside. Small tables stand in one constant, and those with equal steps need none at all.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `by_table` in src/code.blood.
   */
  int table(long[] t, int p) {
    Long k = known(p); if (k != null) return constant(t[(int) (long) k]); long low = t[0], high = t[0]; boolean even = true; for (int i = 1; i < t.length; i++) { low = Math.min(low, t[i]); high = Math.max(high, t[i]); even &= t[i] - t[i - 1] == t[1] - t[0]; }
    if (low == high) return constant(low); int r; boolean near = low >= -FAR && high <= FAR;
    if (even && near) r = op(ADD, op(MUL, p, constant(t[1] - t[0])), constant(t[0])); else {
      int w = near ? 64 - Long.numberOfLeadingZeros(high - low) : 64;
      if (w * t.length <= 64) { long all = 0; for (int i = 0; i < t.length; i++) all |= t[i] - low << i * w; r = op(ADD, op(AND, op(SHR, constant(all), op(MUL, p, constant(w))), constant((1L << w) - 1)), constant(low)); }
      else { List<Long> l = new ArrayList<>(); for (long y : t) l.add(y); int n; synchronized (tables) { Integer o = tabled.get(l); if (o == null) { tabled.put(l, o = tables.size()); tables.add(t.clone()); } n = o; } r = put(AT, p, p, 0, n); }
    }
    if (known(r) == null) span(r, low, high); return r;
  }
  /** For the answer of each question for which TLC's evaluator works out something of the specification: the registers that it reads. */
  final Map<Integer, int[]> worked = new HashMap<>();
  /** Whether anything in it asks a question. */
  boolean looks;
  /** The answer to a question about two words. Asks where the answer is that TLC has to do it. */
  int look(Terms.Question q, int a, int b) {
    if (q.number == 0) throw new IllegalStateException("a question without a number");
    Long x = known(a), y = known(b);
    if (x != null && y != null && q != terms.pair) { long v = terms.ask(q.number, x, y); if (v == Terms.NO) throw new Ask(todo(q)); return constant(v); }
    looks = true; int r = put(LOOK, a, b, 0, q.number); if (!q.sure) need(not(op(EQ, r, constant(Terms.NO))), todo(q)); return r;
  }
  private static String todo(Terms.Question q) { String s = "something that TLC has to do"; return Deopt.ON ? Deopt.todo(s, q.number) : s; }
  /**
   * A cell of a value, see `Terms.cells`: number `k`, and `i` more. It has to be there: whoever reads a part of a value has looked at its kind and at how many there are before, and this must be written behind that. Else the code would read
   * something of another value, or nothing at all.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `row_at` and `fixed_word`, from src/seqs.blood.
   */
  int read(int word, int i, int k) {
    Long x = known(word), y = known(i); long at = k; if (y != null && y != 0) { at += y; i = constant(0); }
    if (x != null && y != null) return constant(terms.part(Terms.form(x), at)); if (at < 2 || at > Integer.MAX_VALUE) throw new IllegalStateException("not a part of a value"); return put(READ, word, i, 0, at);
  }
  /** The word of the field of a record, 0 if it has none with this name: no value has that word. As for a cell, whoever reads it has looked at the kind before. `name`: the class of the name. */
  int field(int word, int name) { Long x = known(word); return x != null ? constant(terms.field(Terms.form(x), name)) : put(FIELD, word, constant(0), 0, name & 0xffffffffL); }
  /** Registers with a member of a set: the set, and the number of the member in TLC's order. Registers with the domain of a function: the function. */
  final Map<Integer, int[]> members = new HashMap<>(); final Map<Integer, Integer> domains = new HashMap<>();
  /** What stands in the second cell: the type and the kind, and how many members or arguments there are. Values never change, so this is the same wherever it is read. */
  int top(int word) { Long x = known(word); return x != null ? constant(terms.cell(Terms.form(x), 1)) : put(READ, word, constant(0), 0, 1); }
  int kind(int word) { int r = op(AND, op(SHR, top(word), constant(32)), constant(15)); if (known(r) == null) span(r, 1, 15); return r; }
  int parts(int word) { int r = op(AND, top(word), constant(0xffffffffL)); if (known(r) == null) span(r, 0, Integer.MAX_VALUE); return r; }
  int type(int word) { return op(SHR, top(word), constant(36)); }
  /** Whether a word is that of a set; the same for a function. */
  int set(int word) { int k = kind(word); return and(op(LT, constant(Terms.RANGE - 1), k), op(LT, k, constant(Terms.SET + 1))); }
  int function(int word) { int k = kind(word); return and(op(LT, constant(Terms.TUPLE - 1), k), op(LT, k, constant(Terms.FUNCTION + 1))); }
  /** The first of the registers with the results of a function. Asks where the function does. */
  int call(Function f, int[] in) {
    for (Ins i : calls) if (i.f == f && Arrays.equals(i.in, in) && there(i.b)) return i.a;
    if (f.code != null && !functions.contains(f)) { if (size + f.code.size > limit) { if (limit < room || !effort.gives) throw new TooLong(); throw new Ask("a function for which there is no room"); } functions.add(f); size += f.code.size; }
    int ok = regs++, first = regs; regs += f.results; Ins i = new Ins(CALL, ok, first, list, 0, 0); i.in = in; i.f = f; add(i); span(ok, 0, 1); calls.add(i);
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
  void loop(int count, java.util.function.IntConsumer body) { loop(count, 0, body); }
  /** `stop`: a cell in which 0 stands before the loop, or 0. See `LOOP`. */
  void loop(int count, int stop, java.util.function.IntConsumer body) {
    if (is(count, 0)) return;
    int i = regs++; long[] s = span(count); span(i, 0, s != null && s[1] > 0 ? s[1] - 1 : Integer.MAX_VALUE);
    Text l = block(() -> body.accept(i)); if (l.isEmpty()) return;
    Ins x = new Ins(LOOP, i, count, stop, 0, 0); x.yes = l; add(x);
  }
  /** Something that changes: `set` writes it, `get` gives its present value a register of its own, which stays as it is. */
  int cell(int first) { int r = regs++; add(new Ins(MOVE, 0, first, 0, 0, r)); return r; }
  int get(int cell) { int r = regs++; add(new Ins(MOVE, 0, cell, 0, 0, r)); return r; }
  void set(int cell, int v) { add(new Ins(MOVE, 0, v, 0, 0, cell)); }

  /**
   * Where the condition is known, nobody may come here with it: only the way that is taken may be written. On the other one the code would work out things that are not there, such as the ends of an interval from a list, and what is known is worked out
   * at once, while the code is made.
   */
  void branch(int c, Text yes, Text no) { if (known(c) != null) throw new IllegalStateException("a branch on something that is known"); Ins i = new Ins(IF, 0, c, 0, 0, 0); i.yes = yes; i.no = no; add(i); }
  void when(int c, Runnable r) { Long k = known(c); if (k != null) { if (k != 0) r.run(); return; } Text l = block(r); if (!l.isEmpty()) branch(c, l, null); }
  /** Makes sure that on every way each register is written before something reads it. */
  void verify(int inputs) { close(); verify(all, new Written(inputs, regs)); keeps(all, inputs); verified = true; }
  /** Nothing more is written. All that {@link Whole} puts together is looked at there, so what goes into it needs no look of its own. What runs by itself does, see `once`. */
  void close() { all.front(first); first.cut(null); }
  private boolean verified; void once() { if (!verified) verify(inputs); }
  /** Makes sure that no instruction writes into the registers of the state. So these are filled once for all the code that runs on a state. */
  private static void keeps(Text l, int inputs) {
    for (Ins i = l.first; i != null; i = i.next) switch (i.op) {
      case ASK: case EMIT: case RESULT: case RETURN: break;
      case TRY: case LOOP: if (i.to < inputs) throw new IllegalStateException("a register of the state is written"); keeps(i.yes, inputs); break;
      case IF: if (i.yes != null) keeps(i.yes, inputs); if (i.no != null) keeps(i.no, inputs); break;
      default: if ((i.op == MOVE ? i.k : i.to) < inputs) throw new IllegalStateException("a register of the state is written");
    }
  }
  /** The registers that are written for certain, and in which order: what a branch adds can be taken back. */
  private static final class Written {
    private final boolean[] b; private int[] log = new int[256]; int n; private final int[] mark; private int marks;
    Written(int inputs, int regs) { b = new boolean[regs]; Arrays.fill(b, 0, inputs, true); mark = new int[regs]; }
    void set(int r) { if (b[r]) return; b[r] = true; if (n == log.length) log = Arrays.copyOf(log, n * 2); log[n++] = r; }
    void read(int r) { if (!b[r]) throw new IllegalStateException("register " + r + " is read before it is written"); }
    /** Takes back all since there were `had`, and gives them. */
    int[] back(int had) { int[] l = Arrays.copyOfRange(log, had, n); while (n > had) b[log[--n]] = false; return l; }
    /** Both lists were written on their own ways: only what is in both is there afterwards. */
    void both(int[] x, int[] y) { marks++; for (int r : x) mark[r] = marks; for (int r : y) if (mark[r] == marks) set(r); }
  }
  /** False if nothing comes after this list. */
  private static boolean verify(Text l, Written b) {
    for (Ins i = l.first; i != null; i = i.next) switch (i.op) {
      case CONST: b.set(i.to); break;
      case ASK: return false;
      case EMIT: for (int r : i.words()) b.read(r); if (i.member > 0) b.read(i.member); break;
      case RESULT: b.read(i.a); break;
      case RETURN: for (int r : i.in) b.read(r); break;
      case CALL: for (int r : i.in) b.read(r); b.set(i.to); for (int k = 0; k < i.f.results; k++) b.set(i.a + k); break;
      case TRY: { if (i.member > 0) b.read(i.member); int had = b.n; verify(i.yes, b); b.back(had); break; } // it may have ended anywhere
      case LOOP: { b.read(i.a); if (i.b > 0) b.read(i.b); int had = b.n; b.set(i.to); verify(i.yes, b); b.back(had); break; } // it may not run at all
      case MOVE: b.read(i.a); b.set((int) i.k); break;
      case IF: {
        b.read(i.a); int had = b.n;
        boolean p = i.yes == null || verify(i.yes, b); int[] x = b.back(had); boolean q = i.no == null || verify(i.no, b);
        if (!p && !q) return false; if (!p) break; int[] y = b.back(had); if (q) b.both(x, y); else for (int r : x) b.set(r); break;
      }
      case PICK: b.read(i.a); b.read(i.b); b.read(i.c); b.set(i.to); break;
      default: b.read(i.a); b.read(i.b); b.set(i.to);
    }
    return true;
  }
  /** Whether TLC has to do it, whatever the state is; and whether that can happen, also because there is no room for an answer. */
  static boolean always(Text l) { for (Ins i = l.first; i != null; i = i.next) if (i.op == ASK || i.op == IF && i.yes != null && i.no != null && always(i.yes) && always(i.no)) return true; return false; }
  static boolean asks(Text l) { return asks(l.first); }
  /** The same from an instruction on. */
  static boolean asks(Ins from) { for (Ins i = from; i != null; i = i.next) if (i.op == ASK || i.op == LOOK || i.op == CALL || i.op == LOOP && asks(i.yes) || i.op == IF && (i.yes != null && asks(i.yes) || i.no != null && asks(i.no))) return true; return false; }
  /** Places that are left to TLC because there was no more room. */
  int large() { return large(all); }
  private int large(Text l) { int n = 0; if (l != null) for (Ins i = l.first; i != null; i = i.next) n += i.op != ASK ? large(i.yes) + large(i.no) : reasons.get((int) i.k).startsWith(LARGE.getMessage()) ? 1 : 0; return n; }
  static boolean simple(Text l) { for (Ins i = l.first; i != null; i = i.next) if (!plain(i)) return false; return true; }
  String reason(Text l) { return reasons.get((int) l.last.k); }
  static boolean ends(Text l) { return l.last != null && l.last.op == ASK; }

  /** The reference for all machines: does what the code says. Answers false if it asks. Questions get their answers at once. */
  static boolean run(Code c, long[] r, List<V[]> out, List<long[]> regs, Terms terms) {
    c.once(); Text l = c.all; if (terms == null) return go(c, l, r, out, regs, null, 1);
    long[] first = r.clone(); int n = out == null ? 0 : out.size();
    for (int k = 0; ; k++) try { return go(c, l, r, out, regs, terms, 1); } catch (Again e) {
      if (k > 2) throw new Terms.Full();
      System.arraycopy(first, 0, r, 0, r.length); while (out != null && out.size() > n) { out.remove(out.size() - 1); regs.remove(regs.size() - 1); }
    }
  }
  /** All answers were dropped, and with them the numbers for pairs: the code runs again from its start. */
  private static final class Again extends RuntimeException { Again() { super("again", null, false, false); } }
  /**
   * For tests: what is known about a register is true wherever something is written into it, also where nobody uses it. A register that is found again stands for the same number at another place, where nobody may have made the test that a
   * fact comes from. An answer that is missing says nothing: the code asks behind it.
   */
  private void holds(int r, long x) {
    if (x == Terms.NO || tested.get(r) && x != (int) x) return; Long k = known(r); long[] s = span(r); Integer m = most.get(r);
    if (k != null && k != x || s != null && (x < s[0] || x > s[1]) || m != null && x > m || (x & ~may(r)) != 0) throw new IllegalStateException("register " + r + " is " + x + ", but the code knows " + (k != null ? "that it is " + k : s != null && (x < s[0] || x > s[1]) ? s[0] + " to " + s[1] : m != null && x > m ? "at most " + m : "only the bits " + Long.toHexString(may(r))));
  }
  /** For tests: runs the code once more, only to look at what is known about its registers. */
  void facts(long[] r, Terms terms) { run(this, Arrays.copyOf(r, Math.max(r.length, regs)), null, null, terms); }
  /** For tests: what `run` writes here has only the registers of each next state, and these are numbered from 0 on in its description. A state can have tens of thousands of next states, and the code as many registers. */
  static final class Small extends ArrayList<long[]> {
    /** The same next states with the registers of the code. */ final List<V[]> states = new ArrayList<>();
    void add(V[] s, long[] w) { states.add(s); super.add(w); }
    @Override public boolean add(long[] w) { states.add(null); return super.add(w); }
    @Override public long[] remove(int i) { states.remove(i); return super.remove(i); }
  }

  private static boolean go(Code c, Text l, long[] r, List<V[]> out, List<long[]> regs, Terms terms, int deep) {
    for (Ins i = l.first; i != null; i = i.next) switch (i.op) {
      case CALL: { Function f = i.f; r[i.to] = 0; if (deep >= Function.DEEP) break; long[] q = new long[f.code.regs]; for (int k = 0; k < f.args; k++) q[Function.HEAD + k] = r[i.in[k]]; if (Run.MACHINE == 2) for (int k = 0; k < f.args; k++) f.code.holds(Function.HEAD + k, q[Function.HEAD + k]); if (!go(f.code, f.code.all, q, null, null, terms, deep + 1)) break; r[i.to] = 1; System.arraycopy(q, Function.HEAD + f.args, r, i.a, f.results); if (Run.MACHINE == 2) for (int k = 0; k < f.results; k++) c.holds(i.a + k, r[i.a + k]); break; }
      case RETURN: for (int k = 0; k < i.in.length; k++) r[i.a + k] = r[i.in[k]]; break;
      case LOOK: { int d = terms.dropped; r[i.to] = terms.ask(i.k, r[i.a], r[i.b]); if (terms.dropped != d) throw new Again(); if (Run.MACHINE == 2) c.holds(i.to, r[i.to]); break; }
      case LOOP: for (long k = 0, n = r[i.a]; k < n; k++) { r[i.to] = k; if (Run.MACHINE == 2) c.holds(i.to, k); if (!go(c, i.yes, r, out, regs, terms, deep)) return false; if (i.b > 0 && r[i.b] != 0) break; } break;
      case CONST: r[i.to] = i.k; break;
      case AT: r[i.to] = table(i.k)[(int) r[i.a]]; if (Run.MACHINE == 2) c.holds(i.to, r[i.to]); break;
      case READ: r[i.to] = terms.cell(Terms.form(r[i.a]), (int) (r[i.b] + i.k)); if (Run.MACHINE == 2) c.holds(i.to, r[i.to]); break;
      case FIELD: r[i.to] = terms.field(Terms.form(r[i.a]), (int) i.k); if (Run.MACHINE == 2) c.holds(i.to, r[i.to]); break;
      case PICK: r[i.to] = r[i.a] != 0 ? r[i.b] : r[i.c]; if (Run.MACHINE == 2) c.holds(i.to, r[i.to]); break;
      case MOVE: r[(int) i.k] = r[i.a]; if (Run.MACHINE == 2) c.holds((int) i.k, r[i.a]); break;
      case IF: { Text n = r[i.a] != 0 ? i.yes : i.no; if (n != null && !go(c, n, r, out, regs, terms, deep)) return false; break; }
      case ASK: asked = (int) i.k; return false;
      case EMIT: if (out != null) if (regs instanceof Small) { if (i.small == null) i.small = V2.renumber(i.state, new int[] {0}); int[] w = V2.registers(i.state); long[] x = new long[w.length]; for (int k = 0; k < x.length; k++) x[k] = r[w[k]]; out.add(i.small); ((Small) regs).add(i.state, x); } else { out.add(i.state); regs.add(r.clone()); } break;
      case RESULT: r[0] = r[i.a]; break;
      case TRY: { int n = out == null ? 0 : out.size(); if (!go(c, i.yes, r, out, regs, terms, deep) && out != null) { while (out.size() > n) { out.remove(out.size() - 1); regs.remove(regs.size() - 1); } out.add(null); regs.add(new long[] {i.member > 0 ? i.k + i.each * r[i.member] : i.k, asked}); } break; }
      default: r[i.to] = work(i.op, r[i.a], r[i.b]); if (Run.MACHINE == 2) c.holds(i.to, r[i.to]);
    }
    return true;
  }
}
