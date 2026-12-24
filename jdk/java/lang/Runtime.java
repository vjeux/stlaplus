package java.lang;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Runtime {
  private static final Runtime ONE = new Runtime();
  private final List<Thread> hooks = new ArrayList<>();
  private boolean down;

  public static Runtime getRuntime() { return ONE; }
  /** As many as the process may use, and not more than its control group gives time for: `cpu.max` has the time in each period. */
  public int availableProcessors() {
    int n = Sys.processors();
    try {
      for (String l : Files.readAllLines(Path.of("/proc/self/cgroup"))) {
        if (!l.startsWith("0::")) continue;
        String[] w = Files.readString(Path.of("/sys/fs/cgroup" + l.substring(3) + "/cpu.max")).trim().split(" ");
        if (!w[0].equals("max")) { long quota = Long.parseLong(w[0]), period = Long.parseLong(w[1]); if (quota > 0 && period > 0) n = (int) Math.min(n, Math.max(1, (quota + period - 1) / period)); }
      }
    } catch (IOException | RuntimeException e) { }
    return n;
  }
  public long maxMemory() { return Sys.memory(0); }
  public long totalMemory() { return Sys.memory(1); }
  public long freeMemory() { return Sys.memory(1) - Sys.memory(2); }
  @Fx("gc") public native void gc();
  private void check() { if (down) throw new IllegalStateException("Shutdown in progress"); }
  public void addShutdownHook(Thread t) { synchronized (hooks) { check(); if (hooks.contains(t)) throw new IllegalArgumentException("Hook previously registered"); hooks.add(t); } }
  public boolean removeShutdownHook(Thread t) { synchronized (hooks) { check(); return hooks.remove(t); } }
  private static void allowed(int code) { SecurityManager s = System.getSecurityManager(); if (s != null) s.checkExit(code); }
  public void exit(int code) {
    allowed(code);
    synchronized (hooks) {
      if (!down) {
        down = true;
        for (Thread t : hooks) t.start();
        for (Thread t : hooks) while (true) try { t.join(); break; } catch (InterruptedException e) { }
        File.deleteAtExit();
      }
    }
    Sys.exit(code);
  }
  public void halt(int code) { allowed(code); Sys.exit(code); }
  public Process exec(String cmd) throws IOException { return exec(cmd, null, null); }
  public Process exec(String cmd, String[] env, File dir) throws IOException {
    if (cmd.isEmpty()) throw new IllegalArgumentException("Empty command");
    List<String> l = new ArrayList<>();
    for (StringTokenizer t = new StringTokenizer(cmd); t.hasMoreTokens(); ) l.add(t.nextToken());
    return exec(l.toArray(new String[0]), env, dir);
  }
  public Process exec(String[] cmd) throws IOException { return exec(cmd, null, null); }
  public Process exec(String[] cmd, String[] env, File dir) throws IOException {
    ProcessBuilder b = new ProcessBuilder(cmd).directory(dir);
    if (env != null) { b.environment().clear(); for (String e : env) { int i = e.indexOf('='); if (i > 0) b.environment().put(e.substring(0, i), e.substring(i + 1)); } }
    return b.start();
  }
}
