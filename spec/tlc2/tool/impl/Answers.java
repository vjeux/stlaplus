package tlc2.tool.impl;

import tla2sany.semantic.*;
import tlc2.util.Context;
import tlc2.util.IdThread;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What definitions gave for their last arguments. Specifications ask for the same thing again and again: in those that a program has made from TypeScript, a third of all expressions are worked out in a call that was there before with the same arguments. TLC works each of them out.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: there, the value of an expression is remembered by all that it reads (src/recall.blood).
 *
 * Nobody can notice it, because to work the call out once more would be the same again, step by step (`spec/WHY.md`, "Definitions that keep their last answers"):
 * - The definition reads no variable. All constants that it comes to are listed and sorted with all of their parts, so nothing in them changes any more (`Stirs.solids`). And nothing that it comes to prints, counts, draws, or asks for the time, whatever the rest of the specification does.
 * - Two questions are the same if they are asked in the same way (`way`), and their arguments have the same numbers, strings and so on, in the same kinds of values, written in the same order. Whatever is listed and sorted can't change any more. A record that nobody has sorted yet counts as that, with the order in which its fields were written (`Names`), because that can be seen in what is printed and in its DOMAIN.
 *   Its lists have to stay as they are: so it comes from the text of the specification, or its names stand in TLC's order. Then it only counts as sorted from some time on. If the definition has done that to one of its arguments, it's done again for the arguments of whoever asks.
 * - Inside of an instance, all that it has put in place of constants is a part of the question, too ({@link Frame}).
 * - The answer can't change any more either, or it's a new record with such parts, and then each one who asks gets a new one, too. There was no error and no warning on the way.
 *
 * Each thread has its own. An answer has two places, and the third one that belongs there takes that of the older one. Loops have places of their own. When the collector goes through everything, it empties the table first: nothing stays in memory for it (`stla.Memory.soft`).
 */
public final class Answers {
  private static final int BITS = 13, MASK = (1 << BITS) - 1, MIX = 0x9E3779B1;
  /** Behind the places for definitions there are some for loops: so a loop takes none of these away. 256 have nearly as many answers as 1,024, because most loops are asked for the same thing soon again. Definitions are not: with 8,192 places in place of 2,048, 112 long specifications made from TypeScript take 5 % less time. */ private static final int LOOPS = 255;
  /** And behind these some for the parts of long loops. */ private static final int PARTED = 2047;
  /** The first one of the two places for a question: of a loop if there is an `r`, or of a part of one. The last answer stands there, and the one before it behind it. */ @Here private static int place(final int h, final Work r) { return r == null ? h & MASK - 1 : r instanceof Reads ? MASK + 1 + (h & LOOPS - 1) : MASK + LOOPS + 2 + (h & PARTED - 1); }
  /** What stands at these two places changes them: the last one that somebody has asked for comes first. */
  @Apart private void swap(final int p) { final Answer k = this.all[p]; final int h = this.at[p]; this.all[p] = this.all[p + 1]; this.at[p] = this.at[p + 1]; this.all[p + 1] = k; this.at[p + 1] = h; }
  /** How many parts somebody compares, or looks at if a value can still change. */ private static final int PARTS = 64;
  private static final class Answer { /** The body of a definition, or what a loop reads. */ Object of; /** In which instance it was asked, null if in none. */ Frame in; Value a, b, c, v; int hash, control, then, cost; long was; /** If there was a record in the question that was written in another order than TLC's, and that nobody had sorted yet: how each of the unsorted ones was written, null for those in TLC's order. */ Names[] rows; /** For a new record: its names, or how it was written, and its values. */ UniqueString[] names; Names text; Value[] values; }
  /** The collector can empty it whenever something is made: whoever takes an answer out keeps it in a local variable. */ private final Answer[] all = new Answer[MASK + LOOPS + PARTED + 4]; private final Thread of; /** Whether there is one worker, so that nobody sorts a value while this thread reads it. */ private final boolean alone = tlc2.TLCGlobals.alone(); private Answers(final Thread t) { of = t; }
  /** The number of the question whose answer has this place. So whoever finds another one there doesn't have to look at the answer, which can lie anywhere in the memory. */ private final int[] at = new int[MASK + LOOPS + PARTED + 3];
  private static Answers made(final Thread t) { final Answers x = new Answers(t); return stla.Memory.soft(x.all) ? x : null; }

