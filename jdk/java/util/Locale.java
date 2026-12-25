package java.util;

/** A language with its script and its place, and what else a tag like `de-CH-1996-u-nu-latn` says (BCP 47). What differs between them is in LocaleData. */
public final class Locale implements Cloneable, java.io.Serializable {
  public static final Locale ENGLISH = new Locale("en"), FRENCH = new Locale("fr"), GERMAN = new Locale("de"), ITALIAN = new Locale("it"), JAPANESE = new Locale("ja"), KOREAN = new Locale("ko"), CHINESE = new Locale("zh"), ROOT = new Locale("");
  public static final Locale FRANCE = new Locale("fr", "FR"), GERMANY = new Locale("de", "DE"), ITALY = new Locale("it", "IT"), JAPAN = new Locale("ja", "JP"), KOREA = new Locale("ko", "KR"), UK = new Locale("en", "GB"), US = new Locale("en", "US"), CANADA = new Locale("en", "CA"), CANADA_FRENCH = new Locale("fr", "CA");
  public static final Locale SIMPLIFIED_CHINESE = new Locale("zh", "CN"), PRC = SIMPLIFIED_CHINESE, CHINA = SIMPLIFIED_CHINESE, TRADITIONAL_CHINESE = new Locale("zh", "TW"), TAIWAN = TRADITIONAL_CHINESE;
  public static final char PRIVATE_USE_EXTENSION = 'x', UNICODE_LOCALE_EXTENSION = 'u';
  public enum Category { DISPLAY, FORMAT }
  public enum IsoCountryCode { PART1_ALPHA2, PART1_ALPHA3, PART3 }

  private final String language, script, country, variant;
  /** The extensions as a tag has them, in the order of their letters: `a-foo-u-attribute-ca-buddhist-nu-latn-x-bar`. */
  private final String more;
  /** What LocaleData has for this one, once someone has asked. */
  transient LocaleData data;

  public Locale(String language) { this(language, "", ""); }
  public Locale(String language, String country) { this(language, country, ""); }
  public Locale(String language, String country, String variant) { this(modern(lower(language)), "", upper(country), Objects.requireNonNull(variant), null); }
  private Locale(String l, String s, String c, String v, String m) { language = l; script = s; country = c; variant = v; more = m == null ? old(l, s, c, v) : m; }
  public static Locale of(String language) { return new Locale(language, "", ""); }
  public static Locale of(String language, String country) { return new Locale(language, country, ""); }
  public static Locale of(String language, String country, String variant) { return new Locale(language, country, variant); }
  /** Two locales had their variant before there were extensions. */
  private static String old(String l, String s, String c, String v) { return v.length() != 2 || !s.isEmpty() ? "" : l.equals("ja") && c.equals("JP") && v.equals("JP") ? "u-ca-japanese" : l.equals("th") && c.equals("TH") && v.equals("TH") ? "u-nu-thai" : ""; }
  private static String modern(String l) { return l.equals("iw") ? "he" : l.equals("ji") ? "yi" : l.equals("in") ? "id" : l; }

  // The case of ASCII letters.
  private static String lower(String s) { int i = 0; while (i < s.length() && !(s.charAt(i) >= 'A' && s.charAt(i) <= 'Z')) i++; if (i == s.length()) return s; char[] c = s.toCharArray(); for (; i < c.length; i++) if (c[i] >= 'A' && c[i] <= 'Z') c[i] += 32; return new String(c); }
  static String upper(String s) { int i = 0; while (i < s.length() && !(s.charAt(i) >= 'a' && s.charAt(i) <= 'z')) i++; if (i == s.length()) return s; char[] c = s.toCharArray(); for (; i < c.length; i++) if (c[i] >= 'a' && c[i] <= 'z') c[i] -= 32; return new String(c); }
  private static String title(String s) { return s.isEmpty() ? s : upper(s.substring(0, 1)) + lower(s.substring(1)); }

