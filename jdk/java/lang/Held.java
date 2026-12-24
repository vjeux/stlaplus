package java.lang;

/** Which locks a thread holds for reading, and how often. Mostly one, so they stand in a list, with the last one at its end. */
public final class Held {
  private Object[] locks = new Object[4];
  private int[] times = new int[4];
  private int count;

  public static Held of(Thread t) { Held h = t.held; return h == null ? t.held = new Held() : h; }
  private int find(Object l) { int i = count - 1; while (i >= 0 && locks[i] != l) i--; return i; }
  public int times(Object l) { int i = find(l); return i < 0 ? 0 : times[i]; }
  /** Makes room for one more, so that `add` cannot fail. */
  public Held room() {
    if (count == locks.length) { Object[] l = java.util.Arrays.copyOf(locks, 2 * count); times = java.util.Arrays.copyOf(times, 2 * count); locks = l; }
    return this;
  }
  public void add(Object l) {
    int i = find(l);
    if (i >= 0) { times[i]++; return; }
    locks[count] = l;
    times[count++] = 1;
  }
  public void remove(Object l) {
    int i = find(l);
    if (--times[i] > 0) return;
    count--;
    locks[i] = locks[count];
    times[i] = times[count];
    locks[count] = null;
  }
}
