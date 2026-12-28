package stla.spec;

/**
 * What the tests of steps say about many steps of the behavior graph, one after the other, as machine code: {@link Tests} works them out when somebody needs them. Each step has as many words in the list as there are pieces of code for the tests. The first one says which step it is, see `step`; the answers take
 * their place. If a piece asks, the code comes back, and HEAD is the number of that step. It has the same argument as {@link Loop}. Behind word LENGTH stand the addresses of the pieces for ENABLED, those of the pieces for steps, and the last state that ENABLED was worked out for.
 *
 * The array of registers has the row of the state from word 1 on, that of the next state behind it, and what ENABLED says; and from word `one` on the same row for the pieces for ENABLED.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `write_pair` and `write_late`, from src/code.blood, and `is_taken`, from src/live.blood: whether a step is one of an action is only worked out where the check asks for it.
 */
final class Steps extends Asm {
  /** A step from one state to another. `more`: the first one has a step to another state, not only to itself. Then the last piece for ENABLED is not needed: see `Tests.whole`. */
  static long step(int from, int to, boolean more) { return (long) from << 32 | to | (more ? Long.MIN_VALUE : 0); }
  static int from(long s) { return (int) (s >>> 32) & 0x7fffffff; } static int to(long s) { return (int) s; } static boolean more(long s) { return s < 0; }
  /** `row`: words of a row. `enabled`, `steps`: for each piece the word of the registers that says where it goes on, or 0. `last`: whether the last piece for ENABLED can be left out. */
  Steps(int row, int[] enabled, int[] steps, int one, boolean last) {
    int top = label(), out = label(), same = label(), known = Loop.LENGTH + enabled.length + steps.length, saved[] = {RBX, RBP, R12, R13, R14, R15};
    for (int r : saved) push(r); number(SUB, RSP, 8);
    move(RBX, RDI); load(R12, RBX, Loop.OUT * 8); load(R13, RBX, Loop.HEAD * 8); load(R14, RBX, Loop.ROWS * 8); load(RBP, RBX, Loop.REGS * 8); number(RAX, -1); store(RAX, RBX, known * 8);
    move(RAX, R13); times(RAX, RAX, steps.length * 8); op(ADD, R12, RAX);
    here(top); op(CMP, R13, RBX, Loop.LIMIT * 8); jump(GE, out);
    load(R15, R12, 0); move(RAX, R15); shr(RAX, 32); op(CMP, RAX, RBX, known * 8); jump(E, same); store(RAX, RBX, known * 8);
    move32(RAX, RAX); number(RCX, 0x7fffffffL); op(AND, RAX, RCX); place(row); for (int j = 0; j < row; j++) { load(RAX, RDX, j * 8); store(RAX, RBP, (1 + j) * 8); if (enabled.length > 0) store(RAX, RBP, (one + 1 + j) * 8); }
    for (int i = 0; i < enabled.length; i++) {
      int not = label(), end = label(); if (last && i == enabled.length - 1) { test(R15); jump(GE, not); number(RAX, 1); jump(end); here(not); }
      if (enabled[i] > 0) set(0, RBP, (one + enabled[i]) * 8); lea(RDI, RBP, -1, 1, one * 8); says(i, out); load(RAX, RBP, one * 8); here(end); store(RAX, RBP, (1 + 2 * row + i) * 8);
    }
    here(same); move32(RAX, R15); place(row); for (int j = 0; j < row; j++) { load(RAX, RDX, j * 8); store(RAX, RBP, (1 + row + j) * 8); }
    for (int i = 0; i < steps.length; i++) { if (steps[i] > 0) set(0, RBP, steps[i] * 8); move(RDI, RBP); says(enabled.length + i, out); load(RAX, RBP, 0); store(RAX, R12, i * 8); }
    number(ADD, R12, steps.length * 8); number(ADD, R13, 1); jump(top);
    here(out); store(R13, RBX, Loop.HEAD * 8); number(ADD, RSP, 8); for (int i = saved.length; i-- > 0; ) pop(saved[i]); back();
  }
  /** Calls a piece on the registers at rdi. If it asks, the code goes to `no`. */
  private void says(int i, int no) { lea(RSI, RBP, -1, 1, 0); load(RDX, RBX, Loop.TERMS * 8); call(RBX, (Loop.LENGTH + i) * 8); number(CMP, RAX, 1); jump(NE, no); }
  /** rdx = the address of row rax, see `Loop.place`. */
  private void place(int row) { move(RDX, RAX); shr(RDX, Store.BITS - 4); number(AND, RDX, -16); load(RDX, R14, RDX, 1, 0); number(AND, RAX, Store.PART - 1); if (row == 1) lea(RDX, RDX, RAX, 8, 0); else { times(RAX, RAX, row * 8); op(ADD, RDX, RAX); } }
}
