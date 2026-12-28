package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.tool.impl.QuietTool;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What the value of an expression can be, and what is left of the variables if a condition holds, on {@link Descriptions}. A mistake here costs time and never an answer: a value that has no place in a row is found when it is written.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: how expressions, calls, recursion and conditions are walked, from src/infer.blood and docs/engine.md, section 2.
 */
class Guess extends Descriptions implements ToolGlobals {
  final Compiler comp; final QuietTool quiet; final int id;
  /** What is known of the variables in this state, and in the next or initial one that is being made: null without a value yet. */
  D[] cur, nxt; boolean primed, initial, dead; /** The variables that were read. */ long read; int deep; static final int DEEPEST = 1000;
  /** How much more may be looked at for a condition. Below 0 everything is any value, and nothing is kept. */
  int fuel = PLENTY; static final int PLENTY = 1 << 30; /** Whether a condition said less than it means. */ private boolean vague;
  /** Whether \A is followed for each member, and whether only x \in S and x \subseteq S count: both for invariants. */
  boolean each, types; private int assuming;
  Guess(Compiler c) { super(c.terms); comp = c; quiet = new QuietTool(c.tool); quiet.rough = true; id = c.id; }
  static long bit(int i) { return 1L << Math.min(i, 62); }
  @Override Value elementsOf(Value s) { return quiet.of(s); }
  D variable(int i) { if (primed || initial) return nxt[i]; read |= bit(i); return cur[i]; }

  // ---------------------------------------------------------------- what reads no variable

