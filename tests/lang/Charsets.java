import java.io.*; import java.nio.*; import java.nio.charset.*; import java.nio.file.*; import java.util.*;
/** All ways to turn bytes into text, for all short sequences of bytes that matter and for random ones.
 *
 *   Charsets FILE N    writes a line for each sequence, those in UTF-8 up to N bytes, to FILE */
public class Charsets {
  static final int[] B = {0x00, 0x41, 0x7f, 0x80, 0x8f, 0x90, 0x9f, 0xa0, 0xbf, 0xc0, 0xc1, 0xc2, 0xdf, 0xe0, 0xe1, 0xec, 0xed, 0xee, 0xef, 0xf0, 0xf1, 0xf3, 0xf4, 0xf5, 0xf7, 0xf8, 0xfb, 0xfc, 0xfe, 0xff};
  static String esc(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) b.append(c == 0xfffd ? "?" : c < 32 || c > 126 ? "<" + Integer.toHexString(c) + ">" : "" + c); return b.toString(); }
  static String fail(Exception e) { return e.getClass().getSimpleName() + " " + e.getMessage(); }
  static String reader(byte[] b, Charset c) { try { Reader r = new InputStreamReader(new ByteArrayInputStream(b), c); StringBuilder s = new StringBuilder(); for (int x; (x = r.read()) >= 0; ) s.append((char) x); return s.toString(); } catch (Exception e) { return fail(e); } }
  /** One byte at a time. */
  static String slow(byte[] b, Charset c) { try { Reader r = new InputStreamReader(new InputStream() { int i; public int read() { return i < b.length ? b[i++] & 255 : -1; } public int read(byte[] d, int o, int n) { if (n == 0) return 0; int x = read(); if (x < 0) return -1; d[o] = (byte) x; return 1; } }, c); StringBuilder s = new StringBuilder(); for (int x; (x = r.read()) >= 0; ) s.append((char) x); return s.toString(); } catch (Exception e) { return fail(e); } }
  static String strict(byte[] b, Charset c) { try { return c.newDecoder().decode(ByteBuffer.wrap(b)).toString(); } catch (Exception e) { return fail(e); } }
  static String action(byte[] b, Charset c, CodingErrorAction x) { try { return c.newDecoder().onMalformedInput(x).onUnmappableCharacter(x).decode(ByteBuffer.wrap(b)).toString(); } catch (Exception e) { return fail(e); } }
  static String file(byte[] b, Charset c) { try { Files.write(P, b); return Files.readString(P, c); } catch (Exception e) { return fail(e); } }
  static final Path P = Paths.get("u.bin");
  static long h; static int n, only = -1; static PrintStream out;
  static void one(byte[] b, Charset c, boolean files) {
    String[] r = {new String(b, c), reader(b, c), slow(b, c), strict(b, c), action(b, c, CodingErrorAction.REPLACE), action(b, c, CodingErrorAction.IGNORE), files ? file(b, c) : ""};
    StringBuilder l = new StringBuilder(); for (byte x : b) l.append(String.format("%02x", x & 255)); l.append(' ').append(c); for (String s : r) l.append(" | ").append(esc(s)); out.println(l);
  }
  public static void main(String[] a) throws Exception {
    out = new PrintStream(new BufferedOutputStream(new FileOutputStream(a[0]), 1 << 20)); int max = Integer.parseInt(a[1]);
    Charset[] cs = {StandardCharsets.UTF_8, StandardCharsets.US_ASCII, StandardCharsets.ISO_8859_1, StandardCharsets.UTF_16, StandardCharsets.UTF_16BE, StandardCharsets.UTF_16LE};
    for (int len = 0; len <= max; len++) { int[] at = new int[len]; while (true) { byte[] b = new byte[len]; for (int i = 0; i < len; i++) b[i] = (byte) B[at[i]]; one(b, cs[0], len <= 3); int k = len - 1; while (k >= 0 && ++at[k] == B.length) at[k--] = 0; if (k < 0) break; } }
    int[] w = {0x00, 0x41, 0xd8, 0xdb, 0xdc, 0xdf, 0xfe, 0xff};
    for (int c = 1; c < cs.length; c++) for (int len = 0; len <= 5; len++) { int[] at = new int[len]; while (true) { byte[] b = new byte[len]; for (int i = 0; i < len; i++) b[i] = (byte) w[at[i]]; one(b, cs[c], len <= 3); int k = len - 1; while (k >= 0 && ++at[k] == w.length) at[k--] = 0; if (k < 0) break; } }
    Random r = new Random(5); for (int i = 0; i < 20000; i++) { byte[] b = new byte[r.nextInt(12)]; for (int k = 0; k < b.length; k++) b[k] = (byte) (r.nextInt(3) == 0 ? 0x80 + r.nextInt(64) : B[r.nextInt(B.length)]); one(b, cs[0], i < 3000); }
    out.close();
  }
}
