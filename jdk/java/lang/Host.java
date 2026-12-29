package java.lang;

import java.nio.charset.*;
import java.util.*;

/** The user's language and encoding: what the C library says about them, and what Java makes of that. */
public final class Host {
  private static String messages, letters, missing;
  private static volatile String code; // the last one to be set
  private static Charset names;

  private static void start() { if (code == null) load(); }
  private static synchronized void load() {
    if (code != null) return;
    byte[] b = new byte[4096];
    int n = Sys.locale(b), at = 0;
    String[] s = {"en_US.UTF-8", "en_US.UTF-8", "UTF-8"};
    for (int i = 0, k = 0; i < n; i++) if (b[i] == 0) { char[] c = new char[i - at]; for (int j = 0; j < c.length; j++) c[j] = (char) (b[at + j] & 0xff); s[k++] = new String(c); at = i + 1; }
    messages = s[0];
    letters = s[1];
    String c = s[2].equals("EUC-JP") ? "EUC-JP-LINUX" : s[2];
    names = Sys.windows() ? StandardCharsets.UTF_8 : Charset.early(c); // on Windows, `windows.c` turns names into the characters of the system
    if (names == null) { names = StandardCharsets.UTF_8; missing = c; }
    code = c;
  }

  // ---------------------------------------------------------------- names of files, arguments and variables