  /** What there is to say of an expression, or of a definition, before anybody looks at it in a scope. It is found once for each, and most questions are about bits: see `Compiler.Scope`. */
  private static final class Node {
    /** The names that it needs from outside, a bit for each, and whether they are looked at in another state than this one. */
    final SymbolNode[] names; final long[] bits; final boolean[] then; final boolean strange; /** Whether some name is looked at in another state. */ final boolean later;
    /** The bits of all names, of the variables, and of those variables that are looked at in another state. */ final long all, vars, late;
    /** What is known of it if none of its names is bound; `done`: somebody has asked. */ D is; boolean done;
    /** Which operator of TLA+ it applies, or 0; else the bit of the name, and what it stands for if it is not bound. */ int op = -1; long bit; Object top;
    List<Name> bound; Fields fields;
    Node(Compiler.Uses u) {
      strange = u.strange; int k = u.names.size(); names = new SymbolNode[k]; bits = new long[k]; then = new boolean[k]; long a = 0, v = 0, l = 0; boolean t = (u.others & ~Compiler.NOW) != 0; int i = 0;
      for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) { SymbolNode n = names[i] = x.getKey(); long b = bits[i] = Compiler.Scope.bit(n); boolean y = then[i++] = x.getValue() != Compiler.NOW; a |= b; t |= y; if (n.getKind() == ASTConstants.VariableDeclKind) { v |= b; if (y) l |= b; } } all = a; vars = v; late = l; later = t;
    }
  }
  private Node[] nodes = new Node[1024];
  private Node node(SemanticNode e) {
    int i = e.getUid(); if (i >= nodes.length) nodes = Arrays.copyOf(nodes, Math.max(i + 1, 2 * nodes.length)); Node n = nodes[i]; return n != null ? n : (nodes[i] = new Node(e instanceof OpDefNode ? comp.uses((OpDefNode) e) : comp.uses(e)));
  }
  /** The same for an operator that is applied. */
  private Node node(OpApplNode e) { Node n = node((SemanticNode) e); if (n.op < 0) { n.op = BuiltInOPs.getOpCode(e.getOperator().getName()); n.bit = Compiler.Scope.bit(e.getOperator()); } return n; }
  /** What the operator of an expression stands for, as `Compiler.lookup` says it. */
  private Object stands(OpApplNode e, Node u, Compiler.Scope c) { Object v = c.lookup(e.getOperator(), u.bit); if (v != null) return v; if (u.top == null) u.top = comp.lookup(e.getOperator(), Compiler.Scope.Empty); return u.top; }
  /** What is known of an argument or a definition. */
  private static final class Memo { Guess by; /** Whether it needs a name that is not known, or a variable; whether it looks at the next state: 1 yes, 2 no. */ byte closed, later; Found found; }
  /** Its description, what was read for that, what the variables were then, and on which conditions it depends: see `on`. The one behind it was found earlier. */
  private static final class Found { final D d; final long read, on; final D[] cur; final int depth, scene; Found older; Found(D d, long read, D[] cur, long on, int depth, int scene, Found older) { this.d = d; this.read = read; this.cur = cur; this.on = on; this.depth = depth; this.scene = scene; this.older = older; } }
  private Memo memo(Compiler.Lazy z) { if (z.note instanceof Memo && ((Memo) z.note).by == this) return (Memo) z.note; Memo m = new Memo(); m.by = this; z.note = m; return m; }
  /** Whether everything is known that it needs: then TLC's evaluator can work it out. */
  boolean closed(SemanticNode e, Compiler.Scope c) { return closed(node(e), c, 0); }
  private boolean closed(Node u, Compiler.Scope c, int d) {
    if (u.strange || d > 40) return false; spend(2); if ((u.vars & ~c.all) != 0) return false; if ((u.all & c.all) == 0) return true; spend(u.names.length);
    for (int i = 0; i < u.names.length; i++) {
      SymbolNode n = u.names[i]; Object v = c.lookup(n, u.bits[i]); if (v == null) { if (n.getKind() == ASTConstants.VariableDeclKind) return false; continue; } if (v instanceof D) { if (!known((D) v)) return false; }
      else if (v instanceof Compiler.Lazy) { if (!closed((Compiler.Lazy) v, d)) return false; } else if (v instanceof OpDefNode) { if (v != n && !closed(node((OpDefNode) v), c, d + 1)) return false; } else if (v instanceof V && !(v instanceof V.Known)) return false;
    } return true;
  }
  private boolean closed(Compiler.Lazy z, int d) { Memo m = memo(z); if (m.closed == 0) m.closed = (byte) (closed(node(z.expr), z.scope, d + 1) ? 1 : 2); return m.closed == 1; }
  /** Whether something looks at the next state. */
  private boolean primes(Compiler.Lazy z) { Memo m = memo(z); if (m.later == 0) { m.later = 1; m.later = (byte) (primes(z.expr, z.scope) ? 1 : 2); } return m.later == 1; }
  boolean primes(SemanticNode e, Compiler.Scope c) {
    Node u = node(e); if (u.strange || (u.late & ~c.all) != 0) return true; if ((u.all & c.all) == 0) return false;
    for (int i = 0; i < u.names.length; i++) { SymbolNode n = u.names[i]; Object v = c.lookup(n, u.bits[i]); if (v == null ? u.then[i] && n.getKind() == ASTConstants.VariableDeclKind : v instanceof Compiler.Lazy ? u.then[i] || primes((Compiler.Lazy) v) : v instanceof OpDefNode && v != n && node((OpDefNode) v).later) return true; } return false;
  }
  /**
   * The names of a scope for TLC's evaluator. `made` has the scopes and arguments that are there already: all arguments of a call stand in the same scope, so without it a call inside of a call would take twice the work for two arguments, and
   * again twice for each further one.
   */
  private Context context(Compiler.Scope c, int d, Map<Object, Object> made) {
    if (d > 60) throw new QuietError(); Context there = (Context) made.get(c); if (there != null) return there; List<Compiler.Scope> l = new ArrayList<>(); for (Compiler.Scope s = c; s != Compiler.Scope.Empty && s.next != null; s = s.next) l.add(s); Context r = Context.Empty; spend(l.size());
    for (int i = l.size() - 1; i >= 0; i--) { Compiler.Scope s = l.get(i); if (s.name == null) continue; Object v = s.value; if (v instanceof D) { if (!known((D) v)) continue; v = ((D) v).v; } else if (v instanceof V.Known) v = ((V.Known) v).v; else if (v instanceof V) continue; else if (v instanceof Compiler.Lazy) { Compiler.Lazy z = (Compiler.Lazy) v; if (!closed(z, 0)) continue; v = made.get(z); if (v == null) made.put(z, v = new LazyValue(z.expr, context(z.scope, d + 1, made), CostModel.DO_NOT_RECORD)); } r = r.cons(s.name, v); } made.put(c, r); return r;
  }
  private static final class QuietError extends RuntimeException { QuietError() { super("too deep", null, false, false); } }
  /** TLC's value of something that reads no variable; null if it fails or takes too long. */
  private Value work(SemanticNode e, Compiler.Scope c) {
    int steps = (int) Math.min(20000, left / 16); spend(50); if (steps < 100) return null;
    try { Value v = quiet.value(e, context(c, 0, new IdentityHashMap<>()), TLCState.Empty, TLCState.Empty, steps, EvalControl.Clear, null, null); if (v instanceof FcnLambdaValue) v = v.toFcnRcd(); return v; } catch (Enough x) { throw x; } catch (RuntimeException | StackOverflowError x) { return null; } finally { spend(4L * Math.max(0, steps - Math.max(0, quiet.left()))); quiet.filled(); }
  }
  /** The same as a description, null if there is none. Small sets are listed. */
  private D constant(OpApplNode e, Compiler.Scope c) {
    Node u = node(e); boolean free = true; if ((u.all & c.all) != 0) for (int i = 0; i < u.names.length; i++) free &= c.lookup(u.names[i], u.bits[i]) == null; if (free && u.done) return u.is;
    Value v = work(e, c); D d = v == null ? null : small(know(v)); if (d != null && d.kind == ANY) d = null; if (free) { u.done = true; u.is = d; } return d;
  }
  D small(D d) { if (d == null || !d.lazy || !ours(d.v)) return d; D m = members(d.v); if (m == null || count(m) > LONGEST) return d; try { quiet.allow(20000); Value v = d.v.toSetEnum(); if (v == null) return d; D x = know(v); return x.kind == ANY ? d : written(x); } catch (RuntimeException | StackOverflowError e) { return d; } }

  /** Whether a set may be listed here: not one of TLC's own objects, which would notice it, and conditions only by the quiet evaluator, which stops after some steps. */
  private boolean ours(Value v) {
    if (v instanceof SetPredValue) return ((SetPredValue) v).tool == quiet && ours(((SetPredValue) v).inVal); if (v instanceof SetCupValue) return ours(((SetCupValue) v).set1) && ours(((SetCupValue) v).set2); if (v instanceof SetCapValue) return ours(((SetCapValue) v).set1) && ours(((SetCapValue) v).set2); if (v instanceof SetDiffValue) return ours(((SetDiffValue) v).set1) && ours(((SetDiffValue) v).set2);
    if (v instanceof UnionValue) return ours(((UnionValue) v).set); if (v instanceof SubsetValue) return !(v instanceof KSubsetValue) && ours(((SubsetValue) v).set); if (v instanceof SetOfFcnsValue) return ours(((SetOfFcnsValue) v).domain) && ours(((SetOfFcnsValue) v).range); if (v instanceof SetOfRcdsValue) return ours(((SetOfRcdsValue) v).values); if (v instanceof SetOfTuplesValue) return ours(((SetOfTuplesValue) v).sets); if (v instanceof SetEnumValue) return ours(elements(v)); return Compiler.plain(v);
  }
  private boolean ours(Value[] l) { if (l.length > LONGEST) return false; for (Value v : l) if (!ours(v)) return false; return true; }
  /** What a name stands for that TLC has worked out before the search. */
  private D named(Value v, SymbolNode n) { D d = names.get(v); if (d != null) { spend(1); return d; } if (Compiler.plain(v)) return know(v); Value w = own(v, n); names.put(v, d = w == v ? know(w) : small(know(w))); return d; }
  private final Map<Value, D> names = new IdentityHashMap<>();
  /** The same value made again: TLC's own object stays as it is. */
  private Value own(Value v, SymbolNode n) { try { quiet.allow(20000); Value w = quiet.own(n, 20000); quiet.filled(); return w; } catch (RuntimeException | StackOverflowError e) { Value w = tlc2.value.impl.Filled.copy(v); return w == null ? v : w; } }

  // ---------------------------------------------------------------- expressions

  /**
   * While a body that uses itself is looked at, a call of it only gives what is known so far. What follows from that must not be taken for the final answer. So each round of such a body is a scene of its own, and what was found in it only holds as
   * long as it is open. A condition that makes a name narrower begins one, too, see `narrower`, and whoever has looked at one of several ways ends all that have begun there.
   *
   * Ported from blood-tla, see above: `new_scene` and `leave_scenes`. There all that is found in a scene ends with it. Here only what depends on it does: else what does not is looked at again after each condition, and that goes on in the names that it
   * uses.
   */
  private int[] scenes = new int[16]; private int open, last;
  /** The scenes on which it depends what is looked at now: a bit for each by its place in `scenes`, the first one is bit 1, and bit 63 is for all from there on. */
  private long on; private static long at(int depth) { return 1L << Math.min(depth, 63); }
  private Found found(D d, long read, D[] cur, long on, Found older) { int k = 63 - Long.numberOfLeadingZeros(on); if (on == 0) k = 0; else if (k == 63) k = open; return new Found(d, read, cur, on, k, k == 0 ? 0 : scenes[k - 1], older); }
  private boolean holds(Found f) { return f.depth == 0 || f.depth <= open && scenes[f.depth - 1] == f.scene; }
  /** So many are kept for each name. */
  private static final int KEEPS = 4;
  /** The latest one that holds. Those whose scene is over are never needed again. */
  private Found known(Memo m) { int n = 0; for (Found f = m.found, o = null; f != null; f = f.older) { if (!holds(f) || ++n > KEEPS) { if (o == null) m.found = f.older; else o.older = f.older; continue; } if (same(f.read, f.cur)) return f; o = f; } return null; }
  private void begin() { if (open == scenes.length) scenes = Arrays.copyOf(scenes, open * 2); scenes[open++] = ++last; }
  /** Whoever began a scene ends it: what comes out does not depend on it any more. */
  final void end(int to) { if (open > to) open = to; if (to < 63) on &= at(to + 1) - 1; }
  final int scene() { return open; }
  private boolean same(long mask, D[] then) { if (then == cur) return true; for (int i = 0; i < cur.length; i++) if ((mask & bit(i)) != 0 && cur[i] != then[i]) return false; return true; }
  D lazy(Compiler.Lazy z) {
    if (primed || initial || primes(z)) return value(z.expr, z.scope); Memo m = memo(z); Found f = known(m); if (f != null) { read |= f.read; on |= f.on; return f.d; }
    long r = read, o = on; read = 0; on = 0; D[] then = cur; D d = value(z.expr, z.scope); if (fuel >= 0) m.found = found(d, read, then, on, m.found); read |= r; on |= o; return d;
  }
  /** What the value of an expression can be; null if it has none. */
  D value(SemanticNode e, Compiler.Scope c) {
    fuel--; spend(8); if (fuel < 0) return any(); if (++deep > DEEPEST) { deep--; return any(); }
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: return apply((OpApplNode) e, c);
        case ASTConstants.LabelKind: return value(((LabelNode) e).getBody(), c);
        case ASTConstants.LetInKind: return value(((LetInNode) e).getBody(), comp.lets((LetInNode) e, c));
        case ASTConstants.SubstInKind: return value(((SubstInNode) e).getBody(), comp.subst(((SubstInNode) e).getSubsts(), c));
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return written(e);
        case ASTConstants.AtNodeKind: { Object v = c.lookup(EXCEPT_AT); return v instanceof D ? (D) v : v == null ? any() : null; }
        default: return any();
      }
    } finally { deep--; }
  }
  /** A number or a string that stands in the specification. */
  private D written(SemanticNode e) { Node u = node(e); if (!u.done) { u.is = know((Value) e.getToolObject(id)); u.done = true; } return u.is; }
  private D apply(OpApplNode e, Compiler.Scope c) {
    ExprOrOpArgNode[] args = e.getArgs(); SymbolNode n = e.getOperator(); Node u = node(e); int op = u.op; Object v = null;
    if (op == 0) {
      v = stands(e, u, c); if (v instanceof D) return (D) v; if (v instanceof Compiler.Lazy) return lazy((Compiler.Lazy) v); if (v == n && n.getKind() == ASTConstants.VariableDeclKind) return variable(n.getName().getVarLoc());
      if (v instanceof V) return v instanceof V.Known ? know(((V.Known) v).v) : any(); if (v instanceof Value && !(v instanceof OpValue)) return named((Value) v, n);
    }
    if (op != OPCODE_enabled && op != OPCODE_unchanged && closed(u, c, 0)) { D d = op != OPCODE_sso || worth(e, c) ? constant(e, c) : null; if (d != null) return d; }
    if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { Compiler.Scope r = around(d, args, c); return enter(d.getBody(), call(d, args, c, r), d.getParams(), r); } }
    return op == 0 ? v instanceof OpValue ? java(QuietTool.method(v), args, c) : any() : builtin(op, e, args, c);
  }
  /**
   * What the body of an operator can see besides its arguments. TLC lets it see all names that are bound where it is called, and with them a body stands in a list of names that gets longer with each call in a call. But most see none of them.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `open_call` and `around`, from src/infer.blood.
   */
  private Compiler.Scope around(OpDefNode d, ExprOrOpArgNode[] args, Compiler.Scope c) {
    if (c == Compiler.Scope.Empty) return c; for (ExprOrOpArgNode x : args) if (x instanceof OpArgNode) return c; Node u = node(d); if ((u.all & c.all) != 0) for (int i = 0; i < u.names.length; i++) if (c.lookup(u.names[i], u.bits[i]) != null) return c; return Compiler.Scope.Empty;
  }
  private Compiler.Scope call(OpDefNode d, ExprOrOpArgNode[] args, Compiler.Scope c, Compiler.Scope around) { FormalParamNode[] p = d.getParams(); Compiler.Scope r = around; for (int i = 0; i < args.length; i++) r = r.cons(p[i], comp.argument(args[i], c, true)); return r; }
  Compiler.Scope call(OpDefNode d, ExprOrOpArgNode[] args, Compiler.Scope c) { return call(d, args, c, around(d, args, c)); }
  /** A filter of a large set would be worked out for each member. */
  private boolean worth(OpApplNode e, Compiler.Scope c) { D s = value(e.getBdedQuantBounds()[0], c); return s != null && count(each(s)) <= LONGEST; }

  /** A body that uses itself, while it is looked at: what it can give so far, and what its calls pass. */
  private static final class Call { SemanticNode body; Compiler.Scope scope; FormalParamNode[] params; D gives; D[] args; boolean again, more; int round; /** The place of its scene. */ int depth; }
  private final List<Call> active = new ArrayList<>();
  private D widened(D a, D b, int times) { return a == null ? b : times < 4 ? either(a, b) : grow(a, b, null); }
  private D meaning(FormalParamNode p, Compiler.Scope s) { Object v = s.lookup(p); return v instanceof D ? (D) v : v instanceof Compiler.Lazy ? lazy((Compiler.Lazy) v) : null; }
  /**
   * What a call gave, for the body, what is known of each argument, and what the variables were that were read. So an operator is looked at once for the same arguments. Without this, operators that call each other several times take twice the work, or
   * more, for each level. It only counts if nothing in it used a body further out that is still looked at: what follows from the unfinished answer of that is not the last word.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `memory_slot`, `remembered`, `remember` and `REACHED`, from src/infer.blood.
   */
  private static final class Gave { SemanticNode body; D[] args; long read; D[] cur; D d; } private static final int SLOTS = 4096, PARAMS = 8; private final Gave[] gave = new Gave[SLOTS];
  /** The outermost body still looked at whose unfinished answer was used. */ private int reached = Integer.MAX_VALUE;
  private int slot(SemanticNode b, D[] args) { int h = b.getUid(); for (D d : args) h = (h ^ h >>> 15) * 1000003 + hash(d); return (h ^ h >>> 17) & SLOTS - 1; }
  /** What is known of the arguments; null if one of them is an operator, if the body sees names from around it, or if it looks at the next state. */
  private D[] given(SemanticNode b, Compiler.Scope s, FormalParamNode[] p, Compiler.Scope rest) {
    if (rest != Compiler.Scope.Empty || initial || primed || p.length > PARAMS || cur.length > 62) return null; Node u = node(b); if (u.strange || u.later) return null;
    D[] r = new D[p.length]; for (int i = 0; i < r.length; i++) { Object v = s.lookup(p[i]); if (!(v instanceof D || v instanceof Compiler.Lazy)) return null; r[i] = meaning(p[i], s); } return r;
  }
  private boolean alike(D[] a, D[] b) { for (int i = 0; i < a.length; i++) if (!one(a[i], b[i])) return false; return true; }
  private D enter(SemanticNode b, Compiler.Scope s, FormalParamNode[] p, Compiler.Scope rest) {
    for (int j = active.size() - 1; j >= 0; j--) if (active.get(j).body == b) {
      Call k = active.get(j); reached = Math.min(reached, j);
      k.again = true; on |= at(k.depth); for (int i = 0; i < p.length; i++) { Object v = s.lookup(p[i]); if (!(v instanceof D || v instanceof Compiler.Lazy)) continue; D was = k.args[i], first = was == null ? meaning(p[i], k.scope) : was, now = widened(first, meaning(p[i], s), k.round); if (now != was) { k.args[i] = now; if (was == null || !same(now, first)) k.more = true; } } return k.gives;
    }
    D[] have = given(b, s, p, rest); int slot = have == null ? 0 : slot(b, have); Gave g = have == null ? null : gave[slot]; if (g != null && g.body == b && alike(g.args, have) && same(g.read, g.cur)) { read |= g.read; return g.d; }
    Call k = new Call(); k.body = b; k.scope = s; k.params = p; k.args = new D[p.length]; active.add(k); int old = round, had = open, out = reached; long before = read, o = on; D[] then = cur; round = 0; read = 0; on = 0; reached = Integer.MAX_VALUE; begin(); k.depth = open;
    try {
      D r = value(b, s); int times = 0;
      while (k.again && times < 20) {
        round = k.round = times + 1; D more = r == null ? k.gives : widened(k.gives, r, times); if (same(more, k.gives) && !k.more) break; k.gives = more; k.more = false; end(had); begin(); Compiler.Scope t = rest;
        for (int i = 0; i < p.length; i++) t = t.cons(p[i], k.args[i] == null ? s.lookup(p[i]) : k.args[i]); r = value(b, t); times++;
      } if (times == 20) r = any(); if (have != null && fuel >= 0 && reached >= active.size() - 1) { g = new Gave(); g.body = b; g.args = have; g.read = read; g.cur = then; g.d = r; gave[slot] = g; } return r;
    } finally { active.remove(active.size() - 1); round = old; end(had); read |= before; on |= o; reached = Math.min(out, reached >= active.size() ? Integer.MAX_VALUE : reached); }
  }

  /** The names of a quantifier, in order: one, or those for the parts of a tuple. */
  static final class Name { FormalParamNode[] names; boolean split; ExprNode set; }
  List<Name> names(OpApplNode e) { Node u = node(e); return u.bound != null ? u.bound : (u.bound = quantified(e)); }
  private static List<Name> quantified(OpApplNode e) { List<Name> r = new ArrayList<>(); FormalParamNode[][] f = e.getBdedQuantSymbolLists(); ExprNode[] s = e.getBdedQuantBounds(); if (f == null || s == null) return null; for (int i = 0; i < f.length; i++) if (e.isBdedQuantATuple()[i]) r.add(name(f[i], true, s[i])); else for (FormalParamNode x : f[i]) r.add(name(new FormalParamNode[] {x}, false, s[i])); return r; }
  private static Name name(FormalParamNode[] n, boolean s, ExprNode e) { Name x = new Name(); x.names = n; x.split = s; x.set = e; return x; }
  Compiler.Scope bind(Compiler.Scope c, Name n, D m) { if (!n.split) return c.cons(n.names[0], m); for (int i = 0; i < n.names.length; i++) { D x = result(m, know(IntValue.gen(i + 1))); c = c.cons(n.names[i], x == null ? any() : x); } return c; }
  private long most(D s) { D l = lift(s); return l.kind == SET ? l.most : MANY; }

  private D builtin(int op, OpApplNode e, ExprOrOpArgNode[] args, Compiler.Scope c) {
    switch (op) {
      case OPCODE_nop: return value(args[0], c);
      case OPCODE_prime: { boolean p = primed; primed = true; try { return value(args[0], c); } finally { primed = p; } }
      case OPCODE_ite: case OPCODE_case: return sides(op, args, c);
      case OPCODE_tup: { D[] p = new D[args.length]; for (int i = 0; i < p.length; i++) if ((p[i] = value(args[i], c)) == null) return null; return whole(function(V.TUPLE, V2.numbers(1, p.length), p)); }
      case OPCODE_rc: { Fields f = fields(e); D[] p = new D[args.length]; for (int i = 0; i < p.length; i++) if ((p[i] = value(f.of[i], c)) == null) return null; return whole(function(V.RECORD, f.names, p)); }
      case OPCODE_fa: { if (args.length != 2) return any(); D x = value(args[1], c); if (x == null) return null; OpApplNode r = rule(args[0], c); if (r != null) { List<Name> n = names(r); if (n != null && n.size() == 1) return value(r.getArgs()[0], bind(ruled, n.get(0), x)); } return result(value(args[0], c), x); }
      case OPCODE_rs: return result(value(args[0], c), written(args[1]));
      case OPCODE_exc: { D f = value(args[0], c); for (int i = 1; i < args.length && f != null; i++) { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); f = updated(f, ((OpApplNode) p[0]).getArgs(), 0, p[1], c); } return f; }
      case OPCODE_fc: case OPCODE_nrfs: return made(e, c);
      case OPCODE_rfs: return any();
      case OPCODE_sso: { D s = value(e.getBdedQuantBounds()[0], c); if (s == null || s.kind == ANY) return s; return set(passing(e, c, s), most(s), made(lift(s).how)); }
      case OPCODE_bc: return names(e) == null ? any() : passing(e, c, value(e.getBdedQuantBounds()[0], c));
      case OPCODE_se: { D r = null; for (ExprOrOpArgNode x : args) { D d = value(x, c); if (d == null) return null; r = unite(r, d); } return set(r, args.length, LISTED); }
      case OPCODE_soa: { Compiler.Scope s = c; long most = 1; for (Name n : names(e)) { D x = value(n.set, c), m = x == null ? null : each(x); if (m == null) return x == null ? null : set(null, 0, LISTED); most = Math.min(MANY, most * most(x)); s = bind(s, n, m); } return set(value(args[0], s), most, LISTED); }
      case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: {
        D x = value(args[0], c), y = x == null ? null : value(args[1], c); if (y == null) return null; D l = of(x, SET), m = of(y, SET); if (l == null || m == null) return null; if (l.kind != SET) return op == OPCODE_cap && l.kind == ANY && m.kind == SET ? y : l.kind == ANY ? l : null;
        if (op == OPCODE_cup) return m.kind == SET ? set(unite(l.e, m.e), (long) l.most + m.most, made(l.how | m.how)) : m.kind == ANY ? m : null; if (op == OPCODE_cap) return set(within(l.e, y), m.kind == SET ? Math.min(l.most, m.most) : l.most, made(m.kind == SET ? l.how & m.how : l.how)); return set(known(y) && y.v instanceof SetEnumValue ? without(l.e, elements(y.v)) : l.e, l.most, made(l.how));
      }
      case OPCODE_subset: { D x = value(args[0], c), l = of(x, SET); return l == null || l.kind == ANY ? l : set(set(l.kind == SET ? l.e : null, most(l), LISTED), MANY, WRITTEN); }
      case OPCODE_union: { D x = value(args[0], c), l = of(x, SET); if (l == null || l.kind == ANY) return l; D in = l.kind == SET && l.e != null ? lift(l.e) : null; return set(in != null ? each(l.e) : null, MANY, l.kind == SET && (l.how != LISTED || in != null && in.kind == SET && in.how != LISTED) ? LISTED | WRITTEN : LISTED); }
      case OPCODE_domain: { D x = value(args[0], c), l = of(x, FCN); if (l == null || l.kind == ANY) return l; if (l.kind == SEQ) return row(SET, range(1, l.most == MANY ? HIGHEST : l.most), l.most, 0, INTERVAL, true); if (l.kind != FCN) return any(); int n = l.dom.length; if (l.form == V.TUPLE || l.form == V.INTERVAL) return n == 0 ? any() : know(new IntervalValue(((IntValue) l.dom[0]).val, ((IntValue) l.dom[n - 1]).val)); return know(new SetEnumValue(l.dom.clone(), true)); }
      case OPCODE_cp: { D[] p = new D[args.length]; for (int i = 0; i < p.length; i++) { D x = value(args[i], c); if (x == null) return null; if ((p[i] = each(x)) == null) return set(null, 0, WRITTEN); } return set(function(V.TUPLE, V2.numbers(1, p.length), p), MANY, WRITTEN); }
      case OPCODE_sor: { Fields f = fields(e); D[] p = new D[args.length]; for (int i = 0; i < p.length; i++) { D x = value(f.of[i], c); if (x == null) return null; if ((p[i] = each(x)) == null) return set(null, 0, WRITTEN); } return set(function(V.RECORD, f.names, p), MANY, WRITTEN); }
      case OPCODE_sof: { D d = value(args[0], c), r = d == null ? null : value(args[1], c); return r == null ? null : set(known(d) ? over(d.v, each(r)) : any(), MANY, WRITTEN); }
      default: return bools; // everything else is true or false
    }
  }
  private Fields fields(OpApplNode e) { Node u = node(e); return u.fields != null ? u.fields : (u.fields = new Fields(e.getArgs())); }
  /** The fields of a record or of a set of records, in TLC's order. */
  private final class Fields { final Value[] names; final ExprOrOpArgNode[] of; Fields(ExprOrOpArgNode[] a) { Integer[] o = new Integer[a.length]; UniqueString[] n = new UniqueString[a.length]; for (int i = 0; i < o.length; i++) { o[i] = i; n[i] = ((StringValue) ((OpApplNode) a[i]).getArgs()[0].getToolObject(id)).getVal(); } Arrays.sort(o, (x, y) -> n[x].compareTo(n[y])); names = new Value[o.length]; of = new ExprOrOpArgNode[o.length]; for (int i = 0; i < o.length; i++) { names[i] = new StringValue(n[o[i]]); of[i] = ((OpApplNode) a[o[i]]).getArgs()[1]; } } }
  /** [x \in S |-> e]. A body is looked at for each argument, if these are few. */
  private D made(OpApplNode e, Compiler.Scope c) {
    List<Name> n = names(e); D[] s = new D[n.size()]; for (int i = 0; i < s.length; i++) { s[i] = value(n.get(i).set, c); if (s[i] == null) return null; } for (D x : s) if (!known(x)) return any(); Value d = s[0].v; if (s.length > 1) { Value[] l = new Value[s.length]; for (int i = 0; i < l.length; i++) l[i] = s[i].v; D p = small(know(new SetOfTuplesValue(l))); if (!known(p)) return any(); d = p.v; }
    SemanticNode body = e.getArgs()[0]; boolean few = !Compiler.more(d, 16); java.util.function.Function<Value, Compiler.Scope> to = x -> { D a = know(x); Compiler.Scope t = c; if (n.size() == 1) return bind(t, n.get(0), a); for (int i = 0; i < n.size(); i++) t = bind(t, n.get(i), result(a, know(IntValue.gen(i + 1)))); return t; };
    if (few) return over(d, (Value x) -> value(body, to.apply(x))); Compiler.Scope t = c; for (int i = 0; i < s.length; i++) t = bind(t, n.get(i), members(s[i].v)); return over(d, value(body, t));
  }
  /** Follows an expression to [x \in S |-> e], so that only the value that is asked for is looked at. */
  private Compiler.Scope ruled;
  private OpApplNode rule(SemanticNode e, Compiler.Scope c) {
    for (int i = 0; i < 20; i++) {
      if (!(e instanceof OpApplNode)) return null; OpApplNode a = (OpApplNode) e; Node u = node(a); int op = u.op; if (op == OPCODE_fc || op == OPCODE_nrfs) { ruled = c; return a; } if (op != 0 || a.getArgs().length != 0) return null;
      Object v = stands(a, u, c); if (v instanceof Compiler.Lazy) { e = ((Compiler.Lazy) v).expr; c = ((Compiler.Lazy) v).scope; } else if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) e = ((OpDefNode) v).getBody(); else return null;
    } return null;
  }
  /** f[x] */
  D result(D f, D x) {
    if (f == null || x == null) return null; if (f.kind == ANY) return f; if (f.kind == LIST && known(x)) { D r = f.at(word(x)); if (r == null) f.at(word(x), r = parts(f, x)); spend(4); return r == NONE ? null : r; }
    D l = lift(f); if (l.kind == SEQ) return l.e; if (l.kind != FCN) return l.kind == LIST || l.kind == ANY || l.kind == SAME ? any() : null; if (known(x)) { int i = place(l, x); return i < 0 ? null : l.parts[i]; } D r = null; for (int i = 0; i < l.parts.length; i++) if (l.parts[i] != r && fits(l.dom[i], x)) r = join(r, l.parts[i]); return r;
  }
  /** The same if it is one of several functions. */
  private D parts(D f, D x) { List<Value> l = new ArrayList<>(); for (Value v : f.list) { D y = lift(know(v)); if (y.kind == FCN) { int i = place(y, x); if (i >= 0 && known(y.parts[i])) l.add(y.parts[i].v); } } if (l.isEmpty()) return NONE; Value[] r = sort(l); return r == null ? any() : listed(r); }
  private int place(D f, D x) { spend(4); long w = word(x); return w == 0 || f.dom.length == 0 ? -1 : domain(f).alike(w); }
  /** f with the value at a path replaced. */
  private D updated(D f, ExprOrOpArgNode[] path, int j, SemanticNode e, Compiler.Scope c) {
    if (j == path.length) return value(e, c.cons(EXCEPT_AT, f)); D l = lift(f); if (l.kind == ANY) return l; D x = value(path[j], c); if (x == null) return null;
    if (l.kind == SEQ) { if (l.e == null) return f; D m = unite(l.e, updated(l.e, path, j + 1, e, c)); return m == l.e ? unmarked(l) : row(SEQ, m, l.most, l.first, 0, false); } if (l.kind != FCN) return any();
    if (known(x)) { int i = place(l, x); if (i < 0) return f; D m = updated(l.parts[i], path, j + 1, e, c); if (m == null) return null; D r = with(l, i, m); return r == l ? f : r; }
    D[] p = l.parts; D old = null, made = null; for (int i = 0; i < p.length; i++) if (fits(l.dom[i], x)) { if (l.parts[i] != old) { old = l.parts[i]; made = updated(old, path, j + 1, e, c); } D m = join(old, made); if (m != old) { if (p == l.parts) p = p.clone(); p[i] = m; } } if (p == l.parts) return f; D r = function(l.form, l.dom, p); r.loose = l.loose; return r;
  }
  /** The members of a set that can pass the condition of a filter or CHOOSE. */
  private D passing(OpApplNode e, Compiler.Scope c, D s) {
    D m = s == null ? null : each(s); if (m == null) return null; Name n = names(e).get(0); D[] a = cur, b = nxt; int had = open; boolean v = vague; vague = false; Compiler.Scope t = assume(e.getArgs()[0], bind(c, n, m), true); D r = m; if (dead) r = null; else if (!n.split) { Object o = t.lookup(n.names[0]); r = o instanceof D ? (D) o : m; } else vague = true; boolean unsure = vague; dead = false; cur = a; nxt = b; end(had); vague = v;
    // What the conditions could not decide is worked out for each member, if they are few.
    if (fuel < 0 || !unsure || r == null || r.kind != LIST || r.list.length > 64 || !closed(e.getArgs()[0], bind(c, n, know(r.list[0])))) return r; return kept(r, x -> !(work(e.getArgs()[0], bind(c, n, know(x))) == BoolValue.ValFalse));
  }
  private D sides(int op, ExprOrOpArgNode[] args, Compiler.Scope c) {
    D[] a = cur, b = nxt; D r = null; int n = op == OPCODE_ite ? 2 : args.length, had = open;
    for (int i = 0; i < n; i++) { Compiler.Scope t = c; SemanticNode x; if (op == OPCODE_ite) { t = assume(args[0], c, i == 0); x = args[i + 1]; } else { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); if (p[0] != null) t = assume(p[0], c, true); x = p[1]; } if (!dead) r = either(r, value(x, t)); dead = false; cur = a; nxt = b; end(had); } return r;
  }

  // ---------------------------------------------------------------- operators in Java

  private long lo, hi;
  private boolean number(D d) { D l = of(d, NUM); if (l == null || l.kind != NUM && l.kind != ANY) return false; lo = l.kind == ANY ? LOWEST : l.lo; hi = l.kind == ANY ? HIGHEST : l.hi; return true; }
  private static long below(long x, long y) { return x == LOWEST || y == LOWEST ? LOWEST : x + y; } private static long above(long x, long y) { return x == HIGHEST || y == HIGHEST ? HIGHEST : x + y; } private static long minus(long x) { return x == LOWEST ? HIGHEST : x == HIGHEST ? LOWEST : -x; }
  private D exactly(D d) { return d != null && d.lo == d.hi ? know(IntValue.gen((int) d.lo)) : d; }
  private D arithmetic(String op, D x, D y) {
    if (!number(x)) return null; long l = lo, h = hi; if (!number(y)) return null; long m = lo, i = hi; switch (op) {
      case "Plus": return exactly(range(below(l, m), above(h, i))); case "Minus": return exactly(range(below(l, minus(i)), above(h, minus(m)))); case "DotDot": return row(SET, range(l, i), i - l + 1, 0, INTERVAL, l == 1 && h == 1);
      case "Times": { long a = l * m, b = l * i, c = h * m, d = h * i; return exactly(range(Math.min(Math.min(a, b), Math.min(c, d)), Math.max(Math.max(a, b), Math.max(c, d)))); }
      case "Mod": return i <= 0 ? null : exactly(range(0, l >= 0 ? Math.min(h, i - 1) : i - 1)); case "Divide": { if (m >= 1 && l >= 0) return exactly(range(l / i, h / m)); long far = Math.max(Math.max(h, minus(l)), 0); return range(minus(far), far); }
      default: return range(l < 0 ? LOWEST : 0, HIGHEST); }
  }
  private D concat(D a, D b) {
    D p = of(a, FCN), q = of(b, FCN); if (p == null || q == null) return any(); if (p.kind == ANY || q.kind == ANY || !tuple(p) || !tuple(q)) return any(); if (p.kind == FCN && q.kind == FCN && p.parts.length + q.parts.length <= LONGEST) { D[] r = Arrays.copyOf(p.parts, p.parts.length + q.parts.length); System.arraycopy(q.parts, 0, r, p.parts.length, q.parts.length); return whole(function(V.TUPLE, V2.numbers(1, r.length), r)); }
    D s = sequence(p), t = sequence(q); return sequence(unite(s.e, t.e), (long) s.most + t.most);
  }
  /** See `Compiler.evaluated`. */
  private D evaluated(D d) {
    if (d == null || d.kind == ANY || d.kind == NUM) return d;
    if (!d.lazy && (d.kind == SAME || d.kind == LIST)) try { D r = null; for (Value v : d.kind == SAME ? new Value[] {d.v} : d.list) r = unite(r, know(Compiler.evaluated(v))); return r; } catch (Code.Ask e) { return any(); }
    D l = lift(d); if (l.kind == SET) return set(l.e, l.most, LISTED); if (l.kind != FCN || l.parts.length == 0) return any(); if (l.form != V.TUPLE && l.form != V.RECORD) return l;
    D r = function(l.form == V.TUPLE ? V.INTERVAL : V.FUNCTION, l.dom, l.parts); r.loose = l.loose; return r;
  }
  private D java(String m, ExprOrOpArgNode[] args, Compiler.Scope c) {
    if (!m.startsWith("tlc2.module.")) return any(); String n = m.substring(m.lastIndexOf('.') + 1); D[] a = new D[args.length]; for (int i = 0; i < a.length; i++) if (!(args[i] instanceof OpArgNode) && (a[i] = value(args[i], c)) == null) return null;
    switch (n) {
      case "LT": case "LE": case "GT": case "GEQ": case "IsFiniteSet": case "PrintT": case "Assert": return bools; case "Print": return a[1]; case "tlcEval": return evaluated(a[0]);
      case "Plus": case "Minus": case "Times": case "DotDot": case "Mod": case "Divide": case "Expt": return arithmetic(n, a[0], a[1]); case "Neg": return arithmetic("Minus", know(IntValue.gen(0)), a[0]);
      case "Len": { D l = of(a[0], FCN); return l == null || l.kind == ANY ? range(0, HIGHEST) : l.kind == FCN ? know(IntValue.gen(l.parts.length)) : range(0, l.most == MANY ? HIGHEST : l.most); } case "Cardinality": { D l = of(a[0], SET); return l == null ? null : l.kind == SET ? range(0, Math.min(l.most, count(l.e))) : range(0, HIGHEST); }
      case "Seq": { D l = of(a[0], SET); return l == null || l.kind == ANY ? l : set(sequence(l.kind == SET ? l.e : null, MANY), MANY, LISTED); } case "Append": return concat(a[0], function(V.TUPLE, V2.numbers(1, 1), new D[] {a[1]})); case "Concat": return concat(a[0], a[1]);
      case "Head": case "Tail": { D l = of(a[0], FCN); if (l == null || l.kind == ANY || !tuple(l)) return l == null ? null : any(); if (l.kind == FCN) { if (l.parts.length == 0) return null; if (n.equals("Head")) return l.parts[0]; return whole(function(V.TUPLE, V2.numbers(1, l.parts.length - 1), Arrays.copyOfRange(l.parts, 1, l.parts.length))); } return l.e == null || n.equals("Head") ? l.e : sequence(l.e, l.most == MANY ? MANY : l.most - 1); }
      case "SubSeq": { D l = of(a[0], FCN); if (l == null || !tuple(l)) return any(); D s = sequence(l); if (!number(a[1])) return null; long from = Math.max(lo, 1); return number(a[2]) ? sequence(s.e, Math.min(s.most, hi - from + 1)) : null; } case "SelectSeq": case "SortSeq": { D l = of(a[0], FCN); return l == null || !tuple(l) ? any() : n.equals("SortSeq") && l.kind == FCN ? any() : sequence(sequence(l).e, sequence(l).most); }
      default: return any(); }
  }

  // ---------------------------------------------------------------- conditions

  private void put(int i, D d) { boolean now = primed || initial; D[] l = now ? nxt : cur; if (l[i] == d) return; l = l.clone(); l[i] = d; if (now) nxt = l; else cur = l; }
  /**
   * What a name stands for is no wider than `d`, as long as the way goes on on which the condition holds. So `LET n == x[p] + 1 IN n <= 5 /\ x' = [x EXCEPT ![p] = n]` only leads to numbers up to 5: for the expression itself nothing follows from that.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `refine`, from src/infer.blood.
   */
  private void narrower(Memo m, Found f, D d) { D x = meet(f.d, d); if (x == null) { dead = true; return; } if (x == f.d) return; begin(); m.found = found(x, f.read, f.cur, f.on | at(open), m.found); }
  /** Makes a variable or a name, or a part of one, no wider than `d`. Anything else is left alone. */
  private Compiler.Scope refine(SemanticNode e, Compiler.Scope c, D d) {
    if (e.getKind() == ASTConstants.AtNodeKind) { Object v = c.lookup(EXCEPT_AT); if (!(v instanceof D)) { vague = true; return c; } D x = meet((D) v, d); if (x == null) { dead = true; return c; } return x == v ? c : c.cons(EXCEPT_AT, x); }
    if (!(e instanceof OpApplNode)) { vague = true; return c; } OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); SymbolNode n = a.getOperator(); Node u = node(a); int op = u.op;
    if (op == 0) {
      Object v = stands(a, u, c); if (v == n && n.getKind() == ASTConstants.VariableDeclKind) { int i = n.getName().getVarLoc(); D old = variable(i); if (old == null) return c; D x = meet(old, d); if (x == null) dead = true; else put(i, x); return c; }
      if (v instanceof D) { D x = meet((D) v, d); if (x == null) { dead = true; return c; } return x == v ? c : c.cons(n, x); } if (v instanceof Compiler.Lazy) { Compiler.Lazy z = (Compiler.Lazy) v; Found f = primed || initial || primes(z) ? null : known(memo(z)); refine(z.expr, z.scope, d); if (f != null && !dead) narrower(memo(z), f, d); return c; } if (v instanceof OpDefNode && args.length == 0 && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) { refine(((OpDefNode) v).getBody(), c, d); return c; }
      vague = true; String m = v instanceof OpValue ? QuietTool.method(v) : ""; boolean len = m.endsWith("Sequences.Len"); if (!len && !m.endsWith("FiniteSets.Cardinality") || !number(d)) return c; long most = hi; if (most == HIGHEST) return c; if (most < 0) { dead = true; return c; } D x = value(args[0], c); if (x == null) return c; D l = lift(x); int k = len ? SEQ : SET; if (l.kind != ANY && (l.kind != k || l.most <= most)) return c; return refine(args[0], c, l.kind == ANY ? row(k, l, most, 0, LISTED, false) : row(k, l.e, most, l.first, l.how, l.ones));
    }
    if (op == OPCODE_prime) { boolean p = primed; primed = true; try { return refine(args[0], c, d); } finally { primed = p; } } if (op == OPCODE_nop) return refine(args[0], c, d);
    if (op == OPCODE_fa && args.length == 2 || op == OPCODE_rs) {
      D f = value(args[0], c), x = op == OPCODE_rs ? written(args[1]) : value(args[1], c); if (f == null || !known(x)) { vague = true; return c; } if (f.kind == LIST) { D less = kept(f, v -> { D y = result(know(v), x); return known(y) && fits(y.v, d); }); if (less == null) { dead = true; return c; } return less == f ? c : refine(args[0], c, less); }
      D l = lift(f); vague = true; if (l.kind != FCN) return c; int i = place(l, x); if (i < 0) return c; D y = meet(l.parts[i], d); if (y == null) { dead = true; return c; } return y == l.parts[i] ? c : refine(args[0], c, with(l, i, y));
    } vague = true; return c;
  }
  /** Takes a condition to be true, or false, and makes what is known narrower. `dead`: it can't be. Answers the names for what follows. */
  Compiler.Scope assume(SemanticNode e, Compiler.Scope c, boolean want) {
    if (dead) return c; if (closed(e, c)) { D d = value(e, c); if (d == null || d == (want ? no : yes)) dead = true; return c; } if (assuming > 25) { vague = true; return c; }
    int had = fuel; if (assuming == 0) fuel = Math.min(fuel, each ? 10000 : 150); int given = fuel; assuming++; try { return assumed(e, c, want); } finally { assuming--; if (fuel < 0) vague = true; fuel = had - (given - fuel); }
  }
  private Compiler.Scope assumed(SemanticNode e, Compiler.Scope c, boolean want) {
    if (e instanceof LabelNode) return assume(((LabelNode) e).getBody(), c, want); if (e instanceof LetInNode) { assume(((LetInNode) e).getBody(), comp.lets((LetInNode) e, c), want); return c; } if (e instanceof SubstInNode) { assume(((SubstInNode) e).getBody(), comp.subst(((SubstInNode) e).getSubsts(), c), want); return c; } if (!(e instanceof OpApplNode)) { vague = true; return c; }
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); Node u = node(a); int op = u.op; String java = "";
    if (op == 0) { Object v = stands(a, u, c); if (v instanceof Compiler.Lazy) { assume(((Compiler.Lazy) v).expr, ((Compiler.Lazy) v).scope, want); return c; } if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { if (comp.loops(d)) vague = true; else assume(d.getBody(), call(d, args, c), want); return c; } } else if (v instanceof OpValue) java = QuietTool.method(v); else return types ? c : refine(e, c, want ? yes : no); }
    boolean and = op == OPCODE_cl || op == OPCODE_land; if (and || op == OPCODE_dl || op == OPCODE_lor) { if (and == want) { for (ExprOrOpArgNode x : args) if (!dead) c = assume(x, c, want); return c; } return types ? c : only(args, c, want); }
    if (types && op != OPCODE_bf && !(want && (op == OPCODE_in || op == OPCODE_subseteq))) return c;
    switch (op) {
      case OPCODE_nop: return assume(args[0], c, want); case OPCODE_fa: case OPCODE_rs: case OPCODE_prime: return refine(e, c, want ? yes : no); case OPCODE_lnot: return assume(args[0], c, !want);
      case OPCODE_be: case OPCODE_bf: { vague = true; List<Name> n = names(a); if (n == null) return c; if ((op == OPCODE_be) == want) { for (Name x : n) { D s = value(x.set, c); if (s == null || each(s) == null) { dead = true; return c; } } } else if (each && want) all(args[0], n, n.size() - 1, c, 1); return c; }
      case OPCODE_implies: if (want) { vague = true; return c; } return assume(args[1], assume(args[0], c, true), false);
      case OPCODE_eq: return equal(args[0], args[1], c, want); case OPCODE_noteq: return equal(args[0], args[1], c, !want);
      case OPCODE_in: case OPCODE_notin: { D x = value(args[0], c), s = value(args[1], c); if (x == null || s == null) { dead = true; return c; } if (s.kind != SAME) vague = true; D less = (op == OPCODE_in) == want ? within(x, s) : known(s) && s.v instanceof SetEnumValue ? without(x, elements(s.v)) : x; if (less == null) { dead = true; return c; } return less == x ? c : refine(args[0], c, less); }
      case OPCODE_subseteq: { vague = true; if (!want) return c; D s = value(args[1], c); if (s == null) { dead = true; return c; } return s.kind == ANY ? c : refine(args[0], c, set(each(s), MANY, LISTED | INTERVAL)); }
      default: vague = true; if (!java.startsWith("tlc2.module.")) return c; boolean lt = java.endsWith(".LT"), le = java.endsWith(".LE"), gt = java.endsWith(".GT"), ge = java.endsWith(".GEQ"); if (!lt && !le && !gt && !ge) return c; boolean less = lt || le, strict = (lt || gt) == want; return less == want ? ordered(args[0], args[1], c, strict) : ordered(args[1], args[0], c, strict);
    }
  }
  private Compiler.Scope equal(SemanticNode x, SemanticNode y, Compiler.Scope c, boolean want) {
    D a = value(x, c), b = value(y, c); if (a == null || b == null) { dead = true; return c; } if (a.kind != SAME && b.kind != SAME) vague = true; if (want) { D m = meet(a, b); if (m == null) { dead = true; return c; } Compiler.Scope t = m == a ? c : refine(x, c, m); return m == b || dead ? t : refine(y, t, m); }
    boolean l = !known(b); if (l && !known(a)) return c; D v = l ? a : b, o = l ? b : a, less = without(o, new Value[] {v.v}); if (less == null) { dead = true; return c; } return less == o ? c : refine(l ? y : x, c, less);
  }
  private Compiler.Scope ordered(SemanticNode x, SemanticNode y, Compiler.Scope c, boolean strict) {
    D a = value(x, c), b = value(y, c); if (!number(a)) { dead = true; return c; } long l = lo, h = hi; if (!number(b)) { dead = true; return c; } int gap = strict ? 1 : 0; long most = hi == HIGHEST ? HIGHEST : hi - gap, least = l == LOWEST ? LOWEST : l + gap, was = lo; if (l > most) { dead = true; return c; } if (h > most || a.kind == ANY) c = refine(x, c, range(LOWEST, most)); if ((was < least || b.kind == ANY) && !dead) c = refine(y, c, range(least, HIGHEST)); return c;
  }
  /** If only one side is possible, it holds. */
  private Compiler.Scope only(ExprOrOpArgNode[] l, Compiler.Scope c, boolean want) { D[] a = cur, b = nxt; int n = 0, had = open; SemanticNode w = null; for (ExprOrOpArgNode x : l) { if (n > 1) break; assume(x, c, want); if (!dead) { n++; w = x; } dead = false; cur = a; nxt = b; end(had); } if (n > 1) vague = true; if (n == 0) dead = true; return n == 1 ? assume(w, c, want) : c; }
  /** Takes the body of \A to be true for each member of a known set. */
  private void all(SemanticNode body, List<Name> n, int i, Compiler.Scope c, int spread) { if (fuel < 0) return; if (i < 0) { assume(body, c, true); return; } D s = value(n.get(i).set, c), m = s == null ? null : each(s); long k = (long) count(m) * spread; if (m == null || s.kind != SAME || k > 64) return; Value[] l = list(m); if (l != null) for (Value v : l) if (!dead) all(body, n, i - 1, bind(c, n.get(i), know(v)), (int) k); }
}
