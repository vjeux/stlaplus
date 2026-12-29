package ch.qos.logback.classic;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import java.util.ArrayList;
import java.util.List;

/** One name in the log. A message goes to the appenders of this logger and of all above it. */
public final class Logger implements org.slf4j.Logger {
  private final String name;
  private final Logger parent;
  private volatile Level level;
  private volatile List<Appender<ILoggingEvent>> appenders = List.of();

  Logger(String n, Logger p) { name = n; parent = p; }
  void reset() { appenders = List.of(); level = null; }
  public String getName() { return name; }
  public void setLevel(Level l) { level = l; }
  public Level getEffectiveLevel() { for (Logger l = this; l != null; l = l.parent) { Level v = l.level; if (v != null) return v; } return Level.DEBUG; }
  public synchronized void addAppender(Appender<ILoggingEvent> a) { if (appenders.contains(a)) return; List<Appender<ILoggingEvent>> l = new ArrayList<>(appenders); l.add(a); appenders = l; }

  private boolean on(Level l) { return l.levelInt >= getEffectiveLevel().levelInt; }
  private void log(Level v, String msg, Throwable t) { if (on(v)) { ILoggingEvent e = new ILoggingEvent(name, v, msg, t); for (Logger l = this; l != null; l = l.parent) for (Appender<ILoggingEvent> a : l.appenders) a.doAppend(e); } }
  /** With arguments: the last one is no argument if it is a Throwable. */
  private void log(Level v, String format, Object[] as) {
    if (!on(v)) return;
    Throwable t = as != null && as.length > 0 && as[as.length - 1] instanceof Throwable ? (Throwable) as[as.length - 1] : null;
    log(v, format == null || as == null ? format : ILoggingEvent.format(format, as, t == null ? as.length : as.length - 1), t);
  }

  public boolean isTraceEnabled() { return on(Level.TRACE); }
  public boolean isDebugEnabled() { return on(Level.DEBUG); }
  public boolean isInfoEnabled() { return on(Level.INFO); }
  public boolean isWarnEnabled() { return on(Level.WARN); }
  public boolean isErrorEnabled() { return on(Level.ERROR); }
  public void trace(String m) { log(Level.TRACE, m, (Throwable) null); }
  public void debug(String m) { log(Level.DEBUG, m, (Throwable) null); }
  public void debug(String f, Object a) { log(Level.DEBUG, f, new Object[] {a}); }
  public void debug(String f, Object a, Object b) { log(Level.DEBUG, f, new Object[] {a, b}); }
  public void debug(String f, Object... as) { log(Level.DEBUG, f, as); }
  public void debug(String m, Throwable t) { log(Level.DEBUG, m, t); }
  public void info(String m) { log(Level.INFO, m, (Throwable) null); }
  public void info(String f, Object a) { log(Level.INFO, f, new Object[] {a}); }
  public void info(String f, Object a, Object b) { log(Level.INFO, f, new Object[] {a, b}); }
  public void info(String f, Object... as) { log(Level.INFO, f, as); }
  public void info(String m, Throwable t) { log(Level.INFO, m, t); }
  public void warn(String m) { log(Level.WARN, m, (Throwable) null); }
  public void warn(String f, Object a) { log(Level.WARN, f, new Object[] {a}); }
  public void warn(String f, Object... as) { log(Level.WARN, f, as); }
  public void warn(String f, Object a, Object b) { log(Level.WARN, f, new Object[] {a, b}); }
  public void warn(String m, Throwable t) { log(Level.WARN, m, t); }
  public void error(String m) { log(Level.ERROR, m, (Throwable) null); }
  public void error(String f, Object a) { log(Level.ERROR, f, new Object[] {a}); }
  public void error(String f, Object a, Object b) { log(Level.ERROR, f, new Object[] {a, b}); }
  public void error(String f, Object... as) { log(Level.ERROR, f, as); }
  public void error(String m, Throwable t) { log(Level.ERROR, m, t); }
}
