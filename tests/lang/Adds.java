import java.util.*;
/** `addAll` from sets of all kinds, also into themselves, and when somebody changes the source meanwhile. The same with Java and with the port. */
public class Adds {
  static class Own extends HashSet<Integer> { final Set<Integer> other; final int at, what; int k; Own(Set<Integer> o, int a, int w) { other = o; at = a; what = w; } @Override public boolean add(Integer i) { if (++k == at) switch (what) { case 0: other.add(99); break; case 1: other.remove(i); break; case 2: other.clear(); break; case 3: other.remove(i + 1); break; case 4: other.add(i); break; default: other.remove(i); other.add(i); } return super.add(i); } }
  public static void main(String[] a) {
    Random r = new Random(5); int n = 0; for (int k = 0; k < 20000; k++) {
      Set<Integer> s = k % 3 == 0 ? new LinkedHashSet<>() : k % 7 == 1 ? new TreeSet<>() : new HashSet<>(); for (int m = r.nextInt(k % 50 == 0 ? 200 : 9); m > 0; m--) s.add(r.nextInt(k % 2 == 0 ? 20 : 100000));
      int what = r.nextInt(8), at = 1 + r.nextInt(5); HashSet<Integer> t = what < 6 ? new Own(s, at, what) : new HashSet<>(); String o; try { o = String.valueOf(t.addAll(s)); } catch (RuntimeException e) { o = e.getClass().getSimpleName(); } n += t.size();
      if (k % 20 == 0 || o.length() > 5) System.out.println(k + " " + what + " " + at + " " + o + " " + t + " " + s); }
    HashSet<Integer> x = new HashSet<>(List.of(3, 1, 2)); System.out.println(x.addAll(x) + " " + x + " " + n); try { x.addAll(null); } catch (NullPointerException e) { System.out.println("null"); } System.out.println(new HashSet<Integer>().addAll(new HashSet<>()) + " " + new HashSet<>(Collections.emptySet()).addAll(Collections.emptySet()));
  }
}