  /** The question: a number for all of it, how many parts may still come, and for each value with parts that somebody has gone through whether it is finished (1), a record that nobody has sorted (2, or 0 if it was written in another order than TLC's), or something else (3): two bits for each, behind a 1 for the beginning. With the same parts, that says which ones can still change. `open`: these records, `opens` of them; `odd`: whether there is a 0 for one of them. */
  private int hash, left, opens; private boolean odd; private long codes; private final RecordValue[] open = new RecordValue[32]; private final int[] may = new int[1];
  /** Lists of names that stand in the order in which TLC sorts them, each name once. */ private final UniqueString[][] ordered = new UniqueString[64][];

  /**
   * For each definition, three numbers: how many of its calls are worked out without a question, how long that was the last time, and what the questions have brought since then, in expressions. If they bring too little, nobody asks for a while, and each time twice as long.
   */
  private int[] luck = new int[1 << 12]; private static int definitions;
  /** What a question costs that finds nothing, and one that finds something, in expressions; and how many expressions a definition has at least that anybody asks for. */ private static final int MISSED = 10, FOUND = 3, LEAST = -640, MOST = 2048, SHORT = 512, LONGEST = 1 << 17, LARGE = 6;
  /** For tests: a call whose answer is there is worked out all the same, and both have to be the same. At the end it says how many there were: a run in which nothing was compared proves nothing. */ private static final boolean CHECK = "check".equals(System.getProperty("stla.answers")); private static volatile long checked, loops, soon, pieces;
  static { if (CHECK) Runtime.getRuntime().addShutdownHook(new Thread(() -> System.err.println("ANSWERS " + checked + " compared, " + loops + " of them of loops" + (pieces > 0 ? ", " + pieces + " of parts of loops" : "") + (soon > 0 ? ", " + soon + " while the constants got their values" : "")))); }
  /** The number of a definition whose answers can be kept, else 0. Whoever asks has the lock of `SymbolNode`. */
  static int number(final Tool t, final OpDefNode d) {
    if (!t.keeps()) return 0; if (d.asked == 0) { final int n = d.getParams().length; d.asked = n > 0 && n <= 3 && size(d.getBody(), LARGE) <= 0 ? 4 * ++definitions : -1; } return d.asked < 0 ? 0 : t.young ? EARLY + d.asked : d.solid ? d.asked : 0;
  }
  /** Behind the number of a definition if the constants still get their values, see `Stirs.early`. No table is that large, so whoever asks comes to `begins`. When the tool is ready, each call gets its number anew (`Forms.ready`). */ static final int EARLY = 1 << 30;
  /** All answers go, and what is known about how much they bring. */
  final void forget() { java.util.Arrays.fill(this.all, null); java.util.Arrays.fill(this.luck, 0); }
  /** The number of a loop, see `Reads`. Whoever asks has the lock of `SymbolNode`. */
  static int number() { return 4 * ++definitions; }
  /** Whether a body has so many expressions: what is left is 0 or less then. */
  private static int size(final SemanticNode e, int n) { if (e == null || --n <= 0) return n; final SemanticNode[] l = e.getChildren(); if (l != null) for (final SemanticNode x : l) if ((n = size(x, n)) <= 0) return n; return n; }
  private void counts(final int at, final int by) {
    final int g = this.luck[at + 2] + by; if (g >= LEAST) { this.luck[at + 2] = Math.min(g, MOST); if (g > MOST) this.luck[at + 1] = 0; return; }
    final int k = Math.max(SHORT, Math.min(LONGEST, 2 * this.luck[at + 1])); this.luck[at] = this.luck[at + 1] = k; this.luck[at + 2] = 0;
  }

