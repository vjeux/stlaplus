package stla.spec;

import java.util.Arrays;

/**
 * Writes instructions one after the other, all with 64 bits unless it says something else, and jumps to labels. The registers have their names from x86-64. On ARM they are others: the first arguments of a function stand in the same ones on both, and rbx, rbp and r12 to r15 belong to the caller. There, only
 * CMP and `swap` set flags. For all others that x86-64 sets flags with, `result` keeps the register, and the jump behind it looks at that.
 */
class Asm extends Bytes {
  static final int RAX = ARM ? 5 : 0, RCX = ARM ? 3 : 1, RDX = 2, RBX = ARM ? 19 : 3, RBP = ARM ? 20 : 5, RSI = ARM ? 1 : 6, RDI = ARM ? 0 : 7, R8 = ARM ? 4 : 8, R9 = ARM ? 6 : 9, R10 = ARM ? 7 : 10, R11 = ARM ? 8 : 11, R12 = ARM ? 21 : 12, R13 = ARM ? 22 : 13, R14 = ARM ? 23 : 14, R15 = ARM ? 24 : 15;
  private static final int RSP = 4, T = Arm.T, AT = Arm.AT;
  /** Conditions: equal, less, greater. One more is the opposite of the first two, one less that of the last. */
  static final int E = 4, NE = 5, NEG = 8, L = 12, GE = 13, LE = 14, G = 15;
  static final int ADD = 0, OR = 1, AND = 4, SUB = 5, XOR = 6, CMP = 7;
  private int[] at = new int[64], from = new int[64], to = new int[64]; private int labels, jumps;

  /** On ARM: the register that the flags of x86-64 would say something about, or -1 if the processor has flags, and up to where that holds. */
  private int result = -1, told = -1; /** Whether it is only its sign and whether it is 0. */ private boolean sign;
  private void says(int r) { result = r; told = n; sign = false; }
  private void changed(int r) { says(r); sign = true; }

