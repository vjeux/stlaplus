import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;

/**
 * What each character set writes at the very beginning, before anybody has read or written anything else with it: most programs only write ASCII, and the port has no table for a set until it needs one. FirstText SEED writes random texts, first
 * mostly ASCII and then not, in four ways and in pieces of any size, and prints a number for each set. Compare it with Java for some seeds.
 */
public class FirstText {
  public static void main(String[] a) throws Exception {
    long seed = a.length > 0 ? Long.parseLong(a[0]) : 1;
    for (Charset c : Charset.availableCharsets().values()) {
      if (!c.canEncode()) continue;
      Random r = new Random(seed * 1000003 + c.name().hashCode());
      long h = 7;
      int first = r.nextInt(4);
      // Sets with states, where the bytes of a character depend on what came before: an encoder gets all of a text at once, because the port's does not keep the state for the next call.
      boolean states = "\u4e00\u4e00".getBytes(c).length != 2 * "\u4e00".getBytes(c).length;
      for (int way = first; way < first + 4; way++) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        String text = text(r, way == first ? 300 : 8);
        if (way % 4 == 0) o.writeBytes(text.getBytes(c));
        else if (way % 4 == 1) { PrintStream p = new PrintStream(o, r.nextBoolean(), c.name()); pieces(r, text, s -> { if (r.nextBoolean()) p.print(s); else p.println(s); }); p.close(); }
        else if (way % 4 == 2) { Writer w = new OutputStreamWriter(o, c); pieces(r, text, s -> { try { w.write(s); if (r.nextInt(4) == 0) w.flush(); } catch (IOException e) { throw new UncheckedIOException(e); } }); w.close(); }
        else {
          CharsetEncoder e = c.newEncoder().onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE);
          CharBuffer in = CharBuffer.wrap(text);
          while (true) { ByteBuffer b = ByteBuffer.allocate(states ? 40000 : 16 + r.nextInt(40)); CoderResult q = e.encode(in, b, true); o.write(b.array(), 0, b.position()); h = h * 31 + in.position(); if (q.isUnderflow()) { b.clear(); e.flush(b); o.write(b.array(), 0, b.position()); break; } }
        }
        for (byte b : o.toByteArray()) h = (h ^ b & 0xff) * 0x100000001b3L;
        h ^= h >>> 29;
      }
      System.out.println(c.name() + " " + Long.toHexString(h));
    }
  }
  /** One of `rare` characters is not ASCII. */
  static String text(Random r, int rare) {
    StringBuilder b = new StringBuilder();
    for (int n = r.nextInt(r.nextInt(4) == 0 ? 3000 : 60); n > 0; n--)
      if (r.nextInt(rare) > 0) b.append((char) (r.nextInt(12) == 0 ? r.nextInt(128) : 32 + r.nextInt(95)));
      else { int x = r.nextInt(5); b.appendCodePoint(x == 0 ? 128 + r.nextInt(128) : x == 1 ? 0x400 + r.nextInt(0x100) : x == 2 ? 0x4e00 + r.nextInt(0x5000) : x == 3 ? 0x1f600 + r.nextInt(64) : 0xd800 + r.nextInt(0x800)); }
    return b.toString();
  }
  static void pieces(Random r, String s, java.util.function.Consumer<String> f) { for (int i = 0; i < s.length(); ) { int n = Math.min(s.length() - i, 1 + r.nextInt(r.nextInt(6) == 0 ? 2000 : 30)); f.accept(s.substring(i, i + n)); i += n; } }
}
