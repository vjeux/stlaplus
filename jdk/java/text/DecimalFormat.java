package java.text;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Patterns of `#`, `0`, `,`, `.` and `%` with text around them. Rounds half to even, as Java does. */
public class DecimalFormat extends NumberFormat {
  private final String before, after;
  private int minInt, minFrac, maxFrac, group, scale;

  public DecimalFormat() { this("#,##0.###"); }
  public DecimalFormat(String p) {
    int a = 0, z = p.length();
    while (a < z && "#0,.".indexOf(p.charAt(a)) < 0) a++;
    while (z > a && "#0,.".indexOf(p.charAt(z - 1)) < 0) z--;
    before = p.substring(0, a).replace("'", "");
    after = p.substring(z).replace("'", "");
    scale = (before + after).indexOf('%') >= 0 ? 2 : 0;
    String b = p.substring(a, z);
    int dot = b.indexOf('.'), comma = b.lastIndexOf(',');
    String i = dot < 0 ? b : b.substring(0, dot), f = dot < 0 ? "" : b.substring(dot + 1);
    for (char c : i.toCharArray()) if (c == '0') minInt++;
    for (char c : f.toCharArray()) { maxFrac++; if (c == '0') minFrac++; }
    group = comma < 0 ? 0 : i.length() - comma - 1;
  }
  String integer(long l) { return decimal(BigDecimal.valueOf(l), l < 0); }
  String number(double d) {
    if (d != d) return "NaN";
    boolean neg = d < 0 || d == 0 && 1 / d < 0;
    if (Double.isInfinite(d)) return (neg ? "-" : "") + before + "\u221e" + after;
    return decimal(new BigDecimal(d), neg);
  }
  private String decimal(BigDecimal v, boolean neg) {
    String s = v.abs().movePointRight(scale).setScale(maxFrac, RoundingMode.HALF_EVEN).toPlainString();
    int dot = s.indexOf('.');
    String i = dot < 0 ? s : s.substring(0, dot), f = dot < 0 ? "" : s.substring(dot + 1);
    while (f.length() > minFrac && f.endsWith("0")) f = f.substring(0, f.length() - 1);
    if (i.equals("0") && minInt == 0 && !f.isEmpty()) i = "";
    while (i.length() < minInt) i = "0" + i;
    if (group > 0) for (int k = i.length() - group; k > 0; k -= group) i = i.substring(0, k) + "," + i.substring(k);
    boolean zero = (i + f).replace("0", "").replace(",", "").isEmpty();
    return (neg ? "-" : "") + before + (i.isEmpty() && f.isEmpty() ? "0" : i) + (f.isEmpty() ? "" : "." + f) + after;
  }
  public void setMaximumFractionDigits(int n) { maxFrac = n; if (minFrac > n) minFrac = n; }
  public void setMinimumFractionDigits(int n) { minFrac = n; if (maxFrac < n) maxFrac = n; }
  public void setGroupingUsed(boolean b) { group = b ? 3 : 0; }
}
