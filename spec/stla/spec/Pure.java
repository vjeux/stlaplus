package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.tool.impl.QuietTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Whether an expression can be evaluated as often as somebody likes, at any time, and nobody notices: nothing in it prints, stores, draws by chance or asks for the time or, unless `level` is set, the level.
 * An error is no reason against it: it comes again. Everything that is not known counts as something that is noticed.
 */
final class Pure {
  private final Tool tool; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
  Pure(Tool t) { tool = t; }
  /** If this is there, it gets the places of all expressions, as TLC writes them. */
  Set<String> places;
  /**
   * Whether TLC has evaluated all of it already, and does it again now. Then `ToString` is as good as any other operator: TLC has strings in the order in which they were made, and the one that comes out is there already.
   */
  boolean again;
  /** Whether all constants have to be listed and sorted already. TLC lists others when it needs that for the first time, and from then on looks for a value in another way. */
  boolean still;
  /**
   * Whether it may only depend on the state, and not on the next one: no prime and nothing temporal in all that it comes to. SANY's level doesn't say that. It is for the text as it was written, but the configuration can put another definition in place of one that is used there, and for an operator that is handed
   * on, as in `Apply(Act, 1)`, TLC's own bound (`getLevelBound`) doesn't look at all of it either. ENABLED counts as a prime here, too: whoever wants to keep a value for a state has no need for it.
   */
  boolean state;
  /** Whether something may print: then only the order counts, and how often it is evaluated. */
  boolean prints;
  /**
   * Whether an error ends the run, and whoever evaluates this fails at the same place as TLC, see `Live.ordered`. Then the strings that are made for its text are those of TLC. `AssertError` catches an error, but it is not pure itself, so nobody looks into it.
   */
  boolean ends;
  /** Whether something in what was looked at can warn. */
  boolean warns;
  /** Whether something in it goes through a set as TLC holds it at that moment, see `QuietTool.folds`: once somebody has listed the set, it can give something else for the same state. */
  boolean folds;
  /** Whether something in it can tell if somebody has listed or sorted a value already, see `QuietTool.tells`. */
  boolean tells;
  /** Whether TLCGet("level") is as good as any other expression: it only depends on the state, but not on its values alone. */
  boolean level;

  /** What has been seen once is not looked at again. That is only right as long as nothing was found: else a second expression with the same operator would be a harmless one. */
  private boolean answer(boolean b) { if (!b) seen.clear(); return b; }
  boolean all(Context c) { return answer(all1(c)); }
  boolean of(SemanticNode e) { return answer(of1(e)); }

