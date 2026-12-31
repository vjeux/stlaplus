import tlc2.value.impl.*;

/** An operator that writes into the set that it gets: for the module `OwnWriting`. */
public class OwnWriter {
  /** The first member becomes 77. */
  public static Value Write(final Value s) { final ValueVec l = ((SetEnumValue) s).elems; if (l.size() > 0) { l.setElementAt(IntValue.gen(77), 0); } return IntValue.gen(1); }
}
