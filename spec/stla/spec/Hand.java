package stla.spec;

import java.util.Arrays;
import tlc2.tool.TLCState;

/**
 * The next states of the state that {@link Store} has in work that are written in another way than the equal ones in the store, as the actions have made them: in the order of {@link Live#list}. Only for temporal properties that print, because
 * nothing else can show it: whatever a predicate says is the same for equal states, see `spec/WHY.md`. With a view or symmetry there is {@link Kin} for it.
 */
final class Hand {
  private final Store store; Hand(Store s) { store = s; }
  /** Those that differ, by their place in the list: a row with its layout, or TLC's object. */
  private int[] at = new int[8]; private long[][] row = new long[8][]; private Pack[] pack = new Pack[8]; private TLCState[] state = new TLCState[8]; private int n;
  void begin() { Arrays.fill(state, 0, n, null); n = 0; }
  /** The next state at the place `i` has the number `k`, and its row with the layout `q` stands in `w` from `p` on. `s`: the state itself, if TLC has it. */
  void saw(int i, int k, long[] w, int p, Pack q, TLCState s) {
    if (store.stands(k, w, p, q)) return;
    if (n == at.length) { int m = n * 2; at = Arrays.copyOf(at, m); row = Arrays.copyOf(row, m); pack = Arrays.copyOf(pack, m); state = Arrays.copyOf(state, m); }
    at[n] = i; pack[n] = q; state[n] = s; row[n] = s != null ? null : Arrays.copyOfRange(w, p, p + q.total); n++;
  }
  /** Null if it stands in the store as it is. `s`: the state that it comes from. */
  TLCState state(int i, TLCState s) {
    int j = Arrays.binarySearch(at, 0, n, i); if (j < 0) return null; if (state[j] == null) state[j] = store.next(s, pack[j], row[j], 0); return state[j];
  }
  /** The forms of the values change: what stands in rows has to be read before that. */
  void read() { for (int j = 0; j < n; j++) if (state[j] == null) state[j] = store.next(pack[j], row[j], 0); }
}
