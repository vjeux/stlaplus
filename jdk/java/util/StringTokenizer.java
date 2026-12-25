package java.util;

public class StringTokenizer implements Enumeration<Object> {
  private final String s;
  private String delims;
  private final boolean give;
  private int at;
  public StringTokenizer(String str) { this(str, " \t\n\r\f", false); }
  public StringTokenizer(String str, String delim) { this(str, delim, false); }
  public StringTokenizer(String str, String delim, boolean give) { str.length(); s = str; delims = delim; this.give = give; }
  private boolean delim(int i) { return delims.indexOf(s.charAt(i)) >= 0; }
  private int skip(int i) { if (!give) while (i < s.length() && delim(i)) i++; return i; }
  private int scan(int i) { int k = i; while (k < s.length() && !delim(k)) k++; if (give && k == i && k < s.length()) k++; return k; }
  public boolean hasMoreTokens() { return skip(at) < s.length(); }
  public String nextToken() { at = skip(at); if (at >= s.length()) throw new NoSuchElementException(); int from = at; at = scan(at); return s.substring(from, at); }
  public String nextToken(String delim) { delims = delim; return nextToken(); }
  public boolean hasMoreElements() { return hasMoreTokens(); }
  public Object nextElement() { return nextToken(); }
  public int countTokens() { int n = 0; for (int i = skip(at); i < s.length(); i = skip(scan(i))) n++; return n; }
}
