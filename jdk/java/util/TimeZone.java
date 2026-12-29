package java.util;

import java.io.*;

/** Time zones from the files in /usr/share/zoneinfo, with the names that Java gives them. Where these are missing, as on Windows, there is a copy of the rules that Java 21.0.13 has: resources/tables/zone-data.txt. */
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

  /**
   * `EST5EDT,M3.2.0,M11.1.0`: a zone in the notation of POSIX, which ends the files and may stand in TZ. Java leaves TZ to the C library, and that takes any text: what it can't read is left as it is, 0 at the beginning, and no
   * offset gets larger than 24:59:59.
   */
  private static final class Rule {
    private final String s;
    private int at;
    int winter, summer; // seconds east of Greenwich
    boolean both;
    private final int[] kind = {'D', 'D'}, month = new int[2], week = new int[2], day = new int[2], time = new int[2];
    Rule(String s) {
      this.s = s;
      if (!name() || !digit(c()) && c() != '+' && c() != '-' || !offset(0)) return;
      if (c() == 0) return;
      both = true;
      summer = 0;
      if (name() && !offset(1)) summer = winter + 3600;
      if (change(0)) change(1);
    }
    /** The character that comes next; 0 at the end. */
    private char c() { return at < s.length() ? s.charAt(at) : 0; }
    private static boolean digit(char c) { return c >= '0' && c <= '9'; }
    private static boolean letter(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }
    /** At least three letters, or letters, digits and signs between < and >. */
    private boolean name() {
      int a = at;
      while (letter(c())) at++;
      if (at >= a + 3) return true;
      at = a;
      if (c() != '<') return false;
      at++;
      while (letter(c()) || digit(c()) || c() == '+' || c() == '-') at++;
      if (c() == '>' && at >= a + 4) { at++; return true; }
      at = a;
      return false;
    }
    /** What `scanf` takes for a short number: blanks and a sign may stand in front, and 16 bits of it count. -1 if there is none. */
    private int number() {
      int a = at;
      while (c() == ' ' || c() >= '\t' && c() <= '\r') at++;
      boolean minus = c() == '-';
      if (minus || c() == '+') at++;
      int b = at, v = 0;
      while (digit(c())) v = v * 10 + s.charAt(at++) - '0';
      if (at == b) { at = a; return -1; }
      return (minus ? -v : v) & 0xffff;
    }
    /** Hours, minutes and seconds, as many as there are; -1 for the hours if there is nothing. */
    private int[] clock() {
      int[] v = {-1, 0, 0};
      for (int i = 0; i < 3; i++) {
        int a = at;
        if (i > 0) { if (c() != ':') break; at++; }
        int n = number();
        if (n < 0) { at = a; break; }
        v[i] = n;
      }
      return v;
    }
    private boolean offset(int i) {
      boolean east = c() == '-';
      if (east || c() == '+') at++;
      int[] v = clock();
      if (v[0] < 0) return false;
      int n = Math.min(v[0], 24) * 3600 + Math.min(v[1], 59) * 60 + Math.min(v[2], 59);
      if (i == 0) winter = summer = east ? n : -n; else summer = east ? n : -n;
      return true;
    }
    /** When summer begins or ends. Without a text these are the days of the United States. */
    private boolean change(int i) {
      if (c() == ',') at++;
      if (c() == 'J' || digit(c())) {
        if (c() == 'J') { kind[i] = 'J'; at++; if (!digit(c())) return false; }
        int n = 0;
        while (digit(c())) n = Math.min(1000, n * 10 + s.charAt(at++) - '0');
        if (n > 365 || kind[i] == 'J' && n == 0) return false;
        day[i] = n;
      } else if (c() == 'M') {
        kind[i] = 'M';
        // What is read of a day that is wrong in the end stays all the same.
        int[][] to = {month, week, day};
        for (int k = 0; k < 3; k++) {
          if (k > 0 && c() != '.') return false;
          at++;
          int n = number();
          if (n < 0) return false;
          to[k][i] = n;
        }
        if (month[i] < 1 || month[i] > 12 || week[i] < 1 || week[i] > 5 || day[i] > 6) return false;
      } else if (c() == 0) { kind[i] = 'M'; month[i] = i == 0 ? 3 : 11; week[i] = 2 - i; } else return false;
      if (c() != 0 && c() != '/' && c() != ',') return false;
      time[i] = 7200;
      if (c() != '/') return true;
      at++;
      time[i] = 0;
      if (c() == 0) return false;
      boolean minus = c() == '-';
      if (minus) at++;
      int[] v = clock();
      time[i] = (v[0] < 0 ? 2 : v[0]) * 3600 + v[1] * 60 + v[2];
      if (minus) time[i] = -time[i];
      return true;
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
      int y = DateText.year(Math.floorDiv(t, 86400L));
      long a = change(0, y) - winter, b = change(1, y) - summer;
      return a <= b ? t >= a && t < b : t >= a || t < b;
    }
  }

  private static int be(byte[] b, int i) { return (b[i] & 0xff) << 24 | (b[i + 1] & 0xff) << 16 | (b[i + 2] & 0xff) << 8 | b[i + 3] & 0xff; }
  private static byte[] file(String path) { try (InputStream in = new FileInputStream(path)) { return in.readAllBytes(); } catch (IOException e) { return null; } }
  /** Reads what a zone does: from the files of the system, or from our own. */
  private static byte[] rules(String name) { byte[] b = Sys.windows() ? null : file(FILES + name); return b != null ? b : own(name); }
  /** For each different zone a line with its names, two bytes for the length, and what its file would have. */
  private static byte[] all;
  private static synchronized byte[] own(String name) {
    if (all == null) {
      all = new byte[0];
      try (InputStream in = Resources.table("zone-data.txt")) { if (in != null) all = new java.util.zip.GZIPInputStream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(in.readAllBytes()))).readAllBytes(); } catch (IOException e) { }
    }
    for (int i = 0; i < all.length; ) {
      int e = i;
      while (all[e] != '\n') e++;
      int n = (all[e + 1] & 0xff) << 8 | all[e + 2] & 0xff;
      if ((" " + new String(all, i, e - i, java.nio.charset.StandardCharsets.ISO_8859_1) + " ").contains(" " + name + " ")) return Arrays.copyOfRange(all, e + 3, e + 3 + n);
      i = e + 3 + n;
    }
    return null;
  }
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
      if (z > e) rule = new Rule(new String(b, e, z - e, java.nio.charset.StandardCharsets.ISO_8859_1));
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
  public String getDisplayName(boolean summer, int style, Locale locale) {
    if (style != SHORT && style != LONG) throw new IllegalArgumentException("Illegal style: " + style);
    String s = LocaleData.zone(id, summer, style == LONG, locale);
    if (s == null) s = summer ? summerName : winterName;
    return FIXED.contains(" " + id + " ") || id.startsWith("GMT") || s.contains("(+") ? s : LocaleData.digits(s, locale);
  }
  public final String getDisplayName(boolean summer, int style) { return getDisplayName(summer, style, Locale.getDefault(Locale.Category.DISPLAY)); }
  public final String getDisplayName(Locale locale) { return getDisplayName(false, LONG, locale); }
  public int getRawOffset() { return (normal() >= 0 ? normal() : rule != null ? rule.both ? Math.min(rule.winter, rule.summer) : rule.winter : offset[offset.length - 1]) * 1000; }
  public String getID() { return id; }
  public void setID(String ID) { if (ID == null) throw new NullPointerException(); id = ID; }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
  public final String getDisplayName() { return getDisplayName(false, LONG); }

  /** Three letters that Java knows beside the files. */
  private static final String FORMER = " ACT=Australia/Darwin AET=Australia/Sydney AGT=America/Argentina/Buenos_Aires ART=Africa/Cairo AST=America/Anchorage BET=America/Sao_Paulo BST=Asia/Dhaka CAT=Africa/Harare CNT=America/St_Johns CST=America/Chicago"
      + " CTT=Asia/Shanghai EAT=Africa/Addis_Ababa ECT=Europe/Paris IET=America/Indiana/Indianapolis IST=Asia/Kolkata JST=Asia/Tokyo MIT=Pacific/Apia NET=Asia/Yerevan NST=Pacific/Auckland PLT=Asia/Karachi PNT=America/Phoenix PRT=America/Puerto_Rico PST=America/Los_Angeles SST=Pacific/Guadalcanal VST=Asia/Ho_Chi_Minh ";
  /** The list of names: a line for each pair of them, for winter and summer, and behind that all zones that have them. */
  private static String names;
  /** Zones that somebody has asked for. */
  private static final Map<String, TimeZone> ASKED = new HashMap<>();
  /** The zone by its name in Java, or null. Each caller gets one of its own. */
  private static synchronized TimeZone known(String id) {
    if (id == null) throw new NullPointerException();
    TimeZone z = ASKED.get(id);
    if (z == null && (z = search(id)) != null) ASKED.put(id, z);
    return z == null ? null : (TimeZone) z.clone();
  }
  private static TimeZone search(String id) {
    TimeZone z = custom(id);
    if (z != null) return z;
    if (names == null) try (InputStream in = Resources.library("zones.txt")) { names = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1); } catch (IOException e) { return null; }
    int i = -1, n = id.length();
    if (n == 0 || id.indexOf(' ') >= 0 || id.indexOf(',') >= 0 || id.indexOf('\n') >= 0) return null;
    // In front of a zone there is a comma, or the blank behind the second name; the names have blanks before and behind them, too.
    do {
      i = names.indexOf(id, i + 1);
      if (i < 0) return null;
    } while (i == 0 || names.charAt(i - 1) != ',' && names.charAt(i - 1) != ' ' || i + n < names.length() && names.charAt(i + n) != ',' && names.charAt(i + n) != '\n');
    int a = names.lastIndexOf('\n', i) + 1, b = names.indexOf(' ', a), c = names.indexOf(' ', b + 1);
    z = new TimeZone(id, names.substring(a, b), names.substring(b + 1, c));
    int f = "EST MST HST ".indexOf(id + " "); // these are places in newer files
    if (f >= 0 && n == 3) { z.offset[0] = (f == 0 ? -5 : f == 4 ? -7 : -10) * 3600; return z; }
    z.rule = old(id);
    int k = FORMER.indexOf(" " + id + "=");
    String file = k < 0 ? id : FORMER.substring(k + n + 2, FORMER.indexOf(' ', k + 1));
    // The file of UTC says nothing that is not known.
    return z.rule != null || z.winterName.equals("UTC") || z.read(rules(file)) || z.winterName.equals("GMT") && z.summerName.equals("GMT") ? z : null;
  }
  private static TimeZone fixed(int seconds) { return fixed(seconds, seconds < 0); }
  private static TimeZone fixed(int seconds, boolean minus) {
    int a = Math.abs(seconds);
    String s = "GMT" + (minus ? "-" : "+") + DateText.two(a / 3600) + ":" + DateText.two(a / 60 % 60) + (a % 60 == 0 ? "" : ":" + DateText.two(a % 60));
    TimeZone z = new TimeZone(s, s, s);
    z.offset[0] = seconds;
    return z;
  }
  private static TimeZone gmt() { TimeZone z = new TimeZone("GMT", "GMT", "GMT"); return z; }
  /** `GMT+3`, `GMT-0330`, `GMT+03:30`, `GMT+3:30:15`. */
  private static TimeZone custom(String s) {
    int n = s.length(), part = 0, all = 0, digits = 0, dots = 0;
    if (n < 5 || !s.startsWith("GMT") || s.charAt(3) != '+' && s.charAt(3) != '-') return null;
    for (int i = 4; i < n; i++) {
      char c = s.charAt(i);
      if (c == ':') { if (digits == 0 || digits > 2 || dots == 2 || part >= (dots == 0 ? 24 : 60)) return null; all = all * 60 + part; dots++; part = digits = 0; }
      else if (c >= '0' && c <= '9') { part = part * 10 + c - '0'; if (++digits > 4) return null; } else return null;
    }
    if (dots == 0) {
      all = digits > 2 ? part / 100 * 3600 + part % 100 * 60 : part * 3600;
      if (digits > 2 ? part / 100 > 23 || part % 100 > 59 : part > 23) return null;
    } else { if (digits != 2 || part > 59) return null; all = dots == 1 ? all * 3600 + part * 60 : all * 60 + part; }
    boolean minus = s.charAt(3) == '-';
    return fixed(minus ? -all : all, minus);
  }
  /** Names of System V, which Java still knows but whose files are gone: the hours, and the letters of the summer in those that have one. */
  private static final String OLD = " AST4ADT CST6CDT EST5EDT MST7MDT PST8PDT YST9YDT AST4 CST6 EST5 HST10 MST7 PST8 YST9 ";
  private static Rule old(String id) {
    if (!id.startsWith("SystemV/") || !OLD.contains(" " + id.substring(8) + " ")) return null;
    String s = id.substring(8);
    return new Rule(s.length() > 5 ? s + ",M4.5.0,M10.5.0" : s);
  }
  public static TimeZone getTimeZone(String ID) { TimeZone z = known(ID); return z != null ? z : gmt(); }

  /** The zone of the system: from TZ, or from where /etc/localtime leads. */
  private static String system() {
    if (Sys.windows()) return ofWindows();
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
  /** The zone that Windows has, by its name there and the user's country. If summer time is switched off, only the hours count. */
  private static String ofWindows() {
    byte[] b = new byte[1024];
    int n = Sys.named(3, new byte[1], b);
    if (n <= 0) return null;
    String[] w = Host.text(b, 0, n).split("\t", -1);
    if (!w[2].isEmpty()) { int m = Integer.parseInt(w[2]); return m == 0 ? "GMT" : fixed(m * 60).id; }
    String l = null;
    try (InputStream in = Resources.table("zones-of-windows.txt")) { if (in != null) l = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1); } catch (IOException e) { }
    if (l == null) return null;
    for (String country : new String[] {w[1], "001"}) { int i = ("\n" + l).indexOf("\n" + w[0] + "\t" + country + "\t"); if (i >= 0) { i += w[0].length() + country.length() + 2; return l.substring(i, l.indexOf('\n', i)); } }
    return null;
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
  /** The default is found when somebody asks for it first, and Java writes it into the property then. */
  public static synchronized TimeZone getDefault() {
    if (dflt != null) return (TimeZone) dflt.clone();
    String told = System.getProperty("user.timezone"), id = told == null || told.isEmpty() ? system() : told;
    TimeZone z = id == null ? null : known(id);
    if (z == null) { id = now(); z = custom(id); if (z == null) z = gmt(); }
    System.setProperty("user.timezone", id);
    dflt = z;
    return (TimeZone) z.clone();
  }
  /**
   * The name for a zone that Java does not know: only how far the C library says the machine is away from Greenwich now. It is GMT if a clock shows the same hour and minute there, so a whole day is nothing. A name with more
   * than 23 hours stays in the property, but as a zone it is GMT, too.
   */
  private static String now() {
    TimeZone z = gmt();
    String tz = System.getenv("TZ");
    if (tz != null && tz.startsWith(":")) tz = tz.substring(1);
    if (tz == null) z.read(file("/etc/localtime"));
    else if (!tz.isEmpty() && !z.read(tz.startsWith("/") ? file(tz) : rules(tz))) z.rule = new Rule(tz);
    long t = System.currentTimeMillis() / 1000;
    int away = z.getOffset(t * 1000) / 1000;
    return (t + away) / 60 % 1440 == t / 60 % 1440 ? "GMT" : "GMT" + DateText.zone(away, ":");
  }
  public static synchronized void setDefault(TimeZone zone) { dflt = zone == null ? null : (TimeZone) zone.clone(); }
  public boolean equals(Object o) { return o instanceof TimeZone && id.equals(((TimeZone) o).id); }
  public int hashCode() { return id.hashCode(); }
}
