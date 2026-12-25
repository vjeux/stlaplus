import java.util.*; import java.util.concurrent.*; import java.util.function.*;
/**
 * Random operations on the maps of the library, with keys that often have the same hash code, so that Java makes trees of the bins. It prints a number for each map after each round: what all the
 * operations have answered, and the order of the entries after each of them. `java Maps SEEDS FROM`, with Java and with the port. With `-Dshow=SEED` it prints everything of one round.
 * Keys that Java cannot compare get different hash codes: otherwise it orders them by the numbers of the objects, and those are different in each run.
 */
public class Maps {
  static class K { final int v, h; K(int v, int h) { this.v = v; this.h = h; } public int hashCode() { return h; } public boolean equals(Object o) { return o instanceof K k && k.v == v; } public String toString() { return "k" + v; } }
  static class C extends K implements Comparable<C> { C(int v, int h) { super(v, h); } public int compareTo(C o) { return Integer.compare(v * 31 % 2003, o.v * 31 % 2003); } }
  static class D extends C { D(int v, int h) { super(v, h); } } // compares, but says so for C only
  static class R extends K implements Comparable { R(int v, int h) { super(v, h); } public int compareTo(Object o) { return Integer.compare(v, ((R) o).v); } }
  static String s(Callable<Object> c) { try { return String.valueOf(c.call()); } catch (Throwable e) { return e.getClass().getName(); } }
  static Object op(Map<Object, Integer> m, int op, Object k, int v, Object[] ks, long seed) throws Exception {
    switch (op) {
      case 0: case 1: case 2: case 3: case 4: case 5: return m.put(k, v); case 6: return m.putIfAbsent(k, v); case 7: case 8: case 9: return m.remove(k); case 10: return m.get(k);
      case 11: return m.computeIfAbsent(k, x -> v % 3 == 0 ? null : v); case 12: return m.computeIfPresent(k, (x, y) -> v % 2 == 0 ? null : v); case 13: return m.compute(k, (x, y) -> y == null ? v % 4 == 0 ? null : v : y % 3 == 0 ? null : y + 1);
      case 14: return m.merge(k, v, (x, y) -> (x + y) % 3 == 0 ? null : x + y); case 15: return m.replace(k, v); case 16: return m.remove(k, v % 5); case 17: return m.replace(k, v % 5, v);
      case 18: { int n = 0, q = v % 7 + 2; for (Iterator<?> i = m.keySet().iterator(); i.hasNext(); ) { i.next(); if (++n % q == 0) i.remove(); } return n; }
      case 19: { Map<Object, Integer> x = new LinkedHashMap<>(); for (int i = 0; i < v % 40; i++) x.put(ks[(v * 7 + i * 13) % ks.length], i); m.putAll(x); return null; }
      case 20: if (v % 9 != 0) return m.containsKey(k); m.clear(); return null; case 21: return m.entrySet().removeIf(e -> e.getValue() % (v % 6 + 2) == 1); case 22: return m.containsValue(v); case 23: { m.replaceAll((x, y) -> y ^ 1); return null; }
      case 24: { int n = 0; for (var e : m.entrySet()) if (n++ % 3 == 0) e.setValue(v + n); return n; } case 25: return m.values().remove(v); case 26: return m.keySet().retainAll(Arrays.asList(ks).subList(v % (ks.length / 2), ks.length)); default: return m.getOrDefault(k, v); } }
  public static void main(String[] a) throws Exception { long seeds = Long.parseLong(a[0]), from = a.length > 1 ? Long.parseLong(a[1]) : 0; long show = Long.getLong("show", -1);
    for (long seed = from; seed < from + seeds; seed++) { Random r = new Random(seed); int range = new int[] {12, 40, 200, 1500}[r.nextInt(4)], hashes = new int[] {1, 2, 5, 40, 1000}[r.nextInt(5)], step = new int[] {1, 64, 1024, 65536}[r.nextInt(4)], kind = r.nextInt(6), cap = r.nextInt(3) == 0 ? r.nextInt(200) : -1, n = 100 + r.nextInt(1200);
      Object[] ks = new Object[range]; for (int i = 0; i < range; i++) { int h = kind == 1 || kind == 4 ? i * (step > 1024 ? 1024 : step) : r.nextInt(hashes) * step; ks[i] = kind == 0 ? new C(i, h) : kind == 1 ? new R(i, h) : kind == 2 ? (Object) (i * step) : kind == 3 ? strings(i) : kind == 4 ? (i % 3 == 0 ? new D(i, h) : new C(i, h)) : i % 2 == 0 ? new C(i, h) : (Object) h; }
      List<Map<Object, Integer>> x = new ArrayList<>();
      x.add(cap < 0 ? new HashMap<>() : new HashMap<>(cap));
      x.add(cap < 0 ? new ConcurrentHashMap<>() : new ConcurrentHashMap<>(cap));
      x.add(new LinkedHashMap<>(16, 0.75f, seed % 2 == 0));
      x.add(cap < 0 ? new WeakHashMap<>() : new WeakHashMap<>(cap));
      if (kind == 0 || kind == 2 || kind == 3) { x.add(new TreeMap<>()); x.add(new ConcurrentSkipListMap<>()); }
      int focus = r.nextInt(3);
      long[] sum = new long[x.size()];
      for (int i = 0; i < n; i++) {
        int o = focus == 0 ? r.nextInt(28) : focus == 1 ? r.nextInt(12) : r.nextInt(4) == 0 ? r.nextInt(18) : 0, v = r.nextInt(1000);
        Object k = ks[r.nextInt(range)];
        for (int m = 0; m < sum.length; m++) {
          Map<Object, Integer> p = x.get(m);
          String s = s(() -> op(p, o, k, v, ks, 0)) + " " + p.size() + " " + p;
          sum[m] = sum[m] * 1000003 + s.hashCode();
          if (seed == show) System.out.println(p.getClass().getSimpleName() + " " + o + " " + k + " " + v + ": " + s);
        }
      }
      for (int m = 0; m < sum.length; m++) System.out.println(seed + " " + x.get(m).getClass().getSimpleName() + " " + Long.toHexString(sum[m]));
    }
  }
  static String strings(int i) { StringBuilder b = new StringBuilder(); for (int k = 0; k < 11; k++) b.append((i >> k & 1) == 0 ? "Aa" : "BB"); return b.toString(); }
}
