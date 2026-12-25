package java.lang;

import java.util.Arrays;

/**
 * Follows the values on the stack through the code of a method: which instruction put each of them there. A value that can come
 * from several places has none. This is how Java finds out what was null.
 *
 * Java goes through the code from the first instruction to the last, and each one that it has reached hands on what is known there. It does so again while some are
 * still missing and new ones are reached, and stops when it comes to the instruction that failed. So what gets there later, from behind in a loop, does not count.
 */
final class NullFlow {
  static final int MANY = -1;
  /** For each instruction how many places it takes from the stack and how many it puts there. x: that depends; e: nothing follows. */
  private static final String EFFECT = "00010101010101010102" + "02010101020201010101" + "02010201020101010101" + "02020202010101010202"
    + "02020101010121222122" + "21212121102010201010" + "10101020202020101010" + "10202020201010101030" + "403040303030301020xx"
    + "xxxxxxxxxxxx21422142" + "21422142214221422142" + "21422142214211221122" + "21322132213221422142" + "21420012111221212211"
    + "12122122211111114121" + "21414110101010101020" + "20202020202020000100" + "1010eeeeeeeeeeeexxxx" + "xxxxxxxxxxxxxx011111"
    + "11eexx111010xxxx1010" + "0001";

  private final byte[] file;
  private final int[] at;
  final byte[] code;
  /** By the place of an instruction: where each value on the stack comes from. A long or double has two places. */
  final int[][] from;
  /** Local variables that were written before an instruction, one bit for each. */
  final long[] written;
  private boolean news;

  /** `file` is a class file, and `at` has the places of its constants. `failed` is the instruction that met a null. */
  NullFlow(byte[] file, int[] at, byte[] code, int[] handlers, int failed) {
    this.file = file; this.at = at; this.code = code;
    from = new int[code.length][];
    written = new long[code.length];
    reach(0, new int[0], 0);
    // Where an exception is caught nothing is known, and of the exception only where it is.
    for (int i = 2; i < handlers.length; i += 4) if (from[handlers[i]] == null) reach(handlers[i], new int[] {handlers[i]}, 0);
    for (boolean missing = true; missing && news; ) {
      missing = news = false;
      for (int pc = 0; pc < code.length; ) {
        if (from[pc] == null) missing = true; else step(pc);
        pc += length(pc);
        if (pc == failed && from[pc] != null) return;
      }
    }
  }

  int u1(int p) { return code[p] & 255; }
  int u2(int p) { return (code[p] & 255) << 8 | code[p + 1] & 255; }
  int s2(int p) { return (short) u2(p); }
  private int s4(int p) { return u2(p) << 16 | u2(p + 2); }
  int f2(int p) { return (file[p] & 255) << 8 | file[p + 1] & 255; }
  String utf(int i) {
    int p = at[i], n = f2(p + 1), k = 0;
    char[] r = new char[n];
    for (int q = p + 3, end = q + n; q < end; ) {
      int c = file[q++] & 255;
      if (c >= 0xe0) { c = (c & 15) << 12 | (file[q] & 63) << 6 | file[q + 1] & 63; q += 2; } else if (c >= 0xc0) c = (c & 31) << 6 | file[q++] & 63;
      r[k++] = (char) c;
    }
    return new String(r, 0, k);
  }
  /** Class, name and type of the field or method that an instruction names. */
  String[] member(int pc) { int p = at[u2(pc + 1)], q = at[f2(p + 3)]; return new String[] {file[p] == 18 ? "" : utf(f2(at[f2(p + 1)] + 1)), utf(f2(q + 1)), utf(f2(q + 3))}; }

  static int size(char type) { return type == 'J' || type == 'D' ? 2 : type == 'V' ? 0 : 1; }
  /** Places that the parameters take. */
  static int sizes(String desc) {
    int n = 0;
    for (int i = 1; desc.charAt(i) != ')'; i++) {
      n += size(desc.charAt(i));
      while (desc.charAt(i) == '[') i++;
      if (desc.charAt(i) == 'L') i = desc.indexOf(';', i);
    }
    return n;
  }

  /** The instruction that put the value there which has so many places above it, or MANY. */
  int source(int pc, int above) { int[] s = from[pc]; return s == null || above >= s.length ? MANY : s[s.length - 1 - above]; }

