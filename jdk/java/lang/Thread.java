package java.lang;

import java.util.HashMap;
import java.util.Map;

public class Thread implements Runnable {
  public static final int MIN_PRIORITY = 1, NORM_PRIORITY = 5, MAX_PRIORITY = 10;
  public enum State { NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED }
  public interface UncaughtExceptionHandler { void uncaughtException(Thread t, Throwable e); }

  private static int names;
  private static long ids = 1;
  private static UncaughtExceptionHandler dflt;

  private volatile String name;
  private final Runnable target;
  private final long id;
  private boolean daemon;
  private int priority = NORM_PRIORITY;
  private volatile int state;       // 0 new, 1 running, 2 finished
  private volatile boolean interrupted;
  private volatile int slot;        // the runtime's number for the running thread
  private UncaughtExceptionHandler handler;
  private ClassLoader loader;
  Map<ThreadLocal<?>, Object> locals;
  Held held;

  private static synchronized String nextName() { return "Thread-" + names++; }
  private static synchronized long nextId() { return ids++; }
  public Thread() { this(null, null, nextName()); }
  public Thread(Runnable r) { this(null, r, nextName()); }
  public Thread(String name) { this(null, null, name); }
  public Thread(Runnable r, String name) { this(null, r, name); }
  public Thread(ThreadGroup g, Runnable r) { this(g, r, nextName()); }
  public Thread(ThreadGroup g, String name) { this(g, null, name); }
  public Thread(ThreadGroup g, Runnable r, String name) { this(g, r, name, 0); }
  public Thread(ThreadGroup g, Runnable r, String name, long stackSize) {
    if (name == null) throw new NullPointerException("'name' is null");
    this.name = name;
    target = r;
    id = nextId();
    Thread parent = currentThread();
    daemon = parent != null && parent.daemon;
  }
  /** The object for the thread that runs `main`. */
  static Thread first() { Thread t = new Thread(null, null, "main"); t.state = 1; t.slot = 1; return t; }

  @Fx("vm th") public static native Thread currentThread();
  /** Starts the thread; answers false if there are too many. */
  @Fx("gc") private native boolean start0(boolean daemon);
  @Fx("gc") private static native void sleep0(long nanos);
  /** Waits until only daemon threads are left. */
  @Fx("gc") static native void awaitUsers();
  @Fx("vm th") private static native void wake(int slot);
  @Fx("gc") private static native void yield0();
  @Fx("vm th") private static native boolean holds(Object o);

  public void start() {
    synchronized (this) {
      if (state != 0) throw new IllegalThreadStateException();
      state = 1;
    }
    if (!start0(daemon)) { state = 0; throw new OutOfMemoryError("unable to create native thread: possibly out of memory or process/resource limits reached"); }
  }
  public void run() { if (target != null) target.run(); }
  /** What a new thread runs. */
  final void main(int slot) {
    this.slot = slot;
    try { run(); } catch (Throwable e) { uncaught(e); }
    synchronized (this) { state = 2; this.slot = 0; locals = null; held = null; notifyAll(); }
  }
  final void uncaught(Throwable e) { try { getUncaughtExceptionHandler().uncaughtException(this, e); } catch (Throwable t) { } }

  public final void join() throws InterruptedException { join(0); }
  public final synchronized void join(long ms) throws InterruptedException {
    if (ms < 0) throw new IllegalArgumentException("timeout value is negative");
    if (ms == 0) { while (state == 1) wait(0); return; }
    long end = System.nanoTime() + ms * 1000000;
    while (state == 1) { long left = (end - System.nanoTime() + 999999) / 1000000; if (left <= 0) break; wait(left); }
  }
  public static void sleep(long ms) throws InterruptedException {
    if (ms < 0) throw new IllegalArgumentException("timeout value is negative");
    if (interrupted()) throw new InterruptedException("sleep interrupted");
    sleep0(ms > Long.MAX_VALUE / 1000000 ? Long.MAX_VALUE : ms * 1000000);
    if (interrupted()) throw new InterruptedException("sleep interrupted");
  }
  public static void sleep(long ms, int nanos) throws InterruptedException { sleep(nanos > 0 ? ms + 1 : ms); }
  public static void yield() { yield0(); }
  public static void onSpinWait() { yield0(); }
  public void interrupt() { interrupted = true; int s = slot; if (s != 0) wake(s); }
  public static boolean interrupted() { Thread t = currentThread(); boolean r = t.interrupted; if (r) t.interrupted = false; return r; }
  public boolean isInterrupted() { return interrupted; }
  public final boolean isAlive() { return state == 1; }
  public static boolean holdsLock(Object o) { if (o == null) throw new NullPointerException(); return holds(o); }

  public final String getName() { return name; }
  public final synchronized void setName(String n) { if (n == null) throw new NullPointerException("name cannot be null"); name = n; }
  public long getId() { return id; }
  public final long threadId() { return id; }
  public final boolean isDaemon() { return daemon; }
  public final void setDaemon(boolean d) { if (isAlive()) throw new IllegalThreadStateException(); daemon = d; }
  public final int getPriority() { return priority; }
  public final void setPriority(int p) { if (p < 1 || p > 10) throw new IllegalArgumentException(); priority = p; }
  public final ThreadGroup getThreadGroup() { return ThreadGroup.MAIN; }
  /** Why the thread waits: 0 it does not, 1 to enter a monitor, 2 for a notification, 3 it sleeps, 4 for a notification or some time. */
  @Fx("vm") private static native int waits(int slot);
  public State getState() {
    int s = slot;
    if (state != 1 || s == 0) return state == 0 ? State.NEW : state == 1 ? State.RUNNABLE : State.TERMINATED;
    switch (waits(s)) { case 1: return State.BLOCKED; case 2: return State.WAITING; case 3: case 4: return State.TIMED_WAITING; default: return State.RUNNABLE; }
  }
  public StackTraceElement[] getStackTrace() { return new StackTraceElement[0]; }
  public static void dumpStack() { new Exception("Stack trace").printStackTrace(); }
  public ClassLoader getContextClassLoader() { return loader == null ? ClassLoader.getSystemClassLoader() : loader; }
  public void setContextClassLoader(ClassLoader l) { loader = l; }
  public UncaughtExceptionHandler getUncaughtExceptionHandler() { return handler != null ? handler : ThreadGroup.MAIN; }
  public void setUncaughtExceptionHandler(UncaughtExceptionHandler h) { handler = h; }
  public static UncaughtExceptionHandler getDefaultUncaughtExceptionHandler() { return dflt; }
  public static void setDefaultUncaughtExceptionHandler(UncaughtExceptionHandler h) { dflt = h; }
  public static Map<Thread, StackTraceElement[]> getAllStackTraces() { return new HashMap<>(); }
  public String toString() { return "Thread[#" + id + "," + name + "," + priority + ",main]"; }
}
