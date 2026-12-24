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
  private static final int BYTES = 1, INT = 2, BOOL = 3, STR = 4, MOD = 5, HELD = 6, SET = 7, RANGE = 8, SEQ = 9;
  private int[] p = new int[16]; private int n;
  private final ByteArrayOutputStream same = new ByteArrayOutputStream(); private byte[] c;
  /** Where the bytes of the members of a set stand: for each list the first place, and one place more than it has members. */
  private final List<int[]> sets = new ArrayList<>();
  /** Words of the state. */
  final int words;

  Print(V[] state) {
    int k = 0;
    for (V v : state) { add(v); k += V2.registers(v, new ArrayList<>()).size(); }
    words = k; c = same.toByteArray();
  }

  private void op(int... l) { for (int x : l) { if (n == p.length) p = Arrays.copyOf(p, n * 2); p[n++] = x; } }
  /** Where the last piece of constant bytes begins in the program, if nothing came after it. */
  private int open = -1;
  private void constant(Runnable r) {
    int from = same.size(); r.run(); int to = same.size();
    if (from == to) return;
    if (open >= 0) { p[open + 2] = to; return; }
    open = n; op(BYTES, from, to);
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
    else if (v instanceof V.Range) { constant(() -> one(SETENUMVALUE)); dynamic(RANGE); }
    else if (v instanceof V.Set) {
      constant(() -> one(SETENUMVALUE));
      Value[] l = ((V.Set) v).list; int[] at = new int[l.length + 1];
      for (int i = 0; i < l.length; i++) { at[i] = same.size(); bytes(l[i]); }
      at[l.length] = same.size(); sets.add(at); dynamic(SET, sets.size() - 1);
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

  private int at;
  /** The fingerprint of the state whose words begin at `from`. */
  long of(long[] w, int from, List<Value> held) { at = from; return run(0, n, FP64.New(), w, held); }
  private long run(int i, int end, long fp, long[] w, List<Value> held) {
    while (i < end) switch (p[i]) {
      case BYTES: fp = FP64.Extend(fp, c, p[i + 1], p[i + 2] - p[i + 1]); i += 3; break;
      case INT: fp = FP64.Extend(fp, (int) w[at++]); i++; break;
      case BOOL: fp = FP64.Extend(fp, w[at++] != 0 ? 't' : 'f'); i++; break;
      case STR: { String s = UniqueString.uidToUniqueString((int) w[at++]).toString(); fp = FP64.Extend(FP64.Extend(fp, s.length()), s); i++; break; }
      case MOD: fp = FP64.Extend(fp, ModelValue.mvs[(int) w[at++]].val.getTok()); i++; break;
      case HELD: fp = held.get((int) w[at++]).fingerPrint(fp); i++; break;
      case RANGE: { int lo = (int) w[at++], hi = (int) w[at++], k = new IntervalValue(lo, hi).size(); fp = FP64.Extend(fp, k); for (int j = 0; j < k; j++) fp = FP64.Extend(FP64.Extend(fp, INTVALUE), lo + j); i++; break; }
      case SET: {
        int[] l = sets.get(p[i + 1]); long bits = w[at++];
        fp = FP64.Extend(fp, Long.bitCount(bits));
        for (; bits != 0; bits &= bits - 1) { int j = Long.numberOfTrailingZeros(bits); fp = FP64.Extend(fp, c, l[j], l[j + 1] - l[j]); }
        i += 2; break;
      }
      case SEQ: {
        int k = p[i + 1], len = (int) w[at++]; fp = FP64.Extend(fp, len); i += 2;
        for (int j = 0; j < k; j++) { int next = p[i + 1]; if (j < len) fp = run(i + 2, next, fp, w, held); else at += p[i]; i = next; }
        break;
      }
      default: throw new IllegalStateException();
    }
    return fp;
  }
}
