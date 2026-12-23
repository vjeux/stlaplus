package java.util.concurrent;

public class ArrayBlockingQueue<E> extends LinkedBlockingQueue<E> {
  public ArrayBlockingQueue(int cap) { super(cap); }
  public ArrayBlockingQueue(int cap, boolean fair) { super(cap); }
}
