package java.lang;

/** The character buffer behind StringBuilder and StringBuffer. */
abstract class AbstractStringBuilder implements Appendable, CharSequence {
  char[] value;
  int count;

  AbstractStringBuilder(int cap) { value = new char[cap]; }

  final void room(int n) {
    int need = count + n;
    if (need < 0) throw new OutOfMemoryError("Required length exceeds implementation limit");
    if (need > value.length) value = Native.grow(value, count, Math.max(need, value.length * 2 + 2 < 0 ? Integer.MAX_VALUE - 8 : value.length * 2 + 2));
  }
  public int length() { return count; }
  public int capacity() { return value.length; }
  public void ensureCapacity(int n) { if (n > value.length) room(n - count); }
  public void trimToSize() { value = Native.sub(value, 0, count); }
  public void setLength(int n) {
    if (n < 0) throw new StringIndexOutOfBoundsException("String index out of range: " + n);
    if (n > count) room(n - count);
    for (int i = count; i < n; i++) value[i] = 0;
    count = n;
  }
  static void checkIndex(int i, int n) { if (i < 0 || i >= n) throw new StringIndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); }
  static void checkRange(int a, int b, int n) { if (a < 0 || a > b || b > n) throw new StringIndexOutOfBoundsException("Range [" + a + ", " + b + ") out of bounds for length " + n); }
  static void checkOffset(int i, int n) { if (i < 0 || i > n) throw new StringIndexOutOfBoundsException("Range [" + i + ", " + n + ") out of bounds for length " + n); }
  public char charAt(int i) { checkIndex(i, count); return value[i]; }
  public int codePointAt(int i) { checkIndex(i, count); return Character.codePointAt(value, i, count); }
  public void setCharAt(int i, char c) { checkIndex(i, count); value[i] = c; }
  public void getChars(int a, int b, char[] dst, int at) { checkRange(a, b, count); System.arraycopy(value, a, dst, at, b - a); }

  final void add(char c) { if (count == value.length) room(1); value[count++] = c; }
  final void add(char[] v, int off, int n) { room(n); System.arraycopy(v, off, value, count, n); count += n; }
  final void add(String s) { if (s == null) s = "null"; add(s.value, 0, s.value.length); }
  final void add(CharSequence s, int a, int b) {
    if (s == null) s = "null";
    if (a < 0 || a > b || b > s.length()) throw new IndexOutOfBoundsException("Range [" + a + ", " + b + ") out of bounds for length " + s.length());
    if (s instanceof String) { add(((String) s).value, a, b - a); return; }
    room(b - a);
    for (int i = a; i < b; i++) value[count++] = s.charAt(i);
  }
  /** The digits of a number, without a String in between. */
  final void add(int v) {
    int r = v < 0 ? v : -v, n = v < 0 ? 2 : 1;
    for (int k = r; k <= -10; k /= 10) n++;
    room(n);
    int at = count + n;
    count = at;
    do { value[--at] = (char) ('0' - r % 10); r /= 10; } while (r != 0);
    if (v < 0) value[--at] = '-';
  }
  final void addCodePoint(int c) {
    if (c < 0x10000) add((char) c); else { add(Character.highSurrogate(c)); add(Character.lowSurrogate(c)); }
  }
  final void cut(int a, int b) {
    if (b > count) b = count;
    checkRange(a, b, count);
    System.arraycopy(value, b, value, a, count - b);
    count -= b - a;
  }
  final void cutChar(int i) { checkIndex(i, count); System.arraycopy(value, i + 1, value, i, count - i - 1); count--; }
  final void put(int at, String s) {
    checkOffset(at, count);
    if (s == null) s = "null";
    int n = s.value.length;
    room(n);
    System.arraycopy(value, at, value, at + n, count - at);
    System.arraycopy(s.value, 0, value, at, n);
    count += n;
  }
  final void swap(int a, int b, String s) {
    if (b > count) b = count;
    checkRange(a, b, count);
    int n = s.value.length, d = n - (b - a);
    if (d > 0) room(d);
    System.arraycopy(value, b, value, a + n, count - b);
    System.arraycopy(s.value, 0, value, a, n);
    count += d;
  }
  final void turn() {
    boolean pairs = false;
    for (int i = 0, j = count - 1; i <= j; i++, j--) {
      char a = value[i], b = value[j];
      value[i] = b;
      value[j] = a;
      pairs |= Character.isSurrogate(a) || Character.isSurrogate(b);
    }
    if (pairs) for (int i = 0; i + 1 < count; i++) {
      char a = value[i], b = value[i + 1];
      if (Character.isLowSurrogate(a) && Character.isHighSurrogate(b)) { value[i++] = b; value[i] = a; }
    }
  }
  public int indexOf(String str) { return String.index(value, count, str.value, str.value.length, 0); }
  public int indexOf(String str, int from) { return String.index(value, count, str.value, str.value.length, from); }
  public int lastIndexOf(String str) { return String.lastIndex(value, count, str.value, str.value.length, count); }
  public int lastIndexOf(String str, int from) { return String.lastIndex(value, count, str.value, str.value.length, from); }
  public String substring(int a) { return substring(a, count); }
  public String substring(int a, int b) { checkRange(a, b, count); return new String(value, a, b - a); }
  public CharSequence subSequence(int a, int b) { return substring(a, b); }
  public abstract String toString();
}
