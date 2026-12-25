package stla.spec;

import java.util.Arrays;
import java.util.HashMap;
import tlc2.tool.TLCState;

/**
 * The next states of the state that {@link Store} has in work, as TLC has them at hand. With a view or symmetry they can be others than those that stand for their kind in the store, and what the predicates in temporal properties say depends on
 * that. Each one is in here once, in the order in which TLC finds them, as in TLC's `SetOfStates`: two that are only alike are two.
 */
final class Kin {
  private final Store store;
  /** How many there are; for each its number, its row with the layout of the row, and TLC's object: there is a row or an object. */
  int n; int[] number = new int[16]; private long[][] row = new long[16][]; private Pack[] pack = new Pack[16]; private TLCState[] state = new TLCState[16];
  /** The last one with the same number that stands in front of it, or -1; and the last one for each number, if there are many. */
  private int[] before = new int[16]; private final HashMap<Integer, Integer> last = new HashMap<>();
  Kin(Store s) { store = s; }

  void begin() { Arrays.fill(state, 0, n, null); n = 0; closed = false; last.clear(); }
  private int last(int k) { if (n > 16) { Integer i = last.get(k); return i == null ? -1 : i; } for (int i = n; i-- > 0; ) if (number[i] == k) return i; return -1; }
  /** The next state with the number `k`. Its row with the layout `q` stands in `w` from `p` on. `s`: the state itself, if TLC has it. False if it is there already. */
  boolean add(int k, long[] w, int p, Pack q, TLCState s) {
    int l = last(k); for (int i = l; i >= 0; i = before[i]) if (same(i, w, p, q)) return false;
    if (n == number.length) { int m = n * 2; number = Arrays.copyOf(number, m); row = Arrays.copyOf(row, m); pack = Arrays.copyOf(pack, m); state = Arrays.copyOf(state, m); before = Arrays.copyOf(before, m); }
    long[] r = row[n]; if (r == null || r.length != q.total) row[n] = r = new long[q.total]; System.arraycopy(w, p, r, 0, q.total);
    number[n] = k; pack[n] = q; state[n] = s; before[n] = l; n++;
    if (n == 17) for (int i = 0; i < 17; i++) last.put(number[i], i); else if (n > 17) last.put(k, n - 1);
    return true;
  }
  /** Whether it is the same state for TLC: all words but the key, and without the forms. */
  private boolean same(int i, long[] w, int p, Pack q) {
    if (pack[i] != q) return state(i).equals(store.next(q, w, p));
    long[] r = row[i]; for (int j = 1; j < q.body; j++) if (r[j] != w[p + j]) return false; return true;
  }
  /** At the end TLC puts the state itself into its set. */
  private boolean closed, own; private int self;
  void close(int me, long[] w, int p, Pack q) { if (closed) return; closed = true; own = !add(me, w, p, q, null); self = n - 1; if (own) for (int i = last(me); i >= 0; i = before[i]) if (same(i, w, p, q)) self = i; }
  /** Whether an action leads from the state to itself, and where the state stands in here. */
  boolean own() { return own; }
  int self() { return self; }
  /** How many TLC has found, without the state itself if no action leads to it. */
  int found() { return closed && !own ? n - 1 : n; }

  /** The row of one, if there is one for the layout `q`. */
  boolean row(int i, Pack q, long[] to, int at) { if (pack[i] != q) return false; System.arraycopy(row[i], 0, to, at, q.total); return true; }
  TLCState state(int i) { if (state[i] == null) state[i] = store.next(pack[i], row[i], 0); return state[i]; }
  /** The forms of the values change: what stands in rows has to be read before that. */
  void read() { for (int i = 0; i < n; i++) { state(i); pack[i] = null; } }
}
