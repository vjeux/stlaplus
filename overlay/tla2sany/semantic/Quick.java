package tla2sany.semantic;

import java.util.*;

/**
 * sTLA+: the levels in a module without sets. For each node, SANY's level checking puts together six sets: which parameters are in there, which of them count for the level, and how high each may be. Hardly anybody ever asks for more than the level.
 *
 * **How.** Each parameter of a definition has a bit, `SymbolNode.bit`: how many parameters are around it. An expression has a level and a mask with the parameters that its level depends on. Which parameter may be how high at most is in three masks, one for each level but the highest. What
 * an operator as a parameter is called with is in a list (`Call`). The rules are those that `LevelNode` explains at its end, and the order is that of `ModuleNode.levelCheck`, with its two rounds for RECURSIVE definitions.
 *
 * **When SANY's own check runs** (unchanged, module by module in the same order, see `settle`; `ModuleNode.levelCheck` calls that first, so no module gets in front of an earlier one):
 * - if a module has something that this one doesn't know (`No`: INSTANCE with something to put in, proofs, labels, ...) or that could be an error. So every message still comes from there.
 * - as soon as somebody asks for one of the sets, or for what a definition says about its parameters.
 *
 * `-Dstla.levels=false`: only SANY's own check. For tests, `-Dstla.levels.check=true`: both for each module, and it's a mistake if they don't say the same. `=say`: also what happened to each module.
 */
final class Quick implements ASTConstants, LevelConstants {
  private static final boolean ON = !"false".equals(System.getProperty("stla.levels")), SAY = "say".equals(System.getProperty("stla.levels.check")), CHECK = SAY || Boolean.getBoolean("stla.levels.check");
  /** It isn't for this check, and why. */
  static final class No extends RuntimeException { No(final String s) { super(s, null, false, false); } }
  /** An operator that is a parameter is called: its bit and which argument; which parameters stand in that argument, from outside of the definition that says so and of its own (1 for the first one); the highest level that it has there. */
  private static final class Call { final int op, at; long in, mine; int level; Call(final int o, final int a) { op = o; at = a; } }
  /** What a definition says: its level; for each parameter how high it may be and whether it counts; for one that is an operator, what it has to allow and which other parameters it gets; and the same about parameters from outside. */
  static final class Def {
    private int round, level; private int[] max; private long heavy; private int[][] least; private long[][] with; private long mask, c0, c1, c2; private List<Call> calls = List.of(); private boolean any, built, except; /** All definitions of a recursive section get the names that one of them needs. If one stands in a LET, these can be names from around it, and then whoever uses any of them has these names, too. */ private boolean shares;
    private Def(final int n) { max = new int[n]; Arrays.fill(max, MaxLevel); }
    /** One of SANY's own operators, or a definition that SANY's own check has been through. */
    private Def(final OpDefNode d) {
      round = 99; level = d.level; built = d.getKind() == BuiltInKind; any = d.getArity() == -1; except = built && d.getName() == OP_exc; max = d.maxLevels; if (max == null) throw new No("an operator without limits"); for (int i = 0; i < max.length; i++) if (d.weights[i] == 1) heavy |= 1L << i; if (built) return;
      final FormalParamNode[] p = d.getParams(); final int n = p.length; if (n > 62) throw new No("many parameters"); least = d.minMaxLevel; with = new long[n][]; for (int i = 0; i < n; i++) { with[i] = new long[p[i].getArity()]; for (int k = 0; k < with[i].length; k++) for (int j = 0; j < n; j++) if (d.getOpLevelCond(i, j, k)) with[i][k] |= 1L << j; }
    }
  }

  // ---------------------------------------------------------------- who runs when

  /** The modules that have levels only from here, in their order. `some`: whether there are any. `at`: the thread that runs SANY's own check at the moment. */
  private static final ArrayList<ModuleNode> pending = new ArrayList<>(); static volatile boolean some; static volatile Thread at;
  /** So many modules can wait. Nearly all specifications have fewer, and a program that reads one after the other doesn't keep them all. */
  private static final int MANY = 300;

