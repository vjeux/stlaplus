package java.lang;

public class ThreadGroup implements Thread.UncaughtExceptionHandler {
  static final ThreadGroup MAIN = new ThreadGroup("main");
  private final String name;
  public ThreadGroup(String name) { this.name = name; }
  public ThreadGroup(ThreadGroup parent, String name) { this(name); }
  public final String getName() { return name; }
  public void uncaughtException(Thread t, Throwable e) {
    Thread.UncaughtExceptionHandler h = Thread.getDefaultUncaughtExceptionHandler();
    if (h != null) h.uncaughtException(t, e);
    else { System.err.print("Exception in thread \"" + t.getName() + "\" "); e.printStackTrace(System.err); }
  }
}
