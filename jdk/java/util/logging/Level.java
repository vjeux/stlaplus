package java.util.logging;

public class Level implements java.io.Serializable {
  private final String name;
  private final int value;
  protected Level(String n, int v) { if (n == null) throw new NullPointerException(); name = n; value = v; }
  public static final Level OFF = new Level("OFF", Integer.MAX_VALUE), SEVERE = new Level("SEVERE", 1000), WARNING = new Level("WARNING", 900), INFO = new Level("INFO", 800), CONFIG = new Level("CONFIG", 700),
      FINE = new Level("FINE", 500), FINER = new Level("FINER", 400), FINEST = new Level("FINEST", 300), ALL = new Level("ALL", Integer.MIN_VALUE);
  private static final Level[] KNOWN = {OFF, SEVERE, WARNING, INFO, CONFIG, FINE, FINER, FINEST, ALL};
  /** The level with a name or a number. */
  public static synchronized Level parse(String name) {
    if (name.length() > 0) {
      for (Level l : KNOWN) if (l.name.equals(name)) return l;
      try { int v = Integer.parseInt(name); for (Level l : KNOWN) if (l.value == v) return l; return new Level(name, v); } catch (NumberFormatException e) { }
    }
    throw new IllegalArgumentException("Bad level \"" + name + "\"");
  }
  public String getName() { return name; }
  public String getLocalizedName() { return java.util.LocaleData.level(name); }
  public final int intValue() { return value; }
  public final String toString() { return name; }
  public boolean equals(Object ox) { return ox instanceof Level && ((Level) ox).value == value; }
  public int hashCode() { return value; }
}