  // The default, and the ones for texts and for numbers and dates.
  private static Locale dflt, display, format;
  private static Locale start(String category) {
    Locale base = category.isEmpty() ? ROOT : getDefault();
    String l = System.first("user.language" + category), s = System.first("user.script" + category), c = System.first("user.country" + category), v = System.first("user.variant" + category), x = System.first("user.extensions" + category), r = category.isEmpty() ? System.first("user.region") : null;
    if (r != null) { int i = r.indexOf('_'); c = i < 0 ? r : r.substring(0, i); v = i < 0 ? "" : r.substring(i + 1); s = ""; }
    if (l == null) l = category.isEmpty() ? "en" : base.language;
    String m = category.isEmpty() ? "" : base.more;
    if (x != null) try { String e = Extensions.of(x).toString(); if (!e.isEmpty()) m = e; } catch (IllformedLocaleException e) { }
    return new Locale(modern(lower(l)), s == null ? base.script : title(s), c == null ? base.country : upper(c), v == null ? base.variant : v, m.isEmpty() ? null : m);
  }
  public static Locale getDefault() { Locale l = dflt; if (l == null) dflt = l = start(""); return l; }
  public static Locale getDefault(Category category) { Locale l = category == Category.DISPLAY ? display : format; if (l == null) { Objects.requireNonNull(category); l = start(category == Category.DISPLAY ? ".display" : ".format"); if (category == Category.DISPLAY) display = l; else format = l; } return l; }
  public static void setDefault(Locale newLocale) { if (newLocale == null) throw new NullPointerException("Can't set default locale to NULL"); dflt = display = format = newLocale; }
  public static void setDefault(Category category, Locale newLocale) { if (category == null) throw new NullPointerException("Category cannot be NULL"); if (newLocale == null) throw new NullPointerException("Can't set default locale to NULL"); getDefault(); if (category == Category.DISPLAY) display = newLocale; else format = newLocale; }

  public static Locale[] getAvailableLocales() { return LocaleData.all(); }
  public static String[] getISOLanguages() { return LocaleData.codes("languages"); }
  public static String[] getISOCountries() { return LocaleData.codes("countries"); }

  public String getLanguage() { return language; }
  public String getScript() { return script; }
  public String getCountry() { return country; }
  public String getVariant() { return variant; }
  public String getISO3Language() { return language.length() == 3 || language.isEmpty() ? language : LocaleData.three("language", "languages", language, this); }
  public String getISO3Country() { return country.isEmpty() ? country : LocaleData.three("country", "countries", country, this); }
  public boolean hasExtensions() { return !more.isEmpty(); }
  public Locale stripExtensions() { return hasExtensions() ? make(language, script, country, variant) : this; }
  static Locale make(String l, String s, String c, String v) { return new Locale(l, s, c, v, ""); }
  public String getExtension(char k) { if (!letter(k)) throw new IllegalArgumentException("Ill-formed extension key: " + k); return hasExtensions() ? Extensions.of(more).all.get(Character.toLowerCase(k)) : null; }
  public Set<Character> getExtensionKeys() { return hasExtensions() ? Collections.unmodifiableSet(Extensions.of(more).all.keySet()) : Collections.emptySet(); }
  public Set<String> getUnicodeLocaleAttributes() { return hasExtensions() ? Collections.unmodifiableSet(Extensions.of(more).attributes) : Collections.emptySet(); }
  public Set<String> getUnicodeLocaleKeys() { return hasExtensions() ? Collections.unmodifiableSet(Extensions.of(more).words.keySet()) : Collections.emptySet(); }
  public String getUnicodeLocaleType(String key) { if (!Extensions.key(key)) throw new IllegalArgumentException("Ill-formed Unicode locale key: " + key); return hasExtensions() ? Extensions.of(more).words.get(lower(key)) : null; }

  public boolean equals(Object obj) { return obj == this || obj instanceof Locale && language.equals(((Locale) obj).language) && script.equals(((Locale) obj).script) && country.equals(((Locale) obj).country) && variant.equals(((Locale) obj).variant) && more.equals(((Locale) obj).more); }
  public int hashCode() { return ((language.hashCode() * 31 + script.hashCode()) * 31 + country.hashCode()) * 31 + variant.hashCode() ^ more.hashCode(); }
  public Object clone() { return new Locale(language, script, country, variant, more); }
  public String toString() {
    if (script.isEmpty() && variant.isEmpty() && more.isEmpty()) return country.isEmpty() ? language : language + "_" + country;
    if (language.isEmpty() && country.isEmpty()) return "";
    return language + "_" + country + (variant.isEmpty() ? "" : "_" + variant) + (script.isEmpty() && more.isEmpty() ? "" : "_#") + script + (script.isEmpty() || more.isEmpty() ? "" : "_") + more;
  }

