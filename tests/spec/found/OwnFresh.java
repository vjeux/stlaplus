import tlc2.value.impl.*;

/** For the module `OwnNewModelValue`. */
public class OwnFresh {
  /** A model value that isn't in the configuration. TLC's own operator for that, `TLCModelValue`, calls `add`. */
  public static Value Fresh(final IntValue k) { return ModelValue.make("fresh"); }
}
