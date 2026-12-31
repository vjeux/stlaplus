import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.util.Vect;
import tlc2.value.*;
import tlc2.value.impl.*;

/** Values that TLC works out when somebody uses them: for the modules `OwnUse...`. With one operator, because Java can list several in any order. */
public class OwnUses {
  /** For 1 an object of a class of the user's own; else an operator without arguments, one of TLC's own classes, that gives this number. */
  public static Value Later(final IntValue n) {
    if (n.val == 1) { return new Seven(); }
    final Vect<Value[]> d = new Vect<>(); final Vect<Value> r = new Vect<>(); d.addElement(new Value[0]); r.addElement(n); return new OpRcdValue(d, r);
  }
  static final class Seven extends OpValue {
    @Override public Value eval(final Value[] a, final int control) { return IntValue.gen(7); }
    @Override public Value eval(final Tool t, final tla2sany.semantic.ExprOrOpArgNode[] a, final Context c, final TLCState s, final TLCState u, final int control, final CostModel m) { return IntValue.gen(7); }
    @Override public byte getKind() { return USERVALUE; }
    @Override public boolean member(final Value v) { return false; }
    @Override public Value takeExcept(final ValueExcept e) { return this; }
    @Override public Value takeExcept(final ValueExcept[] e) { return this; }
    @Override public Value normalize() { return this; }
    @Override public boolean isNormalized() { return true; }
    @Override public boolean isDefined() { return true; }
    @Override public IValue deepCopy() { return this; }
    @Override public int size() { return 1; }
    @Override public boolean isFinite() { return true; }
    @Override public int compareTo(final Object o) { return o == this ? 0 : 1; }
    @Override public boolean equals(final Object o) { return o == this; }
    @Override public StringBuffer toString(final StringBuffer b, final int offset, final boolean swallow) { return b.append("Seven"); }
  }
}
