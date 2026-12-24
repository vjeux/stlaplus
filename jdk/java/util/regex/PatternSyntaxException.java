package java.util.regex;

public class PatternSyntaxException extends IllegalArgumentException {
  private final String desc, pattern;
  private final int index;
  public PatternSyntaxException(String desc, String pattern, int index) { this.desc = desc; this.pattern = pattern; this.index = index; }
  public int getIndex() { return index; }
  public String getDescription() { return desc; }
  public String getPattern() { return pattern; }
  public String getMessage() { return desc + (index >= 0 ? " near index " + index : "") + "\n" + pattern + (index >= 0 && index < pattern.length() ? "\n" + pattern.substring(0, index).replaceAll("[^\t]", " ") + "^" : ""); }
}