  /** False if SANY's own check has to do it. Then that has been through all modules before. */
  static boolean check(final ModuleNode m) {
    if (!ON || watched || at != null) return false;
    // Once more for the same module: that is another round for SANY's own check, and the definitions of a recursive section can get a higher level there.
    // Its first round has to be SANY's own, too, and behind it: else the second one is the first, and says nothing about an argument that a RECURSIVE operator primes inside of itself.
    if (m.quick != 0 || m.levelChecked > 0) { settle(); for (final OpDefNode d : m.opDefsInRecursiveSection) { d.quick = 0; d.def = null; } return false; }
    final Quick q = new Quick(); String why = null;
    try { q.module(m); if (q.odd) for (final OpDefNode d : q.made) d.contents = null; } catch (No e) { why = e.getMessage(); } catch (StackOverflowError e) { why = "too deep"; } catch (RuntimeException e) { if (CHECK) throw e; why = e.toString(); }
    if (why != null) { for (int i = 0; i < q.many; i++) q.seen[i].quick = 0; for (final OpDefNode d : q.made) { d.def = null; d.contents = null; } if (SAY) System.err.println("LEVELS " + m.getName() + ": " + why); return false; }
    m.quick = 1; synchronized (Quick.class) { pending.add(m); some = true; } if (watched) settle(); if (CHECK) { q.same(m); if (SAY) System.err.println("LEVELS " + m.getName() + ": ok"); } else if (pending.size() > MANY) settle(); return true;
  }
  /** SANY's own check has been through this module: whoever extends it has the same nodes, and nobody has to look at them again. */
  static void done(final ModuleNode m) { if (ON) { for (final LevelNode t : m.getTopLevel()) t.quick = (byte) (t.level + 1); for (final LevelNode t : m.getThmOrAssDefs()) t.quick = (byte) (t.level + 1); } }
  /** Somebody needs more than levels: SANY's own check goes through all modules that it hasn't seen yet. There is no error in them. Everybody else waits meanwhile. */
  static void settle() {
    if (!some || at == Thread.currentThread()) return;
    synchronized (Quick.class) {
      if (!some) return; if (broken != null) throw broken; at = Thread.currentThread();
      try { for (final ModuleNode m : pending) { final Errors e = new Errors(); if (!m.levelCheck(1, e) || e.getNumMessages() > 0) throw new IllegalStateException("levels of " + m.getName() + ": " + e); } pending.clear(); some = false; } catch (Error e) { broken = e; throw e; } finally { at = null; }
    }
  }
  private static volatile boolean watched; static void watched() { if (!watched) { watched = true; settle(); } }
  /** Nobody needs these specifications any more. */
  static void forget() { synchronized (Quick.class) { pending.clear(); some = false; broken = null; steps = 0; } }
  /** SANY's own check didn't get to its end, for example because the stack was too small. Then some nodes have sets that aren't complete, so everybody who asks hears of it. */
  private static Error broken;

  // ---------------------------------------------------------------- the check

  /** The nodes that have a level from here, for the case that it doesn't work out. */
  private LevelNode[] seen = new LevelNode[1024]; private int many;
  /** The round, and the level of the expression that was looked at last. */
  private int itr, lev;
  /** Which parameters may be at most constant, a state or an action, in the definition that is looked at. */
  private long c0, c1, c2; private ArrayList<Call> calls = new ArrayList<>(); /** Whether it uses a definition that `shares`. */ private boolean shared;
  /** The masks and levels of operands, for all applications that aren't done yet. */
  private long[] masks = new long[256]; private byte[] levels = new byte[256]; private int top;
  /** The EXCEPTs around this place, with what is known about the operands in front of this one: that is what @ stands for. */
  private final ArrayList<Except> excepts = new ArrayList<>(); private static final class Except { final OpApplNode of; int level, next; long mask; Except(final OpApplNode a) { of = a; } }

  private long keep(final LevelNode n, final int level, final long mask) { lev = level; n.quick = (byte) (level + 1); if (many == seen.length) seen = Arrays.copyOf(seen, 2 * many); seen[many++] = n; if (CHECK) told.put(n, new long[] {level, mask}); return mask; }

