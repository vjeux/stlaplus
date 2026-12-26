package stla.spec;

/**
 * The search of {@link Store} as machine code. It makes the next states of up to 64 states ahead, tells the processor to fetch their places in the table, and looks for them one after the other, in TLC's order: what `Store.expand` and
 * `Store.one` do. A state counts as known only if all words of its row are the same. The code comes back where something else has to happen, and says where it was. Then nothing of the next state at that place has happened yet.
 *
 * It has one argument, an array of numbers: the words below. rbx has its address, r12 that of the lists of next states, r13 that of the table, r14 that of the addresses of the rows; r15 is the number of rows, rbp the place in the lists.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the search itself is machine code, it comes back where something else has to happen, and a state of one word stands in the table itself; up to symmetry, the words that are compared are made for all next states between making them and looking for them.
 */
final class Loop extends Asm {
  /** The state in work, the number of rows, the first state that is not done now, and how many rows there is room for. */
  static final int HEAD = 0, SIZE = 1, LIMIT = 2, ROOM = 3, SHIFT = 4, MASK = 5;
  /** Words that the next states of all finished states took in the lists; the first state that has a list, and how many have one. */
  static final int WORDS = 6, AHEAD = 7, LISTS = 8;
  /** How many states get lists, and which of them is in work. PHASE is 1 if its code goes on where it was, 2 if it begins again, 3 if the words that are compared are in the lists now; STOP is 1 if the lists are all that is needed. */
  static final int COUNT = 9, NEXT = 10, PHASE = 11, STOP = 12;
  /** The place in the lists, the end of this one, and the number of rows when the state began. */
  static final int PLACE = 13, END = 14, START = 15; private static final int SLOT = 16, HASH = 17;
  /** Addresses, which the runtime writes before each call. */
  static final int ADDRESSES = 18; private static final int TABLE = 18, ROWS = 19, OUT = 20, REGS = 21, TREGS = 22, TERMS = 23;
  /** The code for all next states, and that of the four tests. */
  static final int CODE = 24, TEST = 25;
  /** Where the list of each state begins; how many states had 0, 1, ... new next states, the last one for all from 31 on. */
  static final int AT = 32, DEGREE = 100, LENGTH = 132;
  /** Behind these words stands one for each EMIT of the code for next states: which conditions of the invariants have to be looked at, see `Store.mask`. */
  /** Results: all states up to LIMIT are done; somebody has to go on at PLACE; the constraints are not certain, and nothing of this state is done; the lists are there. */
  static final int DONE = 0, HERE = 1, BEFORE = 2, LISTED = 3;
  /** Results of the code for next states are given on with this number added. */
  static final int CODE_SAYS = 10;
  static final int MANY = 64;
  private static final int STATE = 0, STEP = 1, IMPLIED = 2, VALID = 3;
  /** A state outside of the constraints has this bit in its number. */
  static final int OUTSIDE = 40;

