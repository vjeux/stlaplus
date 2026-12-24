package java.util;

/**
 * Tim Peters' merge sort for objects, with the numbers that Java uses: runs that are there already are found, short ones are extended
 * to 16 to 32 elements by binary insertion, and merging gallops where one side wins often. It calls the comparator with the same
 * elements in the same order as Java does, which shows if the comparator fails or contradicts itself.
 */
final class Sort {
  private static final int SMALL = 32, GALLOP = 7;
  private final Object[] a;
  private final Comparator<Object> c;
  private int gallop = GALLOP, runs;
  private final int[] base = new int[50], len = new int[50];
  private Sort(Object[] a, Comparator<Object> c) { this.a = a; this.c = c; }

  static void sort(Object[] a, int lo, int hi, Comparator<Object> c) {
    int n = hi - lo;
    if (n < 2) return;
    if (n < SMALL) { insert(a, lo, hi, lo + run(a, lo, hi, c), c); return; }
    Sort s = new Sort(a, c);
    int least = n, odd = 0;
    while (least >= SMALL) { odd |= least & 1; least >>= 1; }
    least += odd;
    while (lo < hi) {
      int k = run(a, lo, hi, c);
      if (k < least) { int m = Math.min(hi - lo, least); insert(a, lo, lo + m, lo + k, c); k = m; }
      s.base[s.runs] = lo;
      s.len[s.runs++] = k;
      s.collapse();
      lo += k;
    }
    while (s.runs > 1) { int i = s.runs - 2; s.merge(i > 0 && s.len[i - 1] < s.len[i + 1] ? i - 1 : i); }
  }

  /** The length of the run at `lo`. One that falls strictly is turned around. */
  private static int run(Object[] a, int lo, int hi, Comparator<Object> c) {
    int i = lo + 1;
    if (i == hi) return 1;
    if (c.compare(a[i++], a[lo]) < 0) {
      while (i < hi && c.compare(a[i], a[i - 1]) < 0) i++;
      for (int x = lo, y = i - 1; x < y; x++, y--) { Object t = a[x]; a[x] = a[y]; a[y] = t; }
    } else while (i < hi && c.compare(a[i], a[i - 1]) >= 0) i++;
    return i - lo;
  }
  /** Puts the elements from `at` on into the sorted part before them. */
  private static void insert(Object[] a, int lo, int hi, int at, Comparator<Object> c) {
    for (at = at == lo ? at + 1 : at; at < hi; at++) {
      Object v = a[at];
      int x = lo, y = at;
      while (x < y) { int m = x + y >>> 1; if (c.compare(v, a[m]) < 0) y = m; else x = m + 1; }
      System.arraycopy(a, x, a, x + 1, at - x);
      a[x] = v;
    }
  }
  /** Merges until each run is longer than the two after it together, and longer than the next one. */
  private void collapse() {
    while (runs > 1) {
      int i = runs - 2;
      if (i > 0 && len[i - 1] <= len[i] + len[i + 1] || i > 1 && len[i - 2] <= len[i - 1] + len[i]) { if (len[i - 1] < len[i + 1]) i--; }
      else if (len[i] > len[i + 1]) return;
      merge(i);
    }
  }
  private void merge(int i) {
    int x = base[i], n = len[i], y = base[i + 1], m = len[i + 1];
    len[i] = n + m;
    if (i == runs - 3) { base[i + 1] = base[i + 2]; len[i + 1] = len[i + 2]; }
    runs--;
    int k = right(a[y], a, x, n, 0);
    x += k;
    n -= k;
    if (n == 0) return;
    m = left(a[x + n - 1], a, y, m, m - 1);
    if (m == 0) return;
    if (n <= m) up(x, n, y, m); else down(x, n, y, m);
  }

