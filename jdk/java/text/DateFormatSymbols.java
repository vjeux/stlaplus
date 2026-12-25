package java.text;

import java.util.*;

/** The words that a locale takes for dates. */
public class DateFormatSymbols implements Cloneable, java.io.Serializable {
  private String[] months, shortMonths, weekdays, shortWeekdays, halves, eras;
  private String letters;
  public DateFormatSymbols() { this(Locale.getDefault(Locale.Category.FORMAT)); }
  public DateFormatSymbols(Locale locale) {
    LocaleData.check(locale, false);
    LocaleData d = LocaleData.of(locale);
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
  public static final DateFormatSymbols getInstance(Locale locale) { return new DateFormatSymbols(locale); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
  public String[] getMonths() { return months.clone(); }
  public void setMonths(String[] newMonths) { months = newMonths.clone(); }
  public String[] getShortMonths() { return shortMonths.clone(); }
  public void setShortMonths(String[] newShortMonths) { shortMonths = newShortMonths.clone(); }
  public String[] getWeekdays() { return weekdays.clone(); }
  public void setWeekdays(String[] newWeekdays) { weekdays = newWeekdays.clone(); }
  public String[] getShortWeekdays() { return shortWeekdays.clone(); }
  public void setShortWeekdays(String[] newShortWeekdays) { shortWeekdays = newShortWeekdays.clone(); }
  public String[] getAmPmStrings() { return halves.clone(); }
  public void setAmPmStrings(String[] newAmpms) { halves = newAmpms.clone(); }
  public String[] getEras() { return eras.clone(); }
  public void setEras(String[] newEras) { eras = newEras.clone(); }
  public String getLocalPatternChars() { return letters; }
  public void setLocalPatternChars(String newLocalPatternChars) { letters = newLocalPatternChars.toString(); }
  private String all() { return String.join("|", months) + "\n" + String.join("|", shortMonths) + "\n" + String.join("|", weekdays) + "\n" + String.join("|", shortWeekdays) + "\n" + String.join("|", halves) + "\n" + String.join("|", eras) + "\n" + letters; }
  public boolean equals(Object obj) { return obj == this || obj != null && getClass() == obj.getClass() && all().equals(((DateFormatSymbols) obj).all()); }
  public int hashCode() { return all().hashCode(); }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
}
