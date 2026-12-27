package stla.spec;

/**
 * Up to symmetry: writes the smallest words into the next states in a list, and their hash, as machine code. That is what `Images.Rows.key` and `Pack.hash` do, as long as the tables have the answer for each step. Where one is missing, the code
 * ends, and says at which state. What it has written of that one does not count.
 *
 * rdi has the address of the words below, rsi that of the list, rdx that of the tables. r8 is the place in the list and r9 its end, r10 the address of the row, r11 the number of the group, r15 what the hash is multiplied with.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: one routine makes what is compared for all next states, between making them and looking for them.
 */
final class Lowest extends Asm {
  /** The first state that is not done yet, and the end of the list. */
  static final int AT = 0, END = 1;
  /** Then for each step: where its table begins, in bytes, and how many places it has, less one. And the bits of its words that count, for those where some do not. */
  static final int TABLES = 2;
  /** How many words that are. */
  static int words(long[][] mask) { int n = TABLES + 2 * mask.length; for (long[] m : mask) n += m.length; return n; }

  /** `from`, `mask`, `shown`: for each step its first word in the row, which bits of its words count, and whether its smallest words are compared. */
  Lowest(Pack p, int[] from, long[][] mask, boolean[] shown) {
    int top = label(), mark = label(), out = label(), bits = TABLES + 2 * mask.length; boolean[] there = new boolean[p.moving];
    push(R14); push(R15); load(R8, RDI, AT * 8); load(R9, RDI, END * 8); number(R15, Pack.MIX);
    here(top);
    op(CMP, R8, R9); jump(GE, out); small(CMP, RSI, R8, 8, 0, 0); jump(L, mark);
    lea(R10, RSI, R8, 8, 8); number(R11, 0);
    for (int i = 0; i < mask.length; i++) {
      // The place in the table: see `Images.Known.find`.
      int n = mask[i].length, table = TABLES + 2 * i; move(RAX, R11);
      for (int j = 0; j < n; j++) { read(RCX, from[i] + j, mask[i][j], bits + j); op(XOR, RAX, RCX); times(RAX, R15); fold(); }
      times(RAX, R15); shr(RAX, 40); op(AND, RAX, RDI, (table + 1) * 8); times(RAX, RAX, (2 * n + 1) * 8); op(ADD, RAX, RDI, table * 8); op(ADD, RAX, RDX);
      // Whether it is the entry for this group and these words, or else the one behind it. An empty one has 0 for the second group.
      int found = label();
      for (int k = 0; k < 2; k++) {
        int no = k == 0 ? label() : out; load(RCX, RAX, n * 8); move(R14, RCX); shr(R14, 32); op(CMP, R14, R11); jump(NE, no); move32(RCX, RCX); number(SUB, RCX, 1); jump(NEG, out);
        for (int j = 0; j < n; j++) { read(R14, from[i] + j, mask[i][j], bits + j); op(CMP, R14, RAX, j * 8); jump(NE, no); }
        if (k == 0) { jump(found); here(no); number(ADD, RAX, (2 * n + 1) * 8); }
      }
      here(found);
      if (shown[i]) for (int j = 0; j < n; j++) {
        int to = from[i] + j - p.moving; load(R14, RAX, (n + 1 + j) * 8);
        if (there[to - p.key]) with(OR, R10, to * 8, R14); else store(R14, R10, to * 8); there[to - p.key] = true;
      }
      move(R11, RCX); bits += n;
    }
    for (int j = 0; j < p.moving; j++) if (!there[j]) throw new IllegalStateException("a word that no step writes");
    load(RAX, R10, 0); for (int j = 1; j < p.width; j++) { times(RAX, R15); fold(); op(XOR, RAX, R10, j * 8); }
    fold(); times(RAX, R15); store(RAX, R10, p.total * 8);
    number(ADD, R8, p.total + 2); jump(top);
    here(mark); number(ADD, R8, 2); jump(top);
    here(out); store(R8, RDI, AT * 8); number(RAX, 0); pop(R15); pop(R14); back();
  }
  /** r = the bits that count of a word of the row; `at`: where these bits stand. */
  private void read(int r, int word, long mask, int at) { load(r, R10, word * 8); if (mask != -1) op(AND, r, RDI, at * 8); }
  /** rax ^= rax >>> 32. Changes rcx. */
  private void fold() { move(RCX, RAX); shr(RCX, 32); op(XOR, RAX, RCX); }
}
