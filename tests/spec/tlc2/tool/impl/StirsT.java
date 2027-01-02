package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Which definitions ask for a value in another state than the one that they are worked out in: with a prime, UNCHANGED, [A]_v or <<A>>_v, ENABLED, or something of temporal logic, themselves or in a definition that they come to. In all others, an argument has the same value whenever somebody
 * asks for it, so names that stand for the same argument can have it together. What is not known here counts as one that does.
 *
 * The first version of `Stirs`, which finds the same with tables by identity, to compare with: `java -cp CLASSES:tests-classes tlc2.tool.impl.StirsT FILE.tla...` says for how many definitions both agree, and ends with 1 if `Stirs` has missed one. It has some more than this one: an operator that is handed on gives a mark to all who could get it, and this one only looks at the text. Run it with `-Xss16m`, and with the CommunityModules on the class path.
 */
public final class StirsT implements ToolGlobals {
  private final Tool tool; private final Map<OpDefNode, Set<OpDefNode>> users = new IdentityHashMap<>(); private final Set<OpDefNode> stirs = Collections.newSetFromMap(new IdentityHashMap<>());
  private final Set<OpDefNode> outer = Collections.newSetFromMap(new IdentityHashMap<>()), inner = Collections.newSetFromMap(new IdentityHashMap<>()); private final Set<ThmOrAssumpDefNode> theorems = Collections.newSetFromMap(new IdentityHashMap<>()); private OpDefNode now; private boolean bad; private StirsT(Tool t) { tool = t; }
  static Set<OpDefNode> stirs(Tool t, ModuleNode[] all) {
    StirsT s = new StirsT(t); List<OpDefNode> l = new ArrayList<>(); for (ModuleNode m : all) for (OpDefNode d : m.getOpDefs()) if (d.getBody() != null) l.add(d); s.outer.addAll(l);
    try { for (OpDefNode d : l) { s.now = d; s.bad = false; s.inner.clear(); s.theorems.clear(); s.look(d.getBody(), 0); if (s.bad) s.stirs.add(d); } } catch (StackOverflowError e) { return new HashSet<>(l); }
    Deque<OpDefNode> q = new ArrayDeque<>(s.stirs); while (!q.isEmpty()) { Set<OpDefNode> u = s.users.get(q.pop()); if (u != null) for (OpDefNode d : u) if (s.stirs.add(d)) q.push(d); }
    return s.stirs;
  }
  private void name(SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind || n.getKind() == ASTConstants.VariableDeclKind) return; Object v = tool.lookup(n, Context.Empty, false);
    // A LAMBDA, or an operator of a LET: no definition of a module, so what it comes to belongs to the one that it stands in.
    if (v instanceof OpDefNode && !outer.contains(v) && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) { if (inner.add((OpDefNode) v)) { if (((OpDefNode) v).getBody() == null) bad = true; else look(((OpDefNode) v).getBody(), 0); } return; }
    if (v instanceof OpDefNode) { if (BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) users.computeIfAbsent((OpDefNode) v, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(now); else op(BuiltInOPs.getOpCode(((OpDefNode) v).getName())); }
    else if (v instanceof ThmOrAssumpDefNode) { if (theorems.add((ThmOrAssumpDefNode) v)) look(((ThmOrAssumpDefNode) v).getBody(), 0); } // the name of a theorem stands for its formula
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
      // What an instance puts in place of a constant or a variable counts for the definition that it stands in front of.
      case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) look(x.getExpr(), d); look(((SubstInNode) e).getBody(), d); return;
      case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) look(x.getExpr(), d); look(((APSubstInNode) e).getBody(), d); return;
      default: bad = true;
    }
  }
  public static void main(String[] a) throws Exception {
    long all = 0, stir = 0, bad = 0, more = 0; int files = 0;
    for (String f : a) {
      Tool t; try { java.io.File x = new java.io.File(f); String m = x.getName().replace(".tla", ""); t = new FastTool(x.getParent(), m, new java.io.File(x.getPath().replace(".tla", ".cfg")).exists() ? m : null, new util.SimpleFilenameToStream(x.getParent())); } catch (Throwable e) { continue; }
      ModuleNode[] l = t.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes(); Stirs.mark(t, l, null); Set<OpDefNode> s = stirs(t, l); files++;
      for (ModuleNode m : l) for (OpDefNode d : m.getOpDefs()) if (d.getBody() != null) { all++; if (s.contains(d)) stir++; if (d.still && s.contains(d) || d.number != 0) { if (bad++ < 20) System.out.println("MISSED " + f + " " + m.getName() + "!" + d.getName()); } else if (!d.still && !s.contains(d)) more++; }
    }
    System.out.println(files + " specifications, " + all + " definitions, " + stir + " ask for another state, " + more + " more by the rule for operators that are handed on, " + bad + " missed"); if (bad > 0 || files == 0) System.exit(1);
  }
}