  private void module(final ModuleNode m) {
    if (m.getInnerModules().length > 0) throw new No("inner module");
    final tla2sany.utilities.Vector<OpDefNode> l = m.opDefsInRecursiveSection;
    for (int from = 0; from < l.size(); ) {
      final OpDefNode first = l.elementAt(from); int to = from;
      for (; to < l.size() && l.elementAt(to).recursiveSection == first.recursiveSection; to++) { final OpDefNode d = l.elementAt(to); final Def q = of(d); q.round = 0; if (d.inRecursive) { Arrays.fill(q.max, ActionLevel); q.heavy = (1L << d.getParams().length) - 1; q.round = 1; } }
      int high = 0; long mask = 0; 
      for (int i = from; i < to; i++) { final OpDefNode d = l.elementAt(i); final Def q = of(d); if (d.inRecursive) q.round = 0; itr = 1; def(d); if (!d.inRecursive) continue; for (final int x : q.max) if (x < ActionLevel) throw new No("an argument of a recursive operator with a prime"); high = Math.max(high, q.level); mask |= q.mask; }
      // What one of them gets from outside, all get. The first one stands directly in the module or in the LET where the section begins, so these parameters have to be around all of them.
      if (mask >>> first.around != 0) throw new No("a recursive section that began outside of a LET");
      boolean all = false; for (int i = from; i < to; i++) { final OpDefNode d = l.elementAt(i); all |= d.inRecursive && d.letInLevel != 0 || of(d).shares; }
      for (int i = from; i < to; i++) { final OpDefNode d = l.elementAt(i); final Def q = of(d); if (d.inRecursive) q.round = 2; q.level = Math.max(q.level, high); q.mask |= mask; q.shares = all; keep(d, q.level, q.mask); }
      for (int i = from; i < to; i++) { final OpDefNode d = l.elementAt(i); if (d.inRecursive) of(d).round = 1; itr = 2; def(d); }
      from = to;
    }
    itr = 1; for (final OpDefNode d : m.getOpDefs()) def(d);
    for (final ThmOrAssumpDefNode t : m.getThmOrAssDefs()) if (t.quick == 0) { if (!(t.getBody() instanceof ExprNode) || t.getParams().length > 0) throw new No("the name of a theorem"); final long mask = expr(t.getBody()); keep(t, lev, mask); }
    for (final LevelNode t : m.getTopLevel()) {
      if (t.quick != 0 || t instanceof InstanceNode && ((InstanceNode) t).substs.length == 0) continue;
      if (t instanceof AssumeNode) { expr(((AssumeNode) t).getAssume()); if (lev != ConstantLevel) throw new No("an assumption that isn't constant"); keep(t, 0, 0); }
      else if (t instanceof TheoremNode && ((TheoremNode) t).getProof() == null && ((TheoremNode) t).getTheorem() instanceof ExprNode) { final long mask = expr(((TheoremNode) t).getTheorem()); keep(t, lev, mask); }
      else throw new No(t.getClass().getSimpleName());
    }
  }

  /** What is known about a definition. */
  private Def of(final OpDefNode d) { Def q = d.def; if (q == null) { if (d.levelChecked == 0 && d.maxLevels.length != d.getParams().length) throw new No("declared RECURSIVE with another number of parameters"); d.def = q = d.levelChecked > 0 ? new Def(d) : new Def(d.getParams().length); made.add(d); } return q; }
  private final ArrayList<OpDefNode> made = new ArrayList<>();

