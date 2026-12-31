import tlc2.value.impl.*;

/** Values in values in values, all of them made well: for the modules `OwnDeep...`. */
public class OwnDeeps {
  /** <<<<...<<n>>...>>>>, that many of them. */
  public static Value Deep(final IntValue many, final Value n) { Value v = n; for (int i = 0; i < many.val; i++) { v = new TupleValue(new Value[] {v}); } return v; }
}
