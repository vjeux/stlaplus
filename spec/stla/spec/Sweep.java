package stla.spec;

/**
 * Tests for many rows of {@link Store}, one after the other, as machine code. For each row from HEAD on up to LIMIT it calls all pieces of code and writes down what they say, one word for each. If one of them asks, the code comes back, and HEAD is
 * the number of that row. It has the same argument as {@link Loop}; the addresses of the pieces stand from word LENGTH on.
 */
final class Sweep extends Asm {
  /** `row`: words of a row. `holds`: for each piece the word of the registers that says where it goes on, or 0. */
  Sweep(int row, int[] holds) {
    int top = label(), out = label(), saved[] = {RBX, RBP, R12, R13, R14, R15};
    for (int r : saved) push(r); number(SUB, RSP, 8);
    move(RBX, RDI); load(R12, RBX, Loop.OUT * 8); load(R13, RBX, Loop.HEAD * 8); load(R14, RBX, Loop.ROWS * 8); load(RBP, RBX, Loop.REGS * 8);
    here(top); op(CMP, R13, RBX, Loop.LIMIT * 8); jump(GE, out);
    // Where the row stands: see `Loop.place`.
    move(RAX, R13); move(RDX, RAX); shr(RDX, Store.BITS - 4); number(AND, RDX, -16); load(RDX, R14, RDX, 1, 0); number(AND, RAX, Store.PART - 1); if (row == 1) lea(RDX, RDX, RAX, 8, 0); else { times(RAX, RAX, row * 8); op(ADD, RDX, RAX); }
    for (int j = 0; j < row; j++) { load(RAX, RDX, j * 8); store(RAX, RBP, (1 + j) * 8); }
    for (int i = 0; i < holds.length; i++) {
      if (holds[i] > 0) set(0, RBP, holds[i] * 8);
      move(RDI, RBP); move(RSI, R12); load(RDX, RBX, Loop.TERMS * 8); call(RBX, (Loop.LENGTH + i) * 8); number(CMP, RAX, 1); jump(NE, out);
      load(RAX, RBP, 0); store(RAX, R12, i * 8);
    }
    number(ADD, R12, holds.length * 8); number(ADD, R13, 1); jump(top);
    here(out); store(R13, RBX, Loop.HEAD * 8); number(ADD, RSP, 8); for (int i = saved.length; i-- > 0; ) pop(saved[i]); back();
  }
}
