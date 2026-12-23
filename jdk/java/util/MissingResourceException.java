package java.util;

public class MissingResourceException extends RuntimeException {
  private final String cls, key;
  public MissingResourceException(String m, String cls, String key) { super(m); this.cls = cls; this.key = key; }
  public String getClassName() { return cls; }
  public String getKey() { return key; }
}
