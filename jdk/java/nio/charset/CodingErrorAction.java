package java.nio.charset;

public class CodingErrorAction {
  public static final CodingErrorAction IGNORE = new CodingErrorAction("IGNORE"), REPLACE = new CodingErrorAction("REPLACE"), REPORT = new CodingErrorAction("REPORT");
  private final String name;
  private CodingErrorAction(String n) { name = n; }
  public String toString() { return name; }
}
