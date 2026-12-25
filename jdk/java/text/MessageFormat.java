package java.text;

import java.util.*;

/** Texts with places for arguments: `{0}`, `{1,number,#.#}`, `{2,date,short}`, `{3,choice,0#no files|1#a file}`. */
public class MessageFormat extends Format {
  private List<String> texts = new ArrayList<>(); // one more than there are places
  private List<Integer> places = new ArrayList<>();
  private List<Format> formats = new ArrayList<>();
  private Locale locale;
  public MessageFormat(String pattern) { this(pattern, Locale.getDefault(Locale.Category.FORMAT)); }
  public MessageFormat(String pattern, Locale l) { locale = l; applyPattern(pattern); }
  public Object clone() {
    MessageFormat f = (MessageFormat) super.clone();
    f.texts = new ArrayList<>(texts);
    f.places = new ArrayList<>(places);
    f.formats = new ArrayList<>();
    for (Format x : formats) f.formats.add(x == null ? null : (Format) x.clone());
    return f;
  }
  public boolean equals(Object obj) {
    if (obj == null || getClass() != obj.getClass()) return false;
    MessageFormat f = (MessageFormat) obj;
    return Objects.equals(locale, f.locale) && texts.equals(f.texts) && places.equals(f.places) && formats.equals(f.formats);
  }
  public int hashCode() { return String.join("", texts).hashCode(); }
  public void setLocale(Locale l) { locale = l; }
  public Locale getLocale() { return locale; }
  public static String format(String pattern, Object... arguments) { return new MessageFormat(pattern).text(arguments); }

  public void applyPattern(String pattern) {
    texts.clear();
    places.clear();
    formats.clear();
    StringBuilder text = new StringBuilder(), arg = new StringBuilder();
    boolean quoted = false;
    int depth = 0;
    for (int i = 0; i < pattern.length(); i++) {
      char c = pattern.charAt(i);
      if (depth == 0) {
        if (c == '\'') { if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '\'') { text.append(c); i++; } else quoted = !quoted; }
        else if (c == '{' && !quoted) { depth = 1; texts.add(text.toString()); text.setLength(0); }
        else text.append(c);
        continue;
      }
      if (quoted) { arg.append(c); if (c == '\'') quoted = false; }
      else if (c == '\'') { arg.append(c); quoted = true; }
      else if (c == '{') { depth++; arg.append(c); }
      else if (c == '}' && --depth == 0) { place(arg.toString()); arg.setLength(0); }
      else arg.append(c);
    }
    if (depth == 1) throw new IllegalArgumentException("Unmatched braces in the pattern.");
    if (depth == 0) texts.add(text.toString()); // Java leaves the rest out if a brace inside of a place is open
  }
  private void place(String s) {
    int i = s.indexOf(','), j = i < 0 ? -1 : s.indexOf(',', i + 1), n;
    String number = i < 0 ? s : s.substring(0, i), kind = i < 0 ? "" : s.substring(i + 1, j < 0 ? s.length() : j), style = j < 0 ? "" : s.substring(j + 1);
    try { n = Integer.parseInt(number); } catch (NumberFormatException e) { throw new IllegalArgumentException("can't parse argument number: " + number, e); }
    if (n < 0) throw new IllegalArgumentException("negative argument number: " + number);
    if (n >= 10000) throw new IllegalArgumentException(n + " exceeds the ArgumentIndex implementation limit");
    places.add(n);
    formats.add(kind.isEmpty() ? null : format(kind, style));
  }
  private static int key(String s, String... of) { String t = s.trim().toLowerCase(Locale.ROOT); for (int i = 0; i < of.length; i++) if (of[i].equals(s) || of[i].equals(t)) return i; return -1; }
  private Format format(String kind, String style) {
    int k = key(kind, "number", "date", "time", "choice");
    if (k < 0) throw new IllegalArgumentException("unknown format type: " + kind);
    if (k == 0) {
      switch (key(style, "", "currency", "percent", "integer")) {
        case 0: return NumberFormat.getInstance(locale);
        case 1: return NumberFormat.getInstance(locale);
        case 2: return NumberFormat.getPercentInstance(locale);
        case 3: return NumberFormat.getIntegerInstance(locale);
        default: return new DecimalFormat(style, DecimalFormatSymbols.getInstance(locale));
      }
    }
    if (k == 3) { try { return new ChoiceFormat(style); } catch (Exception e) { throw new IllegalArgumentException("Choice Pattern incorrect: " + style, e); } }
    int s = key(style, "full", "long", "medium", "short");
    if (style.isEmpty()) s = DateFormat.DEFAULT;
    return s >= 0 ? k == 1 ? DateFormat.getDateInstance(s, locale) : DateFormat.getTimeInstance(s, locale) : new SimpleDateFormat(style, locale);
  }

  public final String format(Object[] a) { return text(a); }
  String text(Object o) {
    Object[] a = (Object[]) o;
    StringBuilder b = new StringBuilder(texts.get(0));
    for (int i = 0; i < places.size(); i++) {
      int n = places.get(i);
      if (a == null || n >= a.length) b.append('{').append(n).append('}');
      else if (a[n] == null) b.append("null");
      else if (formats.get(i) != null) { String s = formats.get(i).format(a[n]); b.append(formats.get(i) instanceof ChoiceFormat && s.indexOf('{') >= 0 ? new MessageFormat(s, locale).text(a) : s); }
      else if (a[n] instanceof Number) b.append(NumberFormat.getInstance(locale).format(a[n]));
      else if (a[n] instanceof Date) b.append(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(a[n]));
      else b.append(a[n]);
      b.append(texts.get(i + 1));
    }
    return b.toString();
  }
  public Format[] getFormats() { return formats.toArray(new Format[0]); }
  public void setFormat(int i, Format newFormat) { formats.set(i, newFormat); }
  public void setFormats(Format[] newFormats) { for (int i = 0; i < newFormats.length && i < formats.size(); i++) formats.set(i, newFormats[i]); }
}
