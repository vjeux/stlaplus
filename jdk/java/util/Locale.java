package java.util;

public final class Locale implements Cloneable, java.io.Serializable {
  public static final Locale ENGLISH = new Locale("en", ""), US = new Locale("en", "US"), UK = new Locale("en", "GB"), ROOT = new Locale("", ""), GERMANY = new Locale("de", "DE"), FRENCH = new Locale("fr", "");
  public enum Category { DISPLAY, FORMAT }
  private static Locale dflt = US;
  private final String language, country;
  public Locale(String language) { this(language, ""); }
  public Locale(String language, String country) { this.language = language; this.country = country; }
  public Locale(String language, String country, String variant) { this(language, country); }
  public static Locale getDefault() { return dflt; }
  public static Locale getDefault(Category c) { return dflt; }
  public static void setDefault(Locale l) { dflt = Objects.requireNonNull(l); }
  public static void setDefault(Category c, Locale l) { dflt = l; }
  public String getLanguage() { return language; }
  public String getCountry() { return country; }
  public String toString() { return country.isEmpty() ? language : language + "_" + country; }
  public boolean equals(Object o) { return o instanceof Locale && language.equals(((Locale) o).language) && country.equals(((Locale) o).country); }
  public int hashCode() { return ((language.hashCode() * 31) * 31 + country.hashCode()) * 31; }
  public String getVariant() { return ""; }
  public static Locale[] getAvailableLocales() { return new Locale[] {ROOT, ENGLISH, US, UK}; }
}
