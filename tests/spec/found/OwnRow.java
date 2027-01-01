import tlc2.value.impl.*;

/** For the module `OwnRowOfFunctions`. */
public class OwnRow {
  /** The user's own @@: it keeps the second of two values, and puts in how often it was called. TLC knows an operator with a sign by this name. */
  public static Value CombineFcn(final Value f, final Value g) { return tlc2.module.TLC.CombineFcn(tlc2.module.TLC.MakeFcn(new StringValue("calls"), IntValue.gen(++calls)), tlc2.module.TLC.CombineFcn(g, f)); }
  private static int calls;
}
