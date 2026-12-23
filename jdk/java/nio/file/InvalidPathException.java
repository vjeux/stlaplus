package java.nio.file;

public class InvalidPathException extends IllegalArgumentException {
  private final String input, reason;
  public InvalidPathException(String input, String reason) { this(input, reason, -1); }
  public InvalidPathException(String input, String reason, int at) { super(reason); this.input = input; this.reason = reason; }
  public String getInput() { return input; }
  public String getReason() { return reason; }
  public String getMessage() { return reason + ": " + input; }
}
