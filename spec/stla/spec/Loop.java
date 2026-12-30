package stla.spec;

/**
 * The search of {@link Store} as machine code. It makes the next states of up to 64 states ahead, tells the processor to fetch their places in the table, and looks for them one after the other, in TLC's order: what `Store.expand` and
 * `Store.one` do. A state counts as known only if all words of its row are the same. The code comes back where something else has to happen, and says where it was. Then nothing of the next state at that place has happened yet.
 *
 * Several workers can run it at the same time (`shared`), each with words, lists and registers of its own. Then a row gets its place in the table by one instruction that no other processor can interrupt, and only if the place is still
 * empty. The row itself is written before. So whoever finds a number in the table also finds the row, and nobody has to wait for anybody. x86-64 shows the writes of one processor to the others in their order. ARM doesn't, so there the number is written with a release and read with an acquire: whoever
 * reads it sees all that its writer had written before, and that is the row. The release is needed for that. The acquire is there so that nothing depends on a finer point: ARM keeps a read behind another one that its address comes from.
 *
 * It has one argument, an array of numbers: the words below. rbx has its address, r12 that of the lists of next states, r13 that of the table, r14 that of the rows; r15 is the number of rows, rbp the place in the lists.
 *
 * The rows, their sources and the table stand in blocks outside of the heap, see {@link Blocks}. A row can be in two parts: the words that are compared in one block, and those behind them in another one, because nobody needs these any more when the state is done.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the search itself is machine code, it comes back where something else has to happen, and a state of one word stands in the table itself; up to symmetry, the words that are compared are made for all next states between making them and looking for them.
 */
final class Loop extends Nexts {
  /** The state in work, the number of rows, the first state that is not done now, and how many rows there is room for. */
  static final int HEAD = 0, SIZE = 1, LIMIT = 2, ROOM = 3, SHIFT = 4, MASK = 5;
  /** Words that the next states of all finished states took in the lists; the first state that has a list, and how many have one. */
  static final int WORDS = 6, AHEAD = 7, LISTS = 8;
  /** How many states get lists, and which of them is in work. PHASE is 1 if its code goes on where it was, 2 if it begins again, 3 if the words that are compared are in the lists now, 4 if the search goes on at PLACE; STOP is 1 if the lists are all that is needed. */
  static final int COUNT = 9, NEXT = 10, PHASE = 11, STOP = 12;
  /** The place in the lists, the end of this one, and the number of rows when the state began. */
  static final int PLACE = 13, END = 14, START = 15, SLOT = 16; private static final int HASH = 17;
  /** Addresses: the table and the words of the rows that are compared, and arrays, which the runtime writes there before each call. */
  static final int TABLE = 18, ROWS = 19, OUT = 20, REGS = 21, TREGS = 22, TERMS = 23;
  /** The code for all next states, and that of the four tests. */
  static final int CODE = 24, TEST = 25;
  /** Where the list of each state begins; how many states had 0, 1, ... new next states, the last one for all from 31 on. */
  static final int AT = 32, DEGREE = 100;
  /** For the behavior graph: the next free word for records, and where the record of the present state begins; the next free word for what is said about the nodes of new states; and the last place for a record at which there is room for the next lists. */
  static final int EDGE = 132, FROM = 133, NEWS = 134, LAST = 135;
  /** Whether a predicate has asked for the present state, and the number of the next state in work. */
  static final int ASKED = 136, NUMBER = 137;
  /** The addresses of the other words of the rows, and of the numbers of the rows that they came from. */
  static final int REST = 138, FROMS = 139; /** The level of the states that get lists. All of them have the same one if some code needs it. */ static final int LEVEL = 140;
  /** For the behavior graph: what the tests say about the step from each of the states with a list to itself, with bit 31, if all steps in its list have that, too; else 0. See {@link Sift}. */ static final int OWN = 141, LENGTH = OWN + 64;
  /**
   * Behind these words stands one for each EMIT of the code for next states: which conditions of the invariants have to be looked at, see `Store.mask`; or, with `apart`, where the code for these stands, 0 if there are none. Then comes what
   * {@link Graph} says.
   */
  /**
   * Results: all states up to LIMIT are done; somebody has to go on at PLACE; the constraints are not certain, and nothing of this state is done; the lists are there; there is no room for another row, if the code is shared; a predicate of a
   * temporal property asks: all next states of the state at HEAD are in the store, and nothing is said about it in the graph.
   */
  static final int DONE = 0, HERE = 1, BEFORE = 2, LISTED = 3, FULL = 4, TESTS = 5;
  /** Results of the code for next states are given on with this number added. */
  static final int CODE_SAYS = 10;
  static final int MANY = 64;
  static final int STATE = 0, STEP = 1, IMPLIED = 2, VALID = 3;
  /** A state outside of the constraints has this bit in its number. In front of it, from bit 32 on, stands the member of a group of actions, see `Engine.Group`. */
  static final int OUTSIDE = 62;
  /** All tests hold for a next state with this bit, see {@link Sift}. */ static final int SURE = 61;
  /** Whether there is any test. */ static boolean tests(int[] holds) { for (int h : holds) if (h >= 0) return true; return false; }

