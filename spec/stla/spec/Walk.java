package stla.spec;

import java.util.*;
import tlc2.tool.TLCState;

/**
 * Where a search will come to, found by its own code: walks from states that are there. Where the code asks, TLC's evaluator does that step, and what comes out shows which values have no place yet. So the
 * rows and the code are made again once for many new values, and not each time that the search comes to the next one. Only forms and layouts depend on it, nothing that TLC finds or prints.
 *
 * Many values only come after several rare steps in a row. So a state that has something in one of its words that no other one has had yet is where later walks begin.
 */
final class Walk {
  /** Steps without anything new, at first and at most, steps for all of one look ahead, and in a row from one state. */
  private static final int LEAST = Integer.getInteger("stla.compile.walk", 300), MORE = 2400, MOST = 10000, FAR = 30;
  /** The same for questions that nobody has asked yet: these can take most of the time. */
  private static final int QUESTIONS = Integer.getInteger("stla.compile.asked", 3000);
  /** States that TLC's evaluator goes on for behind one that has no place: the code can't follow it there. */
  private static final int BEHIND = 20;
  private final Store store; private final Engine engine; private final Random random = new Random(1);
  Walk(Store s, Engine e) { store = s; engine = e; }
  /** How often TLC's evaluator has found nothing new, for an action and the reason why it asks. */
  private final Map<Long, int[]> vain = new HashMap<>();
  /** Steps that have to bring something, more each time that the search itself has found something before. */
  private int least = LEAST / 2, times; private boolean again;
  private Shape[] shapes; private Pack pack; private List<TLCState> found;
  /** The states where walks begin, and the same for the next look ahead: until then, rows can get another layout. */
  private final List<long[]> starts = new ArrayList<>(); private List<TLCState> kept = new ArrayList<>();
  /** For each word of a state: the bits of a set that some state has had, or the numbers, as far as these have a place here. */
  private long[] bits; private long[][] numbers; private boolean[] sets; private long[] words;

  /** Goes ahead with the code as it is. True if the rows have got other forms or a wider layout: then there has to be new code. */
  boolean go() {
    if (LEAST == 0 || ++times > 20) return false; if (!again) least = Math.min(MORE, 2 * least);
    shapes = engine.shapes.clone(); pack = store.pack(); found = new ArrayList<>(); vain.clear(); begin(); long[] row = null; int step = 0, last = 0; long begun = engine.terms.misses, asked = 0;
    for (int far = FAR; !engine.terms.full; step++, far++) {
      long all = engine.terms.misses - begun; if (step >= MOST || step - last >= Math.max(least, last) || all - asked >= Math.max(QUESTIONS, asked)) break;
      if (far >= FAR || row == null) { row = starts.isEmpty() || random.nextInt(4) == 0 ? store.open(random) : starts.get(starts.size() - 1 - random.nextInt(Math.min(random.nextBoolean() ? 20 : 1000, starts.size()))); far = 0; }
      if (!store.single(row)) { row = null; continue; }
      long[] l = store.out(); int n = 0, end = (int) l[0], more = pack0.total + 2;
      for (int p = 2; p < end; ) if (l[p] < 0) { if (behind((int) (-1 - l[p]), l[p + 1], row)) { last = step + 1; asked = all; } p += 2; } else { n++; if (fresh(l, p + 1) && store.goes(row, l, p + 1)) starts.add(Arrays.copyOfRange(l, p + 1, p + more - 1)); p += more; }
      long[] to = null;
      for (int tries = 0; n > 0 && to == null && tries < 4; tries++) { int k = random.nextInt(n); for (int p = 2; p < end; ) if (l[p] < 0) p += 2; else { if (k-- == 0) { if (store.goes(row, l, p + 1)) to = Arrays.copyOfRange(l, p + 1, p + more - 1); break; } p += more; } }
      row = to;
    }
    if (kept.size() > 100) kept = new ArrayList<>(kept.subList(kept.size() - 100, kept.size())); for (long[] r : starts.subList(Math.max(0, starts.size() - 200), starts.size())) kept.add(store.state(r)); starts.clear();
    again = !found.isEmpty() ? store.reform(shapes, found) : pack != pack0 && store.widen(pack); return again;
  }
  /** The layout that the code has. */
  private Pack pack0;
  private void begin() {
    pack0 = pack; int n = engine.words; words = new long[n + 2]; bits = new long[n]; numbers = new long[n][]; sets = new boolean[n]; int[] at = {0}; for (Shape s : shapes) sets(s, at);
    for (TLCState t : kept) { long[] w = engine.all(t); if (w == null || !pack.fits(w, 1)) continue; long[] r = new long[pack.total]; store.row(w, r); fresh(r, 0); starts.add(r); }
  }
  private void sets(Shape s, int[] at) { if (s.kind == Shape.SEQ) at[0]++; if (s.kind == Shape.SEQ || s.kind == Shape.FCN) { for (Shape p : s.parts) sets(p, at); return; } int n = s.words(); if (s.kind == Shape.SET) Arrays.fill(sets, at[0], at[0] + n, true); at[0] += n; }
  /** Whether a row has something new in one of its words. */
  private boolean fresh(long[] l, int p) {
    long[] w = words; pack0.unpack(l, p, w, 1); boolean some = false;
    for (int i = 0; i < bits.length; i++) {
      long x = w[1 + i]; if (sets[i]) { if ((x & ~bits[i]) != 0) { bits[i] |= x; some = true; } continue; }
      long[] s = numbers[i]; if (s == null) s = numbers[i] = new long[8]; int k = (int) (x ^ x >>> 9 ^ x >>> 32) & 511; if ((s[k >> 6] >>> k & 1) == 0) { s[k >> 6] |= 1L << k; some = true; }
    }
    return some;
  }
  /** What comes by an action where the code asks. True if something of it has no place. */
  private boolean behind(int action, long why, long[] row) {
    int[] v = vain.computeIfAbsent((long) action << 32 | why, k -> new int[1]); if (v[0] >= 3) return false; v[0]++; boolean some = false;
    for (TLCState t : engine.ahead.next(action, store.state(row))) if (add(t)) { v[0] = 0; some = true; kept.add(t); engine.ahead.walk(t, BEHIND, this::add); }
    return some;
  }
  private boolean add(TLCState t) {
    long[] w = engine.all(t); if (w != null) { if (pack.fits(w, 1)) return false; pack = pack.with(w, 1); return true; }
    if (!engine.join(shapes, t)) return false; found.add(t); return true;
  }
}
