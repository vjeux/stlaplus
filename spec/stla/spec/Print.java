package stla.spec;

import java.io.ByteArrayOutputStream;
import java.util.*;
import tlc2.util.FP64;
import tlc2.value.ValueConstants;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * TLC's fingerprint of a next state, from the words that the code has written. Each `fingerPrint` of TLC's values adds bytes one after
 * the other, so a state is a row of bytes, and this class says which: those that are always the same, and those that depend on a word.
 */
final class Print implements ValueConstants {
  private static final int BYTES = 1, INT = 2, BOOL = 3, STR = 4, MOD = 5, HELD = 6, SET = 7, RANGE = 8, SEQ = 9, ANY = 10;
  private int[] p = new int[16]; private int n;
  private final ByteArrayOutputStream same = new ByteArrayOutputStream(); private byte[] c;
  /** Where the constant pieces stand in the program, and their bytes as numbers of eight, the first one lowest. */
  private final List<Integer> pieces = new ArrayList<>(); private long[] eights;
  private final long[] later = later();
  /** Where the bytes of the members of a set stand: for each list the first place, and one place more than it has members. */
  private final List<int[]> sets = new ArrayList<>();
  /** For each member of each of these sets: the table for its length, and its fingerprint alone. Null where there is no such table. */
  private final List<long[][]> over = new ArrayList<>(); private final List<long[]> alone = new ArrayList<>();
  /** Words of the state. */
  final int words;

  Print(V[] state) {
    int k = 0;
    for (V v : state) { add(v); k += V2.registers(v, new ArrayList<>()).size(); }
    words = k; c = same.toByteArray();
    for (int[] l : sets) { long[][] t = new long[l.length - 1][]; long[] v = new long[t.length]; for (int i = 0; i < t.length; i++) { int z = l[i + 1] - l[i]; t[i] = z > 8 ? zeros(z) : null; v[i] = FP64.Extend(0L, c, l[i], z); } over.add(t); alone.add(v); }
    eights = new long[c.length / 8 + 1]; int m = 0;
    for (int i : pieces) { p[i + 3] = m; for (int j = p[i + 1]; j + 8 <= p[i + 2]; j += 8) { long x = 0; for (int b = 7; b >= 0; b--) x = x << 8 | c[j + b] & 0xFF; eights[m++] = x; } }
  }

  /**
   * TLC's fingerprint takes one byte after the other: fp = fp >>> 8 ^ T[(b ^ fp) & 255]. That is linear, so eight bytes can go in at once:
   * `later[k * 256 + b]` is T[b] after k more steps with bytes that are 0. T belongs to the polynomial, which each run of TLC chooses.
   */
  private static long[] tables; private static long polynomial;
  static synchronized long[] later() {
    if (tables != null && polynomial == FP64.New()) return tables;
    long[] t = new long[2048];
    for (int b = 0; b < 256; b++) { t[b] = FP64.Extend(0L, (byte) b); for (int k = 1; k < 8; k++) t[k * 256 + b] = FP64.Extend(t[(k - 1) * 256 + b], (byte) 0); }
    polynomial = FP64.New(); return tables = t;
  }
  /**
   * The same for any number of bytes that are known before: the fingerprint of `fp` and then the bytes `c` is that of `fp` and as many zeros, together with that of 0 and `c`. For the first part there is a table like
   * `later` for each length, and the second one is a number. So a member of a set or a piece of constant bytes costs eight looks into a table, and not one for each byte.
   */
  private static long[][] tables2 = new long[0][]; private static int many2; private static long polynomial2;
  private static synchronized long[] zeros(int n) {
    if (polynomial2 != FP64.New()) { polynomial2 = FP64.New(); tables2 = new long[0][]; many2 = 0; }
    if (n < tables2.length && tables2[n] != null) return tables2[n]; if (n >= 1 << 16 || many2 == 256) return null;
    if (n >= tables2.length) tables2 = Arrays.copyOf(tables2, n + 1); long[] t = new long[2048], l = later(); byte[] none = new byte[n];
    for (int k = 0; k < 8; k++) for (int b = 0; b < 256; b++) t[k * 256 + b] = FP64.Extend((long) b << 8 * k, none, 0, n);
    many2++; return tables2[n] = t;
  }
  private static long skip(long[] t, long x) {
    return t[(int) (x & 255)] ^ t[256 + (int) (x >>> 8 & 255)] ^ t[512 + (int) (x >>> 16 & 255)] ^ t[768 + (int) (x >>> 24 & 255)] ^ t[1024 + (int) (x >>> 32 & 255)] ^ t[1280 + (int) (x >>> 40 & 255)] ^ t[1536 + (int) (x >>> 48 & 255)] ^ t[1792 + (int) (x >>> 56)];
  }
  static long eight(long[] t, long fp, long y) {
    long x = y ^ fp;
    return t[1792 + (int) (x & 255)] ^ t[1536 + (int) (x >>> 8 & 255)] ^ t[1280 + (int) (x >>> 16 & 255)] ^ t[1024 + (int) (x >>> 24 & 255)] ^ t[768 + (int) (x >>> 32 & 255)] ^ t[512 + (int) (x >>> 40 & 255)] ^ t[256 + (int) (x >>> 48 & 255)] ^ t[(int) (x >>> 56)];
  }
  static long four(long[] t, long fp, int v) {
    int x = (int) fp ^ v;
    return fp >>> 32 ^ t[768 + (x & 255)] ^ t[512 + (x >>> 8 & 255)] ^ t[256 + (x >>> 16 & 255)] ^ t[x >>> 24];
  }

