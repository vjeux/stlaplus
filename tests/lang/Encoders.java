import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.*;

/**
 * An encoder that gets little room at a time, for character sets with states, with a mark at the start, or with neither: what comes out in each piece, how each call ends, and what `flush` adds. The text has characters that a set may lack, a pair and half of one.
 *
 * Known to differ from Java: ISO-2022-KR and x-ISO-2022-CN-GB with 5 or 8 bytes of room, 26 of the 1,441 lines. Java wants room for more than the next character there, so its pieces are others, and with 5 bytes it never gets on. The text as a whole is the same with 8.
 */
public class Encoders {
  static final String[] SETS = {"ISO-2022-JP", "ISO-2022-JP-2", "x-windows-iso2022jp", "ISO-2022-KR", "x-ISO-2022-CN-GB", "x-IBM930", "x-IBM933", "x-IBM935", "x-IBM937", "x-IBM939", "Shift_JIS", "GB18030", "EUC-JP", "UTF-16", "UTF-16LE", "UTF-32", "UTF-8", "Big5-HKSCS", "ISO-8859-1", "US-ASCII", "x-JISAutoDetect"};
  static final String[] TEXTS = {"ab\u3042\u3044c\u65e5\u672c d\uff76\u4e00\uac00e\u20ac", "\u3042", "a", "", "\u3042\ud83d\ude00b\ud83d", "\ud83d"};

  static String piece(ByteBuffer o) {
    StringBuilder s = new StringBuilder();
    o.flip();
    while (o.hasRemaining()) s.append(String.format("%02x", o.get()));
    return s.toString();
  }

  public static void main(String[] a) {
    for (String n : SETS) {
      Charset c;
      try { c = Charset.forName(n); } catch (RuntimeException e) { System.out.println(n + ": not there"); continue; }
      if (!c.canEncode()) { System.out.println(n + ": can't encode"); continue; }
      for (CodingErrorAction what : new CodingErrorAction[] {CodingErrorAction.REPLACE, CodingErrorAction.IGNORE, CodingErrorAction.REPORT}) for (String t : TEXTS) for (int room : new int[] {1000, 8, 5, 4}) {
        CharsetEncoder e = c.newEncoder().onUnmappableCharacter(what).onMalformedInput(what);
        CharBuffer in = CharBuffer.wrap(t);
        StringBuilder s = new StringBuilder();
        CoderResult r = CoderResult.OVERFLOW;
        for (int i = 0; i < 100 && r.isOverflow(); i++) {
          ByteBuffer o = ByteBuffer.allocate(room);
          r = e.encode(in, o, true);
          s.append(' ').append(piece(o));
        }
        s.append(" ").append(r).append(" at ").append(in.position()).append(',');
        if (!r.isError()) for (int i = 0, k = 1; i < 10; i++, k += 2) {
          ByteBuffer o = ByteBuffer.allocate(k);
          r = e.flush(o);
          s.append(' ').append(piece(o)).append(' ').append(r);
          if (r.isUnderflow()) break;
        }
        System.out.println(n + " " + what + " " + room + ":" + s);
      }
    }
  }
}
