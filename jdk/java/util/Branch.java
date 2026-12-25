package java.util;

/**
 * A node of a red-black tree beside a bin of a hash table. Java makes such trees for bins with many entries, and the entries of the bin change their order with it: so this is needed for the
 * order in which a map lists what it has. The tree is ordered by hash code, then by the keys if they can be compared.
 */
public final class Branch {
  final int hash;
  final Object key;
  public Object node; // the entry of the map
  Branch up, left, right;
  boolean red;
  public Branch(int hash, Object key, Object node) { this.hash = hash; this.key = key; this.node = node; }

  public Branch root() { Branch r = this; while (r.up != null) r = r.up; return r; }
  /** So few entries that the map uses a plain list again. */
  public boolean small() { return right == null || left == null || left.left == null; }

  /** The class of the key if its objects compare with each other, or null. */
  private static Class<?> comparable(Object k) { return k instanceof String ? String.class : k instanceof Comparable && k.getClass().comparesItself() ? k.getClass() : null; }
  @SuppressWarnings("unchecked") private static int order(Class<?> c, Object a, Object b) {
    int d = c == null || b == null || b.getClass() != c ? 0 : ((Comparable<Object>) a).compareTo(b);
    if (d == 0 && a != null && b != null) d = a.getClass().getName().compareTo(b.getClass().getName());
    return d != 0 ? d : System.identityHashCode(a) <= System.identityHashCode(b) ? -1 : 1;
  }
  /** Puts `x` into the tree. Answers the entry below which it now hangs, or null if the tree was empty. */
  public static Branch add(Branch root, Branch x) {
    if (root == null) return null;
    Class<?> c = comparable(x.key);
    for (Branch p = root; ; ) {
      int d = p.hash != x.hash ? p.hash > x.hash ? -1 : 1 : order(c, x.key, p.key);
      Branch n = d <= 0 ? p.left : p.right;
      if (n != null) { p = n; continue; }
      if (d <= 0) p.left = x; else p.right = x;
      x.up = p;
      x.balance();
      return p;
    }
  }
  private void balance() {
    Branch x = this;
    x.red = true;
    while (x.up != null && x.up.red && x.up.up != null) {
      Branch p = x.up, g = p.up;
      boolean l = p == g.left;
      Branch other = l ? g.right : g.left;
      if (other != null && other.red) { p.red = other.red = false; g.red = true; x = g; continue; }
      if (x == (l ? p.right : p.left)) { p.turn(l); p = x; }
      p.red = false;
      g.red = true;
      g.turn(!l);
      break;
    }
    if (x.up == null) x.red = false;
  }
  /** The child on the other side comes up. */
  private void turn(boolean toLeft) {
    Branch c = toLeft ? right : left, p = up;
    if (toLeft) { right = c.left; if (right != null) right.up = this; c.left = this; } else { left = c.right; if (left != null) left.up = this; c.right = this; }
    c.up = p;
    if (p != null) { if (p.left == this) p.left = c; else p.right = c; }
    up = c;
  }
  private void swap(Branch s) {
    // The two change places; each place keeps its color.
    Branch p = up, l = left, r = right, sp = s.up, sr = s.right;
    boolean c = red; red = s.red; s.red = c;
    s.up = p;
    if (p != null) { if (p.left == this) p.left = s; else p.right = s; }
    s.left = l;
    l.up = s;
    if (sp == this) { s.right = this; up = s; } else { s.right = r; r.up = s; up = sp; sp.left = this; }
    left = null;
    right = sr;
    if (sr != null) sr.up = this;
  }
  /** Takes this one out of its tree. Answers the root, or null if nothing is left. */
  public Branch drop() {
    Branch any = left != null ? left : right != null ? right : up;
    if (left != null && right != null) { Branch s = right; while (s.left != null) s = s.left; swap(s); any = s; }
    Branch n = left != null ? left : right;
    if (n != null) {
      n.up = up;
      if (up != null) { if (up.left == this) up.left = n; else up.right = n; }
      if (!red) n.lighten();
    } else {
      if (!red) lighten();
      if (up != null) { if (up.left == this) up.left = null; else up.right = null; }
    }
    up = left = right = null;
    return any == null ? null : any.root();
  }
  /** One black is missing on all ways through this one. */
  private void lighten() {
    Branch x = this;
    while (x.up != null && !x.red) {
      Branch p = x.up;
      boolean l = p.left == x;
      Branch s = l ? p.right : p.left;
      if (s != null && s.red) { s.red = false; p.red = true; p.turn(l); s = l ? p.right : p.left; }
      if (s == null) { x = p; continue; }
      Branch near = l ? s.left : s.right, far = l ? s.right : s.left;
      if ((near == null || !near.red) && (far == null || !far.red)) { s.red = true; x = p; continue; }
      if (far == null || !far.red) { near.red = false; s.red = true; s.turn(!l); s = near; far = l ? s.right : s.left; }
      s.red = p.red;
      p.red = false;
      if (far != null) far.red = false;
      p.turn(l);
      return;
    }
    x.red = false;
  }
}
