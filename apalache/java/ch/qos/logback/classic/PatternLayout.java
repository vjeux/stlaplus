package ch.qos.logback.classic;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Layout;
import ch.qos.logback.core.spi.ContextAwareBase;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Makes a line of a message by a pattern: `%msg`, `%level`, `%logger{12}`, `%thread`, `%d{...}` and `%n`, each with the least and the greatest width in front (`%-65msg`, `%.-1level`).
 * If the pattern has nothing for a Throwable, its stack goes behind the line, as in Logback.
 */
public final class PatternLayout extends ContextAwareBase implements Layout<ILoggingEvent> {
  private String pattern;
  private boolean started;
  public void setPattern(String p) { pattern = p; }
  public void start() { started = true; }

  public String doLayout(ILoggingEvent e) {
    if (!started) return "";
    StringBuilder r = new StringBuilder(); String p = pattern;
    for (int i = 0; i < p.length(); ) {
      char c = p.charAt(i++); if (c != '%') { r.append(c); continue; }
      boolean left = false, tail = true; int min = 0, max = Integer.MAX_VALUE;
      if (p.charAt(i) == '-') { left = true; i++; }
      while (Character.isDigit(p.charAt(i))) min = min * 10 + p.charAt(i++) - '0';
      // Too much is cut off in front, and with a minus behind the point at the end.
      if (p.charAt(i) == '.') { i++; if (p.charAt(i) == '-') { tail = false; i++; } max = 0; while (Character.isDigit(p.charAt(i))) max = max * 10 + p.charAt(i++) - '0'; }
      int b = i; while (i < p.length() && Character.isLetter(p.charAt(i))) i++;
      String w = p.substring(b, i), o = null; if (i < p.length() && p.charAt(i) == '{') { int z = p.indexOf('}', i); o = p.substring(i + 1, z).trim(); i = z + 1; if (o.length() > 1 && o.charAt(0) == '"') o = o.substring(1, o.length() - 1); }
      String s;
      switch (w) {
        case "n": s = System.lineSeparator(); break;
        case "msg": s = e.message; break;
        case "level": s = e.level.levelStr; break;
        case "thread": s = e.thread; break;
        case "logger": s = o == null ? e.logger : shorter(e.logger, Integer.parseInt(o)); break;
        case "d": s = DateTimeFormatter.ofPattern(o).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(e.time)); break;
        default: s = "%PARSER_ERROR[" + w + "]";
      }
      if (s == null) s = min > 0 || max < Integer.MAX_VALUE ? "" : "null";
      if (s.length() > max) s = tail ? s.substring(s.length() - max) : s.substring(0, max);
      int fill = min - s.length(); if (left) r.append(s); for (; fill > 0; fill--) r.append(' '); if (!left) r.append(s);
    }
    if (e.thrown != null) trace(r, e.thrown, null, "", "");
    return r.toString();
  }

  /** If a name has `n` letters or more, its parts before the last one get shorter, from the left, until it's short enough: down to one letter each. The first one always does. */
  static String shorter(String name, int n) {
    if (n == 0) { int i = name.lastIndexOf('.'); return i < 0 ? name : name.substring(i + 1); }
    if (name.length() < n) return name;
    String[] l = name.split("\\.", -1); int left = name.lastIndexOf('.'), over = left - Math.max(0, n - name.length() + left); StringBuilder r = new StringBuilder();
    for (int i = 0; i < l.length - 1; i++) { String s = l[i]; if ((i == 0 || over > 0) && s.length() > 1) { over -= s.length() - 1; s = s.substring(0, 1); } r.append(s).append('.'); }
    return r.append(l[l.length - 1]).toString();
  }

  private static void trace(StringBuilder r, Throwable t, StackTraceElement[] outer, String indent, String what) {
    String nl = System.lineSeparator(); r.append(indent).append(what).append(t.getClass().getName()); if (t.getMessage() != null) r.append(": ").append(t.getMessage()); r.append(nl);
    StackTraceElement[] l = t.getStackTrace(); int same = 0; if (outer != null) while (same < l.length && same < outer.length && l[l.length - 1 - same].equals(outer[outer.length - 1 - same])) same++;
    for (int i = 0; i < l.length - same; i++) r.append(indent).append("\tat ").append(l[i]).append(nl);
    if (same > 0) r.append(indent).append("\t... ").append(same).append(" common frames omitted").append(nl);
    for (Throwable s : t.getSuppressed()) trace(r, s, l, indent + "\t", "Suppressed: ");
    if (t.getCause() != null) trace(r, t.getCause(), l, indent, "Caused by: ");
  }
}
