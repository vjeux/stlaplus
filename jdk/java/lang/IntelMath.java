/*
Copyright (c) 2014, Intel Corporation
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

    * Redistributions of source code must retain the above copyright notice,
    * this list of conditions and the following disclaimer.

    * Redistributions in binary form must reproduce the above copyright notice,
    * this list of conditions and the following disclaimer in the documentation
    * and/or other materials provided with the distribution.

    * Neither the name of Intel Corporation nor the names of its contributors
    * may be used to endorse or promote products derived from this software
    * without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
(INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON
ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
*/
package java.lang;

/**
 * exp, log, log10, pow, sin, cos and tan of {@link Math} on x86-64: the code of Intel's math library, which Java uses there, too. Their results can
 * differ from those of {@link StrictMath} in the last bit. Written by translator/tools/ToJava.java from the files of Android's libm (libm/x86_64 in
 * platform/bionic, android-7.0.0_r1), one statement for each instruction: r are the registers for whole numbers, x the vectors in two halves, s the
 * places on the stack, z, s, c and o the flags.
 */
final class IntelMath {
  private static final long M = 0xffffffffL;
  private static double d(long u) { return Double.longBitsToDouble(u); }
  private static long b(double x) { return Double.doubleToRawLongBits(x); }
  /** 32 and 64 bits of the tables, at a place that is counted in bytes. */
  private static int word(int at) { return T[at >> 2]; }
  private static long at(int at) { return T[at >> 2] & M | (long) T[(at >> 2) + 1] << 32; }
  private static long add(long a, long b) { return a + b & M | (a >>> 32) + (b >>> 32) << 32; }
  private static long sub(long a, long b) { return a - b & M | (a >>> 32) - (b >>> 32) << 32; }
  private static long signs(long a) { return (int) a >> 31 & M | (long) ((int) (a >>> 32) >> 31) << 32; }
  /** The whole part, or the lowest number if there is none. */
  private static int int32(double x) { return x > -2147483649.0 && x < 2147483648.0 ? (int) x : Integer.MIN_VALUE; }
  private static long whole(double x) { return x >= -9223372036854775808.0 && x < 9223372036854775808.0 ? (long) x : Long.MIN_VALUE; }
  /** 1 / x as rcpps says it, with about 12 bits. Only the lower half matters. The bits depend on the processor, and so do some results, in Java too. */
  private static long reciprocal(long x) { return Math.reciprocal((int) x) & M; }

