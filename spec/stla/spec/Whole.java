package stla.spec;

import java.util.*;

/**
 * One piece of code for a whole state: the code of all actions one after the other, on a row instead of the words of the state, and with a row
 * and its hash for each next state. It is made from the code of the actions, which stays as it is. A word of the state is taken out of the row
 * where it is used first. Tests get the same treatment: their inputs are the row of the state and that of the next one.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: one piece of code makes all next states of a state, each with its row and its hash.
 */
final class Whole {
  /** Reasons that the code of the actions does not have. */
  static final int NARROW = 0, NO_PLACE = 1;
  static final int OWN = 2;
  private final Pack pack; private final int inputs, rows; private final Code to;
  /** For the registers of the code that is copied: their number in the new one, 0 if there is none yet. */
  private int[] map;
  /** Behind the words of the states there may be some that are taken as they are. */
  private final int more;
  private Whole(Pack p, int rows, int limit) { this(p, rows, 0, limit); }
  private Whole(Pack p, int rows, int more, int limit) { pack = p; this.rows = rows; this.more = more; inputs = p.bits.length * rows; to = new Code(p.total * rows + more + 1, limit); to.reasons.add("a value that is too large for its place"); to.reasons.add("a value that has no place in the row"); }

  /** For each EMIT the action that it belongs to. */
  final List<Integer> actions = new ArrayList<>(); private int action;
  /** And the words of the state, from 0 on, that are not certain to be as they were. */
  private final List<BitSet> changed = new ArrayList<>();
  /**
   * The code for all next states. Each EMIT has the words of the row, and behind them the hash. An action that asks leaves a mark with its number
   * among the next states of the others.
   */
  static Code next(Code[] codes, Shape[] shapes, Pack pack, Kept kept, List<Integer> actions) { return next(codes, shapes, pack, kept, actions, new ArrayList<>()); }
  static Code next(Code[] codes, Shape[] shapes, Pack pack, Kept kept, List<Integer> actions, List<BitSet> changed) {
    int size = 0; for (Code c : codes) size += c.size;
    Whole w = new Whole(pack, 1, Engine.MOST); w.shapes = shapes; w.kept = kept; 
    // Words that several actions need for certain are taken out once, before all of them.
    int[] n = new int[w.inputs + 1]; for (Code c : codes) { java.util.Set<Integer> r = new HashSet<>(); uses(c.all, r); for (int i : r) if (i > 0 && i <= w.inputs) n[i]++; }
    for (int i = 1; i < n.length; i++) if (n[i] > 1) w.word(i - 1);
    for (int i = 0; i < codes.length; i++) {
      Code c = codes[i]; w.map = new int[c.regs]; w.base = w.to.reasons.size(); w.to.reasons.addAll(c.reasons); w.action = i;
      Code.Ins t = new Code.Ins(Code.TRY, w.to.regs++, 0, 0, 0, i); t.yes = w.block(c.all); w.to.add(t);
    }
    Code r = w.done(); actions.addAll(w.actions); changed.addAll(w.changed); return r;
  }
  /** The registers that the code reads whatever happens. */
  private static void uses(List<Code.Ins> l, java.util.Set<Integer> r) { for (Code.Ins i : l) switch (i.op) { case Code.CONST: case Code.ASK: case Code.EMIT: case Code.TRY: break; case Code.LOOP: case Code.IF: case Code.MOVE: case Code.RESULT: r.add(i.a); break; case Code.CALL: for (int k : i.in) r.add(k); break; case Code.PICK: r.add(i.c); default: r.add(i.a); r.add(i.b); } }
  /** A test that has the words of one state or of two in its registers. */
  static Code test(Code c, Pack pack, int rows) { return test(c, pack, rows, 0); }
  static Code test(Code c, Pack pack, int rows, int more) {
    Whole w = new Whole(pack, rows, more, Engine.MOST); w.map = new int[c.regs]; w.base = w.to.reasons.size(); w.to.reasons.addAll(c.reasons);
    w.copy(c.all); return w.done();
  }
  private Code done() { to.all.addAll(0, first); to.size += first.size(); Clean.drop(to); to.verify(to.inputs); return to; }

