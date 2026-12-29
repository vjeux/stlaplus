package ch.qos.logback.classic.filter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.filter.Filter;

/** Leaves out what is below a level. */
public final class ThresholdFilter extends Filter<ILoggingEvent> {
  private Level level;
  private boolean started;
  public void setLevel(String s) { level = Level.toLevel(s); }
  public void start() { started = level != null; }
  public boolean denies(ILoggingEvent e) { return started && e.level.levelInt < level.levelInt; }
}