  private static boolean letter(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }
  private static boolean digit(char c) { return c >= '0' && c <= '9'; }
  /** Whether a part of a tag has so many letters, or letters and digits. */
  private static boolean word(String s, int from, int to, boolean digits) { if (s.length() < from || s.length() > to) return false; for (int i = 0; i < s.length(); i++) if (!letter(s.charAt(i)) && !(digits && digit(s.charAt(i)))) return false; return true; }
  private static boolean place(String s) { return word(s, 2, 2, false) || s.length() == 3 && digit(s.charAt(0)) && digit(s.charAt(1)) && digit(s.charAt(2)); }
  private static boolean kind(String s) { return word(s, 5, 8, true) || word(s, 4, 4, true) && digit(s.charAt(0)); }

  public String toLanguageTag() {
    boolean norwegian = language.equals("no") && country.equals("NO") && variant.equals("NY");
    String l = norwegian ? "nn" : word(language, 2, 8, false) ? language : "", rest = "", own = "";
    StringBuilder b = new StringBuilder();
    if (word(script, 4, 4, false)) b.append('-').append(script);
    if (place(country)) b.append('-').append(country);
    if (!variant.isEmpty() && !norwegian) {
      String[] v = variant.split("_", -1);
      int i = 0;
      for (; i < v.length && kind(v[i]); i++) b.append('-').append(v[i]);
      for (; i < v.length && word(v[i], 1, 8, true); i++) rest += "-" + v[i];
    }
    if (hasExtensions()) for (Map.Entry<Character, String> e : Extensions.of(more).all.entrySet()) if (e.getKey() == 'x') own = e.getValue(); else b.append('-').append(e.getKey()).append('-').append(e.getValue());
    if (!rest.isEmpty()) own += (own.isEmpty() ? "lvariant" : "-lvariant") + rest;
    if (l.isEmpty() && (b.length() > 0 || own.isEmpty())) l = "und";
    return l + b + (own.isEmpty() ? "" : (l.isEmpty() ? "x-" : "-x-") + own);
  }

  /** Tags from before there were rules, and what they mean. */
  private static final String[] FORMER = {"art-lojban", "jbo", "cel-gaulish", "xtg-x-cel-gaulish", "en-gb-oed", "en-GB-x-oed", "i-ami", "ami", "i-bnn", "bnn", "i-default", "en-x-i-default", "i-enochian", "und-x-i-enochian", "i-hak", "hak", "i-klingon", "tlh", "i-lux", "lb",
    "i-mingo", "see-x-i-mingo", "i-navajo", "nv", "i-pwn", "pwn", "i-tao", "tao", "i-tay", "tay", "i-tsu", "tsu", "no-bok", "nb", "no-nyn", "nn", "sgn-be-fr", "sfb", "sgn-be-nl", "vgt", "sgn-ch-de", "sgg", "zh-guoyu", "cmn", "zh-hakka", "hak", "zh-min", "nan-x-zh-min", "zh-min-nan", "nan", "zh-xiang", "hsn"};

  /** Reads a tag. If it is not right, this is an error, or only what comes before counts. */
  private static Builder parse(String tag, boolean strict) {
    String all = tag;
    if (tag.length() < 12) { String t = lower(tag); for (int i = 0; i < FORMER.length; i += 2) if (FORMER[i].equals(t)) all = FORMER[i + 1]; }
    String[] p = all.split("-", -1);
    int[] at = new int[p.length + 1];
    for (int i = 0; i < p.length; i++) at[i + 1] = at[i] + p[i].length() + 1;
    String l = "", s = "", c = "", v = "", wrong = null;
    Extensions x = new Extensions();
    int i = 0, n = p.length, bad = 0;
    if (word(p[0], 2, 8, false)) {
      l = lower(p[i++]);
      if (l.equals("und")) l = "";
      for (int k = 0; k < 3 && i < n && word(p[i], 3, 3, false); k++, i++) if (k == 0) l = lower(p[i]);
      if (i < n && word(p[i], 4, 4, false)) s = title(p[i++]);
      if (i < n && place(p[i])) c = upper(p[i++]);
      for (; i < n && kind(p[i]); i++) v += (v.isEmpty() ? "" : "_") + p[i];
      while (i < n && wrong == null && word(p[i], 1, 1, false) && !p[i].equalsIgnoreCase("x")) {
        int from = i++;
        String e = "";
        for (; i < n && word(p[i], 2, 8, true); i++) e += (e.isEmpty() ? "" : "-") + p[i];
        if (e.isEmpty()) { wrong = "Incomplete extension '" + p[from] + "'"; bad = from; } else x.put(Character.toLowerCase(p[from].charAt(0)), e, false);
      }
    }
    if (wrong == null && i < n && p[i].equalsIgnoreCase("x")) {
      int from = i++;
      String e = "";
      for (; i < n && word(p[i], 1, 8, true); i++) e += (e.isEmpty() ? "" : "-") + p[i];
      if (e.isEmpty()) { wrong = "Incomplete privateuse"; bad = from; } else x.put('x', e, true);
    }
    if (wrong == null && i < n) { wrong = p[i].isEmpty() ? "Empty subtag" : "Invalid subtag: " + p[i]; bad = i; }
    if (strict && wrong != null) throw new IllformedLocaleException(wrong, at[bad]);
    Builder b = new Builder();
    b.language = l; b.script = s; b.country = c; b.variant = v; b.x = x;
    return b;
  }
  public static Locale forLanguageTag(String languageTag) { return parse(languageTag, false).build(); }

