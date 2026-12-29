package ch.qos.logback.classic;

public final class Level {
  public static final Level OFF = new Level(Integer.MAX_VALUE, "OFF"), ERROR = new Level(40000, "ERROR"), WARN = new Level(30000, "WARN"), INFO = new Level(20000, "INFO"), DEBUG = new Level(10000, "DEBUG"), TRACE = new Level(5000, "TRACE"), ALL = new Level(Integer.MIN_VALUE, "ALL");
  public final int levelInt;
  public final String levelStr;
  private Level(int n, String s) { levelInt = n; levelStr = s; }
  /** Logback takes DEBUG for a name that it doesn't know. */
  public static Level toLevel(String s) { for (Level l : new Level[] {OFF, ERROR, WARN, INFO, DEBUG, TRACE, ALL}) if (l.levelStr.equalsIgnoreCase(s == null ? null : s.trim())) return l; return DEBUG; }
  public String toString() { return levelStr; }
}
