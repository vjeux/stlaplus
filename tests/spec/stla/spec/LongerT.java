package stla.spec;

import java.util.*;

/**
 * LongerT LIBRARY SEED COUNT: rows that get a layout with places for more forms ({@link Rows#longer}, {@link Pack.Longer}), against rows that are written again one by one. Random layouts of numbers and values, with a view, with a key and without either; some rows have lost the words that are not compared,
 * some of those from the beginning keep them, some are holes; one change after the other, until each form has a place, with more rows between them. All of a row has to be the same as if it had been packed for the new layout: its words, its hash, the row that it came from, and the table. And the bytes that count have to be those
 * that are there. With STLA_LEND=N in the environment there is not enough memory in some rounds: then nothing may have changed.
 */
public final class LongerT {
  private static Random r; private static final int PART = 1 << 13; private static long none, given, widened, late, changes, all, thins, inPlace, slow;
  private static void same(boolean b, String s) { if (!b) throw new IllegalStateException(s); }
  /** One state: a number has 3 bits or more, and a value is a class with a form that can be another one. */
  private static long[] state(boolean[] any, int[] group, boolean[] odd, int n) {
    long[] w = new long[any.length + 2]; for (int i = 0; i < any.length; i++) { if (!any[i]) { w[i + 1] = r.nextInt(200); continue; } int c = 1 + r.nextInt(1 + n), f = odd[group[i]] && r.nextInt(3) == 0 ? 1 + r.nextInt(1 << 20) : c; w[i + 1] = (long) f << 32 | c; } w[any.length + 1] = r.nextInt(1 << 30); return w;
  }
  public static void main(String[] a) {
    System.load(a[0]); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) { r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); round(k); }
    System.out.println(count + " rounds, " + changes + " changes of " + all + " rows are the same, " + inPlace + " of them with as many words as before, " + thins + " with rows that have only what is compared, " + none + " without memory, " + late + " of these at the change itself, " + slow + " layouts that can't get longer; in use " + Blocks.used());
    same(Blocks.used() == 0, "memory that nobody has given back: " + Blocks.used()); boolean little = System.getenv("STLA_LEND") != null; same(changes > count / (little ? 8 : 2) && inPlace > 0 && thins > 0 && slow > 0 && widened > 0 && given > 0 && little == late > 0, "a case that never came up");
  }
  /** A number has 32 bits, the name of a string 8 as long as no larger one comes. */
  private static int number() { return r.nextBoolean() ? Shape.INT : Shape.STR; }
  private static void round(int k) {
    int vars = 2 + r.nextInt(6); List<Shape> l = new ArrayList<>(); boolean[] in = new boolean[vars];
    for (int i = 0; i < vars; i++) { int z = r.nextInt(4); in[i] = r.nextInt(3) > 0; Shape one = new Shape(z == 0 ? number() : Shape.ANY); if (z < 2) { l.add(one); continue; } Shape s = new Shape(Shape.FCN); s.form = z == 2 ? V.TUPLE : V.RECORD; s.parts = new Shape[1 + r.nextInt(z == 2 ? 12 : 4)]; for (int j = 0; j < s.parts.length; j++) s.parts[j] = new Shape(r.nextInt(3) == 0 ? number() : Shape.ANY); l.add(s); }
    in[r.nextInt(vars)] = true; Shape[] shapes = l.toArray(new Shape[0]); int words = 0; for (Shape s : shapes) words += s.words(); boolean keyed = r.nextInt(5) == 0; Front front = keyed || r.nextInt(3) == 0 ? null : Front.of(shapes, in);
    boolean[] any = new boolean[words]; Pack p = Pack.of(shapes, new Pack.Seen(words), keyed, front); for (int i = 0; i < words; i++) any[i] = p.any(i);
    // The first state has small numbers, so they get 8 bits, and values that are the first ones of their classes.
    Pack.Seen none = new Pack.Seen(words); long[] zero = new long[words + 2]; for (int i = 0; i < words; i++) zero[i + 1] = any[i] ? 0x100000001L : 0; none.add(zero, 1); p = Pack.of(shapes, none, keyed, front);
    // Which kinds of words get other forms from now on. Those that are alike get their places together.
    int[] group = new int[words]; for (int i = 0; i < words; i++) group[i] = i; boolean[] odd = new boolean[words]; int size = 0, most = r.nextInt(k % 40 == 0 ? 60000 : 3000), fat = r.nextInt(4) == 0 ? r.nextInt(500) : 0, thin = fat; List<long[]> had = new ArrayList<>(); List<Integer> from = new ArrayList<>();
    Rows a = Rows.of(p.total, p.width, 1 << 13, 1L << 32); long places = 1 << 13; if (a == null) { LongerT.none++; return; }
    for (int step = 0; step < 5; step++) {
      int more = r.nextInt(most / 3 + 2); if (!a.room(size + more + r.nextInt(2000))) { LongerT.none++; break; } if (size + more > places / 2) { long z = places; while (size + more > z / 2) z *= 2; if (!a.larger(z, (f, n, t, h) -> { for (long q = 0; q < n; q++) { long x = Machine.get(f + 8 * q); if (x != 0) Rows.enter(t, 1L << 64 - h, h, x, x); } })) { LongerT.none++; break; } places = z; }
      for (int i = 0; i < more; i++) {
        long[] w = null, row = new long[p.total]; int parent = r.nextInt(20) == 0 ? Crew.HOLE : size == 0 ? -1 : r.nextInt(size);
        if (parent != Crew.HOLE) { do w = state(any, group, odd, size); while (!p.fits(w, 1)); same(p.pack(w, 1, row, 0), "a row without a place"); a.put(size, row, 0); long h = p.hash(row, 0); a.enter(h, h & 0xffffffff00000000L | size + 1); }
        a.from(size, parent); had.add(w); from.add(parent); size++;
      }
      if (r.nextInt(2) == 0 && size > 0 && thin < size) { int to = Math.max(thin, r.nextInt(size)); if (to > thin) { a.less(Math.max(thin, fat), to); thin = to; } }
      int g = r.nextInt(words); for (int i = 0; i < words; i++) if (any[i] && (i == g || r.nextInt(12) == 0)) odd[i] = true; long[] x; boolean wide = r.nextInt(12) == 0; int tries = 0; Pack q; do { x = state(any, group, odd, 1); if (wide) x[1 + r.nextInt(words)] = 0x700000007L << r.nextInt(3); q = r.nextInt(9) == 0 ? p.placed() : p.with(x, 1); } while (q == p && ++tries < 20);
      // The same with more room for a name: that is another place for everything behind it.
      long[] y = x.clone(); int t = r.nextInt(words); if (!any[t] && p.bits[t] == 8) { y[t + 1] = 256 + r.nextInt(1 << 20); widened++; same(!p.longer(p.with(y, 1)), "a layout with more bits for a word counts as a longer one"); }
      if (!p.longer(q)) { slow++; same(q.width != p.width || !Arrays.equals(q.bits, p.bits) || !Arrays.equals(q.low, p.low), "a layout with other forms only, that somebody could not make longer"); break; }
      same(q.width == p.width && q.body == p.body && Arrays.equals(q.word, p.word) && Arrays.equals(q.shift, p.shift), "words that are compared stand elsewhere"); boolean cut = thin > fat; int lo = cut ? fat : 0, hi = cut ? thin : 0;
      long before = Blocks.used(); Pack.Longer m = new Pack.Longer(p, q); long[] u = new long[Rows.SOME * p.width], v = new long[Rows.SOME * (p.total - p.width)]; Rows o = a; int rests = p.total - p.width, writes[] = {0};
      Rows b = a.longer(q.total, size, lo, hi, (i, n, to) -> { o.keys(i, n, u); if (rests > 0) o.rest(i, n, v); m.write(u, v, n, to); writes[0] += n; }); if (b == null) { LongerT.none++; late++; same(Blocks.used() == before, "bytes that count after nothing has changed"); check(a, p, had, from, size, lo, hi); break; }
      same(writes[0] == size - Math.max(0, Math.min(size, hi) - lo), "rows that nobody needs were written: " + writes[0] + " of " + size + ", without " + lo + " to " + hi); if (q.total == p.total) inPlace++; a = b; p = q; changes++; all += size; if (cut) thins++; check(a, p, had, from, size, lo, hi);
      long want = Blocks.units(a.rooms() * 8 * p.width) + Blocks.units(a.rooms() * 4) + Blocks.units(places * 8) + (p.total == p.width ? 0 : Blocks.units(a.rooms() * 8 * (p.total - p.width))) - a.gone(); same(Blocks.used() == want, "bytes that count: " + Blocks.used() + ", in use " + want);
    }
    // As when the store hands over: the rows go piece by piece, and what has gone before must not go again.
    if (a.rooms() >= PART) { given++; for (int i = 0; i + PART <= a.rooms(); i += PART) a.drop(i, i + PART); }
    a.leave(); same(Blocks.used() == 0, "bytes that count after all has gone: " + Blocks.used());
  }
  /** Each row has to be what the new layout makes of its state, and the table has to find it. */
  private static void check(Rows a, Pack p, List<long[]> had, List<Integer> from, int size, int lo, int hi) {
    long[] w = new long[p.total], x = new long[p.total];
    for (int k = 0; k < size; k++) {
      same(a.from(k) == from.get(k), "another row that it came from"); if (had.get(k) == null) continue; same(p.pack(had.get(k), 1, w, 0), "a state without a place"); boolean thin = k >= lo && k < hi; if (thin) a.key(k, x, 0); else a.get(k, x, 0);
      for (int j = 0; j < (thin ? p.width : p.total); j++) same(w[j] == x[j], "another word " + j + " of " + p.total + " in row " + k + " of " + size + ", compared are " + p.width);
      long h = p.hash(w, 0), y; boolean found = false; for (long q = a.start(h); (y = a.place(q)) != 0 && !found; q = a.next(q)) found = (int) y - 1 == k; same(found, "a row that nobody finds: " + k);
    }
  }
}
