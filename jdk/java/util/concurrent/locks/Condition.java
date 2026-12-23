package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;

public interface Condition {
  void await() throws InterruptedException;
  boolean await(long n, TimeUnit u) throws InterruptedException;
  long awaitNanos(long n) throws InterruptedException;
  void signal();
  void signalAll();
}
