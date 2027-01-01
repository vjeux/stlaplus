package stla.spec;

import tlc2.value.impl.*;

/**
 * Sets in a state that TLC keeps as they were written, with others of this kind in them: `msgs \\cup [type : {t}, to : S]` has the one before in it, that has the one before that, and so on. TLC lists a new one from the list that the old one has, and so does everybody here who gives one a number ({@link Terms#kept}): a set of a state stays the same object in a new one.
 * Before that, each of these levels was copied, sorted and counted again for each new set.
 *
 * What is made of more than `MOST` others has no number, and TLC does the states that have one. Each part counts where it stands: with `v' = v \\cup v` there are twice as many after each step. Nobody here may ever go through all of them, but somebody can look for a value in such a set, and TLC itself asks all parts for that.
 *
 * A set that grows by a level with each step costs what is new in it. One that comes with many new levels at once, such as F(60) with F(k) == F(k - 1) \\cup [a : {k}, b : S], costs a list and a number for each of them, and TLC only lists the whole. If each state has another one of these, that takes far longer than all that TLC does for the state. So the work with them is
 * counted, and as soon as it is too much for the states that there are, no such set has a number any more: TLC does the states that have one. One that comes once, with hundreds of levels, is no matter. These are counts and no times, so with one worker the same run always goes the same way.
 */
final class Nests {
  private Nests() { }
  /** `-Dstla.compile.nested=N`, for tests. */ static final int MOST = Integer.getInteger("stla.compile.nested", 1000); private static boolean told;
  /** So many new ones at once are many: ten levels, each with a set of its own. */ private static final int MANY = 20;
  /** `-Dstla.compile.nested.work=N`: so much work with these is free, in about microseconds; and so much for each state. */ private static final long FREE = Long.getLong("stla.compile.nested.work", 300000), EACH = 200;
  /** How many states were found so far, whenever somebody asks; null if nobody knows. */ private static java.util.function.LongSupplier states; /** A run begins. */ static void states(java.util.function.LongSupplier n) { states = n; synchronized (Nests.class) { looks = 0; enough = false; } }
  /** Whether a set is made of too many others, or of too many new ones. `t`: whoever has the sets of the states, or null. `gets`: it gets its number now. */
  static boolean none(Value v, Terms t, boolean gets) {
    if (t != null) t.fresh = 0; if (parts(v, MOST + 1, t) > MOST) { if (Run.COUNTS && !told) { told = true; Run.count("no number for a set that is made of more than " + MOST + " others"); } return true; }
    if (t == null) return looked(v); if (t.fresh <= MANY) return false; if (t.tired || !gets || states == null) return t.tired;
    t.work += t.fresh * (10 + Compiler.bound(v) / 10); long n; if (t.work <= FREE || t.work <= EACH * (n = states.getAsLong())) return false;
    t.tired = true; if (Run.COUNTS) Run.count("no numbers for sets that come with more than " + MANY + " new ones in them: " + t.work + " for these after " + n + " states"); return true;
  }
  /**
   * The same for somebody who only asks whether a value can have a number (`Terms.keeps`), for each state that TLC does and that somebody may need again. For each level without a list a copy is made of all levels in it. So this has a limit, too.
   */
  private static boolean looked(Value v) {
    // The value itself has a list, because TLC has taken the fingerprint of the state. Its parts have none.
    int k = 0; for (Value x : Filled.parts(v)) if (k < MOST) k += open(x, MOST - k); if (k <= MANY) return false; synchronized (Nests.class) { if (enough) return true; looks += (long) k * k / 8; if (looks <= FREE || states != null && looks <= EACH * states.getAsLong()) return false; enough = true; }
    Run.count("no looks at sets with more than " + MANY + " others without a list any more"); return true;
  }
  private static long looks; private static boolean enough;
  /** How many of them have no list, as `Filled.calm` comes to them: it stops at one that has a list. */
  private static int open(Value v, int most) {
    if (Compiler.plain(v) || (v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue || v instanceof UnionValue) && Filled.itself(v)) return 0;
    Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : Filled.parts(v); int n = 1; for (Value x : l) if (n < most) n += open(x, most - n); return Math.min(n, most);
  }
  /** How many such sets and other values with one of them stand in it, with itself, but no more than `most`. */
  static int parts(Value v, int most, Terms t) {
    if (Compiler.plain(v)) return 0; int k = t == null ? 0 : t.nests(v); if (k > 0) return Math.min(k, most); if (t != null) t.fresh++;
    Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : Filled.parts(v); int n = 1; for (Value x : l) if (n < most) n += parts(x, most - n, t); return Math.min(n, most);
  }
}