  /** The extensions of a locale. */
  private static final class Extensions {
    final TreeMap<Character, String> all = new TreeMap<>();
    final TreeSet<String> attributes = new TreeSet<>();
    final TreeMap<String, String> words = new TreeMap<>();
    String mine; // the private words with their case

    static boolean key(String s) { return s.length() == 2 && word(s, 2, 2, true); }
    /** Those of a text like `a-foo-u-nu-latn`. */
    static Extensions of(String s) {
      Extensions x = new Extensions();
      if (s.isEmpty()) return x;
      String[] p = s.split("-", -1);
      for (int i = 0, at = 0; i < p.length; ) {
        if (!word(p[i], 1, 1, true)) throw new IllformedLocaleException("Invalid subtag: " + p[i], at);
        char k = Character.toLowerCase(p[i].charAt(0));
        String e = "";
        at += p[i++].length() + 1;
        // The builder takes values with `_` as they are.
        for (; i < p.length && (word(p[i], k == 'x' ? 1 : 2, 8, true) || p[i].indexOf('_') > 0); at += p[i++].length() + 1) e += (e.isEmpty() ? "" : "-") + p[i];
        if (e.isEmpty()) throw new IllformedLocaleException("Incomplete extension", at);
        x.put(k, e, false);
      }
      return x;
    }
    /** The first one counts if a tag has two with the same letter. In that of Unicode attributes come first, and then keys with their values. */
    void put(char k, String v, boolean again) {
      if (all.containsKey(k) && !again) return;
      all.remove(k);
      if (k == 'u') { attributes.clear(); words.clear(); }
      if (v.isEmpty()) return;
      if (k == 'x') mine = v;
      v = lower(v);
      if (k == 'u') {
        String word = null, value = "";
        for (String s : v.split("-", -1)) {
          if (key(s)) { if (word != null && !words.containsKey(word)) words.put(word, value); word = s; value = ""; }
          else if (word == null) attributes.add(s);
          else value += (value.isEmpty() ? "" : "-") + s;
        }
        if (word != null && !words.containsKey(word)) words.put(word, value);
        unicode();
      } else all.put(k, v);
    }
    void unicode() {
      StringBuilder b = new StringBuilder();
      for (String s : attributes) b.append('-').append(s);
      for (Map.Entry<String, String> e : words.entrySet()) { b.append('-').append(e.getKey()); if (!e.getValue().isEmpty()) b.append('-').append(e.getValue()); }
      if (b.length() == 0) all.remove('u'); else all.put('u', b.substring(1));
    }
    public String toString() { StringBuilder b = new StringBuilder(); for (Map.Entry<Character, String> e : all.entrySet()) b.append(b.length() == 0 ? "" : "-").append(e.getKey()).append('-').append(e.getValue()); return b.toString(); }
  }

  public static final class Builder {
    private String language = "", script = "", country = "", variant = "";
    private Extensions x = new Extensions();
    public Builder() {}
    private static void wrong(String what, String s, int at) { throw new IllformedLocaleException("Ill-formed " + what + ": " + s, at); }