  /** The code for the next states, behind the four tests, see `Nexts.deep`. */ static final int NEXTS = 4;
  private final Graph graph; /** Whether what the tests say about steps can stand in the lists. */ private final boolean said;
  /**
   * `row`: words of a row, `key`: those that are compared. `inside`: the table has the states themselves, see `Store.inside`. `many`: how many states ahead get lists. `hold`: the word of the registers that says where the code goes on, 0 if there is none. `holds`: the same for the tests, -1 for a test that is
   * not there. `before`: the constraints of all next states come before the first one is looked for. `deadlock`: a state without next states is for somebody else. `fills`: the words that are compared come later,
   * so the code comes back when the lists are there. `shared`: several workers search at the same time. `apart`: there is code of its own for the invariants behind each next state, see `Store.special`.
   * `sifted`: the lists can come from {@link Sift}.
   */
  Loop(int row, int key, boolean inside, int many, int hold, int[] holds, boolean before, boolean deadlock, boolean fills, boolean shared, boolean apart, Graph graph, boolean[] deep, boolean sifted) {
    super(row, key, holds, apart, deep); this.graph = graph; said = sifted && graph != null && graph.said();
    int filled = label(), top = label(), source = label(), expand = label(), again = label(), expanded = label(), other = label(), resume = label(), entry = label(), done = label(), here = label(), early = label(), out = label();
    words(row); enter(RBX, RBP, R12, R13, R14, R15);
    move(RBX, RDI); load(R12, RBX, OUT * 8); load(R13, RBX, TABLE * 8); load(R14, RBX, ROWS * 8); load(R15, RBX, SIZE * 8);
    load(RAX, RBX, PHASE * 8); test(RAX); jump(NE, resume);
    here(top);
    load(RAX, RBX, HEAD * 8); op(CMP, RAX, RBX, LIMIT * 8); jump(GE, done);
    move(RCX, RAX); op(SUB, RCX, RBX, AHEAD * 8); op(CMP, RCX, RBX, LISTS * 8); jump(L, source);
    // ---------------------------------------------------------------- lists for the next states
    if (graph != null) { load(RDX, RBX, EDGE * 8); op(CMP, RDX, RBX, LAST * 8); jump(GE, done); }
    store(RAX, RBX, AHEAD * 8); set(0, RBX, LISTS * 8); load(RDX, RBX, LIMIT * 8); op(SUB, RDX, RAX);
    int few = label(); number(CMP, RDX, many); jump(LE, few); number(RDX, many); here(few); store(RDX, RBX, COUNT * 8);
    set(0, RBX, NEXT * 8); set(2, R12, 0);
    here(expand);
    load(RCX, RBX, NEXT * 8); op(CMP, RCX, RBX, COUNT * 8); jump(GE, expanded);
    load(RDX, R12, 0); store(RDX, RBX, RCX, 8, AT * 8);
    load(RAX, RBX, AHEAD * 8); op(ADD, RAX, RCX); load(RSI, RBX, REGS * 8); take(RSI, 1); if (deep[NEXTS]) { load(RAX, RBX, LEVEL * 8); store(RAX, RSI, (row + 1) * 8); }
    if (hold > 0) set(0, RSI, hold * 8);
    here(again);
    load(RDI, RBX, REGS * 8); move(RSI, R12); load(RDX, RBX, TERMS * 8); if (!fills) { load(RCX, RBX, SHIFT * 8); move(R8, R13); } call(RBX, CODE * 8);
    number(CMP, RAX, 1); jump(NE, other);
    // This code has told the processor about the places in the table that are needed soon. It can wait for many of them at once, while the next states of other states are made.
    number(RAX, 1); with(ADD, RBX, NEXT * 8, RAX); jump(expand);
    here(other); set(1, RBX, PHASE * 8); number(ADD, RAX, CODE_SAYS); jump(out);
    here(resume); set(0, RBX, PHASE * 8); number(CMP, RAX, 1); jump(E, again); if (fills) { number(CMP, RAX, 3); jump(E, filled); }
    if (shared || graph != null) { int lists = label(); number(CMP, RAX, 4); jump(NE, lists); load(RBP, RBX, PLACE * 8); jump(entry); here(lists); }
    jump(expand);
    here(expanded);
    load(RAX, RBX, COUNT * 8); store(RAX, RBX, LISTS * 8); load(R9, R12, 0); store(R9, RBX, RAX, 8, AT * 8); load(RCX, RBX, SHIFT * 8);
    if (fills) {
      number(RAX, LISTED); jump(out); here(filled); load(R9, R12, 0); load(RCX, RBX, SHIFT * 8);
      int each = label(), mark = label(), end = label(); number(RBP, 2); here(each); op(CMP, RBP, R9); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      load(RAX, R12, RBP, 8, (row + 1) * 8); shr(RAX); fetch(R13, RAX, 8, 0); number(ADD, RBP, step); jump(each); here(mark); number(ADD, RBP, 2); jump(each); here(end);
    }
    // The same for the rows that stand at these places. That is only a hint, so it needs no order: a number or an address that is too old leads to a place that nobody needs, and the processor doesn't fail there.
    if (!inside) {
      int each = label(), mark = label(), skip = label(), end = label(); number(RBP, 2);
      here(each); op(CMP, RBP, R9); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark);
      load(RSI, R12, RBP, 8, (row + 1) * 8); move(RAX, RSI); shr(RAX);
      load(RAX, R13, RAX, 8, 0); test(RAX); jump(E, skip); move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, skip); move32(RAX, RAX); number(SUB, RAX, 1); known(RDX); fetch(RDX, -1, 1, 0);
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
      here(each); op(CMP, RBP, RBX, END * 8); jump(GE, end); small(CMP, R12, RBP, 8, 0, 0); jump(L, mark); if (sifted) sure(within);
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
    if (graph != null) {
      load(RAX, RBX, FROM * 8); number(ADD, RAX, 1); store(RAX, RBX, EDGE * 8); set(0, RBX, ASKED * 8);
      // If all steps have been worked out, nobody needs ENABLED, and the row only if there are other tests.
      int ready = label(); boolean rest = graph.states + graph.asks > 0; if (said && !rest) { own(RAX); test(RAX); jump(NE, ready); }
      load(RAX, RBX, HEAD * 8); take(RBX, graph.two + 1);
      if (graph.enabled > 0) { if (said && rest) { own(RAX); test(RAX); jump(NE, ready); } copy(graph.two, graph.one); }
      for (int i = 0; i < graph.enabled; i++) { says(graph.asks + i, graph.one); store(RAX, RBX, (graph.two + 1 + 2 * row + i) * 8); } here(ready);
    }
    if (deadlock) { op(CMP, RBP, RBX, END * 8); jump(GE, here); }
    // ---------------------------------------------------------------- one of its next states
    int finished = label(), next = label(), probe = label(), seen = label(), behind = label(), fresh = label(), full = label(), edge = label();
    here(entry);
    op(CMP, RBP, RBX, END * 8); jump(GE, finished);
    small(CMP, R12, RBP, 8, 0, 0); jump(L, here); // an action that asks
    if (before || sifted) { load(RAX, R12, RBP, 8, 0); shr(RAX, OUTSIDE); jump(NE, next); }
    if (holds[IMPLIED] >= 0) { int holds1 = label(); if (sifted) sure(holds1); test(IMPLIED, here); test(RAX); jump(E, here); here(holds1); }
    load(RSI, R12, RBP, 8, (row + 1) * 8); load(RCX, RBX, SHIFT * 8); move(RDI, RSI); shr(RDI);
    if (inside) { number(RSI, Long.MIN_VALUE); op(OR, RSI, R12, RBP, 8, 8); }
    here(probe);
    // With other workers: whoever sees a number here also sees the row and the piece that it stands in, because `swap` has written it after them.
    if (shared) acquire(RAX, R13, RDI, 8); else load(RAX, R13, RDI, 8, 0); test(RAX); jump(E, fresh);
    here(seen);
    if (inside) { op(CMP, RAX, RSI); jump(NE, behind); }
    else { move(RDX, RAX); op(XOR, RDX, RSI); shr(RDX, 32); jump(NE, behind);
    move32(RAX, RAX); number(SUB, RAX, 1); if (graph != null) move(R9, RAX); known(RDX);
    for (int j = 0; j < key; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); op(CMP, RAX, RDX, j * 8); jump(NE, behind); } }
    if (graph != null) { here(edge); edge(); }
    here(next); number(ADD, RBP, step); jump(entry); // it is known, or counts for nothing
    here(behind); number(ADD, RDI, 1); op(AND, RDI, RBX, MASK * 8); jump(probe);
    here(fresh);
    boolean limits = !before && (holds[STATE] >= 0 || holds[STEP] >= 0);
    int enter = label(); if (sifted && (limits || holds[VALID] >= 0)) sure(enter); if (!limits && holds[VALID] >= 0 && apart) { load(RAX, R12, RBP, 8, 0); move32(RAX, RAX); load(RAX, RBX, RAX, 8, LENGTH * 8); test(RAX); jump(E, enter); } // no invariant depends on what has changed
    if (limits || holds[VALID] >= 0) {
      store(RDI, RBX, SLOT * 8); store(RSI, RBX, HASH * 8);
      if (limits && holds[STATE] >= 0) { test(STATE, here); test(RAX); jump(E, next); }
      if (limits && holds[STEP] >= 0) { test(STEP, here); test(RAX); jump(E, next); }
      if (holds[VALID] >= 0) { test(VALID, here); test(RAX); jump(E, here); }
      load(RDI, RBX, SLOT * 8); load(RSI, RBX, HASH * 8);
    }
    here(enter); op(CMP, R15, RBX, ROOM * 8); jump(GE, shared ? full : here);
    move(RAX, R15); known(RDX); for (int j = 0; j < key; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RDX, j * 8); }
    if (row > key) { move(RAX, R15); rest(RDX); for (int j = key; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RDX, (j - key) * 8); } }
    load(RDX, RBX, FROMS * 8); load(RCX, RBX, HEAD * 8); number(SUB, RCX, Rows.NONE); store32(RCX, RDX, R15, 4, 0);
    if (shared) {
      // Another worker can have been faster. Then its state stands there now, which can be the same one; this row counts for nothing, and the next one takes its place.
      if (!inside) { shr(RSI, 32); shl(RSI, 32); lea(RAX, R15, -1, 1, 1); op(OR, RSI, RAX); } number(RAX, 0); swap(RSI, R13, RDI, 8); jump(NE, seen); number(ADD, R15, 1);
    } else { number(ADD, R15, 1); if (!inside) { shr(RSI, 32); shl(RSI, 32); op(OR, RSI, R15); } store(RSI, R13, RDI, 8, 0); }
    if (graph != null) { number(R9, 1L << 32); lea(RAX, R15, -1, 1, -1); op(OR, R9, RAX); jump(edge); } else jump(next);
    // ---------------------------------------------------------------- the ends
    here(finished);
    if (graph != null) {
      load(RAX, RBX, EDGE * 8); load(RCX, RBX, FROM * 8); op(SUB, RAX, RCX); number(SUB, RAX, 1); store(RAX, RBX, RCX, 8, 0);
      int through = label(); if (said) { int open = label(); own(RAX); test(RAX); jump(E, open); move(RCX, RAX); load(RAX, RBX, HEAD * 8); said(); jump(through); here(open); }
      if (graph.steps > 0) copy(graph.two, graph.two + row); load(RAX, RBX, HEAD * 8); step(); here(through);
      if (graph.states + graph.asks > 0) copy(graph.two, graph.one);
      // These have no check left where the code of the actions has made the same one: they could read what is not there. So they only run where no action has asked, and that is certain here.
      for (int i = 0; i < graph.asks; i++) says(i, graph.one); for (int i = 0; i < graph.states; i++) { says(graph.asks + graph.enabled + graph.steps + i, graph.one); note(EDGE); }
      int said = label(); load(RAX, RBX, ASKED * 8); test(RAX); jump(E, said); store(RBP, RBX, PLACE * 8); number(RAX, TESTS); jump(out); here(said);
      load(RAX, RBX, EDGE * 8); store(RAX, RBX, FROM * 8);
    }
    move(RAX, R15); op(SUB, RAX, RBX, START * 8); int all = label(); number(CMP, RAX, 31); jump(LE, all); number(RAX, 31); here(all);
    load(RDX, RBX, RAX, 8, DEGREE * 8); number(ADD, RDX, 1); store(RDX, RBX, RAX, 8, DEGREE * 8); if (graph != null) store(R15, RBX, START * 8);
    move(RDX, RBP); start(); op(SUB, RDX, RBP); with(ADD, RBX, WORDS * 8, RDX);
    number(RAX, 1); with(ADD, RBX, HEAD * 8, RAX); jump(top);
    here(early); start(); store(RBP, RBX, PLACE * 8); number(RAX, BEFORE); jump(out);
    here(here); store(RBP, RBX, PLACE * 8); number(RAX, HERE); jump(out);
    here(full); store(RBP, RBX, PLACE * 8); number(RAX, FULL); jump(out);
    here(done); number(RAX, DONE);
    here(out); store(R15, RBX, SIZE * 8); leave(RBX, RBP, R12, R13, R14, R15);
  }

  /**
   * The next state at rbp has the number in r9, with bit 32 if it is new. This writes down the step and what the predicates say about it, and about a new state. Changes all registers but rbx, rbp and r12 to r15.
   */
  private void edge() {
    int through = label(); if (said) { int open = label(); load(RCX, R12, RBP, 8, (row + 1) * 8); move(RDX, RCX); shl(RDX, 32); shr(RDX, 63); jump(E, open); move(RAX, R9); said(); jump(through); here(open); }
    if (graph.steps > 0) for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RBX, (graph.two + 1 + row + j) * 8); }
    move(RAX, R9); step(); here(through); if (graph.nodes == 0) return;
    int old = label(); load(RAX, RBX, NUMBER * 8); shr(RAX, 32); number(AND, RAX, 1); jump(E, old);
    for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, RBX, (graph.one + 1 + j) * 8); }
    for (int i = 0; i < graph.nodes; i++) {
      says(graph.asks + graph.enabled + graph.steps + graph.states + i, graph.one); int s = graph.bit[i] % 64; if (s == 0) { note(NEWS); continue; }
      shl(RAX, s); load(RCX, RBX, NEWS * 8); op(OR, RAX, RBX, RCX, 8, -8); store(RAX, RBX, RCX, 8, -8);
    }
    here(old);
  }
  /** r = what stands in OWN for the state in work. Changes rcx. */
  private void own(int r) { load(RCX, RBX, HEAD * 8); op(SUB, RCX, RBX, AHEAD * 8); load(r, RBX, RCX, 8, OWN * 8); }
  /** Writes down a step: rax is the number of the state that it goes to, and the lower bits of rcx are what the tests say about it. */
  private void said() { shl(RCX, Records.LOW); op(OR, RAX, RCX); number(RCX, Records.SAID); op(OR, RAX, RCX); store(RAX, RBX, NUMBER * 8); note(EDGE); }
  /** Writes down a step: rax is the number of the state that it goes to, and its row stands beside that of the present state if there are pieces for steps. */
  private void step() {
    if (graph.late) { store(RAX, RBX, NUMBER * 8); note(EDGE); if (graph.each > 1) { number(RAX, 0); for (int i = 1; i < graph.each; i++) note(EDGE); } return; }
    if (graph.steps > 0) { number(RCX, Records.SAID); op(OR, RAX, RCX); } store(RAX, RBX, NUMBER * 8);
    if (!graph.packed || graph.steps == 0) note(EDGE);
    for (int i = 0; i < graph.steps; i++) { says(graph.asks + graph.enabled + i, graph.two); if (graph.packed) { shl(RAX, Records.LOW); op(OR, RAX, RBX, NUMBER * 8); } note(EDGE); }
  }
  /** Copies the row that stands behind the word `from`. */
  private void copy(int from, int to) { for (int j = 1; j <= row; j++) { load(RAX, RBX, (from + j) * 8); store(RAX, RBX, (to + j) * 8); } }
  /** rax = what the piece of code with this number says, on the registers that begin at the word `regs`. If it asks, that is written down, and rax counts for nothing. */
  private void says(int i, int regs) {
    int no = label(), end = label(); if (graph.holds[i] > 0) set(0, RBX, (regs + graph.holds[i]) * 8);
    lea(RDI, RBX, -1, 1, regs * 8); move(RSI, R12); load(RDX, RBX, TERMS * 8); call(RBX, (graph.code + i) * 8);
    number(CMP, RAX, 1); jump(NE, no); load(RAX, RBX, regs * 8); jump(end); here(no); set(1, RBX, ASKED * 8); number(RAX, 0); here(end);
  }
  /** Writes rax to the place that stands in the word `at`, and goes on by one there. Changes rcx. */
  private void note(int at) { load(RCX, RBX, at * 8); store(RAX, RBX, RCX, 8, 0); number(ADD, RCX, 1); store(RCX, RBX, at * 8); }
  /** rbp = where the list of the state in work begins. Changes rcx. */
  private void start() { load(RCX, RBX, HEAD * 8); op(SUB, RCX, RBX, AHEAD * 8); load(RBP, RBX, RCX, 8, AT * 8); }
  /** If all tests hold for the next state at rbp, or if it counts for nothing, the code goes there. */
  private void sure(int there) { load(RAX, R12, RBP, 8, 0); shr(RAX, SURE); jump(NE, there); }
  /** `to` = the address of the words of row rax that are not compared. Changes rax. */
  private void rest(int to) { times(RAX, RAX, (row - key) * 8); load(to, RBX, REST * 8); op(ADD, to, RAX); }
  /** Copies row rax to the registers whose address is in `to`, from the word `at` on. Changes rax and rdx. */
  static void take(Asm a, int to, int at, int row, int key) {
    if (key == 1) a.lea(RDX, R14, RAX, 8, 0); else { a.times(RDX, RAX, key * 8); a.op(ADD, RDX, R14); } if (row > key) a.move(R11, RAX); for (int j = 0; j < key; j++) { a.load(RAX, RDX, j * 8); a.store(RAX, to, (at + j) * 8); }
    if (row > key) { a.times(RDX, R11, (row - key) * 8); a.op(ADD, RDX, RBX, REST * 8); for (int j = key; j < row; j++) { a.load(RAX, RDX, (j - key) * 8); a.store(RAX, to, (at + j) * 8); } }
  }
}
