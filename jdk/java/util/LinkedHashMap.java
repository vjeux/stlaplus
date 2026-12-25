package java.util;

public class LinkedHashMap<K, V> extends HashMap<K, V> implements Map<K, V> {
  static final class Linked<K, V> extends Node<K, V> {
    Linked<K, V> before, after;
    Linked(int h, K k, V v, Node<K, V> next) { super(h, k, v, next); }
  }
  Linked<K, V> head, tail;
  private final boolean accessOrder;

  public LinkedHashMap() { accessOrder = false; }
  public LinkedHashMap(int cap) { super(cap); accessOrder = false; }
  public LinkedHashMap(int cap, float load) { super(cap, load); accessOrder = false; }
  public LinkedHashMap(int cap, float load, boolean access) { super(cap, load); accessOrder = access; }
  public LinkedHashMap(Map<? extends K, ? extends V> m) { accessOrder = false; fill(m); }

  boolean trees() { return false; }
  private void link(Linked<K, V> e) { e.before = tail; e.after = null; if (tail == null) head = e; else tail.after = e; tail = e; }
  private void unlink(Linked<K, V> e) {
    if (e.before == null) head = e.after; else e.before.after = e.after;
    if (e.after == null) tail = e.before; else e.after.before = e.before;
  }
  Node<K, V> make(int h, K k, V v, Node<K, V> next) { Linked<K, V> e = new Linked<>(h, k, v, next); link(e); return e; }
  void touched(Node<K, V> e) { if (accessOrder && tail != e) { unlink((Linked<K, V>) e); link((Linked<K, V>) e); modCount++; } }
  void added() { if (head != null && removeEldestEntry(head)) drop(head.hash, head.key, null, false); }
  void dropped(Node<K, V> e) { unlink((Linked<K, V>) e); }
  protected boolean removeEldestEntry(Map.Entry<K, V> eldest) { return false; }
  public void clear() { super.clear(); head = tail = null; }
  public boolean containsValue(Object value) { for (Linked<K, V> e = head; e != null; e = e.after) if (Objects.equals(value, e.value)) return true; return false; }
  public Object clone() { LinkedHashMap<K, V> m = new LinkedHashMap<>(16, loadFactor, accessOrder); m.threshold = 0; m.fill(this); return m; }
  Iterator<Entry<K, V>> entries() {
    return new Iterator<Entry<K, V>>() {
      private Linked<K, V> next = head, last;
      private int expected = modCount;
      public boolean hasNext() { return next != null; }
      public Entry<K, V> next() {
        if (modCount != expected) throw new ConcurrentModificationException();
        if (next == null) throw new NoSuchElementException();
        last = next;
        next = last.after;
        return last;
      }
      public void remove() {
        if (last == null) throw new IllegalStateException();
        if (modCount != expected) throw new ConcurrentModificationException();
        drop(last.hash, last.key, null, false);
        last = null;
        expected = modCount;
      }
    };
  }
}
