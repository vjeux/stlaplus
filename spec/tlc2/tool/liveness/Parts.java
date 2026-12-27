package tlc2.tool.liveness;

import tla2sany.semantic.ExprNode;
import tla2sany.semantic.LevelConstants;
import tlc2.util.Context;

/** What a predicate in one of TLC's temporal formulas is made of, for the compiler of specifications: most of TLC's classes for it can only be seen in this package. */
public final class Parts {
  public static final int BOOL = 0, NOT = 1, AND = 2, OR = 3, STATE = 4, ENABLED = 5, STEP = 6;
  public final int kind;
  /** TLC's own object. */
  public final LiveExprNode node;
  public Parts[] of = new Parts[0];
  /** For BOOL. */
  public boolean value;
  /** The formula or action, and v for <A>_v, [A]_v and ENABLED of these, else null. */
  public ExprNode body, sub; public boolean box; public Context con;
  /** For the last three kinds: equal ones have the same number, see `number`. */
  public int number = -1;
  /** Whether it can print: then it is evaluated as often as TLC does it, each time. */
  public boolean loud;
  private Parts(int kind, LiveExprNode node) { this.kind = kind; this.node = node; }

  /** Gives numbers to the parts that are evaluated: `one` gets those that look at one state, `two` those that look at a step, each once. TLC finds two of them equal if they come from the same place of the formula. */
  public static void number(Parts x, java.util.List<Parts> one, java.util.List<Parts> two) { for (Parts y : x.of) number(y, one, two); if (x.kind >= STATE) x.number = find(x.kind == STEP ? two : one, x); }
  /** The number of an equal test in the list. If there is none, this one is added. */
  public static int find(java.util.List<Parts> l, Parts x) { for (int i = 0; i < l.size(); i++) if (l.get(i).node == x.node || l.get(i).node.equals(x.node)) return i; l.add(x); return l.size() - 1; }

  /** Null if there is something else in it, a temporal operator for example. */
  public static Parts of(LiveExprNode n) {
    if (n instanceof LNBool) { Parts p = new Parts(BOOL, n); p.value = ((LNBool) n).b; return p; }
    if (n instanceof LNNeg) { Parts p = new Parts(NOT, n), x = of(((LNNeg) n).getBody()); p.of = new Parts[] {x}; return x == null ? null : p; }
    if (n instanceof LNConj) { LNConj c = (LNConj) n; Parts p = new Parts(AND, n); p.of = new Parts[c.getCount()]; for (int i = 0; i < p.of.length; i++) if ((p.of[i] = of(c.getBody(i))) == null) return null; return p; }
    if (n instanceof LNDisj) { LNDisj c = (LNDisj) n; Parts p = new Parts(OR, n); p.of = new Parts[c.getCount()]; for (int i = 0; i < p.of.length; i++) if ((p.of[i] = of(c.getBody(i))) == null) return null; return p; }
    if (n instanceof LNStateAST) { Parts p = new Parts(STATE, n); p.body = ((LNStateAST) n).getBody(); p.con = ((LNStateAST) n).getContext(); return p; }
    if (n instanceof LNStateEnabled) { LNStateEnabled e = (LNStateEnabled) n; Parts p = new Parts(ENABLED, n); p.body = e.getPred(); p.sub = e.getSubscript(); p.box = e.isBox(); p.con = e.getContext(); return p; }
    if (n instanceof LNAction) { LNAction e = (LNAction) n; Parts p = new Parts(STEP, n); p.body = e.getBody(); p.sub = e.getSubscript(); p.box = e.isBox(); p.con = e.getContext(); return p; }
    return null;
  }
  /** The predicates that a state has to satisfy to be consistent with a node of the tableau, in the order in which TLC looks at them. */
  public static LiveExprNode[] tests(TBGraphNode n) {
    TBPar p = n.getPar(); int k = 0; LiveExprNode[] l = new LiveExprNode[p.size()];
    for (int i = 0; i < l.length; i++) if (p.exprAt(i).getLevel() <= LevelConstants.VariableLevel) l[k++] = p.exprAt(i); // as in TBGraphNode
    return java.util.Arrays.copyOf(l, k);
  }
  public static int promises(OrderOfSolution o) { return o.getPromises().length; }
  /** Numbers of tests in the order of solution: <>[] of steps, []<> of states, []<> of steps. */
  public static int[][] model(PossibleErrorModel m) { return new int[][] {m.EAAction, m.AEState, m.AEAction}; }
  /** Whether the node keeps a promise. */
  public static boolean fulfills(OrderOfSolution o, int promise, TBGraphNode n) { return n.getPar().isFulfilling(o.getPromises()[promise]); }
}
