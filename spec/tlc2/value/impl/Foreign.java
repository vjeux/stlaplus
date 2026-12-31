package tlc2.value.impl;

/**
 * Whether the user has a class of his own that extends one of TLC's values. An operator in Java can give such a value: a `SubsetValue`, say, whose `member` also asks for an even number of members. TLC calls its methods, as often as it comes to them, and each of them can say something else than TLC's, count, print, or fail. Whoever only
 * looks whether something is a `SubsetValue`, and then knows himself what is in it, or takes an answer from before, does something else.
 *
 * So as soon as there is such a class, TLC does everything in its own way: nobody makes code any more, the store and the behavior graph give back what they have, and all short ways of the second evaluator and of the values are closed. The class loader says so (`java.lang.UserClass`) before there can be any object of that class. Until then
 * nobody can have seen one, so all that was done before is right, and stays.
 */
public final class Foreign {
  private Foreign() { }
  /** One look at this is all that it costs if there is none. This class has no other fields: then nobody has to ask whether it has begun. */
  public static volatile boolean any;
  /** The class loader has found one. */
  public static void comes() { any = true; }
  private static final class Known { static final Class<?>[] ALL = {IntValue.class, StringValue.class, BoolValue.class, ModelValue.class, TupleValue.class, RecordValue.class, FcnRcdValue.class, SetEnumValue.class, IntervalValue.class, FcnLambdaValue.class, SubsetValue.class, KSubsetValue.class, SetCupValue.class, SetCapValue.class, SetDiffValue.class, UnionValue.class, SetPredValue.class, SetOfFcnsValue.class, SetOfRcdsValue.class, SetOfTuplesValue.class, UserValue.class, LazyValue.class, OpLambdaValue.class, OpRcdValue.class, MethodValue.class, EvaluatingValue.class, CallableValue.class, PriorityEvaluatingValue.class, CounterExample.class, UndefValue.class}; }
  /** Whether the class of this value is none of TLC's. */
  public static boolean is(final Object v) { if (!any || !(v instanceof Value)) return false; final Class<?> c = v.getClass(); for (final Class<?> k : Known.ALL) if (k == c) return false; return true; }
}
