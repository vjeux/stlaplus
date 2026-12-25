package stla.spec;

/** Runs code that the program has made. The Blood side is in runtime/sys.blood; in Java, a call ends with a LinkageError. */
final class Machine {
  /** What the runtime needs to know, as in java.lang.Fx. */
  @interface Fx { String value(); }
  /** Memory with this code; 0 where the system does not allow that. */
  @Fx("vm io") static native long code(byte[] code);
  @Fx("io") static native void free(long at, long n);
  /** Calls it with the addresses of the first elements of three arrays. */
  @Fx("vm io") static native int run(long at, long[] regs, long[] out, long[] table);
  /** The same, until all questions have an answer. */
  static int go(long at, long[] regs, long[] out, Terms terms, Code c) {
    int k, d = terms.dropped, n = 0; if (c.hold > 0) regs[c.hold] = 0;
    while ((k = run(at, regs, out, terms.table)) == 3) {
      terms.missed();
      // All answers are gone, and with them the numbers for pairs that the code still has: it begins again.
      if (terms.dropped != d) { d = terms.dropped; regs[c.hold] = 0; if (++n > 2) throw terms.much(); }
    }
    return k;
  }
}
