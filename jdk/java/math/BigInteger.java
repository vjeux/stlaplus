package java.math;

import java.util.Arrays;
import java.util.Random;

public class BigInteger extends Number implements Comparable<BigInteger> {
  private static final long M = 0xffffffffL;
  public static final BigInteger ZERO = new BigInteger(0, new int[0]), ONE = valueOf(1), TWO = valueOf(2), TEN = valueOf(10);

  private int signum;  // -1, 0, 1
  private int[] a;   // digits of 32 bits, lowest first, no zeros at the end

  private BigInteger(int s, int[] magnitude) {
    int n = magnitude.length;
    while (n > 0 && magnitude[n - 1] == 0) n--;
    a = n == magnitude.length ? magnitude : Arrays.copyOf(magnitude, n);
    signum = n == 0 ? 0 : s;
  }
  public BigInteger(byte[] val) { this(val, 0); }
  /** Two's complement, highest byte first. */
  private BigInteger(byte[] magnitude, int unused) {
    if (magnitude.length == 0) throw new NumberFormatException("Zero length BigInteger");
    boolean neg = magnitude[0] < 0;
    int[] v = new int[magnitude.length / 4 + 1];
    for (int i = 0; i < v.length * 4; i++) { int x = i < magnitude.length ? magnitude[magnitude.length - 1 - i] & 0xff : neg ? 0xff : 0; v[i / 4] |= x << i % 4 * 8; }
    if (neg) negate(v);
    BigInteger t = new BigInteger(neg ? -1 : 1, v);
    a = t.a;
    signum = t.signum;
  }
  public BigInteger(int s, byte[] magnitude) {
    int[] v = new int[magnitude.length / 4 + 1];
    for (int i = 0; i < magnitude.length; i++) v[i / 4] |= (magnitude[magnitude.length - 1 - i] & 0xff) << i % 4 * 8;
    BigInteger t = new BigInteger(s, v);
    if (s == 0 && t.a.length > 0) throw new NumberFormatException("signum-magnitude mismatch");
    a = t.a;
    signum = t.signum;
  }
  public BigInteger(int bits, Random rnd) { this(1, random(bits, rnd)); }
  private static byte[] random(int bits, Random r) {
    if (bits < 0) throw new IllegalArgumentException("numBits must be non-negative");
    byte[] b = new byte[(int) (((long) bits + 7) / 8)];
    if (b.length > 0) { r.nextBytes(b); b[0] &= (byte) ((1 << 8 - (8 * b.length - bits)) - 1); }
    return b;
  }
  public BigInteger(String val) { this(val, 10); }
  public BigInteger(String val, int radix) {
    int i = 0, n = val.length();
    String s = val;
    if (radix < 2 || radix > 36) throw new NumberFormatException("Radix out of range");
    if (n == 0) throw new NumberFormatException("Zero length BigInteger");
    boolean neg = s.charAt(0) == '-';
    if (neg || s.charAt(0) == '+') i++;
    if (i == n) throw new NumberFormatException("Zero length BigInteger");
    int[] v = new int[(int) ((n - i) * 5.2 / 32) + 1];
    for (; i < n; i++) {
      int d = Character.digit(s.charAt(i), radix);
      if (d < 0) throw wrong(s, i, neg || s.charAt(0) == '+' ? 1 : 0, radix);
      long c = d;
      for (int k = 0; k < v.length; k++) { c += (v[k] & M) * radix; v[k] = (int) c; c >>>= 32; }
    }
    BigInteger t = new BigInteger(neg ? -1 : 1, v);
    a = t.a;
    signum = t.signum;
  }
/** Java reads the digits in groups, the first one shorter, and tells about the first group that is wrong. */
private static NumberFormatException wrong(String s, int at, int from, int radix) {
  if (s.lastIndexOf('-') > 0 || s.lastIndexOf('+') > 0) return new NumberFormatException("Illegal embedded sign character");
  while (Character.digit(s.charAt(from), radix) == 0) from++;
  int per = 1;
  for (long v = radix; v * radix <= Integer.MAX_VALUE; v *= radix) per++;
  int n = s.length() - from, to = from + (n % per == 0 ? per : n % per);
  for (; at >= to; to += per) from = to;
  return NumberFormatException.forInputString(s.substring(from, to), radix);
}
private static void negate(int[] v) { long c = 1; for (int i = 0; i < v.length; i++) { c += ~v[i] & M; v[i] = (int) c; c >>>= 32; } }
  public static BigInteger valueOf(long v) { long m = v < 0 ? -v : v; return new BigInteger(v < 0 ? -1 : 1, new int[] {(int) m, (int) (m >>> 32)}); }

