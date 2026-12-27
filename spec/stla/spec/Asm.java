package stla.spec;

import java.util.Arrays;

/** Writes instructions for x86-64 one after the other, all with 64 bits unless it says something else, and jumps to labels. */
class Asm {
  static final int RAX = 0, RCX = 1, RDX = 2, RBX = 3, RSP = 4, RBP = 5, RSI = 6, RDI = 7, R8 = 8, R9 = 9, R10 = 10, R11 = 11, R12 = 12, R13 = 13, R14 = 14, R15 = 15;
  /** Conditions: equal, less, greater. One more is the opposite of the first two, one less that of the last. */
  static final int E = 4, NE = 5, NEG = 8, L = 12, GE = 13, LE = 14, G = 15;
  static final int ADD = 0, OR = 1, AND = 4, SUB = 5, XOR = 6, CMP = 7;
  private byte[] b = new byte[1024]; int n;
  private int[] at = new int[64], from = new int[64], to = new int[64]; private int labels, jumps;

  void put(int... l) { if (n + l.length > b.length) b = Arrays.copyOf(b, b.length * 2); for (int x : l) b[n++] = (byte) x; }
  void word(int x) { put(x, x >> 8, x >> 16, x >> 24); }

  int label() { if (labels == at.length) at = Arrays.copyOf(at, labels * 2); at[labels] = -1; return labels++; }
  void here(int l) { if (at[l] >= 0) throw new IllegalStateException("a label twice"); at[l] = n; }
  private void target(int l) { if (jumps == from.length) { from = Arrays.copyOf(from, jumps * 2); to = Arrays.copyOf(to, jumps * 2); } word(0); from[jumps] = n; to[jumps++] = l; }
  void jump(int l) { put(0xe9); target(l); }
  void jump(int c, int l) { put(0x0f, 0x80 | c); target(l); }
  /** The instructions; all labels have to be there. */
  byte[] code() {
    for (int i = 0; i < jumps; i++) { int a = at[to[i]]; if (a < 0) throw new IllegalStateException("a jump to nowhere"); int d = a - from[i]; for (int k = 0; k < 4; k++) b[from[i] - 4 + k] = (byte) (d >> 8 * k); }
    return Arrays.copyOf(b, n);
  }

  /** An instruction with a register and [base + index * scale + disp]; `index` is -1 if there is none. `wide`: 64 bits. */
  private void mem(boolean wide, int r, int base, int index, int scale, int disp, int... op) {
    if (index == RSP) throw new IllegalStateException("rsp as an index");
    int rex = (wide ? 8 : 0) | (r >> 3) << 2 | (index > 0 ? index >> 3 << 1 : 0) | base >> 3; if (rex != 0) put(0x40 | rex); put(op);
    int mod = disp == 0 && (base & 7) != 5 ? 0 : disp == (byte) disp ? 0x40 : 0x80;
    if (index < 0 && (base & 7) != 4) put(mod | (r & 7) << 3 | base & 7);
    else put(mod | (r & 7) << 3 | 4, (scale == 8 ? 3 : scale == 4 ? 2 : scale == 2 ? 1 : 0) << 6 | (index < 0 ? 4 : index & 7) << 3 | base & 7);
    if (mod == 0x40) put(disp); else if (mod == 0x80) word(disp);
  }
  private void reg(boolean wide, int r, int m, int... op) { int rex = (wide ? 8 : 0) | (r >> 3) << 2 | m >> 3; if (rex != 0) put(0x40 | rex); put(op); put(0xc0 | (r & 7) << 3 | m & 7); }