  private void op(int... l) { for (int x : l) { if (n == p.length) p = Arrays.copyOf(p, n * 2); p[n++] = x; } }
  /** Where the last piece of constant bytes begins in the program, if nothing came after it. */
  private int open = -1;
  private void constant(Runnable r) {
    int from = same.size(); r.run(); int to = same.size();
    if (from == to) return;
    if (open >= 0) { p[open + 2] = to; return; }
    open = n; pieces.add(n); op(BYTES, from, to, 0);
  }
  private void dynamic(int... l) { open = -1; op(l); }
  private void one(int b) { same.write(b); }
  private void four(int x) { for (int i = 0; i < 4; i++) same.write(x >>> 8 * i); }
  private void text(String s) { one(STRINGVALUE); four(s.length()); for (int i = 0; i < s.length(); i++) one(s.charAt(i)); }

  /** The bytes of a value that never changes. */
  private void bytes(Value v) {
    if (v instanceof IntValue) { one(INTVALUE); four(((IntValue) v).val); }
    else if (v instanceof BoolValue) { one(BOOLVALUE); one(((BoolValue) v).val ? 't' : 'f'); }
    else if (v instanceof StringValue) text(((StringValue) v).val.toString());
    else if (v instanceof ModelValue) { one(MODELVALUE); four(((ModelValue) v).val.getTok()); }
    else if (v instanceof IntervalValue) { IntervalValue i = (IntervalValue) v; int k = i.size(); one(SETENUMVALUE); four(k); for (int j = 0; j < k; j++) { one(INTVALUE); four(i.low + j); } }
    else if (v instanceof SetEnumValue && v.isNormalized()) { ValueVec l = ((SetEnumValue) v).elems; one(SETENUMVALUE); four(l.size()); for (int i = 0; i < l.size(); i++) bytes(l.elementAt(i)); }
    else {
      V.Fcn f = V2.open(v);
      if (f == null) throw new Code.Ask("a fingerprint of another kind of value");
      one(FCNRCDVALUE); four(f.vals.length);
      for (int i = 0; i < f.vals.length; i++) { place(f, i); bytes(((V.Known) f.vals[i]).v); }
    }
  }
  /** What stands before the value of a function at one place. */
  private void place(V.Fcn f, int i) { if (f.kind == V.TUPLE) { one(INTVALUE); four(i + 1); } else bytes(f.dom[i]); }

  private void add(V v) {
    if (v instanceof V.Known) constant(() -> bytes(((V.Known) v).v));
    else if (v instanceof V.Int) { constant(() -> one(INTVALUE)); dynamic(INT); }
    else if (v instanceof V.Bool) { constant(() -> one(BOOLVALUE)); dynamic(BOOL); }
    else if (v instanceof V.Str) { constant(() -> one(STRINGVALUE)); dynamic(STR); }
    else if (v instanceof V.Mod) { constant(() -> one(MODELVALUE)); dynamic(MOD); }
    else if (v instanceof V.Held) dynamic(HELD);
    else if (v instanceof V.Any) dynamic(ANY);
    else if (v instanceof V.Range) { constant(() -> one(SETENUMVALUE)); dynamic(RANGE); }
    else if (v instanceof V.Set) {
      constant(() -> one(SETENUMVALUE));
      Value[] l = ((V.Set) v).list; int[] at = new int[l.length + 1];
      for (int i = 0; i < l.length; i++) { at[i] = same.size(); bytes(l[i]); }
      at[l.length] = same.size(); sets.add(at); dynamic(SET, sets.size() - 1, ((V.Set) v).w.length);
    } else if (v instanceof V.Seq) {
      V[] l = ((V.Seq) v).vals;
      constant(() -> one(FCNRCDVALUE)); dynamic(SEQ, l.length);
      for (int i = 0; i < l.length; i++) {
        int j = i, at = n; op(V2.registers(l[i], new ArrayList<>()).size(), 0); open = -1;
        constant(() -> { one(INTVALUE); four(j + 1); }); add(l[i]); open = -1;
        p[at + 1] = n;
      }
    } else {
      V.Fcn f = (V.Fcn) v;
      constant(() -> { one(FCNRCDVALUE); four(f.vals.length); });
      for (int i = 0; i < f.vals.length; i++) { int j = i; constant(() -> place(f, j)); add(f.vals[i]); }
    }
  }

