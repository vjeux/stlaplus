import tlc2.value.impl.*;

/** Values that TLC never makes, for the modules `OwnUsed...`: the class itself has compared them before it gives them back. */
public class OwnUsed {
  /** A function with three arguments and two values. */
  public static Value Used(final IntValue k) {
    final Value v = new FcnRcdValue(new Value[] {IntValue.gen(1), IntValue.gen(2), IntValue.gen(3)}, new Value[] {IntValue.gen(10), IntValue.gen(20)}, false);
    try { v.compareTo(new FcnRcdValue(new Value[] {IntValue.gen(1)}, new Value[] {IntValue.gen(10)}, false)); } catch (RuntimeException e) { }
    return v;
  }
}
