package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Which definitions ask for a value in another state than the one that they are worked out in: with a prime, UNCHANGED, [A]_v or <<A>>_v, ENABLED, or something of temporal logic, themselves or in a definition that they come to. In all others, an argument has the same value whenever somebody
 * asks for it, so names that stand for the same argument can have it together. What is not known here counts as one that does.
 */
final class Stirs implements ToolGlobals {
  private final Tool tool; private final Map<OpDefNode, Set<OpDefNode>> users = new IdentityHashMap<>(); private final Set<OpDefNode> stirs = Collections.newSetFromMap(new IdentityHashMap<>());
  private final Set<OpDefNode> outer = Collections.newSetFromMap(new IdentityHashMap<>()), inner = Collections.newSetFromMap(new IdentityHashMap<>()); private OpDefNode now; private boolean bad; private Stirs(Tool t) { tool = t; }
  static void mark(Tool t, ModuleNode[] all) {
    Stirs s = new Stirs(t); List<OpDefNode> l = new ArrayList<>(); for (ModuleNode m : all) for (OpDefNode d : m.getOpDefs()) if (d.getBody() != null) l.add(d); s.outer.addAll(l);
    try { for (OpDefNode d : l) { s.now = d; s.bad = false; s.inner.clear(); s.look(d.getBody(), 0); if (s.bad) s.stirs.add(d); } } catch (StackOverflowError e) { for (OpDefNode d : l) d.still = false; return; }
    Deque<OpDefNode> q = new ArrayDeque<>(s.stirs); while (!q.isEmpty()) { Set<OpDefNode> u = s.users.get(q.pop()); if (u != null) for (OpDefNode d : u) if (s.stirs.add(d)) q.push(d); }
    for (OpDefNode d : l) d.still = !s.stirs.contains(d);
  }
  private void name(SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind || n.getKind() == ASTConstants.VariableDeclKind) return; Object v = tool.lookup(n, Context.Empty, false);
    // A LAMBDA, or an operator of a LET: no definition of a module, so what it comes to belongs to the one that it stands in.
    if (v instanceof OpDefNode && !outer.contains(v) && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) { if (inner.add((OpDefNode) v)) { if (((OpDefNode) v).getBody() == null) bad = true; else look(((OpDefNode) v).getBody(), 0); } return; }
    if (v instanceof OpDefNode) { if (BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) users.computeIfAbsent((OpDefNode) v, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(now); else op(BuiltInOPs.getOpCode(((OpDefNode) v).getName())); }
    else if (v instanceof LazyValue || v instanceof EvaluatingValue && !QuietTool.method(v).equals("tlc2.module.TLCEval.tlcEval")) bad = true;
  }
  private void op(int k) { bad |= k == OPCODE_prime || k == OPCODE_unchanged || k == OPCODE_enabled || k == OPCODE_sa || k == OPCODE_aa || k == OPCODE_cdot || k > OPCODE_cdot; }
  private void look(SemanticNode e, int d) {
    if (e == null || bad) return;
    switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), d); return;
      case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp()); return;
      case ASTConstants.LetInKind: for (OpDefNode x : ((LetInNode) e).getLets()) look(x.getBody(), d); look(((LetInNode) e).getBody(), d); return;
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; int k = BuiltInOPs.getOpCode(a.getOperator().getName()); if (k == 0) name(a.getOperator()); else op(k);
        for (ExprOrOpArgNode x : a.getArgs()) look(x, d); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x, d); return;
      }
      default: bad = true;
    }
  }
}
