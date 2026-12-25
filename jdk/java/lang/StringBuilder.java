package java.lang;

public final class StringBuilder extends AbstractStringBuilder implements java.io.Serializable, Comparable<StringBuilder>, CharSequence {
  public StringBuilder() { super(16); }
  public StringBuilder(int cap) { super(cap); }
  public StringBuilder(String str) { super(str.length() + 16); add(str); }
  public StringBuilder(CharSequence seq) { super(seq.length() + 16); add(seq, 0, seq.length()); }
  public int compareTo(StringBuilder another) { return toString().compareTo(another.toString()); }
  public StringBuilder append(Object o) { add(String.valueOf(o)); return this; }
  public StringBuilder append(String s) { add(s); return this; }
  public StringBuilder append(StringBuffer s) { if (s == null) add("null"); else add(s.value, 0, s.count); return this; }
  public StringBuilder append(CharSequence s) { add(s, 0, s == null ? 4 : s.length()); return this; }
  public StringBuilder append(CharSequence s, int a, int b) { add(s, a, b); return this; }
  public StringBuilder append(char[] v) { add(v, 0, v.length); return this; }
  public StringBuilder append(char[] v, int off, int n) { add(v, off, n); return this; }
  public StringBuilder append(boolean v) { add(v ? "true" : "false"); return this; }
  public StringBuilder append(char c) { add(c); return this; }
  public StringBuilder append(int v) { add(Integer.toString(v)); return this; }
  public StringBuilder append(long v) { add(Long.toString(v)); return this; }
  public StringBuilder append(float v) { add(Float.toString(v)); return this; }
  public StringBuilder append(double v) { add(Double.toString(v)); return this; }
  public StringBuilder appendCodePoint(int c) { addCodePoint(c); return this; }
  public StringBuilder delete(int a, int b) { cut(a, b); return this; }
  public StringBuilder deleteCharAt(int i) { cutChar(i); return this; }
  public StringBuilder replace(int a, int b, String s) { swap(a, b, s); return this; }
  public StringBuilder insert(int at, char[] v) { put(at, new String(v)); return this; }
  public StringBuilder insert(int at, Object o) { put(at, String.valueOf(o)); return this; }
  public StringBuilder insert(int at, String s) { put(at, s); return this; }
  public StringBuilder insert(int at, CharSequence s) { put(at, s == null ? "null" : s.toString()); return this; }
  public StringBuilder insert(int at, boolean v) { put(at, String.valueOf(v)); return this; }
  public StringBuilder insert(int at, char v) { put(at, String.valueOf(v)); return this; }
  public StringBuilder insert(int at, int v) { put(at, String.valueOf(v)); return this; }
  public StringBuilder insert(int at, long v) { put(at, String.valueOf(v)); return this; }
  public StringBuilder insert(int at, double v) { put(at, String.valueOf(v)); return this; }
  public StringBuilder reverse() { turn(); return this; }
  public String toString() { return new String(Native.sub(value, 0, count), true); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeInt(count); s.writeObject(java.util.Arrays.copyOf(value, value.length)); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); count = s.readInt(); value = (char[]) s.readObject(); }
}
