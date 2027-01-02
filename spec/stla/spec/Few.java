package stla.spec;

import java.util.Arrays;
import java.util.List;
import tlc2.tool.Action;
import tlc2.tool.IStateFunctor;
import tlc2.tool.TLCState;
import tlc2.tool.impl.Tool;

/**
 * Whether it is time for code. To make it takes up to a second for a large specification, and TLC's evaluator is through with a small state space before that. So the evaluator works first, until it has generated some hundred states, or until it has worked out so many expressions that code would have been worth it: more
 * for a larger specification, where code takes longer. Both are counts and no times, so the same run always goes the same way.
 *
 * All that the evaluator does until then is what TLC does, on TLC's own states, in its own set, queue, file and graph. Afterwards the store takes them over ({@link Store#enter}), also if not even all initial states are there ({@link Store#first}).
 *
 * With several workers it is the same: the first one works alone until then, as it does while the code is made ({@link Run#of}). Nobody else counts meanwhile, so `Tool.work` can belong to all of them.
 */
public final class Few {
  /** `-Dstla.compile.first=N`: so many states come first, 0 for code at once. */
  static final int STATES = Integer.getInteger("stla.compile.first", tests() ? 0 : 400);
  /** Whether there is another option for tests of the compiler: most models in these tests are small, and without code there would be nothing to test. Those that only look at what it does change nothing. */
  private static boolean tests() { List<String> looks = Arrays.asList("count", "deopt", "why", "size", "estimate", "sum", "first.work"); for (String k : System.getProperties().stringPropertyNames()) if (k.startsWith("stla.compile.") && !looks.contains(k.substring(13))) return true; return false; }
  /** `-Dstla.compile.first.work=N`: expressions that are worked out before that, for each one of the specification, and `ALWAYS` more. */
  private static final double EACH = Double.parseDouble(System.getProperty("stla.compile.first.work", "1200")); private static final int ALWAYS = 5000;
  private Few() { }
  /** TLC has checked the assumptions, and comes to the first state. */
  static void begin(Tool t) { t.count(0, t.most()); if (t == alone) t.alone(true); if (Run.COUNTS && !told) { told = true; Runtime.getRuntime().addShutdownHook(new Thread(() -> Run.count("work: " + t.work() + " expressions, a budget of " + most(t)))); } } private static boolean told;
  static boolean on() { return STATES > 0; }
  /** With several workers: the tool of the one that works alone until there is code, see `Run.of`. */ private static Tool alone;
  static void alone(Tool t) { alone = t; }
  /** With several workers: there is code now, or the others begin. From here on nobody writes `Tool.work`: they would all wait for each other at each expression. */
  static void end(Tool t) { t.alone(false); }
  /** `n`: states that were generated, the initial ones too. */
  static boolean over(Tool t, long n) { return n >= STATES || t.work() > most(t); }
  /** What it takes to write all code once more, in expressions of TLC's evaluator: 64 for each one of the specification, measured in 134 public models. It is a tenth of 400, the number from before the evaluator worked out expressions by their forms. It counts 1.6 times as many since then for the same work. */ static long again(Tool t) { return (ALWAYS + 640L * Large.size(t)) / 10; }
  private static long most(Tool t) { return ALWAYS + (long) (EACH * Large.size(t)); }

  private static final class Enough extends RuntimeException { Enough() { super("enough", null, false, false); } } private static final Enough ENOUGH = new Enough();
  /** Whether somebody was told to stop. Then what comes out may be another error, made from this one, and nothing that comes after it counts. */ private static boolean stopped;
  /** How many warnings there were when the initial states began. */ private static long warned; /** Whether TLC's evaluator makes the initial states now, see `inits`. No worker has begun then. */ private static boolean making;
  /**
   * Whoever makes the initial states stops, also in the middle of an evaluation. But if there was a warning meanwhile, TLC makes all of them: code has to stop at a warning, and then TLC begins again from the first state. It prints its very first warning once more when it comes back, see `Hush`. Everywhere else it only counts: that is after an error with several workers, see `Turns`. `most` can't tell the two apart, because another worker can take it back at any moment.
   */
  public static void stop(Tool t) { if (!making) { Thread h = Thread.currentThread(); if (h instanceof tlc2.util.IdThread) ((tlc2.util.IdThread) h).work++; return; } if (!stopped && tlc2.output.MP.warned != warned) { t.count(t.work(), Long.MAX_VALUE); return; } stopped = true; throw ENOUGH; }
  /** TLC makes initial states, as long as there are few. Answers how many `to` has got if there are more, else -1. The initial predicate must be one that can be evaluated again, see `Start.of`. */
  static long inits(Tool t, IStateFunctor to) {
    long[] n = {0}; stopped = false; warned = tlc2.output.MP.warned; t.count(t.work(), most(t)); making = true;
    try { t.getInitStates(new IStateFunctor() { @Override public Object addElement(TLCState s) { if (stopped || n[0] == STATES) stop(t); long had = t.most(); t.count(t.work(), Long.MAX_VALUE); try { return to.addElement(s); } finally { t.count(t.work(), had); n[0]++; } } }); return stopped ? n[0] : -1; }
    catch (RuntimeException | StackOverflowError e) { if (stopped) return n[0]; throw e; } finally { t.count(t.work(), Long.MAX_VALUE); making = false; }
  }
  /**
   * Those behind the first `n` ones: somebody has these already. But TLC has looked at each of them before it made the next one, and for its fingerprint it lists and sorts all values of a state. The states behind it can have the same objects: in `s = A \cup B /\ (q = 0 \/ q \in s)`, the second part goes through the list if the first one has given a state, and else through what
   * was written, in another order and with some members twice. So all that is done here with these, too. Else the first `n` would be other ones than before, and some states would never come.
   */
  static IStateFunctor behind(Tool t, long n, IStateFunctor to) { if (n <= 0) return to; long[] left = {n}; return new IStateFunctor() { @Override public Object addElement(TLCState s) { if (left[0] > 0) { left[0]--; look(t, s); return null; } return to.addElement(s); } }; }
  /** What TLC does with an initial state that it has seen before, and with one outside of the constraints: see `ModelChecker.DoInitFunctor`. Nobody notices that it is done once more, see `Start.of`. */
  private static void look(Tool t, TLCState s) { if (t.isInModel(s)) { s.fingerPrint(); return; } for (Action a : t.getInvariants()) t.isValid(a, s); for (Action a : t.getImpliedInits()) t.isValid(a, s); }
}
