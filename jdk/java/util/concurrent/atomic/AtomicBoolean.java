package java.util.concurrent.atomic;

import java.io.Raw;

public class AtomicBoolean implements java.io.Serializable {
  private volatile int value; // the first field, so it is word 1
  public AtomicBoolean() {}
  public AtomicBoolean(boolean b) { value = b ? 1 : 0; }
  public final boolean get() { return value != 0; }
  public final void set(boolean b) { value = b ? 1 : 0; }
  public final void lazySet(boolean b) { set(b); }
  public final boolean compareAndSet(boolean a, boolean b) { return Raw.cas(this, 1, a ? 1 : 0, b ? 1 : 0); }
  public final boolean weakCompareAndSet(boolean a, boolean b) { return compareAndSet(a, b); }
  public final boolean getAndSet(boolean b) { while (true) { boolean o = get(); if (compareAndSet(o, b)) return o; } }
  @Override public String toString() { return String.valueOf(get()); }
}
