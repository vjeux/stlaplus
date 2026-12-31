package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Vect;
import tlc2.value.impl.*;

/**
 * The form of every variable, found from the specification alone, before there is any code. Init and Next run on descriptions of values instead of values, until nothing changes. A condition makes a description narrower, and an
 * assignment joins one into its variable. What comes out only decides how the words of a state are laid out: a value without a place is found when it is written, and then the forms get wider.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: how the cases of Next are followed, the limits by invariants and constraints, coming down again, and how
 * a description becomes a form, from src/infer.blood and docs/engine.md, section 2.
 */
final class Infer extends Guess {
  private static final long WORK = 30000000; private static final int MOST_SPLIT = 64, MOST_CASES = 256, MOST_SPREAD = 8;
  private final Tool tool; private final int vars; private int spread;
  /** What each variable can be in a state from which the search goes on; what a constraint has cut off, such a state is made and written, too; and what a claim of an invariant has cut off, such a state ends the run. */
  private D[] now, outside, beyond; /** What the invariants say with \in and \subseteq, what they say in all, and what the constraints allow. */ private D[] typed, limit, inside; private long[] changed; private long time;
  private static final class Case { SemanticNode e; Compiler.Scope c; long read = -1, at = -1, makes; } private final List<Case> cases = new ArrayList<>(); private D[] from;
  private Infer(Engine e) { super(e.comp); tool = e.tool; vars = TLCState.Empty.getVars().length; left = WORK; }

  /** The forms of all variables; null where nothing is known, and null as a whole if nothing came out. */
  static Shape[] of(Engine e) { Infer x = new Infer(e); try { try { x.search(); } catch (Enough y) { x.open(); } x.spent = x.left; x.left = WORK / 5; x.fuel = PLENTY; Shape[] r = x.forms(); e.keeps |= x.keeps; return r; } catch (Enough | Code.Ask | Terms.Full y) { return null; } catch (RuntimeException | StackOverflowError y) { Run.mine(y); return null; } finally { if (WHY) System.err.println("forms: " + (WORK - x.spent) + " units of work, " + x.cases.size() + " cases"); } }
  static final boolean WHY = Boolean.getBoolean("stla.compile.shapes");
  private D[] blank(D d) { D[] r = new D[vars]; Arrays.fill(r, d); return r; }

  // ---------------------------------------------------------------- actions

