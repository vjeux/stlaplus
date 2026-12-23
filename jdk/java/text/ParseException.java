package java.text;

public class ParseException extends Exception {
  private final int at;
  public ParseException(String m, int at) { super(m); this.at = at; }
  public int getErrorOffset() { return at; }
}
