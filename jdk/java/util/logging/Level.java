package java.util.logging;

public class Level implements java.io.Serializable {
  private final String name;
  private final int value;
  protected Level(String n, int v) { name = n; value = v; }
  public static final Level OFF = new Level("OFF", Integer.MAX_VALUE), SEVERE = new Level("SEVERE", 1000), WARNING = new Level("WARNING", 900), INFO = new Level("INFO", 800), CONFIG = new Level("CONFIG", 700),
      FINE = new Level("FINE", 500), FINER = new Level("FINER", 400), FINEST = new Level("FINEST", 300), ALL = new Level("ALL", Integer.MIN_VALUE);
  public String getName() { return name; }
  public final int intValue() { return value; }
  public String toString() { return name; }
}
