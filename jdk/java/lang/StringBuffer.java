package java.lang;

public final class StringBuffer extends AbstractStringBuilder implements java.io.Serializable, Comparable<StringBuffer>, CharSequence {
  public StringBuffer() { super(16); }
  public StringBuffer(int cap) { super(cap); }
  public StringBuffer(String str) { super(str.length() + 16); add(str); }
  public StringBuffer(CharSequence seq) { super(seq.length() + 16); add(seq, 0, seq.length()); }
  public synchronized int compareTo(StringBuffer another) { return toString().compareTo(another.toString()); }
  public synchronized StringBuffer append(Object o) { add(String.valueOf(o)); return this; }
  public synchronized StringBuffer append(String s) { add(s); return this; }
  public synchronized StringBuffer append(StringBuffer s) { if (s == null) add("null"); else add(s.value, 0, s.count); return this; }
  public synchronized StringBuffer append(CharSequence s) { add(s, 0, s == null ? 4 : s.length()); return this; }
  public synchronized StringBuffer append(CharSequence s, int a, int b) { add(s, a, b); return this; }
  public synchronized StringBuffer append(char[] v) { add(v, 0, v.length); return this; }
  public synchronized StringBuffer append(char[] v, int off, int n) { add(v, off, n); return this; }
  public synchronized StringBuffer append(boolean v) { add(v ? "true" : "false"); return this; }
  public synchronized StringBuffer append(char c) { add(c); return this; }
  public synchronized StringBuffer append(int v) { add(Integer.toString(v)); return this; }
  public synchronized StringBuffer append(long v) { add(Long.toString(v)); return this; }
  public synchronized StringBuffer append(float v) { add(Float.toString(v)); return this; }
  public synchronized StringBuffer append(double v) { add(Double.toString(v)); return this; }
  public synchronized StringBuffer appendCodePoint(int c) { addCodePoint(c); return this; }
  public synchronized StringBuffer delete(int a, int b) { cut(a, b); return this; }
  public synchronized StringBuffer deleteCharAt(int i) { cutChar(i); return this; }
  public synchronized StringBuffer replace(int a, int b, String s) { swap(a, b, s); return this; }
  public synchronized StringBuffer insert(int at, char[] v) { put(at, new String(v)); return this; }
  public synchronized StringBuffer insert(int at, Object o) { put(at, String.valueOf(o)); return this; }
  public synchronized StringBuffer insert(int at, String s) { put(at, s); return this; }
  public synchronized StringBuffer insert(int at, CharSequence s) { put(at, s == null ? "null" : s.toString()); return this; }
  public synchronized StringBuffer insert(int at, boolean v) { put(at, String.valueOf(v)); return this; }
  public synchronized StringBuffer insert(int at, char v) { put(at, String.valueOf(v)); return this; }
  public synchronized StringBuffer insert(int at, int v) { put(at, String.valueOf(v)); return this; }
  public synchronized StringBuffer insert(int at, long v) { put(at, String.valueOf(v)); return this; }
  public synchronized StringBuffer insert(int at, double v) { put(at, String.valueOf(v)); return this; }
  public synchronized StringBuffer reverse() { turn(); return this; }
  public synchronized String toString() { return new String(Native.sub(value, 0, count), true); }
  public synchronized int length() { return super.length(); }
  public synchronized void setLength(int n) { super.setLength(n); }
  public synchronized char charAt(int i) { return super.charAt(i); }
  public synchronized void setCharAt(int i, char c) { super.setCharAt(i, c); }
  public synchronized String substring(int a) { return super.substring(a); }
  public synchronized String substring(int a, int b) { return super.substring(a, b); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("value", java.util.Arrays.copyOf(value, value.length)); f.put("count", count); f.put("shared", false); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); value = (char[]) f.get("value", (Object) null); count = f.get("count", 0); }
}
