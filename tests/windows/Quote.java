import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Which command line Java makes out of a list of words on Windows: starts a program that writes down its own line, for many words, and says how each program is found. Quote ECHO.exe */
public class Quote {
  static int n;
  static String plain(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) if (c >= ' ' && c < 127) b.append(c); else b.append(String.format("{%04x}", (int) c)); return b.toString(); }
  static void t(File dir, String... c) {
    String r; try { ProcessBuilder p = new ProcessBuilder(c).redirectErrorStream(true); if (dir != null) p.directory(dir); Process q = p.start(); q.getOutputStream().close(); byte[] b = q.getInputStream().readAllBytes(); r = q.waitFor() + " " + new String(b, StandardCharsets.UTF_8); } catch (Throwable e) { r = "!! " + e; for (Throwable x = e.getCause(); x != null; x = x.getCause()) r += " <- " + x; }
    StringBuilder w = new StringBuilder(); for (String s : c) w.append('[').append(plain(s)).append(']'); System.out.println(w + (dir == null ? "" : " in " + dir) + " -> " + plain(r.replace(System.getProperty("user.dir"), "DIR")));
  }
  public static void main(String[] a) throws Exception {
    String e = a[0]; for (String way : new String[] {null, "true", "false"}) { if (way == null) System.clearProperty("jdk.lang.Process.allowAmbiguousCommands"); else System.setProperty("jdk.lang.Process.allowAmbiguousCommands", way); System.out.println("== allowAmbiguousCommands " + way);
      for (String s : new String[] {"a", "", " ", "a b", "a\tb", "\"", "\"\"", "a\"b", "\"a\"", "\"a b\"", "\"a b", "a b\"", "\"a\" \"b\"", "a\\", "a\\\\", "a b\\", "a b\\\\", "a\\\"b", "a \\\"b", "\\", "\\\\", "\\\"", "*", "?", "%PATH%", "^", "&", "|", "<", ">", "a&b", "a<b c", "'a b'", "a=b", "a,b", "a;b", "(a)", "\u00e9\u20ac \ud83d\ude00", "a\nb", "C:\\Program Files\\x\\", "\"C:\\Program Files\\x\\\"", "-x", "/c"}) t(null, e, s);
      t(null, e); t(null, e, "a", "b c", "", "d"); t(null, "\"" + e + "\"", "a b"); t(null, "\"" + e + "\"", "a", "\"b c\""); t(null, e + " x", "a"); t(null, e + " \"x y\""); }
    System.clearProperty("jdk.lang.Process.allowAmbiguousCommands"); Path e2 = Path.of("with space"); Files.createDirectories(e2); Path x = e2.resolve("echo it.exe"); Files.copy(Path.of(e), x, StandardCopyOption.REPLACE_EXISTING); Files.copy(Path.of(e), Path.of("echohere.exe"), StandardCopyOption.REPLACE_EXISTING); Files.copy(Path.of(e), Path.of("noend"), StandardCopyOption.REPLACE_EXISTING); Files.copy(Path.of(e), e2.resolve("inside.exe"), StandardCopyOption.REPLACE_EXISTING);
    String dir = System.getProperty("user.dir"); t(null, x.toString(), "a b"); t(null, dir + "\\" + x, "a"); t(null, "with space\\echo it", "a"); t(null, "with space/echo it.exe", "a"); t(null, "echohere", "a"); t(null, "echohere.exe", "a"); t(null, ".\\echohere", "a"); t(null, "./echohere", "a"); t(null, "noend", "a"); t(null, "noend.", "a"); t(null, "ECHOHERE.EXE", "a"); t(new File("with space"), "inside", "a"); t(new File("with space"), "inside.exe", "a"); t(new File("with space"), "echohere", "a"); t(new File("with space\\"), "cmd", "/c", "cd"); t(new File("nope"), "echohere"); t(new File("echohere.exe"), "echohere");
    Files.writeString(Path.of("b1.bat"), "@echo line %*\r\n@exit /b 5\r\n"); Files.writeString(Path.of("b2.cmd"), "@echo cmd %1 %2\r\n"); for (String[] b : new String[][] {{"b1.bat"}, {"b1.bat", "a"}, {"b1.bat", "a b", "c"}, {"b1.bat", "a&b"}, {"b1.bat", "a\"b"}, {"b1.bat", "\"a b\""}, {"b1.bat", "a^b"}, {"b2.cmd", "x y", "z"}, {".\\b1.bat", "a<b"}, {dir + "\\b1.bat", "q"}, {"b1", "a"}, {"B1.BAT", "a|b"}}) t(null, b);
    t(null, "a\0b"); t(null, e, "a\0b"); try { new ProcessBuilder().start(); } catch (Throwable y) { System.out.println(y); } try { new ProcessBuilder(e, null).start(); } catch (Throwable y) { System.out.println(y); }
    ProcessBuilder p = new ProcessBuilder(e, "env"); Map<String, String> m = p.environment(); System.out.println("env: " + m.get("PATH").equals(m.get("path")) + " " + m.containsKey("pAtH") + " " + m.put("Path", "new") .isEmpty() + " " + m.get("PATH") + " " + m.keySet().stream().filter(k -> k.equalsIgnoreCase("path")).toList()); m.put("a_b", "1"); m.put("A_B", "2"); m.put("Zz", "\u00e9"); m.remove("TEMP"); List<String> l = new ArrayList<>(m.keySet()); System.out.println("order: " + (l.equals(l.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList())) + " " + l.stream().filter(k -> k.equalsIgnoreCase("a_b")).toList() + " " + m.get("a_B"));
    p.redirectErrorStream(true); Process q = p.start(); for (String s : new String(q.getInputStream().readAllBytes(), StandardCharsets.UTF_8).split("\n")) if (s.matches("(?i)(command|path=|a_b=|zz=|temp=|systemroot=|sorted).*")) System.out.println("  " + plain(s.trim().replace(System.getProperty("user.dir"), "DIR")));
  }
}
