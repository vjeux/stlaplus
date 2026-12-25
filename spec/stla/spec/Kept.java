package stla.spec;

import java.util.Arrays;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.Value;
import util.UniqueString;

/**
 * What the numbers of a state stand for where they are no values themselves: values that stay as they are, and names. TLC's table of names
 * would have to be searched from its start for a number, so each worker keeps the names that it has seen, the same objects as in TLC's values.
 */
final class Kept {
  private Value[] values = new Value[16]; private int n;
  /** The numbers of values, and the answers to what the code has asked about them. */
  Terms terms;
  private UniqueString[] names = new UniqueString[256];
  /** Forgets the values, but not the names: the code has some of them in it. */
  void clear() { Arrays.fill(values, 0, n, null); n = 0; }
  int add(Value v) { if (n == values.length) values = Arrays.copyOf(values, n * 2); values[n] = v; return n++; }
  Value value(long k) { return values[(int) k]; }
  int add(UniqueString s) { int k = s.getTok(); if (k >= names.length) names = Arrays.copyOf(names, Math.max(k + 1, names.length * 2)); names[k] = s; return k; }
  /** Whether a name has a character that TLC's fingerprint takes only a part of; each one is looked at once. */
  private byte[] wide = new byte[256];
  boolean wide(UniqueString s) {
    int k = s.getTok(); if (k >= wide.length) wide = Arrays.copyOf(wide, Math.max(k + 1, wide.length * 2)); if (wide[k] == 0) wide[k] = (byte) (Shape.wide(s.toString()) ? 2 : 1); return wide[k] == 2;
  }
  UniqueString name(long k) { return names[(int) k]; }
  /** Its value: one for all states, like the text of a specification. */
  private StringValue[] texts = new StringValue[0];
  StringValue text(long k) { if (texts.length < names.length) texts = Arrays.copyOf(texts, names.length); StringValue v = texts[(int) k]; return v != null ? v : (texts[(int) k] = new StringValue(names[(int) k])); }
}