    public Builder setLocale(Locale l) {
      String v = l.variant, g = l.language;
      if (g.equals("ja") && l.country.equals("JP") && v.equals("JP") || g.equals("th") && l.country.equals("TH") && v.equals("TH")) v = "";
      else if (g.equals("no") && l.country.equals("NO") && v.equals("NY")) { g = "nn"; v = ""; }
      if (!g.isEmpty() && !word(g, 2, 8, false)) wrong("language", g, 0);
      if (!l.script.isEmpty() && !word(l.script, 4, 4, false)) wrong("script", l.script, 0);
      if (!l.country.isEmpty() && !place(l.country)) wrong("region", l.country, 0);
      variant(v);
      language = g; script = l.script; country = l.country; variant = v;
      x = Extensions.of(l.more);
      return this;
    }
    public Builder setLanguageTag(String t) {
      if (t.isEmpty()) return clear();
      Builder b = parse(t, true);
      language = b.language; script = b.script; country = b.country; variant = b.variant; x = b.x;
      return this;
    }
    public Builder setLanguage(String s) { if (s == null || s.isEmpty()) language = ""; else { if (!word(s, 2, 8, false)) wrong("language", s, 0); language = lower(s); } return this; }
    public Builder setScript(String s) { if (s == null || s.isEmpty()) script = ""; else { if (!word(s, 4, 4, false)) wrong("script", s, 0); script = title(s); } return this; }
    public Builder setRegion(String s) { if (s == null || s.isEmpty()) country = ""; else { if (!place(s)) wrong("region", s, 0); country = upper(s); } return this; }
    private static void variant(String s) { int at = 0; if (!s.isEmpty()) for (String p : s.replace('-', '_').split("_", -1)) { if (!kind(p)) wrong("variant", s, at); at += p.length() + 1; } }
    public Builder setVariant(String s) { if (s == null || s.isEmpty()) variant = ""; else { variant(s); variant = s.replace('-', '_'); } return this; }
    public Builder setExtension(char k, String s) {
      if (!letter(k)) wrong("extension key", String.valueOf(k), 0);
      k = Character.toLowerCase(k);
      if (s == null || s.isEmpty()) { x.put(k, "", true); return this; }
      String v = s.replace('_', '-');
      int at = 0;
      for (String p : v.split("-", -1)) { if (!word(p, k == 'x' ? 1 : 2, 8, true)) wrong("extension value", p, at); at += p.length() + 1; }
      x.put(k, v, true);
      return this;
    }
    public Builder setUnicodeLocaleKeyword(String k, String s) {
      if (!Extensions.key(k)) wrong("Unicode locale keyword key", k, 0);
      k = lower(k);
      if (s == null) x.words.remove(k);
      else {
        int at = 0;
        if (!s.isEmpty()) for (String p : s.replace('_', '-').split("-", -1)) { if (!word(p, 3, 8, true)) wrong("Unicode locale keyword type", s, at); at += p.length() + 1; }
        x.words.put(k, lower(s));
      }
      x.unicode();
      return this;
    }
    public Builder addUnicodeLocaleAttribute(String s) { if (!word(s, 3, 8, true)) wrong("Unicode locale attribute", s, 0); x.attributes.add(lower(s)); x.unicode(); return this; }
    public Builder removeUnicodeLocaleAttribute(String s) { if (s == null) throw new NullPointerException(); if (!word(s, 3, 8, true)) wrong("Unicode locale attribute", s, 0); x.attributes.remove(lower(s)); x.unicode(); return this; }
    public Builder clear() { language = script = country = variant = ""; return clearExtensions(); }
    public Builder clearExtensions() { x = new Extensions(); return this; }
    /** Of private words, those after `lvariant` belong to the variant. */
    public Locale build() {
      String v = variant, all = x.toString();
      if (x.all.containsKey('x')) {
        String[] p = x.mine.split("-", -1);
        int i = 0;
        while (i < p.length && !p[i].equalsIgnoreCase("lvariant")) i++;
        if (i + 1 < p.length) {
          String own = String.join("-", Arrays.copyOf(p, i));
          v += (v.isEmpty() ? "" : "_") + String.join("_", Arrays.copyOfRange(p, i + 1, p.length));
          Extensions y = Extensions.of(all);
          y.put('x', own, true);
          all = y.toString();
        }
      }
      return new Locale(modern(language), script, country, v, all.isEmpty() ? null : all);
    }
  }
}
