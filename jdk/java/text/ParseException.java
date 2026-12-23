package java.text;

public class ParseException extends Exception {
  private final int errorOffset;
  public ParseException(String m, int errorOffset) { super(m); this.errorOffset = errorOffset; }
  public int getErrorOffset() { return errorOffset; }
}
