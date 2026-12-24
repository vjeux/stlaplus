import java.util.*; import java.util.stream.*;
/** The order in which sorting and sorted collections call a comparator. TreeMap is another kind of tree here, so its lines may differ. */
public class Sorting {
  static StringBuilder b; static int n;
  static final class K implements Comparable<K> { final int k, id; K(int k, int id) { this.k = k; this.id = id; } public int compareTo(K o) { note(this, o); return Integer.compare(k, o.k); } public boolean equals(Object o) { return o instanceof K && ((K) o).k == k; } public int hashCode() { return k; } public String toString() { return k + "." + id; } }
  static void note(K a, K o) { n++; if (n < 60) b.append(' ').append(a.k + "." + a.id).append('<').append(o.k + "." + o.id); }
  static int cmp(K a, K o) { note(a, o); return Integer.compare(a.k, o.k); }
  static void show(String what, Object r) { System.out.println(what + " n=" + n + " h=" + (b + " " + r).hashCode() + " " + r + " :" + b); b = new StringBuilder(); n = 0; }
  public static void main(String[] a) {
    b = new StringBuilder(); Random r = new Random(7);
    for (int len = 0; len < 90; len += len < 12 ? 1 : 7) for (int kind = 0; kind < 6; kind++) {
      K[] v = new K[len]; for (int i = 0; i < len; i++) v[i] = new K(kind == 0 ? i : kind == 1 ? -i : kind == 2 ? r.nextInt(3) : kind == 3 ? r.nextInt(1000) : kind == 4 ? (i < len / 2 ? i : i - len / 2) : i % 7, i);
      String w = len + "/" + kind + " ";
      K[] c = v.clone(); Arrays.sort(c); show(w + "Arrays.sort", Arrays.hashCode(c) + "" + Arrays.asList(c).subList(0, Math.min(8, len)));
      c = v.clone(); Arrays.sort(c, Sorting::cmp); show(w + "Arrays.sort cmp", Arrays.asList(c).subList(0, Math.min(8, len)));
      List<K> l = new ArrayList<>(Arrays.asList(v)); Collections.sort(l); show(w + "Collections.sort", l.subList(0, Math.min(8, len)));
      l = new LinkedList<>(Arrays.asList(v)); l.sort(Sorting::cmp); show(w + "List.sort", l.subList(0, Math.min(8, len)));
      show(w + "stream sorted", Arrays.stream(v).sorted().limit(8).collect(Collectors.toList()));
      TreeMap<K, Integer> m = new TreeMap<>(); for (K k : v) m.put(k, k.id); show(w + "TreeMap put", m.size());
      for (K k : v) if (k.id % 3 == 0) { m.get(k); m.containsKey(k); } show(w + "TreeMap get", m.size());
      for (K k : v) if (k.id % 3 == 1) m.remove(k); show(w + "TreeMap remove", m.size());
      if (len > 0) { m.floorKey(v[0]); m.ceilingKey(v[0]); m.higherEntry(v[0]); m.lowerEntry(v[0]); show(w + "TreeMap near", m.size()); }
      for (Iterator<K> i = m.keySet().iterator(); i.hasNext(); ) if (i.next().k % 2 == 0) i.remove(); show(w + "TreeMap iterator", m.size());
      TreeSet<K> t = new TreeSet<>(Sorting::cmp); t.addAll(Arrays.asList(v)); show(w + "TreeSet addAll", t.size());
      TreeSet<K> t2 = new TreeSet<>(Arrays.asList(v)); show(w + "TreeSet new", t2.size());
      TreeMap<K, Integer> m2 = new TreeMap<>(m); show(w + "TreeMap copy", m2.size());
      m2.putAll(new TreeMap<>(m)); show(w + "TreeMap putAll", m2.size());
      for (K k : v) m.putIfAbsent(k, 1); show(w + "putIfAbsent", m.size()); for (K k : v) m.computeIfAbsent(k, q -> 2); show(w + "computeIfAbsent", m.size()); for (K k : v) m.merge(k, 5, Integer::sum); show(w + "merge", m.values().stream().mapToInt(x -> x).sum());
      if (m.size() > 1) { show(w + "subMap", m.subMap(m.firstKey(), m.lastKey()).size()); show(w + "headMap", m.headMap(m.lastKey()).size()); show(w + "tailMap", m.tailMap(m.firstKey()).size()); show(w + "descending", m.descendingMap().size()); m.pollFirstEntry(); m.pollLastEntry(); show(w + "poll", m.size()); }
      c = v.clone(); Arrays.sort(c); b = new StringBuilder(); n = 0; for (K k : v) Arrays.binarySearch(c, k); show(w + "binarySearch", 0);
      l = Arrays.asList(v); if (len > 0) { show(w + "min", Collections.min(l)); show(w + "max", Collections.max(l)); show(w + "stream min", l.stream().min(Sorting::cmp).get()); show(w + "stream max", l.stream().max(Sorting::cmp).get()); }
      PriorityQueue<K> q = new PriorityQueue<>(); for (K k : v) q.add(k); show(w + "PriorityQueue add", q.peek()); while (!q.isEmpty()) q.poll(); show(w + "PriorityQueue poll", 0);
      q = new PriorityQueue<>(l); show(w + "PriorityQueue new", q.peek());
      Set<K> d = Arrays.stream(v).distinct().collect(Collectors.toCollection(TreeSet::new)); show(w + "collect", d.size());
      Map<K, List<K>> g = Arrays.stream(v).collect(Collectors.groupingBy(k -> k, TreeMap::new, Collectors.toList())); show(w + "grouping", g.size());
    }
  }
}
