package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Calls of small definitions, such as Val(r) == r.c.value: the place of the call gets a copy of the body with the arguments in place of their names, and is worked out like any other expression there. So nobody needs a chain for the arguments.
 *
 * TLC puts an argument off until the body asks for it, works it out then, and keeps the value for all others who ask. In the copy it is worked out where the body asks for it: that is the same moment, in the same states and with the same names. Only a second one who asks would work it out again. So an argument that the body has
 * more than once has to be one for which that costs nothing: a name, a number, a string, a constant, or a field of one of these. Whether somebody asks twice can only be noticed if something in the specification prints, counts or draws, and then none of this is done (`Tool.loud`). Nor if there is a TLCEval and something that can be noticed (`Tool.bare`): TLCEval keeps the value of a constant expression only where there is no name at all, and in TLC the arguments are there.
 *
 * The body has no names of its own, neither of a quantifier nor of a LET, so an argument means the same there as at the call. All nodes of the copy have the place of the original, so an error has the same text. In three texts TLC names the place of a part and not of the whole: of what stands in front of EXCEPT if a field isn't there, and of a condition of a CASE and a member of a list of /\\ or \\/ that is no truth value. That is the original's, too (`part`).
 */
final class Small implements ToolGlobals {
  /** So many operators at most, without names, numbers and strings; and so many copies inside of each other. */
  private static final int MOST = 12, DEEP = 3;
  private final Tool t; private final FormalParamNode[] formals; private final int[] uses; private int size; private boolean at; private Small(final Tool t, final FormalParamNode[] p) { this.t = t; formals = p; uses = new int[p.length]; }

  /** What is worked out for this call, or null if it has to be a call. */
  static SemanticNode of(final Tool t, final OpApplNode e, final OpDefNode d) {
    if (t.loud || t.bare || e.deep >= DEEP || d.getBody() == null || !fits(t, d)) return null; final FormalParamNode[] p = d.getParams(); final ExprOrOpArgNode[] l = e.getArgs(); final Small s = new Small(t, p); s.look(d.getBody());
    for (int i = 0; i < p.length; i++) if (!(l[i] instanceof ExprNode) || s.uses[i] > 1 && !cheap(t, l[i], 2) || s.uses[i] > 0 && s.at && hasAt(l[i], 200) != 0) return null;
    made++; return copy(d.getBody(), p, l, (byte) (e.deep + 1));
  }

  /** Whether the body is small and has nothing in it but what is known here, and whether no such definition comes back to itself: then the copies end. */
  private static boolean fits(final Tool t, final OpDefNode d) {
    if (d.small == 0) d.small = (byte) (small(t, d) && !back(t, d, d, new HashSet<>(), 100) ? 2 : 1); return d.small == 2;
  }
  private static boolean small(final Tool t, final OpDefNode d) { return d.getBody() != null && d.getParams().length > 0 && new Small(t, d.getParams()).look(d.getBody()); }
  /** Whether `to` can be reached from `d` through small definitions. If there are too many, the answer is yes. */
  private static boolean back(final Tool t, final OpDefNode d, final OpDefNode to, final Set<SymbolNode> had, final int most) {
    final List<OpDefNode> l = new ArrayList<>(); calls(d.getBody(), l); for (final OpDefNode x : l) { if (x == to || had.size() > most) return true; if (had.add(x) && small(t, x) && back(t, x, to, had, most)) return true; } return false;
  }
  private static void calls(final SemanticNode e, final List<OpDefNode> l) { if (!(e instanceof OpApplNode)) return; final OpApplNode a = (OpApplNode) e; if (a.getOperator() instanceof OpDefNode && Calls.code(a.getOperator()) == 0) l.add((OpDefNode) a.getOperator()); for (final ExprOrOpArgNode x : a.getArgs()) calls(x, l); }

