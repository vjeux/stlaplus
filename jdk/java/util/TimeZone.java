package java.util;

import java.io.*;

/** Time zones from the files in /usr/share/zoneinfo, with the names that Java gives them. */
public class TimeZone implements Cloneable, java.io.Serializable {
  public static final int SHORT = 0, LONG = 1;
  private static final String FILES = "/usr/share/zoneinfo/";
  private static TimeZone dflt;
  private String id;
  // Entry i counts from the time from[i - 1] on, in seconds.
  private long[] from = {};
  private int[] offset = {0};
  private boolean[] summer = {false};
  private Rule rule; // for the time after the last entry
  private String winterName, summerName;
  private TimeZone(String id, String w, String s) { this.id = id; winterName = w; summerName = s; }

  /** `EST5EDT,M3.2.0,M11.1.0`: a zone in the notation of POSIX, which ends the files and may stand in TZ. */
  private static final class Rule {
    private final String s;
    private int at;
    int winter, summer; // seconds east of Greenwich
    boolean both;
    private final int[] kind = new int[2], month = new int[2], week = new int[2], day = new int[2], time = {7200, 7200};
    /** Null if the text is no such zone. */
    static Rule of(String s) { try { Rule r = new Rule(s); return r.at == s.length() ? r : null; } catch (RuntimeException e) { return null; } }
    private Rule(String s) {
      this.s = s;
      name();
      winter = -clock();
      if (at == s.length()) return;
      both = true;
      name();
      summer = winter + 3600;
      if (at < s.length() && s.charAt(at) != ',') summer = -clock();
      if (at == s.length()) { kind[0] = kind[1] = 'M'; month[0] = 3; week[0] = 2; month[1] = 11; week[1] = 1; return; }
      for (int i = 0; i < 2; i++) {
        want(',');
        char c = s.charAt(at);
        kind[i] = c == 'M' || c == 'J' ? c : 'D';
        if (kind[i] != 'D') at++;
        if (c == 'M') { month[i] = number(); want('.'); week[i] = number(); want('.'); }
        day[i] = number();
        if (at < s.length() && s.charAt(at) == '/') { at++; time[i] = clock(); }
      }
    }
    private void want(char c) { if (s.charAt(at++) != c) throw new IllegalArgumentException(); }
    private void name() {
      int a = at;
      if (s.charAt(at) == '<') { at = s.indexOf('>', at) + 1; if (at < a + 5) throw new IllegalArgumentException(); return; }
      while (at < s.length() && Character.toLowerCase(s.charAt(at)) >= 'a' && Character.toLowerCase(s.charAt(at)) <= 'z') at++;
      if (at < a + 3) throw new IllegalArgumentException();
    }
    private int number() { int a = at; while (at < s.length() && s.charAt(at) >= '0' && s.charAt(at) <= '9') at++; return Integer.parseInt(s.substring(a, at)); }
    private int clock() {
      boolean neg = s.charAt(at) == '-';
      if (neg || s.charAt(at) == '+') at++;
      int v = number() * 3600;
      for (int unit = 60; unit > 0 && at < s.length() && s.charAt(at) == ':'; unit /= 60) { at++; v += number() * unit; }
      return neg ? -v : v;
    }
    /** When the i-th change happens in a year, in seconds of local time. */
    private long change(int i, int year) {
      long d;
      if (kind[i] == 'M') {
        d = DateText.days(year, month[i], 1);
        d += Math.floorMod(day[i] - (d + 4), 7L) + 7 * (week[i] - 1);
        if (d >= DateText.days(year, month[i] + 1, 1)) d -= 7;
      } else {
        d = DateText.days(year, 1, 1) + day[i];
        if (kind[i] == 'J' && (day[i] < 60 || DateText.days(year + 1, 1, 1) - DateText.days(year, 1, 1) == 365)) d--;
      }
      return d * 86400 + time[i];
    }
    boolean summer(long t) {
      if (!both) return false;
      int y = DateText.year(Math.floorDiv(t + winter, 86400L));
      long a = change(0, y) - winter, b = change(1, y) - summer;
      return a < b ? t >= a && t < b : t >= a || t < b;
    }
  }

