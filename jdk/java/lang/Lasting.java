package java.lang;

import java.io.Raw;

/**
 * Objects that stay in memory although nothing may refer to them any more: those of the classes that `Build.LASTING` in the translator names, and arrays that they once had. Methods do not tell
 * the collector which of them they are using, and that makes TLC's evaluator faster.
 */
public final class Lasting {
  private Lasting() { }
  /** The list of all of them. It has parts, one for each thread at a time, and the first place of each part has the part before. This is the last one. */
  private static Object[] all;
  private static int parts;
  private static final int PART = 256;

  /** Every such object comes here when it is made, before its constructor runs. */
  @Fx("gc") static native void add(Object o);
  /** Gives this thread another part, because it has none or a full one. That it is in the list and that the thread has it is one step for `gather`. */
  private static synchronized void more() {
    Object[] l = new Object[PART];
    l[0] = all;
    all = l;
    parts++;
    Raw.part(l);
  }

  /**
   * For a program that is done with one specification and goes on with another one: what nobody can reach any more is free again. No thread may be in a method that still uses such an object.
   * Finding out who can be reached takes a collection, so this waits until there is something to gain: a few specifications later, or sooner where the heap is small.
   */
  public static synchronized void forget() {
    if ((parts - 1) * PART >= Math.min(5000, Runtime.getRuntime().maxMemory() >> 15)) gather();
  }
  /** Leaves only those in the list that somebody else can reach. */
  private static synchronized void gather() { Raw.collect(one()); }
  /** Makes one part of all of them, and nobody writes into that one. No thread writes into its old one any more, and who wants another one waits until this is done. */
  private static synchronized Object[] one() {
    Raw.apart();
    int k = 1;
    for (Object[] p = all; p != null; p = (Object[]) p[0]) for (int i = 1; i < p.length; i++) if (p[i] != null) k++;
    Object[] l = new Object[k];
    for (Object[] p = all; p != null; p = (Object[]) p[0]) for (int i = 1; i < p.length; i++) if (p[i] != null) l[--k] = p[i];
    all = l;
    parts = 1;
    return l;
  }

  /**
   * From now on all elements of this array are null after each collection that goes through everything, so also before anybody hears that there is no memory. It is for answers that somebody can work out again. The other collections leave
   * them alone. So whoever takes an element out has to look whether it is there, and may count on it only as long as he has it himself. The array itself is free again when nobody has it. False if there are too many such arrays: then this one is like any other.
   */
  public static boolean soft(Object[] a) { return Raw.soft(a); }

  /** Whether a specification is being read, see `Raw.reading`. */
  public static void reading(boolean on) { Raw.reading(on); }

  /** The characters of a string, and no copy of them: nobody may write into this array. For `stla.Memory.text`. */
  public static char[] text(String s) { return s.value; }
}
