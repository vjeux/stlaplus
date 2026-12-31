package stla.spec;

import java.util.Set;
import tlc2.output.EC;
import tlc2.value.impl.FcnLambdaValue;

/**
 * Warnings of TLC's evaluator, where the compiler lets it work at another time or more often than TLC does, or leaves something out.
 * TLC prints each warning once, but the very first one twice: that one has a line about `-nowarning` more, so when it comes again, its text is a new one. So it can be noticed how often something is evaluated:
 * - What the compiler has evaluated must not print a warning: the evaluation ends there, and TLC does the state itself. So as long as there was no warning, nothing that was left out would have printed one.
 * - From the first warning until the same one comes again, nothing may be left out in which it could come (`again`).
 * - After that no warning is printed twice.
 * `QuietTool` needs nothing of this: it stops in front of a warning.
 */
public final class Hush {
  private Hush() { }
  /** What becomes of a warning that would be printed: that is all right; the evaluation ends; or nobody gets it, for tests that compare everything with TLC. */
  static final int PRINT = 0, STOP = 1, MUTE = 2;
  // What this thread does with them, and whether one has ended an evaluation: TLC's evaluator catches exceptions on the way and throws others.
  private static final ThreadLocal<int[]> now = ThreadLocal.withInitial(() -> new int[2]);
  private static int set(int how) { int[] n = now.get(); int o = n[0]; if (o == PRINT) { n[1] = 0; lists.get().clear(); } if (o != MUTE) n[0] = how; return o; }
  /** While the compiler lets TLC's evaluator work. Answers with what has to be put back afterwards. */
  static int stop() { return set(STOP); }
  static int mute() { return set(MUTE); }
  static void back(int how) { now.get()[0] = how; }
  static boolean stopped() { return now.get()[1] != 0; }
  /**
   * Functions of TLC that have got a list of their values while the compiler let TLC's evaluator work. If that fails, TLC does the same again, and has to find them as they were: for the text of an error TLC lists a function that it had kept as it
   * was written, and with the list the next error has another text.
   */
  private static final ThreadLocal<java.util.ArrayList<FcnLambdaValue>> lists = ThreadLocal.withInitial(java.util.ArrayList::new);
  /** Whether somebody has to know of each function that gets its list. */
  public static boolean hears() { return now.get()[0] == STOP; }
  /** For `FcnLambdaValue`: it has just got its list. */
  public static void listed(FcnLambdaValue f) { if (now.get()[0] == STOP) lists.get().add(f); }
  /** The evaluation has failed, and TLC does it again. All other workers stand still, or there are none. */
  static void failed() { for (FcnLambdaValue f : lists.get()) f.fcnRcd = null; lists.get().clear(); }

  /** For `MP`: a warning would be printed. Answers true if it must not. */
  public static boolean kept() { int[] n = now.get(); if (n[0] == STOP) { n[1] = 1; throw new RuntimeException("a warning", null, false, false) { }; } return n[0] == MUTE; }
  /**
   * What `Print` and `PrintT` write, while it is not certain that TLC does not evaluate the same again. `release` gives it to whoever got it before `hold`, or nobody gets it. Null if everything is printed at once.
   */
  private static final ThreadLocal<java.util.ArrayList<String>> held = new ThreadLocal<>();
  static java.util.ArrayList<String> hold() { java.util.ArrayList<String> o = held.get(); held.set(new java.util.ArrayList<>()); return o; }
  static void release(java.util.ArrayList<String> before, boolean print) { java.util.ArrayList<String> l = held.get(); if (before == null) held.remove(); else held.set(before); if (print) for (String s : l) write(s, tlc2.module.TLC.OUTPUT); }
  /** How much is held back now; and what came since then once more. What only prints says and prints the same each time for the same states, so it need not be evaluated again. */
  static int held() { java.util.ArrayList<String> l = held.get(); return l == null ? 0 : l.size(); }
  static String[] since(int n) { java.util.ArrayList<String> l = held.get(); return l == null || l.size() == n ? NOTHING : l.subList(n, l.size()).toArray(NOTHING); }
  static void again(String[] text) { java.util.ArrayList<String> l = held.get(); for (String s : text) l.add(s); }
  private static final String[] NOTHING = {};
  /** For `TLC`: what `Print` and `PrintT` do in the end, unless somebody holds it back. It is not there because TLC takes each method of that class for an operator, and gives its name a number. */
  public static void write(String text, java.io.Writer to) {
    java.util.ArrayList<String> l = held.get(); if (l != null) { l.add(text); return; }
    tlc2.value.Values.printed = true; if (to == null) util.ToolIO.out.println(text); else try { to.write(text); } catch (java.io.IOException e) { tlc2.output.MP.printError(EC.GENERAL, e); }
  }
  private static final String MORE = "\n(Use the -nowarning option to disable this warning.)";
  /** The text of the first warning without that line, until it has been printed, and the place that it is about; null if it does not say so. */
  private static volatile String again, place;
  /** Whether one of them had the place of an expression in it, see {@link Turns}. */ static volatile boolean placed;
  /** For `MP`: this warning has been printed. */
  public static void printed(int code, String text, String... parameters) {
    boolean at = code == EC.TLC_UNCHANGED_VARIABLE_CHANGED || code == EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD; placed |= at;
    if (!text.endsWith(MORE)) { if (text.equals(again)) again = null; return; }
    if (!at && code != EC.TLC_WRONG_RECORD_FIELD_NAME && code != EC.TLC_WRONG_TUPLE_FIELD_NAME) return;
    place = at && parameters.length > 0 ? parameters[parameters.length - 1] : null; again = text.substring(0, text.length() - MORE.length());
  }
  /** Whether there is a warning that TLC has printed and would print once more. */
  static boolean again() { return again != null; }
  /** Whether it could come from one of these places. */
  static boolean again(Set<String> l) { String s = place; return again != null && (s == null || l.contains(s)); }
}