  private boolean all1(Context c) {
    for (; !c.isEmpty(); c = c.next()) { Object v = c.getValue(); if (v != null && !value(v)) return false; }
    return true;
  }
  private boolean value(Object v) {
    if (v instanceof LazyValue) { LazyValue z = (LazyValue) v; return !seen.add(z) || of1(z.expr) && all1(z.con); }
    if (v instanceof OpDefNode) return operator((OpDefNode) v);
    if (prints && QuietTool.prints(v) || again && QuietTool.writes(v)) { tells = true; return true; }
    if (v instanceof OpValue) { tells |= QuietTool.tells(v); folds |= QuietTool.folds(v); return QuietTool.pure(v) && !(v instanceof OpLambdaValue); }
    if (still && v instanceof Value && !Compiler.plain((Value) v)) { Value s = v instanceof UserValue ? tlc2.value.impl.Filled.range((Value) v) : (Value) v; return tlc2.value.impl.Filled.own((Value) v) && (s == null || Compiler.plain(s)); }
    return v instanceof Value ? done((Value) v) : v instanceof OpDeclNode || v instanceof FormalParamNode; // a variable, too: see `Held`. But not the name of a theorem or an assumption, whose formula nobody here has looked at
  }
  /**
   * Whether nobody notices when somebody asks this value for something. A function and a filter that TLC keeps as they were written are not finished: each time that somebody applies the one, or looks for something in the other, TLC works out the expression once
   * more, with the names of the place where it was written. So they count by that expression, by the values of these names, and by what they are made of. With a list they are finished, and count by its members. A set that is an object of the user's own class in Java is never finished: nobody here knows what it does when somebody looks for something in it, see `Filled.own`.
   */
  boolean finished(Value v) { return answer(done(v)); }
  private boolean done(Value v) {
    if (Foreign.is(v)) return false; // nobody here knows what its methods do
    if (v instanceof LazyValue || v instanceof OpValue) return value(v); if (Compiler.plain(v) || !seen.add(v)) return true;
    if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; FcnRcdValue l = f.fcnRcd; return l != null ? done(l) : of1(f.body) && all1(f.getCon()) && done(f.getParams().domains) && done(f.held()); }
    if (v instanceof SetPredValue) { SemanticNode e = Filled.condition((SetPredValue) v); if (e != null && !(of1(e) && all1(((SetPredValue) v).con))) return false; }
    if (v instanceof SetEnumValue) return done(((SetEnumValue) v).elems.toArray()); if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; return done(f.values) && (f.domain == null || done(f.domain)); }
    if (v instanceof UserValue) { Value s = Filled.range(v); return Filled.own(v) && (s == null || done(s)); } Value[] l = Filled.parts(v); return l.length > 0 ? done(l) : v instanceof TupleValue || v instanceof RecordValue; // empty ones; nothing is known of any other kind
  }
  private boolean done(Value[] l) { for (Value v : l) if (!done(v)) return false; return true; }
  private boolean operator(OpDefNode d) { int op = BuiltInOPs.getOpCode(d.getName()); return op != 0 ? !state || !other(op) : !seen.add(d) || of1(d.getBody()); }
  private boolean symbol(SymbolNode n) { int op = BuiltInOPs.getOpCode(n.getName()); return op != 0 ? !state || !other(op) : value(tool.glance(n)); }
  /** Whether a built-in operator asks for something in another state than this one. */
  private static boolean other(int op) { return op == ToolGlobals.OPCODE_enabled || BuiltInOPs.isAction(op) || BuiltInOPs.isTemporal(op); }
  /** `Assert(FALSE, e)`: it always fails. With a condition that can hold, TLC makes the string as well, and goes on. */
  private boolean fails(OpApplNode a) {
    if (a.getArgs().length != 2 || !(a.getArgs()[0] instanceof OpApplNode) || !QuietTool.asserts(tool.lookup(a.getOperator(), Context.Empty, false))) return false;
    Object v = tool.lookup(((OpApplNode) a.getArgs()[0]).getOperator(), Context.Empty, false); return v instanceof BoolValue && !((BoolValue) v).val;
  }
  /** The message of such an error. A string that TLC makes for it comes behind all others, so none of these changes its place, and nothing comes after it. What was looked at here is not known for other places: there the same operator can matter. */
  private boolean last(SemanticNode e) { if (again) return of1(e); if (end == null) { end = new Pure(tool); end.again = true; end.prints = prints; end.places = places; } boolean r = end.of(e); warns |= end.warns; return r; }
  private Pure end;
  private boolean level(OpApplNode a) { return a.getArgs().length == 1 && a.getArgs()[0] instanceof StringNode && ((StringNode) a.getArgs()[0]).getRep().toString().equals("level") && QuietTool.gets(tool.lookup(a.getOperator(), Context.Empty, false)); }
  private boolean of1(SemanticNode e) {
    if (e == null) return true; if (places != null) places.add(e.toString());
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; if (level && level(a)) return true; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); warns |= op == ToolGlobals.OPCODE_exc || op == ToolGlobals.OPCODE_unchanged; if (!symbol(a.getOperator())) return false; if (ends && fails(a)) return last(a.getArgs()[1]);
        for (ExprOrOpArgNode x : a.getArgs()) if (!of1(x)) return false;
        for (ExprNode x : a.getBdedQuantBounds()) if (!of1(x)) return false;
        return true;
      }
      case ASTConstants.LetInKind: { for (OpDefNode d : ((LetInNode) e).getLets()) if (!operator(d)) return false; return of1(((LetInNode) e).getBody()); }
      case ASTConstants.SubstInKind: { for (Subst s : ((SubstInNode) e).getSubsts()) if (!of1(s.getExpr())) return false; return of1(((SubstInNode) e).getBody()); }
      case ASTConstants.LabelKind: return of1(((LabelNode) e).getBody());
      case ASTConstants.OpArgKind: return symbol(((OpArgNode) e).getOp());
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return true;
      default: return false;
    }
  }
}
