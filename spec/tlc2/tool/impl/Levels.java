package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.overrides.*;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Which level an expression has at most, as TLC finds it (`SymbolNodeValueLookupProvider.getLevelBoundAsWritten`): constant (0), with variables (1), an action (2), or temporal (3). That is the highest level of all that stands in the expression and in the definitions that it comes to.
 *
 * TLC goes through a definition again for each of its uses, and only leaves out those that it is in the middle of. So it goes along all ways through the definitions, and there can be more of them than anybody can go: in specifications with thousands of definitions, such as those that a program has made from TypeScript, it does not come to an end.
 * It asks for each definition without arguments. Here each definition is gone through once.
 *
 * **Why the number is the same.** Each expression adds a level that doesn't depend on the way to it, and the result is the highest one. TLC leaves out a definition that it is in the middle of, but whatever can be reached can also be reached on a way without a repetition, so TLC gets to all of it. Here all definitions that use each other in a ring
 * get their number together, when all that they come to is known (Tarjan's algorithm).
 *
 * That only holds as long as a name means the same everywhere. An instance puts something in place of the names of its module (`SubstInNode`), and a name in the context that somebody asks with can stand for an expression with names of its own (`LazyValue`). As soon as one of these is met, TLC's own way finds the number (`Odd`).
 */
public final class Levels implements ToolGlobals {
  /** A definition: when it was met, the first one on the way that it comes back to, its level, and whether it is finished: 0 not yet, 1 finished, 2 has a name in it that doesn't mean the same everywhere. */
  private static final class Def { int at, low, level, state; }
  private static final class Odd extends RuntimeException { Odd() { super(null, null, false, false); } }
  private static final Odd ODD = new Odd();
  /** `-Dstla.levels.check=true`, for tests: each number is compared with the one that TLC finds. */
  private static final boolean CHECK = Boolean.getBoolean("stla.levels.check");

  private final SymbolNodeValueLookupProvider from; private final int tool; private Context base = Context.Empty;
  private final Map<SymbolNode, Def> all = new IdentityHashMap<>(); /** The definitions that aren't finished yet, in the order in which they were met. */ private final ArrayList<Def> open = new ArrayList<>(); private int met;
  public Levels(SymbolNodeValueLookupProvider f, int t) { from = f; tool = t; }

  /**
   * The level of an expression in a context. The same object can be asked again as long as each name means the same as before. When TLC goes through all definitions and gives those that are constant their values, that holds: whatever such a definition comes to has level 0, and so has its value.
   */
  public int of(SemanticNode e, Context c) {
    if (Foreign.any) return from.getLevelBoundAsWritten(e, c, tool); // `getMinLevel` can be a method of the user's, and TLC calls it for each use
    Levels l = this; if (!c.isEmpty()) { l = new Levels(from, tool); l.base = c; } int k = l.of(e);
    if (CHECK && k != from.getLevelBoundAsWritten(e, c, tool)) throw new IllegalStateException("level " + k + ", and TLC finds " + from.getLevelBoundAsWritten(e, c, tool) + ": " + e); return k;
  }
  /** The level of a definition without arguments: the same as of its body. */
  public int of(OpDefNode n) {
    if (Foreign.any) return from.getLevelBoundAsWritten(n.getBody(), Context.Empty, tool); int k; now = null; try { k = use(n); } catch (Odd x) { k = odd(n.getBody()); }
    if (CHECK && k != from.getLevelBoundAsWritten(n.getBody(), Context.Empty, tool)) throw new IllegalStateException("level " + k + ", and TLC finds " + from.getLevelBoundAsWritten(n.getBody(), Context.Empty, tool) + ": " + n); return k;
  }
  private int of(SemanticNode e) { now = null; try { return look(e); } catch (Odd x) { return odd(e); } }
  private int odd(SemanticNode e) { for (Def d : open) d.state = 2; open.clear(); return from.getLevelBoundAsWritten(e, base, tool); }

  /** For TLC's own way, where no name has been replaced. */
  private int look(SemanticNode e) {
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: return appl((OpApplNode) e);
      case ASTConstants.LetInKind: {
        // All definitions count, whether anybody uses them or not. So it makes no difference that TLC doesn't go through them again where they are used in there.
        LetInNode l = (LetInNode) e; int level = look(l.getBody()); for (OpDefNode d : l.getLets()) level = Math.max(level, use(d)); return level;
      }
      case ASTConstants.SubstInKind: case ASTConstants.APSubstInKind: throw ODD;
      case ASTConstants.LabelKind: return look(((LabelNode) e).getBody());
      default: return 0;
    }
  }
  private int appl(OpApplNode e) {
    if (e.plain() != null && e.valued(tool)) return 0;
    SymbolNode n = e.getOperator(); UniqueString name = n.getName(); int op = BuiltInOPs.getOpCode(name);
    if (BuiltInOPs.isTemporal(op)) return 3; if (BuiltInOPs.isAction(op)) return 2; if (op == OPCODE_enabled) return 1;
    // TLC looks at the arguments first, but doesn't take what it finds there. So nothing in them counts, and they must not bring this definition into a ring.
    if (op == 0 && name.getVarLoc() >= 0) return 1;
    int level = 0; for (ExprNode x : e.getBdedQuantBounds()) level = Math.max(level, look(x)); for (ExprOrOpArgNode x : e.getArgs()) if (x != null) level = Math.max(level, look(x));
    if (op != 0) return level;
    Object v = base.isEmpty() ? Later.glance(from, n, tool) : from.lookup(n, base, false, tool);
    if (v instanceof OpDefNode) return Math.max(level, use((OpDefNode) v)); if (v instanceof LazyValue) throw ODD;
    if (v instanceof EvaluatingValue) return Math.max(level, ((EvaluatingValue) v).getMinLevel()); if (v instanceof MethodValue) return Math.max(level, ((MethodValue) v).getMinLevel());
    return level;
  }
  /** What the use of a definition adds. For one that isn't finished, that is only what is known by now: the first one of its ring gets the rest, and then all of them. */
  private int use(OpDefNode n) {
    Def d = all.get(n), up = now;
    if (d != null) { if (d.state == 2) throw ODD; if (d.state == 0 && up != null) up.low = Math.min(up.low, d.at); return d.state == 1 ? d.level : 0; }
    all.put(n, d = new Def()); d.at = d.low = met++; int first = open.size(); open.add(d); now = d; d.level = body(n); now = up;
    if (d.low == d.at) { while (open.size() > first) { Def x = open.remove(open.size() - 1); x.level = d.level; x.state = 1; } } else if (up != null) up.low = Math.min(up.low, d.low);
    return d.level;
  }
  /** The same as `look` for its body, if SANY has written down what stands in it. Not if it matters where something stands: nothing in ENABLED counts, and nothing in the arguments of a name that is one of a variable, too. And what is temporal doesn't count under a prime: SANY doesn't allow that, but the configuration can put such a definition in place of a constant. */
  private int body(OpDefNode n) {
    final Contents c = n.contents(); if (c == null) return look(n.getBody()); for (final SymbolNode s : c.symbols) if (s.getName().getVarLoc() >= 0 && s.getArity() != 0 || BuiltInOPs.getOpCode(s.getName()) == OPCODE_enabled) return look(n.getBody());
    int level = 0; for (final SymbolNode s : c.names) if (s.getName().getVarLoc() >= 0) { level = 1; break; } for (final SymbolNode s : c.symbols) level = Math.max(level, symbol(s)); for (final LetInNode l : c.lets) for (final OpDefNode d : l.getLets()) level = Math.max(level, use(d));
    if (level == 3) for (final SymbolNode s : c.symbols) if (BuiltInOPs.isAction(BuiltInOPs.getOpCode(s.getName()))) return look(n.getBody()); return level;
  }
  /** What a symbol adds where it is applied. */
  private int symbol(SymbolNode n) {
    final int op = BuiltInOPs.getOpCode(n.getName()); if (op != 0) return BuiltInOPs.isTemporal(op) ? 3 : BuiltInOPs.isAction(op) ? 2 : 0; if (n.getName().getVarLoc() >= 0) return 1;
    Object v = base.isEmpty() ? Later.glance(from, n, tool) : from.lookup(n, base, false, tool);
    if (v instanceof OpDefNode) return use((OpDefNode) v); if (v instanceof LazyValue) throw ODD;
    if (v instanceof EvaluatingValue) return ((EvaluatingValue) v).getMinLevel(); if (v instanceof MethodValue) return ((MethodValue) v).getMinLevel(); return 0;
  }
  /** The definition that is looked at. */ private Def now;
}
