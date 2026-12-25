import java.util.*; import java.util.concurrent.*; import java.util.function.*;
/**
 * Random operations on sorted maps and sets with their views and iterators, and on queues; some comparators contradict themselves. It prints a number for each round, which also depends on what
 * the comparators are asked. `java Sorted SEEDS FROM`, with Java (`-XX:-OmitStackTraceInFastThrow`) and with the port. With `-Dshow=SEED` it prints everything of one round.
 */
public class Sorted {
  static String s(Callable<Object> c) { try { return String.valueOf(c.call()); } catch (Throwable e) { return e.getClass().getName() + ": " + e.getMessage(); } }
  static StringBuilder calls = new StringBuilder(); static final long SHOW = Long.getLong("show", -1);
  static Comparator<Integer> order(int k) { switch (k) { case 0: return null; case 1: return Comparator.reverseOrder(); case 2: return (x, y) -> { calls.append(x).append('<').append(y).append(' '); return Integer.compare(x % 17, y % 17); }; case 3: return (x, y) -> { calls.append(x).append('?').append(y).append(' '); int h = x * 31 + y * 17; return h % 7 == 0 ? 0 : h % 3 - 1; }; case 4: return (x, y) -> { calls.append(x).append(':').append(y).append(' '); return x - y > 50 ? -1 : Integer.compare(x, y); }; default: return Comparator.naturalOrder(); } }
  static Object op(NavigableMap<Integer, Integer> m, int op, int a, int b, int v) { boolean x = (v & 1) == 0, y = (v & 2) == 0; switch (op) {
    case 0: case 1: case 2: case 3: return m.put(a, v); case 4: return m.remove(a); case 5: return m.get(a); case 6: return m.floorKey(a) + " " + m.ceilingEntry(a) + " " + m.lowerEntry(a) + " " + m.higherKey(a); case 7: return m.firstEntry() + " " + m.lastEntry(); case 8: return m.firstKey() + " " + m.lastKey();
    case 9: return m.pollFirstEntry(); case 10: return m.pollLastEntry(); case 11: { int n = 0; StringBuilder r = new StringBuilder(); for (Iterator<Map.Entry<Integer, Integer>> i = m.entrySet().iterator(); i.hasNext(); ) { r.append(i.next()).append(' '); if (n++ % (v % 4 + 1) == 0) i.remove(); } return r; }
    case 12: { StringBuilder r = new StringBuilder(); int n = 0; for (Iterator<Integer> i = m.descendingKeySet().iterator(); i.hasNext(); ) { r.append(i.next()).append(' '); if (n++ % (v % 3 + 1) == 0) i.remove(); } return r; } case 13: { m.clear(); return m; } case 14: return m.navigableKeySet().descendingSet() + " " + m.keySet().size() + " " + m.values();
    case 15: return m.entrySet().contains(Map.entry(a, v)) + " " + m.entrySet().remove(Map.entry(a, b)); case 16: { TreeMap<Integer, Integer> t = new TreeMap<>(m.comparator()); for (int i = 0; i < v % 30; i++) t.put(a + i * 3, i); m.putAll(t); return null; }
    case 17: return m.comparator() == null; case 18: return m.keySet().retainAll(List.of(a, b, v)); case 19: return m.navigableKeySet().removeIf(k -> k % 3 == 0); case 20: return m.merge(a, v, Integer::sum); case 21: return m.computeIfAbsent(a, k -> v % 3 == 0 ? null : v); case 22: { m.replaceAll((k, w) -> w + 1); return null; } case 23: return m.compute(a, (k, w) -> w == null ? v : null);
    case 24: { int n = 0; for (int k : m.keySet()) if (n++ == v % 5) m.remove(k); return n; } case 25: return m.containsKey(null); case 26: return m.put(null, v); case 27: return m.hashCode() + " " + m.equals(new TreeMap<>(m)); case 28: return m.pollFirstEntry() + " " + m.isEmpty(); default: return m.getOrDefault(b, a) + " " + m.putIfAbsent(b, a); } }
  static NavigableMap<Integer, Integer> view(NavigableMap<Integer, Integer> m, int[] c) { switch (c[0] % 8) { case 0: return m.headMap(c[1], c[3] % 2 == 0); case 1: return m.tailMap(c[1], c[3] % 2 == 0); case 2: case 3: return m.subMap(c[1], c[3] % 2 == 0, c[2], c[3] % 3 == 0); case 4: return m.descendingMap(); case 5: return (NavigableMap<Integer, Integer>) m.tailMap(c[1]); case 6: return (NavigableMap<Integer, Integer>) m.headMap(c[2]); default: return (NavigableMap<Integer, Integer>) m.subMap(c[1], c[2]); } }
  static <T> void iterate(StringBuilder b, Iterator<T> i, int v) { int n = 0; while (i.hasNext()) { b.append(i.next()).append(' '); if (n++ % (v % 4 + 1) == 0) i.remove(); } }
  static Object qop(Queue<Integer> q, int op, int a, int v) { switch (op) { case 0: case 1: case 2: case 3: return q.add(a); case 4: return q.poll(); case 5: return q.remove(a); case 6: return q.removeIf(x -> x % (v % 5 + 2) == 0); case 7: { StringBuilder b = new StringBuilder(); iterate(b, q.iterator(), v); return b; } case 8: return q.removeAll(List.of(a, v, a + 1)); case 9: return q.retainAll(new ArrayList<>(q).subList(0, q.size() * 3 / 4)); case 10: return q.peek() + " " + q.contains(a) + " " + q.size(); case 11: return q.addAll(List.of(a, v, a, 5)); case 12: { for (int x : q) if (x % 3 == v % 3) q.remove(x); return null; } case 13: if (v % 7 == 0) q.clear(); return null; default: return Arrays.toString(q.toArray()); } }
  static Object sop(NavigableSet<Integer> q, int op, int a, int b, int v) { boolean x = v % 2 == 0, y = v % 3 == 0; switch (op) { case 0: case 1: case 2: case 3: return q.add(a); case 4: return q.remove(a); case 5: return q.pollFirst() + " " + q.pollLast(); case 6: return q.headSet(a, x) + " " + q.tailSet(a, y) + " " + q.descendingSet(); case 7: return q.subSet(a, x, b, y).pollFirst(); case 8: { q.subSet(a, b).clear(); return null; } case 9: return q.descendingSet().remove(a); case 10: { StringBuilder s = new StringBuilder(); iterate(s, q.descendingIterator(), v); return s; } case 11: return q.floor(a) + " " + q.ceiling(a) + " " + q.lower(a) + " " + q.higher(a); case 12: { TreeSet<Integer> t = new TreeSet<>(q.comparator()); for (int i = 0; i < v % 20; i++) t.add(a + i); return q.addAll(t); } case 13: return q.first() + " " + q.last(); case 14: if (v % 5 == 0) q.clear(); return null; default: return q.containsAll(List.of(a, b)) + " " + q.removeAll(List.of(a, b, v)); } }
  static long sum;
  static void say(long seed, String s) { sum = sum * 1000003 + s.hashCode(); if (seed == SHOW) System.out.println(s); }
  @SuppressWarnings("unchecked") public static void main(String[] z) {
    for (long seeds = Long.parseLong(z[0]), from = Long.parseLong(z[1]), seed = from; seed < from + seeds; seed++) {
      long at = seed;
      Random r = new Random(seed);
      int kind = r.nextInt(6), range = new int[] {8, 40, 300}[r.nextInt(3)], n = 40 + r.nextInt(400);
      boolean skip = r.nextInt(4) == 0 && kind != 2 && kind != 3 && kind != 4;
      Comparator<Integer> c = order(kind);
      NavigableMap<Integer, Integer> p = skip ? new ConcurrentSkipListMap<>(c) : new TreeMap<>(c), pv = p;
      sum = 0;
      for (int i = 0; i < n; i++) {
        int o = r.nextInt(30), a = r.nextInt(range), b = r.nextInt(range), v = r.nextInt(1000);
        calls.setLength(0);
        if (r.nextInt(12) == 0) {
          int[] w = {r.nextInt(8), a, b, v};
          NavigableMap<Integer, Integer> on = r.nextInt(3) == 0 ? p : pv;
          Object[] x = new Object[1];
          String s = s(() -> { x[0] = view(on, w); return x[0] + " " + p; });
          if (x[0] != null) pv = (NavigableMap<Integer, Integer>) x[0];
          say(at, "view " + Arrays.toString(w) + " " + s + (skip ? "" : " " + calls));
          continue;
        }
        NavigableMap<Integer, Integer> on = r.nextBoolean() ? p : pv;
        String s = s(() -> op(on, o, a, b, v)) + " " + s(() -> on.size() + " " + p);
        say(at, o + " " + a + " " + b + " " + v + " " + s + (skip ? "" : " " + calls));
      }
      long map = sum;
      sum = 0;
      Queue<Integer> q = new PriorityQueue<>(c);
      for (int i = 0; i < n; i++) { int o = r.nextInt(15), e = r.nextInt(range), v = r.nextInt(1000); calls.setLength(0); say(at, o + " " + e + " " + v + " " + s(() -> qop(q, o, e, v)) + " " + q + " " + calls); }
      long queue = sum;
      sum = 0;
      NavigableSet<Integer> t = new TreeSet<>(c);
      for (int i = 0; i < n; i++) { int o = r.nextInt(16), e = r.nextInt(range), f = r.nextInt(range), v = r.nextInt(1000); calls.setLength(0); say(at, o + " " + e + " " + f + " " + v + " " + s(() -> sop(t, o, e, f, v)) + " " + t + " " + calls); }
      System.out.println(seed + " order " + kind + (skip ? ", skip list" : "") + ": map " + Long.toHexString(map) + ", queue " + Long.toHexString(queue) + ", set " + Long.toHexString(sum));
    }
  }
}
