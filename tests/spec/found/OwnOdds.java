import tlc2.value.impl.*;
import util.UniqueString;

/** Values that TLC never makes: for the modules `OwnOdd...`. Nothing in the class file shows it, only a look at the value. With one operator, because Java can list several in any order. */
public class OwnOdds {
  /** 1: a function with three arguments and two values; else a record with two fields of the name a. */
  public static Value Odd(final IntValue k) {
    final UniqueString a = UniqueString.uniqueStringOf("a"), b = UniqueString.uniqueStringOf("b");
    return k.val == 1 ? new FcnRcdValue(new Value[] {IntValue.gen(1), IntValue.gen(2), IntValue.gen(3)}, new Value[] {IntValue.gen(10), IntValue.gen(20)}, false) : new RecordValue(new UniqueString[] {a, a, b}, new Value[] {IntValue.gen(1), IntValue.gen(2), IntValue.gen(3)}, false);
  }
}
