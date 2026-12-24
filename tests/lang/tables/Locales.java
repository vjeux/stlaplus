import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.*;
import java.util.*;
import java.util.function.*;
import java.util.logging.Level;
import java.util.stream.*;

/**
 * Writes what Java 21 knows about languages and places. It asks Java for every locale that it lists, and keeps equal answers once.
 * Java has these data from the Unicode CLDR project, so their licence is resources/tables/UNICODE-LICENSE.txt.
 *
 *   javac -d /tmp/tables tests/lang/tables/Locales.java
 *   java -Xmx24g -cp /tmp/tables Locales resources/tables/locales.txt resources/tables/zone-names.txt
 *
 * The second file has the long names of time zones, lines as below, packed with gzip and Base64.
 *
 * Each line has a word that says what it is, and columns with tabs between them:
 *
 *   symbols   zero, decimal, grouping, minus, percent, permille, infinity, NaN, exponent, digit, separator of patterns, decimal and
 *             grouping of money, and what stands for minus, percent and permille in a text
 *   patterns  number, percent
 *   names     months, short months, weekdays from Sunday, short weekdays, AM and PM, eras, letters of patterns
 *   alone     the names that Calendar gives for months, weekdays, AM and PM, and eras: long, short and narrow, and the same three where they
 *             stand alone. Nothing where one is like another, see `alone` below; `-` if there is none.
 *   dates     four patterns for dates from full to short, four for times, and for each date how the two are put together, once or for each time
 *   eras      of the calendars of Thailand and Japan: short, long
 *   zones     for groups of time zones the short names in winter and in summer that differ from those in the United States
 *   long      the number of a line before it, or nothing, and the long names that differ from those. `us` has the ones that all begin with.
 *   tz        the time zones of the codes for `u-tz`
 *   week      the first day of the week, 1 for Sunday, and how many days the first week of a year has at least, with the countries
 *   levels    how a logger calls its levels
 *   above     marks above a letter; between: other marks that may stand before one; dotted: letters that lose their dot below one. See `marks`.
 *   odd       where to look for a locale that Java does not list, if that is not the first of its candidates
 *   locale    language, script, country, variant, and the numbers of its lines above
 *   calendar  alone, dates and eras of all locales in order, `n*k` for k times n; digits: symbols and patterns
 */
public class Locales {
  static final String[] CALENDARS = {"buddhist", "japanese"};
  static final String[] DIGITS = ("adlm ahom arab arabext armn armnlow bali beng bhks brah cakm cham cyrl deva diak ethi finance fullwide geor gong gonm grek greklow gujr guru hanidays hanidec hans hansfin hant hantfin hebr hmng "
      + "hmnp java jpan jpanfin jpanyear kali kawi khmr knda lana lanatham laoo latn lepc limb mathbold mathdbl mathmono mathsanb mathsans modi mong mroo mtei mymr mymrshan mymrtlng nagm native newa nkoo olck orya osma rohg roman "
      + "romanlow saur segment shrd sind sinh sora sund takr talu taml tamldec telu thai tibt tirh traditio vaii wara wcho").split(" ");
  static final String[] SCRIPTS = ("Adlm Afak Aghb Ahom Arab Aran Armi Armn Avst Bali Bamu Bass Batk Beng Bhks Blis Bopo Brah Brai Bugi Buhd Cakm Cans Cari Cham Cher Chrs Cirt Copt Cpmn Cprt Cyrl Cyrs Deva Diak Dogr Dsrt Dupl Egyd Egyh "
      + "Egyp Elba Elym Ethi Geok Geor Glag Gong Gonm Goth Gran Grek Gujr Guru Hanb Hang Hani Hano Hans Hant Hatr Hebr Hira Hluw Hmng Hmnp Hrkt Hung Inds Ital Jamo Java Jpan Jurc Kali Kana Kawi Khar Khmr Khoj "
      + "Kitl Kits Knda Kore Kpel Kthi Lana Laoo Latf Latg Latn Leke Lepc Limb Lina Linb Lisu Loma Lyci Lydi Mahj Maka Mand Mani Marc Maya Medf Mend Merc Mero Mlym Modi Mong Moon Mroo Mtei Mult Mymr Nagm Nand "
      + "Narb Nbat Newa Nkdb Nkgb Nkoo Nshu Ogam Olck Orkh Orya Osge Osma Ougr Palm Pauc Pcun Pelm Perm Phag Phli Phlp Phlv Phnx Plrd Prti Psin Ranj Rjng Rohg Roro Runr Samr Sara Sarb Saur Sgnw Shaw Shrd Shui "
      + "Sidd Sind Sinh Sogd Sogo Sora Soyo Sund Sunu Sylo Syrc Syre Syrj Syrn Tagb Takr Tale Talu Taml Tang Tavt Telu Teng Tfng Tglg Thaa Thai Tibt Tirh Tnsa Toto Ugar Vaii Visp Vith Wara Wcho Wole Xpeo Xsux "
      + "Yezi Yiii Zanb Zinh Zmth Zsye Zsym Zxxx Zyyy").split(" ");
  static final TimeZone UTC = TimeZone.getTimeZone("UTC");

