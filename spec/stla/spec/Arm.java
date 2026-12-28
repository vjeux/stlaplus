package stla.spec;

/**
 * Writes instructions for ARM processors (AArch64), all with 64 bits unless it says something else. Operations and conditions have the numbers that x86-64 has for them, because {@link Asm} and {@link Mach} say what they want in these.
 *
 * x16 and x17 are for the inside of one operation here: x16 for an address, x17 for a number or a word of memory. Nobody else keeps anything in them. x18 belongs to the system.
 */
final class Arm {
  /** Thrown where a jump is too far for its instruction: 1 MB. Then the code is written again, see {@link #far}. */
  static final class Far extends IllegalStateException { Far() { super("a jump that is too far"); } }
  static final int T = 17, AT = 16, ZERO = 31, SP = 31;
  private static final int ADD = 0, OR = 1, AND = 4, SUB = 5, XOR = 6, CMP = 7;
  private final Bytes to; Arm(Bytes b) { to = b; }
  /** Whether jumps under a condition and addresses can be further away than 1 MB: they take two instructions. */
  boolean far = Boolean.getBoolean("stla.compile.far");
  void ins(int x) { to.word(x); }

  // ---------------------------------------------------------------- numbers

  void number(int r, long k) {
    int zeros = 0, ones = 0; for (int i = 0; i < 64; i += 16) { long x = k >>> i & 0xffff; if (x == 0) zeros++; if (x == 0xffff) ones++; }
    int m; if (zeros < 3 && ones < 3 && (m = mask(k)) >= 0) { ins(0xB2000000 | m << 10 | ZERO << 5 | r); return; }
    boolean not = ones > zeros; int skip = not ? 0xffff : 0; boolean first = true;
    for (int i = 0; i < 4; i++) { int x = (int) (k >>> 16 * i) & 0xffff; if (x == skip) continue; ins((!first ? 0xF2800000 : not ? 0x92800000 : 0xD2800000) | i << 21 | (first && not ? ~x & 0xffff : x) << 5 | r); first = false; }
    if (first) ins((not ? 0x92800000 : 0xD2800000) | r);
  }
  /** How AND, OR and XOR write a number that is a row of ones, turned and repeated: 13 bits. -1 if it is none. */
  static int mask(long k) {
    if (k == 0 || k == -1) return -1; int size = 64; while (size > 2) { int h = size / 2; long m = (1L << h) - 1; if ((k & m) != (k >>> h & m)) break; size = h; }
    long m = size == 64 ? -1 : (1L << size) - 1, x = k & m; int ones = Long.bitCount(x); if (ones == size) return -1;
    for (int r = 0; r < size; r++) { long y = r == 0 ? x : (x << r | x >>> size - r) & m; if (y == (1L << ones) - 1) return (size == 64 ? 1 : 0) << 12 | r << 6 | (size == 64 ? 0 : ~(2 * size - 1) & 63) | ones - 1; }
    return -1;
  }
  void move(int d, int m) { if (d != m) ins(0xAA0003E0 | m << 16 | d); }
  /** The lower 32 bits. */
  void move32(int d, int m) { ins(0x2A0003E0 | m << 16 | d); }

  // ---------------------------------------------------------------- operations

