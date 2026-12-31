import tlc2.value.impl.*;
import util.UniqueString;

/** Values with nothing in them where TLC has a value, a name or a list: for the modules `OwnNull...` and `OwnNoList...`. With one operator, because Java can list several in any order. */
public class OwnNulls {
  public static Value Nothing(final IntValue k) {
    final Value one = IntValue.gen(1);
    switch (k.val) {
      case 1: return new SetEnumValue(new Value[] {null}, false);
      case 2: return new FcnRcdValue(new Value[] {null}, new Value[] {one}, false);
      case 3: return new RecordValue(new UniqueString[] {null}, new Value[] {one}, false);
      case 4: return new TupleValue(new Value[] {null});
      case 5: return new StringValue((UniqueString) null);
      case 6: return new SetEnumValue((ValueVec) null, false);
      case 7: return new TupleValue((Value[]) null);
      case 8: return new RecordValue(new UniqueString[] {UniqueString.uniqueStringOf("a")}, (Value[]) null, false);
      case 9: return new RecordValue((UniqueString[]) null, new Value[] {one}, false);
      case 10: return new RecordValue(new UniqueString[] {UniqueString.uniqueStringOf("a"), null}, new Value[] {one, one}, false);
      case 11: return new FcnRcdValue((Value[]) null, new Value[] {one}, false);
      default: return new SetOfRcdsValue(new UniqueString[] {null}, new Value[] {new IntervalValue(1, 2)}, false);
    }
  }
}