  static StringBuilder out = new StringBuilder();
  static void line(String... c) { for (String s : c) if (s.indexOf('\t') >= 0 || s.indexOf('\n') >= 0) throw new Error(s); out.append(String.join("\t", c)).append('\n'); }
  static void sure(boolean b, Object... what) { if (!b) throw new Error(Arrays.toString(what)); }

  /** Equal texts once, each with its number. */
  static final class Lines {
    final String word; final Map<String, Integer> all = new LinkedHashMap<>();
    Lines(String w) { word = w; }
    int of(String... c) { return all.computeIfAbsent(String.join("\t", c), k -> all.size()); }
    void write() { for (String s : all.keySet()) line((word + "\t" + s).split("\t", -1)); }
  }
  static final Lines SYMBOLS = new Lines("symbols"), PATTERNS = new Lines("patterns"), NAMES = new Lines("names"), ALONE = new Lines("alone"), DATES = new Lines("dates"), ERAS = new Lines("eras"), ZONES = new Lines("zones"), LONG = new Lines("long");

  static Locale with(Locale l, String k, String v) { return new Locale.Builder().setLocale(l).setUnicodeLocaleKeyword(k, v).build(); }
  static String list(String[] a) { for (String s : a) sure(s != null && s.indexOf('|') < 0, (Object[]) a); return String.join("|", a); }
  static String pattern(Format f) { return f instanceof DecimalFormat ? ((DecimalFormat) f).toPattern() : ((SimpleDateFormat) f).toPattern(); }

