package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.QuietTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * At which places of a specification a function can come out that TLC keeps as it was written, with a domain that is no list: one with several arguments, or over a set such as S \X T or SUBSET S. As long as it has no list of its values, `DOMAIN` of it is
 * that set, and afterwards a list; the two fail for different things. So the code can only do `DOMAIN` where no such function gets.
 *
 * This goes through the specification from the initial predicate and the actions on, and keeps for each expression what its value can be, and what can be anywhere inside of it. For each name that is all that ever stands for it, whoever uses it, and for
 * each variable all that is ever assigned to it. That only grows, and it is done again until nothing changes any more. What it does not know can be anything.
 *
 * A state has the list of each function in it, because TLC needs all of them for the fingerprint. So what comes from the state in front of a step is none of these. What is assigned to a variable of the next state still is.
 */
final class Written implements ToolGlobals {
  /** What a value can be: a set without a list, a function that is kept as it was written with a domain that has none, an interval. The same three bits, moved, for all that is in it. */
  private static final int SET = 1, FUNCTION = 2, INTERVAL = 4, TOP = 7, INSIDE = 56, KEPT = FUNCTION | FUNCTION << 3;
  /**
   * Whether it can be a function that somebody has written as [x \in S |-> e], whatever its domain is: TLC may have kept it like that, because somebody has applied it, and in a state it stays what it was. IsFiniteSet and IsInjective see that. The same for its direct parts, and for all that is further inside: a member of [S -> T] is
   * made by TLC, so it is none of these, but members of T can be. A set can have it, too: IsFiniteSet asks the parts of a set that TLC keeps as it was written, and TLC makes f \cup S also for a function f.
   */
  private static final int LAMBDA = 64, PART = 128, DEEP = 256, WITHIN = PART | DEEP, ALL = 63 | LAMBDA | WITHIN;
  /** What a part of such a value can be; and something that has it as a part. */
  private static int part(int v) { return v >> 3 & TOP | v & INSIDE | (v & WITHIN) >> 1 | v & DEEP; }
  private static int with(int v) { return (v & TOP) << 3 | v & INSIDE | (v & LAMBDA) << 1 | ((v & WITHIN) != 0 ? DEEP : 0); }
  /** Something in it, however deep. */ private static int any(int v) { return part(v) | ((v & WITHIN) != 0 ? LAMBDA | WITHIN : 0); }
  /** A set whose members TLC makes itself, of what is in `v`: records, tuples, sets, functions. */ private static int made(int v) { return v & (INSIDE | LAMBDA) | ((v & WITHIN) != 0 ? DEEP : 0); }
  /** Whether IsFiniteSet or IsInjective can get such a function. */ boolean sees;
  /** The calls of these two that were looked at, by their arguments. */ private final Set<Object> looked = Collections.newSetFromMap(new IdentityHashMap<>()); boolean looked(ExprOrOpArgNode[] x) { return x != null && looked.contains(x); }
  /**
   * What functions get as arguments, and what somebody looks for in a set or in a domain, and all that is in it. TLC gives that very value to the name in the function or in the filter, and not the member of the domain that is equal to it: with F == [g \in [S -> T] |-> g], F[f] is f itself. That only counts for these functions here: whoever
   * looks for one with an odd domain in a set has listed it, or fails.
   */
  private int given, sought; private void gives(int v) { v &= LAMBDA | WITHIN; if ((given | v) != given) { given |= v; changed = true; } seeks(v); } private void seeks(int v) { v = (v | any(v)) & (LAMBDA | WITHIN); if ((sought | v) != sought) { sought |= v; changed = true; } }
  /** Whether a function can have a function as its domain. Nobody can apply it, but DOMAIN of it is that one. */ private boolean over; private void over(int d) { if ((d & LAMBDA) != 0 && !over) over = changed = true; }

