import java.io.*;
import java.util.*;

/**
 * What a program gets that another one starts: its words, its variables and nothing else, and its folder. `java Started` with Java and with `./stla -cp CLASSES` has to say that nothing is wrong.
 * On Linux and macOS it starts `env` and `sh`, on Windows `cmd`, where it only looks at the variables.
 */
public class Started {
  static final boolean WINDOWS = File.separatorChar == '\\';
  static String run(ProcessBuilder p) throws Exception { Process q = p.redirectErrorStream(true).start(); String s = new String(q.getInputStream().readAllBytes(), "ISO-8859-1"); int e = q.waitFor(); return e == 0 ? s : "exit " + e + "\n" + s; }

  /** Few and many variables, instead of our own ones or beside them. In between, others need memory, too. */
  static int variables(Random r, int rounds) throws Exception {
    int bad = 0;
    byte[][] keep = new byte[50][];
    for (int i = 0; i < rounds; i++) {
      ProcessBuilder p = WINDOWS ? new ProcessBuilder("cmd", "/c", "set") : new ProcessBuilder("env");
      Map<String, String> m = p.environment();
      if (i % 2 == 0) m.clear();
      for (int k = r.nextInt(i % 3 == 0 ? 3 : 200); k >= 0; k--) m.put("V" + r.nextInt(1000), "x".repeat(r.nextInt(60)) + k);
      keep[i % 50] = new byte[r.nextInt(5000)];
      Set<String> want = new TreeSet<>(), got = new TreeSet<>();
      for (Map.Entry<String, String> e : m.entrySet()) if (!WINDOWS || e.getKey().startsWith("V")) want.add(e.getKey() + "=" + e.getValue());
      for (String l : run(p).split("\r?\n")) if (i % 2 == 0 && !WINDOWS || l.matches("V\\d+=.*")) got.add(l);
      if (i % 2 == 1) want.removeIf(l -> !l.matches("V\\d+=.*"));
      if (want.equals(got)) continue;
      if (bad++ > 2) continue;
      Set<String> no = new TreeSet<>(want), more = new TreeSet<>(got);
      no.removeAll(got);
      more.removeAll(want);
      System.out.println("round " + i + ": " + want.size() + " variables, missing " + no + ", " + more.size() + " that nobody has set");
    }
    return bad;
  }
  static int words(Random r, int rounds) throws Exception {
    int bad = 0;
    for (int i = 0; i < rounds; i++) {
      List<String> l = new ArrayList<>(List.of("sh", "-c", "pwd; for x; do printf '%s\\n' \"$x\"; done", "sh")), w = new ArrayList<>();
      for (int k = r.nextInt(6); k > 0; k--) { StringBuilder b = new StringBuilder(); for (int n = r.nextInt(40); n > 0; n--) b.append((char) (32 + r.nextInt(95))); w.add(b.toString()); }
      l.addAll(w);
      File d = new File(i % 2 == 0 ? "/" : System.getProperty("user.dir"));
      String s = run(new ProcessBuilder(l).directory(d)), want = d.getCanonicalPath() + "\n" + (w.isEmpty() ? "" : String.join("\n", w) + "\n");
      if (!s.equals(want) && bad++ < 3) System.out.println("words " + w + ": " + s);
    }
    return bad;
  }
  public static void main(String[] a) throws Exception {
    Random r = new Random(a.length > 0 ? Long.parseLong(a[0]) : 1);
    int rounds = a.length > 1 ? Integer.parseInt(a[1]) : 300, v = variables(r, rounds), w = WINDOWS ? 0 : words(r, rounds);
    System.out.println(rounds + " starts with variables, " + v + " wrong; " + (WINDOWS ? 0 : rounds) + " with words, " + w + " wrong");
    System.exit(v + w == 0 ? 0 : 1);
  }
}
