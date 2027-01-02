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
   * What an instance puts in place of a constant operator can ask for its argument in another state, and the text of the instance's module doesn't say so. The parser refuses that where it can see it, but it can't if the instance gets the operator as an argument itself: `K(F(_)) == INSTANCE M WITH Op <- F`, and then `K(Later)!D(n)`. And it doesn't know what the configuration
   * puts in place of an operator. So if an instance has an operator in place of a constant (`passed`), and not all operators that are handed on are `tame`, each definition that calls such a constant counts as one that asks for something in another state: `callers`, `calling` of them.
   */
  private boolean passed; private int[] callers = new int[16]; private int calling;
  private void calls() { if (now == 0 || calling > 0 && callers[calling - 1] == now) return; if (calling == callers.length) callers = Arrays.copyOf(callers, 2 * calling); callers[calling++] = now; }
  private void passes(final Subst x) { passed |= x.getExpr() instanceof OpArgNode; }
  /**
   * Which definitions depend on something else than their arguments, or do something that can be noticed if it is done once more: they come to a variable, to a constant that can still change where it stands, because it isn't sorted or listed yet, or to something that prints, counts, draws by chance and the like (`loud`), see `solids`. A name that has a value gets a number, too, as the
   * definitions have, so that its value can be looked at when all constants have theirs.
   */
  private boolean[] weak;
  /**
   * What is worked out if somebody asks for each of them: itself, or another definition that the configuration puts in its place. With `C <- Op`, TLC works the text of `Op` out each time that somebody asks for `C`, although `Op` has a value of its own. So `C` counts as a definition with the text of `Op`: what can be noticed in there can be noticed in whoever asks
   * for `C`, and a constant in there that can still change counts for them, too.
   */
  private SymbolNode[] as;
  /** The definitions, and which of them ask for something in another state; the modules that they are from. */
  private List<SymbolNode> defs = new ArrayList<>(); private boolean[] stirs; private ModuleNode[] from;
  /**
   * An operator that goes along as an argument can ask for its own arguments in another state: `Later(y) == y'`. So whatever a definition gives to an operator that it gets can be asked for there, too, although its text doesn't say so. `hands`: for each definition, whether it has the name of such an operator in it.
   * But if none of the operators that are handed on anywhere in the specification does that (`tame`), then a definition that gets one is like all others. `handed`: the numbers of these operators. A LAMBDA, and an operator of a LET, have a number of their own then, and are looked at like the definitions of the modules: so a LAMBDA in an action only counts with what stands in it.
   */
  private boolean[] hands; private int[] handed = new int[16]; private int handing; boolean tame = true;
  private void handed(final int i) { if (handing > 0 && handed[handing - 1] == i) return; if (handing == handed.length) handed = Arrays.copyOf(handed, 2 * handing); handed[handing++] = i; }
  /** The number of a definition; from now on it has one. */
  private int number(final SymbolNode d) {
    if (d.number == 0 || d.number > defs.size() || defs.get(d.number - 1) != d) { defs.add(d); d.number = defs.size(); } final int n = d.number;
    if (users != null && n >= users.length) { final int k = 2 * n; users = Arrays.copyOf(users, k); count = Arrays.copyOf(count, k); stirs = Arrays.copyOf(stirs, k); hands = Arrays.copyOf(hands, k); as = Arrays.copyOf(as, k); weak = Arrays.copyOf(weak, k); } return n;
  }
  /** Each LET, and the number of the definition that it stands in. A definition and its instances have the same LET, so one can be there several times. */
  private LetInNode[] lets = new LetInNode[64]; private int[] where = new int[64]; private int many; /** The same number for what is looked at now; 0 if it doesn't count, because it only is looked at for its name. */ private int place;
  /**
   * The modules that belong to the specification. If a run ends with an error, TLC writes the trace into a file, and the module for that, `_TLCTrace`, comes along with each specification, unless somebody says `-noTE`. It brings `TLCExt` and `TLC` with it: they print, count, and ask for the level. But nobody comes to them before the search is over, and
   * what can be noticed in there can't be noticed in the specification. So they are left out here: none of their definitions gets a mark, and each call of one goes TLC's own way.
   *
   * All others are reached from the root module by EXTENDS and INSTANCE. Whoever asks for one of TLC's modules there has it, and everything counts as before. So it does if one of those that come along isn't TLC's own: a file of the user's can have the same name.
   */
  static ModuleNode[] own(final ModuleNode[] all, final tla2sany.modanalyzer.SpecObj spec) {
    final Set<String> late = spec instanceof ParameterizedSpecObj ? ((ParameterizedSpecObj) spec).late() : Set.of(); if (late.isEmpty()) return all; final Map<String, tla2sany.modanalyzer.ParseUnit> units = spec.parseUnitContext;
    final Set<String> names = new HashSet<>(); final ArrayDeque<String> left = new ArrayDeque<>(); left.add(spec.getName()); while (!left.isEmpty()) { final String n = left.poll(); final tla2sany.modanalyzer.ParseUnit u = units.get(n); if (u != null && names.add(n)) u.reaches(left, n.equals(spec.getName()) ? late : Set.of()); } // a module inside of another one has no file
    final List<ModuleNode> l = new ArrayList<>(); for (final ModuleNode m : all) { final String n = m.getName().toString(); if (names.contains(n)) { l.add(m); continue; } final tla2sany.modanalyzer.ParseUnit u = units.get(n); if (u == null || !u.isLibraryModule()) return all; } return l.toArray(new ModuleNode[0]);
  }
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
    if (tool != t || !settled || heard || !Arrays.equals(from, all)) return false; for (int i = 1; i <= defs.size(); i++) if (stirs[i] && t.glance(defs.get(i - 1)) != as[i]) return false;
    for (final SymbolNode d : defs) d.first = d.names = null; last = false; return true;
  }
  private boolean mark(final ModuleNode[] all) {
    final List<SymbolNode> l = defs; for (ModuleNode m : all) for (SymbolNode[] of : new SymbolNode[][] {m.getOpDefs(), m.getThmOrAssDefs()}) for (SymbolNode d : of) if (Tool.text(d) != null) number(d);
    final int n = l.size() + 1; users = new int[n][]; count = new int[n]; stirs = new boolean[n]; hands = new boolean[n]; as = new SymbolNode[n]; weak = new boolean[n];
    try {
      now = place = 0; used = true; for (ModuleNode m : all) for (AssumeNode a : m.getAssumptions()) look(a.getAssume(), 0);
      for (int i = 1; i <= l.size(); i++) { final SymbolNode d = l.get(i - 1); now = place = i; bad = false; final Object v = tool.glance(d); used = v == d || v instanceof OpDefNode; as[i] = used ? (SymbolNode) v : d; if (!inner.isEmpty()) inner.clear(); body(as[i]); stirs[i] = bad; } // the list gets longer on the way
    } catch (StackOverflowError e) { for (SymbolNode d : l) { d.still = false; d.number = 0; } return false; }
    spread(); for (int k = 0; k < handing; k++) tame &= !stirs[handed[k]];
    if (passed && !tame && calling > 0) { for (int k = 0; k < calling; k++) stirs[callers[k]] = true; spread(); }
    for (int i = 1; i <= l.size(); i++) { SymbolNode d = l.get(i - 1); d.still = !stirs[i] && (tame || !hands[i] || d.getArity() == 0); d.number = 0; d.first = d.names = null; }
    try { lets(); } catch (StackOverflowError e) { return false; } heard = loud; last = loud &= enables; return !blank;
  }
  /** Whoever has a definition that asks for something in another state does so, too. */
  private void spread() {
    final int n = defs.size(); final int[] todo = new int[n + 1]; int left = 0; for (int i = 1; i <= n; i++) if (stirs[i]) todo[left++] = i;
    while (left > 0) { final int i = todo[--left]; for (int k = 0; k < count[i]; k++) { final int u = users[i][k]; if (!stirs[u]) { stirs[u] = true; todo[left++] = u; } } }
  }
  /**
   * While the constants get their values, one after the other, definitions keep their answers, too. What `solids` says only holds until the next one has its value: that can be one that TLC keeps as it was written, and until then it was worked out each time. So it's asked anew after each value, by the first one who wants to know it. That costs something for each definition, and many
   * constants are done sooner than that: so nobody asks before there were as many calls since the last value as there are definitions. Until then, each call has a number that is too large for any table (`Answers.EARLY`), and whoever asks comes to `early`. From then on it has its real one, or 0 if nobody can keep its answers, and doesn't come here any more until there is another value.
   * Only one thread works out the constants. `calls`: these calls. `kept`: who has answers from this time; they have to go as soon as there is another value.
   */
  private int tries; private boolean known; private final List<Calls.Site> calls = new ArrayList<>(); private Answers kept;
  final boolean early(final Calls.Site s, final Answers x) {
    if (!known) { if (++tries < defs.size()) return false; solids(); known = true; } if (x == null) return false; calls.add(s); kept = x; final boolean b = s.d.solid; s.asked = b ? s.asked - Answers.EARLY : 0; return b;
  }
  /** Another definition has its value, or the tool is ready. */
  final void valued() { tries = 0; known = false; for (final Calls.Site s : calls) s.asked = Answers.EARLY + s.d.asked; calls.clear(); if (kept != null) { kept.forget(); kept = null; } }
  /**
   * All constants have their values now, or as many as there are at this moment. `SymbolNode.solid`: a definition that has one is as good as this value: solid if nothing in it can change any more (`Itself`). Any other one is solid if it doesn't come to a variable, to something that can be noticed, or to something that isn't solid. So whatever can be noticed elsewhere in the specification doesn't matter for it.
   */
  final void solids() {
    final int n = defs.size(); final int[] todo = new int[n + 1]; int left = 0; final boolean[] has = new boolean[n + 1], weak = this.weak.clone();
    for (int i = 1; i <= n; i++) {
      final SymbolNode d = defs.get(i - 1); Object v = tool.glance(d); if (v != d && v instanceof OpDefNode) v = tool.steady(d); // if it isn't, `d` has the text of that definition
      if (v instanceof Value && !(v instanceof OpValue)) { has[i] = true; weak[i] = !Itself.settled((Value) v); } if (weak[i]) todo[left++] = i;
    }
    while (left > 0) { final int i = todo[--left]; for (int k = 0; k < count[i]; k++) { final int u = users[i][k]; if (!weak[u] && !has[u]) { weak[u] = true; todo[left++] = u; } } }
    for (int i = 1; i <= n; i++) defs.get(i - 1).solid = !weak[i];
  }
  /** The names of all LETs get their mark. */
  private void lets() { for (int k = 0; k < many; k++) lets(k, true); for (int k = 0; k < many; k++) if (stirs[where[k]] || hands[where[k]] && !tame) lets(k, false); }
  private void lets(final int k, final boolean b) { for (final OpDefNode d : lets[k].getLets()) { d.still = b; d.first = d.names = null; } }
  private void keep(final LetInNode e) { if (place == 0) return; if (many == where.length) { lets = Arrays.copyOf(lets, 2 * many); where = Arrays.copyOf(where, 2 * many); } lets[many] = e; where[many++] = place; }
  private void used(int i) { if (now == 0) return; int[] u = users[i]; int n = count[i]; if (n > 0 && u[n - 1] == now) return; if (u == null) users[i] = u = new int[4]; else if (n == u.length) users[i] = u = Arrays.copyOf(u, 2 * n); u[n] = now; count[i] = n + 1; }
  private void name(SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind) { if (n.getArity() > 0) hands[now] = true; return; } if (n.getKind() == ASTConstants.VariableDeclKind) { weak[now] = true; return; } if (n instanceof OpDeclNode && n.getArity() > 0) calls(); Object v = tool.glance(n); if (v != n && v instanceof Value && !(v instanceof OpValue)) used(number(n)); if (used && v instanceof OpValue && !QuietTool.pure(v) && !QuietTool.writes(v)) loud = weak[now] = true; keeps |= QuietTool.evaluates(v);
    if (v instanceof OpDefNode) {
      OpDefNode d = (OpDefNode) v; int k = BuiltInOPs.getOpCode(d.getName()); if (k != 0) op(k); else if (d != n) used(number(n)); else if (d.number != 0) used(d.number);
      // An operator or a name of a LET: no definition of a module, so what it comes to belongs to the one that asks for it. That can be another one than the one that the LET stands in: `P(k)!:!Says(k)`.
      else if (inner.add(d)) { if (d.getBody() == null) bad = true; else named(d); }
    }
    // The name of a theorem or an assumption stands for its formula, with what an instance puts into it: one more definition.
    else if (v instanceof ThmOrAssumpDefNode) { SymbolNode d = (SymbolNode) v; if (d.number != 0) used(d.number); else if (inner.add(d)) { if (Tool.text(d) == null) bad = true; else named(d); } }
    // Everything else counts as something that does.
    else bad |= strange(v);
  }
  /** An operator that goes along as an argument, or that an instance puts in place of a constant. What the one that it is stands for says whether it asks for something in another state; for one that the definition gets itself, whoever hands that on says so. The name of a theorem or an assumption can be one, too, if an instance has given it parameters: `J!Grows` with `J(p) == INSTANCE M WITH v <- p`. */
  private void operator(final SymbolNode n) {
    if (n.getKind() == ASTConstants.FormalParamKind) { hands[now] = true; return; } final Object v = tool.glance(n);
    if (v instanceof OpDefNode && ((OpDefNode) v).getBody() != null && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 || v instanceof ThmOrAssumpDefNode && Tool.text((SymbolNode) v) != null) { final int i = number(n); used(i); handed(i); return; }
    final boolean had = bad; bad = false; name(n); if (bad) tame = false; bad |= had;
  }
  private static boolean strange(final Object v) { return !(v instanceof OpDeclNode || v instanceof Value && !(v instanceof LazyValue || v instanceof OpLambdaValue || v instanceof EvaluatingValue && !QuietTool.method(v).equals("tlc2.module.TLCEval.tlcEval"))); }
  /** What a name stands for. A LET in there gets its mark where it stands. */
  private void named(final SymbolNode d) { final int had = place; place = 0; body(d); place = had; }
  private void op(int k) { enables |= k == OPCODE_enabled || k == OPCODE_wf || k == OPCODE_sf; bad |= asks(k); }
  /** Whether this built-in operator asks for something in another state. */
  private static boolean asks(final int k) { return k == OPCODE_prime || k == OPCODE_unchanged || k == OPCODE_enabled || k == OPCODE_sa || k == OPCODE_aa || k == OPCODE_cdot || k > OPCODE_cdot; }
  /** The same as `look` for the body of a definition, if SANY has written down what stands in it, and everything in there that has a value has got it. */
  private void body(final SymbolNode d) {
    final Contents c = d instanceof OpDefNode ? ((OpDefNode) d).contents() : null; if (c == null || !c.valued(tool.toolId)) { look(Tool.text(d), 0); return; }
    for (final SymbolNode n : c.symbols) { final int k = BuiltInOPs.getOpCode(n.getName()); if (k == 0) name(n); else op(k); } for (final SymbolNode n : c.operators) operator(n); for (final LetInNode l : c.lets) { keep(l); for (final OpDefNode x : l.getLets()) body(x); }
  }
  private void look(SemanticNode e, int d) {
    if (e == null) return;
    switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: blank |= e.getToolObject(tool.toolId) == null; return;
      case ASTConstants.AtNodeKind: return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), d); return;
      case ASTConstants.OpArgKind: operator(((OpArgNode) e).getOp()); return;
      case ASTConstants.LetInKind: keep((LetInNode) e); for (final OpDefNode x : ((LetInNode) e).getLets()) body(x); look(((LetInNode) e).getBody(), d); return;
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; if (a.plain() != null && a.valued(tool.toolId)) return; // nothing but values
        int k = BuiltInOPs.getOpCode(a.getOperator().getName()); if (k == 0) name(a.getOperator()); else op(k);
        for (ExprOrOpArgNode x : a.getArgs()) look(x, d); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x, d); return;
      }
      case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) { passes(x); look(x.getExpr(), d); } look(((SubstInNode) e).getBody(), d); return;
      case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) { passes(x); look(x.getExpr(), d); } look(((APSubstInNode) e).getBody(), d); return;
      default: bad = true;
    }
  }
}