  static double exp(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r8 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, t8 = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        t16 = x0l;
      case 1:
        x0h = x0l;
        x1l = at(0); x1h = at(8);
        x6l = at(96); x6h = at(104);
        x2l = at(16); x2h = at(24);
        x3l = at(32); x3h = at(40);
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32767; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        r2 = 16527L;
        i = (int) r2; j = (int) r0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        i = (int) r0; j = 15504; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r2 | (int) r0; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = -2147483648; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 13; continue; }
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x1l = b(d(x1l) + d(x6l)); x1h = b(d(x1h) + d(x6h));
        x7l = x1l; x7h = x1h;
        x1l = b(d(x1l) - d(x6l)); x1h = b(d(x1h) - d(x6h));
        x2l = b(d(x2l) * d(x1l)); x2h = b(d(x2h) * d(x1h));
        x4l = at(64); x4h = at(72);
        x3l = b(d(x3l) * d(x1l)); x3h = b(d(x3h) * d(x1h));
        x5l = at(80); x5h = at(88);
        x0l = b(d(x0l) - d(x2l)); x0h = b(d(x0h) - d(x2h));
        r0 = x7l & M;
        r1 = (int) r0 & M;
        k = (int) r1 & 63; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        k = (int) r1 << 4; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r0 >> 6; z = k == 0; s = k < 0; r0 = k & M;
        r2 = (int) r0 & M;
        x6l = at(112); x6h = at(120);
        x7l &= x6l; x7h &= x6h;
        x6l = at(128); x6h = at(136);
        x7l += x6l; x7h += x6h;
        x7l <<= 46; x7h <<= 46;
        x0l = b(d(x0l) - d(x3l)); x0h = b(d(x0h) - d(x3h));
        r8 = 144;
        x2l = at((int) r1 + (int) r8); x2h = at((int) r1 + (int) r8 + 8);
        x4l = b(d(x4l) * d(x0l)); x4h = b(d(x4h) * d(x0h));
        x6l = x0l; x6h = x0h;
        x1l = x0l; x1h = x0h;
        x6l = b(d(x6l) * d(x6l)); x6h = b(d(x6h) * d(x6h));
        x0l = b(d(x0l) * d(x6l)); x0h = b(d(x0h) * d(x6h));
        x5l = b(d(x5l) + d(x4l)); x5h = b(d(x5h) + d(x4h));
        x0l = b(d(x0l) * d(x6l));
        x6l = b(d(x6l) * d(at(48))); x6h = b(d(x6h) * d(at(56)));
        x1l = b(d(x1l) + d(x2l));
        x2l = x2h; x2h = x2h;
        x0l = b(d(x0l) * d(x5l)); x0h = b(d(x0h) * d(x5h));
        x1l = b(d(x1l) + d(x0l));
        x2l |= x7l; x2h |= x7h;
        x0l = x0h; x0h = x0h;
        x0l = b(d(x0l) + d(x1l));
        x0l = b(d(x0l) + d(x6l));
        i = (int) r2; j = 894; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        i = (int) r2; j = 1916; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 2; continue; }
        x0l = b(d(x0l) * d(x2l));
        x0l = b(d(x0l) + d(x2l));
        p = 16; continue;
      case 2:
        x3l = 0; x3h = 0;
        x4l = at(1168); x4h = at(1176);
        r2 = 4294966274L;
        i = (int) r2; j = (int) r0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        x5l = r2 & M; x5h = 0;
        n = x5l; x4l = n >>> 6 != 0 ? 0 : x4l << (int) n; x4h = n >>> 6 != 0 ? 0 : x4h << (int) n;
        r1 = (int) r0 & M;
        k = (int) r0 >> 1; z = k == 0; s = k < 0; r0 = k & M;
        x3l = x3l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x6l = at(1184); x6h = at(1192);
        x3l <<= 4; x3h <<= 4;
        x2l = sub(x2l, x3l); x2h = sub(x2h, x3h);
        x0l = b(d(x0l) * d(x2l));
        i = (int) r2; j = 52; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z && s == o) { p = 6; continue; }
        x4l &= x2l; x4h &= x2h;
        x3l = add(x3l, x6l); x3h = add(x3h, x6h);
        x2l = b(d(x2l) - d(x4l));
        x0l = b(d(x0l) + d(x2l));
        i = (int) r1; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s == o) { p = 5; continue; }
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32768; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 4; continue; }
        x6l = x0l; x6h = x0h;
        x0l = b(d(x0l) + d(x4l));
        x0l = b(d(x0l) * d(x3l));
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 3; continue; }
        p = 16; continue;
      case 3:
        x6l = b(d(x6l) * d(x3l));
        x4l = b(d(x4l) * d(x3l));
        x0l = x6l; x0h = 0;
        x6l ^= x4l; x6h ^= x4h;
        x6l = signs(x6l); x6h = signs(x6h);
        n = (x6l >>> 32) | (x6l >>> 32) << 32; x6h = (x6l >>> 32) | (x6l >>> 32) << 32; x6l = n;
        x0l <<= 1; x0h <<= 1;
        x0l >>>= 1; x0h >>>= 1;
        x0l ^= x6l; x0h ^= x6h;
        x6l >>>= 63; x6h >>>= 63;
        x0l += x6l; x0h += x6h;
        x0l += x4l; x0h += x4h;
        t24 = t24 & ~M | 15L;
        p = 14; continue;
      case 4:
        x0l = b(d(x0l) + d(x4l));
        x0l = b(d(x0l) * d(x3l));
        p = 16; continue;
      case 5:
        x0l = b(d(x0l) + d(x4l));
        x0l = b(d(x0l) * d(x3l));
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 8; continue; }
        p = 16; continue;
      case 6:
        x3l = add(x3l, x6l); x3h = add(x3h, x6h);
        x0l = b(d(x0l) + d(x2l)); x0h = b(d(x0h) + d(x2h));
        x0l = b(d(x0l) * d(x3l));
        t24 = t24 & ~M | 15L;
        p = 14; continue;
      case 7:
        i = (int) r0; j = 2146435072; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 10; continue; }
        r0 = (int) (t16 >>> 32) & M;
        i = (int) r0; j = -2147483648; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 9; continue; }
        x0l = at(1200); x0h = 0;
        x0l = b(d(x0l) * d(x0l));
      case 8:
        t24 = t24 & ~M | 14L;
        p = 14; continue;
      case 9:
        x0l = at(1216); x0h = 0;
        x0l = b(d(x0l) * d(x0l));
        t24 = t24 & ~M | 15L;
        p = 14; continue;
      case 10:
        r2 = (int) t16 & M;
        i = (int) r0; j = 2146435072; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 12; continue; }
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 12; continue; }
        r0 = (int) (t16 >>> 32) & M;
        i = (int) r0; j = 2146435072; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 11; continue; }
        x0l = at(1232); x0h = 0;
        p = 16; continue;
      case 11:
        x0l = at(1248); x0h = 0;
        p = 16; continue;
      case 12:
        x0l = t16; x0h = 0;
        x0l = b(d(x0l) + d(x0l));
        p = 16; continue;
      case 13:
        r0 = (int) (t16 >>> 32) & M;
        k = (int) r0 & 2147483647; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 1083179008; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 7; continue; }
        x0l = t16; x0h = 0;
        x0l = b(d(x0l) + d(at(1264)));
        p = 16; continue;
      case 14:
        t8 = x0l;
      case 15:
        x0l = t8; x0h = 0;
      case 16:
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double log(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r8 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, t8 = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        t24 = x0l;
      case 1:
        r0 = 4607182418800017408L;
        x2l = r0; x2h = 0;
        r2 = 8642407684923981824L;
        x3l = r2; x3h = 0;
        r1 = 32768L;
        x4l = r1; x4h = 0;
        r8 = -35184372088832L;
        x5l = r8; x5h = 0;
        x1l = x0l; x1h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        r1 = 16352L;
        x0l >>>= 27; x0h >>>= 27;
        r11 = 1280;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x1l <<= 12; x1h <<= 12;
        n = (x5l & M) | (x5l >>> 32) << 32; x6h = (x5h & M) | (x5h >>> 32) << 32; x6l = n;
        x1l >>>= 12; x1h >>>= 12;
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 32736; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 3; continue; }
      case 2:
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        x1l |= x3l; x1h |= x3h;
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
        x5l &= x1l; x5h &= x1h;
        x0l &= x6l; x0h &= x6h;
        x1l = b(d(x1l) - d(x5l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x1l = b(d(x1l) * d(x0l));
        x6l = at(3344); x6h = 0;
        x3l = at(3360); x3h = at(3368);
        x5l = b(d(x5l) - d(x2l));
        k = (int) r2 & 16711680; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 >>> 12; z = k == 0; s = k < 0; r2 = k & M;
        x0l = at((int) r11 + (int) r2); x0h = at((int) r11 + (int) r2 + 8);
        x4l = at(3376); x4h = at(3384);
        x1l = b(d(x1l) + d(x5l));
        x2l = at(3392); x2h = at(3400);
        x6l = b(d(x6l) * d(x7l));
        x5h = x1l; x5l = x5h;
        x7l = b(d(x7l) * d(at(3352)));
        x3l = b(d(x3l) * d(x1l));
        x0l = b(d(x0l) + d(x6l));
        x4l = b(d(x4l) * d(x5l)); x4h = b(d(x4h) * d(x5h));
        x5l = b(d(x5l) * d(x5l)); x5h = b(d(x5h) * d(x5h));
        x6h = x0l; x6l = x6h;
        x0l = b(d(x0l) + d(x1l));
        x4l = b(d(x4l) + d(x2l)); x4h = b(d(x4h) + d(x2h));
        x3l = b(d(x3l) * d(x5l)); x3h = b(d(x3h) * d(x5h));
        x6l = b(d(x6l) - d(x0l));
        x4l = b(d(x4l) * d(x1l));
        n = (x0h & M) | (x0h >>> 32) << 32; x2h = (x0h & M) | (x0h >>> 32) << 32; x2l = n;
        x1l = b(d(x1l) + d(x6l));
        x5l = b(d(x5l) * d(x5l));
        x7l = b(d(x7l) + d(x2l));
        x4l = b(d(x4l) + d(x3l)); x4h = b(d(x4h) + d(x3h));
        x1l = b(d(x1l) + d(x7l));
        x4l = b(d(x4l) * d(x5l)); x4h = b(d(x4h) * d(x5h));
        x1l = b(d(x1l) + d(x4l));
        n = (x4h & M) | (x4h >>> 32) << 32; x5h = (x4h & M) | (x4h >>> 32) << 32; x5l = n;
        x1l = b(d(x1l) + d(x5l));
        x0l = b(d(x0l) + d(x1l));
        p = 12; continue;
      case 3:
        x0l = t24; x0h = 0;
        x1l = t24; x1h = 0;
        i = (int) r0; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 32768; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 7; continue; }
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 6; continue; }
      case 4:
        x0l = b(d(x0l) + d(x0l));
        p = 12; continue;
      case 5:
        if (!c && !z) { p = 4; continue; }
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 4; continue; }
        p = 8; continue;
      case 6:
        x1l = 0; x1h = 0;
        x1l = b(d(x1l) + d(x0l));
        r2 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r1 = x1l & M;
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 9; continue; }
        x1l = 0; x1h = 0;
        r0 = 18416L;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x1l));
        x1l = x0l; x1h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        x0l >>>= 27; x0h >>>= 27;
        r1 = 18416L;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x1l <<= 12; x1h <<= 12;
        n = (x5l & M) | (x5l >>> 32) << 32; x6h = (x5h & M) | (x5h >>> 32) << 32; x6l = n;
        x1l >>>= 12; x1h >>>= 12;
        p = 2; continue;
      case 7:
        r2 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r1 = x1l & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = -2097152; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 5; continue; }
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 9; continue; }
      case 8:
        x1l = 0; x1h = 0;
        x0l = 0; x0h = 0;
        r0 = 32752L;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x1l));
        t8 = t8 & ~M | 3L;
        p = 10; continue;
      case 9:
        x1l = 0; x1h = 0;
        x0l = 0; x0h = 0;
        r0 = 49136L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) / d(x1l));
        t8 = t8 & ~M | 2L;
      case 10:
        t16 = x0l;
      case 11:
        x0l = t16; x0h = 0;
      case 12:
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double log10(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, t8 = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        t24 = x0l;
      case 1:
        x2l = 0; x2h = 0;
        r0 = 16368L;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        r1 = 1054736384L;
        x7l = r1 & M; x7h = 0;
        x3l = 0; x3h = 0;
        r2 = 30704L;
        x3l = x3l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x1l = x0l; x1h = 0;
        r2 = 32768L;
        x4l = r2 & M; x4h = 0;
        x5l = at(3408); x5h = at(3416);
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        r1 = 16352L;
        x0l >>>= 27; x0h >>>= 27;
        x2l = at(3424); x2h = 0;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x1l <<= 12; x1h <<= 12;
        n = (x5h & M) | (x5h >>> 32) << 32; x6h = (x5l & M) | (x5l >>> 32) << 32; x6l = n;
        x1l >>>= 12; x1h >>>= 12;
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 32736; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 3; continue; }
      case 2:
        x0l = x0l & ~M | Float.floatToRawIntBits(Float.intBitsToFloat((int) x0l) * Float.intBitsToFloat((int) x7l)) & M;
        x1l |= x3l; x1h |= x3h;
        r11 = 3440;
        x5l &= x1l; x5h &= x1h;
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        x1l = b(d(x1l) - d(x5l));
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
        x0l &= x6l; x0h &= x6h;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x1l = b(d(x1l) * d(x0l));
        x6l = at(5504); x6h = 0;
        x3l = at(5520); x3h = at(5528);
        x5l = b(d(x5l) - d(x2l));
        k = (int) r2 & 16711680; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 >>> 12; z = k == 0; s = k < 0; r2 = k & M;
        x0l = at((int) r11 + (int) r2 - 1504); x0h = at((int) r11 + (int) r2 - 1504 + 8);
        x4l = at(5536); x4h = at(5544);
        x1l = b(d(x1l) + d(x5l));
        x2l = at(5552); x2h = at(5560);
        x6l = b(d(x6l) * d(x7l));
        n = (x1l & M) | (x1l >>> 32) << 32; x5h = (x1l & M) | (x1l >>> 32) << 32; x5l = n;
        x7l = b(d(x7l) * d(at(5512)));
        x3l = b(d(x3l) * d(x1l));
        x0l = b(d(x0l) + d(x6l));
        x4l = b(d(x4l) * d(x5l)); x4h = b(d(x4h) * d(x5h));
        x6l = at(3432); x6h = 0;
        x5l = b(d(x5l) * d(x5l)); x5h = b(d(x5h) * d(x5h));
        x4l = b(d(x4l) + d(x2l)); x4h = b(d(x4h) + d(x2h));
        x3l = b(d(x3l) * d(x5l)); x3h = b(d(x3h) * d(x5h));
        n = (x0l & M) | (x0l >>> 32) << 32; x2h = (x0h & M) | (x0h >>> 32) << 32; x2l = n;
        x0l = b(d(x0l) + d(x1l));
        x4l = b(d(x4l) * d(x1l));
        x2l = b(d(x2l) - d(x0l));
        x6l = b(d(x6l) * d(x1l));
        x1l = b(d(x1l) + d(x2l));
        n = (x0h & M) | (x0h >>> 32) << 32; x2h = (x0h & M) | (x0h >>> 32) << 32; x2l = n;
        x5l = b(d(x5l) * d(x5l));
        x7l = b(d(x7l) + d(x2l));
        x1l = b(d(x1l) + d(x6l));
        x4l = b(d(x4l) + d(x3l)); x4h = b(d(x4h) + d(x3h));
        x1l = b(d(x1l) + d(x7l));
        x4l = b(d(x4l) * d(x5l)); x4h = b(d(x4h) * d(x5h));
        x1l = b(d(x1l) + d(x4l));
        n = (x4h & M) | (x4h >>> 32) << 32; x5h = (x4h & M) | (x4h >>> 32) << 32; x5l = n;
        x1l = b(d(x1l) + d(x5l));
        x0l = b(d(x0l) + d(x1l));
        p = 12; continue;
      case 3:
        x0l = t24; x0h = 0;
        x1l = t24; x1h = 0;
        i = (int) r0; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 32768; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 7; continue; }
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 6; continue; }
      case 4:
        x0l = b(d(x0l) + d(x0l));
        p = 12; continue;
      case 5:
        if (!c && !z) { p = 4; continue; }
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 4; continue; }
        p = 8; continue;
      case 6:
        x1l = 0; x1h = 0;
        x1l = b(d(x1l) + d(x0l));
        r2 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r1 = x1l & M;
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 9; continue; }
        x1l = 0; x1h = 0;
        r0 = 18416L;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x1l));
        x2l = 0; x2h = 0;
        r0 = 16368L;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x1l = x0l; x1h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        r1 = 18416L;
        x0l >>>= 27; x0h >>>= 27;
        x2l = at(3424); x2h = 0;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x1l <<= 12; x1h <<= 12;
        n = (x5h & M) | (x5h >>> 32) << 32; x6h = (x5l & M) | (x5l >>> 32) << 32; x6l = n;
        x1l >>>= 12; x1h >>>= 12;
        p = 2; continue;
      case 7:
        r2 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r1 = x1l & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = -2097152; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 5; continue; }
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 9; continue; }
      case 8:
        x1l = 0; x1h = 0;
        x0l = 0; x0h = 0;
        r0 = 32752L;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x1l));
        t8 = t8 & ~M | 9L;
        p = 10; continue;
      case 9:
        x1l = 0; x1h = 0;
        x0l = 0; x0h = 0;
        r0 = 49136L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) / d(x1l));
        t8 = t8 & ~M | 8L;
      case 10:
        t16 = x0l;
      case 11:
        x0l = t16; x0h = 0;
      case 12:
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double pow(double x, double y) {
    long r0 = 0, r1 = 0, r2 = 0, r8 = 0, r9 = 0, r10 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = b(y), x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t40 = 0, t32 = 0, t24 = 0, t16 = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        t32 = x0l;
        t24 = x1l;
      case 1:
        r0 = x0l >>> 48 & 0xffffL;
        x2l = 0; x2h = 0;
        r9 = 4607182418800017408L;
        x2l = r9; x2h = 0;
        r8 = 1069088768L;
        x7l = r8; x7h = 0;
        x1l = 0; x1h = 0;
        r10 = 8642407684923981824L;
        x1l = r10; x1h = 0;
        x3l = x0l; x3h = 0;
        r2 = 32752L;
        k = (int) r2 & (int) r0; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        r1 = (int) r2 & M;
        k = (int) r2 >> 31; z = k == 0; s = k < 0; r2 = k & M;
        i = (int) r1; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        k = (int) r1 ^ (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        x0l |= x2l; x0h |= x2h;
        x6l = at(5568); x6h = at(5576);
        x0l >>>= 27; x0h >>>= 27;
        x2l = at(5584); x2h = 0;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        i = (int) r1; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1; if (j == 0) z = true; else { z = false; r1 = 31 - Integer.numberOfLeadingZeros(j); }
        x0l = reciprocal(x0l); x0h = 0;
        x3l <<= 12; x3h <<= 12;
        r11 = 8192L;
        x4l = r11; x4h = 0;
        x3l >>>= 12; x3h >>>= 12;
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 32736; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 5; continue; }
        r8 = 0L;
      case 2:
        x0l = x0l & ~M | Float.floatToRawIntBits(Float.intBitsToFloat((int) x0l) * Float.intBitsToFloat((int) x7l)) & M;
        r2 = 4294967295L;
        i = (int) r1; j = 4; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 31; k = (int) r2 << j; if (j != 0) { z = k == 0; s = k < 0; } r2 = k & M;
        q = r2 << 32; z = q == 0; s = q < 0; r2 = q;
        x5l = r2; x5h = 0;
        x3l |= x1l; x3h |= x1h;
        i = (int) r0; j = 16351; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c || z) { p = 49; continue; }
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        x5l &= x3l; x5h &= x3h;
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
      case 3:
        x3l = b(d(x3l) - d(x5l));
        x0l &= x6l; x0h &= x6h;
        i = (int) r0; j = 1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r0 >> 4; z = k == 0; s = k < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
      case 4:
        x3l = b(d(x3l) * d(x0l));
        x1l = at(5600); x1h = at(5608);
        r11 = 5696;
        x5l = b(d(x5l) - d(x2l));
        x4l = at(5616); x4h = at(5624);
        r1 = (int) r0 & M;
        k = (int) r0 >> 31; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r1; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        k = (int) r0 ^ (int) r1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        j = (int) r0; if (j == 0) z = true; else { z = false; r0 = 31 - Integer.numberOfLeadingZeros(j); }
        x5h = x3l;
        x6l = at(5632); x6h = at(5640);
        x3l = b(d(x3l) + d(x5l));
        k = (int) r2 & 16760832; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 >>> 10; z = k == 0; s = k < 0; r2 = k & M;
        x5l = b(d(x5l) + d(at((int) r11 + (int) r2 - 3648))); x5h = b(d(x5h) + d(at((int) r11 + (int) r2 - 3648 + 8)));
        x0l = at(5648); x0h = at(5656);
        n = (x3l & M) | (x3l >>> 32) << 32; x2h = (x3l & M) | (x3l >>> 32) << 32; x2l = n;
        x3l = b(d(x3l) * d(x3l));
        x1l = b(d(x1l) * d(x2l)); x1h = b(d(x1h) * d(x2h));
        x4l = b(d(x4l) * d(x2l)); x4h = b(d(x4h) * d(x2h));
        x5l = b(d(x5l) + d(x7l));
        x2l = b(d(x2l) * d(x3l));
        x6l = b(d(x6l) + d(x1l)); x6h = b(d(x6h) + d(x1h));
        x3l = b(d(x3l) * d(x3l));
        x0l = b(d(x0l) + d(x4l)); x0h = b(d(x0h) + d(x4h));
        x1l = t24; x1h = 0;
        r1 = r1 & ~0xffffL | t24 >>> 48 & 0xffffL;
        n = (x5h & M) | (x5h >>> 32) << 32; x7h = (x5h & M) | (x5h >>> 32) << 32; x7l = n;
        x4l = at(14400); x4h = 0;
        x6l = b(d(x6l) * d(x2l)); x6h = b(d(x6h) * d(x2h));
        n = (x3l & M) | (x3l >>> 32) << 32; x3h = (x3l & M) | (x3l >>> 32) << 32; x3l = n;
        x0l = b(d(x0l) * d(x2l)); x0h = b(d(x0h) * d(x2h));
        k = (int) r0 << 4; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r0; j = 15872; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r0; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        x3l = b(d(x3l) * d(x6l)); x3h = b(d(x3h) * d(x6h));
        i = (int) r0; j = 624; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 8; continue; }
        x6l = 0; x6h = 0;
        r2 = 17080L;
        x6l = x6l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = x1l; x2h = 0;
        x4l &= x1l; x4h &= x1h;
        x1l = b(d(x1l) - d(x4l));
        x4l = b(d(x4l) * d(x5l));
        x0l = b(d(x0l) + d(x7l));
        x1l = b(d(x1l) * d(x5l));
        x7l = x6l; x7h = 0;
        x6l = b(d(x6l) + d(x4l));
        r11 = 14416;
        x3l = b(d(x3l) + d(x0l)); x3h = b(d(x3h) + d(x0h));
        r2 = x6l & M;
        x6l = b(d(x6l) - d(x7l));
        n = (x3h & M) | (x3h >>> 32) << 32; x0h = (x3h & M) | (x3h >>> 32) << 32; x0l = n;
        x4l = b(d(x4l) - d(x6l));
        x0l = b(d(x0l) + d(x3l));
        r1 = (int) r2 & M;
        k = (int) r2 & 255; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x5l = at((int) r11 + (int) r2 * 8); x5h = at((int) r11 + (int) r2 * 8 + 8);
        x4l = b(d(x4l) + d(x1l));
        x2l = b(d(x2l) * d(x0l));
        x7l = at(19024); x7h = at(19032);
        x3l = at(19040); x3h = at(19048);
        k = (int) r1 << 12; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 ^ (int) r8; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        k = (int) r1 & -1048576; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        x6l = r1; x6h = 0;
        x2l = b(d(x2l) + d(x4l));
        r9 = 4604418534313441775L;
        x1l = r9; x1h = 0;
        n = (x2l & M) | (x2l >>> 32) << 32; x0h = (x2l & M) | (x2l >>> 32) << 32; x0l = n;
        n = (x2l & M) | (x2l >>> 32) << 32; x4h = (x2l & M) | (x2l >>> 32) << 32; x4l = n;
        x1l = b(d(x1l) * d(x2l));
        n = (x6l >>> 32) | (x6l & M) << 32; x6h = (x6l >>> 32) | (x6l & M) << 32; x6l = n;
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x7l = b(d(x7l) * d(x4l)); x7h = b(d(x7h) * d(x4h));
        x5l = add(x5l, x6l); x5h = add(x5h, x6h);
        x1l = b(d(x1l) * d(x5l));
        n = (x5h & M) | (x5h >>> 32) << 32; x6h = (x5h & M) | (x5h >>> 32) << 32; x6l = n;
        x0l = b(d(x0l) * d(x0l));
        x3l = b(d(x3l) + d(x7l)); x3h = b(d(x3h) + d(x7h));
        x1l = b(d(x1l) + d(x6l));
        x0l = b(d(x0l) * d(x3l)); x0h = b(d(x0h) * d(x3h));
        n = (x0h & M) | (x0h >>> 32) << 32; x3h = (x0h & M) | (x0h >>> 32) << 32; x3l = n;
        x0l = b(d(x0l) * d(x5l));
        x3l = b(d(x3l) * d(x5l));
        x0l = b(d(x0l) + d(x1l));
        x0l = b(d(x0l) + d(x3l));
        x0l = b(d(x0l) + d(x5l));
        p = 58; continue;
      case 5:
        i = (int) r0; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        r2 = 32752L;
        k = (int) r2 & (int) r0; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 9; continue; }
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 26; continue; }
      case 6:
        x0l = t32; x0h = 0;
        x3l = t32; x3h = 0;
        r2 = x3l & M;
        x3l >>>= 32; x3h >>>= 32;
        r1 = x3l & M;
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 35; continue; }
        x3l = 0; x3h = 0;
        r0 = 18416L;
        x3l = x3l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x3l));
        x2l = 0; x2h = 0;
        r0 = 16368L;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x3l = x0l; x3h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        r1 = 18416L;
        x0l >>>= 27; x0h >>>= 27;
        x2l = at(5584); x2h = 0;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x3l <<= 12; x3h <<= 12;
        x6l = at(5568); x6h = at(5576);
        x3l >>>= 12; x3h >>>= 12;
        x0l = x0l & ~M | Float.floatToRawIntBits(Float.intBitsToFloat((int) x0l) * Float.intBitsToFloat((int) x7l)) & M;
        r2 = 4294966272L;
        x5l = r2 & M; x5h = 0;
        x3l |= x1l; x3h |= x1h;
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        x5l <<= 32; x5h <<= 32;
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
        x5l &= x3l; x5h &= x3h;
        r8 = 0L;
        x0l &= x6l; x0h &= x6h;
        x3l = b(d(x3l) - d(x5l));
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 18416; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r0 >> 4; z = k == 0; s = k < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        p = 4; continue;
      case 7:
        x0l = t32; x0h = 0;
        x3l = t32; x3h = 0;
        r2 = x3l & M;
        x3l >>>= 32; x3h >>>= 32;
        r1 = x3l & M;
        k = (int) r2 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 35; continue; }
        x3l = 0; x3h = 0;
        r0 = 18416L;
        x3l = x3l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x3l));
        x2l = 0; x2h = 0;
        r0 = 16368L;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x3l = x0l; x3h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        x0l |= x2l; x0h |= x2h;
        r1 = 18416L;
        x0l >>>= 27; x0h >>>= 27;
        x2l = at(5584); x2h = 0;
        x0l = x0l >>> 2 & 0x3fffffff3fffffffL; x0h = x0h >>> 2 & 0x3fffffff3fffffffL;
        x0l = reciprocal(x0l); x0h = 0;
        x3l <<= 12; x3h <<= 12;
        x6l = at(5568); x6h = at(5576);
        x3l >>>= 12; x3h >>>= 12;
        x0l = x0l & ~M | Float.floatToRawIntBits(Float.intBitsToFloat((int) x0l) * Float.intBitsToFloat((int) x7l)) & M;
        r2 = 4294966272L;
        x5l = r2 & M; x5h = 0;
        x3l |= x1l; x3h |= x1h;
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        x5l <<= 32; x5h <<= 32;
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
        x5l &= x3l; x5h &= x3h;
        r8 = 2147483648L;
        x0l &= x6l; x0h &= x6h;
        x3l = b(d(x3l) - d(x5l));
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 18416; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r0 >> 4; z = k == 0; s = k < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        p = 4; continue;
      case 8:
        i = (int) r0; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s != o) { p = 32; continue; }
        i = (int) r0; j = 752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 41; continue; }
        x0l = b(d(x0l) + d(x7l));
        x2l = at(19104); x2h = 0;
        x3l = b(d(x3l) + d(x0l)); x3h = b(d(x3h) + d(x0h));
        x6l = 0; x6h = 0;
        r0 = 17080L;
        x6l = x6l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        n = (x3h & M) | (x3h >>> 32) << 32; x0h = (x3h & M) | (x3h >>> 32) << 32; x0l = n;
        x0l = b(d(x0l) + d(x3l));
        x3l = x5l; x3h = 0;
        x5l = b(d(x5l) + d(x0l));
        x4l = x2l; x4h = 0;
        x3l = b(d(x3l) - d(x5l));
        x7l = x5l; x7h = 0;
        x5l &= x2l; x5h &= x2h;
        x2l = x1l; x2h = 0;
        x4l &= x1l; x4h &= x1h;
        x7l = b(d(x7l) - d(x5l));
        x0l = b(d(x0l) + d(x3l));
        x1l = b(d(x1l) - d(x4l));
        x4l = b(d(x4l) * d(x5l));
        x0l = b(d(x0l) + d(x7l));
        x2l = b(d(x2l) * d(x0l));
        x7l = x6l; x7h = 0;
        x1l = b(d(x1l) * d(x5l));
        x6l = b(d(x6l) + d(x4l));
        r0 = x6l & M;
        x6l = b(d(x6l) - d(x7l));
        r11 = 14416;
        x2l = b(d(x2l) + d(x1l));
        x7l = at(19024); x7h = at(19032);
        x3l = at(19040); x3h = at(19048);
        x4l = b(d(x4l) - d(x6l));
        r2 = x6l >>> 48 & 0xffffL;
        r1 = (int) r0 & M;
        k = (int) r0 & 255; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        x5l = at((int) r11 + (int) r0 * 8); x5h = at((int) r11 + (int) r0 * 8 + 8);
        x2l = b(d(x2l) + d(x4l));
        k = (int) r1 >> 8; z = k == 0; s = k < 0; r1 = k & M;
        r0 = (int) r1 & M;
        k = (int) r1 >> 1; z = k == 0; s = k < 0; r1 = k & M;
        i = (int) r0; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r1 << 20; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 ^ (int) r8; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        x6l = r1 & M; x6h = 0;
        x1l = at(19056); x1h = 0;
        k = (int) r2 & 32767; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 16529; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 41; continue; }
        n = (x2l & M) | (x2l >>> 32) << 32; x0h = (x2l & M) | (x2l >>> 32) << 32; x0l = n;
        n = (x2l & M) | (x2l >>> 32) << 32; x4h = (x2l & M) | (x2l >>> 32) << 32; x4l = n;
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x7l = b(d(x7l) * d(x4l)); x7h = b(d(x7h) * d(x4h));
        n = (x6l >>> 32) | (x6l & M) << 32; x6h = (x6l >>> 32) | (x6l & M) << 32; x6l = n;
        x1l = b(d(x1l) * d(x2l));
        x0l = b(d(x0l) * d(x0l));
        x5l = add(x5l, x6l); x5h = add(x5h, x6h);
        x3l = b(d(x3l) + d(x7l)); x3h = b(d(x3h) + d(x7h));
        x1l = b(d(x1l) * d(x5l));
        n = (x5h & M) | (x5h >>> 32) << 32; x6h = (x5h & M) | (x5h >>> 32) << 32; x6l = n;
        x0l = b(d(x0l) * d(x3l)); x0h = b(d(x0h) * d(x3h));
        x1l = b(d(x1l) + d(x6l));
        n = (x0h & M) | (x0h >>> 32) << 32; x3h = (x0h & M) | (x0h >>> 32) << 32; x3l = n;
        x0l = b(d(x0l) * d(x5l));
        x3l = b(d(x3l) * d(x5l));
        k = (int) r0 << 4; z = k == 0; s = k < 0; r0 = k & M;
        x4l = 0; x4h = 0;
        i = (int) r0; j = 16368; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        x4l = x4l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) + d(x1l));
        x0l = b(d(x0l) + d(x3l));
        x1l = x0l; x1h = 0;
        x0l = b(d(x0l) + d(x5l));
        x0l = b(d(x0l) * d(x4l));
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 46; continue; }
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 43; continue; }
        p = 58; continue;
      case 9:
        x1l = t24; x1h = 0;
        x0l = t32; x0h = 0;
        x2l = x0l; x2h = 0;
        r0 = x2l & M;
        x2l >>>= 20; x2h >>>= 20;
        r2 = x2l & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 12; continue; }
        r0 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r2 = x1l & M;
        r1 = (int) r2 & M;
        i = (int) r2; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 10; continue; }
        x0l = b(d(x0l) + d(x0l));
        p = 58; continue;
      case 10:
        x0l = 0; x0h = 0;
        r0 = 16368L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        t40 = t40 & ~M | 29L;
        p = 56; continue;
      case 11:
        x0l = t24; x0h = 0;
        x0l = b(d(x0l) + d(x0l)); x0h = b(d(x0h) + d(x0h));
        p = 58; continue;
      case 12:
        r0 = x1l & M;
        x2l = x1l; x2h = 0;
        x1l >>>= 32; x1h >>>= 32;
        r2 = x1l & M;
        r1 = (int) r2 & M;
        i = (int) r2; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 30; continue; }
        r0 = x2l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 13; continue; }
        r0 = x2l & M;
        x2l >>>= 20; x2h >>>= 20;
        r2 = x2l & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 11; continue; }
      case 13:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 15; continue; }
        k = (int) r1 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 31; continue; }
        p = 58; continue;
      case 14:
        x1l = t24; x1h = 0;
        r0 = x1l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 18; continue; }
        k = (int) r0 & 2; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 16; continue; }
        p = 18; continue;
      case 15:
        k = (int) r1 >>> 20; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 & 2047; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 1075; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 18; continue; }
        if (z) { p = 19; continue; }
        i = (int) r1; j = 1074; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 14; continue; }
        i = (int) r1; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 18; continue; }
        x1l = t24; x1h = 0;
        r0 = 17208L;
        x3l = 0; x3h = 0;
        x3l = x3l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x4l = x3l; x4h = 0;
        x3l = b(d(x3l) + d(x1l));
        x4l = b(d(x4l) - d(x3l));
        x1l = b(d(x1l) + d(x4l));
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 18; continue; }
        r0 = x3l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 18; continue; }
      case 16:
        x1l = t24; x1h = 0;
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 17; continue; }
        p = 58; continue;
      case 17:
        x0l = 0; x0h = 0;
        r0 = 32768L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        p = 58; continue;
      case 18:
        x1l = t24; x1h = 0;
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 31; continue; }
        x0l = 0; x0h = 0;
        r0 = 32752L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        p = 58; continue;
      case 19:
        x1l = t24; x1h = 0;
        r0 = x1l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 18; continue; }
        p = 16; continue;
      case 20:
        r0 = x1l & M;
        x1l >>>= 20; x1h >>>= 20;
        r2 = x1l & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 21; continue; }
        x0l = t24; x0h = 0;
        x0l = b(d(x0l) + d(x0l));
        p = 58; continue;
      case 21:
        x0l = t32; x0h = 0;
        r0 = x0l >>> 48 & 0xffffL;
        i = (int) r0; j = 49136; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 22; continue; }
        r1 = x0l & M;
        x0l >>>= 20; x0h >>>= 20;
        r2 = x0l & M;
        k = (int) r1 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        if (!z) { p = 22; continue; }
        x0l = 0; x0h = 0;
        r0 = 16368L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        p = 58; continue;
      case 22:
        x1l = t24; x1h = 0;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        r2 = x1l >>> 48 & 0xffffL;
        x0l = 0; x0h = 0;
        k = (int) r0 ^ (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 23; continue; }
        p = 58; continue;
      case 23:
        r1 = 32752L;
        x0l = x0l & ~(0xffffL << 48) | (r1 & 0xffffL) << 48;
        p = 58; continue;
      case 24:
        r0 = x1l & M;
        i = (int) r2; j = 17184; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 25; continue; }
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 28; continue; }
        k = (int) r0 & 2; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 29; continue; }
        p = 27; continue;
      case 25:
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 29; continue; }
        p = 27; continue;
      case 26:
        x2l = t32; x2h = 0;
        r0 = x2l & M;
        x2l >>>= 31; x2h >>>= 31;
        r1 = x2l & M;
        k = (int) r0 | (int) r1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 35; continue; }
        x1l = t24; x1h = 0;
        r2 = x1l >>> 48 & 0xffffL;
        r0 = x1l & M;
        x2l = x1l; x2h = 0;
        x2l >>>= 32; x2h >>>= 32;
        r1 = x2l & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        k = (int) r1 | (int) r0; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        if (z) { p = 33; continue; }
        k = (int) r2 & 32752; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 20; continue; }
        i = (int) r2; j = 17200; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 29; continue; }
        i = (int) r2; j = 17184; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 24; continue; }
        i = (int) r2; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 28; continue; }
        r0 = 17208L;
        x2l = 0; x2h = 0;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x4l = x2l; x4h = 0;
        x2l = b(d(x2l) + d(x1l));
        x4l = b(d(x4l) - d(x2l));
        x1l = b(d(x1l) + d(x4l));
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32767; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 28; continue; }
        r0 = x2l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 29; continue; }
      case 27:
        x1l = 0; x1h = 0;
        r2 = 30704L;
        x1l = x1l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = at(5584); x2h = 0;
        x4l = t32; x4h = 0;
        r0 = x4l >>> 48 & 0xffffL;
        r2 = 8192L;
        x4l = r2 & M; x4h = 0;
        k = (int) r0 & 32767; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        if (s != o) { p = 7; continue; }
        r2 = (int) r0 & M;
        k = (int) r2 & 32752; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        r1 = (int) r2 & M;
        k = (int) r2 >> 31; z = k == 0; s = k < 0; r2 = k & M;
        i = (int) r1; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        k = (int) r1 ^ (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1; if (j == 0) z = true; else { z = false; r1 = 31 - Integer.numberOfLeadingZeros(j); }
        r8 = 2147483648L;
        p = 2; continue;
      case 28:
        x1l = 0; x1h = 0;
        r0 = 32752L;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = 0; x0h = 0;
        x0l = b(d(x0l) * d(x1l));
        t40 = t40 & ~M | 28L;
        p = 56; continue;
      case 29:
        x1l = 0; x1h = 0;
        r2 = 30704L;
        x1l = x1l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = at(5584); x2h = 0;
        x4l = t32; x4h = 0;
        r0 = x4l >>> 48 & 0xffffL;
        r2 = 8192L;
        x4l = r2 & M; x4h = 0;
        k = (int) r0 & 32767; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        if (s != o) { p = 6; continue; }
        r2 = (int) r0 & M;
        k = (int) r2 & 32752; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        r1 = (int) r2 & M;
        k = (int) r2 >> 31; z = k == 0; s = k < 0; r2 = k & M;
        i = (int) r1; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        k = (int) r1 ^ (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1; if (j == 0) z = true; else { z = false; r1 = 31 - Integer.numberOfLeadingZeros(j); }
        r8 = 0L;
        p = 2; continue;
      case 30:
        x0l = 0; x0h = 0;
        r0 = 16368L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        p = 58; continue;
      case 31:
        x0l = 0; x0h = 0;
        p = 58; continue;
      case 32:
        i = (int) r0; j = 384; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s != o) { p = 33; continue; }
        x5l = b(d(x5l) * d(x1l));
        x0l = b(d(x0l) + d(x7l));
        k = (int) r8 >>> 31; z = k == 0; s = k < 0; r8 = k & M;
        x3l = b(d(x3l) + d(x0l)); x3h = b(d(x3h) + d(x0h));
        n = (x3h & M) | (x3h >>> 32) << 32; x0h = (x3h & M) | (x3h >>> 32) << 32; x0l = n;
        x3l = b(d(x3l) + d(x0l));
        r11 = 19120;
        x4l = at((int) r11 + (int) r8 * 8); x4h = 0;
        x1l = b(d(x1l) * d(x3l));
        x0l = 0; x0h = 0;
        r0 = 16368L;
        k = (int) r8 << 15; z = k == 0; s = k < 0; r8 = k & M;
        k = (int) r0 | (int) r8; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x5l = b(d(x5l) + d(x1l));
        x5l = b(d(x5l) * d(x4l));
        x0l = b(d(x0l) + d(x5l));
        p = 58; continue;
      case 33:
        x0l = 0; x0h = 0;
        r0 = 16368L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        p = 58; continue;
      case 34:
        x0l = 0; x0h = 0;
        r0 = 16368L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        t40 = t40 & ~M | 26L;
        p = 56; continue;
      case 35:
        x1l = t24; x1h = 0;
        x2l = x1l; x2h = 0;
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 36; continue; }
        r0 = x2l & M;
        x2l >>>= 20; x2h >>>= 20;
        r2 = x2l & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 11; continue; }
      case 36:
        r0 = x1l & M;
        x1l >>>= 32; x1h >>>= 32;
        r2 = x1l & M;
        r1 = (int) r2 & M;
        i = (int) r2; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r0 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 34; continue; }
        k = (int) r2 >>> 21; z = k == 0; s = k < 0; r2 = k & M;
        i = (int) r2; j = 1075; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 39; continue; }
        if (z) { p = 38; continue; }
        i = (int) r2; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 39; continue; }
        x1l = t24; x1h = 0;
        r0 = 17208L;
        x3l = 0; x3h = 0;
        x3l = x3l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x4l = x3l; x4h = 0;
        x3l = b(d(x3l) + d(x1l));
        x4l = b(d(x4l) - d(x3l));
        x1l = b(d(x1l) + d(x4l));
        r0 = x1l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (!z) { p = 39; continue; }
        r0 = x3l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 39; continue; }
      case 37:
        x0l = t32; x0h = 0;
        k = (int) r1 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 40; continue; }
        p = 58; continue;
      case 38:
        x1l = t24; x1h = 0;
        r0 = x1l & M;
        k = (int) r0 & 1; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 37; continue; }
      case 39:
        k = (int) r1 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 31; continue; }
        x0l = 0; x0h = 0;
      case 40:
        r0 = 16368L;
        x1l = 0; x1h = 0;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x1l = b(d(x1l) / d(x0l));
        x0l = x1l; x0h = 0;
        t40 = t40 & ~M | 27L;
        p = 56; continue;
      case 41:
        x2l = t32; x2h = 0;
        x6l = t24; x6h = 0;
        r0 = x2l >>> 48 & 0xffffL;
        r2 = x6l >>> 48 & 0xffffL;
        r1 = 32752L;
        k = (int) r1 & (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 51; continue; }
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r2 ^ (int) r0; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 & 32768; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 44; continue; }
      case 42:
        r0 = 32736L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        k = (int) r8 >>> 16; z = k == 0; s = k < 0; r8 = k & M;
        k = (int) r0 | (int) r8; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        x1l = x1l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x1l));
      case 43:
        t40 = t40 & ~M | 24L;
        p = 56; continue;
      case 44:
        r0 = 16L;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x0l));
        k = (int) r8 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 45; continue; }
        r9 = -9223372036854775808L;
        x2l = r9; x2h = 0;
        x0l ^= x2l; x0h ^= x2h;
      case 45:
        t40 = t40 & ~M | 25L;
        p = 56; continue;
      case 46:
        r1 = x5l >>> 48 & 0xffffL;
        r2 = x4l >>> 48 & 0xffffL;
        r0 = 4294967295L;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        k = (int) r2 & 32752; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r1 = 4294967265L;
        k = (int) r2 >> 4; z = k == 0; s = k < 0; r2 = k & M;
        i = (int) r1; j = (int) r2; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        if (z || s != o) { p = 47; continue; }
        i = (int) r1; j = 20; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 48; continue; }
        j = (int) r1 & 31; k = (int) r0 << j; if (j != 0) { z = k == 0; s = k < 0; } r0 = k & M;
      case 47:
        x0l = r0 & M; x0h = 0;
        x0l <<= 32; x0h <<= 32;
        x0l &= x5l; x0h &= x5h;
        x5l = b(d(x5l) - d(x0l));
        x5l = b(d(x5l) + d(x1l));
        x0l = b(d(x0l) * d(x4l));
        x5l = b(d(x5l) * d(x4l));
        x0l = b(d(x0l) + d(x5l));
      case 48:
        p = 45; continue;
      case 49:
        r1 = r1 & ~0xffffL | t24 >>> 48 & 0xffffL;
        r2 = 2147483648L;
        x1l = r2; x1h = 0;
        x7l = 0; x7h = 0;
        x0l = add(x0l, x4l); x0h = add(x0h, x4h);
        r2 = x0l & M;
        x0l <<= 29; x0h <<= 29;
        x1l += x3l; x1h += x3h;
        x5l &= x1l; x5h &= x1h;
        k = (int) r1 & 32752; z = k == 0; s = (k & 0x8000) != 0; c = false; o = false; r1 = r1 & ~0xffffL | k;
        i = (int) r1 & 0xffff; j = 16560; k = (short) (i - j); z = k == 0; s = k < 0; c = i < j; o = (short) i - (short) j != k;
        if (c) { p = 3; continue; }
        x0l &= x6l; x0h &= x6h;
        x3l = b(d(x3l) - d(x5l));
        i = (int) r0; j = 16351; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        k = (int) r0 >>> 4; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r0; j = 1022; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        x7l = b((double) (int) r0);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        r11 = 5696;
        x4l = at(19072); x4h = 0;
        x3l = b(d(x3l) * d(x0l));
        x6l = at(19072); x6h = 0;
        x5l = b(d(x5l) - d(x2l));
        x1l = at(19080); x1h = 0;
        n = (x3l & M) | (x3l >>> 32) << 32; x2h = (x3l & M) | (x3l >>> 32) << 32; x2l = n;
        x5h = x3l;
        x3l = b(d(x3l) + d(x5l));
        x0l = at(19080); x0h = 0;
        k = (int) r2 & 16760832; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 >>> 10; z = k == 0; s = k < 0; r2 = k & M;
        x7l = b(d(x7l) + d(at((int) r11 + (int) r2 - 3648))); x7h = b(d(x7h) + d(at((int) r11 + (int) r2 - 3648 + 8)));
        x4l = b(d(x4l) * d(x5l));
        x0l = b(d(x0l) * d(x5l));
        x6l = b(d(x6l) * d(x2l));
        x1l = b(d(x1l) * d(x2l));
        x2l = x5l; x2h = 0;
        x4l = b(d(x4l) * d(x5l));
        x5l = b(d(x5l) + d(x0l));
        x0l = x7l; x0h = 0;
        x2l = b(d(x2l) + d(x3l));
        x7l = b(d(x7l) + d(x5l));
        x6l = b(d(x6l) * d(x2l));
        x0l = b(d(x0l) - d(x7l));
        x2l = x7l; x2h = 0;
        x7l = b(d(x7l) + d(x4l));
        x0l = b(d(x0l) + d(x5l));
        x2l = b(d(x2l) - d(x7l));
        x4l = b(d(x4l) + d(x2l));
        n = (x5h & M) | (x5h >>> 32) << 32; x2h = (x5h & M) | (x5h >>> 32) << 32; x2l = n;
        x5l = x7l; x5h = 0;
        x7l = b(d(x7l) + d(x2l));
        x4l = b(d(x4l) + d(x0l));
        x0l = at(5600); x0h = at(5608);
        x5l = b(d(x5l) - d(x7l));
        x6l = b(d(x6l) + d(x4l));
        x4l = x7l; x4h = 0;
        x5l = b(d(x5l) + d(x2l));
        x7l = b(d(x7l) + d(x1l));
        x2l = at(5664); x2h = at(5672);
        x4l = b(d(x4l) - d(x7l));
        x6l = b(d(x6l) + d(x5l));
        x4l = b(d(x4l) + d(x1l));
        n = (x7h & M) | (x7h >>> 32) << 32; x5h = (x7h & M) | (x7h >>> 32) << 32; x5l = n;
        x1l = x7l; x1h = x7h;
        x7l = b(d(x7l) + d(x5l));
        x1l = b(d(x1l) - d(x7l));
        x1l = b(d(x1l) + d(x5l));
        x5l = at(5680); x5h = at(5688);
        n = (x3l & M) | (x3l >>> 32) << 32; x3h = (x3l & M) | (x3l >>> 32) << 32; x3l = n;
        x6l = b(d(x6l) + d(x4l));
        x6l = b(d(x6l) + d(x1l));
        x1l = at(5632); x1h = at(5640);
        x0l = b(d(x0l) * d(x3l)); x0h = b(d(x0h) * d(x3h));
        x2l = b(d(x2l) * d(x3l)); x2h = b(d(x2h) * d(x3h));
        n = (x3l & M) | (x3l >>> 32) << 32; x4h = (x3l & M) | (x3l >>> 32) << 32; x4l = n;
        x3l = b(d(x3l) * d(x3l)); x3h = b(d(x3h) * d(x3h));
        x0l = b(d(x0l) + d(x1l)); x0h = b(d(x0h) + d(x1h));
        x5l = b(d(x5l) + d(x2l)); x5h = b(d(x5h) + d(x2h));
        x4l = b(d(x4l) * d(x3l));
        x2l = at(19088); x2h = 0;
        x3l = b(d(x3l) * d(x3l)); x3h = b(d(x3h) * d(x3h));
        x1l = t24; x1h = 0;
        r1 = r1 & ~0xffffL | t24 >>> 48 & 0xffffL;
        x0l = b(d(x0l) * d(x4l)); x0h = b(d(x0h) * d(x4h));
        r0 = x7l >>> 48 & 0xffffL;
        x5l = b(d(x5l) * d(x4l)); x5h = b(d(x5h) * d(x4h));
        x0l = b(d(x0l) * d(x3l)); x0h = b(d(x0h) * d(x3h));
        x4l = at(14408); x4h = 0;
        x2l &= x7l; x2h &= x7h;
        x5l = b(d(x5l) + d(x6l));
        x7l = b(d(x7l) - d(x2l));
        x5l = b(d(x5l) + d(x0l)); x5h = b(d(x5h) + d(x0h));
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 51; continue; }
        i = (int) r1; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = 16576; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c) { p = 53; continue; }
        n = (x5h & M) | (x5h >>> 32) << 32; x0h = (x5h & M) | (x5h >>> 32) << 32; x0l = n;
        x4l &= x1l; x4h &= x1h;
        x3l = x1l; x3h = 0;
        x5l = b(d(x5l) + d(x0l));
        x1l = b(d(x1l) - d(x4l));
        x6l = 0; x6h = 0;
        r2 = 17080L;
        x6l = x6l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x7l = b(d(x7l) + d(x5l));
        x4l = b(d(x4l) * d(x2l));
        x1l = b(d(x1l) * d(x2l));
        x5l = x6l; x5h = 0;
        x3l = b(d(x3l) * d(x7l));
        x6l = b(d(x6l) + d(x4l));
        x1l = b(d(x1l) + d(x3l));
        x7l = at(19024); x7h = at(19032);
        r2 = x6l & M;
        x6l = b(d(x6l) - d(x5l));
        r11 = 14416;
        x3l = at(19040); x3h = at(19048);
        x2l = at(19056); x2h = 0;
        x4l = b(d(x4l) - d(x6l));
        r1 = (int) r2 & M;
        k = (int) r2 & 255; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = (int) r2; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x5l = at((int) r11 + (int) r2 * 8); x5h = at((int) r11 + (int) r2 * 8 + 8);
        x4l = b(d(x4l) + d(x1l));
        r2 = x6l >>> 48 & 0xffffL;
        k = (int) r1 >>> 8; z = k == 0; s = k < 0; r1 = k & M;
        r0 = (int) r1 & M;
        k = (int) r1 >>> 1; z = k == 0; s = k < 0; r1 = k & M;
        i = (int) r0; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r1 << 20; z = k == 0; s = k < 0; r1 = k & M;
        x6l = r1 & M; x6h = 0;
        n = (x4l & M) | (x4l >>> 32) << 32; x0h = (x4l & M) | (x4l >>> 32) << 32; x0l = n;
        n = (x4l & M) | (x4l >>> 32) << 32; x1h = (x4l & M) | (x4l >>> 32) << 32; x1l = n;
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x7l = b(d(x7l) * d(x1l)); x7h = b(d(x7h) * d(x1h));
        n = (x6l >>> 32) | (x6l & M) << 32; x6h = (x6l >>> 32) | (x6l & M) << 32; x6l = n;
        x2l = b(d(x2l) * d(x4l));
        k = (int) r2 & 32767; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 16529; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 41; continue; }
        x0l = b(d(x0l) * d(x0l));
        x5l = add(x5l, x6l); x5h = add(x5h, x6h);
        x3l = b(d(x3l) + d(x7l)); x3h = b(d(x3h) + d(x7h));
        x2l = b(d(x2l) * d(x5l));
        n = (x5h & M) | (x5h >>> 32) << 32; x6h = (x5h & M) | (x5h >>> 32) << 32; x6l = n;
        x0l = b(d(x0l) * d(x3l)); x0h = b(d(x0h) * d(x3h));
        x2l = b(d(x2l) + d(x6l));
        n = (x0h & M) | (x0h >>> 32) << 32; x3h = (x0h & M) | (x0h >>> 32) << 32; x3l = n;
        i = (int) r0; j = 1023; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r0 = k & M;
        k = (int) r0 << 20; z = k == 0; s = k < 0; r0 = k & M;
        k = (int) r0 | (int) r8; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        x4l = r0 & M; x4h = 0;
        x0l = b(d(x0l) * d(x5l));
        x3l = b(d(x3l) * d(x5l));
        x0l = b(d(x0l) + d(x2l));
        x4l <<= 32; x4h <<= 32;
        x0l = b(d(x0l) + d(x3l));
        x1l = x0l; x1h = 0;
        x0l = b(d(x0l) + d(x5l));
        x0l = b(d(x0l) * d(x4l));
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 46; continue; }
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 43; continue; }
      case 50:
        p = 58; continue;
      case 51:
        x0l = t32; x0h = 0;
        x2l = 0; x2h = 0;
        r0 = 49136L;
        x2l = x2l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x2l = b(d(x2l) + d(x0l));
        r0 = x2l >>> 48 & 0xffffL;
        i = (int) r0; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!z) { p = 52; continue; }
        p = 58; continue;
      case 52:
        x1l = t24; x1h = 0;
        r2 = x1l & M;
        x3l = x1l; x3h = 0;
        x3l >>>= 20; x3h >>>= 20;
        r1 = x3l & M;
        k = (int) r1 | (int) r2; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        if (z) { p = 54; continue; }
        x1l = b(d(x1l) + d(x1l));
        x0l = x1l; x0h = 0;
        p = 58; continue;
      case 53:
        r0 = x1l >>> 48 & 0xffffL;
        r1 = x2l >>> 48 & 0xffffL;
        k = (int) r0 ^ (int) r1; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 42; continue; }
        p = 44; continue;
      case 54:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        r2 = x1l >>> 48 & 0xffffL;
        x0l = 0; x0h = 0;
        i = (int) r0; j = 16368; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        k = (int) r0 ^ (int) r2; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 & 32768; z = k == 0; s = k < 0; c = false; o = false;
        if (z) { p = 55; continue; }
        p = 58; continue;
      case 55:
        r2 = 32752L;
        x0l = x0l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        p = 58; continue;
      case 56:
        t16 = x0l;
      case 57:
        x0l = t16; x0h = 0;
      case 58:
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double sin(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r3 = 0, r6 = 0, r7 = 0, r8 = 0, r9 = 0, r10 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, kept = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        kept = r3;
        t16 = x0l;
      case 1:
        r0 = (int) (t16 >>> 32) & M;
        x1l = at(21472); x1h = 0;
        x2l = at(21488); x2h = 0;
        k = (int) r0 & 2147418112; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 808452096; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 281346048; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 2; continue; }
        x1l = b(d(x1l) * d(x0l));
        x5l = at(19136); x5h = at(19144);
        x4l = at(21504); x4h = 0;
        x4l &= x0l; x4h &= x0h;
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        r2 = int32(d(x1l)) & M;
        x1l = b((double) (int) r2);
        x6l = at(19152); x6h = at(19160);
        r8 = 4591738658414919680L;
        x3l = r8; x3h = 0;
        x5l = at(19168); x5h = at(19176);
        n = (x0l & M) | (x0l >>> 32) << 32; x4h = (x0l & M) | (x0l >>> 32) << 32; x4l = n;
        x3l = b(d(x3l) * d(x1l));
        x1h = x1l; x1l = x1h;
        k = (int) r2 & 63; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 << 5; z = k == 0; s = k < 0; r2 = k & M;
        r0 = 19184;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x6l = b(d(x6l) * d(x1l)); x6h = b(d(x6h) * d(x1h));
        x1l = b(d(x1l) * d(at(21520)));
        x4l = b(d(x4l) - d(x3l));
        x7l = at((int) r0 + 8); x7h = 0;
        x0l = b(d(x0l) - d(x3l));
        x3h = x4l; x3l = x3h;
        x4l = b(d(x4l) - d(x6l));
        n = (x0l & M) | (x0l >>> 32) << 32; x0h = (x0l & M) | (x0l >>> 32) << 32; x0l = n;
        x2l = at((int) r0); x2h = at((int) r0 + 8);
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) - d(x6l)); x0h = b(d(x0h) - d(x6h));
        x7l = b(d(x7l) * d(x4l));
        x3l = b(d(x3l) - d(x4l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x3l = b(d(x3l) - d(x6l));
        x6l = at(21232); x6h = at(21240);
        x1l = b(d(x1l) - d(x3l));
        x3l = at((int) r0 + 24); x3h = 0;
        x2l = b(d(x2l) + d(x3l));
        x7l = b(d(x7l) - d(x2l));
        x2l = b(d(x2l) * d(x4l));
        x6l = b(d(x6l) * d(x0l)); x6h = b(d(x6h) * d(x0h));
        x3l = b(d(x3l) * d(x4l));
        x2l = b(d(x2l) * d(x0l)); x2h = b(d(x2h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x5l = b(d(x5l) + d(at(21248))); x5h = b(d(x5h) + d(at(21256)));
        x4l = b(d(x4l) * d(at((int) r0)));
        x6l = b(d(x6l) + d(at(21264))); x6h = b(d(x6h) + d(at(21272)));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = x3l; x0h = 0;
        x3l = b(d(x3l) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) * d(x7l)); x1h = b(d(x1h) * d(x7h));
        x7l = x4l; x7h = 0;
        x4l = b(d(x4l) + d(x3l));
        x6l = b(d(x6l) + d(x5l)); x6h = b(d(x6h) + d(x5h));
        x5l = at((int) r0 + 8); x5h = 0;
        x5l = b(d(x5l) - d(x3l));
        x3l = b(d(x3l) - d(x4l));
        x1l = b(d(x1l) + d(at((int) r0 + 16)));
        x6l = b(d(x6l) * d(x2l)); x6h = b(d(x6h) * d(x2h));
        x5l = b(d(x5l) + d(x0l));
        x3l = b(d(x3l) + d(x7l));
        x1l = b(d(x1l) + d(x5l));
        x1l = b(d(x1l) + d(x3l));
        x1l = b(d(x1l) + d(x6l));
        x6l = x6h; x6h = x6h;
        x0l = x4l; x0h = 0;
        x1l = b(d(x1l) + d(x6l));
        x0l = b(d(x0l) + d(x1l));
        p = 15; continue;
      case 2:
        if (!z && s == o) { p = 4; continue; }
        k = (int) r0 >>> 20; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r0 & 0xffff; j = 3325; k = (short) (i - j); z = k == 0; s = k < 0; c = i < j; o = (short) i - (short) j != k;
        if (!z) { p = 3; continue; }
        x0l = b(d(x0l) * d(at(21536)));
        p = 15; continue;
      case 3:
        x3l = at(21552); x3h = 0;
        x3l = b(d(x3l) * d(x0l));
        x3l = b(d(x3l) - d(x0l));
        x3l = b(d(x3l) * d(at(21568)));
        p = 15; continue;
      case 4:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 14; continue; }
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16224; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        k = (int) r1 >>> 7; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 & 65532; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        r11 = 21280;
        m = r1; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r1 = q;
        r0 = x0l;
        r10 = word((int) r1 + 20) & M;
        r8 = word((int) r1 + 24) & M;
        r2 = (int) r0 & M;
        q = r0 >>> 21; z = q == 0; s = q < 0; r0 = q;
        k = (int) r0 | -2147483648; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 >>> 11; z = k == 0; s = k < 0; r0 = k & M;
        r9 = (int) r10 & M;
        r10 *= r2;
        r9 *= r0;
        r8 *= r0;
        r6 = word((int) r1 + 16) & M;
        r7 = word((int) r1 + 12) & M;
        r11 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r9; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r11; n = r8; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r8 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r9; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r10 = (int) r6 & M;
        r6 *= r2;
        r10 *= r0;
        r11 = (int) r7 & M;
        r7 *= r2;
        r3 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r9; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r3 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r10; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        m = r10; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        q = r8 | r3; z = q == 0; s = q < 0; c = false; o = false; r8 = q;
        r11 *= r0;
        r9 = word((int) r1 + 8) & M;
        r6 = word((int) r1 + 4) & M;
        r3 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r10; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        r3 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r11; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r7 = r9;
        r9 *= r2;
        r7 *= r0;
        r10 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r10 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r7; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r9 = r6;
        r6 *= r2;
        r9 *= r0;
        q = r10 << 32; z = q == 0; s = q < 0; r10 = q;
        q = r10 | r3; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        r0 = word((int) r1) & M;
        r11 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r11 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r9; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r9; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 *= r0;
        r3 = x0l >>> 48 & 0xffffL;
        r7 = 21280;
        m = r1; n = r7; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = 19; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        r6 = 32768L;
        k = (int) r6 & (int) r3; z = k == 0; s = k < 0; c = false; o = false; r6 = k & M;
        k = (int) r3 >>> 4; z = k == 0; s = k < 0; r3 = k & M;
        k = (int) r3 & 2047; z = k == 0; s = k < 0; c = false; o = false; r3 = k & M;
        i = (int) r3; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r3 = k & M;
        i = (int) r1; j = (int) r3; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        m = r9; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 = (int) r1 & M;
        i = (int) r2; j = 32; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        i = (int) r1; j = 1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s != o) { p = 11; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 29; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 31; k = (int) r9 << j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r7 = (int) r9 & M;
        k = (int) r9 & 536870911; z = k == 0; s = k < 0; c = false; o = false; r9 = k & M;
        k = (int) r9 & 268435456; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 12; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
      case 5:
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (z) { p = 9; continue; }
      case 6:
        if (r9 == 0) z = true; else { z = false; r11 = 63 - Long.numberOfLeadingZeros(r9); }
        r1 = 29L;
        i = (int) r1; j = (int) r11; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        if (z || s != o) { p = 10; continue; }
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r0 = r10;
        j = (int) r1 & 63; q = r10 << j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        j = (int) r1 & 63; q = r8 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r8 = q;
        q = r9 | r0; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r10 | r8; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
      case 7:
        x0l = b((double) r9);
        q = r10 >>> 1; z = q == 0; s = q < 0; r10 = q;
        x3l = b((double) r10);
        x4l = 0; x4h = 0;
        k = (int) r2 << 4; z = k == 0; s = k < 0; r2 = k & M;
        k = -(int) r2; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r2 = k & M;
        i = (int) r2; j = 16368; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 | (int) r6; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 ^ (int) r3; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x4l = x4l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = at(21456); x2h = 0;
        x6l = at(21464); x6h = 0;
        x5l = 0; x5h = 0;
        i = (int) r2; j = 1008; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        x5l = x5l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x4l));
        k = (int) r6 << 16; z = k == 0; s = k < 0; r6 = k & M;
        k = (int) r6 >> 31; z = k == 0; s = k < 0; r6 = k & M;
        x3l = b(d(x3l) * d(x5l));
        x1l = x0l; x1h = 0;
        x0l = b(d(x0l) * d(x2l));
        k = (int) r7 >>> 29; z = k == 0; s = k < 0; r7 = k & M;
        x1l = b(d(x1l) + d(x3l));
        x3l = b(d(x3l) * d(x2l));
        i = (int) r7; j = (int) r6; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        k = (int) r7 ^ (int) r6; z = k == 0; s = k < 0; c = false; o = false; r7 = k & M;
        x6l = b(d(x6l) * d(x1l));
        r0 = (int) r7 & M;
        x6l = b(d(x6l) + d(x3l));
        x2l = x0l; x2h = 0;
        x0l = b(d(x0l) + d(x6l));
        x2l = b(d(x2l) - d(x0l));
        x6l = b(d(x6l) + d(x2l));
      case 8:
        x1l = at(21472); x1h = 0;
        x1l = b(d(x1l) * d(x0l));
        x5l = at(19136); x5h = 0;
        x4l = at(21504); x4h = 0;
        x4l &= x0l; x4h &= x0h;
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        r2 = int32(d(x1l)) & M;
        x1l = b((double) (int) r2);
        x3l = at(21584); x3h = 0;
        x2l = at(19152); x2h = at(19160);
        x3l = b(d(x3l) * d(x1l));
        x1h = x1l;
        k = (int) r0 << 3; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r2; j = 1865216; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x4l = x0l; x4h = 0;
        i = (int) r2; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 & 63; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x5l = at(19168); x5h = at(19176);
        r0 = 19184;
        k = (int) r2 << 5; z = k == 0; s = k < 0; r2 = k & M;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x2l = b(d(x2l) * d(x1l)); x2h = b(d(x2h) * d(x1h));
        x0l = b(d(x0l) - d(x3l));
        x1l = b(d(x1l) * d(at(21520)));
        x4l = b(d(x4l) - d(x3l));
        x7l = at((int) r0 + 8); x7h = 0;
        x0h = x0l;
        x3l = x4l; x3h = 0;
        x4l = b(d(x4l) - d(x2l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) - d(x2l)); x0h = b(d(x0h) - d(x2h));
        x7l = b(d(x7l) * d(x4l));
        x3l = b(d(x3l) - d(x4l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x3l = b(d(x3l) - d(x2l));
        x2l = at((int) r0); x2h = at((int) r0 + 8);
        x1l = b(d(x1l) - d(x3l));
        x3l = at((int) r0 + 24); x3h = 0;
        x2l = b(d(x2l) + d(x3l));
        x7l = b(d(x7l) - d(x2l));
        x1l = b(d(x1l) - d(x6l));
        x6l = at(21232); x6h = at(21240);
        x2l = b(d(x2l) * d(x4l));
        x6l = b(d(x6l) * d(x0l)); x6h = b(d(x6h) * d(x0h));
        x3l = b(d(x3l) * d(x4l));
        x2l = b(d(x2l) * d(x0l)); x2h = b(d(x2h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x5l = b(d(x5l) + d(at(21248))); x5h = b(d(x5h) + d(at(21256)));
        x4l = b(d(x4l) * d(at((int) r0)));
        x6l = b(d(x6l) + d(at(21264))); x6h = b(d(x6h) + d(at(21272)));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = x3l; x0h = 0;
        x3l = b(d(x3l) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) * d(x7l)); x1h = b(d(x1h) * d(x7h));
        x7l = x4l; x7h = 0;
        x4l = b(d(x4l) + d(x3l));
        x6l = b(d(x6l) + d(x5l)); x6h = b(d(x6h) + d(x5h));
        x5l = at((int) r0 + 8); x5h = 0;
        x5l = b(d(x5l) - d(x3l));
        x3l = b(d(x3l) - d(x4l));
        x1l = b(d(x1l) + d(at((int) r0 + 16)));
        x6l = b(d(x6l) * d(x2l)); x6h = b(d(x6h) * d(x2h));
        x5l = b(d(x5l) + d(x0l));
        x3l = b(d(x3l) + d(x7l));
        x1l = b(d(x1l) + d(x5l));
        x1l = b(d(x1l) + d(x3l));
        x1l = b(d(x1l) + d(x6l));
        x6l = x6h; x6h = x6h;
        x0l = x4l; x0h = 0;
        x1l = b(d(x1l) + d(x6l));
        x0l = b(d(x0l) + d(x1l));
        p = 15; continue;
      case 9:
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        r8 = 0L;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 6; continue; }
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 6; continue; }
        x0l = 0; x0h = 0;
        x6l = 0; x6h = 0;
        p = 8; continue;
      case 10:
        if (z) { p = 7; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        j = (int) r1 & 63; q = r10 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        r0 = r9;
        j = (int) r1 & 63; q = r9 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        i = (int) r2; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 << j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        q = r10 | r0; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        p = 7; continue;
      case 11:
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r7 = r9;
        k = (int) r9 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 13; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r7 >>> 3; z = q == 0; s = q < 0; r7 = q;
        p = 5; continue;
      case 12:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 536870912L;
        j = (int) r1 & 31; k = (int) r3 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r3 = k & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        i = (int) r7; j = 536870912; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        p = 5; continue;
      case 13:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 4294967296L;
        j = (int) r1 & 63; q = r3 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r3 = q;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        q = r7 >>> 3; z = q == 0; s = q < 0; r7 = q;
        i = (int) r7; j = 536870912; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        p = 5; continue;
      case 14:
        x0l = t16; x0h = 0;
        x0l = b(d(x0l) * d(at(21600)));
        t24 = x0l;
      case 15:
        r3 = kept;
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double cos(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r3 = 0, r6 = 0, r7 = 0, r8 = 0, r9 = 0, r10 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, kept = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        kept = r3;
        t16 = x0l;
      case 1:
        r0 = (int) (t16 >>> 32) & M;
        x1l = at(23952); x1h = 0;
        k = (int) r0 & 2147418112; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 808452096; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 281346048; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 2; continue; }
        x1l = b(d(x1l) * d(x0l));
        x5l = at(21616); x5h = at(21624);
        x4l = at(23968); x4h = 0;
        x4l &= x0l; x4h &= x0h;
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        r2 = int32(d(x1l)) & M;
        x1l = b((double) (int) r2);
        x2l = at(21632); x2h = at(21640);
        x3l = at(23984); x3h = 0;
        x3l = b(d(x3l) * d(x1l));
        x1h = x1l;
        m = r2; n = 1865232L; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r2 = q;
        x4l = x0l; x4h = 0;
        q = r2 & 63L; z = q == 0; s = q < 0; c = false; o = false; r2 = q;
        x5l = at(21648); x5h = at(21656);
        r0 = 21664;
        q = r2 << 5; z = q == 0; s = q < 0; r2 = q;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x2l = b(d(x2l) * d(x1l)); x2h = b(d(x2h) * d(x1h));
        x0l = b(d(x0l) - d(x3l));
        x1l = b(d(x1l) * d(at(24000)));
        x4l = b(d(x4l) - d(x3l));
        x7l = at((int) r0 + 8); x7h = 0;
        x0h = x0l;
        x3l = x4l; x3h = 0;
        x4l = b(d(x4l) - d(x2l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) - d(x2l)); x0h = b(d(x0h) - d(x2h));
        x6l = at(23712); x6h = at(23720);
        x7l = b(d(x7l) * d(x4l));
        x3l = b(d(x3l) - d(x4l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x3l = b(d(x3l) - d(x2l));
        x2l = at((int) r0); x2h = at((int) r0 + 8);
        x1l = b(d(x1l) - d(x3l));
        x3l = at((int) r0 + 24); x3h = 0;
        x2l = b(d(x2l) + d(x3l));
        x7l = b(d(x7l) - d(x2l));
        x2l = b(d(x2l) * d(x4l));
        x6l = b(d(x6l) * d(x0l)); x6h = b(d(x6h) * d(x0h));
        x3l = b(d(x3l) * d(x4l));
        x2l = b(d(x2l) * d(x0l)); x2h = b(d(x2h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x5l = b(d(x5l) + d(at(23728))); x5h = b(d(x5h) + d(at(23736)));
        x4l = b(d(x4l) * d(at((int) r0)));
        x6l = b(d(x6l) + d(at(23744))); x6h = b(d(x6h) + d(at(23752)));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = x3l; x0h = 0;
        x3l = b(d(x3l) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) * d(x7l)); x1h = b(d(x1h) * d(x7h));
        x7l = x4l; x7h = 0;
        x4l = b(d(x4l) + d(x3l));
        x6l = b(d(x6l) + d(x5l)); x6h = b(d(x6h) + d(x5h));
        x5l = at((int) r0 + 8); x5h = 0;
        x5l = b(d(x5l) - d(x3l));
        x3l = b(d(x3l) - d(x4l));
        x1l = b(d(x1l) + d(at((int) r0 + 16)));
        x6l = b(d(x6l) * d(x2l)); x6h = b(d(x6h) * d(x2h));
        x0l = b(d(x0l) + d(x5l));
        x3l = b(d(x3l) + d(x7l));
        x0l = b(d(x0l) + d(x1l));
        x0l = b(d(x0l) + d(x3l));
        x0l = b(d(x0l) + d(x6l));
        x6l = x6h; x6h = x6h;
        x0l = b(d(x0l) + d(x6l));
        x0l = b(d(x0l) + d(x4l));
        p = 14; continue;
      case 2:
        if (!z && s == o) { p = 3; continue; }
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32767; z = k == 0; s = (k & 0x8000) != 0; c = false; o = false; r0 = r0 & ~0xffffL | k;
        x0l = x0l & ~(0xffffL << 48) | (r0 & 0xffffL) << 48;
        x1l = at(24016); x1h = 0;
        x1l = b(d(x1l) - d(x0l));
        x0l = x1l; x0h = 0;
        p = 14; continue;
      case 3:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 13; continue; }
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16224; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        k = (int) r1 >>> 7; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 & 65532; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        r11 = 23760;
        m = r1; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r1 = q;
        r0 = x0l;
        r10 = word((int) r1 + 20) & M;
        r8 = word((int) r1 + 24) & M;
        r2 = (int) r0 & M;
        q = r0 >>> 21; z = q == 0; s = q < 0; r0 = q;
        k = (int) r0 | -2147483648; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 >>> 11; z = k == 0; s = k < 0; r0 = k & M;
        r9 = (int) r10 & M;
        r10 *= r2;
        r9 *= r0;
        r8 *= r0;
        r6 = word((int) r1 + 16) & M;
        r7 = word((int) r1 + 12) & M;
        r11 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r9; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r11; n = r8; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r8 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r9; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r10 = (int) r6 & M;
        r6 *= r2;
        r10 *= r0;
        r11 = (int) r7 & M;
        r7 *= r2;
        r3 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r9; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r3 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r10; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        m = r10; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        q = r8 | r3; z = q == 0; s = q < 0; c = false; o = false; r8 = q;
        r11 *= r0;
        r9 = word((int) r1 + 8) & M;
        r6 = word((int) r1 + 4) & M;
        r3 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r10; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        r3 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r11; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r7 = r9;
        r9 *= r2;
        r7 *= r0;
        r10 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r10 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r7; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r9 = r6;
        r6 *= r2;
        r9 *= r0;
        q = r10 << 32; z = q == 0; s = q < 0; r10 = q;
        q = r10 | r3; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        r0 = word((int) r1) & M;
        r11 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r11 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r9; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r9; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 *= r0;
        r3 = x0l >>> 48 & 0xffffL;
        r7 = 23760;
        m = r1; n = r7; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = 19; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        r6 = 32768L;
        k = (int) r6 & (int) r3; z = k == 0; s = k < 0; c = false; o = false; r6 = k & M;
        k = (int) r3 >>> 4; z = k == 0; s = k < 0; r3 = k & M;
        k = (int) r3 & 2047; z = k == 0; s = k < 0; c = false; o = false; r3 = k & M;
        i = (int) r3; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r3 = k & M;
        i = (int) r1; j = (int) r3; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        m = r9; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 = (int) r1 & M;
        i = (int) r2; j = 32; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        i = (int) r1; j = 1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s != o) { p = 10; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 29; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 31; k = (int) r9 << j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r7 = (int) r9 & M;
        k = (int) r9 & 536870911; z = k == 0; s = k < 0; c = false; o = false; r9 = k & M;
        k = (int) r9 & 268435456; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 11; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
      case 4:
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (z) { p = 8; continue; }
      case 5:
        if (r9 == 0) z = true; else { z = false; r11 = 63 - Long.numberOfLeadingZeros(r9); }
        r1 = 29L;
        i = (int) r1; j = (int) r11; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        if (z || s != o) { p = 9; continue; }
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r0 = r10;
        j = (int) r1 & 63; q = r10 << j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        j = (int) r1 & 63; q = r8 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r8 = q;
        q = r9 | r0; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r10 | r8; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
      case 6:
        x0l = b((double) r9);
        q = r10 >>> 1; z = q == 0; s = q < 0; r10 = q;
        x3l = b((double) r10);
        x4l = 0; x4h = 0;
        k = (int) r2 << 4; z = k == 0; s = k < 0; r2 = k & M;
        k = -(int) r2; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r2 = k & M;
        i = (int) r2; j = 16368; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 | (int) r6; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 ^ (int) r3; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x4l = x4l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = at(23936); x2h = 0;
        x6l = at(23944); x6h = 0;
        x5l = 0; x5h = 0;
        i = (int) r2; j = 1008; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        x5l = x5l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x4l));
        k = (int) r6 << 16; z = k == 0; s = k < 0; r6 = k & M;
        k = (int) r6 >> 31; z = k == 0; s = k < 0; r6 = k & M;
        x3l = b(d(x3l) * d(x5l));
        x1l = x0l; x1h = 0;
        x0l = b(d(x0l) * d(x2l));
        k = (int) r7 >>> 29; z = k == 0; s = k < 0; r7 = k & M;
        x1l = b(d(x1l) + d(x3l));
        x3l = b(d(x3l) * d(x2l));
        i = (int) r7; j = (int) r6; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        k = (int) r7 ^ (int) r6; z = k == 0; s = k < 0; c = false; o = false; r7 = k & M;
        x6l = b(d(x6l) * d(x1l));
        r0 = (int) r7 & M;
        x6l = b(d(x6l) + d(x3l));
        x2l = x0l; x2h = 0;
        x0l = b(d(x0l) + d(x6l));
        x2l = b(d(x2l) - d(x0l));
        x6l = b(d(x6l) + d(x2l));
      case 7:
        x1l = at(23952); x1h = 0;
        x1l = b(d(x1l) * d(x0l));
        x5l = at(21616); x5h = 0;
        x4l = at(23968); x4h = 0;
        x4l &= x0l; x4h &= x0h;
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        r2 = whole(d(x1l));
        x1l = b((double) r2);
        x3l = at(23984); x3h = 0;
        x2l = at(21632); x2h = at(21640);
        x3l = b(d(x3l) * d(x1l));
        x1h = x1l;
        k = (int) r0 << 3; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r2; j = 1865232; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x4l = x0l; x4h = 0;
        i = (int) r2; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 & 63; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x5l = at(21648); x5h = at(21656);
        r0 = 21664;
        k = (int) r2 << 5; z = k == 0; s = k < 0; r2 = k & M;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x2l = b(d(x2l) * d(x1l)); x2h = b(d(x2h) * d(x1h));
        x0l = b(d(x0l) - d(x3l));
        x1l = b(d(x1l) * d(at(24000)));
        x4l = b(d(x4l) - d(x3l));
        x7l = at((int) r0 + 8); x7h = 0;
        x0h = x0l;
        x3l = x4l; x3h = 0;
        x4l = b(d(x4l) - d(x2l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) - d(x2l)); x0h = b(d(x0h) - d(x2h));
        x7l = b(d(x7l) * d(x4l));
        x3l = b(d(x3l) - d(x4l));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x3l = b(d(x3l) - d(x2l));
        x2l = at((int) r0); x2h = at((int) r0 + 8);
        x1l = b(d(x1l) - d(x3l));
        x3l = at((int) r0 + 24); x3h = 0;
        x2l = b(d(x2l) + d(x3l));
        x7l = b(d(x7l) - d(x2l));
        x1l = b(d(x1l) - d(x6l));
        x6l = at(23712); x6h = at(23720);
        x2l = b(d(x2l) * d(x4l));
        x6l = b(d(x6l) * d(x0l)); x6h = b(d(x6h) * d(x0h));
        x3l = b(d(x3l) * d(x4l));
        x2l = b(d(x2l) * d(x0l)); x2h = b(d(x2h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x5l = b(d(x5l) + d(at(23728))); x5h = b(d(x5h) + d(at(23736)));
        x4l = b(d(x4l) * d(at((int) r0)));
        x6l = b(d(x6l) + d(at(23744))); x6h = b(d(x6h) + d(at(23752)));
        x5l = b(d(x5l) * d(x0l)); x5h = b(d(x5h) * d(x0h));
        x0l = x3l; x0h = 0;
        x3l = b(d(x3l) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) * d(x7l)); x1h = b(d(x1h) * d(x7h));
        x7l = x4l; x7h = 0;
        x4l = b(d(x4l) + d(x3l));
        x6l = b(d(x6l) + d(x5l)); x6h = b(d(x6h) + d(x5h));
        x5l = at((int) r0 + 8); x5h = 0;
        x5l = b(d(x5l) - d(x3l));
        x3l = b(d(x3l) - d(x4l));
        x1l = b(d(x1l) + d(at((int) r0 + 16)));
        x6l = b(d(x6l) * d(x2l)); x6h = b(d(x6h) * d(x2h));
        x5l = b(d(x5l) + d(x0l));
        x3l = b(d(x3l) + d(x7l));
        x1l = b(d(x1l) + d(x5l));
        x1l = b(d(x1l) + d(x3l));
        x1l = b(d(x1l) + d(x6l));
        x6l = x6h; x6h = x6h;
        x0l = x4l; x0h = 0;
        x1l = b(d(x1l) + d(x6l));
        x0l = b(d(x0l) + d(x1l));
        p = 14; continue;
      case 8:
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        r8 = 0L;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 5; continue; }
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 5; continue; }
        x0l = 0; x0h = 0;
        x6l = 0; x6h = 0;
        p = 7; continue;
      case 9:
        if (z) { p = 6; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        j = (int) r1 & 63; q = r10 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        r0 = r9;
        j = (int) r1 & 63; q = r9 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        i = (int) r2; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 << j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        q = r10 | r0; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        p = 6; continue;
      case 10:
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r7 = r9;
        k = (int) r9 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 12; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r7 >>> 3; z = q == 0; s = q < 0; r7 = q;
        p = 4; continue;
      case 11:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 536870912L;
        j = (int) r1 & 31; k = (int) r3 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r3 = k & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        i = (int) r7; j = 536870912; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        p = 4; continue;
      case 12:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 4294967296L;
        j = (int) r1 & 63; q = r3 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r3 = q;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        q = r7 >>> 3; z = q == 0; s = q < 0; r7 = q;
        i = (int) r7; j = 536870912; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        p = 4; continue;
      case 13:
        x0l = t16; x0h = 0;
        x0l = b(d(x0l) * d(at(24032)));
        t24 = x0l;
      case 14:
        r3 = kept;
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  static double tan(double x) {
    long r0 = 0, r1 = 0, r2 = 0, r3 = 0, r6 = 0, r7 = 0, r8 = 0, r9 = 0, r10 = 0, r11 = 0, x0l = b(x), x0h = 0, x1l = 0, x1h = 0, x2l = 0, x2h = 0, x3l = 0, x3h = 0, x4l = 0, x4h = 0, x5l = 0, x5h = 0, x6l = 0, x6h = 0, x7l = 0, x7h = 0, t24 = 0, t16 = 0, kept = 0, m, n, q;
    int i, j, k, p = 0;
    boolean z = false, s = false, c = false, o = false;
    while (true) switch (p) {
      case 0:
        kept = r3;
        t16 = x0l;
      case 1:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32767; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 16314; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r0 = k & M;
        i = (int) r0; j = 270; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (!c && !z) { p = 2; continue; }
        x5l = at(24048); x5h = at(24056);
        x6l = at(24064); x6h = at(24072);
        x0h = x0l;
        x4l = at(24080); x4h = at(24088);
        x4l &= x0l; x4h &= x0h;
        x1l = at(24096); x1h = at(24104);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        x7l = x1l; x7h = x1h;
        x7l = x7h; x7h = x7h;
        r2 = int32(d(x7l)) & M;
        x1l = int32(d(x1l)) & M | (long) int32(d(x1h)) << 32; x1h = 0;
        n = x1l; x1l = b((double) (int) n); x1h = b((double) (int) (n >>> 32));
        x1l = b(d(x1l) * d(x6l)); x1h = b(d(x1h) * d(x6h));
        x3l = at(24112); x3h = at(24120);
        x5l = at(30080); x5h = 0;
        m = r2; n = 469248L; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r2 = q;
        x4l = at(24128); x4h = at(24136);
        x3l = b(d(x3l) * d(x1l)); x3h = b(d(x3h) * d(x1h));
        q = r2 & 31L; z = q == 0; s = q < 0; c = false; o = false; r2 = q;
        x5l = b(d(x5l) * d(x1l));
        r1 = r2;
        x4l = b(d(x4l) * d(x1l)); x4h = b(d(x4h) * d(x1h));
        q = r1 << 1; z = q == 0; s = q < 0; r1 = q;
        x0l = b(d(x0l) - d(x3l)); x0h = b(d(x0h) - d(x3h));
        x1l = b(d(x1l) * d(at(24144))); x1h = b(d(x1h) * d(at(24152)));
        m = r2; n = r1; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r2 = q;
        q = r1 << 2; z = q == 0; s = q < 0; r1 = q;
        m = r2; n = r1; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r2 = q;
        x5l = b(d(x5l) + d(x0l));
        x2l = x0l; x2h = x0h;
        x0l = b(d(x0l) - d(x4l)); x0h = b(d(x0h) - d(x4h));
        x6l = at(30096); x6h = 0;
        q = r2 << 4; z = q == 0; s = q < 0; r2 = q;
        r0 = 24160;
        x5l &= at(29792); x5h &= at(29800);
        x3l = x0l; x3h = x0h;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x2l = b(d(x2l) - d(x0l)); x2h = b(d(x2h) - d(x0h));
        x0l = x0h; x0h = x0h;
        x6l = b(d(x6l) / d(x5l));
        x2l = b(d(x2l) - d(x4l)); x2h = b(d(x2h) - d(x4h));
        x7l = at((int) r0 + 16); x7h = at((int) r0 + 16 + 8);
        x3l = b(d(x3l) - d(x5l));
        x7l = b(d(x7l) * d(x0l)); x7h = b(d(x7h) * d(x0h));
        x2l = b(d(x2l) - d(x1l)); x2h = b(d(x2h) - d(x1h));
        x1l = at((int) r0 + 48); x1h = at((int) r0 + 48 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x4l = at((int) r0 + 96); x4h = at((int) r0 + 96 + 8);
        x4l = b(d(x4l) * d(x0l)); x4h = b(d(x4h) * d(x0h));
        x2l = b(d(x2l) + d(x3l));
        x3l = x0l; x3h = x0h;
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x7l = b(d(x7l) + d(at((int) r0))); x7h = b(d(x7h) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) + d(at((int) r0 + 32))); x1h = b(d(x1h) + d(at((int) r0 + 32 + 8)));
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x4l = b(d(x4l) + d(at((int) r0 + 80))); x4h = b(d(x4h) + d(at((int) r0 + 80 + 8)));
        x7l = b(d(x7l) + d(x1l)); x7h = b(d(x7h) + d(x1h));
        x1l = at((int) r0 + 112); x1h = at((int) r0 + 112 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x4l = b(d(x4l) + d(x1l)); x4h = b(d(x4h) + d(x1h));
        x1l = at((int) r0 + 64); x1h = at((int) r0 + 64 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x7l = b(d(x7l) + d(x1l)); x7h = b(d(x7h) + d(x1h));
        x1l = x3l; x1h = x3h;
        x3l = b(d(x3l) * d(x0l)); x3h = b(d(x3h) * d(x0h));
        x0l = b(d(x0l) * d(x0l));
        x1l = b(d(x1l) * d(at((int) r0 + 144))); x1h = b(d(x1h) * d(at((int) r0 + 144 + 8)));
        x4l = b(d(x4l) * d(x3l)); x4h = b(d(x4h) * d(x3h));
        x3l = x1l; x3h = 0;
        x7l = b(d(x7l) + d(x4l)); x7h = b(d(x7h) + d(x4h));
        x4l = x1l; x4h = 0;
        x0l = b(d(x0l) * d(x7l));
        x7l = x7h; x7h = x7h;
        x0l = b(d(x0l) + d(x7l));
        x1l = x1h; x1h = x1h;
        x3l = b(d(x3l) + d(x1l));
        x4l = b(d(x4l) - d(x3l));
        x1l = b(d(x1l) + d(x4l));
        x4l = x2l; x4h = 0;
        x7l = at((int) r0 + 144); x7h = 0;
        x2l = x2h; x2h = x2h;
        x7l = b(d(x7l) + d(at((int) r0 + 152)));
        x7l = b(d(x7l) * d(x2l));
        x7l = b(d(x7l) + d(at((int) r0 + 136)));
        x7l = b(d(x7l) + d(x1l));
        x0l = b(d(x0l) + d(x7l));
        x7l = at(30096); x7h = 0;
        x4l = b(d(x4l) * d(x6l));
        x2l = at((int) r0 + 168); x2h = 0;
        x2l &= x6l; x2h &= x6h;
        x5l = b(d(x5l) * d(x2l));
        x6l = b(d(x6l) * d(at((int) r0 + 160)));
        x7l = b(d(x7l) - d(x5l));
        x2l = b(d(x2l) - d(at((int) r0 + 128)));
        x7l = b(d(x7l) - d(x4l));
        x7l = b(d(x7l) * d(x6l));
        x4l = x3l; x4h = 0;
        x3l = b(d(x3l) - d(x2l));
        x2l = b(d(x2l) + d(x3l));
        x4l = b(d(x4l) - d(x2l));
        x0l = b(d(x0l) + d(x4l));
        x0l = b(d(x0l) - d(x7l));
        x0l = b(d(x0l) + d(x3l));
        p = 15; continue;
      case 2:
        if (!z && s == o) { p = 5; continue; }
        r0 = x0l >>> 48 & 0xffffL;
        r2 = (int) r0 & M;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        if (z) { p = 4; continue; }
        k = (int) r2 & 32767; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        i = (int) r2; j = 15904; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (c) { p = 3; continue; }
        x2l = x0l; x2h = 0;
        x3l = x0l; x3h = 0;
        x1l = at(29808); x1h = 0;
        x2l = b(d(x2l) * d(x0l));
        x3l = b(d(x3l) * d(x2l));
        x1l = b(d(x1l) * d(x2l));
        x1l = b(d(x1l) + d(at(29824)));
        x1l = b(d(x1l) * d(x2l));
        x1l = b(d(x1l) + d(at(29840)));
        x1l = b(d(x1l) * d(x2l));
        x1l = b(d(x1l) + d(at(29856)));
        x1l = b(d(x1l) * d(x2l));
        x1l = b(d(x1l) + d(at(29872)));
        x1l = b(d(x1l) * d(x3l));
        x0l = b(d(x0l) + d(x1l));
        p = 15; continue;
      case 3:
        x3l = at(30112); x3h = 0;
        x3l = b(d(x3l) * d(x0l));
        x0l = b(d(x0l) + d(x3l));
        x0l = b(d(x0l) * d(at(30128)));
        p = 15; continue;
      case 4:
        x1l = x0l; x1h = 0;
        x1l = b(d(x1l) * d(x1l));
        p = 15; continue;
      case 5:
        r0 = x0l >>> 48 & 0xffffL;
        k = (int) r0 & 32752; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        i = (int) r0; j = 32752; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (z) { p = 14; continue; }
        r1 = x0l >>> 48 & 0xffffL;
        k = (int) r1 & 32752; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        i = (int) r1; j = 16224; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        k = (int) r1 >>> 7; z = k == 0; s = k < 0; r1 = k & M;
        k = (int) r1 & 65532; z = k == 0; s = k < 0; c = false; o = false; r1 = k & M;
        r11 = 29888;
        m = r1; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r1 = q;
        r0 = x0l;
        r10 = word((int) r1 + 20) & M;
        r8 = word((int) r1 + 24) & M;
        r2 = (int) r0 & M;
        q = r0 >>> 21; z = q == 0; s = q < 0; r0 = q;
        k = (int) r0 | -2147483648; z = k == 0; s = k < 0; c = false; o = false; r0 = k & M;
        k = (int) r0 >>> 11; z = k == 0; s = k < 0; r0 = k & M;
        r9 = (int) r10 & M;
        r10 *= r2;
        r9 *= r0;
        r8 *= r0;
        r6 = word((int) r1 + 16) & M;
        r7 = word((int) r1 + 12) & M;
        r11 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r9; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r11; n = r8; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r8 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r9; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r10 = (int) r6 & M;
        r6 *= r2;
        r10 *= r0;
        r11 = (int) r7 & M;
        r7 *= r2;
        r3 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r9; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r3 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r10; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        m = r10; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        q = r8 | r3; z = q == 0; s = q < 0; c = false; o = false; r8 = q;
        r11 *= r0;
        r9 = word((int) r1 + 8) & M;
        r6 = word((int) r1 + 4) & M;
        r3 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r10; n = r3; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r10 = q;
        r3 = (int) r10 & M;
        q = r10 >>> 32; z = q == 0; s = q < 0; r10 = q;
        m = r11; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r7 = r9;
        r9 *= r2;
        r7 *= r0;
        r10 = (int) r9 & M;
        q = r9 >>> 32; z = q == 0; s = q < 0; r9 = q;
        m = r11; n = r10; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r11 = q;
        r10 = (int) r11 & M;
        q = r11 >>> 32; z = q == 0; s = q < 0; r11 = q;
        m = r7; n = r9; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r9 = r6;
        r6 *= r2;
        r9 *= r0;
        q = r10 << 32; z = q == 0; s = q < 0; r10 = q;
        q = r10 | r3; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        r0 = word((int) r1) & M;
        r11 = (int) r6 & M;
        q = r6 >>> 32; z = q == 0; s = q < 0; r6 = q;
        m = r7; n = r11; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r7 = q;
        r11 = (int) r7 & M;
        q = r7 >>> 32; z = q == 0; s = q < 0; r7 = q;
        m = r9; n = r6; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        m = r9; n = r7; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 *= r0;
        r3 = x0l >>> 48 & 0xffffL;
        r7 = 29888;
        m = r1; n = r7; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        i = (int) r1; j = 19; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        r6 = 32768L;
        k = (int) r6 & (int) r3; z = k == 0; s = k < 0; c = false; o = false; r6 = k & M;
        k = (int) r3 >>> 4; z = k == 0; s = k < 0; r3 = k & M;
        k = (int) r3 & 2047; z = k == 0; s = k < 0; c = false; o = false; r3 = k & M;
        i = (int) r3; j = 1023; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r3 = k & M;
        i = (int) r1; j = (int) r3; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        m = r9; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r9 = q;
        r2 = (int) r1 & M;
        i = (int) r2; j = 32; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        i = (int) r1; j = 0; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;
        if (s != o) { p = 11; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 29; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 31; k = (int) r9 << j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r7 = (int) r9 & M;
        k = (int) r9 & 1073741823; z = k == 0; s = k < 0; c = false; o = false; r9 = k & M;
        k = (int) r9 & 536870912; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 12; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
      case 6:
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (z) { p = 9; continue; }
      case 7:
        if (r9 == 0) z = true; else { z = false; r11 = 63 - Long.numberOfLeadingZeros(r9); }
        r1 = 29L;
        i = (int) r1; j = (int) r11; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r1 = k & M;
        if (z || s != o) { p = 10; continue; }
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r0 = r10;
        j = (int) r1 & 63; q = r10 << j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        j = (int) r1 & 63; q = r8 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r8 = q;
        q = r9 | r0; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r10 | r8; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
      case 8:
        x0l = b((double) r9);
        q = r10 >>> 1; z = q == 0; s = q < 0; r10 = q;
        x3l = b((double) r10);
        x4l = 0; x4h = 0;
        k = (int) r2 << 4; z = k == 0; s = k < 0; r2 = k & M;
        k = -(int) r2; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r2 = k & M;
        i = (int) r2; j = 16368; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 | (int) r6; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        k = (int) r2 ^ (int) r3; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x4l = x4l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x2l = at(30064); x2h = 0;
        x7l = at(30072); x7h = 0;
        x5l = 0; x5h = 0;
        i = (int) r2; j = 1008; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        x5l = x5l & ~(0xffffL << 48) | (r2 & 0xffffL) << 48;
        x0l = b(d(x0l) * d(x4l));
        k = (int) r6 << 16; z = k == 0; s = k < 0; r6 = k & M;
        k = (int) r6 >> 31; z = k == 0; s = k < 0; r6 = k & M;
        x3l = b(d(x3l) * d(x5l));
        x1l = x0l; x1h = 0;
        x0l = b(d(x0l) * d(x2l));
        k = (int) r7 >>> 30; z = k == 0; s = k < 0; r7 = k & M;
        x1l = b(d(x1l) + d(x3l));
        x3l = b(d(x3l) * d(x2l));
        i = (int) r7; j = (int) r6; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        k = (int) r7 ^ (int) r6; z = k == 0; s = k < 0; c = false; o = false; r7 = k & M;
        x7l = b(d(x7l) * d(x1l));
        r0 = (int) r7 & M;
        x7l = b(d(x7l) + d(x3l));
        x2l = x0l; x2h = 0;
        x0l = b(d(x0l) + d(x7l));
        x2l = b(d(x2l) - d(x0l));
        x7l = b(d(x7l) + d(x2l));
        x1l = at(24096); x1h = at(24104);
        x0h = x0l; x0l = x0h;
        x4l = at(24080); x4h = at(24088);
        x4l &= x0l; x4h &= x0h;
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x7h = x7l; x7l = x7h;
        x5l = at(24048); x5h = at(24056);
        x6l = at(24064); x6h = at(24072);
        x5l |= x4l; x5h |= x4h;
        x1l = b(d(x1l) + d(x5l)); x1h = b(d(x1h) + d(x5h));
        x5l = x1l; x5h = x1h;
        x5l = x5h; x5h = x5h;
        r2 = int32(d(x5l)) & M;
        x1l = int32(d(x1l)) & M | (long) int32(d(x1h)) << 32; x1h = 0;
        n = x1l; x1l = b((double) (int) n); x1h = b((double) (int) (n >>> 32));
        x1l = b(d(x1l) * d(x6l)); x1h = b(d(x1h) * d(x6h));
        x3l = at(24112); x3h = at(24120);
        x5l = at(30080); x5h = 0;
        k = (int) r0 << 4; z = k == 0; s = k < 0; r0 = k & M;
        i = (int) r2; j = 469248; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x4l = at(24128); x4h = at(24136);
        x3l = b(d(x3l) * d(x1l)); x3h = b(d(x3h) * d(x1h));
        i = (int) r2; j = (int) r0; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r2 & 31; z = k == 0; s = k < 0; c = false; o = false; r2 = k & M;
        x5l = b(d(x5l) * d(x1l));
        r1 = (int) r2 & M;
        x4l = b(d(x4l) * d(x1l)); x4h = b(d(x4h) * d(x1h));
        k = (int) r1 << 1; z = k == 0; s = k < 0; r1 = k & M;
        x0l = b(d(x0l) - d(x3l)); x0h = b(d(x0h) - d(x3h));
        x1l = b(d(x1l) * d(at(24144))); x1h = b(d(x1h) * d(at(24152)));
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        k = (int) r1 << 2; z = k == 0; s = k < 0; r1 = k & M;
        i = (int) r2; j = (int) r1; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        x5l = b(d(x5l) + d(x0l));
        x2l = x0l; x2h = x0h;
        x0l = b(d(x0l) - d(x4l)); x0h = b(d(x0h) - d(x4h));
        x6l = at(30096); x6h = 0;
        k = (int) r2 << 4; z = k == 0; s = k < 0; r2 = k & M;
        r0 = 24160;
        x5l &= at(29792); x5h &= at(29800);
        x3l = x0l; x3h = x0h;
        m = r0; n = r2; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; r0 = q;
        x2l = b(d(x2l) - d(x0l)); x2h = b(d(x2h) - d(x0h));
        x0l = x0h; x0h = x0h;
        x6l = b(d(x6l) / d(x5l));
        x2l = b(d(x2l) - d(x4l)); x2h = b(d(x2h) - d(x4h));
        x3l = b(d(x3l) - d(x5l));
        x2l = b(d(x2l) - d(x1l)); x2h = b(d(x2h) - d(x1h));
        x1l = at((int) r0 + 48); x1h = at((int) r0 + 48 + 8);
        x2l = b(d(x2l) + d(x7l)); x2h = b(d(x2h) + d(x7h));
        x7l = at((int) r0 + 16); x7h = at((int) r0 + 16 + 8);
        x7l = b(d(x7l) * d(x0l)); x7h = b(d(x7h) * d(x0h));
        x4l = at((int) r0 + 96); x4h = at((int) r0 + 96 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x4l = b(d(x4l) * d(x0l)); x4h = b(d(x4h) * d(x0h));
        x2l = b(d(x2l) + d(x3l));
        x3l = x0l; x3h = x0h;
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x7l = b(d(x7l) + d(at((int) r0))); x7h = b(d(x7h) + d(at((int) r0 + 8)));
        x1l = b(d(x1l) + d(at((int) r0 + 32))); x1h = b(d(x1h) + d(at((int) r0 + 32 + 8)));
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x4l = b(d(x4l) + d(at((int) r0 + 80))); x4h = b(d(x4h) + d(at((int) r0 + 80 + 8)));
        x7l = b(d(x7l) + d(x1l)); x7h = b(d(x7h) + d(x1h));
        x1l = at((int) r0 + 112); x1h = at((int) r0 + 112 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x0l = b(d(x0l) * d(x0l)); x0h = b(d(x0h) * d(x0h));
        x4l = b(d(x4l) + d(x1l)); x4h = b(d(x4h) + d(x1h));
        x1l = at((int) r0 + 64); x1h = at((int) r0 + 64 + 8);
        x1l = b(d(x1l) * d(x0l)); x1h = b(d(x1h) * d(x0h));
        x7l = b(d(x7l) + d(x1l)); x7h = b(d(x7h) + d(x1h));
        x1l = x3l; x1h = x3h;
        x3l = b(d(x3l) * d(x0l)); x3h = b(d(x3h) * d(x0h));
        x0l = b(d(x0l) * d(x0l));
        x1l = b(d(x1l) * d(at((int) r0 + 144))); x1h = b(d(x1h) * d(at((int) r0 + 144 + 8)));
        x4l = b(d(x4l) * d(x3l)); x4h = b(d(x4h) * d(x3h));
        x3l = x1l; x3h = 0;
        x7l = b(d(x7l) + d(x4l)); x7h = b(d(x7h) + d(x4h));
        x4l = x1l; x4h = 0;
        x0l = b(d(x0l) * d(x7l));
        x7l = x7h; x7h = x7h;
        x0l = b(d(x0l) + d(x7l));
        x1l = x1h; x1h = x1h;
        x3l = b(d(x3l) + d(x1l));
        x4l = b(d(x4l) - d(x3l));
        x1l = b(d(x1l) + d(x4l));
        x4l = x2l; x4h = 0;
        x7l = at((int) r0 + 144); x7h = 0;
        x2l = x2h; x2h = x2h;
        x7l = b(d(x7l) + d(at((int) r0 + 152)));
        x7l = b(d(x7l) * d(x2l));
        x7l = b(d(x7l) + d(at((int) r0 + 136)));
        x7l = b(d(x7l) + d(x1l));
        x0l = b(d(x0l) + d(x7l));
        x7l = at(30096); x7h = 0;
        x4l = b(d(x4l) * d(x6l));
        x2l = at((int) r0 + 168); x2h = 0;
        x2l &= x6l; x2h &= x6h;
        x5l = b(d(x5l) * d(x2l));
        x6l = b(d(x6l) * d(at((int) r0 + 160)));
        x7l = b(d(x7l) - d(x5l));
        x2l = b(d(x2l) - d(at((int) r0 + 128)));
        x7l = b(d(x7l) - d(x4l));
        x7l = b(d(x7l) * d(x6l));
        x4l = x3l; x4h = 0;
        x3l = b(d(x3l) - d(x2l));
        x2l = b(d(x2l) + d(x3l));
        x4l = b(d(x4l) - d(x2l));
        x0l = b(d(x0l) + d(x4l));
        x0l = b(d(x0l) - d(x7l));
        x0l = b(d(x0l) + d(x3l));
        p = 15; continue;
      case 9:
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        r8 = 0L;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 7; continue; }
        i = (int) r2; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r2 = k & M;
        r9 = r10;
        r10 = r8;
        m = r9; n = 0L; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;
        if (!z) { p = 7; continue; }
        p = 8; continue;
      case 10:
        if (z) { p = 8; continue; }
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        j = (int) r1 & 63; q = r10 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r10 = q;
        r0 = r9;
        j = (int) r1 & 63; q = r9 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        i = (int) r2; j = (int) r1; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0; r2 = k & M;
        k = -(int) r1; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; r1 = k & M;
        i = (int) r1; j = 64; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r1 = k & M;
        j = (int) r1 & 63; q = r0 << j; if (j != 0) { z = q == 0; s = q < 0; } r0 = q;
        q = r10 | r0; z = q == 0; s = q < 0; c = false; o = false; r10 = q;
        p = 8; continue;
      case 11:
        r1 = ~r1 & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        j = (int) r1 & 63; q = r9 << j; if (j != 0) { z = q == 0; s = q < 0; } r9 = q;
        r7 = r9;
        k = (int) r9 & -2147483648; z = k == 0; s = k < 0; c = false; o = false;
        if (!z) { p = 13; continue; }
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 0L;
        q = r7 >>> 2; z = q == 0; s = q < 0; r7 = q;
        p = 6; continue;
      case 12:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 1073741824L;
        j = (int) r1 & 31; k = (int) r3 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r3 = k & M;
        q = r9 << 32; z = q == 0; s = q < 0; r9 = q;
        q = r9 | r11; z = q == 0; s = q < 0; c = false; o = false; r9 = q;
        q = r3 << 32; z = q == 0; s = q < 0; r3 = q;
        i = (int) r7; j = 1073741824; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        p = 6; continue;
      case 13:
        j = (int) r1 & 31; k = (int) r9 >>> j; if (j != 0) { z = k == 0; s = k < 0; } r9 = k & M;
        r3 = 4294967296L;
        j = (int) r1 & 63; q = r3 >>> j; if (j != 0) { z = q == 0; s = q < 0; } r3 = q;
        r1 = 0L;
        r11 = 0L;
        m = r1; n = r8; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0; r1 = q;
        m = r11; n = r10; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r11 = q;
        m = r3; n = r9; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; r3 = q;
        r8 = r1;
        r10 = r11;
        r9 = r3;
        r3 = 32768L;
        q = r7 >>> 2; z = q == 0; s = q < 0; r7 = q;
        i = (int) r7; j = 1073741824; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; r7 = k & M;
        p = 6; continue;
      case 14:
        x0l = t16; x0h = 0;
        x0l = b(d(x0l) * d(at(30144)));
        t24 = x0l;
      case 15:
        r3 = kept;
        return d(x0l);
      default: throw new IllegalStateException();
    }
  }

  /** The tables of all functions, one after the other. */
  private static final int[] T = numbers(
      "fe822b6547155740fe822b65471557400000fafe422e863f0000fafe422e863f3a3b9ebc9af71c3d3a3b9ebc9af71c3dfeffffffffffdf3ffeffffffffffdf3f609828e35cc1563f259e5b555555a53f" +
      "0fcf90c01511813fa18b54555555c53f00000000000038430000000000003843c0ffffff00000000c0ffffff00000000c0ff000000000000c0ff00000000000000000000000000000000000000000000" +
      "4d75030ebf7bad3c6080773e9a2c000013f6673552d28c3c748515d3b059000061c8e6614ef7603cc89b7518458700006c7b835da69a973c0f89f96c58b50000d19c2f703dbe3e3ca2d1d332ece30000" +
      "d8bc631e6e51a33c505b12d0011301007b38f02654c5a43cdf2da9ae9a420100b63f52625351a93c7a517d3cb8720100bf53133f8c898b3c75cb6feb5ba301005f2f3a3ef7ec9a3caab9683187d40100" +
      "8dc3a644416f8a3cd68c62883b06020094a8a8e3fd8e963c3862756e7a380200f2e71f982b47803cdd7ce265456b020031ab096de1f7823ce1de1ff59d9e0200b30a0c7282378b3c0b03e4a685d20200" +
      "b6abb04d754d833c15b7310afe0603004af8d35d39dd8f3cff1664b2083c0300297d18cc8c2fa13ccaa93a37a77103008b5e8b7329d2a73cf69fe534dba703006d4c2aa7489f853c2234124ca6de0300" +
      "05929d2546b8a83c292ef7210a16040012acc260ed63433c2d896160084e04007903a1dae1cc6e3cd03cc1b5a2860400b0af7abbce90763c272a36d5dabf0400092a289bcc83a03ca62c9d76b2f90400" +
      "07e7aac1b009a53c814f9d562b3405008ed7fd180535933cda27b536476f050009541ce2e163903c295448dd07ab050035c0642be632943c4821ad156fe705000a8cf0998412a03c84553ab07e240600" +
      "06dc730087f0993c24225582386206007155a00d4d8d993ccc3b7f669ea006008647ce86b92ba53c2e1a653cb2df0600ab0d6f209220a33c735fece8751f0700a6a7178e2261a03cc8674256eb5f0700" +
      "869f1e46ac44a23c8601eb7314a10700556cd6abe1eb653c624ecf36f3e20700d067ffbb9ffe963c12ce4c9989250800df01c814141f953cec92449bd9680800b4eaf0c12fb78d3cdba02a42e5ac0800" +
      "445ff35983f67b3c36771599aef108003c28069cba60a33ce4c5cdb037370900aa62f920d1e8953c4f4ede9f827d090027ce912bfcaf713c90f0a38291c40900bd2e9a58346d9b3c64e55d7b660c0a00" +
      "8098b89a7c27953c5c253eb203550a00b35a736e8469843cbffd79556b9e0a008733cb92771a8c3cadd35a999fe80a00961d2ddc6624a23cfa154fb8a2330b00ae0595b12e11a13c465efbf2767f0b00" +
      "cddd5f0ad7ff743cd2c14b901ecc0b00b30caf30ae6e733c9c5285dd9b190c00ac5909d18fe0843c4bd1572ef1670c006819926c2c6b673c6990efdc20b70c00b399df360970933c7b89074a2d070d00" +
      "a7073da685a3743c87a4fbdc18580d00ac92c1d5505a8e3c8532db03e6a90d0092974a1c73bb983c5e9b7b3397fc0d00d3883a6004b6743cf63f8be72e500e0026490992276f913cd990a4a2afa40e00" +
      "0820aa41bcc38e3c275a61ee1bfa0e00ee85d131a9648a3c40456e5b76500f009dcd914d3b89773cd8909e81c1a70f00ffffffffffffffffffffffffffffffff000000000000f03f000000000000f03f" +
      "ffffffffffffef7f000000000000000000000000000010000000000000000000000000000000f07f000000000000000000000000000000000000000000000000000000000000f03f0000000000000000" +
      "0038fafe422ee63f3067c79357f32e3d001824aa82eee53fbe46da0c3802223d0048365c40afe53ffbc910ac63fa2d3d008cbb267a70e53fdd0333ff0b98093d007886262e32e53f3175255dc4cc053d" +
      "00505a835af4e43ffbb8936d516c2ebd000c976ffdb6e43f1c544ced1571ef3c00a4e827157ae43faa604df96acb22bd0024f9f29f3de43ff75110484f98fdbc00cc25219c01e43f4cc7f03079ce26bd" +
      "00c0360c08c6e33fc213fe7c36b702bd00781917e28ae33fa46955bb7a8b21bd008c9dad2850e33face627953fb8103d00083444da15e33f9ceda0c5934e27bd00e0b057f5dbe23f11dcb907e5a617bd" +
      "00c00e6d78a2e23f2d8897e72b6d203d00dc34116269e23f50622205f1610bbd00bcbed8b030e23f7b66486e06fc123d0018c65f63f8e13fd381fec942722abd0060ae4978c0e13f67e670eddeaccc3c" +
      "003cf240ee88e13f5046abf84ecc143d0098f2f6c351e13f49ae93a297dd2ebd005cc723f81ae13fb2dc9dbb478625bd00cc118689e4e03f4217800798291c3d0054d0e276aee03f277e7e886b481f3d" +
      "00c43305bf78e03ffdf5ed412281263d000476be6043e03fe03995e75fc404bd0008b2e55a0ee03f1c7b72b1a33b05bd00487aaf58b3df3f3549163cfa85003d001803eea74adf3f8b4a016fe5cd123d" +
      "0010b456a1e2de3f5102475af4272f3d00b0ddc3427bde3f08bd7253506524bd0028271a8a14de3f38293207b22613bd00984c4875aedd3f6a61dc602da41ebd00f8de460249dd3fa867a7e9af5b233d" +
      "004806182fe4dc3fb0a6c73ec39707bd005845c7f97fdc3fae4952c1ddb629bd00a03f69601cdc3f80e1e87f80ec2c3d00e0801b61b9db3f6d660af45bd8273d00284604fa56db3f9519842d2595103d" +
      "00d0485229f5da3f58447752c57c21bd00d88a3ced93da3f5d7aa7bef2361e3d00f824024433da3ff5799d7f45c6233d00f015ea2bd3d93fb0c0d0109e2726bd00581343a373d93ff0d902a5132315bd" +
      "00f85b63a814d93f7d30e62eb56617bd00308ba839b6d83f7004e7e5e15a20bd00c86d775558d83f8a7733336fd52f3d0018d83bfafad73f6a5612c8902027bd00f87c68269ed73f7817fd2e7dec293d" +
      "0078c676d841d73fb360dc49098b2d3d0018afe60ee6d63f872d227c6521173d00689c3ec88ad63fa0eb5627d3a0203d00b03a0b0330d63f00ae31e723b62dbd006059dfbdd5d53fdc65a4082a0b0abd" +
      "00d0c853f77bd53fef405deeedad1f3d00a03807ae22d53f59c7648170be2e3d0030179ee0c9d43fa4d80a1b89202ebd00c871c28d71d43f75d66709ce272fbd00e8d523b419d43f9de090ec36e4083d" +
      "0030337752c2d33f5cbd06b6543b183d0010be76676bd33fc877f1b0cd6e113d0060d3e1f114d33fb83c21d37ae228bd0090dc7cf0bed23ff404504afa9c2a3d00d834116269d23fb6b35bdfc1932c3d" +
      "00b80e6d4514d23feaba46bade870a3d00685a6399bfd13fb7bd4751eda62c3d00f8accb5c6bd13f8116a5f7cd9a2b3d00e827828e17d13f1cf0a5630e212cbd006061672dc4d03fe9ea3c168b18273d" +
      "00584d603871d03f914eed16db9cf83c00c82656ae1ed03f4ae985148cf016bd00b0b36c1c99cf3f30df0ccaeccb1b3d0000dde4adf5ce3f118ebb651521cabc0010e7ff0e53ce3f30f441602712c23c" +
      "0090d4b03db1cd3f35b015f72aff2abd006065f23710cd3fe4f6b6757e4a08bd0010f0c6fb6fcc3fd22b96c572ecf1bc00e03b3887d0cb3fb6125459c44b2dbd00d05b57d831cb3faae1ac4e8d350cbd" +
      "00e08a3ced93ca3f69215650437228bd00900807c4f6c93f7a8165684d90293d0000f7dc5a5ac93f6fffa05828f2073d000039ebafbec83fd12ce9aa543d07bd00a05165c123c83f831e639adb0d1e3d" +
      "005044858d89c73f0543917010661cbd0070758b12f0c63fe1219ce58d1125bd00108cbe4e57c63f782e3c2c8bcf193d0040546b40bfc53f1c9868eb237012bd00b0a1e4e527c53fc77d69e5e833263d" +
      "00b033833d91c43f78b6fd547983253d003099a545fbc33f4d356a7ed8d12cbd009015b0fc65c33f89724b23a82fc63c0080860c61d1c23fa1b481cb6c9d033d00c0492a713dc23f5cdfd38f230d103d" +
      "00f0237e2baac13f349938448ea72c3d00e027828e17c13ff2072dce78ef213d00409eb59885c03f2c900970dde527bd00e0db3991e8bf3ffd0aa14fd63425bd00200a8339c7be3fe045e6af68c02dbd" +
      "0040846327a7bd3f3317a71f40891a3d0040bc015888bc3fd3ac5ac6d146263d0060ad8dc86abb3fe568f72b809013bd00c0b140764eba3fc80744b9b6420ebd0040595d5e33b93fda47bd3a5c11233d" +
      "00e0402f7e19b83ff7fd6ff9dc800f3d00c0ea0ad300b73f32ed9da98d1eec3c00a0974d5ae9b53f1e1d5d3c06692cbd0080205d11d3b43fefe1f482253af5bc00e0d1a7f5bdb33fd74edba55ec82c3d" +
      "002047a404aab23f7d699caee8b620bd006046d13b97b13f9b9e0d565d3225bd00409eb59885b03f2c900970dde517bd00c006c031eaae3f7b3bc94f3e110ebd00c0ddcd73cbac3f0728d847f2681abd" +
      "0000fbd0f2aeaa3f2eb43b351afc203d00c09f14aa94a83f7d265ad0957919bd00c0d4f2947ca63fa2af19ecfb9e02bd00002ed4ae66a43f28fdbd7573162cbd00008d2ff352a23f7bb621e09a3e283d" +
      "0040e7895d41a03f53d7f15cc011013d008014ecd2639c3ff3b29e3fc678253d0000c9282549983f340c5a32baa02abd00009825a932943ffe3786923981093d008093585620903fd2f7e2065bdc23bd" +
      "000089a34824883f40f674da775527bd000089751510803fe82b9d996bc710bd000058590508703f7bc631cbaf66213d000000000000000000000000000000800038fafe422ea63f3067c79357f3ee3c" +
      "922449922449c23f000000000000d0bf75b16f3d5e55c5bf555555555555d53f9a9999999999c93f000000000000e0bf000000f8ffffffff0000000000e0ffff0000000000c0db3f08412ebf6c7a5a3f" +
      "00789f501344d33f58b3121f31ef1f3d003433801824d33fd0d971c6bf42f5bc005019514204d33fc3b0a4786a21183d0094c76f90e4d23f9d38fa80692890bc0040d08902c5d23f64f5c2755407043d" +
      "001cdd4d98a5d23fc3b219d2841dfabc007caa6b5186d23fc1be9afdd3e61b3d008802942d67d23f55a489e25ede1ebd0064b8782c48d23f79d134679be71f3d00c8a3cc4d29d23fb8401a98ea34edbc" +
      "00509c43910ad23f372739ccc39c1abd002c7592f6ebd13fe7afc903f8981e3d00dcf86e7dcdd13ff4e7da716ca8083d00dce48f25afd13fa18591ee1234ffbc0094e5acee90d13f53b3cac2d97ef13c" +
      "0050927ed872d13fb2c152691c52f13c004469bee254d13fca79cbca78dc0bbd00accb260d37d13fe14d1ff7bef801bd0008fa725719d13f0b91bf552b6e943c0060105fc1fbd03fc139e6394ba8143d" +
      "00a802a84aded03f5d1df3d3858317bd0020990bf3c0d03f6f1043382f601fbd00e86c48baa3d03f7c4919887a98ef3c0094e41da086d03f6704aa1cc7ae0f3d00cc304ca469d03f724342a4fc1816bd" +
      "00004994c64cd03fd21765944b3818bd0040e8b70630d03f379c10e0aca619bd000c8a796413d03f64e82151f74c16bd0080ce38bfedcf3f1a4d214602c4bbbc0020e6c8efb4cf3f0332b9da76011e3d" +
      "0028b02c5a7ccf3fe4a82e2a6ac8febc00a0eaeefd43cf3fa4498ec1a810f13c00e8b69bda0bcf3fc0c93c9299ce15bd00f093c0efd3ce3fe9514b4dc7041a3d00f858ec3c9cce3f59ad3c166082ac3c" +
      "0070909a7d2dce3f4636a93fc0a1e43c0010313799bfcd3ffdd1ab329dea073d00b844678c52cd3fd4dfcb4de2081bbd00e86de353e6cc3f7f7f7b0b038f1bbd00685077ec7acc3ffbc921a863c1133d" +
      "0088ff005310cc3f76ca6b53e54e07bd0098717084a6cb3f6b9bdad716bf1fbd00d8f8c67d3dcb3fb30b22e25d291a3d0058c1163cd5ca3f1e9124e72258f5bc00385382bc6dca3f7123986d7c56ac3c" +
      "00e8193cfc06ca3f807dd18404a21d3d0080ef85f8a0c93f6a6a4654042200bd0020acb0ae3bc93f65fd01d60c84183d00b0b91b1cd7c83f6687f57b97f814bd00e8aa343e73c83f24acf63a455c0fbd" +
      "0080d6761210c83fa1e10343809a1fbd0078f56a96adc73f46cbfb433ec3f43c0010c5a6c74bc73fc5eaf0703b2e19bd0098abcca3eac63ffe3d09c015af0fbd00b8608b288ac63ffdd578deeea49ebc" +
      "0070989d532ac63f6eea2b96844019bd00e8b0c922cbc53f99d98d8801e21f3d004863e1936cc53fada7ad1688111b3d00c076c1a40ec53fb5b55941089cf0bc0060765153b1c43f233d39849ca8f6bc" +
      "005069839d54c43fbb8b0b9f8c4b1c3d00588d5381f8c33f47f79df4999bf83c008013c8fc9cc33f34b803d59fb913bd0008dff00d42c33f86b311f0bed805bd006846e7b2e7c23fc27b9cf34eb91bbd" +
      "0028d6cde98dc23f9bd6e60505ed10bd00d815d0b034c23f9d6c9be267f91fbd00a84e2206dcc13ffc1177720db3ffbc00005401e883c13f5a6c7839573fc23c00984db2542cc13f42a305c91d3a003d" +
      "005883824ad5c03fc020999b5ab2033d00c02ac7c77ec03f246af24641faf03c00d835ddca28c03fdcd6d941654a033d00404752a4a6bf3f4964f644d3ca193d00d0a32db8fcbe3f992983670f40183d" +
      "0000a132ce53be3f1a3b0e9cfd62ffbc00706b55e3abbd3f136997023b24f8bc0080e897f404bd3f973779ec78051c3d00706409ff5ebc3f6505fc059e791dbd006042c6ffb9bb3fedf5254623571f3d" +
      "00d0aff7f315bb3f61ae5add1e7e1abd00b058d3d872ba3fd3e4143391bc173d00501f9babd0b93f4b514d9a9b8cf13c00e0d49c692fb93fab96447e6df9f13c00f0f431108fb83fe77964f51858163d" +
      "008062bf9cefb73f6d48bf26a61311bd00b026b50c51b73f84331c1a8d89a93c00e0318e5db3b63f615387b3ac6106bd00e01dd08c16b63ffaac7c2a10df1bbd0030f20a987ab53f168886ffd046f03c" +
      "0000ead87cdfb43fe7fb151529d51fbd00203bde3845b43f32a1596eeeae1f3d0090dfc8c9abb33f612332f1078819bd00105f502d13b33fabe6880880531e3d00d09b35617bb23f22bbbcdf2427febc" +
      "00e09e4263e4b13f8cc5b46ed64dfebc0030674a314eb13f9bace14c91a61b3d0060b928c9b8b03fb813788c72380bbd0080f0c12824b03f2c8cbcc26beab53c00a0a1059c20af3f8ef1e87284dfe8bc" +
      "00e0b5c06dfaad3f36f4de9f6473083d006041afc2d5ac3fa9c36810e727083d006035db96b2ab3fd3340a129f1a103d00a0fe5de690aa3f64d2deda92c314bd00c03460ad70a93fa9069d1c5e701bbd" +
      "00604c19e851a83fd96a9983bc1701bd00c04acf9234a73f624aa9b142eaa5bc00407bd6a918a63fcad8ae759b1107bd00c0269129fea43f33d591528f65123d00404d6f0ee5a33fd95c2ccd705c1d3d" +
      "008060ee54cda23f898400d102481a3d00e00099f9b6a13f9855fb543f5916bd0060bb06f9a1a03fb457ef646b6317bd000094b79f1c9f3f37476aee79d4b53c0000aa91f5f79c3f3c37163a1471083d" +
      "00806b15edd59a3f4a556c83b000693c004076d47fb6983f7bf112ed74c9ffbc00c0de77a799963feae72c23bb351e3d0040bfbf5d7f943f6efa4fd8490a0e3d00c0c7829c67923f900e178df2d914bd" +
      "0000d2ad5d52903f8ef8d98686b9de3c0000f186367f8c3f17a5e0b9aa9fe23c00805cb79e5e883fcb682554db7b1fbd0000b346e842843fd9e754b987521e3d0000e6b7072c803f170bda2227fb19bd" +
      "00008b6ce333783fef711282960f19bd000091293619703fa59134bc45cf1bbd00004a35e30f603f0a52ffc01cd719bd0000000000000000000000000000000000789f501344933f58b3121f31efdf3c" +
      "2ef1a5c1748835400defd464099308c0b193553817c925c0673496dc026afc3fa13a9d7f9fab164015b177dcf27af2bf0000000000f8ffff0000000000f8ffff000000000020f73f41b21b16e1ab5dbf" +
      "1261c96d786583bf721424ee01039bbf5a98959fdb28b5bf2a1d84b3b619d6bfe3758751f204903fbb4983ac9b6ca73fccce6e485e63c43f41b21b16e1ab5dbf5a98959fdb28b5bf7d78b5f81e53f23e" +
      "cbce6e485e63c43fcc552041b21bd6bd000000000000f03f0000000000000000000000200af0ef3f951f629656185b3e000000e019e0ef3f9e6f91e5785232be000000002fd0ef3f62109a85b75f593e" +
      "000000c049c0ef3f8ff145b2389c52be000000e069b0ef3fa78028ad301250be000000608fa0ef3f2024e7c8d17b593e00000080ba90ef3f00450cc3756c5dbe000000e0ea80ef3f433fc60218132e3e" +
      "000000c02071ef3fccccd4b32ac544be000000005c61ef3f9713d9db6c7d4ebe000000a09c51ef3f68cdc565c82d52be000000a0e241ef3f6c30d1460e845abe000000e02d32ef3f940e98d2af71503e" +
      "000000a07e22ef3fdeba3a77e59158be000000a0d412ef3f6bf46bdcbecc5cbe000000e02f03ef3ffa4772bc83ab2bbe0000008090f3ee3f461eaabc3bbb53be00000060f6e3ee3f2d686c5f19c654be" +
      "0000008061d4ee3f68e34151866d4bbe000000e0d1c4ee3f768f67ecf69a36be0000008047b5ee3f551f304112432dbe00000060c2a5ee3fbda66d67d08d4dbe000000604296ee3fc491a85791f9513e" +
      "000000a0c786ee3f1e49ebe4f99b573e000000205277ee3f2c4adcfde65633be000000c0e167ee3ff15b5bd7319544be000000807658ee3f8e3b42bde44ff53d000000601049ee3fb9510e339c28543e" +
      "00000080af39ee3f5fa95186d6aa55be000000a0532aee3f08c7985ea9c42fbe000000e0fc1aee3f8d3289098c95233e00000040ab0bee3fbd2a64eed85d42be000000a05efced3f36d294c36263523e" +
      "0000002017eded3f8eaa04e147e24c3e000000c0d4dded3fe49b5a267ab75bbe0000004097ceed3f2fc5ca0eb17c4a3e000000e05ebfed3fb8b34c122470253e000000802bb0ed3fbefed4e6ee3320be" +
      "00000020fda0ed3f0ea0cc39bcda3dbe000000c0d391ed3f2a558aef903354be00000040af82ed3f0452e8b85038513e000000e08f73ed3f08fe593d28b75dbe000000407564ed3fd1eaa73a4b80583e" +
      "000000c05f55ed3fa95ba3f8b09852be000000004f46ed3f15dd889adb8c5a3e000000404337ed3f90a1b0b03586593e000000803c28ed3f953211e219115cbe000000803a19ed3f2817bfaf9c2e49be" +
      "000000603d0aed3ff3cca4e40eb9193e0000002045fbec3fb8be3cba506b403e000000c051ecec3fdd7d0f1106680d3e0000004063ddec3f08d5d77d43895abe0000008079ceec3f71f2609b6a6750be" +
      "0000008094bfec3f60d69a0b4f17593e00000060b4b0ec3f9c3d820072bf5b3e00000020d9a1ec3f89eca638f9384dbe000000800293ec3f8e7d0b3afddb533e000000c03084ec3f346b82c6c9c527be" +
      "000000c06375ec3f8163700c533659be000000609b66ec3fc74ef37db51a463e000000e0d757ec3fe8e7e540ae3d5cbe000000001949ec3f0f7702569d2155be000000c05e3aec3feb1179ec255d5a3e" +
      "00000060a92bec3f25a29eb30bc053be00000080f81cec3f2e217a96df8d5a3e000000604c0eec3fbd980758ab535f3e00000000a5ffeb3ff62d28b874b846be0000002002f1eb3f29673ae33f96543e" +
      "0000000064e2eb3f8ae8533be1dc3abe00000060cad3eb3f845058c29fde5c3e0000008035c5eb3feec535a39cfd39be00000020a5b6eb3f4db0257315ba423e0000006019a8eb3f0f546415359f3a3e" +
      "000000409299eb3f92f5ff83ce6554be000000a00f8beb3fd363dab90a1a4bbe00000080917ceb3fa41e6f6d5776553e00000000186eeb3fbfa1805eb6db4d3e00000000a35feb3fb5ac9e1c7728593e" +
      "000000a03251eb3fb3be406d8c8551be000000a0c642eb3f7bc640d7d27a423e000000405f34eb3feecce0a3c42f5cbe00000040fc25eb3f502b758ec2a33dbe000000c09d17eb3fdee792a881b41f3e" +
      "000000c04309eb3fe971ed21065236be00000020eefaea3fa380130e7b5b5c3e000000209decea3f0e643d3cd0bb5dbe0000006050deea3f15a7978fc58e3a3e0000002008d0ea3f3928ab238ae92f3e" +
      "00000040c4c1ea3f0fd5bbf4f6d8543e000000e084b3ea3f4d7c75144c7748be000000c049a5ea3fea0e7b7cbb515b3e000000201397ea3f13706ff50062383e000000e0e088ea3fbe8e42bef54a51be" +
      "000000e0b27aea3f96440e8d65914f3e00000060896cea3fd5c5acdb3b065cbe00000020645eea3f70d9193f8c0c5abe000000204350ea3f6b3eea09dc65503e000000802642ea3f6c24df78f6055e3e" +
      "000000400e34ea3fa0d457402b1b433e00000040fa25ea3fb57b8682be764b3e000000a0ea17ea3f0af4369439ad5abe00000020df09ea3fb353524b0b38463e00000000d8fbe93f6624c58f9b6f38be" +
      "00000020d5ede93f44f3d322478353be00000060d6dfe93f2235c31a53bc5d3e00000000dcd1e93f1dffbdea0cfc403e000000e0e5c3e93f730ed3af635e58be000000e0f3b5e93f6a222fa5f9e843be" +
      "0000002006a8e93f8d69b8ec365b51be000000801c9ae93f9de8b4f22bb6483e00000020378ce93ffb889a7c4c41443e00000000567ee93f415701daba135dbe000000e07870e93f06ceda5f47b9513e" +
      "00000000a062e93f94a06c958587513e00000040cb54e93f1d4c1601575b5d3e000000c0fa46e93f67373be6e7844fbe000000402e39e93fa9c27ce5a3ed343e000000e0652be93f44b5758ca066573e" +
      "000000c0a11de93f87d0d137b12a5ebe00000080e10fe93f20dc53a9f3a15f3e000000802502e93f69f3d3dbdbd6473e000000a06df4e83f89e99b1c0a2b5ebe000000a0b9e6e83f6ad7933c18865c3e" +
      "000000e009d9e83f9afc82219eaa41be000000205ecbe83f9d53b3e6190d53be00000060b6bde83fc38ce54974b33bbe000000a012b0e83f8febcfa712c4563e0000000073a2e83f19bc528db829143e" +
      "00000060d794e83f6c2cc34d4c6048be000000c03f87e83f568e860ce54e56be00000000ac79e83f28e8ae56d82f5e3e000000601c6ce83fecb8ea7c6533493e000000c0905ee83fdcdad478257f4fbe" +
      "000000000951e83f8082cd0ca2e7313e000000408543e83f154eba347780323e000000800536e83f5a9770a6e5ee53be000000a08928e83fb2771bf60aa243be000000a0111be83f3b64e613e55f5e3e" +
      "000000c09d0de83fe894cc82f9f15fbe000000a02d00e83f5d9c0c8ae7b042be00000060c1f2e73f016fa122a09e5d3e0000002059e5e73f51d48cc36369503e000000c0f4d7e73f71bc0299d703453e" +
      "0000004094cae73fc0a3f2deed983d3e000000a037bde73fb0ab49edffc1243e000000e0deafe73f70beb0e367c440be000000008aa2e73f3c199faf6cff5dbe000000e03895e73fb6f64cb7d08e25be" +
      "000000a0eb87e73fc727911db05f343e00000040a27ae73f1dc22810bd1946be000000a05c6de73fe4b5b07ca2f1403e000000e01a60e73fadc41b2bbbe832be000000e0dc52e73f4ef639687bf5413e" +
      "000000c0a245e73f7e1f12c40ac452be000000606c38e73f722d85d66b4e5cbe000000c0392be73ff790d6918ff857be000000e00a1ee73f59217a62d52544be000000c0df10e73f3340a5507e2b423e" +
      "00000060b803e73f915f0b3b57385d3e000000e094f6e63fa228d68490f051be0000000075e9e63f94886d30834d41be000000e058dce63faa24bf30ca5046be0000008040cfe63f698d62d407b05dbe" +
      "000000c02bc2e63f7be5aaa279d231be000000c01ab5e63f7edf0e864a4c2dbe000000800da8e63f419355f3987e5fbe000000e0039be63f9e8985a811205cbe000000e0fd8de63f376ddc2b824a223e" +
      "000000a0fb80e63fb9d12ac156cf40be00000000fd73e63f59f6cd1b2d2ff5bd000000000267e63f0804f15de063563e000000c00a5ae63f680507a42fb140be00000000174de63f474cc5718b5e5f3e" +
      "000000002740e63f837e4bbdd6ea423e000000a03a33e63fd28b5961d4484cbe000000c05126e63f618d536f0184543e000000a06c19e63f20413414f69a52be000000008b0ce63f87c582594f1e3ebe" +
      "00000000adffe53fead451fe7a894cbe00000080d2f2e53fe1eb46fd002e553e000000a0fbe5e53f995669a471d45e3e0000006028d9e53fae18d180616b453e000000a058cce53f0b334c3029dc543e" +
      "000000808cbfe53fdfdef20abda93abe000000e0c3b2e53f5892fc15379a47be000000c0fea5e53feac792925086183e000000203d99e53f80d3b433936d5d3e000000207f8ce53fc716fd0261e92f3e" +
      "000000a0c47fe53fb6ed054ab4554dbe000000a00d73e53fbb3a443d54695ebe000000005a66e53feacf4a021be6503e00000000aa59e53f09dd9ecc035432be00000060fd4ce53f5069e21f0e505d3e" +
      "000000605440e53f64e15a6cb4794abe000000c0ae33e53f87024b15711540be000000a00c27e53f01f473066be556be000000e06d1ae53f9c631b756952233e000000a0d20de53fed2b7b7c87c8de3d" +
      "000000c03a01e53f174eabaf75755e3e00000060a6f4e43f6886302ed6ae593e0000008015e8e43f762a3ef384f151be000000e087dbe43f3e3e9f8301db573e000000c0fdcee43fbba7eda90f5e533e" +
      "0000000077c2e43fa5668f2a51e45c3e000000c0f3b5e43f5624190518854ebe000000c073a9e43f1dcda74a4a78463e00000040f79ce43f5e02238ef24957be000000007e90e43f1502d318390f363e" +
      "000000200884e43ff3f2dc63fe005e3e000000c09577e43f092d1846d97351be000000a0266be43faa620e8f81f248be000000e0ba5ee43f0cc47557d4aa56be000000605252e43f695fe20f71bd483e" +
      "00000040ed45e43fc59e98e9970d593e000000808b39e43fe3ffd9b3bc9d473e000000202d2de43f2e4d8e3880ed5ebe000000e0d120e43f187c796f4c4b553e000000207a14e43fb48b043112115bbe" +
      "000000802508e43ff9a4fb2ec7eb483e00000040d4fbe33f1911205001b7403e0000004086efe33f2cb34d0ae81d553e000000a03be3e33f8b149c0cf6c150be00000020f4d6e33f479412c9a03f533e" +
      "00000000b0cae33fa0b5e5aa8eb622be000000206fbee33f8a5e300208fc54be0000006031b2e33f5882907f05dc573e00000000f7a5e33f78af091a8b03083e000000e0bf99e33fc143064942be5dbe" +
      "000000e08b8de33f24d78a5e722b3cbe000000205b81e33fb69671c6cf13173e000000a02d75e33f29e482614cc13ebe000000400369e33faeb16eabc52c5a3e00000040dc5ce33f64c05dfe78585cbe" +
      "00000040b850e33fe4b9a60b9b61513e000000809744e33faa61778553ff5f3e000000007a38e33f8cd672f84d4f483e000000a05f2ce33fc2977e082e84523e000000804820e33fc0d0d673df3e50be" +
      "000000803414e33fa156140cad725fbe000000a02308e33fd5a4a183cc655ebe000000e015fce23f90735a85386450be000000400bf0e23f878289a2a2223d3e000000e003e4e23f6ff6568bfda55abe" +
      "00000080ffd7e23f9a11db523d2e3a3e00000060fecbe23fc0d4dde2696458be0000004000c0e23f10bf016b9d2b353e0000004005b4e23fdf1c7ab0da5c5c3e000000800da8e23f68f8b5c7b36856be" +
      "000000c0189ce23f62df5e18663d56be000000002790e23fcce129f7a0a9593e000000803884e23f27c7336489cc43be000000004d78e23f312678410c7530be000000a0646ce23fb71149910e2958be" +
      "000000407f60e23fe173cc3dcd6942be000000009d54e23f70bf512798695abe000000c0bd48e23ffbb9484200db4dbe00000080e13ce23f2ff85cf3711b563e000000600831e23f2d1a488eb98f513e" +
      "000000603225e23fdc6eb95ac5af5fbe000000405f19e23f1139948019f807be000000408f0de23f6c2d6f388bba54be00000040c201e23fac6496f215b85ebe00000020f8f5e13f9033f0640c325e3e" +
      "0000002031eae13f96f67f74a5f05e3e000000406ddee13f51eb9c3e278d5fbe00000020acd2e13f5eb5e04a21aa5f3e00000020eec6e13f5e9a56284f8a593e0000002033bbe13f073eb3540a13463e" +
      "000000207bafe13f78104f0293bf4dbe00000000c6a3e13ffa3b78b04892413e000000e01398e13f36b8022fb7024e3e000000c0648ce13fd4c9de284f06093e00000080b880e13f06f4cb45461f5b3e" +
      "000000400f75e13f4c96d903790a5b3e000000006969e13f2b885b8b868023be000000a0c55de13ff8d6ba73a4fcf1bd000000202552e13f9c768553768d5e3e000000a08746e13f6bdc7616081d573e" +
      "00000020ed3ae13f7f1cc4a8258a59be00000060552fe13ff0aae1c47752433e000000a0c023e13fe13836407caa21be000000c02e18e13f2b097a556b11d0bd000000c09f0ce13f669f777dba614a3e" +
      "000000c01301e13f45c6092b6e585dbe0000002004eae03f46ad2cea7ca95a3e0000002000d3e03f540e1923a7f1503e000000a007bce03fa6a579139d6151be000000601aa5e03f4a3d6a9219f05c3e" +
      "000000a0388ee03f5843c2a81e24353e000000206277e03f7a7e3124fa2c513e000000009760e03f74f29cfdf3be55be00000000d749e03f9db489366dd236be000000402233e03fc4f62ef708cd54be" +
      "000000a0781ce03f2d2d7023bf0059be00000000da05e03f4cc1593f0bd8573e000000408ddedf3f6d7667add4fa57be000000407cb1df3fe74a4f643be41e3e000000408184df3fd2343290861a503e" +
      "000000409c57df3f09e5e9af3e7c26be00000000cd2adf3f0bdadfb79b1448be0000004013fede3f5e30943ba74e5f3e000000806fd1de3f61da955d98c155be00000000e1a4de3fc9606940199ad9bd" +
      "000000006878de3f39352fd2780c473e00000080044cde3f35c5ee8332123ebe00000040b61fde3fcbfffb3d717d4bbe000000407df3dd3fe0e41b7e8f8f5bbe0000004059c7dd3f87e8da46580435be" +
      "000000804a9bdd3f49cc6eed45005fbe00000080506fdd3f3c889e2eda15293e000000806b43dd3f32cbbcf0c9684a3e000000809b17dd3f79c7bf9b6aa254be00000000e0ebdc3fab33ea7cb7c6433e" +
      "0000004039c0dc3f06fd40e7c226553e00000040a794dc3f1aebad9e8d6d39be000000c02969dc3f5af9a8f0b20a5cbe00000080c03ddc3f3b69e26ee692093e000000c06b12dc3f81b5c65ab63428be" +
      "000000402be7db3fff26c28ca696353e00000000ffbbdb3fbb742af913583c3e00000000e790db3fc064964744d650be00000000e365db3f5b9704508f2555be00000000f33adb3f9431b2e4078458be" +
      "000000c01610db3f0a4d5de6267c523e000000804ee5da3fd6dd4f81a262593e000000409abada3f13099de14e2f56be00000080f98fda3f06d0cf43ebfd4cbe000000406c65da3f4e0a6f68a8475e3e" +
      "000000c0f23ada3f10d4007299115e3e000000c08c10da3f6e26d2abd1e45e3e000000403ae6d93f2c8f6f39fbbf4d3e00000000fbbbd93fdd252be3543a5c3e00000040cf91d93f35401e43257945be" +
      "00000080b667d93fd33ded7b1dc6403e00000000b13dd93f659344d71964303e00000080be13d93f91e74617fcfc563e00000040dfe9d83f8b02a9f3b94150be000000c012c0d83f500c84560ae226be" +
      "000000405996d83f0231761966f451be00000080b26cd83f7cde32708a294dbe000000801e43d83fab9fb3deeb6143be000000409d19d83fe0cb015db32554be000000802ef0d73fa99ae93ca86f143e" +
      "00000080d2c6d73fb962a2d1691a5abe000000c0889dd73f36c20686083a423e000000805174d73fb7e1d18f636a5a3e000000c02c4bd73f6a4591e4cac1423e000000401a22d73fd7a699449aa6363e" +
      "000000001af9d63f94df3752028f0fbe000000002cd0d63f6e2c48b6f7bc5abe0000000050a7d63f61fd1919e2ad57be00000000867ed63f4d997aaabd3f3fbe00000000ce55d63f4c01db6750c5333e" +
      "00000000282dd63fb75628a8d10914be000000c09304d63f0d306a1e99d8553e0000008011dcd53f5cbd2212c0bf35be000000c0a0b3d53fd3c28d6e794d5d3e00000000428bd53fe6ace4e0037351be" +
      "00000080f462d53fa8e006b30fdf5e3e000000c0b83ad53f54bc746559e85e3e000000808e12d53f072290ea88615f3e000000c075ead43f791d919f3517513e000000806ec2d43f9773c7f943165bbe" +
      "00000040789ad43f5892fc15379a473e000000809372d43fd94da0d5566e42be000000c0bf4ad43ff54240e0c6f7563e00000040fd22d43fc8f28b1d10885d3e000000004cfbd33feedda888541431be" +
      "000000c0abd3d33f475e3b3e721b5dbe000000401cacd33f595dabc22bb0313e000000c09d84d33f9e4be3d42fcb513e00000040305dd33ffb047217d78c2bbe00000080d335d33f828cd3fce15643be" +
      "00000080870ed33fcc4af56424624ebe000000004ce7d23fd97579aafec05d3e0000008021c0d23f3fab6d51a3ff50be000000400799d23f1373fb2ba274563e000000c0fd71d23f99fc4905295d383e" +
      "000000c0044bd23f7330b6556d0c50be000000001c24d23f3a95913f7799383e000000c043fdd13f713f54a1ab8734be000000c07bd6d13f7c86c84edca2f63d00000000c4afd13fbbe32843c0d9413e" +
      "000000801c89d13f84da1c2e87dd3b3e000000408562d13fae31534b8e1253be00000000fe3bd13f64c1aeb998ac52be000000c08615d13f16131ed9300635be000000801fefd03f2cc1ac7c19523f3e" +
      "00000040c8c8d03fb777e2bcc0303d3e0000000081a2d03f7d44632a771354be00000080497cd03fb583c4faec7257be000000c02156d03f70a5b836bdd44fbe000000c00930d03ff705e5ba880345be" +
      "00000080010ad03fadae353efc3054be0000008011c8cf3fac7574706e80383e000000803f7ccf3ffc1718c9eacc40be000000808c30cf3fe9d505aeb81949be00000080f8e4ce3fe6c96cae940b53be" +
      "000000008399ce3f8e3efe1e7e74573e000000002d4ece3fbfd978da08a659be00000000f502ce3f2e2cbe8aad354a3e00000000dcb7cd3f0d459514cc7208be00000080e16ccd3fa00bee86a0594fbe" +
      "000000000522cd3f88a81ce8c302543e0000000047d7cc3fb924443bc3fd5d3e00000080a78ccc3f6cb505d3a62d203e000000002642cc3f10699a391c2a48be00000080c2f7cb3f38797f74727358be" +
      "000000807cadcb3fa046c26f3dd8503e000000005563cb3fe59b9eeebd355cbe000000804a19cb3fbcc016844f6d543e000000005ecfca3f8ff0f74976da563e000000008f85ca3fe20dc35d0c395f3e" +
      "00000000de3bca3fb683059569415ebe0000008049f2c93f53156333b1ae523e00000000d3a8c93fa69587de04a559be00000000795fc93f1ef46b07fe22513e000000803c16c93fe7c8142964d03d3e" +
      "000000001dcdc83fa3ec303aaab421be000000801a84c83f5066a9b2445457be00000080343bc83fcbc07623c7742abe000000806bf2c73f53b6a0d8b68151be00000000bfa9c73f82782532b4784abe" +
      "000000002f61c73fd98bee1e9dfe1bbe00000080bb18c73fc43c600cc9fd363e0000008064d0c63fcfb828372e541ebe000000802988c63f67409ac70f385c3e000000000b40c63f69ac9ef6840a553e" +
      "0000008008f8c53fa480a7b724925d3e0000008022b0c53f1efb9dad2f2455be000000005868c53fbe189b65a3fd4bbe00000080a920c53f3136ee6669d757be0000008016d9c43f1928c61ef727243e" +
      "000000809f91c43f6953c2de315443be00000000444ac43f4bfcaca8e8623cbe000000000403c43fab3e1dcf9fa2fbbd00000080dfbbc33feaa3ab79c8b7f1bd00000080d674c33fda86d1b8cf3051be" +
      "00000080e82dc33f52f1749db685223e0000000016e7c23fa97cae50203950be000000805ea0c23f2ed9ae6c243953be00000000c259c23f4e03b59c310e51be000000804013c23f78d3c412430b54be" +
      "00000080d9ccc13f068741cc7a88593e000000008e86c13f06411f92678e52be000000805c40c13f1e44693951805d3e0000000046fac03f5bef41d979905f3e000000804ab4c03fb2813e5a917656be" +
      "00000000696ec03fe7af669dfb434dbe00000000a228c03f62a1920a94f352be00000000eac5bf3fe5979820379e523e00000000c53abf3f7bbd58843128583e00000000d5afbe3fb8b4d8b84a6b48be" +
      "000000001825be3fb6b7a3e0d2af5b3e00000000909abd3f0e71f22b2b3b383e000000003c10bd3fb76aeb738dd756be000000001b86bc3ff5afce325adc32be000000002efcbb3fb74ce0bea4714abe" +
      "000000007472bb3f7795ae352f14383e00000000eee8ba3fb4daadcbf09054be000000009a5fba3f1411ce95717c593e000000007ad6b93f780f7c6d2dbc3a3e000000008d4db93f82a74128bc6c56be" +
      "00000000d2c4b83fc629d46ef9ff3cbe000000004a3cb83fbb9fa4e4642955be00000000f4b3b73f1ed8932172fa42be00000000d02bb73f22c170dd8c7a523e00000000dfa3b63f548a1003930345be" +
      "000000001f1cb63f5479ff304058563e000000009294b53f0c46dddeb52254be00000000360db53f459f0f95f61353be000000000b86b43fb1dc2c58396d503e0000000012ffb33fa6d3167219a74a3e" +
      "000000004a78b33ffd23a4579f9b5a3e00000000b4f1b23f418b137a18b450be000000004e6bb23fead7bf2f3ea5233e0000000019e5b13fcb3c9118c15f463e00000000155fb13f214ea27e4328043e" +
      "0000000041d9b03f779c6d7c1ef6593e000000009e53b03f44fd4e11b7ca4c3e00000000569caf3f57f67717652f553e00000000d291ae3f6ab817c3e0615abe00000000ac87ad3ffb4e66b74ef641be" +
      "00000000e67dac3fa9033d5da007083e000000008074ab3feb383c74e12637be00000000786baa3ff153a20636d65a3e00000000d062a93f1b545fa37a185a3e00000000885aa83f46e4864b508150be" +
      "000000009c52a73fcfca89258a93523e00000000104ba63ff2116bafcd5434be00000000e243a53fef6f5097c5de5fbe00000000103da43fd97d5fe7d38d38be000000009c36a33f329613a47751eabd" +
      "000000008630a23f1e6f2d35d65a56be00000000cc2aa13fb79e4477c7d550be000000006e25a03f78da78742447403e00000000dc409e3f7fef9cf50a9d53be0000000090379c3f3cd41115c8c2533e" +
      "00000000002f9a3f3cff8b9be1b343be000000002427983fa5221eadbdf0463e000000000020963f56930d13a05b473e000000009419943f83f8868f0b3d51be00000000dc13923fc80d4d91354353be" +
      "00000000d80e903fe7e5732d75ba22be0000000010158c3f0ed7b7c55d9c593e00000000e00d883f7e85278ac8283dbe000000001008843f287376da3d1b533e00000000b003803ff3caba77e3045fbe" +
      "000000005001783f20074bdfff8b5a3e0000000040fc6f3f718ec43499cd3fbe00000000c0f65f3faf18d21aa7784cbe0000000000000000000000000000008000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "00000000f8ffffff00000000ffffffff000000000000f03f000000000000703bbfbc5afa1a0bf03f719f60a7b2f684bc3533fba93d16f03fb7cdb89a29619b3c81023b146821f03fb64ec50f31bf82bc" +
      "6180773e9a2cf03f5d085b53839071bcccbb112ed437f03f1ae1adee1168653c857f6ee81543f03f6ec977191ca390bcb154f6725f4ef03f8cd0a03a79c3843c748515d3b059f03f65b475a4e2738d3c" +
      "891f3c0e0a65f03f97c399577bcb95bcdef6dd296b70f03f273cb1e2df918cbc36a8722bd47bf03f008745543423833cc89b75184587f03fff84b24bbe86613ce00766f6bd92f03fd13f0a80638096bc" +
      "83f3c6ca3e9ef03f366131187848913c19391f9bc7a9f03f381d3d876cd1853c0f89f96c58b5f03f0b61dc4a2ea6983c856ce445f1c0f03fef1cd20689f9943cf747722b92ccf03f714fe216dc1e903c" +
      "ec5d39233bd8f03f6a313fe44dc19bbca2d1d332ece3f03f527bc527173a403cc5a9df5fa5eff03f1b0254bcb99d94bc1bd3feaf66fbf03f7bbd4ec4ed9b6bbc3e23d7283007f13fd5fd9216eb468d3c" +
      "515b12d00113f13f3a9b443910c596bcb62a5eabdb1ef13f72fb03f754a49cbccc316cc0bd2af13fc7a56cb314b551bcab04f214a836f13ff0dc48ba8f1067bce02da9ae9a42f13f9e36f19abf2f93bc" +
      "2e314f93954ef13fab44bf39e8918bbc518ea5c8985af13f0aabeeb96a40823cc2c37154a466f13f321aea823bf2583c7b517d3cb872f13f768ad7b9419081bcc0bb9586d47ef13f645aace23f9e703c" +
      "ea8d8c38f98af13f6c0f97d1231091bc2f5d37582697f13f087ef185ddaa943c75cb6feb5ba3f13fe468497b4c5b8e3c1c8a13f899aff13f8092b6a485bf973cd45c0484e0bbf13f07f62e35865399bc" +
      "6b1c28952fc8f13fc9f810807709903caab9683187d4f13f3c64a2006e019e3c2740b45ee7e0f13fdeb68c08d8fd96bc1dd9fc2250edf13f8cb77b0298df91bc4dce3884c1f9f13f5caf97a024f59bbc" +
      "d68c62883b06f23f95844a8175c78d3c19a87835be12f23fc9aafc2c2d59933c96dc7d91491ff23feea594947ea9823cd11279a2dd2bf23f9fd67755fb348d3c3862756e7a38f23f7305c7b67eb0993c" +
      "0a1482fb1f45f23f96a91c91cccf8a3c3fa6b24fce51f23fa4f4f4be55c18a3c75ce1e71855ef23f2c1bc34aa2e1933cdd7ce265456bf23fd9e9409933bd823c29df1d340e78f23f6ce7f9057c069e3c" +
      "8163f5e1df84f23f7e0d3f8c3a4c9abc70bb9175ba91f23fbd1c402872cc82bce1de1ff59d9ef23f5512adafe812863c130fd1668aabf23fa7901619435799bc90d9dad07fb8f23fa41a38d6dc0a41bc" +
      "2f1b77397ec5f23f2451eba6450195bc0b03e4a685d2f23fd541db544702903c8915641f96dff23f98e1bcfbcf169d3c562f3ea9afecf23f8323d5450fca713c6b88bd4ad2f9f23f93da2b53553c65bc" +
      "15b7310afe06f33fe48231d26af4863cfdb2eeed3214f33fd1fcf3f3a359893c31d84cfc7021f33f7c04188ee79c8a3c32eaa83bb82ef33f18f3b43ce8459cbcff1664b2083cf33fa65936842127933c" +
      "2dfae3666249f33fa4810893755a83bcf19f925fc556f33f28464e5cee5c8bbc3b88dea23164f33f5eb86ca044318cbccba93a37a771f33fe2ea42bfea3a96bc4a751e23267ff33f3cb2ce9ecaf599bc" +
      "66d8056dae8cf33fbd04993c8d959ebcef40711b409af33f34298efca5a999bcf79fe534dba7f33fe3f561d636e475bcf46cecbf7fb5f33f18ff6fe2664c953ce5a813c32dc3f33fc3295d37f8ff9ebc" +
      "73e1ed44e5d0f33f714c288cd0e87f3c2234124ca6def33fbc9ef01109da8a3c75511cdf70ecf33fca9b8c7b63f68abc1c80ac0445faf33ff3f956f923d097bc24a067c32208f43f48d0f4b6f8dd8b3c" +
      "2a2ef7210a16f43f7892301c69f35ebc8a460927fb23f43fdd14b3c02d4698bc97a850d9f531f43f99795fe3ddc781bcd4b9843ffa3ff43f03c00497be80883c2d896160084ef43fd080ef047a9b483c" +
      "32d2a742205cf43f8e1ffb82196468bc57001ded416af43f768a64d14b949c3c37328b666d78f43f335744edf0209cbcd03cc1b5a286f43ff06290b6a3c1733cd2ae92e1e194f43fa09e495e89b283bc" +
      "ded3d7f02aa3f43f56bed1f362cb993cd7b76dea7db1f43ff097287fb82581bc272a36d5dabff43fe242ecaf97437d3c14c117b841cef43f5dbd0a69295e903c0dddfd99b2dcf43f33786abcdbec983c" +
      "ffabd8812debf43f527a5d2e7d2595bca72c9d76b2f9f43fe35759d209b394bcee31457f4108f53f5f46b7499b247a3c4266cfa2da16f53fef93bd6985768fbcef4e3fe87d25f53f71efef438d997cbc" +
      "824f9d562b34f53fad3cb11dbe7a80bc27adf6f4e242f53f7e5f2d196d92873c0f925dcaa451f53f9be5edef9c688dbcd210e9dd7060f53ff0eb8e166efb90bcda27b536476ff53fad931d012cbb993c" +
      "cfc4e2db277ef53fc4b9578a8cb990bcfdc797d4128df53fe81d9a5be195823ccc07ff27089cf53f0fe667e4cee297bc295448dd07abf53fad4746054c32963c037aa8fb11baf53f1a3e234ca1779bbc" +
      "b746598a26c9f53fa28669811b4b3c3c938b999045d8f53f4356b4a8a7d69cbc4821ad156fe7f53f5ee68030f9a69b3c71ebdc20a3f6f53f92cfcde3ddea89bc09dc76b9e105f63f47de569b42e293bc" +
      "f4f6cde62a15f63f274cb84a3e4b9e3c85553ab07e24f63f97b4407ec18393bcfd29191ddd33f63fe564b9be1047983c20c3cc344643f63f33899d753c488cbcb78fbcfeb952f63f093ea7c9d5e39abc" +
      "252255823862f63f341c598709b69bbcf63308c7c171f63f34616c5832878ebc73a94cd45581f63f653ef744ae38603c38959eb1f490f63f5d44eb9abd04883ccd3b7f669ea0f63f5664b21334dd9bbc" +
      "3e1775fa52b0f63f0e9d9a2cf5387a3cbfda0b7512c0f63f0d0bff67568972bc4576d4dddccff63f0973f1b6a97a9c3c2f1a653cb2dff63fab883c683abe6bbce53a599892eff63fb2c81a9e74b990bc" +
      "849451f97dfff63ff60e86250f3c88bc872ef466740ff73f5fa65ad444d6593c745fece8751ff73f997a8886476e81bc8ad0ea86822ff73f722cd62ca00a92bc7481a5489a3ff73f3cd5656cd9a890bc" +
      "fdcbd735bd4ff73f1c6e8a61fd47903cc9674256eb5ff73fd36d3157592490bc096eabb12470f73ff847911677789b3c3f5dde4f6980f73f2d16020ab866983cf61cac38b990f73f3eddaa62a849933c" +
      "8701eb7314a1f73f2f9904ee771584bcdbcf76097bb1f73f88dc6884b5eb9bbc32c13001edc1f73fd64d16d14c129f3cf086ff626ad2f73fb4b872fbdbbd913c624ecf36f3e2f73f7e7915ba025d703c" +
      "91c4918487f3f73fae1193cf117f80bc121a3e542704f83f2b976d62867c92bcd906d1add214f83f4d1d150d3764943c13ce4c998925f83fd83215d41d4c9dbcf741b91e4c36f83fd52bdf319a9b993c" +
      "adc723461a47f83ffbcd41a384d688bc215b9f17f457f83fd016b2f848a75bbced92449bd968f83fbaf6d49bf8c69fbc36a431d9ca79f83fbd47dbd2d7d2853c99668ad9c78af83f3ab57cf3c294993c" +
      "0f5878a4d09bf83f2a20754495539d3cdba02a42e5acf83f274b8656f1e9963c7817d6ba05bef83f6e4443fc5ecb9e3c8c44b51632cff83faae3e9325ed570bcd966085e6ae0f83fe6b2c96f4a1197bc" +
      "36771599aef1f83f6c97e3a213cc853c8a2c28d0fe02f93fd23ffe85ca92953cc6ff910b5b14f93f2425582e79d69dbce22faa53c325f93f7fdb39a65f4583bce5c5cdb03737f93fbc7eb581c75f67bc" +
      "e5985f2bb848f93f992d7d79d6c38dbc0f52c8cb445af93f39f0a5967c4b76bcb370769add6bf93f96c8197f96a55bbc504ede9f827df93fd1851b7c5b189dbca2227ae4338ff93fec784ca2daab7c3c" +
      "ba07ca70f1a0f93f32e6ce91bd7391bc0dfe534dbbb2f93f18d5f64d4ed89dbc90f0a38291c4f93fbef271b0467c7c3cd5b84b1974d6f93f3382dda3be1695bc2323e31963e8f93f6e4ce678ca24783c" +
      "9ef2078d5efaf93fcefaf1aacea984bc65e55d7b660cfa3f33d51c5d495993bcbbb88eed7a1efa3f0ee78bee18669c3c332d4aec9b30fa3fab36dc7d5c30963cd80a4680c942fa3f20b19f5880a79abc" +
      "5d253eb20355fa3fe1418ddb6e2f9dbc5260f48a4a67fa3f66036730560f653c58b330139e79fa3fc763c5ca7ecb9b3c592ec153fe8bfa3fa915bab267f894bcbffd79556b9efa3f31fdf70ec9fa903c" +
      "ba6e3521e5b0fa3f4545e9da319c883c7af3d3bf6bc3fa3fd06ce7ca34928fbc74273c3affd5fa3fe5b8b1b63bef973cadd35a999fe8fa3f81cc5d34cda1973cfff222e64cfbfa3fcd5e310ffcb294bc" +
      "66b68d29070efb3f25e4804cf5de9bbc52899a6cce20fb3fcc56074a02dd943cfb154fb8a233fb3f08d784305e8062bcb149b7158446fb3f907cdfe93d767fbc3a59e58d7259fb3fe36dbabbdf719cbc" +
      "2ac5f1296e6cfb3f6e3f8852f3a8923c475efbf2767ffb3f3bac547e4f5875bce44927f28c92fb3fc665cb5416729bbc4a06a130b0a5fb3f2e29540ed3fc9ebc1f6f9ab7e0b8fb3f056269c9d1523fbc" +
      "d2c14b901eccfb3f849e2d7ad03d823c07a2f3c369dffb3f535bea6023263cbc091ed75bc2f2fb3f739c6b3fcafd9ebc3db341612806fc3f34cafba15a8a8dbc9c5285dd9b19fc3fdd4850896510813c" +
      "2c65fad91c2dfc3fd7a5c81716e596bc7ad0ff5fab40fc3f0ac683e037459b3c22fbfa784754fc3fafb59324072f913c4bd1572ef167fc3fad3c48ff4d88923c33c98889a87bfc3f595525bebb768ebc" +
      "b5e706946d8ffc3f445c8048bcac713cdbc4515740a3fc3ff5080dd1bef287bc6990efdc20b7fc3fdb49e9d1cb03753c75166d2e0fcbfc3f929000860f227dbcfac35d550bdffc3f729d82533bd88dbc" +
      "74ab5b5b15f3fc3f57ff6db8e9089abc7c89074a2d07fd3f9c7a794337bc9cbc68c9082b531bfd3fee369a213656953cf2890d08872ffd3f78859d717b489dbcd6a1caeac843fd3f14165abf53db933c" +
      "87a4fbdc1858fd3f07375bd702ed823cd3e662e8766cfd3fa065814a7ae85f3c9883c916e380fd3fe8dfed8bc11e91bc7560ff715d95fd3fbef69abb2d059a3c8532db03e6a9fd3f32b56d6900239c3c" +
      "15833ad67cbefd3fe48b6b92f1769bbc60b401f321d3fd3fc318f07857da923c58061c64d5e7fd3f8fba798e52a59cbc5f9b7b3397fcfd3f5c4b184fcda591bc177d196b6711fe3f447f5cbd29b572bc" +
      "29a1f5144626fe3f96147a8127b697bc12ee163b333bfe3f8bc6fd31a4f499bcf63f8be72e50fe3f8fcca980899e833c766d67243965fe3f35b72275f83f86bc834cc7fb517afe3fe28d0cca22d5923c" +
      "40b7cd77798ffe3fb154b080940891bcda90a4a2afa4fe3f93289c17239c9ebc6eca7c86f4b9fe3ff2e493222f83943cf1678e2d48cffe3f8cad11b4f3939cbc108518a2aae4fe3f8d5687a48dc6913c" +
      "275a61ee1bfafe3fb0b6a486f4c79d3c2a41b61c9c0fff3f451d1865002293bc97ba6b372b25ff3f438e0dbfa5a1933c7472dd48c93aff3fde37d83e5a5a79bc40456e5b7650ff3f8ba1d82de1d3993c" +
      "f84488793266ff3f3e3439357ba39f3c14be9cadfd7bff3f0a3506d012bb9dbc893c2402d891ff3f89f679a7a82e61bcd8909e81c1a7ff3f1e93a5f35348873c14d59236babdff3fb68e0915736779bc" +
      "f1718f2bc2d3ff3fe779659674eb623cd9232a6bd9e9ff3fe3fd427403a6743c000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
      "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000031678ae77fd8553fc0a004d7086bac3f" +
      "774eba6fabb2833f8fc582ffbdbfce3fef39fafe422ee63f000000000000000000000000001ad6bf00000000e1ab5dbf000000f8ffffffff0000000000f8ffff000000f8ffffffff000000f8ffffffff" +
      "ef39fafe422ee63fef39fafe422ee6bf000000000000e03f000000000000e03f0000601a61b4903d0000601a61b4903d34c756a5e31dc73e1aa0011aa001fa3e00000000000000000000000000000000" +
      "0000000000000000000000000000f03f316d6d172eb973bf2cb429bca617b93f000000e018273ebc000000000000f03ffb69140106ad93bf0ba6693cb8f8c83f000000c0196d62bc000000000000f03f" +
      "5a229d93ea0ba6bf069fd52e0694d23f000000a08dd275bc000000000000f03fcf956b86a17cb3bf63a9aea6e27dd83f000000e0ed2c67bc000000000000f03f7912fa73683abebf3bf606385d2bde3f" +
      "00000020890d5e3c000000000000f03f7479c55b6792c5bfc868ae393bc7e13f00000020dd258b3c000000000000f03ffda2ab53fe0dcdbfd61d0925f34ce43f000000206a07683c000000000000f03f" +
      "32effc997982ca3fcd3b7f669ea0e63f0000002034dd8bbc000000000000e03f58772494cc33c13f4117156b80bce83f00000020e1c582bc000000000000e03f878ce69ab373ac3fa3a10e29669bea3f" +
      "000000e030f6393c000000000000e03f4e9c907f2c4a9dbfb1bd80f1b238ec3f00000080b1e076bc000000000000e03f755a45657508bebf468d32cf6b90ed3f00000020e657743c000000000000e03f" +
      "2df8ac7631a0a43fda2dc656419fee3f000000e0b160873c000000000000d03fd567590e1f1dacbfb05cf7cf9762ef3f000000201762753c000000000000d03f502f590f65a19bbf2625d1a38dd8ef3f" +
      "00000040f67d88bc000000000000c03f0000000000000000000000000000f03f00000000000000000000000000000000502f590f65a19b3f2625d1a38dd8ef3f00000040f67d88bc000000000000c0bf" +
      "d567590e1f1dac3fb05cf7cf9762ef3f000000201762753c000000000000d0bf2df8ac7631a0a4bfda2dc656419fee3f000000e0b160873c000000000000d0bf755a45657508be3f468d32cf6b90ed3f" +
      "00000020e657743c000000000000e0bf4e9c907f2c4a9d3fb1bd80f1b238ec3f00000080b1e076bc000000000000e0bf878ce69ab373acbfa3a10e29669bea3f000000e030f6393c000000000000e0bf" +
      "58772494cc33c1bf4117156b80bce83f00000020e1c582bc000000000000e0bf32effc997982cabfcd3b7f669ea0e63f0000002034dd8bbc000000000000e0bffda2ab53fe0dcd3fd61d0925f34ce43f" +
      "000000206a07683c000000000000f0bf7479c55b6792c53fc868ae393bc7e13f00000020dd258b3c000000000000f0bf7912fa73683abe3f3bf606385d2bde3f00000020890d5e3c000000000000f0bf" +
      "cf956b86a17cb33f63a9aea6e27dd83f000000e0ed2c67bc000000000000f0bf5a229d93ea0ba63f069fd52e0694d23f000000a08dd275bc000000000000f0bffb69140106ad933f0ba6693cb8f8c83f" +
      "000000c0196d62bc000000000000f0bf316d6d172eb9733f2cb429bca617b93f000000e018273ebc000000000000f0bf000000000000000000000000000000000000000000000000000000000000f0bf" +
      "316d6d172eb9733f2cb429bca617b9bf000000e018273e3c000000000000f0bffb69140106ad933f0ba6693cb8f8c8bf000000c0196d623c000000000000f0bf5a229d93ea0ba63f069fd52e0694d2bf" +
      "000000a08dd2753c000000000000f0bfcf956b86a17cb33f63a9aea6e27dd8bf000000e0ed2c673c000000000000f0bf7912fa73683abe3f3bf606385d2bdebf00000020890d5ebc000000000000f0bf" +
      "7479c55b6792c53fc868ae393bc7e1bf00000020dd258bbc000000000000f0bffda2ab53fe0dcd3fd61d0925f34ce4bf000000206a0768bc000000000000f0bf32effc997982cabfcd3b7f669ea0e6bf" +
      "0000002034dd8b3c000000000000e0bf58772494cc33c1bf4117156b80bce8bf00000020e1c5823c000000000000e0bf878ce69ab373acbfa3a10e29669beabf000000e030f639bc000000000000e0bf" +
      "4e9c907f2c4a9d3fb1bd80f1b238ecbf00000080b1e0763c000000000000e0bf755a45657508be3f468d32cf6b90edbf00000020e65774bc000000000000e0bf2df8ac7631a0a4bfda2dc656419feebf" +
      "000000e0b16087bc000000000000d0bfd567590e1f1dac3fb05cf7cf9762efbf00000020176275bc000000000000d0bf502f590f65a19b3f2625d1a38dd8efbf00000040f67d883c000000000000c0bf" +
      "0000000000000000000000000000f0bf00000000000000000000000000000000502f590f65a19bbf2625d1a38dd8efbf00000040f67d883c000000000000c03fd567590e1f1dacbfb05cf7cf9762efbf" +
      "00000020176275bc000000000000d03f2df8ac7631a0a43fda2dc656419feebf000000e0b16087bc000000000000d03f755a45657508bebf468d32cf6b90edbf00000020e65774bc000000000000e03f" +
      "4e9c907f2c4a9dbfb1bd80f1b238ecbf00000080b1e0763c000000000000e03f878ce69ab373ac3fa3a10e29669beabf000000e030f639bc000000000000e03f58772494cc33c13f4117156b80bce8bf" +
      "00000020e1c5823c000000000000e03f32effc997982ca3fcd3b7f669ea0e6bf0000002034dd8b3c000000000000e03ffda2ab53fe0dcdbfd61d0925f34ce4bf000000206a0768bc000000000000f03f" +
      "7479c55b6792c5bfc868ae393bc7e1bf00000020dd258bbc000000000000f03f7912fa73683abebf3bf606385d2bdebf00000020890d5ebc000000000000f03fcf956b86a17cb3bf63a9aea6e27dd8bf" +
      "000000e0ed2c673c000000000000f03f5a229d93ea0ba6bf069fd52e0694d2bf000000a08dd2753c000000000000f03ffb69140106ad93bf0ba6693cb8f8c8bf000000c0196d623c000000000000f03f" +
      "316d6d172eb973bf2cb429bca617b9bf000000e018273e3c000000000000f03f111111111111813f555555555555a53f1aa0011aa0012abf176cc1166cc156bf555555555555c5bf000000000000e0bf" +
      "00000000000000006e83f9a22915444ed15727fcc0dd34f5999562db4190433cab6351fe61c5bbde3a6e24b7e0d24d42ea2e49061c92d1091ceb1dfe3ea729b1f53582e88444bb2e26709ce9417e5fb4" +
      "39d69139f43953838b5f849c3b28f9bdff97f81f0f9805de8b112fef1f6d0a5acf7e366db709cb27663f464f2dea5f9ec7ba27757bf1e5ebf739073dea92528ab15ffb6b085d8d1f46300356ab6b7bfc" +
      "21bccff000000000000000000000000000000040fb21e93f999846182d44643e83c8c96d305f244000000000000000000000000000003843000000000000000000000000000000800000000000000000" +
      "7370032e8a19633b0000000000000000ffffffffffffef3f000000000000000000000000000060430000000000000000000000000000803c000000000000000000004054fb21b93f0000000000000000" +
      "00000000000000800000000000000000000000000000e03f000000000000e03f0000601a61b4903d0000601a61b4903d34c756a5e31dc73e1aa0011aa001fa3e00000000000000000000000000000000" +
      "0000000000000000000000000000f03f316d6d172eb973bf2cb429bca617b93f000000e018273ebc000000000000f03ffb69140106ad93bf0ba6693cb8f8c83f000000c0196d62bc000000000000f03f" +
      "5a229d93ea0ba6bf069fd52e0694d23f000000a08dd275bc000000000000f03fcf956b86a17cb3bf63a9aea6e27dd83f000000e0ed2c67bc000000000000f03f7912fa73683abebf3bf606385d2bde3f" +
      "00000020890d5e3c000000000000f03f7479c55b6792c5bfc868ae393bc7e13f00000020dd258b3c000000000000f03ffda2ab53fe0dcdbfd61d0925f34ce43f000000206a07683c000000000000f03f" +
      "32effc997982ca3fcd3b7f669ea0e63f0000002034dd8bbc000000000000e03f58772494cc33c13f4117156b80bce83f00000020e1c582bc000000000000e03f878ce69ab373ac3fa3a10e29669bea3f" +
      "000000e030f6393c000000000000e03f4e9c907f2c4a9dbfb1bd80f1b238ec3f00000080b1e076bc000000000000e03f755a45657508bebf468d32cf6b90ed3f00000020e657743c000000000000e03f" +
      "2df8ac7631a0a43fda2dc656419fee3f000000e0b160873c000000000000d03fd567590e1f1dacbfb05cf7cf9762ef3f000000201762753c000000000000d03f502f590f65a19bbf2625d1a38dd8ef3f" +
      "00000040f67d88bc000000000000c03f0000000000000000000000000000f03f00000000000000000000000000000000502f590f65a19b3f2625d1a38dd8ef3f00000040f67d88bc000000000000c0bf" +
      "d567590e1f1dac3fb05cf7cf9762ef3f000000201762753c000000000000d0bf2df8ac7631a0a4bfda2dc656419fee3f000000e0b160873c000000000000d0bf755a45657508be3f468d32cf6b90ed3f" +
      "00000020e657743c000000000000e0bf4e9c907f2c4a9d3fb1bd80f1b238ec3f00000080b1e076bc000000000000e0bf878ce69ab373acbfa3a10e29669bea3f000000e030f6393c000000000000e0bf" +
      "58772494cc33c1bf4117156b80bce83f00000020e1c582bc000000000000e0bf32effc997982cabfcd3b7f669ea0e63f0000002034dd8bbc000000000000e0bffda2ab53fe0dcd3fd61d0925f34ce43f" +
      "000000206a07683c000000000000f0bf7479c55b6792c53fc868ae393bc7e13f00000020dd258b3c000000000000f0bf7912fa73683abe3f3bf606385d2bde3f00000020890d5e3c000000000000f0bf" +
      "cf956b86a17cb33f63a9aea6e27dd83f000000e0ed2c67bc000000000000f0bf5a229d93ea0ba63f069fd52e0694d23f000000a08dd275bc000000000000f0bffb69140106ad933f0ba6693cb8f8c83f" +
      "000000c0196d62bc000000000000f0bf316d6d172eb9733f2cb429bca617b93f000000e018273ebc000000000000f0bf000000000000000000000000000000000000000000000000000000000000f0bf" +
      "316d6d172eb9733f2cb429bca617b9bf000000e018273e3c000000000000f0bffb69140106ad933f0ba6693cb8f8c8bf000000c0196d623c000000000000f0bf5a229d93ea0ba63f069fd52e0694d2bf" +
      "000000a08dd2753c000000000000f0bfcf956b86a17cb33f63a9aea6e27dd8bf000000e0ed2c673c000000000000f0bf7912fa73683abe3f3bf606385d2bdebf00000020890d5ebc000000000000f0bf" +
      "7479c55b6792c53fc868ae393bc7e1bf00000020dd258bbc000000000000f0bffda2ab53fe0dcd3fd61d0925f34ce4bf000000206a0768bc000000000000f0bf32effc997982cabfcd3b7f669ea0e6bf" +
      "0000002034dd8b3c000000000000e0bf58772494cc33c1bf4117156b80bce8bf00000020e1c5823c000000000000e0bf878ce69ab373acbfa3a10e29669beabf000000e030f639bc000000000000e0bf" +
      "4e9c907f2c4a9d3fb1bd80f1b238ecbf00000080b1e0763c000000000000e0bf755a45657508be3f468d32cf6b90edbf00000020e65774bc000000000000e0bf2df8ac7631a0a4bfda2dc656419feebf" +
      "000000e0b16087bc000000000000d0bfd567590e1f1dac3fb05cf7cf9762efbf00000020176275bc000000000000d0bf502f590f65a19b3f2625d1a38dd8efbf00000040f67d883c000000000000c0bf" +
      "0000000000000000000000000000f0bf00000000000000000000000000000000502f590f65a19bbf2625d1a38dd8efbf00000040f67d883c000000000000c03fd567590e1f1dacbfb05cf7cf9762efbf" +
      "00000020176275bc000000000000d03f2df8ac7631a0a43fda2dc656419feebf000000e0b16087bc000000000000d03f755a45657508bebf468d32cf6b90edbf00000020e65774bc000000000000e03f" +
      "4e9c907f2c4a9dbfb1bd80f1b238ecbf00000080b1e0763c000000000000e03f878ce69ab373ac3fa3a10e29669beabf000000e030f639bc000000000000e03f58772494cc33c13f4117156b80bce8bf" +
      "00000020e1c5823c000000000000e03f32effc997982ca3fcd3b7f669ea0e6bf0000002034dd8b3c000000000000e03ffda2ab53fe0dcdbfd61d0925f34ce4bf000000206a0768bc000000000000f03f" +
      "7479c55b6792c5bfc868ae393bc7e1bf00000020dd258bbc000000000000f03f7912fa73683abebf3bf606385d2bdebf00000020890d5ebc000000000000f03fcf956b86a17cb3bf63a9aea6e27dd8bf" +
      "000000e0ed2c673c000000000000f03f5a229d93ea0ba6bf069fd52e0694d2bf000000a08dd2753c000000000000f03ffb69140106ad93bf0ba6693cb8f8c8bf000000c0196d623c000000000000f03f" +
      "316d6d172eb973bf2cb429bca617b9bf000000e018273e3c000000000000f03f111111111111813f555555555555a53f1aa0011aa0012abf176cc1166cc156bf555555555555c5bf000000000000e0bf" +
      "00000000000000006e83f9a22915444ed15727fcc0dd34f5999562db4190433cab6351fe61c5bbde3a6e24b7e0d24d42ea2e49061c92d1091ceb1dfe3ea729b1f53582e88444bb2e26709ce9417e5fb4" +
      "39d69139f43953838b5f849c3b28f9bdff97f81f0f9805de8b112fef1f6d0a5acf7e366db709cb27663f464f2dea5f9ec7ba27757bf1e5ebf739073dea92528ab15ffb6b085d8d1f46300356ab6b7bfc" +
      "21bccff000000000000000000000000000000040fb21e93f999846182d44643e83c8c96d305f244000000000000000000000000000000080000000000000000000004054fb21b93f0000000000000000" +
      "7370032e8a19633b0000000000000000000000000000f03f000000000000000000000000000000800000000000000000000000000000e03f000000000000e03f0000000000003040000000000000f03f" +
      "0000000000000080000000000000008083c8c96d305fe43f83c8c96d305f244000404454fb21b93f00004454fb21b93f00406767b9e732bd00004c4c238c463d4a340737e0a2a83a457370032e8ae93a" +
      "00000000000000000000000000000000fa102c88f464963f0000000000000000000000000000000000000000000000003dc2e655e326823f555555555555d53f00000000000000000000000000000000" +
      "e07d150e3d6d6d3f111111111111c13f00000000000000000000000000000000e3752b4536da573f1cbaa11bbaa1ab3f00000000000000000000000000000000000000000000f03f0000000000000000" +
      "000000000000000000000000000000009b5f434e833f953f0000000000000000468e6e3cea749b3f000000000000000011755bda63ad853f9b0b23dc5875b93f8837cb260813883f8549fc76c92ad63f" +
      "ba08bb77857c753f217524b61e38b13f0c172259954e753f2d484687837fc23f305b051191e3643f2063663e09e6a33fe3dae90ddf01633f06ca1d1faea8af3fa22d5b8cbb36b93fa5f7884e057d583c" +
      "000000000000f03fd95d93a8e2dd833f00000000000000000000000000000000a39e275a0734aa3f0000000000000000fa652d435301a73f000000000000000002461a89ef039d3ff8a52cd6d977ca3f" +
      "28465fb365a2973ffa58324351cfd83f09d98fb5e3888f3fea1c770154b1c23f8e2f56f3578f883f23a728c00f37c73ff0f9b7204cf4803fe9684321aadfb63f63188928b6b4793ff0bb2d178ecbb63f" +
      "583155e0f575c93f14e83f59d3f52e3c000000000000f03f50c5de030342a43f000000000000000000000000000000003e531493c58ebb3f0000000000000000d036aa09f4d3b63f0000000000000000" +
      "fd27b4dc5039b13fbbb07ad85e33d53fa5e80ace82b3ab3f2631147941badd3fd4282b5ff152a53f6d1af259ab15d03f957dc22284e9a03faac69fe16c57d03f50292c8f98489a3f2cf2b3c06294c53f" +
      "b8a483181cb6943f4086833fb80ec33fdc635c35086ad33f3d99ce1d4d706dbc000000000000f03f63ab822b928eb73f000000000000000000000000000000004270f35656fccc3f0000000000000000" +
      "513956aa2501c93f00000000000000005d7c0e3d3305c53f2e9bed9bd90edf3f7cc4e75f50f2c13fe525c196d9ede23fd8bb025a715cbe3f202c3686b708da3fed35444b42d3b93f9140494bbd11d93f" +
      "be5866b5c7e4b53f76fda29392c0d33f941727da1099b23f2bdf0333be89d13f32effc997982da3f67148cb62f8b703c000000000000f03f37430c9819f6c53f00000000000000000000000000000000" +
      "01e503cc0ff1df3f000000000000000045e8a4443bb6dd3f00000000000000009fad6837a472db3fca1cd03db9fde53f11281da6b272d93f0bad4556f977e93fabb313d0a38cd73f14f90bbf92f1e43f" +
      "30e7534d60d0d53f00908b3f3399e43f082fb8e22a32d43f35a83659e17ae23f9b1cc6b1fbb3d23f058647ef9e65e13fec340819b71ae13fea25b6cd4b568ebc000000000000f03fe31772b0f148d23f" +
      "00000000000000000000000000000000d0492c2b9cdef23f000000000000000098bc5526583ef33f0000000000000000a21f69ff2e97f33fbd6334e987edee3fa0100e07b2f5f33fa490d7f4100cf23f" +
      "a38e4ea01a54f43fd3cc6a389e36f13fdd662a2221b5f43f7e77a9221708f23f6e4aa0528f17f53f3100aadd3721f23f7cd44744017cf53f1d7f9c1e1193f23f90f9b72ab861e53ff17d9c20c5a8873c" +
      "000000000000f03fc6bc7041d892dc3f000000000000000000000000000000005a4dabc7245e084000000000000000005da73ee93d960b4000000000000000005af2a794e2370f40cb61624b84f9f53f" +
      "12d89d5ab0aa11401800c374a5f5fa3fe3e82c7f8bfe1340fa548efe3473fd3f8d610d670ca116405870b94d12e00040dd44df245f9c1940ce6e7d696e000340828b29834dfc1c40d690d419198c0540" +
      "5028e42a0043ea3fe6208e11b86d7abc0000000000000040b84533e326e5d4bf0000000000000000000000000000000066599665599621400000000000000000fa102c88f46426400000000000000000" +
      "2337cd8342832c4000000000000000403dc2e655e3263240555555555555054039194534961c3740abaaaaaaaaaa0a40e07d150e3d6d3d4011111111111111401f2038a7cebb4240065bb0055bb01540" +
      "e3752b4536da47401cbaa11bbaa11b40000000000000f03f00000000000000000000000000000040000000000000000000000000000000000000000000000000d3b8484ff9ea33bf0000000000000000" +
      "6f58f70ceab8203f0000000000000000118925d0f3ba0abfe99fe4238c5aabbf2e22532d150df63e51941621b272a13fbc4d25bbb5d3e1be8e3bf9dbdbc784bf0b63b4056433cd3ea7ad9aee2439743f" +
      "97824a79b9b7b7be97f715e0f5415dbf564a1ae4fb5da33e51a2c2e4aba2493f00e0f95ace49cebf1937748c60b81e3d0000000000000000cf63481b9482d73f000000000000f03f00000000f8ffffff" +
      "90d85a5320932bbf00000000000000001fdf8f011dd6163f0000000000000000bef15903e43901bf6d7c31a4177ea6bf0f2d678205b4eb3e1e621b2f5b459f3f38f2cc511753d5beacb937f4ee4b80bf" +
      "b5a291c793e9c03eb21d9a91c280703f0e5b6a33a248aabe5883260a43a455bfe478d9df1fb6943e587a76d70618433f0000ea2ae8bbc9bf61ea237769233abd0000000000000000ff9677df42e6d63f" +
      "000000000000f03f00000000f8ffffffce07ffb9781c23bf0000000000000000827151a5e0f00f3f0000000000000000bc4c0b799161f6bec6468a84c01aa2bffa3564b1ecd3e13e32a81a2aea719c3f" +
      "ef99d2fd1addc9beafba8d3f633379bfeac69f30d615b43e7104e6beba836b3f97a6a09411ae9dbeb3675c3e7bd04fbf3e3e8f9a75bd863ea4b7bea4b11e3d3f00c0cf29ce49c5bf589315bf337b39bd" +
      "00000000000000006cee1f87f066d63f000000000000f03f00000000f8ffffff56a5987d58391abf000000000000000001dc889dc204073f00000000000000002b2a74734a05edbe87458458132a9cbf" +
      "798a685526a3d73ed6f133eef4489a3f8898dca83989bfbeb8b5d4aa46f772bfa1ef0291828fa83ecf29bcda2882673fb8af899256f490beedb41f74a3f346bf63667fa9bfb4793e3fff89ca70db363f" +
      "00a0a2a813eec0bfe14ba23d9f8b33bd0000000000000000696ccd11fd01d63f000000000000f03f00000000f8ffffff974b151a016b11bf00000000000000003076422dbf47013f0000000000000000" +
      "c82038b9d464e2be18bb6cbb8cab94bf924d8d888b56d03e7c0f73609bb1983f11fbb1e450f9b2be749fcf22cd216bbfa6f03f4a9e499f3ece832bfdd7aa643faf737b637c4883be1a5922e592c03fbf" +
      "bce858a1ae3a6e3efa2fe8e52f9d323f00a036d67f47b9bfbcd2c2c2f95e13bd000000000000000023b1fdf266b5d53f000000000000f03f00000000f8ffffff64cb1ac48d4405bf0000000000000000" +
      "6f3db0dbd27afb3e00000000000000002d96429ea5aed5beeff8792598238bbfd91e8a284114c83ec58d19b03a9a973f53e2df2fd37ca5be6f336657aa7c61bfc3440960d64e953ef8aae0a446c6623f" +
      "9cb28f6ba3e374be09044cdc52f933bf65e3ff9bec01633e449e86b866c52f3f0040e0e162ccb0bf7f906b01bc9c11bd0000000000000000fad8b9e6b37fd53f000000000000f03f00000000f8ffffff" +
      "a622af5dd729f4be000000000000000045a5bc067da2f73e00000000000000009ac111723e1cc4be3ed56e95f4e37abf720e75ee1b90c33ef543d49113f7963f6c1e6636096e93be81936f50e82251bf" +
      "3fd46dcbb941903effb29866c7b0613f2bf16b578a5a62bedce9a0e59d4923bfdd8403112c1c5b3eb63dd46899b82c3f00c0ca6e14c4a0bf8cd57dcd0f50133d0000000000000000fbc8a285e05fd53f" +
      "000000000000f03f00000000f8ffffff00000000000000000000000000000000be0ef72b8f6af63e0000000000000000000000000000000000000000000000007f2644d60528c23e176cc1166cc1963f" +
      "000000000000000000000000000000006291e0c4b26d8d3e671501bc6a56613f000000000000000000000000000000005c95791f4eda573e0bef349377bd2b3f00000000000000000000000000000000" +
      "0000000000000000555555555555d53f000000000000f03f00000000f8ffffffa622af5dd729f43e000000000000000045a5bc067da2f73e00000000000000009ac111723e1cc43e3ed56e95f4e37a3f" +
      "720e75ee1b90c33ef543d49113f7963f6c1e6636096e933e81936f50e822513f3fd46dcbb941903effb29866c7b0613f2bf16b578a5a623edce9a0e59d49233fdd8403112c1c5b3eb63dd46899b82c3f" +
      "00c0ca6e14c4a03f8cd57dcd0f5013bd0000000000000000fbc8a285e05fd53f000000000000f03f00000000f8ffffff64cb1ac48d44053f00000000000000006f3db0dbd27afb3e0000000000000000" +
      "2d96429ea5aed53eeff8792598238b3fd91e8a284114c83ec58d19b03a9a973f53e2df2fd37ca53e6f336657aa7c613fc3440960d64e953ef8aae0a446c6623f9cb28f6ba3e3743e09044cdc52f9333f" +
      "65e3ff9bec01633e449e86b866c52f3f0040e0e162ccb03f7f906b01bc9c113d0000000000000000fad8b9e6b37fd53f000000000000f03f00000000f8ffffff974b151a016b113f0000000000000000" +
      "3076422dbf47013f0000000000000000c82038b9d464e23e18bb6cbb8cab943f924d8d888b56d03e7c0f73609bb1983f11fbb1e450f9b23e749fcf22cd216b3fa6f03f4a9e499f3ece832bfdd7aa643f" +
      "af737b637c48833e1a5922e592c03f3fbce858a1ae3a6e3efa2fe8e52f9d323f00a036d67f47b93fbcd2c2c2f95e133d000000000000000023b1fdf266b5d53f000000000000f03f00000000f8ffffff" +
      "56a5987d58391a3f000000000000000001dc889dc204073f00000000000000002b2a74734a05ed3e87458458132a9c3f798a685526a3d73ed6f133eef4489a3f8898dca83989bf3eb8b5d4aa46f7723f" +
      "a1ef0291828fa83ecf29bcda2882673fb8af899256f4903eedb41f74a3f3463f63667fa9bfb4793e3fff89ca70db363f00a0a2a813eec03fe14ba23d9f8b333d0000000000000000696ccd11fd01d63f" +
      "000000000000f03f00000000f8ffffffce07ffb9781c233f0000000000000000827151a5e0f00f3f0000000000000000bc4c0b799161f63ec6468a84c01aa23ffa3564b1ecd3e13e32a81a2aea719c3f" +
      "ef99d2fd1addc93eafba8d3f6333793feac69f30d615b43e7104e6beba836b3f97a6a09411ae9d3eb3675c3e7bd04f3f3e3e8f9a75bd863ea4b7bea4b11e3d3f00c0cf29ce49c53f589315bf337b393d" +
      "00000000000000006cee1f87f066d63f000000000000f03f00000000f8ffffff90d85a5320932b3f00000000000000001fdf8f011dd6163f0000000000000000bef15903e439013f6d7c31a4177ea63f" +
      "0f2d678205b4eb3e1e621b2f5b459f3f38f2cc511753d53eacb937f4ee4b803fb5a291c793e9c03eb21d9a91c280703f0e5b6a33a248aa3e5883260a43a4553fe478d9df1fb6943e587a76d70618433f" +
      "0000ea2ae8bbc93f61ea237769233a3d0000000000000000ff9677df42e6d63f000000000000f03f00000000f8ffffffd3b8484ff9ea333f00000000000000006f58f70ceab8203f0000000000000000" +
      "118925d0f3ba0a3fe99fe4238c5aab3f2e22532d150df63e51941621b272a13fbc4d25bbb5d3e13e8e3bf9dbdbc7843f0b63b4056433cd3ea7ad9aee2439743f97824a79b9b7b73e97f715e0f5415d3f" +
      "564a1ae4fb5da33e51a2c2e4aba2493f00e0f95ace49ce3f1937748c60b81ebd0000000000000000cf63481b9482d73f000000000000f03f00000000f8ffffff66599665599621c00000000000000000" +
      "fa102c88f464264000000000000000002337cd8342832cc000000000000000c03dc2e655e3263240555555555555054039194534961c37c0abaaaaaaaaaa0ac0e07d150e3d6d3d401111111111111140" +
      "1f2038a7cebb42c0065bb0055bb015c0e3752b4536da47401cbaa11bbaa11b40000000000000f0bf00000000000000000000000000000040000000000000000000000000000000000000000000000000" +
      "5a4dabc7245e08c000000000000000005da73ee93d960b4000000000000000005af2a794e2370fc0cb61624b84f9f5bf12d89d5ab0aa11401800c374a5f5fa3fe3e82c7f8bfe13c0fa548efe3473fdbf" +
      "8d610d670ca116405870b94d12e00040dd44df245f9c19c0ce6e7d696e0003c0828b29834dfc1c40d690d419198c05405028e42a0043eabfe6208e11b86d7a3c0000000000000040b84533e326e5d4bf" +
      "00000000000000000000000000000000d0492c2b9cdef2bf000000000000000098bc5526583ef33f0000000000000000a21f69ff2e97f3bfbd6334e987edeebfa0100e07b2f5f33fa490d7f4100cf23f" +
      "a38e4ea01a54f4bfd3cc6a389e36f1bfdd662a2221b5f43f7e77a9221708f23f6e4aa0528f17f5bf3100aadd3721f2bf7cd44744017cf53f1d7f9c1e1193f23f90f9b72ab861e5bff17d9c20c5a887bc" +
      "000000000000f03fc6bc7041d892dc3f0000000000000000000000000000000001e503cc0ff1dfbf000000000000000045e8a4443bb6dd3f00000000000000009fad6837a472dbbfca1cd03db9fde5bf" +
      "11281da6b272d93f0bad4556f977e93fabb313d0a38cd7bf14f90bbf92f1e4bf30e7534d60d0d53f00908b3f3399e43f082fb8e22a32d4bf35a83659e17ae2bf9b1cc6b1fbb3d23f058647ef9e65e13f" +
      "ec340819b71ae1bfea25b6cd4b568e3c000000000000f03fe31772b0f148d23f000000000000000000000000000000004270f35656fcccbf0000000000000000513956aa2501c93f0000000000000000" +
      "5d7c0e3d3305c5bf2e9bed9bd90edfbf7cc4e75f50f2c13fe525c196d9ede23fd8bb025a715cbebf202c3686b708dabfed35444b42d3b93f9140494bbd11d93fbe5866b5c7e4b5bf76fda29392c0d3bf" +
      "941727da1099b23f2bdf0333be89d13f32effc997982dabf67148cb62f8b70bc000000000000f03f37430c9819f6c53f000000000000000000000000000000003e531493c58ebbbf0000000000000000" +
      "d036aa09f4d3b63f0000000000000000fd27b4dc5039b1bfbbb07ad85e33d5bfa5e80ace82b3ab3f2631147941badd3fd4282b5ff152a5bf6d1af259ab15d0bf957dc22284e9a03faac69fe16c57d03f" +
      "50292c8f98489abf2cf2b3c06294c5bfb8a483181cb6943f4086833fb80ec33fdc635c35086ad3bf3d99ce1d4d706d3c000000000000f03f63ab822b928eb73f00000000000000000000000000000000" +
      "a39e275a0734aabf0000000000000000fa652d435301a73f000000000000000002461a89ef039dbff8a52cd6d977cabf28465fb365a2973ffa58324351cfd83f09d98fb5e3888fbfea1c770154b1c2bf" +
      "8e2f56f3578f883f23a728c00f37c73ff0f9b7204cf480bfe9684321aadfb6bf63188928b6b4793ff0bb2d178ecbb63f583155e0f575c9bf14e83f59d3f52ebc000000000000f03f50c5de030342a43f" +
      "000000000000000000000000000000009b5f434e833f95bf0000000000000000468e6e3cea749b3f000000000000000011755bda63ad85bf9b0b23dc5875b9bf8837cb260813883f8549fc76c92ad63f" +
      "ba08bb77857c75bf217524b61e38b1bf0c172259954e753f2d484687837fc23f305b051191e364bf2063663e09e6a3bfe3dae90ddf01633f06ca1d1faea8af3fa22d5b8cbb36b9bfa5f7884e057d58bc" +
      "000000000000f03fd95d93a8e2dd833f000000000000000000000000000000000000fcffffffffff0000000000000000774dfeb89a60823f0000000000000000437a84bfa064963f0000000000000000" +
      "abc8c452baa1ab3f0000000000000000462709111111c13f0000000000000000125655555555d53f000000000000000000000000000000006e83f9a22915444ed15727fcc0dd34f5999562db4190433c" +
      "ab6351fe61c5bbde3a6e24b7e0d24d42ea2e49061c92d1091ceb1dfe3ea729b1f53582e88444bb2e26709ce9417e5fb439d69139f43953838b5f849c3b28f9bdff97f81f0f9805de8b112fef1f6d0a5a" +
      "cf7e366db709cb27663f464f2dea5f9ec7ba27757bf1e5ebf739073dea92528ab15ffb6b085d8d1f46300356ab6b7bfc21bccff000000000000000000000000000000000fb21e93f26a611460b11853e" +
      "af336767b9e7323d0000000000000000000000000000f03f000000000000000000000000000060430000000000000000000000000000803c00000000000000000000000000000080");
  /** Bytes, the lowest one of each word first. */
  private static int[] numbers(String s) {
    int[] t = new int[s.length() / 8];
    for (int i = 0; i < s.length(); i++) t[i >> 3] |= Character.digit(s.charAt(i), 16) << ((i & 6) << 2 | (i & 1 ^ 1) << 2);
    return t;
  }
}
