import java.io.File;
import java.net.URI;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What `File` and `Path` say about names, without looking at a disk: one line for each question. Nothing in it depends on the machine but the system that Java runs on, so the output of a Java
 * on Windows is a file that a port can be compared with anywhere. Paths SEED COUNT also asks about COUNT random names.
 */
public class Paths {
  interface Act { Object run() throws Exception; }
  /** The text with everything outside of ASCII, control characters and backslashes written as \\uXXXX. */
  static String plain(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) if (c == '\\' || c >= ' ' && c < 127) b.append(c); else b.append(String.format("{%04x}", (int) c)); return b.toString(); }
  static StringBuilder line;
  static void t(String what, Act a) { String r; try { Object o = a.run(); r = String.valueOf(o); } catch (Throwable e) { r = "!! " + e; } line.append(" | ").append(what).append('=').append(plain(r)); }
  static void one(String s) {
    line = new StringBuilder("FILE ").append(plain(s)); File f = new File(s);
    t("", f::getPath); t("name", f::getName); t("parent", f::getParent); t("abs", f::isAbsolute); t("hash", f::hashCode); t("low", () -> f.equals(new File(s.toLowerCase()))); t("up", () -> f.hashCode() == new File(s.toUpperCase()).hashCode());
    t("parentFile", f::getParentFile); if (f.isAbsolute()) { t("absolute", f::getAbsolutePath); t("uri", f::toURI); }
    System.out.println(line);
    line = new StringBuilder("PATH ").append(plain(s)); Path p;
    try { p = Path.of(s); } catch (InvalidPathException e) { System.out.println(line.append(" !! ").append(plain(e.toString())).append(" index ").append(e.getIndex()).append(" reason ").append(e.getReason())); return; }
    t("", p::toString); t("abs", p::isAbsolute); t("root", p::getRoot); t("file", p::getFileName); t("parent", p::getParent); t("count", p::getNameCount); t("names", () -> { List<String> l = new ArrayList<>(); for (Path q : p) l.add(q.toString()); return l; });
    t("normal", p::normalize); t("toFile", p::toFile); if (p.isAbsolute()) t("uri", p::toUri);
    System.out.println(line);
  }
  static void two(String a, String b) {
    line = new StringBuilder("TWO ").append(plain(a)).append("  ").append(plain(b));
    t("file", () -> new File(a, b)); t("file2", () -> new File(new File(a), b)); t("cmp", () -> Integer.signum(new File(a).compareTo(new File(b)))); t("eq", () -> new File(a).equals(new File(b)));
    try { Path p = Path.of(a), q = Path.of(b);
      t("resolve", () -> p.resolve(q)); t("sibling", () -> p.resolveSibling(q)); t("rel", () -> p.relativize(q)); t("starts", () -> p.startsWith(q)); t("ends", () -> p.endsWith(q)); t("pcmp", () -> Integer.signum(p.compareTo(q))); t("peq", () -> p.equals(q)); t("of", () -> Path.of(a, b)); t("hash", () -> p.hashCode() == q.hashCode());
    } catch (InvalidPathException e) { }
    System.out.println(line);
  }
  static void uri(String s) { line = new StringBuilder("URI ").append(plain(s)); t("file", () -> new File(new URI(s))); t("path", () -> Path.of(new URI(s))); System.out.println(line); }
  public static void main(String[] x) {
    System.out.println("separator " + File.separator + " " + File.pathSeparator);
    String[] all = {"", ".", "..", "a", "a.tla", "a/b", "a\\b", "a//b", "a\\\\b", "a/\\b", "a\\/b", "a/", "a\\", "a//", "a\\\\", "/", "\\", "//", "\\\\", "///", "\\\\\\", "/a", "\\a", "//a", "\\\\a", "\\\\a\\", "\\\\a\\b", "\\\\a\\b\\", "\\\\a\\b\\c", "//a/b/c/d", "///a/b", "\\\\\\a\\b",
        "C:", "c:", "C:\\", "C:/", "c:\\", "C:\\\\", "C:a", "C:a\\b", "C:\\a", "C:/a/b", "c:\\A\\b", "C:\\a\\", "C:\\a\\\\b\\", "C::", "C:\\:", "C:.", "C:..", "C:\\.", "C:\\..", "C:\\a\\..\\b", "C:\\..\\..\\a", "/C:", "/C:/", "/C:/a", "\\C:\\a", "/C:a", "//C:/a", "CC:\\a", "1:\\a", "a:b", "ab:c", "a:b:c", ":", ":a",
        "a\\.\\b", "a\\..\\b", "..\\a", "..\\..\\a", ".\\a", "a\\..", "a\\.", "a\\..\\..", "a\\..\\..\\b", "\\..\\a", "\\\\a\\b\\..", "\\\\a\\b\\..\\c", "\\\\a\\b\\c\\..\\d", "/a/../b", "/..",
        " ", " a", "a ", "a \\b", "a\\b ", "a.", "a..", "a. ", "a.\\b", "a\\b.", ". ", ".. ", "...", "a\\ \\b", " \\", "C:\\a ", "C:\\a.", "C: a", "C:\\ ",
        "CON", "con", "NUL", "nul.txt", "COM1", "LPT9.tla", "a\\con", "C:\\aux", "PRN.", "CONIN$", "a*b", "a?b", "a<b", "a>b", "a|b", "a\"b", "a\tb", "a\nb", "a\u0000b", "a\u007fb", "*", "C:\\a*",
        "\\\\?\\C:\\a", "\\\\.\\C:\\a", "\\\\?\\UNC\\a\\b\\c", "\\\\.\\pipe\\a", "\\\\?\\", "\\??\\C:\\a", "//?/C:/a", "\\\\server\\share\\dir\\file.tla", "//server/share/dir/file.tla", "\\\\server\\c$\\a", "\\\\a b\\c d\\e f", "\\\\a?\\b", "\\\\a*\\b\\c",
        "\u00c4", "\u00e4", "a\u0130", "\u0131", "\u00df", "stra\u00dfe\\STRASSE", "\u01c4", "\u03a3", "\u03c2", "\u4e2d\\\u6587", "\ud83d\ude00", "\ud800", "\udc00x", "~", "~/a", "$a", "%TEMP%", "a,b;c", "a=b", "a'b", "file:///C:/a", "MC.TLA", "Mc.Tla", "ABC\\def\\GHI", "a/b\\c/d", "tla2sany\\StandardModules\\Naturals.tla"};
    for (String s : all) one(s);
    String[] few = {"", ".", "..", "a", "A", "b", "a\\b", "a/b/c", "a\\", "\\", "/a", "\\A\\b", "C:", "c:", "C:\\", "c:/", "C:a", "C:\\a", "c:\\A", "C:\\a\\b", "D:\\a", "D:b", "\\\\s\\t", "\\\\s\\t\\u", "\\\\S\\T\\U", "//s/t/u/v", "..\\a", "a\\..\\b", "\u00e4", "\u00c4", "a ", "/C:/a"};
    for (String a : few) for (String b : few) two(a, b);
    for (String s : new String[] {"file:///C:/a", "file:/C:/a", "file:/c:/A/", "file:/a", "file:///a/b", "file://server/share/a", "file://server/share", "file:/C:/a%20b", "file:/C:/%C3%A4", "file:/C:", "file:/C:/", "file:C:/a", "file:a", "file:///", "file:/C:/a?b", "file:/C:/a#b", "file:/C%3A/a", "file:/C|/a", "http://a/b", "file:/C:/a%5Cb", "file:/C:/a%2Fb", "file:////s/t/u", "file://a@b/c", "file://s:80/t/u", "a", "file:/C:/a//b", "file:/CC:/a"}) uri(s);
    if (x.length > 1) { Random r = new Random(Long.parseLong(x[0])); String c = "\\\\\\///aAbB..:C  c1-_~*\u00e4\u00c4?"; for (int n = Integer.parseInt(x[1]); n > 0; n--) { StringBuilder b = new StringBuilder(); if (r.nextInt(3) == 0) b.append(r.nextInt(3) == 0 ? "\\\\s\\t" : "C:"); for (int k = r.nextInt(9); k >= 0; k--) b.append(c.charAt(r.nextInt(c.length() - (r.nextInt(4) == 0 ? 0 : 4)))); one(b.toString()); if (n % 4 == 0) two(b.toString(), few[r.nextInt(few.length)]); } }
  }
}
