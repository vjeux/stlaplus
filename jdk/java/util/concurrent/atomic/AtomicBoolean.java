package java.util.concurrent.atomic;

public class AtomicBoolean implements java.io.Serializable {
  private final AtomicInteger v;
  public AtomicBoolean() { this(false); }
  public AtomicBoolean(boolean b) { v = new AtomicInteger(b ? 1 : 0); }
  public final boolean get() { return v.get() != 0; }
  public final void set(boolean b) { v.set(b ? 1 : 0); }
  public final void lazySet(boolean b) { set(b); }
  public final boolean compareAndSet(boolean a, boolean b) { return v.compareAndSet(a ? 1 : 0, b ? 1 : 0); }
  public final boolean getAndSet(boolean b) { return v.getAndSet(b ? 1 : 0) != 0; }
  public String toString() { return String.valueOf(get()); }
}
