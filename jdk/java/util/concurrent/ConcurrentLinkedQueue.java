package java.util.concurrent;

public class ConcurrentLinkedQueue<E> extends LinkedBlockingQueue<E> {
  public ConcurrentLinkedQueue() {}
  public ConcurrentLinkedQueue(java.util.Collection<? extends E> c) { super(c); }
}