  /** The bytes that TLC takes of a name: the lower half of each character. Each thread has a class of its own, so nobody else sees these. */
  private byte[][] texts = new byte[64][];
  private byte[] text(Kept kept, long k) {
    int i = (int) k; if (i < texts.length && texts[i] != null) return texts[i]; if (i >= texts.length) texts = Arrays.copyOf(texts, Math.max(i + 1, texts.length * 2));
    String s = kept.name(k).toString(); byte[] b = new byte[s.length()]; for (int j = 0; j < b.length; j++) b[j] = (byte) s.charAt(j); return texts[i] = b;
  }
  private static long long8(byte[] b, int i) { return b[i] & 255L | (b[i + 1] & 255L) << 8 | (b[i + 2] & 255L) << 16 | (b[i + 3] & 255L) << 24 | (b[i + 4] & 255L) << 32 | (b[i + 5] & 255L) << 40 | (b[i + 6] & 255L) << 48 | (long) b[i + 7] << 56; }
  private int at;
  /** The fingerprint of the state whose words begin at `from`. */
  long of(long[] w, int from, Kept kept) { at = from; return run(0, n, FP64.New(), w, kept); }
  private long run(int i, int end, long fp, long[] w, Kept kept) {
    while (i < end) switch (p[i]) {
      case BYTES: { int a = p[i + 1], z = p[i + 2]; for (int k = p[i + 3]; z - a >= 8; a += 8) fp = eight(later, fp, eights[k++]); if (a < z) fp = FP64.Extend(fp, c, a, z - a); i += 4; break; }
      case INT: fp = four(later, fp, (int) w[at++]); i++; break;
      case BOOL: fp = FP64.Extend(fp, w[at++] != 0 ? 't' : 'f'); i++; break;
      case STR: { byte[] s = text(kept, w[at++]); int m = s.length, a = 0; fp = four(later, fp, m); for (; m - a >= 8; a += 8) fp = eight(later, fp, long8(s, a)); if (a < m) fp = FP64.Extend(fp, s, a, m - a); i++; break; }
      case MOD: fp = FP64.Extend(fp, ModelValue.mvs[(int) w[at++]].val.getTok()); i++; break;
      case HELD: fp = kept.value(w[at++]).fingerPrint(fp); i++; break;
      case ANY: fp = kept.terms.print(Terms.form(w[at++]), fp); i++; break;
      case RANGE: { int lo = (int) w[at++], hi = (int) w[at++], k = new IntervalValue(lo, hi).size(); fp = FP64.Extend(fp, k); for (int j = 0; j < k; j++) fp = FP64.Extend(FP64.Extend(fp, INTVALUE), lo + j); i++; break; }
      case SET: {
        int[] l = sets.get(p[i + 1]); long[][] t = over.get(p[i + 1]); long[] v = alone.get(p[i + 1]); int m = p[i + 2], k = 0; for (int j = 0; j < m; j++) k += Long.bitCount(w[at + j]);
        fp = FP64.Extend(fp, k);
        for (int b = 0; b < m; b++) for (long bits = w[at++]; bits != 0; bits &= bits - 1) { int j = b * V.EACH + Long.numberOfTrailingZeros(bits); long[] y = t[j]; fp = y != null ? skip(y, fp) ^ v[j] : FP64.Extend(fp, c, l[j], l[j + 1] - l[j]); }
        i += 3; break;
      }
      case SEQ: {
        int k = p[i + 1], len = (int) w[at++]; fp = FP64.Extend(fp, len); i += 2;
        for (int j = 0; j < k; j++) { int next = p[i + 1]; if (j < len) fp = run(i + 2, next, fp, w, kept); else at += p[i]; i = next; }
        break;
      }
      default: throw new IllegalStateException();
    }
    return fp;
  }
}