  /**
   * Those of this thread. Null for one that neither began the run nor is one of TLC's workers.
   * Null without a state as well. That's so for a prime of a prime, which only the configuration can make: there TLC fails for each function, because it keeps a copy of the state in it. Whoever got an answer from before wouldn't come to that.
   */
  @Apart private static Answers mine(final Tool t, final Moment m) {
    if (m.s0 == null) return null;
    final Thread h = Thread.currentThread(); Answers x; if (h instanceof IdThread) { final IdThread w = (IdThread) h; x = (Answers) w.answers; if (x == null) w.answers = x = made(h); } else { x = t.answers; if (x == null) t.answers = x = made(h); else if (x.of != h) return null; }
    m.answers = x; return x;
  }
  /** The value of the body of a definition, with its arguments in front of `c`. */
  @Jump static Value of(final Tool t, final Calls.Site s, final Context c, final Moment m) {
    final Answers x = m.answers; if (x == null) return begins(t, s, c, m); final int[] l = x.luck; final int at = s.asked; if (at >= l.length) return begins(t, s, c, m);
    final int k = l[at]; if (k > 0) { l[at] = k - 1; return t.go(s.body, c, m); } return x.asked(t, s, c, m);
  }
  @Apart private static Value begins(final Tool t, final Calls.Site s, final Context c, final Moment m) { return s.asked >= EARLY && !t.early(s, m.answers != null ? m.answers : mine(t, m)) || !room(t, s.asked, m) ? t.go(s.body, c, m) : of(t, s, c, m); }
  /** Whether this thread has answers, with room for the numbers of this definition or loop from now on. */
  private static boolean room(final Tool t, final int at, final Moment m) { final Answers x = m.answers != null ? m.answers : mine(t, m); if (x == null) return false; if (at + 4 > x.luck.length) x.luck = java.util.Arrays.copyOf(x.luck, Math.max(2 * x.luck.length, at + 4)); return true; }
  /**
   * What an instance has put in place of constants, with the values: whoever asks for a constant of the module gets these. The same module can be there in two instances, and with `P(Succ) == INSTANCE M` the same instance has another `Succ` each time that somebody asks. One instance can stand inside of another one: then only the last value of each name counts, as in TLC.
   */
  private static final class Frame {
    /** One that can't be a part of a question: a name whose value isn't there yet, or can still change, or stands for an operator. */ private static final Frame NONE = new Frame(null, null, 0);
    final Object[] names; final Value[] values; final int key; private Frame(final Object[] n, final Value[] v, final int k) { names = n; values = v; key = k; }
    /** Nobody goes through more names than that: in a definition that calls itself, the chain gets longer with each call. */ private static final int FAR = 256;
    /** Names of arguments, loops and LETs are for nobody else. A variable doesn't matter: a definition that comes to one keeps nothing, see `Stirs.solids`. */
    static Frame of(final Context c) {
      Object[] n = new Object[4]; Value[] v = new Value[4]; int k = 0, h = 0x3C6EF372, left = FAR;
      next: for (Context x = c; x != null; x = x.next()) {
        if (--left < 0) return NONE; final SymbolNode s = x.getName(); if (!(s instanceof OpDeclNode) || s.getKind() == ASTConstants.VariableDeclKind) continue; for (int i = 0; i < k; i++) if (n[i] == s) continue next; final Value y = x.there(); if (y == null || !Itself.settled(y)) return NONE;
        if (k == n.length) { n = java.util.Arrays.copyOf(n, 2 * k); v = java.util.Arrays.copyOf(v, 2 * k); } n[k] = s; v[k++] = y; h = (h ^ s.getUid()) * MIX; h = (h ^ Itself.key(y)) * MIX;
      }
      return new Frame(java.util.Arrays.copyOf(n, k), java.util.Arrays.copyOf(v, k), h); // also if there are only variables
    }
    /** Whether both have the same values for the same names, in the same order. */
    boolean same(final Frame f) { if (f == this) return true; if (f == null || f.key != key || f.names.length != names.length) return false; for (int i = 0; i < names.length; i++) if (names[i] != f.names[i] || !Itself.same(values[i], f.values[i], new int[] {PARTS})) return false; return true; }
  }
  /** The last one has a place of its own behind all others, because most calls of an instance have the same: so the collector can empty that, too. `of` is the first link of the chain that has a constant or a variable. */ private static final int LAST = MASK + LOOPS + PARTED + 3;
  private Frame frame(Context c) {
    if (c.isMixed()) return Frame.NONE; for (int left = Frame.FAR; !(c.getName() instanceof OpDeclNode); c = c.next()) if (--left < 0 || c.next() == null) return Frame.NONE; final Answer k = this.all[LAST]; if (k != null && k.of == c) return k.in;
    Frame f = Frame.of(c); if (f == Frame.NONE) return f; if (k != null && f.same(k.in)) f = k.in; final Answer l = k != null ? k : new Answer(); l.of = c; l.in = f; this.all[LAST] = l; return f; // a value that isn't there yet can come later
  }
  /** The same as `of` in an instance that has put something in place. `c`: all that the body can see, the arguments in front; `seen`: what stands behind them. */
  @Apart static Value within(final Tool t, final Calls.Site s, final Context c, final Context seen, final Moment m) {
    if (s.asked >= EARLY && !t.early(s, m.answers != null ? m.answers : mine(t, m)) || !room(t, s.asked, m)) return t.go(s.body, c, m); final Answers x = m.answers; final int at = s.asked, k = x.luck[at]; if (k > 0) { x.luck[at] = k - 1; return t.go(s.body, c, m); }
    final Frame f = x.frame(seen); if (f == Frame.NONE) { x.counts(at, -MISSED); return t.go(s.body, c, m); } return x.asked(t, s, f, c, m);
  }
  /** The value of a loop, see `Reads`. What an instance has put in place of a constant isn't a part of the question. */
  @Jump static Value of(final Tool t, final Reads r, final Context c, final Moment m) {
    final Answers x = m.answers; if (x == null || r.asked >= x.luck.length) return begins(t, r, c, m); final int[] l = x.luck; final int at = r.asked, k = l[at]; if (k > 0) { l[at] = k - 1; return Loops.work(t, r, c, m); } return c.isOpen() ? Loops.work(t, r, c, m) : x.asked(t, r, c, m);
  }
  @Apart private static Value begins(final Tool t, final Reads r, final Context c, final Moment m) { return room(t, r.asked, m) ? of(t, r, c, m) : Loops.work(t, r, c, m); }

