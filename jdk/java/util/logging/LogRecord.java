package java.util.logging;

public class LogRecord {
  private final Level level;
  private String text, logger;
  private Throwable thrown;
  public LogRecord(Level l, String m) { level = java.util.Objects.requireNonNull(l); text = m; }
  public Level getLevel() { return level; }
  public String getMessage() { return text; }
  public void setMessage(String m) { text = m; }
  public String getLoggerName() { return logger; }
  public void setLoggerName(String n) { logger = n; }
  public Throwable getThrown() { return thrown; }
  public void setThrown(Throwable t) { thrown = t; }
}