  private void def(final OpDefNode d) {
    final Def q = d.def != null || d.levelChecked > 0 ? of(d) : null; if (q != null && (q.round >= itr || !d.inRecursiveSection && q.round > 0)) return;
    if (d.getKind() != UserDefinedOpKind || d.getBody() == null) throw new No("a definition of kind " + d.getKind()); final Def r = of(d); r.round = itr; final OpDefNode s = d.getSource(); if (s != d && s.recursiveSection != -1) throw new No("a copy of a definition in a recursive section");
    final FormalParamNode[] p = d.getParams(); final int n = p.length, low = n == 0 ? 0 : p[0].bit; if (low < 0 || low + n > 62) throw new No("a parameter without a bit"); for (int i = 1; i < n; i++) if (p[i].bit != low + i) throw new No("a parameter without a bit"); final long own = (1L << n) - 1 << low;
    final long a0 = c0, a1 = c1, a2 = c2; final ArrayList<Call> before = calls; final boolean was = shared; c0 = c1 = c2 = 0; calls = new ArrayList<>(0); shared = false; final int s0 = symbols, n0 = names, o0 = operators, l0 = lets, p0 = plains, m0 = mark; mark = ++marks; final long mask = this.expr(d.getBody()); d.contents = new Contents(s0 == symbols ? NOTHING : Arrays.copyOfRange(symbol, s0, symbols), n0 == names ? NOTHING : Arrays.copyOfRange(name, n0, names), o0 == operators ? NOTHING : Arrays.copyOfRange(operator, o0, operators), l0 == lets ? NO_LETS : Arrays.copyOfRange(let, l0, lets), Arrays.copyOfRange(plain, p0, plains)); symbols = s0; names = n0; operators = o0; lets = l0; plains = p0; mark = m0; r.level = Math.max(r.level, lev); r.heavy |= (mask & own) >>> low;
    for (int i = 0; i < n; i++) { final long b = 1L << low + i; r.max[i] = Math.min(r.max[i], (c0 & b) != 0 ? 0 : (c1 & b) != 0 ? 1 : (c2 & b) != 0 ? 2 : MaxLevel); }
    r.least = null; r.with = null; for (int i = 0; i < n; i++) if (p[i].getArity() > 0) { r.least = new int[n][]; r.with = new long[n][]; for (int k = 0; k < n; k++) { r.least[k] = new int[p[k].getArity()]; r.with[k] = new long[p[k].getArity()]; } break; }
    final ArrayList<Call> mine = calls; c0 &= ~own; c1 &= ~own; c2 &= ~own; r.c0 = c0; r.c1 = c1; r.c2 = c2; r.mask |= mask & ~own; r.calls = List.of(); r.shares |= shared; c0 = a0; c1 = a1; c2 = a2; calls = before; shared = was;
    for (final Call k : mine) {
      final long in = k.in & ~own; k.mine = (k.in & own) >>> low;
      if ((own & 1L << k.op) == 0) { k.in = in; if (r.calls.isEmpty()) r.calls = new ArrayList<>(); r.calls.add(k); continue; } if (in != 0) throw new No("an operator as a parameter that gets a parameter from outside");
      r.least[k.op - low][k.at] = Math.max(r.least[k.op - low][k.at], k.level); r.with[k.op - low][k.at] |= k.mine;
    }
    keep(d, r.level, r.mask); told(d, r);
  }

  // What stands in the definition that is looked at (`Contents`). For each of these five kinds all definitions that aren't done yet have their part in one array.
  private SymbolNode[] symbol = new SymbolNode[256], name = new SymbolNode[64], operator = new SymbolNode[16]; private LetInNode[] let = new LetInNode[16]; private SemanticNode[] plain = new SemanticNode[256]; private int symbols, names, operators, lets, plains;
  private static final SymbolNode[] NOTHING = new SymbolNode[0]; private static final LetInNode[] NO_LETS = new LetInNode[0];
  /** A number for each definition that is looked at, from one specification to the next. A symbol that has it stands in there already. Inside of a LET there is another one, so a symbol can be there twice, which makes no difference. */ private static int marks; private int mark;
  /** Whether there is a number in the module that TLC has no value for. Then nothing is written down for the whole module: TLC has to go through the nodes, because it names the first one that it comes to. */ private boolean odd;
  private void there(final SymbolNode o) {
    if (o.there == mark) return; o.there = mark; if (o instanceof FormalParamNode && o.getArity() == 0) { if (names == name.length) name = Arrays.copyOf(name, 2 * names); name[names++] = o; return; }
    if (symbols == symbol.length) symbol = Arrays.copyOf(symbol, 2 * symbols); symbol[symbols++] = o;
  }
  private void value(final SemanticNode e) { if (plains == plain.length) plain = Arrays.copyOf(plain, 2 * plains); plain[plains++] = e; }

