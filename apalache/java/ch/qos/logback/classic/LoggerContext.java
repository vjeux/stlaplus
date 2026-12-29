package ch.qos.logback.classic;

import ch.qos.logback.core.Context;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.ILoggerFactory;

/** All loggers. One without a level of its own has the level of the one above it: `a.b` stands above `a.b.C`. */
public final class LoggerContext implements Context, ILoggerFactory {
  private final Map<String, Logger> loggers = new HashMap<>();
  private final Logger root = new Logger("ROOT", null);
  public LoggerContext() { root.setLevel(Level.DEBUG); loggers.put("ROOT", root); }

  public synchronized Logger getLogger(String name) {
    if (name.equalsIgnoreCase("ROOT")) return root;
    Logger l = loggers.get(name); if (l != null) return l;
    int i = Math.max(name.lastIndexOf('.'), name.lastIndexOf('$')); l = new Logger(name, i < 0 ? root : getLogger(name.substring(0, i))); loggers.put(name, l); return l;
  }
  public synchronized void reset() { for (Logger l : loggers.values()) l.reset(); root.setLevel(Level.DEBUG); }
}
