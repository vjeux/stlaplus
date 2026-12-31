package tlc2.value.impl;

import util.UniqueString;

/** For the translator: this method stands in whoever calls it. */
@interface Here { }

/**
 * Comparisons of values as TLC does them, in its order and with its errors, but without a call for two numbers or two strings; and where a value stands in a sorted list, among the members of a set or the arguments of a function.
 *
 * To find a value, TLC compares it with the members from the left on, or by halves, and goes through both values each time until something is different. Most of the time the list has the very same object, because the value came out of it before. Then it is enough to see that, and nobody has to look into any of them, if the
 * comparisons that are left out can't be noticed: none of them sorts something in a value ({@link Itself}), and none of them fails. And the list has to be in order in truth: some operators in Java only say so about a list that they have made. That is looked at once for each list, when somebody has found something in it a few
 * times, and the answer holds for as long as there is the list, because what is sorted never changes.
 *
 * Why none of the others can fail then: each two that stand beside each other have been compared. If TLC can compare a value with the one in front of it, and that one with the one before, it can compare all three, but for the values in `Mixed.apart`; and if there is one of these anywhere, everything goes TLC's way.
 */
public final class Among {
  private Among() { }
  /** `a.equals(b)`. */
  @Here public static boolean equal(final Value a, final Value b) {
    if (a instanceof IntValue) { if (b instanceof IntValue) return ((IntValue) a).val == ((IntValue) b).val; }
    else if (a instanceof StringValue && b instanceof StringValue) { final UniqueString s = ((StringValue) a).val, t = ((StringValue) b).val; if (s != null) return s == t || s.equals(t); }
    return a.equals(b);
  }
  /** The same for the evaluator, which only asks without -coverage. */
  public static boolean apart() { return Mixed.apart; }
  /** `a.compareTo(b)`. */
  @Here static int order(final Value a, final Value b) {
    if (a instanceof IntValue) { if (b instanceof IntValue) return Integer.compare(((IntValue) a).val, ((IntValue) b).val); }
    else if (a instanceof StringValue && b instanceof StringValue) { final UniqueString s = ((StringValue) a).val; if (s != null) return s.compareTo(((StringValue) b).val); } // else Java's text about it is that of TLC's method
    return a.compareTo(b);
  }

  /** What is known about a list: how often something was found in it like this, up to `ASKED`, and then whether it is as it has to be. */
  static final byte ASKED = 2, SURE = 3, NOT = 4;
  /** For longer lists TLC's way by halves is as fast. */
  private static final int MOST = 128;
  /** The place of this very object, or -1. Numbers and strings are compared as fast as they are found. With `-coverage`, TLC counts how often it lists an interval, and it does that to compare one with a set. */
  static int place(final Value[] l, final int n, final Value x) {
    if (n < 2 || n > MOST || x instanceof IntValue || x instanceof StringValue || Mixed.apart || Value.coverage) return -1; for (int i = 0; i < n; i++) if (l[i] == x) return i; return -1;
  }
  /** What is known about a sorted list after one more question. */
  static byte asked(final byte known, final Value[] l, final int n) { return known >= SURE ? known : known < ASKED ? (byte) (known + 1) : sure(l, n) ? SURE : NOT; }
  /** Whether each of these comes behind the one before, and nobody can notice that they are compared. */
  static boolean sure(final Value[] l, final int n) {
    if (Filled.types() != 1) return false; for (int i = 0; i < n; i++) if (!Itself.clear(l[i])) return false;
    try { for (int i = 1; i < n; i++) if (order(l[i - 1], l[i]) >= 0) return false; } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return false; } return true;
  }
  /** Whether these are numbers, or strings, in order: then TLC sorts them without moving one, and without an error. */
  static boolean ordered(final Value[] l, final int n) {
    if (n == 0) return true;
    if (l[0] instanceof IntValue) { int a = ((IntValue) l[0]).val; for (int i = 1; i < n; i++) { if (!(l[i] instanceof IntValue)) return false; final int b = ((IntValue) l[i]).val; if (b <= a) return false; a = b; } return true; }
    if (l[0] instanceof StringValue) { UniqueString a = ((StringValue) l[0]).val; for (int i = 1; i < n; i++) { if (!(l[i] instanceof StringValue)) return false; final UniqueString b = ((StringValue) l[i]).val; if (a.compareTo(b) >= 0) return false; a = b; } return true; }
    return false;
  }
}
