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
 * With temporal properties each step inside of the constraints is one of the behavior graph, so known states stay, too. In many of these specifications most of the time goes into the tests of steps. So where {@link Graph#said} says that there is room, they are worked out here: for each next state that stays, they stand in
 * the lower half of its hash, with bit 31, and for the step from the state to itself in {@link Loop#OWN}. Nobody needs that half of the hash. If a piece of code asks for something that has no answer now, all that is not known yet is left to whoever takes the list, and OWN is 0.
 *
 * It has the same argument as {@link Loop}. The lists of LISTS states from AHEAD on stand in OUT, and AT says where each one begins. The entries that stay move to the front; rbp is the place of the present one, and r15 where the next one goes that stays. PHASE is 0 at the beginning. The result is DONE, or HERE if a test
 * needs an answer for the state at PLACE: then PHASE is 1 if it has one now, and 2 if this state stays as it is.
 * The result is TESTS if the piece with the number in NUMBER did not get through, which has said ASKED: then PHASE is 3 or 4 if it can now, for a piece about ENABLED or about steps, and 5 if it can't.
 */
final class Sift extends Nexts {
  private static final int TO = Loop.START, GONE = Loop.SLOT;
  /** `inside`: the table has the states themselves. `before`: the constraints come before anything else, see `Store.tell`. `fills`: nobody has told the processor about the places in the table yet. */
  Sift(int row, int key, boolean inside, int[] holds, boolean before, boolean fills, boolean apart, boolean[] deep, Graph graph) {
    super(row, key, holds, apart, deep); this.graph = graph; boolean said = graph != null && graph.said(); int sure = label(), known = graph != null ? sure : label(), steps = label(), again = label(), no = label(); int saved[] = {RBX, RBP, R12, R13, R14, R15}; words(row); enter(saved);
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
    if (inside) { op(CMP, RAX, RSI); jump(E, known); }
    else { move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, behind); move32(RAX, RAX); number(SUB, RAX, 1); known(RDX); for (int j = 0; j < key; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); op(CMP, RAX, RDX, j * 8); jump(NE, behind); } jump(known); }
    here(behind); number(ADD, RDI, 1); op(AND, RDI, RBX, Loop.MASK * 8); jump(probe);
    here(fresh);
    if (!before) limits(gone, asks); if (holds[Loop.VALID] >= 0) { test(Loop.VALID, asks); test(RAX); jump(E, stays); }
    here(sure); if (Loop.tests(holds)) { load(RAX, R12, RBP, 8, 0); number(RDX, 1L << Loop.SURE); op(OR, RAX, RDX); store(RAX, R12, RBP, 8, 0); }
    here(stays); op(CMP, RBP, R15); jump(E, same); copy(step); here(same); number(ADD, RBP, step); number(ADD, R15, step); jump(each);
    if (graph == null) here(known); here(gone); store(RBP, RBX, GONE * 8); number(ADD, RBP, step); jump(each);
    here(mark); copy(2); number(ADD, RBP, 2); number(ADD, R15, 2); jump(each);
    here(asks); store(RBP, RBX, Loop.PLACE * 8); store(R15, RBX, TO * 8); number(RAX, Loop.HERE); jump(out);
    here(resume); load(RBP, RBX, Loop.PLACE * 8); load(R15, RBX, TO * 8); number(CMP, RAX, 1); jump(E, each); if (said) { number(CMP, RAX, 3); jump(E, steps); number(CMP, RAX, 4); jump(E, again); number(CMP, RAX, 5); jump(E, no); } jump(stays);
    here(after); load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); load(RAX, RBX, RCX, 8, Loop.AT * 8); op(CMP, RAX, R15); jump(NE, next); load(RCX, RBX, GONE * 8); test(RCX); jump(E, next);
    // Behind rbp nothing has changed yet, and in front of it is room for one.
    move(R8, RBP); move(RBP, RCX); copy(step); move(RBP, R8); load(RAX, R12, R15, 8, 0); number(RDX, 1L << Loop.OUTSIDE); op(OR, RAX, RDX); store(RAX, R12, R15, 8, 0); number(ADD, R15, step);
    here(next); if (said) steps(steps, again, no, out); number(RAX, 1); with(ADD, RBX, Loop.HEAD * 8, RAX); jump(list);
    here(end); store(R15, RBX, RCX, 8, Loop.AT * 8); store(R15, R12, 0); number(RAX, Loop.DONE);
    here(out); leave(saved);
  }
  private final Graph graph;
  /** What the tests say about the steps to the next states that stay, and to the state itself: from `steps` on all of that, from `again` on what is left behind the place rbp, and at `no` nothing more. R15 is the end of what stays. */
  private void steps(int steps, int again, int no, int out) {
    int asks = label(), mark = label(), skip = label(), own = label(), clear = label(), other = label(), through = label();
    store(R15, RBX, TO * 8); load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); load(RBP, RBX, RCX, 8, Loop.AT * 8);
    here(steps); load(RAX, RBX, Loop.HEAD * 8); take(RBX, graph.two + 1); if (graph.enabled > 0) for (int j = 1; j <= row; j++) { load(RAX, RBX, (graph.two + j) * 8); store(RAX, RBX, (graph.one + j) * 8); }
    for (int i = 0; i < graph.enabled; i++) { says(graph.asks + i, graph.one, asks); store(RAX, RBX, (graph.two + 1 + 2 * row + i) * 8); }
    here(again); op(CMP, RBP, RBX, TO * 8); jump(GE, own); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark); load(RAX, R12, RBP, 8, 0); shr(RAX, Loop.OUTSIDE); jump(NE, skip);
    for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RBX, (graph.two + 1 + row + j) * 8); }
    says(graph.asks + graph.enabled, graph.two, asks); half(); load(RCX, R12, RBP, 8, (row + 1) * 8); shr(RCX, 32); shl(RCX, 32); op(OR, RAX, RCX); store(RAX, R12, RBP, 8, (row + 1) * 8);
    here(skip); number(ADD, RBP, step); jump(again); here(mark); number(ADD, RBP, 2); jump(again);
    here(own); for (int j = 1; j <= row; j++) { load(RAX, RBX, (graph.two + j) * 8); store(RAX, RBX, (graph.two + row + j) * 8); }
    says(graph.asks + graph.enabled, graph.two, asks); half(); load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); store(RAX, RBX, RCX, 8, Loop.OWN * 8); jump(through);
    here(asks); store(RAX, RBX, Loop.ASKED * 8); store(RBP, RBX, Loop.PLACE * 8); number(RAX, Loop.TESTS); jump(out);
    // The lower half of a hash that nobody has written to must not look like an answer.
    here(no); load(RCX, RBX, Loop.HEAD * 8); op(SUB, RCX, RBX, Loop.AHEAD * 8); number(RAX, 0); store(RAX, RBX, RCX, 8, Loop.OWN * 8);
    here(clear); op(CMP, RBP, RBX, TO * 8); jump(GE, through); small(CMP, R12, RBP, 8, 0, 0); jump(L, other);
    load(RAX, R12, RBP, 8, (row + 1) * 8); shr(RAX, 32); shl(RAX, 32); store(RAX, R12, RBP, 8, (row + 1) * 8); number(ADD, RBP, step); jump(clear); here(other); number(ADD, RBP, 2); jump(clear);
    here(through); load(RBP, RBX, Loop.END * 8); load(R15, RBX, TO * 8);
  }
  /** rax = the lower 31 bits of it, with bit 31. Changes rcx. */
  private void half() { number(RCX, 1L << 31); op(OR, RAX, RCX); }
  /** rax = what the piece of code with this number says, on the registers that begin at the word `regs`. If it does not get through, the code goes to `no`. */
  private void says(int i, int regs, int no) {
    set(i, RBX, Loop.NUMBER * 8); if (graph.holds[i] > 0) set(0, RBX, (regs + graph.holds[i]) * 8);
    lea(RDI, RBX, -1, 1, regs * 8); move(RSI, R12); load(RDX, RBX, Loop.TERMS * 8); call(RBX, (graph.code + i) * 8); number(CMP, RAX, 1); jump(NE, no); load(RAX, RBX, regs * 8);
  }
  /** Goes to `outside` if a constraint does not hold. */
  private void limits(int outside, int asks) { for (int i = Loop.STATE; i <= Loop.STEP; i++) if (holds[i] >= 0) { test(i, asks); test(RAX); jump(E, outside); } }
  private void copy(int n) { for (int j = 0; j < n; j++) { load(RAX, R12, RBP, 8, j * 8); store(RAX, R12, R15, 8, j * 8); } }
}
