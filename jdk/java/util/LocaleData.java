package java.util;

import java.io.*;

/**
 * What is written differently in different places: digits, names of months, patterns for dates. The data are those of Java, from the Unicode
 * CLDR project, in resources/locales.txt and resources/zone-names.txt. English is here, so that most programs need no file.
 */
public final class LocaleData {
  /** Columns of `symbols`. The last three are what stands for minus, percent and permille in a text. */
  public static final int ZERO = 0, DECIMAL = 1, GROUP = 2, MINUS = 3, PERCENT = 4, MILLE = 5, INFINITY = 6, NAN = 7, EXPONENT = 8, DIGIT = 9, SEPARATOR = 10, MONEY = 11, MONEY_GROUP = 12, MINUS_TEXT = 13, PERCENT_TEXT = 14, MILLE_TEXT = 15;
  /** Columns of `names`. */
  public static final int MONTHS = 0, SHORT_MONTHS = 1, DAYS = 2, SHORT_DAYS = 3, HALVES = 4, ERAS = 5, LETTERS = 6;

  /** The numbers of the lines for symbols, patterns, names, alone, dates, zones and long names of zones. */
  private final int[] row;
  /** The calendar if it is not the usual one: `buddhist` or `japanese`. */
  public final String calendar;
  private final String[] symbols, patterns, names, alone, dates, eras;
  private String[] plain; // the names that `alone` says less than, if they are not `names`

  private static final String[] SYMBOLS = {"0", ".", ",", "-", "%", "\u2030", "\u221e", "NaN", "E", "#", ";", ".", ",", "-", "%", "\u2030"}, PATTERNS = {"#,##0.###", "#,##0%"};
  private static final String LETTERS_OF_PATTERNS = "GyMdkHmsSEDFwWahKzZ", SHORT = "Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec", WEEK = "Sun|Mon|Tue|Wed|Thu|Fri|Sat";
  private static final LocaleData
      ENGLISH = new LocaleData(new int[7], null, SYMBOLS, PATTERNS, new String[] {"January|February|March|April|May|June|July|August|September|October|November|December", SHORT, "Sunday|Monday|Tuesday|Wednesday|Thursday|Friday|Saturday", WEEK, "AM|PM", "BC|AD", LETTERS_OF_PATTERNS},
          alone("J|F|M|A|M|J|J|A|S|O|N|D", "S|M|T|W|T|F|S", "a|p", "B|A", "Before Christ|Anno Domini"),
          new String[] {"EEEE, MMMM d, y", "MMMM d, y", "MMM d, y", "M/d/yy", "h:mm:ss\u202fa zzzz", "h:mm:ss\u202fa z", "h:mm:ss\u202fa", "h:mm\u202fa", "{1}, {0}", "{1}, {0}", "{1}, {0}", "{1}, {0}"}, null),
      ROOT = new LocaleData(new int[7], null, SYMBOLS, PATTERNS, new String[] {SHORT, SHORT, WEEK, WEEK, "AM|PM", "BCE|CE", LETTERS_OF_PATTERNS}, alone("1|2|3|4|5|6|7|8|9|10|11|12", "S|M|T|W|T|F|S", "", "", ""),
          new String[] {"y MMMM d, EEEE", "y MMMM d", "y MMM d", "y-MM-dd", "HH:mm:ss zzzz", "HH:mm:ss z", "HH:mm:ss", "HH:mm", "{1} {0}", "{1} {0}", "{1} {0}", "{1} {0}"}, null);
  private static String[] alone(String months, String days, String halves, String eras, String longEras) { String[] a = new String[24]; Arrays.fill(a, ""); a[2] = months; a[8] = days; a[14] = halves; a[20] = eras; a[21] = longEras; return a; }

  private LocaleData(int[] row, String calendar, String[] symbols, String[] patterns, String[] names, String[] alone, String[] dates, String[] eras) { this.row = row; this.calendar = calendar; this.symbols = symbols; this.patterns = patterns; this.names = names; this.alone = alone; this.dates = dates; this.eras = eras; }

