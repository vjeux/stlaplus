package stla.spec;

/**
 * Moves what stands in the table of {@link Store} into a larger one, as machine code. The places of the old one are in the order of the hashes, so both tables are walked from one end to the other, and hardly anything has to wait for memory.
 *
 * Its argument has the words below, with the addresses of the old table and of the new one, which is empty.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `grower`, from src/visit.blood.
 */
final class Grow extends Asm {
  /**
   * The first place of the old table and the one behind the last; by how much a hash is shifted for its place in the new one, and the bits of a place there; and both tables. For a slice, MASK has the bits of a place in the old one, and behind that stand the first place of its part in the new one, the one behind the last,
   * where it ends in any case, and how many entries there was no room for, with a list of them.
   */
  static final int FROM = 0, TO = 1, SHIFT = 2, MASK = 3, OLD = 4, NEW = 5, START = 6, STOP = 7, END = 8, LATE = 9;
  /** `inside`: the table has the states themselves with the highest bit set, see `Store.inside`; else a hash is in the upper half of each entry. */
  private Grow(boolean inside) {
    int each = label(), probe = label(), put = label(), done = label();
    load(RSI, RDI, OLD * 8); load(RDX, RDI, NEW * 8); load(R8, RDI, TO * 8); lea(R8, RSI, R8, 8, 0); load(RAX, RDI, FROM * 8); lea(RSI, RSI, RAX, 8, 0); load(RCX, RDI, SHIFT * 8); load(R9, RDI, MASK * 8); if (inside) number(R11, Pack.MIX);
    here(each); op(CMP, RSI, R8); jump(GE, done); load(RAX, RSI, 0); number(ADD, RSI, 8); test(RAX); jump(E, each);
    move(R10, RAX); hash(inside); shr(R10);
    here(probe); small(CMP, RDX, R10, 8, 0, 0); jump(E, put); number(ADD, R10, 1); op(AND, R10, R9); jump(probe);
    here(put); store(RAX, RDX, R10, 8, 0); jump(each);
    here(done); back();
  }
  /** r10 = the hash of the entry there. Changes rdi for some of them, so nobody needs its words any more. */
  private void hash(boolean inside) { if (inside) { shl(R10, 1); shr(R10, 1); move(RDI, R10); shr(RDI, 32); op(XOR, R10, RDI); times(R10, R11); } }
  /**
   * The same for one slice, while other threads do the others. Nobody else writes to its part of the new table. The entries that belong to it stand in the slice of the old one or right behind it, with no empty place in between; so it goes on up to the first empty place, and leaves out those of its neighbors. It looks at each place only once: in a table that is nearly full there may be no empty place up to where it began. An
   * entry that finds no place in its part comes into the list, and the store does it afterwards.
   */
  private Grow(boolean inside, int no) {
    int each = label(), probe = label(), put = label(), done = label(), empty = label(), late = label(); enter(RBX, RBP, R12, R13, R14, R15);
    move(RBX, RDI); load(RSI, RBX, OLD * 8); load(RDX, RBX, NEW * 8); load(R15, RBX, FROM * 8); load(R13, RBX, TO * 8); load(R12, RBX, END * 8); load(RCX, RBX, SHIFT * 8); load(R9, RBX, MASK * 8); load(R14, RBX, STOP * 8); load(R8, RBX, START * 8); if (inside) number(R11, Pack.MIX);
    // r15: the place in the old table, which can go on at its begin; r13: the end of the slice; r12: where it began, once around; r8 and r14: its part of the new one.
    here(each); op(CMP, R15, R12); jump(GE, done); move(RBP, R15); op(AND, RBP, R9); load(RAX, RSI, RBP, 8, 0); number(ADD, R15, 1); test(RAX); jump(E, empty);
    move(R10, RAX); hash(inside); shr(R10); op(CMP, R10, R8); jump(L, each); op(CMP, R10, R14); jump(GE, each);
    here(probe); small(CMP, RDX, R10, 8, 0, 0); jump(E, put); number(ADD, R10, 1); op(CMP, R10, R14); jump(L, probe);
    here(late); load(RDI, RBX, LATE * 8); store(RAX, RBX, RDI, 8, (LATE + 1) * 8); number(ADD, RDI, 1); store(RDI, RBX, LATE * 8); number(CMP, RDI, ROOM); jump(L, each); jump(done);
    here(put); store(RAX, RDX, R10, 8, 0); jump(each);
    here(empty); op(CMP, R15, R13); jump(LE, each); // the empty place was still inside of the slice
    here(done); store(R15, RBX, FROM * 8); leave(RBX, RBP, R12, R13, R14, R15);
  }
  /** So many can come into the list. Then the code comes back, FROM says where it goes on, and somebody makes room. */ static final int ROOM = 1000;
  /** The code for slices, the same for all threads; 0 if there is none. */
  private static final long[] parts = new long[2];
  static synchronized long part(boolean inside) { int k = inside ? 1 : 0; if (parts[k] == 0) { long a = Machine.works() ? Machine.code(new Grow(inside, 0).code()) : 0; parts[k] = a == 0 ? -1 : a; } return Math.max(0, parts[k]); }
  /** The two kinds of it, as soon as somebody needs them; 0 before that, and -1 where there can be none. */
  private static final long[] at = new long[2];
  /** So many places at once: whoever wants to stop this thread waits until they are done. */
  private static final int SOME = 1 << 18;
  /** The addresses of both tables, and their places. False if there is no code for it, and nothing has happened. */
  static synchronized boolean move(long from, long places, long to, long larger, int shift, boolean inside) {
    int k = inside ? 1 : 0; if (at[k] == 0) { long a = Machine.works() ? Machine.code(new Grow(inside).code()) : 0; at[k] = a == 0 ? -1 : a; } if (at[k] == -1) return false;
    long[] w = {0, 0, shift, larger - 1, from, to}, no = new long[1]; for (long i = 0; i < places; i += SOME) { w[FROM] = i; w[TO] = Math.min(places, i + SOME); Machine.run(at[k], w, no, no); } return true;
  }
}
