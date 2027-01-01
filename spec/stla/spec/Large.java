package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.util.Vect;
import tlc2.value.impl.*;

/**
 * How many expressions of a specification TLC can come to, each definition counted once. Before any code is there, the compiler looks through all of them several times, and what it writes grows with them. The largest of 1,336 public ones that people have written has 33,455, and one of 1,300 is in the middle. Those that a program has written,
 * such as an interpreter for another language, have 80,000 and more: there the compiler takes longer than it saves, and most of the work stays with TLC's evaluator, because the code for one step would be too long. So above a limit there is no code, and the evaluator does everything.
 */
final class Large {
  /** `-Dstla.compile.size=N`: code is made for specifications with up to so many expressions. */
  private static final int MOST = Integer.getInteger("stla.compile.size", 50000);
  private final Tool tool; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); private final Deque<SemanticNode> next = new ArrayDeque<>(); private int n;
  private Large(Tool t) { tool = t; }

  private static Tool last; private static int size;
  static boolean is(Tool t) { return size(t) > MOST || again; }
  /** Whether there is a constant in which the same parts stand too often, see `Filled.repeats`. */ private boolean repeats; private static boolean again;
  static synchronized int size(Tool t) {
    if (t == last) return size; Large l = new Large(t); l.all(); size = l.n; again = l.repeats; last = t; if (again) Run.count("no code: a constant that has the same parts in it very often"); Run.count("size\t" + t.getRootName() + "\t" + l.n); return size;
  }

  private void all() {
    Vect<Action> init = tool.getInitStateSpec(); for (int i = 0; i < init.size(); i++) add(init.elementAt(i));
    for (Action[] l : new Action[][] {tool.getActions(), tool.getInvariants(), tool.getImpliedInits(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) add(a);
    for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode e : l) add(e);
    add(tool.getViewSpec()); while (!next.isEmpty()) look(next.pop());
  }
  private void add(SemanticNode e) { if (e != null) next.push(e); }
  private void add(Action a) { add(a.pred); add(a.con); }
  private void add(Context c) { for (; c != null && !c.isEmpty(); c = c.next()) value(c.getValue()); }
  private void value(Object v) {
    if (v instanceof LazyValue) { if (seen.add(v)) { add(((LazyValue) v).expr); add(((LazyValue) v).con); } }
    else if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && seen.add(v)) add(((OpDefNode) v).getBody());
    else if (v instanceof Value && !(v instanceof OpValue) && seen.add(v)) repeats |= tlc2.value.impl.Filled.repeats((Value) v);
  }
  private void name(SymbolNode s) { if (s != null && BuiltInOPs.getOpCode(s.getName()) == 0) value(tool.lookup(s, Context.Empty, false)); }
  private void look(SemanticNode e) {
    n++;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; if (a.plain() != null) { n += a.plain().nodes - 1; return; } name(a.getOperator()); for (ExprOrOpArgNode x : a.getArgs()) add(x); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) add(x); return;
      }
      case ASTConstants.LetInKind: add(((LetInNode) e).getBody()); return; // its definitions come where somebody uses them
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) add(s.getExpr()); add(((SubstInNode) e).getBody()); return;
      case ASTConstants.LabelKind: add(((LabelNode) e).getBody()); return;
      case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp()); return;
      default:
    }
  }
}
