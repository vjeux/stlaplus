import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.text.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.logging.*;

/**
 * Prints what depends on the user's language, country and encoding. Run it with `java` and with `stla -cp CLASSES Languages`, for each locale of the
 * system (`LC_ALL=NAME`) and with random `-Duser.language=...`, `-Duser.country=...`, `-Duser.script=...`, `-Duser.extensions=...`, `-Dstdout.encoding=...`
 * and so on, and compare the bytes of both streams. An argument is printed too.
 */
public class Languages {
  static PrintStream plain;
  static String code(Object o) {
    if (o == null) return "null";
    StringBuilder b = new StringBuilder();
    for (char c : o.toString().toCharArray()) if (c >= 32 && c < 127) b.append(c); else b.append('<').append(Integer.toHexString(c)).append('>');
    return b.toString();
  }
  interface Text { Object get() throws Exception; }
  /** Once for people, in the encoding of the output, and once in ASCII. */
  static void show(String name, Text t) {
    String s;
    try { s = String.valueOf(t.get()); } catch (Exception e) { s = e.toString(); }
    System.out.println(name + ": " + s);
    plain.println("  " + code(s));
  }
  static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16)); return s.toString(); }

  public static void main(String[] a) throws Exception {
    plain = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "US-ASCII");
    for (String x : a) show("argument", () -> x);
    for (String k : new String[] {"user.language", "user.script", "user.country", "user.variant", "user.region", "user.extensions", "file.encoding", "native.encoding", "sun.jnu.encoding", "stdout.encoding", "stderr.encoding",
        "sun.stdout.encoding", "sun.stderr.encoding"}) {
      String s = System.getProperty(k), f = System.getProperty(k + ".format"), d = System.getProperty(k + ".display");
      if (s != null || f != null || d != null) plain.println(k + " " + code(s) + " format " + code(f) + " display " + code(d));
    }
    Locale all = Locale.getDefault(), shown = Locale.getDefault(Locale.Category.DISPLAY), format = Locale.getDefault(Locale.Category.FORMAT);
    for (Locale l : new Locale[] {all, shown, format}) plain.println(code(l) + " " + l.toLanguageTag() + " " + l.getLanguage() + " " + l.getScript() + " " + l.getCountry() + " " + code(l.getVariant()) + " " + l.getUnicodeLocaleKeys());
    plain.println(Charset.defaultCharset() + " " + System.out.charset() + " " + System.err.charset() + " " + hex("\u00e4\u20ac\u65e5".getBytes()) + " " + code(new String(new byte[] {65, (byte) 0xc3, (byte) 0xa4, (byte) 0xe4, 66})));
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"));

    long[] times = {0, 1766563200000L, 1234567890123L, -5000000000L, -70000000000000L, 951782400000L};
    for (Object v : new Object[] {0, -1, 1234567, 1234567890123L, -9876543210L, 0.0, -0.0, 1234.5678, -1e-10, 1.5e300, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 3.1f, new java.math.BigDecimal("12345678901234567890.123456789"), new java.math.BigInteger("-123456789012345678901234567890")}) {
      boolean whole = !(v instanceof Double || v instanceof Float || v instanceof java.math.BigDecimal);
      show("format " + v.getClass().getSimpleName(), () -> whole ? String.format("%d|%,d|%(d|%08d|%+d|%x|%s", v, v, v, v, v, v, v) : String.format("%f|%,.2f|%(.3f|%012.1f|%+.0f|%e|%g|%s", v, v, v, v, v, v, v, v));
      show("numbers", () -> new DecimalFormat("###,###.###").format(v) + "|" + new DecimalFormat("0.00;(0.00)").format(v) + "|" + new DecimalFormat("0.###E0").format(v) + "|" + new DecimalFormat("#,##0.0%").format(v) + "|" + NumberFormat.getInstance().format(v) + "|" + NumberFormat.getIntegerInstance().format(v)
          + "|" + NumberFormat.getPercentInstance().format(v) + "|" + NumberFormat.getInstance(shown).format(v));
    }
    for (long t : times) {
      Date d = new Date(t);
      show("date " + t, () -> d + "|" + String.format("%tY-%<tm-%<td %<tH:%<tM:%<tS.%<tL %<tB %<tb %<tA %<ta %<tp %<Tp %<tI %<tl %<tk %<te %<tj %<ty %<tC %<ts %<tc|%<tD|%<tF|%<tr|%<tR|%<tT", d));
      show("letters", () -> new SimpleDateFormat("G GGGG y yyyy yy Y M MM MMM MMMM LLL LLLL d dd D E EEEE u a H k K h m s S w W F X XXX").format(d));
      show("tools", () -> new SimpleDateFormat("yy-MM-dd-HH-mm-ss.SSS").format(d) + " " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(d) + " " + new SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy").format(d));
      show("time", () -> DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss MMM EEE a").withZone(ZoneId.of("UTC")).format(Instant.ofEpochMilli(t)));
      for (int s = 0; s < 4; s++) { int style = s; show("style " + s, () -> DateFormat.getDateInstance(style).format(d) + "|" + DateFormat.getTimeInstance(style).format(d) + "|" + DateFormat.getDateTimeInstance(style, style).format(d) + "|" + DateFormat.getDateTimeInstance(style, 3 - style, shown).format(d)); }
      show("message", () -> MessageFormat.format("{0} {0,number} {0,number,integer} {0,number,percent} {1} {1,date} {1,time} {1,date,long} {2,choice,0#none|1#one|2<many {2}} {3}", 1234.5, d, 3, "x"));
    }
    show("zones", () -> { StringBuilder b = new StringBuilder(); for (String z : new String[] {"UTC", "Europe/Berlin", "America/New_York", "Asia/Tokyo", "Asia/Kolkata", "GMT+03:30"}) for (boolean s : new boolean[] {false, true}) b.append(TimeZone.getTimeZone(z).getDisplayName(s, TimeZone.SHORT)).append('|').append(TimeZone.getTimeZone(z).getDisplayName(s, TimeZone.LONG)).append('|'); return b; });
    show("case", () -> { StringBuilder b = new StringBuilder(); for (String s : new String[] {"info IDLE", "\u0130\u0131\u00ec\u012e\u00cc", "\u00df\ufb01\u01c5", "\u039f\u0394\u039f\u03a3 \u03a3", "I\u0307 J\u0301 i\u0307 \u012f\u0307", "ijL\u00b7\u0149"}) b.append(s.toUpperCase()).append('|').append(s.toLowerCase()).append('|'); return b; });
    show("levels", () -> { StringBuilder b = new StringBuilder(); for (Level l : new Level[] {Level.SEVERE, Level.WARNING, Level.INFO, Level.CONFIG, Level.FINE, Level.FINER, Level.FINEST, Level.ALL, Level.OFF}) b.append(l.getLocalizedName()).append('|'); return b; });
    show("statistics", () -> { IntSummaryStatistics i = new IntSummaryStatistics(); DoubleSummaryStatistics d = new DoubleSummaryStatistics(); for (int x : new int[] {1234567, 2, 3}) { i.accept(x); d.accept(x + 0.5); } return i + " " + d; });
    for (String f : new String[] {"no/such/file", "/", "/proc/nothing/x"}) show("error", () -> new FileInputStream(f));
    show("error", () -> Files.newInputStream(Paths.get("Languages.class/x")));
    show("error", () -> new FileOutputStream("/proc/version"));
    show("error", () -> new ProcessBuilder("no-such-program").start());
    show("error", () -> java.net.InetAddress.getByName("no-such-host.invalid"));
    show("text", () -> "\u00e4\u00f6\u00fc\u00df \u20ac \u0416 \u05d0 \u0627 \u0e01 \u3042 \u4e00 \uac00 \u2192 \ud83d\ude00 \ud800");
    System.err.println("\u00e4\u20ac\u0416\u3042\u4e00\uac00");
    System.err.printf("%,d %.3f%n", 1234567, 1234.5678);
    System.out.printf(Locale.GERMANY, "%,d %.3f%n", 1234567, 1234.5678);
    show("scan", () -> { try { return NumberFormat.getInstance().parse("1.234,5"); } catch (ParseException e) { return e.getMessage() + e.getErrorOffset(); } });
  }
}