  private static int compare(int[] a, int[] b) {
    if (a.length != b.length) return a.length < b.length ? -1 : 1;
    for (int i = a.length - 1; i >= 0; i--) if (a[i] != b[i]) return (a[i] & M) < (b[i] & M) ? -1 : 1;
    return 0;
  }
  private static int[] plus(int[] a, int[] b) {
    if (a.length < b.length) { int[] t = a; a = b; b = t; }
    int[] r = new int[a.length + 1];
    long c = 0;
    for (int i = 0; i < a.length; i++) { c += (a[i] & M) + (i < b.length ? b[i] & M : 0); r[i] = (int) c; c >>>= 32; }
    r[a.length] = (int) c;
    return r;
  }
  /** a - b, where a is not smaller. */
  private static int[] minus(int[] a, int[] b) {
    int[] r = new int[a.length];
    long c = 0;
    for (int i = 0; i < a.length; i++) { c += (a[i] & M) - (i < b.length ? b[i] & M : 0); r[i] = (int) c; c >>= 32; }
    return r;
  }
  public BigInteger add(BigInteger val) {
    BigInteger o = val;
    if (val.signum == 0) return this;
    if (signum == 0) return o;
    if (signum == o.signum) return new BigInteger(signum, plus(a, o.a));
    int c = compare(a, o.a);
    return c == 0 ? ZERO : c > 0 ? new BigInteger(signum, minus(a, o.a)) : new BigInteger(o.signum, minus(o.a, a));
  }
  public BigInteger subtract(BigInteger val) { return val.signum == 0 ? this : add(val.negate()); }
  public BigInteger negate() { return new BigInteger(-signum, a); }
  public BigInteger abs() { return signum < 0 ? negate() : this; }
  public int signum() { return signum; }
  public BigInteger multiply(BigInteger val) {
    int[] r = new int[a.length + val.a.length];
    for (int i = 0; i < a.length; i++) {
      long c = 0, x = a[i] & M;
      for (int k = 0; k < val.a.length; k++) { c += x * (val.a[k] & M) + (r[i + k] & M); r[i + k] = (int) c; c >>>= 32; }
      r[i + val.a.length] = (int) c;
    }
    return new BigInteger(signum * val.signum, r);
  }
  public BigInteger[] divideAndRemainder(BigInteger val) {
    if (val.signum == 0) throw new ArithmeticException("BigInteger divide by zero");
    if (compare(a, val.a) < 0) return new BigInteger[] {ZERO, this};
    int n = val.a.length, m = a.length;
    int[] q = new int[m - n + 1], r;
    if (n == 1) {
      long c = 0, d = val.a[0] & M;
      q = new int[m];
      for (int i = m - 1; i >= 0; i--) { c = c << 32 | a[i] & M; q[i] = (int) Long.divideUnsigned(c, d); c = Long.remainderUnsigned(c, d); }
      r = new int[] {(int) c};
    } else {
      // Schoolbook division with a divisor whose highest bit is set.
      int s = Integer.numberOfLeadingZeros(val.a[n - 1]);
      int[] v = shl(val.a, s, n), u = shl(a, s, m + 1);
      long top = v[n - 1] & M, second = v[n - 2] & M;
      for (int j = m - n; j >= 0; j--) {
        long x = (u[j + n] & M) << 32 | u[j + n - 1] & M, e = Long.divideUnsigned(x, top), t = x - e * top;
        while (e > M || Long.compareUnsigned(e * second, t << 32 | u[j + n - 2] & M) > 0) { e--; t += top; if (t > M) break; }
        long b = 0, c = 0;
        for (int i = 0; i < n; i++) { c += e * (v[i] & M); b += (u[i + j] & M) - (c & M); u[i + j] = (int) b; b >>= 32; c >>>= 32; }
        b += (u[j + n] & M) - c;
        u[j + n] = (int) b;
        if (b < 0) { e--; c = 0; for (int i = 0; i < n; i++) { c += (u[i + j] & M) + (v[i] & M); u[i + j] = (int) c; c >>>= 32; } u[j + n] += (int) c; }
        q[j] = (int) e;
      }
      r = new int[n];
      for (int i = 0; i < n; i++) r[i] = s == 0 ? u[i] : u[i] >>> s | u[i + 1] << 32 - s;
    }
    return new BigInteger[] {new BigInteger(signum * val.signum, q), new BigInteger(signum, r)};
  }
  private static int[] shl(int[] v, int s, int n) { int[] r = new int[n]; for (int i = 0; i < n; i++) r[i] = (i < v.length ? v[i] << s : 0) | (s > 0 && i > 0 ? v[i - 1] >>> 32 - s : 0); return r; }
  public BigInteger divide(BigInteger val) { return divideAndRemainder(val)[0]; }
  public BigInteger remainder(BigInteger val) { return divideAndRemainder(val)[1]; }
  public BigInteger mod(BigInteger m) { BigInteger o = m; if (m.signum <= 0) throw new ArithmeticException("BigInteger: modulus not positive"); BigInteger r = remainder(o); return r.signum < 0 ? r.add(o) : r; }
  public BigInteger pow(int e) { if (e < 0) throw new ArithmeticException("Negative exponent"); BigInteger r = ONE, b = this; for (; e > 0; e >>= 1) { if ((e & 1) == 1) r = r.multiply(b); if (e > 1) b = b.multiply(b); } return r; }
  public BigInteger modPow(BigInteger exponent, BigInteger m) {
    if (m.signum <= 0) throw new ArithmeticException("BigInteger: modulus not positive");
    if (exponent.signum < 0) return modInverse(m).modPow(exponent.negate(), m);
    BigInteger r = ONE.mod(m), b = mod(m);
    for (int i = exponent.bitLength() - 1; i >= 0; i--) { r = r.multiply(r).mod(m); if (exponent.testBit(i)) r = r.multiply(b).mod(m); }
    return r;
  }
  public BigInteger modInverse(BigInteger m) {
    if (m.signum <= 0) throw new ArithmeticException("BigInteger: modulus not positive");
    BigInteger r = m, s = mod(m), x = ZERO, y = ONE;
    while (s.signum != 0) { BigInteger[] q = r.divideAndRemainder(s); BigInteger t = x.subtract(q[0].multiply(y)); x = y; y = t; r = s; s = q[1]; }
    if (!r.equals(ONE)) throw new ArithmeticException("BigInteger not invertible.");
    return x.mod(m);
  }
  public BigInteger gcd(BigInteger val) { BigInteger o = val; if (val.signum == 0) return abs(); BigInteger x = abs(), y = o.abs(); while (y.signum != 0) { BigInteger t = x.remainder(y); x = y; y = t; } return x; }
  public BigInteger sqrt() { if (signum < 0) throw new ArithmeticException("Negative BigInteger"); if (signum == 0) return ZERO; BigInteger x = ONE.shiftLeft((bitLength() + 1) / 2); while (true) { BigInteger y = x.add(divide(x)).shiftRight(1); if (y.compareTo(x) >= 0) return x; x = y; } }

