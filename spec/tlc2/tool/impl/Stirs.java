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
 * The names of a LET get the same mark, if it holds for all definitions that the LET stands in: an instance has the body of the original, and can put something with a prime into it. A definition that gets an operator can't know what that one asks for, so the names of its LETs get none. For its callers it doesn't count: the operator stands in one of them.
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
  /** Whether something in a definition can be noticed if it is worked out once more: it prints, draws by chance, counts, or nobody here knows what it does. */
  private boolean loud; /** Whether there is an ENABLED, a WF or an SF anywhere. Only there an argument is asked for in another way than at its call, and so worked out once more. Without them nobody can notice that it was a value from the beginning. */ private boolean enables; /** Whether something in here can be noticed at all, see `loud`. */ boolean heard; /** Whether there is a TLCEval: that keeps the value of a constant expression where there is no name around it, and works it out again where there is one. */ boolean keeps; /** Whether TLC works out this definition at all, or has an operator in Java, a value or another definition in its place. */ private boolean used; private static boolean last; static boolean loud() { return last; }
  /**
   * What an instance puts in place of a constant operator can ask for its argument in another state, and the text of the instance's module doesn't say so. The parser refuses that where it can see it, but it can't if the instance gets the operator as an argument itself: `K(F(_)) == INSTANCE M WITH Op <- F`, or `Op <- LAMBDA x : F(x)`, and then `K(Later)!D(n)`. And it doesn't know
   * what the configuration puts in place of an operator. So then (`passed`) each definition that calls such a constant counts as one that asks for something in another state: `callers`, `calling` of them. `puts`: what these operators stand for. Those that have no number, a LAMBDA or an operator of a LET, get one in the end and are looked at by themselves.
   */
  private boolean passed; private int[] callers = new int[16]; private int calling; private final List<OpDefNode> puts = new ArrayList<>();
  private void calls() { if (now == 0 || calling > 0 && callers[calling - 1] == now) return; if (calling == callers.length) callers = Arrays.copyOf(callers, 2 * calling); callers[calling++] = now; }
  private void passes(final Subst x) {
    if (!(x.getExpr() instanceof OpArgNode)) return; final SymbolNode n = ((OpArgNode) x.getExpr()).getOp(); if (n instanceof FormalParamNode) { passed = true; return; } final Object v = tool.lookup(n, Context.Empty, false);
    if (!(v instanceof OpDefNode) || ((OpDefNode) v).getBody() == null) { passed |= v instanceof OpDefNode ? asks(BuiltInOPs.getOpCode(((OpDefNode) v).getName())) : strange(v); return; } for (final OpDefNode d : puts) if (d == v) return; puts.add((OpDefNode) v); passed |= gets(((OpDefNode) v).getBody(), 1000);
  }
  /** Whether there is the name of an operator in it that somebody gets as an argument; also if it is too long to say. */
  private static boolean gets(final SemanticNode e, final int left) {
    if (e == null) return false; if (left <= 0) return true; if (e instanceof OpArgNode) return ((OpArgNode) e).getOp() instanceof FormalParamNode || ((OpArgNode) e).getOp() instanceof OpDefNode && gets(((OpDefNode) ((OpArgNode) e).getOp()).getBody(), left / 2);
    if (e instanceof OpApplNode) { final SymbolNode n = ((OpApplNode) e).getOperator(); if (n instanceof FormalParamNode && n.getArity() > 0 || n instanceof OpDefNode && n.number == 0 && BuiltInOPs.getOpCode(n.getName()) == 0 && gets(((OpDefNode) n).getBody(), left / 2)) return true; } // one without a number stands in a LET, and can use whatever the definition around it gets
    final SemanticNode[] l = e.getChildren(); if (l != null) for (final SemanticNode x : l) if (gets(x instanceof OpDefNode ? ((OpDefNode) x).getBody() : x, left / 2)) return true; return false;
  }
  /** The definitions, and which of them ask for something in another state; the modules that they are from. */
  private List<SymbolNode> defs = new ArrayList<>(); private boolean[] stirs; private ModuleNode[] from;
  /** Each LET, and the number of the definition that it stands in: below 0 if that one, or an operator of a LET around it, gets an operator. The same for each LAMBDA, with the node that it is an argument in: its body can be a LET itself. A definition and its instances have the same LET, so one can be there several times. */
  private SemanticNode[] lets = new SemanticNode[64]; private int[] where = new int[64]; private int many; /** The same number for what is looked at now; 0 if it doesn't count, because it only is looked at for its name. */ private int place;
  /**
   * Looks at all definitions. `settled` is false if TLC has to work them out.
   *
   * It does so twice: before the constants get their values, and when they have them. A definition with a value counts as one that asks for nothing. So the second time nothing can be different unless one that asks for something has a value now, or unless something could be noticed (`loud`), and then nobody has to look again.
   */
  static Stirs mark(final Tool t, final ModuleNode[] all, final Stirs before) {
    if (before != null && before.same(t, all)) { before.lets(); return before; } final Stirs s = new Stirs(t); s.from = all; s.settled = s.mark(all); return s;
  }
  boolean settled;
  private boolean same(final Tool t, final ModuleNode[] all) {
    if (tool != t || !settled || heard || !Arrays.equals(from, all)) return false; for (int i = 1; i < stirs.length; i++) if (stirs[i] && t.lookup(defs.get(i - 1), Context.Empty, false) != defs.get(i - 1)) return false;
    for (final SymbolNode d : defs) d.first = null; last = false; return true;
  }
  private boolean mark(final ModuleNode[] all) {
    final List<SymbolNode> l = defs; for (ModuleNode m : all) for (SymbolNode[] of : new SymbolNode[][] {m.getOpDefs(), m.getThmOrAssDefs()}) for (SymbolNode d : of) if (Tool.text(d) != null && (d.number == 0 || d.number > l.size() || l.get(d.number - 1) != d)) { l.add(d); d.number = l.size(); }
    int n = l.size(); users = new int[n + 1][]; count = new int[n + 1]; stirs = new boolean[n + 1];
    try { for (int i = 1; i <= n; i++) { final SymbolNode d = l.get(i - 1); now = i; place = gets(d) ? -i : i; bad = false; used = tool.lookup(d, Context.Empty, false) == d; if (!inner.isEmpty()) inner.clear(); look(Tool.text(d), 0); stirs[i] = bad; } now = place = 0; used = true; for (ModuleNode m : all) for (AssumeNode a : m.getAssumptions()) look(a.getAssume(), 0); alone(); } catch (StackOverflowError e) { for (SymbolNode d : l) { d.still = false; d.number = 0; } return false; }
    spread(); for (final OpDefNode d : puts) passed |= stirs[d.number]; if (passed && calling > 0) { for (int k = 0; k < calling; k++) stirs[callers[k]] = true; spread(); } n = l.size();
    for (int i = 1; i <= n; i++) { SymbolNode d = l.get(i - 1); d.still = !stirs[i]; d.number = 0; d.first = null; } users = null; count = null; puts.clear();
    try { lets(); } catch (StackOverflowError e) { return false; } heard = loud; last = loud &= enables; return !blank;
  }
  /** What an instance puts in place of an operator, and what has no number yet. Nothing in there counts for the definition that it stands in: that has been looked at. */
  private void alone() {
    for (int k = 0; k < puts.size(); k++) { final OpDefNode d = puts.get(k); if (d.number != 0 && d.number <= defs.size() && defs.get(d.number - 1) == d) continue; defs.add(d); final int i = d.number = now = defs.size(); users = Arrays.copyOf(users, i + 1); count = Arrays.copyOf(count, i + 1); stirs = Arrays.copyOf(stirs, i + 1); place = 0; used = bad = false; inner.clear(); look(d.getBody(), 0); stirs[i] = bad; } now = 0;
  }
  /** Whoever has a definition that asks for something in another state does so, too. */
  private void spread() {
    final int n = defs.size(); final int[] todo = new int[n + 1]; int left = 0; for (int i = 1; i <= n; i++) if (stirs[i]) todo[left++] = i;
    while (left > 0) { final int i = todo[--left]; for (int k = 0; k < count[i]; k++) { final int u = users[i][k]; if (!stirs[u]) { stirs[u] = true; todo[left++] = u; } } }
  }
  /** The names of all LETs get their mark. */
  private void lets() { for (int k = 0; k < many; k++) lets(k, true); for (int k = 0; k < many; k++) if (where[k] < 0 || stirs[where[k]]) lets(k, false); }
  private void lets(final int k, final boolean b) { final SemanticNode e = lets[k]; if (e instanceof LetInNode) for (final OpDefNode d : ((LetInNode) e).getLets()) { d.still = b; d.first = null; } else lets(e, b); }
  private void keep(final SemanticNode e) { if (place == 0) return; if (many == where.length) { lets = Arrays.copyOf(lets, 2 * many); where = Arrays.copyOf(where, 2 * many); } lets[many] = e; where[many++] = place; }
  /** Whether one of its arguments is an operator. */
  private static boolean gets(SymbolNode d) { FormalParamNode[] l = d instanceof OpDefNode ? ((OpDefNode) d).getParams() : ((ThmOrAssumpDefNode) d).getParams(); if (l != null) for (FormalParamNode p : l) if (p.getArity() > 0) return true; return false; }
  private static void lets(SemanticNode e, boolean b) {
    if (e == null) return; if (e instanceof LetInNode) for (OpDefNode d : ((LetInNode) e).getLets()) { d.still = b; d.first = null; lets(d.getBody(), b && !gets(d)); }
    if (e instanceof OpArgNode) { SymbolNode n = ((OpArgNode) e).getOp(); if (n instanceof OpDefNode && n.getName().toString().equals("LAMBDA")) lets(((OpDefNode) n).getBody(), b); return; }
    if (e instanceof OpApplNode) { OpApplNode a = (OpApplNode) e; for (ExprOrOpArgNode x : a.getArgs()) lets(x, b); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) lets(x, b); return; }
    if (e instanceof LetInNode) lets(((LetInNode) e).getBody(), b); else if (e instanceof LabelNode) lets(((LabelNode) e).getBody(), b);
    else if (e instanceof SubstInNode) { for (Subst x : ((SubstInNode) e).getSubsts()) lets(x.getExpr(), b); lets(((SubstInNode) e).getBody(), b); }
    else if (e instanceof APSubstInNode) { for (Subst x : ((APSubstInNode) e).getSubsts()) lets(x.getExpr(), b); lets(((APSubstInNode) e).getBody(), b); }
  }
  private void used(int i) { if (now == 0) return; int[] u = users[i]; int n = count[i]; if (n > 0 && u[n - 1] == now) return; if (u == null) users[i] = u = new int[4]; else if (n == u.length) users[i] = u = Arrays.copyOf(u, 2 * n); u[n] = now; count[i] = n + 1; }
  private void name(SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind || n.getKind() == ASTConstants.VariableDeclKind) return; if (n instanceof OpDeclNode && n.getArity() > 0) calls(); Object v = tool.lookup(n, Context.Empty, false); loud |= used && v instanceof OpValue && !QuietTool.pure(v) && !QuietTool.writes(v); keeps |= QuietTool.evaluates(v);
    if (v instanceof OpDefNode) {
      OpDefNode d = (OpDefNode) v; int k = BuiltInOPs.getOpCode(d.getName()); if (k != 0) op(k); else if (d.number != 0) used(d.number);
      // A LAMBDA, or an operator of a LET: no definition of a module, so what it comes to belongs to the one that it stands in.
      else if (inner.add(d)) { if (d.getBody() == null) bad = true; else named(d.getBody()); }
    }
    // The name of a theorem or an assumption stands for its formula, with what an instance puts into it: one more definition.
    else if (v instanceof ThmOrAssumpDefNode) { SymbolNode d = (SymbolNode) v; if (d.number != 0) used(d.number); else if (inner.add(d)) { if (Tool.text(d) == null) bad = true; else named(Tool.text(d)); } }
    // Everything else counts as something that does.
    else bad |= strange(v);
  }
  private static boolean strange(final Object v) { return !(v instanceof OpDeclNode || v instanceof Value && !(v instanceof LazyValue || v instanceof OpLambdaValue || v instanceof EvaluatingValue && !QuietTool.method(v).equals("tlc2.module.TLCEval.tlcEval"))); }
  /** What a name stands for. A LET in there gets its mark where it stands. */
  private void named(final SemanticNode e) { final int had = place; place = 0; look(e, 0); place = had; }
  private void op(int k) { enables |= k == OPCODE_enabled || k == OPCODE_wf || k == OPCODE_sf; bad |= asks(k); }
  /** Whether this built-in operator asks for something in another state. */
  private static boolean asks(final int k) { return k == OPCODE_prime || k == OPCODE_unchanged || k == OPCODE_enabled || k == OPCODE_sa || k == OPCODE_aa || k == OPCODE_cdot || k > OPCODE_cdot; }
  private void look(SemanticNode e, int d) {
    if (e == null) return;
    switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: blank |= e.getToolObject(tool.toolId) == null; return;
      case ASTConstants.AtNodeKind: return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), d); return;
      case ASTConstants.OpArgKind: { final SymbolNode n = ((OpArgNode) e).getOp(); if (place != 0 && n instanceof OpDefNode && ((OpDefNode) n).getBody() != null && n.getName().toString().equals("LAMBDA")) keep(e); name(n); return; }
      case ASTConstants.LetInKind: { keep(e); final int had = place; for (OpDefNode x : ((LetInNode) e).getLets()) { if (had > 0 && gets(x)) place = -had; look(x.getBody(), d); place = had; } look(((LetInNode) e).getBody(), d); return; }
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; int k = BuiltInOPs.getOpCode(a.getOperator().getName()); if (k == 0) name(a.getOperator()); else op(k);
        for (ExprOrOpArgNode x : a.getArgs()) look(x, d); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x, d); return;
      }
      case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) { passes(x); look(x.getExpr(), d); } look(((SubstInNode) e).getBody(), d); return;
      case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) { passes(x); look(x.getExpr(), d); } look(((APSubstInNode) e).getBody(), d); return;
      default: bad = true;
    }
  }
}