  /** Whether a variable has a value in some of the ways only: `x' = 1 \/ y' = 2`. What gives it a value behind that is a test for the others, so then it can be all that this says. */
  private boolean[] half;
  /** Several ways to go on: each begins with what is known here, and what they give is joined. */
  private final class Ways {
    final D[] c = cur, n = nxt; final int had = scene(); final boolean[] h = half; D[] all; boolean[] some; void next() { cur = c; nxt = n.clone(); half = h; dead = false; Infer.this.end(had); }
    void end() { if (!dead) { if (all == null) { all = nxt.clone(); some = half.clone(); } else for (int i = 0; i < vars; i++) { some[i] |= half[i] || all[i] == null != (nxt[i] == null); all[i] = all[i] == null ? nxt[i] : join(all[i], nxt[i]); } } dead = false; }
    void together() { cur = c; Infer.this.end(had); if (all == null) { nxt = n; half = h; dead = true; } else { nxt = all; half = some; } }
  }
  private void give(int i, D d) { if (d == null) { dead = true; return; } D x = nxt[i] == null || half[i] ? d : meet(nxt[i], d); if (x == null) { dead = true; return; } nxt = nxt.clone(); nxt[i] = x; if (half[i]) { half = half.clone(); half[i] = false; } }
  /** Follows an action, or an initial predicate, and leaves in `nxt` what the variables can be after it. */
  private Compiler.Scope walk(SemanticNode e, Compiler.Scope c) { if (dead) return c; if (++deep > DEEPEST) { deep--; return c; } spend(4); try { return step(e, c); } finally { deep--; } }
  private Compiler.Scope step(SemanticNode e, Compiler.Scope c) {
    if (e instanceof LabelNode) return walk(((LabelNode) e).getBody(), c); if (!initial && !primes(e, c)) return assume(e, c, true); if (e instanceof LetInNode) { walk(((LetInNode) e).getBody(), comp.lets((LetInNode) e, c)); return c; } if (e instanceof SubstInNode) { walk(((SubstInNode) e).getBody(), comp.subst(((SubstInNode) e).getSubsts(), c)); return c; } if (!(e instanceof OpApplNode)) return assume(e, c, true);
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = comp.lookup(a.getOperator(), c); if (v instanceof Compiler.Lazy) { walk(((Compiler.Lazy) v).expr, ((Compiler.Lazy) v).scope); return c; } if (!(v instanceof OpDefNode)) return assume(e, c, true); OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { walk(d.getBody(), call(d, args, c)); return c; } }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: for (ExprOrOpArgNode x : args) if (!dead) c = walk(x, c); return c;
      case OPCODE_dl: case OPCODE_lor: { Ways w = new Ways(); for (ExprOrOpArgNode x : args) { w.next(); walk(x, c); w.end(); } w.together(); return c; }
      case OPCODE_be: { List<Name> n = names(a); if (n == null) return assume(e, c, true); some(args[0], n, n.size() - 1, c); return c; }
      case OPCODE_bf: { List<Name> n = names(a); if (n == null) return assume(e, c, true); every(args[0], n, n.size() - 1, c); return c; }
      case OPCODE_ite: { Ways w = new Ways(); for (int i = 0; i < 2; i++) { w.next(); walk(args[i + 1], assume(args[0], c, i == 0)); w.end(); } w.together(); return c; }
      case OPCODE_case: { Ways w = new Ways(); for (ExprOrOpArgNode x : args) { ExprOrOpArgNode[] p = ((OpApplNode) x).getArgs(); w.next(); walk(p[1], p[0] == null ? c : assume(p[0], c, true)); w.end(); } w.together(); return c; }
      case OPCODE_implies: { Ways w = new Ways(); w.next(); assume(args[0], c, false); w.end(); w.next(); walk(args[1], assume(args[0], c, true)); w.end(); w.together(); return c; }
      case OPCODE_sa: { Ways w = new Ways(); w.next(); walk(args[0], c); w.end(); w.next(); same(args[1], c); w.end(); w.together(); return c; }
      case OPCODE_aa: case OPCODE_nop: walk(args[0], c); return c; case OPCODE_unchanged: same(args[0], c); return c;
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: {
        int i = initial ? comp.variable(args[0], c) : comp.primed(args[0], c); if (i < 0 || nxt[i] != null && !half[i]) return assume(e, c, true); D d = value(args[1], c); if (d == null) { dead = true; return c; } give(i, op == OPCODE_eq ? d : op == OPCODE_in ? each(d) : d.kind == ANY ? d : set(each(d), MANY, LISTED)); return c;
      }
      default: return assume(e, c, true);
    }
  }
  private void same(SemanticNode e, Compiler.Scope c) {
    int i = comp.variable(e, c); if (i >= 0) { give(i, from == null ? cur[i] : from[i]); return; } if (e instanceof LabelNode) { same(((LabelNode) e).getBody(), c); return; } if (!(e instanceof OpApplNode)) return;
    OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == OPCODE_tup) { for (ExprOrOpArgNode x : a.getArgs()) same(x, c); return; } if (op != 0) return; Object v = comp.lookup(a.getOperator(), c); if (v instanceof Compiler.Lazy) same(((Compiler.Lazy) v).expr, ((Compiler.Lazy) v).scope); else if (v instanceof OpDefNode) same(((OpDefNode) v).getBody(), comp.call((OpDefNode) v, a.getArgs(), c));
  }
  /** \E: few members are looked at one by one, more of them at once. */
  private void some(SemanticNode body, List<Name> n, int i, Compiler.Scope c) {
    if (i < 0) { walk(body, c); return; } D s = value(n.get(i).set, c), m = s == null ? null : each(s); if (m == null) { dead = true; return; } int k = count(m); Value[] l = k == 1 || spread > 1 || k > MOST_SPREAD ? null : list(m); if (l == null) { some(body, n, i - 1, bind(c, n.get(i), m)); return; }
    int o = spread; spread *= k; Ways w = new Ways(); for (Value v : l) { w.next(); some(body, n, i - 1, bind(c, n.get(i), know(v))); w.end(); } w.together(); spread = o;
  }
  /** \A holds for one member after the other, and each may give a variable its value. */
  private void every(SemanticNode body, List<Name> n, int i, Compiler.Scope c) {
    if (i < 0) { walk(body, c); return; } D s = value(n.get(i).set, c), m = s == null ? null : each(s); if (m == null) { if (s == null) dead = true; return; } Value[] l = s.kind == SAME && count(m) <= MOST_SPREAD ? list(m) : null; if (l != null) { for (Value v : l) if (!dead) every(body, n, i - 1, bind(c, n.get(i), know(v))); return; }
    Ways w = new Ways(); w.next(); every(body, n, i - 1, bind(c, n.get(i), m)); w.end(); w.next(); w.end(); w.together();
  }

  // ---------------------------------------------------------------- the search

  /** Takes Next apart into cases, one for each \/ and each member of a known set: only those that read what has changed are looked at again. */
  private void split(SemanticNode e, Compiler.Scope c, int spread) {
    boolean enough = cases.size() >= MOST_CASES; if (e instanceof LabelNode) { split(((LabelNode) e).getBody(), c, spread); return; } if (e instanceof LetInNode) { split(((LetInNode) e).getBody(), comp.lets((LetInNode) e, c), spread); return; } if (e instanceof SubstInNode) { split(((SubstInNode) e).getBody(), comp.subst(((SubstInNode) e).getSubsts(), c), spread); return; }
    if (e instanceof OpApplNode && !enough) {
      OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == OPCODE_dl || op == OPCODE_lor) { for (ExprOrOpArgNode x : a.getArgs()) split(x, c, spread); return; }
      if (op == 0 && deep < 100) { Object v = comp.lookup(a.getOperator(), c); if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && !comp.loops((OpDefNode) v)) { deep++; split(((OpDefNode) v).getBody(), comp.call((OpDefNode) v, a.getArgs(), c), spread); deep--; return; } }
      if (op == OPCODE_be) { List<Name> n = names(a); int had = cases.size(); if (n != null) { if (bounds(a.getArgs()[0], n, n.size() - 1, c, spread)) return; while (cases.size() > had) cases.remove(cases.size() - 1); } }
    }
    Case x = new Case(); x.e = e; x.c = c; cases.add(x);
  }
  private boolean bounds(SemanticNode body, List<Name> n, int i, Compiler.Scope c, int spread) {
    if (i < 0) { split(body, c, spread); return true; } if (!closed(n.get(i).set, c)) return false; D s = value(n.get(i).set, c), m = s == null ? null : each(s); if (m == null) return true; int k = count(m); if ((long) k * spread > MOST_SPLIT || cases.size() + k > MOST_CASES) return false; Value[] l = list(m); if (l == null) return false;
    for (Value v : l) if (!bounds(body, n, i - 1, bind(c, n.get(i), know(v)), spread * k)) return false; return true;
  }
  /** Where an invariant can say something about a part: functions with the domain that the initial states give them. */
  private D frame(D d) { D l = lift(d); if (l.kind != FCN || l.parts.length == 0) return any(); D[] p = new D[l.parts.length]; for (int i = 0; i < p.length; i++) p[i] = frame(l.parts[i]); D r = function(l.form, l.dom, p); r.loose = true; return r; }
  private interface Says { void at(); }
  private D[] says(D[] had, List<Says> l) { cur = had != null ? had.clone() : blank(null); if (had == null) for (int i = 0; i < vars; i++) cur[i] = now[i] == null ? any() : frame(now[i]); each = true; end(0); for (Says x : l) { D[] b = cur; int z = scene(); x.at(); if (dead) { dead = false; cur = b; end(z); } } each = false; end(0); return cur; }
  private D cut(D d, D[] limits, D[] rest, int i) { D less = meet(d, limits[i]); if (less != d) rest[i] = grow(rest[i], d, null); return less; }
  private D limited(int i, D d) { D t = d == null ? null : meet(d, typed[i]), g = t == null ? null : cut(t, limit, beyond, i); return g == null ? null : cut(g, inside, outside, i); }
  private void contribute(int i, D d) { if (d == null || d == now[i]) return; D less = limited(i, d); if (less == null) return; D r = grow(now[i], less, meet(limit[i], inside[i])); if (r != now[i] && !same(r, now[i])) { now[i] = r; changed[i] = ++time; } }
  private boolean outdated(Case c) { for (int i = 0; i < vars; i++) if (changed[i] > c.at && (c.read & bit(i)) != 0) return true; return false; }
  private void follow(Case c, D[] start) { end(0); read = 0; dead = false; primed = false; spread = 1; deep = 0; cur = start.clone(); nxt = blank(null); half = new boolean[vars]; fuel = PLENTY; walk(c.e, c.c); }

  private void search() {
    now = blank(null); outside = blank(null); beyond = blank(null); changed = new long[vars]; typed = limit = inside = blank(any()); cur = blank(any()); nxt = blank(null); half = new boolean[vars]; initial = true; Compiler.Scope s = Compiler.Scope.Empty; Vect<Action> init = tool.getInitStateSpec();
    for (int i = 0; i < init.size(); i++) walk(init.elementAt(i).pred, comp.scope(init.elementAt(i).con)); initial = false; if (dead) { dead = false; return; } for (int i = 0; i < vars; i++) now[i] = nxt[i] == null ? null : settled(nxt[i]);
    List<Says> inv = new ArrayList<>(), con = new ArrayList<>(); for (Action a : tool.getInvariants()) inv.add(() -> assume(a.pred, comp.scope(a.con), true)); for (ExprNode e : tool.getModelConstraints()) con.add(() -> assume(e, Compiler.Scope.Empty, true));
    types = true; typed = says(null, inv); types = false; limit = says(typed, inv); inside = says(null, con); D[] start = now.clone(); now = blank(null); for (int i = 0; i < vars; i++) contribute(i, start[i]);
    Action next = tool.getNextStateSpec(); if (next == null) return; split(next.pred, comp.scope(next.con), 1);
    for (int r = 1; r < 100; r++) {
      boolean again = false; round = r; for (Case c : cases) if (r == 1 || outdated(c)) { again = true; long t = time; D[] had = now; follow(c, now); D[] was = had.clone(); c.read = read; for (int i = 0; i < vars && !dead; i++) { if (nxt[i] != was[i]) c.makes |= bit(i); contribute(i, nxt[i]); } dead = false; c.at = t; } if (!again) break;
    }
    done = true; for (int i = 0; i < 3 && down(start); i++) { }
  }
  private boolean done; private long spent;
  /** All work is used up: what a case that is out of date can change can be anything, and what such a case hands on to. */
  private void open() { if (done) return; long o = cases.isEmpty() ? -1 : 0, b; do { b = o; for (Case c : cases) if ((c.read & o) != 0 || outdated(c)) o |= c.makes == 0 ? -1 : c.makes; } while (o != b); for (int i = 0; i < vars; i++) if ((o & bit(i)) != 0) now[i] = any(); from = null; }

  // What grew for too long was taken to have no end, and that is often too much: x' = (x + 1) % 8 grows for eight rounds. One more pass from what was found gives only what a step can still make of it.
  private static boolean runs(D d) { if (d == null) return false; if (d.kind == NUM) return unbounded(d); if (d.kind == SET || d.kind == SEQ) return d.most >= MANY || runs(d.e); if (d.kind == FCN) for (D p : d.parts) if (runs(p)) return true; return false; }
  private D marked(D d) { if (d == null || d.kind == ANY) return d; D r = copy(d); r.marked = true; if (d.kind == FCN) { r.parts = d.parts.clone(); for (int i = 0; i < r.parts.length; i++) r.parts[i] = marked(r.parts[i]); } return r; }
  private static boolean unsure(D d) { if (d.kind == ANY) return true; if (d.kind == FCN) for (D p : d.parts) if (unsure(p)) return true; return false; }
  /** Joins what a step gives into `a`, but not what it left as it was. */
  private D added(D a, D d, D old) {
    if (d == null || d == old && !unsure(d)) return a; if (a == null) return settled(d); D p = lift(a), q = lift(d), o = lift(old); if (p.kind != FCN || q.kind != FCN || o.kind != FCN || p.form != q.form || o.form != p.form || !over(p, q) || !over(o, p)) return join(a, d);
    D r = function(p.form, p.dom, p.parts.clone()); for (int i = 0; i < r.parts.length; i++) r.parts[i] = added(p.parts[i], q.parts[i], o.parts[i]); return r;
  }
  /** With the sizes that sets and sequences had at first, which a guess starts from. */
  private D since(D d, D old) { D p = lift(old); if (d.kind != p.kind) return d; if (d.kind == NUM && unbounded(d) && p.first == 1 || (d.kind == SET || d.kind == SEQ) && d.most >= MANY) { D r = copy(d); r.first = p.first; return r; } if (d.kind != FCN || d.form != p.form || !over(d, p)) return d; D r = function(d.form, d.dom, d.parts.clone()); for (int i = 0; i < r.parts.length; i++) r.parts[i] = since(d.parts[i], p.parts[i]); return r; }
  private boolean down(D[] start) {
    boolean some = false; for (D d : now) some |= runs(d); if (!some) return false; from = new D[vars]; for (int i = 0; i < vars; i++) from[i] = marked(now[i]); D[] out = outside, over = beyond; outside = blank(null); beyond = blank(null); D[] less = new D[vars];
    try { for (int i = 0; i < vars; i++) less[i] = limited(i, start[i]); for (Case c : cases) { follow(c, from); for (int i = 0; i < vars && !dead; i++) if (nxt[i] != null) less[i] = added(less[i], limited(i, nxt[i]), from[i]); dead = false; } } catch (Enough e) { outside = out; beyond = over; throw e; } finally { from = null; }
    boolean better = false; for (int i = 0; i < vars; i++) if (less[i] != null) { better |= runs(now[i]) && !runs(less[i]); now[i] = since(less[i], now[i]); } return better;
  }

  // ---------------------------------------------------------------- from a description to a form

  private static final int GUESSED = 4;
  /** Whether a variable can have a set that TLC keeps as it was written, see `Terms.kept`. */ private boolean keeps;
  /**
   * A state that breaks a claim of an invariant gets room, too, if a state takes no more words then: else all would begin again only to report it. In blood-tla a guess gets twice the room in the same way. Here it doesn't: each place of a sequence is more code wherever somebody reads or writes it, and of 555 public models that got it, three needed it. One that is too small grows when a value shows it, see `Shape.wider`.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `make_roots` and `roomier`, from src/infer.blood.
   */
  private Shape[] forms() {
    Shape[] r = new Shape[vars]; D[] all = new D[vars]; for (int i = 0; i < vars; i++) { all[i] = outside[i] == null ? now[i] : join(now[i], outside[i]); r[i] = all[i] == null ? null : shape(all[i], limit[i]); }
    long least = Shape.place(r); for (int i = 0; i < vars; i++) if (all[i] != null && beyond[i] != null) roomier(r, i, join(all[i], beyond[i]), least);
    if (WHY) for (int i = 0; i < vars; i++) System.err.println("form of " + TLCState.Empty.getVars()[i].getName() + ": " + show(r[i]) + (r[i] == null ? "   " + say(all[i]) + "   now " + say(now[i]) + ", limit " + say(limit[i]) : "")); return r;
  }
  private void roomier(Shape[] r, int i, D d, long least) { Shape old = r[i], s = shape(d, limit[i]); if (old == null || s == null || held(s) > held(old)) return; r[i] = s; if (Shape.place(r) > least) r[i] = old; }
  /** How many parts are numbers of values. */
  private static int held(Shape s) { if (s == null) return 0; if (s.kind != Shape.FCN) return s.kind == Shape.ANY ? 1 : 0; int n = 0; for (Shape p : s.parts) n += held(p); return n; }
  private static Shape kind(int k) { return new Shape(k); }
  /** Places that are alike have one form together: then all of them get room if one of them needs it, see `Shape.grow`. */
  private final Shape numbers = kind(Shape.INT), truths = kind(Shape.BOOL); private final Map<Value[], Shape> ones = new IdentityHashMap<>();
  private final Map<Long, Shape> ranges = new HashMap<>();
  private Shape ranged(long lo, long hi) { return lo == LOWEST && hi == HIGHEST ? numbers : ranges.computeIfAbsent(lo << 32 ^ hi & 0xffffffffL, k -> Shape.number(lo, hi)); }
  /**
   * A range without an end gets 8 bits, unless there was a larger number already: then 32. Every next state is tested for it, and one with a number outside of that shows that it was too small.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `numbered_shape`, from src/infer.blood.
   */
  private Shape numbered(D d) { boolean low = d.lo == LOWEST, high = d.hi == HIGHEST; return !low && !high ? ranged(d.lo, d.hi) : d.first == 1 ? numbers : d.lo >= 0 && d.lo <= 255 ? ranged(0, 255) : (low || d.lo >= -128) && (high || d.hi <= 127) ? ranged(-128, 127) : numbers; }
  private Shape one(Value[] l) { for (Value v : l) if (Shape.wide(v)) return null; Shape s = atom(l); if (s != null) return s; Value[] f = sort(Arrays.asList(l)); if (f == null || f.length == 0) return null; f = terms.lists.of(f).list; s = ones.get(f); if (s == null) { s = new Shape(Shape.ONE); s.list = f; ones.put(f, s); } return s; }
  /** Booleans are words of their own; numbers stay numbers, the row has as few bits for them. */
  private Shape atom(Value[] l) { boolean b = true, n = true; for (Value v : l) { b &= v instanceof BoolValue; n &= v instanceof IntValue; } if (b) return truths; if (!n) return null; long lo = HIGHEST, hi = LOWEST; for (Value v : l) { lo = Math.min(lo, ((IntValue) v).val); hi = Math.max(hi, ((IntValue) v).val); } return ranged(lo, hi); }
  /** Whether the form of a part is not known. */
  private static boolean open(Shape s) { if (s == null) return true; if (s.kind == Shape.FCN || s.kind == Shape.SEQ) for (Shape p : s.parts) if (open(p)) return true; return false; }
  /** The same with the forms that the values had so far, where nothing is known. */
  static Shape mix(Shape g, Shape l) { if (g == null) return l; if (!open(g)) return g; if (g.kind != Shape.FCN || l.kind != Shape.FCN || g.form != l.form || !V2.same(g.list, l.list)) return l; Shape r = new Shape(Shape.FCN); r.form = g.form; r.list = g.list; r.parts = new Shape[g.parts.length]; for (int i = 0; i < r.parts.length; i++) r.parts[i] = mix(g.parts[i], l.parts[i]); return r; }
  /** The form for all values that a description allows. null: it only gets one from the values that come. */
  private Shape shape(D d, D limit) {
    if (d == null) return null; if (d.kind == SAME && !d.lazy) { D l = lift(d); if (l.kind == FCN && l.parts.length == 0 || l.kind == SET && l.e == null) return Shape.of(d.v); if (l.kind != FCN && l.kind != SET) return one(new Value[] {d.v}); } D l = lift(d);
    switch (l.kind) {
      case LIST: return one(l.list); case NUM: return numbered(l);
      case FCN: { if (l.parts.length == 0) return null; boolean s = limit != null && limit.kind == FCN && limit.form == l.form && terms.lists.same(limit.dom, l.dom); Shape r = kind(Shape.FCN); r.form = l.form; r.list = l.dom; r.parts = new Shape[l.parts.length]; boolean some = false; for (int i = 0; i < r.parts.length; i++) some |= (r.parts[i] = shape(l.parts[i], s ? limit.parts[i] : null)) != null; return some ? r : null; }
      case SET: { if (l.how == INTERVAL) return kind(Shape.RANGE); if (l.e == null) return null; if ((l.how & WRITTEN) != 0 && NUMBERS) keeps = true; if (l.how != LISTED) return number(); Value[] x = l.e.kind == NUM && unbounded(l.e) ? null : list(l.e); if (x == null) { Shape q = sets(l, limit); return q == null ? number() : q; } Value[] y = terms.lists.good(x); if (y == null) return number(); Shape r = kind(Shape.SET); r.list = y; return r; }
      case SEQ: { if (l.e == null || l.most == 0) return null; int n = l.most < MANY ? l.most : limit != null && limit.kind == SEQ && limit.most < MANY ? limit.most : Math.max(GUESSED, l.first); Value[] x = l.e.kind == NUM || l.e.kind == ANY ? null : list(l.e); Shape e = x != null && lift(l.e).kind != SET ? one(x) : shape(l.e, null); if (e == null) return null; if (!Shape.row(n, e)) return number(); Shape r = kind(Shape.SEQ); r.parts = new Shape[n]; Arrays.fill(r.parts, e.element()); return r; }
      case ANY: return number();
      default: return null;
    }
  }
  /**
   * Where so many values are possible that no other form has room for them, the number of the value is there from the start. A form that is learned from the first states would grow with nearly each new value, and all code would be made again each
   * time.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `HELD` where the analysis finds nothing else, from src/infer.blood and docs/engine.md, section 2.
   */
  private static Shape number() { return NUMBERS ? kind(Shape.ANY) : null; }
  private static final boolean NUMBERS = !"false".equals(System.getProperty("stla.compile.numbers"));
  private static final boolean SETS = !"false".equals(System.getProperty("stla.compile.sets"));
  /** The form for a set of sets, if each of them has a bit for each member. How many there are is a guess where nothing says it, as for sequences: a larger set needs another form. */
  private Shape sets(D l, D limit) {
    D e = lift(l.e); if (!SETS || e.kind != SET || e.how != LISTED || e.e == null || e.e.kind == NUM && unbounded(e.e)) return null; Value[] x = list(e.e); if (x == null || x.length > V.EACH || !Shape.all(x)) return null; for (Value v : x) if (Shape.wide(v)) return null; x = terms.lists.good(x);
    int n = l.most < MANY ? l.most : limit != null && limit.kind == SET && limit.most < MANY ? limit.most : Math.max(GUESSED, l.first); return x == null || !Shape.room(n, x.length) ? null : Shape.few(x, n);
  }
  static String show(Shape s) {
    if (s == null) return "unknown"; switch (s.kind) { case Shape.INT: return !s.bounded() ? "number" : (s.lo == LOWEST ? "" : s.lo) + ".." + (s.hi == HIGHEST ? "" : s.hi); case Shape.BOOL: return "boolean"; case Shape.STR: return "string"; case Shape.MOD: return "model value"; case Shape.HELD: return "held"; case Shape.LOOSE: return "set, " + s.list.length + " bits, not listed, of " + s.from.length; case Shape.ANY: return "any"; case Shape.RANGE: return "interval"; case Shape.ONE: return "one of " + s.list.length; case Shape.SET: return "bits " + s.list.length; case Shape.SETS: return "at most " + s.most + " x bits " + s.list.length; case Shape.SEQ: return "sequence of " + s.parts.length + " x " + show(s.parts.length == 0 ? null : s.parts[0]); }
    StringBuilder b = new StringBuilder("("); String last = null; int n = 0; for (int i = 0; i <= s.parts.length; i++) { String x = i < s.parts.length ? show(s.parts[i]) : null; if (x != null && x.equals(last)) { n++; continue; } if (last != null) b.append(b.length() > 1 ? ", " : "").append(n > 1 ? n + " x " : "").append(last); last = x; n = 1; } return b.append(")").toString();
  }
}
