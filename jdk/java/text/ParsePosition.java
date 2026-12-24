package java.text;

/** Where a text is read, and where that failed. */
public class ParsePosition {
  int index, errorIndex = -1;
  public ParsePosition(int i) { index = i; }
  public int getIndex() { return index; }
  public void setIndex(int i) { index = i; }
  public int getErrorIndex() { return errorIndex; }
  public void setErrorIndex(int i) { errorIndex = i; }
  public boolean equals(Object o) { return o instanceof ParsePosition && index == ((ParsePosition) o).index && errorIndex == ((ParsePosition) o).errorIndex; }
  public int hashCode() { return errorIndex << 16 | index; }
  public String toString() { return getClass().getName() + "[index=" + index + ",errorIndex=" + errorIndex + ']'; }
}