  private Shape[] shapes; private Kept kept; private int base;
  /** Where the words of the state stand that were taken out so far, in this block or around it; and what was computed. What a block adds goes
   *  away with it. */
  private final Map<Integer, Integer> places = new HashMap<>(); private final Map<Long, Map<Long, Integer>> made = new HashMap<>(); private List<Runnable> undo = new ArrayList<>();
  /** Each number has one register, written at the very start. */
  private final Map<Long, Integer> numbers = new HashMap<>(); private final List<Code.Ins> first = new ArrayList<>();

  /** The register with word `i` (from 0) of the states, taken out of the row if it does not stand anywhere yet. */
  private int word(int i) {
    Integer r = places.get(i); if (r != null) return r;
    int k = i % pack.bits.length, row = 1 + i / pack.bits.length * pack.total, in = row + pack.word[k], x = in, b = pack.bits[k];
    if (pack.shift[k] > 0) x = op(Code.SHR, x, constant(pack.shift[k]));
    if (b + pack.shift[k] < 64) x = op(Code.AND, x, constant((1L << b) - 1));
    if (pack.low[k] != 0) x = op(Code.ADD, x, constant(pack.low[k]));
    if (pack.any(k)) { int f = row + pack.body + pack.form[k] / 2; f = (pack.form[k] & 1) == 0 ? op(Code.SHL, f, constant(32)) : op(Code.SHL, op(Code.SHR, f, constant(32)), constant(32)); x = op(Code.OR, f, x); }
    places.put(i, x); undo.add(() -> places.remove(i)); return x;
  }
  private int constant(long k) { Integer r = numbers.get(k); if (r != null) return r; int n = to.regs++; to.consts.put(n, k); first.add(new Code.Ins(Code.CONST, n, 0, 0, 0, k)); numbers.put(k, n); return n; }
  /** The value of an operation, computed only once in a block and those in it. */
  private int op(int op, int a, int b) {
    Long x = to.known(a), y = to.known(b);
    if (x != null && y != null) return constant(Code.work(op, x, y));
    if (op == Code.AND) { if (to.is(a, 0) || to.is(b, -1)) return a; if (to.is(b, 0) || to.is(a, -1)) return b; if (a == b) return a; }
    if (op == Code.OR) { if (to.is(a, 0) || a == b) return b; if (to.is(b, 0)) return a; }
    if ((op == Code.ADD || op == Code.SUB || op == Code.XOR || op == Code.SHL || op == Code.SHR) && to.is(b, 0)) return a;
    if ((op == Code.ADD || op == Code.XOR) && to.is(a, 0)) return b;
    if (op == Code.EQ && a == b) return constant(1);
    if (op == Code.LT && a == b) return constant(0);
    long s = top(a), t = top(b);
    if (op == Code.EQ && (x != null && t >= 0 && (x < 0 || x > t) || y != null && s >= 0 && (y < 0 || y > s))) return constant(0);
    if (op == Code.LT && t >= 0 && x != null && x >= t) return constant(0);
    if (op == Code.LT && s >= 0 && y != null && y > s) return constant(1);
    if (op == Code.SHR && s >= 0 && y != null && y > 0 && y < 64 && s >>> y == 0) return constant(0);
    if (op == Code.AND && (y != null && s >= 0 && (s | y) == y && y == all(y) || x != null && t >= 0 && (t | x) == x && x == all(x))) return y != null ? a : b;
    if (op == Code.SUB && y != null) return op(Code.ADD, a, constant(-y));
    if (op == Code.ADD && y != null && adds.containsKey(a)) { long[] d = adds.get(a); return op(Code.ADD, (int) d[0], constant(d[1] + y)); }
    if (a > b && (op == Code.ADD || op == Code.MUL || op == Code.AND || op == Code.OR || op == Code.XOR || op == Code.EQ)) return same(op, (long) b << 32 | a, b, a, 0);
    return same(op, (long) a << 32 | b, a, b, 0);
  }
  private int pick(int c, int a, int b) { if (a == b || to.is(c, 1)) return a; if (to.is(c, 0)) return b; Long x = to.known(a), y = to.known(b); if (x != null && x.equals(y)) return a; if (x != null && y != null && x == 1 && y == 0) return c; return same(Code.PICK + ((long) c << 8), (long) a << 32 | b, c, a, b); }
  private int not(int a) { return op(Code.XOR, a, constant(1)); }
  private int same(long kind, long args, int a, int b, int c) {
    Map<Long, Integer> m = made.computeIfAbsent(kind, k -> new HashMap<>()); Integer r = m.get(args); if (r != null) return r;
    int o = (int) (kind & 255), n = to.regs++; to.add(new Code.Ins(o, n, a, b, c, o == Code.LOOK ? kind >>> 8 : 0)); m.put(args, n); undo.add(() -> m.remove(args)); long t = most(o, a, b, c); if (t >= 0) tops.put(n, t);
    if (o == Code.ADD) { Long x = to.known(a), y = to.known(b); if (y != null) adds.put(n, new long[] {a, y}); else if (x != null) adds.put(n, new long[] {b, x}); }
    return n;
  }
  /** For sums with a number: the other part, and the number. */
  private final Map<Integer, long[]> adds = new HashMap<>();
  /** The largest value that a register can have, if it is never below 0; -1 if nobody knows. */
  private final Map<Integer, Long> tops = new HashMap<>();
  private long top(int r) { Long k = to.known(r); if (k != null) return k < 0 ? -1 : k; k = tops.get(r); return k == null ? -1 : k; }
  /** The next number that has only ones. */
  private static long all(long x) { return x == 0 ? 0 : -1L >>> Long.numberOfLeadingZeros(x); }
  private long most(int op, int a, int b, int c) {
    long x = top(a), y = top(b);
    switch (op) {
      case Code.EQ: case Code.LT: return 1;
      case Code.COUNT: return 64;
      case Code.AND: return x < 0 ? y : y < 0 ? x : Math.min(x, y);
      case Code.OR: case Code.XOR: return x < 0 || y < 0 ? -1 : all(x | y);
      case Code.ADD: return x < 0 || y < 0 || x + y < 0 ? -1 : x + y;
      case Code.SHR: { Long k = to.known(b); return k == null || k <= 0 || k > 63 ? -1 : x < 0 ? -1L >>> k : x >>> k; }
      case Code.SHL: { Long k = to.known(b); return k == null || k < 0 || k > 62 || x < 0 || x > Long.MAX_VALUE >> k ? -1 : x << k; }
      case Code.PICK: { long v = top(c); return y < 0 || v < 0 ? -1 : Math.max(y, v); }
      default: return -1;
    }
  }
  private int reg(int r) { if (r <= inputs) { if (r == 0) throw new IllegalStateException("register 0"); return word(r - 1); } if (r <= inputs + more) return pack.total * rows + r - inputs; int n = map[r]; if (n == 0) throw new IllegalStateException("a register that nothing has written"); return n; }

