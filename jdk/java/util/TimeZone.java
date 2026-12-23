package java.util;

import java.io.*;

/** Time zones from the files in /usr/share/zoneinfo. */
public class TimeZone implements Cloneable, java.io.Serializable {
  private static TimeZone dflt;
  private final String id;
  private long[] from = {};
  private int[] offset = {0};   // one more than `from`: the first is for the time before
  private String[] names = {"UTC"};
  private TimeZone(String id) { this.id = id; }

  private static int be(byte[] b, int i) { return (b[i] & 0xff) << 24 | (b[i + 1] & 0xff) << 16 | (b[i + 2] & 0xff) << 8 | b[i + 3] & 0xff; }
  /** Reads a compiled zone; takes the part with 64-bit times. */
  private boolean read(String path) {
    byte[] b;
    try (InputStream in = new FileInputStream(path)) { b = in.readAllBytes(); } catch (IOException e) { return false; }
    if (b.length < 44 || b[0] != 'T' || b[1] != 'Z') return false;
    int at = 0, size = 4;
    if (b[4] >= '2') { at = 44 + be(b, 32) * 5 + be(b, 36) * 6 + be(b, 40) + be(b, 28) * 8 + be(b, 24) + be(b, 20); size = 8; }
    int times = be(b, at + 32), types = be(b, at + 36), p = at + 44, idx = p + times * size, ty = idx + times, ab = ty + types * 6;
    from = new long[times];
    offset = new int[times + 1];
    names = new String[times + 1];
    for (int i = 0; i <= times; i++) {
      int k = i == 0 ? 0 : b[idx + i - 1] & 0xff, e = ab + (b[ty + k * 6 + 5] & 0xff), s = e;
      if (i > 0) from[i - 1] = size == 4 ? be(b, p + (i - 1) * 4) : (long) be(b, p + (i - 1) * 8) << 32 | be(b, p + (i - 1) * 8 + 4) & 0xffffffffL;
      offset[i] = be(b, ty + k * 6);
      while (b[e] != 0) e++;
      names[i] = new String(b, s, e - s);
    }
    return true;
  }
  private int index(long ms) { long s = Math.floorDiv(ms, 1000L); int lo = 0, hi = from.length; while (lo < hi) { int m = lo + hi >>> 1; if (from[m] <= s) lo = m + 1; else hi = m; } return lo; }
  public int getOffset(long ms) { return offset[index(ms)] * 1000; }
  String name(long ms) { return names[index(ms)]; }
  public int getRawOffset() { return offset[offset.length - 1] * 1000; }
  public String getID() { return id; }
  public String getDisplayName() { return id; }
  public static TimeZone getTimeZone(String id) {
    TimeZone z = new TimeZone(id);
    if (id.equals("UTC") || id.equals("GMT") || id.indexOf("..") >= 0) return z;
    return z.read("/usr/share/zoneinfo/" + id) ? z : new TimeZone("GMT");
  }
  public static synchronized TimeZone getDefault() {
    if (dflt == null) {
      String id = System.getProperty("user.timezone");
      if (id == null || id.isEmpty()) id = System.getenv("TZ");
      if (id != null && !id.isEmpty()) dflt = getTimeZone(id.startsWith(":") ? id.substring(1) : id);
      else { dflt = new TimeZone("localtime"); dflt.read("/etc/localtime"); }
    }
    return dflt;
  }
  public static synchronized void setDefault(TimeZone z) { dflt = z; }
  public boolean equals(Object o) { return o instanceof TimeZone && id.equals(((TimeZone) o).id); }
  public int hashCode() { return id.hashCode(); }
}