  static int symbols(Locale l) {
    DecimalFormatSymbols s = DecimalFormatSymbols.getInstance(l);
    String minus = new DecimalFormat("0", s).format(-1), percent = new DecimalFormat("0%", s).format(0), mille = new DecimalFormat("0\u2030", s).format(0);
    return SYMBOLS.of("" + s.getZeroDigit(), "" + s.getDecimalSeparator(), "" + s.getGroupingSeparator(), "" + s.getMinusSign(), "" + s.getPercent(), "" + s.getPerMill(), s.getInfinity(), s.getNaN(), s.getExponentSeparator(), "" + s.getDigit(),
        "" + s.getPatternSeparator(), "" + s.getMonetaryDecimalSeparator(), "" + s.getMonetaryGroupingSeparator(), minus.substring(0, minus.length() - 1), percent.substring(1), mille.substring(1));
  }
  static int patterns(Locale l) {
    String n = pattern(NumberFormat.getNumberInstance(l));
    int d = n.indexOf('.');
    sure(pattern(NumberFormat.getIntegerInstance(l)).equals(d < 0 ? n : n.substring(0, d)) && pattern(NumberFormat.getInstance(l)).equals(n), l);
    return PATTERNS.of(n, pattern(NumberFormat.getPercentInstance(l)));
  }
  static int names(Locale l) {
    DateFormatSymbols s = DateFormatSymbols.getInstance(l);
    String[] w = s.getWeekdays(), v = s.getShortWeekdays();
    sure(w[0].isEmpty() && v[0].isEmpty() && s.getMonths()[12].isEmpty() && s.getShortMonths()[12].isEmpty(), l);
    return NAMES.of(list(Arrays.copyOf(s.getMonths(), 12)), list(Arrays.copyOf(s.getShortMonths(), 12)), list(Arrays.copyOfRange(w, 1, 8)), list(Arrays.copyOfRange(v, 1, 8)), list(s.getAmPmStrings()), list(s.getEras()), s.getLocalPatternChars());
  }
  static final int[] STYLES = {Calendar.LONG_FORMAT, Calendar.SHORT_FORMAT, Calendar.NARROW_FORMAT, Calendar.LONG_STANDALONE, Calendar.SHORT_STANDALONE, Calendar.NARROW_STANDALONE};
  /** The first day of the month i, the day i after a Sunday, the half i of a day, a time in the era i. */
  static long when(int field, int i) { return field == Calendar.MONTH ? new GregorianCalendar(2001, i, 7, 5, 0).getTimeInMillis() : field == Calendar.DAY_OF_WEEK ? new GregorianCalendar(2001, 0, 7 + i, 5, 0).getTimeInMillis() : field == Calendar.AM_PM ? new GregorianCalendar(2001, 0, 7, 5 + 12 * i, 0).getTimeInMillis() : i == 0 ? -100000000000000L : 0; }
  static String calendar(Locale l, int field, int from, int n, int style) {
    Calendar c = Calendar.getInstance(l);
    String[] r = new String[n];
    for (int i = 0; i < n; i++) {
      c.setTimeInMillis(when(field, i));
      sure(field == Calendar.ERA || c.get(field) == from + i, field, i);
      r[i] = c.getDisplayName(field, style, l);
      if (r[i] == null) return "-";
    }
    return list(r);
  }
  /** Six kinds of names for each field, and nothing for one that is like another: the first two like those of DateFormatSymbols, the third like the second, the last three like the first three. */
  static int alone(Locale l) {
    DateFormatSymbols n = DateFormatSymbols.getInstance(l);
    String[][] base = {{list(Arrays.copyOf(n.getMonths(), 12)), list(Arrays.copyOf(n.getShortMonths(), 12))}, {list(Arrays.copyOfRange(n.getWeekdays(), 1, 8)), list(Arrays.copyOfRange(n.getShortWeekdays(), 1, 8))}, {list(n.getAmPmStrings()), list(n.getAmPmStrings())}, {list(n.getEras()), list(n.getEras())}};
    int[][] fields = {{Calendar.MONTH, 0, 12}, {Calendar.DAY_OF_WEEK, 1, 7}, {Calendar.AM_PM, 0, 2}, {Calendar.ERA, 0, 2}};
    List<String> r = new ArrayList<>();
    for (int f = 0; f < 4; f++) {
      if (f == 3 && !Calendar.getInstance(l).getCalendarType().equals("gregory")) { for (int i = 0; i < 6; i++) r.add(""); continue; } // see `eras`
      String[] s = new String[6];
      for (int i = 0; i < 6; i++) { s[i] = calendar(l, fields[f][0], fields[f][1], fields[f][2], STYLES[i]); r.add(s[i].equals(i < 2 ? base[f][i] : i == 2 ? s[1] : s[i - 3]) ? "" : s[i]); }
    }
    return ALONE.of(r.toArray(new String[0]));
  }
  static int dates(Locale l) {
    String[] r = new String[12];
    for (int d = 0; d < 4; d++) { r[d] = pattern(DateFormat.getDateInstance(d, l)); r[4 + d] = pattern(DateFormat.getTimeInstance(d, l)); }
    for (int d = 0; d < 4; d++) {
      String[] g = new String[4];
      for (int t = 0; t < 4; t++) {
        String s = pattern(DateFormat.getDateTimeInstance(d, t, l));
        // Some locales have no pattern for a date or a time in another calendar.
        g[t] = r[d].isEmpty() ? s : s.replace(r[d], "{1}");
        if (!r[4 + t].isEmpty()) g[t] = g[t].replace(r[4 + t], "{0}");
        sure(s.equals(g[t].replace("{1}", r[d]).replace("{0}", r[4 + t])), l, s);
      }
      r[8 + d] = new HashSet<>(Arrays.asList(g)).size() == 1 ? g[0] : list(g);
    }
    return DATES.of(r);
  }
  /** Names of the eras of a calendar: each short, then each long. */
  static int eras(Locale l, String ca) {
    long[] at = ca.equals("buddhist") ? new long[] {-100000000000000L, 0} : new long[] {-100000000000000L, -3000000000000L, -1700000000000L, -1000000000000L, 700000000000L, 1700000000000L};
    List<String> r = new ArrayList<>();
    for (String f : new String[] {"G", "GGGG"}) for (long t : at) r.add(new SimpleDateFormat(f, with(l, "ca", ca)).format(new Date(t)));
    return ERAS.of(r.toArray(new String[0]));
  }

