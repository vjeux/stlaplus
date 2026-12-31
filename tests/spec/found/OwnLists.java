import tlc2.value.impl.*;

/** Lists that say that they are sorted, and aren't: for the modules `OwnList...`. TLC believes it and looks for a value by halves. There is only one operator, because Java can list the operators of a class in any order, and TLC prints a line for each. */
public class OwnLists {
  /** {3, 1, 2} for 1; else the function with these arguments, whose values are ten times as large. */
  public static Value Claims(final IntValue n) {
    final Value[] l = {IntValue.gen(3), IntValue.gen(1), IntValue.gen(2)};
    return n.val == 1 ? new SetEnumValue(l, true) : new FcnRcdValue(l, new Value[] {IntValue.gen(30), IntValue.gen(10), IntValue.gen(20)}, true);
  }
}
