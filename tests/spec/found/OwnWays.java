import tlc2.value.impl.*;
import util.UniqueString;

/** Lists that say that they are sorted, and aren't, without the word `true`: for the modules `OwnWay...`. With one operator, because Java can list several in any order. */
public class OwnWays {
  /** 1: {3, 1, 2}, whose flag is worked out; 2: the same as a set that was empty and got its members later; 3: a record with the fields k3, k1, k2, and 4: a function with the arguments 3, 1, 2, both with such a flag. */
  public static Value Way(final IntValue k) {
    final Value[] l = {IntValue.gen(3), IntValue.gen(1), IntValue.gen(2)}, v = {IntValue.gen(30), IntValue.gen(10), IntValue.gen(20)};
    switch (k.val) {
      case 1: return new SetEnumValue(l, k.val > 0);
      case 2: { final SetEnumValue s = new SetEnumValue(); for (final Value x : l) { s.elems.addElement(x); } return s; }
      case 3: return new RecordValue(new UniqueString[] {UniqueString.uniqueStringOf("k3"), UniqueString.uniqueStringOf("k1"), UniqueString.uniqueStringOf("k2")}, v, k.val > 0);
      default: return new FcnRcdValue(l, v, k.val > 0);
    }
  }
}