  private static int be(byte[] b, int i) { return (b[i] & 0xff) << 24 | (b[i + 1] & 0xff) << 16 | (b[i + 2] & 0xff) << 8 | b[i + 3] & 0xff; }
  private static byte[] file(String path) { try (InputStream in = new FileInputStream(path)) { return in.readAllBytes(); } catch (IOException e) { return null; } }
  /** Reads a compiled zone; takes the part with 64-bit times. */
  private boolean read(byte[] b) {
    if (b == null || b.length < 44 || b[0] != 'T' || b[1] != 'Z') return false;
    int at = 0, size = 4;
    if (b[4] >= '2') { at = 44 + be(b, 32) * 5 + be(b, 36) * 6 + be(b, 40) + be(b, 28) * 8 + be(b, 24) + be(b, 20); size = 8; }
    int times = be(b, at + 32), types = be(b, at + 36), p = at + 44, idx = p + times * size, ty = idx + times, ab = ty + types * 6;
    from = new long[times];
    offset = new int[times + 1];
    summer = new boolean[times + 1];
    for (int i = 0; i <= times; i++) {
      int k = i == 0 ? 0 : b[idx + i - 1] & 0xff;
      if (i > 0) from[i - 1] = size == 4 ? be(b, p + (i - 1) * 4) : (long) be(b, p + (i - 1) * 8) << 32 | be(b, p + (i - 1) * 8 + 4) & 0xffffffffL;
      offset[i] = be(b, ty + k * 6);
      summer[i] = b[ty + k * 6 + 4] != 0;
    }
    if (size == 8) {
      int e = ab + be(b, at + 40) + be(b, at + 28) * 12 + be(b, at + 24) + be(b, at + 20) + 1, z = e;
      while (z < b.length && b[z] != '\n') z++;
      if (z > e) rule = Rule.of(new String(b, e, z - e, java.nio.charset.StandardCharsets.ISO_8859_1));
    }
    return true;
  }
  private int index(long ms) { long s = Math.floorDiv(ms, 1000L); int lo = 0, hi = from.length; while (lo < hi) { int m = lo + hi >>> 1; if (from[m] <= s) lo = m + 1; else hi = m; } return lo; }
  private boolean ruled(int i) { return rule != null && i == from.length; }
  /** Java takes no change before 1900 from the files. */
  public int getOffset(long ms) { if (ms < -2208988800000L) return getRawOffset(); int i = index(ms); return (!ruled(i) ? offset[i] : rule.summer(Math.floorDiv(ms, 1000L)) ? rule.summer : rule.winter) * 1000; }
  /** The files call the winter of Ireland and Namibia their summer, with an hour less. Java does not, and still has an hour more all year in Namibia. */
  private int normal() { return id.equals("Europe/Dublin") || id.equals("Eire") ? 0 : id.equals("Africa/Windhoek") ? 3600 : -1; }
  private boolean isSummer(long ms) {
    if (normal() >= 0) return getOffset(ms) > normal() * 1000;
    int i = index(ms);
    if (ruled(i)) return rule.both && rule.summer(Math.floorDiv(ms, 1000L)) == rule.summer > rule.winter;
    for (int k = i - 1; k <= i + 1; k += 2) if (k >= 0 && k < offset.length && summer[k] != summer[i]) { int d = summer[i] ? offset[k] - offset[i] : offset[i] - offset[k]; if (d > 0) return !summer[i]; }
    return summer[i];
  }
  public boolean inDaylightTime(Date d) { return isSummer(d.getTime()); }
  String name(long ms, boolean full, Locale l) { return getDisplayName(isSummer(ms), full ? LONG : SHORT, l); }
  /** Names like GMT-03:00 that Java has in a list. It makes the others itself, with the digits of the locale. */
  private static final String FIXED = " America/Punta_Arenas Asia/Barnaul Asia/Tomsk Europe/Astrakhan Europe/Saratov Europe/Ulyanovsk ";
  public String getDisplayName(boolean summer, int style, Locale l) {
    if (style != SHORT && style != LONG) throw new IllegalArgumentException("Illegal style: " + style);
    String s = LocaleData.zone(id, summer, style == LONG, l);
    if (s == null) s = summer ? summerName : winterName;
    return FIXED.contains(" " + id + " ") || id.startsWith("GMT") || s.contains("(+") ? s : LocaleData.digits(s, l);
  }
  public final String getDisplayName(boolean summer, int style) { return getDisplayName(summer, style, Locale.getDefault(Locale.Category.DISPLAY)); }
  public final String getDisplayName(Locale l) { return getDisplayName(false, LONG, l); }
  public int getRawOffset() { return (normal() >= 0 ? normal() : rule != null ? rule.both ? Math.min(rule.winter, rule.summer) : rule.winter : offset[offset.length - 1]) * 1000; }
  public String getID() { return id; }
  public final String getDisplayName() { return getDisplayName(false, LONG); }

