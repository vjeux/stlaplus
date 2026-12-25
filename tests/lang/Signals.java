import java.io.*;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import sun.misc.*;

/**
 * Signals. `java Signals names` says of each name whether there is such a signal and what it did before. `java Signals test PROGRAM...` starts `PROGRAM... Signals run HOW FILE`, sends it signals,
 * and prints how it ended, whether the file that it wants to be deleted at the end is gone, and what it printed. Compare both with Java: PROGRAM is `java -cp CLASSES` or `./stla -cp CLASSES`.
 */
public class Signals {
  static final String[] NAMES = {"INT", "TERM", "HUP", "QUIT", "USR1", "USR2", "KILL", "STOP", "SEGV", "TSTP", "CONT", "WINCH", "INFO", "CHLD", "CLD", "PIPE", "ALRM", "ABRT", "FPE", "ILL", "BUS", "TRAP", "IO", "PWR", "SYS",
      "SIGINT", "int", "", "INT ", "XFSZ", "URG", "TTIN", "TTOU", "VTALRM", "PROF", "XCPU", "STKFLT", "POLL", "IOT", "RTMIN", "RTMAX", "EMT", "LOST", "UNUSED", "2"};
  static String kind(SignalHandler h) { return h == SignalHandler.SIG_DFL ? "default" : h == SignalHandler.SIG_IGN ? "ignored" : h.getClass().getName().replaceAll("\\$\\$Lambda.*", " lambda"); }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("names")) names(); else if (a[0].equals("run")) run(a[1], new File(a[2])); else test(java.util.Arrays.asList(a).subList(1, a.length));
  }
  static void names() throws Exception {
    for (String n : NAMES) {
      String r;
      try {
        Signal s = new Signal(n);
        r = s + " " + s.getNumber() + " " + s.getName() + " " + s.hashCode() + " " + s.equals(new Signal(n));
        r += " " + kind(Signal.handle(s, SignalHandler.SIG_DFL)) + ", " + kind(Signal.handle(s, SignalHandler.SIG_IGN)) + ", " + kind(Signal.handle(s, x -> { })) + ", " + kind(Signal.handle(s, SignalHandler.SIG_DFL));
      } catch (Throwable t) { r = t.toString(); }
      System.out.println(n + ": " + r);
    }
    for (String n : new String[] {"USR1", "WINCH", "INT"}) {
      Signal s = new Signal(n);
      System.out.println(n + " " + kind(Signal.handle(s, x -> System.out.println("first " + x + " in " + Thread.currentThread().getName() + " " + Thread.currentThread().isDaemon()))));
      Signal.raise(s);
      Thread.sleep(300);
      System.out.println(kind(Signal.handle(s, x -> { System.out.println("second " + x); throw new IllegalStateException("from a handler"); })));
      Signal.raise(s);
      Thread.sleep(300);
    }
    try { Signal.raise(new Signal("ALRM")); } catch (Throwable t) { System.out.println(t); }
    try { new Signal(null); } catch (Throwable t) { System.out.println(t); }
  }

  /** `d` wants a file deleted at the end, `h` has a shutdown hook, `s` handles two signals, `i` ignores one, `e` ends by itself while it is told to end. */
  static void run(String how, File f) throws Exception {
    f.createNewFile();
    if (how.contains("d")) f.deleteOnExit();
    if (how.contains("h")) Runtime.getRuntime().addShutdownHook(new Thread(() -> { System.out.println("hook " + Thread.currentThread().getName()); if (how.contains("e")) System.exit(5); }));
    if (how.contains("s")) for (String n : new String[] {"INT", "USR1"}) Signal.handle(new Signal(n), s -> System.out.println("got " + s + " in " + Thread.currentThread().getName()));
    if (how.contains("i")) Signal.handle(new Signal("TERM"), SignalHandler.SIG_IGN);
    System.out.println("ready");
    Thread.sleep(2500);
    System.out.println("end");
  }
  static void test(java.util.List<String> program) throws Exception {
    for (String how : new String[] {"n", "d", "h", "dh", "s", "i"}) for (String signals : new String[] {"INT", "TERM", "HUP", "USR1", "USR2", "PIPE", "ALRM", "WINCH", "INT INT", "TERM TERM", "TERM INT"}) {
      File f = File.createTempFile("signals", ".file");
      java.util.List<String> c = new java.util.ArrayList<>(program);
      c.addAll(java.util.List.of("Signals", "run", how, f.getPath()));
      Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      StringBuilder b = new StringBuilder();
      for (String l; (l = r.readLine()) != null; ) {
        b.append(' ').append(l.replaceAll("^\\[.*?\\]\\[warning\\].*", "WARNING")).append(';');
        if (l.equals("ready")) for (String s : signals.split(" ")) { Thread.sleep(200); new ProcessBuilder("kill", "-" + s, "" + p.pid()).start().waitFor(); }
      }
      boolean ended = p.waitFor(20, TimeUnit.SECONDS);
      if (!ended) p.destroyForcibly();
      System.out.println(how + " " + signals + ": exit " + (ended ? "" + p.exitValue() : "never") + ", file " + (f.exists() ? "there" : "gone") + ", output" + b);
      f.delete();
    }
  }
}
