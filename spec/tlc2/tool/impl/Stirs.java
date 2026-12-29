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
  private final Tool tool; private final Set<SymbolNode> inner = Collections.newSetFromMap(new IdentityHashMap<>()); private int now; private boolean bad; private Stirs(Tool t) { tool = t; }
  /** For the definition with the number i (`OpDefNode.number`, from 1 on): whose bodies have its name, `count[i]` of them, each once. */
  private int[][] users; private int[] count;
  /**
   * Whether there is a number or a string without a value. TLC gives one to each that it comes to when it goes through the modules, and it doesn't come to those in WITH, if an instance has theorems and assumptions and nothing else. Then `null` is what it has for them, and it goes on with that as far as it gets. In a frame that
   * is a name that nobody has worked out yet.
   */
  private boolean blank;
  /** Looks at all definitions. False if TLC has to work them out. */
  static boolean mark(Tool t, ModuleNode[] all) {
    Stirs s = new Stirs(t); List<SymbolNode> l = new ArrayList<>(); for (ModuleNode m : all) for (SymbolNode[] of : new SymbolNode[][] {m.getOpDefs(), m.getThmOrAssDefs()}) for (SymbolNode d : of) if (Quick.text(d) != null && (d.number == 0 || d.number > l.size() || l.get(d.number - 1) != d)) { l.add(d); d.number = l.size(); }
    int n = l.size(); s.users = new int[n + 1][]; s.count = new int[n + 1]; boolean[] stirs = new boolean[n + 1]; int[] todo = new int[n + 1]; int left = 0;
    try { for (int i = 1; i <= n; i++) { s.now = i; s.bad = false; if (!s.inner.isEmpty()) s.inner.clear(); s.look(Quick.text(l.get(i - 1)), 0); if (s.bad) { stirs[i] = true; todo[left++] = i; } } s.now = 0; for (ModuleNode m : all) for (AssumeNode a : m.getAssumptions()) s.look(a.getAssume(), 0); } catch (StackOverflowError e) { for (SymbolNode d : l) { d.still = false; d.number = 0; } return false; }
    while (left > 0) { int i = todo[--left]; for (int k = 0; k < s.count[i]; k++) { int u = s.users[i][k]; if (!stirs[u]) { stirs[u] = true; todo[left++] = u; } } }
    for (int i = 1; i <= n; i++) { SymbolNode d = l.get(i - 1); d.still = !stirs[i]; d.number = 0; }
    return !s.blank;
  }
  /** The same for an expression that stands in no definition, when the definitions have been looked at. */
  static boolean still(Tool t, SemanticNode e) { Stirs s = new Stirs(t); s.marked = true; try { s.look(e, 0); } catch (StackOverflowError x) { return false; } return !s.bad; }
  private boolean marked;
  private void used(int i) { if (now == 0) return; int[] u = users[i]; int n = count[i]; if (n > 0 && u[n - 1] == now) return; if (u == null) users[i] = u = new int[4]; else if (n == u.length) users[i] = u = Arrays.copyOf(u, 2 * n); u[n] = now; count[i] = n + 1; }
  private void name(SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind || n.getKind() == ASTConstants.VariableDeclKind) return; Object v = tool.lookup(n, Context.Empty, false);
    if (v instanceof OpDefNode) {
      OpDefNode d = (OpDefNode) v; int k = BuiltInOPs.getOpCode(d.getName()); if (k != 0) op(k); else if (d.number != 0) used(d.number); else if (marked && d.still) return;
      // A LAMBDA, or an operator of a LET: no definition of a module, so what it comes to belongs to the one that it stands in.
      else if (inner.add(d)) { if (d.getBody() == null) bad = true; else look(d.getBody(), 0); }
    }
    // The name of a theorem or an assumption stands for its formula, with what an instance puts into it: one more definition.
    else if (v instanceof ThmOrAssumpDefNode) { SymbolNode d = (SymbolNode) v; if (d.number != 0) used(d.number); else if (marked && d.still) return; else if (inner.add(d)) { if (Quick.text(d) == null) bad = true; else look(Quick.text(d), 0); } }
    // Everything else counts as something that does.
    else bad |= !(v instanceof OpDeclNode || v instanceof Value && !(v instanceof LazyValue || v instanceof OpLambdaValue || v instanceof EvaluatingValue && !QuietTool.method(v).equals("tlc2.module.TLCEval.tlcEval")));
  }
  private void op(int k) { bad |= k == OPCODE_prime || k == OPCODE_unchanged || k == OPCODE_enabled || k == OPCODE_sa || k == OPCODE_aa || k == OPCODE_cdot || k > OPCODE_cdot; }
  private void look(SemanticNode e, int d) {
    if (e == null) return;
    switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: blank |= e.getToolObject(tool.toolId) == null; return;
      case ASTConstants.AtNodeKind: return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), d); return;
      case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp()); return;
      case ASTConstants.LetInKind: for (OpDefNode x : ((LetInNode) e).getLets()) look(x.getBody(), d); look(((LetInNode) e).getBody(), d); return;
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; int k = BuiltInOPs.getOpCode(a.getOperator().getName()); if (k == 0) name(a.getOperator()); else op(k);
        for (ExprOrOpArgNode x : a.getArgs()) look(x, d); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x, d); return;
      }
      case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) look(x.getExpr(), d); look(((SubstInNode) e).getBody(), d); return;
      case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) look(x.getExpr(), d); look(((APSubstInNode) e).getBody(), d); return;
      default: bad = true;
    }
  }
}
