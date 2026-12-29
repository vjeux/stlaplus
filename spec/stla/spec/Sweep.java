package stla.spec;

/**
 * Tests for many rows of {@link Store}, one after the other, as machine code. For each row from HEAD on up to LIMIT it calls all pieces of code and writes down what they say, one word for each. If one of them asks, the code comes back, and HEAD is
 * the number of that row. It has the same argument as {@link Loop}; the addresses of the pieces stand from word LENGTH on.
 */
final class Sweep extends Asm {
  /** `row`: words of a row, `key`: those that are compared. `holds`: for each piece the word of the registers that says where it goes on, or 0. */
  Sweep(int row, int key, int[] holds) {
    int top = label(), out = label(), saved[] = {RBX, RBP, R12, R13, R14, R15};
    words(row); enter(saved);
    move(RBX, RDI); load(R12, RBX, Loop.OUT * 8); load(R13, RBX, Loop.HEAD * 8); load(R14, RBX, Loop.ROWS * 8); load(RBP, RBX, Loop.REGS * 8);
    here(top); op(CMP, R13, RBX, Loop.LIMIT * 8); jump(GE, out);
    move(RAX, R13); Loop.take(this, RBP, 1, row, key);
    for (int i = 0; i < holds.length; i++) {
      if (holds[i] > 0) set(0, RBP, holds[i] * 8);
      move(RDI, RBP); move(RSI, R12); load(RDX, RBX, Loop.TERMS * 8); call(RBX, (Loop.LENGTH + i) * 8); number(CMP, RAX, 1); jump(NE, out);
      load(RAX, RBP, 0); store(RAX, R12, i * 8);
    }
    number(ADD, R12, holds.length * 8); number(ADD, R13, 1); jump(top);
    here(out); store(R13, RBX, Loop.HEAD * 8); leave(saved);
  }
}
