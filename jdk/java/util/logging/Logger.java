package java.util.logging;

import java.util.*;

/** Logs to the error stream, like Java's default configuration. */
public class Logger {
  public static final String GLOBAL_LOGGER_NAME = "global";
  private static final Map<String, Logger> ALL = new HashMap<>();
  private final String name;
  private Level level = Level.INFO;
  protected Logger(String n) { name = n; }
  public static synchronized Logger getLogger(String n) { return ALL.computeIfAbsent(n, k -> new Logger(k)); }
  public static Logger getGlobal() { return getLogger(GLOBAL_LOGGER_NAME); }
  public static Logger getAnonymousLogger() { return new Logger(null); }
  public String getName() { return name; }
  public Level getLevel() { return level; }
  public void setLevel(Level l) { level = l == null ? Level.INFO : l; }
  public boolean isLoggable(Level l) { return l.intValue() >= level.intValue() && level != Level.OFF; }
  public void setUseParentHandlers(boolean b) {}
  public void log(Level l, String m) { print(l, m, null); }
  public void log(Level l, String m, Object a) { log(l, m, new Object[] {a}); }
  public void log(Level l, String m, Object[] a) { if (isLoggable(l)) print(l, m != null && m.indexOf("{0") >= 0 ? java.text.MessageFormat.format(m, a) : m, null); }
  public void log(Level l, String m, Throwable t) { print(l, m, t); }
  private void print(Level l, String m, Throwable t) {
    // The console shows INFO and above.
    if (!isLoggable(l) || l.intValue() < 800) return;
    synchronized (Logger.class) { System.err.println(new java.text.SimpleDateFormat("MMM dd, yyyy h:mm:ss a").format(new Date()) + " " + name + "\n" + l + ": " + m); if (t != null) t.printStackTrace(); }
  }
  public void severe(String m) { log(Level.SEVERE, m); }
  public void warning(String m) { log(Level.WARNING, m); }
  public void info(String m) { log(Level.INFO, m); }
  public void fine(String m) { log(Level.FINE, m); }
  public void finer(String m) { log(Level.FINER, m); }
  public void finest(String m) { log(Level.FINEST, m); }
}
