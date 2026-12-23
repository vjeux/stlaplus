import java.util.*;
import java.util.function.*;

/** Endless recursion ends in StackOverflowError, whatever the methods on the way look like. */
public class Deep {
  interface Node { int size(); Object self(); }
  static final class Loop implements Node { Node next; public int size() { return next.size(); } public Object self() { return next.self(); } }
  static class A { A other; A get() { return other.get(); } }
  static class B extends A { @Override A get() { return super.other.get(); } }
  static int down(int n) { return down(n + 1) + 1; }
  static int even(int n) { return odd(n); }
  static int odd(int n) { return even(n); }
  static Object list(List<Object> l, int n) { List<Object> k = new ArrayList<>(l); k.add(n); return list(k.subList(0, 1), n + 1); }
  static void nothing() { nothing(); }
  static long mixed(String s, int i) { return i % 2 == 0 ? mixed(s + i % 10, i + 1) : mixed(s.substring(1), i + 1); }

  static void t(String name, Runnable r) {
    for (int i = 0; i < 2; i++) try { r.run(); System.out.println(name + " returned"); } catch (StackOverflowError e) { System.out.println(name + " overflows, " + e.getMessage()); }
  }
  public static void main(String[] args) throws Exception {
    Loop l = new Loop(); l.next = l;
    A a = new A(); B b = new B(); a.other = b; b.other = a;
    Supplier<Object>[] s = new Supplier[1]; s[0] = () -> s[0].get();
    Map<Object, Object> m = new HashMap<>(); m.put("m", m);
    List<Object> self = new ArrayList<>(); self.add(self);
    Runnable all = () -> {
      t("down", () -> down(0));
      t("even", () -> even(0));
      t("size", () -> l.size());
      t("self", () -> l.self());
      t("get", () -> a.get());
      t("list", () -> list(List.of(1), 0));
      t("nothing", () -> nothing());
      t("mixed", () -> mixed("abc", 0));
      t("lambda", () -> s[0].get());
      t("hash", () -> { List<Object> x = new ArrayList<>(); x.add(x); x.hashCode(); });
      t("map", () -> { Map<Object, Object> x = new HashMap<>(); x.put("a", x); x.hashCode(); });
    };
    all.run();
    Thread t = new Thread(all); t.start(); t.join();
    System.out.println(m + " " + self);
  }
}
