package java.nio.file;

public class InvalidPathException extends IllegalArgumentException {
  private String input;
  private int index;
  public InvalidPathException(String input, String reason) { this(input, reason, -1); }
  public InvalidPathException(String input, String reason, int index) {
    super(reason);
    if (input == null || reason == null) throw new NullPointerException();
    if (index < -1) throw new IllegalArgumentException();
    this.input = input;
    this.index = index;
  }
  public String getInput() { return input; }
  public String getReason() { return super.getMessage(); }
  public int getIndex() { return index; }
  @Override public String getMessage() { return getReason() + (index > -1 ? " at index " + index : "") + ": " + input; }
}
