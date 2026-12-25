package java.text;

import java.util.*;

/** Texts for ranges of numbers: `0#none|1#one|1<many`. */
public class ChoiceFormat extends NumberFormat {
  private double[] limits;
  private String[] texts;
  public ChoiceFormat(String newPattern) { applyPattern(newPattern); }
  public ChoiceFormat(double[] limits, String[] formats) { setChoices(limits, formats); }
  public void setChoices(double[] l, String[] formats) { if (l.length != formats.length) throw new IllegalArgumentException("Input arrays must be of the same length."); limits = l.clone(); texts = formats.clone(); }
  public double[] getLimits() { return limits.clone(); }
  public Object[] getFormats() { return texts.clone(); }
  public void applyPattern(String newPattern) {
    List<Double> l = new ArrayList<>();
    List<String> t = new ArrayList<>();
    StringBuilder number = new StringBuilder(), text = new StringBuilder(), b = number;
    boolean quoted = false;
    double limit = 0, last = Double.NaN;
    for (int i = 0; i < newPattern.length(); i++) {
      char c = newPattern.charAt(i);
      if (c == '\'') { if (i + 1 < newPattern.length() && newPattern.charAt(i + 1) == '\'') { b.append('\''); i++; } else quoted = !quoted; }
      else if (quoted) b.append(c);
      else if ((c == '<' || c == '#' || c == '\u2264') && b == number) {
        String s = number.toString();
        if (s.isEmpty()) throw new IllegalArgumentException("Each interval must contain a number before a format");
        limit = s.equals("\u221e") ? Double.POSITIVE_INFINITY : s.equals("-\u221e") ? Double.NEGATIVE_INFINITY : Double.parseDouble(s);
        if (c == '<' && !Double.isInfinite(limit)) limit = nextDouble(limit);
        if (limit <= last) throw new IllegalArgumentException("Incorrect order of intervals, must be in ascending order");
        number.setLength(0);
        b = text;
      } else if (c == '|') { l.add(limit); t.add(text.toString()); last = limit; text.setLength(0); b = number; }
      else b.append(c);
    }
    if (b == text) { l.add(limit); t.add(text.toString()); }
    limits = new double[l.size()];
    for (int i = 0; i < limits.length; i++) limits[i] = l.get(i);
    texts = t.toArray(new String[0]);
  }
  public String toPattern() {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < limits.length; i++) {
      if (i > 0) b.append('|');
      double less = previousDouble(limits[i]), a = Math.abs(Math.IEEEremainder(limits[i], 1.0)), c = Math.abs(Math.IEEEremainder(less, 1.0));
      String s;
      if (a < c) { s = "" + limits[i]; b.append(Double.isInfinite(limits[i]) ? limits[i] > 0 ? "\u221e" : "-\u221e" : s.endsWith(".0") ? s.substring(0, s.length() - 2) : s).append('#'); }
      else { s = "" + less; b.append(limits[i] == Double.POSITIVE_INFINITY ? "\u221e" : limits[i] == Double.NEGATIVE_INFINITY ? "-\u221e" : s.endsWith(".0") ? s.substring(0, s.length() - 2) : s).append('<'); }
      String t = texts[i];
      boolean q = t.indexOf('<') >= 0 || t.indexOf('#') >= 0 || t.indexOf('\u2264') >= 0 || t.indexOf('|') >= 0;
      b.append(q ? "'" : "").append(t.replace("'", "''")).append(q ? "'" : "");
    }
    return b.toString();
  }
  String number(double d, boolean quick) { if (limits.length == 0) return ""; int i = 0; while (i < limits.length && d >= limits[i]) i++; return texts[Math.max(i - 1, 0)]; }
  String integer(long l) { return number((double) l, false); }
  public Number parse(String text, ParsePosition status) {
    int start = status.index, best = start;
    double v = Double.NaN;
    for (int i = 0; i < texts.length; i++) if (text.startsWith(texts[i], start) && start + texts[i].length() > best) { best = start + texts[i].length(); v = limits[i]; if (best == text.length()) break; }
    status.index = best;
    if (best == start) status.errorIndex = best;
    return v;
  }
  public static final double nextDouble(double d) { return Math.nextUp(d); }
  public static final double previousDouble(double d) { return Math.nextDown(d); }
  public boolean equals(Object obj) { return obj != null && getClass() == obj.getClass() && Arrays.equals(limits, ((ChoiceFormat) obj).limits) && Arrays.equals(texts, ((ChoiceFormat) obj).texts); }
  public int hashCode() { return limits.length == 0 ? 0 : limits.length ^ texts[texts.length - 1].hashCode(); }
  public Object clone() { return new ChoiceFormat(limits, texts); }
}