  int label() { if (labels == at.length) at = Arrays.copyOf(at, labels * 2); at[labels] = -1; return labels++; }
  void here(int l) { if (at[l] >= 0) throw new IllegalStateException("a label twice"); at[l] = n; }
  private void target(int l) { if (jumps == from.length) { from = Arrays.copyOf(from, jumps * 2); to = Arrays.copyOf(to, jumps * 2); } if (!ARM) word(0); from[jumps] = n; to[jumps++] = l; }
  void jump(int l) { if (ARM) arm.jump(); else put(0xe9); target(l); }
  void jump(int c, int l) {
    if (!ARM) { put(0x0f, 0x80 | c); target(l); return; }
    if (told != n) throw new IllegalStateException("nothing has set the flags"); if (result < 0) arm.jump(c); else if (c == E || c == NE) arm.jump(c == E, result); else { if (sign && c != NEG && c != NEG + 1) throw new IllegalStateException("these flags are only there on x86-64"); arm.compareNumber(result, 0); result = -1; arm.jump(c); } target(l); told = n;
  }
  /** The instructions; all labels have to be there. */
  byte[] code() {
    for (int i = 0; i < jumps; i++) { int a = at[to[i]]; if (a < 0) throw new IllegalStateException("a jump to nowhere"); aim(from[i], a); }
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

  /** On ARM: the address of [base + index * scale] is in x16, or it is `base` if there is no index. */
  private int place(int base, int index, int scale) { if (index < 0) return base; arm.place(base, index, scale == 8 ? 3 : scale == 4 ? 2 : 0); return AT; }
  private void word(int base, int index, int scale, int disp) { if (index >= 0 && scale == 8 && disp == 0) arm.load8(T, base, index); else arm.load(T, place(base, index, scale), disp); }

  void load(int r, int base, int disp) { load(r, base, -1, 1, disp); }
  void load(int r, int base, int index, int scale, int disp) { if (ARM) { if (index >= 0 && scale == 8 && disp == 0) arm.load8(r, base, index); else arm.load(r, place(base, index, scale), disp); } else mem(true, r, base, index, scale, disp, 0x8b); }
  /** A word that another worker may be writing. Whoever sees it also sees all that this worker has written before. On x86-64 that holds for each word. */
  void acquire(int r, int base, int index, int scale) { if (ARM) { arm.place(base, index, scale == 8 ? 3 : 0); arm.acquire(r, AT); } else load(r, base, index, scale, 0); }
  void store(int r, int base, int disp) { store(r, base, -1, 1, disp); }
  void store(int r, int base, int index, int scale, int disp) { if (ARM) arm.store(r, place(base, index, scale), disp); else mem(true, r, base, index, scale, disp, 0x89); }
  /** The lower 32 bits. */
  void store32(int r, int base, int index, int scale, int disp) { if (ARM) arm.store32(r, place(base, index, scale), disp); else mem(false, r, base, index, scale, disp, 0x89); }
  /** A number that fits into 32 bits with its sign. */
  void set(long k, int base, int disp) { if (k != (int) k) throw new IllegalStateException("a long number"); if (ARM) { if (k != 0) arm.number(T, k); arm.store(k == 0 ? Arm.ZERO : T, base, disp); return; } mem(true, 0, base, -1, 1, disp, 0xc7); word((int) k); }
  void move(int r, int m) { if (ARM) arm.move(r, m); else reg(true, r, m, 0x8b); }
  /** r = the lower 32 bits of m. */
  void move32(int r, int m) { if (ARM) arm.move32(r, m); else reg(false, r, m, 0x8b); }
  /** This can change the flags. */
  void number(int r, long k) {
    if (ARM) { arm.number(r, k); return; }
    if (k == 0) { reg(false, r, r, 0x33); return; }
    if (k > 0 && k <= 0xffffffffL) { if (r > 7) put(0x41); put(0xb8 | r & 7); word((int) k); return; }
    put(0x48 | r >> 3, 0xb8 | r & 7); word((int) k); word((int) (k >>> 32));
  }
  void lea(int r, int base, int index, int scale, int disp) { if (ARM) { if (index < 0) arm.plus(r, base, disp); else { arm.op(ADD, false, r, base, index, scale == 8 ? 3 : 0); arm.plus(r, r, disp); } return; } mem(true, r, base, index, scale, disp, 0x8d); }
  /** Writes r if the word of memory is what rax has, else rax gets that word. No other processor comes in between. The flag for "equal" says whether r was written. */
  void swap(int r, int base, int index, int scale) { if (ARM) { arm.place(base, index, scale == 8 ? 3 : 0); arm.swap(r, RAX); says(-1); return; } int disp = 0; put(0xf0); mem(true, r, base, index, scale, disp, 0x0f, 0xb1); }
  void op(int o, int r, int m) { if (ARM) { if (o == CMP) arm.compare(r, m); else arm.op(o, r, r, m); changed(o == CMP ? -1 : r); return; } reg(true, r, m, o << 3 | 3); }
  void op(int o, int r, int base, int disp) { op(o, r, base, -1, 1, disp); }
  void op(int o, int r, int base, int index, int scale, int disp) { if (ARM) { word(base, index, scale, disp); op(o, r, T); return; } mem(true, r, base, index, scale, disp, o << 3 | 3); }
  /** The same with a word of memory as the first operand, which gets the result. */
  void with(int o, int base, int disp, int r) { if (ARM) { arm.load(T, base, disp); arm.op(o, T, T, r); arm.store(T, base, disp); return; } mem(true, r, base, -1, 1, disp, o << 3 | 1); }
  void number(int o, int r, long k) {
    if (ARM) { if (o == CMP) arm.compareNumber(r, k); else arm.opNumber(o, r, r, k); changed(o == CMP ? -1 : r); return; }
    if (k == (byte) k) { reg(true, o, r, 0x83); put((int) k); return; }
    if (k != (int) k) throw new IllegalStateException("a long number"); reg(true, o, r, 0x81); word((int) k);
  }
  /** Compares a word of memory and a small number. */
  void small(int o, int base, int index, int scale, int disp, int k) { if (k != (byte) k || o != CMP) throw new IllegalStateException("a long number"); if (ARM) { word(base, index, scale, disp); arm.compareNumber(T, k); says(-1); return; } mem(true, o, base, index, scale, disp, 0x83); put(k); }
  void test(int r) { if (ARM) says(r); else reg(true, r, r, 0x85); }
  void shl(int r, int k) { if (ARM) { arm.shl(r, r, k); changed(r); return; } reg(true, 4, r, 0xc1); put(k); }
  void shr(int r, int k) { if (ARM) { arm.shr(r, r, k); changed(r); return; } reg(true, 5, r, 0xc1); put(k); }
  /** By the number in rcx. */
  void shr(int r) { if (ARM) { arm.shift(false, r, r, RCX); changed(r); return; } reg(true, 5, r, 0xd3); }
  /** r *= m. */
  void times(int r, int m) { if (ARM) arm.times(r, r, m); else reg(true, r, m, 0x0f, 0xaf); }
  /** r = m * k. */
  void times(int r, int m, int k) { if (ARM) { arm.timesNumber(r, m, k); return; } reg(true, r, m, 0x69); word(k); }
  /** Tells the processor that this place in memory is needed soon. */
  void fetch(int base, int index, int scale, int disp) { if (ARM) { if (index >= 0 && scale == 8 && disp == 0) arm.fetch8(base, index); else arm.fetch(place(base, index, scale), disp); } else mem(false, 1, base, index, scale, disp, 0x0f, 0x18); }
  /** A call of the function whose place stands in memory. */
  void call(int base, int disp) { call(base, -1, 1, disp); }
  void call(int base, int index, int scale, int disp) { if (ARM) { word(base, index, scale, disp); arm.call(T); } else mem(false, 2, base, index, scale, disp, 0xff); }
  private void push(int r) { if (r > 7) put(0x41); put(0x50 | r & 7); }
  private void pop(int r) { if (r > 7) put(0x41); put(0x58 | r & 7); }
  /** The begin of a function that needs these registers for itself, and gives them back; and its end, with the result in rax. It can call others. */
  void enter(int... saved) { if (ARM) { int[] l = Arrays.copyOf(saved, saved.length + 1); l[saved.length] = 30; arm.push(l); return; } for (int r : saved) push(r); if (saved.length % 2 == 0) number(SUB, RSP, 8); }
  void leave(int... saved) { if (ARM) { int[] l = Arrays.copyOf(saved, saved.length + 1); l[saved.length] = 30; arm.pop(l); back(); return; } if (saved.length % 2 == 0) number(ADD, RSP, 8); for (int i = saved.length; i-- > 0; ) pop(saved[i]); back(); }
  /** On ARM the result of a function that somebody else calls is in another register. */
  void back() { if (ARM) { arm.move(0, RAX); arm.back(); } else put(0xc3); }
  /** The code is for rows with so many words. On ARM, only short code can have short jumps. */
  void words(int n) { if (n > 300) arm.far = true; }
}
