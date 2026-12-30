package stla.spec;

/**
 * For several workers in the order of one, see {@link Crew#line}: one thread takes all lists of next states, so the less it has to do, the more workers count. Whoever has made some lists also looks at these states, as far as nothing depends on the order:
 *
 * - A state that stands in the table leaves the list. Nothing is ever taken out of the table, so it will be there later, too, and nothing comes of it. In most specifications these are nine of ten.
 * - So does a state outside of the constraints for which all else holds.
 * - A state that stays and for which all tests hold gets the bit {@link Loop#SURE}: only its place in the table is left to look for.
 * - All others stay as they are, where something does not hold or is not certain. Whoever takes the list looks at them once more, and comes to the same end when it is their turn.
 *
 * If a state had next states and none of them stays, one does, with the bit {@link Loop#OUTSIDE}: without any it would be a deadlock.
 *
 * It has the same argument as {@link Loop}. The lists of LISTS states from AHEAD on stand in OUT, and AT says where each one begins. The entries that stay move to the front; rbp is the place of the present one, and r15 where the next one goes that stays. PHASE is 0 at the beginning. The result is DONE, or HERE if a test
 * needs an answer for the state at PLACE: then PHASE is 1 if it has one now, and 2 if this state stays as it is.
 */
final class Sift extends Nexts {
  private static final int TO = Loop.START, GONE = Loop.SLOT;
  /** `inside`: the table has the states themselves. `before`: the constraints come before anything else, see `Store.tell`. `fills`: nobody has told the processor about the places in the table yet. */
  Sift(int row, int key, boolean inside, int[] holds, boolean before, boolean fills, boolean apart, boolean[] deep) {
    super(row, key, holds, apart, deep); int saved[] = {RBX, RBP, R12, R13, R14, R15}; words(row); enter(saved);
    int list = label(), each = label(), mark = label(), probe = label(), behind = label(), gone = label(), fresh = label(), stays = label(), same = label(), asks = label(), after = label(), next = label(), end = label(), out = label(), resume = label();
    move(RBX, RDI); load(R12, RBX, Loop.OUT * 8); load(R13, RBX, Loop.TABLE * 8); load(R14, RBX, Loop.ROWS * 8); load(RAX, RBX, Loop.PHASE * 8); test(RAX); jump(NE, resume);
    if (fills) {
      load(R9, R12, 0); load(RCX, RBX, Loop.SHIFT * 8);
      int first = label(), other = label(), all = label(); number(RBP, 2); here(first); op(CMP, RBP, R9); jump(GE, all); small(CMP, R12, RBP, 8, 0, 0); jump(L, other);
      load(RAX, R12, RBP, 8, (row + 1) * 8); shr(RAX); fetch(R13, RAX, 8, 0); number(ADD, RBP, step); jump(first); here(other); number(ADD, RBP, 2); jump(first); here(all);
      if (!inside) { // and about the rows whose numbers stand there: that is only a hint, see `Loop`
        int row1 = label(), other1 = label(), skip = label(), all1 = label(); number(RBP, 2); here(row1); op(CMP, RBP, R9); jump(GE, all1); small(CMP, R12, RBP, 8, 0, 0); jump(L, other1);
        load(RSI, R12, RBP, 8, (row + 1) * 8); move(RAX, RSI); shr(RAX); load(RAX, R13, RAX, 8, 0); test(RAX); jump(E, skip); move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, skip); move32(RAX, RAX); number(SUB, RAX, 1); known(RDX); fetch(RDX, -1, 1, 0);
        here(skip); number(ADD, RBP, step); jump(row1); here(other1); number(ADD, RBP, 2); jump(row1); here(all1);
      }
    }
    number(RBP, 2); number(R15, 2); load(RAX, RBX, Loop.AHEAD * 8); store(RAX, RBX, Loop.HEAD * 8);
    here(list);
    load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); op(CMP, RCX, RBX, Loop.LISTS * 8); jump(GE, end); load(RAX, RBX, RCX, 8, Loop.AT * 8 + 8); store(RAX, RBX, Loop.END * 8); store(R15, RBX, RCX, 8, Loop.AT * 8); set(0, RBX, GONE * 8);
    here(each);
    op(CMP, RBP, RBX, Loop.END * 8); jump(GE, after); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
    if (before) {
      int outside = label(), within = label(); limits(outside, asks); jump(within);
      here(outside); if (holds[Loop.IMPLIED] >= 0) { test(Loop.IMPLIED, asks); test(RAX); jump(E, stays); } if (holds[Loop.VALID] >= 0) { test(Loop.VALID, asks); test(RAX); jump(E, stays); } jump(gone);
      here(within);
    }
    if (holds[Loop.IMPLIED] >= 0) { test(Loop.IMPLIED, asks); test(RAX); jump(E, stays); }
    load(RSI, R12, RBP, 8, (row + 1) * 8); load(RCX, RBX, Loop.SHIFT * 8); move(RDI, RSI); shr(RDI); if (inside) { number(RSI, Long.MIN_VALUE); op(OR, RSI, R12, RBP, 8, 8); }
    // Another worker puts states there meanwhile: whoever sees a number also sees the row.
    here(probe); acquire(RAX, R13, RDI, 8); test(RAX); jump(E, fresh);
    if (inside) { op(CMP, RAX, RSI); jump(E, gone); }
    else { move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, behind); move32(RAX, RAX); number(SUB, RAX, 1); known(RDX); for (int j = 0; j < key; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); op(CMP, RAX, RDX, j * 8); jump(NE, behind); } jump(gone); }
    here(behind); number(ADD, RDI, 1); op(AND, RDI, RBX, Loop.MASK * 8); jump(probe);
    here(fresh);
    if (!before) limits(gone, asks); if (holds[Loop.VALID] >= 0) { test(Loop.VALID, asks); test(RAX); jump(E, stays); }
    if (Loop.tests(holds)) { load(RAX, R12, RBP, 8, 0); number(RDX, 1L << Loop.SURE); op(OR, RAX, RDX); store(RAX, R12, RBP, 8, 0); }
    here(stays); op(CMP, RBP, R15); jump(E, same); copy(step); here(same); number(ADD, RBP, step); number(ADD, R15, step); jump(each);
    here(gone); store(RBP, RBX, GONE * 8); number(ADD, RBP, step); jump(each);
    here(mark); copy(2); number(ADD, RBP, 2); number(ADD, R15, 2); jump(each);
    here(asks); store(RBP, RBX, Loop.PLACE * 8); store(R15, RBX, TO * 8); number(RAX, Loop.HERE); jump(out);
    here(resume); load(RBP, RBX, Loop.PLACE * 8); load(R15, RBX, TO * 8); number(CMP, RAX, 1); jump(E, each); jump(stays);
    here(after); load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); load(RAX, RBX, RCX, 8, Loop.AT * 8); op(CMP, RAX, R15); jump(NE, next); load(RCX, RBX, GONE * 8); test(RCX); jump(E, next);
    // Behind rbp nothing has changed yet, and in front of it is room for one.
    move(R8, RBP); move(RBP, RCX); copy(step); move(RBP, R8); load(RAX, R12, R15, 8, 0); number(RDX, 1L << Loop.OUTSIDE); op(OR, RAX, RDX); store(RAX, R12, R15, 8, 0); number(ADD, R15, step);
    here(next); number(RAX, 1); with(ADD, RBX, Loop.HEAD * 8, RAX); jump(list);
    here(end); store(R15, RBX, RCX, 8, Loop.AT * 8); store(R15, R12, 0); number(RAX, Loop.DONE);
    here(out); leave(saved);
  }
  /** Goes to `outside` if a constraint does not hold. */
  private void limits(int outside, int asks) { for (int i = Loop.STATE; i <= Loop.STEP; i++) if (holds[i] >= 0) { test(i, asks); test(RAX); jump(E, outside); } }
  private void copy(int n) { for (int j = 0; j < n; j++) { load(RAX, R12, RBP, 8, j * 8); store(RAX, R12, R15, 8, j * 8); } }
}