  static String[] ids = TimeZone.getAvailableIDs();
  /** Zones that have equal names in all locales. */
  static final List<List<Integer>> groups = new ArrayList<>();
  static String[][] us;
  static String key(Locale l) { return String.join("\t", l.getLanguage(), l.getScript(), l.getCountry(), l.getVariant()); }
  /** Short names of all zones, and then long ones, each for the winter and for the summer. */
  static final Map<String, String[]> zoneNames = new java.util.concurrent.ConcurrentHashMap<>();
  /** What Java answers depends on which locales the program has used before. So each locale gets a program of its own. */
  static void ask(Collection<Locale> ls) throws Exception {
    java.util.concurrent.ExecutorService x = java.util.concurrent.Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors() / 2);
    List<java.util.concurrent.Future<?>> f = new ArrayList<>();
    for (Locale l : ls) f.add(x.submit(() -> {
      Process p = new ProcessBuilder(ProcessHandle.current().info().command().get(), "-XX:TieredStopAtLevel=1", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "Locales", "zones", l.getLanguage(), l.getScript(), l.getCountry(), l.getVariant()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
      String[] r = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).split("\n");
      sure(r.length == 2 * ids.length && p.waitFor() == 0, l);
      return zoneNames.put(key(l), r);
    }));
    for (java.util.concurrent.Future<?> y : f) y.get();
    x.shutdown();
  }
  static void answer(String[] a) {
    Locale l = a[4].length() == 2 ? new Locale(a[1], a[3], a[4]) : new Locale.Builder().setLanguage(a[1]).setScript(a[2]).setRegion(a[3]).setVariant(a[4]).build();
    Locale.setDefault(l);
    Arrays.sort(ids);
    for (int s = 0; s < 2; s++) for (String id : ids) { TimeZone z = TimeZone.getTimeZone(id); String w = z.getDisplayName(false, s, l), t = z.getDisplayName(true, s, l); sure(!(w + t).contains("|") && !(w + t).contains("="), id, l); System.out.println(w.equals(t) ? w : w + "|" + t); }
  }
  static int zones(Locale l, int style) {
    List<String> r = new ArrayList<>();
    for (int g = 0; g < groups.size(); g++) { String s = zoneNames.get(key(l))[style * ids.length + groups.get(g).get(0)]; if (!s.equals(us[style][g])) r.add(g + "=" + s); }
    return (style == 0 ? ZONES : LONG).of(r.toArray(new String[0]));
  }

  /** The numbers of a locale's lines. */
  static synchronized String rows(Locale l) { return symbols(l) + " " + patterns(l) + " " + names(l) + " " + alone(l) + " " + dates(l) + " " + zones(l, 0) + " " + zones(l, 1); }
  static Locale place(String language, String script, String country) { return new Locale.Builder().setLanguage(language).setScript(script).setRegion(country).build(); }
  static Locale example(String[] odd) { return place(odd[0], odd[1].equals("*") ? "" : odd[1].equals("+") ? "Zyyy" : odd[1], odd[2].equals("*") ? "" : odd[2]); }
  static String runs(List<Integer> v) { StringBuilder b = new StringBuilder(); for (int i = 0; i < v.size(); ) { int k = i; while (k < v.size() && v.get(k).equals(v.get(i))) k++; b.append(b.length() > 0 ? " " : "").append(v.get(i)); if (k - i > 1) b.append('*').append(k - i); i = k; } return b.toString(); }

  /**
   * Where Java looks when it does not list a locale: at the first of its candidates that it lists. These are the exceptions, with `*` for any
   * script or country, and `+` for any other script than those of Chinese. They are looked for among all languages of two and three letters, and all scripts.
   */
  static List<String[]> odd(Set<Locale> set) {
    ResourceBundle.Control ctl = ResourceBundle.Control.getControl(ResourceBundle.Control.FORMAT_DEFAULT);
    Function<Locale, String> answer = l -> { DecimalFormatSymbols s = DecimalFormatSymbols.getInstance(l); DateFormatSymbols n = DateFormatSymbols.getInstance(l); return s.getZeroDigit() + "" + s.getDecimalSeparator() + s.getGroupingSeparator() + s.getNaN() + s.getExponentSeparator() + list(n.getMonths()) + list(n.getShortWeekdays()) + list(n.getAmPmStrings()) + pattern(DateFormat.getDateInstance(0, l)) + pattern(DateFormat.getDateInstance(2, l)); };
    Predicate<Locale> odd = l -> { if (set.contains(l)) return false; for (Locale q : ctl.getCandidateLocales("", l)) if (set.contains(q)) return !answer.apply(l).equals(answer.apply(q)); throw new Error(); };
    Set<String> langs = new TreeSet<>(), countries = new TreeSet<>(Arrays.asList(Locale.getISOCountries()));
    for (Locale l : set) { langs.add(l.getLanguage()); countries.add(l.getCountry()); }
    langs.remove("");
    countries.remove("");
    for (char x = 'a'; x <= 'z'; x++) for (char y = 'a'; y <= 'z'; y++) { langs.add("" + x + y); for (char z = 'a'; z <= 'z'; z++) langs.add("" + x + y + z); }
    List<String> found = Collections.synchronizedList(new ArrayList<>());
    langs.parallelStream().forEach(la -> {
      if (odd.test(place(la, "", ""))) found.add(la + "\t" + (odd.test(place(la, "Zyyy", "")) ? "*" : "") + "\t" + (odd.test(place(la, "", "AQ")) ? "*" : ""));
      if (la.length() > 2 && set.stream().noneMatch(l -> l.getLanguage().equals(la))) return;
      if (!odd.test(place(la, "Zyyy", ""))) for (String sc : SCRIPTS) if (odd.test(place(la, sc, ""))) { sure(odd.test(place(la, sc, "AQ")), la, sc); found.add(la + "\t" + sc + "\t*"); }
      if (!odd.test(place(la, "", "AQ"))) for (String co : countries) if (odd.test(place(la, "", co))) { sure(odd.test(place(la, "Zyyy", co)), la, co); found.add(la + "\t*\t" + co); }
      for (Locale l : set) if (l.getLanguage().equals(la) && l.getScript().isEmpty() && l.getVariant().isEmpty() && !l.getCountry().isEmpty() && !odd.test(l) && !odd.test(place(la, "Zyyy", "")) && odd.test(place(la, "Zyyy", l.getCountry()))) {
        for (String sc : SCRIPTS) sure(set.contains(place(la, sc, l.getCountry())) || odd.test(place(la, sc, "")) || odd.test(place(la, sc, l.getCountry())) != (sc.equals("Hans") || sc.equals("Hant")), la, sc, l);
        found.add(la + "\t+\t" + l.getCountry());
      }
    });
    Collections.sort(found);
    return found.stream().map(f -> f.split("\t", -1)).collect(Collectors.toList());
  }

  static String text(int... c) { return new String(c, 0, c.length); }
  /** Rows of characters: the distance to the end of the row before, `+` and how many more, in base 36. */
  static String marks(IntPredicate p) {
    StringBuilder b = new StringBuilder();
    for (int x = 0, last = 0; x < 0x110000; x++) {
      if (x >= 0xd800 && x < 0xe000 || !p.test(x)) continue;
      int e = x;
      while (p.test(e + 1)) e++;
      b.append(b.length() > 0 ? " " : "").append(Integer.toString(x - last, 36)).append(e > x ? "+" + Integer.toString(e - x, 36) : "");
      last = x = e;
    }
    return b.toString();
  }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("zones")) { answer(a); return; }
    Locale[] listed = Locale.getAvailableLocales();
    List<Locale> all = new ArrayList<>(Arrays.asList(listed));
    all.sort(Comparator.comparing(Locale::toString));
    // This one stands for all locales that have a script but no language: Java takes other data for them than for no locale at all.
    all.add(new Locale.Builder().setScript("Zzzz").build());
    // This one is for languages that Java does not know, and for a country without a language, if they come with extensions.
    all.add(new Locale("xx"));
    Set<Locale> set = new HashSet<>(all.subList(0, all.size() - 2));
    List<String[]> odd = odd(set);
    List<Locale> asked = new ArrayList<>(all); for (String[] o : odd) asked.add(example(o));
    // Countries with another script than those that Java lists for them, and Chinese elsewhere: some have other lines than the listed locale nearest to them.
    List<Locale> foreign = new ArrayList<>(Arrays.asList(place("zh", "", "AQ"), place("zh", "Zyyy", "AQ")));
    for (Locale l : set) if (!l.getLanguage().isEmpty() && !l.getCountry().isEmpty() && l.getScript().isEmpty() && l.getVariant().isEmpty()) for (String sc : l.getLanguage().equals("zh") ? new String[] {"Zyyy", "Hans", "Hant"} : new String[] {"Zyyy"}) if (!set.contains(place(l.getLanguage(), sc, l.getCountry()))) foreign.add(place(l.getLanguage(), sc, l.getCountry()));
    foreign.sort(Comparator.comparing(Locale::toString));
    asked.addAll(foreign);
    ask(asked);
    Arrays.sort(ids);
    Map<String, List<Integer>> by = new LinkedHashMap<>();
    for (int i = 0; i < ids.length; i++) { StringBuilder b = new StringBuilder(); for (Locale l : asked) { String[] n = zoneNames.get(key(l)); b.append(n[i]).append('=').append(n[ids.length + i]).append('='); } by.computeIfAbsent(b.toString(), k -> new ArrayList<>()).add(i); }
    groups.addAll(by.values());
    us = new String[2][groups.size()];
    for (int s = 0; s < 2; s++) for (int g = 0; g < groups.size(); g++) us[s][g] = zoneNames.get(key(Locale.US))[s * ids.length + groups.get(g).get(0)];

    List<String[]> places = new ArrayList<>();
    for (Locale l : all) places.add(new String[] {l.getLanguage(), l.getScript(), l.getCountry(), l.getVariant(), rows(l)});
    // With another calendar or other digits. Two locales of Java have that already.
    List<String[]> others = new ArrayList<>();
    for (String ca : CALENDARS) {
      List<List<Integer>> v = new ArrayList<>(); for (int i = 0; i < 3; i++) v.add(new ArrayList<>());
      for (Locale l : all) { Locale x = l.hasExtensions() ? new Locale.Builder().setLanguage(l.getLanguage()).setRegion(l.getCountry()).build() : l; x = with(x, "ca", ca); v.get(0).add(alone(x)); v.get(1).add(dates(x)); v.get(2).add(eras(x, ca)); }
      others.add(new String[] {"calendar", ca, runs(v.get(0)), runs(v.get(1)), runs(v.get(2))});
    }
    for (String nu : DIGITS) {
      List<List<Integer>> v = new ArrayList<>(); for (int i = 0; i < 2; i++) v.add(new ArrayList<>());
      for (Locale l : all) { Locale x = l.hasExtensions() ? new Locale.Builder().setLanguage(l.getLanguage()).setRegion(l.getCountry()).build() : l; x = with(x, "nu", nu); v.get(0).add(symbols(x)); v.get(1).add(patterns(x)); }
      others.add(new String[] {"digits", nu, runs(v.get(0)), runs(v.get(1))});
    }

    // All lines have to be there before the first one is written.
    ResourceBundle.Control ctl = ResourceBundle.Control.getControl(ResourceBundle.Control.FORMAT_DEFAULT);
    List<String[]> strange = new ArrayList<>();
    for (Locale l : foreign) {
      Locale near = null; for (Locale q : ctl.getCandidateLocales("", l)) if (set.contains(q)) { near = q; break; }
      if (!rows(l).equals(rows(near))) strange.add(new String[] {"foreign", l.getLanguage(), l.getScript().equals("Zyyy") ? "+" : l.getScript(), l.getCountry().equals("AQ") ? "*" : l.getCountry(), rows(l)});
    }
    for (String[] o : odd) rows(example(o));

    line("# What Java 21 says about languages and places, for all locales that it lists. Written by tests/lang/tables/Locales.java.");
    line("# The data are those of the Unicode CLDR project. Copyright \u00a9 1991-2022 Unicode, Inc. Their licence is in UNICODE-LICENSE.txt.");
    for (Lines l : new Lines[] {SYMBOLS, PATTERNS, NAMES, ALONE, DATES, ERAS}) l.write();
    for (List<Integer> g : groups) line("group", g.stream().map(i -> ids[i]).collect(Collectors.joining(" ")));
    for (String[] p : places) line("locale", p[0], p[1], p[2], p[3], p[4]);
    for (String[] o : others) line(o);

    // The listed locale that is most like it, `-` if that has no language, and the numbers of its own lines.
    Map<Locale, String> known = new LinkedHashMap<>(); for (Locale q : all) if (set.contains(q) && !q.hasExtensions()) known.put(q, rows(q));
    for (String[] o : odd) {
      String[] v = rows(example(o)).split(" ");
      Locale best = null; int most = -1;
      for (Locale q : known.keySet()) { String[] w = known.get(q).split(" "); int n = 0; for (int i = 0; i < v.length; i++) if (v[i].equals(w[i])) n++; if (n > most) { most = n; best = q; } }
      line("odd", o[0], o[1], o[2], best.equals(Locale.ROOT) ? "-" : best.toString(), String.join(" ", v));
    }
    for (String[] o : strange) line(o);
    // The week: its first day, and how many days of January the first one needs.
    Set<String> countries = new TreeSet<>(Arrays.asList(Locale.getISOCountries())); for (Locale l : set) countries.add(l.getCountry());
    Map<String, List<String>> week = new TreeMap<>(); for (String c : countries) { if (c.length() != 2) continue; Calendar x = Calendar.getInstance(new Locale("en", c)); week.computeIfAbsent(x.getFirstDayOfWeek() + " " + x.getMinimalDaysInFirstWeek(), k -> new ArrayList<>()).add(c); }
    week.forEach((k, v) -> line("week", k, String.join(" ", v)));
    line("languages", Arrays.stream(Locale.getISOLanguages()).map(l -> { try { return l + new Locale(l).getISO3Language(); } catch (MissingResourceException e) { return l; } }).collect(Collectors.joining(" ")));
    line("countries", Arrays.stream(Locale.getISOCountries()).map(l -> { try { return l + new Locale("", l).getISO3Country(); } catch (MissingResourceException e) { return l; } }).collect(Collectors.joining(" ")));
    // What a letter does in Lithuanian and Turkish depends on the marks behind and before it.
    Locale lt = new Locale("lt"), tr = new Locale("tr");
    line("above", marks(x -> text('I', x).toLowerCase(lt).startsWith("i\u0307")));
    line("between", marks(x -> x != 0x307 && text('I', x, 0x307).toLowerCase(tr).startsWith("i")));
    line("dotted", marks(x -> !text('a', ' ', x, 0x307).toUpperCase(lt).contains("\u0307")));
    line("former", String.join(" ", new TreeSet<>(Locale.getISOCountries(Locale.IsoCountryCode.PART3))));
    // Codes for time zones, as in `u-tz-frpar`. Java has no list of them, so all texts of five letters are asked, and longer ones that begin as those in use do.
    TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Wake"));
    Map<String, String> codes = new java.util.concurrent.ConcurrentSkipListMap<>();
    LongConsumer five = i -> { char[] c = new char[5]; for (int k = 4; k >= 0; k--) { c[k] = (char) ('a' + i % 26); i /= 26; } for (String w : new String[] {new String(c), "us" + new String(c)}) { String id = Calendar.getInstance(with(Locale.ENGLISH, "tz", w)).getTimeZone().getID(); if (!id.equals("Pacific/Wake")) codes.put(w, id); } };
    LongStream.range(0, 26 * 26 * 26 * 26 * 26).parallel().forEach(five);
    for (String w : "gmt utc unk hebron gazastrp utce01 utce02 utce03 utce04 utce05 utce06 utce07 utce08 utce09 utce10 utce11 utce12 utce13 utce14 utcw01 utcw02 utcw03 utcw04 utcw05 utcw06 utcw07 utcw08 utcw09 utcw10 utcw11 utcw12".split(" ")) { String id = Calendar.getInstance(with(Locale.ENGLISH, "tz", w)).getTimeZone().getID(); sure(!id.equals("Pacific/Wake"), w); codes.put(w, id); }
    line("tz", codes.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(" ")));
    // How a logger calls its levels, for the languages and countries that have words of their own. Others look at their candidates.
    Function<Locale, String> levels = l -> { Locale.setDefault(l); return Arrays.stream(new Level[] {Level.SEVERE, Level.WARNING, Level.INFO, Level.CONFIG, Level.FINE, Level.FINER, Level.FINEST, Level.ALL, Level.OFF}).map(Level::getLocalizedName).collect(Collectors.joining("|")); };
    Map<Locale, String> called = new LinkedHashMap<>(); called.put(Locale.ROOT, levels.apply(Locale.ROOT));
    for (Locale l : set) if (!l.hasExtensions() && l.getCountry().isEmpty() && l.getScript().isEmpty() && !levels.apply(l).equals(called.get(Locale.ROOT))) called.put(l, levels.apply(l));
    for (Locale l : set) if (!l.hasExtensions() && !l.getCountry().isEmpty() && l.getScript().isEmpty() && !levels.apply(l).equals(called.getOrDefault(new Locale(l.getLanguage()), called.get(Locale.ROOT)))) called.put(l, levels.apply(l));
    for (Locale l : set) { String w = null; for (Locale q : ResourceBundle.Control.getControl(ResourceBundle.Control.FORMAT_DEFAULT).getCandidateLocales("", l)) if ((w = called.get(q)) != null) break; sure(levels.apply(l).equals(w), l); }
    called.keySet().stream().sorted(Comparator.comparing(Locale::toString)).forEach(l -> line("levels", l.toString(), called.get(l)));
    ZONES.write();
    Files.write(Paths.get(a[0]), out.toString().getBytes(StandardCharsets.UTF_8));
    Map<String, long[]> size = new LinkedHashMap<>(); for (String s : out.toString().split("\n")) { long[] n = size.computeIfAbsent(s.split("\t")[0], k -> new long[2]); n[0]++; n[1] += s.getBytes(StandardCharsets.UTF_8).length + 1; }
    size.forEach((k, n) -> System.out.println(k + ": " + n[0] + " lines, " + n[1] + " bytes"));

    // The long names of zones: the first line has all of the United States.
    out = new StringBuilder();
    line(("us\t" + String.join("\t", us[1])).split("\t", -1));
    List<Map<String, String>> before = new ArrayList<>();
    for (String s : LONG.all.keySet()) {
      Map<String, String> m = new LinkedHashMap<>(); if (!s.isEmpty()) for (String c : s.split("\t")) m.put(c.substring(0, c.indexOf('=')), c.substring(c.indexOf('=') + 1));
      String best = null;
      for (int i = 0; i <= before.size(); i++) {
        Map<String, String> o = i == before.size() ? Map.of() : before.get(i);
        List<String> d = new ArrayList<>();
        m.forEach((k, v) -> { if (!v.equals(o.get(k))) d.add(k + "=" + v); });
        for (String k : o.keySet()) if (!m.containsKey(k)) d.add(k + "=" + us[1][Integer.parseInt(k)]);
        String t = "long\t" + (i == before.size() ? "" : i) + (d.isEmpty() ? "" : "\t" + String.join("\t", d));
        if (best == null || t.length() < best.length()) best = t;
      }
      line(best.split("\t", -1));
      before.add(m);
    }
    java.io.ByteArrayOutputStream z = new java.io.ByteArrayOutputStream();
    try (java.util.zip.GZIPOutputStream g = new java.util.zip.GZIPOutputStream(z) { { def.setLevel(9); } }) { g.write(out.toString().getBytes(StandardCharsets.UTF_8)); }
    String text = Base64.getEncoder().encodeToString(z.toByteArray());
    Files.write(Paths.get(a[1]), (text.replaceAll("(.{1,200})", "$1\n")).getBytes(StandardCharsets.UTF_8));
    System.out.println("long names: " + out.length() + " characters, " + text.length() + " packed");
  }
}
