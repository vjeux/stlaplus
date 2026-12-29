package ch.qos.logback.classic.spi;

import ch.qos.logback.classic.Level;
import java.util.Arrays;

/** One message. */
public final class ILoggingEvent {
  public final long time = System.currentTimeMillis();
  public final String thread = Thread.currentThread().getName(), logger, message;
  public final Level level;
  public final Throwable thrown;
  public ILoggingEvent(String l, Level v, String m, Throwable t) { logger = l; level = v; message = m; thrown = t; }

  /** The text with its arguments in place of each `{}`. A backslash in front of it means the two characters themselves, and two backslashes one backslash and an argument. */
  public static String format(String s, Object[] as, int n) {
    StringBuilder r = new StringBuilder(); int i = 0;
    for (int k = 0; k < n; k++) {
      int j = s.indexOf("{}", i); if (j < 0) break;
      if (j > 0 && s.charAt(j - 1) == '\\') {
        r.append(s, i, j - 1);
        if (j > 1 && s.charAt(j - 2) == '\\') { add(r, as[k]); i = j + 2; } else { r.append('{'); i = j + 1; k--; }
      } else { r.append(s, i, j); add(r, as[k]); i = j + 2; }
    }
    return i == 0 ? s : r.append(s, i, s.length()).toString();
  }
  private static void add(StringBuilder r, Object o) {
    if (o instanceof Object[]) r.append(Arrays.deepToString((Object[]) o)); else if (o != null && o.getClass().isArray()) { String t = Arrays.deepToString(new Object[] {o}); r.append(t, 1, t.length() - 1); }
    else try { r.append(o == null ? "null" : o.toString()); } catch (Throwable t) { r.append("[FAILED toString()]"); }
  }
}