  public BigInteger shiftLeft(int n) {
    if (n < 0) return shiftRight(-n);
    int w = n / 32;
    int[] t = shl(a, n % 32, a.length + 1), r = new int[t.length + w];
    System.arraycopy(t, 0, r, w, t.length);
    return new BigInteger(signum, r);
  }
  public BigInteger shiftRight(int n) {
    if (n < 0) return shiftLeft(-n);
    int w = n / 32, s = n % 32;
    boolean lost = false;
    for (int i = 0; i < Math.min(w, a.length); i++) lost |= a[i] != 0;
    int[] r = new int[Math.max(a.length - w, 0)];
    if (r.length > 0 && s > 0) lost |= a[w] << 32 - s != 0;
    for (int i = 0; i < r.length; i++) r[i] = s == 0 ? a[i + w] : a[i + w] >>> s | (i + w + 1 < a.length ? a[i + w + 1] << 32 - s : 0);
    BigInteger q = new BigInteger(signum, r);
    return signum < 0 && lost ? q.subtract(ONE) : q;
  }
  /** The i-th digit of the number in two's complement. */
  private int digit(int i) {
    if (signum >= 0) return i < a.length ? a[i] : 0;
    if (i >= a.length) return -1;
    for (int k = 0; k < i; k++) if (a[k] != 0) return ~a[i];
    return -a[i];
  }
  private static BigInteger from(int[] v) { boolean neg = v[v.length - 1] < 0; if (neg) negate(v); return new BigInteger(neg ? -1 : 1, v); }
  public BigInteger and(BigInteger val) { int[] r = new int[Math.max(a.length, val.a.length) + 1]; for (int i = 0; i < r.length; i++) r[i] = digit(i) & val.digit(i); return from(r); }
  public BigInteger or(BigInteger val) { int[] r = new int[Math.max(a.length, val.a.length) + 1]; for (int i = 0; i < r.length; i++) r[i] = digit(i) | val.digit(i); return from(r); }
  public BigInteger xor(BigInteger val) { int[] r = new int[Math.max(a.length, val.a.length) + 1]; for (int i = 0; i < r.length; i++) r[i] = digit(i) ^ val.digit(i); return from(r); }
  public BigInteger not() { return negate().subtract(ONE); }
  public boolean testBit(int n) { if (n < 0) throw new ArithmeticException("Negative bit address"); return (digit(n / 32) >>> n % 32 & 1) == 1; }
  public BigInteger setBit(int n) { return or(ONE.shiftLeft(n)); }
  public BigInteger clearBit(int n) { return and(ONE.shiftLeft(n).not()); }
  public int getLowestSetBit() { for (int i = 0; i < a.length; i++) if (a[i] != 0) return i * 32 + Integer.numberOfTrailingZeros(a[i]); return -1; }
  public int bitLength() {
    if (signum == 0) return 0;
    int n = a.length * 32 - Integer.numberOfLeadingZeros(a[a.length - 1]);
    return signum < 0 && getLowestSetBit() == n - 1 ? n - 1 : n;
  }
  public int bitCount() { int n = 0; for (int x : a) n += Integer.bitCount(x); return signum < 0 ? n + getLowestSetBit() - 1 : n; }
  public boolean isProbablePrime(int certainty) {
    BigInteger n = abs();
    if (n.compareTo(TWO) < 0) return false;
    for (int p : new int[] {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37}) { BigInteger q = valueOf(p); if (n.equals(q)) return true; if (n.remainder(q).signum == 0) return false; }
    BigInteger d = n.subtract(ONE);
    int s = d.getLowestSetBit();
    d = d.shiftRight(s);
    for (int p : new int[] {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37}) {
      BigInteger x = valueOf(p).modPow(d, n);
      if (x.equals(ONE) || x.equals(n.subtract(ONE))) continue;
      boolean ok = false;
      for (int i = 1; i < s && !ok; i++) { x = x.multiply(x).mod(n); ok = x.equals(n.subtract(ONE)); }
      if (!ok) return false;
    }
    return true;
  }

