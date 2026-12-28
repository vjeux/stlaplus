package stla.spec;

import java.util.Arrays;

/** Machine code that grows: {@link Asm} and {@link Mach} write into it, for the processor that the program runs on. */
class Bytes {
  /** Whether that is an ARM processor (AArch64), and not x86-64. `-Dstla.compile.processor=arm` or `x86`, for tests that only write code. */
  static final boolean ARM = arm();
  private static boolean arm() { String s = System.getProperty("stla.compile.processor"); if (s != null) return s.equals("arm"); return Machine.processor() == Machine.ARM; }
  byte[] b = new byte[1024]; int n;
  /** Writes the instructions for ARM. */
  final Arm arm = new Arm(this);

  void put(int... l) { if (n + l.length + 16 > b.length) b = Arrays.copyOf(b, b.length * 2); for (int x : l) b[n++] = (byte) x; }
  void word(int x) { put(x, x >> 8, x >> 16, x >> 24); }
  /** The word in front of a place, and another one there. */
  int read(int from) { return b[from - 4] & 255 | (b[from - 3] & 255) << 8 | (b[from - 2] & 255) << 16 | b[from - 1] << 24; }
  void write(int from, int x) { for (int k = 0; k < 4; k++) b[from - 4 + k] = (byte) (x >> 8 * k); }
  /** The jump, or the address, whose instruction ends at `from` gets its target. */
  void aim(int from, int to) { write(from, ARM ? Arm.aim(read(from), to - from + 4) : to - from); }
}