  private boolean ordered(final RecordValue r) {
    final UniqueString[] n = r.names; final int k = System.identityHashCode(n) >>> 1 & 63; if (this.ordered[k] == n) return true;
    if (!order(n) || !this.alone && !finished(r, n)) return false; this.ordered[k] = n; return true;
  }
  /** Another worker can be sorting it at this moment: then the names can stand in order already, and the values not yet. Whoever sorts has the lock, so nobody is in the middle of it here. And if the names stand in order now, nobody ever moves them, and nobody needs the lock for this list again. */
  @Apart private static boolean finished(final RecordValue r, final UniqueString[] n) { synchronized (r) { return order(n); } }
  private static boolean order(final UniqueString[] n) { for (int i = 1; i < n.length; i++) if (n[i - 1].compareTo(n[i]) >= 0) return false; return true; }
  /** Puts a value into the question. False if it can't be part of one. */
  private boolean ask(final Value v) {
    if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue) { this.hash = (this.hash ^ Itself.key(v)) * MIX; return true; }
    if ((this.codes >>> 60) != 0) return false; if (Itself.settled(v)) { this.codes = this.codes << 2 | 1; this.hash = (this.hash ^ Itself.key(v)) * MIX; return true; } final Value[] l;
    if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; if (r.isNormalized()) this.codes = this.codes << 2 | 3; else { final Names n = r.text(); if (n != null && !n.order) { this.odd = true; this.codes = this.codes << 2; this.hash = (this.hash ^ n.number) * MIX; } else { if (n == null && !this.ordered(r)) return false; this.codes = this.codes << 2 | 2; } this.open[this.opens++] = r; } l = r.values; } else if (v instanceof TupleValue) { this.codes = this.codes << 2 | 3; l = ((TupleValue) v).elems; } else return false;
    if ((this.left -= l.length) < 0) return false; this.hash = (this.hash ^ l.length + 5000) * MIX; for (final Value x : l) if (!this.ask(x)) return false; return true;
  }
  /** How the records of the question that nobody has sorted yet were written, if that is of any interest. */
  private Names[] rows() { if (!this.odd) return null; final Names[] l = new Names[this.opens]; for (int i = 0; i < l.length; i++) { final Names n = this.open[i].text(); if (n != null && !n.order) l[i] = n; } return l; }
  /** Whether they were written in the same way. The codes are the same already: so each one that was written in another order has one that was, too, in front of it. */
  @Apart private boolean rows(final Names[] l) { for (int i = 0; i < l.length; i++) if (l[i] != null && l[i] != this.open[i].text()) return false; return true; }
  /** Whether the records that nobody has sorted yet are all different objects: if one of them stands at two places, it gets sorted at both at once. */
  private static boolean apart(final RecordValue[] l, final int n) { for (int i = 1; i < n; i++) for (int j = 0; j < i; j++) if (l[i] == l[j]) return false; return true; }

  @Apart private Value asked(final Tool t, final Calls.Site s, final Context c, final Moment m) { return this.asked0(t, s, null, c, m); }
  @Apart private Value asked(final Tool t, final Calls.Site s, final Frame f, final Context c, final Moment m) { return this.asked0(t, s, f, c, m); }
  /** It stands in both of them: who asks outside of any instance doesn't look for one. */
  @Here private Value asked0(final Tool t, final Calls.Site s, final Frame f, final Context c, final Moment m) {
    Value a = null, b = null, d = null; final int n = s.formals.length; if ((a = c.near(s.p1)) == null || n > 1 && (b = c.near(s.p2)) == null || n > 2 && (d = c.near(s.p3)) == null) { this.counts(s.asked, -1); return t.go(s.body, c, m); } return this.asked(t, s.body, null, s.body, f, s.asked, n, a, b, d, c, m);
  }
  @Apart private Value asked(final Tool t, final Reads r, final Context c, final Moment m) {
    Value a = null, b = null, d = null; final int n = r.size; if (n > 0 && (a = r.value(t, 0, c, m)) == null || n > 1 && (b = r.value(t, 1, c, m)) == null || n > 2 && (d = r.value(t, 2, c, m)) == null) { this.counts(r.asked, -1); return Loops.work(t, r, c, m); } return this.asked(t, r.loop, r, r, null, r.asked, n, a, b, d, c, m);
  }
  /** Works it out: a loop or a part of one if there is an `r`, else the body of a definition. */
  @Here private static Value work(final Tool t, final Expr e, final Work r, final Context c, final Moment m) { return r != null ? r.work(t, c, m) : t.go(e, c, m); }
  /** The value of a part of a loop, see `Parts`: the numbers from 32 k + 1 on. `l`: what the loop reads. */
  static Value of(final Tool t, final Parts p, final int k, final Value[] l, final Context c, final Moment m) {
    final int at = p.asked; if (m.answers == null || at >= m.answers.luck.length) if (!room(t, at, m)) return p.work(t, k * Parts.SIZE + 1, c, m); final Answers x = m.answers;
    final int w = x.luck[at]; if (w > 0) { x.luck[at] = w - 1; return p.work(t, k * Parts.SIZE + 1, c, m); } final Parts.Part q = p.part(k); final Value[] v = q.reads(l); if (v == null) return q.work(t, c, m); return x.part(t, q, at, v, c, m);
  }
  @Apart private Value part(final Tool t, final Parts.Part q, final int at, final Value[] v, final Context c, final Moment m) { final int n = v.length; return n <= 3 ? this.asked(t, q.of.loop, q, q, null, at, n, v[0], n > 1 ? v[1] : null, n > 2 ? v[2] : null, c, m) : this.asked(t, q.of.loop, q, q, null, at, 1, new TupleValue(v), null, null, c, m); }
  /**
   * How somebody asks: for the next state, in ENABLED, for a function that is only applied. Where there is no next state, that is a part of it, too: TLC works an argument out again there for each one who asks (`LazyValue.keeps`), so `F(r)'` can have another value than `F(r)`, if F compares its argument and then asks for its text.
   */
  @Here private static int way(final Moment m) { return m.s1 == null ? m.control | 1 << 6 : m.control; }
  /** The same for all: `n` values, and who has asked; `f`: in which instance, null if in none. It stands in each of them: a question for a definition is often asked some million times per second, and a call with so many values costs more than the comparison. */
  @Here private Value asked(final Tool t, final Expr e, final Work r, final Object of, final Frame f, final int at, final int n, final Value a, final Value b, final Value d, final Context c, final Moment m) {
    this.left = PARTS; this.opens = 0; this.odd = false; this.codes = 1; final int way = way(m); this.hash = (r instanceof Parts.Part ? ((Parts.Part) r).key : at) ^ way << 24; if (f != null) this.hash = (this.hash ^ f.key) * MIX; if (n > 0 && !this.ask(a) || n > 1 && !this.ask(b) || n > 2 && !this.ask(d)) { for (int i = 0; i < this.opens; i++) this.open[i] = null; this.counts(at, -MISSED); return work(t, e, r, c, m); }
    int h = this.hash; h ^= h >>> 15; h *= MIX; h ^= h >>> 13; final long was = this.codes; final int opens = this.opens; final int p = place(h, r); if (this.at[p] != h && this.at[p + 1] == h) this.swap(p); final Answer k = this.at[p] == h ? this.all[p] : null;
    if (k != null && k.hash == h && k.of == of && k.control == way && k.was == was && (k.rows == null || this.rows(k.rows)) && (f == null ? k.in == null : f.same(k.in))) {
      this.may[0] = PARTS; if (Itself.same(k.a, a, this.may) && Itself.same(k.b, b, this.may) && Itself.same(k.c, d, this.may) && (k.then == 0 || apart(this.open, opens)) && (CHECK || t.costs(k.cost))) { // for tests, it's worked out once more, and that counts
        if (k.a != a) k.a = a; if (k.b != b) k.b = b; if (k.c != d) k.c = d; // the next one who asks has these objects sooner than the ones from before
        if (CHECK) return this.checks(t, e, r, c, m, k, opens); for (int i = 0; i < opens; i++) { if ((k.then & 1 << i) != 0) this.open[i].normalize(); this.open[i] = null; } this.counts(at, k.cost < 0 ? 16 : Math.min(k.cost, 1024) - FOUND); return k.text != null ? RecordValue.written(k.text, k.values, m.cm) : k.names != null ? new RecordValue(k.names, k.values, false, m.cm) : k.v;
      }
    }
    this.counts(at, -MISSED); final Names[] rows = this.rows(); return this.keeps(t, e, r, of, f, a, b, d, c, m, h, was, rows, opens == 0 ? null : this.opened(opens));
  }
  /** The records of the question that nobody has sorted yet. They don't stay in memory for it. */
  private RecordValue[] opened(final int n) { final RecordValue[] l = java.util.Arrays.copyOf(this.open, n); for (int i = 0; i < n; i++) this.open[i] = null; return l; }
  /** For tests: whether there is a name here whose value nobody has worked out yet. The first one who asks does that, and it counts for him, so the next time it can be less. */
  private static boolean late(final Context c) { for (Context x = c; x != null; x = x.next()) if (x.getValue() instanceof LazyValue && x.there() == null) return true; return false; }
  private Value checks(final Tool t, final Expr e, final Work r, final Context c, final Moment m, final Answer k, final int opens) {
    final RecordValue[] l = java.util.Arrays.copyOf(this.open, opens); final Value had = k.text != null ? RecordValue.written(k.text, k.values, m.cm) : k.names != null ? new RecordValue(k.names, k.values, false) : k.v; final int then = k.then, cost = k.cost, firsts = Forms.firsts; final long before = t.work(); final Value v = work(t, e, r, c, m); if (cost >= 0 && t.counted() && firsts == Forms.firsts && !late(c) && t.work() - before != cost) throw new IllegalStateException("another number of expressions was kept for " + e.node.getLocation() + ": " + cost + " and not " + (t.work() - before)); int now = 0; for (int i = 0; i < opens; i++) if (l[i].isNormalized()) now |= 1 << i; // while it is worked out, another answer can take this place. Nobody may compare them with `equals`: that sorts a record
    if (then != now || had.getClass() != v.getClass() || had.isNormalized() != v.isNormalized() || had instanceof RecordValue && !had.isNormalized() && !Names.alike(((RecordValue) had).text(), ((RecordValue) v).text()) || !Itself.same(had, v, new int[] {Integer.MAX_VALUE})) throw new IllegalStateException("another answer was kept for " + e.node.getLocation() + ": " + had + " and not " + v + ", " + then + " and not " + now); synchronized (Answers.class) { checked++; if (r instanceof Reads) loops++; else if (r != null) pieces++; if (t.young) soon++; } return v;
  }
  /** Works the call out, and keeps what comes out. `open`: the records in the arguments that nobody has sorted yet. With several workers another one can have sorted one of them in between, and nobody knows who it was: so then an answer is only kept if they all are as before. */
  @Apart private Value keeps(final Tool t, final Expr e, final Work r, final Object of, final Frame f, final Value a, final Value b, final Value d, final Context c, final Moment m, final int h, final long was, final Names[] rows, final RecordValue[] open) {
    final boolean late = CHECK && late(c); final int w = tlc2.output.MP.warned, firsts = Forms.firsts; final long before = t.work(); final Value v = work(t, e, r, c, m); if (w != tlc2.output.MP.warned) return v; final long cost = t.counted() && !(CHECK && (late || firsts != Forms.firsts)) ? t.work() - before : -1; UniqueString[] names = null; Names text = null; Value[] values = null;
    if (!Itself.settled(v)) {
      if (!(v instanceof RecordValue) || v.isNormalized()) return v; final RecordValue q = (RecordValue) v; names = q.names; values = q.values; text = q.text(); if (text == null && !this.ordered(q)) return v; for (final Value y : values) if (!Itself.settled(y)) return v; if (open != null) for (final RecordValue p : open) if (p == v || p.values == values) return v;
    }
    int then = 0; if (open != null) { for (int i = 0; i < open.length; i++) if (open[i].isNormalized()) then |= 1 << i; if (then != 0 && (!t.only || !apart(open, open.length))) return v; }
    final int p = place(h, r); this.swap(p); Answer k = this.all[p]; if (k == null) this.all[p] = k = new Answer(); /* the older one of the two goes */ k.of = of; k.in = f; k.a = a; k.b = b; k.c = d; k.v = names == null ? v : null; k.names = names; k.text = text; k.values = values;
    this.at[p] = k.hash = h; k.control = way(m); k.was = was; k.rows = rows; k.then = then; k.cost = cost < 0 || cost > 1 << 29 ? -1 : (int) cost; return v;
  }
}
