package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Which operators can use themselves. `RECURSIVE` only says that an operator may be used before its definition stands there: specifications that a program has written declare all of their operators like that, and most of them never come back to themselves. Those are
 * operators like any other one.
 *
 * This follows all definitions from one operator on, and keeps the parts in which each one reaches all others (Tarjan's algorithm, without a recursion of its own). An operator that is passed on can be called by whoever gets it. So a definition reaches what it passes on, and one that calls
 * an operator which it has got itself could reach anything: it counts as one that uses itself if it is declared so.
 */
public final class Rings implements ToolGlobals {
  private final Tool tool; public Rings(Tool t) { tool = t; }
  private final Map<OpDefNode, Boolean> known = new IdentityHashMap<>();

  /** Whether an operator that is declared RECURSIVE can use itself. */
  public synchronized boolean itself(OpDefNode d) { if (!d.getInRecursive()) return false; Boolean k = known.get(d); if (k == null) { find(d); k = known.get(d); } return k; }

  private static final class Place { final OpDefNode of; final List<OpDefNode> to; final int number; int low, next; boolean open = true, self; Place(OpDefNode d, List<OpDefNode> l, int n) { of = d; to = l; number = low = n; } }
  private void find(OpDefNode from) {
    Map<OpDefNode, Place> all = new IdentityHashMap<>(); ArrayDeque<Place> way = new ArrayDeque<>(), ring = new ArrayDeque<>(); enter(from, all, way, ring);
    while (!way.isEmpty()) {
      Place p = way.peek(); if (p.next < p.to.size()) {
        OpDefNode d = p.to.get(p.next++); if (known.containsKey(d)) continue; Place q = all.get(d); if (q == null) enter(d, all, way, ring); else if (q.open) { p.low = Math.min(p.low, q.number); p.self |= q == p; } continue;
      }
      way.pop(); if (!way.isEmpty()) way.peek().low = Math.min(way.peek().low, p.low); if (p.low != p.number) continue;
      boolean one = ring.peek() == p; for (Place q; ; ) { q = ring.pop(); q.open = false; known.put(q.of, !one || q.self || q.to == ANY); if (q == p) break; }
    }
  }
  private void enter(OpDefNode d, Map<OpDefNode, Place> all, ArrayDeque<Place> way, ArrayDeque<Place> ring) { Place p = new Place(d, uses(d), all.size()); all.put(d, p); way.push(p); ring.push(p); }

  /** For a definition of which nobody knows what it calls. */ private static final List<OpDefNode> ANY = new ArrayList<>();
  private boolean strange;
  /** What stands in a definition. */
  private List<OpDefNode> uses(OpDefNode d) {
    Set<OpDefNode> l = Collections.newSetFromMap(new IdentityHashMap<>()); strange = false; walk(d.getBody(), l); return strange ? ANY : new ArrayList<>(l);
  }
  private void name(SymbolNode n, Set<OpDefNode> l) {
    if (n.getKind() == ASTConstants.VariableDeclKind || BuiltInOPs.getOpCode(n.getName()) != 0) return; Object v = tool.lookup(n, Context.Empty, false);
    if (v instanceof OpDefNode) { if (BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) l.add((OpDefNode) v); return; }
    if (n.getArity() > 0 && !(v instanceof Value) || v instanceof LazyValue || v instanceof OpLambdaValue) strange = true; // it gets this operator from whoever calls it
    if (!(v instanceof Value || v instanceof OpDeclNode || v instanceof FormalParamNode)) strange = true; // the name of a theorem: its formula can use anything
  }
  private void walk(SemanticNode e, Set<OpDefNode> l) {
    if (e == null) return;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; name(a.getOperator(), l); for (ExprOrOpArgNode x : a.getArgs()) walk(x, l); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) walk(x, l); return;
      }
      case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) walk(d.getBody(), l); walk(((LetInNode) e).getBody(), l); return;
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) walk(s.getExpr(), l); walk(((SubstInNode) e).getBody(), l); return;
      case ASTConstants.LabelKind: walk(((LabelNode) e).getBody(), l); return;
      case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp(), l); return;
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return;
      default: strange = true;
    }
  }
}