  /** What is known here comes together with what was known there. The two stay together: the next place that the same instruction leads to gets both. */
  private long reach(int pc, int[] s, long w) {
    int[] old = from[pc];
    if (old == null) news = true; else for (int i = 0; i < old.length && i < s.length; i++) if (old[i] != s[i]) s[i] = MANY;
    from[pc] = s.clone();
    return written[pc] |= w;
  }

  private void step(int pc) {
    int op = u1(pc), next = pc + length(pc);
    long w = written[pc];
    int[] s = from[pc];
    boolean wide = op == 196;
    if (wide) op = u1(pc + 1);
    if (op >= 54 && op <= 78 || op == 132) {
      int i = op > 58 && op != 132 ? (op - 59) % 4 : wide ? u2(pc + 2) : u1(pc + 1);
      if (i < 64) w |= 1L << i;
      if (i < 63 && (op == 55 || op == 57 || op >= 63 && op <= 66 || op >= 71 && op <= 74)) w |= 2L << i;
    }
    int[] r = result(op, pc, s);
    if (r == null) return;
    r = r.clone();
    if (op == 168 || op == 201) reach(next, s.clone(), w); else if (op < 167 || op > 171 && op < 200) w = reach(next, r, w);
    if (op >= 153 && op <= 168 || op == 198 || op == 199) reach(pc + s2(pc + 1), r, w);
    else if (op == 200 || op == 201) reach(pc + s4(pc + 1), r, w);
    else if (op == 170 || op == 171) {
      int p = pc + 4 & ~3, n = op == 170 ? s4(p + 8) - s4(p + 4) + 1 : s4(p + 4);
      w = reach(pc + s4(p), r, w);
      for (int i = 0; i < n; i++) w = reach(pc + s4(p + 12 + (op == 170 ? 4 : 8) * i), r, w);
    }
  }

  /** The stack after an instruction, or null if none follows. */
  private int[] result(int op, int pc, int[] s) {
    int n = s.length, take = EFFECT.charAt(2 * op) - '0', give = EFFECT.charAt(2 * op + 1) - '0';
    if (EFFECT.charAt(2 * op) == 'e') return null;
    if (op == 192) return s; // a cast leaves the value where it was
    if (op >= 89 && op <= 94) {
      // Copies of the top one or two places go below those that follow them.
      int k = op < 92 ? 1 : 2, under = (op - 89) % 3;
      int[] r = Arrays.copyOf(s, n + k);
      System.arraycopy(s, n - k - under, r, n - under, k + under);
      System.arraycopy(s, n - k, r, n - k - under, k);
      return r;
    }
    if (op == 95) { int[] r = s.clone(); r[n - 1] = s[n - 2]; r[n - 2] = s[n - 1]; return r; }
    if (op == 197) { take = code[pc + 3] & 255; give = 1; }
    if (op >= 178 && op <= 181) {
      int k = size(member(pc)[2].charAt(0));
      take = (op == 178 || op == 180 ? 0 : k) + (op >= 180 ? 1 : 0);
      give = op == 178 || op == 180 ? k : 0;
    }
    if (op >= 182 && op <= 186) {
      String d = member(pc)[2];
      take = sizes(d) + (op == 184 || op == 186 ? 0 : 1);
      give = size(d.charAt(d.indexOf(')') + 1));
    }
    int[] r = Arrays.copyOf(s, n - take + give);
    for (int i = n - take; i < r.length; i++) r[i] = pc;
    return r;
  }

  /** Bytes of an instruction. */
  int length(int pc) {
    int op = u1(pc);
    if (op == 170 || op == 171) { int p = pc + 4 & ~3; return (op == 170 ? p + 12 + 4 * (s4(p + 8) - s4(p + 4) + 1) : p + 8 + 8 * s4(p + 4)) - pc; }
    if (op == 196) return u1(pc + 1) == 132 ? 6 : 4;
    if (op == 16 || op == 18 || op >= 21 && op <= 25 || op >= 54 && op <= 58 || op == 169 || op == 188) return 2;
    if (op == 17 || op == 19 || op == 20 || op == 132 || op >= 153 && op <= 168 || op >= 178 && op <= 184 || op == 187 || op == 189 || op == 192 || op == 193 || op == 198 || op == 199) return 3;
    return op == 197 ? 4 : op == 185 || op == 186 || op == 200 || op == 201 ? 5 : 1;
  }
}
