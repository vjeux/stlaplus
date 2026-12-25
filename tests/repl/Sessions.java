import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Sessions of the REPL with Java and with the port, compared: what it prints, its exit code and its history file. The input comes from a pipe, or is typed at a terminal that `script` makes.
 *
 *     java tests/repl/Sessions.java pipe|tty JAVA TLA2TOOLS PORT
 *
 * In `pipe.txt` and `tty.txt` each line is a session: what is typed, and behind a tab what the history file holds before. `~` stands for a moment without typing.
 */
public class Sessions {
  public static void main(String[] a) throws Exception {
    boolean tty = a[0].equals("tty");
    List<String> java = List.of(a[1], "-cp", a[2], "tlc2.REPL"), port = List.of(a[3], "tlc2.REPL");
    ExecutorService x = Executors.newFixedThreadPool(12);
    Map<String, List<Future<String>>> all = new LinkedHashMap<>();
    for (String l : Files.readAllLines(Path.of("tests/repl/" + a[0] + ".txt"))) {
      if (l.startsWith("#")) continue;
      String[] s = l.split("\t", 2);
      for (String term : tty ? new String[] {"xterm-256color", "linux", "dumb"} : new String[] {"dumb"})
        all.put(term + " " + l, List.of(x.submit(() -> run(java, term, plain(s[0]), s.length > 1 ? plain(s[1]) : null, tty)), x.submit(() -> run(port, term, plain(s[0]), s.length > 1 ? plain(s[1]) : null, tty))));
    }
    int same = 0;
    for (Map.Entry<String, List<Future<String>>> e : all.entrySet()) {
      String j = e.getValue().get(0).get(), p = e.getValue().get(1).get();
      if (j.equals(p)) same++; else System.out.println("DIFFERENT " + e.getKey() + "\n--- java\n" + j + "\n--- port\n" + p);
    }
    x.shutdown();
    System.out.println(all.size() + " sessions, " + same + " the same");
    System.exit(same == all.size() && same > 0 ? 0 : 1);
  }

  /** `\n`, `\r`, `\t`, `\\` and `\xHH` as in Java. */
  static String plain(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c != '\\') { b.append(c); continue; }
      c = s.charAt(++i);
      if (c == 'x') { b.append((char) Integer.parseInt(s.substring(i + 1, i + 3), 16)); i += 2; } else b.append(c == 'n' ? '\n' : c == 'r' ? '\r' : c == 't' ? '\t' : c);
    }
    return b.toString();
  }

  static String run(List<String> program, String term, String in, String history, boolean tty) throws Exception {
    Path home = Files.createTempDirectory("repl"), file = home.resolve(".tlaplus/history.repl");
    if (history != null) { Files.createDirectories(file.getParent()); Files.write(file, history.getBytes(StandardCharsets.ISO_8859_1)); }
    List<String> c = new ArrayList<>(program);
    c.add(1, "-Duser.home=" + home);
    if (tty) c = List.of("script", "-q", "-e", "-c", String.join(" ", c), home + "/out");
    ProcessBuilder b = new ProcessBuilder(c).directory(home.toFile()).redirectErrorStream(tty);
    b.environment().put("TERM", term);
    Process p = b.start();
    CompletableFuture<byte[]> out = read(p.getInputStream()), err = read(p.getErrorStream());
    try (OutputStream w = p.getOutputStream()) {
      if (!tty) w.write(in.getBytes(StandardCharsets.ISO_8859_1));
      else { Thread.sleep(2500); for (String s : in.split("~")) { w.write(s.getBytes(StandardCharsets.ISO_8859_1)); w.flush(); Thread.sleep(700); } }
    } catch (IOException e) { }
    if (!p.waitFor(30, TimeUnit.SECONDS)) p.destroyForcibly().waitFor();
    String r = new String(out.get(), StandardCharsets.ISO_8859_1);
    if (tty) r = Files.readString(home.resolve("out"), StandardCharsets.ISO_8859_1).replaceAll("Script (started|done)[^\n]*\n?", "");
    String h = Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.ISO_8859_1).replaceAll("(?m)^1[78]\\d{11}:", "TIME:") : "none";
    String s = ("exit " + p.exitValue() + "\nout: " + r + "\nerr: " + new String(err.get(), StandardCharsets.ISO_8859_1) + "\nhistory: " + h).replace(home.toString(), "HOME")
        .replaceAll("(?m)^\\s+(at .*|\\.\\.\\. \\d+ more)\n", "").replaceAll("[A-Z][a-z]{2} \\d\\d, \\d{4} [\\d:]+ [AP]M", "DATE").replace("\r", "\\r").replace("\33", "\\e").replace("\b", "\\b").stripTrailing();
    try (var f = Files.walk(home)) { f.sorted(Comparator.reverseOrder()).forEach(q -> q.toFile().delete()); }
    return s;
  }
  static CompletableFuture<byte[]> read(InputStream in) { return CompletableFuture.supplyAsync(() -> { try { return in.readAllBytes(); } catch (IOException e) { return new byte[0]; } }, r -> { Thread t = new Thread(r); t.setDaemon(true); t.start(); }); }
}
