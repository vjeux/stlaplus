import tlc2.value.impl.*;

/** For the module `OwnNoSets`. */
public class OwnNone {
  /** The product of the sets in a sequence, also of none. */
  public static Value Product(final Value s) { return new SetOfTuplesValue(((TupleValue) s.toTuple()).elems); }
}