  /** What a definition says about parameters from outside also holds here. */
  private void outer(final Def q) { shared |= q.shares; c0 |= q.c0; c1 |= q.c1; c2 |= q.c2; if (!q.calls.isEmpty()) for (final Call k : q.calls) call(k.op, k.at, k.in, k.level); }
  private void call(final int op, final int at, final long in, final int level) { for (final Call k : calls) if (k.op == op && k.at == at) { k.in |= in; k.level = Math.max(k.level, level); return; } final Call k = new Call(op, at); k.in = in; k.level = level; calls.add(k); }
  private void most(final long in, final int max) { if (max == 0) c0 |= in; else if (max == 1) c1 |= in; else if (max == 2) c2 |= in; }
  /** Names of quantifiers, constants and variables have none. */
  private static long bit(final SymbolNode p) { return p.bit < 0 ? 0 : 1L << p.bit; }

  /** The mask; the level is in `lev`. */
  private long expr(final SemanticNode e) {
    switch (e.getKind()) {
      case OpApplKind: return appl((OpApplNode) e);
      case NumeralKind: odd |= ((NumeralNode) e).bigVal() != null; value(e); return keep((LevelNode) e, 0, 0); case StringKind: value(e); return keep((LevelNode) e, 0, 0); case DecimalKind: odd = true; return keep((LevelNode) e, 0, 0);
      case OpArgKind: {
        final SymbolNode o = ((OpArgNode) e).getOp(); if (operators == operator.length) operator = Arrays.copyOf(operator, 2 * operators); operator[operators++] = o; if (o instanceof OpDefNode) { final OpDefNode d = (OpDefNode) o; if (d.getKind() == BuiltInKind) return keep((LevelNode) e, d.level, 0); def(d); final Def q = of(d); outer(q); return keep((LevelNode) e, q.level, q.mask); }
        if (o instanceof FormalParamNode) return keep((LevelNode) e, 0, bit(o)); if (o instanceof OpDeclNode) return keep((LevelNode) e, o.level, 0); throw new No("an argument that is a " + o.getClass().getSimpleName());
      }
      case LetInKind: {
        final LetInNode l = (LetInNode) e; if (lets == let.length) let = Arrays.copyOf(let, 2 * lets); let[lets++] = l; for (final SymbolNode s : l.opDefs) { if (!(s instanceof OpDefNode)) throw new No("a definition in a LET"); def((OpDefNode) s); }
        final long mask = expr(l.getBody()); final int level = lev; for (final SymbolNode s : l.opDefs) outer(of((OpDefNode) s)); return keep(l, level, mask);
      }
      case AtNodeKind: {
        final AtNode a = (AtNode) e; for (int i = excepts.size() - 1; i >= 0; i--) { final Except x = excepts.get(i); if (x.of == a.getExceptRef()) { if (x.of.getArgs()[x.next] != a.getExceptComponentRef()) break; return keep(a, x.level, x.mask); } } throw new No("@");
      }
      default: throw new No(e.getClass().getSimpleName());
    }
  }

