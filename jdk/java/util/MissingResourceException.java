package java.util;

public class MissingResourceException extends RuntimeException {
  private final String className, key;
  public MissingResourceException(String m, String className, String key) { super(m); this.className = className; this.key = key; }
  public String getClassName() { return className; }
  public String getKey() { return key; }
}