  /** Three letters that Java knows beside the files. */
  private static final String FORMER = " ACT=Australia/Darwin AET=Australia/Sydney AGT=America/Argentina/Buenos_Aires ART=Africa/Cairo AST=America/Anchorage BET=America/Sao_Paulo BST=Asia/Dhaka CAT=Africa/Harare CNT=America/St_Johns CST=America/Chicago"
      + " CTT=Asia/Shanghai EAT=Africa/Addis_Ababa ECT=Europe/Paris IET=America/Indiana/Indianapolis IST=Asia/Kolkata JST=Asia/Tokyo MIT=Pacific/Apia NET=Asia/Yerevan NST=Pacific/Auckland PLT=Asia/Karachi PNT=America/Phoenix PRT=America/Puerto_Rico PST=America/Los_Angeles SST=Pacific/Guadalcanal VST=Asia/Ho_Chi_Minh ";
  /** The zone by its name in Java, or null. */
  private static TimeZone known(String id) {
    TimeZone z = custom(id);
    if (z != null) return z;
    int k = FORMER.indexOf(" " + id + "=");
    String file = k < 0 ? id : FORMER.substring(k + id.length() + 2, FORMER.indexOf(' ', k + 1));
    try (InputStream in = Resources.library("zones.txt")) {
      for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).split("\n")) {
        String[] p = l.split(" ");
        if (!("," + p[2] + ",").contains("," + id + ",")) continue;
        z = new TimeZone(id, p[0], p[1]);
        int f = "EST MST HST ".indexOf(id + " "); // these are places in newer files
        if (f >= 0 && id.length() == 3) { z.offset[0] = (f == 0 ? -5 : f == 4 ? -7 : -10) * 3600; return z; }
        return z.read(file(FILES + file)) || p[0].equals("UTC") || p[0].equals("GMT") && p[1].equals("GMT") ? z : null;
      }
    } catch (IOException e) { }
    return null;
  }
  private static TimeZone fixed(int seconds) {
    int m = Math.abs(seconds) / 60;
    String s = m == 0 ? "GMT" : "GMT" + (seconds < 0 ? "-" : "+") + DateText.two(m / 60) + ":" + DateText.two(m % 60);
    TimeZone z = new TimeZone(s, s, s);
    z.offset[0] = seconds;
    return z;
  }
  /** `GMT+3`, `GMT-0330`, `GMT+03:30`. */
  private static TimeZone custom(String s) {
    int n = s.length(), k = 5, h, m = 0;
    if (n < 5 || !s.startsWith("GMT") || s.charAt(3) != '+' && s.charAt(3) != '-') return null;
    for (int i = 4; i < n; i++) if (!(s.charAt(i) >= '0' && s.charAt(i) <= '9' || s.charAt(i) == ':' && i == n - 3 && i <= 6 && i > 4)) return null;
    String d = s.substring(4).replace(":", "");
    if (d.length() > 4) return null;
    if (d.length() <= 2) h = Integer.parseInt(d); else { h = Integer.parseInt(d) / 100; m = Integer.parseInt(d) % 100; }
    return h > 23 || m > 59 ? null : fixed((s.charAt(3) == '-' ? -60 : 60) * (h * 60 + m));
  }
  public static TimeZone getTimeZone(String id) { TimeZone z = known(id); return z != null ? z : fixed(0); }

  /** The zone of the system: from TZ, or from where /etc/localtime leads. */
  private static String system() {
    String s = System.getenv("TZ");
    if (s == null || s.isEmpty()) {
      byte[] b = new byte[4096];
      int n = Sys.readlink(Host.bytes("/etc/localtime\0"), b);
      if (n > 0) { String to = Host.text(b, 0, n); int k = to.indexOf("zoneinfo/"); return k < 0 ? null : to.substring(k + 9); }
      b = file("/etc/localtime");
      return b == null ? null : same(b, "");
    }
    if (s.startsWith(":")) s = s.substring(1);
    return s.startsWith("posix/") ? s.substring(6) : s;
  }
  /** The zone whose file is the same. */
  private static String same(byte[] b, String dir) {
    if (dir.isEmpty()) for (String s : new String[] {"UTC", "GMT"}) if (Arrays.equals(file(FILES + s), b)) return s;
    String[] l = new File(FILES + dir).list();
    if (l != null) for (String s : l) {
      if (s.startsWith(".") || s.equals("ROC") || s.equals("posixrules") || s.equals("localtime") || dir.isEmpty() && (s.equals("posix") || s.equals("right"))) continue;
      File f = new File(FILES + dir + s);
      String r = f.isDirectory() ? same(b, dir + s + "/") : f.length() == b.length && Arrays.equals(file(f.getPath()), b) ? dir + s : null;
      if (r != null) return r;
    }
    return null;
  }
  public static synchronized TimeZone getDefault() {
    if (dflt != null) return dflt;
    String id = System.getProperty("user.timezone");
    boolean told = id != null && !id.isEmpty();
    if (!told) id = system();
    TimeZone z = id == null ? null : known(id);
    if (z == null && !told) {
      // One that Java does not know: only the hours that it is away from Greenwich now.
      z = fixed(0);
      Rule r = id == null ? null : Rule.of(id);
      if (r != null) z.rule = r; else z.read(file(id == null ? "/etc/localtime" : id.startsWith("/") ? id : FILES + id));
      z = fixed(z.getOffset(System.currentTimeMillis()) / 1000);
    }
    return dflt = z == null ? fixed(0) : z;
  }
  public static synchronized void setDefault(TimeZone z) { dflt = z; }
  public boolean equals(Object o) { return o instanceof TimeZone && id.equals(((TimeZone) o).id); }
  public int hashCode() { return id.hashCode(); }
}
