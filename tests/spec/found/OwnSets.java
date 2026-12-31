import tlc2.value.impl.*;

/** Sets whose classes are the user's own and extend TLC's: for the modules `OwnSet...`. TLC calls their methods, and each of them says something else than TLC's. */
public class OwnSets {
  /** All subsets of S with an even number of members. */
  public static Value Evens(final Value s) { return new Even(s); }
  /** S, but it is no subset of anything. */
  public static Value Alone(final Value s) { return new Lone(((SetEnumValue) s.toSetEnum().normalize()).elems.toArray()); }
  /** The same for S \\cup T. */
  public static Value Both(final Value s, final Value t) { return new Pair(s, t); }

  static class Even extends SubsetValue {
    Even(final Value s) { super(s); }
    @Override public boolean member(final Value v) { return super.member(v) && v.size() % 2 == 0; }
    @Override public int size() { int k = 0; final ValueEnumeration e = elements(); while (e.nextElement() != null) { k++; } return k; }
    @Override public ValueEnumeration elements() {
      final ValueEnumeration all = super.elements();
      return new ValueEnumeration() {
        @Override public void reset() { all.reset(); }
        @Override public Value nextElement() { Value v; while ((v = all.nextElement()) != null && v.size() % 2 != 0) { } return v; }
      };
    }
  }
  static final class Lone extends SetEnumValue { Lone(final Value[] v) { super(v, true); } @Override public Value isSubsetEq(final Value other) { return BoolValue.ValFalse; } }
  static final class Pair extends SetCupValue { Pair(final Value s, final Value t) { super(s, t); } @Override public Value isSubsetEq(final Value other) { return BoolValue.ValFalse; } }
}
