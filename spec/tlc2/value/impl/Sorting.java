package tlc2.value.impl;

import tlc2.TLCGlobals;

/**
 * Puts the members of a set in order with fewer comparisons than TLC, and with the same result. TLC takes one member after the other and looks for its place among those before it, by halves. So a list that is in order already takes as many comparisons as any other one, and one that isn't
 * gets moved around in memory.
 *
 * What TLC compares can be noticed: a comparison sorts the parts of a value that nobody has sorted yet, and it fails if two values can't be compared. So this only takes values for which that can't happen, see {@link Itself}, and none if there can be three of which two can't be compared though each of them can be compared
 * with the third one, see `Filled.apart`. If a comparison fails, TLC does it in its own way, and fails with its own text. Of equal members, the first one stays, as in TLC.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `set`, `merge_sort` and `by_size` in src/value.blood.
 */
final class Sorting {
  private Sorting() { }
  /** For fewer members TLC's way takes no longer. */
  private static final int LEAST = 8;
  /** How many members there are now, in order; 0 if TLC has to do it, and then nothing has changed. */
  static int sort(final Value[] l, final int n) {
    if (Value.coverage || Foreign.any) return 0; if (l[0] instanceof SetOfFcnsValue) return sizes(l, n) ? n : 0;
    if (n < LEAST || Filled.apart || Filled.types() != 1) return 0; for (int i = 0; i < n; i++) if (!Itself.clear(l[i])) return 0;
    try {
      int i = 1; while (i < n && Among.order(l[i - 1], l[i]) < 0) i++; if (i == n) return n;
      final Value[] a = new Value[n], b = new Value[n]; System.arraycopy(l, 0, a, 0, n); merge(a, 0, n, b);
      int k = 1; for (i = 1; i < n; i++) if (Among.order(a[k - 1], a[i]) != 0) a[k++] = a[i]; System.arraycopy(a, 0, l, 0, k); return k;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return 0; }
  }
  /** Sorts `n` values from `p` on. Equal ones stay in the order that they have. */
  private static void merge(final Value[] a, final int p, final int n, final Value[] b) {
    if (n <= 8) { for (int i = p + 1; i < p + n; i++) { final Value x = a[i]; int j = i - 1; while (j >= p && Among.order(a[j], x) > 0) { a[j + 1] = a[j]; j--; } a[j + 1] = x; } return; }
    final int h = n / 2; merge(a, p, h, b); merge(a, p + h, n - h, b); if (Among.order(a[p + h - 1], a[p + h]) <= 0) return;
    System.arraycopy(a, p, b, 0, h); int i = 0, j = p + h, k = p; final int end = p + n; while (i < h && j < end) a[k++] = Among.order(b[i], a[j]) <= 0 ? b[i++] : a[j++]; while (i < h) a[k++] = b[i++];
  }
  private static final int MOST = 64;
  /**
   * Sets of functions whose sizes alone tell their order, as [1..n -> S] for several n. TLC lists all of their functions to compare them. It fails if one has more than `TLCGlobals.setBound`, so such a one is up to TLC. All else that a list could change is there already: the arguments and the values are sorted.
   */
  private static boolean sizes(final Value[] l, final int n) {
    if (n > MOST) return false; final int[] size = new int[n];
    for (int i = 0; i < n; i++) {
      if (!(l[i] instanceof SetOfFcnsValue)) return false; final SetOfFcnsValue f = (SetOfFcnsValue) l[i]; final int d = members(f.domain), r = members(f.range); if (d < 0 || r < 2) return false;
      long c = 1; for (int k = 0; k < d; k++) if ((c *= r) > TLCGlobals.setBound) return false; size[i] = (int) c;
    }
    final Value[] a = new Value[n]; System.arraycopy(l, 0, a, 0, n);
    for (int i = 1; i < n; i++) { final Value x = a[i]; final int s = size[i]; int j = i - 1; while (j >= 0 && size[j] > s) { a[j + 1] = a[j]; size[j + 1] = size[j]; j--; } if (j >= 0 && size[j] == s) return false; a[j + 1] = x; size[j + 1] = s; }
    System.arraycopy(a, 0, l, 0, n); return true;
  }
  /** How many members a sorted list or an interval has; -1 for any other set. */
  private static int members(final Value v) { return !(v instanceof SetEnumValue || v instanceof IntervalValue) || !Itself.clear(v) ? -1 : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.size() : (int) Math.max(0, (long) ((IntervalValue) v).high - ((IntervalValue) v).low + 1); }
}
