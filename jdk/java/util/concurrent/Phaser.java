package java.util.concurrent;

public class Phaser {
  private int parties, arrived, phase;
  private boolean over;
  public Phaser() { this(0); }
  public Phaser(int n) { if (n < 0 || n > 0xffff) throw new IllegalArgumentException("Illegal number of parties"); parties = n; }
  private int now() { return over ? phase | Integer.MIN_VALUE : phase; }
  protected boolean onAdvance(int phase, int parties) { return parties == 0; }
  public int register() { return bulkRegister(1); }
  public synchronized int bulkRegister(int n) { if (n < 0) throw new IllegalArgumentException(); if (!over) parties += n; return now(); }
  private int arrive(boolean leave) {
    if (over) return now();
    int p = phase;
    if (++arrived > parties) { arrived--; throw new IllegalStateException("Attempted arrival of unregistered party for " + this); }
    if (leave) { parties--; arrived--; }
    if (arrived == parties) { if (onAdvance(p, parties)) over = true; phase = p + 1 & Integer.MAX_VALUE; arrived = 0; notifyAll(); }
    return p;
  }
  public synchronized int arrive() { return arrive(false); }
  public synchronized int arriveAndDeregister() { return arrive(true); }
  public synchronized int arriveAndAwaitAdvance() { int p = arrive(false); return p < 0 ? p : awaitAdvance(p); }
  public synchronized int awaitAdvance(int p) { if (p < 0) return p; boolean stopped = false; while (phase == p && !over) try { wait(); } catch (InterruptedException e) { stopped = true; } if (stopped) Thread.currentThread().interrupt(); return now(); }
  public synchronized void forceTermination() { over = true; notifyAll(); }
  public synchronized boolean isTerminated() { return over; }
  public synchronized int getPhase() { return now(); }
  public synchronized int getRegisteredParties() { return parties; }
  public synchronized int getArrivedParties() { return arrived; }
  public synchronized int getUnarrivedParties() { return parties - arrived; }
}
