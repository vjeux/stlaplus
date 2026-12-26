package stla.spec;

/** Pieces FILE LIBRARY ARGUMENTS OF TLC: like `InJava`, but each piece of code that the compiler makes gets a line in FILE, see {@link Meaning}. With `-Dtext=true` the line has all that counts. */
public class Pieces {
  public static void main(String[] a) throws Throwable {
    System.load(a[1]); java.io.Writer w = new java.io.FileWriter(a[0], true);
    Mach.seen = c -> { synchronized (w) { try { w.write(Meaning.of(c) + "\n"); w.flush(); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); } } };
    tlc2.TLC.main(java.util.Arrays.copyOfRange(a, 2, a.length));
  }
}
