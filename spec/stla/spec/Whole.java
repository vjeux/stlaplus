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
  /** Behind all of these there can be the level of the state, in the code that is copied and in the new one. */ private int from;
  private Whole(Pack p, int rows, int limit, boolean level) { this(p, rows, 0, limit, level); }
  private Whole(Pack p, int rows, int more, int limit, boolean level) { pack = p; this.rows = rows; this.more = more; inputs = p.bits.length * rows; places = new int[inputs]; to = new Code(p.total * rows + more + (level ? 2 : 1), limit); if (level) tops(to.level = p.total * rows + more + 1, Integer.MAX_VALUE); to.reasons.add("a value that is too large for its place"); to.reasons.add("a value that has no place in the row"); }
  /** Begins with another piece of code. */
  private void begin(Code c) { from = c.level; map = new int[c.regs]; base = to.reasons.size(); to.reasons.addAll(c.reasons); writes = new int[c.regs]; writes(c.all, writes); names.clear(); }

  /** For each EMIT, by its number, the action that it belongs to. */
  final List<Integer> actions = new ArrayList<>(); private int action;
  /** For each EMIT, how many actions a member of its group has, 0 if it is in none; and in the loop over the members of a group, the register that says which one it is, and how many actions each has. */
  private final List<Integer> apiece = new ArrayList<>(); private int member, each;
  /** And the words of the state, from 0 on, that are not certain to be as they were. */
  private final List<BitSet> changed = new ArrayList<>();
  /**
   * The code for all next states. Each EMIT has the words of the row, and behind them the hash. An action that asks leaves a mark with its number
   * among the next states of the others. The members of a group have one code, in a loop. `actions`, `of` and `changed` get something for each EMIT: its action, or that of the first member; how many actions each member has, 0 if there is no group; and which words it changes.
   */
  static Code next(Code[] codes, Engine.Group[] groups, Shape[] shapes, Pack pack, Kept kept, List<Integer> actions, List<Integer> of, List<BitSet> changed) {
    boolean level = false; for (Code c : codes) level |= c.level > 0; Whole w = new Whole(pack, 1, Engine.MOST, level); for (Code c : codes) w.to.terms = c.terms; w.shapes = shapes; w.kept = kept; 
    // Words that several actions need for certain are taken out once, before all of them.
    int[] n = new int[w.inputs + 1]; for (int j = 0; j < codes.length; j++) { Engine.Group g = groups[j]; if (g != null && j >= g.from + g.each) continue; java.util.Set<Integer> r = new HashSet<>(); uses(codes[j].all, r); for (int i : r) if (i > 0 && i <= w.inputs) n[i] += g == null ? 1 : 2; }
    for (int i = 1; i < n.length; i++) if (n[i] > 1) w.word(i - 1);
    for (int i = 0; i < codes.length; ) {
      Engine.Group g = groups[i]; if (g == null) { w.one(codes[i], i); i++; continue; }
      int k = w.to.regs++; w.tops(k, g.count - 1); Code.Ins x = new Code.Ins(Code.LOOP, k, w.constant(g.count), 0, 0, 0); w.member = k; w.each = g.each;
      x.yes = w.scoped(() -> { for (int j = 0; j < g.each; j++) w.one(codes[g.from + j], g.from + j); }); w.member = w.each = 0; w.to.add(x); i += g.each * g.count;
    }
    Code r = w.done(); actions.addAll(w.actions); of.addAll(w.apiece); changed.addAll(w.changed); return r;
  }
  /** One action, or one of each member of a group. */
  private void one(Code c, int i) { begin(c); action = i; Code.Ins t = new Code.Ins(Code.TRY, to.regs++, 0, 0, 0, i); t.member = member; t.each = each; t.yes = block(c.all); to.add(t); }
  /** The code for all initial states: rows, too, but there is no state in front of them, and if something asks, all of it ends. */
  static Code first(Code c, Shape[] shapes, Pack pack, Kept kept, List<Integer> actions) { Whole w = new Whole(pack, 1, Engine.MOST, false); w.to.terms = c.terms; w.shapes = shapes; w.kept = kept; w.begin(c); w.copy(c.all); Code r = w.done(); actions.addAll(w.actions); return r; }
  /** The registers that the code reads whatever happens. */
  private static void uses(Code.Text l, java.util.Set<Integer> r) { for (Code.Ins i = l.first; i != null; i = i.next) switch (i.op) { case Code.CONST: case Code.ASK: case Code.EMIT: case Code.TRY: break; case Code.LOOP: case Code.IF: case Code.MOVE: case Code.RESULT: r.add(i.a); break; case Code.CALL: for (int k : i.in) r.add(k); break; case Code.PICK: r.add(i.c); default: r.add(i.a); r.add(i.b); } }
  /** A test that has the words of one state or of two in its registers. */
  static Code test(Code c, Pack pack, int rows) { return test(c, pack, rows, 0); }
  static Code test(Code c, Pack pack, int rows, int more) { return test(c, pack, rows, more, null); }
  /** `fixed`: the word behind those of the states always has this value. Then nothing is left of what depends on it. */
  static Code test(Code c, Pack pack, int rows, int more, Long fixed) {
    Whole w = new Whole(pack, rows, more, Engine.MOST, c.level > 0); w.to.terms = c.terms; w.begin(c); w.fixed = fixed;
    w.copy(c.all); return w.done();
  }
  private Long fixed;
  /** How often each register of the code that is copied is written by MOVE. */
  private int[] writes;
  private static void writes(Code.Text l, int[] n) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.MOVE) n[(int) i.k]++; writes(i.yes, n); writes(i.no, n); } }
  private static boolean moves(Code.Text l, long k) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) if (i.op == Code.MOVE && i.k == k) return true; return false; }
  /** Of a branch that is always taken all is written here, and nothing of the other one: what is known there would be worked out, though it is not there, see `Code.branch`. A register that only gets a value at the end of both branches is another name for that value now. */
  private void taken(Code.Text l, Code.Text other) {
    if (l != null) for (Code.Ins i = l.first; i != null && !ended; i = i.next) {
      if (i.op == Code.MOVE && writes[(int) i.k] == 2 && moves(other, i.k) && (i.a >= writes.length || writes[i.a] == 0 || names.contains(i.a))) { map[(int) i.k] = reg(i.a); names.add((int) i.k); continue; }
      Code.Text one = new Code.Text(); Code.Ins n = i.next; one.first = one.last = i; i.next = null; try { copy(one); } finally { i.next = n; }
    }
  }
  private final java.util.Set<Integer> names = new HashSet<>();
  private Code done() { to.size += first.size(); to.all.front(first); Clean.drop(to); to.verify(to.inputs); return to; }

  private Shape[] shapes; private Kept kept; private int base;
  /** Where the words of the state stand that were taken out so far, in this block or around it; and what was computed. What a block adds goes
   *  away with it. */
  private final int[] places; private int[] undo = new int[256]; private int undone;
  /** What was computed: for each place in the table the operation, its operands, and the register + 1, or 0 for a place that is free. Places that were given up have -1: a search goes on behind them. */
  private long[] kinds = new long[1024], what = new long[1024]; private int[] regs = new int[1024]; private int full;
  private int find(long kind, long args) { int m = kinds.length - 1; long h = (kind * 0x9e3779b97f4a7c15L ^ args) * 0x9e3779b97f4a7c15L; for (int q = (int) (h ^ h >>> 32) & m; ; q = q + 1 & m) if (regs[q] == 0 || regs[q] > 0 && kinds[q] == kind && what[q] == args) return q; }
  private void keep(int q, long kind, long args, int r) {
    kinds[q] = kind; what[q] = args; regs[q] = r + 1; later(r, q); if (++full * 2 < kinds.length) return;
    long[] k = kinds, w = what; int[] g = regs; int n = 0; for (int x : g) if (x > 0) n++; int m = kinds.length; while (n * 4 > m) m *= 2; kinds = new long[m]; what = new long[m]; regs = new int[m]; full = n; int[] at = new int[g.length]; for (int i = 0; i < g.length; i++) if (g[i] > 0) { int f = find(k[i], w[i]); kinds[f] = k[i]; what[f] = w[i]; regs[f] = g[i]; at[i] = f; }
    for (int i = 0; i < undone; i += 2) if (undo[i] >= 0) undo[i + 1] = at[undo[i + 1]];
  }
  /** What goes away with the block: the place of a result (`r` is its register), or a word of the state (`r` is -1). */
  private void later(int r, int q) { if (undone + 2 > undo.length) undo = Arrays.copyOf(undo, undone * 2); undo[undone++] = r; undo[undone++] = q; }
  /** Each number has one register, written at the very start. */
  private final Constants numbers = new Constants(); private final Code.Text first = new Code.Text();

  /** The register with word `i` (from 0) of the states, taken out of the row if it does not stand anywhere yet. */
  private int word(int i) {
    if (places[i] > 0) return places[i];
    int k = i % pack.bits.length, row = 1 + i / pack.bits.length * pack.total, in = row + pack.word[k], x = in, b = pack.bits[k];
    if (pack.shift[k] > 0) x = op(Code.SHR, x, constant(pack.shift[k]));
    if (b + pack.shift[k] < 64) x = op(Code.AND, x, constant((1L << b) - 1));
    if (pack.low[k] != 0) x = op(Code.ADD, x, constant(pack.low[k]));
    if (pack.any(k) && pack.form[k] < 0) x = op(Code.OR, op(Code.SHL, x, constant(32)), x); else if (pack.any(k)) { int f = row + pack.body + pack.form[k] / 2; f = (pack.form[k] & 1) == 0 ? op(Code.SHL, f, constant(32)) : op(Code.SHL, op(Code.SHR, f, constant(32)), constant(32)); x = op(Code.OR, f, x); }
    places[i] = x; later(-1, i); return x;
  }
  private int constant(long k) { int r = numbers.get(k); if (r >= 0) return r; int n = to.regs++; to.consts.put(n, k); first.add(new Code.Ins(Code.CONST, n, 0, 0, 0, k)); numbers.put(k, n); return n; }
  /** The value of an operation, computed only once in a block and those in it. */
  private int op(int op, int a, int b) {
    boolean p = to.consts.containsKey(a), q = to.consts.containsKey(b); long x = p ? to.consts.value(a) : 0, y = q ? to.consts.value(b) : 0;
    if (p && q) return constant(Code.work(op, x, y));
    if (op == Code.AND) { if (to.is(a, 0) || to.is(b, -1)) return a; if (to.is(b, 0) || to.is(a, -1)) return b; if (a == b) return a; }
    if (op == Code.OR) { if (to.is(a, 0) || a == b) return b; if (to.is(b, 0)) return a; }
    if ((op == Code.ADD || op == Code.SUB || op == Code.XOR || op == Code.SHL || op == Code.SHR) && to.is(b, 0)) return a;
    if ((op == Code.ADD || op == Code.XOR) && to.is(a, 0)) return b;
    if (op == Code.EQ && a == b) return constant(1);
    if (op == Code.LT && a == b) return constant(0);
    long s = top(a), t = top(b);
    if (op == Code.EQ && (p && t >= 0 && (x < 0 || x > t) || q && s >= 0 && (y < 0 || y > s))) return constant(0);
    if (op == Code.LT && t >= 0 && p && x >= t) return constant(0);
    if (op == Code.LT && s >= 0 && q && y > s) return constant(1);
    if (op == Code.SHR && s >= 0 && q && y > 0 && y < 64 && s >>> y == 0) return constant(0);
    if (op == Code.AND && (q && s >= 0 && (s | y) == y && y == all(y) || p && t >= 0 && (t | x) == x && x == all(x))) return q ? a : b;
    if (op == Code.SUB && q) return op(Code.ADD, a, constant(-y));
    if (op == Code.ADD && q && a < part.length && part[a] > 0) return op(Code.ADD, part[a] - 1, constant(plus[a] + y));
    if (a > b && (op == Code.ADD || op == Code.MUL || op == Code.AND || op == Code.OR || op == Code.XOR || op == Code.EQ)) return same(op, (long) b << 32 | a, b, a, 0);
    return same(op, (long) a << 32 | b, a, b, 0);
  }
  /** `c` can be any number: 0 or not. */ private int pick(int c, int a, int b) { if (a == b) return a; Long k = to.known(c); if (k != null) return k != 0 ? a : b; Long x = to.known(a), y = to.known(b); if (x != null && x.equals(y)) return a; if (x != null && y != null && x == 1 && y == 0 && top(c) == 1) return c; return same(Code.PICK + ((long) c << 8), (long) a << 32 | b, c, a, b); }
  private int not(int a) { return op(Code.XOR, a, constant(1)); }
  private int same(long kind, long args, int a, int b, int c) {
    int q = find(kind, args); if (regs[q] > 0) return regs[q] - 1;
    int o = (int) (kind & 255), n = to.regs++; to.add(new Code.Ins(o, n, a, b, c, o == Code.LOOK || o == Code.AT || o == Code.READ || o == Code.FIELD ? kind >>> 8 : 0)); keep(q, kind, args, n); long t = o == Code.AT ? largest(Code.table(kind >>> 8)) : most(o, a, b, c); if (t >= 0) tops(n, t);
    if (o == Code.ADD) { Long x = to.known(a), y = to.known(b); if (y != null) adds(n, a, y); else if (x != null) adds(n, b, x); }
    return n;
  }
  private static long largest(long[] t) { long m = 0; for (long x : t) { if (x < 0) return -1; m = Math.max(m, x); } return m; }
  /** For sums with a number: the other part, and the number. */
  private int[] part = new int[256]; private long[] plus = new long[256];
  private void adds(int r, int a, long k) { if (r >= part.length) { int n = Math.max(r + 1, part.length * 2); part = Arrays.copyOf(part, n); plus = Arrays.copyOf(plus, n); } part[r] = a + 1; plus[r] = k; }
  /** The largest value that a register can have, if it is never below 0; -1 if nobody knows. */
  private long[] tops = new long[256]; // all bits the other way round, so 0 is for those that are not known
  private void tops(int r, long k) { if (r >= tops.length) tops = Arrays.copyOf(tops, Math.max(r + 1, tops.length * 2)); tops[r] = ~k; }
  private long top(int r) { if (to.consts.containsKey(r)) { long k = to.consts.value(r); return k < 0 ? -1 : k; } return r < tops.length && tops[r] != 0 ? ~tops[r] : -1; }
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
  private int reg(int r) { if (from > 0 && r == from) { to.leveled = true; return to.level; } if (member > 0 && r == inputs + 1) return member; if (fixed != null && r == inputs + 1) return constant(fixed); if (r <= inputs) { if (r == 0) throw new IllegalStateException("register 0"); return word(r - 1); } if (r <= inputs + more) return pack.total * rows + r - inputs; int n = map[r]; if (n == 0) throw new IllegalStateException("a register that nothing has written"); return n; }

  /** The code has asked. So nothing that stands behind it in this list is ever reached, and it can read what nobody has written: see `Code.verify`. `over`: the same for the block that was written last. */
  private boolean ended, over;
  private void copy(Code.Text l) {
    for (Code.Ins i = l.first; i != null && !ended; i = i.next) switch (i.op) {
      case Code.CONST: map[i.to] = constant(i.k); break;
      case Code.PICK: map[i.to] = pick(reg(i.a), reg(i.b), reg(i.c)); break;
      case Code.MOVE: { int a = reg(i.a), k = (int) i.k; if (map[k] == 0) map[k] = to.regs++; to.add(new Code.Ins(Code.MOVE, 0, a, 0, 0, map[k])); break; }
      case Code.ASK: asks(base + i.k); break;
      case Code.RESULT: to.add(new Code.Ins(Code.RESULT, 0, reg(i.a), 0, 0, 0)); break;
      case Code.EMIT: emit(i); break;
      case Code.IF: {
        Long known = to.known(reg(i.a)); if (known != null) { taken(known != 0 ? i.yes : i.no, known != 0 ? i.no : i.yes); break; }
        Code.Ins n = new Code.Ins(Code.IF, 0, reg(i.a), 0, 0, 0);
        // A register that both branches write by MOVE has to have its number before.
        boolean m = moved; if (!m) { moves(i.yes); moves(i.no); moved = true; }
        n.yes = block(i.yes); boolean asks = over; n.no = block(i.no); asks &= over; if (n.yes == null) n.yes = new Code.Text(); moved = m;
        to.add(n); if (asks) ended = true; break; // both of them ask, whatever the state is
      }
      case Code.AT: { int a = reg(i.a); Long k = to.known(a); map[i.to] = k != null ? constant(Code.table(i.k)[(int) (long) k]) : same(Code.AT + (i.k << 8), a, a, a, 0); break; }
      case Code.COUNT: map[i.to] = op(Code.COUNT, reg(i.a), reg(i.a)); break;
      case Code.CALL: { Code.Ins n = new Code.Ins(Code.CALL, to.regs++, to.regs, 0, 0, 0); to.regs += i.f.results; n.f = i.f; n.in = new int[i.in.length]; for (int k = 0; k < n.in.length; k++) n.in[k] = reg(i.in[k]); map[i.to] = n.to; for (int k = 0; k < i.f.results; k++) map[i.a + k] = n.a + k; to.add(n); break; }
      case Code.READ: { int a = reg(i.a), k = reg(i.b); Long x = to.known(a), y = to.known(k); map[i.to] = x != null && y != null ? constant(to.terms.part(Terms.form(x), y + i.k)) : y != null ? same(Code.READ + (y + i.k << 8), (long) a << 32 | constant(0), a, constant(0), 0) : same(Code.READ + (i.k << 8), (long) a << 32 | k, a, k, 0); break; }
      case Code.FIELD: { int a = reg(i.a); Long x = to.known(a); map[i.to] = x != null ? constant(to.terms.field(Terms.form(x), (int) i.k)) : same(Code.FIELD + (i.k << 8), (long) a << 32 | constant(0), a, constant(0), 0); break; }
      case Code.LOOK: map[i.to] = same(Code.LOOK + (i.k << 8), (long) reg(i.a) << 32 | reg(i.b), reg(i.a), reg(i.b), 0); break;
      case Code.LOOP: {
        // What is written in the loop and was there before it: nothing that was worked out from it may be used again. These are only copied, see `Code.get`.
        boolean m = moved; if (!m) moves(i.yes); moved = true; int a = reg(i.a); map[i.to] = to.regs++; Code.Ins n = new Code.Ins(Code.LOOP, map[i.to], a, i.b > 0 ? reg(i.b) : 0, 0, 0); n.yes = block(i.yes); moved = m; if (!n.yes.isEmpty()) to.add(n); break;
      }
      default: map[i.to] = op(i.op, reg(i.a), reg(i.b));
    }
  }
  /** Whether `moves` has seen all of the present block already, with a list around it. */
  private boolean moved;
  private void moves(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.MOVE && map[(int) i.k] == 0) map[(int) i.k] = to.regs++; if (i.op == Code.IF) { moves(i.yes); moves(i.no); } if (i.op == Code.LOOP) moves(i.yes); } }
  private Code.Text block(Code.Text l) {
    over = false; if (l == null) return null;
    Code.Text old = to.cur, r = new Code.Text(); int had = undone; to.cur = r; boolean e = ended; ended = false;
    try { copy(l); } finally { over = ended; ended = e; to.cur = old; while (undone > had) { int q = undo[--undone], x = undo[--undone]; if (x < 0) places[q] = 0; else regs[q] = -1; } }
    return r;
  }
  /** The same for what `f` writes. */
  private Code.Text scoped(Runnable f) { Code.Text old = to.cur, r = new Code.Text(); int had = undone; to.cur = r; try { f.run(); } finally { to.cur = old; while (undone > had) { int q = undo[--undone], x = undo[--undone]; if (x < 0) places[q] = 0; else regs[q] = -1; } } return r; }

  /** Writes a next state as a row. */
  private void emit(Code.Ins e) {
    // A set with places in several words that has to go into another list, inside of a tuple or a record, has no steps: then TLC does the action, too.
    Fit f = Fit.of(e.state, shapes, kept); List<Fit.Step> steps = null; if (f != null) try { steps = f.steps(); } catch (Code.Ask x) { }
    if (steps == null) { if (Deopt.ON) { to.ask(new Code.Ask(Fit.why(e.state, shapes, kept))); ended = true; return; } asks(NO_PLACE); return; }
    int[] regs = e.words();
    int n = pack.body; long[] full = new long[n]; if (pack.keyed != e.key >= 0) throw new IllegalStateException("a state without its key"); for (int t = 0; t < pack.bits.length; t++) full[pack.word[t]] |= mask(t) << pack.shift[t];
    long[] known = new long[n], keep = new long[n]; int[] sum = new int[n]; int wrong = constant(0), high = constant(0);
    int more = pack.total - n; int[] forms = new int[2 * more]; BitSet other = new BitSet(); other.set(0, pack.bits.length);
    for (Fit.Step s : steps) {
      int t = s.to, from = s.from < 0 ? -1 : regs[s.from];
      if (s.kind == Fit.RANGE) {
        int hi = regs[s.from + 1]; if (from == t + 1 && hi == t + 2) { keep[pack.word[t]] |= mask(t) << pack.shift[t]; keep[pack.word[t + 1]] |= mask(t + 1) << pack.shift[t + 1]; other.clear(t, t + 2); continue; }
        wrong = op(Code.OR, wrong, op(Code.LT, constant(Integer.MAX_VALUE - 1L), op(Code.SUB, reg(hi), reg(from)))); // TLC can't count its members
        int none = op(Code.LT, reg(hi), reg(from)); int[] v = {pick(none, constant(1), reg(from)), pick(none, constant(0), reg(hi))};
        for (int j = 0; j < 2; j++) { int q = place(v[j], t + j, known, sum, high); if (q < 0) return; high = q; }
        continue;
      }
      if (t >= 0 && pack.form[t] >= 0) forms[pack.form[t]] = s.kind == Fit.COPY ? reg(from) : s.kind == Fit.CONST ? constant(s.k) : s.kind == Fit.BEHIND ? pick(op(Code.LT, constant(s.place), reg(from)), constant(s.k), constant(0)) : 0;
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
        case Fit.LIMIT: wrong = op(Code.OR, wrong, op(Code.OR, op(Code.LT, reg(from), constant(s.least)), op(Code.LT, constant(s.limit), reg(from)))); continue;
        case Fit.MOST: wrong = op(Code.OR, wrong, op(Code.LT, constant(s.limit), reg(from))); continue;
        default: wrong = op(Code.OR, wrong, not(op(Code.EQ, reg(from), constant(s.limit)))); continue;
      }
      if (pack.any(t)) { int all = v; v = op(Code.AND, v, constant(0xffffffffL)); if (pack.form[t] < 0) { high = op(Code.OR, high, op(Code.XOR, op(Code.SHR, all, constant(32)), v)); if (to.known(high) != null && !to.is(high, 0)) { asks(NARROW); return; } } }
      int q = place(v, t, known, sum, high); if (q < 0) return; high = q;
    }
    if (!to.is(wrong, 0)) ask(wrong, NO_PLACE); if (ended) return;
    if (!to.is(high, 0)) ask(high, NARROW); if (ended) return;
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
    Code.Ins x = to.emit(row, -1); x.member = member; to.add(x); actions.add(action); apiece.add(each); changed.add(other);
  }
  /** Puts a value into its place. What is set in the result is too much for one of the places; -1 if the code asks here for certain. */
  private int place(int v, int t, long[] known, int[] sum, int high) {
    Long c = to.known(v);
    if (c != null) { long x = c - pack.low[t]; if (pack.bits[t] < 64 && x >>> pack.bits[t] != 0) { asks(NARROW); return -1; } known[pack.word[t]] |= x << pack.shift[t]; return high; }
    if (pack.low[t] != 0) v = op(Code.SUB, v, constant(pack.low[t]));
    c = to.known(v); if (c != null) { if (pack.bits[t] < 64 && c >>> pack.bits[t] != 0) { asks(NARROW); return -1; } known[pack.word[t]] |= c << pack.shift[t]; return high; }
    if (pack.bits[t] < 64) high = op(Code.OR, high, op(Code.SHR, v, constant(pack.bits[t])));
    if (pack.shift[t] > 0) v = op(Code.SHL, v, constant(pack.shift[t]));
    int w = pack.word[t]; sum[w] = sum[w] == 0 ? v : op(Code.OR, sum[w], v); return high;
  }
  private long mask(int t) { return pack.bits[t] == 64 ? -1L : (1L << pack.bits[t]) - 1; }
  private void asks(long why) { to.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, why)); ended = true; }
  private void ask(int c, int why) { if (to.is(c, 1)) { asks(why); return; } Code.Text l = new Code.Text(); l.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, why)); to.branch(c, l, null); }
}
