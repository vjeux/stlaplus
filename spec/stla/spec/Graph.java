package stla.spec;

import java.util.Arrays;

/**
 * For temporal properties, the machine code of the search ({@link Loop}) also writes down the behavior graph: the records of the states that it has done, see {@link Records}. This class says where all of that stands, behind the words of the
 * loop.
 *
 * The predicates are pieces of code, see {@link Tests}: those that only ask, those for ENABLED, for steps, for states, and for the nodes of the tableaux. First come their addresses, then two arrays of registers: one for tests of steps, with the row of the state from
 * word 1 on, that of the next state behind it, and what the pieces for ENABLED say; and one for tests that look at one row only. Then come the records, one behind the other, and behind them what is said about the nodes of each new state, in
 * the order of their numbers.
 */
final class Graph {
  /** How many pieces of code there are of each kind, in this order; and for each the word of the registers that says where it goes on, or 0. */
  final int asks, enabled, steps, states, nodes; final int[] holds;
  /** For each piece for nodes the number of its first bit; how many words a state has for its nodes. */
  final int[] bit; final int words;
  /** Words for a step, and whether what is said about it stands beside the number of the state. */
  final int each; final boolean packed;
  /** Whether nothing is said about steps here, because it is worked out later: see {@link Tests#late}. */
  final boolean late;
  /** The first word of the addresses, of the registers for steps, of those for one row, and of the records; and how many words there are for records. */
  final int code, two, one, from; private final int row; private int room; /** The pieces themselves. */ final Code[] pieces;
  /** `-Dstla.compile.graph.room=N`: at least so many words, for tests. */
  private static final int LEAST = Integer.getInteger("stla.compile.graph.room", 1 << 14);

  Graph(int row, int at, int asks, int enabled, int steps, int states, int[] bit, Records r, int[] holds, int two, int one, boolean late, Code[] pieces) {
    this.late = late; this.pieces = pieces; this.asks = asks; this.row = row; this.enabled = enabled; this.steps = steps; this.states = states; this.bit = bit; nodes = bit.length; words = r.nodes; each = r.each; packed = r.packed; this.holds = holds; code = at; this.two = at + holds.length; this.one = this.two + two; from = this.one + one;
  }
  /** Whether what the tests say about a step has room beside the hash of a next state in the lists, so that whoever makes these can work it out, see {@link Sift}. */
  boolean said() { return packed && steps == 1; }
  /** The most words that the records of so many states can take that get their lists at once, if these have `out` words. */
  private int round(int out) { return (out / (row + 2) + 1) * each + Loop.MANY * (1 + each + states); }
  /** The words of the loop, with room for records, if the lists have `out` words. */
  long[] make(long[] w, int out) { room = Math.max(LEAST, 2 * round(out)); return Arrays.copyOf(w, from + room + room / each * words); }
  /** Nothing is written down yet. The lists can be longer than they were when these words were made. */
  long[] begin(long[] w, int out) { if (room < 2 * round(out)) w = make(w, out); w[Loop.EDGE] = w[Loop.FROM] = from; w[Loop.NEWS] = from + room; w[Loop.LAST] = from + room - round(out); return w; }
  /** The lists are longer now: `out` words. What is written down stays, and there is room for a round with these lists. */
  long[] grow(long[] w, int out) {
    int old = from + room, more = more(w, out); if (more == room) { w[Loop.LAST] = old - round(out); return w; }
    room = more; long[] n = Arrays.copyOf(w, from + room + room / each * words); int now = from + room; System.arraycopy(w, old, n, now, (int) w[Loop.NEWS] - old); n[Loop.NEWS] += now - old; n[Loop.LAST] = now - round(out); return n;
  }
  /** How many words the records can take after that. */
  int more(long[] w, int out) { return Math.max(room, Math.max((int) w[Loop.EDGE] - from + round(out), 2 * round(out))); }
  /** Words that the records can take, and the most next states in them. */
  int room() { return room; }
  int most() { return room / each; }
  /** The code has not written behind the end. */
  void check(long[] w) { if (w[Loop.EDGE] > from + room || w[Loop.NEWS] > w.length) throw new IllegalStateException("no room for the behavior graph"); }
}
