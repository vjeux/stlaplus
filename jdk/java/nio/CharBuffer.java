package java.nio;

public final class CharBuffer {
  private final String s;
  public CharBuffer(String s) { this.s = s; }
  public int length() { return s.length(); }
  public String toString() { return s; }
}