  private void copy(List<Code.Ins> l) {
    for (Code.Ins i : l) switch (i.op) {
      case Code.CONST: map[i.to] = constant(i.k); break;
      case Code.PICK: map[i.to] = pick(reg(i.a), reg(i.b), reg(i.c)); break;
      case Code.MOVE: { int a = reg(i.a), k = (int) i.k; if (map[k] == 0) map[k] = to.regs++; to.add(new Code.Ins(Code.MOVE, 0, a, 0, 0, map[k])); break; }
      case Code.ASK: to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, base + i.k)); break;
      case Code.RESULT: to.add(new Code.Ins(Code.RESULT, 0, reg(i.a), 0, 0, 0)); break;
      case Code.EMIT: emit(i); break;
      case Code.IF: {
        Code.Ins n = new Code.Ins(Code.IF, 0, reg(i.a), 0, 0, 0);
        // A register that both branches write by MOVE has to have its number before.
        moves(i.yes); moves(i.no);
        n.yes = block(i.yes); n.no = i.no == null ? null : block(i.no); if (n.yes == null) n.yes = new ArrayList<>();
        to.add(n); break;
      }
      case Code.COUNT: map[i.to] = op(Code.COUNT, reg(i.a), reg(i.a)); break;
      case Code.CALL: { Code.Ins n = new Code.Ins(Code.CALL, to.regs++, to.regs, 0, 0, 0); to.regs += i.f.results; n.f = i.f; n.in = new int[i.in.length]; for (int k = 0; k < n.in.length; k++) n.in[k] = reg(i.in[k]); map[i.to] = n.to; for (int k = 0; k < i.f.results; k++) map[i.a + k] = n.a + k; to.add(n); break; }
      case Code.LOOK: map[i.to] = same(Code.LOOK + (i.k << 8), (long) reg(i.a) << 32 | reg(i.b), reg(i.a), reg(i.b), 0); break;
      case Code.LOOP: {
        // What is written in the loop and was there before it: nothing that was worked out from it may be used again. These are only copied, see `Code.get`.
        moves(i.yes); int a = reg(i.a); map[i.to] = to.regs++; Code.Ins n = new Code.Ins(Code.LOOP, map[i.to], a, 0, 0, 0); n.yes = block(i.yes); if (!n.yes.isEmpty()) to.add(n); break;
      }
      default: map[i.to] = op(i.op, reg(i.a), reg(i.b));
    }
  }
  private void moves(List<Code.Ins> l) { if (l != null) for (Code.Ins i : l) { if (i.op == Code.MOVE && map[(int) i.k] == 0) map[(int) i.k] = to.regs++; if (i.op == Code.IF) { moves(i.yes); moves(i.no); } if (i.op == Code.LOOP) moves(i.yes); } }
  private List<Code.Ins> block(List<Code.Ins> l) {
    if (l == null) return null;
    List<Code.Ins> old = to.cur, r = new ArrayList<>(); List<Runnable> u = undo; undo = new ArrayList<>(); to.cur = r;
    try { copy(l); } finally { to.cur = old; for (Runnable x : undo) x.run(); undo = u; }
    return r;
  }

  /** Writes a next state as a row. */
  private void emit(Code.Ins e) {
    // A set with places in several words that has to go into another list, inside of a tuple or a record, has no steps: then TLC does the action, too.
    Fit f = Fit.of(e.state, shapes, kept); List<Fit.Step> steps = null; if (f != null) try { steps = f.steps(); } catch (Code.Ask x) { }
    if (steps == null) { to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, NO_PLACE)); return; }
    List<Integer> regs = new ArrayList<>(); for (V v : e.state) V2.registers(v, regs);
    int n = pack.body; long[] full = new long[n]; if (pack.keyed != e.key >= 0) throw new IllegalStateException("a state without its key"); for (int t = 0; t < pack.bits.length; t++) full[pack.word[t]] |= mask(t) << pack.shift[t];
    long[] known = new long[n], keep = new long[n]; int[] sum = new int[n]; int wrong = constant(0), high = constant(0);
    int more = pack.total - n; int[] forms = new int[2 * more]; BitSet other = new BitSet(); other.set(0, pack.bits.length);
    for (Fit.Step s : steps) {
      int t = s.to, from = s.from < 0 ? -1 : regs.get(s.from);
      if (s.kind == Fit.RANGE) {
        int hi = regs.get(s.from + 1); if (from == t + 1 && hi == t + 2) { keep[pack.word[t]] |= mask(t) << pack.shift[t]; keep[pack.word[t + 1]] |= mask(t + 1) << pack.shift[t + 1]; other.clear(t, t + 2); continue; }
        wrong = op(Code.OR, wrong, op(Code.LT, constant(Integer.MAX_VALUE - 1L), op(Code.SUB, reg(hi), reg(from)))); // TLC can't count its members
        int none = op(Code.LT, reg(hi), reg(from)); int[] v = {pick(none, constant(1), reg(from)), pick(none, constant(0), reg(hi))};
        for (int j = 0; j < 2; j++) { int q = place(v[j], t + j, known, sum, high); if (q < 0) return; high = q; }
        continue;
      }
      if (t >= 0 && pack.any(t)) forms[pack.form[t]] = s.kind == Fit.COPY ? reg(from) : s.kind == Fit.CONST ? constant(s.k) : s.kind == Fit.BEHIND ? pick(op(Code.LT, constant(s.place), reg(from)), constant(s.k), constant(0)) : 0;
      if (s.kind == Fit.COPY && from == t + 1) { keep[pack.word[t]] |= mask(t) << pack.shift[t]; other.clear(t); continue; } // as it was
      int v;
      switch (s.kind) {
        case Fit.COPY: v = reg(from); break;
        case Fit.CONST: v = constant(s.k); break;
        case Fit.BEHIND: v = pick(op(Code.LT, constant(s.place), reg(from)), constant(s.k), constant(0)); break;
        case Fit.MAP: {
          int[] m = s.map; int in = reg(from); long none = 0; v = constant(0);
          for (int i = 0; i < m.length; ) {
            if (m[i] < 0) { none |= 1L << i++; continue; }
            int c = 1; while (i + c < m.length && m[i + c] == m[i] + c) c++;
            int part = op(Code.AND, in, constant((-1L >>> 64 - c) << i)), by = m[i] - i;
            v = op(Code.OR, v, by > 0 ? op(Code.SHL, part, constant(by)) : by < 0 ? op(Code.SHR, part, constant(-by)) : part); i += c;
          }
          if (none != 0) wrong = op(Code.OR, wrong, not(op(Code.EQ, op(Code.AND, in, constant(none)), constant(0))));
          break;
        }
        case Fit.MOST: wrong = op(Code.OR, wrong, op(Code.LT, constant(s.limit), reg(from))); continue;
        default: wrong = op(Code.OR, wrong, not(op(Code.EQ, reg(from), constant(s.limit)))); continue;
      }
      if (pack.any(t)) v = op(Code.AND, v, constant(0xffffffffL));
      int q = place(v, t, known, sum, high); if (q < 0) return; high = q;
    }
    if (!to.is(wrong, 0)) ask(wrong, NO_PLACE);
    if (!to.is(high, 0)) ask(high, NARROW);
    V[] row = new V[n + more + 1]; int h = 0;
    for (int w = 0; w < more; w++) { int x = forms[2 * w] == 0 ? constant(0) : op(Code.SHR, forms[2 * w], constant(32)), y = forms[2 * w + 1] == 0 ? constant(0) : op(Code.SHL, op(Code.SHR, forms[2 * w + 1], constant(32)), constant(32)); row[n + w] = new V.Int(op(Code.OR, x, y)); }
    if (pack.keyed) { h = op(Code.AND, reg(e.key), constant(0xffffffffL)); row[0] = new V.Int(h); }
    for (int w = pack.keyed ? 1 : 0; w < n; w++) {
      int x = keep[w] == 0 ? constant(known[w]) : keep[w] == full[w] ? 1 + w : op(Code.AND, 1 + w, constant(keep[w]));
      if (keep[w] != 0 && known[w] != 0) x = op(Code.OR, x, constant(known[w]));
      if (sum[w] != 0) x = op(Code.OR, x, sum[w]);
      row[w] = new V.Int(x);
      if (pack.keyed || pack.fills() || w >= pack.width) continue; if (w == 0) h = x; else { h = op(Code.MUL, h, constant(Pack.MIX)); h = op(Code.XOR, h, op(Code.XOR, op(Code.SHR, h, constant(32)), x)); }
    }
    if (pack.fills()) h = constant(0); // `Keys.fill` writes it
    h = op(Code.XOR, h, op(Code.SHR, h, constant(32))); row[n + more] = new V.Int(op(Code.MUL, h, constant(Pack.MIX)));
    Code.Ins o = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); o.state = row; to.add(o); actions.add(action); changed.add(other);
  }
  /** Puts a value into its place. What is set in the result is too much for one of the places; -1 if the code asks here for certain. */
  private int place(int v, int t, long[] known, int[] sum, int high) {
    Long c = to.known(v);
    if (c != null) { long x = c - pack.low[t]; if (pack.bits[t] < 64 && x >>> pack.bits[t] != 0) { to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, NARROW)); return -1; } known[pack.word[t]] |= x << pack.shift[t]; return high; }
    if (pack.low[t] != 0) v = op(Code.SUB, v, constant(pack.low[t]));
    c = to.known(v); if (c != null) { if (pack.bits[t] < 64 && c >>> pack.bits[t] != 0) { to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, NARROW)); return -1; } known[pack.word[t]] |= c << pack.shift[t]; return high; }
    if (pack.bits[t] < 64) high = op(Code.OR, high, op(Code.SHR, v, constant(pack.bits[t])));
    if (pack.shift[t] > 0) v = op(Code.SHL, v, constant(pack.shift[t]));
    int w = pack.word[t]; sum[w] = sum[w] == 0 ? v : op(Code.OR, sum[w], v); return high;
  }
  private long mask(int t) { return pack.bits[t] == 64 ? -1L : (1L << pack.bits[t]) - 1; }
  private void ask(int c, int why) { if (to.is(c, 1)) { to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, why)); return; } List<Code.Ins> l = new ArrayList<>(); l.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, why)); to.branch(c, l, null); }
}
