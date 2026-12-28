package stla.spec;

import java.util.Arrays;

/**
 * The behavior graph of {@link Live}, as it is written down while the states are done, by machine code ({@link Graph}) or one by one. Each state that is done has a record:
 *
 * - one word: how many words its steps take;
 * - for each next state inside of the constraints, in the order in which they are found, and as often: one word with its number in the lower half; bit 32 says that it was new; and what the tests say about the step;
 * - the same for the step from the state to itself, whether it is one of these or not;
 * - what the tests say about the state.
 *
 * What the tests say is written in words of 62 bits, as many as a piece of code can say at once (`-Dstla.compile.word=N`: fewer, for tests). Bit 33 says that this is known; else {@link Tests} works it out when somebody needs it. If there are at most 30 tests of steps, their bits stand from bit 34 on in the word with the number; else they have words of their own behind it.
 *
 * What is said about the nodes of the tableaux is known before a state is done. So it stands beside the records, by the number of the state, in words of 64 bits.
 */
final class Records {
  static final int WORD = Math.min(62, Integer.getInteger("stla.compile.word", 62)), LOW = 34; static final long SAID = 1L << 33;
  /** Words for a step, for what is said about a step, a state, and the nodes; and whether what is said about a step stands beside its number. */
  final int each, steps, states, nodes; final boolean packed;
  /** The pieces with the records. One record alone goes into the piece in work, of which `used` words are taken; many at once get a piece of their own. */
  private static final int PART = 1 << 15; private long[][] parts = new long[16][]; private int many; private int part = -1, used;
  /** For each state where its record stands: the number of the piece from 1 on, and the place in it; 0 if it is not done. And what is said about its nodes. */
  private static final int BITS = 13, ROWS = 1 << BITS; private long[][] at = new long[16][]; private long[][] said = new long[16][]; private int rows;

  Records(int stepTests, int stateTests, int nodeWords) { packed = stepTests <= Math.min(WORD, 64 - LOW); steps = words(stepTests); each = packed ? 1 : 1 + steps; states = words(stateTests); nodes = nodeWords; }
  static int words(int tests) { return (tests + WORD - 1) / WORD; }

  /** Words of memory that are needed for so many states. */
  long rows(long states) { long k = states - ((long) rows << BITS); return k <= 0 ? 0 : (k + ROWS - 1 >> BITS) * (long) (ROWS + 2) * (1 + nodes); }
  /** Words of memory that are needed for `n` words with records. */
  long memory(long n) { return part >= 0 && n <= parts[part].length - used ? 0 : 2 + (n > PART / 4 ? n : PART); }
  /** The most words of memory that are needed for at most `n` words with records: fewer of them can take more, because they begin a new piece. */
  long most(long n) { return part >= 0 && n <= parts[part].length - used ? 0 : 2 + Math.max(n, PART); }
  /** Words of memory in all pieces. */
  long held() { long n = (long) rows * ROWS * (1 + nodes); for (int i = 0; i < many; i++) n += parts[i].length; return n; }
  /** Makes room for so many states. */
  void room(long states) {
    while ((long) rows << BITS < states) { if (rows == at.length) { at = Arrays.copyOf(at, rows * 2); said = Arrays.copyOf(said, rows * 2); } long[] a = new long[ROWS], s = nodes == 0 ? null : new long[ROWS * nodes]; at[rows] = a; said[rows++] = s; }
  }
  /** Copies `n` words with records from `w`, and answers with the place where they stand now. */
  long put(long[] w, int from, int n) {
    int p = part, a = used;
    if (p >= 0 && n <= parts[p].length - used) used += n;
    else { boolean own = n > PART / 4; long[] l = new long[own ? n : PART]; if (many == parts.length) parts = Arrays.copyOf(parts, many * 2); p = many++; parts[p] = l; a = 0; if (!own) { part = p; used = n; } }
    System.arraycopy(w, from, parts[p], a, n); return (long) (p + 1) << 32 | a;
  }
  /** The record of state `k` stands there. Nobody else may look at it before. */
  void set(int k, long place) { at[k >> BITS][k & ROWS - 1] = place; }
  /** Where the record of a state stands; 0 if it is not done. */
  long at(int k) { return at[k >> BITS][k & ROWS - 1]; }
  /** The piece for such a place; the place in it is the lower half. */
  long[] part(long place) { return parts[(int) (place >>> 32) - 1]; }

  /** A word of what is said about the step at `i` of the piece `r`. */
  long step(long[] r, int i, int word) { return packed ? r[i] >>> LOW : r[i + 1 + word]; }
  /** A word about the nodes of a state. */
  long node(int k, int word) { return said[k >> BITS][(k & ROWS - 1) * nodes + word]; }
  void node(int k, int word, long bits) { said[k >> BITS][(k & ROWS - 1) * nodes + word] |= bits; }
  void clear(int k) { for (int i = 0; i < nodes; i++) said[k >> BITS][(k & ROWS - 1) * nodes + i] = 0; }
  void drop() { parts = at = said = null; }
}
