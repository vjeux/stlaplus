package java.util.logging;

public class LogRecord {
  private final Level level;
  private String text, logger;
  private Throwable thrown;
  public LogRecord(Level l, String msg) { level = java.util.Objects.requireNonNull(l); text = msg; }
  public Level getLevel() { return level; }
  public String getMessage() { return text; }
  public void setMessage(String message) { text = message; }
  public String getLoggerName() { return logger; }
  public void setLoggerName(String name) { logger = name; }
  public Throwable getThrown() { return thrown; }
  public void setThrown(Throwable t) { thrown = t; }
}
