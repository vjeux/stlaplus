package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.TLCGlobals;
import tlc2.output.MP;
import tlc2.tool.*;
import tlc2.util.Context;
import tlc2.value.IValue;
import tlc2.value.impl.*;

/**
 * What an expression of a fairness condition is worth in one state. For x' \in S in an action A, TLC works S out when it makes the next states, once more for ENABLED <<A>>_v, and again for each step from this state, both for ENABLED and for A itself. S only depends on the state, so its value is kept until the next state comes.
 *
 * TLC would get the same value again, part for part, if nothing that goes into it can be another one by then:
 * - All variables of the state have values that were listed and sorted **before** it was worked out, so nobody changes them any more. With a VIEW that leaves a variable out, the fingerprint hasn't sorted it, and then the expression itself can do that, or the `v` of `<<A>>_v` behind it: what it was worth for the value as it was written is not what it is worth for the sorted one. Up to 1.59.0 that was only asked behind it,
 *   and a violated property with `ToString` in a fairness condition was missed. They are compared as objects: TLC uses one state object for several states while it makes them.
 * - So have all constants in the expression (`Pure.still`). A set that is only listed when somebody needs that finds other errors before and after it.
 * - It doesn't ask for the next state. SANY says so for what is written there, but the configuration can have put a definition with a prime in place of one that it uses. So all that it comes to is looked at (`Pure.state`).
 * - It has no names of whoever stands around it, and nothing in it is drawn by chance, asks for the time or the level, or stores. Nothing prints or warns, so nobody notices that it isn't worked out again.
 * TLC changes values where they stand: it sorts a set when somebody compares it, and from then on `ToString` of a function in it can be another text. So nobody gets the value that is kept, but always a copy, see `Plan`: with the parts in the order in which they came, with the same marks, and with one object where it has the same object twice.
 */
public final class Once {
  static final int ID = FrontEnd.getToolId();
  /** `-Dstla.once.check=true`, for tests: each value that is taken is worked out as well, and compared part for part. */
  public static final boolean CHECK = Boolean.getBoolean("stla.once.check");
  private static final class Entry { final IValue[] state; final Plan value; Entry(IValue[] s, Plan v) { state = s; value = v; } }
  private static final java.util.concurrent.atomic.AtomicInteger workers = new java.util.concurrent.atomic.AtomicInteger();
  private static final ThreadLocal<Integer> ME = ThreadLocal.withInitial(() -> workers.getAndIncrement() & 63);

  final int tool; private final Entry[] kept = new Entry[64]; public Once(int t) { tool = t; }
  /** A copy of the value for this state, if there is one; else null. */
  public Value value(TLCState s) {
    Entry e = kept[ME.get()]; if (e == null || Foreign.any) return null; OpDeclNode[] l = s.getVars(); if (l.length != e.state.length) return null;
    for (int i = 0; i < l.length; i++) if (s.lookup(l[i].getName()) != e.state[i]) return null; return e.value.make();
  }
  /** Before it is worked out: the values of the variables, if nobody can change any of them; else null, and then nothing may be kept. */
  public static IValue[] still(TLCState s) {
    if (Foreign.any) return null; OpDeclNode[] l = s.getVars(); IValue[] x = new IValue[l.length];
    for (int i = 0; i < l.length; i++) { x[i] = s.lookup(l[i].getName()); if (!(x[i] instanceof Value) || !stla.spec.Engine.listed((Value) x[i])) return null; } return x;
  }
  /** Nobody else has seen the value yet. `x`: what `still` has said before it was worked out. `warned`: how many warnings there were then. */
  public void keep(IValue[] x, Value v, int warned) { if (x == null || MP.warned != warned || Foreign.any) return; Plan c = Plan.of(v, MOST); if (c != null) kept[ME.get()] = new Entry(x, c); }

  /** So many parts that are not sorted are made again. */
  private static final int MOST = 20000;

  /** For tests: whether two values are the same part for part: the order, the marks, and where one object stands in several places. */
  static boolean same(Value a, Value b, Map<Value, Value> to, Map<Value, Value> from) {
    if (a == b) return true; if (a.getClass() != b.getClass()) return false; Value o = to.put(a, b), p = from.put(b, a); boolean l = stla.spec.Engine.listed(a);
    if (l && stla.spec.Engine.listed(b)) return a.toString().equals(b.toString()); if (o != null || p != null) return o == b && p == a; if (a.isNormalized() != b.isNormalized() && !(few(a) && few(b))) return false;
    if (a instanceof TupleValue) return same(((TupleValue) a).elems, ((TupleValue) b).elems, to, from); if (a instanceof SetEnumValue) return same(((SetEnumValue) a).elems.toArray(), ((SetEnumValue) b).elems.toArray(), to, from);
    if (a instanceof RecordValue) { RecordValue x = ((RecordValue) a).snapshot(), y = ((RecordValue) b).snapshot(); return Arrays.equals(x.names, y.names) && same(x.values, y.values, to, from); }
    FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; if ((f.domain == null) != (g.domain == null) || f.domain == null && (f.intv.low != g.intv.low || f.intv.high != g.intv.high)) return false;
    return (f.domain == null || same(f.domain, g.domain, to, from)) && same(f.values, g.values, to, from);
  }
  /** With one member or none, a set is the same whether somebody has sorted it or not: only the mark is another one. */
  private static boolean few(Value v) { return v instanceof SetEnumValue && ((SetEnumValue) v).elems.size() <= 1; }
  private static boolean same(Value[] a, Value[] b, Map<Value, Value> to, Map<Value, Value> from) { if (a.length != b.length) return false; for (int i = 0; i < a.length; i++) if (!same(a[i], b[i], to, from)) return false; return true; }

