package stla.spec;

import tla2sany.semantic.*;
import tlc2.tool.impl.QuietTool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * Code for the body of a quantifier, filter or function over a large set, while the evaluator goes through it ahead of time: for the initial states, or for a constant. After some members the body gets
 * code with the member in its registers, and everything else in it is known. For the rest of the members the evaluator only has to run that. Where the code asks, it works the member out itself.
 */
final class Hot implements QuietTool.Bodies {
  private volatile Engine engine; Hot(Engine e) { engine = e; }
  /** Nobody uses the engine any more. The evaluator keeps each body at its place in the specification, and that stays. So nothing may lead from here to the values any more: they can take a quarter of the memory. */
  void leave() { engine = null; }
  /** Members that the evaluator does before there is code for more like them. So often a body can get code: the members can have another form later on, and names from outside another value. */
  private static final int FIRST = Run.MACHINE == 2 ? 20 : 500, TIMES = 12;
  @Override public QuietTool.Body body(SemanticNode e, int names) { return new One(e, names); }
  private final class One implements QuietTool.Body {
    private final SemanticNode expr; private final int names; private Context rest; private int seen, made; private boolean no, truth, /** Whether there is a boolean in the result of the code, or the number of a value. TLC works out some members itself, and these can be of the other kind. */ bool;
    private final Value[][] some; private Shape[] shapes; private Code code; private long at; private int slots; private final long[] out = new long[8];
    One(SemanticNode e, int n) { expr = e; names = n; some = new Value[32][n]; }
    /** What the evaluator has found for the last member: is it true or false? */
    @Override public void was(Value v) { truth = v instanceof BoolValue; }
    @Override public Value of(Context c, int control) {
      Engine e = engine; if (no || e == null) return null; Context r = c; Value[] v = some[seen % some.length]; for (int i = 0; i < names; i++) { if (r.isEmpty() || !(r.getValue() instanceof Value)) return null; v[i] = (Value) r.getValue(); r = r.next(); }
      if (r != rest) { rest = r; seen = 0; code = null; return null; }
      if (code != null && write(e, v)) return run(e);
      // There is no code yet, or it is for members of another form.
      if (++seen < FIRST || e.writing) return null; if (made++ >= TIMES || !make(e, c, control)) { no = true; return null; } seen = 0; return write(e, v) ? run(e) : null;
    }
    private long[] w;
    private boolean write(Engine engine, Value[] v) { w = new long[slots]; int[] to = {1}; try { for (int i = 0; i < names; i++) if (!shapes[i].write(v[i], w, to, engine.kept)) return false; return true; } catch (Code.Ask e) { return false; } }
    private Value run(Engine engine) {
      try { if (!(at == 0 ? Code.run(code, w, null, null, engine.terms) : Machine.go(at, w, out, engine.terms, code) == 1)) return null; } catch (Terms.Full e) { no = true; return null; }
      return bool ? w[0] != 0 ? BoolValue.ValTrue : BoolValue.ValFalse : engine.terms.value(w[0]);
    }
    private boolean make(Engine engine, Context c, int control) {
      Compiler comp = engine.comp;
      try {
        for (SymbolNode n : comp.uses(expr).names.keySet()) if (n.getKind() == ASTConstants.VariableDeclKind) return false;
        shapes = new Shape[names]; for (Value[] v : some) for (int i = 0; i < names; i++) if (v[i] != null) { Shape s = Shape.of(v[i]); shapes[i] = shapes[i] == null ? s : Shape.join(shapes[i], s); }
        int[] n = {1}; V[] x = new V[names]; for (int i = 0; i < names; i++) { if (shapes[i] == null || shapes[i].holds()) return false; if (shapes[i].words() > 40) shapes[i] = new Shape(Shape.ANY); x[i] = shapes[i].value(n); }
        SymbolNode[] name = new SymbolNode[names]; Context r = c; for (int i = 0; i < names; i++) { name[i] = r.getName(); r = r.next(); }
        Compiler.Scope s = comp.scope(r); for (int i = names - 1; i >= 0; i--) s = s.cons(name[i], x[i]); Compiler.Scope in = s; V[] none = new V[tlc2.tool.TLCState.Empty.getVars().length];
        Code k = engine.extra(none, n[0], () -> comp.result(comp.body(expr, in, none, truth, control))); if (k == null) return false;
        Clean.drop(k); at = 0; slots = k.regs; if (Run.MACHINE > 0) try { Mach m = new Mach(k); at = Machine.code(m.code()); slots = k.slots; } catch (LinkageError e) { }
        code = k; bool = truth; return true;
      } catch (IllegalStateException e) { Run.slip(e, "while code was made"); return false; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); return false; }
    }
  }
}