  private long appl(final OpApplNode a) {
    if (a.closed()) { value(a); return keep(a, 0, 0); } final SymbolNode o = a.operator; there(o); final ExprOrOpArgNode[] l = a.operands; final int n = l.length, at = top; if ((top += n) > masks.length) { masks = Arrays.copyOf(masks, 2 * top); levels = Arrays.copyOf(levels, 2 * top); }
    final OpDefNode d = o instanceof OpDefNode ? (OpDefNode) o : null; Def q = d == null ? null : d.def; if (d != null && d.getKind() == BuiltInKind) q = of(d); final boolean built = q != null && q.built; Except x = null; if (built && q.except) excepts.add(x = new Except(a)); int all = 0;
    for (int i = 0; i < n; i++) if (l[i] != null) { final long m = expr(l[i]); masks[at + i] = m; levels[at + i] = (byte) lev; all |= 1 << lev; if (x != null) { x.level = Math.max(x.level, lev); x.mask |= m; x.next = i + 1; } } else { masks[at + i] = 0; levels[at + i] = 0; if (x != null) x.next = i + 1; }
    if (x != null) excepts.remove(excepts.size() - 1); long mask = 0; int high = 0; boolean action = false; for (final ExprNode r : a.ranges) { mask |= expr(r); if (lev > ActionLevel) throw new No("a temporal bound"); action |= lev == ActionLevel; high = Math.max(high, lev); }
    if (d == null) {
      top = at; if (!(o instanceof FormalParamNode || o instanceof OpDeclNode)) throw new No("a " + o.getClass().getSimpleName() + " as an operator"); final boolean param = o instanceof FormalParamNode; if (param && n > 0 && o.bit < 0) throw new No("a parameter without a bit"); int level = o.level; mask |= bit(o);
      for (int i = 0; i < n; i++) { level = Math.max(level, levels[at + i]); mask |= masks[at + i]; if (param) call(o.bit, i, masks[at + i], levels[at + i]); } return keep(a, level, mask);
    }
    // The masks of the operands have to stay until the definition has been looked at: its body has operands, too.
    if (!built) { def(d); q = d.def; mask |= q.mask; outer(q); } top = at; int level = Math.max(q.level, high);
    // OTHER in a CASE is the only place where an argument is missing and nothing is wrong.
    for (int i = 0; i < n; i++) {
      if (l[i] == null) { if (d.getName() != OP_pair) throw new No("no argument, after an error"); continue; } final int k = q.any ? 0 : i, v = levels[at + i], max = q.max[k]; final long m = masks[at + i]; if (v > max) throw new No("an argument with a level that is too high"); if ((q.heavy & 1L << k) != 0) { level = Math.max(level, v); mask |= m; } if (max < MaxLevel && m != 0) most(m, max);
      if (l[i].getKind() == OpArgKind) { if (built) throw new No("an operator for a built-in one"); this.operator(((OpArgNode) l[i]).getOp(), q, i, at, n); }
    }
    // In there an operator from outside is called with one of its parameters. SANY's own check doesn't look at the level of the argument here.
    if (!q.calls.isEmpty()) for (final Call k : q.calls) if (k.mine != 0) { long in = 0; for (int j = 0; j < n; j++) if ((k.mine & 1L << j) != 0) in |= masks[at + j]; if (in != 0) call(k.op, k.at, in, k.level); }
    if (built && ((all & 1 << ActionLevel) != 0 || action)) temporal(a, d, l, (all & 1 << ActionLevel) != 0, (all & 1 << TemporalLevel) != 0, level, action); return keep(a, level, mask);
  }

  /** An operator is handed on as the argument i, of n whose masks and levels begin at `at`. */
  private void operator(final SymbolNode o, final Def q, final int i, final int at, final int n) {
    final int arity = o.getArity(); if (q.least != null && q.least[i].length != arity) throw new No("an operator with another number of arguments");
    for (int k = 0; k < arity; k++) {
      // A recursive definition that nobody has looked at yet says nothing about them.
      final long with = q.least == null ? 0 : q.with[i][k]; final int least = q.least == null ? 0 : q.least[i][k];
      if (o instanceof OpDefNode) { final Def g = of((OpDefNode) o); final int max = g.max[g.any ? 0 : k]; if (max < least) throw new No("an operator that doesn't allow that"); for (int j = 0; j < n; j++) if ((with & 1L << j) != 0) { if (levels[at + j] > max) throw new No("an argument of an operator"); most(masks[at + j], max); } }
      else if (o instanceof FormalParamNode) { if (o.bit < 0) throw new No("a parameter without a bit"); call(o.bit, k, 0, least); for (int j = 0; j < n; j++) if ((with & 1L << j) != 0) call(o.bit, k, masks[at + j], levels[at + j]); }
    }
  }

  /** What SANY's own check looks for at the end: an action where a temporal formula stands. `two`, `three`: whether an operand is an action, or temporal. */
  private static void temporal(final OpApplNode a, final OpDefNode d, final ExprOrOpArgNode[] l, final boolean two, final boolean three, final int level, final boolean action) {
    switch (d.getName().toString()) {
      case "[]": if (l[0].getKind() == OpApplKind && !((OpApplNode) l[0]).operator.getName().toString().equals("$SquareAct")) throw new No("[] with an action"); return;
      case "<>": if (l[0].getKind() == OpApplKind && !((OpApplNode) l[0]).operator.getName().toString().equals("$AngleAct")) throw new No("<> with an action"); return;
      case "~>": case "-+->": throw new No("~> with an action");
      case "\\land": case "\\lor": case "=>": case "\\equiv": case "$ConjList": case "$DisjList": if (two && three) throw new No("an action and a temporal formula"); return;
      case "$BoundedExists": case "$BoundedForall": if (level == TemporalLevel && action) throw new No("a bound that is an action"); return;
      default: return;
    }
  }