  /** Counts who asks for the arguments. False if there is something that isn't known here. */
  private boolean look(final SemanticNode e) {
    if (e == null || e instanceof NumeralNode || e instanceof StringNode) return true; if (e instanceof AtNode) { at = true; return true; } if (!(e instanceof OpApplNode)) return false;
    final OpApplNode a = (OpApplNode) e; final SymbolNode n = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); final int k = Calls.code(n); if (a.getToolObject(Tool.toolId) != null || a.getToolObject(Once.ID) != null) return false;
    if (k == 0) {
      if (l.length == 0) { for (int i = 0; i < formals.length; i++) if (formals[i] == n) uses[i]++; }
      if (n instanceof FormalParamNode) return l.length == 0 && mine(n);
      if (n.java == 0) { final Object v = t.lookup(n, Context.Empty, false); if (v instanceof OpValue || v instanceof OpDefNode && v != n) return false; }
    } else switch (k) {
      case OPCODE_exc: at = true; break;
      case OPCODE_rs: case OPCODE_eq: case OPCODE_noteq: case OPCODE_land: case OPCODE_lor: case OPCODE_implies: case OPCODE_equiv: case OPCODE_lnot: case OPCODE_ite: case OPCODE_cl: case OPCODE_dl: case OPCODE_se: case OPCODE_tup: case OPCODE_rc: case OPCODE_pair: case OPCODE_seq: case OPCODE_case: case OPCODE_domain:
      case OPCODE_fa: case OPCODE_in: case OPCODE_notin: case OPCODE_subseteq: case OPCODE_subset: case OPCODE_union: case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: break;
      default: return false;
    }
    if (a.getUnbdedQuantSymbols() != null || a.getBdedQuantSymbolLists() != null) return false; if (l.length > 0 && ++size > MOST) return false; for (final ExprOrOpArgNode x : l) if (!look(x)) return false; return true;
  }
  private boolean mine(final SymbolNode n) { for (final FormalParamNode p : formals) if (p == n) return true; return false; }

  /**
   * A name, a number, a string, a constant, or a field of one of these: it costs no more than to look for the name of the argument. `deep`: so many fields at most. A constant or a variable that an instance puts something in place of isn't one: in an action, TLC works that out again for each one who asks, but an argument of a call only once.
   */
  private static boolean cheap(final Tool t, final SemanticNode e, final int deep) {
    if (e instanceof NumeralNode || e instanceof StringNode) return true; if (!(e instanceof OpApplNode)) return false; final OpApplNode a = (OpApplNode) e; final int k = Calls.code(a.getOperator()); if (k == OPCODE_rs) return deep > 0 && cheap(t, a.getArgs()[0], deep - 1);
    if (k != 0 || a.getArgs().length > 0 || a.getOperator() instanceof OpDeclNode && a.getOperator().bound) return false; final Expr x = Expr.of(e); Forms.look(t, x); return x.form == Forms.NAME || x.form == Forms.VARIABLE || x.form == Forms.CONSTANT;
  }
  /** Whether there is an @ in it that belongs to something around the call: it would mean another one inside of an EXCEPT of the body. 1 if so, or if it is too long to say. */
  private static int hasAt(final SemanticNode e, final int left) {
    if (e == null || e instanceof NumeralNode || e instanceof StringNode) return 0; if (left <= 0 || !(e instanceof OpApplNode)) return 1; final OpApplNode a = (OpApplNode) e; if (a.getUnbdedQuantSymbols() != null || a.getBdedQuantSymbolLists() != null) return 1; for (final ExprOrOpArgNode x : a.getArgs()) if (hasAt(x, left / 2) != 0) return 1; return 0;
  }

  /** The parts of the original of a copy, where TLC has the place of a part in a text: what stands in front of EXCEPT, a condition of a CASE, and a member of a list of /\\ or \\/. */
  private static final Map<SemanticNode, ExprOrOpArgNode[]> parts = new IdentityHashMap<>();
  /** Such a part, as it is written there: in a copy, that can be the argument of the call. */
  static SemanticNode part(final OpApplNode e, final int i) { synchronized (SymbolNode.class) { final ExprOrOpArgNode[] l = parts.get(e); return (l != null ? l : e.getArgs())[i]; } }

  /** For tests: how many copies there are, and of how many nodes. */
  static int made, nodes; static { if (Boolean.getBoolean("stla.small.count")) Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("SMALL " + made + " copies, " + nodes + " nodes"))); }
  private static SemanticNode copy(final SemanticNode e, final FormalParamNode[] p, final ExprOrOpArgNode[] l, final byte deep) {
    if (!(e instanceof OpApplNode)) return e; final OpApplNode a = (OpApplNode) e; final ExprOrOpArgNode[] x = a.getArgs(); if (x.length == 0) { for (int i = 0; i < p.length; i++) if (p[i] == a.getOperator()) return l[i]; return e; }
    final ExprOrOpArgNode[] y = new ExprOrOpArgNode[x.length]; for (int i = 0; i < y.length; i++) y[i] = (ExprOrOpArgNode) copy(x[i], p, l, deep); final OpApplNode r = new OpApplNode(a, y); r.deep = deep; nodes++; final int k = Calls.code(a.getOperator()); if (k == OPCODE_exc || k == OPCODE_pair || k == OPCODE_cl || k == OPCODE_dl) for (int i = 0; i < y.length; i++) if (y[i] != x[i]) { synchronized (SymbolNode.class) { final ExprOrOpArgNode[] l0 = parts.get(a); parts.put(r, l0 != null ? l0 : x); } break; } return r;
  }
}
