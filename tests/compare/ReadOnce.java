import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
import tla2sany.parser.TLAplusParser;
/**
 * ReadOnce SEED COUNT: SANY looks for an algorithm in PlusCal in each file. The parser in `overlay/` has the text already and says if the word `algorithm` isn't in it (`withoutAlgorithm`), so that nobody reads the file once more. This gives it random texts with the word, parts of it, and
 * broken UTF-8, from streams that give any number of bytes at once. Some of them break off with an error: then it must not say that, because TLC finds the error once more when it reads the file again, and prints it.
 *
 * `java -cp CLASSES:tla2tools.jar tests/compare/ReadOnce.java SEED COUNT`, with the classes of `overlay/`.
 */
public class ReadOnce {
  /** Gives as many bytes at once as it likes, and breaks off in the middle if `bad`. */
  static final class Parts extends InputStream {
    final byte[] b; final Random r; final int end; int at; Parts(byte[] b, Random r, boolean bad) { this.b = b; this.r = r; this.end = bad ? r.nextInt(b.length + 1) : -1; }
    void look() throws IOException { if (at == end) throw new IOException("broken off"); }
    @Override public int read() throws IOException { look(); return at == b.length ? -1 : b[at++] & 0xff; }
    @Override public int read(byte[] c, int off, int len) throws IOException { look(); if (at == b.length) return -1; int n = Math.min(Math.min(len, (end < 0 ? b.length : end) - at), 1 + r.nextInt(r.nextBoolean() ? 9 : 5000)); System.arraycopy(b, at, c, off, n); at += n; return n; }
    @Override public int available() { int n = b.length - at; return r.nextInt(3) == 0 ? r.nextInt(n + 1) : n; }
  }
  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); int count = Integer.parseInt(a[1]); String word = "algorithm"; String[] near = {word, word, "algorith", "lgorithm", "Algorithm", "algoralgorithm", "algo\u00e9rithm", "algo rithm", "algorithalgorithm"}; int[] n = new int[3];
    for (int i = 0; i < count; i++) {
      StringBuilder s = new StringBuilder("---- MODULE M ----\n"); for (int k = r.nextInt(4); k > 0; k--) { for (int j = r.nextInt(r.nextInt(5) == 0 ? 9000 : 60); j > 0; j--) s.append(r.nextInt(50) == 0 ? "\u00e9\u2208\u7b97".charAt(r.nextInt(3)) : (char) ('a' + r.nextInt(26))); if (r.nextInt(3) > 0) s.append(near[r.nextInt(near.length)]); }
      byte[] b = s.append("\n====\n").toString().getBytes(StandardCharsets.UTF_8); for (int k = r.nextInt(3) == 0 ? r.nextInt(4) : 0; k > 0; k--) b[r.nextInt(b.length)] = (byte) r.nextInt(256);
      boolean bad = r.nextInt(4) == 0, without = !new String(b, StandardCharsets.UTF_8).contains(word) && !bad; TLAplusParser p = new TLAplusParser(new Parts(b, r, bad), "UTF-8"); try { p.getNextToken(); } catch (Error | RuntimeException e) { }
      if (p.withoutAlgorithm() != without) { System.out.println("WRONG at " + i + (bad ? ", a stream that breaks off" : "") + ": the parser says " + (without ? "nothing" : "that the word isn't there") + ": " + s.toString().replace("\n", "\\n")); System.exit(1); } n[bad ? 2 : without ? 1 : 0]++;
    }
    System.out.println(count + " texts: " + n[0] + " with the word, " + n[1] + " without it, " + n[2] + " that break off: the parser was right each time");
  }
}