  // ---------------------------------------------------------------- one expression

  /** So many nodes are looked at for `names`, then SANY's own check is the shorter way. Some steps of several threads at once may not count. */
  private static final int STEPS = 100000; private static int steps;
  /**
   * The parameters that count for the level of an expression: those of `getLevelParams`, without constants. TLC asks for them for a few expressions in each temporal property, and it isn't worth while to go through all modules for that. Null if SANY's own check has to say it,
   * or has been there.
   */
  static Set<SymbolNode> names(final LevelNode e) {
    if (!some || e.quick == 0 || steps > STEPS || at == Thread.currentThread()) return null;
    final Names n = new Names(); try { n.of(e); } catch (No x) { return null; } catch (StackOverflowError x) { return null; } steps += n.many; return n.names;
  }
  private static final class Names {
    private final Set<SymbolNode> names = new HashSet<>(); private int many;
    /** What has been looked at: definitions of a LET, and the parts of an EXCEPT that an @ stands for. What counts in there is among the names already. */
    private final Set<SemanticNode> been = Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean counts(final OpDefNode d, final int i) { final Def q = d.def; final int k = d.getArity() == -1 ? 0 : i; return q != null ? (q.heavy & 1L << k) != 0 : d.weights[k] == 1; }
    /** An operator: a parameter, or a definition of a LET or a LAMBDA that uses names around it. A definition of the module has none around it. */
    private void symbol(final SymbolNode o) {
      if (o instanceof FormalParamNode) names.add(o); if (!(o instanceof OpDefNode)) return; final OpDefNode d = (OpDefNode) o; if (d.levelChecked > 0) { for (final SymbolNode s : d.levelParams) if (s instanceof FormalParamNode) names.add(s); return; }
      if (d.def == null || d.def.shares) throw new No("what counts for one of them counts for all"); if (d.letInLevel == 0 || !been.add(d)) return;
      of(d.getBody()); for (final FormalParamNode p : d.getParams()) names.remove(p);
    }
    private void of(final SemanticNode e) {
      if (++many > STEPS) throw new No("too long"); switch (e.getKind()) {
        case NumeralKind: case StringKind: case DecimalKind: return;
        case UserDefinedOpKind: symbol((SymbolNode) e); return;
        case OpArgKind: symbol(((OpArgNode) e).getOp()); return;
        case LetInKind: of(((LetInNode) e).getBody()); return;
        case AtNodeKind: { final AtNode a = (AtNode) e; for (final ExprOrOpArgNode x : a.getExceptRef().getArgs()) { if (x == a.getExceptComponentRef()) return; if (been.add(x)) of(x); } return; }
        case OpApplKind: {
          final OpApplNode a = (OpApplNode) e; if (a.closed()) return; final OpDefNode d = a.operator instanceof OpDefNode ? (OpDefNode) a.operator : null; symbol(a.operator);
          for (int i = 0; i < a.operands.length; i++) if (a.operands[i] != null && (d == null || counts(d, i))) of(a.operands[i]); for (final ExprNode r : a.ranges) of(r);
          if (a.unboundedBoundSymbols != null) for (final FormalParamNode p : a.unboundedBoundSymbols) names.remove(p); if (a.boundedBoundSymbols != null) for (final FormalParamNode[] l : a.boundedBoundSymbols) if (l != null) for (final FormalParamNode p : l) names.remove(p); return;
        }
        default: throw new No(e.getClass().getSimpleName());
      }
    }
  }

  // ---------------------------------------------------------------- for tests

