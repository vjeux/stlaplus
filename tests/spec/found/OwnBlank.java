import tlc2.value.impl.*;
import util.UniqueString;

/** For the module `OwnNoFields`. */
public class OwnBlank {
  /** The set of all records without a field: [] doesn't exist in TLA+, and [a : S] has one at least. */
  public static Value Blank(final IntValue k) { return new SetOfRcdsValue(new UniqueString[0], new Value[0], false); }
}
