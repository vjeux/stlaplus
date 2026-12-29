package java.lang.ref;

/** Always empty: nobody hears that something was collected. A program that waits for that, such as Z3's Java side, then frees everything at its end. */
public class ReferenceQueue<T> {
  public ReferenceQueue() { }
  public Reference<? extends T> poll() { return null; }
}
