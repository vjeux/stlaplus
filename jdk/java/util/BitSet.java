package java.util;

public class BitSet implements Cloneable, java.io.Serializable {
  private long[] w;
  private int used;
  public BitSet() { this(64); }
  public BitSet(int n) { if (n < 0) throw new NegativeArraySizeException("nbits < 0: " + n); w = new long[(n - 1 >> 6) + 1]; }
  private static void check(int i) { if (i < 0) throw new IndexOutOfBoundsException("bitIndex < 0: " + i); }
  private void room(int k) { if (k >= w.length) w = Arrays.copyOf(w, Math.max(2 * w.length, k + 1)); if (k >= used) used = k + 1; }
  private void trim() { while (used > 0 && w[used - 1] == 0) used--; }
  public boolean get(int i) { check(i); return i >> 6 < used && (w[i >> 6] & 1L << i) != 0; }
  public void set(int i) { check(i); room(i >> 6); w[i >> 6] |= 1L << i; }
  public void set(int i, boolean v) { if (v) set(i); else clear(i); }
  public void set(int a, int b) { for (int i = a; i < b; i++) set(i); }
  public void clear(int i) { check(i); if (i >> 6 >= used) return; w[i >> 6] &= ~(1L << i); trim(); }
  public void clear(int a, int b) { for (int i = a; i < Math.min(b, used * 64); i++) w[i >> 6] &= ~(1L << i); trim(); }
  public void clear() { while (used > 0) w[--used] = 0; }
  public void flip(int i) { check(i); room(i >> 6); w[i >> 6] ^= 1L << i; trim(); }
  public int nextSetBit(int i) { if (i < 0) throw new IndexOutOfBoundsException("fromIndex < 0: " + i); int k = i >> 6; if (k >= used) return -1; long x = w[k] & -1L << i; while (x == 0) { if (++k == used) return -1; x = w[k]; } return k * 64 + Long.numberOfTrailingZeros(x); }
  public int nextClearBit(int i) { if (i < 0) throw new IndexOutOfBoundsException("fromIndex < 0: " + i); while (get(i)) i++; return i; }
  public int previousSetBit(int i) { while (i >= 0 && !get(i)) i--; return i; }
  public int length() { return used == 0 ? 0 : used * 64 - Long.numberOfLeadingZeros(w[used - 1]); }
  public boolean isEmpty() { return used == 0; }
  public int cardinality() { int n = 0; for (int i = 0; i < used; i++) n += Long.bitCount(w[i]); return n; }
  public int size() { return w.length * 64; }
  public void and(BitSet o) { while (used > o.used) w[--used] = 0; for (int i = 0; i < used; i++) w[i] &= o.w[i]; trim(); }
  public void or(BitSet o) { if (o.used > 0) room(o.used - 1); for (int i = 0; i < o.used; i++) w[i] |= o.w[i]; }
  public void xor(BitSet o) { if (o.used > 0) room(o.used - 1); for (int i = 0; i < o.used; i++) w[i] ^= o.w[i]; trim(); }
  public void andNot(BitSet o) { for (int i = 0; i < Math.min(used, o.used); i++) w[i] &= ~o.w[i]; trim(); }
  public boolean intersects(BitSet o) { for (int i = 0; i < Math.min(used, o.used); i++) if ((w[i] & o.w[i]) != 0) return true; return false; }
  public int hashCode() { long h = 1234; for (int i = used; --i >= 0; ) h ^= w[i] * (i + 1); return (int) (h >> 32 ^ h); }
  public boolean equals(Object x) { if (!(x instanceof BitSet)) return false; BitSet o = (BitSet) x; if (used != o.used) return false; for (int i = 0; i < used; i++) if (w[i] != o.w[i]) return false; return true; }
  public Object clone() { BitSet b = new BitSet(0); b.w = w.clone(); b.used = used; return b; }
  public String toString() { StringBuilder b = new StringBuilder("{"); String sep = ""; for (int i = nextSetBit(0); i >= 0; i = nextSetBit(i + 1)) { b.append(sep).append(i); sep = ", "; } return b.append('}').toString(); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); f.put("bits", Arrays.copyOf(w, used)); o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { w = (long[]) i.readFields().get("bits", (Object) null); used = w.length; while (used > 0 && w[used - 1] == 0) used--; }
}
