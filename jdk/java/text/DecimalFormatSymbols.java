package java.text;

import java.util.*;

/** The characters that a locale takes for numbers. */
public class DecimalFormatSymbols implements Cloneable, java.io.Serializable {
  private char zero, decimal, group, minus, percent, mille, digit, separator, moneyDecimal, moneyGroup;
  private String infinity, nan, exponent;
  // What stands for these in a text: some locales have marks for the direction of writing around them.
  String minusText, percentText, milleText;
  private final Locale locale;

  public DecimalFormatSymbols() { this(Locale.getDefault(Locale.Category.FORMAT)); }
  public DecimalFormatSymbols(Locale l) {
    LocaleData.check(l, true);
    LocaleData d = LocaleData.of(l);
    locale = l;
    zero = d.symbol(LocaleData.ZERO).charAt(0);
    decimal = d.symbol(LocaleData.DECIMAL).charAt(0);
    group = d.symbol(LocaleData.GROUP).charAt(0);
    minus = d.symbol(LocaleData.MINUS).charAt(0);
    percent = d.symbol(LocaleData.PERCENT).charAt(0);
    mille = d.symbol(LocaleData.MILLE).charAt(0);
    infinity = d.symbol(LocaleData.INFINITY);
    nan = d.symbol(LocaleData.NAN);
    exponent = d.symbol(LocaleData.EXPONENT);
    digit = d.symbol(LocaleData.DIGIT).charAt(0);
    separator = d.symbol(LocaleData.SEPARATOR).charAt(0);
    moneyDecimal = d.symbol(LocaleData.MONEY).charAt(0);
    moneyGroup = d.symbol(LocaleData.MONEY_GROUP).charAt(0);
    minusText = d.symbol(LocaleData.MINUS_TEXT);
    percentText = d.symbol(LocaleData.PERCENT_TEXT);
    milleText = d.symbol(LocaleData.MILLE_TEXT);
  }
  public static final DecimalFormatSymbols getInstance() { return new DecimalFormatSymbols(); }
  public static final DecimalFormatSymbols getInstance(Locale locale) { return new DecimalFormatSymbols(locale); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }

  public Locale getLocale() { return locale; }
  public char getZeroDigit() { return zero; }
  public void setZeroDigit(char c) { zero = c; }
  public char getGroupingSeparator() { return group; }
  public void setGroupingSeparator(char c) { group = c; }
  public char getDecimalSeparator() { return decimal; }
  public void setDecimalSeparator(char c) { decimal = c; }
  public char getPerMill() { return mille; }
  public void setPerMill(char c) { mille = c; milleText = String.valueOf(c); }
  public char getPercent() { return percent; }
  public void setPercent(char c) { percent = c; percentText = String.valueOf(c); }
  public char getDigit() { return digit; }
  public void setDigit(char c) { digit = c; }
  public char getPatternSeparator() { return separator; }
  public void setPatternSeparator(char c) { separator = c; }
  public String getInfinity() { return infinity; }
  public void setInfinity(String s) { infinity = s; }
  public String getNaN() { return nan; }
  public void setNaN(String NaN) { nan = NaN; }
  public char getMinusSign() { return minus; }
  public void setMinusSign(char c) { minus = c; minusText = String.valueOf(c); }
  public char getMonetaryDecimalSeparator() { return moneyDecimal; }
  public void setMonetaryDecimalSeparator(char c) { moneyDecimal = c; }
  public char getMonetaryGroupingSeparator() { return moneyGroup; }
  public void setMonetaryGroupingSeparator(char c) { moneyGroup = c; }
  public String getExponentSeparator() { return exponent; }
  public void setExponentSeparator(String exp) { if (exp == null) throw new NullPointerException(); exponent = exp; }

  private String all() { return "" + zero + group + decimal + percent + mille + digit + minus + separator + moneyDecimal + moneyGroup + infinity + "\n" + nan + "\n" + exponent + "\n" + minusText + "\n" + percentText + "\n" + milleText; }
  public boolean equals(Object obj) { return obj == this || obj != null && getClass() == obj.getClass() && all().equals(((DecimalFormatSymbols) obj).all()) && locale.equals(((DecimalFormatSymbols) obj).locale); }
  public int hashCode() { return all().hashCode(); }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
}
