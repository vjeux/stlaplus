package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.impl.QuietTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Whether an expression can be evaluated as often as somebody likes, at any time, and nobody notices: nothing in it prints, stores, draws by chance or asks for the time or the level.
 * An error is no reason against it: it comes again. Everything that is not known counts as something that is noticed.
 */
final class Pure {
  private final Tool tool; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
  Pure(Tool t) { tool = t; }

  boolean all(Context c) {
    for (; !c.isEmpty(); c = c.next()) { Object v = c.getValue(); if (v != null && !value(v)) return false; }
    return true;
  }
  private boolean value(Object v) {
    if (v instanceof LazyValue) { LazyValue z = (LazyValue) v; return !seen.add(z) || of(z.expr) && all(z.con); }
    if (v instanceof OpDefNode) return operator((OpDefNode) v);
    if (v instanceof OpValue) return QuietTool.pure(v) && !(v instanceof OpLambdaValue);
    return v instanceof Value || v instanceof SymbolNode && !(v instanceof ThmOrAssumpDefNode);
  }
  private boolean operator(OpDefNode d) { return BuiltInOPs.getOpCode(d.getName()) != 0 || !seen.add(d) || of(d.getBody()); }
  private boolean symbol(SymbolNode n) { return BuiltInOPs.getOpCode(n.getName()) != 0 || value(tool.lookup(n, Context.Empty, false)); }
  boolean of(SemanticNode e) {
    if (e == null) return true;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; if (!symbol(a.getOperator())) return false;
        for (ExprOrOpArgNode x : a.getArgs()) if (!of(x)) return false;
        for (ExprNode x : a.getBdedQuantBounds()) if (!of(x)) return false;
        return true;
      }
      case ASTConstants.LetInKind: { for (OpDefNode d : ((LetInNode) e).getLets()) if (!operator(d)) return false; return of(((LetInNode) e).getBody()); }
      case ASTConstants.SubstInKind: { for (Subst s : ((SubstInNode) e).getSubsts()) if (!of(s.getExpr())) return false; return of(((SubstInNode) e).getBody()); }
      case ASTConstants.LabelKind: return of(((LabelNode) e).getBody());
      case ASTConstants.OpArgKind: return symbol(((OpArgNode) e).getOp());
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return true;
      default: return false;
    }
  }
}
