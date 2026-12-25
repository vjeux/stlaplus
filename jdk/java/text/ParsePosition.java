package java.text;

/** Where a text is read, and where that failed. */
public class ParsePosition {
  int index, errorIndex = -1;
  public ParsePosition(int i) { index = i; }
  public int getIndex() { return index; }
  public void setIndex(int i) { index = i; }
  public int getErrorIndex() { return errorIndex; }
  public void setErrorIndex(int i) { errorIndex = i; }
  public boolean equals(Object obj) { return obj instanceof ParsePosition && index == ((ParsePosition) obj).index && errorIndex == ((ParsePosition) obj).errorIndex; }
  public int hashCode() { return errorIndex << 16 | index; }
  public String toString() { return getClass().getName() + "[index=" + index + ",errorIndex=" + errorIndex + ']'; }
}
