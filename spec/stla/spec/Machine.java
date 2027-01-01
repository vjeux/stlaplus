package stla.spec;

/** Runs code that the program has made. The Blood side is in runtime/sys.blood; in Java, a call ends with a LinkageError. */
final class Machine {
  /** What the runtime needs to know, as in java.lang.Fx. */
  @interface Fx { String value(); }
  /** Memory with this code; 0 where the system does not allow that. */
  @Fx("vm io") static native long code(byte[] code);
  @Fx("io") static native void free(long at, long n);
  /** A block of memory outside of the heap, for generated code: its address, or 0 if there is none. All of it is 0. It only takes addresses: a page gets memory when somebody uses it first, so a block may be much larger than what is needed. */
  @Fx("io") static native long room(long bytes);
  /** From now on a part of a block gets its memory in pages of 2 MB, where the system has some. Whoever asks for that uses all of it. */
  @Fx("io") static native void large(long at, long bytes);
  /** Gives such a block back, with the length that it was asked for. */
  @Fx("io") static native void leave(long at, long bytes);
  /** Gives the memory of a part of a block back, and keeps the addresses: whoever uses it again finds 0. `bytes` is a multiple of 65536, `at` only one of the page size: the system promises no more for a block. */
  @Fx("io") static native void drop(long at, long bytes);
  /** A word of a block, with 64 or 32 bits, by its address. Nobody looks whether there is one. A thread sees what another one has written, but may see it in another order. */
  @Fx("io") static native long get(long at);
  @Fx("io") static native void put(long at, long v);
  @Fx("io") static native int get32(long at);
  @Fx("io") static native void put32(long at, int v);
  /** Copies `n` words of 64 bits from an array to a block, from a block to an array, or inside of blocks, where both parts may have words in common. */
  @Fx("vm io") static native void save(long[] from, int i, long at, int n);
  @Fx("vm io") static native void load(long at, long[] to, int i, int n);
  @Fx("io") static native void move(long to, long from, long n);
  /** The same value for `n` words. */
  @Fx("io") static native void fill(long at, long n, long v);
  /** `a` times `b` modulo the polynomial of a fingerprint, with the instruction for that: see `Stamp`. */
  @Fx("io") static native long times(long a, long b, long p, long m);
  /** The heap gets along with so many bytes less, because somebody has them outside of it, see {@link Blocks}. False if it has not so many that are free. And back; and the most that the heap can have. In Java there is no such thing. */
  @Fx("vm th io") static native boolean lend(long bytes);
  @Fx("vm") static native void unlend(long bytes);
  @Fx("vm") static native long heap();
  /** The processor that it runs on: 1 for x86-64, 2 for AArch64, 0 for one that there is no code for. */
  @Fx("io") static native int kind(); static final int ARM = 2;
  /** The same, also with a library that was made before there was `kind`, which only tests in Java can have: those are for x86-64. Else the compiler would be off there without a word, and a comparison with TLC would find no difference. */
  static int processor() { try { return kind(); } catch (LinkageError e) { return 1; } }
  /** Whether that is possible here. */
  static boolean works() { try { if (processor() == 0) return false; long t = code(new byte[] {(byte) 0xc3}); if (t == 0) return false; free(t, 1); return true; } catch (LinkageError e) { return false; } }
  /** What the last collection has found alive, in bytes, and how many collections there were. In Java there is no such thing. */
  @Fx("vm") static native long alive();
  @Fx("vm") static native int rounds();
  /** Whether the last one has left out what was old. Then some of what counts as alive may not be needed any more; `System.gc()` finds that out. */
  @Fx("vm") static native boolean partly();
  /** Calls it with the addresses of the first elements of three arrays. */
  @Fx("vm io") static native int run(long at, long[] regs, long[] out, long[] table);
  /** The same for code that reads values: the second word of `table` has the address of `cells`. */
  @Fx("vm io") static native int exec(long at, long[] regs, long[] out, long[] table, long[] cells);
  /** Writes this address into the second word of `table`. */
  @Fx("vm io") static native void cells(long[] table, long[] cells);
  /** Runs the code of {@link Loop}. The first array has its words, and gets the addresses of the others. */
  @Fx("vm io") static native int search(long at, long[] words, long[] out, long[] regs, long[] tregs, long[] terms, long[] cells);
  /** Writes a small number into an empty place after all that was written before: whoever sees it, in another thread, also sees that. */
  @Fx("vm io") static native void answer(long[] table, int at, long k);
  /** The other half of that: whoever reads a place like this and finds what `answer` has written there also sees what that thread had written before. */
  @Fx("vm") static native int answered(long[] table, int at);
  /** Takes an empty place in a table: true for the first one who tries. */
  @Fx("vm") static native boolean claim(long[] table, int at, int k);
  /** The same as `answer` and `answered` for a table of smaller numbers. */
  @Fx("vm") static native void show(int[] a, int at, int v);
  @Fx("vm") static native int shown(int[] a, int at);
  /** The same as `show` for a place that others may want, too: false if it isn't empty any more. */
  @Fx("vm") static native boolean takes(int[] a, int at, int v);
  /** The same, until all questions have an answer. */
  static int go(long at, long[] regs, long[] out, Terms terms, Code c) {
    if (Run.MACHINE == 2) c.facts(regs, terms);
    int k, d = terms.dropped, n = 0; if (c.hold > 0) regs[c.hold] = 0;
    while ((k = exec(at, regs, out, terms.table, terms.cells)) == 3) {
      terms.missed(regs, c.ask);
      // All answers are gone, and with them the numbers for pairs that the code still has: it begins again.
      if (terms.dropped != d) { d = terms.dropped; regs[c.hold] = 0; if (++n > 2) throw terms.much(); }
    }
    return k;
  }
}
