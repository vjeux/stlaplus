package stla.spec;

/** Runs code that the program has made. The Blood side is in runtime/sys.blood; in Java, a call ends with a LinkageError. */
final class Machine {
  /** What the runtime needs to know, as in java.lang.Fx. */
  @interface Fx { String value(); }
  /** Memory with this code; 0 where the system does not allow that. */
  @Fx("vm io") static native long code(byte[] code);
  @Fx("io") static native void free(long at, long n);
  /** Calls it with the addresses of the first elements of two arrays. */
  @Fx("vm io") static native int run(long at, long[] regs, long[] out);
}