  private final int row, step; private final int[] holds;
  /**
   * `row`: words of a row, `key`: those that are compared. `inside`: the table has the states themselves, see `Store.inside`. `many`: how many states ahead get lists. `hold`: the word of the registers that says where the code goes on, 0 if there is none. `holds`: the same for the tests, -1 for a test that is
   * not there. `before`: the constraints of all next states come before the first one is looked for. `deadlock`: a state without next states is for somebody else. `fills`: the words that are compared come later,
   * so the code comes back when the lists are there.
   */
  Loop(int row, int key, boolean inside, int many, int hold, int[] holds, boolean before, boolean deadlock, boolean fills) {
    this.row = row; this.holds = holds; step = row + 2;
    int filled = label(), top = label(), source = label(), expand = label(), again = label(), expanded = label(), other = label(), resume = label(), entry = label(), done = label(), here = label(), early = label(), out = label();
    for (int r : new int[] {RBX, RBP, R12, R13, R14, R15}) push(r); number(SUB, RSP, 8);
    move(RBX, RDI); load(R12, RBX, OUT * 8); load(R13, RBX, TABLE * 8); load(R14, RBX, ROWS * 8); load(R15, RBX, SIZE * 8);
    load(RAX, RBX, PHASE * 8); test(RAX); jump(NE, resume);
    here(top);
    load(RAX, RBX, HEAD * 8); op(CMP, RAX, RBX, LIMIT * 8); jump(GE, done);
    move(RCX, RAX); op(SUB, RCX, RBX, AHEAD * 8); op(CMP, RCX, RBX, LISTS * 8); jump(L, source);
    // ---------------------------------------------------------------- lists for the next states
    store(RAX, RBX, AHEAD * 8); set(0, RBX, LISTS * 8); load(RDX, RBX, LIMIT * 8); op(SUB, RDX, RAX);
    int few = label(); number(CMP, RDX, many); jump(LE, few); number(RDX, many); here(few); store(RDX, RBX, COUNT * 8);
    set(0, RBX, NEXT * 8); set(2, R12, 0);
    here(expand);
    load(RCX, RBX, NEXT * 8); op(CMP, RCX, RBX, COUNT * 8); jump(GE, expanded);
    load(RDX, R12, 0); store(RDX, RBX, RCX, 8, AT * 8);
    load(RAX, RBX, AHEAD * 8); op(ADD, RAX, RCX); place(); load(RSI, RBX, REGS * 8);
    for (int j = 0; j < row; j++) { load(RAX, RDX, j * 8); store(RAX, RSI, (1 + j) * 8); }
    if (hold > 0) set(0, RSI, hold * 8);
    here(again);
    load(RDI, RBX, REGS * 8); move(RSI, R12); load(RDX, RBX, TERMS * 8); call(RBX, CODE * 8);
    number(CMP, RAX, 1); jump(NE, other);
    // The processor can wait for many places at once, but not for all of these: so it hears of them while the next states of other states are made.
    load(R9, R12, 0); load(RCX, RBX, NEXT * 8); load(RBP, RBX, RCX, 8, AT * 8); load(RCX, RBX, SHIFT * 8);
    if (!fills) { int each = label(), mark = label(), end = label(); here(each); op(CMP, RBP, R9); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      load(RAX, R12, RBP, 8, (row + 1) * 8); shr(RAX); fetch(R13, RAX, 8, 0); number(ADD, RBP, step); jump(each); here(mark); number(ADD, RBP, 2); jump(each); here(end); }
    number(RAX, 1); with(ADD, RBX, NEXT * 8, RAX); jump(expand);
    here(other); set(1, RBX, PHASE * 8); number(ADD, RAX, CODE_SAYS); jump(out);
    here(resume); set(0, RBX, PHASE * 8); number(CMP, RAX, 1); jump(E, again); if (fills) { number(CMP, RAX, 3); jump(E, filled); } jump(expand);
    here(expanded);
    load(RAX, RBX, COUNT * 8); store(RAX, RBX, LISTS * 8); load(R9, R12, 0); store(R9, RBX, RAX, 8, AT * 8); load(RCX, RBX, SHIFT * 8);
    if (fills) {
      number(RAX, LISTED); jump(out); here(filled); load(R9, R12, 0); load(RCX, RBX, SHIFT * 8);
      int each = label(), mark = label(), end = label(); number(RBP, 2); here(each); op(CMP, RBP, R9); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      load(RAX, R12, RBP, 8, (row + 1) * 8); shr(RAX); fetch(R13, RAX, 8, 0); number(ADD, RBP, step); jump(each); here(mark); number(ADD, RBP, 2); jump(each); here(end);
    }
    // The same for the rows that stand at these places.
    if (!inside) {
      int each = label(), mark = label(), skip = label(), end = label(); number(RBP, 2);
      here(each); op(CMP, RBP, R9); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      load(RSI, R12, RBP, 8, (row + 1) * 8); move(RAX, RSI); shr(RAX);
      load(RAX, R13, RAX, 8, 0); test(RAX); jump(E, skip); move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, skip); move32(RAX, RAX); number(SUB, RAX, 1); place(); fetch(RDX, -1, 1, 0);
      here(skip); number(ADD, RBP, step); jump(each);
      here(mark); number(ADD, RBP, 2); jump(each);
      here(end);
    }
    if (fills) jump(top); else { load(RAX, RBX, STOP * 8); test(RAX); jump(E, top); number(RAX, LISTED); jump(out); }
    // ---------------------------------------------------------------- one state
    here(source);
    load(RBP, RBX, RCX, 8, AT * 8); load(RAX, RBX, RCX, 8, AT * 8 + 8); store(RAX, RBX, END * 8); store(R15, RBX, START * 8);
    if (before) {
      int each = label(), mark = label(), within = label(), end = label();
      here(each); op(CMP, RBP, RBX, END * 8); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      int outside = label();
      if (holds[STATE] >= 0) { test(STATE, early); test(RAX); jump(E, outside); }
      if (holds[STEP] >= 0) { test(STEP, early); test(RAX); jump(E, outside); }
      jump(within);
      here(outside);
      if (holds[IMPLIED] >= 0) { test(IMPLIED, early); test(RAX); jump(E, early); }
      if (holds[VALID] >= 0) { test(VALID, early); test(RAX); jump(E, early); }
      number(RAX, 1L << OUTSIDE); op(OR, RAX, R12, RBP, 8, 0); store(RAX, R12, RBP, 8, 0);
      here(within); number(ADD, RBP, step); jump(each);
      here(mark); number(ADD, RBP, 2); jump(each);
      here(end); start();
    }
    if (deadlock) { op(CMP, RBP, RBX, END * 8); jump(GE, here); }
    // ---------------------------------------------------------------- one of its next states
    int finished = label(), next = label(), probe = label(), behind = label(), fresh = label();
    here(entry);
    op(CMP, RBP, RBX, END * 8); jump(GE, finished);
    small(CMP, R12, RBP, 8, 0, 0); jump(L, here); // an action that asks
    if (before) { load(RAX, R12, RBP, 8, 0); shr(RAX, OUTSIDE); jump(NE, next); }
    if (holds[IMPLIED] >= 0) { test(IMPLIED, here); test(RAX); jump(E, here); }
    load(RSI, R12, RBP, 8, (row + 1) * 8); load(RCX, RBX, SHIFT * 8); move(RDI, RSI); shr(RDI);
    if (inside) { number(RSI, Long.MIN_VALUE); op(OR, RSI, R12, RBP, 8, 8); }
    here(probe);
    load(RAX, R13, RDI, 8, 0); test(RAX); jump(E, fresh);
    if (inside) { op(CMP, RAX, RSI); jump(NE, behind); }
    else { move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, behind);
    move32(RAX, RAX); number(SUB, RAX, 1); place();
    for (int j = 0; j < key; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); op(CMP, RAX, RDX, j * 8); jump(NE, behind); } }
    here(next); number(ADD, RBP, step); jump(entry); // it is known, or counts for nothing
    here(behind); number(ADD, RDI, 1); op(AND, RDI, RBX, MASK * 8); jump(probe);
    here(fresh);
    boolean limits = !before && (holds[STATE] >= 0 || holds[STEP] >= 0);
    if (limits || holds[VALID] >= 0) {
      store(RDI, RBX, SLOT * 8); store(RSI, RBX, HASH * 8);
      if (limits && holds[STATE] >= 0) { test(STATE, here); test(RAX); jump(E, next); }
      if (limits && holds[STEP] >= 0) { test(STEP, here); test(RAX); jump(E, next); }
      if (holds[VALID] >= 0) { test(VALID, here); test(RAX); jump(E, here); }
      load(RDI, RBX, SLOT * 8); load(RSI, RBX, HASH * 8);
    }
    op(CMP, R15, RBX, ROOM * 8); jump(GE, here);
    move(RAX, R15); place(); for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RDX, j * 8); }
    move(RDX, R15); shr(RDX, 10); number(AND, RDX, -16); load(RDX, R14, RDX, 1, 8); move(RAX, R15); number(AND, RAX, 16383); load(RCX, RBX, HEAD * 8); store32(RCX, RDX, RAX, 4, 0);
    number(ADD, R15, 1); if (!inside) { shr(RSI, 32); shl(RSI, 32); op(OR, RSI, R15); } store(RSI, R13, RDI, 8, 0);
    jump(next);
    // ---------------------------------------------------------------- the ends
    here(finished);
    move(RAX, R15); op(SUB, RAX, RBX, START * 8); int all = label(); number(CMP, RAX, 31); jump(LE, all); number(RAX, 31); here(all);
    load(RDX, RBX, RAX, 8, DEGREE * 8); number(ADD, RDX, 1); store(RDX, RBX, RAX, 8, DEGREE * 8);
    move(RDX, RBP); start(); op(SUB, RDX, RBP); with(ADD, RBX, WORDS * 8, RDX);
    number(RAX, 1); with(ADD, RBX, HEAD * 8, RAX); jump(top);
    here(early); start(); store(RBP, RBX, PLACE * 8); number(RAX, BEFORE); jump(out);
    here(here); store(RBP, RBX, PLACE * 8); number(RAX, HERE); jump(out);
    here(done); number(RAX, DONE);
    here(out); store(R15, RBX, SIZE * 8); number(ADD, RSP, 8); for (int r : new int[] {R15, R14, R13, R12, RBP, RBX}) pop(r); back();
  }

  /** rbp = where the list of the state in work begins. Changes rcx. */
  private void start() { load(RCX, RBX, HEAD * 8); op(SUB, RCX, RBX, AHEAD * 8); load(RBP, RBX, RCX, 8, AT * 8); }
  /** rdx = the address of row rax. Changes rax. A piece has 1 << 14 rows, see `Store.BITS`; its address and that of the parents stand side by side. */
  private void place() { move(RDX, RAX); shr(RDX, 10); number(AND, RDX, -16); load(RDX, R14, RDX, 1, 0); number(AND, RAX, 16383); if (row == 1) lea(RDX, RDX, RAX, 8, 0); else { times(RAX, RAX, row * 8); op(ADD, RDX, RAX); } }
  /** What a test says about the next state at rbp: rax is 1 or 0. If TLC or somebody else has to look, the code goes to `no`. Only rbx, rbp and r12 to r15 stay as they were. */
  private void test(int i, int no) {
    load(R8, RBX, TREGS * 8); int o = 1;
    if (i == STEP || i == IMPLIED) { load(RAX, RBX, HEAD * 8); place(); for (int j = 0; j < row; j++) { load(RAX, RDX, j * 8); store(RAX, R8, (o + j) * 8); } o += row; }
    for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, R8, (o + j) * 8); }
    if (i == VALID) { load(RAX, R12, RBP, 8, 0); move32(RAX, RAX); load(RAX, RBX, RAX, 8, LENGTH * 8); store(RAX, R8, (o + row) * 8); }
    if (holds[i] > 0) set(0, R8, holds[i] * 8);
    move(RDI, R8); move(RSI, R12); load(RDX, RBX, TERMS * 8); call(RBX, (TEST + i) * 8);
    number(CMP, RAX, 1); jump(NE, no); load(RAX, RBX, TREGS * 8); load(RAX, RAX, 0);
  }
}