  /** d = x o y, where y is shifted to the left first. `sets`: it says by the flags whether the result is 0 or negative; OR and XOR can't. */
  void op(int o, boolean sets, int d, int x, int y, int left) { ins((o == ADD ? sets ? 0xAB000000 : 0x8B000000 : o == SUB ? sets ? 0xEB000000 : 0xCB000000 : o == AND ? sets ? 0xEA000000 : 0x8A000000 : o == OR ? 0xAA000000 : o == XOR ? 0xCA000000 : 0xEB000000) | y << 16 | left << 10 | x << 5 | (o == CMP ? ZERO : d)); }
  void op(int o, int d, int x, int y) { op(o, false, d, x, y, 0); }
  /** The same with a number in the place of y. Such operations have names of their own, because a register is a number here, too. */
  void opNumber(int o, boolean sets, int d, int x, long k) {
    if (o == CMP) { sets = true; d = ZERO; o = SUB; }
    if (o == ADD || o == SUB) { boolean less = o == SUB ^ k < 0; long a = Math.abs(k); if (a >= 0 && a < 4096 || a >= 0 && (a & 4095) == 0 && a >> 12 < 4096) { ins((less ? sets ? 0xF1000000 : 0xD1000000 : sets ? 0xB1000000 : 0x91000000) | (a < 4096 ? (int) a << 10 : 1 << 22 | (int) (a >> 12) << 10) | x << 5 | d); return; } }
    else { int m = mask(k); if (m >= 0) { ins((o == AND ? sets ? 0xF2000000 : 0x92000000 : o == OR ? 0xB2000000 : 0xD2000000) | m << 10 | x << 5 | d); return; } }
    if (x == T) throw new IllegalStateException("x17 twice"); number(T, k); op(o, sets, d, x, T, 0);
  }
  void opNumber(int o, int d, int x, long k) { opNumber(o, false, d, x, k); }
  void compare(int x, int y) { op(CMP, true, ZERO, x, y, 0); }
  void compareNumber(int x, long k) { opNumber(CMP, true, ZERO, x, k); }
  void shl(int d, int x, int k) { k &= 63; ins(0xD3400000 | (64 - k & 63) << 16 | 63 - k << 10 | x << 5 | d); }
  void shr(int d, int x, int k) { ins(0xD340FC00 | (k & 63) << 16 | x << 5 | d); }
  /** By the lower 6 bits of y. */
  void shift(boolean left, int d, int x, int y) { ins((left ? 0x9AC02000 : 0x9AC02400) | y << 16 | x << 5 | d); }
  /** d = x ^ y >>> k. */
  void fold(int d, int x, int y, int k) { ins(0xCA400000 | y << 16 | k << 10 | x << 5 | d); }
  void times(int d, int x, int y) { ins(0x9B007C00 | y << 16 | x << 5 | d); }
  void timesNumber(int d, int x, long k) { if (Long.bitCount(k) == 1) shl(d, x, Long.numberOfTrailingZeros(k)); else { number(T, k); times(d, x, T); } }
  void divide(int d, int x, int y) { ins(0x9AC00C00 | y << 16 | x << 5 | d); }
  /** d = a - x * y. */
  void rest(int d, int a, int x, int y) { ins(0x9B008000 | y << 16 | a << 10 | x << 5 | d); }
  /** How many bits are 1. */
  void count(int d, int x) { ins(0x9E670000 | x << 5 | 16); ins(0x0E205800 | 16 << 5 | 16); ins(0x0E31B800 | 16 << 5 | 16); ins(0x1E260000 | 16 << 5 | d); }

  // ---------------------------------------------------------------- memory

  /** d = x + k. The flags stay as they are. */
  void plus(int d, int x, int k) {
    if (k == 0) { move(d, x); return; } int a = Math.abs(k), o = k < 0 ? 0xD1000000 : 0x91000000; if (a >= 1 << 24) throw new IllegalStateException("a place that is too far");
    if (a >> 12 != 0) { ins(o | 1 << 22 | (a >> 12) << 10 | x << 5 | d); x = d; } if ((a & 4095) != 0) ins(o | (a & 4095) << 10 | x << 5 | d);
  }
  /** x16 = base + index * 2^left. */
  void place(int base, int index, int left) { op(ADD, false, AT, base, index, left); }
  /** One word, or half of one. */
  private void mem(boolean wide, boolean load, int r, int base, int disp) {
    int s = wide ? 3 : 2; if (disp >= 0 && (disp & (1 << s) - 1) == 0 && disp >> s < 4096) { ins((wide ? 0xF9000000 : 0xB9000000) | (load ? 1 << 22 : 0) | (disp >> s) << 10 | base << 5 | r); return; }
    if (disp >= -256 && disp < 256) { ins((wide ? 0xF8000000 : 0xB8000000) | (load ? 1 << 22 : 0) | (disp & 511) << 12 | base << 5 | r); return; }
    // The upper part of the distance goes into x16.
    int low = disp & 4095 & -(1 << s); plus(AT, base, disp - low); mem(wide, load, r, AT, low);
  }
  void load(int r, int base, int disp) { mem(true, true, r, base, disp); }
  void store(int r, int base, int disp) { mem(true, false, r, base, disp); }
  /** Two words side by side; the distance is less than 512. */
  void store2(int r, int s, int base, int disp) { ins(0xA9000000 | (disp >> 3 & 127) << 15 | s << 10 | base << 5 | r); }
  void load32(int r, int base, int disp) { mem(false, true, r, base, disp); }
  void store32(int r, int base, int disp) { mem(false, false, r, base, disp); }
  /** The word at base + index * 8. */
  void load8(int r, int base, int index) { ins(0xF8607800 | index << 16 | base << 5 | r); }
  /** The word at x16. Whatever this processor reads after it was also written before it, if somebody has written it with a release. */
  void acquire(int r, int at) { ins(0xC8DFFC00 | at << 5 | r); }
  /** Tells the processor that this place is needed soon. */
  void fetch(int base, int disp) { if (disp < 0 || disp >= 32768 || (disp & 7) != 0) { plus(AT, base, disp); base = AT; disp = 0; } ins(0xF9800000 | disp >> 3 << 10 | base << 5); }
  void fetch8(int base, int index) { ins(0xF8A07800 | index << 16 | base << 5); }
  /**
   * Writes `r` to the place in x16 if the word there is `old`; else `old` gets that word. The flag for "equal" says whether it was written. No other processor comes in between. It is an acquire and a release: what this one has written before is there for everybody who
   * finds `r`, and what was written before the word that it finds is there for this one. Changes x9.
   */
  void swap(int r, int old) { ins(0xC85FFC00 | AT << 5 | T); compare(T, old); ins(0x54000000 | 3 << 5 | 1); ins(0xC800FC00 | 9 << 16 | AT << 5 | r); ins(0x35000000 | (-4 & 0x7ffff) << 5 | 9); move(old, T); }

