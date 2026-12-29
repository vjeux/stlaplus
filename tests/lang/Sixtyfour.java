import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** `Base64`: all its coders with right and damaged texts, arrays that are too small, buffers and streams. */
public class Sixtyfour {
  interface Step { Object run() throws Exception; }
  static String say(Step s) { try { Object o = s.run(); return o instanceof byte[] b ? HexFormat.of().formatHex(b) : String.valueOf(o); } catch (Throwable e) { return e.toString(); } }
  public static void main(String[] a) {
    Random r = new Random(a.length > 0 ? Long.parseLong(a[0]) : 1); String abc = "ABCXYZabcxyz0189+/-_=";
    Base64.Encoder[] en = {Base64.getEncoder(), Base64.getUrlEncoder(), Base64.getMimeEncoder(), Base64.getMimeEncoder(10, new byte[] {'\n'}), Base64.getMimeEncoder(3, new byte[0]), Base64.getEncoder().withoutPadding(), Base64.getMimeEncoder(8, "\t ".getBytes()).withoutPadding()};
    Base64.Decoder[] de = {Base64.getDecoder(), Base64.getUrlDecoder(), Base64.getMimeDecoder()};
    for (int k = 0; k < 3000; k++) {
      byte[] b = new byte[r.nextInt(r.nextInt(8) == 0 ? 300 : 12)]; r.nextBytes(b); int e = r.nextInt(en.length), d = r.nextInt(3); byte[] small = new byte[r.nextInt(20)]; StringBuilder s = new StringBuilder(k + " " + e + d);
      s.append(' ').append(en[e].encodeToString(b).replace("\r", "R").replace("\n", "N")).append(' ').append(say(() -> en[e].encode(b, small))).append(' ').append(say(() -> small)).append(' ').append(say(() -> { ByteBuffer x = ByteBuffer.wrap(b); if (b.length > 2) x.position(1); ByteBuffer y = en[e].encode(x); return x + " " + y; }));
      s.append(' ').append(say(() -> { ByteArrayOutputStream o = new ByteArrayOutputStream(); try (OutputStream w = en[e].wrap(o)) { int n = r.nextInt(b.length + 1); w.write(b, 0, n); w.flush(); for (int i = n; i < b.length; i++) w.write(b[i]); } return o.toByteArray(); }));
      String t = en[r.nextInt(en.length)].encodeToString(b); StringBuilder w = new StringBuilder(t); for (int n = r.nextInt(3); n > 0; n--) { int i = r.nextInt(w.length() + 1); switch (r.nextInt(4)) { case 0 -> w.insert(i, abc.charAt(r.nextInt(abc.length()))); case 1 -> { if (i < w.length()) w.deleteCharAt(i); } case 2 -> w.insert(i, (char) r.nextInt(300)); default -> w.append(r.nextInt(3) == 0 ? "==" : "="); } }
      String x = w.toString(); byte[] y = x.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1); s.append(" | ").append(say(() -> x.getBytes("UTF-16BE"))).append(' ').append(say(() -> de[d].decode(x))).append(' ').append(say(() -> de[d].decode(y))).append(' ').append(say(() -> de[d].decode(y, small))).append(' ').append(say(() -> { ByteBuffer q = ByteBuffer.wrap(y); try { return de[d].decode(q) + " " + q; } catch (IllegalArgumentException z) { return z + " " + q; } }));
      // Only right texts: what a stream says about others depends on how much of it was asked for.
      s.append(' ').append(say(() -> { try (InputStream i = de[en == null ? 0 : e == 1 ? 1 : e == 0 || e == 5 ? 0 : 2].wrap(new ByteArrayInputStream(en[e].encode(b)))) { ByteArrayOutputStream o = new ByteArrayOutputStream(); int c = i.read(); if (c >= 0) { o.write(c); o.write(i.readAllBytes()); } return o.toByteArray(); } }));
      System.out.println(s);
    }
    System.out.println(say(() -> Base64.getDecoder().decode((String) null))); System.out.println(say(() -> Base64.getEncoder().encodeToString(null))); System.out.println(say(() -> Base64.getMimeEncoder(8, new byte[] {'a'}))); System.out.println(say(() -> Base64.getMimeEncoder(8, null))); System.out.println(say(() -> { OutputStream o = Base64.getEncoder().wrap(new ByteArrayOutputStream()); o.close(); o.write(1); return "-"; }));
    System.out.println(say(() -> { InputStream i = Base64.getDecoder().wrap(new ByteArrayInputStream(new byte[] {65})); return i.read(); })); System.out.println(say(() -> { InputStream i = Base64.getDecoder().wrap(new ByteArrayInputStream("AB!D".getBytes())); return i.read(); }));
  }
}
