package java.util.logging;

import java.util.*;
import java.util.function.Supplier;

/**
 * Logs to the error stream, like Java with its default configuration: one handler at the root shows INFO and above.
 *
 * Java looks at the stack to find out who logs. Here the caller says it: the translator calls the versions of these methods that take a
 * class and a method first.
 */
public class Logger {
  public static final String GLOBAL_LOGGER_NAME = "global";
  private static final Hashtable<String, Logger> ALL = new Hashtable<>();
  private static final Logger ROOT = new Logger("");
  static { ROOT.level = Level.INFO; ALL.put("", ROOT); }
  private final String name;
  private volatile Level level; // null: that of the parent
  private volatile boolean up = true;
  /** So many times a level was set. A new logger has none yet, so it changes nothing for those below it. */ private static volatile int changes;
  /** The level from which on something is shown, and the value of `changes` for which that holds. */ private static final class Known { final int at, from; Known(int a, int f) { at = a; from = f; } }
  private volatile Known known;
  protected Logger(String n) { name = n; }
  public static Logger getLogger(String name) { synchronized (ALL) { Logger l = ALL.get(name); if (l == null) ALL.put(name, l = new Logger(name)); return l; } }
  public static final Logger getGlobal() { return getLogger(GLOBAL_LOGGER_NAME); }
  public static Logger getAnonymousLogger() { return new Logger(null); }
  public String getName() { return name; }
  /** The logger whose name is the longest part of this one's, up to a dot. */
  public Logger getParent() {
    if (this == ROOT) return null;
    if (name != null) for (int i = name.lastIndexOf('.'); i > 0; i = name.lastIndexOf('.', i - 1)) { Logger l = ALL.get(name.substring(0, i)); if (l != null) return l; }
    return ROOT;
  }
  public Level getLevel() { return level; }
  public void setLevel(Level newLevel) { synchronized (ALL) { level = newLevel; changes++; } }
  public boolean getUseParentHandlers() { return up; }
  public void setUseParentHandlers(boolean b) { up = b; }
  public boolean isLoggable(Level level) {
    Known k = known; int now = changes;
    if (k == null || k.at != now) {
      Logger l = this;
      while (l.level == null && l != ROOT) l = l.getParent();
      known = k = new Known(now, l.level == null ? Level.INFO.intValue() : l.level.intValue());
    }
    int v = k.from;
    return level.intValue() >= v && v != Level.OFF.intValue();
  }

