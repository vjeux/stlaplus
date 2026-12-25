package java.util.concurrent;

public class CyclicBarrier {
  private final int parties;
  private final Runnable action;
  private int count, round;
  private boolean broken;
  public CyclicBarrier(int n) { this(n, null); }
  public CyclicBarrier(int n, Runnable barrierAction) { if (n <= 0) throw new IllegalArgumentException(); parties = count = n; action = barrierAction; }
  private void breakIt() { broken = true; count = parties; round++; notifyAll(); }
  public synchronized int await() throws InterruptedException, BrokenBarrierException {
    if (broken) throw new BrokenBarrierException();
    if (Thread.interrupted()) { breakIt(); throw new InterruptedException(); }
    int i = --count, r = round;
    if (i == 0) {
      boolean ok = false;
      try { if (action != null) action.run(); ok = true; } finally { if (!ok) breakIt(); }
      count = parties;
      round++;
      notifyAll();
      return 0;
    }
    while (round == r) try { wait(); } catch (InterruptedException e) { if (round == r) breakIt(); throw e; }
    if (broken) throw new BrokenBarrierException();
    return i;
  }
  public int getParties() { return parties; }
  public synchronized int getNumberWaiting() { return parties - count; }
  public synchronized boolean isBroken() { return broken; }
  public synchronized void reset() { if (count != parties) breakIt(); broken = false; }
}
