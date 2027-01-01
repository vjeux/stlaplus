import java.io.*;
import java.util.*;

/**
 * Sets SEED ROUNDS: random things with `HashSet` and `LinkedHashSet`: empty ones and filled ones, iterators that were made before the set changed, copies, sets that were written and read again. Prints a number for each round that depends on every answer, on the order of the
 * elements, on each exception, and on how often the library asks an element for its hash code. Run it with `java` and with the port, and compare.
 */
public class Sets {
  static long h; static int asked; static void say(Object o) { String s = String.valueOf(o); for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i); h = h * 1000003 + 7; }
  /** Many of them have the same hash code. */
  static final class Key implements Serializable { final int k; Key(int k) { this.k = k; } public int hashCode() { asked++; return k % 5; } public boolean equals(Object o) { return o instanceof Key && ((Key) o).k == k; } public String toString() { return "k" + k; } }
  static Object key(Random r) { int k = r.nextInt(12); return k == 0 ? null : r.nextBoolean() ? new Key(k) : (Object) ("s" + k); }
  @SuppressWarnings("unchecked") static Set<Object> make(Random r, Set<Object> old) {
    switch (r.nextInt(8)) { case 0: return new HashSet<>(4); case 1: return new HashSet<>(3, 0.5f); case 2: return new LinkedHashSet<>(); case 3: return new HashSet<>(old); case 4: return new LinkedHashSet<>(old); default: return new HashSet<>(); }
  }
  static void step(Random r, List<Set<Object>> sets, List<Iterator<Object>> its) throws Exception {
    int i = r.nextInt(sets.size()); Set<Object> s = sets.get(i), t = sets.get(r.nextInt(sets.size())); Object k = key(r);
    switch (r.nextInt(22)) {
      case 0: case 1: case 2: say(s.add(k)); break;
      case 3: say(s.remove(k)); break;
      case 4: say(s.contains(k)); break;
      case 5: say(s.size()); say(s.isEmpty()); break;
      case 6: if (r.nextInt(3) == 0) s.clear(); break;
      case 7: say(s); break;
      case 8: say(s.equals(t)); say(s.hashCode() == t.hashCode()); break;
      case 9: say(s.containsAll(t)); break;
      case 10: say(s.addAll(t)); break;
      case 11: say(s.removeAll(t)); break;
      case 12: say(s.retainAll(t)); break;
      case 13: say(Arrays.toString(s.toArray())); break;
      case 14: its.set(r.nextInt(its.size()), s.iterator()); break;
      case 15: case 16: { Iterator<Object> x = its.get(r.nextInt(its.size())); say(x.hasNext()); say(x.next()); break; }
      case 17: its.get(r.nextInt(its.size())).remove(); break;
      case 18: sets.set(i, make(r, t)); break;
      case 19: @SuppressWarnings("unchecked") Set<Object> c = (Set<Object>) ((HashSet<Object>) s).clone(); sets.set(r.nextInt(sets.size()), c); say(c.getClass()); break;
      case 20: { ByteArrayOutputStream b = new ByteArrayOutputStream(); try (ObjectOutputStream o = new ObjectOutputStream(b)) { o.writeObject(s); } say(Arrays.hashCode(b.toByteArray())); @SuppressWarnings("unchecked") Set<Object> d = (Set<Object>) new ObjectInputStream(new ByteArrayInputStream(b.toByteArray())).readObject(); sets.set(r.nextInt(sets.size()), d); say(d); break; }
      case 21: say(s.removeIf(x -> x instanceof Key && ((Key) x).k % 3 == 0)); long[] n = {0}; s.forEach(x -> n[0] = n[0] * 3 + String.valueOf(x).length()); say(n[0]); say(s.stream().filter(x -> x != null).count()); break;
    }
  }
  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[0]); int rounds = Integer.parseInt(a[1]);
    for (int n = 0; n < rounds; n++) {
      Random r = new Random((seed * 1000003L + n) * 0x9E3779B97F4A7C15L); h = 0; asked = 0; List<Set<Object>> sets = new ArrayList<>(); List<Iterator<Object>> its = new ArrayList<>(); for (int i = 0; i < 4; i++) { sets.add(new HashSet<>()); its.add(sets.get(i).iterator()); }
      for (int i = 0; i < 60; i++) { try { step(r, sets, its); } catch (ConcurrentModificationException | NoSuchElementException | IllegalStateException e) { say(e.getClass()); say(e.getMessage()); } say(asked); }
      System.out.println(n + " " + h + " " + sets);
    }
  }
}
