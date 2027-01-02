package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.TLCGlobals;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.tool.impl.*;
import tlc2.util.Context;
import tlc2.value.IValue;
import tlc2.value.impl.*;

/**
 * Constants that TLC works out again wherever they are used: those that the configuration replaces by an operator (`C <- Op`). TLC does it because `Op` can be a `RandomElement`, and then each use gives another value. While it works out the constants of a
 * specification, that can take most of the time: a CHOOSE from 65,536 functions, for each time that a loop asks for its value. Here it is done once if nobody can notice the difference:
 *
 * - The expression is made of TLA+'s own operators, of definitions, and of operators in Java that only look at their arguments ({@link QuietTool#pure}). So it gives the same value each time, prints nothing, and there is no error, since it has a value.
 * - The value is listed and sorted, with all that is in it, as TLC has worked it out, before anybody has sorted it. A set that TLC keeps as it was written gets a list when somebody compares it, and shows that later; so does the order of the fields in a record.
 * - All definitions in it that have a value of their own have one that is listed and sorted. Else TLC lists it while it works out the expression, and whoever goes through that value afterwards gets the members in order: `Op == IF U = {0, 1, 2, 3} THEN 1 ELSE 2` with
 *   `U == UNION {{3, 0}, 1..2}`. TLC works out these constants before the definitions, so this is only known at the end, and `SpecProcessor` asks once more then.
 * - If something in it can tell whether somebody has sorted a constant (`QuietTool.tells`), as `FoldBag` does, it is worked out once more at the end, and that value is kept: the first time, the definitions had no values yet, and TLC made them anew each time, as they are written. From the moment on when they have one, it is sorted. Up to 1.59.0 the first value was kept: with
 *   `B == (5 :> 1) @@ (3 :> 1)` and `First <- Folded`, a fold over B that keeps the first one, each use in TLC said 3 and here it was 5, or the other way round.
 * - No function is made in it. Where the function of f[x] is worked out, TLC makes one without a list of its values (`EvalControl.KeepLazy`), and with several names for its arguments that shows: in its DOMAIN, or because it is no sequence. This is
 *   the only place at which TLC looks how something is worked out that reads no state. An EXCEPT warns each time if its place is not there.
 */
public final class Steady {
  private Steady() { }
  /** Whether nothing can change in a value any more. */
  public static boolean listed(IValue v) { return v instanceof Value && Compiler.plain((Value) v); }
  /** The same for the value that each use of an expression gives, if `one` of them is this. Not with `-coverage`: that counts how often each part of the expression was worked out. */
  public static boolean same(SemanticNode e, IValue one, SymbolNodeValueLookupProvider names, int id) {
    try { return listed(one) && !TLCGlobals.isCoverageEnabled() && !Boolean.getBoolean("stla.steady.off") && new Look(names, id).pure(e); } catch (RuntimeException | StackOverflowError x) { return false; }
  }

  /** Whether something in it can tell if a constant was sorted already, and nothing makes a string: then the value from the end is the one that counts. A string that TLC makes later has a later place in its order. */
  public static int tells(SemanticNode e, SymbolNodeValueLookupProvider names, int id) { Look l = new Look(names, id); return !l.pure(e) || l.tells && l.strings ? 2 : l.tells ? 1 : 0; }

  private static final class Look {
    boolean tells, strings;
    private final SymbolNodeValueLookupProvider names; private final int id; private final Set<SemanticNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    Look(SymbolNodeValueLookupProvider n, int i) { names = n; id = i; }
    boolean pure(SemanticNode e) {
      if (e == null) return true;
      switch (e.getKind()) {
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return true;
        case ASTConstants.LabelKind: return pure(((LabelNode) e).getBody());
        case ASTConstants.OpArgKind: return name(((OpArgNode) e).getOp());
        case ASTConstants.LetInKind: return pure(((LetInNode) e).getBody()); // a definition in it is looked at where it is used
        case ASTConstants.SubstInKind: { for (Subst s : ((SubstInNode) e).getSubsts()) if (!pure(s.getExpr())) return false; return pure(((SubstInNode) e).getBody()); }
        case ASTConstants.OpApplKind: {
          OpApplNode a = (OpApplNode) e; if (!name(a.getOperator())) return false;
          for (ExprOrOpArgNode x : a.getArgs()) if (!pure(x)) return false; if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) if (!pure(x)) return false; return true;
        }
        default: return false;
      }
    }
    /** An operator of TLA+. Those behind \\cup are about steps and behaviors. */
    private static boolean own(int op) {
      switch (op) { case ToolGlobals.OPCODE_enabled: case ToolGlobals.OPCODE_exc: case ToolGlobals.OPCODE_fc: case ToolGlobals.OPCODE_nrfs: case ToolGlobals.OPCODE_rfs: return false; default: return op <= ToolGlobals.OPCODE_cup; }
    }
    private boolean name(SymbolNode n) {
      int op = BuiltInOPs.getOpCode(n.getName()); if (op != 0) return own(op);
      Object v = Later.glance(names, n, id); if (v instanceof LazyValue) return false;
      if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; int o = BuiltInOPs.getOpCode(d.getName()); if (o != 0) return own(o); return !seen.add(d) || pure(d.getBody()); }
      if (v instanceof OpValue) { tells |= QuietTool.tells(v); strings |= QuietTool.strings(v); return QuietTool.pure(v); } if (v instanceof Value) return Compiler.plain((Value) v); // one that TLC may list meanwhile could change what comes out
      return n.getKind() == ASTConstants.FormalParamKind || n.getKind() == ASTConstants.UserDefinedOpKind || n.getKind() == ASTConstants.BoundSymbolKind;
    }
  }
}