  /** What has been written down about a definition is what stands in it. */
  private void contents(final ModuleNode m, final OpDefNode d) {
    final Set<SemanticNode> s = Collections.newSetFromMap(new IdentityHashMap<>()), o = Collections.newSetFromMap(new IdentityHashMap<>()), l = Collections.newSetFromMap(new IdentityHashMap<>()), p = Collections.newSetFromMap(new IdentityHashMap<>()), q = Collections.newSetFromMap(new IdentityHashMap<>()); inside(d.getBody(), s, o, l, p, q);
    final Contents c = d.contents; if (c == null) { if (!odd) throw new IllegalStateException("contents of " + m.getName() + "!" + d.getName() + " are missing"); return; } final SemanticNode[][] is = {c.symbols, c.operators, c.lets, c.plain(), c.names}; final List<Set<SemanticNode>> has = List.of(s, o, l, p, q);
    for (int i = 0; i < 5; i++) { final Set<SemanticNode> x = Collections.newSetFromMap(new IdentityHashMap<>()); if (is[i] == null) throw new IllegalStateException("contents of " + d.getName() + ": " + i); x.addAll(Arrays.asList(is[i])); if (!x.equals(has.get(i)) || odd) throw new IllegalStateException("contents of " + m.getName() + "!" + d.getName() + ": " + (new String[] {"symbols", "operators", "lets", "values", "names"}[i]) + " " + x.size() + ", not " + has.get(i).size()); }
  }
  private static void inside(final SemanticNode e, final Set<SemanticNode> s, final Set<SemanticNode> o, final Set<SemanticNode> l, final Set<SemanticNode> p, final Set<SemanticNode> q) {
    if (e == null) return; if (e instanceof LetInNode) { l.add(e); inside(((LetInNode) e).getBody(), s, o, l, p, q); return; } if (e instanceof OpArgNode) { o.add(((OpArgNode) e).getOp()); return; } if (e instanceof AtNode) return;
    if (!(e instanceof OpApplNode)) { p.add(e); return; }
    final OpApplNode a = (OpApplNode) e; if (a.closed()) { p.add(a); return; } final SymbolNode n = a.getOperator(); (n instanceof FormalParamNode && n.getArity() == 0 ? q : s).add(n); for (final ExprOrOpArgNode x : a.operands) inside(x, s, o, l, p, q); for (final ExprNode x : a.ranges) inside(x, s, o, l, p, q);
  }

  private final IdentityHashMap<LevelNode, long[]> told = new IdentityHashMap<>(); private final IdentityHashMap<OpDefNode, Def> defs = new IdentityHashMap<>();
  private void told(final OpDefNode d, final Def q) { if (CHECK) defs.put(d, q); }
  /** SANY's own check says the same about this module. */
  private void same(final ModuleNode m) {
    final IdentityHashMap<LevelNode, Set<SymbolNode>> walked = new IdentityHashMap<>(); for (final LevelNode n : told.keySet()) if (!(n instanceof AssumeNode || n instanceof TheoremNode || n instanceof ThmOrAssumpDefNode)) { final Names w = new Names(); try { w.of(n); walked.put(n, w.names); } catch (No x) { } }
    settle(); walked.forEach((n, w) -> { final Set<SymbolNode> own = new HashSet<>(); for (final SymbolNode x : n.getLevelParams()) if (x instanceof FormalParamNode) own.add(x); if (!own.equals(w)) throw new IllegalStateException("levels of " + m.getName() + ": " + n.getLocation() + " " + w + " count, not " + own); });
    if (SAY) System.err.println("NAMES " + walked.size() + " of " + told.size());
    for (final Map.Entry<LevelNode, long[]> e : told.entrySet()) { final LevelNode n = e.getKey(); if (n instanceof AssumeNode) continue; long b = 0; for (final SymbolNode s : n.getLevelParams()) b |= bit(s); if (n.level != e.getValue()[0] || b != e.getValue()[1]) throw new IllegalStateException("levels of " + m.getName() + ": " + n.getLocation() + " " + Arrays.toString(e.getValue()) + ", not " + n.level + " and " + b); }
    for (final OpDefNode d : defs.keySet()) contents(m, d);
    for (final Map.Entry<OpDefNode, Def> e : defs.entrySet()) { final OpDefNode d = e.getKey(); final Def q = e.getValue(), r = new Def(d); final int n = q.max.length; if (q.least == null) { q.least = new int[n][0]; q.with = new long[n][0]; } if (q.level != r.level || q.heavy != r.heavy || !Arrays.equals(q.max, r.max) || !Arrays.deepEquals(q.least, r.least) || !Arrays.deepEquals(q.with, r.with)) throw new IllegalStateException("levels of " + m.getName() + ": the definition of " + d.getName() + " says something else"); }
  }
}
