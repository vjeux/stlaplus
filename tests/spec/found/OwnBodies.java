import tlc2.util.Context;
import tlc2.value.impl.*;

/** Functions as they were written whose class is the user's. Each has an `evalBody` of its own, which TLC calls for each value, and adds 10 to what comes out. For the modules `OwnBody...`. */
public class OwnBodies {
  private static Value more(final Value v) { return IntValue.gen(((IntValue) v).val + 10); }
  private static class One extends FcnLambdaValue {
    One(final FcnLambdaValue f) { super(f); }
    @Override protected Value evalBody(final Context c) { return more(super.evalBody(c)); }
  }
  private static class Two extends FcnLambdaValue {
    Two(final FcnLambdaValue f) { super(f); }
    @Override protected Value evalBody(final Context c, final int control) { return more(super.evalBody(c, control)); }
  }
  public static Value First(final Value f) { return new One((FcnLambdaValue) f); }
  public static Value Second(final Value f) { return new Two((FcnLambdaValue) f); }
}
