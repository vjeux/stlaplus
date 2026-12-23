import java.nio.*;
import java.nio.charset.*;
import java.security.*;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Parts of the Java library that classes of users need. */
public class Library {
  static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
  static String error(java.util.concurrent.Callable<?> c) { try { return "" + c.call(); } catch (Throwable t) { return t.toString(); } }

  public static void main(String[] args) throws Exception {
    for (String a : new String[] {"SHA-1", "SHA-256", "MD5"}) for (int n : new int[] {0, 1, 55, 56, 63, 64, 65, 1000}) {
      byte[] b = new byte[n];
      new Random(n).nextBytes(b);
      System.out.println(a + " " + n + " " + hex(MessageDigest.getInstance(a).digest(b)));
    }
    System.out.println(error(() -> MessageDigest.getInstance("nothing")));

    IntSummaryStatistics i = new IntSummaryStatistics();
    System.out.println(i + " " + i.getAverage());
    for (int k : new int[] {3, -7, 2147483647, 5}) i.accept(k);
    System.out.println(i + " " + i.getSum());
    LongSummaryStatistics l = new LongSummaryStatistics(2, 1, 9, 10);
    l.accept(5);
    System.out.println(l);
    DoubleSummaryStatistics d = new DoubleSummaryStatistics(), e = new DoubleSummaryStatistics();
    Random r = new Random(1);
    for (int k = 0; k < 1000; k++) { d.accept(r.nextDouble() * 1e16); e.accept(r.nextGaussian()); }
    System.out.println(d.getSum() + " " + e.getSum() + " " + e.getAverage());
    d.combine(e);
    System.out.println(d.getSum() + " " + d);
    e.accept(Double.POSITIVE_INFINITY);
    System.out.println(e.getSum());

    long[] s = {0, 1, 59, 60, 61, 3600, 3661, 86400, 90061, -1, -60, -3661};
    for (long x : s) for (int n : new int[] {0, 1, 500000000, 999999999}) { Duration t = Duration.ofSeconds(x, n); System.out.print(t + " " + t.toMillis() + " " + t.hashCode() + " " + t.isNegative() + "; "); }
    System.out.println();
    System.out.println(Duration.of(3, ChronoUnit.HOURS) + " " + Duration.of(1500, ChronoUnit.MILLIS) + " " + Duration.of(-7, ChronoUnit.NANOS) + " " + Duration.ofMillis(-1) + " " + Duration.of(2000000001L, ChronoUnit.NANOS) + " " + ChronoUnit.HALF_DAYS);

    int h = 0;
    for (int c = 0; c < 0x3000; c++) h = h * 31 + (Character.isTitleCase(c) ? 7 : 1) + (c < 0x250 ? Character.toTitleCase(c) : 0);
    System.out.println("title " + h);
    System.out.println("a\ud83d\ude00b".codePointAt(1) + " " + Character.codePointAt("a\ud83d\ude00b", 1) + " " + Character.codePointCount("a\ud83d\ude00b", 0, 4));

    for (Charset c : new Charset[] {StandardCharsets.UTF_8, StandardCharsets.ISO_8859_1, StandardCharsets.US_ASCII}) for (String t : new String[] {"abc", "\u00e9", "\u20ac", "\ud83d\ude00", "\ud83d"})
      System.out.print(c + " " + error(() -> { ByteBuffer b = c.newEncoder().encode(CharBuffer.wrap(t)); return hex(Arrays.copyOf(b.array(), b.remaining())); }) + " " + c.newEncoder().canEncode(t) + "; ");
    System.out.println();
    System.out.println(Arrays.compareUnsigned(new byte[] {1, -1}, new byte[] {1, 1}) + " " + Arrays.compareUnsigned(new byte[] {1}, new byte[] {1, 1}) + " " + Arrays.compareUnsigned(null, new byte[0]));

    for (String p : new String[] {"\\p{InCombiningDiacriticalMarks}+", "\\p{InGreek}", "\\p{InBasicLatin}+", "\\p{InNothing}"}) System.out.print(error(() -> "e\u0301\u0300 \u03b1".replaceAll(p, "_")).split("\n")[0] + "; ");
    System.out.println();
    System.out.println(StrictMath.log(10) + " " + StrictMath.IEEEremainder(5, 3) + " " + StrictMath.log(-1));
    int[][][] a = (int[][][]) java.lang.reflect.Array.newInstance(int.class, 2, 3, 4);
    java.lang.reflect.Array.set(a[1][2], 3, 9);
    System.out.println(Arrays.deepToString(a) + " " + error(() -> { java.lang.reflect.Array.set(new String[1], 0, 5); return ""; }));
    System.out.println(new EventObject("x") + " " + error(() -> new EventObject(null)));
    System.out.println(Runnable.class.getInterfaces().length + " " + Arrays.toString(ArrayList.class.getInterfaces()) + " " + Arrays.toString(TreeMap.class.getInterfaces()));
    System.out.println(Library.class.getDeclaredMethod("main", String[].class));
  }
}