  private final Tool tool; private final int[] vars; /** For both states: what each expression and each name can be. */ private final List<Map<Object, Integer>> all = List.of(new IdentityHashMap<>(), new IdentityHashMap<>()), names = List.of(new IdentityHashMap<>(), new IdentityHashMap<>());
  /** What an operator can be that is passed on. */ private final Map<SymbolNode, Set<SymbolNode>> passed = new IdentityHashMap<>();
  private List<Set<Object>> seen; private boolean changed; /** While states are looked at of which TLC may not have taken the fingerprint yet. */ private boolean raw; /** In the initial predicate. */ private boolean initial;
  /** The places at which `DOMAIN` can see such a function. */ private final Set<SemanticNode> found = Collections.newSetFromMap(new IdentityHashMap<>());
  /** Nobody knows anything. */ private boolean lost; private int steps; private static final int MOST = 5000000;
  /** Whether one of the constraints, or something that is asked for a state outside of them, looks at the domain of such a function in a state. TLC takes no fingerprint before that. */
  final boolean early;

  Written(Tool t) {
    tool = t; vars = new int[TLCState.Empty.getVars().length]; boolean e = false;
    try {
      Runnable tests = () -> { for (Action[] l : new Action[][] {tool.getInvariants(), tool.getImpliedInits(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) action(a, 0); for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode x : l) value(x, 0); };
      grow(() -> { initial = true; for (int i = 0; i < tool.getInitStateSpec().size(); i++) action(tool.getInitStateSpec().elementAt(i), 1); initial = false; for (Action a : tool.getActions()) action(a, 0); tests.run(); value(tool.getViewSpec(), 0); });
      if (tool.getModelConstraints().length + tool.getActionConstraints().length > 0) {
        Set<SemanticNode> had = new HashSet<>(found); List<Map<Object, Integer>> v = List.of(copy(all.get(0)), copy(all.get(1))), n = List.of(copy(names.get(0)), copy(names.get(1)));
        found.clear(); raw = true; grow(tests); e = !found.isEmpty(); raw = false; found.clear(); found.addAll(had); for (int i = 0; i < 2; i++) { back(v.get(i), all.get(i)); back(n.get(i), names.get(i)); }
      }
    } catch (RuntimeException | StackOverflowError x) { Run.mine(x); lost = true; }
    for (int m = 0; m < 2; m++) for (SymbolNode n : waiting.get(m)) lost |= !names.get(m).containsKey(n) && !passed.containsKey(n); early = e || lost;
  }
  private static Map<Object, Integer> copy(Map<Object, Integer> m) { Map<Object, Integer> r = new IdentityHashMap<>(); back(m, r); return r; }
  private static void back(Map<Object, Integer> from, Map<Object, Integer> to) { to.clear(); for (Map.Entry<Object, Integer> x : from.entrySet()) to.put(x.getKey(), x.getValue()); }
  private void grow(Runnable r) { do { changed = false; seen = List.of(Collections.newSetFromMap(new IdentityHashMap<>()), Collections.newSetFromMap(new IdentityHashMap<>())); r.run(); } while (changed); }
  private void action(Action a, int m) { context(a.con, m); value(a.pred, m); }
  private void context(Context c, int m) { for (; c != null && !c.isEmpty(); c = c.next()) { Object v = c.getValue(); SymbolNode n = c.getName(); if (n == null) continue; if (v instanceof LazyValue) { context(((LazyValue) v).con, m); bind(n, ((LazyValue) v).expr, m); } else if (v instanceof SymbolNode) passes(n, (SymbolNode) v); else both(n, v instanceof Value ? of((Value) v, new int[] {2000}) : ALL); } }

  /** Whether `DOMAIN` of such a function can be somewhere in an expression, or in a definition that it uses. */
  boolean domains(SemanticNode e) { if (lost) return true; Boolean k = within.get(e); if (k == null) within.put(e, k = reaches(e, Collections.newSetFromMap(new IdentityHashMap<>()))); return k; }
  private final Map<SemanticNode, Boolean> within = new IdentityHashMap<>();
  /** Whether such a function can be the value of an expression, or a part of it. */
  boolean kept(SemanticNode e) { return lost || !met(e) || ((all.get(0).getOrDefault(e, 0) | all.get(1).getOrDefault(e, 0)) & KEPT) != 0; }
  /** Whether it has been looked at. If not, nobody knows anything about it. */
  private boolean met(SemanticNode e) { return all.get(0).containsKey(e) || all.get(1).containsKey(e); }
  /** Whether this went through all of it. */
  boolean knows() { return !lost; }
  /** For tests: whether TLC may have this function at a place with `DOMAIN`. */
  boolean right(SemanticNode e, Value v) { return lost || early || !(v instanceof FcnLambdaValue) || ((FcnLambdaValue) v).hasRcd() || !odd((FcnLambdaValue) v) || !met(e) || found.contains(e); }
  private static boolean odd(FcnLambdaValue f) { FcnParams p = f.getParams(); return p.length() > 1 || !(p.domains[0] instanceof Reducible); }

  // What a name can be, only ever more.
  private void put(Map<Object, Integer> to, Object k, int v) { Integer o = to.get(k); if (o == null || (o | v) != o) { to.put(k, o == null ? v : o | v); changed = true; } }
  private void both(SymbolNode n, int v) { put(names.get(0), n, v); put(names.get(1), n, v); }
  /** An argument: it can be looked at under a prime, too. Where the whole operator stands under one, nobody looks at it in the first state. */
  private void bind(SymbolNode n, ExprOrOpArgNode x, int m) { if (x instanceof OpArgNode) passes(n, ((OpArgNode) x).getOp()); else bind(n, (SemanticNode) x, m); }
  private void bind(SymbolNode n, SemanticNode x, int m) { if (m == 0) put(names.get(0), n, value(x, 0)); put(names.get(1), n, value(x, m) | value(x, 1)); }
  private void passes(SymbolNode n, SymbolNode op) { if (passed.computeIfAbsent(n, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(op)) changed = true; }

  /** What the value of an expression can be. `m`: 1 under a prime. */
  private int value(SemanticNode e, int m) {
    if (e == null) return 0; if (!seen.get(m).add(e)) return all.get(m).getOrDefault(e, 0); if (++steps > MOST) throw new IllegalArgumentException("a long specification");
    int v = value1(e, m); put(all.get(m), e, v); return v;
  }
  private int value1(SemanticNode e, int m) {
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: return apply((OpApplNode) e, m);
      case ASTConstants.LabelKind: return value(((LabelNode) e).getBody(), m);
      case ASTConstants.LetInKind: return value(((LetInNode) e).getBody(), m);
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) bind(s.getOp(), s.getExpr(), m); return value(((SubstInNode) e).getBody(), m);
      case ASTConstants.AtNodeKind: { OpApplNode a = ((AtNode) e).getExceptRef(); return any(value(a.getArgs()[0], m) | all.get(m).getOrDefault(a, 0)); }
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return 0;
      default: lost = true; return ALL;
    }
  }
  private int apply(OpApplNode a, int m) {
    SymbolNode n = a.getOperator(); ExprOrOpArgNode[] x = a.getArgs(); int op = BuiltInOPs.getOpCode(n.getName());
    if (op == 0) { Object v = n.getKind() == ASTConstants.VariableDeclKind ? n : tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode) op = BuiltInOPs.getOpCode(((OpDefNode) v).getName()); if (op == 0) return name(n, v, x, m); }
    int d = 0; ExprNode[] b = a.getBdedQuantBounds(); if (b != null) for (int i = 0; i < b.length; i++) { int s = value(b[i], m); boolean split = a.isBdedQuantATuple()[i]; d |= s; for (FormalParamNode p : a.getBdedQuantSymbolLists()[i]) both(p, split ? any(s) : part(s)); }
    if (b != null && (op == OPCODE_fc || op == OPCODE_nrfs || op == OPCODE_rfs || op == OPCODE_sso)) { boolean one = b.length == 1 && a.getBdedQuantSymbolLists()[0].length == 1 && !a.isBdedQuantATuple()[0]; int k = op == OPCODE_sso ? sought : one ? given : any(given); for (FormalParamNode[] l : a.getBdedQuantSymbolLists()) for (FormalParamNode p : l) both(p, k); }
    if (op != OPCODE_rfs && a.getUnbdedQuantSymbols() != null) for (FormalParamNode p : a.getUnbdedQuantSymbols()) both(p, ALL);
    switch (op) {
      case OPCODE_fc: case OPCODE_nrfs: case OPCODE_rfs: {
        FormalParamNode[][] p = a.getBdedQuantSymbolLists(); boolean one = p != null && p.length == 1 && (p[0].length == 1 || a.isBdedQuantATuple()[0]); over(d); int r = LAMBDA | d & (INSIDE | WITHIN) | made(d) & ~LAMBDA | (one && (d & SET) == 0 ? 0 : FUNCTION);
        if (op == OPCODE_rfs) for (FormalParamNode f : a.getUnbdedQuantSymbols()) both(f, r | with(all.get(m).getOrDefault(x[0], 0))); return r | with(value(x[0], m));
      }
      case OPCODE_domain: { int f = value(x[0], m); if ((f & FUNCTION) != 0) found.add(a); return f & (INSIDE | WITHIN) | INTERVAL | ((f & FUNCTION) != 0 ? SET : 0) | (over ? LAMBDA : 0); }
      case OPCODE_se: case OPCODE_tup: { int r = 0; for (ExprOrOpArgNode y : x) r |= with(value(y, m)); return r; }
      case OPCODE_rc: { int r = 0; for (ExprOrOpArgNode y : x) r |= with(value(((OpApplNode) y).getArgs()[1], m)); return r; }
      case OPCODE_sor: { int r = SET; for (ExprOrOpArgNode y : x) r |= made(value(((OpApplNode) y).getArgs()[1], m)); return r; }
      case OPCODE_cp: case OPCODE_sof: case OPCODE_subset: { int r = SET; for (ExprOrOpArgNode y : x) r |= made(value(y, m)); return r; }
      // TLC only lists it if all of these are lists, and an interval is none here.
      case OPCODE_union: { int t = value(x[0], m); return t & (INSIDE | LAMBDA) | (t & PART) >> 1 | ((t & DEEP) != 0 ? WITHIN : 0) | (((t | t >> 3) & (SET | INTERVAL)) != 0 ? SET : 0); }
      case OPCODE_cup: return value(x[0], m) | value(x[1], m);
      case OPCODE_cap: { int s = value(x[0], m), t = value(x[1], m); seeks(part(s | t)); return s & t & SET | (s | t) & (INSIDE | WITHIN | LAMBDA); }
      case OPCODE_setdiff: { int s = value(x[0], m), t = value(x[1], m); seeks(part(s)); return s & (SET | INSIDE | WITHIN) | (s | t) & LAMBDA; }
      case OPCODE_sso: value(x[0], m); return d & (SET | INSIDE | WITHIN | LAMBDA);
      case OPCODE_soa: return with(value(x[0], m));
      case OPCODE_bc: value(x[0], m); return part(d);
      case OPCODE_ite: value(x[0], m); return value(x[1], m) | value(x[2], m);
      case OPCODE_case: { int r = 0; for (ExprOrOpArgNode y : x) { ExprOrOpArgNode[] p = ((OpApplNode) y).getArgs(); if (p[0] != null) value(p[0], m); r |= value(p[1], m); } return r; }
      case OPCODE_exc: { int r = value(x[0], m); for (int i = 1; i < x.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) x[i]).getArgs(); for (ExprOrOpArgNode y : ((OpApplNode) p[0]).getArgs()) gives(value(y, m)); int w = with(value(p[1], m)); r |= ((OpApplNode) p[0]).getArgs().length > 1 ? w | with(w) : w; } return r; }
      case OPCODE_fa: case OPCODE_rs: { int f = value(x[0], m); gives(value(x[1], m)); return part(f); }
      case OPCODE_prime: return value(x[0], 1);
      case OPCODE_nop: return value(x[0], m);
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: { int w = value(x[0], m); if (op != OPCODE_eq) seeks(op == OPCODE_in ? w : part(w)); int v = value(x[1], m); assign(x[0], m, op == OPCODE_eq ? v : op == OPCODE_in ? part(v) : v & (INSIDE | WITHIN)); return 0; }
      case OPCODE_cl: case OPCODE_land: case OPCODE_dl: case OPCODE_lor: case OPCODE_lnot: case OPCODE_implies: case OPCODE_equiv: case OPCODE_noteq: case OPCODE_notin: case OPCODE_be: case OPCODE_bf: case OPCODE_enabled: for (ExprOrOpArgNode y : x) { int w = value(y, m); if (op == OPCODE_notin) seeks(w); } return 0;
      // Steps look at their second part in both states. The rest is nothing that a value comes out of, or nothing that is known here.
      case OPCODE_uc: case OPCODE_uf: case OPCODE_ue: for (ExprOrOpArgNode y : x) value(y, m); return 0; // TLC fails there
      default: for (ExprOrOpArgNode y : x) { if (y instanceof OpArgNode) { lost = true; continue; } value(y, m); value(y, 1); } return op == OPCODE_sa || op == OPCODE_aa || op == OPCODE_unchanged || op == OPCODE_box || op == OPCODE_diamond || op == OPCODE_wf || op == OPCODE_sf || op == OPCODE_leadto ? 0 : ALL;
    }
  }
  /** TLC gives a variable its value where that stands behind the primed variable, or, in the initial predicate, behind the variable. If a name stands for the variable, it can be any of them. */
  private void assign(SemanticNode to, int m, int v) {
    if (to instanceof LabelNode) { assign(((LabelNode) to).getBody(), m, v); return; } if (!(to instanceof OpApplNode)) return; OpApplNode a = (OpApplNode) to; boolean primed = BuiltInOPs.getOpCode(a.getOperator().getName()) == OPCODE_prime;
    if (primed) { if (!(a.getArgs()[0] instanceof OpApplNode)) return; a = (OpApplNode) a.getArgs()[0]; } else if (!initial && BuiltInOPs.getOpCode(a.getOperator().getName()) != 0) return;
    SymbolNode n = a.getOperator(); if (BuiltInOPs.getOpCode(n.getName()) != 0) return; int k = own(n) ? n.getName().getVarLoc() : -1; if (k >= 0 && !primed && !initial) return;
    for (int i = 0; i < vars.length; i++) if ((k < 0 || i == k) && (vars[i] | v) != vars[i]) { vars[i] |= v; changed = true; }
  }
  /** Whether a name is a variable of the specification itself. One of a module that is used as an instance stands for something else, and can have the same name. */
  private boolean own(SymbolNode n) { return n.getKind() == ASTConstants.VariableDeclKind && !names.get(0).containsKey(n) && !names.get(1).containsKey(n); }
  private int name(SymbolNode n, Object v, ExprOrOpArgNode[] x, int m) {
    if (n.getKind() == ASTConstants.VariableDeclKind) { if (!own(n)) return names.get(m).getOrDefault(n, 0); int k = n.getName().getVarLoc(); if (k < 0 || k >= vars.length) { lost = true; return ALL; } return m == 1 || raw ? vars[k] : vars[k] & ~KEPT; }
    if (v instanceof LazyValue) { context(((LazyValue) v).con, m); return value(((LazyValue) v).expr, m); }
    if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; FormalParamNode[] p = d.getParams(); for (int i = 0; i < p.length && i < x.length; i++) bind(p[i], x[i], m); return value(d.getBody(), m); }
    if (v instanceof OpValue) return java((OpValue) v, x, m);
    // TLC has worked it out before the search. The text can be another one than the configuration says, and what it says can fail. So only the value counts, unless that is an object which TLC works on later on.
    if (v instanceof Value) return Compiler.plain((Value) v) ? listed.computeIfAbsent(v, k -> intervals((Value) k)) : of((Value) v, new int[] {2000});
    if (!(v instanceof OpDeclNode || v instanceof FormalParamNode)) { lost = true; return ALL; } // the name of a theorem or an assumption: nobody has looked at its formula
    if (passed.containsKey(n)) { int r = 0, all = 0; for (ExprOrOpArgNode y : x) if (y instanceof OpArgNode) return ALL; else all |= value(y, m); for (SymbolNode o : new ArrayList<>(passed.get(n))) r |= called(o, x, all, m); return r; }
    Integer r = names.get(m).get(n); if (r != null) { for (ExprOrOpArgNode y : x) if (!(y instanceof OpArgNode)) value(y, m); return r; }
    changed |= !waiting.get(m).contains(n) && waiting.get(m).add(n); return x.length > 0 ? ALL : 0; // nobody has bound it so far
  }
  private final List<Set<SymbolNode>> waiting = List.of(Collections.newSetFromMap(new IdentityHashMap<>()), Collections.newSetFromMap(new IdentityHashMap<>()));
  /** An operator that was passed on, with these arguments, or with others of which only `v` is known. */
  private int called(SymbolNode o, ExprOrOpArgNode[] x, int v, int m) {
    int op = BuiltInOPs.getOpCode(o.getName()); Object d = tool.lookup(o, Context.Empty, false); if (op == 0 && d instanceof OpDefNode) op = BuiltInOPs.getOpCode(((OpDefNode) d).getName()); if (op != 0) { lost |= op == OPCODE_domain; if (x != null) for (ExprOrOpArgNode y : x) value(y, m); return some(v); }
    if (d instanceof OpDefNode) { FormalParamNode[] p = ((OpDefNode) d).getParams(); for (int i = 0; i < p.length; i++) if (x != null && i < x.length) bind(p[i], x[i], m); else both(p[i], v); return value(((OpDefNode) d).getBody(), m); }
    if (d instanceof OpValue && x == null) { sees |= QuietTool.finite(d) && (v & LAMBDA) != 0; if (QuietTool.strange(d) || QuietTool.method(d).equals("tlc2.overrides.Functions.foldFunctionOnSet")) gives(ALL); } if (d instanceof OpValue) return x != null ? java((OpValue) d, x, m) : QuietTool.strange(d) ? ALL : java(QuietTool.method(d), v);
    if (passed.containsKey(o)) { int r = 0; if (depth > 20) return ALL; depth++; try { for (SymbolNode y : new ArrayList<>(passed.get(o))) r |= called(y, x, v, m); } finally { depth--; } return r; } lost |= !(d instanceof Value || d instanceof OpDeclNode || d instanceof FormalParamNode); return ALL;
  }
  private int depth;
  private int java(OpValue f, ExprOrOpArgNode[] x, int m) {
    int v = 0; List<SymbolNode> ops = new ArrayList<>(); for (ExprOrOpArgNode y : x) if (y instanceof OpArgNode) ops.add(((OpArgNode) y).getOp()); else v |= value(y, m); if (QuietTool.finite(f)) { looked.add(x); sees |= (v & LAMBDA) != 0; } if (QuietTool.strange(f)) gives(ALL); else if (QuietTool.method(f).equals("tlc2.overrides.Functions.foldFunctionOnSet")) gives(part(value(x[3], m))); if (!(f instanceof MethodValue || f instanceof EvaluatingValue) || QuietTool.strange(f)) { lost |= !ops.isEmpty(); return ALL; }
    // An operator as an argument gets values from the others, parts of them, and what it has made itself.
    if (!ops.isEmpty()) { v |= part(v) | with(v) | lambdas(v); for (SymbolNode o : ops) { int k = v | java.get(1).getOrDefault(o, 0), r = called(o, null, k | part(k) | lambdas(k), m); r |= lambdas(r); put(java.get(1), o, r | with(r)); v |= r | with(r); } }
    return java(QuietTool.method(f), v);
  }
  private final List<Map<Object, Integer>> java = List.of(new IdentityHashMap<>(), new IdentityHashMap<>());
  /** What comes out of an operator in Java. TLC's own and the CommunityModules make no function that is kept as it was written, but they can give back one that they have got. */
  private static int java(String s, int v) {
    int i = s.lastIndexOf('.'); String c = s.substring(0, Math.max(0, i)), n = s.substring(i + 1);
    if (s.equals("tlc2.module.TLC.Assert") || s.equals("tlc2.module.TLC.ToString")) return 0; // TRUE or an error, and a string
    if (s.equals("tlc2.module.Naturals.DotDot") || s.equals("tlc2.module.Integers.DotDot")) return INTERVAL; if (c.equals("tlc2.module.Naturals") || c.equals("tlc2.module.Integers")) return n.equals("Nat") || n.equals("Int") ? SET : 0; if (c.equals("tlc2.module.FiniteSets") || s.equals("tlc2.module.Sequences.Len")) return 0;
    if (c.equals("tlc2.module.Sequences")) return n.equals("Head") ? part(v) : n.equals("Seq") ? SET | made(v) : with(v) | v & WITHIN; if (s.equals("tlc2.module.TLC.MakeFcn")) return with(v); if (s.equals("tlc2.module.TLC.CombineFcn")) return v & (INSIDE | WITHIN); if (s.equals("tlc2.module.TLCEval.tlcEval")) return v & (SET | INSIDE | WITHIN);
    return c.equals("tlc2.module.TLC") || c.equals("tlc2.module.Bags") || c.startsWith("tlc2.overrides.") && !c.equals("tlc2.overrides.TLCExt") ? some(v) : ALL; // what comes out of a register or a trace can be anything
  }
  /** Something that is made of others, or one of them, or a part of one. */
  private static int some(int v) { return v | part(v) | with(v) | lambdas(v) | SET | INTERVAL | (SET | INTERVAL) << 3; }
  /** The same for functions that somebody has written: once there is one, it can be anywhere. */
  private static int lambdas(int v) { return (v & (LAMBDA | WITHIN)) != 0 ? LAMBDA | WITHIN : 0; }
  /** The same for a constant that has lists of everything in it. A specification can bring tables with hundreds of thousands of values, so each is looked at once. */
  private final Map<Object, Integer> listed = new IdentityHashMap<>();
  private static int intervals(Value v) {
    if (v instanceof IntervalValue) return INTERVAL; if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; return (f.domain == null ? 0 : intervals(f.domain)) | intervals(f.values); }
    return v instanceof TupleValue ? intervals(((TupleValue) v).elems) : v instanceof RecordValue ? intervals(((RecordValue) v).values) : v instanceof SetEnumValue ? intervals(((SetEnumValue) v).elems.toArray()) : 0;
  }
  private static int intervals(Value[] l) { int r = 0; for (Value x : l) r |= with(intervals(x)); return r; }
  /** The same for a value that is there already. What a function or filter in it works out later is looked at, too. */
  private int of(Value v, int[] left) {
    if (--left[0] < 0) return ALL; if (v instanceof IntervalValue) return INTERVAL; if (v instanceof IntValue || v instanceof StringValue || v instanceof ModelValue || v instanceof BoolValue || v instanceof OpValue) return 0;
    if (v instanceof TupleValue) return of(((TupleValue) v).elems, left); if (v instanceof RecordValue) return of(((RecordValue) v).values, left); if (v instanceof SetEnumValue) return of(((SetEnumValue) v).elems.toArray(), left);
    if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; return (f.domain == null ? 0 : of(f.domain, left)) | of(f.values, left); }
    if (v instanceof FcnLambdaValue) {
      FcnLambdaValue f = (FcnLambdaValue) v; if (f.hasRcd()) return LAMBDA | of(f.getRcd(), left) | (odd(f) ? FUNCTION : 0); if (f.held().length > 0) return ALL; FcnParams p = f.getParams(); int d = LAMBDA | (odd(f) ? FUNCTION : 0); boolean one = p.length() == 1 && !p.isTuples[0];
      for (int i = 0; i < p.domains.length; i++) { int k = of(p.domains[i], left); over(k); d |= k & (INSIDE | WITHIN) | made(k) & ~LAMBDA; for (FormalParamNode x : p.formals[i]) both(x, (p.isTuples[i] ? any(k) : part(k)) | (one ? given : any(given))); }
      // One that uses itself has itself among its names. What is known so far of the value of its body is known of that name, too: it grows until nothing changes any more.
      SemanticNode b = f.getBody(); if (!inside.add(v)) return d | with(all.get(0).getOrDefault(b, 0) | all.get(1).getOrDefault(b, 0)); try { context(f.getCon(), 0); return d | with(value(b, 0)); } finally { inside.remove(v); }
    }
    if (v instanceof SetPredValue) { SetPredValue p = (SetPredValue) v; int k = p.inVal == null ? ALL : of(p.inVal, left); if (p.vars instanceof FormalParamNode) both((FormalParamNode) p.vars, sought | part(k)); else if (p.vars instanceof FormalParamNode[]) for (FormalParamNode x : (FormalParamNode[]) p.vars) both(x, sought | any(k)); if (p.con != null) context(p.con, 0); value(p.pred, 0); return SET | k & (INSIDE | WITHIN | LAMBDA); }
    if (v instanceof UserValue) { Value s = tlc2.value.impl.Filled.range(v); return SET | (s == null ? 0 : made(of(s, left))); }
    if (v instanceof Enumerable) { int r = SET; for (Value x : tlc2.value.impl.Filled.parts(v)) { int k = of(x, left); r |= k & (INSIDE | LAMBDA) | (k & PART) >> 1 | ((k & WITHIN) != 0 ? WITHIN : 0); } return r; } return ALL;
  }
  private final Set<Value> inside = Collections.newSetFromMap(new IdentityHashMap<>());
  private int of(Value[] l, int[] left) { int r = 0; for (Value x : l) if (!(x instanceof IntValue || x instanceof StringValue || x instanceof ModelValue || x instanceof BoolValue)) r |= with(of(x, left)); return r; }

  /** Whether one of the places that were found is in an expression, or in what it uses. */
  private boolean reaches(SemanticNode e, Set<Object> had) {
    if (e == null || !had.add(e)) return false;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); if (domain(n) && (!met(e) || found.contains(e)) || symbol(n, had)) return true; for (ExprOrOpArgNode x : a.getArgs()) if (reaches(x, had)) return true; ExprNode[] b = a.getBdedQuantBounds(); if (b != null) for (ExprNode x : b) if (reaches(x, had)) return true; return false;
      }
      case ASTConstants.LabelKind: return reaches(((LabelNode) e).getBody(), had);
      case ASTConstants.LetInKind: return reaches(((LetInNode) e).getBody(), had);
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) if (reaches(s.getExpr(), had)) return true; return reaches(((SubstInNode) e).getBody(), had);
      case ASTConstants.OpArgKind: return symbol(((OpArgNode) e).getOp(), had);
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return false;
      default: return true;
    }
  }
  /** What a function or a filter in a value works out later. */
  private static void bodies(Value v, java.util.function.Consumer<SemanticNode> to, int d, Set<Value> had) {
    if (Compiler.plain(v) || !had.add(v)) return; if (d > 40) throw new IllegalArgumentException("a deep value"); if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; to.accept(f.getBody()); context(f.getCon(), to, d, had); for (Value x : f.held()) bodies(x, to, d + 1, had); if (f.hasRcd()) bodies(f.getRcd(), to, d + 1, had); }
    if (v instanceof SetPredValue) { SetPredValue p = (SetPredValue) v; to.accept(p.pred); if (p.con != null) context(p.con, to, d, had); if (p.inVal != null) bodies(p.inVal, to, d + 1, had); return; }
    for (Value x : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : tlc2.value.impl.Filled.parts(v)) bodies(x, to, d + 1, had); if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) bodies(x, to, d + 1, had);
  }
  private static void context(Context c, java.util.function.Consumer<SemanticNode> to, int d, Set<Value> had) { for (; c != null && !c.isEmpty(); c = c.next()) { Object v = c.getValue(); if (v instanceof LazyValue) { to.accept(((LazyValue) v).expr); context(((LazyValue) v).con, to, d, had); } else if (v instanceof OpDefNode) to.accept(((OpDefNode) v).getBody()); else if (v instanceof Value && !(v instanceof OpValue)) bodies((Value) v, to, d + 1, had); } }
  private boolean domain(SymbolNode n) { int op = BuiltInOPs.getOpCode(n.getName()); if (op == 0 && n instanceof OpDefNode) { Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode) op = BuiltInOPs.getOpCode(((OpDefNode) v).getName()); } return op == OPCODE_domain; }
  private boolean symbol(SymbolNode n, Set<Object> had) {
    if (BuiltInOPs.getOpCode(n.getName()) != 0 || n.getKind() == ASTConstants.VariableDeclKind) return false; Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode) return reaches(((OpDefNode) v).getBody(), had); if (v instanceof LazyValue) return true; if (v instanceof Value && !(v instanceof OpValue) && !Compiler.plain((Value) v)) { boolean[] r = {false}; bodies((Value) v, x -> r[0] |= reaches(x, had), 0, Collections.newSetFromMap(new IdentityHashMap<>())); return r[0]; }
    if (passed.containsKey(n) && had.add(n)) for (SymbolNode o : passed.get(n)) if (symbol(o, had)) return true; return !(v instanceof Value || v instanceof OpDeclNode || v instanceof FormalParamNode);
  }
}
