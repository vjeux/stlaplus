package java.util;

public abstract class TimerTask implements Runnable {
  long next, period;
  boolean fixed, gone, used;
  protected TimerTask() {}
  public abstract void run();
  public boolean cancel() { boolean r = used && !gone; gone = used = true; return r; }
  public long scheduledExecutionTime() { return next; }
}