  /** For ENABLED: whether the answer is the same for the same state, and nobody notices if it isn't worked out again. */
  public static boolean quiet(ITool t, Context c, ExprNode... l) {
    if (LazyValue.LAZYEVAL_OFF || TLCGlobals.isCoverageEnabled() || !(t instanceof FastTool)) return false; for (; c != null && !c.isEmpty(); c = c.next()) { Object v = c.getValue(); if (v != null && !(v instanceof Value && stla.spec.Engine.listed((Value) v))) return false; }
    for (ExprNode e : l) if (e != null && !stla.spec.Engine.still((Tool) t, e)) return false; return true;
  }

  /** Finds the expressions in the temporal formulas. Before there are any workers. */
  public static void mark(ITool i) {
    if (!(i instanceof FastTool) || LazyValue.LAZYEVAL_OFF || TLCGlobals.isCoverageEnabled()) return; Tool t = (Tool) i; // `-coverage` counts how often TLC works something out
    if (t.getSpecProcessor().getSpecObj() == null) return; Marks m = new Marks(t);
    for (Action[] l : new Action[][] {t.getTemporals(), t.getImpliedTemporals()}) for (Action a : l) m.walk(a.pred);
  }
  private static final class Marks implements ToolGlobals {
    private final Tool tool; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()), all = Collections.newSetFromMap(new IdentityHashMap<>());
    Marks(Tool t) { tool = t; for (ModuleNode m : t.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes()) for (OpDefNode d : m.getOpDefs()) all.add(d); }
    void walk(SemanticNode e) {
      if (e == null || !seen.add(e)) return;
      switch (e.getKind()) {
        case ASTConstants.LabelKind: walk(((LabelNode) e).getBody()); return;
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) walk(d.getBody()); walk(((LetInNode) e).getBody()); return;
        case ASTConstants.OpApplKind: break;
        default: return;
      }
      OpApplNode a = (OpApplNode) e; if (a.plain() != null) return; SymbolNode n = a.getOperator(); Object v = BuiltInOPs.getOpCode(n.getName()) != 0 ? null : tool.glance(n);
      if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) {
        if (a.getLevel() == LevelConstants.VariableLevel && !plain(((OpDefNode) v).getBody()) && own(a, new ArrayDeque<>(), false) && stla.spec.Engine.state(tool, a)) { a.setToolObject(ID, new Once(tool.getId())); return; }
        walk(((OpDefNode) v).getBody());
      }
      for (ExprOrOpArgNode x : a.getArgs()) walk(x); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) walk(x);
    }
    /** A variable or a list of them. */
    private boolean plain(SemanticNode e) {
      if (!(e instanceof OpApplNode)) return false; OpApplNode a = (OpApplNode) e; if (a.getOperator().getKind() == ASTConstants.VariableDeclKind) return true;
      if (BuiltInOPs.getOpCode(a.getOperator().getName()) != OPCODE_tup) return false; for (ExprOrOpArgNode x : a.getArgs()) if (!plain(x)) return false; return true;
    }
    /** Whether an expression has no name of whoever stands around it. */
    private boolean own(SemanticNode e, Deque<Object> l, boolean at) {
      if (e == null) return true;
      switch (e.getKind()) {
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return true;
        case ASTConstants.AtNodeKind: return at;
        case ASTConstants.LabelKind: return own(((LabelNode) e).getBody(), l, at);
        case ASTConstants.OpArgKind: return name(((OpArgNode) e).getOp(), l);
        case ASTConstants.LetInKind: {
          int k = l.size(); for (OpDefNode d : ((LetInNode) e).getLets()) l.push(d); boolean r = true;
          for (OpDefNode d : ((LetInNode) e).getLets()) { int j = l.size(); for (FormalParamNode p : d.getParams()) l.push(p); r &= own(d.getBody(), l, at); while (l.size() > j) l.pop(); }
          r &= own(((LetInNode) e).getBody(), l, at); while (l.size() > k) l.pop(); return r;
        }
        case ASTConstants.OpApplKind: {
          OpApplNode a = (OpApplNode) e; if (a.plain() != null) return true; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == 0 && !name(a.getOperator(), l)) return false; if (op == OPCODE_uc || op == OPCODE_ue || op == OPCODE_uf) return false;
          if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) if (!own(x, l, at)) return false;
          int k = l.size(); if (a.getBdedQuantSymbolLists() != null) for (FormalParamNode[] q : a.getBdedQuantSymbolLists()) for (FormalParamNode p : q) l.push(p);
          if (a.getUnbdedQuantSymbols() != null) for (FormalParamNode p : a.getUnbdedQuantSymbols()) l.push(p);
          boolean r = true; for (ExprOrOpArgNode x : a.getArgs()) r &= own(x, l, at || op == OPCODE_exc); while (l.size() > k) l.pop(); return r;
        }
        default: return false;
      }
    }
    private boolean name(SymbolNode n, Deque<Object> l) { return n instanceof OpDeclNode || BuiltInOPs.getOpCode(n.getName()) != 0 || all.contains(n) || l.contains(n); }
  }
}
