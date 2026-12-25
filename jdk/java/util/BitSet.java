package java.util;

public class BitSet implements Cloneable, java.io.Serializable {
  private long[] w;
  private int used;
  private boolean asked; // the size is the one that somebody has asked for
  public BitSet() { this(64); asked = false; }
  public BitSet(int n) { if (n < 0) throw new NegativeArraySizeException("nbits < 0: " + n); w = new long[(n - 1 >> 6) + 1]; asked = true; }
  private static void check(int i) { if (i < 0) throw new IndexOutOfBoundsException("bitIndex < 0: " + i); }
  private void room(int k) { if (k >= w.length) { w = Arrays.copyOf(w, Math.max(2 * w.length, k + 1)); asked = false; } if (k >= used) used = k + 1; }
  private void shrink() { if (!asked && used != w.length) w = Arrays.copyOf(w, used); }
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
  public void and(BitSet set) { while (used > set.used) w[--used] = 0; for (int i = 0; i < used; i++) w[i] &= set.w[i]; trim(); }
  public void or(BitSet set) { if (set.used > 0) room(set.used - 1); for (int i = 0; i < set.used; i++) w[i] |= set.w[i]; }
  public void xor(BitSet set) { if (set.used > 0) room(set.used - 1); for (int i = 0; i < set.used; i++) w[i] ^= set.w[i]; trim(); }
  public void andNot(BitSet set) { for (int i = 0; i < Math.min(used, set.used); i++) w[i] &= ~set.w[i]; trim(); }
  public boolean intersects(BitSet set) { for (int i = 0; i < Math.min(used, set.used); i++) if ((w[i] & set.w[i]) != 0) return true; return false; }
  public int hashCode() { long h = 1234; for (int i = used; --i >= 0; ) h ^= w[i] * (i + 1); return (int) (h >> 32 ^ h); }
  public boolean equals(Object obj) { if (!(obj instanceof BitSet)) return false; BitSet o = (BitSet) obj; if (used != o.used) return false; for (int i = 0; i < used; i++) if (w[i] != o.w[i]) return false; return true; }
  public Object clone() { shrink(); try { BitSet b = (BitSet) super.clone(); b.w = w.clone(); return b; } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
  public String toString() { StringBuilder b = new StringBuilder("{"); String sep = ""; for (int i = nextSetBit(0); i >= 0; i = nextSetBit(i + 1)) { b.append(sep).append(i); sep = ", "; } return b.append('}').toString(); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { shrink(); java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("bits", Arrays.copyOf(w, used)); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { w = (long[]) s.readFields().get("bits", (Object) null); used = w.length; while (used > 0 && w[used - 1] == 0) used--; }
}