  void load(int r, int base, int disp) { mem(true, r, base, -1, 1, disp, 0x8b); }
  void load(int r, int base, int index, int scale, int disp) { mem(true, r, base, index, scale, disp, 0x8b); }
  void store(int r, int base, int disp) { mem(true, r, base, -1, 1, disp, 0x89); }
  void store(int r, int base, int index, int scale, int disp) { mem(true, r, base, index, scale, disp, 0x89); }
  /** The lower 32 bits. */
  void store32(int r, int base, int index, int scale, int disp) { mem(false, r, base, index, scale, disp, 0x89); }
  /** A number that fits into 32 bits with its sign. */
  void set(long k, int base, int disp) { if (k != (int) k) throw new IllegalStateException("a long number"); mem(true, 0, base, -1, 1, disp, 0xc7); word((int) k); }
  void move(int r, int m) { reg(true, r, m, 0x8b); }
  /** r = the lower 32 bits of m. */
  void move32(int r, int m) { reg(false, r, m, 0x8b); }
  /** This can change the flags. */
  void number(int r, long k) {
    if (k == 0) { reg(false, r, r, 0x33); return; }
    if (k > 0 && k <= 0xffffffffL) { if (r > 7) put(0x41); put(0xb8 | r & 7); word((int) k); return; }
    put(0x48 | r >> 3, 0xb8 | r & 7); word((int) k); word((int) (k >>> 32));
  }
  void lea(int r, int base, int index, int scale, int disp) { mem(true, r, base, index, scale, disp, 0x8d); }
  /** Writes r if the word of memory is what rax has, else rax gets that word. No other processor comes in between. The flag for "equal" says whether r was written. */
  void swap(int r, int base, int index, int scale, int disp) { put(0xf0); mem(true, r, base, index, scale, disp, 0x0f, 0xb1); }
  void op(int o, int r, int m) { reg(true, r, m, o << 3 | 3); }
  void op(int o, int r, int base, int disp) { mem(true, r, base, -1, 1, disp, o << 3 | 3); }
  void op(int o, int r, int base, int index, int scale, int disp) { mem(true, r, base, index, scale, disp, o << 3 | 3); }
  /** The same with a word of memory as the first operand, which gets the result. */
  void with(int o, int base, int disp, int r) { mem(true, r, base, -1, 1, disp, o << 3 | 1); }
  void number(int o, int r, long k) {
    if (k == (byte) k) { reg(true, o, r, 0x83); put((int) k); return; }
    if (k != (int) k) throw new IllegalStateException("a long number"); reg(true, o, r, 0x81); word((int) k);
  }
  /** A word of memory and a small number. */
  void small(int o, int base, int index, int scale, int disp, int k) { if (k != (byte) k) throw new IllegalStateException("a long number"); mem(true, o, base, index, scale, disp, 0x83); put(k); }
  void test(int r) { reg(true, r, r, 0x85); }
  void shl(int r, int k) { reg(true, 4, r, 0xc1); put(k); }
  void shr(int r, int k) { reg(true, 5, r, 0xc1); put(k); }
  /** By the number in rcx. */
  void shr(int r) { reg(true, 5, r, 0xd3); }
  /** r *= m. */
  void times(int r, int m) { reg(true, r, m, 0x0f, 0xaf); }
  /** r = m * k. */
  void times(int r, int m, int k) { reg(true, r, m, 0x69); word(k); }
  /** Tells the processor that this place in memory is needed soon. */
  void fetch(int base, int index, int scale, int disp) { mem(false, 1, base, index, scale, disp, 0x0f, 0x18); }
  /** A call of the function whose place stands in memory. */
  void call(int base, int disp) { mem(false, 2, base, -1, 1, disp, 0xff); }
  void call(int base, int index, int scale, int disp) { mem(false, 2, base, index, scale, disp, 0xff); }
  /** r = the address of a label. And the code goes on where the word at this place says. */
  void address(int r, int l) { put(0x48 | (r >> 3) << 2, 0x8d, (r & 7) << 3 | 5); target(l); }
  void leap(int base, int disp) { mem(false, 4, base, -1, 1, disp, 0xff); }
  void push(int r) { if (r > 7) put(0x41); put(0x50 | r & 7); }
  void pop(int r) { if (r > 7) put(0x41); put(0x58 | r & 7); }
  void back() { put(0xc3); }
}
