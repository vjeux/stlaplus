package java.nio.charset;

public class CodingErrorAction {
  public static final CodingErrorAction IGNORE = new CodingErrorAction("IGNORE", Charset.IGNORE), REPLACE = new CodingErrorAction("REPLACE", Charset.REPLACE), REPORT = new CodingErrorAction("REPORT", Charset.REPORT);
  private final String name;
  final int kind;
  private CodingErrorAction(String n, int k) { name = n; kind = k; }
  public String toString() { return name; }
}
