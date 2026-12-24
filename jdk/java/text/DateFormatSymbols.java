package java.text;

import java.util.*;

/** The words that a locale takes for dates. */
public class DateFormatSymbols implements Cloneable, java.io.Serializable {
  private String[] months, shortMonths, weekdays, shortWeekdays, halves, eras;
  private String letters;
  public DateFormatSymbols() { this(Locale.getDefault(Locale.Category.FORMAT)); }
  public DateFormatSymbols(Locale l) {
    LocaleData.check(l, false);
    LocaleData d = LocaleData.of(l);
    months = Arrays.copyOf(d.names(LocaleData.MONTHS), 13);
    shortMonths = Arrays.copyOf(d.names(LocaleData.SHORT_MONTHS), 13);
    months[12] = shortMonths[12] = "";
    weekdays = new String[8];
    shortWeekdays = new String[8];
    weekdays[0] = shortWeekdays[0] = "";
    System.arraycopy(d.names(LocaleData.DAYS), 0, weekdays, 1, 7);
    System.arraycopy(d.names(LocaleData.SHORT_DAYS), 0, shortWeekdays, 1, 7);
    halves = d.names(LocaleData.HALVES);
    eras = d.names(LocaleData.ERAS);
    letters = d.letters();
  }
  public static final DateFormatSymbols getInstance() { return new DateFormatSymbols(); }
  public static final DateFormatSymbols getInstance(Locale l) { return new DateFormatSymbols(l); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
  public String[] getMonths() { return months.clone(); }
  public void setMonths(String[] a) { months = a.clone(); }
  public String[] getShortMonths() { return shortMonths.clone(); }
  public void setShortMonths(String[] a) { shortMonths = a.clone(); }
  public String[] getWeekdays() { return weekdays.clone(); }
  public void setWeekdays(String[] a) { weekdays = a.clone(); }
  public String[] getShortWeekdays() { return shortWeekdays.clone(); }
  public void setShortWeekdays(String[] a) { shortWeekdays = a.clone(); }
  public String[] getAmPmStrings() { return halves.clone(); }
  public void setAmPmStrings(String[] a) { halves = a.clone(); }
  public String[] getEras() { return eras.clone(); }
  public void setEras(String[] a) { eras = a.clone(); }
  public String getLocalPatternChars() { return letters; }
  public void setLocalPatternChars(String s) { letters = s.toString(); }
  private String all() { return String.join("|", months) + "\n" + String.join("|", shortMonths) + "\n" + String.join("|", weekdays) + "\n" + String.join("|", shortWeekdays) + "\n" + String.join("|", halves) + "\n" + String.join("|", eras) + "\n" + letters; }
  public boolean equals(Object o) { return o == this || o != null && getClass() == o.getClass() && all().equals(((DateFormatSymbols) o).all()); }
  public int hashCode() { return all().hashCode(); }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
}