  private static final HashMap<Locale, LocaleData> KNOWN = new HashMap<>();
  public static LocaleData of(Locale l) { LocaleData d = l.data; if (d == null) l.data = d = known(l); return d; }
  private static LocaleData known(Locale l) {
    if (l.getLanguage().equals("en") && (l.getCountry().equals("US") || l.getCountry().isEmpty()) && !l.hasExtensions() && l.getScript().isEmpty() && l.getVariant().isEmpty()) return ENGLISH;
    synchronized (KNOWN) { LocaleData d = KNOWN.get(l); if (d == null) KNOWN.put(l, d = load(l)); return d; }
  }

  /** The lines of the file. */
  private static final class Table {
    final HashMap<String, Integer> first = new HashMap<>(), places = new HashMap<>(), foreign = new HashMap<>(), week = new HashMap<>(), group = new HashMap<>();
    final HashMap<String, String[]> other = new HashMap<>();
    final ArrayList<String[]> odd = new ArrayList<>();
    final ArrayList<int[]> rows = new ArrayList<>(), strange = new ArrayList<>();
    final ArrayList<Locale> all = new ArrayList<>();
    final String[] lines;
    Table(String text) {
      lines = text.split("\n");
      int groups = 0;
      for (int i = 0; i < lines.length; i++) {
        String s = lines[i];
        int t = s.indexOf('\t');
        if (t < 0 || s.charAt(0) == '#') continue;
        String w = s.substring(0, t);
        if (!first.containsKey(w)) first.put(w, i);
        switch (w) {
          case "locale": {
            String[] p = s.split("\t", -1);
            places.put(p[1] + "\t" + p[2] + "\t" + p[3] + "\t" + p[4], rows.size());
            if (!p[2].equals("Zzzz") && !p[1].equals("xx")) all.add(p[4].length() == 2 ? new Locale(p[1], p[3], p[4]) : Locale.make(p[1], p[2], p[3], p[4]));
            rows.add(numbers(p[5]));
            break;
          }
          case "calendar": case "digits": case "languages": case "countries": case "former": case "tz": case "levels": case "above": case "between": case "dotted": { String[] p = s.split("\t", -1); other.put(w + (p.length > 2 ? " " + p[1] : ""), p); break; }
          case "odd": odd.add(s.split("\t", -1)); break;
          case "foreign": { String[] p = s.split("\t", -1); foreign.put(p[1] + "\t" + p[2] + "\t" + p[3], foreign.size()); strange.add(numbers(p[4])); break; }
          case "week": { String[] p = s.split("\t"); for (String c : p[2].split(" ")) week.put(c, (p[1].charAt(0) - '0') * 10 + p[1].charAt(2) - '0'); break; }
          case "group": for (String z : s.substring(t + 1).split(" ")) group.put(z, groups); groups++; break;
        }
      }
    }
    private static int[] numbers(String s) { String[] p = s.split(" "); int[] r = new int[p.length]; for (int i = 0; i < r.length; i++) r[i] = Integer.parseInt(p[i]); return r; }
    String[] line(String word, int i) { String s = lines[first.get(word) + i]; return s.substring(word.length() + 1).split("\t", -1); }
    /** The i-th of a list in which `7*3` stands for three times 7. */
    static int nth(String s, int i) { for (String p : s.split(" ")) { int x = p.indexOf('*'), n = x < 0 ? 1 : Integer.parseInt(p.substring(x + 1)); if (i < n) return Integer.parseInt(x < 0 ? p : p.substring(0, x)); i -= n; } throw new InternalError(); }
  }
  private static Table table;
  private static boolean missing;
  /** Null if this program has no such file. */
  private static synchronized Table table() {
    if (table == null && !missing) try (InputStream in = Resources.table("locales.txt")) { if (in == null) missing = true; else table = new Table(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)); } catch (IOException e) { missing = true; }
    return table;
  }

  /** Where Java looks for the data of a locale: with all of its parts, and then with fewer and fewer. Bokmal, Nynorsk and Chinese have more names than one. */
  static List<Locale> candidates(Locale l) {
    String la = l.getLanguage(), s = l.getScript(), c = l.getCountry(), v = l.getVariant();
    List<Locale> r = new ArrayList<>();
    if (la.equals("nn") || la.equals("no") && c.equals("NO") && v.equals("NY")) {
      for (Locale x : list("nn", s, c, v.equals("NY") && la.equals("no") ? "" : v, false)) r.add(x);
      r.add(new Locale("no", "NO", "NY")); r.add(new Locale("no", "NO")); r.add(new Locale("no"));
      r.add(Locale.ROOT);
      return r;
    }
    if (la.equals("nb") || la.equals("no")) {
      for (Locale x : list(la, s, c, v, false)) { r.add(x); if (!la.equals("nb") || !x.getVariant().equals("NY")) r.add(Locale.make(la.equals("nb") ? "no" : "nb", x.getScript(), x.getCountry(), x.getVariant())); }
      r.add(Locale.ROOT);
      return r;
    }
    boolean given = !s.isEmpty();
    if (la.equals("zh")) {
      if (!given && !c.isEmpty()) s = c.equals("TW") || c.equals("HK") || c.equals("MO") ? "Hant" : c.equals("CN") || c.equals("SG") ? "Hans" : "";
      else if (given && c.isEmpty()) c = s.equals("Hans") ? "CN" : s.equals("Hant") ? "TW" : "";
    }
    r = list(la, s, c, v, given && l.getCountry().isEmpty() && !c.isEmpty());
    r.add(Locale.ROOT);
    return r;
  }
  private static List<Locale> list(String l, String s, String c, String v, boolean added) {
    List<Locale> r = new ArrayList<>();
    List<String> vs = new ArrayList<>();
    for (String x = v; !x.isEmpty(); x = x.lastIndexOf('_') < 0 ? "" : x.substring(0, x.lastIndexOf('_'))) vs.add(x);
    if (!s.isEmpty()) {
      String cc = added ? "" : c;
      for (String x : vs) r.add(Locale.make(l, s, cc, x));
      if (!cc.isEmpty()) r.add(Locale.make(l, s, cc, ""));
      r.add(Locale.make(l, s, "", ""));
    }
    for (String x : vs) r.add(Locale.make(l, "", c, x));
    if (!c.isEmpty()) r.add(Locale.make(l, "", c, ""));
    if (!l.isEmpty()) r.add(Locale.make(l, "", "", ""));
    return r;
  }

  private static LocaleData load(Locale l) {
    Table f = l.equals(Locale.ROOT) ? null : table();
    if (f == null) return l.getLanguage().isEmpty() ? ROOT : ENGLISH;
    String la = l.getLanguage(), own = l.getCountry(), c = place(l), ca = l.getUnicodeLocaleType("ca"), nu = l.getUnicodeLocaleType("nu");
    int[] row = new int[7], r = new int[7];
    int at = find(f, l, c, row), numbers = at, mine = at, names = -1;
    if (!c.equals(own)) {
      // The place that `u-rg` gives does not count for time zones and for names that Calendar gives, nor for numbers if their digits are given.
      mine = find(f, l, own, r);
      row[3] = r[3]; row[5] = r[5]; row[6] = r[6]; names = r[2];
      if (nu != null) { numbers = mine; row[0] = r[0]; row[1] = r[1]; }
      if (la.isEmpty()) row[4] = r[4];
    }
    if (la.isEmpty() && l.getScript().isEmpty()) { row[3] = f.rows.get(0)[3]; names = f.rows.get(0)[2]; }
    // Some languages have another name. For time zones that also counts with a country.
    for (String[] o : f.odd) if (o[1].equals(la) && o[2].isEmpty() && o[3].isEmpty()) { r = Table.numbers(o[5]); row[5] = r[5]; row[6] = r[6]; }
    String calendar = ca != null && (ca.equals("gregory") || ca.equals("iso8601") || f.other.containsKey("calendar " + ca)) ? ca : la.equals("th") && own.equals("TH") ? "buddhist" : null;
    String[] eras = null, d = calendar == null ? null : f.other.get("calendar " + calendar);
    boolean listed = l.equals(f.all.get(Math.min(at, f.all.size() - 1))); // two locales are in the list with all that they say
    if (d != null) eras = f.line("eras", Table.nth(d[4], mine)); else calendar = null;
    if (la.equals("th") && (d == null ? c.equals("TH") : !c.equals(own) && !calendar.equals(ca))) { find(f, l, "", r); row[2] = r[2]; row[3] = r[3]; row[4] = r[4]; } // the usual calendar in Thailand
    else if (d != null && !listed) { row[3] = Table.nth(d[2], mine); row[4] = Table.nth(d[3], at); }
    d = nu == null || listed ? null : f.other.get("digits " + nu);
    if (d != null) { row[0] = Table.nth(d[2], numbers); row[1] = Table.nth(d[3], numbers); }
    LocaleData x = new LocaleData(row, calendar, f.line("symbols", row[0]), f.line("patterns", row[1]), f.line("names", row[2]), f.line("alone", row[3]), f.line("dates", row[4]), eras);
    if (names >= 0) x.plain = f.line("names", names);
    return x;
  }
  /** Which locale of the list has the data for one, and in `row` the numbers of the lines. */
  private static int find(Table f, Locale l, String c, int[] row) {
    String la = l.getLanguage(), s = l.getScript(), v = l.getVariant();
    int at = -1;
    int[] from = null;
    // A country that is none does not count here.
    String real = c.length() == 2 || c.length() == 3 && c.charAt(0) <= '9' ? c : "";
    for (String[] o : f.odd) if (o[1].equals(la) && (o[2].equals(s) || o[2].equals("*") || o[2].equals("+") && !s.isEmpty() && !s.startsWith("Han")) && (o[3].equals(real) || o[3].equals("*")) && (v.isEmpty() || o[2].equals("*") || o[2].equals("+") || o[3].equals("*")) && !f.places.containsKey(la + "\t" + s + "\t" + c + "\t")) {
      from = Table.numbers(o[5]);
      if (o[4].equals("-")) at = f.places.get("xx\t\t\t"); else for (int i = 0; i < f.all.size(); i++) if (f.all.get(i).toString().equals(o[4])) at = i;
    }
    if (at < 0) {
      Integer same = f.places.get(la + "\t" + s + "\t" + c + "\t" + v);
      if (same != null && f.all.get(Math.min(same, f.all.size() - 1)).hasExtensions() && !f.all.get(same).equals(l)) { same = null; v = ""; }
      if (la.isEmpty()) at = f.places.get(!s.isEmpty() || c.isEmpty() && l.hasExtensions() ? "\tZzzz\t\t" : l.hasExtensions() ? "xx\t\t\t" : "\t\t\t");
      else if (same != null) at = same;
      else for (Locale x : candidates(Locale.make(la, s, c, v))) { Integer i = f.places.get(x.getLanguage() + "\t" + x.getScript() + "\t" + x.getCountry() + "\t" + x.getVariant()); if (i != null) { at = x.equals(Locale.ROOT) ? f.places.get("xx\t\t\t") : i; break; } }
      from = f.rows.get(at);
    }
    System.arraycopy(from, 0, row, 0, 7);
    // Some names are others in a few countries together with a script that Java does not expect there, and in Chinese elsewhere.
    if (!c.isEmpty() && !f.places.containsKey(la + "\t" + s + "\t" + c + "\t")) {
      String k = la + "\t" + (s.isEmpty() || la.equals("zh") && s.startsWith("Han") ? s : "+") + "\t";
      Integer i = f.foreign.containsKey(k + c) || f.places.containsKey(la + "\t\t" + c + "\t") ? f.foreign.get(k + c) : f.foreign.get(k + "*");
      if (i != null) System.arraycopy(f.strange.get(i), 0, row, 0, 7);
    }
    return at;
  }
  /** The country, or the one that `u-rg` gives for all formats: `u-rg-chzzzz`. */
  private static String place(Locale l) {
    String r = l.getUnicodeLocaleType("rg");
    return r != null && r.length() == 6 && r.endsWith("zzzz") ? Locale.upper(r.substring(0, 2)) : l.getCountry();
  }
  /** Java complains about a language or a variant that is none when it looks for a country in `u-rg`. For numbers it does not look if `u-nu` is there. */
  public static void check(Locale l, boolean number) {
    if (!l.hasExtensions() || number && l.getUnicodeLocaleType("nu") != null) return;
    String r = l.getUnicodeLocaleType("rg");
    if (r != null && r.length() == 6 && r.endsWith("zzzz")) new Locale.Builder().setLocale(l);
  }

  /** The locale with the country that `u-rg` gives. */
  public static Locale placed(Locale l) { String c = place(l); return c.equals(l.getCountry()) ? l : new Locale.Builder().setLocale(l).setRegion(c).build(); }

  public String symbol(int i) { return symbols[i]; }
  /** `i` is 0 for numbers and 1 for percents. */
  public String pattern(int i) { return patterns[i]; }
  private final String[][] cut = new String[7][];
  public String[] names(int i) { String[] l = cut[i]; if (l == null) cut[i] = l = names[i].split("\\|", -1); return l.clone(); }
  public String letters() { return names[LETTERS]; }
  /** Names of months (0), weekdays (1), AM and PM (2), or eras (3): long (0), short (1), narrow (2), and the same where they stand alone (3 to 5). Null if there are none. */
  public String[] alone(int field, int style) {
    String s = alone[field * 6 + style];
    if (s.equals("-")) return null;
    return !s.isEmpty() ? s.split("\\|", -1) : style > 2 ? alone(field, style - 3) : style == 2 ? alone(field, 1) : (plain != null ? plain : names)[field == 0 ? style : field == 1 ? DAYS + style : field == 2 ? HALVES : ERAS].split("\\|", -1);
  }
  /** Names of the eras of another calendar, short or long. */
  public String era(int i, boolean full) { return eras[full ? eras.length / 2 + i : i]; }
  /** The pattern for a date from full (0) to short (3), or -1, and the same for a time. */
  public String date(int d, int t) {
    if (t < 0) return dates[d];
    if (d < 0) return dates[4 + t];
    String[] g = dates[8 + d].split("\\|", -1);
    return (g.length == 1 ? g[0] : g[t]).replace("{1}", dates[d]).replace("{0}", dates[4 + t]);
  }

  /** The name of a time zone, or null if this program does not have it. */
  static String zone(String id, boolean summer, boolean full, Locale l) {
    if (!full && of(l) == ENGLISH) return null;
    Table f = table();
    Integer g = f == null ? null : f.group.get(id);
    if (g == null) return null;
    String s = null, k = g + "=";
    int row = of(l) == ENGLISH ? f.rows.get(f.places.get("en\t\tUS\t"))[6] : l.equals(Locale.ROOT) ? f.rows.get(0)[full ? 6 : 5] : of(l).row[full ? 6 : 5];
    if (full) s = ZoneNames.name(row, g);
    else for (String p : f.line("zones", row)) if (p.startsWith(k)) s = p.substring(k.length());
    if (s == null) return null;
    int i = s.indexOf('|');
    return i < 0 ? s : summer ? s.substring(i + 1) : s.substring(0, i);
  }
  /** Names like GMT+03:00 have the digits that the locale asks for. */
  static String digits(String s, Locale l) {
    if (l.getUnicodeLocaleType("nu") == null) return s;
    char[] c = s.toCharArray();
    for (int j = 0; j < c.length; j++) { int d = Character.digit(c[j], 10); if (d >= 0) c[j] = (char) (of(l).symbol(ZERO).charAt(0) + d); }
    return new String(c);
  }
  /** The zone of a locale: the default, or the one of `u-tz`. */
  public static TimeZone zone(Locale l) {
    String c = l.getUnicodeLocaleType("tz");
    Table f = c == null || c.isEmpty() ? null : table();
    if (f != null) for (String s : f.other.get("tz")[1].split(" ")) if (s.startsWith(c + "=")) return TimeZone.getTimeZone(s.substring(c.length() + 1));
    return TimeZone.getDefault();
  }
  private static final HashMap<String, int[]> MARKS = new HashMap<>();
  /** Whether a character is one of the marks `above` a letter, of those that may stand `between`, or one of the `dotted` letters. Pairs: the first of a row, and the last. */
  public static boolean mark(String kind, int c) {
    int[] m;
    synchronized (MARKS) {
      m = MARKS.get(kind);
      if (m == null) {
        Table f = table();
        String[] p = f == null ? new String[0] : f.other.get(kind)[1].split(" ");
        m = new int[2 * p.length];
        for (int i = 0, x = 0; i < p.length; i++) { int k = p[i].indexOf('+'); x += Integer.parseInt(k < 0 ? p[i] : p[i].substring(0, k), 36); m[2 * i] = x; if (k >= 0) x += Integer.parseInt(p[i].substring(k + 1), 36); m[2 * i + 1] = x; }
        MARKS.put(kind, m);
      }
    }
    int i = Arrays.binarySearch(m, c);
    return i >= 0 || (-i - 1) % 2 == 1;
  }

  /** Long names of time zones. */
  private static final class ZoneNames {
    static String[] lines;
    static synchronized String name(int row, int g) {
      if (lines == null) {
        lines = new String[0];
        try (InputStream in = Resources.table("zone-names.txt")) { if (in != null) lines = new String(new java.util.zip.GZIPInputStream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(in.readAllBytes()))).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n"); } catch (IOException e) { }
      }
      if (lines.length == 0) return null;
      while (true) {
        String[] p = lines[1 + row].split("\t", -1);
        for (int i = 2; i < p.length; i++) if (p[i].startsWith(g + "=")) return p[i].substring(p[i].indexOf('=') + 1);
        if (p[1].isEmpty()) return lines[0].split("\t", -1)[1 + g];
        row = Integer.parseInt(p[1]);
      }
    }
  }

  /** The first day of the week, 1 for Sunday, and ten times that and the number of days that the first week of a year has at least. */
  public static int week(Locale l) {
    int w = 11;
    String c = place(l), fw = l.getUnicodeLocaleType("fw"), ca = l.getUnicodeLocaleType("ca");
    if (!c.isEmpty() && !c.equals("US")) { Table f = table(); Integer x = f == null ? null : f.week.get(c); w = x != null ? x : 21; }
    if ("iso8601".equals(ca)) return 24;
    int k = fw == null ? -1 : "sunmontuewedthufrisat".indexOf(fw);
    return k >= 0 && fw.length() == 3 && k % 3 == 0 ? (k / 3 + 1) * 10 + w % 10 : w;
  }

  static Locale[] all() { Table f = table(); return f == null ? new Locale[] {Locale.ROOT, Locale.ENGLISH, Locale.US} : f.all.toArray(new Locale[0]); }
  /** Codes of two letters for `languages` or `countries`. */
  static String[] codes(String of) { Table f = table(); if (f == null) return new String[0]; String[] p = f.other.get(of)[1].split(" "); for (int i = 0; i < p.length; i++) p[i] = p[i].substring(0, 2); return p; }
  static String three(String what, String of, String code, Locale l) {
    Table f = table();
    if (f != null && code.length() == 2) for (String p : (f.other.get(of)[1]).split(" ")) if (p.startsWith(code) && p.length() > 2) return p.substring(2);
    throw new MissingResourceException("Couldn't find 3-letter " + what + " code for " + code, "FormatData_" + l, "ShortLanguage");
  }
  /** What a logger calls a level in the language of the program. */
  public static String level(String name) {
    Locale l = Locale.getDefault();
    Table f = l.getLanguage().equals("en") ? null : table();
    if (f == null) return name;
    String[] en = f.other.get("levels ")[2].split("\\|");
    for (Locale c : candidates(l)) { String[] p = f.other.get("levels " + c); if (p != null) { for (int i = 0; i < en.length; i++) if (en[i].equals(name)) return p[2].split("\\|")[i]; return name; } }
    return name;
  }
}
