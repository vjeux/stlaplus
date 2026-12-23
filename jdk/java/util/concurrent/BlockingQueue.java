package java.util.concurrent;

import java.util.*;

public interface BlockingQueue<E> extends Queue<E> {
  void put(E e) throws InterruptedException;
  boolean offer(E e, long n, TimeUnit u) throws InterruptedException;
  E take() throws InterruptedException;
  E poll(long n, TimeUnit u) throws InterruptedException;
  int remainingCapacity();
  int drainTo(Collection<? super E> c);
  int drainTo(Collection<? super E> c, int max);
}
