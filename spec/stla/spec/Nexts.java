package stla.spec;

/** What {@link Loop} and {@link Sift} have in common: both go through lists of next states as machine code, and look at the state at rbp. rbx has the address of the words of {@link Loop}, r12 that of the lists, r13 that of the table, and r14 that of the rows. */
class Nexts extends Asm {
  /** Which code needs the level of a state, see `Compiler.level`: each of the four tests, and that for the next states. */ final boolean[] deep;
  /** Words of a row, those that are compared, and those of a next state in the lists; for each test the word of the registers that says where it goes on, 0 if there is none, and -1 if the test is not there; and whether there is code of its own for the invariants behind each next state, see `Store.special`. */
  final int row, key, step; final int[] holds; final boolean apart;
  Nexts(int row, int key, int[] holds, boolean apart, boolean[] deep) { this.row = row; this.key = key; this.holds = holds; this.apart = apart; this.deep = deep; step = row + 2; }

  /** `to` = the address of the words of row rax that are compared. Changes nothing else. */
  final void known(int to) { if (key == 1) lea(to, R14, RAX, 8, 0); else { times(to, RAX, key * 8); op(ADD, to, R14); } }
  /** Copies row rax to the registers whose address is in `to`, from the word `at` on. Changes rax and rdx. */
  final void take(int to, int at) { Loop.take(this, to, at, row, key); }
  /** What a test says about the next state at rbp: rax is 1 or 0. If TLC or somebody else has to look, the code goes to `no`. Only rbx, rbp and r12 to r15 stay as they were. */
  final void test(int i, int no) {
    load(R8, RBX, Loop.TREGS * 8); int o = 1;
    if (i == Loop.STEP || i == Loop.IMPLIED) { load(RAX, RBX, Loop.HEAD * 8); take(R8, o); o += row; }
    for (int j = 0; j < row; j++) { load(RAX, R12, RBP, 8, (1 + j) * 8); store(RAX, R8, (o + j) * 8); }
    boolean own = i == Loop.VALID && apart; int none = label(), end = label();
    if (i == Loop.VALID) { load(RAX, R12, RBP, 8, 0); move32(RAX, RAX); load(RAX, RBX, RAX, 8, Loop.LENGTH * 8); if (own) { test(RAX); jump(E, none); } else store(RAX, R8, (o + row) * 8); }
    if (deep[i]) { load(RAX, RBX, Loop.LEVEL * 8); boolean next = i == Loop.STATE || i == Loop.VALID; if (next) number(ADD, RAX, 1); store(RAX, R8, (o + row + (i == Loop.VALID ? 1 : 0)) * 8); }
    if (holds[i] > 0 && !own) set(0, R8, holds[i] * 8);
    move(RDI, R8); move(RSI, R12); load(RDX, RBX, Loop.TERMS * 8); if (own) { load(RAX, R12, RBP, 8, 0); move32(RAX, RAX); call(RBX, RAX, 8, Loop.LENGTH * 8); } else call(RBX, (Loop.TEST + i) * 8);
    number(CMP, RAX, 1); jump(NE, no); load(RAX, RBX, Loop.TREGS * 8); load(RAX, RAX, 0);
    if (own) { jump(end); here(none); number(RAX, 1); } here(end);
  }
}