  private void print(Level level, String c, String m, String text, Object[] a, Throwable t) {
    if (level.intValue() < Level.INFO.intValue()) return; // the handler
    for (Logger l = this; l != ROOT; l = l.getParent()) if (!l.up) return;
    if (a != null && a.length > 0 && text != null) try { for (int i = text.indexOf('{'); i >= 0 && i < text.length() - 1; i = text.indexOf('{', i + 1)) if (text.charAt(i + 1) >= '0' && text.charAt(i + 1) <= '9') { text = java.text.MessageFormat.format(text, a); break; } } catch (Exception e) { }
    StringBuilder b = new StringBuilder(String.format("%1$tb %1$td, %1$tY %1$tl:%1$tM:%1$tS %1$Tp", new Date())).append(' ').append(c == null ? name : m == null ? c : c + " " + m).append(System.lineSeparator()).append(level.getLocalizedName()).append(": ").append(text);
    if (t != null) { java.io.StringWriter w = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(w, true)); b.append(System.lineSeparator()).append(w); }
    synchronized (ROOT) { System.err.println(b); }
  }
  public void logp(Level level, String sourceClass, String sourceMethod, String msg) { if (isLoggable(level)) print(level, sourceClass, sourceMethod, msg, null, null); }
  public void logp(Level level, String sourceClass, String sourceMethod, Supplier<String> msgSupplier) { if (isLoggable(level)) print(level, sourceClass, sourceMethod, msgSupplier.get(), null, null); }
  public void logp(Level level, String sourceClass, String sourceMethod, String msg, Object param1) { if (isLoggable(level)) print(level, sourceClass, sourceMethod, msg, new Object[] {param1}, null); }
  public void logp(Level level, String sourceClass, String sourceMethod, String msg, Object[] params) { if (isLoggable(level)) print(level, sourceClass, sourceMethod, msg, params, null); }
  public void logp(Level level, String sourceClass, String sourceMethod, String msg, Throwable thrown) { if (isLoggable(level)) print(level, sourceClass, sourceMethod, msg, null, thrown); }

  public void log(Level level, String msg) { logp(level, null, null, msg); }
  public void log(LogRecord record) { log((String) null, null, record); }
  public void log(Level level, Supplier<String> msgSupplier) { logp(level, null, null, msgSupplier); }
  public void log(Level level, String msg, Object param1) { logp(level, null, null, msg, param1); }
  public void log(Level level, String msg, Object[] params) { logp(level, null, null, msg, params); }
  public void log(Level level, String msg, Throwable thrown) { logp(level, null, null, msg, thrown); }
  public void severe(String msg) { log(Level.SEVERE, msg); }
  public void warning(String msg) { log(Level.WARNING, msg); }
  public void info(String msg) { log(Level.INFO, msg); }
  public void config(String msg) { log(Level.CONFIG, msg); }
  public void fine(String msg) { log(Level.FINE, msg); }
  public void finer(String msg) { log(Level.FINER, msg); }
  public void finest(String msg) { log(Level.FINEST, msg); }
  public void severe(Supplier<String> msgSupplier) { log(Level.SEVERE, msgSupplier); }
  public void warning(Supplier<String> msgSupplier) { log(Level.WARNING, msgSupplier); }
  public void info(Supplier<String> msgSupplier) { log(Level.INFO, msgSupplier); }
  public void config(Supplier<String> msgSupplier) { log(Level.CONFIG, msgSupplier); }
  public void fine(Supplier<String> msgSupplier) { log(Level.FINE, msgSupplier); }
  public void finer(Supplier<String> msgSupplier) { log(Level.FINER, msgSupplier); }
  public void finest(Supplier<String> msgSupplier) { log(Level.FINEST, msgSupplier); }

  // The same, with who calls.
  void log(String c, String m, LogRecord r) { if (isLoggable(r.getLevel())) print(r.getLevel(), c, m, r.getMessage(), null, r.getThrown()); }
  void log(String c, String m, Level level, String text) { logp(level, c, m, text); }
  void log(String c, String m, Level level, Supplier<String> text) { logp(level, c, m, text); }
  void log(String c, String m, Level level, String text, Object a) { logp(level, c, m, text, a); }
  void log(String c, String m, Level level, String text, Object[] a) { logp(level, c, m, text, a); }
  void log(String c, String m, Level level, String text, Throwable t) { logp(level, c, m, text, t); }
  void severe(String c, String m, String text) { logp(Level.SEVERE, c, m, text); }
  void warning(String c, String m, String text) { logp(Level.WARNING, c, m, text); }
  void info(String c, String m, String text) { logp(Level.INFO, c, m, text); }
  void config(String c, String m, String text) { logp(Level.CONFIG, c, m, text); }
  void fine(String c, String m, String text) { logp(Level.FINE, c, m, text); }
  void finer(String c, String m, String text) { logp(Level.FINER, c, m, text); }
  void finest(String c, String m, String text) { logp(Level.FINEST, c, m, text); }
  void severe(String c, String m, Supplier<String> text) { logp(Level.SEVERE, c, m, text); }
  void warning(String c, String m, Supplier<String> text) { logp(Level.WARNING, c, m, text); }
  void info(String c, String m, Supplier<String> text) { logp(Level.INFO, c, m, text); }
  void config(String c, String m, Supplier<String> text) { logp(Level.CONFIG, c, m, text); }
  void fine(String c, String m, Supplier<String> text) { logp(Level.FINE, c, m, text); }
  void finer(String c, String m, Supplier<String> text) { logp(Level.FINER, c, m, text); }
  void finest(String c, String m, Supplier<String> text) { logp(Level.FINEST, c, m, text); }
}