  private static int wider(int k, int most) { k = 2 * k + 1; return k <= 0 ? most : k; }
  /** How many of n sorted elements are smaller than v. Looks near `hint` first, in steps that grow. */
  private int left(Object v, Object[] a, int at, int n, int hint) {
    int last = 0, k = 1;
    if (c.compare(v, a[at + hint]) > 0) {
      int most = n - hint;
      while (k < most && c.compare(v, a[at + hint + k]) > 0) { last = k; k = wider(k, most); }
      k = Math.min(k, most);
      last += hint;
      k += hint;
    } else {
      int most = hint + 1;
      while (k < most && c.compare(v, a[at + hint - k]) <= 0) { last = k; k = wider(k, most); }
      k = Math.min(k, most);
      int t = last;
      last = hint - k;
      k = hint - t;
    }
    for (last++; last < k; ) { int m = last + (k - last >>> 1); if (c.compare(v, a[at + m]) > 0) last = m + 1; else k = m; }
    return k;
  }
  /** How many of n sorted elements are not larger than v. */
  private int right(Object v, Object[] a, int at, int n, int hint) {
    int last = 0, k = 1;
    if (c.compare(v, a[at + hint]) < 0) {
      int most = hint + 1;
      while (k < most && c.compare(v, a[at + hint - k]) < 0) { last = k; k = wider(k, most); }
      k = Math.min(k, most);
      int t = last;
      last = hint - k;
      k = hint - t;
    } else {
      int most = n - hint;
      while (k < most && c.compare(v, a[at + hint + k]) >= 0) { last = k; k = wider(k, most); }
      k = Math.min(k, most);
      last += hint;
      k += hint;
    }
    for (last++; last < k; ) { int m = last + (k - last >>> 1); if (c.compare(v, a[at + m]) < 0) k = m; else last = m + 1; }
    return k;
  }

  /** Merges n elements at x with m at y, which follow them, from the front. The first of all is at y, the last one at the end of x. */
  private void up(int x, int n, int y, int m) {
    Object[] a = this.a, t = new Object[n];
    System.arraycopy(a, x, t, 0, n);
    int i = 0, to = x, g = gallop;
    a[to++] = a[y++];
    m--;
    if (m > 0 && n > 1) all: while (true) {
      int p = 0, q = 0;
      do {
        if (c.compare(a[y], t[i]) < 0) { a[to++] = a[y++]; q++; p = 0; if (--m == 0) break all; }
        else { a[to++] = t[i++]; p++; q = 0; if (--n == 1) break all; }
      } while ((p | q) < g);
      do {
        p = right(a[y], t, i, n, 0);
        if (p != 0) { System.arraycopy(t, i, a, to, p); to += p; i += p; n -= p; if (n <= 1) break all; }
        a[to++] = a[y++];
        if (--m == 0) break all;
        q = left(t[i], a, y, m, 0);
        if (q != 0) { System.arraycopy(a, y, a, to, q); to += q; y += q; m -= q; if (m == 0) break all; }
        a[to++] = t[i++];
        if (--n == 1) break all;
        g--;
      } while (p >= GALLOP || q >= GALLOP);
      g = Math.max(g, 0) + 2;
      gallop = g;
    }
    gallop = Math.max(g, 1);
    if (m == 0) { if (n > 0) System.arraycopy(t, i, a, to, n); }
    else if (n == 0) throw new IllegalArgumentException("Comparison method violates its general contract!");
    else { System.arraycopy(a, y, a, to, m); a[to + m] = t[i]; }
  }
  /** The same from the end, with the second run on the side. */
  private void down(int x, int n, int y, int m) {
    Object[] a = this.a, t = new Object[m];
    System.arraycopy(a, y, t, 0, m);
    int i = x + n - 1, j = m - 1, to = y + m - 1, g = gallop;
    a[to--] = a[i--];
    n--;
    if (n > 0 && m > 1) all: while (true) {
      int p = 0, q = 0;
      do {
        if (c.compare(t[j], a[i]) < 0) { a[to--] = a[i--]; p++; q = 0; if (--n == 0) break all; }
        else { a[to--] = t[j--]; q++; p = 0; if (--m == 1) break all; }
      } while ((p | q) < g);
      do {
        p = n - right(t[j], a, x, n, n - 1);
        if (p != 0) { to -= p; i -= p; n -= p; System.arraycopy(a, i + 1, a, to + 1, p); if (n == 0) break all; }
        a[to--] = t[j--];
        if (--m == 1) break all;
        q = m - left(a[i], t, 0, m, m - 1);
        if (q != 0) { to -= q; j -= q; m -= q; System.arraycopy(t, j + 1, a, to + 1, q); if (m <= 1) break all; }
        a[to--] = a[i--];
        if (--n == 0) break all;
        g--;
      } while (p >= GALLOP || q >= GALLOP);
      g = Math.max(g, 0) + 2;
      gallop = g;
    }
    gallop = Math.max(g, 1);
    if (n == 0) { if (m > 0) System.arraycopy(t, 0, a, to - (m - 1), m); }
    else if (m == 0) throw new IllegalArgumentException("Comparison method violates its general contract!");
    else { to -= n; i -= n; System.arraycopy(a, i + 1, a, to + 1, n); a[to] = t[j]; }
  }
}
