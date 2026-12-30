package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.Action;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Functions and filters that TLC keeps as they were written, with a body that somebody notices when it is worked out: `[s \in SUBSET S |-> RandomElement(1..5)]`, `{s \in SUBSET S : PrintT(s)}`. TLC works the body out whenever somebody applies the one or looks for something in the other, and which objects it lists when depends on what it has
 * done with them before. Such a value can get into a state, and there nobody sees it any more who looks at an expression: it draws or prints when somebody reads the variable, takes the fingerprint, or writes the text of an error. The code has values of its own, with other objects, so there would be other states than in TLC, or another verdict.
 * In a specification that has one, TLC does everything.
 *
 * This doesn't ask what becomes of such a value, only whether there can be one: the brackets of a function or a filter with such a body, or an argument that somebody notices, which is put off and can get into such brackets. A body counts with all that it uses, see `Pure`. What is not known here counts as one.
 */
final class Held implements ToolGlobals {
  private static Tool last; private static boolean says;
  /** Whether there is one in what TLC can work out in this run. */
  static synchronized boolean in(Tool t) { if (last != t) { says = new Held(t).any(); last = t; } return says; }

  private final Tool tool; private final Pure pure; private final Set<Object> met = Collections.newSetFromMap(new IdentityHashMap<>()); private final Map<Object, Boolean> makes = new IdentityHashMap<>();
  private Held(Tool t) { tool = t; pure = new Pure(t); pure.again = true; } // `ToString` alone makes a string at most, and doesn't count
  private boolean any() {
    try {
      for (int i = 0; i < tool.getInitStateSpec().size(); i++) if (in(tool.getInitStateSpec().elementAt(i))) return true;
      for (Action[] l : new Action[][] {tool.getActions(), tool.getInvariants(), tool.getImpliedInits(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) if (in(a)) return true;
      for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints(), tool.getAssumptions()}) for (ExprNode e : l) if (in(e)) return true;
      Object y = tool.hasSymmetry() ? tool.getSpecProcessor().getUnprocessedDefns().get(tool.getModelConfig().getSymmetry()) : null; if (tool.hasSymmetry() && (!(y instanceof OpDefNode) || in(((OpDefNode) y).getBody()))) return true;
      if (in(tool.getViewSpec())) return true;
      // TLC works these out itself, when the search is over. With `-continue` it goes on behind the trace of an error, so there they count, to be careful.
      if (!tlc2.TLCGlobals.continuation) return false; for (Action a : tool.getPostConditionSpecs()) if (in(a)) return true; return tool.hasAlias() && in(tool.getAliasSpec());
    } catch (RuntimeException | StackOverflowError e) { return true; }
  }
  private boolean in(Action a) { return in(a.con, a.pred) || in(a.pred); }
  /** What the names in a context stand for. One that is put off counts like an argument of `e`. */
  private boolean in(Context c, SemanticNode e) {
    for (; !c.isEmpty(); c = c.next()) {
      Object v = c.getValue(); if (v instanceof LazyValue) { LazyValue l = (LazyValue) v; if (in(l.con, l.expr) || in(l.expr) || !pure.of(l.expr) && (makes(e) || makes(l.expr))) return true; }
      else if (v instanceof SymbolNode ? symbol((SymbolNode) v) : v != null && !(v instanceof OpValue) && !(v instanceof Value && pure.finished((Value) v))) return true;
    }
    return false;
  }
  private boolean in(SemanticNode e) {
    if (e == null || !met.add(e)) return false;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; if (brackets(a) && !pure.of(a.getArgs()[0]) || symbol(a.getOperator())) return true;
        for (ExprOrOpArgNode x : a.getArgs()) if (in(x)) return true; for (ExprNode x : a.getBdedQuantBounds()) if (in(x)) return true; return BuiltInOPs.getOpCode(a.getOperator().getName()) == 0 && puts(tool.lookup(a.getOperator(), Context.Empty, false), a.getArgs());
      }
      case ASTConstants.LetInKind: return in(((LetInNode) e).getBody()); // a definition in it counts where it is used
      case ASTConstants.SubstInKind: return in(((SubstInNode) e).getSubsts(), ((SubstInNode) e).getBody());
      case ASTConstants.APSubstInKind: return in(((APSubstInNode) e).getSubsts(), ((APSubstInNode) e).getBody()); // the formula of a theorem or an assumption of an instance
      case ASTConstants.LabelKind: return in(((LabelNode) e).getBody());
      case ASTConstants.OpArgKind: return symbol(((OpArgNode) e).getOp());
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return false;
      default: return true;
    }
  }
  private boolean in(Subst[] l, SemanticNode e) { for (Subst s : l) if (in(s.getExpr()) || !pure.of(s.getExpr()) && makes(e)) return true; return in(e); }
  private boolean symbol(SymbolNode n) {
    if (BuiltInOPs.getOpCode(n.getName()) != 0) return false; Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode) return BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && in(((OpDefNode) v).getBody()); if (v instanceof ThmOrAssumpDefNode) return in(((ThmOrAssumpDefNode) v).getBody());
    if (v instanceof Value && !(v instanceof OpValue)) return !pure.finished((Value) v); return !(v instanceof OpValue || v instanceof OpDeclNode || v instanceof FormalParamNode);
  }
  /** Whether a definition gets an argument that somebody notices, and has brackets that it can get into, or another argument has: it is put off, and worked out in there. Nobody knows here what an operator does that is an argument itself. */
  private boolean puts(Object d, ExprOrOpArgNode[] args) {
    boolean odd = false; for (ExprOrOpArgNode x : args) odd |= !pure.of(x); if (!odd || d instanceof OpValue) return false;
    if (!(d instanceof OpDefNode)) return true; if (BuiltInOPs.getOpCode(((OpDefNode) d).getName()) != 0) return false; if (makes(((OpDefNode) d).getBody())) return true; for (ExprOrOpArgNode x : args) if (makes(x)) return true; return false;
  }
  private boolean brackets(OpApplNode a) { int op = BuiltInOPs.getOpCode(a.getOperator().getName()); return op == OPCODE_fc || op == OPCODE_nrfs || op == OPCODE_rfs || op == OPCODE_sso; }
  /** Whether there are such brackets in an expression, or in a definition that it uses. */
  private boolean makes(SemanticNode e) {
    if (e == null) return false; Boolean k = makes.putIfAbsent(e, false); if (k != null) return k; boolean r = false;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; r = brackets(a) || made(a.getOperator()); for (ExprOrOpArgNode x : a.getArgs()) r |= makes(x); for (ExprNode x : a.getBdedQuantBounds()) r |= makes(x); break; }
      case ASTConstants.LetInKind: r = makes(((LetInNode) e).getBody()); break;
      case ASTConstants.SubstInKind: r = makes(((SubstInNode) e).getBody()); for (Subst s : ((SubstInNode) e).getSubsts()) r |= makes(s.getExpr()); break;
      case ASTConstants.APSubstInKind: r = makes(((APSubstInNode) e).getBody()); for (Subst s : ((APSubstInNode) e).getSubsts()) r |= makes(s.getExpr()); break;
      case ASTConstants.LabelKind: r = makes(((LabelNode) e).getBody()); break;
      case ASTConstants.OpArgKind: r = made(((OpArgNode) e).getOp()); break;
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: break;
      default: r = true;
    }
    makes.put(e, r); return r;
  }
  private boolean made(SymbolNode n) { Object v = BuiltInOPs.getOpCode(n.getName()) != 0 ? null : tool.lookup(n, Context.Empty, false); return v instanceof OpDefNode ? BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && makes(((OpDefNode) v).getBody()) : v instanceof ThmOrAssumpDefNode ? makes(((ThmOrAssumpDefNode) v).getBody()) : v instanceof LazyValue; }
}
