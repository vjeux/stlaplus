package tlc2.value.impl;

/** What a value from an operator of the user's says about itself. These two are not in `Foreign`: whoever asks for `Foreign.any`, which is on the way of each expression, would have to ask first whether that class has begun. */
public final class Claims {
  private Claims() { }
  /** Whether the user has operators in Java whose class isn't known here (`Ours`). They can give a list that says that it is sorted, and isn't: `new SetEnumValue(l, true)`. TLC believes that and looks for a value by halves, so it doesn't find one that is there. It is set before TLC works anything out. */
  public static volatile boolean brings; public static final boolean CHECK = Boolean.getBoolean("stla.claims");
  /** For a value whose parts are listed and sorted, as they say: whether what it says itself is true. If not, TLC does everything itself from here on. */
  public static boolean sorted(final Value v) {
    if (!brings && !CHECK) return true; boolean r = true;
    if (v instanceof RecordValue) { final util.UniqueString[] n = ((RecordValue) v).names; for (int i = 1; i < n.length; i++) r &= n[i - 1].compareTo(n[i]) < 0; }
    else { final Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).domain : null; if (l != null) try { for (int i = 1; i < l.length && r; i++) r = l[i - 1].compareTo(l[i]) < 0; } catch (RuntimeException e) { r = false; } }
    if (!r) { if (CHECK) System.err.println("CLAIM " + v.getClass().getSimpleName() + " " + (v.toString().length() > 200 ? v.toString().substring(0, 200) : v.toString())); if (brings) Foreign.comes(); } return r;
  }
}
