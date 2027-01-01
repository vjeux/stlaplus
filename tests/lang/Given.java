import java.util.*;
import java.util.function.*;
/** What a collection asks another one that it gets all elements of, and in which order: a constructor and `addAll`. The same with Java and with the port. */
public class Given {
  /** Says what it is asked. `what` = 1: `toArray` has nothing. 2: it grows while somebody goes through it. */
  static class Source extends ArrayList<Integer> {
    final int what; boolean on = true;
    Source(int w, Integer... a) { super(Arrays.asList(a)); what = w; }
    void say(String s) { if (on) System.out.print(" " + s); }
    void grow() { if (what == 2) { on = false; add(5); on = true; } }
    @Override public int size() { say("size"); return super.size(); }
    @Override public Iterator<Integer> iterator() { say("iterator"); return super.iterator(); }
    @Override public Object[] toArray() { say("toArray"); return what == 1 ? null : super.toArray(); }
    @Override public void forEach(Consumer<? super Integer> f) { say("forEach"); super.forEach(x -> { grow(); f.accept(x); }); }
  }
  static void show(String n, Function<Collection<Integer>, Object> f, Collection<Integer> c) {
    System.out.print(n + ":"); String o;
    try { o = String.valueOf(f.apply(c)); } catch (NullPointerException e) { o = c == null ? e.getMessage() : "null"; } catch (RuntimeException e) { o = e.toString(); }
    System.out.println(" " + o);
  }
  static Object added(Collection<Integer> to, Collection<Integer> c) { boolean r = to.addAll(c); return r + " " + to; }
  public static void main(String[] a) {
    Map<String, Function<Collection<Integer>, Object>> l = new LinkedHashMap<>();
    l.put("new ArrayDeque", ArrayDeque::new); l.put("new TreeSet", TreeSet::new); l.put("new LinkedList", LinkedList::new); l.put("new ArrayList", ArrayList::new); l.put("new HashSet", HashSet::new);
    l.put("new LinkedHashSet", LinkedHashSet::new); l.put("new PriorityQueue", PriorityQueue::new); l.put("new Vector", Vector::new);
    for (Integer[] had : new Integer[][] {{}, {7, 8}}) {
      List<Integer> h = Arrays.asList(had); String s = had.length == 0 ? "" : " with something";
      l.put("ArrayDeque" + s, c -> added(new ArrayDeque<>(h), c)); l.put("TreeSet" + s, c -> added(new TreeSet<>(h), c)); l.put("LinkedList" + s, c -> added(new LinkedList<>(h), c)); l.put("ArrayList" + s, c -> added(new ArrayList<>(h), c));
      l.put("HashSet" + s, c -> added(new HashSet<>(h), c)); l.put("LinkedHashSet" + s, c -> added(new LinkedHashSet<>(h), c)); l.put("PriorityQueue" + s, c -> added(new PriorityQueue<>(h), c)); l.put("Vector" + s, c -> added(new Vector<>(h), c));
    }
    for (int i = -1; i < 4; i++) { int k = i; l.put("LinkedList at " + i, c -> { List<Integer> t = new LinkedList<>(List.of(7, 8)); return t.addAll(k, c) + " " + t; }); l.put("ArrayList at " + i, c -> { List<Integer> t = new ArrayList<>(List.of(7, 8)); return t.addAll(k, c) + " " + t; }); }
    for (int w = 0; w < 3; w++) for (Integer[] v : new Integer[][] {{}, {3, 1, 2, 1}}) for (String n : l.keySet()) show(w + " " + v.length + " " + n, l.get(n), new Source(w, v));
    for (String n : List.of("HashSet", "LinkedHashSet", "TreeSet", "ArrayDeque")) show("null, " + n, l.get(n), null);
    LinkedList<Integer> t = new LinkedList<>(List.of(1, 2, 3)); System.out.println(t.addAll(1, t) + " " + t + " " + t.addAll(t) + " " + t);
    HashSet<Integer> s = new HashSet<>(List.of(1, 2, 3)); System.out.println(s.addAll(s) + " " + s);
    for (int n = 0; n < 40; n++) {
      ArrayDeque<Integer> d = new ArrayDeque<>(), g = new ArrayDeque<>(), h = new ArrayDeque<>(); for (int i = 1; i <= n; i++) { if (i % 3 == 0) { d.addFirst(i); g.addFirst(i); } else { d.addLast(i); g.addLast(i); } h.add(i); }
      show("into itself", c -> added(d, c), d); System.out.println(d); int[] k = {0};
      show("the first ones go", c -> { g.forEach(x -> { k[0] += x == null ? 1000 : x; if (k[0] % 2 == 0) g.pollFirst(); }); return k[0] + " " + g; }, g);
      show("one comes behind", c -> { h.forEach(x -> { if (x == 2) h.add(9); }); return h; }, h); System.out.println(h);
    }
  }
}