  // ---------------------------------------------------------------- jumps

  /** The number of a condition: equal, negative, less, greater, and their opposites. */
  static int condition(int c) { switch (c) { case 4: return 0; case 5: return 1; case 8: return 4; case 9: return 5; case 12: return 11; case 13: return 10; case 14: return 13; case 15: return 12; default: throw new IllegalStateException("condition " + c); } }
  void choose(int c, int d, int yes, int no) { ins(0x9A800000 | no << 16 | condition(c) << 12 | yes << 5 | d); }
  /** d = 1 or 0. */
  void truth(int c, int d) { ins(0x9A9F07E0 | (condition(c) ^ 1) << 12 | d); }
  /** Jumps whose target {@link #aim} writes later: always, under a condition, or if a register is 0 or not. */
  void jump() { ins(0x14000000); }
  void jump(int c) { if (far) { ins(0x54000000 | 2 << 5 | condition(c) ^ 1); jump(); } else ins(0x54000000 | condition(c)); }
  void jump(boolean zero, int r) { if (far) { ins((zero ? 0xB5000000 : 0xB4000000) | 2 << 5 | r); jump(); } else ins((zero ? 0xB4000000 : 0xB5000000) | r); }
  /** r = an address in the code, which `aim` writes later; it is not further away than 1 MB. */
  void address(int r) { ins(0x10000000 | r); }
  /** r = the address of the place `at` in the code. All code begins at a multiple of 4096. */
  void address(int r, int at) { int d = at - to.n; if (!far) { ins(aim(0x10000000 | r, d)); return; } int p = (at >> 12) - (to.n >> 12); ins(0x90000000 | (p & 3) << 29 | (p >> 2 & 0x7ffff) << 5 | r); ins(0x91000000 | (at & 4095) << 10 | r << 5 | r); }
  static int aim(int x, int d) {
    if ((d & 3) != 0 && (x & 0x9f000000) != 0x10000000) throw new IllegalStateException("a jump between two instructions");
    if ((x & 0x7c000000) == 0x14000000) return x & 0xfc000000 | d >> 2 & 0x3ffffff;
    if (d < -(1 << 20) || d >= 1 << 20) throw new Far();
    if ((x & 0x9f000000) == 0x10000000) return x & 0x9f00001f | (d & 3) << 29 | (d >> 2 & 0x7ffff) << 5;
    return x & 0xff00001f | (d >> 2 & 0x7ffff) << 5;
  }
  void go(int r) { ins(0xD61F0000 | r << 5); }
  void call(int r) { ins(0xD63F0000 | r << 5); }
  void back() { ins(0xD65F03C0); }
  /** Puts registers onto the stack, which is always a multiple of 16; and takes them back. */
  void push(int... l) { int s = l.length + 1 & -2; ins(0xD1000000 | s * 8 << 10 | SP << 5 | SP); for (int i = 0; i < l.length; i += 2) if (i + 1 < l.length) ins(0xA9000000 | i << 15 | l[i + 1] << 10 | SP << 5 | l[i]); else store(l[i], SP, i * 8); }
  void pop(int... l) { int s = l.length + 1 & -2; for (int i = 0; i < l.length; i += 2) if (i + 1 < l.length) ins(0xA9400000 | i << 15 | l[i + 1] << 10 | SP << 5 | l[i]); else load(l[i], SP, i * 8); ins(0x91000000 | s * 8 << 10 | SP << 5 | SP); }
}
