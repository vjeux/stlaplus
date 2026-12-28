package stla.spec;

/**
 * Moves what stands in the table of {@link Store} into a larger one, as machine code. The places of the old one are in the order of the hashes, so both tables are walked from one end to the other, and hardly anything has to wait for memory.
 *
 * It has three arguments: the words below, the old table, and the new one, which is empty.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `grower`, from src/visit.blood.
 */
final class Grow extends Asm {
  /** The first place of the old table and the one behind the last; by how much a hash is shifted for its place in the new one, and the bits of a place there. */
  private static final int FROM = 0, TO = 1, SHIFT = 2, MASK = 3;
  /** `inside`: the table has the states themselves with the highest bit set, see `Store.inside`; else a hash is in the upper half of each entry. */
  private Grow(boolean inside) {
    int each = label(), probe = label(), put = label(), done = label();
    load(R8, RDI, TO * 8); lea(R8, RSI, R8, 8, 0); load(RAX, RDI, FROM * 8); lea(RSI, RSI, RAX, 8, 0); load(RCX, RDI, SHIFT * 8); load(R9, RDI, MASK * 8); if (inside) number(R11, Pack.MIX);
    here(each); op(CMP, RSI, R8); jump(GE, done); load(RAX, RSI, 0); number(ADD, RSI, 8); test(RAX); jump(E, each);
    move(R10, RAX); if (inside) { shl(R10, 1); shr(R10, 1); move(RDI, R10); shr(RDI, 32); op(XOR, R10, RDI); times(R10, R11); } shr(R10);
    here(probe); small(CMP, RDX, R10, 8, 0, 0); jump(E, put); number(ADD, R10, 1); op(AND, R10, R9); jump(probe);
    here(put); store(RAX, RDX, R10, 8, 0); jump(each);
    here(done); back();
  }
  /** The two kinds of it, as soon as somebody needs them; 0 before that, and -1 where there can be none. */
  private static final long[] at = new long[2];
  /** So many places at once: whoever wants to stop this thread waits until they are done. */
  private static final int SOME = 1 << 18;
  /** False if there is no code for it, and nothing has happened. */
  static synchronized boolean move(long[] from, long[] to, int shift, boolean inside) {
    int k = inside ? 1 : 0; if (at[k] == 0) { long a = Machine.works() ? Machine.code(new Grow(inside).code()) : 0; at[k] = a == 0 ? -1 : a; } if (at[k] == -1) return false;
    long[] w = {0, 0, shift, to.length - 1}; for (int i = 0; i < from.length; i += SOME) { w[FROM] = i; w[TO] = Math.min(from.length, i + SOME); Machine.run(at[k], w, from, to); } return true;
  }
}