  static boolean simple(String s) { for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 128) return false; return true; }
  /** The text for bytes that come from the system. */
  public static String text(byte[] b, int off, int n) { start(); return new String(b, off, n, names); }
  /** The bytes for the system. A `?` takes the place of a character that the encoding does not have. */
  public static byte[] bytes(String s) { start(); return s.getBytes(names); }
  /** The same for `java.io.File`: in Latin-1 it makes two of them for a pair of surrogates. */
  public static byte[] name(String s) {
    start();
    if (!names.latin1() || simple(s)) return bytes(s);
    byte[] b = new byte[s.length()];
    for (int i = 0; i < b.length; i++) b[i] = (byte) (s.charAt(i) < 256 ? s.charAt(i) : '?');
    return b;
  }
  /** The same, or null if there is such a character. */
  public static byte[] exact(String s) { start(); if (simple(s)) return s.getBytes(StandardCharsets.ISO_8859_1); try { return names.strict(s); } catch (CharacterCodingException e) { return null; } }
  /** Bytes with a zero at the end, as the system wants them. */
  public static byte[] zero(byte[] b) { return Arrays.copyOf(b, b.length + 1); }

  // Bytes as a string, where each character stands for one of them.
  public static String raw(byte[] b) { return new String(b, StandardCharsets.ISO_8859_1); }
  public static byte[] bytesOf(String b) { return b.getBytes(StandardCharsets.ISO_8859_1); }
  public static String textOf(String b) { if (simple(b)) return b; byte[] x = bytesOf(b); return text(x, 0, x.length); }

  /** The bytes of the working directory, or null. */
  public static byte[] directory() { byte[] b = new byte[4096]; int n = Sys.getcwd(b); return n < 0 ? null : Arrays.copyOf(b, n); }
  /** The names in a directory, each character a byte, or null if there is no such directory. */
  public static List<String> names(byte[] path) {
    int fd = Sys.open(path, 0x10000, 0);
    if (fd < 0) return null;
    List<String> l = new ArrayList<>();
    byte[] b = new byte[32768];
    for (int n; (n = Sys.getdents(fd, b)) > 0; ) for (int i = 0; i < n; ) {
      int size = b[i + 16] & 0xff | (b[i + 17] & 0xff) << 8, e = i + 19;
      while (b[e] != 0) e++;
      String s = new String(b, i + 19, e - i - 19, StandardCharsets.ISO_8859_1);
      if (!s.equals(".") && !s.equals("..")) l.add(s);
      i += size;
    }
    Sys.close(fd);
    return l;
  }
  /** An absolute path without `.`, `..` and symbolic links, as far as it exists. Each character is a byte. */
  public static String real(String path) {
    Deque<String> todo = new ArrayDeque<>(Arrays.asList(path.split("/")));
    String at = "";
    byte[] b = new byte[4096];
    for (int links = 0; !todo.isEmpty(); ) {
      String s = todo.pop();
      if (s.isEmpty() || s.equals(".")) continue;
      if (s.equals("..")) { at = at.substring(0, Math.max(at.lastIndexOf('/'), 0)); continue; }
      int n = Sys.readlink(bytesOf(at + "/" + s + "\0"), b);
      if (n <= 0 || ++links > 40) { at += "/" + s; continue; }
      String to = new String(b, 0, n, StandardCharsets.ISO_8859_1);
      if (to.startsWith("/")) at = "";
      String[] parts = to.split("/");
      for (int i = parts.length - 1; i >= 0; i--) todo.push(parts[i]);
    }
    return at.isEmpty() ? "/" : at;
  }

  // ---------------------------------------------------------------- properties

  /** Adds what the system says about language and encoding to the options of the program. */
  static void properties(Properties p) {
    start();
    p.setProperty("native.encoding", code);
    p.setProperty("sun.jnu.encoding", missing == null ? code : "UTF-8");
    String f = p.getProperty("file.encoding");
    p.setProperty("file.encoding", f == null ? "UTF-8" : f.equals("COMPAT") ? code : f);
    for (String k : new String[] {"stdout.encoding", "stderr.encoding"}) if (p.getProperty(k) == null) p.setProperty(k, p.getProperty("sun." + k, code));
    String[] a = parts(messages), b = parts(letters);
    for (int i = 0; i < 4; i++) {
      String k = i == 0 ? "user.language" : i == 1 ? "user.script" : i == 2 ? "user.country" : "user.variant";
      // One that is given stands for both kinds.
      if (p.getProperty(k) != null) continue;
      if (a[i] != null) p.setProperty(k, a[i]); else if (Sys.windows()) p.setProperty(k, "");
      if (b[i] != null && !b[i].equals(a[i]) && p.getProperty(k + ".format") == null) p.setProperty(k + ".format", b[i]);
    }
  }
  /** Java says this at the start. */
  static void warn() {
    byte[] b;
    boolean given = false;
    for (int i = 0; (b = Sys.option(i)) != null; i++) if (raw(b).startsWith("java.io.tmpdir=") || raw(b).equals("java.io.tmpdir")) given = true;
    if (given && !new java.io.File(System.temp()).isDirectory()) System.err.println("WARNING: java.io.tmpdir directory does not exist");
    if (missing != null) System.err.println("WARNING: The encoding of the underlying platform's file system is not supported: " + missing);
  }

  private static final String LANGUAGES = " cz=cs he=iw hs=en id=in sh=sr su=fi ua=en C=en POSIX=en catalan=ca croatian=hr czech=cs danish=da dansk=da deutsch=de dutch=nl finnish=fi french=fr german=de"
      + " greek=el hebrew=he hrvatski=hr hungarian=hu icelandic=is italian=it japanese=ja norwegian=no polish=pl portuguese=pt romanian=ro russian=ru slovak=sk slovene=sl slovenian=sl"
      + " spanish=es swedish=sv turkish=tr ";
  /** Names that stand for a language and a country. */
  private static final String WHOLE = " bokmal=nb_NO eesti=et_EE estonian=et_EE galego=gl_ES galician=gl_ES hebrew=iw_IL korean=ko_KR lithuanian=lt_LT nynorsk=nn_NO thai=th_TH ";
  /** The country of a language that comes without one. */
  private static final String COUNTRIES = " ar=EG be=BY bg=BG br=FR ca=ES cs=CZ da=DK de=DE el=GR en=US es=ES et=EE eu=ES fi=FI fr=FR ga=IE gl=ES iw=IL hr=HR hu=HU in=ID is=IS it=IT ja=JP kl=GL ko=KR lt=LT lv=LV mk=MK nl=NL no=NO pl=PL"
      + " pt=PT ro=RO ru=RU se=NO sk=SK sl=SI sq=AL sr=CS sv=SE th=TH tr=TR uk=UA vi=VN wa=BE zh=CN ";
  private static final String SCRIPTS = " latin=Latn iqtelif=Latn cyrillic=Cyrl devanagari=Deva Arab=Arab Cyrl=Cyrl Deva=Deva Ethi=Ethi Hans=Hans Hant=Hant Latn=Latn Sund=Sund Syrc=Syrc Tfng=Tfng ";
  private static String find(String list, String k) { int i = list.indexOf(" " + k + "="); if (k.isEmpty() || i < 0) return null; i += k.length() + 2; return list.substring(i, list.indexOf(' ', i)); }
  /** The same for a name of Windows, such as `sr_Latn_RS`. For Java, both kinds of Norwegian are `no` there, and what stands behind the country does not count. */
  private static String[] own(String s) {
    String[] p = s.split("_"), r = new String[4];
    int i = 0;
    r[0] = p[i++];
    if (i < p.length && p[i].length() == 4) r[1] = p[i++];
    if (i < p.length) r[2] = p[i];
    if (r[0].equals("nn")) r[3] = "NY";
    if (r[0].equals("nn") || r[0].equals("nb")) r[0] = "no";
    return r;
  }
  /** Language, script, country and variant of a name like `sr_RS.utf8@latin`; null for what it does not say. */
  static String[] parts(String s) {
    if (Sys.windows()) return own(s);
    if (s.equals("C") || s.equals("POSIX")) s = "en_US";
    String mod = null, c = null;
    int i = s.indexOf('@');
    if (i >= 0) { mod = s.substring(i + 1); s = s.substring(0, i); }
    i = s.indexOf('.');
    if (i >= 0) s = s.substring(0, i);
    if (find(WHOLE, s) != null) s = find(WHOLE, s);
    i = s.indexOf('_');
    if (i >= 0) { c = s.substring(i + 1); s = s.substring(0, i); }
    String l = find(LANGUAGES, s);
    if (l == null) l = s;
    if (c == null && !s.equals("sh") && !s.equals("C") && !s.equals("POSIX")) c = find(COUNTRIES, l);
    if (c != null) c = c.equals("YU") ? "CS" : c.equals("RN") ? "US" : c;
    return new String[] {l, mod == null ? null : find(SCRIPTS, mod), c, "nynorsk".equals(mod) ? "NY" : null};
  }
}
