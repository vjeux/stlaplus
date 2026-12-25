package java.util;

public class Timer {
  private static int names;
  private final PriorityQueue<TimerTask> q = new PriorityQueue<>((a, b) -> Long.compare(a.next, b.next));
  private boolean over;
  private static synchronized String name() { return "Timer-" + names++; }
  public Timer() { this(name(), false); }
  public Timer(boolean daemon) { this(name(), daemon); }
  public Timer(String name) { this(name, false); }
  public Timer(String name, boolean daemon) { Thread t = new Thread(() -> loop(), name); t.setDaemon(daemon); t.start(); }
  private void loop() {
    try {
      while (true) {
        TimerTask t;
        synchronized (this) {
          while (q.isEmpty() && !over) wait();
          if (q.isEmpty()) return;
          t = q.peek();
          long now = System.currentTimeMillis();
          if (t.gone) { q.poll(); continue; }
          if (t.next > now) { wait(t.next - now); continue; }
          q.poll();
          if (t.period == 0) t.gone = true; else { t.next = t.fixed ? t.next + t.period : now + t.period; q.add(t); }
        }
        t.run();
      }
    } catch (InterruptedException e) { } finally { synchronized (this) { over = true; q.clear(); } }
  }
  private synchronized void add(TimerTask t, long at, long period, boolean fixed) {
    if (at < 0) throw new IllegalArgumentException("Illegal execution time.");
    if (over) throw new IllegalStateException("Timer already cancelled.");
    if (t.used) throw new IllegalStateException("Task already scheduled or cancelled");
    t.used = true; t.next = at; t.period = period; t.fixed = fixed;
    q.add(t);
    notify();
  }
  public void schedule(TimerTask task, long delay) { if (delay < 0) throw new IllegalArgumentException("Negative delay."); add(task, System.currentTimeMillis() + delay, 0, false); }
  public void schedule(TimerTask task, Date time) { add(task, time.getTime(), 0, false); }
  public void schedule(TimerTask task, long delay, long period) { if (delay < 0) throw new IllegalArgumentException("Negative delay."); if (period <= 0) throw new IllegalArgumentException("Non-positive period."); add(task, System.currentTimeMillis() + delay, period, false); }
  public void scheduleAtFixedRate(TimerTask task, long delay, long period) { if (delay < 0) throw new IllegalArgumentException("Negative delay."); if (period <= 0) throw new IllegalArgumentException("Non-positive period."); add(task, System.currentTimeMillis() + delay, period, true); }
  public synchronized void cancel() { over = true; q.clear(); notify(); }
}