  public int compareTo(BigInteger val) { BigInteger o = val; return signum != val.signum ? (signum < o.signum ? -1 : 1) : signum * compare(a, o.a); }
  public boolean equals(Object x) { return x instanceof BigInteger && signum == ((BigInteger) x).signum && Arrays.equals(a, ((BigInteger) x).a); }
  public int hashCode() { int h = 0; for (int i = a.length - 1; i >= 0; i--) h = 31 * h + a[i]; return h * signum; }
  public BigInteger min(BigInteger val) { return compareTo(val) < 0 ? this : val; }
  public BigInteger max(BigInteger val) { return compareTo(val) > 0 ? this : val; }

  public String toString() { return toString(10); }
  public String toString(int radix) {
    if (signum == 0) return "0";
    if (radix < 2 || radix > 36) radix = 10;
    int[] v = a.clone();
    int n = v.length;
    StringBuilder b = new StringBuilder();
    // Digits in groups that fit into an int.
    int per = 1, big = radix;
    while ((long) big * radix <= Integer.MAX_VALUE) { big *= radix; per++; }
    while (n > 0) {
      long c = 0;
      for (int i = n - 1; i >= 0; i--) { c = c << 32 | v[i] & M; v[i] = (int) (c / big); c %= big; }
      while (n > 0 && v[n - 1] == 0) n--;
      for (int i = 0; i < per && (n > 0 || c > 0); i++) { b.append(Character.forDigit((int) (c % radix), radix)); c /= radix; }
    }
    if (signum < 0) b.append('-');
    return b.reverse().toString();
  }
  public byte[] toByteArray() { byte[] b = new byte[bitLength() / 8 + 1]; for (int i = 0; i < b.length; i++) b[b.length - 1 - i] = (byte) (digit(i / 4) >> i % 4 * 8); return b; }
  public int intValue() { return digit(0); }
  public long longValue() { return (long) digit(1) << 32 | digit(0) & M; }
  public int intValueExact() { if (bitLength() > 31) throw new ArithmeticException("BigInteger out of int range"); return intValue(); }
  public long longValueExact() { if (bitLength() > 63) throw new ArithmeticException("BigInteger out of long range"); return longValue(); }
  public double doubleValue() { return bitLength() <= 53 ? longValue() : Double.parseDouble(toString()); }
  public float floatValue() { return bitLength() <= 24 ? longValue() : Float.parseFloat(toString()); }
  /** Without leading zeros, highest byte first. */
  private byte[] magnitude() { byte[] b = abs().toByteArray(); int k = 0; while (k < b.length && b[k] == 0) k++; return Arrays.copyOfRange(b, k, b.length); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("signum", signum); f.put("magnitude", magnitude()); f.put("bitCount", -1); f.put("bitLength", -1); f.put("lowestSetBit", -2); f.put("firstNonzeroByteNum", -2); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException {
    java.io.ObjectInputStream.GetField f = i.readFields();
    int s = f.get("signum", -2);
    byte[] m = (byte[]) f.get("magnitude", (Object) null);
    if (s < -1 || s > 1) throw new java.io.StreamCorruptedException("BigInteger: Invalid signum value");
    byte[] b = new byte[m.length + 1];
    System.arraycopy(m, 0, b, 1, m.length);
    BigInteger t = new BigInteger(b);
    if (t.signum == 0 != (s == 0)) throw new java.io.StreamCorruptedException("BigInteger: signum-magnitude mismatch");
    a = t.a;
    signum = s;
  }
}
