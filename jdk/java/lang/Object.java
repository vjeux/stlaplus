package java.lang;

public class Object {
  public Object() {}
  @Fx("gc io") public final native Class<?> getClass();
  @Fx("") public native int hashCode();
  public boolean equals(Object obj) { return this == obj; }
  @Fx("gc io") protected native Object clone() throws CloneNotSupportedException;
  public String toString() { return getClass().getName() + "@" + Integer.toHexString(hashCode()); }
  /** Nobody calls it here, except for classes of users that call the one of their superclass. */
  @Deprecated protected void finalize() throws Throwable {}
  @Fx("vm th thr") public final native void notify();
  @Fx("vm th thr") public final native void notifyAll();
  @Fx("vm th thr gc") final native void wait0(long ms) throws InterruptedException;
  public final void wait() throws InterruptedException { wait0(0); }
  public final void wait(long ms) throws InterruptedException {
    if (ms < 0) throw new IllegalArgumentException("timeout value is negative");
    wait0(ms);
  }
  public final void wait(long ms, int nanos) throws InterruptedException {
    if (ms < 0) throw new IllegalArgumentException("timeout value is negative");
    if (nanos < 0 || nanos > 999999) throw new IllegalArgumentException("nanosecond timeout value out of range");
    wait0(nanos > 0 && ms < Long.MAX_VALUE ? ms + 1 : ms);
  }
}
